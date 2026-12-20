package org.flatcam.cam.ncc.geosnative;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.io.ParseException;
import org.locationtech.jts.io.WKBReader;
import org.locationtech.jts.io.WKBWriter;

/**
 * FUT-01 prototype: the GEOS C API through the Java 25 Foreign Function &amp; Memory API.
 *
 * <p>Opt-in only: enabled when the system property {@code flatcam.geos.native} names a directory
 * that holds {@code geos_c*.dll} and its {@code geos-*.dll} dependency (for example the GEOS 3.10.3
 * pair bundled in the Shapely 1.8.5.post1 Windows wheel, the legacy reference version). Without
 * the property nothing native is loaded and callers keep their Java path.
 *
 * <p>Geometries cross the boundary as WKB, which is lossless for doubles. One GEOS context is
 * shared and guarded by this object's lock. A running GEOS call cannot be cancelled; callers
 * check cancellation between calls only.
 */
public final class NativeGeos {
    private static final String PROPERTY = "flatcam.geos.native";
    private static volatile NativeGeos instance;
    private static volatile boolean resolved;

    private final MemorySegment context;
    private final MemorySegment reader;
    private final MemorySegment writer;
    private final MethodHandle readWkb, writeWkb, buffer, destroy, free;
    private final String version;

    /** The loaded library, or {@code null} when the property is absent. Fails loudly if set but unusable. */
    public static NativeGeos get() {
        if (!resolved) {
            synchronized (NativeGeos.class) {
                if (!resolved) {
                    String dir = System.getProperty(PROPERTY);
                    instance = dir == null || dir.isBlank() ? null : load(Path.of(dir));
                    resolved = true;
                }
            }
        }
        return instance;
    }

    private static NativeGeos load(Path dir) {
        try {
            Path core = single(dir, "geos-");
            Path capi = single(dir, "geos_c");
            Path runtime = dir.resolve("msvcp140.dll");
            // Load dependencies first by full path, so geos_c's imports resolve to these modules.
            if (Files.isRegularFile(runtime)) System.load(runtime.toAbsolutePath().toString());
            System.load(core.toAbsolutePath().toString());
            return new NativeGeos(SymbolLookup.libraryLookup(capi, Arena.global()));
        } catch (Throwable e) {
            throw new IllegalStateException("Cannot load GEOS from " + dir + " (" + PROPERTY + ")", e);
        }
    }

    private static Path single(Path dir, String prefix) throws Exception {
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(p -> {
                        String n = p.getFileName().toString().toLowerCase();
                        return n.startsWith(prefix) && n.endsWith(".dll");
                    }).sorted(Comparator.naturalOrder()).findFirst()
                    .orElseThrow(() -> new IllegalStateException("No " + prefix + "*.dll in " + dir));
        }
    }

    private NativeGeos(SymbolLookup lookup) throws Throwable {
        Linker linker = Linker.nativeLinker();
        var ptr = ValueLayout.ADDRESS;
        var size = ValueLayout.JAVA_LONG; // size_t on Windows x64 and LP64
        MethodHandle versionFn = linker.downcallHandle(lookup.findOrThrow("GEOSversion"), FunctionDescriptor.of(ptr));
        MethodHandle init = linker.downcallHandle(lookup.findOrThrow("GEOS_init_r"), FunctionDescriptor.of(ptr));
        MethodHandle readerCreate = linker.downcallHandle(lookup.findOrThrow("GEOSWKBReader_create_r"), FunctionDescriptor.of(ptr, ptr));
        MethodHandle writerCreate = linker.downcallHandle(lookup.findOrThrow("GEOSWKBWriter_create_r"), FunctionDescriptor.of(ptr, ptr));
        readWkb = linker.downcallHandle(lookup.findOrThrow("GEOSWKBReader_read_r"), FunctionDescriptor.of(ptr, ptr, ptr, ptr, size));
        writeWkb = linker.downcallHandle(lookup.findOrThrow("GEOSWKBWriter_write_r"), FunctionDescriptor.of(ptr, ptr, ptr, ptr, ptr));
        buffer = linker.downcallHandle(lookup.findOrThrow("GEOSBuffer_r"),
                FunctionDescriptor.of(ptr, ptr, ptr, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_INT));
        destroy = linker.downcallHandle(lookup.findOrThrow("GEOSGeom_destroy_r"), FunctionDescriptor.ofVoid(ptr, ptr));
        free = linker.downcallHandle(lookup.findOrThrow("GEOSFree_r"), FunctionDescriptor.ofVoid(ptr, ptr));
        version = ((MemorySegment) versionFn.invokeExact()).reinterpret(64).getString(0);
        context = (MemorySegment) init.invokeExact();
        reader = (MemorySegment) readerCreate.invokeExact(context);
        writer = (MemorySegment) writerCreate.invokeExact(context);
        if (context.address() == 0 || reader.address() == 0 || writer.address() == 0) {
            throw new IllegalStateException("GEOS context initialisation failed");
        }
    }

    public String version() {
        return version;
    }

    /** {@code GEOSBuffer_r}: round caps and joins, as JTS {@code new BufferParameters(quadrantSegments)}. */
    public synchronized Geometry buffer(Geometry geometry, double distance, int quadrantSegments) {
        try (Arena arena = Arena.ofConfined()) {
            byte[] wkb = new WKBWriter(2).write(geometry);
            MemorySegment in = arena.allocate(wkb.length);
            in.copyFrom(MemorySegment.ofArray(wkb));
            MemorySegment source = (MemorySegment) readWkb.invokeExact(context, reader, in, (long) wkb.length);
            if (source.address() == 0) throw new IllegalStateException("GEOS could not read the WKB");
            MemorySegment result;
            try {
                result = (MemorySegment) buffer.invokeExact(context, source, distance, quadrantSegments);
            } finally {
                destroy.invokeExact(context, source);
            }
            if (result.address() == 0) throw new IllegalStateException("GEOSBuffer_r failed");
            try {
                MemorySegment length = arena.allocate(ValueLayout.JAVA_LONG);
                MemorySegment out = (MemorySegment) writeWkb.invokeExact(context, writer, result, length);
                if (out.address() == 0) throw new IllegalStateException("GEOS could not write the WKB");
                try {
                    byte[] bytes = out.reinterpret(length.get(ValueLayout.JAVA_LONG, 0)).toArray(ValueLayout.JAVA_BYTE);
                    return new WKBReader(geometry.getFactory()).read(bytes);
                } finally {
                    free.invokeExact(context, out);
                }
            } finally {
                destroy.invokeExact(context, result);
            }
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (ParseException e) {
            throw new IllegalStateException("Invalid WKB from GEOS", e);
        } catch (Throwable t) {
            throw new IllegalStateException("GEOS call failed", t);
        }
    }
}

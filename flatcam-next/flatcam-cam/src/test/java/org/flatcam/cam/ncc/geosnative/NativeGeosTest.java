package org.flatcam.cam.ncc.geosnative;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import org.flatcam.cam.ncc.geosbuffer.GeosBufferOp;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.locationtech.jts.geom.*;
import org.locationtech.jts.operation.buffer.BufferParameters;

/** FUT-01: native GEOS buffer versus the Java GEOS 3.10.3 port. Runs only with -Dflatcam.geos.native=DIR. */
@EnabledIfSystemProperty(named = "flatcam.geos.native", matches = ".+")
class NativeGeosTest {
    private static final GeometryFactory F = new GeometryFactory();

    private static Geometry board() {
        var random = new Random(7);
        Geometry board = F.toGeometry(new Envelope(0, 50, 0, 30));
        for (int i = 0; i < 80; i++) {
            board = board.difference(F.createPoint(new Coordinate(2 + random.nextDouble() * 46, 2 + random.nextDouble() * 26))
                    .buffer(0.4 + random.nextDouble() * 0.8, 8));
        }
        return board;
    }

    @Test void reportsTheLoadedVersion() {
        assertTrue(NativeGeos.get().version().startsWith("3."), NativeGeos.get().version());
    }

    @Test void erosionAndDilationMatchTheJavaPortWithinFloatingNoise() {
        Geometry source = board();
        String before = source.toText();
        for (double distance : new double[]{-0.0012, -0.2, 0.3, 0.6012}) {
            Geometry java = GeosBufferOp.bufferOp(source, distance, new BufferParameters(8));
            Geometry nativeResult = NativeGeos.get().buffer(source, distance, 8);
            assertEquals(java.getNumGeometries(), nativeResult.getNumGeometries(), "parts at " + distance);
            assertEquals(java.getNumPoints(), nativeResult.getNumPoints(), "points at " + distance);
            assertEquals(java.getArea(), nativeResult.getArea(), 1e-9, "area at " + distance);
            assertTrue(java.symDifference(nativeResult).getArea() < 1e-9, "shape at " + distance);
        }
        assertEquals(before, source.toText());
    }

    @Test void emptyAndCollapsedInputsStayEmpty() {
        assertTrue(NativeGeos.get().buffer(F.toGeometry(new Envelope(0, 1, 0, 1)), -2, 8).isEmpty());
        assertTrue(NativeGeos.get().buffer(F.createPolygon(), 1, 8).isEmpty());
    }
}

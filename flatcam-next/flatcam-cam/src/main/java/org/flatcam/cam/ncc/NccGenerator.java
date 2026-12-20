package org.flatcam.cam.ncc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.DoubleConsumer;
import org.flatcam.cam.CancellationToken;
import org.flatcam.cam.ProgressCallback;
import org.flatcam.cam.ncc.geosbuffer.GeosBufferOp;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryCollection;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.MultiLineString;
import org.locationtech.jts.geom.MultiPolygon;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.prep.PreparedGeometryFactory;
import org.locationtech.jts.geom.util.AffineTransformation;
import org.locationtech.jts.operation.buffer.BufferParameters;
import org.locationtech.jts.operation.overlayng.OverlayNGRobust;
import org.locationtech.jts.operation.overlayng.OverlayNG;

/**
 * Ports the geometry-producing portion of {@code ToolNCC.py} and
 * {@code camlib.Geometry.clear_polygon*}. The source Gerber's convex hull,
 * expanded by the requested margin, is the boundary; subtracting copper
 * produces the polygons to clear. Toolpaths are cutter-center lines, so every
 * strategy works on the empty area inset by half the tool diameter.
 *
 * <p><b>Multi-tool / Rest Machining</b> (ToolNCC.py's {@code gen_clear_area}
 * vs {@code gen_clear_area_rest}): without Rest Machining, every configured
 * tool independently clears the SAME full non-copper area - each tool's
 * result is unrelated to the others', just processed in
 * {@link NccParameters#order()}. With Rest Machining on, tools are always
 * processed largest-first; each tool clears only what remains of the area
 * after subtracting the actual swept footprint (its cleared center-line
 * paths, buffered back out by its own radius) of every larger tool that ran
 * before it. A polygon a tool can't clear at all (too small an opening for
 * that tool) is simply left untouched - since nothing gets subtracted for it,
 * it naturally stays available for the next, smaller tool, matching Python's
 * separate "rest_geo" bookkeeping without needing to reproduce it explicitly.
 * Raster-family Rest selects work from that remainder but permits centers in
 * the ORIGINAL allowed area: overlapping already cleared stock is necessary
 * to reach small corners. Standard/Seed retain the historical inset-of-stock policy.
 */
public final class NccGenerator {

    private static final int QUADRANT_SEGMENTS = 64;

    /**
     * Paint's independent conservative footprint is shrunk below the true
     * radius. GUI NCC Rest instead uses its original expansion/repair policy;
     * that is not the legacy Tcl {@code tool_used = tool - 1e-12} policy.
     */
    private static final double FOOTPRINT_SHRINK = 1e-6;

    private NccGenerator() {
    }

    public static NccResult generate(String units, Geometry copper, NccParameters params) {
        return generate(units, copper, params, CancellationToken.none(), ProgressCallback.none());
    }

    public static NccResult generate(String units, Geometry copper, NccParameters params,
                                     CancellationToken cancellation, ProgressCallback progress) {
        Objects.requireNonNull(params, "params");
        Objects.requireNonNull(cancellation, "cancellation");
        Objects.requireNonNull(progress, "progress");
        cancellation.throwIfCancellationRequested();
        GeometryFactory factory = copper != null ? copper.getFactory() : new GeometryFactory();
        if (copper == null || copper.isEmpty()) {
            Geometry empty = factory.createGeometryCollection();
            return new NccResult(units, empty, empty, List.of());
        }
        if (copper.getArea() <= 0) {
            throw new IllegalArgumentException("A origem do NCC precisa ter area preenchida; "
                    + "converta o contorno para area.");
        }

        progress.report(0.02);
        // Imported Python lists and translated Gerber panel copies are
        // represented by a generic GeometryCollection. Match the legacy Windows flat union's
        // leaf order (including equal keys), not JTS's capacity-4 subtree union.
        // Preserve raw valid list members until that union; repairing the
        // entire collection first can change Connect's endpoints. Direct
        // Polygon/MultiPolygon keep their previous Full-buffering policy.
        Geometry cleanCopper = copper.getGeometryType().equals("GeometryCollection")
                ? NccCopperUnion.union(copper, cancellation) : copper.buffer(0);
        cancellation.throwIfCancellationRequested();
        Geometry rawBoundary = switch (params.boundary()) {
            case NccBoundary.Itself ignored -> cleanCopper.convexHull();
            case NccBoundary.Area area -> area.geometry();
            case NccBoundary.ReferenceGerber ref -> cleanCopper.convexHull()
                    .intersection(ref.geometry().buffer(0).convexHull());
            // Keep lines until the margin is applied: buffer(0) erases a LineString.
            // Python buffers each reference shape by the margin before unioning it.
            case NccBoundary.ReferenceGeometry ref -> ref.geometry();
        };
        Geometry boundary = prepareBoundary(rawBoundary, params, cancellation);
        if (boundary.isEmpty() || boundary.getArea() <= 0) {
            throw new IllegalArgumentException("O limite do NCC precisa ter area preenchida; "
                    + "ajuste a referencia ou a margem.");
        }
        // ISO contours precede clearing, and the widest selected ISO cutter
        // sets the copper envelope the CLEAR cutters must stay outside.
        Map<Double, Geometry> isolationEnvelopes = new HashMap<>();
        for (double diameter : params.isolationToolDiameters()) {
            cancellation.throwIfCancellationRequested();
            isolationEnvelopes.computeIfAbsent(diameter,
                    value -> isolationEnvelope(copper, value / 2.0, cancellation));
        }
        double widestIsolationTool = params.isolationToolDiameters().stream()
                .mapToDouble(Double::doubleValue).max().orElse(0);
        Geometry keepOutBase = widestIsolationTool == 0 ? cleanCopper
                // get_tool_empty_area unary_unions the chosen ISO envelope
                // again before offset/difference. This is area-redundant, but
                // fixes ring starts used by later erosion and Rest toolpaths.
                : NccCopperUnion.union(isolationEnvelopes.get(widestIsolationTool), cancellation);
        List<Double> orderedTools = orderedToolDiameters(params);
        double initialOffset = params.restMachining() ? params.copperOffset()
                : params.settingsFor(orderedTools.get(0)).copperOffset();
        Geometry clearingArea = clearingArea(boundary, keepOutBase, initialOffset, params.restMachining());
        cancellation.throwIfCancellationRequested();
        progress.report(0.08);

        Map<Double, Geometry> areaByOffset = new HashMap<>();
        areaByOffset.put(initialOffset, clearingArea);
        List<NccToolResult> toolResults = new ArrayList<>();
        List<Geometry> combinedPaths = new ArrayList<>();
        Geometry representedArea = clearingArea;
        double smallestToolOffset = Double.POSITIVE_INFINITY;
        for (double diameter : params.isolationToolDiameters()) {
            cancellation.throwIfCancellationRequested();
            Geometry envelope = isolationEnvelopes.get(diameter);
            List<LineString> rings = new ArrayList<>();
            collectIsoBoundaryLines(envelope, params.millingType(), rings);
            List<LineString> clipped = new ArrayList<>();
            for (LineString ring : rings) {
                cancellation.throwIfCancellationRequested();
                collectLines(ring.intersection(boundary), clipped);
            }
            Geometry paths = clipped.isEmpty() ? factory.createGeometryCollection()
                    : factory.buildGeometry(new ArrayList<>(clipped));
            toolResults.add(new NccToolResult(diameter, paths, 0, NccOperation.ISO));
            if (!paths.isEmpty()) {
                combinedPaths.add(paths);
            }
        }
        Geometry remainingArea = clearingArea;

        for (int t = 0; t < orderedTools.size(); t++) {
            double toolDiameter = orderedTools.get(t);
            NccToolSettings settings = params.settingsFor(toolDiameter);
            Geometry areaForThisTool = params.restMachining() ? remainingArea
                    : areaByOffset.computeIfAbsent(settings.copperOffset(), offset ->
                            clearingArea(boundary, keepOutBase, offset, false));
            // All tools share one boundary and their copper keep-outs are
            // nested. The union of their clearable areas is the one with the
            // smallest offset; no expensive polygon union is needed here.
            if (!params.restMachining() && settings.copperOffset() < smallestToolOffset) {
                representedArea = areaForThisTool;
                smallestToolOffset = settings.copperOffset();
            }
            int toolIndex = t;
            int toolCount = orderedTools.size();
            boolean stockAccess=params.restMachining() && settings.method().usesOriginalRestAccess();
            ToolClearResult toolClear = clearArea(stockAccess?clearingArea:areaForThisTool, toolDiameter, settings, params.restMachining(), params.restMachining(), cancellation,
                    stockAccess?areaForThisTool:null,
                    fraction -> progress.report(0.08 + 0.90 * (toolIndex + fraction) / toolCount));
            toolResults.add(new NccToolResult(toolDiameter, toolClear.geometry(), toolClear.failures(),
                    NccOperation.CLEAR, areaForThisTool, toolClear.diagnostics()));
            if (!toolClear.geometry().isEmpty()) {
                combinedPaths.add(toolClear.geometry());
            }
            if (params.restMachining() && !toolClear.footprint().isEmpty()) {
                remainingArea = OverlayNGRobust.overlay(remainingArea,toolClear.footprint(),OverlayNG.DIFFERENCE);
            }
            cancellation.throwIfCancellationRequested();
        }

        Geometry combined = unionGeometries(factory, combinedPaths);
        progress.report(1.0);
        return new NccResult(units, combined, representedArea, toolResults);
    }

    /**
     * appTools/ToolPaint.py: fills the polygons of {@code polygons} with toolpaths, tool by tool. It shares
     * the NCC's clearing strategies (Standard, Seed, Lines, Combo); what differs is the area: the polygons
     * themselves, each shrunk by the margin, instead of the space around copper.
     *
     * @throws IllegalArgumentException when there is nothing filled to paint
     */
    public static NccResult paint(String units, Geometry polygons, PaintParameters params,
                                  CancellationToken cancellation, ProgressCallback progress) {
        Objects.requireNonNull(params, "params");
        cancellation.throwIfCancellationRequested();
        List<Polygon> parts = new ArrayList<>();
        if (polygons != null) {
            collectPolygons(polygons, parts);
        }
        parts.removeIf(polygon -> polygon.isEmpty() || polygon.getArea() <= 0);
        if (parts.isEmpty()) {
            throw new IllegalArgumentException("Nao ha poligonos preenchidos para pintar");
        }
        GeometryFactory factory = parts.get(0).getFactory();
        List<Double> tools = new ArrayList<>(params.toolDiameters());
        if (params.restMachining() || params.order() == NccOrder.REVERSE) {
            tools.sort(java.util.Comparator.reverseOrder());
        } else if (params.order() == NccOrder.FORWARD) {
            tools.sort(java.util.Comparator.naturalOrder());
        }
        Geometry area = org.locationtech.jts.operation.overlayng.OverlayNGRobust.union(new ArrayList<Geometry>(parts));
        Geometry cleared = factory.createGeometryCollection();
        List<Geometry> requestedAreas = new ArrayList<>();
        List<NccToolResult> toolResults = new ArrayList<>();
        List<Geometry> combinedPaths = new ArrayList<>();
        for (int t = 0; t < tools.size(); t++) {
            cancellation.throwIfCancellationRequested();
            double diameter = tools.get(t);
            PaintToolSettings toolSettings = params.settingsFor(diameter);
            NccToolSettings settings = toolSettings.clearing();
            Geometry desired = toolSettings.offset() == 0 ? area : area.buffer(-toolSettings.offset(), QUADRANT_SEGMENTS);
            if (!desired.isEmpty()) requestedAreas.add(desired);
            Geometry areaForTool = params.restMachining() ? desired.difference(cleared).buffer(0) : desired;
            int index = t;
            ToolClearResult result = areaForTool.isEmpty()
                    ? new ToolClearResult(factory.createGeometryCollection(), factory.createGeometryCollection(), 0)
                    : clearArea(params.restMachining() && settings.method().usesOriginalRestAccess()?desired:areaForTool,
                            diameter, settings, false, params.restMachining(), cancellation,
                            params.restMachining() && settings.method().usesOriginalRestAccess()?areaForTool:null,
                            fraction -> progress.report((index + fraction) / tools.size()));
            toolResults.add(new NccToolResult(diameter, result.geometry(), result.failures(), NccOperation.CLEAR,areaForTool,result.diagnostics()));
            if (!result.geometry().isEmpty()) {
                combinedPaths.add(result.geometry());
            }
            if (params.restMachining() && !result.footprint().isEmpty()) {
                cleared = cleared.union(result.footprint()).buffer(0);
            }
        }
        progress.report(1.0);
        if (requestedAreas.isEmpty()) throw new IllegalArgumentException("A margem e grande demais: nenhum poligono sobrou para pintar");
        return new NccResult(units, unionGeometries(factory, combinedPaths),
                org.locationtech.jts.operation.overlayng.OverlayNGRobust.union(requestedAreas), toolResults);
    }

    private static Geometry clearingArea(Geometry boundary, Geometry isolationEnvelopeOrCopper,
                                         double copperOffset, boolean restMachining) {
        // ToolNCC.get_tool_empty_area first creates the ISO envelope with
        // geo_steps_per_circle, then applies optional .buffer(ncc_offset)
        // with Shapely's DEFAULT 16 quadrant segments. Combining the radii
        // is not equivalent around corners, holes or narrow channels.
        Geometry keepOut = isolationEnvelopeOrCopper;
        if (copperOffset != 0) keepOut = GeosBufferOp.bufferOp(keepOut, copperOffset, new BufferParameters(16));
        // GEOS 3.10 uses OverlayNG for polygon subtraction. JTS's default
        // classic overlay represents the same area but starts rings on different
        // vertices, changing paint_connect's endpoints and thus cutting moves.
        // Use the robust modern operation, not a fixture-specific ring rotation.
        Geometry difference = OverlayNGRobust.overlay(boundary, keepOut, OverlayNG.DIFFERENCE);
        // GUI Rest passes the subtraction directly to its clearing loop. A zero
        // buffer of the whole MultiPolygon nodes point-touching components again
        // and can move their ring starts, changing erosion and Connect. Non-Rest
        // cleans each polygon separately, without re-noding shared components.
        if (restMachining || difference.isEmpty()) return difference;
        List<Polygon> polygons = new ArrayList<>();
        collectPolygons(difference, polygons);
        List<Polygon> repaired = new ArrayList<>();
        for (Polygon polygon : polygons) collectPolygons(polygon.buffer(0), repaired);
        return difference.getFactory().buildGeometry(repaired);
    }

    private static Geometry isolationEnvelope(Geometry source, double radius, CancellationToken cancellation) {
        // camlib.Geometry.isolation_geometry buffers the ORIGINAL top-level
        // members, then unary_unions the buffered polygons. A prior copper
        // union is area-equivalent but may move ring starts; the buffer's
        // simplifier can then choose different shallow arc vertices, amplified
        // by the following NCC copper offset. Preserve panel-copy membership.
        List<Geometry> buffered = new ArrayList<>();
        for (int i = 0; i < source.getNumGeometries(); i++) {
            cancellation.throwIfCancellationRequested();
            buffered.add(preciseRoundBuffer(source.getGeometryN(i), radius));
        }
        cancellation.throwIfCancellationRequested();
        return NccCopperUnion.union(source.getFactory().createGeometryCollection(
                buffered.toArray(Geometry[]::new)), cancellation);
    }

    /**
     * The smallest gap between any two disjoint copper features in {@code copper} - appTools/ToolNCC.py's
     * "Check validity" (find_safe_tooldia_multiprocessing/find_optim_mp): any tool wider than this gap
     * will leave that gap un-milled, no matter how the clearing area is computed, since it physically
     * can't fit through. Advisory only - NccGenerator.generate() does not consult this itself. Empty
     * when there are fewer than two disjoint copper parts (nothing to measure a gap between).
     */
    public static java.util.OptionalDouble minimumCopperClearance(Geometry copper) {
        if (copper == null || copper.isEmpty()) {
            return java.util.OptionalDouble.empty();
        }
        Geometry clean = copper.buffer(0);
        List<Polygon> parts = new ArrayList<>();
        collectPolygons(clean, parts);
        if (parts.size() < 2) {
            return java.util.OptionalDouble.empty();
        }
        double minDistance = Double.POSITIVE_INFINITY;
        for (int i = 0; i < parts.size(); i++) {
            for (int j = i + 1; j < parts.size(); j++) {
                minDistance = Math.min(minDistance, parts.get(i).distance(parts.get(j)));
            }
        }
        return java.util.OptionalDouble.of(minDistance);
    }

    /** {@link NccParameters#toolDiameters()} in the order NccGenerator should process them. */
    private static List<Double> orderedToolDiameters(NccParameters params) {
        List<Double> tools = new ArrayList<>(params.toolDiameters());
        if (params.restMachining()) {
            tools.sort(Comparator.reverseOrder());
            return tools;
        }
        switch (params.order()) {
            case FORWARD -> tools.sort(Comparator.naturalOrder());
            case REVERSE -> tools.sort(Comparator.reverseOrder());
            case NONE -> {
                // keep the table/insertion order as given
            }
        }
        return tools;
    }

    private record ToolClearResult(Geometry geometry, Geometry footprint, int failures, NccRegionDiagnostics diagnostics) {
        ToolClearResult(Geometry geometry,Geometry footprint,int failures){this(geometry,footprint,failures,null);}
    }
    private record PolygonPaths(List<LineString> paths,Geometry safeArea,List<Polygon> supplemented) {
        PolygonPaths(List<LineString> paths){this(paths,null,List.of());}
    }

    /** Clears allowed polygons; an optional stock mask selects work without becoming a cutter-center boundary. */
    private static ToolClearResult clearArea(Geometry area, double toolDiameter, NccToolSettings settings,
                                             boolean nccRest, boolean computeFootprint,
                                             CancellationToken cancellation, Geometry stock,DoubleConsumer progressWithinTool) {
        boolean adaptive=settings.method()==NccMethod.SPIRAL && SpiralClearing.adaptiveEnabled();
        try {
            return clearAreaImpl(area,toolDiameter,settings,nccRest,computeFootprint,cancellation,stock,progressWithinTool,adaptive);
        } catch(SpiralClearing.SampleLimitException limit) {
            if(!adaptive)throw limit;
            cancellation.throwIfCancellationRequested();
            // Retry the entire cutter with a fresh budget. No partial adaptive paths or Rest footprints escape.
            var radial=clearAreaImpl(area,toolDiameter,settings,nccRest,computeFootprint,cancellation,stock,progressWithinTool,false);
            var d=radial.diagnostics();
            return new ToolClearResult(radial.geometry(),radial.footprint(),radial.failures(),
                    new NccRegionDiagnostics(d.unreachableArea(),d.supplementedArea(),d.unservedArea(),true));
        }
    }
    private static ToolClearResult clearAreaImpl(Geometry area,double toolDiameter,NccToolSettings settings,
            boolean nccRest,boolean computeFootprint,CancellationToken cancellation,Geometry stock,
            DoubleConsumer progressWithinTool,boolean adaptive) {
        GeometryFactory factory = area.getFactory();
        var spiralBudget=new SpiralClearing.Budget();
        Geometry needed=null;
        if(stock!=null) {
            // Chord-sized stock fringes must not cause the next cutter to repeat the entire previous tool.
            // This tolerance selects work only; original-area erosion and the user's cutter radius are unchanged.
            double tolerance=toolDiameter*(1-Math.cos(Math.PI/(4*QUADRANT_SEGMENTS)));
            // FUT-01 prototype: opt-in native GEOS for the Rest mask (flatcam.geos.native); Java port otherwise.
            var nativeGeos=org.flatcam.cam.ncc.geosnative.NativeGeos.get();
            Geometry core=nativeGeos!=null?nativeGeos.buffer(stock,-tolerance,QUADRANT_SEGMENTS)
                    :GeosBufferOp.bufferOp(stock,-tolerance,new BufferParameters(QUADRANT_SEGMENTS));
            cancellation.throwIfCancellationRequested();
            needed=core.isEmpty()?factory.createPolygon():nativeGeos!=null?nativeGeos.buffer(core,toolDiameter/2+tolerance,QUADRANT_SEGMENTS)
                    :GeosBufferOp.bufferOp(core,toolDiameter/2+tolerance,new BufferParameters(QUADRANT_SEGMENTS));
        }
        var preparedNeed=needed==null?null:PreparedGeometryFactory.prepare(needed);
        if(needed!=null && needed.isEmpty()) {
            Geometry empty=factory.createGeometryCollection();
            return new ToolClearResult(empty,empty,0,new NccRegionDiagnostics(empty,empty,empty));
        }
        List<Polygon> polygons = new ArrayList<>();
        collectPolygons(area, polygons);
        List<LineString> allPaths = new ArrayList<>();
        List<Geometry> footprints = new ArrayList<>();
        int failures = 0;
        boolean diagnose=settings.method().usesRaster() || settings.method()==NccMethod.SPIRAL;
        var unreachable=new ArrayList<Geometry>();var supplemented=new ArrayList<Geometry>();var unserved=new ArrayList<Geometry>();
        // GUI NCC Rest differs from the Tcl implementation: Shapely's default
        // resolution (16), tool/1.9999999 and a final +1e-7 repair buffer.
        // Preserve Paint's independent conservative footprint policy.
        double footprintRadius = nccRest ? toolDiameter / 1.9999999 : toolDiameter / 2.0 * (1 - FOOTPRINT_SHRINK);
        for (int i = 0; i < polygons.size(); i++) {
            cancellation.throwIfCancellationRequested();
            Polygon polygon = polygons.get(i);
            // The GUI Rest loop deliberately leaves polygons that cannot admit
            // this cutter for the next smaller tool. They are not algorithm
            // failures and must not make an otherwise completed Rest job partial.
            if (nccRest && preciseRoundBuffer(polygon, -toolDiameter / 2.0).isEmpty()) {
                if(diagnose)unreachable.add(polygon);
                progressWithinTool.accept((i + 1.0) / Math.max(1, polygons.size()));
                continue;
            }
            var polygonPaths=clearPolygon(polygon, toolDiameter, settings,spiralBudget,cancellation,adaptive);
            List<LineString> paths = polygonPaths.paths();
            if(needed!=null) {
                var selected=new ArrayList<LineString>();
                for(var path:paths) {
                    cancellation.throwIfCancellationRequested();
                    if(preparedNeed.covers(path))selected.add(path);
                    else if(preparedNeed.intersects(path)) {
                        if(settings.method()==NccMethod.SPIRAL&&!path.isClosed())selected.addAll(SpiralClearing.orderedClip(path,needed,toolDiameter,cancellation));
                        else collectLines(OverlayNGRobust.overlay(path,needed,OverlayNG.INTERSECTION),selected);
                    }
                }
                paths=selected;
            }
            if(polygonPaths.safeArea()!=null) {
                Geometry diagnosticSafe=needed==null || polygonPaths.safeArea().isEmpty()?polygonPaths.safeArea():
                        OverlayNGRobust.overlay(polygonPaths.safeArea(),needed,OverlayNG.INTERSECTION);
                if(polygonPaths.safeArea().isEmpty())unreachable.add(stock==null?polygon:OverlayNGRobust.overlay(polygon,stock,OverlayNG.INTERSECTION));
                // Contour explicitly appends every safe component's complete boundary.
                // Re-intersecting those dense rings cannot reveal an omitted component.
                else if(!settings.contour()&&!diagnosticSafe.isEmpty())unserved.addAll(LinesRasterRefinement.unvisitedComponents(diagnosticSafe,paths,cancellation));
                for(var supplement:polygonPaths.supplemented())if(preparedNeed==null||preparedNeed.intersects(supplement))supplemented.add(supplement);
            }
            if (paths.isEmpty()) {
                if(stock==null)failures++;
            } else {
                if (settings.connect()) {
                    // paint_connect tests the swept tool against the ORIGINAL polygon.
                    // Eroding here as well would subtract the radius twice.
                    if(settings.method()==NccMethod.SPIRAL) {
                        paths=SpiralConnector.connect(paths,polygon,polygonPaths.safeArea(),toolDiameter,settings.contour(),cancellation);
                    } else if(settings.method()==NccMethod.REGION_LINES && settings.contour()) {
                        var priorities=paths;
                        paths=connectSafePaths(paths,polygon,toolDiameter,factory,cancellation);
                        paths=RegionContourConnector.connect(paths,priorities,polygonPaths.safeArea(),toolDiameter,cancellation);
                        paths=connectSafePaths(paths,polygon,toolDiameter,factory,cancellation);
                    } else paths = settings.method().prefersSourceOrder()
                            ? connectOrderedPaths(paths,polygon,toolDiameter,factory,cancellation)
                            : connectSafePaths(paths, polygon, toolDiameter, factory, cancellation);
                }
                allPaths.addAll(paths);
                // Swept areas feed only the next Rest cutter. Buffering and unioning
                // thousands of paths otherwise wastes time and can trigger costly overlay repairs.
                if(computeFootprint)for (LineString path : paths) {
                    footprints.add(stock!=null?org.flatcam.cam.geometry.CutterSweep.stroke(path,toolDiameter/2,QUADRANT_SEGMENTS,cancellation):nccRest
                            ? GeosBufferOp.bufferOp(path,footprintRadius,new BufferParameters(16))
                            : path.buffer(footprintRadius, QUADRANT_SEGMENTS));
                }
            }
            progressWithinTool.accept((i + 1.0) / Math.max(1, polygons.size()));
        }
        Geometry geometry = allPaths.isEmpty()
                ? factory.createGeometryCollection() : factory.buildGeometry(new ArrayList<>(allPaths));
        Geometry footprint;
        if (stock==null && nccRest && !footprints.isEmpty()) {
            // GUI gen_clear_area_rest constructs an overlapping MultiPolygon
            // of swept paths and THEN buffers it by +1e-7. A preliminary union
            // changes residual ring starts, so the next cutter's Connect walks
            // differ even though the removed areas are topologically equal.
            List<Polygon> swept = new ArrayList<>();
            for (Geometry part : footprints) {
                cancellation.throwIfCancellationRequested();
                collectPolygons(part, swept);
            }
            footprint = GeosBufferOp.bufferOp(factory.createMultiPolygon(swept.toArray(Polygon[]::new)),
                    1e-7,new BufferParameters(16));
        } else {
            footprint = footprints.isEmpty() ? factory.createGeometryCollection() : OverlayNGRobust.union(footprints);
        }
        var diagnostics=diagnose ? new NccRegionDiagnostics(factory.buildGeometry(unreachable),
                factory.buildGeometry(supplemented),factory.buildGeometry(unserved)) : null;
        return new ToolClearResult(geometry, footprint, failures, diagnostics);
    }

    private static Geometry prepareBoundary(Geometry geometry, NccParameters params,
                                             CancellationToken cancellation) {
        // ToolNCC.apply_margin_to_bounding_box buffers even a zero margin.
        // Area/Geometry references buffer their members BEFORE unary_union;
        // buffering the whole collection gives equal areas but different ring
        // starts, which affect paint_connect's nearest endpoints.
        if (params.boundary() instanceof NccBoundary.Area
                || params.boundary() instanceof NccBoundary.ReferenceGeometry) {
            List<Geometry> buffered = new ArrayList<>();
            for (int i = 0; i < geometry.getNumGeometries(); i++) {
                cancellation.throwIfCancellationRequested();
                buffered.add(mitreBuffer(geometry.getGeometryN(i), params.margin()));
            }
            return NccCopperUnion.union(geometry.getFactory().createGeometryCollection(
                    buffered.toArray(Geometry[]::new)), cancellation);
        }
        cancellation.throwIfCancellationRequested();
        return mitreBuffer(geometry, params.margin());
    }

    private static Geometry mitreBuffer(Geometry geometry, double distance) {
        BufferParameters parameters = new BufferParameters(
                QUADRANT_SEGMENTS, BufferParameters.CAP_ROUND, BufferParameters.JOIN_MITRE, 5.0);
        // NCC's margin has the same GEOS near-parallel corner rules as its
        // erosion. Stock JTS collapses shallow convex corners differently.
        return GeosBufferOp.bufferOp(geometry, distance, parameters);
    }

    /**
     * Preserve small notches/necks when computing the cutter-center keep-in area, with GEOS 3.10.3's
     * buffer rules instead of JTS's own - see {@link GeosBufferOp}'s package for why and how, and
     * docs/cam/INVESTIGACAO_CAM.md for the measurements. The GEOS-faithful input simplifier (left at its
     * default tolerance here, unlike stock JTS buffering below) is what actually protects small
     * notches; it is not a separate "simplification off" workaround layered on top.
     */
    private static Geometry preciseRoundBuffer(Geometry geometry, double distance) {
        BufferParameters parameters = new BufferParameters(QUADRANT_SEGMENTS);
        return GeosBufferOp.bufferOp(geometry, distance, parameters);
    }

    private static PolygonPaths clearPolygon(Polygon polygon, double toolDiameter, NccToolSettings settings,SpiralClearing.Budget spiralBudget,
                                                  CancellationToken cancellation,boolean adaptive) {
        return switch (settings.method()) {
            case STANDARD -> new PolygonPaths(standardPaths(polygon, toolDiameter, settings, cancellation));
            case SEED -> new PolygonPaths(seedPaths(polygon, toolDiameter, settings, cancellation));
            case LINES -> linePaths(polygon, toolDiameter, settings, cancellation);
            case SPIRAL -> {
                var spiral=SpiralClearing.generate(polygon,toolDiameter,settings,spiralBudget,cancellation,adaptive);
                yield new PolygonPaths(spiral.paths(),spiral.centers(),List.of());
            }
            case REGION_LINES -> {
                var raster=linePaths(polygon,toolDiameter,settings,cancellation);
                var box=polygon.getEnvelopeInternal();
                double angle=settings.lineAngleDegrees()!=null?settings.lineAngleDegrees():box.getWidth()>=box.getHeight()?0:90;
                yield new PolygonPaths(RegionLinesPlanner.order(raster.paths(),raster.safeArea(),angle,
                        toolDiameter*(1-settings.overlapFraction()),cancellation),raster.safeArea(),raster.supplemented());
            }
            case COMBO -> {
                var raster = linePaths(polygon, toolDiameter, settings, cancellation);
                List<LineString> paths = raster.paths();
                if (paths.isEmpty()) {
                    paths = seedPaths(polygon, toolDiameter, settings, cancellation);
                }
                if (paths.isEmpty()) {
                    paths = standardPaths(polygon, toolDiameter, settings, cancellation);
                }
                yield new PolygonPaths(paths,raster.safeArea(),raster.supplemented());
            }
        };
    }

    /**
     * Inward-offset strategy: the legacy clear_polygon() method.
     *
     * <p>Each erosion pass uses {@link GeosBufferOp}, a local port of JTS's buffer algorithm
     * aligned to GEOS 3.10.3's offset-curve and input-simplification rules instead of JTS's own
     * (see that package's class docs and docs/cam/INVESTIGACAO_CAM.md). Successive JTS/GEOS erosions of the
     * same real board copper disagreed by as much as ~0.021 mm by the time Rest Machining's later,
     * smaller tools ran; on the public synthetic fixtures this port's own output matches a real GEOS
     * 3.10.3/3.13.1 oracle to within floating-point noise (~1e-14 mm), at every resolution and pass
     * tested. It is not a general buffer replacement: Standard's repeated erosion and the Seed/
     * Lines/Rest-Machining safe-area erosion use it via {@link #preciseRoundBuffer}.
     * GUI NCC Rest footprints also use it with the legacy default resolution 16,
     * as do NCC's mitred margins. ISO envelopes use resolution 64 and subsequent
     * copper offsets use 16, in distinct operations. Paint footprints retain
     * their independent policies.
     */
    private static List<LineString> standardPaths(Polygon polygon, double toolDiameter, NccToolSettings settings,
                                                   CancellationToken cancellation) {
        List<LineString> paths = new ArrayList<>();
        // Match clear_polygon's inward epsilon, avoiding exactly tangent/zero-width remnants.
        double radius = toolDiameter / 1.999999;
        double step = toolDiameter * (1.0 - settings.overlapFraction());
        BufferParameters parameters = new BufferParameters(QUADRANT_SEGMENTS);
        Geometry current = GeosBufferOp.bufferOp(polygon, -radius, parameters);
        Envelope envelope = polygon.getEnvelopeInternal();
        int maxPasses = (int) Math.ceil(Math.max(envelope.getWidth(), envelope.getHeight()) / step) + 4;
        for (int pass = 0; pass < maxPasses && current != null && !current.isEmpty(); pass++) {
            cancellation.throwIfCancellationRequested();
            collectBoundaryLines(current, paths);
            Geometry next = GeosBufferOp.bufferOp(current, -step, parameters);
            if(StandardCoverageRefinement.enabled())StandardCoverageRefinement.supplement(current,next,toolDiameter,step,paths,cancellation);
            if (next.isEmpty() || Math.abs(next.getArea() - current.getArea()) < 1e-14) {
                break;
            }
            current = next;
        }
        return paths;
    }

    /**
     * Expanding-ring strategy: the legacy clear_polygon2() method.
     *
     * <p>STABLE preserves the FX's {@link StableInteriorPoint} policy. PYTHON explicitly
     * selects the legacy representative-point scan line (shared by JTS/GEOS), whose
     * discontinuities are documented in docs/cam/INVESTIGACAO_CAM.md. No source rounding is applied.
     */
    private static List<LineString> seedPaths(Polygon polygon, double toolDiameter, NccToolSettings settings,
                                               CancellationToken cancellation) {
        List<LineString> paths = new ArrayList<>();
        double toolRadius = toolDiameter / 2.0;
        double step = toolDiameter * (1.0 - settings.overlapFraction());
        Geometry safeArea = preciseRoundBuffer(polygon, -toolRadius);
        if (safeArea.isEmpty()) {
            return paths;
        }
        Coordinate seed = settings.seedPolicy() == NccSeedPolicy.PYTHON
                ? safeArea.getInteriorPoint().getCoordinate()
                : StableInteriorPoint.find(safeArea, toolRadius * 0.01, cancellation);
        cancellation.throwIfCancellationRequested();
        if (seed == null) {
            return paths;
        }
        Envelope envelope = safeArea.getEnvelopeInternal();
        double farthest = Math.max(
                Math.max(seed.distance(new Coordinate(envelope.getMinX(), envelope.getMinY())),
                         seed.distance(new Coordinate(envelope.getMaxX(), envelope.getMinY()))),
                Math.max(seed.distance(new Coordinate(envelope.getMinX(), envelope.getMaxY())),
                         seed.distance(new Coordinate(envelope.getMaxX(), envelope.getMaxY()))));
        double radius = toolRadius * (1.0 - settings.overlapFraction());
        int maxPasses = (int) Math.ceil((farthest + step) / step) + 2;
        for (int pass = 0; pass < maxPasses; pass++, radius += step) {
            cancellation.throwIfCancellationRequested();
            Geometry ring = safeArea.getFactory().createPoint(seed)
                    .buffer(radius, QUADRANT_SEGMENTS).getBoundary().intersection(safeArea);
            if (!ring.isEmpty()) {
                collectLines(ring, paths);
            } else {
                // clear_polygon2 stops at the first ring outside the eroded area.
                // Do not jump across an empty annulus to disconnected remnants.
                break;
            }
        }
        if (settings.contour()) {
            collectBoundaryLines(safeArea, paths);
        }
        return paths;
    }

    /** Parallel raster strategy: the legacy clear_polygon3() method. */
    private static PolygonPaths linePaths(Polygon polygon, double toolDiameter, NccToolSettings settings,
                                               CancellationToken cancellation) {
        List<LineString> paths = new ArrayList<>();
        double toolRadius = toolDiameter / 1.99999999;
        double step = toolDiameter * (1.0 - settings.overlapFraction());
        Geometry safeArea = preciseRoundBuffer(polygon, -toolRadius);
        if (safeArea.isEmpty()) {
            return new PolygonPaths(paths,safeArea,List.of());
        }
        Envelope envelope = polygon.getEnvelopeInternal();
        GeometryFactory factory = polygon.getFactory();
        Geometry worldSafeArea = safeArea;
        AffineTransformation toWorld = null;
        if (settings.lineAngleDegrees() != null) {
            // Clip in scan coordinates, then return to the project's unchanged coordinate system.
            Coordinate pivot = envelope.centre();
            double angle = Math.toRadians(settings.lineAngleDegrees());
            var toScan = AffineTransformation.rotationInstance(-angle, pivot.x, pivot.y);
            toWorld = AffineTransformation.rotationInstance(angle, pivot.x, pivot.y);
            envelope = toScan.transform(polygon).getEnvelopeInternal();
            safeArea = toScan.transform(safeArea);
        }
        boolean horizontal=settings.lineAngleDegrees() != null || envelope.getWidth() >= envelope.getHeight();
        var clipper=new ScanLineClipper(safeArea);
        if (horizontal) {
            int row = 0;
            for (double y = envelope.getMaxY() - toolRadius;
                 y >= envelope.getMinY() + toolRadius; y -= step, row++) {
                cancellation.throwIfCancellationRequested();
                LineString line = factory.createLineString(new Coordinate[]{
                        new Coordinate(envelope.getMinX(), y), new Coordinate(envelope.getMaxX(), y)});
                List<LineString> rowLines = new ArrayList<>();
                collectLines(clipper.clip(line), rowLines);
                if ((row & 1) == 1) {
                    reverseAll(rowLines);
                }
                paths.addAll(rowLines);
            }
        } else {
            int column = 0;
            for (double x = envelope.getMinX() + toolRadius;
                 x <= envelope.getMaxX() - toolRadius; x += step, column++) {
                cancellation.throwIfCancellationRequested();
                LineString line = factory.createLineString(new Coordinate[]{
                        new Coordinate(x, envelope.getMaxY()), new Coordinate(x, envelope.getMinY())});
                List<LineString> columnLines = new ArrayList<>();
                collectLines(clipper.clip(line), columnLines);
                if ((column & 1) == 1) {
                    reverseAll(columnLines);
                }
                paths.addAll(columnLines);
            }
        }
        var supplemented=new ArrayList<Polygon>();
        // Combo keeps its Seed/Standard fallback when the entire raster is empty.
        if(!settings.contour() && (settings.method()!=NccMethod.COMBO || !paths.isEmpty())) {
            supplemented.addAll(LinesRasterRefinement.unvisitedComponents(safeArea,paths,cancellation));
            LinesRasterRefinement.supplement(paths,supplemented,horizontal,cancellation);
        }
        if (settings.contour()) {
            paths = LinesRasterRefinement.withoutContourOverlap(paths, safeArea.getBoundary(), cancellation);
        }
        if (toWorld != null) {
            for (int i = 0; i < paths.size(); i++) paths.set(i, (LineString) toWorld.transform(paths.get(i)));
            for (int i = 0; i < supplemented.size(); i++) supplemented.set(i,(Polygon)toWorld.transform(supplemented.get(i)));
        }
        if (settings.contour()) {
            collectBoundaryLines(worldSafeArea, paths);
        }
        return new PolygonPaths(paths,worldSafeArea,supplemented);
    }

    private static void reverseAll(List<LineString> lines) {
        for (int i = 0; i < lines.size(); i++) {
            lines.set(i, lines.get(i).reverse());
        }
    }

    /** Greedily orders paths and joins only connectors contained by the safe cutter-center area. */
    /**
     * camlib.py's {@code paint_connect}: joins disjoint paths that can be reached by a straight
     * tool travel without lifting, to cut down on lifts. Python buffers each candidate connecting
     * segment by the tool's own radius before testing it against the safe area - a bare centerline
     * can be fully inside while the tool sweeping along it would still clip the boundary - and
     * refuses a connection longer than {@code 10 * toolDiameter} ({@code max_walk}'s default) even
     * when the swept connector is safe, so joining does not turn into one long meandering travel
     * across an otherwise-fine area.
     */
    static List<LineString> connectSafePaths(List<LineString> source, Geometry safeArea,
                                             double toolDiameter, GeometryFactory factory,
                                             CancellationToken cancellation) {
        if (source.size() < 2 || safeArea == null || safeArea.isEmpty()) {
            return source;
        }
        double maxWalk = 10 * toolDiameter;
        // Fetch each read-only path's coordinate array once. Some sequence
        // implementations materialize it; the default array sequence returns its array.
        List<Coordinate[]> remaining = new ArrayList<>(source.size());
        for (LineString path : source) {
            cancellation.throwIfCancellationRequested();
            remaining.add(path.getCoordinates());
        }
        // contains is the converse of within (not covers). Reuse the area's
        // point/segment indexes while preserving the full swept-tool test.
        var preparedArea = PreparedGeometryFactory.prepare(safeArea);
        List<LineString> connected = new ArrayList<>();
        List<Coordinate> current = new ArrayList<>();
        // Legacy paint_connect starts at the path nearest (0,0), preserving its
        // direction even when its last endpoint was nearest.
        int firstIndex = 0;
        double firstDistance = Double.POSITIVE_INFINITY;
        Coordinate origin = new Coordinate(0, 0);
        for (int i = 0; i < remaining.size(); i++) {
            cancellation.throwIfCancellationRequested();
            Coordinate[] points = remaining.get(i);
            double distance = Math.min(points[0].distance(origin), points[points.length - 1].distance(origin));
            if (distance < firstDistance) { firstIndex = i; firstDistance = distance; }
        }
        Coordinate[] first = remaining.remove(firstIndex);
        addCoordinates(current, first, false);

        while (!remaining.isEmpty()) {
            cancellation.throwIfCancellationRequested();
            Coordinate end = current.get(current.size() - 1);
            int bestIndex = 0;
            boolean reverse = false;
            double bestDistance = Double.POSITIVE_INFINITY;
            for (int i = 0; i < remaining.size(); i++) {
                Coordinate[] coordinates = remaining.get(i);
                double toStart = end.distance(coordinates[0]);
                double toEnd = end.distance(coordinates[coordinates.length - 1]);
                if (toStart < bestDistance) {
                    bestDistance = toStart;
                    bestIndex = i;
                    reverse = false;
                }
                if (toEnd < bestDistance) {
                    bestDistance = toEnd;
                    bestIndex = i;
                    reverse = true;
                }
            }
            Coordinate[] coordinates = remaining.remove(bestIndex);
            if (reverse) {
                coordinates = reversed(coordinates);
            }
            boolean walkable = bestDistance < maxWalk
                    && preparedArea.contains(factory.createLineString(new Coordinate[]{end, coordinates[0]})
                            .buffer(toolDiameter / 2.0, QUADRANT_SEGMENTS));
            if (walkable) {
                addCoordinates(current, coordinates, true);
            } else {
                connected.add(factory.createLineString(current.toArray(new Coordinate[0])));
                current = new ArrayList<>();
                addCoordinates(current, coordinates, false);
            }
        }
        if (current.size() >= 2) {
            connected.add(factory.createLineString(current.toArray(new Coordinate[0])));
        }
        return connected;
    }

    /** Preserve the cell plan. The legacy global nearest-path search would undo it. */
    static List<LineString> connectOrderedPaths(List<LineString> paths,Geometry area,double diameter,GeometryFactory factory,CancellationToken token) {
        if(paths.size()<2)return paths;
        var prepared=PreparedGeometryFactory.prepare(area);var result=new ArrayList<LineString>();var current=new ArrayList<Coordinate>();
        for(var path:paths) {
            token.throwIfCancellationRequested();var points=path.getCoordinates();
            if(!current.isEmpty()) {
                var end=current.get(current.size()-1);
                boolean safe=end.distance(points[0])<10*diameter && prepared.contains(
                        factory.createLineString(new Coordinate[]{end,points[0]}).buffer(diameter/2,QUADRANT_SEGMENTS));
                if(!safe){result.add(factory.createLineString(current.toArray(Coordinate[]::new)));current.clear();}
            }
            addCoordinates(current,points,true);
        }
        if(!current.isEmpty())result.add(factory.createLineString(current.toArray(Coordinate[]::new)));return result;
    }

    private static void addCoordinates(List<Coordinate> target, Coordinate[] coordinates, boolean skipDuplicateFirst) {
        int start = skipDuplicateFirst && !target.isEmpty()
                && target.get(target.size() - 1).equals2D(coordinates[0]) ? 1 : 0;
        for (int i = start; i < coordinates.length; i++) {
            target.add(new Coordinate(coordinates[i]));
        }
    }

    private static Coordinate[] reversed(Coordinate[] source) {
        Coordinate[] reversed = new Coordinate[source.length];
        for (int i = 0; i < source.length; i++) {
            reversed[i] = new Coordinate(source[source.length - 1 - i]);
        }
        return reversed;
    }

    private static void collectPolygons(Geometry geometry, List<Polygon> target) {
        if (geometry instanceof Polygon polygon) {
            if (!polygon.isEmpty()) {
                target.add(polygon);
            }
        } else if (geometry instanceof MultiPolygon || geometry instanceof GeometryCollection) {
            for (int i = 0; i < geometry.getNumGeometries(); i++) {
                collectPolygons(geometry.getGeometryN(i), target);
            }
        }
    }

    private static void collectBoundaryLines(Geometry geometry, List<LineString> target) {
        if (geometry instanceof Polygon polygon) {
            target.add(polygon.getFactory().createLineString(polygon.getExteriorRing().getCoordinateSequence()));
            for (int i = 0; i < polygon.getNumInteriorRing(); i++) {
                target.add(polygon.getFactory().createLineString(polygon.getInteriorRingN(i).getCoordinateSequence()));
            }
        } else {
            for (int i = 0; i < geometry.getNumGeometries(); i++) {
                collectBoundaryLines(geometry.getGeometryN(i), target);
            }
        }
    }

    /** Python's Climb mode reverses envelope exteriors, leaving hole rings as generated. */
    private static void collectIsoBoundaryLines(Geometry geometry, NccMillingType millingType,
                                                List<LineString> target) {
        if (geometry instanceof Polygon polygon) {
            LineString exterior = polygon.getFactory().createLineString(
                    polygon.getExteriorRing().getCoordinateSequence());
            target.add(millingType == NccMillingType.CLIMB ? (LineString) exterior.reverse() : exterior);
            for (int i = 0; i < polygon.getNumInteriorRing(); i++) {
                target.add(polygon.getFactory().createLineString(
                        polygon.getInteriorRingN(i).getCoordinateSequence()));
            }
        } else if (geometry instanceof MultiPolygon || geometry instanceof GeometryCollection) {
            for (int i = 0; i < geometry.getNumGeometries(); i++) {
                collectIsoBoundaryLines(geometry.getGeometryN(i), millingType, target);
            }
        }
    }

    private static void collectLines(Geometry geometry, List<LineString> target) {
        if (geometry instanceof LineString line) {
            if (!line.isEmpty() && line.getNumPoints() >= 2) {
                target.add(line);
            }
        } else if (geometry instanceof MultiLineString || geometry instanceof GeometryCollection) {
            for (int i = 0; i < geometry.getNumGeometries(); i++) {
                collectLines(geometry.getGeometryN(i), target);
            }
        }
    }

    /**
     * Unions several (possibly already multi-part) geometries into one flat
     * result. Flattens to individual parts first - passing a list containing
     * ONE already-multi-part Geometry straight to buildGeometry would wrap it
     * one level too deep instead of returning it as-is.
     */
    private static Geometry unionGeometries(GeometryFactory factory, List<Geometry> parts) {
        List<Geometry> flat = new ArrayList<>();
        for (Geometry part : parts) {
            for (int i = 0; i < part.getNumGeometries(); i++) {
                flat.add(part.getGeometryN(i));
            }
        }
        return flat.isEmpty() ? factory.createGeometryCollection() : factory.buildGeometry(flat);
    }
}

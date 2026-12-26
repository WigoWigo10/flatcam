package org.flatcam.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.flatcam.cam.cutout.GapPattern;
import org.flatcam.cam.isolation.IsolationType;
import org.flatcam.cam.ncc.NccBoundary;
import org.flatcam.cam.ncc.NccMethod;
import org.flatcam.cam.tcl.TclException;
import org.flatcam.cam.tcl.TclInterpreter;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;

class TclFlatcamCommandsTest {

    private static final GeometryFactory FACTORY = new GeometryFactory();

    /** A minimal in-memory stand-in for the live FX session, mirroring MainWindow's own bookkeeping closely enough for these tests. */
    private static final class FakeHost implements TclFlatcamHost {
        record IsolateCall(String source, String outname, double dia, int passes, double overlapFraction, IsolationType type) {
        }
        record CutoutCall(String source, String outname, double dia, double margin, double gapSize, GapPattern gaps) {
        }
        record NccCall(String source, String outname, List<Double> tools, double overlapFraction, double margin,
                       NccMethod method, boolean connect, boolean contour, boolean rest, NccBoundary boundary) {
        }
        record CncjobCall(String source, String outname, double dia, double zCut, double zMove,
                          double feedrate, double feedrateZ, double feedrateRapid) {
        }

        final List<String> openedGerbers = new ArrayList<>();
        final List<String> openedExcellons = new ArrayList<>();
        final Map<String, double[]> bounds = new LinkedHashMap<>();
        final Map<String, Kind> kinds = new LinkedHashMap<>();
        final Map<String, Geometry> geometries = new LinkedHashMap<>();
        final Map<String, String> gcodeByName = new LinkedHashMap<>();
        final List<String> order = new ArrayList<>();
        final List<IsolateCall> isolateCalls = new ArrayList<>();
        final List<CutoutCall> cutoutCalls = new ArrayList<>();
        final List<NccCall> nccCalls = new ArrayList<>();
        final List<CncjobCall> cncjobCalls = new ArrayList<>();
        final List<Path> writtenFiles = new ArrayList<>();
        final List<Path> openedProjects = new ArrayList<>();
        final List<Path> savedProjects = new ArrayList<>();
        List<String> plottedNames;
        boolean plotVisible;
        int plotCalls;
        String activeName;
        final List<TclTransformRequest> transforms = new ArrayList<>();
        String transformedName;
        record JoinCall(Kind kind, String outname, List<String> names) { }
        final List<JoinCall> joins = new ArrayList<>();
        record ExcellonExport(String name, Path file) { }
        final List<ExcellonExport> excellonExports = new ArrayList<>();
        final List<ExcellonExport> gerberExports = new ArrayList<>();
        record SvgExport(String name, Path file, double factor) { }
        final List<SvgExport> svgExports = new ArrayList<>();
        final List<String> writtenContents = new ArrayList<>();
        boolean deletedAll;
        boolean failWrite;
        String nextOpenFails;

        @Override public void openProject(Path file) throws IOException {
            if (file.toString().equals(nextOpenFails)) throw new IOException("boom");
            openedProjects.add(file);
        }

        @Override public void saveProject(Path file) throws IOException {
            if (failWrite) throw new IOException("disk full");
            savedProjects.add(file);
        }

        @Override public void plotObjects(List<String> names, boolean visible) {
            plottedNames = names; plotVisible = visible; plotCalls++;
        }

        @Override public void setActive(String name) { activeName = name; }

        @Override public void exportExcellon(String name, Path outputFile) throws IOException {
            if (failWrite) throw new IOException("disk full");
            excellonExports.add(new ExcellonExport(name, outputFile));
        }

        @Override public void exportGerber(String name, Path outputFile) throws IOException {
            if (failWrite) throw new IOException("disk full");
            gerberExports.add(new ExcellonExport(name, outputFile));
        }

        @Override public void exportSvg(String name, Path outputFile, double factor) throws IOException {
            if (failWrite) throw new IOException("disk full");
            svgExports.add(new SvgExport(name, outputFile, factor));
        }

        @Override public String join(Kind kind, String outname, List<String> names) {
            joins.add(new JoinCall(kind, outname, names));
            String actual = order.contains(outname) ? outname + "_2" : outname;
            order.add(actual); return actual;
        }

        @Override public void transform(String name, TclTransformRequest request) {
            transformedName = name;
            transforms.add(request);
        }

        @Override
        public String openGerber(Path file, String outname) throws IOException {
            if (file.toString().equals(nextOpenFails)) {
                throw new IOException("boom");
            }
            openedGerbers.add(outname);
            order.add(outname);
            kinds.put(outname, Kind.GERBER);
            return outname;
        }

        @Override
        public String openExcellon(Path file, String outname) throws IOException {
            openedExcellons.add(outname);
            order.add(outname);
            kinds.put(outname, Kind.EXCELLON);
            return outname;
        }

        @Override
        public List<String> objectNames() {
            return List.copyOf(order);
        }

        @Override
        public Optional<ObjectRef> find(String name) {
            return order.contains(name)
                    ? Optional.of(new ObjectRef(kinds.getOrDefault(name, Kind.GERBER), name))
                    : Optional.empty();
        }

        @Override
        public void delete(String name) {
            order.remove(name);
        }

        @Override
        public void deleteAll() {
            deletedAll = true;
            order.clear();
        }

        @Override
        public Optional<double[]> boundsOf(String name) {
            return Optional.ofNullable(bounds.get(name));
        }

        @Override
        public String newEmptyGeometry(String name) {
            order.add(name);
            return name;
        }

        @Override
        public String newBoundingBoxGeometry(String sourceName, String outname, double margin, boolean rounded) {
            order.add(outname);
            return outname;
        }

        @Override
        public Optional<Kind> kindOf(String name) {
            return Optional.ofNullable(kinds.get(name));
        }

        @Override
        public Optional<Geometry> geometryOf(String name) {
            return Optional.ofNullable(geometries.get(name));
        }

        @Override
        public String isolate(String sourceName, String outname, double toolDiameter, int passes,
                              double overlapFraction, IsolationType type) throws TclException {
            if (kinds.get(sourceName) != Kind.GERBER) {
                throw new TclException("Expected a Gerber object, got: " + sourceName);
            }
            isolateCalls.add(new IsolateCall(sourceName, outname, toolDiameter, passes, overlapFraction, type));
            order.add(outname);
            kinds.put(outname, Kind.GEOMETRY);
            return outname;
        }

        @Override
        public String cutoutRectangular(String sourceName, String outname, double toolDiameter, double margin,
                                        double gapSize, GapPattern gaps) throws TclException {
            if (!order.contains(sourceName)) {
                throw new TclException("Could not retrieve object: " + sourceName);
            }
            cutoutCalls.add(new CutoutCall(sourceName, outname, toolDiameter, margin, gapSize, gaps));
            order.add(outname);
            kinds.put(outname, Kind.GEOMETRY);
            return outname;
        }

        @Override
        public String nccClear(String sourceName, String outname, List<Double> toolDiameters, double overlapFraction,
                               double margin, NccMethod method, boolean connect, boolean contour, boolean rest,
                               NccBoundary boundary) throws TclException {
            if (!order.contains(sourceName)) {
                throw new TclException("Could not retrieve object: " + sourceName);
            }
            nccCalls.add(new NccCall(sourceName, outname, toolDiameters, overlapFraction, margin, method,
                    connect, contour, rest, boundary));
            order.add(outname);
            kinds.put(outname, Kind.GEOMETRY);
            return outname;
        }

        @Override
        public String cncjob(String sourceName, String outname, double toolDiameter, double zCut, double zMove,
                             double feedrate, double feedrateZ, double feedrateRapid) throws TclException {
            if (!order.contains(sourceName)) {
                throw new TclException("Object not found: " + sourceName);
            }
            cncjobCalls.add(new CncjobCall(sourceName, outname, toolDiameter, zCut, zMove, feedrate, feedrateZ, feedrateRapid));
            order.add(outname);
            kinds.put(outname, Kind.CNC_JOB);
            gcodeByName.put(outname, "G21\nG1 X0 Y0\nM30\n");
            return outname;
        }

        final List<TclDrillRequest> drillCalls = new ArrayList<>();
        org.json.JSONObject database;
        String databasePath = "unset";

        @Override
        public org.json.JSONObject toolsDatabase(String path) throws TclException {
            databasePath = path;
            if (database == null) throw new TclException("No Tools Database was opened yet; pass -dbpath <file>.");
            return database;
        }

        @Override
        public String drillcncjob(String sourceName, String outname, TclDrillRequest request) throws TclException {
            if (!order.contains(sourceName)) throw new TclException("Object not found: " + sourceName);
            drillCalls.add(request);
            order.add(outname);
            kinds.put(outname, Kind.CNC_JOB);
            return outname;
        }

        @Override
        public String exportGcode(String cncJobName, String preamble, String postamble) throws TclException {
            String gcode = gcodeByName.get(cncJobName);
            if (gcode == null) {
                throw new TclException("Expected CNCjob, got: " + cncJobName);
            }
            return preamble + gcode + postamble;
        }

        @Override
        public void writeGcode(String cncJobName, Path outputFile, String preamble, String postamble)
                throws TclException, IOException {
            String gcode = gcodeByName.get(cncJobName);
            if (gcode == null) {
                throw new TclException("Could not retrieve object: " + cncJobName);
            }
            if (failWrite) {
                throw new IOException("disk full");
            }
            writtenFiles.add(outputFile);
            writtenContents.add(preamble + gcode + postamble);
        }

        record DrawingCall(Path file, boolean dxf, boolean gerber, String outname) { }
        final Map<String, Geometry> primitives = new LinkedHashMap<>();
        final List<DrawingCall> drawings = new ArrayList<>();
        final List<String> gcodeFiles = new ArrayList<>();

        @Override
        public void addPrimitive(String geometryName, Geometry shape) {
            primitives.put(geometryName + "#" + primitives.size(), shape);
        }

        @Override
        public String openDrawing(Path file, boolean dxf, boolean asGerber, String outname) {
            drawings.add(new DrawingCall(file, dxf, asGerber, outname));
            return outname;
        }

        @Override
        public String openGcode(Path file, String outname) {
            gcodeFiles.add(file + "->" + outname);
            return outname;
        }
    }

    private static TclInterpreter withCommands(FakeHost host) {
        TclInterpreter interpreter = new TclInterpreter();
        new TclFlatcamCommands(host).registerOn(interpreter);
        return interpreter;
    }

    @Test
    void openGerberDefaultsOutnameToTheFileNameWithoutItsPath() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber C:/boards/test.gbr");
        assertEquals(List.of("test.gbr"), host.openedGerbers);
    }

    @Test
    void openGerberHonorsAnExplicitOutname() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber test.gbr -outname gerber_file");
        assertEquals(List.of("gerber_file"), host.openedGerbers);
    }

    @Test
    void openGerberWrapsAnIoFailureAsATclException() {
        FakeHost host = new FakeHost();
        host.nextOpenFails = "missing.gbr";
        TclInterpreter interpreter = withCommands(host);
        assertThrows(TclException.class, () -> interpreter.eval("open_gerber missing.gbr"));
    }

    @Test
    void openExcellonDefaultsOutnameFromTheFilename() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_excellon D:\\\\boards\\\\test.drl");
        assertEquals(List.of("test.drl"), host.openedExcellons);
    }

    @Test
    void newGeometryDefaultsToNewGeoWhenNoNameIsGiven() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("new_geometry");
        assertEquals(List.of("new_geo"), host.order);
        interpreter.eval("new_geometry my_geo");
        assertEquals(List.of("new_geo", "my_geo"), host.order);
    }

    @Test
    void getNamesListsEveryObjectOnePerLine() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber a.gbr");
        interpreter.eval("open_excellon b.drl");
        assertEquals("a.gbr\nb.drl", interpreter.eval("get_names"));
    }

    @Test
    void deleteWithANameRemovesOnlyThatObject() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber a.gbr");
        interpreter.eval("open_gerber b.gbr");
        interpreter.eval("delete a.gbr");
        assertEquals(List.of("b.gbr"), host.order);
        assertFalse(host.deletedAll);
    }

    @Test
    void deleteWithNoNameDeletesEverything() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber a.gbr");
        interpreter.eval("delete");
        assertTrue(host.deletedAll);
        assertTrue(host.order.isEmpty());
    }

    @Test
    void delAliasBehavesLikeDelete() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber a.gbr");
        interpreter.eval("del a.gbr");
        assertTrue(host.order.isEmpty());
    }

    @Test
    void bboxDefaultsOutnameAndMarginAndRegistersTheNewGeometry() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber source.gbr");
        interpreter.eval("bbox source.gbr");
        assertEquals(List.of("source.gbr", "source.gbr_bbox"), host.order);
    }

    @Test
    void bboxHonorsAnExplicitOutname() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber source.gbr");
        interpreter.eval("bbox source.gbr -outname my_box -margin 2");
        assertTrue(host.order.contains("my_box"));
    }

    @Test
    void boundsReturnsOneLinePerCommaSeparatedObject() throws TclException {
        FakeHost host = new FakeHost();
        host.bounds.put("a.gbr", new double[]{0, 0, 10, 10});
        host.bounds.put("b.drl", new double[]{1, 1, 5, 5});
        TclInterpreter interpreter = withCommands(host);
        assertEquals("0.0 0.0 10.0 10.0\n1.0 1.0 5.0 5.0", interpreter.eval("bounds a.gbr,b.drl"));
    }

    @Test
    void boundsRaisesAnErrorForAnUnknownObject() {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        assertThrows(TclException.class, () -> interpreter.eval("bounds nope"));
    }

    @Test
    void unknownOptionIsRejectedWithATclException() {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        assertThrows(TclException.class, () -> interpreter.eval("open_gerber a.gbr -bogus x"));
    }

    @Test
    void isolateRequiresDiaAndDefaultsPassesAndOutname() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber margin.gbr");
        interpreter.eval("isolate margin.gbr -dia 3");
        assertEquals(1, host.isolateCalls.size());
        var call = host.isolateCalls.get(0);
        assertEquals("margin.gbr", call.source());
        assertEquals("margin.gbr_iso", call.outname());
        assertEquals(3.0, call.dia(), 1e-9);
        assertEquals(1, call.passes());
        assertEquals(0.0, call.overlapFraction(), 1e-9);
        assertEquals(IsolationType.BOTH, call.type());
    }

    @Test
    void isolateConvertsOverlapPercentAndMapsIsoType() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber margin.gbr");
        interpreter.eval("isolate margin.gbr -dia 0.1 -passes 2 -overlap 25 -iso_type 0 -outname out_geo");
        var call = host.isolateCalls.get(0);
        assertEquals("out_geo", call.outname());
        assertEquals(2, call.passes());
        assertEquals(0.25, call.overlapFraction(), 1e-9);
        assertEquals(IsolationType.EXTERIOR, call.type());
    }

    @Test
    void isolateRejectsANonGerberSource() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        host.order.add("some_geo");
        host.kinds.put("some_geo", TclFlatcamHost.Kind.GEOMETRY);
        assertThrows(TclException.class, () -> interpreter.eval("isolate some_geo -dia 0.1"));
    }

    @Test
    void isolateWithoutDiaIsRejected() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber margin.gbr");
        assertThrows(TclException.class, () -> interpreter.eval("isolate margin.gbr"));
    }

    @Test
    void cutoutDefaultsMarginAndGapsAndOutname() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber new_geo.gbr");
        interpreter.eval("cutout new_geo.gbr -dia 1.2 -gapsize 3");
        var call = host.cutoutCalls.get(0);
        assertEquals("new_geo.gbr_cutout", call.outname());
        assertEquals(1.2, call.dia(), 1e-9);
        assertEquals(0.0, call.margin(), 1e-9);
        assertEquals(GapPattern.FOUR, call.gaps());
    }

    @Test
    void cutoutMapsGapsTbAndLr() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber a.gbr");
        interpreter.eval("cutout a.gbr -dia 1 -gapsize 1 -gaps tb -outname cut_tb");
        interpreter.eval("cutout a.gbr -dia 1 -gapsize 1 -gaps lr -outname cut_lr");
        assertEquals(GapPattern.TB, host.cutoutCalls.get(0).gaps());
        assertEquals(GapPattern.LR, host.cutoutCalls.get(1).gaps());
    }

    @Test
    void cutoutRejectsAnInvalidGapsValue() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber a.gbr");
        assertThrows(TclException.class, () -> interpreter.eval("cutout a.gbr -dia 1 -gapsize 1 -gaps bogus"));
    }

    @Test
    void nccRequiresEitherAllOrBoxButNotBoth() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber a.gbr");
        assertThrows(TclException.class, () -> interpreter.eval("ncc a.gbr -tooldia 0.3"));
        assertThrows(TclException.class, () ->
                interpreter.eval("ncc a.gbr -tooldia 0.3 -all -box a.gbr"));
    }

    @Test
    void nccWithAllUsesItselfBoundaryAndParsesToolList() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber a.gbr");
        interpreter.eval("ncc a.gbr -tooldia 0.3,1.0 -overlap 10 -margin 1.0 -method standard -all");
        var call = host.nccCalls.get(0);
        assertEquals(List.of(0.3, 1.0), call.tools());
        assertEquals(0.1, call.overlapFraction(), 1e-9);
        assertEquals(1.0, call.margin(), 1e-9);
        assertEquals(NccMethod.STANDARD, call.method());
        assertTrue(call.boundary() instanceof NccBoundary.Itself);
        assertEquals("a.gbr_ncc_rm", call.outname());
    }

    @Test
    void nccWithBoxOnAGerberUsesReferenceGerberBoundary() throws TclException {
        FakeHost host = new FakeHost();
        Geometry reference = FACTORY.toGeometry(new Envelope(0, 10, 0, 10));
        host.geometries.put("ref.gbr", reference);
        host.kinds.put("ref.gbr", TclFlatcamHost.Kind.GERBER);
        host.order.add("ref.gbr");
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber a.gbr");
        interpreter.eval("ncc a.gbr -tooldia 0.3 -box ref.gbr -rest 1");
        var call = host.nccCalls.get(0);
        assertTrue(call.boundary() instanceof NccBoundary.ReferenceGerber);
        assertTrue(call.rest());
        assertEquals("a.gbr_ncc", call.outname());
    }

    @Test
    void nccWithBoxOnAGeometryUsesReferenceGeometryBoundary() throws TclException {
        FakeHost host = new FakeHost();
        Geometry reference = FACTORY.toGeometry(new Envelope(0, 10, 0, 10));
        host.geometries.put("ref_geo", reference);
        host.kinds.put("ref_geo", TclFlatcamHost.Kind.GEOMETRY);
        host.order.add("ref_geo");
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber a.gbr");
        interpreter.eval("ncc a.gbr -tooldia 0.3 -box ref_geo");
        assertTrue(host.nccCalls.get(0).boundary() instanceof NccBoundary.ReferenceGeometry);
    }

    @Test
    void nccRejectsAnUnknownMethod() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_gerber a.gbr");
        assertThrows(TclException.class, () -> interpreter.eval("ncc a.gbr -tooldia 0.3 -all -method lines"));
    }

    @Test
    void cncjobDefaultsFeedrateZToFeedrateAndFeedrateRapidToZero() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        host.order.add("geo");
        interpreter.eval("cncjob geo -dia 0.5 -z_cut -1.7 -z_move 2 -feedrate 120");
        var call = host.cncjobCalls.get(0);
        assertEquals("geo_cnc", call.outname());
        assertEquals(120.0, call.feedrateZ(), 1e-9);
        assertEquals(0.0, call.feedrateRapid(), 1e-9);
    }

    private static org.json.JSONObject toolDatabase() {
        return new org.json.JSONObject("""
                {"1":{"name":"V30","tooldia":0.2,"data":{"tool_target":1,"cutz":-0.1,"travelz":3,
                "feedrate":150,"feedrate_z":40,"feedrate_rapid":900}},
                "2":{"name":"Drill 0.8","tooldia":0.8,"data":{"tool_target":2,"tools_drill_cutz":-1.8,
                "tools_drill_travelz":4,"tools_drill_feedrate_z":70,"tools_drill_spindlespeed":12000,
                "tools_drill_multidepth":true,"tools_drill_depthperpass":0.6,"tools_drill_dwell":true,
                "tools_drill_dwelltime":0.5}},
                "3":{"name":"Twin","tooldia":0.5,"data":{"tool_target":1}},
                "4":{"name":"Twin","tooldia":0.6,"data":{"tool_target":1}}}
                """);
    }

    @Test
    void cncjobFillsLeftOutOptionsFromANamedToolsDatabaseEntry() throws TclException {
        FakeHost host = new FakeHost();
        host.database = toolDatabase();
        TclInterpreter interpreter = withCommands(host);
        host.order.add("geo");
        interpreter.eval("cncjob geo -tooldb V30 -feedrate 99");
        var call = host.cncjobCalls.get(0);
        assertEquals(0.2, call.dia(), 1e-9);
        assertEquals(-0.1, call.zCut(), 1e-9);
        assertEquals(3.0, call.zMove(), 1e-9);
        assertEquals(99.0, call.feedrate(), 1e-9);
        assertEquals(40.0, call.feedrateZ(), 1e-9);
        assertEquals(900.0, call.feedrateRapid(), 1e-9);
        assertNull(host.databasePath);
        interpreter.eval("cncjob geo -tooldb V30 -dbpath tools.FlatDB -outname second");
        assertEquals("tools.FlatDB", host.databasePath);
        // Drill entries are not milling tools, duplicates are ambiguous and a missing name is an error.
        assertThrows(TclException.class, () -> interpreter.eval("cncjob geo -tooldb {Drill 0.8}"));
        assertThrows(TclException.class, () -> interpreter.eval("cncjob geo -tooldb Twin"));
        assertThrows(TclException.class, () -> interpreter.eval("cncjob geo -tooldb Missing"));
        host.database = null;
        assertThrows(TclException.class, () -> interpreter.eval("cncjob geo -tooldb V30"));
    }

    @Test
    void drillcncjobFillsLeftOutOptionsFromANamedDrillEntry() throws TclException {
        FakeHost host = new FakeHost();
        host.database = toolDatabase();
        TclInterpreter interpreter = withCommands(host);
        host.order.add("drills");
        interpreter.eval("drillcncjob drills -tooldb {Drill 0.8} -travelz 5");
        var request = host.drillCalls.get(0);
        assertEquals(1.8, request.drillDepth(), 1e-9);
        assertEquals(5.0, request.travelZ(), 1e-9);
        assertEquals(70.0, request.feedRateZ(), 1e-9);
        assertEquals(12000, request.spindleSpeed());
        assertTrue(request.multiDepth());
        assertEquals(0.6, request.depthPerPass(), 1e-9);
        assertTrue(request.dwell());
        assertEquals(0.5, request.dwellSeconds(), 1e-9);
        assertThrows(TclException.class, () -> interpreter.eval("drillcncjob drills -tooldb V30"));
    }

    @Test
    void cncjobMissingRequiredFlagIsRejected() {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        host.order.add("geo");
        assertThrows(TclException.class, () -> interpreter.eval("cncjob geo -dia 0.5"));
    }

    @Test
    void exportGcodeReturnsTheGcodeTextWithPreambleAndPostamble() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        host.order.add("geo");
        interpreter.eval("cncjob geo -dia 0.5 -z_cut -1 -z_move 2 -feedrate 100");
        String result = interpreter.eval("export_gcode geo_cnc -preamble PRE -postamble POST");
        assertTrue(result.startsWith("PRE"));
        assertTrue(result.endsWith("POST"));
    }

    @Test
    void exportGcodeRejectsANonCncJobName() {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        assertThrows(TclException.class, () -> interpreter.eval("export_gcode nope"));
    }

    @Test
    void writeGcodeSavesToTheGivenFile() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        host.order.add("geo");
        interpreter.eval("cncjob geo -dia 0.5 -z_cut -1 -z_move 2 -feedrate 100");
        interpreter.eval("write_gcode geo_cnc out.gcode -preamble PRE");
        assertEquals(List.of(Path.of("out.gcode")), host.writtenFiles);
        assertTrue(host.writtenContents.get(0).startsWith("PRE"));
    }

    @Test
    void writeGcodeWrapsAnIoFailureAsATclException() throws TclException {
        FakeHost host = new FakeHost();
        host.failWrite = true;
        TclInterpreter interpreter = withCommands(host);
        host.order.add("geo");
        interpreter.eval("cncjob geo -dia 0.5 -z_cut -1 -z_move 2 -feedrate 100");
        assertThrows(TclException.class, () -> interpreter.eval("write_gcode geo_cnc out.gcode"));
    }

    @Test void opensQuotedProjectPathsAndReportsIoFailures() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        assertEquals("", interp.eval("open_project {folder with spaces/project.fcnproj}"));
        assertEquals(List.of(Path.of("folder with spaces/project.fcnproj")), host.openedProjects);
        host.nextOpenFails = "missing";
        assertTrue(assertThrows(TclException.class, () -> interp.eval("open_project missing")).getMessage().contains("boom"));
        for (String script : List.of("open_project", "open_project a b", "open_project a -plot true"))
            assertThrows(TclException.class, () -> interp.eval(script));
        assertEquals(1, host.openedProjects.size());
    }

    @Test void offsetsAcceptBothLegacyPositionalsAndNamedAxes() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        interp.eval("offset {board name} 1.2 -0.3");
        assertEquals("board name", host.transformedName);
        assertEquals(1.2, host.transforms.getLast().x()); assertEquals(-0.3, host.transforms.getLast().y());
        interp.eval("offset board -y -2");
        assertEquals(0, host.transforms.getLast().x()); assertEquals(-2, host.transforms.getLast().y());
        interp.eval("offset board"); assertEquals(0, host.transforms.getLast().x());
        assertThrows(TclException.class, () -> interp.eval("offset board 1 -x 2"));
    }

    @Test void scaleDefaultsToCenterAndSupportsUniformFactorPrecedence() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        interp.eval("scale board 2 -x 7 -y 9");
        var request = host.transforms.getLast();
        assertEquals(TclTransformRequest.Reference.CENTER, request.reference());
        var result = request.resolve(new Envelope(10, 20, 30, 50), null).apply(new org.locationtech.jts.geom.Coordinate(10, 30));
        assertEquals(5, result.x); assertEquals(20, result.y);
        assertEquals(2, request.x()); assertEquals(2, request.y());
    }

    @Test void scaleSupportsIndependentAxesWithoutCollapsingAnOmittedAxis() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        interp.eval("scale board -x -2 -origin origin");
        var request = host.transforms.getLast(); assertEquals(-2, request.x()); assertEquals(1, request.y());
        interp.eval("scale board -y 3 -origin min_bounds");
        request = host.transforms.getLast(); assertEquals(1, request.x()); assertEquals(3, request.y());
        assertEquals(TclTransformRequest.Reference.MIN_BOUNDS, request.reference());
        interp.eval("scale board 2 -origin {(3.0, 2.1)}");
        assertEquals(3, host.transforms.getLast().pivotX()); assertEquals(2.1, host.transforms.getLast().pivotY());
    }

    @Test void mirrorUsesPythonAxisConventionAndBoxTakesPrecedence() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        interp.eval("mirror board -axis X -origin 3,4");
        var result = host.transforms.getLast().resolve(null, null).apply(new org.locationtech.jts.geom.Coordinate(7, 8));
        assertEquals(7, result.x); assertEquals(0, result.y);
        interp.eval("mirror board -box reference -origin ignored");
        var request = host.transforms.getLast(); assertEquals("reference", request.box());
        result = request.resolve(null, new Envelope(10, 20, 30, 50)).apply(new org.locationtech.jts.geom.Coordinate(10, 30));
        assertEquals(20, result.x); assertEquals(30, result.y);
        interp.eval("mirror board");
        assertEquals(0, host.transforms.getLast().pivotX());
    }

    @Test void skewUsesMinBoundsAndDegrees() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        interp.eval("skew board -x 45");
        var result = host.transforms.getLast().resolve(new Envelope(10, 20, 30, 50), null)
                .apply(new org.locationtech.jts.geom.Coordinate(10, 40));
        assertEquals(20, result.x, 1e-12); assertEquals(40, result.y);
        assertEquals(0, host.transforms.getLast().y());
    }

    @Test void rotateUsesClockwiseDegreesAndTheObjectsOwnCenter() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        assertEquals("", interp.eval("rotate {board name} 90"));
        var request = host.transforms.getLast();
        assertEquals("board name", host.transformedName);
        assertEquals(TclTransformRequest.Operation.ROTATE, request.operation());
        assertEquals(TclTransformRequest.Reference.CENTER, request.reference());
        var result = request.resolve(new Envelope(10, 20, 30, 50), null)
                .apply(new org.locationtech.jts.geom.Coordinate(20, 40));
        assertEquals(15, result.x, 1e-12); assertEquals(35, result.y, 1e-12);
        interp.eval("rotate board -90 -origin origin");
        result = host.transforms.getLast().resolve(null, null).apply(new org.locationtech.jts.geom.Coordinate(2, 0));
        assertEquals(0, result.x, 1e-12); assertEquals(2, result.y, 1e-12);
    }

    @Test void rotateSupportsPointMinBoundsBoxAndFiniteLargeAngles() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        interp.eval("rotate board 450 -origin {(3,4)}");
        var result = host.transforms.getLast().resolve(null, null).apply(new org.locationtech.jts.geom.Coordinate(4, 4));
        assertEquals(3, result.x, 1e-12); assertEquals(3, result.y, 1e-12);
        interp.eval("rotate board 90 -origin min_bounds");
        result = host.transforms.getLast().resolve(new Envelope(10, 20, 30, 50), null)
                .apply(new org.locationtech.jts.geom.Coordinate(20, 30));
        assertEquals(10, result.x, 1e-12); assertEquals(20, result.y, 1e-12);
        interp.eval("rotate board 90 -box {other board} -origin ignored");
        assertEquals("other board", host.transforms.getLast().box());
        result = host.transforms.getLast().resolve(null, new Envelope(10, 20, 30, 50))
                .apply(new org.locationtech.jts.geom.Coordinate(20, 40));
        assertEquals(15, result.x, 1e-12); assertEquals(35, result.y, 1e-12);
        interp.eval("rotate board 1e308 -origin origin");
        result = host.transforms.getLast().resolve(null, null).apply(new org.locationtech.jts.geom.Coordinate(1, 0));
        assertTrue(Double.isFinite(result.x)); assertTrue(Double.isFinite(result.y));
    }

    @Test void invalidRotateArgumentsAndUnsafeCoordinatesNeverReachTheHost() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        for (String script : List.of("rotate", "rotate board", "rotate board 90 extra", "rotate board NaN",
                "rotate board Infinity", "rotate board -Infinity", "rotate board 90 -origin", "rotate board 90 -box",
                "rotate board 90 -box {}", "rotate board 90 -origin 1,2,3", "rotate board 90 -origin NaN,0",
                "rotate board 90 -origin {__import__('os')}", "rotate board 90 -angle 20"))
            assertThrows(TclException.class, () -> interp.eval(script), script);
        assertTrue(host.transforms.isEmpty());
    }

    @Test void invalidTransformArgumentsNeverReachTheHost() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        for (String script : List.of("scale board", "scale board 0", "scale board NaN", "scale board Infinity",
                "scale board -x", "scale board -x 0", "scale board 2 -origin center()",
                "scale board 2 -origin 3,4,5", "scale board 2 -origin {__import__('os').system('bad')}",
                "offset board -y", "offset board -x NaN", "offset board 1 2 3",
                "mirror board -axis Z", "mirror board -box", "mirror board -origin (1)",
                "skew board -x 90", "skew board -y -90", "skew board -x NaN", "skew board 1",
                "offset board -unknown 1"))
            assertThrows(TclException.class, () -> interp.eval(script), script);
        assertTrue(host.transforms.isEmpty());
    }

    @Test void emptyGeometryCannotProvideABoundsPivot() {
        var request = new TclTransformRequest(TclTransformRequest.Operation.SCALE, 2, 2,
                TclTransformRequest.Reference.CENTER, 0, 0, null);
        assertThrows(TclException.class, () -> request.resolve(new Envelope(), null));
    }

    @Test void saveProjectAcceptsSpacedPathsAndBothFormats() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        assertEquals("", interp.eval("save_project {folder with spaces/board.fcnproj}"));
        interp.eval("save_project {folder with spaces/board.FlatPrj}");
        assertEquals(List.of(Path.of("folder with spaces/board.fcnproj"), Path.of("folder with spaces/board.FlatPrj")), host.savedProjects);
    }

    @Test void invalidSaveArgumentsAndIoFailuresStopTheScript() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        for (String script : List.of("save_project", "save_project a b", "save_project a -force true",
                "save_project {bad\u0000path.fcnproj}")) assertThrows(TclException.class, () -> interp.eval(script));
        host.failWrite = true;
        assertTrue(assertThrows(TclException.class, () -> interp.eval("save_project a.fcnproj; new_geometry late"))
                .getMessage().contains("disk full"));
        assertTrue(host.savedProjects.isEmpty()); assertTrue(host.order.isEmpty());
    }

    @Test void plotAllDefaultsToVisibleAndValidatesTheSchedulingHint() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        interp.eval("plot_all"); assertEquals(null, host.plottedNames); assertTrue(host.plotVisible);
        interp.eval("plot_all -plot_status False -use_thread True"); assertFalse(host.plotVisible);
        interp.eval("plot_all -plot_status"); assertTrue(host.plotVisible);
        interp.eval("plot_all -use_thread false"); assertTrue(host.plotVisible);
    }

    @Test void plotObjectsSplitsCommaSeparatedNamesAndPreservesSpaces() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        interp.eval("plot_objects { board name , holes,,board name, route } -plot_status 0");
        assertEquals(List.of("board name", "holes", "route"), host.plottedNames); assertFalse(host.plotVisible);
        interp.eval("plot_objects route"); assertTrue(host.plotVisible);
    }

    @Test void displayCommandsAcceptLiteralBooleansAndRejectExpressions() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        for (String value : List.of("True", "TRUE", "1", "yes", "on")) {
            interp.eval("plot_all -plot_status " + value); assertTrue(host.plotVisible);
        }

        for (String value : List.of("False", "FALSE", "0", "no", "off")) {
            interp.eval("plot_objects route -plot_status " + value); assertFalse(host.plotVisible);
        }
        int before = host.plotCalls;
        for (String script : List.of("plot_all unexpected", "plot_all -plot_status typo", "plot_all -use_thread maybe",
                "plot_all -unknown 1", "plot_objects", "plot_objects {,,}", "plot_objects a b",
                "plot_objects a -plot_status 2", "plot_objects a -plot_status {True or False}",
                "plot_objects a -use_thread true")) assertThrows(TclException.class, () -> interp.eval(script), script);
        assertEquals(before, host.plotCalls);
    }

    @Test void setActiveAcceptsAnExactSpacedNameAndRejectsExtraArguments() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        assertEquals("", interp.eval("set_active {board name}")); assertEquals("board name", host.activeName);
        for (String script : List.of("set_active", "set_active a b", "set_active a -exclusive true"))
            assertThrows(TclException.class, () -> interp.eval(script));
        assertEquals("board name", host.activeName);
    }

    @Test void joinAliasesPreserveSourceOrderAndSpacedNames() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        for (String alias : List.of("join_geometry", "join_geometries", "join_excellon", "join_excellons")) {
            assertEquals("", interp.eval(alias + " {" + alias + " output} {first source} second third"));
            var call = host.joins.getLast();
            assertEquals(alias.startsWith("join_geo") ? TclFlatcamHost.Kind.GEOMETRY : TclFlatcamHost.Kind.EXCELLON, call.kind());
            assertEquals(alias + " output", call.outname()); assertEquals(List.of("first source", "second", "third"), call.names());
        }
    }

    @Test void joinRejectsMissingSourcesAndUnknownFlagsAndDisclosesNameCollision() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        for (String script : List.of("join_geometry", "join_geometry out", "join_geometry out first",
                "join_excellon out first", "join_geometry out a b -fuse true", "join_excellon out a b -plot true"))
            assertThrows(TclException.class, () -> interp.eval(script), script);
        assertTrue(host.joins.isEmpty()); host.order.add("same");
        assertEquals("same_2", interp.eval("join_geometry same a b"));
    }

    @Test void excellonExportAliasesAcceptExplicitSpacedNamesAndPaths() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        for (String alias : List.of("export_excellon", "export_exc", "ee")) {
            assertEquals("", interp.eval(alias + " {hole object} {folder with spaces/drills.drl}"));
            assertEquals(new FakeHost.ExcellonExport("hole object", Path.of("folder with spaces/drills.drl")), host.excellonExports.getLast());
        }
        assertEquals(3, host.excellonExports.size());
    }

    @Test void invalidExcellonExportArgumentsNeverWriteOrContinueTheScript() throws Exception {
        FakeHost host = new FakeHost(); TclInterpreter interp = withCommands(host);
        for (String script : List.of("export_excellon", "export_excellon holes", "export_exc holes a b", "ee holes {}",
                "ee holes {   }", "ee holes a -units MM", "export_excellon holes {bad\u0000file.drl}"))
            assertThrows(TclException.class, () -> interp.eval(script), script);
        assertTrue(host.excellonExports.isEmpty());
        host.failWrite = true;
        assertTrue(assertThrows(TclException.class, () -> interp.eval("ee holes output.drl; new_geometry late"))
                .getMessage().contains("disk full"));
        assertTrue(host.excellonExports.isEmpty()); assertTrue(host.order.isEmpty());
    }

    @Test void gerberExportAliasesPreserveSpacedNamesAndPaths() throws Exception {
        var host = new FakeHost(); var interp = withCommands(host);
        for (String alias : List.of("export_gerber", "export_grb", "egr")) {
            assertEquals("", interp.eval(alias + " {copper object} {folder with spaces/copper.gbr}"));
            assertEquals(new FakeHost.ExcellonExport("copper object", Path.of("folder with spaces/copper.gbr")), host.gerberExports.getLast());
        }
        assertEquals(3, host.gerberExports.size());
    }

    @Test void invalidGerberArgumentsAndIoFailureStopScripts() throws Exception {
        var host = new FakeHost(); var interp = withCommands(host);
        for (String script : List.of("export_gerber", "egr copper", "export_grb copper a extra", "egr copper {}",
                "egr copper {   }", "egr copper a -units MM", "egr copper {bad\u0000file}"))
            assertThrows(TclException.class, () -> interp.eval(script), script);
        host.failWrite = true;
        assertTrue(assertThrows(TclException.class, () -> interp.eval("egr copper out.gbr; new_geometry late")).getMessage().contains("disk full"));
        assertTrue(host.gerberExports.isEmpty()); assertTrue(host.order.isEmpty());
    }

    @Test void svgAcceptsPositionalOrOptionFactorIncludingAutomaticDefaults() throws Exception {
        var host = new FakeHost(); var interp = withCommands(host);
        for (String suffix : List.of("", " 0", " -scale_stroke_factor 0")) {
            assertEquals("", interp.eval("export_svg {shape object} {folder with spaces/out.svg}" + suffix));
            assertEquals(new FakeHost.SvgExport("shape object", Path.of("folder with spaces/out.svg"), 0), host.svgExports.getLast());
        }
        for (String suffix : List.of(" 0.25", " -scale_stroke_factor 0.25")) {
            interp.eval("export_svg geo out.svg" + suffix); assertEquals(.25, host.svgExports.getLast().factor());
        }
        interp.eval("export_svg geo out.svg -1"); assertEquals(-1, host.svgExports.getLast().factor());
    }

    @Test void svgRejectsAmbiguousMissingAndNonFiniteArgumentsWithoutDispatching() throws Exception {
        var host = new FakeHost(); var interp = withCommands(host);
        for (String script : List.of("export_svg", "export_svg geo", "export_svg geo {}", "export_svg geo {bad\u0000file}",
                "export_svg geo out.svg 1 2", "export_svg geo out.svg -scale_stroke_factor", "export_svg geo out.svg -other 1",
                "export_svg geo out.svg NaN", "export_svg geo out.svg Infinity", "export_svg geo out.svg 1e309",
                "export_svg geo out.svg 1e308", "export_svg geo out.svg -scale_stroke_factor -Infinity",
                "export_svg geo out.svg 1 -scale_stroke_factor 2", "export_svg geo out.svg -scale_stroke_factor bad"))
            assertThrows(TclException.class, () -> interp.eval(script), script);
        host.failWrite = true;
        assertTrue(assertThrows(TclException.class, () -> interp.eval("export_svg geo out.svg; new_geometry late")).getMessage().contains("disk full"));
        assertTrue(host.svgExports.isEmpty()); assertTrue(host.order.isEmpty());
    }

    @Test
    void drillcncjobRequiresDepthTravelAndFeedAndNormalizesTheDepth() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        host.order.add("drills");
        assertThrows(TclException.class, () -> interpreter.eval("drillcncjob drills -travelz 2 -feedrate_z 300"));
        assertThrows(TclException.class, () -> interpreter.eval("drillcncjob drills -drillz -1 -feedrate_z 300"));
        assertThrows(TclException.class, () -> interpreter.eval("drillcncjob drills -drillz -1 -travelz 2"));
        assertEquals("", interpreter.eval("drillcncjob drills -drillz -1.5 -travelz 2 -feedrate_z 300"));
        TclDrillRequest request = host.drillCalls.get(0);
        assertEquals(1.5, request.drillDepth(), 1e-12);
        assertTrue(request.drilledDiameters().isEmpty());
        assertNull(request.diameterTolerance());
        assertFalse(request.toolChange());
        assertFalse(request.multiDepth());
        assertEquals(2.0, request.endZ(), 1e-12);
        assertEquals(org.flatcam.cam.gcode.GCodePreprocessor.FX_PORTABLE, request.preprocessor());
        assertTrue(host.order.contains("drills_cnc"));
        interpreter.eval("drillcncjob drills -drillz 1 -travelz 2 -feedrate_z 300 -outname positive");
        assertEquals(-1, host.drillCalls.getLast().drillDepth(), "parser preserves signed input; host applies the current Z policy");
    }

    @Test
    void drillcncjobParsesToolSelectionToolchangeAndProfile() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        host.order.add("drills");
        interpreter.eval("drillcncjob drills -drillz -1.7 -dpp 0.5 -travelz 2 -feedrate_z 800 -drilled_dias 0.8,1.0 "
                + "-diatol 5 -toolchangez 30 -toolchangexy 3,4 -startz 10 -endz 22 -endxy (1,2) -dwelltime 0.5 "
                + "-spindlespeed 12000 -feedrate_rapid 1500 -pp GRBL_11 -opt_type T -muted 1 -outname job");
        TclDrillRequest request = host.drillCalls.get(0);
        assertEquals(List.of(0.8, 1.0), request.drilledDiameters());
        assertEquals(0.05, request.diameterTolerance(), 1e-12);
        assertTrue(request.multiDepth());
        assertEquals(0.5, request.depthPerPass(), 1e-12);
        assertTrue(request.toolChange());
        assertEquals(30.0, request.toolChangeZ(), 1e-12);
        assertArrayEquals(new double[]{3, 4}, request.toolChangeXY());
        assertEquals(10.0, request.startZ(), 1e-12);
        assertEquals(22.0, request.endZ(), 1e-12);
        assertArrayEquals(new double[]{1, 2}, request.endXY());
        assertTrue(request.dwell());
        assertEquals(12000, request.spindleSpeed());
        assertEquals(1500.0, request.rapidFeedRate(), 1e-12);
        assertEquals(org.flatcam.cam.gcode.GCodePreprocessor.GRBL_11, request.preprocessor());
        assertTrue(host.order.contains("job"));
    }

    @Test
    void drillcncjobRejectsUnknownProfilesOptimizationsAndBadDiameters() {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        host.order.add("drills");
        String base = "drillcncjob drills -drillz -1 -travelz 2 -feedrate_z 300 ";
        assertThrows(TclException.class, () -> interpreter.eval(base + "-pp nonexistent"));
        assertThrows(TclException.class, () -> interpreter.eval(base + "-opt_type X"));
        assertThrows(TclException.class, () -> interpreter.eval(base + "-drilled_dias 0.8,-1"));
        assertThrows(TclException.class, () -> interpreter.eval(base + "-endxy 1"));
        assertThrows(TclException.class, () -> interpreter.eval(base + "-toolchangez 0"));
        assertTrue(host.drillCalls.isEmpty());
        assertNotNull(TclFlatcamCommands.help("drillcncjob"));
    }

    @Test
    void addCircleAppendsAPython64StepCircleToTheNamedGeometry() throws TclException {
        FakeHost host = new FakeHost();
        withCommands(host).eval("add_circle geo -1.5 2 3");
        Geometry circle = host.primitives.get("geo#0");
        assertEquals(Math.PI * 9, circle.getArea(), 0.01);
        assertEquals(-1.5, circle.getCentroid().getX(), 1e-9);
        assertEquals(4 * 64 + 1, circle.getNumPoints());
    }

    @Test
    void addRectanglePolygonAndPolylineBuildTheShapesPythonAppends() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("add_rectangle geo 0 0 10 5");
        interpreter.eval("add_poly geo 0 0 4 0 4 3");
        interpreter.eval("add_polyline geo 0 0 1 1 2 0");
        assertEquals(50, host.primitives.get("geo#0").getArea(), 1e-9);
        assertEquals(6, host.primitives.get("geo#1").getArea(), 1e-9);
        assertEquals("LineString", host.primitives.get("geo#2").getGeometryType());
        assertEquals(3, host.primitives.get("geo#2").getNumPoints());
    }

    @Test
    void primitivesRefuseIncompleteOrDegenerateCoordinates() {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        assertTrue(assertThrows(TclException.class, () -> interpreter.eval("add_polygon geo 0 0 1")).getMessage()
                .contains("Incomplete coordinates"));
        assertThrows(TclException.class, () -> interpreter.eval("add_polygon geo 0 0 1 1"));
        assertThrows(TclException.class, () -> interpreter.eval("add_rectangle geo 0 0 0 5"));
        assertThrows(TclException.class, () -> interpreter.eval("add_rectangle geo 0 0 1"));
        assertThrows(TclException.class, () -> interpreter.eval("add_circle geo 0 0 0"));
        assertThrows(TclException.class, () -> interpreter.eval("add_polyline geo 0 0"));
        assertTrue(host.primitives.isEmpty());
    }

    @Test
    void openSvgDxfAndGcodeDefaultToTheFileNameAndCheckTheType() throws TclException {
        FakeHost host = new FakeHost();
        TclInterpreter interpreter = withCommands(host);
        interpreter.eval("open_svg C:/art/logo.svg");
        interpreter.eval("import_svg logo.svg -type Gerber -outname copper");
        interpreter.eval("open_dxf C:/art/edge.dxf -type geometry");
        interpreter.eval("open_gcode C:/out/job.nc -outname job");
        assertEquals(List.of(new FakeHost.DrawingCall(Path.of("C:/art/logo.svg"), false, false, "logo.svg"),
                new FakeHost.DrawingCall(Path.of("logo.svg"), false, true, "copper"),
                new FakeHost.DrawingCall(Path.of("C:/art/edge.dxf"), true, false, "edge.dxf")), host.drawings);
        assertEquals(List.of(Path.of("C:/out/job.nc") + "->job"), host.gcodeFiles);
        assertTrue(assertThrows(TclException.class, () -> interpreter.eval("open_svg a.svg -type excellon")).getMessage()
                .contains("'geometry' or 'gerber'"));
        assertThrows(TclException.class, () -> interpreter.eval("open_gcode a.nc -plot 1"));
    }
}

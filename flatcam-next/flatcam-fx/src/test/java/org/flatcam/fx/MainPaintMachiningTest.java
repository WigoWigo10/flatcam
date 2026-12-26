package org.flatcam.fx;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import javafx.scene.control.TreeItem;
import org.flatcam.app.job.JobHandle;
import org.flatcam.app.project.*;
import org.flatcam.cam.gcode.*;
import org.flatcam.cam.geometry.ToolProfile;
import org.flatcam.cam.ncc.*;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.locationtech.jts.geom.Geometry;

/** CAM-02: Paint keeps each Tools Database tool's TT and CNC fields through Geometry, CNC and the native project. */
@EnabledOnOs(OS.WINDOWS)
class MainPaintMachiningTest {
    @TempDir Path directory;

    @ParameterizedTest @ValueSource(strings = {"MM", "IN"})
    void paintCarriesDatabaseProfileAndMachiningAcrossNativePersistence(String units) throws Exception {
        try (var s = new MainCamFlowTest.Session(units)) {
            double fine = .3 * s.unit, coarse = .8 * s.unit;
            var common = CncJobDefaults.fromLegacy(new JSONObject().put("ppname_g", "Marlin")
                    .put("feedrate_rapid", 700 * s.unit), false);
            var original = MainIsolationMachiningTest.db(fine, ToolProfile.C3, 91 * s.unit);
            var db = new LegacyToolsDatabase.MillingTool(original.name(), fine, ToolProfile.C3,
                    original.parameters(), original.tip(), common);
            var params = new PaintParameters(List.of(coarse, fine), .4, 0, NccMethod.LINES, false, true, NccOrder.REVERSE, false);
            TerminalPanelTest.fx(() -> MainCamFlowTest.invoke(s.window, "runPaintGeneration",
                    new Class<?>[]{TreeItem.class, String.class, Geometry.class, PaintParameters.class, TreeItem.class,
                            Geometry.class, boolean.class, BooleanSupplier.class, Map.class, Map.class},
                    s.item, units, s.image.solidGeometry(), params, null, null, false, (BooleanSupplier) () -> true,
                    Map.of(fine, ToolProfile.C3, coarse, ToolProfile.C2), Map.of(fine, db)));
            var handle = TerminalPanelTest.fx(() -> (JobHandle<?>) MainCamFlowTest.field("runningJob").get(s.window));
            s.release.countDown(); handle.completion().get(10, TimeUnit.SECONDS); s.awaitUi();
            Path project = directory.resolve("paint.fcnproj"); s.window.saveProject(project); s.window.openProject(project);
            var entry = MainIsolationMachiningTest.snapshot(s.window).geometries().stream()
                    .filter(g -> !g.name().equals("boundary")).findFirst().orElseThrow();
            var profiles = new HashMap<Double, ToolProfile>();
            entry.tools().forEach(t -> profiles.put(t.toolDiameter(), t.toolProfile()));
            assertEquals(Map.of(fine, ToolProfile.C3, coarse, ToolProfile.C2), profiles, "no tool is forced to C1");
            var form = MainIsolationMachiningTest.cnc(entry);
            assertEquals(GCodePreprocessor.MARLIN, form.preprocessor());
            for (int i = 0; i < form.tools().size(); i++) {
                var p = form.parametersByTool().getOrDefault(i, form.parameters());
                double expected = form.tools().get(i).toolDiameter() == fine ? 91 * s.unit : units.equals("MM") ? 300 : 12;
                assertEquals(expected, p.feedRate(), 1e-9);
                assertEquals(ToolPathOffset.PATH, p.offset());
            }
        }
    }

    @Test void paintDatabaseProjectionCarriesProfileAndMachining() throws Exception {
        var db = new JSONObject("""
                {"1":{"tooldia":0.4,"tool_type":"C2","data":{"tool_target":4,"tools_paint_method":2,
                "cutz":-0.1,"travelz":2,"feedrate":111}},
                 "2":{"tooldia":0.6,"data":{"tool_target":4}}}
                """);
        var tools = LegacyToolsDatabase.paintTools(db);
        var first = tools.stream().filter(t -> t.parameters().toolDiameters().getFirst() == 0.4).findFirst().orElseThrow();
        assertEquals(ToolProfile.C2, first.profile());
        assertEquals(111, first.machining().parameters().feedRate());
        var plain = tools.stream().filter(t -> t.parameters().toolDiameters().getFirst() == 0.6).findFirst().orElseThrow();
        assertEquals(ToolProfile.C1, plain.profile()); assertNull(plain.machining());
    }
}

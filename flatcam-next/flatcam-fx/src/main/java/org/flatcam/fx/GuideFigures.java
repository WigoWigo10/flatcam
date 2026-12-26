package org.flatcam.fx;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.*;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import org.flatcam.cam.excellon.ExcellonImage;
import org.flatcam.cam.gcode.GeometryGCodeParameters;
import org.flatcam.cam.geometry.ToolGeometry;
import org.flatcam.cam.gerber.GerberImage;
import org.flatcam.cam.transform.TransformOp;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;

/**
 * Guide figures drawn from the real tool panels (current theme and language), never from stored screenshots.
 * Steps mark controls with [[control-id]]; the same ids drive the numbered badges and "Mostrar na interface".
 * A demo source is used: the figure never touches the user's project.
 */
final class GuideFigures {
    static final Pattern MARK = Pattern.compile("\\[\\[([a-z0-9-]+)]]");
    static final double PANEL_WIDTH = 400;
    private static final Color ACCENT = Color.web("#ff8a1f");

    private GuideFigures() { }

    /** The topics whose article draws a tool panel; the figure id equals the topic id. */
    static final List<String> FIGURES = List.of("ncc", "isolation", "cutout", "drilling", "cnc", "panelize", "sided",
            "paint", "milling", "calibration", "rules", "solderpaste", "fiducials", "thieving", "optimal", "calculators");

    /** Panels whose fields sit beside their label: those badges go on the field's corner. */
    private static final java.util.Set<String> LABELLED_ROWS = java.util.Set.of("paint", "calibration", "rules", "solderpaste",
            "fiducials", "thieving", "optimal", "calculators");

    /** General articles whose figure is the main window map. */
    static final List<String> WINDOW_TOPICS = List.of("workflow", "import", "projects", "troubleshooting", "outline");
    static final String WINDOW = "window";
    static final double WINDOW_WIDTH = 760, WINDOW_HEIGHT = 470;

    /** Figure that a topic shows (its tool panel or the main window), or null when the topic has none. */
    static String figureFor(String topicId) {
        if (FIGURES.contains(topicId)) return topicId;
        return WINDOW_TOPICS.contains(topicId) ? WINDOW : null;
    }

    /** Main window menus, in menu bar order; the real window and the map share these ids. */
    static final List<String> WINDOW_MENUS = List.of("window-menu-file", "window-menu-edit", "window-menu-options",
            "window-menu-view", "window-menu-objects", "window-menu-tools", "window-menu-help");

    /** A control that exists only when the figure's panel is the one open in the Tool tab. */
    static String probe(String figure) {
        return switch (figure) {
            case "ncc" -> "ncc-tools";
            case "isolation" -> "isolation-tools";
            case "cutout" -> "cutout-tool-diameter";
            case "drilling" -> "drill-tools";
            case "cnc" -> "cnc-tools";
            case "panelize" -> "panelize-columns";
            case "sided" -> "sided-mirror";
            case "paint" -> "paint-tools";
            case "milling" -> "mill-tools";
            case "calibration" -> "calib-points";
            case "rules" -> "rules-list";
            case "solderpaste" -> "solder-paste-nozzles";
            case "fiducials" -> "fid-add";
            case "thieving" -> "thief-run";
            case "optimal" -> "opt-find";
            case "calculators" -> "calc-vshape-run";
            case WINDOW -> "window-plot";
            default -> throw new IllegalArgumentException("Unknown guide figure: " + figure);
        };
    }

    /** Control ids in order of first mention; the index + 1 is the badge number. */
    static List<String> marks(String text) {
        var ids = new LinkedHashSet<String>();
        Matcher m = MARK.matcher(text);
        while (m.find()) ids.add(m.group(1));
        return List.copyOf(ids);
    }

    static String plain(String text) { return MARK.matcher(text).replaceAll("").replaceAll(" {2,}", " ").replace(" ,", ","); }

    private static final GeometryFactory FACTORY = new GeometryFactory();
    private static Geometry box(double x0, double y0, double x1, double y1) {
        return FACTORY.createPolygon(new Coordinate[]{new Coordinate(x0, y0), new Coordinate(x1, y0),
                new Coordinate(x1, y1), new Coordinate(x0, y1), new Coordinate(x0, y0)});
    }

    /** Builds the real panel for a figure with demo objects; nothing of the user's project is read. */
    static Region panel(String figure) {
        if (WINDOW.equals(figure)) return windowMap();
        Geometry board = box(0, 0, 40, 30);
        Geometry outline = board.buffer(2);
        Node built = switch (figure) {
            case "ncc" -> {
                var source = new NccToolPanel.SourceCandidate(new TreeItem<>("placa.gtl"), "placa.gtl", "MM", true, board);
                var other = new NccToolPanel.SourceCandidate(new TreeItem<>("contorno.gko"), "contorno.gko", "MM", true, outline);
                var reference = new NccToolPanel.ReferenceCandidate(other.item(), "contorno.gko", true, outline);
                yield NccToolPanel.build(List.of(source, other), source, List.of(reference),
                        (s, shape, done, cancel) -> false, () -> { }, List::of, result -> { }, () -> { });
            }
            case "isolation" -> {
                var source = new IsolationToolPanel.SourceCandidate(new TreeItem<>("placa.gtl"),
                        GerberImage.of("MM", Map.of(), board, board.getBoundary(), Map.of()));
                yield IsolationToolPanel.build(List.of(source), source, List.of(), (a, b, c, d) -> false,
                        () -> { }, List::of, result -> { }, () -> { });
            }
            case "cutout" -> CutoutToolPanel.build("MM", (polygon, done, cancel) -> false, () -> { }, List::of, null, result -> { }, () -> { }, settings -> { });
            case "drilling" -> {
                var image = ExcellonImage.of("MM", Map.of(1, .8, 2, 1.0, 3, 3.0),
                        List.of(new ExcellonImage.Drill(1, 5, 5), new ExcellonImage.Drill(1, 10, 5),
                                new ExcellonImage.Drill(2, 20, 15), new ExcellonImage.Drill(3, 35, 25)),
                        List.of(), FACTORY.createPolygon());
                var source = new DrillGCodeToolPanel.SourceCandidate(new TreeItem<>("furos.drl"), image, Map.of());
                yield DrillGCodeToolPanel.build(List.of(source), source, List::of, null, ignored -> { }, () -> { },
                        result -> { }, () -> { });
            }
            case "cnc" -> {
                var path = FACTORY.createLineString(new Coordinate[]{new Coordinate(0, 0), new Coordinate(40, 0),
                        new Coordinate(40, 30)});
                var p = new GeometryGCodeParameters(3, .1, false, 1, 100, 10000, false);
                yield GeometryCncToolPanel.build("MM", path, List.of(new ToolGeometry(.2, path), new ToolGeometry(1, path)),
                        p, result -> { }, () -> { });
            }
            case "panelize" -> PanelizeToolPanel.build(new DemoPanelizeHost(board, outline), () -> { });
            case "sided" -> DoubleSidedToolPanel.build("MM", new DemoSidedHost(board, outline), () -> { });
            case "paint" -> PaintToolPanel.build(new DemoPaintHost(board, outline), () -> { });
            case "calibration" -> CalibrationToolPanel.build(new DemoCalibrationHost(), () -> { });
            case "rules" -> RulesCheckToolPanel.build("MM", new DemoRulesHost(), () -> { });
            case "solderpaste" -> SolderPasteToolPanel.build(new DemoPasteHost(), () -> { });
            case "fiducials" -> FiducialsToolPanel.build(new DemoFiducialsHost(board), () -> { });
            case "thieving" -> CopperThievingToolPanel.build(new DemoThievingHost(), () -> { });
            case "optimal" -> OptimalToolPanel.build(new DemoOptimalHost(), () -> { });
            case "calculators" -> CalculatorsPanel.build();
            case "milling" -> {
                var image = ExcellonImage.of("MM", Map.of(1, .8, 2, 3.0, 3, 2.0),
                        List.of(new ExcellonImage.Drill(1, 5, 5), new ExcellonImage.Drill(2, 20, 15), new ExcellonImage.Drill(2, 30, 15)),
                        List.of(new ExcellonImage.Slot(3, 5, 25, 15, 25)), FACTORY.createPolygon());
                var source = new ExcellonMillingToolPanel.SourceCandidate(new TreeItem<>("furos.drl"), image);
                yield ExcellonMillingToolPanel.build(List.of(source), source, result -> { }, () -> { });
            }
            default -> throw new IllegalArgumentException("Unknown guide figure: " + figure);
        };
        Node form = built instanceof ScrollPane scroll ? scroll.getContent() : built;
        if (built instanceof ScrollPane scroll) scroll.setContent(null);
        return (Region) form;
    }

    /** Makes hidden controls visible in the demo panel (e.g. Rest options appear only with Rest checked). */
    static void prepare(Parent panel, Collection<String> ids) {
        if (ids.stream().anyMatch(id -> id.startsWith("ncc-rest-")))
            if (panel.lookup("#ncc-rest") instanceof CheckBox rest) rest.setSelected(true);
        if (panel.lookup("#ncc-boundary-kind") instanceof ComboBox<?> kind) {
            // Area and reference modes are exclusive in the panel: the reference list wins when both are marked.
            if (ids.contains("ncc-reference-object")) select(kind, kind.getItems().size() - 1);
            else if (ids.contains("ncc-select-area")) select(kind, 1);
        }
        if (ids.stream().anyMatch(id -> id.startsWith("isolation-area") || id.equals("isolation-exception-object")
                || id.equals("isolation-type") || id.equals("isolation-rest") || id.equals("isolation-follow")
                || id.equals("isolation-forced-rest")))
            if (panel.lookup("#isolation-advanced") instanceof TitledPane advanced) advanced.setExpanded(true);
        if (ids.contains("drill-depth-per-pass") && panel.lookup("#drill-multi-depth") instanceof CheckBox multi) multi.setSelected(true);
        if (ids.contains("drill-dwell-time") && panel.lookup("#drill-dwell") instanceof CheckBox dwell) dwell.setSelected(true);
        if (ids.contains("cutout-depth-per-pass") && panel.lookup("#cutout-multi-depth") instanceof CheckBox multi) multi.setSelected(true);
        if (ids.contains("cnc-depth-per-pass") && panel.lookup("#cnc-multi-depth") instanceof CheckBox multi) multi.setSelected(true);
        if (ids.contains("cnc-dwell-time") && panel.lookup("#cnc-dwell") instanceof CheckBox dwell) dwell.setSelected(true);
        if (ids.contains("panelize-reference") && panel.lookup("#panelize-other-box") instanceof RadioButton other) other.setSelected(true);
        if (ids.contains("panelize-sources") && panel.lookup("#panelize-together") instanceof CheckBox together) together.setSelected(true);
        if (ids.contains("sided-box-object") && panel.lookup("#sided-ref-box") instanceof RadioButton box) box.setSelected(true);
        if (ids.contains("paint-choose") && panel.lookup("#paint-select-single") instanceof RadioButton single) single.setSelected(true);
        if ((ids.contains("paint-reference-object") || ids.contains("paint-select-reference"))
                && panel.lookup("#paint-select-reference") instanceof RadioButton reference) reference.setSelected(true);
        if (ids.contains("sided-pick-point") && panel.lookup("#sided-ref-point") instanceof RadioButton point) point.setSelected(true);
        panel.applyCss(); // collapsed TitledPanes only expose their content once skinned
        for (String id : ids) {
            Node node = panel.lookup("#" + id);
            for (Node n = node == null ? null : node.getParent(); n != null; n = n.getParent())
                if (n instanceof TitledPane pane) { pane.setAnimated(false); pane.setExpanded(true); }
        }
        // Drawn-area controls live inside a TitledPane, reachable only once it is skinned.
        if (ids.contains("thief-draw-zone") && panel.lookup("#thief-ref-area") instanceof RadioButton area) {
            area.setSelected(true); panel.applyCss();
        }
    }
    private static <T> void select(ComboBox<T> combo, int index) { combo.setValue(combo.getItems().get(index)); }

    /** The control to point at in the live window when the requested one is hidden. */
    static String enabler(String id) {
        return switch (id) {
            case "ncc-rest-connect", "ncc-rest-contour" -> "ncc-rest";
            case "ncc-reference-object", "ncc-select-area" -> "ncc-boundary-kind";
            case "drill-depth-per-pass" -> "drill-multi-depth";
            case "drill-dwell-time" -> "drill-dwell";
            case "cutout-depth-per-pass" -> "cutout-multi-depth";
            case "cnc-depth-per-pass" -> "cnc-multi-depth";
            case "cnc-dwell-time" -> "cnc-dwell";
            case "panelize-reference" -> "panelize-other-box";
            case "panelize-sources" -> "panelize-together";
            case "sided-box-object" -> "sided-ref-box";
            case "sided-pick-point" -> "sided-ref-point";
            case "paint-choose" -> "paint-select-single";
            case "thief-draw-zone" -> "thief-ref-area";
            case "paint-reference-object" -> "paint-select-reference";
            default -> id.startsWith("isolation-") ? "isolation-advanced" : null;
        };
    }

    /** Demo host for the panelization figure: two objects of a 40 × 30 mm board. */
    private record DemoPanelizeHost(Geometry board, Geometry outline) implements PanelizeToolPanel.Host {
        private static final TreeItem<String> COPPER = new TreeItem<>("placa.gtl");
        private static final TreeItem<String> EDGE = new TreeItem<>("contorno.gko");
        @Override public List<TreeItem<String>> sources() { return List.of(COPPER, EDGE); }
        @Override public TreeItem<String> initialSource() { return COPPER; }
        @Override public double[] bounds(TreeItem<String> item) {
            var e = (item == EDGE ? outline : board).getEnvelopeInternal();
            return new double[]{e.getMinX(), e.getMinY(), e.getMaxX(), e.getMaxY()};
        }
        @Override public boolean isGerber(TreeItem<String> item) { return true; }
        @Override public String units(TreeItem<String> item) { return "MM"; }
        @Override public void preview(PanelizeToolPanel.Request request, PanelizeToolPanel.PreviewOptions options,
                                      java.util.function.Consumer<String> state) { }
        @Override public void panelize(PanelizeToolPanel.Request request) { }
    }

    private static final TreeItem<String> DEMO_COPPER = new TreeItem<>("placa.gtl");
    private static final TreeItem<String> DEMO_DRILLS = new TreeItem<>("furos.drl");
    private static final TreeItem<String> DEMO_PASTE = new TreeItem<>("pasta_topo.gtp");

    /** Demo host for the calibration figure. Picking, saving and calibrating do nothing. */
    private record DemoCalibrationHost() implements CalibrationToolPanel.Host {
        @Override public List<TreeItem<String>> gerbersAndDrills() { return List.of(DEMO_DRILLS, DEMO_COPPER); }
        @Override public List<TreeItem<String>> allObjects() { return List.of(DEMO_COPPER, DEMO_DRILLS); }
        @Override public boolean inches() { return false; }
        @Override public void pickPoint(java.util.function.Consumer<Coordinate> onPoint) { }
        @Override public void cancelPick() { }
        @Override public Coordinate snap(TreeItem<String> source, Coordinate click) { return null; }
        @Override public void showPoints(double[][] points, int count) { }
        @Override public String saveGCode(String gcode) { return null; }
        @Override public String calibrate(TreeItem<String> object, org.flatcam.cam.transform.Calibration.Factors factors,
                                          Coordinate origin) { return null; }
    }

    /** Demo host for the Rules Check figure. Checking does nothing. */
    private record DemoRulesHost() implements RulesCheckToolPanel.Host {
        @Override public List<TreeItem<String>> gerbers() { return List.of(DEMO_COPPER); }
        @Override public List<TreeItem<String>> excellons() { return List.of(DEMO_DRILLS); }
        @Override public void check(RulesCheckToolPanel.Selection selection,
                                    Map<org.flatcam.cam.analysis.RulesCheck.Rule, org.flatcam.cam.analysis.RulesCheck.Setting> settings,
                                    java.util.function.Consumer<List<org.flatcam.cam.analysis.RulesCheck.RuleResult>> onResult,
                                    java.util.function.Consumer<String> onError) { }
        @Override public void locate(List<Coordinate> all, Coordinate focus) { }
    }

    /** Demo host for the SolderPaste figure. Creating geometry and jobs does nothing. */
    private record DemoPasteHost() implements SolderPasteToolPanel.Host {
        @Override public List<TreeItem<String>> gerbers() { return List.of(DEMO_PASTE); }
        @Override public List<TreeItem<String>> pasteGeometries() { return List.of(); }
        @Override public TreeItem<String> initialGerber() { return DEMO_PASTE; }
        @Override public String createGeometry(TreeItem<String> gerber, List<Double> nozzles) { return null; }
        @Override public String createJob(TreeItem<String> geometry, org.flatcam.cam.solderpaste.SolderPaste.Parameters parameters) {
            return null;
        }
    }

    /** Demo host for the fiducials figure. Picking and creating do nothing. */
    private record DemoFiducialsHost(Geometry board) implements FiducialsToolPanel.Host {
        @Override public List<TreeItem<String>> gerbers() { return List.of(DEMO_COPPER); }
        @Override public TreeItem<String> initialGerber() { return DEMO_COPPER; }
        @Override public double[] bounds(TreeItem<String> gerber) {
            var e = board.getEnvelopeInternal(); return new double[]{e.getMinX(), e.getMinY(), e.getMaxX(), e.getMaxY()};
        }
        @Override public String add(TreeItem<String> gerber, List<Coordinate> points, org.flatcam.cam.convert.Fiducials.Type type,
                                    double size, double thickness) { return null; }
        @Override public String addOpenings(TreeItem<String> gerber, List<Coordinate> points, double diameter) { return null; }
        @Override public void pickPoint(java.util.function.Consumer<Coordinate> onPoint) { }
        @Override public void cancelPick() { }
    }

    /** Demo host for the Copper Thieving figure. Nothing is created. */
    private record DemoThievingHost() implements CopperThievingToolPanel.Host {
        @Override public List<TreeItem<String>> gerbers() { return List.of(DEMO_COPPER); }
        @Override public List<TreeItem<String>> references() { return List.of(DEMO_COPPER); }
        @Override public TreeItem<String> initialGerber() { return DEMO_COPPER; }
        @Override public void thieve(TreeItem<String> gerber, TreeItem<String> reference, List<double[]> zones,
                                     org.flatcam.cam.convert.CopperThieving.Options options,
                                     java.util.function.Consumer<String> onDone) { }
        @Override public String robberBar(TreeItem<String> gerber, double margin, double thickness) { return null; }
        @Override public Object[] platingMask(TreeItem<String> mask, double clearance,
                                              org.flatcam.cam.convert.CopperThieving.Plating choice, double robberThickness) {
            return new Object[]{0.0, null};
        }
        @Override public void pickPoint(java.util.function.Consumer<Coordinate> onPoint) { }
        @Override public void cancelPick() { }
        @Override public void showZones(List<double[]> zones) { }
    }

    /** Demo host for the Optimal figure. The search does nothing. */
    private record DemoOptimalHost() implements OptimalToolPanel.Host {
        @Override public List<TreeItem<String>> gerbers() { return List.of(DEMO_COPPER); }
        @Override public TreeItem<String> initialGerber() { return DEMO_COPPER; }
        @Override public void find(TreeItem<String> gerber, int precision,
                                   java.util.function.Consumer<org.flatcam.cam.analysis.MinimumDistance.Result> onResult,
                                   java.util.function.Consumer<String> onError) { }
        @Override public void locate(org.flatcam.cam.analysis.MinimumDistance.Pair pair) { }
    }

    /** Demo host for the Paint figure. Picking, selecting areas and painting do nothing. */
    private record DemoPaintHost(Geometry board, Geometry outline) implements PaintToolPanel.Host {
        private static final TreeItem<String> COPPER = new TreeItem<>("placa.gtl");
        private static final TreeItem<String> EDGE = new TreeItem<>("contorno.gko");
        @Override public List<TreeItem<String>> sources() { return List.of(COPPER, EDGE); }
        @Override public TreeItem<String> initialSource() { return COPPER; }
        @Override public String units(TreeItem<String> item) { return "MM"; }
        @Override public Geometry polygons(TreeItem<String> item) { return item == EDGE ? outline : board; }
        @Override public void pickPoint(java.util.function.Consumer<Coordinate> onPoint) { }
        @Override public void cancelPick() { }
        @Override public void selectArea(Geometry source, boolean polygonShape, java.util.function.Consumer<Geometry> onArea,
                                         Runnable onCancel) { }
        @Override public void cancelAreaSelection() { }
        @Override public void preview(Geometry geometry) { }
        @Override public void paint(TreeItem<String> source, String units, Geometry polygons,
                                    org.flatcam.cam.ncc.PaintParameters parameters) { }
    }

    /** Demo host for the two-sided figure. Picking and mirroring do nothing. */
    private record DemoSidedHost(Geometry board, Geometry outline) implements DoubleSidedToolPanel.Host {
        private static final TreeItem<String> TOP = new TreeItem<>("placa_bottom.gbl");
        private static final TreeItem<String> EDGE = new TreeItem<>("contorno.gko");
        @Override public List<TreeItem<String>> objects() { return List.of(TOP, EDGE); }
        @Override public List<TreeItem<String>> selectedObjects() { return List.of(TOP); }
        @Override public double[] bounds(TreeItem<String> item) {
            var e = (item == EDGE ? outline : board).getEnvelopeInternal();
            return new double[]{e.getMinX(), e.getMinY(), e.getMaxX(), e.getMaxY()};
        }
        @Override public Geometry content(TreeItem<String> item) { return item == EDGE ? outline : board; }
        @Override public Geometry outline(TreeItem<String> item) { return (item == EDGE ? outline : board).getBoundary(); }
        @Override public void mirror(List<TreeItem<String>> items, TransformOp op, boolean asCopy) { }
        @Override public void createAlignmentDrills(String units, double diameter, List<Coordinate> holes, TransformOp op) { }
        @Override public Coordinate snapToDrill(Coordinate click) { return null; }
        @Override public void pickPoint(java.util.function.Consumer<Coordinate> onPoint) { }
        @Override public void cancelPick() { }
        @Override public void preview(Geometry mirrored, Geometry reference, Geometry mirroredFill, Geometry referenceFill,
                                      Geometry mirroredContent) { }
        @Override public void log(String message) { }
    }

    /**
     * A miniature of the main window built from real controls, so it follows the theme and the language:
     * menus, both tool bars, the Project/Properties/Tool tabs with a sample tree, the Plot Area,
     * the console and the status bar. The real window gives the same ids to the same regions.
     */
    static Region windowMap() {
        String[] menuKeys = {"ui.ba8a452f2f83", "ui.2eba946b2e1e", "ui.eadb377837ef", "ui.ac39c7f377e1",
                "ui.54a54a384ffb", "ui.b96a67bfde3e", "ui.fe0addd70781"};
        var menuBar = new MenuBar();
        for (int i = 0; i < menuKeys.length; i++) {
            var menu = new Menu(I18n.text(menuKeys[i]));
            menu.setId(WINDOW_MENUS.get(i));
            menuBar.getMenus().add(menu);
        }
        var toolbar = new ToolBar();
        toolbar.setId("window-toolbar");
        for (String icon : List.of("flatcam_icon32.png", "drill32.png", "folder32.png", "project_save32.png",
                "edit_file32.png", "copy_file32.png", "trash32.png", "distance32.png", "origin32.png",
                "replot32.png", "zoom_in32.png", "zoom_out32.png", "zoom_fit32.png"))
            toolbar.getItems().add(iconButton(icon));
        var tools = new ToolBar();
        tools.setId("window-tools-toolbar");
        for (var group : List.of(LegacyUiManifest.TOOLS_PREPARATION, LegacyUiManifest.TOOLS_CAM, LegacyUiManifest.TOOLS_UTILITIES)) {
            if (!tools.getItems().isEmpty()) tools.getItems().add(new javafx.scene.control.Separator());
            for (var command : group) tools.getItems().add(iconButton(command.icon()));
        }

        var root = new TreeItem<String>(I18n.text("ui.4c7877d7558f"));
        root.setExpanded(true);
        String[][] objects = {{"Gerbers", "placa.gtl", "contorno.gko"}, {"Excellon", "furos.drl"},
                {"Geometry", "placa.gtl_iso"}, {"CNC Job", "placa.gtl_iso_cnc"}};
        for (String[] group : objects) {
            var category = new TreeItem<>(group[0]);
            category.setExpanded(true);
            for (int i = 1; i < group.length; i++) category.getChildren().add(new TreeItem<>(group[i]));
            root.getChildren().add(category);
        }
        var tree = new javafx.scene.control.TreeView<>(root);
        tree.setShowRoot(false);
        tree.setId("window-project-tree");
        var project = new Tab(I18n.text("ui.4c7877d7558f"), tree);
        project.setId("window-project-tab");
        var properties = new Tab(I18n.text("ui.ecaf3589f2b5"));
        properties.setId("window-properties-tab");
        var tool = new Tab(I18n.text("ui.c188272ba40c"));
        tool.setId("window-tool-tab");
        var left = new javafx.scene.control.TabPane(project, properties, tool);
        left.setId("window-left-tabs");
        left.getStyleClass().add("side-panel");
        left.getTabs().forEach(tab -> tab.setClosable(false));
        left.setPrefWidth(280);

        var drawing = new Pane();
        drawing.getStyleClass().add("viewport-placeholder");
        drawing.setStyle("-fx-background-color: #1f2326;");
        var boardShape = new Rectangle(150, 70, 230, 150);
        boardShape.setFill(Color.web("#3c8d40", .55)); boardShape.setStroke(Color.web("#d9d9d9")); boardShape.setStrokeWidth(1.5);
        drawing.getChildren().add(boardShape);
        for (int i = 0; i < 5; i++) {
            var trace = new Rectangle(170, 90 + i * 25, 120 + (i % 2) * 60, 6);
            trace.setFill(Color.web("#c8a046"));
            drawing.getChildren().add(trace);
        }
        var plotTab = new Tab("Plot Area", drawing);
        plotTab.setClosable(false);
        var center = new javafx.scene.control.TabPane(plotTab);
        center.setId("window-plot");

        var console = new javafx.scene.control.TextArea("[success] placa.gtl\n[success] furos.drl\n>>> ");
        console.setEditable(false);
        console.setPrefRowCount(3);
        var bottom = new VBox(console);
        bottom.setId("window-console");
        bottom.getStyleClass().add("bottom-panel");
        bottom.setPrefHeight(78);

        var split = new javafx.scene.control.SplitPane(left, center);
        split.setDividerPositions(.38);
        var vertical = new javafx.scene.control.SplitPane(split, bottom);
        vertical.setOrientation(javafx.geometry.Orientation.VERTICAL);
        vertical.setDividerPositions(.78);

        var status = new javafx.scene.layout.HBox(12, new Label(I18n.text("guide.window.status_sample")), new Label("MM"));
        javafx.scene.layout.HBox.setHgrow(status.getChildren().getFirst(), javafx.scene.layout.Priority.ALWAYS);
        ((Label) status.getChildren().getFirst()).setMaxWidth(Double.MAX_VALUE);
        status.getStyleClass().add("status-bar");
        status.setId("window-status");
        status.setPadding(new Insets(3, 8, 3, 8));

        var shell = new javafx.scene.layout.BorderPane(vertical);
        shell.getStyleClass().add("app-shell");
        shell.setTop(new VBox(menuBar, toolbar, tools));
        shell.setBottom(status);
        shell.setPrefSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        shell.setMinSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        return shell;
    }

    private static javafx.scene.control.Button iconButton(String icon) {
        var button = new javafx.scene.control.Button(null, Icons.fromResource(icon, 16));
        button.setFocusTraversable(false);
        return button;
    }

    /** Visible on screen: the node and every ancestor. */
    static boolean shown(Node node) {
        for (Node n = node; n != null; n = n.getParent()) if (!n.isVisible()) return false;
        return true;
    }

    /**
     * A figure node: the panel rendered once it is in a scene (to inherit the theme), cropped to the focused
     * controls, with numbered outlines. {@code numbers} maps control ids to badge numbers for the article.
     */
    static Node view(String figure, Map<String, Integer> numbers, List<String> focus, double scale) {
        var holder = new StackPane();
        holder.getStyleClass().add("guide-figure");
        holder.setAlignment(Pos.TOP_LEFT);
        holder.setMinHeight(40);
        holder.sceneProperty().addListener((o, was, scene) -> {
            if (scene != null && holder.getChildren().isEmpty()) render(holder, scene, figure, numbers, focus, scale);
        });
        return holder;
    }

    private static void render(StackPane holder, Scene host, String figure, Map<String, Integer> numbers,
                               List<String> focus, double scale) {
        Region panel = panel(figure);
        var marked = focus.isEmpty() ? List.copyOf(numbers.keySet()) : focus;
        var root = new StackPane(panel);
        root.getStyleClass().add("guide-figure-root");
        boolean window = WINDOW.equals(figure);
        // The window map gets a margin so badges sit beside menus, tabs and bars instead of over their text.
        double padLeft = 30, padTop = window ? 28 : 0;
        root.setPadding(new Insets(padTop, 0, 0, padLeft));
        root.setAlignment(Pos.TOP_LEFT);
        final double PANEL_WIDTH = (window ? WINDOW_WIDTH : GuideFigures.PANEL_WIDTH) + padLeft;
        var scene = new Scene(root, PANEL_WIDTH, 4000);
        scene.getStylesheets().setAll(host.getStylesheets());
        prepare(panel, marked); // in a scene, so collapsed TitledPanes can be skinned and searched
        root.applyCss(); root.layout();
        double height = window ? WINDOW_HEIGHT + padTop : Math.ceil(panel.prefHeight(PANEL_WIDTH - padLeft));
        root.resize(PANEL_WIDTH, height); panel.resize(PANEL_WIDTH - padLeft, height - padTop);
        root.applyCss(); root.layout();

        var boxes = new LinkedHashMap<String, Bounds>();
        for (String id : marked) {
            Node node = panel.lookup("#" + id);
            if (node != null && shown(node)) boxes.put(id, node.localToScene(node.getLayoutBounds()));
        }
        double top = 0, bottom = height;
        if (!focus.isEmpty() && !boxes.isEmpty()) {
            top = Math.max(0, boxes.values().stream().mapToDouble(Bounds::getMinY).min().orElse(0) - 36);
            bottom = Math.min(height, boxes.values().stream().mapToDouble(Bounds::getMaxY).max().orElse(height) + 28);
        }
        var parameters = new SnapshotParameters();
        parameters.setViewport(new Rectangle2D(0, top, PANEL_WIDTH, bottom - top));
        WritableImage image = root.snapshot(parameters, null);
        var picture = new ImageView(image);
        picture.setFitWidth(PANEL_WIDTH * scale); picture.setPreserveRatio(true); picture.setSmooth(true);

        var overlay = new Pane();
        overlay.setMouseTransparent(true);
        for (var entry : boxes.entrySet()) {
            Bounds b = entry.getValue();
            var outline = new Rectangle((b.getMinX() - 3) * scale, (b.getMinY() - top - 3) * scale,
                    (b.getWidth() + 6) * scale, (b.getHeight() + 6) * scale);
            outline.setFill(Color.TRANSPARENT); outline.setStroke(ACCENT); outline.setStrokeWidth(2);
            outline.setArcWidth(8); outline.setArcHeight(8);
            Integer number = numbers.get(entry.getKey());
            var badge = badge(number == null ? "•" : number.toString());
            // Left of the control when there is room, so the badge never covers a value; else on its corner.
            String id = entry.getKey();
            double x, y;
            if (window && b.getHeight() > 120) {            // plot, side tabs: inside the top-right corner
                x = b.getMaxX() - 28; y = b.getMinY() + 6;
            } else if ((window && (id.startsWith("window-menu-") || id.endsWith("-tab")))
                    || (panel.lookup("#" + id) instanceof RadioButton && b.getMinX() > 60)) { // above menus, tabs, inline radios
                x = b.getMinX() + b.getWidth() / 2 - 11; y = b.getMinY() - 24;
            } else if (LABELLED_ROWS.contains(figure) && b.getMinX() > 60) { // fields that share a row with their label
                x = b.getMinX() - 17; y = b.getMinY() - 16;
            } else if (b.getMinX() >= 30) {                  // left of the control, never over its value
                x = b.getMinX() - 27; y = b.getMinY() + b.getHeight() / 2 - 11;
            } else {
                x = b.getMinX() - 12; y = b.getMinY() - 12;
            }
            y -= top;
            badge.setLayoutX(Math.max(0, x * scale));
            badge.setLayoutY(Math.max(0, y * scale));
            overlay.getChildren().addAll(outline, badge);
        }
        var frame = new StackPane(picture, overlay);
        frame.setAlignment(Pos.TOP_LEFT);
        frame.setMaxWidth(PANEL_WIDTH * scale); frame.setPadding(new Insets(0));
        frame.getStyleClass().add("guide-figure-frame");
        frame.setAccessibleText(I18n.text("guide.figure.accessible"));
        holder.getChildren().setAll(frame);
    }

    /** Numbered marker shared by the figures and the step text. */
    /** Badge sized for a line of text: on the text baseline it would hang below the line, so it is lifted. */
    static Label inlineBadge(String text) {
        var badge = badge(text);
        badge.setMinSize(17, 17); badge.setPrefSize(17, 17); badge.setMaxSize(17, 17);
        badge.setStyle(badge.getStyle().replace("-fx-background-radius: 11;", "-fx-background-radius: 8.5;")
                .replace("-fx-font-size: 11px;", "-fx-font-size: 10px;"));
        badge.setTranslateY(-3);
        return badge;
    }

    static Label badge(String text) {
        var badge = new Label(text);
        badge.getStyleClass().add("guide-badge");
        badge.setMinSize(22, 22); badge.setPrefSize(22, 22); badge.setMaxSize(22, 22);
        badge.setAlignment(Pos.CENTER);
        badge.setStyle("-fx-background-color: #ff8a1f; -fx-background-radius: 11; -fx-text-fill: white;"
                + " -fx-font-weight: bold; -fx-font-size: 11px;");
        return badge;
    }

    /**
     * Highlights a control in the live tool panel: expands, scrolls to it and pulses an outline glow.
     * Never changes values. Returns false when the control is not present.
     */
    static boolean spotlight(Node root, String id) {
        if (root == null) return false;
        Node node = root.lookup("#" + id);
        if (node == null) return false;
        if (!shown(node)) {
            String enabler = enabler(id);
            if (enabler == null) return false;
            node = root.lookup("#" + enabler);
            if (node == null) return false;
        }
        for (Node n = node.getParent(); n != null; n = n.getParent())
            if (n instanceof TitledPane pane) pane.setExpanded(true);
        for (Node n = node.getParent(); n != null; n = n.getParent())
            if (n instanceof ScrollPane scroll && scroll.getContent() != null) {
                Node content = scroll.getContent();
                Bounds inContent = content.sceneToLocal(node.localToScene(node.getLayoutBounds()));
                double extra = content.getLayoutBounds().getHeight() - scroll.getViewportBounds().getHeight();
                if (extra > 0) scroll.setVvalue(Math.max(0, Math.min(1, (inContent.getMinY() - 40) / extra)));
                break;
            }
        var previous = node.getEffect();
        var glow = new DropShadow(BlurType.GAUSSIAN, ACCENT, 0, 0.75, 0, 0);
        node.setEffect(glow);
        Node target = node;
        var pulse = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(glow.radiusProperty(), 0)),
                new KeyFrame(Duration.millis(450), new KeyValue(glow.radiusProperty(), 22)),
                new KeyFrame(Duration.millis(900), new KeyValue(glow.radiusProperty(), 6)));
        pulse.setCycleCount(4);
        pulse.setOnFinished(e -> target.setEffect(previous));
        pulse.play();
        node.getProperties().put("guide.spotlight", pulse);
        return true;
    }
}

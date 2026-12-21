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
    static final List<String> FIGURES = List.of("ncc", "isolation", "cutout", "drilling", "cnc", "panelize", "sided");

    /** Tool panel that a topic's figure shows, or null when the topic has none. */
    static String figureFor(String topicId) { return FIGURES.contains(topicId) ? topicId : null; }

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
        if (ids.contains("sided-pick-point") && panel.lookup("#sided-ref-point") instanceof RadioButton point) point.setSelected(true);
        panel.applyCss(); // collapsed TitledPanes only expose their content once skinned
        for (String id : ids) {
            Node node = panel.lookup("#" + id);
            for (Node n = node == null ? null : node.getParent(); n != null; n = n.getParent())
                if (n instanceof TitledPane pane) { pane.setAnimated(false); pane.setExpanded(true); }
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
        prepare(panel, marked);
        var root = new StackPane(panel);
        root.getStyleClass().add("guide-figure-root");
        var scene = new Scene(root, PANEL_WIDTH, 4000);
        scene.getStylesheets().setAll(host.getStylesheets());
        root.applyCss(); root.layout();
        double height = Math.ceil(panel.prefHeight(PANEL_WIDTH));
        root.resize(PANEL_WIDTH, height); panel.resize(PANEL_WIDTH, height);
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
            boolean outside = b.getMinX() >= 30;
            double x = outside ? b.getMinX() - 27 : b.getMinX() - 12;
            double y = (outside ? b.getMinY() + b.getHeight() / 2 - 11 : b.getMinY() - 12) - top;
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

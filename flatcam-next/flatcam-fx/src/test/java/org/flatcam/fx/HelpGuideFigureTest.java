package org.flatcam.fx;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

/** The NCC guide article points at real controls: a renamed id must fail here, not silently in the guide. */
@EnabledOnOs(OS.WINDOWS)
class HelpGuideFigureTest {
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"ncc", "isolation", "cutout", "drilling", "cnc", "panelize", "sided", "paint", "milling",
            "calibration", "rules", "solderpaste", "fiducials", "thieving", "optimal", "calculators"})
    void everyMarkedControlExistsInTheRealPanelInEveryLanguage(String topic) throws Exception {
        assertEquals(topic, GuideFigures.figureFor(topic));
        String key = "guide.topic." + topic + ".steps";
        List<String> reference = GuideFigures.marks(I18n.catalog(UiLanguage.PT_BR).get(key));
        assertTrue(reference.size() >= (java.util.Set.of("milling", "rules", "solderpaste", "optimal").contains(topic) ? 6 : 12), "the " + topic + " article should mark the panel controls it describes");
        int stepCount = I18n.catalog(UiLanguage.PT_BR).get(key).split("\n").length;
        for (UiLanguage language : UiLanguage.values()) {
            String steps = I18n.catalog(language).get(key);
            assertEquals(reference, GuideFigures.marks(steps), "markers must match pt-BR in " + language);
            assertEquals(stepCount, steps.split("\n").length, "one step per line in " + language);
            for (String part : HelpGuideCatalog.PARTS)
                assertFalse(GuideFigures.plain(I18n.catalog(language).get("guide.topic." + topic + "." + part)).contains("[["));
        }
        TerminalPanelTest.fx(() -> {
            for (String id : reference) {
                var panel = GuideFigures.panel(topic);
                new Scene(new StackPane(panel), 400, 3000);
                GuideFigures.prepare(panel, List.of(id));
                panel.applyCss(); panel.layout();
                var node = panel.lookup("#" + id);
                assertNotNull(node, topic + ": missing control #" + id);
                assertTrue(GuideFigures.shown(node), topic + ": control #" + id + " must be visible once prepared");
            }
            if (Boolean.getBoolean("flatcam.tests.snapshots")) {
                var article = new HelpGuidePane(icon -> Icons.fromResource(icon, 16), (f, i) -> null);
                var s = new Scene(article, 1100, 860);
                ThemeOption.ICE_LIGHT.applyTo(s);
                article.selectTopic(topic);
                article.applyCss(); article.layout();
                var content = ((ScrollPane) article.lookup("#guide-article")).getContent();
                content.applyCss();
                snapshot(content, "guide-" + topic + "-ICE_LIGHT.png", "#ffffff");
                snapshot(article.lookup("#guide-figure-overview"), "guide-overview-" + topic + ".png", "#ffffff");
            }
            return null;
        });
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"workflow", "import", "projects", "troubleshooting", "outline"})
    void generalArticlesMarkRegionsOfTheMainWindow(String topic) throws Exception {
        assertEquals(GuideFigures.WINDOW, GuideFigures.figureFor(topic));
        String key = "guide.topic." + topic + ".steps";
        List<String> reference = GuideFigures.marks(I18n.catalog(UiLanguage.PT_BR).get(key));
        assertTrue(reference.size() >= 4, topic + " should mark window regions");
        for (UiLanguage language : UiLanguage.values())
            assertEquals(reference, GuideFigures.marks(I18n.catalog(language).get(key)), "markers must match pt-BR in " + language);
        TerminalPanelTest.fx(() -> {
            var map = GuideFigures.windowMap();
            new Scene(new StackPane(map), GuideFigures.WINDOW_WIDTH, GuideFigures.WINDOW_HEIGHT);
            map.applyCss(); map.layout();
            var real = new MainWindow(new org.flatcam.app.job.JobExecutor(1)).createScene().getRoot();
            real.applyCss(); real.layout();
            for (String id : reference) {
                var node = map.lookup("#" + id);
                assertNotNull(node, topic + ": the window map lacks #" + id);
                assertTrue(GuideFigures.shown(node), topic + ": #" + id + " hidden in the map");
                assertNotNull(real.lookup("#" + id), topic + ": the real window lacks #" + id);
            }
            if (Boolean.getBoolean("flatcam.tests.snapshots")) {
                var article = new HelpGuidePane(icon -> Icons.fromResource(icon, 16), (f, i) -> null);
                var s = new Scene(article, 1100, 860);
                ThemeOption.ICE_LIGHT.applyTo(s);
                article.selectTopic(topic);
                article.applyCss(); article.layout();
                var content = ((ScrollPane) article.lookup("#guide-article")).getContent();
                content.applyCss();
                snapshot(content, "guide-" + topic + "-ICE_LIGHT.png", "#ffffff");
                snapshot(article.lookup("#guide-figure-overview"), "guide-overview-" + topic + ".png", "#ffffff");
            }
            return null;
        });
    }

    @Test void nccArticleShowsFiguresBadgesAndShowWhereButtons() throws Exception {
        TerminalPanelTest.fx(() -> {
            var located = new ArrayList<String>();
            var guide = new HelpGuidePane(icon -> Icons.fromResource(icon, 16),
                    (figure, id) -> { located.add(figure + ":" + id); return null; });
            var scene = new Scene(guide, 1100, 860);
            ThemeOption.CLASSIC_DARK.applyTo(scene);
            guide.selectTopic("ncc");
            guide.applyCss(); guide.layout();
            var page = guide.lookup("#guide-page-ncc");
            assertNotNull(page);
            assertNotNull(page.lookup("#guide-figure-overview"), "the article starts with the panel overview");
            assertFalse(page.lookupAll(".guide-figure-frame").isEmpty(), "figures render once in the scene");
            long badges = page.lookupAll(".guide-badge").size();
            assertTrue(badges >= 30, "badges in text and figures, got " + badges);
            var where = (Button) page.lookup("#guide-where-3");
            assertNotNull(where);
            where.fire();
            assertEquals(List.of("ncc:ncc-tools"), located);
            if (Boolean.getBoolean("flatcam.tests.snapshots")) {
                for (var theme : List.of(ThemeOption.CLASSIC_DARK, ThemeOption.ICE_LIGHT)) {
                    var article = new HelpGuidePane(icon -> Icons.fromResource(icon, 16), (f, i) -> null);
                    var s = new Scene(article, 1100, 860);
                    theme.applyTo(s);
                    article.selectTopic("ncc");
                    article.applyCss(); article.layout();
                    var content = ((ScrollPane) article.lookup("#guide-article")).getContent();
                    content.applyCss();
                    snapshot(content, "guide-ncc-" + theme + ".png", theme == ThemeOption.ICE_LIGHT ? "#ffffff" : "#2b2b2b");
                }
            }
            return null;
        });
    }

    @Test void spotlightFindsVisibleControlsAndFallsBackToTheirEnabler() throws Exception {
        TerminalPanelTest.fx(() -> {
            var panel = GuideFigures.panel("ncc");
            new Scene(new StackPane(panel), 400, 3000);
            panel.applyCss(); panel.layout();
            assertTrue(GuideFigures.spotlight(panel, "ncc-generate"));
            assertNotNull(panel.lookup("#ncc-generate").getEffect(), "the control pulses");
            assertTrue(GuideFigures.spotlight(panel, "ncc-rest-connect"), "hidden Rest option points at the Rest checkbox");
            assertNotNull(panel.lookup("#ncc-rest").getEffect());
            assertFalse(GuideFigures.spotlight(panel, "no-such-control"));
            return null;
        });
    }

    @Test void everyFigurePanelBuildsWithItsProbeControl() throws Exception {
        TerminalPanelTest.fx(() -> {
            for (String figure : GuideFigures.FIGURES) {
                var panel = GuideFigures.panel(figure);
                var scene = new Scene(new StackPane(panel), 400, 3000);
                ThemeOption.ICE_LIGHT.applyTo(scene);
                panel.applyCss(); panel.layout();
                assertNotNull(panel.lookup("#" + GuideFigures.probe(figure)), figure);
                if (Boolean.getBoolean("flatcam.tests.snapshots")) {
                    var ids = panel.lookupAll("*").stream().map(javafx.scene.Node::getId).filter(java.util.Objects::nonNull)
                            .filter(id -> !id.isBlank()).distinct().toList();
                    java.nio.file.Files.writeString(java.nio.file.Path.of("target", "guide-figure-" + figure + "-ids.txt"),
                            String.join("\n", ids));
                    snapshot(panel, "guide-figure-" + figure + ".png", "#ffffff");
                }
            }
            return null;
        });
    }

    private static void snapshot(javafx.scene.Node node, String name, String background) throws Exception {
        var parameters = new javafx.scene.SnapshotParameters();
        parameters.setFill(javafx.scene.paint.Color.web(background)); // the article sits on the guide background
        var image = node.snapshot(parameters, null);
        var png = new java.awt.image.BufferedImage((int) image.getWidth(), (int) image.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < png.getHeight(); y++) for (int x = 0; x < png.getWidth(); x++)
            png.setRGB(x, y, image.getPixelReader().getArgb(x, y));
        javax.imageio.ImageIO.write(png, "png", java.nio.file.Path.of("target", name).toFile());
    }
}

package org.flatcam.fx;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.image.ImageView;
import javafx.stage.Stage;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@EnabledOnOs(OS.WINDOWS)
class AboutDialogTest {
    @ParameterizedTest @EnumSource(ThemeOption.class)
    void tabsThemeLayoutAndCopyUseTheRealDialogWithoutExternalActions(ThemeOption theme) throws Exception {
        TerminalPanelTest.fx(() -> {
            List<String> opened = new ArrayList<>(); List<String> copied = new ArrayList<>();
            AboutDialog dialog = new AboutDialog(null, theme, opened::add, copied::add);
            try {
                var pane = dialog.getDialogPane();
                pane.applyCss(); pane.layout();
                var tabs = (TabPane) pane.lookup("#about-tabs"); assertNotNull(tabs);
                assertEquals(List.of("Apresentação", "Programadores", "Tradutores", "Licença", "Atribuições", "Sistema"),
                        tabs.getTabs().stream().map(javafx.scene.control.Tab::getText).toList());
                assertTrue(dialog.isResizable());
                var logo = assertInstanceOf(ImageView.class, pane.lookup("#about-logo"));
                assertFalse(logo.getImage().isError());
                assertTrue(pane.getScene().getStylesheets().stream().anyMatch(url -> url.contains(theme.isDark() ? "dark" : "light")));
                for (double width : new double[]{360, 480, 700}) {
                    pane.resize(width, 510);
                    for (int index = 0; index < tabs.getTabs().size(); index++) {
                        tabs.getSelectionModel().select(index); pane.applyCss(); pane.layout();
                        var content = tabs.getTabs().get(index).getContent();
                        assertTrue(content.getLayoutBounds().getWidth() > 0);
                        assertTrue(content.getLayoutBounds().getWidth() <= width, "tab must stay within resized dialog");
                        var description = (javafx.scene.control.Label) pane.lookup("#about-description");
                        assertTrue(description.getHeight() + 0.5 >= description.prefHeight(description.getWidth()),
                                "wrapped header must not lose text to vertical ellipsis");
                    }
                }
                tabs.getSelectionModel().select(1); pane.applyCss(); pane.layout();
                assertEquals(33, ((TableView<?>) pane.lookup("#about-programmers")).getItems().size());
                tabs.getSelectionModel().select(2); pane.applyCss(); pane.layout();
                assertEquals(8, ((TableView<?>) pane.lookup("#about-translators")).getItems().size());
                tabs.getSelectionModel().select(3); pane.applyCss(); pane.layout();
                TextArea license = (TextArea) pane.lookup("#about-license"); assertFalse(license.isEditable());
                assertEquals(AboutInfo.resource("LICENSE").replace("\r\n", "\n"), license.getText());
                var flagLicense = (javafx.scene.control.TitledPane)pane.lookup("#about-flag-license-pane");
                assertFalse(flagLicense.isExpanded()); flagLicense.setExpanded(true);
                pane.applyCss(); pane.layout();
                var flagNotices = (TextArea)pane.lookup("#about-flag-license");
                assertFalse(flagNotices.isEditable());
                assertTrue(flagNotices.getText().contains("Copyright (c) 2026 HatScripts"));
                assertTrue(flagNotices.getText().contains("English: FX composition"));
                tabs.getSelectionModel().select(5); pane.applyCss(); pane.layout();
                var detailsPane = (javafx.scene.control.TitledPane) pane.lookup("#about-graphics-details-pane");
                assertFalse(detailsPane.isExpanded());
                ((Button) pane.lookupButton(AboutDialog.COPY)).fire();
                assertEquals(List.of(copyText(pane)), copied);
                detailsPane.setExpanded(true); pane.applyCss(); pane.layout();
                assertTrue(pane.lookup("#about-graphics-details").getLayoutBounds().getWidth() > 0);
                assertFalse(dialog.isShowing()); // the copy action does not invoke Dialog.show/close.
                tabs.getSelectionModel().selectFirst(); pane.applyCss(); pane.layout();
                var links = pane.lookupAll(".hyperlink").stream().map(node -> (Hyperlink) node).toList();
                assertEquals(10, links.size()); assertTrue(opened.isEmpty());
                links.forEach(Hyperlink::fire);
                assertEquals(10, opened.size());
                assertTrue(opened.contains("http://flatcam.org/"));
                assertTrue(opened.contains("https://github.com/HatScripts/circle-flags"));
                assertTrue(opened.stream().allMatch(url -> url.startsWith("http")));
                if (Boolean.getBoolean("flatcam.tests.snapshots")) {
                    pane.resize(700, 510); pane.applyCss(); pane.layout();
                    snapshot(pane, "about-" + theme + "-presentation.png");
                    tabs.getSelectionModel().select(1); pane.applyCss(); pane.layout();
                    snapshot(pane, "about-" + theme + "-credits.png");
                    tabs.getSelectionModel().select(3);
                    var flags = (javafx.scene.control.TitledPane)pane.lookup("#about-flag-license-pane");
                    flags.setAnimated(false); flags.setExpanded(false); flags.setExpanded(true); pane.applyCss(); pane.layout();
                    snapshot(pane, "about-" + theme + "-license-open.png");
                    assertTrue(pane.lookup("#about-flag-license").getLayoutBounds().getHeight() >= 100,
                            "an opened notice must not collapse to a single line");
                }
            } finally { dialog.close(); }
            return null;
        });
    }

    @org.junit.jupiter.api.Test void copyingDoesNotCloseTheShownDialogAndCloseStillWorks() throws Exception {
        TerminalPanelTest.fx(() -> {
            javafx.application.Platform.setImplicitExit(false);
            List<String> copied = new ArrayList<>();
            AboutDialog dialog = new AboutDialog(null, ThemeOption.CLASSIC_DARK, ignored -> { }, copied::add);
            try {
                dialog.show(); assertTrue(dialog.isShowing());
                var pane = dialog.getDialogPane();
                var stage = (Stage) pane.getScene().getWindow();
                assertEquals(List.of(16.0, 24.0, 32.0, 48.0, 64.0, 256.0),
                        stage.getIcons().stream().map(javafx.scene.image.Image::getWidth).toList());
                assertSame(((ImageView) pane.lookup("#about-logo")).getImage(), stage.getIcons().getLast());
                ((Button) dialog.getDialogPane().lookupButton(AboutDialog.COPY)).fire();
                assertTrue(dialog.isShowing()); assertEquals(1, copied.size());
                dialog.close(); assertFalse(dialog.isShowing());
            } finally { dialog.close(); }
            return null;
        });
    }

    @org.junit.jupiter.api.Test void shownSystemTabLoadsHardwareAsynchronouslyAndCopyIncludesTheResult() throws Exception {
        var ready = new java.util.concurrent.CountDownLatch(1);
        List<String> copied = new ArrayList<>();
        AboutDialog dialog = TerminalPanelTest.fx(() -> {
            javafx.application.Platform.setImplicitExit(false);
            AboutDialog created = new AboutDialog(null, ThemeOption.CLASSIC_DARK, ignored -> { }, copied::add);
            var tabs = (TabPane) created.getDialogPane().lookup("#about-tabs");
            tabs.getSelectionModel().select(5);
            created.getDialogPane().applyCss(); created.getDialogPane().layout();
            TextArea system = (TextArea) created.getDialogPane().lookup("#about-system");
            system.textProperty().addListener((observable, oldText, text) -> {
                if (text.contains("RAM física total:") && !text.contains("consultando")) ready.countDown();
            });
            created.show();
            assertTrue(system.getText().contains("consultando")); // completion cannot block or run inline on FX.
            return created;
        });
        try {
            assertTrue(ready.await(10, java.util.concurrent.TimeUnit.SECONDS), "system information did not arrive");
            TerminalPanelTest.fx(() -> {
                TextArea system = (TextArea) dialog.getDialogPane().lookup("#about-system");
                assertTrue(system.getText().contains("CPU:"));
                assertTrue(system.getText().contains("RAM física disponível:"));
                assertTrue(system.getText().contains("Heap Java usado:"));
                assertTrue(system.getText().contains("Modo gráfico:"));
                assertTrue(system.getText().contains("Tela da janela:"));
                assertFalse(system.getText().contains("com.sun.prism."));
                assertTrue(((TextArea) dialog.getDialogPane().lookup("#about-graphics-details"))
                        .getText().contains("Pipeline Prism ativo: com.sun.prism."));
                ((Button) dialog.getDialogPane().lookupButton(AboutDialog.COPY)).fire();
                assertEquals(List.of(copyText(dialog.getDialogPane())), copied); assertTrue(dialog.isShowing());
                if (Boolean.getBoolean("flatcam.tests.snapshots")) snapshot(dialog.getDialogPane(), "about-system-dark.png");
                return null;
            });
        } finally { TerminalPanelTest.fx(() -> { dialog.close(); return null; }); }
    }

    @org.junit.jupiter.api.Test void graphicsInfoUsesTheShownOwnerWindowRatherThanAssumingTheDefaultAdapter() throws Exception {
        javafx.stage.Stage owner = TerminalPanelTest.fx(() -> {
            var stage = new javafx.stage.Stage();
            var canvas = new javafx.scene.canvas.Canvas(100, 80);
            stage.setScene(new javafx.scene.Scene(new javafx.scene.Group(canvas))); stage.show();
            canvas.snapshot(null, null); return stage;
        });
        try {
            var future = TerminalPanelTest.fx(() -> GraphicsRuntimeInfo.query(owner));
            var report = future.get(5, java.util.concurrent.TimeUnit.SECONDS);
            assertTrue(report.pipeline().startsWith("com.sun.prism."), report.summary());
            assertTrue(report.screen().matches("Tela (principal|secundária).*pixels.*escala da interface.*"), report.summary());
            if (report.pipeline().endsWith("D3DPipeline")) {
                assertFalse(report.adapter().contains("não identificada"), report.summary());
                assertTrue(report.scope().contains("janela principal"), report.summary());
            }
        } finally { TerminalPanelTest.fx(() -> { owner.close(); return null; }); }
    }

    private static String copyText(javafx.scene.control.DialogPane pane) {
        return ((TextArea) pane.lookup("#about-system")).getText()
                + "\n\nDetalhes técnicos da renderização\n"
                + ((TextArea) pane.lookup("#about-graphics-details")).getText();
    }

    private static void snapshot(javafx.scene.Node node, String name) throws Exception {
        var image = node.snapshot(null, null);
        var png = new java.awt.image.BufferedImage((int) image.getWidth(), (int) image.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < png.getHeight(); y++) for (int x = 0; x < png.getWidth(); x++)
            png.setRGB(x, y, image.getPixelReader().getArgb(x, y));
        javax.imageio.ImageIO.write(png, "png", java.nio.file.Path.of("target", name).toFile());
    }
}

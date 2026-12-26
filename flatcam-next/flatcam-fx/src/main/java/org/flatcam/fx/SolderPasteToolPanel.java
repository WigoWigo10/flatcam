package org.flatcam.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.cell.CheckBoxListCell;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.flatcam.cam.solderpaste.SolderPaste;

/**
 * appTools/ToolSolderPaste.py: dispensing geometry for the pads of a solder-paste mask Gerber, then the G-code for a
 * paste dispenser (Paste_1). Python's defaults: nozzles 1.0 and 0.3, Z 0.05 / 0.1 / 0.05, travel 0.1, tool change 1.0
 * at (0, 0), feeds 150 / 150 / 1.0, dispenser 300 rpm / 1 s forward and 200 rpm / 1 s reverse.
 */
final class SolderPasteToolPanel {

    private record Nozzle(double diameter, BooleanProperty included) {
        Nozzle(double diameter) {
            this(diameter, new SimpleBooleanProperty(true));
        }
    }

    interface Host {
        List<TreeItem<String>> gerbers();

        /** Geometry objects that carry per-nozzle paths (from the first step). */
        List<TreeItem<String>> pasteGeometries();

        TreeItem<String> initialGerber();

        /** Creates the dispensing Geometry; returns an error message, or null on success. */
        String createGeometry(TreeItem<String> gerber, List<Double> nozzles);

        /** Asks for a file and creates the CNC Job; returns an error message, or null (also when cancelled). */
        String createJob(TreeItem<String> geometry, SolderPaste.Parameters parameters);
    }

    private SolderPasteToolPanel() {
    }

    static Node build(Host host, Runnable onClose) {
        SolderPaste.Parameters d = SolderPaste.defaults();

        ListView<Nozzle> nozzles = new ListView<>();
        nozzles.setId("solder-paste-nozzles");
        nozzles.getItems().setAll(new Nozzle(1.0), new Nozzle(0.3));
        nozzles.setCellFactory(CheckBoxListCell.forListView(Nozzle::included, new javafx.util.StringConverter<>() {
            public String toString(Nozzle nozzle) { return nozzle == null ? "" : num(nozzle.diameter()); }
            public Nozzle fromString(String text) { throw new UnsupportedOperationException(); }
        }));
        nozzles.setPrefHeight(90);
        ToolDescriptions.apply(nozzles, I18n.text("ui.e946fa70b464"), I18n.text("paste.nozzles.scope"));
        TextField newNozzle = field(ToolDefaults.text("paste.newnozzle"));
        newNozzle.setId("solder-paste-nozzle-diameter");
        ToolDescriptions.apply(newNozzle,I18n.text("ui.6a4a4d63e61a"), I18n.text("ui.f14b6c7f7c8c"));
        Button addNozzle = new Button(I18n.text("ui.1fe6bc9ce658"));
        addNozzle.setId("solder-paste-add-nozzle");
        Button removeNozzle = new Button(I18n.text("ui.a3037dc71a43"));
        removeNozzle.setId("solder-paste-remove-nozzle");
        ToolDescriptions.apply(removeNozzle, removeNozzle.getText(), I18n.text("paste.nozzles.remove.help"));
        removeNozzle.disableProperty().bind(nozzles.getSelectionModel().selectedItemProperty().isNull());

        ComboBox<TreeItem<String>> gerber = combo(host.gerbers());
        gerber.getSelectionModel().select(host.initialGerber());
        if (gerber.getValue() == null) {
            gerber.getSelectionModel().selectFirst();
        }
        gerber.setId("solder-paste-gerber");
        ComboBox<TreeItem<String>> geometry = combo(host.pasteGeometries());
        geometry.setId("solder-paste-geometry");
        geometry.getSelectionModel().selectLast();

        TextField zStart = field(num(d.zStart()));
        TextField zDispense = field(num(d.zDispense()));
        TextField zStop = field(num(d.zStop()));
        TextField zTravel = field(num(d.zTravel()));
        TextField zToolchange = field(num(d.zToolchange()));
        TextField xyToolchange = field("0.0, 0.0");
        TextField feedXY = field(num(d.feedXY()));
        TextField feedZ = field(num(d.feedZ()));
        TextField feedZDispense = field(num(d.feedZDispense()));
        TextField speedForward = field(num(d.speedForward()));
        TextField dwellForward = field(num(d.dwellForward()));
        TextField speedReverse = field(num(d.speedReverse()));
        TextField dwellReverse = field(num(d.dwellReverse()));

        zStart.setId("solder-paste-z-start"); zDispense.setId("solder-paste-z-dispense"); zStop.setId("solder-paste-z-stop");
        zTravel.setId("solder-paste-z-travel"); feedXY.setId("solder-paste-feed-xy"); speedForward.setId("solder-paste-speed-forward");
        speedReverse.setId("solder-paste-speed-reverse");
        GridPane form = new GridPane();
        form.setHgap(6);
        form.setVgap(6);
        form.addRow(0, new Label(I18n.text("ui.3ff734d5d490")), zStart);
        form.addRow(1, new Label(I18n.text("ui.1b5d2f9461f2")), zDispense);
        form.addRow(2, new Label(I18n.text("ui.4a28dde3a877")), zStop);
        form.addRow(3, new Label(I18n.text("ui.cd49961ccb7a")), zTravel);
        form.addRow(4, new Label(I18n.text("ui.b6f90b0264f7")), zToolchange);
        form.addRow(5, new Label(I18n.text("ui.ff1eeff34c4b")), xyToolchange);
        form.addRow(6, new Label(I18n.text("ui.6ed7bcea7935")), feedXY);
        form.addRow(7, new Label(I18n.text("ui.d498a1f7d6d8")), feedZ);
        form.addRow(8, new Label(I18n.text("ui.a0bb37bba55d")), feedZDispense);
        form.addRow(9, new Label(I18n.text("ui.667bf89d9129")), speedForward);
        form.addRow(10, new Label(I18n.text("ui.ef1923fbf415")), dwellForward);
        form.addRow(11, new Label(I18n.text("ui.1fe8b4a76b4f")), speedReverse);
        form.addRow(12, new Label(I18n.text("ui.1fb331d49c1a")), dwellReverse);

        Label errorLabel = new Label();
        errorLabel.setId("solder-paste-error");
        errorLabel.getStyleClass().add("form-error-label");
        errorLabel.setWrapText(true);

        addNozzle.setOnAction(event -> {
            errorLabel.setText("");
            try {
                double diameter = number(newNozzle);
                if (!(diameter > 0) || !Double.isFinite(diameter)) {
                    throw new IllegalArgumentException(I18n.text("ui.044d7d87a38e"));
                }
                if (nozzles.getItems().stream().anyMatch(n -> Math.abs(n.diameter() - diameter) < 1e-9)) {
                    throw new IllegalArgumentException(I18n.text("ui.50baca6f9cc3"));
                }
                nozzles.getItems().add(new Nozzle(diameter));
            } catch (NumberFormatException invalid) {
                errorLabel.setText(I18n.text("ui.147c8a203046"));
            } catch (IllegalArgumentException invalid) {
                errorLabel.setText(invalid.getMessage());
            }
        });
        removeNozzle.setOnAction(event ->
                nozzles.getItems().removeAll(new ArrayList<>(nozzles.getSelectionModel().getSelectedItems())));

        Button createGeometry = new Button(I18n.text("ui.59718f624153"));
        createGeometry.setId("solder-paste-create-geometry");
        createGeometry.setMaxWidth(Double.MAX_VALUE);
        createGeometry.setOnAction(event -> {
            errorLabel.setText("");
            if (gerber.getValue() == null) {
                errorLabel.setText(I18n.text("ui.07a7bc987b9d"));
                return;
            }
            List<Double> included = nozzles.getItems().stream().filter(nozzle -> nozzle.included().get())
                    .map(Nozzle::diameter).toList();
            if (included.isEmpty()) {
                errorLabel.setText(I18n.text("paste.nozzles.required"));
                return;
            }
            String error = host.createGeometry(gerber.getValue(), included);
            errorLabel.setText(error == null ? "" : error);
            geometry.getItems().setAll(host.pasteGeometries());
            geometry.getSelectionModel().selectLast();
        });

        Button createJob = new Button(I18n.text("ui.8995d7ccef17")); createJob.setId("solder-paste-create-job");
        ToolDescriptions.apply(createJob, createJob.getText(), I18n.text("paste.nozzles.job.help"));
        createJob.setMaxWidth(Double.MAX_VALUE);
        createJob.setOnAction(event -> {
            errorLabel.setText("");
            try {
                if (geometry.getValue() == null) {
                    throw new IllegalArgumentException(I18n.text("ui.bdebc16953d0"));
                }
                double[] xy = xy(xyToolchange);
                SolderPaste.Parameters parameters = new SolderPaste.Parameters(number(zStart), number(zDispense),
                        number(zStop), number(zTravel), number(zToolchange), xy[0], xy[1], number(feedXY),
                        number(feedZ), number(feedZDispense), number(speedForward), number(dwellForward),
                        number(speedReverse), number(dwellReverse));
                String error = host.createJob(geometry.getValue(), parameters);
                errorLabel.setText(error == null ? "" : error);
            } catch (NumberFormatException invalid) {
                errorLabel.setText(I18n.text("ui.58bca1e9770a"));
            } catch (IllegalArgumentException invalid) {
                errorLabel.setText(invalid.getMessage());
            }
        });
        Button close = new Button(I18n.text("ui.0f2bd88ef0ac"));
        close.setOnAction(event -> onClose.run());

        TitledPane parameters = new TitledPane(I18n.text("ui.17b7e75b9a90"), form);
        parameters.setExpanded(true);
        Label nozzleScope = new Label(I18n.text("paste.nozzles.scope"));
        nozzleScope.setWrapText(true);
        VBox panel = new VBox(8,
                new Label(I18n.text("ui.e946fa70b464")), nozzleScope, nozzles, new HBox(6, newNozzle, addNozzle, removeNozzle),
                new Label(I18n.text("ui.2d4fab952575")), gerber, createGeometry,
                parameters,
                new Label(I18n.text("ui.cf97060e16d8")), geometry, createJob,
                new Label(I18n.text("ui.f2a6da0c92dc")), errorLabel, close);
        panel.setPadding(new Insets(6));
        return panel;
    }

    private static ComboBox<TreeItem<String>> combo(List<TreeItem<String>> items) {
        ComboBox<TreeItem<String>> combo = new ComboBox<>();
        combo.getItems().setAll(items);
        combo.setMaxWidth(Double.MAX_VALUE);
        combo.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(TreeItem<String> item) {
                return item == null ? "" : item.getValue();
            }

            @Override
            public TreeItem<String> fromString(String text) {
                return null;
            }
        });
        return combo;
    }

    private static TextField field(String value) {
        TextField field = new TextField(value);
        field.setPrefColumnCount(8);
        return field;
    }

    private static String num(double value) {
        return value == Math.rint(value) ? String.format(Locale.ROOT, "%.1f", value) : String.valueOf(value);
    }

    private static double number(TextField field) {
        return Double.parseDouble(field.getText().trim().replace(',', '.'));
    }

    private static double[] xy(TextField field) {
        String[] parts = field.getText().trim().split("\\s*[;]\\s*|\\s*,\\s*(?=-?\\d)", -1);
        if (parts.length != 2) {
            throw new IllegalArgumentException(I18n.text("ui.f0d30253969e"));
        }
        return new double[] {Double.parseDouble(parts[0].trim()), Double.parseDouble(parts[1].trim())};
    }
}

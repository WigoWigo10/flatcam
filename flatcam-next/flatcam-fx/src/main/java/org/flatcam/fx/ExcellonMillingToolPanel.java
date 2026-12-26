package org.flatcam.fx;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.flatcam.app.project.LegacyToolsDatabase;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.VBox;
import org.flatcam.cam.excellon.ExcellonImage;
import org.flatcam.cam.excellon.ExcellonMillingGenerator.Kind;

/** Excellon Milling Tool: separate editable Geometry for hole and slot contours. */
final class ExcellonMillingToolPanel {
    record SourceCandidate(TreeItem<String> item, ExcellonImage image) {
        @Override public String toString() { return item.getValue(); }
    }

    record Result(SourceCandidate source, Set<Integer> toolIds, double millDiameter, Kind kind,
                  LegacyToolsDatabase.MillingTool databaseTool) { }

    private record ToolRow(int id, double diameter, int drills, int slots) { }

    private ExcellonMillingToolPanel() { }

    static Node build(List<SourceCandidate> sources, SourceCandidate initial,
                      Consumer<Result> onGenerate, Runnable onClose) {
        return build(sources, initial, List::of, onGenerate, onClose);
    }

    static Node build(List<SourceCandidate> sources, SourceCandidate initial,
                      Supplier<List<LegacyToolsDatabase.MillingTool>> database,
                      Consumer<Result> onGenerate, Runnable onClose) {
        ComboBox<SourceCandidate> source = new ComboBox<>(FXCollections.observableArrayList(sources));
        source.setValue(initial); source.setId("mill-source");
        source.setMaxWidth(Double.MAX_VALUE);
        TableView<ToolRow> table = new TableView<>(); table.setId("mill-tools");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        table.getColumns().add(column("#", row -> Integer.toString(row.id)));
        table.getColumns().add(column(UiTerms.t("Diameter"), row -> String.format(Locale.ROOT, "%.4f", row.diameter)));
        table.getColumns().add(column(UiTerms.t("Drills"), row -> Integer.toString(row.drills)));
        table.getColumns().add(column(UiTerms.t("Slots"), row -> Integer.toString(row.slots)));
        Runnable reload = () -> {
            ExcellonImage image = source.getValue().image();
            table.getItems().setAll(image.toolDiameters().entrySet().stream()
                    .sorted(java.util.Map.Entry.comparingByKey())
                    .map(entry -> new ToolRow(entry.getKey(), entry.getValue(),
                            image.drillCounts().getOrDefault(entry.getKey(), 0),
                            image.slotCounts().getOrDefault(entry.getKey(), 0)))
                    .toList());
            table.setPrefHeight(Math.min(220, 34 + table.getItems().size() * 27));
            table.getSelectionModel().selectAll();
        };
        reload.run();
        source.valueProperty().addListener((obs, oldValue, value) -> {
            if (value != null) reload.run();
        });

        TextField diameter = new TextField(ToolDefaults.text("milling.tooldia", "MM".equalsIgnoreCase(initial.image().units())));
        diameter.setId("mill-diameter");
        Label error = new Label();
        error.getStyleClass().add("form-error-label");
        error.setWrapText(true);
        error.managedProperty().bind(error.textProperty().isNotEmpty());
        var imported = new java.util.concurrent.atomic.AtomicReference<LegacyToolsDatabase.MillingTool>();
        diameter.textProperty().addListener((obs, old, value) -> imported.set(null));
        VBox picker = DatabaseToolPicker.build("mill-db", database, selected -> {
            diameter.setText(Double.toString(selected.diameter())); imported.set(selected);
        }, error);
        Consumer<Result> transfer = result -> onGenerate.accept(new Result(result.source(), result.toolIds(),
                result.millDiameter(), result.kind(), imported.get()));
        Button drills = new Button(UiTerms.t("Generate Geometry for Drills"));
        drills.getStyleClass().add("primary-action");
        Button slots = new Button(UiTerms.t("Generate Geometry for Slots"));
        drills.setId("mill-generate-drills"); slots.setId("mill-generate-slots");
        for (Button button : List.of(drills, slots)) button.setMaxWidth(Double.MAX_VALUE);
        drills.setOnAction(event -> submit(source, table, diameter, Kind.DRILLS, error, transfer));
        slots.setOnAction(event -> submit(source, table, diameter, Kind.SLOTS, error, transfer));
        Button close = new Button(I18n.text("ui.0f2bd88ef0ac"));
        close.setMaxWidth(Double.MAX_VALUE);
        close.setOnAction(event -> onClose.run());

        VBox panel = new VBox(9, new Label("Milling Tool"), new Label("EXCELLON:"), source,
                new Label(I18n.text("ui.3e8093b74adb")), table,
                new Label(I18n.text("ui.331484c18094") + initial.image().units() + "):"), diameter, picker,
                new Label(I18n.text("ui.74cd045419bd")),
                error, drills, slots, close);
        panel.setPadding(new Insets(12));
        panel.setFillWidth(true);
        return panel;
    }

    private static void submit(ComboBox<SourceCandidate> source, TableView<ToolRow> table,
                               TextField diameter, Kind kind, Label error, Consumer<Result> callback) {
        try {
            if (source.getValue() == null) throw new IllegalArgumentException(I18n.text("ui.e0ccf787a55f"));
            Set<Integer> selected = new LinkedHashSet<>();
            for (ToolRow row : table.getSelectionModel().getSelectedItems()) selected.add(row.id);
            if (selected.isEmpty()) throw new IllegalArgumentException(I18n.text("ui.2244c551a96a"));
            double value = Double.parseDouble(diameter.getText().trim().replace(',', '.'));
            if (!Double.isFinite(value) || value <= 0)
                throw new IllegalArgumentException(I18n.text("ui.f3dd65420994"));
            boolean any = kind == Kind.DRILLS
                    ? source.getValue().image().drills().stream().anyMatch(hit -> selected.contains(hit.toolId()))
                    : source.getValue().image().slots().stream().anyMatch(hit -> selected.contains(hit.toolId()));
            if (!any) throw new IllegalArgumentException(I18n.text("ui.4ec150485fb1")
                    + (kind == Kind.DRILLS ? UiTerms.t("drills") : UiTerms.t("slots")) + ".");
            for (int id : selected) {
                if (value > source.getValue().image().toolDiameters().get(id) + 1e-9)
                    throw new IllegalArgumentException(I18n.text("ui.34c8f4032a9e") + id + ".");
            }
            error.setText("");
            callback.accept(new Result(source.getValue(), Set.copyOf(selected), value, kind, null));
        } catch (NumberFormatException exception) {
            error.setText(I18n.text("ui.9b4aea634f2c"));
        } catch (IllegalArgumentException exception) {
            error.setText(exception.getMessage());
        }
    }

    private static TableColumn<ToolRow, String> column(String title,
                                                        java.util.function.Function<ToolRow, String> value) {
        TableColumn<ToolRow, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(value.apply(cell.getValue())));
        return column;
    }
}

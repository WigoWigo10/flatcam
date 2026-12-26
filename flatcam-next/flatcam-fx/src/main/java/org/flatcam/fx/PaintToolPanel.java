package org.flatcam.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.flatcam.cam.ncc.NccMethod;
import org.flatcam.cam.ncc.NccOrder;
import org.flatcam.cam.ncc.PaintParameters;
import org.flatcam.cam.ncc.PaintToolSettings;
import javafx.scene.control.TableView;
import javafx.scene.control.TableColumn;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Polygon;

/**
 * appTools/ToolPaint.py: fills polygons of a Gerber or Geometry with toolpaths (Standard, Seed, Lines or
 * Combo), tool by tool, with overlap, margin, connect, contour, tool order and rest machining. The polygons
 * to paint are all of them, one picked by a click, those touched by a rectangle or a polygon drawn on the
 * plot, or those touching a reference object. Python's Laser Lines method depends on Gerber apertures and
 * is not offered; the defaults are Python's (0.3 mm tool, 20% overlap, reverse order, connect and contour).
 */
final class PaintToolPanel {

    interface Host {
        /** The Gerber and Geometry objects that can be painted. */
        List<TreeItem<String>> sources();

        TreeItem<String> initialSource();

        String units(TreeItem<String> item);

        /** The filled polygons of the object, as one geometry (may be empty). */
        Geometry polygons(TreeItem<String> item);

        void pickPoint(Consumer<Coordinate> onPoint);

        void cancelPick();

        void selectArea(Geometry source, boolean polygonShape, Consumer<Geometry> onArea, Runnable onCancel);

        void cancelAreaSelection();

        void preview(Geometry geometry);

        void paint(TreeItem<String> source, String units, Geometry polygons, PaintParameters parameters);
        default void previewPaint(TreeItem<String> source,String units,Geometry polygons,PaintParameters parameters,
                                  TreeItem<String> reference,Geometry referenceGeometry,java.util.function.BooleanSupplier current) {
            throw new IllegalArgumentException(I18n.text("cam.preview.unavailable"));
        }
        default void invalidatePreview(){preview(null);}

        default void paint(TreeItem<String> source, String units, Geometry polygons, PaintParameters parameters,
                           TreeItem<String> reference, Geometry referenceGeometry) {
            paint(source, units, polygons, parameters);
        }

        /** The Paint run plus each diameter's TT and imported CNC fields (Tools Database). */
        default void paint(TreeItem<String> source, String units, Geometry polygons, PaintParameters parameters,
                           TreeItem<String> reference, Geometry referenceGeometry,
                           java.util.Map<Double, org.flatcam.cam.geometry.ToolProfile> profiles,
                           java.util.Map<Double, org.flatcam.app.project.LegacyToolsDatabase.MillingTool> machining) {
            paint(source, units, polygons, parameters, reference, referenceGeometry);
        }

        default List<org.flatcam.app.project.LegacyToolsDatabase.PaintTool> databaseTools() { return List.of(); }
    }

    private static final class ToolRow {
        double diameter; String[] settings;
        org.flatcam.cam.geometry.ToolProfile profile = org.flatcam.cam.geometry.ToolProfile.C1;
        org.flatcam.app.project.LegacyToolsDatabase.MillingTool machining;
        ToolRow(double diameter, String[] settings) { this.diameter = diameter; this.settings = settings; }
    }
    private record ToolState(double diameter, List<String> settings, org.flatcam.cam.geometry.ToolProfile profile,
                             org.flatcam.app.project.LegacyToolsDatabase.MillingTool machining) {
        ToolRow row() {
            ToolRow row = new ToolRow(diameter, settings.toArray(String[]::new));
            row.profile = profile; row.machining = machining; return row;
        }
    }

    private static final GeometryFactory FACTORY = new GeometryFactory();
    private static final String SOURCE_CLEANUP=PaintToolPanel.class.getName()+".sourceCleanup";

    private PaintToolPanel() {
    }

    /** A replaced/closed panel must not cancel picks belonging to the next tool. */
    static void release(Node panel) {
        var preview=panel.getProperties().remove("paint.invalidatePreview");
        if(preview instanceof Runnable action)action.run();
        var cleanup=panel.getProperties().remove(SOURCE_CLEANUP);
        if (cleanup instanceof Runnable action) action.run();
    }

    /** Semicolon/space separates tools; a decimal comma is accepted. Legacy decimal-point comma lists remain readable. */
    static List<Double> parseDiameters(String text) {
        List<Double> diameters = new ArrayList<>();
        String normalized = text.trim().replaceAll(",\\s+", ";");
        var pieces = java.util.Arrays.stream(normalized.split("[;\\s]+")).flatMap(token ->
                java.util.Arrays.stream(token.contains(".") ? token.split(",") : new String[]{token}));
        for (String piece : pieces.toList()) {
            if (piece.isBlank()) {
                continue;
            }
            try {
                double value = CamNumericInput.number(piece, I18n.text("ui.7cd23abc62e0"));
                if (!(value > 0) || !Double.isFinite(value)) {
                    throw new NumberFormatException();
                }
                if (!diameters.contains(value)) {
                    diameters.add(value);
                }
            } catch (IllegalArgumentException invalid) {
                throw new IllegalArgumentException("\"" + piece + I18n.text("ui.b722321d0b1d"));
            }
        }
        if (diameters.isEmpty()) {
            throw new IllegalArgumentException(I18n.text("ui.7c03b8199560"));
        }
        return diameters;
    }

    static List<Polygon> polygonsOf(Geometry geometry) {
        List<Polygon> polygons = new ArrayList<>();
        if (geometry != null) {
            for (int i = 0; i < geometry.getNumGeometries(); i++) {
                Geometry part = geometry.getGeometryN(i);
                if (part instanceof Polygon polygon && !polygon.isEmpty() && polygon.getArea() > 0) {
                    polygons.add(polygon);
                } else if (part instanceof org.locationtech.jts.geom.GeometryCollection) {
                    polygons.addAll(polygonsOf(part));
                }
            }
        }
        return polygons;
    }

    static Node build(Host host, Runnable onClose) {
        var available = List.copyOf(host.sources());
        TreeItem<String> requestedInitial = host.initialSource();
        TreeItem<String> initial = requestedInitial != null && available.contains(requestedInitial) ? requestedInitial
                : available.isEmpty() ? null : available.getFirst();
        String units = initial == null ? "MM" : host.units(initial);
        var compatible = available.stream().filter(item -> units.equalsIgnoreCase(host.units(item))).toList();
        var previewVersion=new java.util.concurrent.atomic.AtomicLong();boolean[] previewRequested={false};
        Runnable invalidatePreview=()->{
            previewVersion.incrementAndGet();
            if(previewRequested[0]){previewRequested[0]=false;host.invalidatePreview();}
        };
        ComboBox<TreeItem<String>> source = new ComboBox<>();
        source.setId("paint-source-object");
        source.getItems().setAll(compatible);
        source.setMaxWidth(Double.MAX_VALUE);
        javafx.util.StringConverter<TreeItem<String>> names = new javafx.util.StringConverter<>() {
            @Override
            public String toString(TreeItem<String> item) {
                return item == null ? "" : item.getValue();
            }

            @Override
            public TreeItem<String> fromString(String text) {
                return null;
            }
        };
        source.setConverter(names);
        source.getSelectionModel().select(initial);
        if (source.getValue() == null) {
            source.getSelectionModel().selectFirst();
        }

        ToggleGroup selectionGroup = new ToggleGroup();
        RadioButton all = new RadioButton(I18n.text("ui.0364c14f702a"));
        RadioButton single = new RadioButton(I18n.text("ui.ba89e6f82dfb"));
        RadioButton rectangle = new RadioButton(I18n.text("ui.32d00abf8ddd"));
        RadioButton polygonArea = new RadioButton(I18n.text("ui.5848385a0a90"));
        RadioButton reference = new RadioButton(I18n.text("ui.a8e4c7c07fd3"));
        for (RadioButton radio : List.of(all, single, rectangle, polygonArea, reference)) {
            radio.setToggleGroup(selectionGroup);
        }
        all.setSelected(true);
        all.setId("paint-select-all"); single.setId("paint-select-single"); rectangle.setId("paint-select-rectangle");
        polygonArea.setId("paint-select-polygon"); reference.setId("paint-select-reference");

        ComboBox<TreeItem<String>> referenceObject = new ComboBox<>();
        referenceObject.setId("paint-reference-object");
        referenceObject.getItems().setAll(compatible);
        referenceObject.setMaxWidth(Double.MAX_VALUE);
        referenceObject.setConverter(names);
        referenceObject.visibleProperty().bind(reference.selectedProperty());
        referenceObject.managedProperty().bind(referenceObject.visibleProperty());
        referenceObject.setTooltip(tooltip(I18n.text("ui.081c258617a2")));

        Label selectedLabel = new Label();
        Button choose = new Button(I18n.text("ui.6a57618c2593")); choose.setId("paint-choose");
        Button clear = new Button(I18n.text("ui.33a042c0fd07"));
        List<Polygon> chosen = new ArrayList<>();
        Geometry[] selectionSource = {null}, selectionReference = {null};
        @SuppressWarnings("unchecked") TreeItem<String>[] selectionReferenceItem = new TreeItem[]{null};
        choose.visibleProperty().bind(all.selectedProperty().not());
        choose.managedProperty().bind(choose.visibleProperty());
        clear.visibleProperty().bind(all.selectedProperty().not());
        clear.managedProperty().bind(clear.visibleProperty());

        Label errorLabel = new Label();
        errorLabel.getStyleClass().add("form-error-label");
        errorLabel.setWrapText(true);

        Runnable showSelection = () -> {
            invalidatePreview.run();
            if (all.isSelected()) {
                int count = source.getValue() == null ? 0 : polygonsOf(host.polygons(source.getValue())).size();
                selectedLabel.setText(count + I18n.text("ui.cf58180bf39e"));
                host.preview(null);
            } else {
                selectedLabel.setText(chosen.size() + I18n.text("ui.b0cf5d3ccf15"));
                host.preview(chosen.isEmpty() ? null : FACTORY.buildGeometry(new ArrayList<Geometry>(chosen)));
            }
        };
        Runnable stopPicking = () -> {
            host.cancelPick();
            host.cancelAreaSelection();
        };
        Runnable clearSelection = () -> {
            stopPicking.run();chosen.clear();selectionSource[0]=null;
            selectionReference[0]=null;selectionReferenceItem[0]=null;showSelection.run();
        };
        selectionGroup.selectedToggleProperty().addListener((observable, previous, next) -> {
            clearSelection.run();
            errorLabel.setText("");
        });
        source.valueProperty().addListener((observable, previous, next) -> {
            clearSelection.run();
        });
        referenceObject.valueProperty().addListener((observable, previous, next) -> clearSelection.run());
        clear.setOnAction(event -> {
            clearSelection.run();
        });
        choose.setOnAction(event -> {
            errorLabel.setText("");
            TreeItem<String> item = source.getValue();
            if (item == null) {
                errorLabel.setText(I18n.text("ui.4a12932cb623"));
                return;
            }
            Geometry polygons = host.polygons(item);
            if (polygons == null || polygons.isEmpty()) {
                clearSelection.run();errorLabel.setText(I18n.text("paint.selection.changed"));return;
            }
            if (!source.getItems().contains(item) || !units.equalsIgnoreCase(host.units(item))) {
                clearSelection.run();errorLabel.setText(I18n.text("paint.units.invalid"));return;
            }
            if (selectionSource[0] != polygons) chosen.clear();
            selectionSource[0] = polygons;
            List<Polygon> candidates = polygonsOf(polygons);
            stopPicking.run();
            if (single.isSelected()) {
                errorLabel.setText(I18n.text("ui.f0b1c3c71784"));
                pickNext(host, candidates, chosen, showSelection, errorLabel);
            } else if (rectangle.isSelected() || polygonArea.isSelected()) {
                errorLabel.setText(rectangle.isSelected() ? I18n.text("ui.ab86250ca50b") : I18n.text("ui.c4d3bb6091d9"));
                host.selectArea(polygons, polygonArea.isSelected(), area -> {
                    for (Polygon candidate : candidates) {
                        if (candidate.intersects(area) && !chosen.contains(candidate)) {
                            chosen.add(candidate);
                        }
                    }
                    errorLabel.setText("");
                    showSelection.run();
                }, () -> errorLabel.setText(""));
            } else if (reference.isSelected()) {
                TreeItem<String> ref = referenceObject.getValue();
                if (ref == null) {
                    errorLabel.setText(I18n.text("ui.b6d2a2388956"));
                    return;
                }
                Geometry referenceShape = host.polygons(ref);
                if (!referenceObject.getItems().contains(ref) || !units.equalsIgnoreCase(host.units(ref))) {
                    clearSelection.run();errorLabel.setText(I18n.text("paint.units.invalid"));return;
                }
                selectionReferenceItem[0] = ref;selectionReference[0] = referenceShape;
                for (Polygon candidate : candidates) {
                    if (referenceShape != null && !referenceShape.isEmpty() && candidate.intersects(referenceShape)
                            && !chosen.contains(candidate)) {
                        chosen.add(candidate);
                    }
                }
                showSelection.run();
            }
        });
        showSelection.run();

        // --- parameters (Python's defaults) ---
        // The defaults of the units of the object the panel opens with (millimetres when there is none).
        boolean metric = !"IN".equalsIgnoreCase(units);
        TextField diameters = new TextField(ToolDefaults.text("paint.tooldia", metric));
        diameters.setMinWidth(0);
        HBox.setHgrow(diameters, javafx.scene.layout.Priority.ALWAYS);
        diameters.setTooltip(tooltip(I18n.text("ui.20642ea8eeba")));
        TextField overlap = new TextField(ToolDefaults.text("paint.overlap", metric));
        TextField margin = new TextField(ToolDefaults.text("paint.margin", metric));
        overlap.setPrefColumnCount(5);
        margin.setPrefColumnCount(5);
        ComboBox<NccMethod> method = new ComboBox<>();
        method.getItems().addAll(NccMethod.values());
        RegionLinesUi.configure(method);
        method.setValue(ToolDefaults.choice("paint.method", NccMethod.class));
        RasterAngleInput angle = new RasterAngleInput("paint", method.valueProperty());
        CheckBox connect = new CheckBox(I18n.text("ui.9e2edea69e20"));
        connect.setId("paint-connect");
        connect.setSelected(ToolDefaults.flag("paint.connect"));
        CheckBox contour = new CheckBox(I18n.text("ui.8185e1c34543"));
        contour.setId("paint-contour");
        contour.setSelected(ToolDefaults.flag("paint.contour"));
        ComboBox<NccOrder> order = new ComboBox<>();
        order.getItems().addAll(NccOrder.values());
        order.setValue(ToolDefaults.choice("paint.order", NccOrder.class)); order.setId("paint-order");
        CheckBox rest = new CheckBox(UiTerms.t("Rest Machining"));
        rest.setId("paint-rest");
        rest.setTooltip(tooltip(I18n.text("ui.9d7de9524372")));
        order.disableProperty().bind(rest.selectedProperty());
        TableView<ToolRow> toolTable = new TableView<>(); toolTable.setId("paint-tools");
        toolTable.getSelectionModel().setSelectionMode(javafx.scene.control.SelectionMode.MULTIPLE);
        CheckBox selectedOnly = new CheckBox(I18n.text("paint.tools.selectedOnly"));
        selectedOnly.setId("paint-selected-tools-only");
        ToolDescriptions.apply(selectedOnly, I18n.text("paint.tools.selectedOnly"), I18n.text("paint.tools.selectedOnly.help"));
        toolTable.setMinWidth(0); toolTable.setPrefHeight(130);
        toolTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        TableColumn<ToolRow, Double> diameterColumn = new TableColumn<>(I18n.text("ui.7cd23abc62e0"));
        diameterColumn.setCellValueFactory(cell -> new javafx.beans.property.ReadOnlyObjectWrapper<>(cell.getValue().diameter));
        toolTable.getColumns().add(diameterColumn);
        ToolDescriptions.apply(toolTable, I18n.text("ui.4957942fd71b"),
                I18n.text("ui.94944eac970d"));
        java.util.function.Supplier<String[]> capture = () -> new String[]{overlap.getText(), margin.getText(), method.getValue().name(),
                Boolean.toString(connect.isSelected()), Boolean.toString(contour.isSelected()),
                Boolean.toString(angle.automatic.isSelected()), angle.degrees.getText()};
        java.util.function.Consumer<String[]> restore = s -> { overlap.setText(s[0]); margin.setText(s[1]);
            method.setValue(NccMethod.valueOf(s[2])); connect.setSelected(Boolean.parseBoolean(s[3])); contour.setSelected(Boolean.parseBoolean(s[4]));
            angle.draft(new RasterAngleInput.Draft(s.length <= 5 || Boolean.parseBoolean(s[5]), s.length <= 6 ? "0" : s[6])); };
        ToolRow[] editing = {new ToolRow(parseDiameters(diameters.getText()).getFirst(), capture.get())};
        boolean[] syncing = {false};
        toolTable.getItems().add(editing[0]); toolTable.getSelectionModel().selectFirst();
        Label parameterTitle = new Label(I18n.text("ui.298cd24b02eb"));
        Runnable syncText = () -> diameters.setText(toolTable.getItems().stream().map(row -> Double.toString(row.diameter))
                .collect(java.util.stream.Collectors.joining("; ")));
        var diameterEditor = new EditableToolDiameterColumn<>(toolTable, diameterColumn, row -> row.diameter,
                (row, value) -> { row.diameter = value; syncText.run();
                    parameterTitle.setText(I18n.text("ui.1228ea6a807e") + editing[0].diameter); }, errorLabel::setText);
        toolTable.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> {
            if (syncing[0] || selected == null) return;
            editing[0].settings = capture.get(); editing[0] = selected;
            syncing[0] = true;
            try { restore.accept(selected.settings); parameterTitle.setText(I18n.text("ui.1228ea6a807e") + selected.diameter); }
            finally { syncing[0] = false; }
        });
        Runnable synchronizeTools = () -> {
            if (!diameterEditor.commit()) throw new IllegalArgumentException(errorLabel.getText());
            List<Double> values = parseDiameters(diameters.getText());
            editing[0].settings = capture.get();
            var existing = new java.util.LinkedHashMap<Double, ToolRow>();
            for (ToolRow row : toolTable.getItems()) existing.put(row.diameter, row);
            var updated = values.stream().map(value -> existing.getOrDefault(value, new ToolRow(value, capture.get()))).toList();
            syncing[0] = true;
            try {
                if (!toolTable.getItems().equals(updated)) {
                    var selected = List.copyOf(toolTable.getSelectionModel().getSelectedItems());
                    toolTable.getItems().setAll(updated);
                    var selection = toolTable.getSelectionModel();
                    selection.clearSelection();
                    for (ToolRow row : updated) if (selected.contains(row)) selection.select(row);
                    if (!updated.contains(editing[0])) editing[0] = updated.getFirst();
                    if (!selected.isEmpty() && selection.isEmpty()) selection.select(editing[0]);
                }
                restore.accept(editing[0].settings);
                parameterTitle.setText(I18n.text("ui.1228ea6a807e") + editing[0].diameter);
            } finally { syncing[0] = false; }
        };
        Button updateTools = new Button(I18n.text("ui.c370b549c472")); updateTools.setId("paint-update-tools");
        Button removeTool = new Button(I18n.text("ui.a3037dc71a43")); removeTool.setId("paint-remove-tool");
        removeTool.setMaxWidth(Double.MAX_VALUE);
        removeTool.disableProperty().bind(javafx.beans.binding.Bindings.isEmpty(toolTable.getSelectionModel().getSelectedItems()));
        removeTool.setOnAction(event -> {
            if (toolTable.getItems().size() <= toolTable.getSelectionModel().getSelectedItems().size()) {
                errorLabel.setText(I18n.text("ui.5ac0e86bc232")); return;
            }
            editing[0].settings = capture.get(); syncing[0] = true;
            try {
                TableKeyboardActions.removeSelected(toolTable);
                editing[0] = toolTable.getSelectionModel().getSelectedItem();
                syncText.run(); restore.accept(editing[0].settings);
                parameterTitle.setText(I18n.text("ui.1228ea6a807e") + editing[0].diameter); errorLabel.setText("");
            } finally { syncing[0] = false; }
        });
        TableKeyboardActions.deleteWith(toolTable, removeTool);
        ToolDescriptions.apply(updateTools, I18n.text("ui.b61e1a7d9a7a"),
                I18n.text("ui.b6d5202e04ae"));
        updateTools.setOnAction(event -> { try { synchronizeTools.run(); errorLabel.setText(""); }
            catch (IllegalArgumentException invalid) { errorLabel.setText(invalid.getMessage()); } });
        Button applyAll = new Button(I18n.text("ui.36c3d0d83bb8")); applyAll.setId("paint-apply-all");
        applyAll.setMaxWidth(Double.MAX_VALUE);
        ToolDescriptions.apply(applyAll, I18n.text("ui.14162f7da79a"),
                I18n.text("ui.067a7657fa42"));
        applyAll.setOnAction(event -> { try { synchronizeTools.run(); for (ToolRow row : toolTable.getItems()) row.settings = capture.get(); }
            catch (IllegalArgumentException invalid) { errorLabel.setText(invalid.getMessage()); } });
        VBox database = DatabaseToolPicker.build("paint-db", host::databaseTools, selected -> {
            synchronizeTools.run();
            PaintParameters p = selected.parameters();
            double diameter = p.toolDiameters().getFirst();
            if (toolTable.getItems().stream().noneMatch(row -> row.diameter == diameter)) {
                List<Double> values = new ArrayList<>(toolTable.getItems().stream().map(row -> row.diameter).toList()); values.add(diameter);
                diameters.setText(values.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining("; ")));
                synchronizeTools.run();
            }
            var importedRow = toolTable.getItems().stream().filter(row -> row.diameter == diameter).findFirst().orElseThrow();
            toolTable.getSelectionModel().clearAndSelect(toolTable.getItems().indexOf(importedRow));
            importedRow.profile = selected.profile(); importedRow.machining = selected.machining();
            overlap.setText(Double.toString(p.overlapFraction() * 100)); margin.setText(Double.toString(p.offset()));
            method.setValue(p.method()); connect.setSelected(p.connect()); contour.setSelected(p.contour());
            Double importedAngle = p.settingsFor(diameter).lineAngleDegrees();
            angle.draft(new RasterAngleInput.Draft(importedAngle == null, importedAngle == null ? "0" : importedAngle.toString()));
        }, errorLabel);
        Label transferNote = new Label(I18n.text("ui.56a734d154cf"));
        transferNote.setWrapText(true);

        Button paint = new Button(I18n.text("ui.0e4f5ddd5cbf"));
        paint.setId("paint-generate"); overlap.setId("paint-overlap"); margin.setId("paint-margin");
        method.setId("paint-method"); diameters.setId("paint-diameters"); errorLabel.setId("paint-error");
        margin.setTooltip(tooltip(I18n.text("ui.1d8ad7c5e49e")));
        paint.setMaxWidth(Double.MAX_VALUE);
        ToolDescriptions.apply(paint, I18n.text("ui.0127d5fe2cc0"),
                I18n.text("ui.31777f4df7cb"));
        java.util.function.Consumer<Boolean> execute=previewOnly -> {
            try {
                TreeItem<String> item = source.getValue();
                if (item == null) {
                    throw new IllegalArgumentException(I18n.text("ui.4a12932cb623"));
                }
                if (!source.getItems().contains(item) || !units.equalsIgnoreCase(host.units(item)))
                    throw new IllegalArgumentException(I18n.text("paint.units.invalid"));
                Geometry current = host.polygons(item);
                if (current == null || current.isEmpty()
                        || !all.isSelected() && !chosen.isEmpty() && (selectionSource[0] != current
                        || reference.isSelected() && (selectionReferenceItem[0] != referenceObject.getValue()
                        || selectionReference[0] != host.polygons(selectionReferenceItem[0])))) {
                    clearSelection.run();throw new IllegalArgumentException(I18n.text("paint.selection.changed"));
                }
                Geometry polygons = all.isSelected() ? current
                        : chosen.isEmpty() ? null : FACTORY.buildGeometry(new ArrayList<Geometry>(chosen));
                if (polygons == null || polygons.isEmpty()) {
                    throw new IllegalArgumentException(all.isSelected() ? I18n.text("ui.b422a75b49fb")
                            : I18n.text("ui.410a190f7174"));
                }
                synchronizeTools.run();
                List<ToolRow> active = selectedOnly.isSelected()
                        ? toolTable.getItems().stream().filter(toolTable.getSelectionModel().getSelectedItems()::contains).toList()
                        : List.copyOf(toolTable.getItems());
                if (active.isEmpty()) throw new IllegalArgumentException(I18n.text("ui.2244c551a96a"));
                java.util.Map<Double, PaintToolSettings> settings = new java.util.LinkedHashMap<>();
                for (ToolRow row : active) {
                    double diameter = row.diameter; String[] s = row.settings;
                    try { settings.put(diameter,new PaintToolSettings(Double.parseDouble(s[0].trim().replace(',','.'))/100,
                            Double.parseDouble(s[1].trim().replace(',','.')), NccMethod.valueOf(s[2]),
                            Boolean.parseBoolean(s[3]),Boolean.parseBoolean(s[4]),
                            NccMethod.valueOf(s[2]).usesRaster()
                                    ? RasterAngleInput.value(s.length <= 5 || Boolean.parseBoolean(s[5]), s.length <= 6 ? "0" : s[6]) : null)); }
                    catch (RuntimeException invalid) { throw new IllegalArgumentException(I18n.text("ui.10f99bd620cc") + diameter + ": " + invalid.getMessage()); }
                }
                PaintToolSettings base = selectedOnly.isSelected() ? settings.get(active.getFirst().diameter)
                        : settings.get(editing[0].diameter);
                PaintParameters parameters = new PaintParameters(active.stream().map(row -> row.diameter).toList(),
                        base.overlapFraction(), base.offset(), base.method(),
                        base.connect(), base.contour(), order.getValue(), rest.isSelected(), settings);
                stopPicking.run();
                errorLabel.setText("");
                if(previewOnly) {
                    invalidatePreview.run();previewRequested[0]=true;long version=previewVersion.get();
                    host.previewPaint(item,units,polygons,parameters,reference.isSelected()?selectionReferenceItem[0]:null,
                            reference.isSelected()?selectionReference[0]:null,()->previewRequested[0]&&previewVersion.get()==version);
                } else {
                    invalidatePreview.run();
                    var profiles = new java.util.LinkedHashMap<Double, org.flatcam.cam.geometry.ToolProfile>();
                    var machining = new java.util.LinkedHashMap<Double, org.flatcam.app.project.LegacyToolsDatabase.MillingTool>();
                    for (ToolRow row : active) {
                        profiles.put(row.diameter, row.profile);
                        if (row.machining != null) machining.put(row.diameter, row.machining.diameter() == row.diameter ? row.machining
                                : new org.flatcam.app.project.LegacyToolsDatabase.MillingTool(row.machining.name(), row.diameter,
                                row.machining.profile(), row.machining.parameters(), row.machining.tip(), row.machining.jobDefaults()));
                    }
                    host.paint(item, units, polygons, parameters, reference.isSelected() ? selectionReferenceItem[0] : null,
                            reference.isSelected() ? selectionReference[0] : null, profiles, machining);
                }
            } catch (IllegalArgumentException invalid) {
                errorLabel.setText(invalid.getMessage());
            }
        };
        paint.setOnAction(event->execute.accept(false));
        Button preview=new Button(I18n.text("cam.preview.paths"));preview.setId("paint-preview-paths");preview.setMaxWidth(Double.MAX_VALUE);
        ToolDescriptions.apply(preview,I18n.text("cam.preview.paths"),I18n.text("cam.preview.help"));
        preview.setOnAction(event->execute.accept(true));
        Button close = new Button(I18n.text("ui.0f2bd88ef0ac"));
        close.setOnAction(event -> {
            invalidatePreview.run();
            stopPicking.run();
            host.preview(null);
            onClose.run();
        });

        Label unitLabel = new Label(String.format(I18n.text("paint.units"), units));unitLabel.setId("paint-units");
        ToolDescriptions.apply(unitLabel,I18n.text("paint.units.help.title"),I18n.text("paint.units.help"));
        ToolDescriptions.apply(source,I18n.text("paint.units.help.title"),I18n.text("paint.units.help"));
        ToolDescriptions.apply(referenceObject,I18n.text("paint.units.help.title"),I18n.text("paint.units.help"));
        VBox panel = new VBox(8,
                new Label(I18n.text("ui.00c986260e98")), source,
                unitLabel,
                new Label(I18n.text("ui.83e7115ae275")),
                new VBox(4, all, single, rectangle, polygonArea, reference), referenceObject,
                new HBox(6, choose, clear), selectedLabel,
                new Separator(),
                new Label(I18n.text("ui.87aaa7e961d0")), new HBox(6,diameters,updateTools), toolTable, selectedOnly,
                removeTool, database, transferNote, parameterTitle,
                new HBox(6, new Label(I18n.text("ui.ea6b271e4830")), overlap, new Label(I18n.text("ui.16bab5b0d1de")), margin),
                new HBox(6, new Label(UiTerms.t("Method:")), method),
                angle,
                new HBox(10, connect, contour), applyAll,
                new HBox(6, new Label(I18n.text("ui.3b41aae0bd17")), order), rest,
                preview,paint, errorLabel, close);
        panel.getProperties().put("paint.invalidatePreview",invalidatePreview);
        panel.getChildren().add(panel.getChildren().indexOf(preview),new ClearingPreviewFeedback(panel));
        panel.setPadding(new Insets(6));
        panel.getChildren().add(panel.getChildren().indexOf(paint),new ClearingRegionFeedback(panel));
        // Weak listeners cannot retain a closed Paint panel through a project TreeItem.
        var sourceListeners = new ArrayList<javafx.beans.value.ChangeListener<TreeItem<String>>>();
        var sourceCleanup = new ArrayList<Runnable>();
        for (var item : compatible) {
            javafx.beans.value.ChangeListener<TreeItem<String>> removed = (observable, oldParent, newParent) -> {
                if (oldParent != null && newParent == null) {
                    boolean wasSource=source.getValue()==item, wasReference=referenceObject.getValue()==item;
                    if (wasSource || selectionReferenceItem[0] == item) clearSelection.run();
                    source.getItems().remove(item);referenceObject.getItems().remove(item);
                    if (wasSource) source.setValue(null);
                    if (wasReference) referenceObject.setValue(null);
                }
            };
            var weak=new javafx.beans.value.WeakChangeListener<>(removed);
            sourceListeners.add(removed);item.parentProperty().addListener(weak);
            sourceCleanup.add(()->item.parentProperty().removeListener(weak));
        }
        panel.getProperties().put("paint.sourceListeners",sourceListeners);
        panel.getProperties().put(SOURCE_CLEANUP,(Runnable)()->{
            sourceCleanup.forEach(Runnable::run);sourceCleanup.clear();sourceListeners.clear();
        });
        var history = new CamTableHistory<>(panel, toolTable, () -> {
            if (!syncing[0]) editing[0].settings = capture.get();
            return toolTable.getItems().stream().map(row -> new ToolState(row.diameter, List.of(row.settings), row.profile, row.machining)).toList();
        }, states -> {
            syncing[0] = true;
            try {
                toolTable.getItems().setAll(states.stream().map(ToolState::row).toList());
                editing[0] = toolTable.getItems().getFirst(); restore.accept(editing[0].settings); syncText.run();
                parameterTitle.setText(I18n.text("ui.1228ea6a807e") + editing[0].diameter); errorLabel.setText("");
            } finally { syncing[0] = false; }
        }, diameterEditor, () -> syncing[0]);
        history.observe(method.valueProperty(), connect.selectedProperty(), contour.selectedProperty(), angle.automatic.selectedProperty());
        history.watchText(overlap, margin, angle.degrees);
        source.valueProperty().addListener((obs, old, next) -> history.reset());
        for(var property:java.util.List.of(diameters.textProperty(),overlap.textProperty(),margin.textProperty(),method.valueProperty(),
                connect.selectedProperty(),contour.selectedProperty(),rest.selectedProperty(),order.valueProperty(),angle.automatic.selectedProperty(),angle.degrees.textProperty()))
            property.addListener((obs,old,next)->invalidatePreview.run());
        toolTable.getItems().addListener((javafx.collections.ListChangeListener<ToolRow>)change->invalidatePreview.run());
        selectedOnly.selectedProperty().addListener((o,a,b)->invalidatePreview.run());
        toolTable.getSelectionModel().getSelectedItems().addListener((javafx.collections.ListChangeListener<ToolRow>) change -> {
            if (selectedOnly.isSelected()) invalidatePreview.run();
        });
        toolTable.editingCellProperty().addListener((o,a,b)->invalidatePreview.run());
        return panel;
    }

    /** One click picks the polygon under it, then waits for the next click until Esc. */
    private static void pickNext(Host host, List<Polygon> candidates, List<Polygon> chosen, Runnable showSelection,
                                 Label errorLabel) {
        host.pickPoint(point -> {
            if (point == null) {
                errorLabel.setText("");
                return;
            }
            org.locationtech.jts.geom.Point at = FACTORY.createPoint(point);
            for (Polygon candidate : candidates) {
                if (candidate.contains(at)) {
                    if (!chosen.contains(candidate)) {
                        chosen.add(candidate);
                    }
                    break;
                }
            }
            showSelection.run();
            pickNext(host, candidates, chosen, showSelection, errorLabel);
        });
    }

    private static Tooltip tooltip(String text) {
        Tooltip tooltip = new Tooltip(text);
        tooltip.setWrapText(true);
        tooltip.setMaxWidth(340);
        tooltip.setShowDuration(Duration.seconds(30));
        return tooltip;
    }
}

package org.flatcam.fx;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.flatcam.cam.cutout.GapPattern;
import org.flatcam.cam.isolation.IsolationType;
import org.flatcam.cam.ncc.NccBoundary;
import org.flatcam.cam.ncc.NccMethod;
import org.flatcam.cam.tcl.TclArgs;
import org.flatcam.cam.tcl.TclCommand;
import org.flatcam.cam.tcl.TclException;
import org.flatcam.cam.tcl.TclInterpreter;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;

/**
 * Registers the FlatCAM-specific Tcl commands (the ~69 classes under Python's
 * {@code tclCommands/}) on a {@link TclInterpreter}, backed by a {@link TclFlatcamHost} rather
 * than the live FX session directly, so the argument handling and error messages here can be
 * unit-tested with a fake host. Ports follow Python {@code TclCommand*.py}'s
 * {@code arg_names}/{@code option_types}/{@code required}; FX extensions (e.g. rotate) are explicitly documented.
 * See each registration's doc comment
 * for exactly which flags are covered and which are deliberately not (yet): object creation/
 * lookup/deletion (open_gerber, open_excellon, new_geometry, delete/del, get_names, bbox, bounds),
 * and the CAM operations built on this port's existing generators (isolate, cutout, ncc/ncc_clear,
 * cncjob, export_gcode, write_gcode), project loading/saving, display/selection and affine transformations.
 */
final class TclFlatcamCommands {

    private final TclFlatcamHost host;

    TclFlatcamCommands(TclFlatcamHost host) {
        this.host = host;
    }

    void registerOn(TclInterpreter interpreter) {
        registerOpenGerber(interpreter);
        registerOpenExcellon(interpreter);
        registerOpenProject(interpreter);
        registerProjectAndDisplay(interpreter);
        registerTransforms(interpreter);
        registerJoins(interpreter);
        registerNewGeometry(interpreter);
        registerDelete(interpreter);
        registerGetNames(interpreter);
        registerBbox(interpreter);
        registerBounds(interpreter);
        registerIsolate(interpreter);
        registerCutout(interpreter);
        registerNcc(interpreter);
        registerPaint(interpreter);
        registerCncjob(interpreter);
        registerDrillcncjob(interpreter);
        registerExportGcode(interpreter);
        registerWriteGcode(interpreter);
        registerExportExcellon(interpreter);
        registerDrawingExports(interpreter);
        registerPrimitives(interpreter);
        registerFileOpeners(interpreter);
        registerPanelize(interpreter);
        registerMillHoles(interpreter);
    }

    /** Keep the normal empty result, but disclose a name suffixed to avoid collisions. */
    private static String creationResult(String requested, String actual) {
        return requested.equals(actual) ? "" : actual;
    }

    static String help(String command) {
        return switch (command) {
            case "open_project" -> I18n.text("ui.09cdace1c4f1");
            case "save_project" -> I18n.text("ui.c48f8b400a29");
            case "plot_all" -> I18n.text("ui.e9ca66dec3f9");
            case "plot_objects" -> I18n.text("ui.f7967779f04c");
            case "set_active" -> I18n.text("ui.6f3cc297d5bf");
            case "offset" -> I18n.text("ui.8866a79121c6");
            case "scale" -> I18n.text("ui.23128c50315d");
            case "mirror" -> I18n.text("ui.ea9ac619f27f");
            case "skew" -> I18n.text("ui.8c3a2a315522");
            case "rotate" -> I18n.text("ui.a0c28cc72e47");
            case "join_geometry", "join_geometries" -> command + I18n.text("ui.1bb7b5a45dd0");
            case "join_excellon", "join_excellons" -> command + I18n.text("ui.d78b4bd570f6");
            case "export_excellon", "export_exc", "ee" -> command + I18n.text("ui.941e51dcc2bb");
            case "export_gerber", "export_grb", "egr" -> command + I18n.text("ui.3500496d65d6");
            case "export_svg" -> I18n.text("ui.bfe1ba9687de");
            case "drillcncjob" -> I18n.text("ui.59e837ded8f7");
            case "cncjob" -> I18n.text("tcl.help.cncjob");
            default -> null;
        };
    }

    private static final GeometryFactory FACTORY = new GeometryFactory();
    /** Python's default {@code geometry_circle_steps}: shapely's buffer resolution, segments per quarter circle. */
    private static final int CIRCLE_QUADRANT_SEGMENTS = 64;

    /**
     * Python's add_circle, add_rectangle, add_polygon (alias add_poly) and add_polyline: one shape appended to
     * an existing Geometry, as camlib appends it to solid_geometry and tool 1. Coordinates are positional, in the
     * Geometry's units. Python silently returns "fail" for an invalid shape; here it is refused with a message.
     */
    private void registerPrimitives(TclInterpreter interpreter) {
        interpreter.register("add_circle", (interp, words) -> {
            if (words.size() != 4) throw new TclException("Expected: add_circle geo_name center_x center_y radius");
            double radius = number(words.get(3));
            if (!(radius > 0)) throw new TclException("radius must be greater than zero");
            host.addPrimitive(words.get(0), FACTORY.createPoint(new Coordinate(number(words.get(1)), number(words.get(2))))
                    .buffer(radius, CIRCLE_QUADRANT_SEGMENTS));
            return "";
        });
        interpreter.register("add_rectangle", (interp, words) -> {
            if (words.size() != 5)
                throw new TclException("Too many or too few arguments. Correct format: add_rectangle geo_name xmin ymin xmax ymax");
            double x0 = number(words.get(1)), y0 = number(words.get(2)), x1 = number(words.get(3)), y1 = number(words.get(4));
            host.addPrimitive(words.get(0), validShape(FACTORY.createPolygon(new Coordinate[]{new Coordinate(x0, y0),
                    new Coordinate(x1, y0), new Coordinate(x1, y1), new Coordinate(x0, y1), new Coordinate(x0, y0)}), "rectangle"));
            return "";
        });
        TclCommand polygon = (interp, words) -> {
            List<Coordinate> points = points(words, 3, "add_polygon geo_name x0 y0 x1 y1 x2 y2 ...");
            if (!points.getFirst().equals2D(points.getLast())) points.add(points.getFirst());
            if (points.size() < 4) throw new TclException("A polygon needs at least three distinct points.");
            host.addPrimitive(words.get(0), validShape(FACTORY.createPolygon(points.toArray(Coordinate[]::new)), "polygon"));
            return "";
        };
        interpreter.register("add_polygon", polygon);
        interpreter.register("add_poly", polygon);
        interpreter.register("add_polyline", (interp, words) -> {
            List<Coordinate> points = points(words, 2, "add_polyline geo_name x0 y0 x1 y1 ...");
            host.addPrimitive(words.get(0), validShape(FACTORY.createLineString(points.toArray(Coordinate[]::new)), "polyline"));
            return "";
        });
    }

    private static List<Coordinate> points(List<String> words, int minimum, String usage) throws TclException {
        if (words.isEmpty()) throw new TclException("Expected: " + usage);
        if ((words.size() - 1) % 2 != 0) throw new TclException("Incomplete coordinates.");
        List<Coordinate> points = new ArrayList<>();
        for (int i = 1; i < words.size(); i += 2) points.add(new Coordinate(number(words.get(i)), number(words.get(i + 1))));
        if (points.size() < minimum) throw new TclException("Expected at least " + minimum + " points: " + usage);
        return points;
    }

    private static Geometry validShape(Geometry shape, String what) throws TclException {
        if (shape.isEmpty() || !shape.isValid() || shape.getDimension() == 2 && shape.getArea() == 0)
            throw new TclException("Invalid " + what + ": the points do not form a valid shape.");
        return shape;
    }

    /**
     * Python's open_svg, import_svg and open_dxf ({@code -type geometry|gerber}, default geometry; {@code -outname},
     * default the file name) and open_gcode ({@code -outname}). Drawings use the session units, as Python
     * uses the application units. Python's retry under {@code global_tcl_path} is not ported: relative paths
     * resolve against the working directory.
     */
    private void registerFileOpeners(TclInterpreter interpreter) {
        for (String alias : List.of("open_svg", "import_svg", "open_dxf")) {
            boolean dxf = alias.equals("open_dxf");
            interpreter.register(alias, (interp, words) -> {
                TclArgs args = TclArgs.parse(words);
                args.rejectUnknownOptions(java.util.Set.of("type", "outname"));
                requirePositionals(args, 1, 1);
                String type = args.optionOrDefault("type", "geometry").toLowerCase(java.util.Locale.ROOT);
                if (!type.equals("geometry") && !type.equals("gerber"))
                    throw new TclException("Option type can be 'geometry' or 'gerber' only, got '" + type + "'.");
                Path file = filePath(args.positional(0));
                String outname = args.optionOrDefault("outname", fileName(file));
                try { return creationResult(outname, host.openDrawing(file, dxf, type.equals("gerber"), outname)); }
                catch (IOException error) { throw new TclException("Could not open " + (dxf ? "DXF" : "SVG") + " file: " + error.getMessage()); }
            });
        }
        interpreter.register("open_gcode", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of("outname"));
            requirePositionals(args, 1, 1);
            Path file = filePath(args.positional(0));
            String outname = args.optionOrDefault("outname", fileName(file));
            try { return creationResult(outname, host.openGcode(file, outname)); }
            catch (IOException error) { throw new TclException("Could not open G-code file: " + error.getMessage()); }
        });
    }

    /**
     * Python's TclCommandPanelize ({@code panelize|pan|panel name ?-columns n? ?-rows n? ?-spacing_columns d?
     * ?-spacing_rows d? ?-box obj? ?-outname name? ?-use_thread bool?}). At least one of -columns/-rows is
     * required, as in Python. Deliberate differences, both to avoid silently wrong panels: the one left out
     * is 1 (Python used 0 and produced an empty object), and spacings keep their decimals (Python truncated
     * them with int()). Spacing defaults to 5 in object units. {@code -use_thread} is accepted and ignored:
     * Terminal commands already run off the UI thread.
     */
    private void registerPanelize(TclInterpreter interpreter) {
        TclCommand panelize = (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of("rows", "columns", "spacing_columns", "spacing_rows", "box",
                    "outname", "use_thread"));
            requirePositionals(args, 1, 1);
            String name = args.positional(0);
            if (!args.has("columns") && !args.has("rows"))
                throw new TclException("Specify either -columns or -rows.");
            int columns = args.intOrDefault("columns", 1), rows = args.intOrDefault("rows", 1);
            if (columns < 1 || rows < 1) throw new TclException("-columns and -rows must be at least 1.");
            double spacingColumns = args.doubleOrDefault("spacing_columns", 5), spacingRows = args.doubleOrDefault("spacing_rows", 5);
            String box = args.has("box") ? args.requireOption("box") : null;
            String outname = args.optionOrDefault("outname", name + "_panelized");
            return creationResult(outname, host.panelize(name, box, columns, rows, spacingColumns, spacingRows, outname));
        };
        for (String alias : List.of("panelize", "pan", "panel")) interpreter.register(alias, panelize);
    }

    /**
     * Python's TclCommandMillDrills ({@code milldrills|milld}) and TclCommandMillSlots ({@code millslots|mills}):
     * {@code name ?-milled_dias d1,d2,...|all? ?-diatol pct? ?-tooldia d? ?-outname name? ?-use_thread bool?}.
     * Without -tooldia the Milling Tool default is used (Python used its form value). -use_thread is ignored.
     */
    private void registerMillHoles(TclInterpreter interpreter) {
        for (boolean slots : new boolean[]{false, true}) {
            TclCommand mill = (interp, words) -> {
                TclArgs args = TclArgs.parse(words);
                args.rejectUnknownOptions(java.util.Set.of("milled_dias", "outname", "tooldia", "use_thread", "diatol"));
                requirePositionals(args, 1, 1);
                String name = args.positional(0);
                List<Double> diameters = null;
                String requested = args.optionOrDefault("milled_dias", "all").trim();
                if (!requested.equalsIgnoreCase("all")) {
                    diameters = new ArrayList<>();
                    for (String part : requested.split(",")) if (!part.isBlank()) diameters.add(number(part));
                    if (diameters.isEmpty()) throw new TclException("-milled_dias must list diameters or be 'all'.");
                }
                Double tolerance = args.has("diatol") ? Math.max(0, Math.min(100, number(args.requireOption("diatol")))) : null;
                Double millDiameter = args.has("tooldia") ? number(args.requireOption("tooldia")) : null;
                String outname = args.optionOrDefault("outname", name + (slots ? "_mill_slots" : "_mill_drills"));
                return creationResult(outname, host.millHoles(name, slots, diameters, tolerance, millDiameter, outname));
            };
            for (String alias : slots ? List.of("millslots", "mills") : List.of("milldrills", "milld")) interpreter.register(alias, mill);
        }
    }

    private static Path filePath(String text) throws TclException {
        try { return Path.of(text); }
        catch (java.nio.file.InvalidPathException error) { throw new TclException("Invalid file path: " + text); }
    }

    private static String fileName(Path file) {
        return file.getFileName() == null ? file.toString() : file.getFileName().toString();
    }

    private void registerOpenProject(TclInterpreter interpreter) {
        interpreter.register("open_project", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of("force"));
            requirePositionals(args, 1, 1);
            try { host.openProject(Path.of(args.positional(0)),displayBoolean(args,"force",false)); }
            catch (IOException | java.nio.file.InvalidPathException error) {
                throw new TclException("Could not open project: " + error.getMessage());
            }
            return "";
        });
    }

    private void registerJoins(TclInterpreter interpreter) {
        for (String alias : List.of("join_geometry", "join_geometries", "join_excellon", "join_excellons")) {
            interpreter.register(alias, (interp, words) -> {
                TclArgs args = TclArgs.parse(words);
                args.rejectUnknownOptions(java.util.Set.of());
                requirePositionals(args, 3, Integer.MAX_VALUE);
                String outname = args.positional(0);
                List<String> names = new ArrayList<>();
                for (int i = 1; i < args.positionalCount(); i++) names.add(args.positional(i));
                TclFlatcamHost.Kind kind = alias.startsWith("join_geo") ? TclFlatcamHost.Kind.GEOMETRY : TclFlatcamHost.Kind.EXCELLON;
                return creationResult(outname, host.join(kind, outname, names));
            });
        }
    }

    private void registerProjectAndDisplay(TclInterpreter interpreter) {
        interpreter.register("save_project", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of());
            requirePositionals(args, 1, 1);
            try { host.saveProject(Path.of(args.positional(0))); }
            catch (IOException | java.nio.file.InvalidPathException error) {
                throw new TclException("Could not save project: " + error.getMessage());
            }
            return "";
        });
        interpreter.register("plot_all", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of("plot_status", "use_thread"));
            requirePositionals(args, 0, 0);
            boolean visible = displayBoolean(args, "plot_status", true);
            displayBoolean(args, "use_thread", false); // Compatibility hint, never overrides FX scheduling.
            host.plotObjects(null, visible);
            return "";
        });
        interpreter.register("plot_objects", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of("plot_status"));
            requirePositionals(args, 1, 1);
            List<String> names = java.util.Arrays.stream(args.positional(0).split(",", -1))
                    .map(String::trim).filter(name -> !name.isEmpty()).distinct().toList();
            if (names.isEmpty()) throw new TclException("Expected at least one object name.");
            host.plotObjects(names, displayBoolean(args, "plot_status", true));
            return "";
        });
        interpreter.register("set_active", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of());
            requirePositionals(args, 1, 1);
            host.setActive(args.positional(0));
            return "";
        });
    }

    /** No eval and no silently treating a misspelled boolean as False. */
    private static boolean displayBoolean(TclArgs args, String option, boolean fallback) throws TclException {
        if (!args.has(option)) return fallback;
        return switch (args.requireOption(option).trim().toLowerCase(java.util.Locale.ROOT)) {
            case "true", "1", "yes", "on" -> true;
            case "false", "0", "no", "off" -> false;
            default -> throw new TclException("Option -" + option + " expects True/False or 1/0.");
        };
    }

    private void registerTransforms(TclInterpreter interpreter) {
        interpreter.register("rotate", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of("origin", "box"));
            requirePositionals(args, 2, 2);
            double angle = number(args.positional(1));
            String box = args.isPresent("box") ? args.requireOption("box") : null;
            String origin = box == null && args.isPresent("origin") ? args.requireOption("origin") : "center";
            TclTransformRequest.Reference ref = box != null ? TclTransformRequest.Reference.BOX : switch (origin) {
                case "origin" -> TclTransformRequest.Reference.ORIGIN;
                case "center" -> TclTransformRequest.Reference.CENTER;
                case "min_bounds" -> TclTransformRequest.Reference.MIN_BOUNDS;
                default -> TclTransformRequest.Reference.POINT;
            };
            double[] point = ref == TclTransformRequest.Reference.POINT ? point(origin) : new double[]{0, 0};
            return transform(args, TclTransformRequest.Operation.ROTATE, angle, 0, ref, point[0], point[1], box);
        });
        interpreter.register("offset", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of("x", "y"));
            requirePositionals(args, 1, 3);
            double x = axisValue(args, "x", 1, 0), y = axisValue(args, "y", 2, 0);
            return transform(args, TclTransformRequest.Operation.OFFSET, x, y,
                    TclTransformRequest.Reference.ORIGIN, 0, 0, null);
        });
        interpreter.register("scale", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of("x", "y", "origin"));
            requirePositionals(args, 1, 2);
            double x, y;
            // Validate supplied options even when the positional uniform factor takes precedence.
            double axisX = optionNumber(args, "x", 1), axisY = optionNumber(args, "y", 1);
            if (args.positionalCount() == 2) x = y = number(args.positional(1));
            else {
                if (!args.isPresent("x") && !args.isPresent("y"))
                    throw new TclException("Expected a scale factor or -x/-y factors.");
                x = axisX; y = axisY;
            }
            String origin = args.isPresent("origin") ? args.requireOption("origin") : "center";
            TclTransformRequest.Reference ref = switch (origin) {
                case "origin" -> TclTransformRequest.Reference.ORIGIN;
                case "center" -> TclTransformRequest.Reference.CENTER;
                case "min_bounds" -> TclTransformRequest.Reference.MIN_BOUNDS;
                default -> TclTransformRequest.Reference.POINT;
            };
            double[] point = ref == TclTransformRequest.Reference.POINT ? point(origin) : new double[]{0, 0};
            return transform(args, TclTransformRequest.Operation.SCALE, x, y, ref, point[0], point[1], null);
        });
        interpreter.register("mirror", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of("axis", "box", "origin"));
            requirePositionals(args, 1, 1);
            String axis = args.isPresent("axis") ? args.requireOption("axis") : "Y";
            if (!axis.equalsIgnoreCase("X") && !axis.equalsIgnoreCase("Y"))
                throw new TclException("Mirror axis must be X or Y.");
            String box = args.isPresent("box") ? args.requireOption("box") : null;
            double[] point = box == null && args.isPresent("origin")
                    ? point(args.requireOption("origin")) : new double[]{0, 0};
            return transform(args, TclTransformRequest.Operation.MIRROR, axis.equalsIgnoreCase("X") ? 0 : 1, 0,
                    box == null ? TclTransformRequest.Reference.POINT : TclTransformRequest.Reference.BOX,
                    point[0], point[1], box);
        });
        interpreter.register("skew", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of("x", "y"));
            requirePositionals(args, 1, 1);
            return transform(args, TclTransformRequest.Operation.SKEW,
                    optionNumber(args, "x", 0), optionNumber(args, "y", 0),
                    TclTransformRequest.Reference.MIN_BOUNDS, 0, 0, null);
        });
    }

    private String transform(TclArgs args, TclTransformRequest.Operation op, double x, double y,
                             TclTransformRequest.Reference ref, double px, double py, String box) throws TclException {
        try { host.transform(args.positional(0), new TclTransformRequest(op, x, y, ref, px, py, box)); }
        catch (IllegalArgumentException error) { throw new TclException(error.getMessage()); }
        return "";
    }

    private static void requirePositionals(TclArgs args, int min, int max) throws TclException {
        if (args.positionalCount() < min || args.positionalCount() > max)
            throw new TclException("Expected " + min + (max == min ? "" : " to " + max) + " positional argument(s).");
    }

    private static double optionNumber(TclArgs args, String axis, double fallback) throws TclException {
        return args.isPresent(axis) ? number(args.requireOption(axis)) : fallback;
    }

    private static double axisValue(TclArgs args, String axis, int position, double fallback) throws TclException {
        if (args.isPresent(axis) && args.positionalCount() > position)
            throw new TclException("Specify " + axis + " either positionally or as an option, not both.");
        return args.isPresent(axis) ? number(args.requireOption(axis))
                : args.positionalCount() > position ? number(args.positional(position)) : fallback;
    }

    private static double number(String text) throws TclException {
        try {
            double value = Double.parseDouble(text.trim());
            if (!Double.isFinite(value)) throw new NumberFormatException();
            return value;
        } catch (NumberFormatException error) { throw new TclException("Expected a finite number, got: " + text); }
    }

    private static double[] point(String text) throws TclException {
        String value = text.trim();
        if (value.startsWith("(") && value.endsWith(")")) value = value.substring(1, value.length() - 1);
        String[] xy = value.split(",", -1);
        if (xy.length != 2) throw new TclException("Expected an origin in x,y or (x,y) format.");
        return new double[]{number(xy[0]), number(xy[1])};
    }

    /** Python's TclCommandOpenGerber: {@code open_gerber filename ?-outname name?}. */
    private void registerOpenGerber(TclInterpreter interpreter) {
        interpreter.register("open_gerber", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            String filename = args.positional(0);
            args.rejectUnknownOptions(java.util.Set.of("outname"));
            String outname = args.optionOrDefault("outname", baseName(filename));
            try {
                return creationResult(outname, host.openGerber(Path.of(filename), outname));
            } catch (IOException error) {
                throw new TclException("Could not open Gerber file: " + error.getMessage());
            }
        });
    }

    /** Python's TclCommandOpenExcellon: {@code open_excellon filename ?-outname name?}. */
    private void registerOpenExcellon(TclInterpreter interpreter) {
        interpreter.register("open_excellon", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            String filename = args.positional(0);
            args.rejectUnknownOptions(java.util.Set.of("outname"));
            String outname = args.optionOrDefault("outname", baseName(filename));
            try {
                return creationResult(outname, host.openExcellon(Path.of(filename), outname));
            } catch (IOException error) {
                throw new TclException("Could not open Excellon file: " + error.getMessage());
            }
        });
    }

    /** Python's TclCommandNewGeometry: {@code new_geometry ?name?} (default name "new_geo"). */
    private void registerNewGeometry(TclInterpreter interpreter) {
        interpreter.register("new_geometry", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            String name = args.positionalOrDefault(0, "new_geo");
            return creationResult(name, host.newEmptyGeometry(name));
        });
    }

    /**
     * Python's TclCommandDelete: {@code delete|del ?name? ?-f ?value??} - a missing name deletes
     * every object. {@code -f} (force) is accepted for compatibility but has no effect here: this
     * port has no "unsaved changes" confirmation step to force past.
     */
    private void registerDelete(TclInterpreter interpreter) {
        TclCommand delete = (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of("f"));
            if (args.positionalCount() == 0) {
                host.deleteAll();
            } else {
                host.delete(args.positional(0));
            }
            return "";
        };
        interpreter.register("delete", delete);
        interpreter.register("del", delete);
    }

    /** Python's TclCommandGetNames: {@code get_names} - every object name, one per line. */
    private void registerGetNames(TclInterpreter interpreter) {
        interpreter.register("get_names", (interp, words) -> String.join("\n", host.objectNames()));
    }

    /**
     * Python's TclCommandBbox: {@code bbox|bounding_box name ?-outname name? ?-margin n? ?-rounded bool?}.
     * Margin/rounded default to 0/false here rather than Python's Preferences-driven defaults
     * ({@code gerber_bboxmargin}/{@code gerber_bboxrounded}) - this port has no Tcl-visible
     * preferences system yet.
     */
    private void registerBbox(TclInterpreter interpreter) {
        TclCommand bbox = (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            String name = args.positional(0);
            args.rejectUnknownOptions(java.util.Set.of("outname", "margin", "rounded"));
            String outname = args.optionOrDefault("outname", name + "_bbox");
            double margin = args.doubleOrDefault("margin", 0.0);
            boolean rounded = args.booleanOrDefault("rounded", false);
            return creationResult(outname, host.newBoundingBoxGeometry(name, outname, margin, rounded));
        };
        interpreter.register("bbox", bbox);
        interpreter.register("bounding_box", bbox);
    }

    /**
     * Python's TclCommandBounds: {@code bounds|get_bounds objects} where {@code objects} is a
     * comma-separated name list with no spaces. Python returns a Tcl list of 4-element lists;
     * this dialect has no real nested-list format (see TclInterpreter's class doc), so each
     * object's "minX minY maxX maxY" is returned on its own line instead - still one value per
     * object, just newline- rather than list-nested.
     */
    private void registerBounds(TclInterpreter interpreter) {
        TclCommand bounds = (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            String objects = args.positional(0);
            List<String> names = new ArrayList<>();
            for (String part : objects.split(",")) {
                if (!part.isEmpty()) names.add(part);
            }
            if (names.isEmpty()) {
                throw new TclException("Expected a list of object names separated by comma. Got: " + objects);
            }
            List<String> lines = new ArrayList<>();
            for (String name : names) {
                Optional<double[]> objectBounds = host.boundsOf(name);
                if (objectBounds.isEmpty()) {
                    throw new TclException("Object not found: " + name);
                }
                double[] b = objectBounds.get();
                lines.add(b[0] + " " + b[1] + " " + b[2] + " " + b[3]);
            }
            return String.join("\n", lines);
        };
        interpreter.register("bounds", bounds);
        interpreter.register("get_bounds", bounds);
    }

    /**
     * Python's TclCommandIsolate: {@code isolate name -dia d ?-passes n? ?-overlap pct?
     * ?-combine bool? ?-iso_type 0|1|2? ?-outname name?}. {@code -dia} is required here (Python
     * falls back to a Preferences default this port does not expose to Tcl yet). {@code -combine}
     * is accepted but has no effect - see {@link TclFlatcamHost#isolate}. {@code -follow} is
     * recognized but not yet implemented.
     */
    private void registerIsolate(TclInterpreter interpreter) {
        interpreter.register("isolate", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            String name = args.positional(0);
            args.rejectUnknownOptions(java.util.Set.of("dia", "passes", "overlap", "combine",
                    "outname", "follow", "iso_type"));
            if (args.booleanOrDefault("follow", false)) {
                throw new TclException("isolate -follow is not yet supported in this port");
            }
            double dia = args.requireDouble("dia");
            int passes = args.intOrDefault("passes", 1);
            double overlapFraction = args.doubleOrDefault("overlap", 0.0) / 100.0;
            String outname = args.optionOrDefault("outname", name + "_iso");
            IsolationType type = switch (args.intOrDefault("iso_type", 2)) {
                case 0 -> IsolationType.EXTERIOR;
                case 1 -> IsolationType.INTERIOR;
                case 2 -> IsolationType.BOTH;
                default -> throw new TclException("iso_type must be 0, 1 or 2");
            };
            return creationResult(outname, host.isolate(name, outname, dia, passes, overlapFraction, type));
        });
    }

    /**
     * Python's TclCommandCutout: {@code cutout name -dia d -margin m -gapsize s ?-gaps tb|lr|4?
     * ?-outname name?}. Rectangular shape only - same as Python's own Tcl command (Free-form/Thin/
     * M-Bites have no Tcl exposure in Python either). {@code -dia}/{@code -gapsize} are required
     * here (no Preferences fallback); {@code -gaps} defaults to {@code "4"}.
     */
    private void registerCutout(TclInterpreter interpreter) {
        interpreter.register("cutout", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            String name = args.positional(0);
            args.rejectUnknownOptions(java.util.Set.of("dia", "margin", "gapsize", "gaps", "outname"));
            double dia = args.requireDouble("dia");
            double margin = args.doubleOrDefault("margin", 0.0);
            double gapSize = args.requireDouble("gapsize");
            String gapsText = args.optionOrDefault("gaps", "4");
            GapPattern gaps = switch (gapsText.toLowerCase(java.util.Locale.ROOT)) {
                case "tb" -> GapPattern.TB;
                case "lr" -> GapPattern.LR;
                case "4" -> GapPattern.FOUR;
                default -> throw new TclException("gaps must be 'tb', 'lr' or '4', got: " + gapsText);
            };
            String outname = args.optionOrDefault("outname", name + "_cutout");
            return creationResult(outname, host.cutoutRectangular(name, outname, dia, margin, gapSize, gaps));
        });
    }

    /**
     * Python's TclCommandCopperClear: {@code ncc|ncc_clear name -tooldia d1,d2,... (-all | -box ref)
     * ?-overlap pct? ?-margin m? ?-method standard|seed? ?-connect bool? ?-contour bool?
     * ?-rest bool? ?-outname name?}. Exactly one of {@code -all}/{@code -box} is required, same as
     * Python. {@code -order} and the Lines/Combo methods are not yet Tcl-exposed here.
     */
    private void registerNcc(TclInterpreter interpreter) {
        TclCommand ncc = (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            String name = args.positional(0);
            args.rejectUnknownOptions(java.util.Set.of("tooldia", "overlap", "margin", "method",
                    "connect", "contour", "rest", "all", "box", "outname"));
            List<Double> tools = new ArrayList<>();
            for (String part : args.requireOption("tooldia").split(",")) {
                if (!part.isEmpty()) tools.add(Double.parseDouble(part));
            }
            if (tools.isEmpty()) {
                throw new TclException("tooldia must list at least one diameter");
            }
            double overlapFraction = args.doubleOrDefault("overlap", 0.0) / 100.0;
            double margin = args.doubleOrDefault("margin", 0.0);
            String methodText = args.optionOrDefault("method", "standard");
            NccMethod method = switch (methodText.toLowerCase(java.util.Locale.ROOT)) {
                case "standard" -> NccMethod.STANDARD;
                case "seed" -> NccMethod.SEED;
                default -> throw new TclException("method must be 'standard' or 'seed', got: " + methodText);
            };
            boolean connect = args.booleanOrDefault("connect", false);
            boolean contour = args.booleanOrDefault("contour", false);
            boolean rest = args.booleanOrDefault("rest", false);
            boolean all = args.isPresent("all");
            boolean hasBox = args.has("box");
            if (all == hasBox) {
                throw new TclException("Expected either -box <value> or -all.");
            }
            NccBoundary boundary;
            if (all) {
                boundary = new NccBoundary.Itself();
            } else {
                String boxName = args.requireOption("box");
                Geometry boxGeometry = host.geometryOf(boxName)
                        .orElseThrow(() -> new TclException("Could not retrieve object: " + boxName));
                boundary = host.kindOf(boxName).filter(kind -> kind == TclFlatcamHost.Kind.GERBER).isPresent()
                        ? new NccBoundary.ReferenceGerber(boxGeometry)
                        : new NccBoundary.ReferenceGeometry(boxGeometry);
            }
            String outname = args.optionOrDefault("outname", name + (rest ? "_ncc" : "_ncc_rm"));
            return creationResult(outname, host.nccClear(name, outname, tools, overlapFraction, margin, method, connect, contour, rest, boundary));
        };
        interpreter.register("ncc", ncc);
        interpreter.register("ncc_clear", ncc);
    }

    /** Python's TclCommandPaint: -all, -single x,y or -box obj; omitted options take the Paint Tool defaults. */
    private void registerPaint(TclInterpreter interpreter) {
        interpreter.register("paint", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            if (args.positionalCount() < 1) throw new TclException("Expected the name of the object to paint.");
            String name = args.positional(0);
            args.rejectUnknownOptions(java.util.Set.of("tooldia", "overlap", "order", "offset", "method",
                    "connect", "contour", "all", "single", "ref", "box", "outname"));
            List<Double> tools = null;
            if (args.has("tooldia")) {
                tools = new ArrayList<>();
                for (String part : args.requireOption("tooldia").split(",")) {
                    if (part.isBlank()) continue;
                    try { tools.add(Double.parseDouble(part.trim())); }
                    catch (NumberFormatException bad) { throw new TclException("Invalid tool diameter: " + part); }
                }
                if (tools.isEmpty()) throw new TclException("tooldia must list at least one diameter");
            }
            Double overlap = args.has("overlap") ? args.doubleOrDefault("overlap", 0) : null;
            Double offset = args.has("offset") ? args.doubleOrDefault("offset", 0) : null;
            NccMethod method = null;
            if (args.has("method")) {
                String text = args.requireOption("method").toLowerCase(java.util.Locale.ROOT);
                method = switch (text) {
                    case "standard" -> NccMethod.STANDARD;
                    case "seed" -> NccMethod.SEED;
                    case "lines" -> NccMethod.LINES;
                    case "laser_lines" -> throw new TclException("Method 'laser_lines' needs Gerber apertures and is not available.");
                    default -> NccMethod.COMBO;
                };
            }
            org.flatcam.cam.ncc.NccOrder order = null;
            if (args.has("order")) {
                String text = args.requireOption("order").toLowerCase(java.util.Locale.ROOT);
                order = switch (text) {
                    case "no" -> org.flatcam.cam.ncc.NccOrder.NONE;
                    case "fwd" -> org.flatcam.cam.ncc.NccOrder.FORWARD;
                    case "rev" -> org.flatcam.cam.ncc.NccOrder.REVERSE;
                    default -> throw new TclException("Option order can be 'no', 'fwd' or 'rev', got '" + text + "'.");
                };
            }
            Boolean connect = args.has("connect") ? args.booleanOrDefault("connect", false) : null;
            Boolean contour = args.has("contour") ? args.booleanOrDefault("contour", false) : null;
            boolean all = args.isPresent("all");
            double[] single = null;
            String box = null;
            if (!all && args.has("single")) {
                String[] xy = args.requireOption("single").split(",");
                try {
                    if (xy.length != 2) throw new NumberFormatException();
                    single = new double[] {Double.parseDouble(xy[0].trim()), Double.parseDouble(xy[1].trim())};
                } catch (NumberFormatException bad) {
                    throw new TclException("Expected a tuple value like -single 3.2,0.1.");
                }
            } else if (!all && args.has("box")) {
                box = args.requireOption("box");
            } else if (!all) {
                throw new TclException("None of the following args: 'box', 'single', 'all' were used. Paint failed.");
            }
            String outname = args.optionOrDefault("outname", name + "_paint");
            var request = new TclFlatcamHost.PaintRequest(tools, overlap, offset, method, connect, contour, order,
                    all, single, box);
            return creationResult(outname, host.paint(name, request, outname));
        });
    }

    /**
     * Python's TclCommandCncjob: {@code cncjob name -dia d -z_cut c -z_move m -feedrate f
     * ?-feedrate_z fz? ?-feedrate_rapid fr? ?-outname name?}. Only this reduced flag set is
     * covered here - see {@link TclFlatcamHost#cncjob}. {@code -feedrate_z} defaults to
     * {@code -feedrate} and {@code -feedrate_rapid} defaults to 0 (automatic), both this port's
     * own simplification, not Python's Preferences defaults.
     */
    private void registerCncjob(TclInterpreter interpreter) {
        interpreter.register("cncjob", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            String name = args.positional(0);
            args.rejectUnknownOptions(java.util.Set.of("dia", "z_cut", "z_move", "feedrate",
                    "feedrate_z", "feedrate_rapid", "outname", "tooldb", "dbpath"));
            var db = args.isPresent("tooldb") ? named(millingTools(args), args.requireOption("tooldb"),
                    org.flatcam.app.project.LegacyToolsDatabase.MillingTool::name) : null;
            var p = db == null ? null : db.parameters();
            double dia = db == null ? args.requireDouble("dia") : args.doubleOrDefault("dia", db.diameter());
            double zCut = db == null ? args.requireDouble("z_cut") : args.doubleOrDefault("z_cut", p.cutZ());
            double zMove = db == null ? args.requireDouble("z_move") : args.doubleOrDefault("z_move", p.safeZ());
            double feedrate = db == null ? args.requireDouble("feedrate") : args.doubleOrDefault("feedrate", p.feedRate());
            double feedrateZ = args.doubleOrDefault("feedrate_z", db == null ? feedrate : p.feedRateZ());
            double feedrateRapid = args.doubleOrDefault("feedrate_rapid", db == null ? 0.0 : p.rapidFeedRate());
            String outname = args.optionOrDefault("outname", name + "_cnc");
            return creationResult(outname, host.cncjob(name, outname, dia, zCut, zMove, feedrate, feedrateZ, feedrateRapid));
        });
    }

    /**
     * Python's TclCommandDrillcncjob. Explicit finite {@code -drillz}/{@code -travelz} coordinates
     * follow the selected Z policy; {@code -feedrate_z} must be positive. These required values
     * have no implicit preference fallback in this Terminal.
     */
    private void registerDrillcncjob(TclInterpreter interpreter) {
        interpreter.register("drillcncjob", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of("drilled_dias", "drillz", "dpp", "travelz", "feedrate_z",
                    "feedrate_rapid", "spindlespeed", "toolchangez", "toolchangexy", "startz", "endz", "endxy",
                    "dwelltime", "pp", "opt_type", "diatol", "muted", "outname", "tooldb", "dbpath"));
            requirePositionals(args, 1, 1);
            String name = args.positional(0);
            var db = args.isPresent("tooldb") ? named(drillTools(args), args.requireOption("tooldb"),
                    org.flatcam.app.project.LegacyToolsDatabase.DrillTool::name).parameters() : null;
            List<Double> diameters = new ArrayList<>();
            String drilled = args.optionOrDefault("drilled_dias", "all").trim();
            if (!drilled.equalsIgnoreCase("all")) {
                for (String part : drilled.split(",")) {
                    if (part.isBlank()) continue;
                    double dia = number(part);
                    if (dia <= 0) throw new TclException("drilled_dias must list positive diameters, got: " + part);
                    diameters.add(dia);
                }
                if (diameters.isEmpty()) throw new TclException("drilled_dias must list at least one diameter.");
            }
            Double tolerance = null;
            if (args.isPresent("diatol")) {
                double percent = number(args.requireOption("diatol"));
                tolerance = Math.max(0.0, Math.min(100.0, percent)) / 100.0;
            }
            double drillZ = db != null && !args.isPresent("drillz") ? db.cutZ() : number(args.requireOption("drillz"));
            boolean machinist=MachiningZInput.currentPolicy()==org.flatcam.cam.gcode.MachiningZPolicy.MACHINIST;
            if(!machinist && drillZ==0) throw new TclException("drillz cannot be zero in standard mode.");
            // Preserve the signed request; the real host applies its captured Z policy and reports conversions.
            double travelZ = db != null && !args.isPresent("travelz") ? db.safeZ() : number(args.requireOption("travelz"));
            if(!machinist && travelZ==0) throw new TclException("travelz cannot be zero in standard mode.");
            double feedZ = db != null && !args.isPresent("feedrate_z") ? db.feedRate() : positive(args, "feedrate_z");
            boolean multiDepth = args.isPresent("dpp") || db != null && db.multiDepth();
            double dpp = !multiDepth ? 0 : args.isPresent("dpp") ? positive(args, "dpp") : db.depthPerPass();
            double rapid = args.isPresent("feedrate_rapid") ? number(args.requireOption("feedrate_rapid")) : 0;
            if (rapid < 0) throw new TclException("feedrate_rapid cannot be negative.");
            int spindle = args.intOrDefault("spindlespeed", db == null ? 0 : db.spindleSpeedRpm());
            if (spindle < 0) throw new TclException("spindlespeed cannot be negative.");
            boolean toolChange = args.isPresent("toolchangez");
            double toolChangeZ = toolChange ? number(args.requireOption("toolchangez")) : travelZ;
            if(!machinist && toolChange && toolChangeZ<=0) throw new TclException("toolchangez must be positive in standard mode.");
            double[] toolChangeXY = args.isPresent("toolchangexy") ? point(args.requireOption("toolchangexy")) : null;
            Double startZ = args.isPresent("startz") ? number(args.requireOption("startz")) : null;
            if(!machinist && startZ!=null && startZ<0) throw new TclException("startz cannot be negative in standard mode.");
            double endZ = args.isPresent("endz") ? number(args.requireOption("endz")) : travelZ;
            double[] endXY = args.isPresent("endxy") ? point(args.requireOption("endxy")) : null;
            boolean dwell = args.isPresent("dwelltime") || db != null && db.dwell();
            double dwellSeconds = !dwell ? 0 : args.isPresent("dwelltime") ? number(args.requireOption("dwelltime")) : db.dwellSeconds();
            if (dwellSeconds < 0) throw new TclException("dwelltime cannot be negative.");
            String optType = args.optionOrDefault("opt_type", "B").trim().toUpperCase(java.util.Locale.ROOT);
            if (!List.of("B", "M", "T").contains(optType))
                throw new TclException("opt_type must be B, M or T, got: " + optType);
            org.flatcam.cam.gcode.GCodePreprocessor pp = args.isPresent("pp")
                    ? preprocessor(args.requireOption("pp")) : org.flatcam.cam.gcode.GCodePreprocessor.FX_PORTABLE;
            String outname = args.optionOrDefault("outname", name + "_cnc");
            TclDrillRequest request = new TclDrillRequest(diameters, tolerance, -drillZ, multiDepth, dpp, travelZ,
                    feedZ, rapid, spindle, toolChange, toolChangeZ, toolChangeXY, startZ, endZ, endXY, dwell,
                    dwellSeconds, pp, true);
            return creationResult(outname, host.drillcncjob(name, outname, request));
        });
    }

    // FX extension: -tooldb <name> fills the options left out from a Tools Database entry; -dbpath picks the file.
    // Values are used as stored: like the UI, the database is not converted to the object's units.
    private List<org.flatcam.app.project.LegacyToolsDatabase.MillingTool> millingTools(TclArgs args) throws TclException {
        try { return org.flatcam.app.project.LegacyToolsDatabase.millingTools(host.toolsDatabase(args.optionOrDefault("dbpath", null))); }
        catch (IOException error) { throw new TclException("Invalid Tools Database: " + error.getMessage()); }
    }

    private List<org.flatcam.app.project.LegacyToolsDatabase.DrillTool> drillTools(TclArgs args) throws TclException {
        try { return org.flatcam.app.project.LegacyToolsDatabase.drillTools(host.toolsDatabase(args.optionOrDefault("dbpath", null))); }
        catch (IOException error) { throw new TclException("Invalid Tools Database: " + error.getMessage()); }
    }

    static <T> T named(List<T> tools, String wanted, java.util.function.Function<T, String> name) throws TclException {
        List<T> matches = tools.stream().filter(tool -> name.apply(tool).equals(wanted)).toList();
        if (matches.isEmpty()) throw new TclException("No Tools Database entry of this kind is named: " + wanted);
        if (matches.size() > 1) throw new TclException("More than one Tools Database entry is named: " + wanted);
        return matches.getFirst();
    }

    private static double positive(TclArgs args, String option) throws TclException {
        double value = number(args.requireOption(option));
        if (value <= 0) throw new TclException(option + " must be positive, got: " + value);
        return value;
    }

    /** Accepts the Python profile name (e.g. GRBL_11, default, Marlin) or this port's enum name. */
    static org.flatcam.cam.gcode.GCodePreprocessor preprocessor(String text) throws TclException {
        String wanted = text.trim();
        for (var profile : org.flatcam.cam.gcode.GCodePreprocessor.values()) {
            String python = profile == org.flatcam.cam.gcode.GCodePreprocessor.FX_PORTABLE ? null
                    : profile.label().split(" \\(")[0];
            if (profile.name().equalsIgnoreCase(wanted) || wanted.equalsIgnoreCase(python)) return profile;
        }
        throw new TclException("Unknown preprocessor: " + text);
    }

    /** Python's TclCommandExportGcode: {@code export_gcode name ?-preamble p? ?-postamble p?} - returns the G-code text. */
    private void registerExportGcode(TclInterpreter interpreter) {
        interpreter.register("export_gcode", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            String name = args.positional(0);
            args.rejectUnknownOptions(java.util.Set.of("preamble", "postamble"));
            return host.exportGcode(name, args.optionOrDefault("preamble", ""), args.optionOrDefault("postamble", ""));
        });
    }

    /**
     * Python's TclCommandWriteGCode: {@code write_gcode name filename ?-preamble p? ?-postamble p?
     * ?-muted bool?}. {@code -muted} is accepted for compatibility but has no effect: this port
     * always raises a {@link TclException} on failure rather than silently returning.
     */
    private void registerWriteGcode(TclInterpreter interpreter) {
        interpreter.register("write_gcode", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            String name = args.positional(0);
            String filename = args.positional(1);
            args.rejectUnknownOptions(java.util.Set.of("preamble", "postamble", "muted"));
            try {
                host.writeGcode(name, Path.of(filename), args.optionOrDefault("preamble", ""),
                        args.optionOrDefault("postamble", ""));
            } catch (IOException error) {
                throw new TclException("Operation failed: " + error.getMessage());
            }
            return "";
        });
    }

    /** Python TclCommandExportExcellon aliases; FX requires the otherwise optional filename explicitly. */
    private void registerExportExcellon(TclInterpreter interpreter) {
        TclCommand export = (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of());
            requirePositionals(args, 2, 2);
            String filename = args.positional(1);
            if (filename.isBlank()) throw new TclException("Expected an explicit Excellon destination filename.");
            try { host.exportExcellon(args.positional(0), Path.of(filename)); }
            catch (IOException | java.nio.file.InvalidPathException error) {
                throw new TclException("Could not export Excellon: " + error.getMessage());
            }
            return "";
        };
        for (String alias : List.of("export_excellon", "export_exc", "ee")) interpreter.register(alias, export);
    }

    /** Python TclCommandExportGerber/ExportSVG, without their implicit destination fallback. */
    private void registerDrawingExports(TclInterpreter interpreter) {
        TclCommand gerber = (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of());
            requirePositionals(args, 2, 2);
            try { host.exportGerber(args.positional(0), exportDestination(args.positional(1))); }
            catch (IOException | java.nio.file.InvalidPathException error) {
                throw new TclException("Could not export Gerber: " + error.getMessage());
            }
            return "";
        };
        for (String alias : List.of("export_gerber", "export_grb", "egr")) interpreter.register(alias, gerber);
        interpreter.register("export_svg", (interp, words) -> {
            TclArgs args = TclArgs.parse(words);
            args.rejectUnknownOptions(java.util.Set.of("scale_stroke_factor"));
            requirePositionals(args, 2, 3);
            if (args.positionalCount() == 3 && args.isPresent("scale_stroke_factor"))
                throw new TclException(I18n.text("ui.c82380709055"));
            double factor = args.positionalCount() == 3 ? number(args.positional(2))
                    : args.isPresent("scale_stroke_factor") ? args.requireDouble("scale_stroke_factor") : 0;
            if (!Double.isFinite(factor) || factor > Double.MAX_VALUE / 2)
                throw new TclException("scale_stroke_factor must be finite and produce a finite stroke width.");
            try { host.exportSvg(args.positional(0), exportDestination(args.positional(1)), factor); }
            catch (IOException | java.nio.file.InvalidPathException error) {
                throw new TclException("Could not export SVG: " + error.getMessage());
            }
            return "";
        });
    }

    private static Path exportDestination(String filename) throws TclException {
        if (filename.isBlank()) throw new TclException("Expected an explicit export destination filename.");
        return Path.of(filename);
    }

    private static String baseName(String filename) {
        String normalized = filename.replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        return slash >= 0 ? normalized.substring(slash + 1) : normalized;
    }
}

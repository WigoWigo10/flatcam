package org.flatcam.fx;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.flatcam.cam.cutout.GapPattern;
import org.flatcam.cam.isolation.IsolationType;
import org.flatcam.cam.ncc.NccBoundary;
import org.flatcam.cam.ncc.NccMethod;
import org.flatcam.cam.tcl.TclException;
import org.locationtech.jts.geom.Geometry;

/**
 * What {@link TclFlatcamCommands} needs from the live FX session - object creation, lookup by
 * name, deletion, persistence and display - kept as a narrow interface so the commands' own argument handling and
 * error messages can be unit-tested with a fake implementation, without a JavaFX {@code Scene}.
 * {@link MainWindow} is the real implementation, backed by its per-type {@code TreeItem} maps.
 *
 * <p>Python FlatCAM resolves every Tcl command's object argument through one shared
 * {@code self.app.collection.get_by_name(name)}, regardless of kind (Gerber/Excellon/Geometry/
 * CNCJob all live in the same {@code collection}). This interface's {@link #find} mirrors that:
 * one name lookup across every kind, returning which kind it was.
 */
interface TclFlatcamHost {

    /** Replaces the project only after complete worker preparation and validation. */
    void openProject(Path file) throws IOException, TclException;
    default void openProject(Path file,boolean discardUnsaved) throws IOException,TclException {
        if(discardUnsaved)throw new TclException(I18n.text("ui.8db730ce3263"));
        openProject(file);
    }

    /** Writes a consistent snapshot using the menu's formats; checks cancellation before replacing the destination. */
    void saveProject(Path file) throws IOException, TclException;

    /** Sets visibility for all objects (null names), or a fully validated named batch. */
    void plotObjects(List<String> names, boolean visible) throws TclException;

    /** Adds an object to the current selection, like Python collection.set_active; does not enable its plot. */
    void setActive(String name) throws TclException;

    /** Updates one Gerber/Excellon/Geometry in place, preserving its name and settings. */
    void transform(String name, TclTransformRequest request) throws TclException;

    /** Creates a joined Geometry/Excellon, retaining source objects and validating publication after worker preparation. */
    String join(Kind kind, String outname, List<String> names) throws TclException;

    enum Kind { GERBER, EXCELLON, GEOMETRY, CNC_JOB }

    record ObjectRef(Kind kind, String name) {
    }

    /** Opens and parses a Gerber file, adds it to the project, and returns the name it was given. */
    String openGerber(Path file, String outname) throws IOException;

    /** Opens and parses an Excellon file, adds it to the project, and returns the name it was given. */
    String openExcellon(Path file, String outname) throws IOException;

    /** Every object name currently in the project, across every kind - Python's {@code collection.get_names()}. */
    List<String> objectNames();

    Optional<ObjectRef> find(String name);

    /** Deletes one named object; a name that does not resolve to anything is silently ignored. */
    void delete(String name);

    void deleteAll();

    /** {@code [minX, minY, maxX, maxY]}, if {@code name} resolves to an object with a boundable geometry. */
    Optional<double[]> boundsOf(String name);

    /** Creates an empty Geometry object - Python's {@code new_object('geometry', name, lambda x, y: None)}. */
    String newEmptyGeometry(String name);

    /**
     * Creates a new Geometry object that is {@code name}'s envelope, expanded by {@code margin} -
     * Python's {@code bbox} command. {@code rounded} keeps the margin's round corners (a buffered
     * envelope) instead of squaring them back off.
     */
    String newBoundingBoxGeometry(String sourceName, String outname, double margin, boolean rounded)
            throws TclException;

    /** The kind of a resolvable name - used to decide how {@code -box <name>} should reference it for NCC. */
    Optional<Kind> kindOf(String name);

    /** The "natural" geometry for CAM operations: Gerber/Excellon solid geometry, a Geometry's own, or a CNC Job's cut geometry. */
    Optional<Geometry> geometryOf(String name);

    /**
     * Python's {@code isolate}: creates isolation routing Geometry for a Gerber. Always produces
     * one combined Geometry object regardless of pass count - Python's {@code -combine False}
     * (one Geometry object per pass) is not supported here.
     */
    String isolate(String sourceName, String outname, double toolDiameter, int passes,
                   double overlapFraction, IsolationType type) throws TclException;

    /** Python's {@code cutout}: rectangular board cutout only (Free-form/Thin/M-Bites are not Tcl-exposed in Python either). */
    String cutoutRectangular(String sourceName, String outname, double toolDiameter, double margin,
                             double gapSize, GapPattern gaps) throws TclException;

    /**
     * Python's {@code ncc}/{@code ncc_clear}: non-copper clearing. {@code order} (Python's
     * {@code fwd}/{@code rev}/{@code no}) and the Lines/Combo methods beyond Standard/Seed are not
     * yet exposed here.
     */
    String nccClear(String sourceName, String outname, List<Double> toolDiameters, double overlapFraction,
                    double margin, NccMethod method, boolean connect, boolean contour, boolean rest,
                    NccBoundary boundary) throws TclException;

    /**
     * Python's {@code cncjob}: converts a Geometry object into a CNC Job. Only the most common
     * flags are covered (tool diameter, Z cut/move, the three feedrates); toolchange, dwell,
     * multidepth, end/park position and preprocessor selection are not yet Tcl-exposed here.
     * {@code zCut} is a finite negative Z coordinate, not the positive internal cut depth.
     */
    String cncjob(String sourceName, String outname, double toolDiameter, double zCut, double zMove,
                 double feedrate, double feedrateZ, double feedrateRapid) throws TclException;

    /** Python's {@code export_gcode}: returns a CNC Job's G-code text, with optional preamble/postamble. */
    String exportGcode(String cncJobName, String preamble, String postamble) throws TclException;

    /** Python's {@code write_gcode}: saves a CNC Job's G-code (with optional preamble/postamble) to a file. */
    void writeGcode(String cncJobName, Path outputFile, String preamble, String postamble) throws TclException, IOException;

    /** Exports current Excellon drills/slots using the UI format, with explicit destination and guarded publication. */
    void exportExcellon(String name, Path outputFile) throws TclException, IOException;

    /** Current resolved Gerber image, using the remembered UI coordinate format. */
    void exportGerber(String name, Path outputFile) throws TclException, IOException;

    /** Current object drawing in source units; <=0 selects automatic stroke width, as in Python. */
    void exportSvg(String name, Path outputFile, double scaleStrokeFactor) throws TclException, IOException;

    /**
     * Python's {@code drillcncjob}: Excellon drills/slots of the selected tools into a CNC Job, tools in
     * ascending diameter order (Python's {@code order='fwd'}). Returns the published (possibly suffixed) name.
     */
    String drillcncjob(String sourceName, String outname, TclDrillRequest request) throws TclException;

    /**
     * FX extension for {@code -tooldb}: the Tools Database JSON read from {@code path}, or from the
     * database last opened in the UI when {@code path} is null. Never opens a dialog.
     */
    default org.json.JSONObject toolsDatabase(String path) throws TclException {
        throw new TclException("The Tools Database is not available in this Terminal.");
    }

    /**
     * Python's add_circle/add_rectangle/add_polygon/add_polyline: appends {@code shape} to an existing
     * Geometry, both to its solid geometry and to its first tool (camlib's tool 1). Returns nothing.
     */
    default void addPrimitive(String geometryName, Geometry shape) throws TclException {
        throw new TclException("Adding shapes is not available in this session.");
    }

    /** Python's open_svg/import_svg/open_dxf: imports a drawing as Geometry or Gerber in the session units. */
    default String openDrawing(Path file, boolean dxf, boolean asGerber, String outname) throws IOException, TclException {
        throw new TclException("Opening drawings is not available in this session.");
    }

    /**
     * Python's panelize: repeats a Gerber, Excellon or Geometry on a columns x rows grid whose step is the box
     * object's size (the source itself when {@code boxName} is null) plus the spacing. Returns the published name.
     */
    default String panelize(String sourceName, String boxName, int columns, int rows, double spacingColumns,
                            double spacingRows, String outname) throws TclException {
        throw new TclException("Panelizing is not available in this session.");
    }

    /**
     * Python's milldrills/millslots: centre-line Geometry to mill the holes ({@code slots} false) or slots of an
     * Excellon with a smaller end mill. {@code diameters} null means every tool that has holes/slots of that kind;
     * otherwise each value must match a tool, exactly at 4 decimals or within {@code tolerancePercent} (relative).
     * {@code millDiameter} null uses the Milling Tool default. Returns the published name.
     */
    default String millHoles(String sourceName, boolean slots, List<Double> diameters, Double tolerancePercent,
                             Double millDiameter, String outname) throws TclException {
        throw new TclException("Milling holes is not available in this session.");
    }

    /** Python's open_gcode: reads a G-code file into a CNC Job with its preview. */
    default String openGcode(Path file, String outname) throws IOException, TclException {
        throw new TclException("Opening G-code is not available in this session.");
    }

    /**
     * Python's paint request. Null values take the Paint Tool defaults. Exactly one area mode: {@code all},
     * {@code single} (a point inside the polygon to paint) or {@code boxName} (paint only inside that object).
     */
    record PaintRequest(List<Double> toolDiameters, Double overlapPercent, Double offset,
                        org.flatcam.cam.ncc.NccMethod method, Boolean connect, Boolean contour,
                        org.flatcam.cam.ncc.NccOrder order, boolean all, double[] single, String boxName) { }

    /** Python's paint: fills polygons of a Gerber or Geometry with toolpaths. Returns the published name. */
    default String paint(String sourceName, PaintRequest request, String outname) throws TclException {
        throw new TclException("Painting is not available in this session.");
    }
}

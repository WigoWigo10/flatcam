package org.flatcam.fx;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Thin wrapper over {@link Preferences} (JDK-native, no extra dependency)
 * for the shell state users asked to have remembered across sessions:
 * selected theme, window size, split-pane divider positions, plot status-bar controls, and the last
 * folder used to open a Gerber/Excellon file. Not a general settings/preferences
 * system - the real one (per-object options, import/export, factory
 * defaults - see docs/interface/UI_INVENTORY.md section 4) is much bigger scope and
 * belongs to a later phase; this is only what Fase 1's shell itself needs
 * to remember about its own layout.
 *
 * <p>Every write calls {@link Preferences#flush()} - relying on the JVM
 * shutdown path to persist buffered writes turned out not to be safe
 * enough in practice (a split-divider drag saved only on the main window's
 * close handler was silently lost).
 */
final class AppPreferences {

    private static final Logger LOG = System.getLogger(AppPreferences.class.getName());
    private static final Preferences PREFS = Preferences.userNodeForPackage(AppPreferences.class);

    private static final String KEY_THEME = "theme";
    private static final String KEY_SPLASH = "showStartupSplash";
    private static final String KEY_LANGUAGE = "uiLanguage";
    private static final String KEY_WINDOW_WIDTH = "windowWidth";
    private static final String KEY_WINDOW_HEIGHT = "windowHeight";
    private static final String KEY_WINDOW_SCREEN_ID = "windowScreenId";
    private static final String KEY_WINDOW_SCREEN_X = "windowScreenX";
    private static final String KEY_WINDOW_SCREEN_Y = "windowScreenY";
    private static final String KEY_WINDOW_SCREEN_WIDTH = "windowScreenWidth";
    private static final String KEY_WINDOW_SCREEN_HEIGHT = "windowScreenHeight";
    private static final String KEY_SPLIT_HORIZONTAL = "splitHorizontal";
    private static final String KEY_SPLIT_HORIZONTAL_SCREEN_PREFIX = "splitHorizontal_";
    private static final String KEY_SPLIT_VERTICAL = "splitVertical";
    private static final String KEY_CONSOLE_OPEN = "consoleOpen";
    private static final String KEY_GRID_SNAP = "gridSnap";
    private static final String KEY_GRID_VISIBLE = "gridVisible";
    private static final String KEY_GRID_X = "gridX";
    private static final String KEY_GRID_Y = "gridY";
    private static final String KEY_GRID_LINKED = "gridLinked";
    private static final String KEY_AXIS_VISIBLE = "axisVisible";
    private static final String KEY_HUD_VISIBLE = "hudVisible";
    private static final String KEY_WORKSPACE_VISIBLE = "workspaceVisible";
    private static final String KEY_LAST_CAM_DIR = "lastCamDirectory";
    private static final String KEY_LAST_PROJECT_DIR = "lastProjectDirectory";

    private AppPreferences() {
    }

    static RecentFiles recentFiles() { return new RecentFiles(PREFS.node("recentFiles")); }

    static String loadToolsDatabasePath() { return PREFS.get("toolsDatabasePath", ""); }

    static void saveToolsDatabasePath(java.nio.file.Path path) {
        PREFS.put("toolsDatabasePath", path.toAbsolutePath().normalize().toString());
        flush();
    }

    static ThemeOption loadTheme() { return loadTheme(ThemeOption.DEFAULT); }

    static ThemeOption loadTheme(ThemeOption fallback) {
        String name = PREFS.get(KEY_THEME, null);
        return ThemeOption.fromSavedName(name, fallback);
    }

    static boolean loadSplashScreen() { return PREFS.getBoolean(KEY_SPLASH,true); }
    static UiLanguage loadLanguage() { return UiLanguage.fromTag(PREFS.get(KEY_LANGUAGE, UiLanguage.PT_BR.tag)); }
    static void saveLanguage(UiLanguage language) { PREFS.put(KEY_LANGUAGE, language.tag); flush(); }
    static UiNumbers.Settings loadNumericSettings() {
        String units = PREFS.get("initialUnits", "MM");
        if (!units.equals("MM") && !units.equals("IN")) units = "MM";
        int mm = PREFS.getInt("displayDecimalsMetric",4), in = PREFS.getInt("displayDecimalsInch",4);
        return new UiNumbers.Settings(units,UiNumbers.validPrecision(mm) ? mm : 4,UiNumbers.validPrecision(in) ? in : 4);
    }
    static void saveNumericSettings(UiNumbers.Settings settings) {
        PREFS.put("initialUnits",settings.initialUnits());
        PREFS.putInt("displayDecimalsMetric",settings.metricDecimals());
        PREFS.putInt("displayDecimalsInch",settings.inchDecimals());
        flush();
    }
    static void saveSplashScreen(boolean enabled) { PREFS.putBoolean(KEY_SPLASH,enabled); flush(); }
    static UiFonts.Settings loadFontSettings() {
        var defaults=UiFonts.Settings.DEFAULT;
        return new UiFonts.Settings(fontSize("uiFontSize",defaults.interfaceSize(),8),fontSize("textFontSize",defaults.textSize(),8),
                fontSize("axisFontSize",defaults.axisSize(),0),fontSize("hudFontSize",defaults.hudSize(),8));
    }
    private static int fontSize(String key,int fallback,int minimum) {
        int value=PREFS.getInt(key,fallback); return value>=minimum && value<=40 ? value : fallback;
    }
    static void saveFontSettings(UiFonts.Settings fonts) {
        PREFS.putInt("uiFontSize",fonts.interfaceSize()); PREFS.putInt("textFontSize",fonts.textSize());
        PREFS.putInt("axisFontSize",fonts.axisSize()); PREFS.putInt("hudFontSize",fonts.hudSize()); flush();
    }

    static void saveTheme(ThemeOption option) {
        PREFS.put(KEY_THEME, option.name());
        flush();
    }

    static double loadWindowWidth(double fallback) {
        return PREFS.getDouble(KEY_WINDOW_WIDTH, fallback);
    }

    static double loadWindowHeight(double fallback) {
        return PREFS.getDouble(KEY_WINDOW_HEIGHT, fallback);
    }

    static void saveWindowSize(double width, double height) {
        PREFS.putDouble(KEY_WINDOW_WIDTH, width);
        PREFS.putDouble(KEY_WINDOW_HEIGHT, height);
        flush();
    }

    record SavedWindowScreen(String deviceId, WindowScreenMatcher.Bounds bounds) {
    }

    static SavedWindowScreen loadWindowScreen() {
        String deviceId = PREFS.get(KEY_WINDOW_SCREEN_ID, null);
        if (deviceId == null || deviceId.isBlank()) {
            return null;
        }
        var bounds = new WindowScreenMatcher.Bounds(
                PREFS.getDouble(KEY_WINDOW_SCREEN_X, Double.NaN),
                PREFS.getDouble(KEY_WINDOW_SCREEN_Y, Double.NaN),
                PREFS.getDouble(KEY_WINDOW_SCREEN_WIDTH, Double.NaN),
                PREFS.getDouble(KEY_WINDOW_SCREEN_HEIGHT, Double.NaN));
        return bounds.valid() ? new SavedWindowScreen(deviceId, bounds) : null;
    }

    static void saveWindowScreen(String deviceId, WindowScreenMatcher.Bounds bounds) {
        if (deviceId == null || deviceId.isBlank() || bounds == null || !bounds.valid()) {
            return;
        }
        PREFS.put(KEY_WINDOW_SCREEN_ID, deviceId);
        PREFS.putDouble(KEY_WINDOW_SCREEN_X, bounds.x());
        PREFS.putDouble(KEY_WINDOW_SCREEN_Y, bounds.y());
        PREFS.putDouble(KEY_WINDOW_SCREEN_WIDTH, bounds.width());
        PREFS.putDouble(KEY_WINDOW_SCREEN_HEIGHT, bounds.height());
        flush();
    }

    static double loadSplitHorizontal(double fallback) {
        return PREFS.getDouble(KEY_SPLIT_HORIZONTAL, fallback);
    }

    /**
     * The sidebar divider width the user set the last time the window was on
     * THIS specific monitor - kept separate per screen (unlike the shared
     * {@link #loadSplitHorizontal(double)}) because this
     * app's two monitors can have very different resolutions/DPI, so one
     * fraction that looked right on one looked wrong-sized on the other.
     * Falls back to the shared (non-per-screen) value on a screen never seen
     * before, then to {@code fallback}.
     */
    static double loadSplitHorizontalForScreen(String screenId, double fallback) {
        return PREFS.getDouble(splitHorizontalScreenKey(screenId), loadSplitHorizontal(fallback));
    }

    static void saveSplitHorizontalForScreen(String screenId, double horizontal) {
        PREFS.putDouble(splitHorizontalScreenKey(screenId), horizontal);
        PREFS.putDouble(KEY_SPLIT_HORIZONTAL, horizontal);
        flush();
    }

    private static String splitHorizontalScreenKey(String screenId) {
        return KEY_SPLIT_HORIZONTAL_SCREEN_PREFIX + screenId.replaceAll("[^A-Za-z0-9]", "_");
    }

    static double loadSplitVertical(double fallback) {
        return PREFS.getDouble(KEY_SPLIT_VERTICAL, fallback);
    }

    static void saveSplitVertical(double vertical) {
        PREFS.putDouble(KEY_SPLIT_VERTICAL, vertical);
        flush();
    }

    /** Python's geometry_editor_milling_type: true = Climb ("cl", its default), false = Conventional ("cv"). */
    static boolean loadGeometryEditorClimb() {
        return PREFS.getBoolean("geometryEditorClimb", true);
    }

    static void saveGeometryEditorClimb(boolean climb) {
        PREFS.putBoolean("geometryEditorClimb", climb);
        flush();
    }

    /** Python's global_toolbar_view bit flags; by default only the File and Edit toolbars show. */
    static int loadToolbarView() {
        return PREFS.getInt("toolbarView", 3);
    }

    static void saveToolbarView(int flags) {
        PREFS.putInt("toolbarView", flags);
        flush();
    }

    static boolean loadConsoleOpen(boolean fallback) {
        return PREFS.getBoolean(KEY_CONSOLE_OPEN, fallback);
    }

    static void saveConsoleOpen(boolean open) {
        PREFS.putBoolean(KEY_CONSOLE_OPEN, open);
        flush();
    }

    record PlotStatusSettings(boolean gridSnap, boolean gridVisible,
                              double gridX, double gridY, boolean gridLinked,
                              boolean axisVisible, boolean hudVisible, boolean workspaceVisible) {
    }

    static PlotStatusSettings loadPlotStatusSettings() {
        double gridX = PREFS.getDouble(KEY_GRID_X, 1.0);
        double gridY = PREFS.getDouble(KEY_GRID_Y, 1.0);
        if (!Double.isFinite(gridX) || gridX <= 0) {
            gridX = 1.0;
        }
        if (!Double.isFinite(gridY) || gridY <= 0) {
            gridY = 1.0;
        }
        boolean linked = PREFS.getBoolean(KEY_GRID_LINKED, true);
        return new PlotStatusSettings(PREFS.getBoolean(KEY_GRID_SNAP, true),
                PREFS.getBoolean(KEY_GRID_VISIBLE, true), gridX,
                linked ? gridX : gridY, linked, PREFS.getBoolean(KEY_AXIS_VISIBLE, true),
                PREFS.getBoolean(KEY_HUD_VISIBLE, true), PREFS.getBoolean(KEY_WORKSPACE_VISIBLE, false));
    }

    static void savePlotStatusSettings(PlotStatusSettings settings) {
        PREFS.putBoolean(KEY_GRID_SNAP, settings.gridSnap());
        PREFS.putBoolean(KEY_GRID_VISIBLE, settings.gridVisible());
        PREFS.putDouble(KEY_GRID_X, settings.gridX());
        PREFS.putDouble(KEY_GRID_Y, settings.gridY());
        PREFS.putBoolean(KEY_GRID_LINKED, settings.gridLinked());
        PREFS.putBoolean(KEY_AXIS_VISIBLE, settings.axisVisible());
        PREFS.putBoolean(KEY_HUD_VISIBLE, settings.hudVisible());
        PREFS.putBoolean(KEY_WORKSPACE_VISIBLE, settings.workspaceVisible());
        flush();
    }

    /** Shared between Gerber and Excellon - they're almost always opened from the same fabrication folder. */
    static String loadLastCamDirectory(String fallback) {
        return PREFS.get(KEY_LAST_CAM_DIR, fallback);
    }

    static void saveLastCamDirectory(String path) {
        PREFS.put(KEY_LAST_CAM_DIR, path);
        flush();
    }

    static String loadLastProjectDirectory(String fallback) {
        return PREFS.get(KEY_LAST_PROJECT_DIR, fallback);
    }

    static void saveLastProjectDirectory(String path) {
        PREFS.put(KEY_LAST_PROJECT_DIR, path);
        flush();
    }

    /** Where {@link ToolDefaults} keeps the values the user changed (its own node, one key per setting). */
    static ToolDefaults.Store toolDefaultsStore() {
        Preferences node = PREFS.node("toolDefaults");
        return new ToolDefaults.Store() {
            @Override
            public String get(String key) {
                return node.get(key, null);
            }

            @Override
            public void put(String key, String value) {
                node.put(key, value);
                flush();
            }

            @Override
            public void remove(String key) {
                node.remove(key);
                flush();
            }
        };
    }

    /** Raw text setting (e.g. an export format encoded by its dialog); null when never saved. */
    static String loadText(String key) {
        return PREFS.get(key, null);
    }

    static void saveText(String key, String value) {
        PREFS.put(key, value);
        flush();
    }

    private static void flush() {
        try {
            PREFS.flush();
        } catch (BackingStoreException e) {
            LOG.log(Level.WARNING, "Could not persist preferences", e);
        }
    }
}

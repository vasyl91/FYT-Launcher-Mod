package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The launcher's code takes the preferences gated (HomePrefs, D-131): no setting of the creator reaches the stock
 * layout's screen, not even from a read that forgets to ask (round 36: an auto-hide left on in the creator hid the
 * stock bar's apps). Only the screens that edit the settings, which must show what is stored, and the start, which
 * copies and migrates the stored values, take them from PreferenceManager. A new place that does fails here: use
 * HomePrefs.of(context), or add the file below with the reason it must see what is stored.
 */
class HomePrefsSitesTest {

    private static final String RAW = "getDefaultSharedPreferences(";

    /** The files that read the stored preferences as they are, each with its reason. */
    private static final Map<String, String> RAW_ALLOWED = new HashMap<>();

    static {
        allow("com/android/launcher66/HomePrefs.java", "the gate itself");
        allow("com/android/launcher66/LauncherApplication.java",
                "the start: it opens the file early, sets the first defaults and migrates stored values");
        String settingsScreen = "a screen of the settings: it shows and edits what is stored";
        for (String name : new String[] {
                "AppListPipDialogFragment", "AppsGridSeekBarPreference", "BackgroundSelectorDialog",
                "BadgeCornerSeekBarPreference", "BadgeOffsetSeekBarPreference", "BadgePreviewPreference",
                "BadgeSizeSeekBarPreference", "BarIconsSeekBarPreference", "BarOrderFragment", "ColorPickerTargets",
                "CreatorScreen", "CustomPipRestartPreference", "DimmingPreferenceAdapter", "DrawViewAppStats",
                "DrawViewScreen", "DrawerAppsFragment", "DrawerTabsFragment", "GestureChoiceFragment", "GridSeekBarPreference",
                "LayoutSettings", "PageIndicatorDialog", "PageIndicatorEditor", "PopupChoices", "GridValueRow",
                "GridSampleView",
                "HorizontalBarHeightSeekBarPreference", "LogcatStopButton", "NotificationBadgesFragment",
                "SettingsActivity", "SettingsFragmentFirst", "SettingsFragmentSecond",
                "SettingsTextScaleSeekBarPreference", "VerticalBarWidthSeekBarPreference", "WallpaperPickerLauncher",
                "WidgetPageManager"}) {
            allow("com/android/launcher66/settings/" + name + ".java", settingsScreen);
        }
        allow("com/android/launcher66/settings/CanbusCodeInspector.java",
                "the creator's code inspector, started from its screen, with the screen's settings");
        allow("com/android/launcher66/settings/CanbusLibrary.java",
                "the CAN bus library's data: the user's own part is read as stored");
    }

    private static void allow(String path, String reason) {
        RAW_ALLOWED.put(path, reason);
    }

    /** The unit tests run in the module's folder (app/); a run from the repository's root is found too. */
    private static File sources() {
        for (File f : new File[] {new File("src/main/java"), new File("app/src/main/java")}) {
            if (f.isDirectory()) {
                return f;
            }
        }
        throw new IllegalStateException("src/main/java not found from " + new File(".").getAbsolutePath());
    }

    private static void collect(File dir, File root, List<String> found) throws IOException {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File f : children) {
            if (f.isDirectory()) {
                collect(f, root, found);
            } else if (f.getName().endsWith(".java") || f.getName().endsWith(".kt")) {
                String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                if (text.contains(RAW)) {
                    found.add(root.toPath().relativize(f.toPath()).toString().replace(File.separatorChar, '/'));
                }
            }
        }
    }

    @Test
    void onlyTheSettingsScreensReadTheStoredPreferencesAsTheyAre() throws IOException {
        File root = sources();
        List<String> found = new ArrayList<>();
        collect(root, root, found);
        List<String> wrong = new ArrayList<>();
        for (String path : found) {
            if (!RAW_ALLOWED.containsKey(path)) {
                wrong.add(path);
            }
        }
        Collections.sort(wrong);
        assertTrue(wrong.isEmpty(), "take the preferences through HomePrefs.of(context) (D-131), not "
                + "PreferenceManager, in: " + wrong);
    }

    @Test
    void everyFileOfTheListStillExists() {
        File root = sources();
        List<String> gone = new ArrayList<>();
        for (String path : RAW_ALLOWED.keySet()) {
            if (!new File(root, path).isFile()) {
                gone.add(path);
            }
        }
        assertTrue(gone.isEmpty(), "files no longer there, take them off the list: " + gone);
    }
}

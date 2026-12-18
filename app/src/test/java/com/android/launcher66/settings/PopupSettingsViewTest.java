package com.android.launcher66.settings;

import com.android.launcher66.LauncherStrictMode;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.SharedPreferences;
import android.os.Looper;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SeekBarPreference;
import com.android.launcher66.PopupAction;
import com.android.launcher66.PopupAppearance;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class, qualifiers = "w400dp-h800dp-port-mdpi")
public class PopupSettingsViewTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private ActivityController<SettingsActivity> controller;
    private SettingsActivity activity;
    private SharedPreferences prefs;
    private SettingsFragmentFirst parent;

    @Before public void openSettings() {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).apply();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        activity = controller.get();
        idle();
        parent = (SettingsFragmentFirst) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    @After public void closeSettings() {
        controller.pause().stop().destroy();
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private LayoutSettings open(String key) {
        parent.findPreference(key).performClick();
        idle();
        return (LayoutSettings) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    private View bind(LayoutSettings page, Class<? extends Preference> type) {
        PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) page.getListView().getAdapter();
        for (int i = 0; i < adapter.getItemCount(); i++) {
            if (type.isInstance(adapter.getItem(i))) {
                PreferenceViewHolder holder = adapter.onCreateViewHolder(page.getListView(), adapter.getItemViewType(i));
                adapter.onBindViewHolder(holder, i);
                return holder.itemView;
            }
        }
        throw new AssertionError(type.getName());
    }

    @Test public void backFromPopupKeepsNavigationAndTheGridSampleBindsThroughAndroidX() {
        open("popup_editor");
        activity.getOnBackPressedDispatcher().onBackPressed();
        idle();
        assertSame(parent, activity.getSupportFragmentManager().findFragmentById(android.R.id.content));
        assertTrue(bind(open("icon_appearance"), LayoutPreview.class) instanceof GridSampleView);
        activity.getOnBackPressedDispatcher().onBackPressed();
        idle();
        parent.findPreference(Keys.CREATOR_FIRST).performClick();
        idle();
        assertTrue(activity.getSupportFragmentManager().findFragmentById(android.R.id.content)
                instanceof SettingsFragmentSecond);
    }

    @Test public void headersStayOnOneLineAboveTheCentersOfBothChecks() {
        LayoutSettings page = open("popup_editor");
        LinearLayout row = (LinearLayout) bind(page, PopupChoices.class);
        LinearLayout header = (LinearLayout) activity.getLayoutInflater().inflate(
                R.layout.popup_action_header, page.getListView(), false);
        for (int width : new int[]{320, 800}) {
            for (View view : new View[]{row, header}) {
                view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                view.layout(0, 0, width, view.getMeasuredHeight());
            }
            for (int i = 0; i < 2; i++) {
                android.widget.TextView label = (android.widget.TextView) header.getChildAt(i + 1);
                View cell = row.getChildAt(i + 2);
                View check = cell.findViewById(R.id.popup_check);
                assertEquals(1, label.getLineCount());
                assertEquals(label.getLeft() + label.getWidth() / 2f,
                        cell.getLeft() + check.getLeft() + check.getWidth() / 2f, 1f);
            }
        }
    }

    /**
     * Away from FYT units the settings, the editors among them, run at a density that is the same share of the shorter
     * side on every screen: here the A55 and a 2000 x 1200 tablet. A FYT unit of that size keeps its own density, as
     * all its settings do (ScreenScale).
     */
    @Test public void theScaledDensityIsTheSameShareOfTheShortSideOnEveryScreen() {
        android.util.DisplayMetrics phone = new android.util.DisplayMetrics();
        android.util.DisplayMetrics radio = new android.util.DisplayMetrics();
        phone.widthPixels = 2340;
        phone.heightPixels = 1080;
        radio.widthPixels = 2000;
        radio.heightPixels = 1200;
        for (boolean portrait : new boolean[]{false, true}) {
            int phoneDpi = com.android.launcher66.ScreenScale.densityDpi(phone, portrait);
            int radioDpi = com.android.launcher66.ScreenScale.densityDpi(radio, portrait);
            assertEquals(phoneDpi * 1200f / 1080, radioDpi, 1f);
        }
    }

    @Test public void portraitShowsTwoRowsAndOpensExtraShapesInADialog() {
        LayoutSettings page = open("icon_appearance");
        LinearLayout grid = (LinearLayout) bind(page, ShapeChoices.class);
        assertEquals(2, grid.getChildCount());
        LinearLayout second = (LinearLayout) grid.getChildAt(1);
        second.getChildAt(2).performClick();
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(dialog.isShowing());
        assertSame(page, activity.getSupportFragmentManager().findFragmentById(android.R.id.content));
        dialog.dismiss();
    }

    @Test @Config(qualifiers = "w800dp-h400dp-land-mdpi")
    public void landscapeShowsAllBasicShapesInOneRow() {
        LinearLayout grid = (LinearLayout) bind(open("icon_appearance"), ShapeChoices.class);
        assertEquals(1, grid.getChildCount());
        assertEquals(6, ((LinearLayout) grid.getChildAt(0)).getChildCount());
    }

    @Test public void gridOnlyReservesEdgesForBarsOnEveryPage() {
        prefs.edit().putBoolean(Keys.VERTICAL_BAR, true).putBoolean(Keys.DISPLAY_HORIZONTAL_BAR, true)
                .putBoolean(Keys.HORIZONTAL_BAR_EVERY_PAGE, false)
                .putBoolean(Keys.VERTICAL_BAR_EVERY_PAGE, false).apply();
        android.graphics.Point screen = new android.graphics.Point(1080, 2340);
        GridPreviewGeometry regular = new GridPreviewGeometry(activity, prefs, screen, false, 0, 0, 100);
        assertArrayEquals(new int[4], regular.edges);
        prefs.edit().putBoolean(Keys.HORIZONTAL_BAR_EVERY_PAGE, true).putBoolean(Keys.VERTICAL_BAR_EVERY_PAGE, true)
                .putBoolean(Keys.HORIZONTAL_BAR_TOP, true).putBoolean(Keys.VERTICAL_BAR_RIGHT, true)
                .putBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false).apply();
        GridPreviewGeometry fixed = new GridPreviewGeometry(activity, prefs, screen, false, 5, 5, 100);
        assertTrue(fixed.bars[1] > 0 && fixed.bars[2] > 0);
        assertEquals(fixed.bars[1], fixed.edges[1]);
        assertEquals(fixed.bars[2], fixed.edges[2]);
        assertTrue(fixed.edges[0] > 0 && fixed.edges[3] > 0);
    }

    @Test public void sizeHintTracksTheLimitWithoutNeedingThePreviewOnScreen() {
        prefs.edit().putInt("home_icon_scale", 120).apply();
        Preference caption = new Preference(activity);
        Preference note = new Preference(activity);
        GridValueRow row = new GridValueRow(activity, "home_icon_scale", R.string.scale_icons,
                70, 150, 100, (key, value) -> {}, caption, note);
        row.limit(120);
        assertFalse(note.isVisible());
        row.limit(119);
        assertTrue(note.isVisible());
        row.limit(130);
        assertFalse(note.isVisible());
        assertEquals(120, prefs.getInt("home_icon_scale", 0));
    }

    @Test public void bindingGridSlidersDoesNotNotifyTheRecyclerDuringLayout() {
        for (String page : new String[]{"home_grid", "drawer_grid"}) {
            LayoutSettings.open(parent, page);
            idle();
            LayoutSettings grid = (LayoutSettings) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
            PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) grid.getListView().getAdapter();
            androidx.recyclerview.widget.RecyclerView.AdapterDataObserver observer =
                    new androidx.recyclerview.widget.RecyclerView.AdapterDataObserver() {
                        @Override public void onItemRangeChanged(int start, int count, Object payload) {
                            fail("Binding a slider refreshed another row");
                        }
                    };
            adapter.registerAdapterDataObserver(observer);
            int sliders = 0;
            for (int i = 0; i < adapter.getItemCount(); i++) {
                if (!(adapter.getItem(i) instanceof GridValueRow)) continue;
                PreferenceViewHolder holder = adapter.onCreateViewHolder(grid.getListView(), adapter.getItemViewType(i));
                adapter.onBindViewHolder(holder, i);
                sliders++;
            }
            adapter.unregisterAdapterDataObserver(observer);
            assertEquals(3, sliders);
            activity.getOnBackPressedDispatcher().onBackPressed();
            idle();
        }
    }

    private LayoutSettings openLockMethods() {
        LayoutSettings.open(parent, "screen_lock_method");
        idle();
        return (LayoutSettings) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    @Test public void lockingIsAllowedOnlyAfterTheWarningAndItsMethodsAreGreyedWithout() {
        prefs.edit().putString(Keys.DOUBLE_TAP_ACTION, "none").apply();
        LayoutSettings methods = openLockMethods();
        androidx.preference.SwitchPreferenceCompat allow = methods.findPreference(Keys.DOUBLE_TAP_LOCK_ALLOWED);
        assertSame(allow, methods.getPreferenceScreen().getPreference(0));
        assertFalse(allow.isChecked());
        Preference accessibility = methods.findPreference("lock_method_accessibility");
        // A category always reads as disabled itself; what matters is that it greys its rows
        assertTrue(accessibility.getParent() instanceof androidx.preference.PreferenceCategory);
        assertFalse(accessibility.isEnabled());

        // The warning first; cancelled, nothing changes
        allow.performClick();
        idle();
        AlertDialog warning = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(warning.isShowing());
        warning.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();
        idle();
        assertFalse(allow.isChecked());
        assertFalse(prefs.getBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, false));

        // Confirmed, locking is allowed and its methods can be chosen
        allow.performClick();
        idle();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(android.content.DialogInterface.BUTTON_POSITIVE)
                .performClick();
        idle();
        assertTrue(allow.isChecked());
        assertTrue(prefs.getBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, false));
        assertTrue(accessibility.isEnabled());
    }

    /** The row of a key as the list draws it. */
    private static View bindKey(LayoutSettings page, String key) {
        PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) page.getListView().getAdapter();
        for (int i = 0; i < adapter.getItemCount(); i++) {
            if (key.equals(adapter.getItem(i).getKey())) {
                PreferenceViewHolder holder = adapter.onCreateViewHolder(page.getListView(), adapter.getItemViewType(i));
                adapter.onBindViewHolder(holder, i);
                return holder.itemView;
            }
        }
        throw new AssertionError(key);
    }

    private static float firstChildAlpha(View row) {
        return ((android.view.ViewGroup) row).getChildAt(0).getAlpha();
    }

    @Test public void theLockMethodsAreDrawnDimmedWholeWhileLockingIsNotAllowed() {
        prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, false).putString(Keys.DOUBLE_TAP_ACTION, "none").apply();
        LayoutSettings methods = openLockMethods();
        assertTrue(methods.getListView().getAdapter() instanceof DimmingPreferenceAdapter);
        for (String key : new String[]{"lock_method_accessibility", "lock_method_admin"}) {
            if (methods.findPreference(key) == null) continue;
            assertEquals(key, SettingsRowDim.DIMMED, firstChildAlpha(bindKey(methods, key)), 0.001f);
        }
        assertEquals(1f, firstChildAlpha(bindKey(methods, Keys.DOUBLE_TAP_LOCK_ALLOWED)), 0.001f);

        prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true).apply();
        activity.getSupportFragmentManager().popBackStackImmediate();
        LayoutSettings allowed = openLockMethods();
        assertEquals(1f, firstChildAlpha(bindKey(allowed, "lock_method_accessibility")), 0.001f);
    }

    @Test public void systemBarsHasTwoCategoriesAndTheTimeOfTheShownBarUnderAHiddenOne() {
        prefs.edit().putBoolean("show_status_bar", true).remove(Keys.STATUS_BAR_HIDE_TIMEOUT).apply();
        LayoutSettings.open(parent, "system_bars");
        idle();
        LayoutSettings bars = (LayoutSettings) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        androidx.preference.PreferenceScreen screen = bars.getPreferenceScreen();
        assertEquals("the status bar's and the navigation bar's", 2, screen.getPreferenceCount());
        androidx.preference.PreferenceGroup status = (androidx.preference.PreferenceGroup) screen.getPreference(0);
        androidx.preference.PreferenceGroup navigation = (androidx.preference.PreferenceGroup) screen.getPreference(1);
        assertEquals("show_status_bar", status.getPreference(0).getKey());
        assertEquals(Keys.STATUS_BAR_HIDE_TIMEOUT, status.getPreference(1).getKey());
        androidx.preference.ListPreference background = (androidx.preference.ListPreference) status.getPreference(2);
        androidx.preference.ListPreference icons = (androidx.preference.ListPreference) status.getPreference(3);
        assertEquals(Keys.STATUS_BAR_BACKGROUND, background.getKey());
        assertEquals(Keys.STATUS_BAR_ICONS, icons.getKey());
        assertEquals(3, background.getEntries().length);
        assertEquals(3, icons.getEntries().length);
        background.setValue("theme");
        icons.setValue("dark");
        assertEquals("theme", prefs.getString(Keys.STATUS_BAR_BACKGROUND, ""));
        assertEquals("dark", prefs.getString(Keys.STATUS_BAR_ICONS, ""));
        assertEquals("transparent_navigation", navigation.getPreference(0).getKey());
        assertTrue(bars.getListView().getAdapter() instanceof DimmingPreferenceAdapter);

        androidx.preference.SwitchPreferenceCompat show = bars.findPreference("show_status_bar");
        AutoHideSeekBarPreference time = bars.findPreference(Keys.STATUS_BAR_HIDE_TIMEOUT);
        assertFalse("only under a hidden bar", time.isVisible());
        assertEquals("3 s unless moved", 3, time.getValue());
        assertTrue(String.valueOf(show.getSummaryOff()).contains("3"));

        show.performClick();
        idle();
        assertFalse(show.isChecked());
        assertTrue(time.isVisible());
        show.performClick();
        idle();
        assertFalse(time.isVisible());
    }

    @Test public void turningLockingOffMakesTheDoubleTapDoNothing() {
        prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true).putString(Keys.DOUBLE_TAP_ACTION, "lock").apply();
        LayoutSettings methods = openLockMethods();
        androidx.preference.SwitchPreferenceCompat allow = methods.findPreference(Keys.DOUBLE_TAP_LOCK_ALLOWED);
        assertTrue(allow.isChecked());
        allow.performClick();
        idle();
        assertFalse(allow.isChecked());
        assertFalse(prefs.getBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true));
        assertEquals("none", prefs.getString(Keys.DOUBLE_TAP_ACTION, "lock"));
        assertFalse(methods.findPreference("lock_method_admin").isEnabled());
    }

    @Test public void theWakeRowSitsBetweenTheLockSwitchAndItsPermissions() {
        LayoutSettings methods = openLockMethods();
        Preference wake = methods.findPreference(Keys.DOUBLE_TAP_WAKE);
        assertTrue(wake instanceof DoubleTapWakePreference);
        assertSame(wake, methods.getPreferenceScreen().getPreference(1));
        assertTrue(methods.getPreferenceScreen().getPreference(2) instanceof androidx.preference.PreferenceCategory);
        // The test framework's resources do not wake on a double tap: greyed with its note, and nothing is stored
        assertFalse(wake.isEnabled());
        assertFalse(((DoubleTapWakePreference) wake).isChecked());
        assertEquals(activity.getString(R.string.double_tap_wake_unsupported), wake.getSummary().toString());
        assertFalse(prefs.contains(Keys.DOUBLE_TAP_WAKE));
    }

    @Test public void theGrantPageCopiesTheAdbCommandAndSaysWhenItIsGranted() {
        LayoutSettings methods = openLockMethods();
        LayoutSettings.open(methods, "double_tap_wake_grant");
        idle();
        LayoutSettings grant = (LayoutSettings) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        Preference status = grant.findPreference("wake_grant_status");
        assertEquals(activity.getString(R.string.double_tap_wake_not_granted), status.getTitle().toString());
        // No host is attached in a test
        assertFalse(grant.findPreference("wake_grant_shizuku").isEnabled());

        String command = "adb shell pm grant " + activity.getPackageName() + " android.permission.WRITE_SECURE_SETTINGS";
        Preference adb = grant.findPreference("wake_grant_adb");
        assertTrue(adb.getSummary().toString().startsWith(command + "\n"));
        adb.performClick();
        android.content.ClipboardManager clipboard = activity.getSystemService(android.content.ClipboardManager.class);
        assertEquals(command, clipboard.getPrimaryClip().getItemAt(0).getText().toString());

        // Granted from a computer: the page says so when it is shown again
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions("android.permission.WRITE_SECURE_SETTINGS");
        controller.pause().resume();
        idle();
        assertEquals(activity.getString(R.string.double_tap_wake_granted), status.getTitle().toString());
        assertFalse(grant.findPreference("wake_grant_root").isEnabled());
    }

    @Test public void decliningAccessibilityKeepsThePreviousLockMethod() {
        prefs.edit().putString("screen_lock_method", "admin").putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true).apply();
        LayoutSettings methods = openLockMethods();
        methods.findPreference("lock_method_accessibility").performClick();
        idle();
        SettingsFragmentFirst settings = (SettingsFragmentFirst) activity.getSupportFragmentManager()
                .findFragmentById(android.R.id.content);
        assertTrue(settings.findPreference(Keys.ACCESSIBILITY_SETTINGS).isVisible());
        activity.getOnBackPressedDispatcher().onBackPressed();
        idle();
        assertSame(methods, activity.getSupportFragmentManager().findFragmentById(android.R.id.content));
        assertEquals("admin", com.android.launcher66.DoubleTapActions.lockMethod(prefs));
    }

    @Test public void theTwoCheckboxesAreIndependentAndOnlyConfirmationResetsTheMenu() {
        prefs.edit().putInt("popup_radius", 29).putInt("popup_color", 0xffabcdef)
                .putBoolean("popup_home_save", true).apply();
        LayoutSettings page = open("popup_editor");
        LinearLayout row = (LinearLayout) bind(page, PopupChoices.class);
        assertEquals(LinearLayout.HORIZONTAL, row.getOrientation());
        CheckBox home = row.findViewById(R.id.popup_home_cell).findViewById(R.id.popup_check);
        CheckBox drawer = row.findViewById(R.id.popup_drawer_cell).findViewById(R.id.popup_check);
        assertFalse(home.isChecked());
        assertTrue(drawer.isChecked());
        home.performClick();
        assertTrue(drawer.isChecked());
        drawer.performClick();
        assertTrue(prefs.getBoolean("popup_home_uninstall", false));
        assertFalse(prefs.getBoolean("popup_drawer_uninstall", true));

        View reset = page.requireView().findViewById(R.id.popup_restore);
        LinearLayout screen = (LinearLayout) page.requireView();
        assertSame(reset, screen.getChildAt(screen.getChildCount() - 1));
        reset.performClick();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        idle();
        assertEquals(29, prefs.getInt("popup_radius", -1));
        assertTrue(prefs.getBoolean("popup_home_save", false));
        assertEquals(0xffabcdef, prefs.getInt("popup_color", 0));

        reset.performClick();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        for (PopupAction action : PopupAction.values()) {
            assertFalse(action.enabled(prefs, false));
            assertEquals(action == PopupAction.UNINSTALL, action.enabled(prefs, true));
        }
        assertFalse(prefs.contains("popup_color"));
        assertFalse(prefs.contains("popup_radius"));
        assertTrue(prefs.getBoolean(Keys.USER_LAYOUT, false));
        SeekBarPreference radius = page.findPreference("popup_radius");
        assertEquals(PopupAppearance.defaultRadiusDp(activity.getApplicationContext()), radius.getValue());
    }
}

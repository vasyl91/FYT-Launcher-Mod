package com.android.launcher66.settings;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import androidx.fragment.app.FragmentManager;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;

import com.android.launcher66.TestLauncherApplication;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * The apps list hidden in the order screen (BarOrderFragment, the owner, 2026-12-01) takes the horizontal bar's "App
 * icons" away from "Bars": there is no list whose icons could be counted. "Fit the apps to their icons" is a row of
 * "Bars" in the user layout.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w2000dp-h1200dp-land-mdpi")
public class AppsListRowsViewTest {

    private static SharedPreferences prefs() {
        return PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
    }

    private static SettingsFragmentSecond open(ActivityController<SettingsActivity> controller) {
        FragmentManager manager = controller.get().getSupportFragmentManager();
        SettingsFragmentSecond screen = new SettingsFragmentSecond();
        manager.beginTransaction().replace(android.R.id.content, screen).commitNow();
        ShadowLooper.idleMainLooper();
        return screen;
    }

    private static boolean visible(SettingsFragmentSecond screen, String key) {
        Preference row = screen.findPreference(key);
        return row != null && row.isVisible();
    }

    @Test
    public void drawerRowNoteFollowsTheSavedDirectionAndEachTap() {
        prefs().edit().putBoolean(Keys.USER_LAYOUT, true).putString(Keys.ALL_APPS_SCROLL, "horizontal").commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = open(controller);
        CustomThreePreference direction = screen.findPreference(Keys.ALL_APPS_SCROLL);
        assertTrue(visible(screen, "all_apps_grid_rows_note"));
        direction.performClick();
        assertFalse(visible(screen, "all_apps_grid_rows_note"));
        direction.performClick();
        assertTrue(visible(screen, "all_apps_grid_rows_note"));
        controller.pause().stop().destroy();
    }

    @Test
    public void withTheAppsShownTheFittingAndTheIconsAreThere() {
        prefs().edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.WIDGET_BAR_NO_APPS, false)
                .putBoolean(Keys.WIDGET_BAR_FIT_APPS, false).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = open(controller);
        assertTrue(visible(screen, Keys.WIDGET_BAR_FIT_APPS));
        assertTrue(visible(screen, Keys.HORIZONTAL_BAR_ICONS));
        controller.pause().stop().destroy();
    }

    @Test
    public void withTheAppsHiddenThereAreNoIconsToCount() {
        prefs().edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.WIDGET_BAR_NO_APPS, true).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = open(controller);
        assertFalse("no icons to count", visible(screen, Keys.HORIZONTAL_BAR_ICONS));
        controller.pause().stop().destroy();
    }
}

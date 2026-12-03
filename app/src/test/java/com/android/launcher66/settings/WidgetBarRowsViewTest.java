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
 * The widget bar's rows in "Bars" for what the bar shows (WidgetBarRows, the owner, 2026-12-03): the music widget's four
 * options only with the music widget, "Fit the apps to their icons" only with the apps list; without the bar all of
 * them are hidden, and they come back for what the bar shows.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w2000dp-h1200dp-land-mdpi")
public class WidgetBarRowsViewTest {

    private static final String[] MUSIC_ROWS = {Keys.WIDGET_BAR_NO_COVER, Keys.WIDGET_BAR_BUTTONS_BESIDE,
            Keys.WIDGET_BAR_BUTTONS_ONE_LINE, Keys.WIDGET_BAR_LINE_MODE};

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
        assertTrue("a row " + key, row != null);
        return row.isVisible();
    }

    @Test
    public void withTheMusicShownItsOptionsAreThere() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.WIDGET_BAR_NO_MUSIC, false)
                .putBoolean(Keys.WIDGET_BAR_BUTTONS_BESIDE, true).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = open(controller);
        for (String key : MUSIC_ROWS) {
            assertTrue(key, visible(screen, key));
        }
        assertTrue(visible(screen, Keys.WIDGET_BAR_FIT_APPS));
        controller.pause().stop().destroy();
    }

    @Test
    public void withTheMusicHiddenItsFourOptionsAreGone() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.WIDGET_BAR_NO_MUSIC, true)
                .putBoolean(Keys.WIDGET_BAR_BUTTONS_BESIDE, true).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = open(controller);
        for (String key : MUSIC_ROWS) {
            assertFalse(key, visible(screen, key));
        }
        assertTrue("the apps list is still there", visible(screen, Keys.WIDGET_BAR_FIT_APPS));
        controller.pause().stop().destroy();
    }

    @Test
    public void withTheAppsHiddenFitIsGone() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.WIDGET_BAR_NO_APPS, true).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = open(controller);
        assertFalse(visible(screen, Keys.WIDGET_BAR_FIT_APPS));
        assertTrue("the music is still there", visible(screen, Keys.WIDGET_BAR_NO_COVER));
        controller.pause().stop().destroy();
    }

    @Test
    public void theBarBackShowsTheRowsForWhatItShows() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.DISPLAY_HORIZONTAL_BAR, false)
                .putBoolean(Keys.WIDGET_BAR_NO_MUSIC, true).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = open(controller);
        for (String key : MUSIC_ROWS) {
            assertFalse(key, visible(screen, key));
        }
        assertFalse("no bar", visible(screen, Keys.WIDGET_BAR_FIT_APPS));

        screen.findPreference(Keys.DISPLAY_HORIZONTAL_BAR).performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(prefs().getBoolean(Keys.DISPLAY_HORIZONTAL_BAR, false));
        for (String key : MUSIC_ROWS) {
            assertFalse("the music still hidden: " + key, visible(screen, key));
        }
        assertTrue(visible(screen, Keys.WIDGET_BAR_FIT_APPS));
        controller.pause().stop().destroy();
    }
}

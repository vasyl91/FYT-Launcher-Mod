package com.android.launcher66.settings;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import androidx.fragment.app.FragmentManager;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;
import androidx.preference.TwoStatePreference;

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
 * "Display horizontal bar" in the creator (E1 of round 28, done in round 29): off, the rows of the horizontal bar and of the
 * widget bar are hidden and the swipe up is on and cannot be turned off; on again, the rows are back as they were.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w1080dp-h2340dp-port-mdpi")
public class DisplayHorizontalBarViewTest {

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

    @Test
    public void portraitDateRowFollowsThePortraitCheckboxAndTheWholeBar() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        Preference hidden = open(controller).findPreference(Keys.BAR_DATE_WIDGET);
        assertNotNull(hidden);
        assertFalse("portrait starts without the date", hidden.isVisible());

        prefs().edit().putBoolean(Keys.NO_DATE_PORT, false).putBoolean(Keys.WIDGET_BAR_NO_DATE, true).commit();
        SettingsFragmentSecond screen = open(controller);
        Preference date = screen.findPreference(Keys.BAR_DATE_WIDGET);
        assertTrue(date.isVisible());
        Preference display = screen.findPreference(Keys.DISPLAY_HORIZONTAL_BAR);
        display.performClick();
        ShadowLooper.idleMainLooper();
        assertFalse(date.isVisible());
        display.performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(date.isVisible());
        controller.pause().stop().destroy();
    }

    @Test
    @Config(qualifiers = "w2000dp-h1200dp-land-mdpi")
    public void landscapeDateOpensItsOwnScreenOnlyWhenShown() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.WIDGET_BAR_NO_DATE, true).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        Preference hidden = open(controller).findPreference(Keys.BAR_DATE_WIDGET);
        assertNotNull(hidden);
        assertFalse(hidden.isVisible());
        prefs().edit().remove(Keys.WIDGET_BAR_NO_DATE).commit();
        Preference date = open(controller).findPreference(Keys.BAR_DATE_WIDGET);
        assertTrue(date.isVisible());
        date.performClick();
        ShadowLooper.idleMainLooper();
        FragmentManager manager = controller.get().getSupportFragmentManager();
        assertTrue(manager.findFragmentById(android.R.id.content) instanceof BarDateFragment);
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        ShadowLooper.idleMainLooper();
        assertTrue(manager.findFragmentById(android.R.id.content) instanceof SettingsFragmentSecond);
        controller.pause().stop().destroy();
    }

    @Test
    public void offHidesTheBarsRowsAndLocksTheSwipeUpOnAndOnBringsThemBack() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = open(controller);
        TwoStatePreference display = screen.findPreference(Keys.DISPLAY_HORIZONTAL_BAR);
        assertNotNull(display);
        assertTrue("on by default", display.isChecked());
        Preference top = screen.findPreference(Keys.HORIZONTAL_BAR_TOP);
        Preference noCover = screen.findPreference(Keys.WIDGET_BAR_NO_COVER);
        assertTrue(top.isVisible());
        assertTrue("the widget bar is the user layout's bar: its rows are there", noCover.isVisible());
        Preference weatherKey = screen.findPreference(Keys.OPENWEATHER_API_KEY);
        assertTrue(weatherKey.isVisible());

        display.performClick();
        ShadowLooper.idleMainLooper();
        assertFalse(prefs().getBoolean(Keys.DISPLAY_HORIZONTAL_BAR, true));
        assertFalse(top.isVisible());
        assertFalse(noCover.isVisible());
        assertFalse("the weather is on the horizontal bar only", weatherKey.isVisible());
        TwoStatePreference swipe = screen.findPreference(Keys.SWIPE_UP_APP_DRAWER);
        if (swipe != null) {
            assertTrue("the swipe up is the way to the drawer now", swipe.isChecked());
            assertFalse("and cannot be turned off", swipe.isEnabled());
        }

        display.performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(top.isVisible());
        assertTrue("back as it was", noCover.isVisible());
        assertTrue(weatherKey.isVisible());
        if (swipe != null) {
            assertTrue(swipe.isEnabled());
        }
        controller.pause().stop().destroy();
    }
}

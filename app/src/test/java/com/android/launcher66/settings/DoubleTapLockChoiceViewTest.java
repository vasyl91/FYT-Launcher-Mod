package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import androidx.fragment.app.FragmentManager;
import androidx.preference.ListPreference;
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
 * Choosing "Lock screen" in "Double-tap action" keeps the creator's screen: "Screen lock method" opened at every
 * choice, also with a way to lock chosen already (the owner, 2026-12-14).
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w1080dp-h2340dp-port-mdpi")
public class DoubleTapLockChoiceViewTest {

    @Test
    public void choosingLockScreenOpensNoOtherPage() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true)
                .putString("screen_lock_method", "admin").putString(Keys.DOUBLE_TAP_ACTION, "none").apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        try {
            FragmentManager manager = controller.get().getSupportFragmentManager();
            SettingsFragmentSecond screen = new SettingsFragmentSecond();
            manager.beginTransaction().replace(android.R.id.content, screen).commitNow();
            ShadowLooper.idleMainLooper();
            int entries = manager.getBackStackEntryCount();

            ListPreference row = screen.findPreference(Keys.DOUBLE_TAP_ACTION);
            assertNotNull(row);
            assertTrue(row.callChangeListener("lock"));
            ShadowLooper.idleMainLooper();

            assertEquals("no page was opened", entries, manager.getBackStackEntryCount());
            assertSame(screen, manager.findFragmentById(android.R.id.content));
        } finally {
            controller.pause().stop().destroy();
        }
    }
}

package com.android.launcher66.settings;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;
import com.android.launcher66.TestLauncherApplication;
import org.junit.After;
import com.android.launcher66.LauncherStrictMode;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

/** The rows only the layout creator has are hidden with "Stock layout" and come back with the user's layout. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class, qualifiers = "w400dp-h800dp-port-mdpi")
public class StockLayoutRowsViewTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private ActivityController<SettingsActivity> controller;

    @After public void close() {
        if (controller != null) controller.pause().stop().destroy();
    }

    private SettingsFragmentSecond open(boolean userLayout) {
        PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication()).edit()
                .putBoolean(Keys.USER_LAYOUT, userLayout).apply();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = new SettingsFragmentSecond();
        controller.get().getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, screen).commitNow();
        shadowOf(Looper.getMainLooper()).idle();
        return screen;
    }

    private static void assertRows(SettingsFragmentSecond creator, boolean visible) {
        Preference row = creator.findPreference(Keys.NOTIFICATION_BADGES);
        assertNotNull(row);
        if (visible) assertTrue(row.isVisible());
        else assertFalse(row.isVisible());
    }

    @Test public void hiddenWithTheStockLayoutAndBackWithTheUsers() {
        SettingsFragmentSecond creator = open(false);
        assertRows(creator, false);
        PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication()).edit()
                .putBoolean(Keys.USER_LAYOUT, true).apply();
        shadowOf(Looper.getMainLooper()).idle();
        assertRows(creator, true);
    }

    @Test public void shownWithTheUsersLayout() {
        assertRows(open(true), true);
    }
}

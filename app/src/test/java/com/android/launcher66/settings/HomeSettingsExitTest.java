package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Looper;

import androidx.preference.PreferenceManager;

import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.TestLauncherApplication;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "w1080dp-h2340dp-port-mdpi")
public class HomeSettingsExitTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private ActivityController<SettingsActivity> controller;
    private SharedPreferences settings;
    private SharedPreferences updates;

    @Before public void open() {
        // A real launcher consumes these flags on resume. This test only creates SettingsActivity.
        SessionPrefs.get().edit().clear().apply();
        settings = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        settings.edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.USER_INIT_LAYOUT, true)
                .putBoolean(Keys.HORIZONTAL_BAR_EVERY_PAGE, true).apply();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        updates = controller.get().getSharedPreferences("LauncherPrefs", 0);
        shadowOf(Looper.getMainLooper()).idle();
    }

    @After public void close() {
        controller.pause().stop().destroy();
        SessionPrefs.get().edit().clear().apply();
    }

    private void home() {
        controller.get().sendBroadcast(new Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)
                .putExtra(Keys.SYSTEM_DIALOG_REASON_KEY, Keys.SYSTEM_DIALOG_REASON_HOME_KEY));
        shadowOf(Looper.getMainLooper()).idle();
    }

    private long pending() {
        return updates.getLong(Keys.UPDATE_USER_PAGE, 0);
    }

    @Test public void homeAfterStartingLogCaptureKeepsTheWindows() {
        settings.edit().putString(Keys.LOGCAT_SERVICE_TIMEOUT, "120")
                .putFloat(Keys.LOGCAT_STOP_X, 51f).putString("sunrise", "07:57").apply();
        home();
        assertEquals(0, pending());
    }

    @Test public void backWithoutAChangeDoesNotReplaceAnotherPendingUpdate() {
        updates.edit().putLong(Keys.UPDATE_USER_PAGE, 1).apply();
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        assertTrue(controller.get().isFinishing());
        assertEquals(1, pending());
    }

    @Test public void homeAfterARealChangeStillRefreshes() {
        settings.edit().putBoolean(Keys.HORIZONTAL_BAR_EVERY_PAGE, false).apply();
        home();
        assertTrue(pending() > 0);
    }

    @Test public void returningFromAnExternalScreenDoesNotForgetAChange() {
        settings.edit().putString(Keys.START_PAGE, "2").apply();
        controller.pause().stop().restart().start().resume();
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        assertTrue(pending() > 0);
    }

    @Test public void barChangesOutsideDefaultPreferencesStillRefresh() {
        new Helpers().setBarSettingsChanged(true);
        home();
        assertTrue(pending() > 0);
    }
}

package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Looper;
import android.os.Process;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import com.android.launcher66.Launcher;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowProcess;

/**
 * "Restart launcher" asks first; confirmed, it brings the launcher to the front, closes the settings and ends the
 * process once they are destroyed (LauncherRestart). Robolectric only records the end of the process.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w400dp-h800dp-port-mdpi")
public class LauncherRestartViewTest {
    private ActivityController<SettingsActivity> controller;
    private SettingsActivity activity;

    @Before public void openManagement() {
        ShadowProcess.clearKilledProcesses();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        activity = controller.get();
        idle();
        SettingsFragmentFirst parent = (SettingsFragmentFirst) activity.getSupportFragmentManager()
                .findFragmentById(android.R.id.content);
        LayoutSettings.open(parent, "launcher_management");
        idle();
    }

    @After public void close() {
        if (!activity.isDestroyed()) controller.pause().stop().destroy();
        ShadowProcess.clearKilledProcesses();
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private AlertDialog tapRestart() {
        LayoutSettings page = (LayoutSettings) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        PreferenceScreen screen = page.getPreferenceScreen();
        String title = activity.getString(R.string.restart_launcher_setting);
        for (int i = 0; i < screen.getPreferenceCount(); i++) {
            Preference row = screen.getPreference(i);
            if (title.contentEquals(row.getTitle())) {
                row.performClick();
                idle();
                AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
                assertNotNull(dialog);
                assertTrue(dialog.isShowing());
                return dialog;
            }
        }
        throw new AssertionError("no " + title);
    }

    @Test public void cancelledNothingHappens() {
        tapRestart().getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        idle();
        assertFalse(activity.isFinishing());
        controller.pause().stop().destroy();
        assertFalse(ShadowProcess.wasKilled(Process.myPid()));
    }

    @Test public void confirmedTheLauncherComesToTheFrontAndTheProcessEndsAfterTheSettings() throws Exception {
        tapRestart().getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
        assertTrue(activity.isFinishing());
        Intent started = shadowOf(activity).getNextStartedActivity();
        assertEquals(Launcher.class.getName(), started.getComponent().getClassName());
        assertFalse("not before the settings are gone", ShadowProcess.wasKilled(Process.myPid()));
        controller.pause().stop().destroy();
        long until = System.currentTimeMillis() + 5000;
        while (!ShadowProcess.wasKilled(Process.myPid()) && System.currentTimeMillis() < until) Thread.sleep(20);
        assertTrue(ShadowProcess.wasKilled(Process.myPid()));
    }
}

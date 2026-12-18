package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;
import android.os.Looper;
import android.provider.Settings;
import androidx.preference.Preference;
import com.android.launcher66.TestLauncherApplication;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

/**
 * "Not set as default" (NotDefaultBanner) shows only while another app answers the home intent, opens the system's
 * home screen setting, and is gone when the settings resume with this launcher chosen.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = com.android.launcher66.LauncherStrictMode.Screens.class, qualifiers = "w400dp-h800dp-port-mdpi")
public class NotDefaultBannerViewTest {
    @org.junit.Rule public final com.android.launcher66.LauncherStrictMode strictMode =
            new com.android.launcher66.LauncherStrictMode();
    private static final Intent HOME = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
    private ActivityController<SettingsActivity> controller;

    @After public void close() {
        if (controller != null) controller.pause().stop().destroy();
        shadowOf(RuntimeEnvironment.getApplication().getPackageManager()).removeResolveInfosForIntent(HOME, "other.home");
    }

    private static void idle() {
        try {
            // Wait for the HOME lookup queued by onResume before draining the UI callbacks.
            LayoutSettings.catalogs.submit(() -> {}).get(5, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static void otherHome() {
        ResolveInfo info = new ResolveInfo();
        info.activityInfo = new ActivityInfo();
        info.activityInfo.packageName = "other.home";
        info.activityInfo.name = "other.home.Home";
        shadowOf(RuntimeEnvironment.getApplication().getPackageManager()).addResolveInfoForIntent(HOME, info);
    }

    private Preference banner() {
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        idle();
        SettingsFragmentFirst first = (SettingsFragmentFirst) controller.get().getSupportFragmentManager()
                .findFragmentById(android.R.id.content);
        Preference row = first.findPreference(NotDefaultBanner.KEY);
        assertNotNull(row);
        return row;
    }

    @Test public void hiddenWhileThisLauncherIsTheHomeApp() throws Exception {
        assertTrue(LayoutSettings.catalogs.submit(() ->
                NotDefaultBanner.isDefault(RuntimeEnvironment.getApplication())).get(5, java.util.concurrent.TimeUnit.SECONDS));
        assertFalse(banner().isVisible());
    }

    @Test public void shownWhileAnotherAppIsTheHomeAppAndATapOpensTheHomeSetting() {
        otherHome();
        Preference row = banner();
        assertTrue(row.isVisible());

        row.performClick();
        Intent started = shadowOf(controller.get()).getNextStartedActivity();
        assertNotNull(started);
        assertEquals(Settings.ACTION_HOME_SETTINGS, started.getAction());
    }

    @Test public void goneWhenTheSettingsResumeWithThisLauncherChosen() {
        otherHome();
        Preference row = banner();
        assertTrue(row.isVisible());

        controller.pause();
        shadowOf(RuntimeEnvironment.getApplication().getPackageManager()).removeResolveInfosForIntent(HOME, "other.home");
        controller.resume();
        idle();
        assertFalse(row.isVisible());
    }
}

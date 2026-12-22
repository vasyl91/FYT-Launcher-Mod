package com.android.launcher66;

import static org.junit.Assert.assertEquals;

import android.app.Activity;
import android.os.Looper;

import com.android.launcher66.settings.Keys;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;

/** What StartNotices takes for an opening of the home screen from another app, and for a cycle. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class StartNoticesTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private Launcher launcher;
    private Activity settings;
    private StartNotices notices;
    private HomePrefs prefs;

    @Before public void home() {
        launcher = Robolectric.buildActivity(Launcher.class).get();
        settings = Robolectric.buildActivity(Activity.class).get();
        prefs = HomePrefs.of(RuntimeEnvironment.getApplication());
        prefs.edit().remove("home_app_prompt_openings").remove("update_notice_cycles").remove(Keys.HOME_APP_PROMPT)
                .remove(Keys.UPDATE_NOTICE).apply();
        ReflectionHelpers.setStaticField(StartNotices.class, "sInstance", null);
        StartNotices.start(RuntimeEnvironment.getApplication(), false);
        notices = ReflectionHelpers.getStaticField(StartNotices.class, "sInstance");
        idle(1_000);
        notices.onActivityStarted(launcher);
        notices.onActivityResumed(launcher);
        idle(2_000);
    }

    @After public void end() {
        RuntimeEnvironment.getApplication().unregisterActivityLifecycleCallbacks(notices);
        ReflectionHelpers.setStaticField(StartNotices.class, "sInstance", null);
    }

    private static void idle(long ms) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private int openings() {
        return prefs.getInt("home_app_prompt_openings", 0);
    }

    private void leave(long ms) {
        notices.onActivityPaused(launcher);
        notices.onActivityStopped(launcher);
        idle(ms);
    }

    private void back() {
        notices.onActivityStarted(launcher);
        notices.onActivityResumed(launcher);
        idle(2_000);
    }

    @Test public void onlyAReturnFromAnotherAppIsAnOpening() {
        assertEquals("the start of the launcher", 0, openings());
        leave(10_000);
        back();
        assertEquals(1, openings());

        leave(80);
        back();
        assertEquals("the system stops and starts it by itself", 1, openings());

        notices.onActivityPaused(launcher);
        idle(10_000);
        notices.onActivityResumed(launcher);
        idle(2_000);
        assertEquals("a dialog of the system over it", 1, openings());
    }

    @Test public void theLaunchersOwnScreensAreNoOtherApp() {
        notices.onActivityPaused(launcher);
        notices.onActivityStarted(settings);
        notices.onActivityStopped(launcher);
        idle(10_000);
        notices.onActivityStarted(launcher);
        notices.onActivityResumed(launcher);
        notices.onActivityStopped(settings);
        idle(2_000);
        assertEquals("back from the settings", 0, openings());

        notices.onActivityPaused(launcher);
        notices.onActivityStarted(settings);
        notices.onActivityStopped(launcher);
        notices.onActivityStopped(settings);
        idle(10_000);
        back();
        assertEquals("by the settings to another app, and home", 1, openings());
    }

    @Test public void theWallpaperPickerInItsOwnProcessIsNoOtherApp() {
        StartNotices.ownPickerOpened();
        leave(10_000);
        back();
        assertEquals("back from the picker", 0, openings());

        notices.onActivityPaused(launcher);
        notices.onActivityStarted(settings);
        notices.onActivityResumed(settings);
        notices.onActivityStopped(launcher);
        StartNotices.ownPickerOpened();
        notices.onActivityStopped(settings);
        idle(10_000);
        back();
        assertEquals("by the settings to the picker, and home", 0, openings());

        leave(10_000);
        back();
        assertEquals("the next app counts again", 1, openings());
    }

    @Test public void aNewActivityOfTheLauncherIsNoOpening() {
        leave(3_000);
        notices.onActivityCreated(launcher, null);
        back();
        assertEquals(0, openings());
    }

    @Test public void aWakeIsACycleAndSwitchedOffNothingIsCounted() {
        StartNotices.onWake();
        StartNotices.onWake();
        assertEquals(2, prefs.getInt("update_notice_cycles", 0));
        prefs.edit().putBoolean(Keys.UPDATE_NOTICE, false).putBoolean(Keys.HOME_APP_PROMPT, false).apply();
        StartNotices.onWake();
        leave(10_000);
        back();
        assertEquals(0, prefs.getInt("update_notice_cycles", 0));
        assertEquals(0, openings());
    }
}

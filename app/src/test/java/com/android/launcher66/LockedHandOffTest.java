package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.os.UserManager;

import java.time.Duration;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

/**
 * The unlock of a process that started locked, with a wallpaper-only home (DirectBootPlan): the home ends first,
 * and the start is completed after it. Completed first, the full start turned StrictMode on before the home ended,
 * and its end made Android report seven disk reads of system_server to the main thread (the A55, 2026-12-18).
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = LockedAtStartTestApplication.class)
public class LockedHandOffTest {

    private static LauncherApplication app() {
        return (LauncherApplication) RuntimeEnvironment.getApplication();
    }

    private static UserManager users() {
        return (UserManager) app().getSystemService(Context.USER_SERVICE);
    }

    @After
    public void unlock() {
        shadowOf(users()).setUserUnlocked(true);
    }

    @Test
    public void theWallpaperOnlyHomeEndsBeforeTheStartIsCompleted() {
        assertFalse("the process started locked", app().fullStartDone());
        ActivityController<Launcher> controller = Robolectric.buildActivity(Launcher.class);
        controller.create().start().resume();
        shadowOf(Looper.getMainLooper()).idle();
        LockedAtStartTestApplication locked = (LockedAtStartTestApplication) app();
        assertEquals("no widget preferences before unlock", 0, locked.widgetPreferencesRequested);
        assertEquals("no boot state before unlock", 0, locked.bootPreferencesRequested);

        shadowOf(users()).setUserUnlocked(true);
        app().sendBroadcast(new Intent(Intent.ACTION_USER_UNLOCKED));
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse("the unlock leaves the start to the home's hand-off", app().fullStartDone());
        assertEquals("the reads start during the hand-off", 1, locked.widgetPreferencesRequested);
        assertEquals("boot state requested while the wallpaper is up", 1, locked.bootPreferencesRequested);

        // Its window is never shown here (as when the user unlocks into another app): it ends at the long limit
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(DirectBootPlan.HAND_OFF_NOT_SHOWN_MAX_WAIT_MS));
        assertTrue("the home ends", controller.get().isFinishing());
        assertFalse("and it did not complete the start (StrictMode stays off while it ends)", app().fullStartDone());
        controller.pause().stop().destroy();

        // No home of this launcher came: the wallpaper-only home's end completes the start, without the wait for the
        // application's own limit (DirectBootPlan.FULL_START_BACKSTOP_MS)
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue("the start is completed", app().fullStartDone());
    }

    @Test
    public void withoutAWallpaperOnlyHomeTheUnlockCompletesTheStartAtOnce() {
        assertFalse(app().fullStartDone());
        shadowOf(users()).setUserUnlocked(true);
        app().sendBroadcast(new Intent(Intent.ACTION_USER_UNLOCKED));
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(app().fullStartDone());
    }
}

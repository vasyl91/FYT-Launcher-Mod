package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;
import android.os.Looper;
import android.os.UserManager;
import android.view.ViewGroup;
import android.widget.FrameLayout;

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
 * The Launcher activity made before the user's first unlock (DirectBootPlan) reads no storage: not in its field
 * initializers, which run before onCreate(), and not in the locked start. With a locked storage that throws, as
 * Android's does, the activity is made, shown and closed. A read there hung the A55 at boot (2026-11-26).
 *
 * <p>What it cannot see: a read when a class loads. The test application starts unlocked and has loaded those
 * classes before the test locks the storage (the old Helpers passes here); StorageAtClassLoadTest covers them.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = LockedTestApplication.class)
public class LockedStartViewTest {

    private static UserManager users() {
        return (UserManager) RuntimeEnvironment.getApplication().getSystemService(Context.USER_SERVICE);
    }

    @After
    public void unlock() {
        LockedTestApplication.sLocked = false;
        shadowOf(users()).setUserUnlocked(true);
    }

    /** The home intent this home asked for in its place (DirectBootPlan.replaceInPlace), null when none. */
    private static Intent replacement(ActivityController<Launcher> controller) {
        Intent next = shadowOf(controller.get()).peekNextStartedActivity();
        return next != null && next.hasCategory(Intent.CATEGORY_HOME) ? next : null;
    }

    /** Handed off: ended, or the next home asked for in its place. */
    private static boolean handedOff(ActivityController<Launcher> controller) {
        return controller.get().isFinishing() || replacement(controller) != null;
    }

    /** A home of this launcher has not been made in this process (the next home's onCreate sets it). */
    private static void noFullHomeYet() {
        Launcher.mLauncher = null;
    }

    @Test
    public void theLauncherBeforeTheUnlockShowsTheWallpaperOnlyAndReadsNoStorage() {
        shadowOf(users()).setUserUnlocked(false);
        LockedTestApplication.sLocked = true;

        ActivityController<Launcher> controller = Robolectric.buildActivity(Launcher.class);
        controller.create().start().resume();
        shadowOf(Looper.getMainLooper()).idle();

        ViewGroup content = controller.get().findViewById(android.R.id.content);
        assertEquals("one empty view over the wallpaper", 1, content.getChildCount());
        assertTrue(content.getChildAt(0) instanceof FrameLayout);
        assertEquals(0, ((ViewGroup) content.getChildAt(0)).getChildCount());

        controller.pause().stop().destroy();
    }

    @Test
    public void theUnlockEndsTheWallpaperOnlyHomeInsteadOfMakingItAgain() {
        shadowOf(users()).setUserUnlocked(false);
        LockedTestApplication.sLocked = true;
        ActivityController<Launcher> controller = Robolectric.buildActivity(Launcher.class);
        controller.create().start().resume();
        shadowOf(Looper.getMainLooper()).idle();

        // The user unlocks: the storage is readable again, the broadcast comes
        LockedTestApplication.sLocked = false;
        shadowOf(users()).setUserUnlocked(true);
        RuntimeEnvironment.getApplication().sendBroadcast(new Intent(Intent.ACTION_USER_UNLOCKED));
        shadowOf(Looper.getMainLooper()).idle();
        // Its window is not shown (never made visible here): it waits for it, past the limit of a shown one's frame
        assertFalse("not before its window is shown and drawn", handedOff(controller));
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(DirectBootPlan.HAND_OFF_MAX_WAIT_MS));
        assertFalse("a window that is not shown yet is waited for", handedOff(controller));

        // Never shown (the user unlocked into another app): it ends, and the system starts the home the user chose
        // when one is asked for; made again in place it crashed on the A55
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(
                DirectBootPlan.HAND_OFF_NOT_SHOWN_MAX_WAIT_MS - DirectBootPlan.HAND_OFF_MAX_WAIT_MS));
        assertTrue("the wallpaper-only home ends at the unlock", controller.get().isFinishing());
        assertNull("a window not on the screen asks for no home in its place", replacement(controller));
        controller.pause().stop().destroy();
    }

    @Test
    public void aShownWallpaperOnlyHomeEndsAtItsFirstFrameAfterTheUnlock() {
        shadowOf(users()).setUserUnlocked(false);
        LockedTestApplication.sLocked = true;
        ActivityController<Launcher> controller = Robolectric.buildActivity(Launcher.class);
        controller.create().start().resume().visible();
        shadowOf(Looper.getMainLooper()).idle();
        ViewGroup content = controller.get().findViewById(android.R.id.content);
        LockedHomeView view = (LockedHomeView) content.getChildAt(0);

        LockedTestApplication.sLocked = false;
        shadowOf(users()).setUserUnlocked(true);
        RuntimeEnvironment.getApplication().sendBroadcast(new Intent(Intent.ACTION_USER_UNLOCKED));
        shadowOf(Looper.getMainLooper()).idle();
        // The lock screen goes, the system shows the window again: it waits for a frame there
        LockedHomeViewTest.setAppVisible(view, true);
        assertTrue(view.isWindowShown());
        assertFalse("not before it has drawn", handedOff(controller));

        // Its frame: the wallpaper is on the screen, and stays there until the next home draws. The home the user
        // chose is this launcher: the next one is asked for in its place, and the system ends this one once the new
        // one has drawn (the A55, 2026-12-19: ended at once, the screen was black for 1.5 s)
        view.onFrameCommitted(view.shownGeneration());
        Intent next = replacement(controller);
        assertNotNull("the next home replaces it at its first frame", next);
        assertEquals(RuntimeEnvironment.getApplication().getPackageName(), next.getPackage());
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK,
                next.getFlags() & (Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        assertFalse("the system ends it, after the new home's first frame", controller.get().isFinishing());
        controller.pause().stop().destroy();
    }

    /** Shown, drawn and handed off by asking for the next home in its place. */
    private static ActivityController<Launcher> replacedAfterItsFrame() {
        shadowOf(users()).setUserUnlocked(false);
        LockedTestApplication.sLocked = true;
        noFullHomeYet();
        ActivityController<Launcher> controller = Robolectric.buildActivity(Launcher.class);
        controller.create().start().resume().visible();
        shadowOf(Looper.getMainLooper()).idle();
        LockedHomeView view = (LockedHomeView) ((ViewGroup) controller.get().findViewById(android.R.id.content))
                .getChildAt(0);
        unlockNow();
        LockedHomeViewTest.setAppVisible(view, true);
        view.onFrameCommitted(view.shownGeneration());
        assertNotNull(replacement(controller));
        assertFalse(controller.get().isFinishing());
        return controller;
    }

    @Test
    public void aNextHomeThatDoesNotComeLetsTheWallpaperOnlyHomeEndAsBefore() {
        ActivityController<Launcher> controller = replacedAfterItsFrame();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(DirectBootPlan.REPLACE_MAX_WAIT_MS - 100));
        assertFalse("the next home can still come", controller.get().isFinishing());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100));
        assertTrue("none came: it ends, and the system starts the chosen home", controller.get().isFinishing());
        controller.pause().stop().destroy();
    }

    @Test
    public void aNextHomeGivenToTheWallpaperOnlyHomeItselfEndsIt() {
        ActivityController<Launcher> controller = replacedAfterItsFrame();
        controller.newIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
        assertTrue("the start came to it instead of a new home: it ends", controller.get().isFinishing());
        controller.pause().stop().destroy();
    }

    @Test
    public void anotherHomeOfTheUsersIsNotStartedByTheWallpaperOnlyHome() {
        shadowOf(users()).setUserUnlocked(false);
        LockedTestApplication.sLocked = true;
        ActivityController<Launcher> controller = Robolectric.buildActivity(Launcher.class);
        controller.create().start().resume().visible();
        shadowOf(Looper.getMainLooper()).idle();
        LockedHomeView view = (LockedHomeView) ((ViewGroup) controller.get().findViewById(android.R.id.content))
                .getChildAt(0);
        // The user's home is another app's: the system answers a home intent with it
        ResolveInfo other = new ResolveInfo();
        other.activityInfo = new ActivityInfo();
        other.activityInfo.packageName = "other.home";
        other.activityInfo.name = "other.home.Main";
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        shadowOf(RuntimeEnvironment.getApplication().getPackageManager()).addResolveInfoForIntent(home, other);
        try {
            unlockNow();
            LockedHomeViewTest.setAppVisible(view, true);
            view.onFrameCommitted(view.shownGeneration());
            assertTrue("it ends as before", controller.get().isFinishing());
            assertNull("and starts no home itself", replacement(controller));
        } finally {
            shadowOf(RuntimeEnvironment.getApplication().getPackageManager()).removeResolveInfosForIntent(home,
                    "other.home");
        }
        controller.pause().stop().destroy();
    }

    /** The lock screen over the window: shown and hidden as the system does it. */
    private static LockedHomeView hiddenByTheLockScreen(ActivityController<Launcher> controller) {
        shadowOf(users()).setUserUnlocked(false);
        LockedTestApplication.sLocked = true;
        controller.create().start().resume().visible();
        shadowOf(Looper.getMainLooper()).idle();
        ViewGroup content = controller.get().findViewById(android.R.id.content);
        LockedHomeView view = (LockedHomeView) content.getChildAt(0);
        LockedHomeViewTest.setAppVisible(view, false);
        assertFalse(view.isWindowShown());
        return view;
    }

    private static void unlockNow() {
        LockedTestApplication.sLocked = false;
        shadowOf(users()).setUserUnlocked(true);
        RuntimeEnvironment.getApplication().sendBroadcast(new Intent(Intent.ACTION_USER_UNLOCKED));
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void aLockScreenThatLeavesLateDoesNotEndTheHomeBeforeItDraws() {
        // The A55, 2026-12-19 15:53: the lock screen left 1.5 s after the unlock; a deadline ended the home 4 ms
        // after the system showed it again, before it drew, and the screen stayed black for 2.5 s
        ActivityController<Launcher> controller = Robolectric.buildActivity(Launcher.class);
        LockedHomeView view = hiddenByTheLockScreen(controller);
        unlockNow();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(DirectBootPlan.HAND_OFF_MAX_WAIT_MS + 3_000));
        assertFalse("still under the lock screen: it waits", handedOff(controller));

        LockedHomeViewTest.setAppVisible(view, true);
        assertFalse("shown, not drawn yet", handedOff(controller));
        view.onFrameCommitted(view.shownGeneration());
        assertTrue("hands off at its first frame after the lock screen left", handedOff(controller));
        controller.pause().stop().destroy();
    }

    @Test
    public void anUnlockIntoAnotherAppEndsTheHomeSoonAfterTheLockScreenHasGone() {
        ActivityController<Launcher> controller = Robolectric.buildActivity(Launcher.class);
        hiddenByTheLockScreen(controller);
        unlockNow();
        // The lock screen stayed 7.6 s after the unlock (the A55, 2026-12-19 17:23): it is waited for
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(7_600));
        assertFalse("under the lock screen: it waits", handedOff(controller));

        // The lock screen goes and the window does not come back: the user went into another app
        RuntimeEnvironment.getApplication().sendBroadcast(new Intent(Intent.ACTION_USER_PRESENT));
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(DirectBootPlan.HAND_OFF_PRESENT_NOT_SHOWN_MS - 100));
        assertFalse("the window can still come", controller.get().isFinishing());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100));
        assertTrue("ends soon after the lock screen, not at the safety limit", controller.get().isFinishing());
        assertNull("its window was not on the screen: no home asked for in its place", replacement(controller));
        controller.pause().stop().destroy();
    }

    @Test
    public void aShownWindowThatDoesNotDrawEndsTheWaitAfterTheFramesLimit() {
        ActivityController<Launcher> controller = Robolectric.buildActivity(Launcher.class);
        LockedHomeView view = hiddenByTheLockScreen(controller);
        unlockNow();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(3_000));

        // Shown again (setAppVisible lets 100 ms pass), and no frame comes: the limit counts from when it was shown
        LockedHomeViewTest.setAppVisible(view, true);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(DirectBootPlan.HAND_OFF_MAX_WAIT_MS - 300));
        assertFalse("waits for a frame", handedOff(controller));
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
        assertTrue("a window that does not draw never holds it up", handedOff(controller));
        controller.pause().stop().destroy();
    }
}

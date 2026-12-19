package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DirectBootPlanTest {

    /** The system has not said yet that the user is present (the lock screen is up). */
    private static final long NOT_PRESENT = DirectBootPlan.NOT_PRESENT;

    @Test
    void anUnlockedUserGetsTheWholeStartAsAlways() {
        assertEquals(DirectBootPlan.Start.FULL, DirectBootPlan.atStart(true));
    }

    @Test
    void aLockedUserGetsTheWallpaperOnly() {
        assertEquals(DirectBootPlan.Start.WALLPAPER_ONLY, DirectBootPlan.atStart(false));
    }

    @Test
    void theUnlockCompletesAWallpaperStartOnceAndNeverAFullOne() {
        assertTrue(DirectBootPlan.completeOnUnlock(DirectBootPlan.Start.WALLPAPER_ONLY, false));
        // reported twice (the application's receiver and the activity's): the second finds it done
        assertFalse(DirectBootPlan.completeOnUnlock(DirectBootPlan.Start.WALLPAPER_ONLY, true));
        // an unlocked start has nothing to complete
        assertFalse(DirectBootPlan.completeOnUnlock(DirectBootPlan.Start.FULL, false));
    }

    @Test
    void theWallpaperOnlyHomeHandsOffOnceShownAndDrawn() {
        assertTrue(DirectBootPlan.handOffNow(true, true, 0, 0, NOT_PRESENT));
        // Shown again after the lock screen, but no frame yet: it waits for one
        assertFalse(DirectBootPlan.handOffNow(true, false, 0, 0, NOT_PRESENT));
    }

    @Test
    void aWindowNotShownYetIsWaitedForPastTheFramesLimit() {
        // The A55, 2026-12-19 15:53: the lock screen left 1.5 s after the unlock, and a 1.5 s deadline ended the home
        // 4 ms after the system had shown it again, before it drew; black until the next home drew
        assertFalse(DirectBootPlan.handOffNow(false, false, DirectBootPlan.HAND_OFF_MAX_WAIT_MS, 0, NOT_PRESENT));
        assertFalse(DirectBootPlan.handOffNow(false, false, DirectBootPlan.HAND_OFF_NOT_SHOWN_MAX_WAIT_MS - 1, 0, NOT_PRESENT));
        // The lock screen stayed 5 s after the unlock (2026-12-19 01:59): the wait for a shown window is longer
        assertTrue(DirectBootPlan.HAND_OFF_NOT_SHOWN_MAX_WAIT_MS > 5_000L);
    }

    @Test
    void theWallpaperOnlyHomeNeverWaitsLongerThanTheLimits() {
        // Shown, and no frame comes: the frame's limit counts from when it was shown
        assertFalse(DirectBootPlan.handOffNow(true, false, 5_000, DirectBootPlan.HAND_OFF_MAX_WAIT_MS - 1, NOT_PRESENT));
        assertTrue(DirectBootPlan.handOffNow(true, false, 5_000, DirectBootPlan.HAND_OFF_MAX_WAIT_MS, NOT_PRESENT));
        // Never shown (the user unlocked into another app)
        assertTrue(DirectBootPlan.handOffNow(false, false, DirectBootPlan.HAND_OFF_NOT_SHOWN_MAX_WAIT_MS, 0, NOT_PRESENT));
        // Shown just before the long limit: that limit still holds
        assertTrue(DirectBootPlan.handOffNow(true, false, DirectBootPlan.HAND_OFF_NOT_SHOWN_MAX_WAIT_MS, 10, NOT_PRESENT));
    }

    @Test
    void theNextCheckComesAtTheNearestDeadline() {
        long notShown = DirectBootPlan.HAND_OFF_NOT_SHOWN_MAX_WAIT_MS;
        long frame = DirectBootPlan.HAND_OFF_MAX_WAIT_MS;
        assertEquals(notShown, DirectBootPlan.nextDeadlineInMs(false, 0, 0, NOT_PRESENT));
        assertEquals(notShown - 4_000, DirectBootPlan.nextDeadlineInMs(false, 4_000, 0, NOT_PRESENT));
        assertEquals(frame - 100, DirectBootPlan.nextDeadlineInMs(true, 4_000, 100, NOT_PRESENT));
        // Shown close to the long limit: that one comes first
        assertEquals(500, DirectBootPlan.nextDeadlineInMs(true, notShown - 500, 0, NOT_PRESENT));
        assertEquals(0, DirectBootPlan.nextDeadlineInMs(false, notShown + 5, 0, NOT_PRESENT));
        assertEquals(0, DirectBootPlan.nextDeadlineInMs(true, 2_000, frame + 5, NOT_PRESENT));
    }

    @Test
    void aLockScreenThatStaysSevenSecondsIsWaitedFor() {
        // The A55, 2026-12-19 17:23 and 19:37 (a build before the wait for the window): the lock screen left 7.6 s and
        // 7.1 s after the unlock, and a home that ended under it left the screen black for 2 s
        assertFalse(DirectBootPlan.handOffNow(false, false, 7_600, 0, NOT_PRESENT));
        assertFalse(DirectBootPlan.handOffNow(false, false, 20_000, 0, NOT_PRESENT));
        assertTrue(DirectBootPlan.handOffNow(false, false, DirectBootPlan.HAND_OFF_NOT_SHOWN_MAX_WAIT_MS, 0, NOT_PRESENT));
    }

    @Test
    void anUnlockIntoAnotherAppEndsSoonAfterTheLockScreenHasGone() {
        long present = DirectBootPlan.HAND_OFF_PRESENT_NOT_SHOWN_MS;
        assertFalse(DirectBootPlan.handOffNow(false, false, 4_000, 0, present - 1));
        assertTrue(DirectBootPlan.handOffNow(false, false, 4_000, 0, present));
        // Shown: the frame's rules hold, the lock screen's end does not end it before it draws
        assertFalse(DirectBootPlan.handOffNow(true, false, 4_000, 100, present + 1_000));
        assertTrue(DirectBootPlan.handOffNow(true, true, 4_000, 100, present + 1_000));
        // The next check comes when that wait is over
        assertEquals(present - 1_000, DirectBootPlan.nextDeadlineInMs(false, 4_000, 0, 1_000));
        assertEquals(DirectBootPlan.HAND_OFF_MAX_WAIT_MS - 100,
                DirectBootPlan.nextDeadlineInMs(true, 4_000, 100, 1_000));
        assertTrue(present < DirectBootPlan.HAND_OFF_NOT_SHOWN_MAX_WAIT_MS);
    }

    @Test
    void theHomesEndCompletesTheStartOnlyAfterTheHandOff() {
        assertTrue(DirectBootPlan.completeAtHomesEnd(true));
        // Made again for a new configuration while locked: nothing may read the storage
        assertFalse(DirectBootPlan.completeAtHomesEnd(false));
    }

    @Test
    void theUnlockBroadcastCompletesTheStartOnlyWithoutAWallpaperOnlyHome() {
        assertTrue(DirectBootPlan.completeAtUnlockBroadcast(false));
        assertFalse(DirectBootPlan.completeAtUnlockBroadcast(true));
        // The application's own completion comes after the home's longest wait, so it never comes first
        assertTrue(DirectBootPlan.FULL_START_BACKSTOP_MS > DirectBootPlan.HAND_OFF_NOT_SHOWN_MAX_WAIT_MS);
        assertTrue(DirectBootPlan.HAND_OFF_NOT_SHOWN_MAX_WAIT_MS > DirectBootPlan.HAND_OFF_MAX_WAIT_MS);
    }

    @Test
    void onlyAnActivityShownForTheWallpaperEndsAtTheUnlock() {
        assertTrue(DirectBootPlan.finishActivityOnUnlock(DirectBootPlan.Start.WALLPAPER_ONLY));
        assertFalse(DirectBootPlan.finishActivityOnUnlock(DirectBootPlan.Start.FULL));
    }

    @Test
    void theNextHomeReplacesTheWallpaperOnlyOneOnlyWhenItIsThisLauncherAndTheWindowIsShown() {
        String pkg = "com.android.launcher66";
        String launcher = "com.android.launcher66.Launcher";
        // The A55 after the SIM card's PIN: ended, the wallpaper-only home left the screen black for 1.5 s
        assertTrue(DirectBootPlan.replaceInPlace(true, pkg, launcher, pkg, launcher));
        assertFalse(DirectBootPlan.replaceInPlace(false, pkg, launcher, pkg, launcher), "not shown: nothing to keep on the screen");
        assertFalse(DirectBootPlan.replaceInPlace(true, "other.home", "other.home.Main", pkg, launcher), "another home is the user's");
        assertFalse(DirectBootPlan.replaceInPlace(true, "android",
                "com.android.internal.app.ResolverActivity", pkg, launcher), "no home chosen: the system's chooser");
        assertFalse(DirectBootPlan.replaceInPlace(true, null, null, pkg, launcher), "nothing answers");
        assertFalse(DirectBootPlan.replaceInPlace(true, pkg, pkg + ".Other", pkg, launcher), "another activity of this package");
    }
}

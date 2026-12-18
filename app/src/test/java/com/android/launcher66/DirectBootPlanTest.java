package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DirectBootPlanTest {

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
        assertTrue(DirectBootPlan.handOffNow(true, true, 0));
        // Shown again after the lock screen, but no frame yet: it waits for one
        assertFalse(DirectBootPlan.handOffNow(true, false, 0));
        // Not shown (the lock screen still over it, or the main thread stalled): it waits too
        assertFalse(DirectBootPlan.handOffNow(false, false, DirectBootPlan.HAND_OFF_MAX_WAIT_MS - 1));
    }

    @Test
    void theWallpaperOnlyHomeNeverWaitsLongerThanTheLimit() {
        assertTrue(DirectBootPlan.handOffNow(false, false, DirectBootPlan.HAND_OFF_MAX_WAIT_MS));
        assertTrue(DirectBootPlan.handOffNow(true, false, DirectBootPlan.HAND_OFF_MAX_WAIT_MS));
    }

    @Test
    void theUnlockBroadcastCompletesTheStartOnlyWithoutAWallpaperOnlyHome() {
        assertTrue(DirectBootPlan.completeAtUnlockBroadcast(false));
        assertFalse(DirectBootPlan.completeAtUnlockBroadcast(true));
        // The application's own completion comes after the home's longest wait, so it never comes first
        assertTrue(DirectBootPlan.FULL_START_BACKSTOP_MS > DirectBootPlan.HAND_OFF_MAX_WAIT_MS);
    }

    @Test
    void onlyAnActivityShownForTheWallpaperEndsAtTheUnlock() {
        assertTrue(DirectBootPlan.finishActivityOnUnlock(DirectBootPlan.Start.WALLPAPER_ONLY));
        assertFalse(DirectBootPlan.finishActivityOnUnlock(DirectBootPlan.Start.FULL));
    }
}

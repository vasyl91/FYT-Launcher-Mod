package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** When a swipe down closes the app drawer (DrawerSwipeDismiss). */
class DrawerSwipeDismissTest {

    private static final float SLOP = 16f;

    @Test
    void slowReleaseUsesThePositionAndKeepsTheOriginOnATie() {
        for (boolean open : new boolean[]{true, false}) {
            assertTrue(DrawerSwipeDismiss.settlesOpen(.501f, open, -599, 600));
            assertFalse(DrawerSwipeDismiss.settlesOpen(.499f, open, 599, 600));
        }
        assertTrue(DrawerSwipeDismiss.settlesOpen(.5f, true, 0, 600));
        assertFalse(DrawerSwipeDismiss.settlesOpen(.5f, false, 0, 600));
    }

    @Test
    void flingDirectionAlwaysWinsIncludingAtTheSpeedThreshold() {
        for (boolean open : new boolean[]{true, false}) {
            assertTrue(DrawerSwipeDismiss.settlesOpen(0f, open, 600, 600));
            assertFalse(DrawerSwipeDismiss.settlesOpen(1f, open, -600, 600));
        }
    }

    /** The drawer follows a swipe down from where it leaves the slop, mostly straight (D-145). */
    @Test
    void theDrawerFollowsASwipeDownPastTheSlop() {
        assertTrue(DrawerSwipeDismiss.startsFollow(0f, SLOP + 1f, SLOP));
        assertFalse(DrawerSwipeDismiss.startsFollow(0f, SLOP, SLOP), "within the slop");
        assertFalse(DrawerSwipeDismiss.startsFollow(0f, -100f, SLOP), "up");
        assertTrue(DrawerSwipeDismiss.startsFollow(20f, 40f, SLOP), "twice as far down as sideways");
        assertFalse(DrawerSwipeDismiss.startsFollow(21f, 40f, SLOP), "more sideways than that");
    }

    @Test
    void aSlantedSwipeNeverCloses() {
        assertFalse(DrawerSwipeDismiss.startsFollow(-200f, 200f, SLOP), "45 degrees");
    }
}

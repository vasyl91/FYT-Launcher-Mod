package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** When a swipe down closes the app drawer (DrawerSwipeDismiss). */
class DrawerSwipeDismissTest {

    private static final float DENSITY = 2f;
    private static final float SLOP = 16f;

    @Test
    void aLongSlowSwipeDownCloses() {
        assertTrue(DrawerSwipeDismiss.isDownSwipe(0f, 80f * DENSITY, 2000L, SLOP, DENSITY));
        assertFalse(DrawerSwipeDismiss.isDownSwipe(0f, 79f * DENSITY, 2000L, SLOP, DENSITY), "short and slow");
    }

    @Test
    void aShortFastSwipeDownCloses() {
        // 40 dp in 60 ms: 666 dp per second
        assertTrue(DrawerSwipeDismiss.isDownSwipe(0f, 40f * DENSITY, 60L, SLOP, DENSITY));
        // 40 dp in 100 ms: 400 dp per second
        assertFalse(DrawerSwipeDismiss.isDownSwipe(0f, 40f * DENSITY, 100L, SLOP, DENSITY), "too slow");
        assertFalse(DrawerSwipeDismiss.isDownSwipe(0f, 39f * DENSITY, 10L, SLOP, DENSITY), "too short");
    }

    @Test
    void aSwipeUpOrWithinTheSlopNeverCloses() {
        assertFalse(DrawerSwipeDismiss.isDownSwipe(0f, -300f, 100L, SLOP, DENSITY));
        assertFalse(DrawerSwipeDismiss.isDownSwipe(0f, SLOP, 1L, SLOP, DENSITY));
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
        assertTrue(DrawerSwipeDismiss.isDownSwipe(100f, 200f, 300L, SLOP, DENSITY), "twice as far down as sideways");
        assertFalse(DrawerSwipeDismiss.isDownSwipe(101f, 200f, 300L, SLOP, DENSITY), "more sideways than that");
        assertFalse(DrawerSwipeDismiss.isDownSwipe(-200f, 200f, 300L, SLOP, DENSITY), "45 degrees");
    }
}

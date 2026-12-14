package com.android.launcher66;

import static com.android.launcher66.TopEdgeSwipe.ACTION_CANCEL;
import static com.android.launcher66.TopEdgeSwipe.ACTION_DOWN;
import static com.android.launcher66.TopEdgeSwipe.ACTION_MOVE;
import static com.android.launcher66.TopEdgeSwipe.ACTION_UP;
import static com.android.launcher66.TopEdgeSwipe.Verdict.CANCEL;
import static com.android.launcher66.TopEdgeSwipe.Verdict.PASS;
import static com.android.launcher66.TopEdgeSwipe.Verdict.SWALLOW;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TopEdgeSwipeTest {

    private static final int SLOP = 21;
    private static final int ZONE = 150;

    private final TopEdgeSwipe mGate = new TopEdgeSwipe(SLOP, 400);

    @Test
    void aShortSwipeDownFromTheTopOpensNoApp() {
        assertEquals(PASS, mGate.onTouch(ACTION_DOWN, 300, 20, 0, ZONE), "the down goes to the icon as always");
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 302, 35, 30, 0), "within the slop: it may still be a tap");
        assertEquals(CANCEL, mGate.onTouch(ACTION_MOVE, 303, 60, 60, 0), "the system's swipe: the icon is cancelled");
        assertEquals(SWALLOW, mGate.onTouch(ACTION_MOVE, 303, 90, 80, 0));
        assertEquals(SWALLOW, mGate.onTouch(ACTION_UP, 303, 95, 100, 0), "no click at the up");
        assertEquals(PASS, mGate.onTouch(ACTION_DOWN, 300, 500, 2000, ZONE), "the next touch is the views' again");
    }

    @Test
    void aTapAtTheTopStaysATap() {
        assertEquals(PASS, mGate.onTouch(ACTION_DOWN, 300, 20, 0, ZONE));
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 305, 30, 50, 0));
        assertEquals(PASS, mGate.onTouch(ACTION_UP, 305, 30, 90, 0));
    }

    @Test
    void nothingIsWatchedWithTheBarShownOrBelowTheEdge() {
        assertEquals(PASS, mGate.onTouch(ACTION_DOWN, 300, 20, 0, 0), "the status bar is shown");
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 300, 200, 50, 0));
        assertEquals(PASS, mGate.onTouch(ACTION_UP, 300, 200, 90, 0));

        assertEquals(PASS, mGate.onTouch(ACTION_DOWN, 300, 160, 0, ZONE), "below the edge");
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 300, 400, 50, 0));
    }

    @Test
    void aSidewaysSwipeAndALongPressAreNeverCut() {
        mGate.onTouch(ACTION_DOWN, 300, 20, 0, ZONE);
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 360, 30, 40, 0), "the pages move");
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 380, 120, 80, 0), "and keep moving");

        mGate.onTouch(ACTION_DOWN, 300, 20, 0, ZONE);
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 300, 25, 450, 0), "the long press fired: the item menu");
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 300, 200, 500, 0), "its drag goes on");
    }

    @Test
    void aCancelledGestureEndsWithTheSystemsCancelToo() {
        mGate.onTouch(ACTION_DOWN, 300, 20, 0, ZONE);
        assertEquals(CANCEL, mGate.onTouch(ACTION_MOVE, 300, 80, 40, 0));
        assertEquals(SWALLOW, mGate.onTouch(ACTION_CANCEL, 300, 80, 60, 0));
    }

    @Test
    void theEdgeIsTheSystemsThresholdBelowACutoutAndAtLeastTheStatusBar() {
        assertEquals(63, TopEdgeSwipe.zone(63, 0, 2.625f), "no cutout: the status bar");
        assertEquals(147, TopEdgeSwipe.zone(84, 84, 2.625f), "a camera at the top: 24 dp below it");
        assertEquals(48, TopEdgeSwipe.zone(40, 0, 2f), "a low status bar: 24 dp");
    }
}

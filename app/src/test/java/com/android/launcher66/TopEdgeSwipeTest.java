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
    void aDiagonalDownwardMoveMayCrossBothThresholdsInOneFrame() {
        mGate.onTouch(ACTION_DOWN, 300, 73, 0, ZONE);
        assertEquals(CANCEL, mGate.onTouch(ACTION_MOVE, 330, 155, 60, 0));
        assertEquals(SWALLOW, mGate.onTouch(ACTION_UP, 340, 220, 85, 0));
    }

    @Test
    void theLiftCanCompleteAFastFlickButACancelCannot() {
        mGate.onTouch(ACTION_DOWN, 300, 73, 0, ZONE);
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 301, 80, 40, 0));
        assertEquals(CANCEL, mGate.onTouch(ACTION_UP, 325, 170, 85, 0));
        assertEquals(PASS, mGate.onTouch(ACTION_DOWN, 300, 73, 100, ZONE));
        assertEquals(PASS, mGate.onTouch(ACTION_CANCEL, 325, 170, 185, 0));
        mGate.onTouch(ACTION_DOWN, 300, 73, 200, ZONE);
        assertEquals(PASS, mGate.onTouch(ACTION_UP, 325, 170, 700, 0));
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

    @Test
    void aSwipeUnderTheShownBarHidesItOrOpensTheNotifications() {
        int surface = TopEdgeSwipe.surface(60);
        assertEquals(PASS, mGate.onTouch(ACTION_DOWN, 300, 120, 0, 0, surface), "the icon gets the down");
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 301, 110, 20, 0, 0), "within the slop");
        assertEquals(CANCEL, mGate.onTouch(ACTION_MOVE, 302, 80, 40, 0, 0), "up: the icon is cancelled");
        assertEquals(TopEdgeSwipe.Action.HIDE_BAR, mGate.firedAction());
        assertEquals(SWALLOW, mGate.onTouch(ACTION_UP, 302, 40, 60, 0, 0));

        assertEquals(PASS, mGate.onTouch(ACTION_DOWN, 300, 120, 1000, 0, surface));
        assertEquals(TopEdgeSwipe.Action.NONE, mGate.firedAction(), "a new gesture asks for nothing yet");
        assertEquals(CANCEL, mGate.onTouch(ACTION_MOVE, 302, 160, 1040, 0, 0), "down: the second swipe down");
        assertEquals(TopEdgeSwipe.Action.OPEN_SHADE, mGate.firedAction());
    }

    @Test
    void theSurfaceLetsTapsLongPressesAndSidewaysSwipesThrough() {
        int surface = TopEdgeSwipe.surface(60);
        mGate.onTouch(ACTION_DOWN, 300, 120, 0, 0, surface);
        assertEquals(PASS, mGate.onTouch(ACTION_UP, 303, 122, 80, 0, 0), "a tap");

        mGate.onTouch(ACTION_DOWN, 300, 120, 0, 0, surface);
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 300, 122, 450, 0, 0), "the long press fired");
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 300, 30, 500, 0, 0), "its drag goes on, up too");

        mGate.onTouch(ACTION_DOWN, 300, 120, 0, 0, surface);
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 360, 130, 40, 0, 0), "the pages move");
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 380, 40, 80, 0, 0), "and keep moving");
        assertEquals(TopEdgeSwipe.Action.NONE, mGate.firedAction());

        assertEquals(PASS, mGate.onTouch(ACTION_DOWN, 300, surface, 0, 0, surface), "below the surface");
        assertEquals(PASS, mGate.onTouch(ACTION_MOVE, 300, 40, 40, 0, 0));
    }

    @Test
    void theSystemsSwipeFromTheEdgeAsksForNothing() {
        mGate.onTouch(ACTION_DOWN, 300, 20, 0, ZONE, TopEdgeSwipe.surface(60));
        assertEquals(CANCEL, mGate.onTouch(ACTION_MOVE, 303, 60, 60, 0, 0));
        assertEquals(TopEdgeSwipe.Action.NONE, mGate.firedAction(), "the system brings the bar");
    }

    @Test
    void theSurfaceIsTheBarAndTwoBarsUnderIt() {
        assertEquals(180, TopEdgeSwipe.surface(60));
    }

    /** A bar that clears a camera cutout is taller than status_bar_height: the surface follows the bar (the A55). */
    @Test
    void theSurfaceFollowsTheBarsRealHeight() {
        assertEquals(110, TopEdgeSwipe.barHeight(68, 110), "the bar the window says, taller than the dimension");
        assertEquals(68, TopEdgeSwipe.barHeight(68, 0), "the dimension where the window says nothing");
        assertEquals(68, TopEdgeSwipe.barHeight(68, 60), "never less than the dimension");
        int surface = TopEdgeSwipe.surface(TopEdgeSwipe.barHeight(68, 110));
        assertEquals(330, surface);
        // A swipe up that starts a finger's width under the bar is the surface's
        assertEquals(PASS, mGate.onTouch(ACTION_DOWN, 300, 260, 0, 0, surface));
        assertEquals(CANCEL, mGate.onTouch(ACTION_MOVE, 302, 200, 40, 0, 0));
        assertEquals(TopEdgeSwipe.Action.HIDE_BAR, mGate.firedAction());
    }
}

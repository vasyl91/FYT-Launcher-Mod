package com.android.launcher66;

import static com.android.launcher66.StatusBarMonitorTracker.ACTION_DOWN;
import static com.android.launcher66.StatusBarMonitorTracker.ACTION_MOVE;
import static com.android.launcher66.StatusBarMonitorTracker.ACTION_POINTER_DOWN;
import static com.android.launcher66.StatusBarMonitorTracker.ACTION_UP;
import static com.android.launcher66.StatusBarMonitorTracker.Result.NONE;
import static com.android.launcher66.StatusBarMonitorTracker.Result.PILFER_AND_HIDE;
import static com.android.launcher66.StatusBarMonitorTracker.Result.PILFER_AND_SHADE;
import static com.android.launcher66.StatusBarMonitorTracker.Result.STOP;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StatusBarMonitorTrackerTest {

    private static final int SLOP = 21;
    private static final int BAR = 60;
    private static final int SURFACE = TopEdgeSwipe.surface(BAR);

    private final StatusBarMonitorTracker mTracker = new StatusBarMonitorTracker(SLOP, 400);

    private StatusBarMonitorTracker.Result down(float x, float y) {
        return mTracker.onEvent(ACTION_DOWN, x, y, 0, 1, BAR, SURFACE);
    }

    private StatusBarMonitorTracker.Result move(float x, float y, long time) {
        return mTracker.onEvent(ACTION_MOVE, x, y, time, 1, 0, 0);
    }

    @Test
    void theSurfaceIsTheBarAndTwoBarsUnderIt() {
        assertEquals(180, SURFACE);
    }

    @Test
    void aSwipeUpOnTheBarOrUnderItHidesTheBar() {
        assertEquals(NONE, down(300, 30), "on the bar");
        assertEquals(NONE, move(300, 20, 20), "within the slop");
        assertEquals(PILFER_AND_HIDE, move(301, 5, 40));
        assertEquals(NONE, move(301, 0, 60), "the gesture is over for the tracker");

        assertEquals(NONE, down(300, 150), "under the bar");
        assertEquals(PILFER_AND_HIDE, move(305, 100, 40));
    }

    @Test
    void aSwipeDownUnderTheBarOpensTheNotificationsAndOnTheBarItIsTheSystems() {
        assertEquals(NONE, down(300, 100));
        assertEquals(PILFER_AND_SHADE, move(302, 140, 40), "the second swipe down");

        assertEquals(NONE, down(300, 30));
        assertEquals(STOP, move(302, 70, 40), "the bar's own swipe opens the notifications");
    }

    @Test
    void aTapALongPressASidewaysSwipeAndTwoFingersAreLeftAlone() {
        down(300, 100);
        assertEquals(STOP, mTracker.onEvent(ACTION_UP, 302, 102, 80, 1, 0, 0), "a tap");

        down(300, 100);
        assertEquals(STOP, move(300, 140, 450), "a long press and then a drag");

        down(300, 100);
        assertEquals(STOP, move(360, 110, 40), "sideways");

        down(300, 100);
        assertEquals(STOP, mTracker.onEvent(ACTION_POINTER_DOWN, 300, 100, 30, 2, 0, 0), "a second finger");

        assertEquals(STOP, mTracker.onEvent(ACTION_DOWN, 300, 100, 0, 2, BAR, SURFACE));
    }

    @Test
    void nothingIsWatchedBelowTheSurfaceOrWithoutOne() {
        assertEquals(NONE, down(300, SURFACE));
        assertEquals(NONE, move(300, 0, 40), "not the surface's");

        assertEquals(NONE, mTracker.onEvent(ACTION_DOWN, 300, 30, 0, 1, BAR, 0), "the bar is not shown");
        assertEquals(NONE, move(300, 0, 40));
    }
}

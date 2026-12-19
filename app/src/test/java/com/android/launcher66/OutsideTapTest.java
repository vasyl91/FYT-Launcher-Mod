package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import android.view.MotionEvent;

import org.junit.jupiter.api.Test;

/**
 * A touch beside the item menu or a widget's resize frame: a single tap only closes them, anything else goes on (the
 * owner, 2026-12-19, evening).
 */
class OutsideTapTest {

    private static final int SLOP = 10;
    private static final long LONG_PRESS = 400L;

    private static OutsideTap closedAt(float x, float y, long time) {
        OutsideTap tap = new OutsideTap(SLOP, LONG_PRESS);
        tap.down(true, x, y, time);
        return tap;
    }

    @Test
    void theActionsAreMotionEvents() {
        assertEquals(MotionEvent.ACTION_DOWN, OutsideTap.ACTION_DOWN);
        assertEquals(MotionEvent.ACTION_UP, OutsideTap.ACTION_UP);
        assertEquals(MotionEvent.ACTION_MOVE, OutsideTap.ACTION_MOVE);
        assertEquals(MotionEvent.ACTION_CANCEL, OutsideTap.ACTION_CANCEL);
        assertEquals(MotionEvent.ACTION_POINTER_DOWN, OutsideTap.ACTION_POINTER_DOWN);
    }

    @Test
    void aSingleTapThatClosedTheMenuEndsAsACancel() {
        OutsideTap tap = closedAt(100, 100, 1000);
        assertFalse(tap.endsTap(OutsideTap.ACTION_MOVE, 1, 104, 103, 1050), "a move within the slop");
        assertTrue(tap.endsTap(OutsideTap.ACTION_UP, 1, 105, 104, 1120));
        assertFalse(tap.isPending());
    }

    @Test
    void aSwipeGoesOn() {
        OutsideTap tap = closedAt(100, 100, 1000);
        assertFalse(tap.endsTap(OutsideTap.ACTION_MOVE, 1, 100, 140, 1030), "past the slop: the pages, the drawer");
        assertFalse(tap.isPending());
        assertFalse(tap.endsTap(OutsideTap.ACTION_UP, 1, 100, 100, 1060), "even back where it went down");
    }

    @Test
    void aLongPressGoesOn() {
        OutsideTap tap = closedAt(100, 100, 1000);
        assertFalse(tap.endsTap(OutsideTap.ACTION_MOVE, 1, 101, 100, 1000 + LONG_PRESS), "held as long as a long press");
        assertFalse(tap.endsTap(OutsideTap.ACTION_UP, 1, 101, 100, 1000 + LONG_PRESS + 300));
        // Held still with no move in between
        OutsideTap still = closedAt(100, 100, 1000);
        assertFalse(still.endsTap(OutsideTap.ACTION_UP, 1, 100, 100, 1000 + LONG_PRESS));
    }

    @Test
    void aSecondFingerGoesOn() {
        OutsideTap tap = closedAt(100, 100, 1000);
        assertFalse(tap.endsTap(OutsideTap.ACTION_POINTER_DOWN, 2, 100, 100, 1010));
        assertFalse(tap.endsTap(OutsideTap.ACTION_UP, 1, 100, 100, 1050));
        OutsideTap moved = closedAt(100, 100, 1000);
        assertFalse(moved.endsTap(OutsideTap.ACTION_MOVE, 2, 100, 100, 1010));
        assertFalse(moved.isPending());
    }

    @Test
    void aTouchThatClosedNothingIsNeverChanged() {
        OutsideTap tap = new OutsideTap(SLOP, LONG_PRESS);
        tap.down(false, 100, 100, 1000);
        assertFalse(tap.endsTap(OutsideTap.ACTION_UP, 1, 100, 100, 1050));
    }

    @Test
    void aCancelOrAResetEndsIt() {
        OutsideTap tap = closedAt(100, 100, 1000);
        assertFalse(tap.endsTap(OutsideTap.ACTION_CANCEL, 1, 100, 100, 1050));
        assertFalse(tap.endsTap(OutsideTap.ACTION_UP, 1, 100, 100, 1060), "the next up is no tap of it");
        OutsideTap gone = closedAt(100, 100, 1000);
        gone.reset();
        assertFalse(gone.endsTap(OutsideTap.ACTION_UP, 1, 100, 100, 1050));
    }
}

package com.syu.util;

import static com.syu.util.ColdPaneCover.Action.*;
import static org.junit.jupiter.api.Assertions.*;

import android.view.PixelCopy;
import org.junit.jupiter.api.Test;

class ColdPaneCoverTest {
    private final ColdPaneCover cover = new ColdPaneCover(0, 250, 3500);

    @Test void delayedHostThenTaskThenBuffer() {
        assertEquals(WAIT, cover.next(3500, -1, 0, false, null));
        assertEquals(WAIT, cover.next(7200, 14, 1, false, null));
        assertEquals(WAIT, cover.next(7550, 14, 1, true, true));
        assertEquals(WAIT, cover.next(7600, 14, 1, true, false));
        assertEquals(WAIT, cover.next(7650, 14, 1, true, true));
        assertEquals(CHECK_BUFFER, cover.next(7700, 14, 1, true, true));
        assertFalse(cover.needsTaskCheck(14, 1));
        cover.result(cover.token(), PixelCopy.ERROR_SOURCE_NO_DATA);
        assertEquals(WAIT, cover.next(7750, 14, 1, true, null));
        assertEquals(CHECK_BUFFER, cover.next(17700, 14, 1, true, null));
        cover.result(cover.token(), PixelCopy.SUCCESS);
        assertEquals(REVEAL, cover.next(17750, 14, 1, true, null));
    }

    @Test void aSurfaceReplacementDiscardsLateSuccess() {
        cover.next(50, 3, 1, true, true);
        assertEquals(CHECK_BUFFER, cover.next(100, 3, 1, true, true));
        int first = cover.token();
        assertTrue(cover.needsTaskCheck(3, 2));
        assertEquals(WAIT, cover.next(150, 3, 2, true, true));
        assertEquals(CHECK_BUFFER, cover.next(200, 3, 2, true, true));
        assertFalse(cover.result(first, PixelCopy.SUCCESS));
        assertEquals(WAIT, cover.next(500, 3, 2, true, null));
        cover.result(cover.token(), PixelCopy.SUCCESS);
        assertEquals(REVEAL, cover.next(550, 3, 2, true, null));
    }

    @Test void readySurfaceStillGetsTheNormalSettleTime() {
        cover.next(50, 3, 1, true, true);
        cover.next(100, 3, 1, true, true);
        assertTrue(cover.result(cover.token(), PixelCopy.SUCCESS));
        assertFalse(cover.result(cover.token(), PixelCopy.SUCCESS));
        assertEquals(WAIT, cover.next(300, 3, 1, true, null));
        assertEquals(50, cover.pollDelay(300));
        assertEquals(WAIT, cover.next(369, 3, 1, true, null));
        assertEquals(11, cover.pollDelay(369));
        assertEquals(REVEAL, cover.next(380, 3, 1, true, null));
    }

    @Test void earlyBufferRespectsLongerMinimumCoverTime() {
        var pane = new ColdPaneCover(0, 900, 3500);
        pane.next(50, 3, 1, true, true);
        pane.next(100, 3, 1, true, true);
        assertTrue(pane.result(pane.token(), PixelCopy.SUCCESS));
        assertEquals(WAIT, pane.next(890, 3, 1, true, null));
        assertEquals(10, pane.pollDelay(890));
        assertEquals(REVEAL, pane.next(900, 3, 1, true, null));
    }

    @Test void unsupportedReadbackHasAShortFallback() {
        assertEquals(CHECK_BUFFER, cover.next(50, 3, 1, true, null));
        cover.result(cover.token(), PixelCopy.ERROR_SOURCE_INVALID);
        assertEquals(WAIT, cover.next(640, 3, 1, true, null));
        assertEquals(REVEAL, cover.next(650, 3, 1, true, null));
    }

    @Test void deadlinesBoundMissingHostFailedLaunchAndHungProbe() {
        assertEquals(TIMEOUT, cover.next(15000, -1, 0, false, null));
        var failed = new ColdPaneCover(0, 250, 3500);
        failed.next(50, 5, 0, false, null);
        assertEquals(TIMEOUT, failed.next(3550, 5, 0, false, null));
        var stuck = new ColdPaneCover(0, 250, 3500);
        assertEquals(CHECK_BUFFER, stuck.next(50, 5, 0, true, null));
        assertEquals(TIMEOUT, stuck.next(12050, 5, 0, true, null));
        assertFalse(stuck.result(stuck.token(), PixelCopy.SUCCESS));
        var moved = new ColdPaneCover(0, 250, 3500);
        moved.next(14500, 7, 0, true, null);
        assertEquals(TIMEOUT, moved.next(20000, 8, 1, true, null));
    }

    private ColdPaneCover emptyAtDeadline(long first) {
        var state = new ColdPaneCover(0, 250, 3500);
        assertEquals(WAIT, state.next(first, 6, 1, true, true));
        assertEquals(CHECK_BUFFER, state.next(first + 50, 6, 1, true, true));
        state.result(state.token(), PixelCopy.ERROR_SOURCE_NO_DATA);
        assertEquals(CHECK_BUFFER, state.next(first + 11800, 6, 1, true, null));
        state.result(state.token(), PixelCopy.ERROR_SOURCE_NO_DATA);
        return state;
    }

    @Test void aStillVisibleSlowAppCanDrawJustAfterTwelveSeconds() {
        var state = emptyAtDeadline(50);
        assertTrue(state.canRecheck(12050));
        assertEquals(CHECK_BUFFER, state.next(12050, 6, 1, true, true));
        assertTrue(state.usedGrace());
        assertTrue(state.result(state.token(), PixelCopy.SUCCESS));
        assertEquals(REVEAL, state.next(13220, 6, 1, true, null));
    }

    @Test void noGraceForGoneUnknownReplacedOrStalledSources() {
        for (Boolean visible : new Boolean[]{false, null}) {
            assertEquals(TIMEOUT, emptyAtDeadline(50).next(12050, 6, 1, true, visible));
        }
        assertEquals(TIMEOUT, emptyAtDeadline(50).next(12050, 6, 2, true, true));
        assertEquals(TIMEOUT, emptyAtDeadline(50).next(12800, 6, 1, true, true));
        var state = emptyAtDeadline(50);
        assertEquals(CHECK_BUFFER, state.next(12050, 6, 1, true, true));
        state.result(state.token(), PixelCopy.ERROR_SOURCE_NO_DATA);
        assertEquals(CHECK_BUFFER, state.next(13850, 6, 1, true, null));
        state.result(state.token(), PixelCopy.ERROR_SOURCE_NO_DATA);
        assertFalse(state.canRecheck(14050));
        assertEquals(TIMEOUT, state.next(14050, 6, 1, true, true));
    }

    @Test void lateDisplayStillHasTheSameAbsoluteDeadline() {
        var state = emptyAtDeadline(7000);
        assertEquals(CHECK_BUFFER, state.next(19000, 6, 1, true, true));
        assertEquals(TIMEOUT, state.next(20000, 6, 1, true, null));
    }
}

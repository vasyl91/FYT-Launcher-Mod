package com.android.launcher66;

import static com.android.launcher66.StatusBarPageGate.Step.FOLLOW;
import static com.android.launcher66.StatusBarPageGate.Step.PASS;
import static com.android.launcher66.StatusBarPageGate.Step.TAKE;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class StatusBarPageGateTest {

    private static final int DOWN = 0, UP = 1, MOVE = 2, CANCEL = 3, POINTER_DOWN = 5;
    private StatusBarPageGate gate;

    @BeforeEach
    void theMiddleOfTheBar() {
        gate = new StatusBarPageGate(256, 13, 768, 40, 8, 500);
    }

    private StatusBarPageGate.Step at(int action, float x, float y, long time) {
        return gate.onEvent(action, x, y, time, 1);
    }

    @Test
    void aSidewaysSwipeIsTakenOnceAndFollowedToItsEnd() {
        assertEquals(PASS, at(DOWN, 500, 20, 0));
        assertEquals(PASS, at(MOVE, 506, 21, 10));
        assertEquals(TAKE, at(MOVE, 520, 24, 20));
        assertEquals(FOLLOW, at(MOVE, 600, 90, 900), "it stays a swipe wherever and however long it goes");
        assertEquals(FOLLOW, gate.onEvent(POINTER_DOWN, 600, 90, 910, 2));
        assertEquals(FOLLOW, at(UP, 640, 90, 950));
        assertEquals(PASS, at(MOVE, 700, 20, 960));
    }

    @Test
    void aTapALongPressAndASwipeDownBelongToTheWindowBelow() {
        at(DOWN, 500, 20, 0);
        assertEquals(PASS, at(UP, 502, 21, 60));

        at(DOWN, 500, 20, 100);
        assertEquals(PASS, at(MOVE, 501, 20, 620));
        assertEquals(PASS, at(MOVE, 600, 20, 700), "a drag after a long press");
        assertEquals(PASS, at(UP, 600, 20, 720));

        at(DOWN, 500, 20, 1000);
        assertEquals(PASS, at(MOVE, 503, 60, 1020));
        assertEquals(PASS, at(MOVE, 700, 60, 1040), "the notifications, however the finger goes on");
        assertEquals(PASS, at(CANCEL, 700, 60, 1050));
    }

    @Test
    void onlyOneFingerInsideTheAreaCounts() {
        for (float[] outside : new float[][]{{255, 20}, {768, 20}, {500, 12}, {500, 40}}) {
            at(DOWN, outside[0], outside[1], 0);
            assertEquals(PASS, at(MOVE, outside[0] + 60, outside[1], 20));
            at(UP, outside[0] + 60, outside[1], 30);
        }
        at(DOWN, 500, 20, 100);
        assertEquals(PASS, gate.onEvent(POINTER_DOWN, 500, 20, 110, 2));
        assertEquals(PASS, at(MOVE, 600, 20, 130));
    }
}

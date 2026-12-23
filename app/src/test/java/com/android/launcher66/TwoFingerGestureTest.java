package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Two fingers on the pages: which gesture they make, and when the touch is theirs. */
class TwoFingerGestureTest {

    private static final int SLOP = 8;
    private static final int SHORT_SIDE = 1000;

    private final TwoFingerGesture gesture = new TwoFingerGesture(SLOP);

    /** The fingers go in ten steps from "x1,y1 x2,y2" by the ways given; the gesture they end in, null for none. */
    private GestureInput go(float x1, float y1, float x2, float y2, float dx1, float dy1, float dx2, float dy2) {
        gesture.reset();
        gesture.down(x1, y1, x2, y2, SHORT_SIDE);
        for (int i = 1; i <= 10; i++) {
            float part = i / 10f;
            GestureInput found = gesture.move(x1 + dx1 * part, y1 + dy1 * part, x2 + dx2 * part, y2 + dy2 * part);
            if (found != null) return found;
        }
        return null;
    }

    @Test void twoFingersThatGoTogetherSwipe() {
        assertEquals(GestureInput.TWO_FINGER_SWIPE_UP, go(400, 600, 550, 600, 0, -150, 0, -150));
        assertEquals(GestureInput.TWO_FINGER_SWIPE_DOWN, go(400, 600, 550, 600, 20, 150, -10, 150));
        assertEquals(GestureInput.TWO_FINGER_SWIPE_UP, go(400, 600, 550, 600, 0, -170, 0, -90),
                "one finger may lead, that is no turn");
        assertNull(go(400, 600, 550, 600, 0, -110, 0, -110), "too short: 12 % of the shorter side");
        assertTrue(gesture.taking(), "nothing under the fingers moves along all the same");
    }

    @Test void theyPinchAwayFromAndTowardsEachOther() {
        assertEquals(GestureInput.PINCH_OUT, go(400, 600, 600, 600, -30, 0, 30, 0));
        assertEquals(GestureInput.PINCH_IN, go(300, 400, 600, 800, 40, 50, -40, -50));
        assertEquals(GestureInput.PINCH_OUT, go(400, 800, 500, 600, 0, 0, 30, -70), "a thumb that rests");
        assertEquals(GestureInput.PINCH_IN, go(400, 800, 500, 500, 5, -8, -20, 80), "a thumb that hardly moves");
        assertNull(go(400, 600, 600, 600, -20, 0, 20, 0), "1.2 times as far");
    }

    @Test void theyTurnBothWays() {
        // On the screen y grows downward: the right finger going down turns clockwise
        assertEquals(GestureInput.ROTATE_CLOCKWISE, go(400, 600, 600, 600, 15, -60, -15, 60));
        assertEquals(GestureInput.ROTATE_COUNTERCLOCKWISE, go(400, 600, 600, 600, 15, 60, -15, -60));
        assertEquals(GestureInput.ROTATE_CLOCKWISE, go(500, 700, 500, 500, 0, 0, 110, 30), "around the thumb");
        // Over the line where an angle jumps from 180 to -180 degrees
        assertEquals(GestureInput.ROTATE_CLOCKWISE, go(600, 590, 400, 610, -15, 60, 15, -60));
        assertNull(go(400, 600, 600, 600, 5, -40, -5, 40), "some 22 degrees");
    }

    @Test void aMoveThatPassesBothThresholdsIsWhatItIsMore() {
        gesture.down(400, 600, 600, 600, SHORT_SIDE);
        // 1.3 times as far and turned by 45 degrees at once, as a slow unit reports it
        assertEquals(GestureInput.ROTATE_CLOCKWISE, gesture.move(408, 508, 592, 692));
        gesture.reset();
        gesture.down(400, 600, 600, 600, SHORT_SIDE);
        assertEquals(GestureInput.PINCH_OUT, gesture.move(300, 540, 700, 660), "twice as far, 17 degrees");
    }

    @Test void theTouchIsTheirsOnceTheyMoveAndItEndsInOneGesture() {
        gesture.down(400, 600, 600, 600, SHORT_SIDE);
        assertNull(gesture.move(396, 600, 604, 600));
        assertTrue(gesture.active());
        assertFalse(gesture.taking(), "two fingers that rest may be a tap");
        assertNull(gesture.move(390, 600, 610, 600));
        assertTrue(gesture.taking());
        assertEquals(GestureInput.PINCH_OUT, gesture.move(370, 600, 630, 600));
        assertNull(gesture.move(300, 600, 700, 600), "once");
        assertNull(gesture.move(400, 400, 600, 800));
        assertTrue(gesture.taking(), "the rest of the touch is nobody else's");
        gesture.reset();
        assertFalse(gesture.active());
    }

    @Test void theSideIsLeftToThePages() {
        assertNull(go(400, 600, 550, 600, -300, 10, -300, 10));
        assertFalse(gesture.active());
        // The second finger starts late: still a swipe to the side, not a pinch
        gesture.down(400, 600, 550, 600, SHORT_SIDE);
        assertNull(gesture.move(390, 600, 546, 600));
        assertNull(gesture.move(380, 600, 536, 600));
        assertFalse(gesture.active());
    }

    @Test void aFingerThatLeavesOrAThirdOneEndsIt() {
        gesture.down(400, 600, 600, 600, SHORT_SIDE);
        gesture.end();
        assertFalse(gesture.active(), "the views keep the touch they still have");
        assertNull(gesture.move(300, 600, 700, 600));

        gesture.down(400, 600, 600, 600, SHORT_SIDE);
        assertNull(gesture.move(390, 600, 610, 600));
        gesture.end();
        assertNull(gesture.move(300, 600, 700, 600));
        assertTrue(gesture.taking(), "the views have lost it already");
    }
}

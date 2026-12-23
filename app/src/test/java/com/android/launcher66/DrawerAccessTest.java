package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DrawerAccessTest {

    @Test
    void theSwipeUpIsRequiredWithoutTheBarOrWithoutItsButton() {
        assertFalse(DrawerAccess.swipeUpRequired(true, false));
        assertTrue(DrawerAccess.swipeUpRequired(false, false));
        assertTrue(DrawerAccess.swipeUpRequired(true, true));
        assertTrue(DrawerAccess.swipeUpRequired(false, true));
    }

    @Test
    void everyOtherInputIsAWayInButASwipeToTheSide() {
        for (GestureInput input : GestureInput.values()) {
            boolean side = input == GestureInput.SWIPE_LEFT || input == GestureInput.SWIPE_RIGHT;
            assertEquals(input != GestureInput.SWIPE_UP && !side, DrawerAccess.isWayIn(input), input.key);
        }
    }
}

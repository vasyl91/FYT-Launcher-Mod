package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class OutsideTouchSwallowTest {

    private final List<Long> asked = new ArrayList<>();

    private OutsideTouchSwallow.Closer closes(boolean closes) {
        return downTime -> {
            asked.add(downTime);
            return closes;
        };
    }

    @Test
    void aTouchThatClosesTheMenuIsSwallowedToItsEnd() {
        OutsideTouchSwallow swallow = new OutsideTouchSwallow();
        OutsideTouchSwallow.Closer closer = closes(true);
        assertTrue(swallow.swallows(true, false, 100L, closer));
        assertTrue(swallow.swallows(false, false, 100L, closer), "its moves");
        assertTrue(swallow.swallows(false, true, 100L, closer), "its finger up");
        assertEquals(List.of(100L), asked, "only the finger down asks");
    }

    @Test
    void aTouchWithNoMenuToCloseGoesToTheBar() {
        OutsideTouchSwallow swallow = new OutsideTouchSwallow();
        OutsideTouchSwallow.Closer closer = closes(false);
        assertFalse(swallow.swallows(true, false, 5L, closer));
        assertFalse(swallow.swallows(false, false, 5L, closer));
        assertFalse(swallow.swallows(false, true, 5L, closer));
    }

    @Test
    void theNextGestureStartsAfresh() {
        OutsideTouchSwallow swallow = new OutsideTouchSwallow();
        assertTrue(swallow.swallows(true, false, 1L, closes(true)));
        assertTrue(swallow.swallows(false, true, 1L, closes(true)), "a cancel ends it as an up does");
        assertFalse(swallow.swallows(true, false, 2L, closes(false)));
        assertFalse(swallow.swallows(false, false, 2L, closes(true)), "a move asks nothing");
    }

    @Test
    void aWindowThatGoesMidGestureForgetsIt() {
        OutsideTouchSwallow swallow = new OutsideTouchSwallow();
        assertTrue(swallow.swallows(true, false, 1L, closes(true)));
        swallow.reset();
        assertFalse(swallow.swallows(false, false, 1L, closes(true)));
    }
}

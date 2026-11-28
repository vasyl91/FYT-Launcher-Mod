package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ListScrollTest {

    private static final int ROW = 200;
    private static final int CONTENT = 1500;

    @Test
    void theRangeCountsEveryItemsRealHeight() {
        assertEquals(16 + 10 * ROW + 16, ListScroll.range(10, -1, ROW, CONTENT, 16, 16));
        // the open content (position 3) is much higher than a row
        assertEquals(16 + 9 * ROW + CONTENT + 16, ListScroll.range(10, 3, ROW, CONTENT, 16, 16));
    }

    @Test
    void theOffsetGrowsSmoothlyPastTheOpenContent() {
        // scrolled into the content: the rows above it and the part of it scrolled off
        assertEquals(3 * ROW + 700, ListScroll.offset(3, 16 - 700, 3, ROW, CONTENT, 16));
        // one pixel further the content has gone: the next row starts where the content ended, no jump
        int beforeLeaving = ListScroll.offset(3, 16 - (CONTENT - 1), 3, ROW, CONTENT, 16);
        int afterLeaving = ListScroll.offset(4, 16 - 0, 3, ROW, CONTENT, 16);
        assertEquals(beforeLeaving + 1, afterLeaving);
    }

    @Test
    void atTheTopTheOffsetIsNone() {
        assertEquals(0, ListScroll.offset(0, 16, 3, ROW, CONTENT, 16));
        assertEquals(0, ListScroll.offset(-1, 0, -1, ROW, CONTENT, 16));
    }
}

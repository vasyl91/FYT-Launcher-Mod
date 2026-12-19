package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

class ShownWidgetIdsTest {

    @Test
    void theWidgetsShownAreKeptInTheOrderTheirViewsWereMade() {
        ShownWidgetIds ids = new ShownWidgetIds();
        ids.shown(85);
        ids.shown(83);
        // A page bound again makes the view again: still one entry
        ids.shown(85);

        assertArrayEquals(new int[] {85, 83}, ids.toArray());
    }

    @Test
    void aDeletedWidgetLeavesAndAClearEmptiesTheList() {
        ShownWidgetIds ids = new ShownWidgetIds();
        ids.shown(85);
        ids.shown(83);

        ids.deleted(85);
        assertArrayEquals(new int[] {83}, ids.toArray());

        ids.deleted(99);
        assertArrayEquals(new int[] {83}, ids.toArray());

        ids.clear();
        assertArrayEquals(new int[0], ids.toArray());
    }
}

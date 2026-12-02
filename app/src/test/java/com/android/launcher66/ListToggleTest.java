package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

/** What a tap on a row of the widget list changes (ListToggle): only the rows and contents concerned, the row kept. */
class ListToggleTest {

    private static ListToggle.Change removed(int position) {
        return new ListToggle.Change(ListToggle.Change.REMOVED, position);
    }

    private static ListToggle.Change inserted(int position) {
        return new ListToggle.Change(ListToggle.Change.INSERTED, position);
    }

    private static ListToggle.Change changed(int position) {
        return new ListToggle.Change(ListToggle.Change.CHANGED, position);
    }

    @Test
    void aRowUnderTheOpenContentIsOneLower() {
        assertEquals(3, ListToggle.rowPosition(3, -1));
        assertEquals(3, ListToggle.rowPosition(3, 3));
        assertEquals(3, ListToggle.rowPosition(3, 5));
        assertEquals(4, ListToggle.rowPosition(3, 1));
    }

    @Test
    void aTapOpensTheRowOrClosesTheOpenOne() {
        assertEquals(4, ListToggle.openAfter(4, -1));
        assertEquals(4, ListToggle.openAfter(4, 1));
        assertEquals(-1, ListToggle.openAfter(4, 4));
    }

    @Test
    void openingTellsTheRowAndItsNewContent() {
        assertEquals(Arrays.asList(changed(2), inserted(3)), ListToggle.changes(-1, 2));
    }

    @Test
    void closingTellsTheRowAndItsContentGone() {
        assertEquals(Arrays.asList(removed(3), changed(2)), ListToggle.changes(2, -1));
    }

    @Test
    void switchingClosesFirstThenOpensInTheListAsItIsThen() {
        // The open app above the tapped one: its content leaves, then the tapped row (now at its group's place) opens
        assertEquals(Arrays.asList(removed(2), changed(1), changed(5), inserted(6)), ListToggle.changes(1, 5));
        // The open app below it
        assertEquals(Arrays.asList(removed(6), changed(5), changed(1), inserted(2)), ListToggle.changes(5, 1));
    }

    @Test
    void noChangeTellsNothing() {
        assertTrue(ListToggle.changes(-1, -1).isEmpty());
        assertTrue(ListToggle.changes(3, 3).isEmpty());
    }
}

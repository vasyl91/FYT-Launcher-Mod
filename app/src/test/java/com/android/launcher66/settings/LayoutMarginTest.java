package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The number behind "Margins" (LayoutMargin): stored as text, 0 to 25, 5 unless chosen. */
class LayoutMarginTest {

    @Test
    void nothingStoredIsTheDefaultOfEveryReader() {
        assertEquals(5, LayoutMargin.DEFAULT);
        assertEquals(LayoutMargin.DEFAULT, LayoutMargin.value(null));
        assertEquals(LayoutMargin.DEFAULT, LayoutMargin.value(""));
        assertEquals(LayoutMargin.DEFAULT, LayoutMargin.value("wide"));
    }

    @Test
    void whatTheOldFieldStoredIsKept() {
        assertEquals(0, LayoutMargin.value("0"));
        assertEquals(17, LayoutMargin.value("17"));
        assertEquals(25, LayoutMargin.value("25"));
        assertEquals(LayoutMargin.MAX, LayoutMargin.value("40"));
    }

    @Test
    void everyStepIsStoredAsAWholeNumber() {
        for (int margin = LayoutMargin.MIN; margin <= LayoutMargin.MAX; margin++) {
            assertEquals(margin, Integer.parseInt(LayoutMargin.stored(margin)));
            assertEquals(margin, LayoutMargin.value(LayoutMargin.stored(margin)));
        }
    }
}

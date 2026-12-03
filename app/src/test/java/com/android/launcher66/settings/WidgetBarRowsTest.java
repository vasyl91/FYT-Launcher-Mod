package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WidgetBarRowsTest {

    @Test
    void theMusicOptionsOnlyWithTheMusicWidget() {
        assertTrue(WidgetBarRows.musicRow(true));
        assertFalse(WidgetBarRows.musicRow(false));
    }

    @Test
    void buttonsInOneLineOnlyWithTheMusicAndItsButtonsBesideTheTitle() {
        assertTrue(WidgetBarRows.oneLineRow(true, true));
        assertFalse(WidgetBarRows.oneLineRow(true, false));
        assertFalse(WidgetBarRows.oneLineRow(false, true), "the music hidden");
        assertFalse(WidgetBarRows.oneLineRow(false, false));
    }

    @Test
    void fitOnlyWithTheAppsList() {
        assertTrue(WidgetBarRows.fitRow(true));
        assertFalse(WidgetBarRows.fitRow(false));
    }
}

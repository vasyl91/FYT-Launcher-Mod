package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The owner, 2026-12-03, on the 7862: in the drawer's vertical list the icons ran into the names of the row above. A row
 * is never lower than its icon, its name and the drawer's gap; the list scrolls further instead.
 */
class DrawerRowsTest {

    @Test
    void rowsThatFitAreTheSettingsShare() {
        // The A55 in portrait: 1900 px for 6 rows, an icon with its name 200 px, a gap of 23
        assertEquals(316, DrawerRows.height(1900, 6, 200, 23));
        assertFalse(DrawerRows.raised(1900, 6, 200, 23));
    }

    @Test
    void rowsThatDoNotFitAreRaisedToTheIconTheNameAndTheGap() {
        // A car screen: 900 px for 6 rows (150), an icon with its name 160 px, a gap of 15
        assertEquals(175, DrawerRows.height(900, 6, 160, 15));
        assertTrue(DrawerRows.raised(900, 6, 160, 15));
        assertTrue(900f / DrawerRows.height(900, 6, 160, 15) < 6, "fewer rows in view; the list scrolls");
    }

    @Test
    void aRowJustAsHighAsItsContentStillGetsTheGap() {
        assertEquals(165, DrawerRows.height(900, 6, 150, 15));
    }

    @Test
    void unknownSizesFallBack() {
        assertEquals(0, DrawerRows.height(0, 6, 160, 15), "not laid out yet");
        assertEquals(150, DrawerRows.height(900, 6, 0, 15), "not measured yet: the setting's share");
        assertEquals(900, DrawerRows.height(900, 0, 0, 15));
        assertEquals(160, DrawerRows.height(900, 6, 160, -3), "no negative gap");
        assertFalse(DrawerRows.raised(0, 6, 160, 15));
    }
}

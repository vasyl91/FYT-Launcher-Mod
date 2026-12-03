package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HeartTintTest {

    @Test
    void aLikedHeartKeepsItsRedInsideAndItsOutlineTakesTheButtonsColour() {
        assertEquals(ViewTint.NONE, HeartTint.viewTint(true, 0xFF00FF00));
        assertEquals(0xFF00FF00, HeartTint.outlineTint(true, 0xFF00FF00));
        // No colour chosen: the outline's own white
        assertEquals(ViewTint.NONE, HeartTint.viewTint(true, ViewTint.NONE));
        assertEquals(ViewTint.NONE, HeartTint.outlineTint(true, ViewTint.NONE));
    }

    @Test
    void aHeartNotLikedHasTheButtonsColourWhole() {
        assertEquals(0xFF00FF00, HeartTint.viewTint(false, 0xFF00FF00));
        assertEquals(ViewTint.NONE, HeartTint.outlineTint(false, 0xFF00FF00));
        assertEquals(ViewTint.NONE, HeartTint.viewTint(false, ViewTint.NONE));
    }
}

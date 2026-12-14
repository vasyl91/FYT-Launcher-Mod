package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ScreenScaleTest {

    @Test
    void thePhoneTheToggleWasTunedOnKeepsItsSize() {
        // 40 dp at 450 dpi on a 1080 px wide screen.
        assertEquals(113, ScreenScale.referencePx(40f, 1080));
        assertEquals(23, ScreenScale.referencePx(8f, 1080));
    }

    @Test
    void theSameShareOfTheShorterSideOnOtherScreens() {
        assertEquals(125, ScreenScale.referencePx(40f, 1200));
        assertEquals(75, ScreenScale.referencePx(40f, 720));
    }

    @Test
    void theItemMenuAndTheShortcutEditorKeepAFytUnitsOwnDensity() {
        // The 7862: 1200 px at 240 dpi. At the reference phone's proportions it was 3.125, twice its own 1.5
        assertEquals(1.5f, ScreenScale.referenceDensity(true, 1200, 1.5f), 0.0001f);
        assertEquals(3.125f, ScreenScale.referenceDensity(false, 1200, 1.5f), 0.0001f);
    }

    @Test
    void elsewhereADpIsTheReferencePhonesShareOfTheShorterSide() {
        assertEquals(2.8125f, ScreenScale.referenceDensity(false, 1080, 2.625f), 0.0001f);
        assertEquals(3.75f, ScreenScale.referenceDensity(false, 1440, 3.5f), 0.0001f);
        // An unknown size keeps the screen's own
        assertEquals(2.625f, ScreenScale.referenceDensity(false, 0, 2.625f), 0.0001f);
    }
}

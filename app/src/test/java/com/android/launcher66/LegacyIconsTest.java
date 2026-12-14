package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Which icons take the chosen shape: "Reshape legacy icons" (the owner, 2026-12-14). */
class LegacyIconsTest {

    @Test void anAdaptiveIconAlwaysTakesTheShape() {
        assertEquals("Teardrop", LegacyIcons.shape("Teardrop", false, false));
        assertEquals("Teardrop", LegacyIcons.shape("Teardrop", false, true));
    }

    @Test void aLegacyIconTakesItOnlyWithTheSwitch() {
        assertEquals("Teardrop", LegacyIcons.shape("Teardrop", true, true));
        assertEquals(LegacyIcons.NONE, LegacyIcons.shape("Teardrop", true, false));
    }

    @Test void noShapeChosenIsNoShape() {
        assertEquals(LegacyIcons.NONE, LegacyIcons.shape(null, false, true));
        assertEquals(LegacyIcons.NONE, LegacyIcons.shape(LegacyIcons.NONE, true, true));
    }

    @Test void theSwitchIsOnByDefaultSoTheShapeReachesEveryIcon() {
        assertTrue(LegacyIcons.RESHAPE_BY_DEFAULT);
    }

    @Test void aSavedPictureSaysWhetherItWasMadeFromAnAdaptiveIcon() {
        String adaptive = LegacyIcons.savedName("1234", true), legacy = LegacyIcons.savedName("1234", false);
        assertTrue(adaptive.startsWith("icon-") && legacy.startsWith("icon-"), "both are pictures of the editor");
        assertTrue(adaptive.endsWith(".png") && legacy.endsWith(".png"));
        assertFalse(LegacyIcons.savedLegacy(adaptive));
        assertTrue(LegacyIcons.savedLegacy(legacy));
        assertTrue(LegacyIcons.savedLegacy("icon-5d1c0e7e-0000-4000-8000-000000000000.png"), "a picture saved before");
        assertTrue(LegacyIcons.savedLegacy(null));
    }
}

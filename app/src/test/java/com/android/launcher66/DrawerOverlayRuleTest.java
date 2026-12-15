package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The drawer slides over the home screen and the PiP panes in an overlay (the owner, 2026-12-15, D-146). */
class DrawerOverlayRuleTest {

    @Test
    void onlyASwipeOrTheFingerMovesTheDrawerAboveThePanes() {
        assertTrue(DrawerOverlayRule.overlayCarries(true, true, true));
        assertFalse(DrawerOverlayRule.overlayCarries(false, true, true), "the drawer's button, Back, Home: as before");
        assertFalse(DrawerOverlayRule.overlayCarries(true, false, true), "no animation, nothing to carry");
        assertFalse(DrawerOverlayRule.overlayCarries(true, true, false), "no window for it: in its own window");
    }

    @Test
    void theHomeScreenGoesOnlyAtTheEndOfAnOpeningThatEnded() {
        assertTrue(DrawerOverlayRule.homeLeavesAtEnd(true, false, false), "in and settled: it goes now");
        assertFalse(DrawerOverlayRule.homeLeavesAtEnd(true, true, false),
                "taken back by the finger or cut by Back: it stays");
        assertFalse(DrawerOverlayRule.homeLeavesAtEnd(true, false, true), "the overlay failed: it went already");
        assertFalse(DrawerOverlayRule.homeLeavesAtEnd(false, false, false), "the drawer's button: it went at the start");
    }

    @Test
    void thePanesStartOnlyWhereTheyWentForTheDrawer() {
        assertTrue(DrawerOverlayRule.panesStartWhenDrawerGoes(true, true, false));
        assertFalse(DrawerOverlayRule.panesStartWhenDrawerGoes(false, true, false),
                "an opening taken back: the panes ran under the drawer all along");
        assertFalse(DrawerOverlayRule.panesStartWhenDrawerGoes(true, false, false), "to the overview or a drag");
        assertFalse(DrawerOverlayRule.panesStartWhenDrawerGoes(true, true, true), "the home press starts them itself");
    }

    @Test
    void thePanesLieUnderTheDrawerUnlessOneIsPinned() {
        assertTrue(DrawerOverlayRule.panesUnderOverlay(false), "window panes: under the overlay");
        assertFalse(DrawerOverlayRule.panesUnderOverlay(true),
                "FYT's pinned PiP lies above the launcher: gone at the opening's start, back once the drawer is gone");
    }

    @Test
    void theDrawersWayIsTakenFromItsPlace() {
        assertEquals(0f, DrawerOverlayRule.open(1200f, 1200f), 1e-4, "at the bottom, out of sight");
        assertEquals(1f, DrawerOverlayRule.open(0f, 1200f), 1e-4, "wholly in");
        assertEquals(0.75f, DrawerOverlayRule.open(300f, 1200f), 1e-4);
        assertEquals(0f, DrawerOverlayRule.open(2000f, 1200f), 1e-4, "no further than out of sight");
        assertEquals(1f, DrawerOverlayRule.open(-50f, 1200f), 1e-4);
    }

    @Test
    void theHomeScreenUnderTheDrawerDarkensWithItsWay() {
        assertEquals(0f, DrawerOverlayRule.shade(0f, true), 1e-4);
        assertEquals(DrawerOverlayRule.MAX_SHADE / 2, DrawerOverlayRule.shade(0.5f, true), 1e-4);
        assertEquals(DrawerOverlayRule.MAX_SHADE, DrawerOverlayRule.shade(1f, true), 1e-4);
        assertEquals(0f, DrawerOverlayRule.shade(1f, false), 1e-4, "no home screen under it: the wallpaper stays");
        assertTrue(DrawerOverlayRule.MAX_SHADE <= 0.5f, "a light shadow (the owner)");
    }
}

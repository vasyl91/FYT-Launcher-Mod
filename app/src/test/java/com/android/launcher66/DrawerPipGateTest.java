package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The app drawer's gate for the PiP panes (DrawerPipGate, D-134) and the launcher's start rule (PipStartRule). */
class DrawerPipGateTest {

    @BeforeEach
    void noDrawer() {
        DrawerPipGate.reset();
    }

    @Test
    void thePanesWaitWhileAnyOfTheDrawerIsSeen() {
        assertFalse(DrawerPipGate.blocks());
        DrawerPipGate.opening();
        assertTrue(DrawerPipGate.blocks(), "from the first moment of the opening");
        DrawerPipGate.closed();
        assertFalse(DrawerPipGate.blocks(), "once the drawer is wholly gone");
    }

    @Test
    void aStartBegunBeforeAnOpeningDoesNotMarkThePanesAsUp() {
        int started = DrawerPipGate.generation();
        assertTrue(DrawerPipGate.stillWanted(started));
        DrawerPipGate.opening();
        assertFalse(DrawerPipGate.stillWanted(started), "the drawer is open");
        DrawerPipGate.closed();
        assertFalse(DrawerPipGate.stillWanted(started), "it opened since the start began");
        assertTrue(DrawerPipGate.stillWanted(DrawerPipGate.generation()), "a start begun after the close");
    }

    @Test
    void theDrawerStopsEvenAForcedStart() {
        assertFalse(PipStartRule.shouldStart(true, false, false, true));
        assertFalse(PipStartRule.shouldStart(false, true, false, true), "the list of apps open");
        assertFalse(PipStartRule.shouldStart(false, false, true, true), "the watchdog");
    }

    @Test
    void withoutTheDrawerTheStartIsAsBefore() {
        assertTrue(PipStartRule.shouldStart(true, false, false, false));
        assertTrue(PipStartRule.shouldStart(false, true, false, false));
        assertTrue(PipStartRule.shouldStart(false, false, true, false));
        assertFalse(PipStartRule.shouldStart(false, false, false, false));
    }
}

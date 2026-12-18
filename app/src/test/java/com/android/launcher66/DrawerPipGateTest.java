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
        assertTrue(DrawerPipGate.closedSince(DrawerPipGate.generation()));
        assertFalse(DrawerPipGate.blocks(), "once the drawer is wholly gone");
    }

    @Test
    void aStartBegunBeforeAnOpeningDoesNotMarkThePanesAsUp() {
        int started = DrawerPipGate.generation();
        assertTrue(DrawerPipGate.stillWanted(started));
        DrawerPipGate.opening();
        assertFalse(DrawerPipGate.stillWanted(started), "the drawer is open");
        assertTrue(DrawerPipGate.closedSince(DrawerPipGate.generation()));
        assertFalse(DrawerPipGate.stillWanted(started), "it opened since the start began");
        assertTrue(DrawerPipGate.stillWanted(DrawerPipGate.generation()), "a start begun after the close");
    }

    @Test
    void switchingTasksAndBackInvalidatesBothDelayedStarts() {
        int first = DrawerPipGate.generation();
        DrawerPipGate.launcherChanged();
        int second = DrawerPipGate.generation();
        DrawerPipGate.launcherChanged();
        assertFalse(DrawerPipGate.stillWanted(first));
        assertFalse(DrawerPipGate.markIfStillWanted(second, () -> { throw new AssertionError(); }));
        assertTrue(DrawerPipGate.stillWanted(DrawerPipGate.generation()));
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

    @Test
    void theMarkIsMadeOnlyForAStartStillWanted() {
        boolean[] marked = {false};
        int started = DrawerPipGate.generation();
        DrawerPipGate.opening();
        assertFalse(DrawerPipGate.markIfStillWanted(started, () -> marked[0] = true));
        assertFalse(marked[0], "the drawer opened since the start began");
        assertTrue(DrawerPipGate.closedSince(DrawerPipGate.generation()));
        assertTrue(DrawerPipGate.markIfStillWanted(DrawerPipGate.generation(), () -> marked[0] = true));
        assertTrue(marked[0], "a start begun after the close");
    }

    @Test
    void theHomeScreenWithoutTheDrawerOpensAGateLeftShut() {
        assertFalse(DrawerPipGate.settle(false), "nothing to open");
        DrawerPipGate.opening();
        assertFalse(DrawerPipGate.settle(true), "the drawer is seen");
        assertTrue(DrawerPipGate.blocks());
        assertTrue(DrawerPipGate.settle(false), "left shut");
        assertFalse(DrawerPipGate.blocks());
    }

    @Test
    void onlyACloseToTheHomeScreenStartsThePanes() {
        assertTrue(PipStartRule.startsAfterDrawer(true, false));
        assertFalse(PipStartRule.startsAfterDrawer(false, false), "to the overview");
        assertFalse(PipStartRule.startsAfterDrawer(true, true), "a home press starts them later");
    }

    @Test
    void aCloseCutByAnOpeningKeepsTheGateShut() {
        DrawerPipGate.opening();
        int closing = DrawerPipGate.generation();
        DrawerPipGate.opening();
        assertFalse(DrawerPipGate.closedSince(closing), "the opening cancelled the close");
        assertTrue(DrawerPipGate.blocks(), "the drawer is opening");
        assertTrue(DrawerPipGate.closedSince(DrawerPipGate.generation()), "the next close, not cut");
        assertFalse(DrawerPipGate.blocks());
    }

    @Test
    void aCloseWithoutAnOpeningOpensTheGate() {
        DrawerPipGate.opening();
        int closing = DrawerPipGate.generation();
        assertTrue(DrawerPipGate.closedSince(closing));
        assertFalse(DrawerPipGate.blocks());
        assertTrue(DrawerPipGate.closedSince(closing), "a second end of the same close changes nothing");
        assertFalse(DrawerPipGate.blocks());
    }
}

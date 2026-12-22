package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.StartNoticePlan.Step;

import org.junit.jupiter.api.Test;

class StartNoticePlanTest {

    private static final class Memory implements StartNoticePlan.Store {
        int cycles, openings;
        boolean updates = true, home = true;

        @Override public int cycles() { return cycles; }
        @Override public void cycles(int count) { cycles = count; }
        @Override public int openings() { return openings; }
        @Override public void openings(int count) { openings = count; }
        @Override public boolean updatesOn() { return updates; }
        @Override public boolean homeOn() { return home; }
    }

    private final Memory store = new Memory();
    private StartNoticePlan plan = new StartNoticePlan(store);

    private void cycles(int count) {
        for (int i = 0; i < count; i++) plan.cycle();
    }

    private void openings(int count) {
        for (int i = 0; i < count; i++) plan.opened();
    }

    @Test
    void everyFifthCycleLooksForAnUpdateOnceItsDelayIsOver() {
        cycles(4);
        assertEquals(Step.NOTHING, plan.next(false, true));
        plan = new StartNoticePlan(store); // the device was restarted: the count goes on
        plan.cycle();
        assertEquals(Step.NOTHING, plan.next(true, false));
        assertEquals(Step.LOOK_FOR_UPDATE, plan.next(false, true));
        plan.updateDone();
        assertEquals(Step.NOTHING, plan.next(true, true));
        cycles(4);
        assertFalse(plan.updateDue());
        plan.cycle();
        assertTrue(plan.updateDue());
    }

    @Test
    void withoutTheNetworkTheNextCycleTriesAgain() {
        cycles(5);
        plan.updateUnknown();
        assertEquals(Step.NOTHING, plan.next(false, true));
        plan.cycle();
        assertEquals(Step.LOOK_FOR_UPDATE, plan.next(false, true));
    }

    @Test
    void everyTenthOpeningAsksForTheHomeApp() {
        openings(9);
        assertEquals(Step.NOTHING, plan.next(true, true));
        plan.opened();
        assertEquals(Step.NOTHING, plan.next(false, true), "only as the home screen opens");
        assertEquals(Step.ASK_FOR_HOME, plan.next(true, true));
        plan.homeDone();
        assertEquals(Step.NOTHING, plan.next(true, true));
        openings(10);
        assertEquals(Step.ASK_FOR_HOME, plan.next(true, true));
    }

    @Test
    void theTwoNeverComeTogether() {
        cycles(5);
        openings(10);
        assertEquals(Step.NOTHING, plan.next(true, false), "the update's delay is not over");
        assertEquals(Step.LOOK_FOR_UPDATE, plan.next(true, true));
        plan.updateDone();
        openings(1);
        assertEquals(Step.ASK_FOR_HOME, plan.next(true, true), "at a later opening");
    }

    @Test
    void switchedOffNothingIsCountedOrShown() {
        cycles(5);
        openings(10);
        store.updates = store.home = false;
        assertEquals(Step.NOTHING, plan.next(true, true));
        plan.cycle();
        plan.opened();
        store.updates = store.home = true;
        assertEquals(Step.NOTHING, plan.next(true, true));
        cycles(4);
        assertEquals(Step.NOTHING, plan.next(false, true));
        plan.cycle();
        assertEquals(Step.LOOK_FOR_UPDATE, plan.next(false, true));
    }
}

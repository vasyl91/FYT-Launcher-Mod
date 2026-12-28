package com.android.launcher66;

import static org.junit.Assert.*;

import org.junit.Test;

public class PipStartupCoordinatorTest {
    private final PipStartupCoordinator.Gate gate = new PipStartupCoordinator.Gate();

    @Test public void earlyAttachAndWatchdogNeverOvertakeThePostWidgetFrame() {
        gate.request(0, false);
        assertFalse(gate.take(0, true, true));
        gate.request(0, true);
        gate.request(0, false);
        assertFalse(gate.take(0, true, true));
        gate.bound = true;
        assertTrue(gate.take(0, true, true));
        assertTrue(gate.force);
        assertFalse(gate.take(0, true, true));
    }

    @Test public void permissionAloneDoesNotCountAsAnAttachedHost() {
        gate.bound = true;
        gate.request(0, false);
        assertFalse(gate.take(0, false, true));
        assertFalse(gate.take(0, false, true));
        assertTrue(gate.take(0, true, true));
        gate.request(0, false);
        assertFalse(gate.take(0, true, true));
    }

    @Test public void drawerOpeningDiscardsTheOldForcedStart() {
        gate.bound = true;
        gate.request(17, true);
        assertFalse(gate.take(18, true, true));
        assertFalse(gate.pending);
        gate.request(18, false);
        assertTrue(gate.take(18, true, true));
        assertFalse(gate.force);
    }

    @Test public void reloadSleepAndDragDoNotLoseOrResurrectARequest() {
        gate.bound = true;
        gate.request(5, false);
        assertFalse(gate.take(5, true, false));
        gate.bound = false;
        assertFalse(gate.take(5, true, true));
        gate.bound = true;
        assertTrue(gate.take(5, true, true));
        gate.cancel();
        assertFalse(gate.take(5, true, true));
        gate.request(5, false);
        assertTrue(gate.take(5, true, true));
    }
}

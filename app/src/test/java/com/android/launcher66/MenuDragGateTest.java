package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MenuDragGateTest {

    private final Object icon = new Object();

    @Test
    void liftingWithinTheSlopKeepsTheMenu() {
        MenuDragGate gate = new MenuDragGate();
        gate.arm(icon, 100, 100, 20);
        assertEquals(MenuDragGate.Step.NONE, gate.move(110, 110));
        assertEquals(MenuDragGate.Step.NONE, gate.move(100, 120));
        assertEquals(MenuDragGate.Step.KEEP, gate.up());
        assertFalse(gate.armed());
        assertEquals(MenuDragGate.Step.NONE, gate.up());
    }

    @Test
    void aMovePastTheSlopDragsOnce() {
        MenuDragGate gate = new MenuDragGate();
        gate.arm(icon, 100, 100, 20);
        assertEquals(MenuDragGate.Step.DRAG, gate.move(115, 115));
        assertFalse(gate.armed());
        assertEquals(MenuDragGate.Step.NONE, gate.move(300, 300));
        assertEquals(MenuDragGate.Step.NONE, gate.up());
    }

    @Test
    void aCancelledGestureClosesTheMenu() {
        MenuDragGate gate = new MenuDragGate();
        gate.arm(icon, 0, 0, 20);
        assertEquals(MenuDragGate.Step.CANCEL, gate.cancel());
        assertEquals(MenuDragGate.Step.NONE, gate.cancel());
    }

    @Test
    void theSecondLongPressOfTheSameGestureIsKnown() {
        MenuDragGate gate = new MenuDragGate();
        assertFalse(gate.armedFor(icon));
        gate.arm(icon, 0, 0, 20);
        assertTrue(gate.armedFor(icon));
        assertFalse(gate.armedFor(new Object()));
        assertFalse(gate.armedFor(null));
        gate.disarm();
        assertFalse(gate.armedFor(icon));
        assertEquals(MenuDragGate.Step.NONE, gate.move(500, 500));
    }
}

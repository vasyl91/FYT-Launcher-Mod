package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class DrawerPanesTest {
    @Test void cancellingAnOpeningDoesNotRestartRunningPanes() {
        DrawerPanes panes = new DrawerPanes();
        assertFalse(panes.takeRestart());
    }

    @Test void pinnedStartAndEndDismissOnceAndAReversalBeginsANewCycle() {
        DrawerPanes panes = new DrawerPanes();
        int[] stops = {0};
        Runnable dismiss = () -> stops[0]++;
        panes.remove(dismiss);
        panes.remove(dismiss);
        assertEquals(1, stops[0]);
        assertTrue(panes.takeRestart());
        assertFalse(panes.takeRestart());
        panes.remove(dismiss);
        assertEquals(2, stops[0]);
        assertTrue(panes.takeRestart());
    }
}

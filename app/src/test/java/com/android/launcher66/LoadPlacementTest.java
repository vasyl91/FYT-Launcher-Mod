package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LoadPlacementTest {

    @Test
    void withOverlapAWidgetHoldsNoCells() {
        assertFalse(LoadPlacement.takesCells(true, true));
    }

    @Test
    void iconsAndWidgetsWithoutOverlapHoldTheirCells() {
        assertTrue(LoadPlacement.takesCells(false, true));
        assertTrue(LoadPlacement.takesCells(true, false));
        assertTrue(LoadPlacement.takesCells(false, false));
    }
}

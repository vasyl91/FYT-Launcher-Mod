package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ScreenOffPlanTest {

    @Test
    void anFytUnitWithItsMainModuleUsesTheStockCommand() {
        assertEquals(ScreenOffPlan.Route.SYSTEM_COMMAND, ScreenOffPlan.route(true, true, true));
        // the permission to draw over other apps is not needed for the command
        assertEquals(ScreenOffPlan.Route.SYSTEM_COMMAND, ScreenOffPlan.route(true, true, false));
    }

    @Test
    void anFytUnitWithoutItsMainModuleAndOtherDevicesUseTheBlackWindow() {
        assertEquals(ScreenOffPlan.Route.OVERLAY, ScreenOffPlan.route(true, false, true));
        assertEquals(ScreenOffPlan.Route.OVERLAY, ScreenOffPlan.route(false, false, true));
        // a main module that is not an FYT unit's is not used
        assertEquals(ScreenOffPlan.Route.OVERLAY, ScreenOffPlan.route(false, true, true));
    }

    @Test
    void withoutThePermissionToDrawOverOtherAppsNothingIsDoneAndItIsAsked() {
        assertEquals(ScreenOffPlan.Route.NEEDS_OVERLAY_PERMISSION, ScreenOffPlan.route(false, false, false));
        assertEquals(ScreenOffPlan.Route.NEEDS_OVERLAY_PERMISSION, ScreenOffPlan.route(true, false, false));
    }

    @Test
    void aTouchIsPromisedOnlyWhereItIsKnownToTurnTheScreenOn() {
        assertTrue(ScreenOffPlan.endsWithATouch(true, true));
        // the black window of the launcher, which a double tap closes
        assertFalse(ScreenOffPlan.endsWithATouch(true, false));
        assertFalse(ScreenOffPlan.endsWithATouch(false, true));
    }
}

package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LeakCanaryPlanTest {

    @Test
    void anOrdinaryStartInstallsSoonAfterTheFullStart() {
        assertEquals(LeakCanaryPlan.AFTER_START_MS, LeakCanaryPlan.installDelayMs(false));
    }

    @Test
    void aDeviceRestartWaitsUntilSystemServerIsLessBusy() {
        assertEquals(LeakCanaryPlan.AFTER_BOOT_MS, LeakCanaryPlan.installDelayMs(true));
        assertTrue(LeakCanaryPlan.AFTER_BOOT_MS > LeakCanaryPlan.AFTER_START_MS);
        assertTrue(LeakCanaryPlan.installDelayMs(true) > WidgetBootRefresh.DELAY_MS);
    }

    @Test
    void neitherDelayIsZero() {
        // Zero would put the install back on the way to the home screen's first frame.
        assertTrue(LeakCanaryPlan.installDelayMs(false) > 0);
        assertTrue(LeakCanaryPlan.installDelayMs(true) > 0);
    }
}

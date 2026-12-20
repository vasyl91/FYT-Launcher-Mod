package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FirstUseTest {
    @Test
    void theActivityDoesNotBlockAndSeesTheWorkersResult() {
        FirstUse use = new FirstUse();
        var activity = use.forActivity();
        assertTrue(activity.getAsBoolean());
        use.loaded(false);
        assertFalse(activity.getAsBoolean());
        assertFalse(use.onConfigurationChange());
    }

    @Test
    void aLateReadCannotRestoreTheGracePeriodAfterAConfigurationChange() {
        FirstUse use = new FirstUse();
        var original = use.forActivity();
        assertTrue(use.onConfigurationChange());
        var next = use.forActivity();
        use.loaded(true);
        assertTrue(original.getAsBoolean());
        assertFalse(next.getAsBoolean());
        assertFalse(use.onConfigurationChange());
    }
}

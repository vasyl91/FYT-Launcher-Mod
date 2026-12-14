package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class DoubleTapChoicesTest {

    @Test
    void lockingIsOfferedOnlyOnceAllowedAndPossible() {
        assertEquals(Arrays.asList("none", "screen_off"), DoubleTapChoices.values(false, true, true));
        assertEquals(Arrays.asList("none", "lock", "screen_off"), DoubleTapChoices.values(true, true, false));
        assertEquals(Arrays.asList("none", "lock", "screen_off"), DoubleTapChoices.values(true, false, true));
        // Allowed, but Android has no way to lock
        assertEquals(Arrays.asList("none", "screen_off"), DoubleTapChoices.values(true, false, false));
    }

    @Test
    void theSwitchIsOffByDefaultUnlessTheDoubleTapAlreadyLocks() {
        assertFalse(DoubleTapChoices.lockAllowed(null, "none"));
        assertFalse(DoubleTapChoices.lockAllowed(null, "screen_off"));
        assertTrue(DoubleTapChoices.lockAllowed(null, "lock"));
        // Once set, the switch is what counts
        assertFalse(DoubleTapChoices.lockAllowed(false, "lock"));
        assertTrue(DoubleTapChoices.lockAllowed(true, "none"));
    }

    @Test
    void turningTheSwitchOffMakesLockingNone() {
        assertEquals("none", DoubleTapChoices.afterLockDisallowed("lock"));
        assertEquals("screen_off", DoubleTapChoices.afterLockDisallowed("screen_off"));
        assertEquals("none", DoubleTapChoices.afterLockDisallowed("none"));
    }
}

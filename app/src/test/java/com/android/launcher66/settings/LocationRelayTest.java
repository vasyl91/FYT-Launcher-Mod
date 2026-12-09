package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The listener the system holds reaches the receiver only until the request ends (LocationRelay): the 7862's
 * LeakCanary showed CanbusService kept by the platform's listener after its onDestroy.
 */
class LocationRelayTest {

    private int delivered;

    @Test
    void aFixReachesTheReceiverWhileTheRequestRuns() {
        LocationRelay relay = new LocationRelay(location -> delivered++);
        relay.onLocation(null);
        relay.onLocation(null);
        assertEquals(2, delivered);
        assertTrue(relay.attached());
    }

    @Test
    void afterTheEndNothingReachesTheReceiverAndNothingOfItIsHeld() {
        LocationRelay relay = new LocationRelay(location -> delivered++);
        relay.detach();
        // A fix still queued on the looper when the request ended
        relay.onLocation(null);
        assertEquals(0, delivered);
        assertFalse(relay.attached());
    }
}

package com.fyt.car;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class RdsPtyTest {

    @Test
    void theNamesAreThoseOfTheUnitsRadioApp() {
        assertEquals("News", RdsPty.name(1));
        assertEquals("Rock M", RdsPty.name(11));
        assertEquals("Jazz", RdsPty.name(24));
        assertEquals("Alarm", RdsPty.name(31));
    }

    @Test
    void noTypeAndTheAppsOwnStatesAreNone() {
        assertNull(RdsPty.name(0));
        assertNull(RdsPty.name(32), "PTY Seek, a state of the app");
        assertNull(RdsPty.name(-1));
    }
}

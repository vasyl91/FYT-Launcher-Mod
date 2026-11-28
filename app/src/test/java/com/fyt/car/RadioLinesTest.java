package com.fyt.car;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RadioLinesTest {

    private static final int FM = 10150;   // FM 101.50

    @Test
    void theFirstLineIsThePsElseTheKeptNameElseTheFrequency() {
        assertEquals("RMF FM", RadioLines.first(FM, " RMF FM ", "Kept", "Radio"));
        assertEquals("Kept", RadioLines.first(FM, "", "Kept", "Radio"));
        assertEquals("FM 101.50", RadioLines.first(FM, null, null, "Radio"));
        assertEquals("Radio", RadioLines.first(0, "RMF FM", "Kept", "Radio"), "no frequency yet");
    }

    @Test
    void theSecondLineIsTheRdsTextWheneverThereIsOne() {
        assertEquals("Artist - Song", RadioLines.second(FM, true, " Artist - Song "), "also under a named station");
        assertEquals("Artist - Song", RadioLines.second(FM, false, "Artist - Song"));
    }

    @Test
    void withoutTextANamedStationShowsItsFrequencyAndAnUnnamedOneItsBand() {
        assertEquals("FM 101.50 MHz", RadioLines.second(FM, true, ""));
        assertEquals("FM", RadioLines.second(FM, false, null));
        assertEquals("", RadioLines.second(0, false, ""));
    }

    @Test
    void aStationIsNamedByItsPsOrAKeptName() {
        assertTrue(RadioLines.named(FM, "RMF", null));
        assertTrue(RadioLines.named(FM, " ", "Kept"));
        assertFalse(RadioLines.named(FM, "", null));
        assertFalse(RadioLines.named(0, "RMF", "Kept"));
    }

    @Test
    void theProgrammeTypeComesFirstOnTheSecondLineWhenShown() {
        assertEquals("Rock M · Artist - Song", RadioLines.second(FM, true, "Artist - Song", "Rock M"));
        assertEquals("News · FM 101.50 MHz", RadioLines.second(FM, true, "", "News"));
        assertEquals("News", RadioLines.second(0, false, "", "News"), "the type alone where the line is empty");
        assertEquals("Artist - Song", RadioLines.second(FM, true, "Artist - Song", null), "not shown, or none sent");
    }
}

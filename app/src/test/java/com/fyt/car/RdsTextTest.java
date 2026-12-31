package com.fyt.car;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RdsTextTest {

    @Test
    void theMarkOfTheTunersNameIsTakenOff() {
        assertEquals("RMF FM", RdsText.name("PS:RMF FM  "));
        assertEquals("RMF FM", RdsText.name(" RMF FM "));
        assertEquals("", RdsText.name("PS:"));
        assertEquals("PSR", RdsText.name("PSR"), "a name of its own");
    }

    @Test
    void theTextEndsAtTheFirstZero() {
        assertEquals("Artist - Song", RdsText.text("Artist - Song\0old text"));
        assertEquals("RMF", RdsText.name("RMF\0\0\0\0\0"));
    }

    @Test
    void dashesAndNothingAreNoText() {
        assertEquals("", RdsText.text("----"));
        assertEquals("", RdsText.name("--------"));
        assertEquals("", RdsText.text(null));
        assertEquals("", RdsText.name("  "));
        assertEquals("- 1 -", RdsText.text("- 1 -"));
    }

    @Test
    void aProgrammeTypeAloneIsNoTextOfTheStation() {
        assertEquals("", RdsText.text("Rock M"));
        assertEquals("", RdsText.text(" NEWS "));
        assertEquals("", RdsText.text("TA ON"));
        assertEquals("News at ten", RdsText.text("News at ten"));
        assertEquals("News", RdsText.name("News"), "a station may be called that");
    }
}

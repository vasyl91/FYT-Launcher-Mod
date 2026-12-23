package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ButtonTextFitTest {

    /** Roboto: about 1.17 px of line per px of text. */
    private static final float ROBOTO = 1.17f;

    @Test
    void theSizeTheRowAsksForIsKeptWhenItsLineFits() {
        // a button of 60 px with a text of 30 px: the line is 35 px
        assertEquals(30f, ButtonTextFit.textPx(30f, 60, ROBOTO), 0.001f);
    }

    @Test
    void aTextWhoseLineIsHigherThanTheButtonIsMadeSmaller() {
        float px = ButtonTextFit.textPx(40f, 40, ROBOTO);
        assertTrue(px < 40f);
        assertTrue(px * ROBOTO <= 40f * ButtonTextFit.LINE_SHARE + 0.001f);
    }

    @Test
    void aFontWithAHighLineGetsLessText() {
        assertTrue(ButtonTextFit.textPx(30f, 40, 1.6f) < ButtonTextFit.textPx(30f, 40, ROBOTO));
    }

    @Test
    void withoutAHeightOrAFontTheWantedSizeStays() {
        assertEquals(30f, ButtonTextFit.textPx(30f, 0, ROBOTO), 0.001f);
        assertEquals(30f, ButtonTextFit.textPx(30f, 40, 0f), 0.001f);
    }

    @Test
    void theSizeIsNeverBelowOnePixel() {
        assertEquals(1f, ButtonTextFit.textPx(0f, 40, ROBOTO), 0.001f);
    }

    @Test
    void aLabelTooLongForItsButtonIsMadeSmallerNotBroken() {
        // "Paleisti iš naujo 1": about 8.6 px of width per px of text; a button with 120 px for its text
        float px = ButtonTextFit.textPx(30f, 60, ROBOTO, 120, 8.6f);
        assertTrue(px < 30f);
        assertTrue(px * 8.6f <= 120f + 0.001f, "the whole label lies in the button's width");
    }

    @Test
    void aShortLabelKeepsItsSizeInAWideButton() {
        // "Restart 1": about 4.4 px per px; 30 px of text need 132 px
        assertEquals(30f, ButtonTextFit.textPx(30f, 60, ROBOTO, 140, 4.4f), 0.001f);
    }

    @Test
    void theSmallerOfTheTwoLimitsHolds() {
        // The height allows 29.4, the width 20
        assertEquals(20f, ButtonTextFit.textPx(40f, 40, ROBOTO, 100, 5f), 0.001f);
        // The width allows 50, the height 29.4
        assertEquals(40f * ButtonTextFit.LINE_SHARE / ROBOTO, ButtonTextFit.textPx(40f, 40, ROBOTO, 250, 5f), 0.001f);
    }

    @Test
    void aButtonAsWideAsItsTextHasNoWidthLimit() {
        assertEquals(30f, ButtonTextFit.textPx(30f, 60, ROBOTO, 0, 99f), 0.001f);
    }

    /** "INDICATOR COLOR": about 5.4 and 3.8 px of width per px of text. */
    private static final float[] TWO_WORDS = {5.4f, 3.8f};

    @Test
    void aLineBreaksBetweenWordsOnly() {
        // The room takes "INDICATOR" at 25 px and no more: at 26 its last letter would go to the next line
        assertEquals(25f, ButtonTextFit.wordsPx(52f, 200, ROBOTO, 137, TWO_WORDS, 0.25f, 2), 0f);
    }

    @Test
    void theHeightOfAllTheLinesCounts() {
        float px = ButtonTextFit.wordsPx(52f, 40, ROBOTO, 137, TWO_WORDS, 0.25f, 2);
        // Two lines would be 17 px of text; one line has 14
        assertEquals(17f, px, 0f);
        assertEquals(14f, ButtonTextFit.wordsPx(52f, 40, ROBOTO, 137, TWO_WORDS, 0.25f, 1), 0f);
    }

    @Test
    void aTextWithRoomKeepsTheSizeOfTheLayout() {
        assertEquals(52f, ButtonTextFit.wordsPx(52f, 400, ROBOTO, 900, TWO_WORDS, 0.25f, 2), 0f);
        assertEquals(1f, ButtonTextFit.wordsPx(52f, 1, ROBOTO, 1, TWO_WORDS, 0.25f, 2), 0f);
    }
}

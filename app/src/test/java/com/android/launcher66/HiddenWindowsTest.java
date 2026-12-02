package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** A bar's window that shows nothing is not counted over the keyboard from Android 12 on (round 32). */
class HiddenWindowsTest {

    @Test
    void theConstantsAreTheFrameworks() {
        assertEquals(android.view.View.VISIBLE, HiddenWindows.VISIBLE);
        assertEquals(android.view.View.INVISIBLE, HiddenWindows.INVISIBLE);
    }

    @Test
    void withTheKeyboardAWindowThatShowsNothingIsInvisibleFromAndroid12() {
        assertEquals(HiddenWindows.INVISIBLE, HiddenWindows.rootVisibility(false, true, 31));
        assertEquals(HiddenWindows.INVISIBLE, HiddenWindows.rootVisibility(false, true, 37));
    }

    @Test
    void aWindowThatShowsSomethingOrNoKeyboardOrAnOlderAndroidChangesNothing() {
        assertEquals(HiddenWindows.VISIBLE, HiddenWindows.rootVisibility(true, true, 37));
        assertEquals(HiddenWindows.VISIBLE, HiddenWindows.rootVisibility(false, false, 37), "no keyboard");
        assertEquals(HiddenWindows.VISIBLE, HiddenWindows.rootVisibility(false, true, 29), "the 7862");
    }
}

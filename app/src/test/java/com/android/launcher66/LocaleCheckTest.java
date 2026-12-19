package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Only another language throws the icons away, not the SIM card's network (LocaleCheck). */
class LocaleCheckTest {

    @Test
    void anotherLanguageFlushes() {
        assertTrue(LocaleCheck.flushesIcons("pl_PL", "en_US"));
    }

    @Test
    void theSameLanguageOrNoneSavedDoesNot() {
        assertFalse(LocaleCheck.flushesIcons("pl_PL", "pl_PL"));
        assertFalse(LocaleCheck.flushesIcons(null, "pl_PL"));
    }

    @Test
    void theLogSaysWhatChanged() {
        assertEquals("network 260/3 -> 0/0", LocaleCheck.describe("pl_PL", "pl_PL", 260, 0, 3, 0));
        assertEquals("language pl_PL -> en_US, network 0/0 -> 260/3",
                LocaleCheck.describe("pl_PL", "en_US", 0, 260, 0, 3));
        assertEquals("", LocaleCheck.describe("pl_PL", "pl_PL", 260, 260, 3, 3));
    }
}

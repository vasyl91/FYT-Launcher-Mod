package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The keyboard of a folder's name stays while one of its icons is moved (DragKeyboard, the owner, 2026-12-09). */
class DragKeyboardTest {

    @Test
    void aDragInAFolderWhoseNameIsEditedKeepsTheKeyboard() {
        assertFalse(DragKeyboard.hidesOnDragStart(true, true));
    }

    @Test
    void everyOtherDragPutsTheKeyboardAway() {
        assertTrue(DragKeyboard.hidesOnDragStart(true, false));
        assertTrue(DragKeyboard.hidesOnDragStart(false, false));
        assertTrue(DragKeyboard.hidesOnDragStart(false, true));
    }
}

package com.android.launcher66;

/**
 * Whether the start of a drag puts the keyboard away. The rule: it does, unless the drag starts in an open folder
 * whose name is being edited; there the keyboard stays the whole time an icon is moved in the folder, not even for a
 * frame does it go (the owner, 2026-12-09). Taking the icon out of the folder closes the folder, and the keyboard goes
 * with it (Folder.animateClosed ends the editing).
 *
 * <p>DragController hid the keyboard at every drag's start, synchronously in Folder.beginDragOf, and a guard in the
 * folder brought it back 150 to 500 ms later: it blinked, and on Android 11 and later the folder was fitted to no
 * keyboard in the middle of the drag.
 */
final class DragKeyboard {

    private DragKeyboard() {
    }

    /**
     * @param sourceIsFolder the drag starts in an open folder
     * @param editingName that folder's name is being edited (its keyboard is up)
     */
    static boolean hidesOnDragStart(boolean sourceIsFolder, boolean editingName) {
        return !(sourceIsFolder && editingName);
    }
}

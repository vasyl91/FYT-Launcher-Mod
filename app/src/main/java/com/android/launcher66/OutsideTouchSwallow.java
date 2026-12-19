package com.android.launcher66;

/**
 * A touch outside the item menu on a window the DragLayer does not see (the bars' own windows and the edge handle): the
 * touch that closes the menu does nothing else, from its first finger down to its last finger up or its cancel, as on
 * the home screen (DragLayer.handleTouchDown) and in a folder's window (FolderOverlayWindow). The finger down decides;
 * the rest of its gesture follows it. Before, a tap beside a bar's menu closed the menu and also tapped the icon under
 * the finger (the owner, 2026-12-19).
 *
 * <p>Whether the touch closed the menu is the launcher's answer ({@link Launcher#touchDownOutsideHome}): the menu's own
 * window and the bar's window get the same touch in either order, and the menu remembers a touch outside it
 * ({@link ItemMenu#closedByTouch}).
 *
 * <p>Plain Java, for one window; main thread only, as its touches are.
 */
final class OutsideTouchSwallow {

    /** Closes the menu for a touch that went down at this time; true when the touch closed it. */
    interface Closer {
        boolean closeFor(long downTime);
    }

    private boolean swallowing;

    /**
     * Whether this event of a gesture is swallowed.
     *
     * @param down whether it is the gesture's first finger down: only then is the closer asked
     * @param end  whether it ends the gesture (its last finger up, or a cancel)
     */
    boolean swallows(boolean down, boolean end, long downTime, Closer closer) {
        if (down) {
            swallowing = closer.closeFor(downTime);
        }
        boolean swallowed = swallowing;
        if (end) {
            swallowing = false;
        }
        return swallowed;
    }

    /** The window went away in the middle of a gesture: the next one starts afresh. */
    void reset() {
        swallowing = false;
    }
}

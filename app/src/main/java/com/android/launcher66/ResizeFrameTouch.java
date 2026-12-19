package com.android.launcher66;

/**
 * Where a finger that goes down while a widget's resize frame (AppWidgetResizeFrame) is shown leaves the frame.
 *
 * <p>The rules (the owner, 2026-12-19):
 * <ul>
 *   <li>A finger down inside a frame's area (its handles and the widget within them) keeps the frame: a handle resizes
 *       the widget, the widget itself takes the touch as always (a tap, a long press that picks it up). Before, every
 *       finger down on the home screen but a handle put the frame away, and so did every touch on a bar, even where a
 *       frame's handle lay under the bar's window: the widget could not be resized there.</li>
 *   <li>A finger down outside every frame puts the frames away, and the touch goes on at once as if no frame had been
 *       there: a swipe moves the pages, a swipe up opens the drawer, a tap on a bar's button acts. Only an open item menu
 *       takes such a touch (a touch outside the menu closes it and does nothing else, DragLayer.handleTouchDown and
 *       OutsideTouchSwallow).</li>
 *   <li>A bar's window that gets a finger down inside a frame's area hands the gesture to the launcher's window, where
 *       the frame is (VerticalBarWindow, BarSwipeFrame).</li>
 *   <li>Nothing else puts a frame away because of where the user is: not the drawer, not a page that moves, not a
 *       pause. A frame also goes when an item is picked up (its widget moves) and when another frame comes.</li>
 * </ul>
 * The areas are in screen coordinates, {@code {left, top, right, bottom}}, right and bottom exclusive. Plain Java, so
 * that it has a test.
 */
final class ResizeFrameTouch {

    private ResizeFrameTouch() {
    }

    /** Whether the point lies in one of the frames' areas. */
    static boolean onAnyFrame(int[][] areas, float x, float y) {
        if (areas == null) {
            return false;
        }
        for (int[] area : areas) {
            if (area != null && area.length == 4 && x >= area[0] && x < area[2] && y >= area[1] && y < area[3]) {
                return true;
            }
        }
        return false;
    }
}

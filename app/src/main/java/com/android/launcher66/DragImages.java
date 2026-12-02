package com.android.launcher66;

/**
 * Which picture of a dragged item is drawn: the in-layer {@link DragView} in the drag layer, the window above the
 * other windows that follows it ({@link DragController}'s overlay), or both.
 *
 * <p>The rule (the owner, 2026-12-02: a widget dragged fast showed two pictures): one picture at a time. The overlay
 * follows the in-layer view through the window manager, a frame or two behind it, so while both were drawn a fast move
 * pulled them apart. Once the overlay has been placed on the in-layer view, the in-layer view draws nothing (it still
 * moves, scales and is measured: the overlay copies it). Without the overlay (a drag from the widget drawer, or no
 * permission for it), and from the end of the drag on (the drop's animation is the in-layer view's, the overlay is
 * gone), the in-layer view draws itself. Pure Java, so that it has a test.
 */
final class DragImages {

    private DragImages() {
    }

    /**
     * Whether the in-layer drag view draws its picture.
     *
     * @param overlayPlaced the overlay window exists and has been placed on the in-layer view at least once
     * @param dragging      the drag goes on (false from its end: the drop's animation)
     */
    static boolean inLayerDrawn(boolean overlayPlaced, boolean dragging) {
        return !overlayPlaced || !dragging;
    }
}

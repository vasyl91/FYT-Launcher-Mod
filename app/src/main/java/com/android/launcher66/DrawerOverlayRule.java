package com.android.launcher66;

/**
 * The rules of the app drawer that slides over the home screen and the PiP panes (the owner, 2026-12-15, D-146), for
 * the drawer opened or closed by a swipe or under the finger; the drawer's button, Back, Home and a drag out of the drawer
 * keep their ways (D-132, D-133, D-134). Pure Java, so that it has a test.
 *
 * <ul>
 *   <li><b>Where:</b> while it moves, the drawer is carried by an overlay window above the panes (DrawerOverlay); the
 *       home screen, the bars and the panes lie under it ({@link #overlayCarries}).</li>
 *   <li><b>The shade:</b> the home screen under the drawer darkens with the drawer's way, to {@link #MAX_SHADE} with the
 *       drawer wholly in ({@link #shade}); the shade belongs to the home screen and goes with it (the owner: "a light
 *       shadow appears on it").</li>
 * </ul>
 */
final class DrawerOverlayRule {

    /** The shade over the home screen with the drawer wholly over it: black at this alpha. */
    static final float MAX_SHADE = 0.4f;

    private DrawerOverlayRule() {
    }

    /**
     * Whether the overlay carries the drawer's move: an opening or a close from a swipe or under the finger, animated, where
     * the launcher's window can have the overlay.
     */
    static boolean overlayCarries(boolean fromSwipe, boolean animated, boolean overlayPossible) {
        return fromSwipe && animated && overlayPossible;
    }

    /**
     * How much of its way the drawer has come: 1 wholly in, 0 at the bottom, out of sight.
     *
     * @param translationY how far below its place the drawer is, px
     * @param travelPx     its way from out of sight to its place, px (the screen's height)
     */
    static float open(float translationY, float travelPx) {
        if (travelPx <= 0f) {
            return translationY > 0f ? 0f : 1f;
        }
        return clamp(1f - translationY / travelPx);
    }

    /**
     * The shade's alpha over the home screen.
     *
     * @param open      how much of its way the drawer has come ({@link #open})
     * @param homeUnder whether the home screen lies under the drawer: else the drawer lies over the wallpaper alone, and
     *                  nothing darkens
     */
    static float shade(float open, boolean homeUnder) {
        return homeUnder ? MAX_SHADE * clamp(open) : 0f;
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}

package com.android.launcher66;

/**
 * The rules of the app drawer that slides over the home screen and the PiP panes (the owner, 2026-12-15, D-146), for
 * the drawer opened or closed by a swipe or under the finger; the drawer's button, Back, Home and a drag out of the drawer
 * keep their ways (D-132, D-133, D-134). Pure Java, so that it has a test.
 *
 * <ul>
 *   <li><b>Where:</b> while it moves, the drawer is carried by an overlay window above the panes (DrawerOverlay); the
 *       home screen, the bars and the panes lie under it ({@link #overlayCarries}).</li>
 *   <li><b>The opening:</b> nothing of the home screen goes at its start; the home screen, its hotseat, the bars and the
 *       panes go at its end, and with the finger on the screen only after the lift, once the drawer has settled open
 *       ({@link #homeLeavesAtEnd}). An opening cut by another change (the finger took the drawer back down) leaves the
 *       home screen where it is.</li>
 *   <li><b>The close:</b> the home screen and the panes come back at its start, whole, under the drawer, once the
 *       overlay carries it, and the drawer then slides away with the finger or its animation; the drawer goes at the
 *       end.</li>
 *   <li><b>FYT's pinned PiP</b> (the 7862) is a task above the launcher, which nothing of the launcher can cover: with a
 *       pinned pane the panes go at the opening's start and start once the drawer is gone, as before, so that no pane
 *       lies over the drawer (D-134); the home screen still slides under it ({@link #panesUnderOverlay}).</li>
 *   <li><b>The panes:</b> no new pane starts while a drawer opens (DrawerPipGate), but the panes up keep running under
 *       the drawer until the home screen goes. A drawer that goes starts them only where they went for it
 *       ({@link #panesStartWhenDrawerGoes}): after an opening taken back they never went.</li>
 *   <li><b>The shade:</b> the home screen under the drawer darkens with the drawer's way, to {@link #MAX_SHADE} with the
 *       drawer wholly in ({@link #shade}); the shade belongs to the home screen and goes with it (the owner: "a light
 *       shadow appears on it").</li>
 * </ul>
 */
final class DrawerOverlayRule {

    /** The shade over the home screen with the drawer wholly over it: black at this alpha. */
    static final float MAX_SHADE = 0.6f;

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
     * Whether the home screen goes now, at the end of an opening: it stayed under the drawer, the opening ended rather than
     * being cut by another change, and it did not go before (the overlay failed on the way).
     */
    static boolean homeLeavesAtEnd(boolean homeStayed, boolean cut, boolean alreadyGone) {
        return homeStayed && !cut && !alreadyGone;
    }

    /**
     * Whether the panes start as the drawer goes: only where they went for it, and only for a way back to the home screen
     * that does not start them itself (PipStartRule.startsAfterDrawer).
     */
    static boolean panesStartWhenDrawerGoes(boolean panesWentForDrawer, boolean toHome, boolean homePressFromDrawer) {
        return panesWentForDrawer && PipStartRule.startsAfterDrawer(toHome, homePressFromDrawer);
    }

    /**
     * Whether the panes lie under the drawer's overlay while it slides: they stay up through an opening until its end,
     * and a close starts them at its start. Only where no pane is FYT's pinned PiP, which would lie above the drawer.
     */
    static boolean panesUnderOverlay(boolean pinnedPane) {
        return !pinnedPane;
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

    /** The wallpaper and icons fade as a single sheet over an independently shaded workspace. */
    static float sheetAlpha(float open) {
        return open >= 0.5f ? 1f : 0.1f + 1.8f * clamp(open);
    }

    static float topRadius(float top, float density, int width) {
        // Ease the rounding away over the last two radii so it meets the display edge exactly.
        float radius = Math.min(24f * density, width / 2f);
        if (radius <= 0f) return 0f;
        float t = clamp(top / (radius * 2f));
        return radius * t * t * (3f - 2f * t);
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}

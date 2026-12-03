package com.android.launcher66.settings;

/**
 * The area the floating buttons may lie in ({@link FabOverlayService}), in screen pixels.
 *
 * <p>The rule (the owner, 2026-12-03): a button's edge may lie on the screen's edge; where a system bar is visible on that
 * side, on the bar's inner edge instead. The top stays below the status bar, as before. The screen is the real one, with
 * its bars: the service's own display metrics are no measure of it (on Android 10 they leave out the navigation bar's
 * strip even when no bar is shown, so a button stopped above the 7862's bottom edge; from Android 15 on they hold the
 * whole screen, so on the A55 a button went onto the visible bar). A button larger than the area lies at its left and
 * top. Pure Java, so that it has a test.
 */
final class FabBounds {

    final int left;
    final int top;
    final int right;
    final int bottom;

    private FabBounds(int left, int top, int right, int bottom) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    /**
     * The area of a screen.
     *
     * @param screenWidth  the real screen's width, with its bars
     * @param screenHeight the real screen's height, with its bars
     * @param statusBar    the status bar's height
     * @param barLeft      the visible navigation bar's width on the left, 0 when none is visible there
     * @param barRight     the same on the right
     * @param barBottom    the visible navigation bar's height at the bottom, 0 when none is visible there
     */
    static FabBounds of(int screenWidth, int screenHeight, int statusBar, int barLeft, int barRight, int barBottom) {
        int width = Math.max(0, screenWidth);
        int height = Math.max(0, screenHeight);
        int left = Math.min(width, Math.max(0, barLeft));
        int right = Math.max(left, width - Math.max(0, barRight));
        int top = Math.min(height, Math.max(0, statusBar));
        int bottom = Math.max(top, height - Math.max(0, barBottom));
        return new FabBounds(left, top, right, bottom);
    }

    /** The x of a button of this size kept inside the area. */
    int clampX(int x, int size) {
        return Math.max(left, Math.min(x, right - size));
    }

    /** The y of a button of this size kept inside the area. */
    int clampY(int y, int size) {
        return Math.max(top, Math.min(y, bottom - size));
    }

    int height() {
        return bottom - top;
    }

    @Override
    public String toString() {
        return "x " + left + ".." + right + ", y " + top + ".." + bottom;
    }
}

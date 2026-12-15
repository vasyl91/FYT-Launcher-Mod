package com.android.launcher66;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the windows of the surface under a shown status bar lie (StatusBarSurfaceWindows): over the part of each PiP
 * pane that is in the surface, from the top of the screen down to its bottom. Pure Java, so that it has a test.
 *
 * <p>The rule (the owner on the A55, 2026-12-15): the surface works over the panes too. A pane is a window above the
 * launcher's own, so a swipe over it never reached the launcher's watch of the surface; the windows lie over the panes
 * only, as the launcher's window and the bars' windows watch the rest themselves, and a touch the surface does not take
 * goes on to the pane under it (TouchHandOn).
 */
final class SurfaceStrips {

    private SurfaceStrips() {
    }

    /**
     * @param panes         the panes' rectangles on the screen, {left, top, right, bottom} each
     * @param surfaceBottom the bottom of the surface, px from the top of the screen; 0 for no surface
     * @return the parts of the panes above {@code surfaceBottom}, in the panes' order; none for a pane wholly below it
     *         or one with no area
     */
    static List<int[]> over(List<int[]> panes, int surfaceBottom) {
        List<int[]> out = new ArrayList<>();
        if (surfaceBottom <= 0) {
            return out;
        }
        for (int[] pane : panes) {
            int left = pane[0];
            int top = Math.max(0, pane[1]);
            int right = pane[2];
            int bottom = Math.min(pane[3], surfaceBottom);
            if (right > left && bottom > top) {
                out.add(new int[] {left, top, right, bottom});
            }
        }
        return out;
    }
}

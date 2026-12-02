package com.android.launcher66;

/**
 * The room between the app drawer's search bar, its strip of tabs and its apps.
 *
 * <p>The rules (the owner on the A55, 2026-11-27: with the tabs on top the gap under the search bar was too large and the
 * apps had none above them):
 * <ul>
 *   <li>One gap ({@link DrawerTopGeometry#GAP} units, since round 32; 8 dp before) between each two of them, and none
 *       twice: the search bar keeps its gap above it and
 *       has none below it; what follows it (the strip or the apps) has the gap above it.</li>
 *   <li>The strip on top: the gap above it (under the search bar, or from the top), its line, the gap, the apps.</li>
 *   <li>The strip at the bottom, mirrored: the apps, the gap, its line, the strip, the gap to the bottom.</li>
 *   <li>The apps always have the gap above them, also when they are the first thing from the top (no search bar, the
 *       strip at the bottom or none): they touched the top of the screen, under the status bar (the owner on the 7862
 *       and the A55, 2026-11-27).</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class DrawerSpacing {

    /** The gaps, in pixels. */
    final int searchBottom;
    final int stripTop;
    final int stripBottom;
    final int appsTop;
    final int appsBottom;

    private DrawerSpacing(int searchBottom, int stripTop, int stripBottom, int appsTop, int appsBottom) {
        this.searchBottom = searchBottom;
        this.stripTop = stripTop;
        this.stripBottom = stripBottom;
        this.appsTop = appsTop;
        this.appsBottom = appsBottom;
    }

    static DrawerSpacing of(boolean search, boolean strip, boolean stripOnTop, int gapPx) {
        if (strip && stripOnTop) {
            return new DrawerSpacing(0, gapPx, 0, gapPx, 0);
        }
        // Under the search bar, or from the top of the screen
        int appsTop = gapPx;
        if (strip) {
            return new DrawerSpacing(0, 0, gapPx, appsTop, gapPx);
        }
        return new DrawerSpacing(0, 0, 0, appsTop, 0);
    }
}

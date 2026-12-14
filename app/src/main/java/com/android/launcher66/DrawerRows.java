package com.android.launcher66;

/**
 * The height of a row of the app drawer's vertical list ({@link AppsVerticalView}).
 *
 * <p>The rule (the owner, 2026-12-03, on the 7862: the icons ran into the names of the row above; the rows are to be
 * higher, and the list scrolls): a row is the list's height shared among the rows of "App drawer: Rows", but never lower
 * than an icon with its name and the drawer's gap below it ({@link DrawerTopGeometry#gap()}, the gap between the search
 * bar, the tabs and the apps). Where the setting's rows fit, nothing changes; where they do not, fewer rows are in view and
 * the list scrolls further. Pure Java, so that it has a test.
 */
public final class DrawerRows {

    private DrawerRows() {
    }

    public static int pageRows(int room, int requested, int rowHeight) {
        return Math.max(1, Math.min(requested, room / Math.max(1, rowHeight)));
    }

    /**
     * The height of a row in pixels.
     *
     * @param room    the list's height inside its padding; 0 or less when not laid out yet (then {@code 0}: no height known)
     * @param rows    the rows of "App drawer: Rows"
     * @param content an icon and its name as they are drawn, 0 or less when not measured yet
     * @param gap     the drawer's gap
     */
    public static int height(int room, int rows, int content, int gap) {
        if (room <= 0) {
            return 0;
        }
        int shared = Math.max(1, room / Math.max(1, rows));
        if (content <= 0) {
            return shared;
        }
        return Math.max(shared, content + Math.max(0, gap));
    }

    /** Whether the rows of the setting leave too little room, so that the rows are higher and fewer of them in view. */
    static boolean raised(int room, int rows, int content, int gap) {
        return room > 0 && content > 0 && height(room, rows, content, gap) > Math.max(1, room / Math.max(1, rows));
    }
}

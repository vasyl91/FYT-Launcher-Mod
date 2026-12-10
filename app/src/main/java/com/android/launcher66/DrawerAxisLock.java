package com.android.launcher66;

/**
 * Which way one touch on the drawer's pages (the horizontal drawer, AppsCustomizePagedView) goes: sideways, which
 * moves the pages, or up and down, which may close the drawer. Pure Java, so that it has a test.
 *
 * <p>The rules (the owner, 2026-12-10, D-136):
 * <ul>
 *   <li>A touch is undecided until the finger leaves the touch slop: sideways when the way is clearly more sideways
 *       than up or down ({@link DrawerTabGeometry#sideways}, the rule of a sideways swipe on the vertical list), up or
 *       down when the way up or down passes the slop first. A slant of 45 degrees is up or down.</li>
 *   <li>The decision holds to the end of the touch: a swipe that went up or down never moves the pages, and one that
 *       went sideways never closes the drawer. The pager had started its pages at 8 px of any sideways drift, with no
 *       look at the way up or down, so a swipe down to close also moved the pages.</li>
 * </ul>
 */
final class DrawerAxisLock {

    static final int UNDECIDED = 0;
    static final int SIDEWAYS = 1;
    static final int VERTICAL = 2;

    private int mAxis = UNDECIDED;

    /** A new touch: nothing decided. */
    void reset() {
        mAxis = UNDECIDED;
    }

    /**
     * The finger is {@code dx}, {@code dy} away from where it touched down; returns the way of the touch after this.
     *
     * @param slop the touch slop, in px
     */
    int update(float dx, float dy, float slop) {
        if (mAxis == UNDECIDED) {
            if (DrawerTabGeometry.sideways(dx, dy, slop)) {
                mAxis = SIDEWAYS;
            } else if (Math.abs(dy) > slop) {
                mAxis = VERTICAL;
            }
        }
        return mAxis;
    }

    int axis() {
        return mAxis;
    }

    boolean sideways() {
        return mAxis == SIDEWAYS;
    }

    boolean vertical() {
        return mAxis == VERTICAL;
    }
}

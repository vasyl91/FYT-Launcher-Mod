package com.android.launcher66;

/**
 * Which pages of the horizontal drawer hold their icons: those next to the page shown, and with "Infinite scroll" also
 * those that come after the last page or before the first. Pure Java, so that it has a test.
 */
final class PageWindow {

    private PageWindow() {
    }

    /**
     * Whether a page is filled while {@code current} is shown.
     *
     * @param reach how many pages on either side are filled
     */
    static boolean holds(int page, int current, int count, int reach, boolean infinite) {
        int apart = Math.abs(page - current);
        return apart <= reach || infinite && count - apart <= reach;
    }
}

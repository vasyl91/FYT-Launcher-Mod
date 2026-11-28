package com.android.launcher66;

/**
 * Where the list of widgets is scrolled to, counted from the heights its items really have: rows of one height, and the
 * open app's content, as high as it was measured.
 *
 * <p>The rule (the owner on the A55, 2026-11-28: the letter bar's handle jumped once the open app left the screen):
 * RecyclerView's own scroll offset and range guess the items that are not on the screen from the ones that are, and
 * one item much higher than the others (the open content) makes the guess jump as it comes and goes. Here every item's
 * height is known: the offset is the heights above the first item shown plus how far that one is scrolled, the range
 * all of them and the list's padding. Pure Java, so that it has a test.
 */
final class ListScroll {

    private ListScroll() {
    }

    /**
     * @param items         the items of the list
     * @param open          the position of the open content, or -1
     * @param rowPitch      a row's height with its margin
     * @param contentPitch  the open content's height with its margin
     */
    static int height(int position, int open, int rowPitch, int contentPitch) {
        return position == open ? contentPitch : rowPitch;
    }

    /** The heights of the items above this position. */
    static int above(int position, int open, int rowPitch, int contentPitch) {
        int sum = position * rowPitch;
        if (open >= 0 && open < position) {
            sum += contentPitch - rowPitch;
        }
        return sum;
    }

    /** The whole height the list can be scrolled through, its padding included. */
    static int range(int items, int open, int rowPitch, int contentPitch, int paddingTop, int paddingBottom) {
        return paddingTop + above(items, open, rowPitch, contentPitch) + paddingBottom;
    }

    /**
     * @param first        the first item shown
     * @param firstTop     its top with its margin, in the list (above the list's padding while it is scrolled off)
     */
    static int offset(int first, int firstTop, int open, int rowPitch, int contentPitch, int paddingTop) {
        if (first < 0) {
            return 0;
        }
        return Math.max(0, above(first, open, rowPitch, contentPitch) + paddingTop - firstTop);
    }
}

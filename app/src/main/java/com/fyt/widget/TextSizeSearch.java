package com.fyt.widget;

/**
 * The size search of the widget bar's date texts ({@link DateTwo}, {@link WeekDayTwo}): the largest text size, in
 * sp, whose laid-out height fits a target height, found by halving the range down to {@link #STEP}. The views give
 * the height of a size (a StaticLayout in the width the text may use); the search itself has no Android in it.
 *
 * <p>Rule: the result is never below the floor, and never above the upper end the search arrived at; while no tried
 * size fits, the start size is kept (within those bounds).
 */
final class TextSizeSearch {

    /** The search stops when the range is this narrow, in sp. */
    static final float STEP = 0.25f;

    /** The height in px a text of the given size in sp needs. */
    interface Height {
        int at(float sp);
    }

    private TextSizeSearch() {
    }

    /**
     * @param minSp the lower end of the search
     * @param maxSp the upper end of the search
     * @param startSp the size kept while no tried size fits
     * @param targetHeight the height in px the text may take
     * @param floorSp the smallest size the result may have
     */
    static float largest(float minSp, float maxSp, float startSp, int targetHeight, Height height, float floorSp) {
        float min = minSp;
        float max = maxSp;
        float best = startSp;
        while (max - min > STEP) {
            float test = (min + max) / 2f;
            if (height.at(test) <= targetHeight) {
                best = test;
                min = test;
            } else {
                max = test;
            }
        }
        return Math.max(floorSp, Math.min(best, max));
    }
}

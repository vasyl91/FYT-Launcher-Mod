package com.android.launcher66;

/**
 * The looks of the page indicator (the owner, 2026-12-23): dots, diamonds or squares, one for each page of the home
 * screen, with the one of the page in front larger or smaller than the others, or a line whose bar stands over the part
 * of the screen's width that belongs to that page.
 *
 * <p>The stored value is {@link #id}, never the place in this enum. Pure Java, so that it has a test.
 */
public enum PageIndicatorStyle {
    DOTS_LARGER("dots_larger", Shape.DOT, true),
    DOTS_SMALLER("dots_smaller", Shape.DOT, false),
    DIAMONDS_LARGER("diamonds_larger", Shape.DIAMOND, true),
    DIAMONDS_SMALLER("diamonds_smaller", Shape.DIAMOND, false),
    SQUARES_LARGER("squares_larger", Shape.SQUARE, true),
    SQUARES_SMALLER("squares_smaller", Shape.SQUARE, false),
    LINE("line", Shape.LINE, true);

    /** What one element is. */
    public enum Shape { DOT, DIAMOND, SQUARE, LINE }

    /** What is chosen until the user chooses. */
    public static final PageIndicatorStyle DEFAULT = DOTS_LARGER;

    public final String id;
    public final Shape shape;
    /** Whether the page in front has the larger element; of no meaning for the line. */
    public final boolean currentLarger;

    PageIndicatorStyle(String id, Shape shape, boolean currentLarger) {
        this.id = id;
        this.shape = shape;
        this.currentLarger = currentLarger;
    }

    public boolean isLine() {
        return shape == Shape.LINE;
    }

    /** The style stored under this value; {@link #DEFAULT} for none and for one this version does not know. */
    public static PageIndicatorStyle of(String id) {
        for (PageIndicatorStyle style : values()) {
            if (style.id.equals(id)) return style;
        }
        return DEFAULT;
    }
}

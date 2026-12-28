package com.android.launcher66;

/**
 * Where the elements of the page indicator are, for one width of the screen, one size and one number of pages.
 *
 * <p>The rules (the owner, 2026-12-23):
 * <ul>
 *   <li>The indicator lies on an unseen container as wide as the screen and three times as high as its larger element,
 *       whatever the style ({@link #containerHeight}).</li>
 *   <li>Dots, diamonds and squares keep the <b>standard</b> width of the vertical bar free on both sides, whatever width
 *       the user gave that bar, and stand a fifth of it apart. As many as fit are shown, in the middle; beyond that they
 *       move with the pages.</li>
 *   <li>The line has no margins: each page has an equal part of the whole width.</li>
 *   <li>The indicator follows the pages at every point of a swipe, not only at its end: the sizes pass over from one
 *       element to the next, and with "Infinite scroll" from the last to the first as well, by the same distance as the
 *       pages did. Elements that enter and leave at the ends grow and shrink, so the row stays where it is.</li>
 *   <li>The larger element is a fifth of the standard bar's width at 100 per cent, the smaller one
 *       {@link #SMALLER} of it. "Size" changes the elements and the thickness of the line, not the room between them.</li>
 *   <li>The line is thin to begin with, so that growing by the same share as the elements it hardly changed to the eye:
 *       above 100 per cent it grows faster, up to {@link #LINE_MAX_DP} at {@link #MAX_SIZE} (the owner, 2026-12-28). Up to
 *       100 per cent it keeps to the share. The container goes by the elements alone.</li>
 * </ul>
 *
 * <p>Pages are counted by their place from left to right, as they lie on the screen, so that a right-to-left layout needs
 * nothing of its own. Lengths are pixels. Pure Java, so that it has a test.
 */
public final class PageIndicatorGeometry {

    /** "Size", per cent. */
    public static final int MIN_SIZE = 50;
    public static final int MAX_SIZE = 300;
    public static final int SIZE_STEP = 5;
    public static final int DEFAULT_SIZE = 100;

    /** The room between two elements, and the larger element at 100 per cent, as a share of the standard vertical bar. */
    static final float UNIT = 1f / 5f;
    /** The smaller element, as a share of the larger one. */
    static final float SMALLER = 0.6f;
    /** The container's height, in larger elements. */
    static final int CONTAINER = 3;
    /** The height of the bar under the drawer's open tab (DrawerTabStrip), which the line has at 100 per cent, dp. */
    static final float LINE_DP = 2f;
    /** The thickness of the line at the largest size, dp. */
    static final float LINE_MAX_DP = 12f;

    /** Where the indicator is in its container; a double tap goes on to the next one. */
    public enum Align {
        CENTER, TOP, BOTTOM;

        public Align next() {
            return values()[(ordinal() + 1) % values().length];
        }

        /** The stored value; the middle for one that is none. */
        public static Align of(int stored) {
            return stored >= 0 && stored < values().length ? values()[stored] : CENTER;
        }
    }

    private final int width;
    private final int margin;
    private final boolean currentLarger;
    private final float larger;
    private final float gap;
    private final int pages;
    private final int shown;

    /**
     * @param width       the screen's width
     * @param standardBar the standard width of the vertical bar (VerticalBarDimensions.legacyWidth)
     * @param sizePercent "Size"
     * @param pages       the pages of the home screen
     */
    public PageIndicatorGeometry(PageIndicatorStyle style, int width, int standardBar, int sizePercent, int pages) {
        this(style, width, standardBar, standardBar, sizePercent, pages);
    }

    private PageIndicatorGeometry(PageIndicatorStyle style, int width, int margin, int standardBar, int sizePercent,
                                  int pages) {
        this.width = Math.max(0, width);
        this.margin = Math.max(0, margin);
        this.currentLarger = style.currentLarger;
        this.larger = larger(standardBar, sizePercent);
        this.gap = Math.max(0, standardBar) * UNIT;
        this.pages = Math.max(0, pages);
        this.shown = Math.min(this.pages, fitting());
    }

    /** A sample in the settings: the same elements in a row of its own, which has no bars to keep clear of. */
    public static PageIndicatorGeometry sample(PageIndicatorStyle style, int width, int standardBar, int sizePercent,
                                               int pages) {
        return new PageIndicatorGeometry(style, width, 0, standardBar, sizePercent, pages);
    }

    /** The room a sample needs for this many pages at any size and in any style. */
    public static int sampleWidth(int standardBar, int pages) {
        return (int) Math.ceil(pages * larger(standardBar, MAX_SIZE) + (pages - 1) * standardBar * UNIT);
    }

    /** A stored or chosen size held to the range, on a step. */
    public static int size(int percent) {
        int held = Math.max(MIN_SIZE, Math.min(MAX_SIZE, percent));
        return MIN_SIZE + Math.round((held - MIN_SIZE) / (float) SIZE_STEP) * SIZE_STEP;
    }

    /** The larger element at this size, for this standard width of the vertical bar. */
    public static float larger(int standardBar, int sizePercent) {
        return Math.max(1f, Math.max(0, standardBar) * UNIT * size(sizePercent) / 100f);
    }

    /** The thickness of the line at this size, dp. */
    public static float lineDp(int sizePercent) {
        int size = size(sizePercent);
        if (size <= DEFAULT_SIZE) return LINE_DP * size / 100f;
        return LINE_DP + (LINE_MAX_DP - LINE_DP) * (size - DEFAULT_SIZE) / (MAX_SIZE - DEFAULT_SIZE);
    }

    /** The height of the container at this size. */
    public static int containerHeight(int standardBar, int sizePercent) {
        return Math.max(1, Math.round(CONTAINER * larger(standardBar, sizePercent)));
    }

    /** The middle of the elements, from the container's top. {@code extent} is the height of the highest one. */
    public static float centerY(Align align, float height, float extent) {
        switch (align) {
            case TOP:
                return Math.min(extent, height) / 2f;
            case BOTTOM:
                return height - Math.min(extent, height) / 2f;
            default:
                return height / 2f;
        }
    }

    public float currentSize() {
        return currentLarger ? larger : larger * SMALLER;
    }

    public float otherSize() {
        return currentLarger ? larger * SMALLER : larger;
    }

    /** The most elements there is room for between the margins; one at least. */
    private int fitting() {
        float room = width - 2f * margin - currentSize();
        return room <= 0f ? 1 : (int) (room / (otherSize() + gap)) + 1;
    }

    /** How many elements stand on the screen while the pages rest. */
    public int shown() {
        return shown;
    }

    /** The most elements {@link #layout} gives: one more than at rest, while they move. */
    public int capacity() {
        return shown + 1;
    }

    /**
     * Where the pages are, from what the workspace scrolled: 0 with the first page from the left in front, 1 with the
     * next. Held to the pages without "Infinite scroll", where a swipe past the end goes no further; with it anything
     * from before the first page to past the last is a place on the ring.
     */
    public static float position(int scrollX, int pageWidth, int pages, boolean ring) {
        if (pageWidth <= 0 || pages <= 1) return 0f;
        float position = scrollX / (float) pageWidth;
        return ring ? position : Math.max(0f, Math.min(pages - 1f, position));
    }

    /**
     * How much the element of a page is the current one, 0 to 1: the page in front has 1, and between two pages both have
     * their share. On a ring the last page and the first are neighbours.
     */
    static float weight(int page, float position, int pages, boolean ring) {
        if (pages <= 1) return 1f;
        float distance = Math.abs(page - position);
        if (ring) {
            distance = floorMod(page - position, pages);
            distance = Math.min(distance, pages - distance);
        }
        return Math.max(0f, 1f - distance);
    }

    /**
     * The row of elements at this position.
     *
     * @param centers where the middle of each element is; {@link #capacity} long at least, as {@code sizes}
     * @param sizes   how large each one is
     * @return how many there are
     */
    public int layout(float position, boolean ring, float[] centers, float[] sizes) {
        if (pages == 0 || width == 0) return 0;
        // The page whose element is the first of the row. With fewer pages than places the row does not move.
        float first = 0f;
        if (pages > shown) {
            first = position - (shown - 1) / 2;
            if (!ring) first = Math.max(0f, Math.min(pages - shown, first));
        }
        int from = (int) Math.floor(first);
        float leaving = first - from;
        int count = leaving > 0f ? shown + 1 : shown;
        float x = 0f;
        float before = 0f;
        for (int i = 0; i < count; i++) {
            // The first of the row leaves as much as the one after the last has entered
            float presence = leaving > 0f && i == 0 ? 1f - leaving : i == shown ? leaving : 1f;
            int page = ring ? Math.floorMod(from + i, pages) : from + i;
            float weight = weight(page, position, pages, ring);
            float size = (otherSize() + (currentSize() - otherSize()) * weight) * presence;
            if (i > 0) x += gap * Math.min(before, presence);
            centers[i] = x + size / 2f;
            sizes[i] = size;
            x += size;
            before = presence;
        }
        float left = (width - x) / 2f;
        for (int i = 0; i < count; i++) centers[i] += left;
        return count;
    }

    /**
     * The line's bar at this position: {@code out} takes the left and right edge of one bar, or of two while it passes
     * from the last page to the first and is partly at either end of the screen.
     *
     * @return how many bars there are
     */
    public int line(float position, boolean ring, float[] out) {
        if (pages == 0 || width == 0) return 0;
        float part = width / (float) pages;
        float at = ring ? floorMod(position, pages) : Math.max(0f, Math.min(pages - 1f, position));
        out[0] = at * part;
        out[1] = Math.min(width, out[0] + part);
        float over = out[0] + part - width;
        // Less than half a pixel is the rounding of the parts, not a bar at the other end
        if (!ring || over < 0.5f || pages == 1) return 1;
        out[2] = 0f;
        out[3] = over;
        return 2;
    }

    private static float floorMod(float value, int size) {
        float rest = value % size;
        if (rest < 0f) rest += size;
        // -1e-9 + size is size itself in a float
        return rest >= size ? 0f : rest;
    }

    /**
     * The top of the container on the screen. The place is stored as a share of the way it can go, so that it means the
     * same on a screen turned the other way or of another height.
     *
     * @param stored the stored share, negative for none: {@code fallback} then
     */
    public static int top(float stored, int screenHeight, int containerHeight, int fallback) {
        int way = Math.max(0, screenHeight - containerHeight);
        if (Float.isNaN(stored) || stored < 0f) return Math.max(0, Math.min(way, fallback));
        return Math.round(Math.min(1f, stored) * way);
    }

    /** The share {@link #top} gives this place back from. */
    public static float share(int top, int screenHeight, int containerHeight) {
        int way = screenHeight - containerHeight;
        return way <= 0 ? 0f : Math.max(0f, Math.min(1f, top / (float) way));
    }
}

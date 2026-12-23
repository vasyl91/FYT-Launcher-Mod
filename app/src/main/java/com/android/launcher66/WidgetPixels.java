package com.android.launcher66;

/**
 * Reads what a widget's app painted from the pixels of it, for HomeWidgetCorners. The rules:
 * <ul>
 *   <li>A picture or a background is a card where its edges are straight: opposite sides are looked at in three places.
 *       A round dial, a drawn text and an icon are none.</li>
 *   <li>The card is what is painted, without a shadow or an empty margin around it.</li>
 *   <li>A corner that is painted rounder than the chosen radius is filled from the card's own pixels: each missing pixel
 *       gets the colour a little inside the edge, on the way to the middle of the card. What the card has there is only
 *       made as opaque as its edges are, so that a translucent card stays one.</li>
 * </ul>
 * Plain Java, so that it has a test.
 */
final class WidgetPixels {
    /** The least alpha that is seen. */
    static final int SEEN = 16;
    /** Where the lines are that are looked at, of the width and of the height. */
    static final float[] LINES = {0.3f, 0.5f, 0.7f};
    /** Within this share of a line, and at least so many pixels, a shadow has turned into the card. */
    private static final float SHADOW = 0.08f;
    private static final int SHADOW_PX = 12;

    private WidgetPixels() {
    }

    /** What is painted, and whether it is a card. */
    record Painted(int left, int top, int right, int bottom, boolean card) {
    }

    /**
     * @param rows    three rows of {@code width} pixels, one after the other, at {@link #LINES} of the height
     * @param columns three columns at LINES of the width, as {@code height} rows of three pixels
     * @return null where nothing is seen in them
     */
    static Painted painted(int[] rows, int width, int[] columns, int height) {
        int[] left = new int[3], top = new int[3], right = new int[3], bottom = new int[3];
        boolean everywhere = true, somewhere = false;
        int l = width, t = height, r = 0, b = 0;
        for (int i = 0; i < 3; i++) {
            left[i] = edge(rows, i * width, 1, width);
            top[i] = edge(columns, i, 3, height);
            if (left[i] < 0 || top[i] < 0) everywhere = false;
            if (left[i] >= 0) {
                right[i] = width - edge(rows, (i + 1) * width - 1, -1, width);
                l = Math.min(l, left[i]);
                r = Math.max(r, right[i]);
                somewhere = true;
            }
            if (top[i] >= 0) {
                bottom[i] = height - edge(columns, i + 3 * (height - 1), -3, height);
                t = Math.min(t, top[i]);
                b = Math.max(b, bottom[i]);
                somewhere = true;
            }
        }
        if (!somewhere) return null;
        if (l >= r) {
            l = 0;
            r = width;
        }
        if (t >= b) {
            t = 0;
            b = height;
        }
        boolean card = everywhere && (straight(left, width) && straight(right, width) && outermost(top, bottom, height)
                || straight(top, height) && straight(bottom, height) && outermost(left, right, width));
        return new Painted(l, t, r, b, card);
    }

    /** The distance of the first painted pixel from the start of a line, without a shadow in front of it; -1 for none. */
    private static int edge(int[] pixels, int start, int step, int length) {
        int first = 0;
        while (first < length && pixels[start + first * step] >>> 24 < SEEN) first++;
        if (first == length) return -1;
        int until = Math.min(length, first + Math.max(SHADOW_PX, Math.round(length * SHADOW)));
        int most = 0;
        for (int i = first; i < until; i++) most = Math.max(most, pixels[start + i * step] >>> 24);
        while (2 * (pixels[start + first * step] >>> 24) < most) first++;
        return first;
    }

    private static int near(int length) {
        return Math.max(1, Math.min(WidgetCorners.NEAR_PX, Math.round(length * 0.02f)));
    }

    private static boolean straight(int[] at, int length) {
        return Math.max(at[0], Math.max(at[1], at[2])) - Math.min(at[0], Math.min(at[1], at[2])) <= near(length);
    }

    /** The other two sides may be round, as those of a pill, but not hollow. */
    private static boolean outermost(int[] start, int[] end, int length) {
        return start[1] <= Math.min(start[0], start[2]) + near(length)
                && end[1] >= Math.max(end[0], end[2]) - near(length);
    }

    /**
     * What is missing in a corner of a card.
     *
     * @param pixels the corner as it is painted, {@code side} x {@code side}, turned so that the card's corner is at 0, 0
     * @param radius the chosen radius, px
     * @param cut    whether the filling has to keep to the radius itself, because no cut goes around it
     * @param inside how far inside the edge a colour is taken, px, so that it is not that of a border
     * @return the filling, not premultiplied, or null where nothing is missing
     */
    static int[] filling(int[] pixels, int side, float radius, boolean cut, int inside) {
        if (side < 8) return null;
        int deep = Math.min(3, side - 1);
        int edge = Math.min(pixels[deep * side + side - 1] >>> 24, pixels[(side - 1) * side + deep] >>> 24);
        if (edge < SEEN) return null;
        int painted = edge * 24 / 25;
        int[] filling = null;
        // The soft edge of the same corner is no gap
        boolean missing = false;
        for (int y = 0; y < side; y++) {
            for (int x = 0; x < side; x++) {
                int alpha = pixels[y * side + x] >>> 24;
                if (alpha >= painted) continue;
                float seen = 1f;
                if (x < radius && y < radius) {
                    float away = (float) Math.hypot(radius - x - 0.5f, radius - y - 0.5f);
                    seen = Math.max(0f, Math.min(1f, radius - away + 0.5f));
                    if (seen == 0f) continue;
                }
                int color = towardsTheMiddle(pixels, side, x, y, painted, inside);
                if (color == 0) continue;
                missing |= seen >= 0.5f && 2 * alpha < edge;
                float fill = (edge - alpha) / (float) (255 - alpha) * (cut ? seen : 1f);
                if (filling == null) filling = new int[side * side];
                filling[y * side + x] = Math.round(fill * 255f) << 24 | color & 0xFFFFFF;
            }
        }
        return missing ? filling : null;
    }

    private static int towardsTheMiddle(int[] pixels, int side, int x, int y, int painted, int inside) {
        int end = side - 1;
        int steps = Math.max(end - x, end - y);
        for (int i = 1; i <= steps; i++) {
            if (at(pixels, side, x, y, i, steps) >>> 24 < painted) continue;
            int color = at(pixels, side, x, y, Math.min(steps, i + inside), steps);
            return color >>> 24 < painted ? at(pixels, side, x, y, i, steps) : color;
        }
        return 0;
    }

    private static int at(int[] pixels, int side, int x, int y, int step, int steps) {
        int end = side - 1;
        return pixels[(y + (end - y) * step / steps) * side + x + (end - x) * step / steps];
    }
}

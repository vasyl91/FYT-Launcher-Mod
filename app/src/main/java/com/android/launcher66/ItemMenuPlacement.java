package com.android.launcher66;

import java.util.Arrays;

/**
 * Where the menu of a long press on a home-screen item ({@code ItemMenu}) lies: on which side of the item, where its body
 * and its arrow are, and how tall its body may be there.
 *
 * <p>The rules (the owner, 2026-12-03, round 35: the menu points at the item with an arrow, lies above, below, to the
 * right or to the left of it by the real grid, and keeps clear of the status bar, the navigation bar and the cut-out):
 * <ul>
 *   <li>Everything is in screen pixels. The safe area is the screen without the system bars and the cut-out; the menu
 *       never leaves it.</li>
 *   <li>The sides are tried in the order above, below, right, left. The first where the whole menu (its body at the
 *       height asked for and its arrow) fits wins.</li>
 *   <li>If no side fits, the side with the most room for the body wins among those that hold at least the smallest body
 *       ({@code minBody}, one row); ties go by the same order. The body then gets that room and its content scrolls.</li>
 *   <li>If no side holds even that (an item as large as the screen), the menu points at the middle of the item's part of
 *       the safe area, as if the item were that point.</li>
 *   <li>Above or below: the arrow points at the item's middle. The body's left edge is flush with the nearest vertical
 *       grid line at or left of that middle at which the body stays in the safe area with the arrow on it; if there is
 *       none, its right edge with the nearest such line at or right of the middle; if there is none either, the body is
 *       centred on the item and pushed into the safe area.</li>
 *   <li>To the right or to the left: the body's edge on the arrow's side is flush with the nearest grid line at or beyond
 *       the item's edge on that side (the item's edge itself when there are no lines), so the arrow reaches into the
 *       item's cell by its length. The body is centred on the item's middle in height and pushed into the safe area. A
 *       side where the body does not fit between that line and the safe area's edge is not a choice.</li>
 *   <li>The arrow always stands on the body: its middle at least the corner radius and half its base from the body's
 *       ends. A body too short for that gets the arrow in its middle.</li>
 *   <li>The window holds the body and the arrow and nothing else.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class ItemMenuPlacement {

    /** The side of the item the menu lies on; the arrow is on the body's edge that faces the item. */
    enum Side {
        ABOVE, BELOW, RIGHT, LEFT;

        /** Whether the arrow is on the body's top or bottom edge (the menu is above or below the item). */
        boolean onTopOrBottom() {
            return this == ABOVE || this == BELOW;
        }
    }

    /** A rectangle in screen pixels. */
    static final class Area {
        final int left;
        final int top;
        final int right;
        final int bottom;

        Area(int left, int top, int right, int bottom) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        int width() {
            return right - left;
        }

        int height() {
            return bottom - top;
        }

        @Override
        public String toString() {
            return "[" + left + "," + top + "][" + right + "," + bottom + "]";
        }
    }

    /** A grid line counts as at or beyond an edge up to this many pixels short of it (rounding of the cells). */
    static final int TOLERANCE = 1;

    final Side side;
    /** The window on the screen. */
    final int windowX;
    final int windowY;
    final int windowWidth;
    final int windowHeight;
    /** The body in the window. */
    final int bodyX;
    final int bodyY;
    final int bodyWidth;
    final int bodyHeight;
    /** The arrow's middle in the window: across for a menu above or below, down for one at a side. */
    final int arrowAt;

    private ItemMenuPlacement(Side side, int windowX, int windowY, int windowWidth, int windowHeight, int bodyX,
            int bodyY, int bodyWidth, int bodyHeight, int arrowAt) {
        this.side = side;
        this.windowX = windowX;
        this.windowY = windowY;
        this.windowWidth = windowWidth;
        this.windowHeight = windowHeight;
        this.bodyX = bodyX;
        this.bodyY = bodyY;
        this.bodyWidth = bodyWidth;
        this.bodyHeight = bodyHeight;
        this.arrowAt = arrowAt;
    }

    /** The body on the screen. */
    Area body() {
        return new Area(windowX + bodyX, windowY + bodyY, windowX + bodyX + bodyWidth, windowY + bodyY + bodyHeight);
    }

    /** The arrow's tip on the screen, as {x, y}. */
    int[] tip() {
        switch (side) {
            case ABOVE:
                return new int[] {windowX + arrowAt, windowY + windowHeight};
            case BELOW:
                return new int[] {windowX + arrowAt, windowY};
            case RIGHT:
                return new int[] {windowX, windowY + arrowAt};
            default:
                return new int[] {windowX + windowWidth, windowY + arrowAt};
        }
    }

    @Override
    public String toString() {
        return side + " window " + windowX + "," + windowY + " " + windowWidth + "x" + windowHeight + " body "
                + bodyX + "," + bodyY + " " + bodyWidth + "x" + bodyHeight + " arrow " + arrowAt;
    }

    /**
     * Places the menu.
     *
     * @param item        the item on the screen
     * @param gridLines   the x of the vertical lines of the item's grid on the screen (the left and right edge of each
     *                    column), in any order; may be empty
     * @param safe        the safe area on the screen
     * @param width       the body's width (narrowed to the safe area's)
     * @param bodyHeight  the body's height for all its content ({@link ItemMenuSize#bodyHeight} already applied)
     * @param minBody     the smallest body worth showing (one row)
     * @param arrowLength how far the arrow stands out of the body
     * @param arrowBase   the width of the arrow where it meets the body
     * @param radius      the body's corner radius
     */
    static ItemMenuPlacement place(Area item, int[] gridLines, Area safe, int width, int bodyHeight, int minBody,
            int arrowLength, int arrowBase, int radius) {
        return place(item, item.bottom, gridLines, safe, width, bodyHeight, minBody, arrowLength, arrowBase, radius);
    }

    /**
     * @param anchorBottom the bottom edge of the icon / widget / folder itself (without its label); the arrow of a
     *                     menu below the item ends here. Clamped to the item's top..bottom.
     */
    static ItemMenuPlacement place(Area item, int anchorBottom, int[] gridLines, Area safe, int width,
            int bodyHeight, int minBody, int arrowLength, int arrowBase, int radius) {
        int[] lines = gridLines == null ? new int[0] : gridLines.clone();
        Arrays.sort(lines);
        int w = Math.max(1, Math.min(width, safe.width()));
        int h = Math.max(1, bodyHeight);
        int below = clamp(anchorBottom, item.top, item.bottom);
        ItemMenuPlacement p = placeAt(item, below, lines, safe, w, h, Math.max(1, Math.min(minBody, h)),
                arrowLength, arrowBase, radius, false);
        if (p != null) {
            return p;
        }
        // An item that leaves no room for a row on any side: the menu points at the middle of its visible part
        int cx = clamp((item.left + item.right) / 2, safe.left, safe.right);
        int top = Math.max(item.top, safe.top);
        int bottom = Math.min(item.bottom, safe.bottom);
        int cy = top <= bottom ? (top + bottom) / 2 : clamp((item.top + item.bottom) / 2, safe.top, safe.bottom);
        return placeAt(new Area(cx, cy, cx, cy), cy, lines, safe, w, h, 1, arrowLength, arrowBase, radius, true);
    }

    private static ItemMenuPlacement placeAt(Area item, int below, int[] lines, Area safe, int w, int h,
            int minBody, int arrowLength, int arrowBase, int radius, boolean always) {
        Side[] order = Side.values();
        int[] room = new int[order.length];
        int[] edge = new int[order.length];
        for (int i = 0; i < order.length; i++) {
            Side side = order[i];
            switch (side) {
                case ABOVE:
                    room[i] = item.top - arrowLength - safe.top;
                    break;
                case BELOW:
                    room[i] = safe.bottom - below - arrowLength;
                    break;
                case RIGHT:
                    edge[i] = lineAtOrAfter(lines, item.right);
                    room[i] = edge[i] - arrowLength >= safe.left && edge[i] + w <= safe.right ? safe.height() : -1;
                    break;
                default:
                    edge[i] = lineAtOrBefore(lines, item.left);
                    room[i] = edge[i] + arrowLength <= safe.right && edge[i] - w >= safe.left ? safe.height() : -1;
                    break;
            }
            if (room[i] >= h) {
                return build(side, item, below, lines, safe, w, h, edge[i], arrowLength, arrowBase, radius);
            }
        }
        int best = -1;
        for (int i = 0; i < order.length; i++) {
            if ((room[i] >= minBody || always && room[i] > 0) && (best < 0 || room[i] > room[best])) {
                best = i;
            }
        }
        if (best < 0) {
            if (!always) {
                return null;
            }
            // A screen too small for anything: below the point, as tall as it can be
            best = Side.BELOW.ordinal();
        }
        return build(order[best], item, below, lines, safe, w, Math.max(1, Math.min(h, room[best])), edge[best],
                arrowLength, arrowBase, radius);
    }

    private static ItemMenuPlacement build(Side side, Area item, int below, int[] lines, Area safe, int w, int h,
            int edge, int arrowLength, int arrowBase, int radius) {
        int cx = (item.left + item.right) / 2;
        int cy = (item.top + item.bottom) / 2;
        if (side.onTopOrBottom()) {
            int left = bodyLeft(lines, safe, w, cx, arrowBase, radius);
            int arrow = arrowOn(left, left + w, cx, arrowBase, radius) - left;
            if (side == Side.ABOVE) {
                int top = item.top - arrowLength - h;
                return new ItemMenuPlacement(side, left, top, w, h + arrowLength, 0, 0, w, h, arrow);
            }
            return new ItemMenuPlacement(side, left, below, w, h + arrowLength, 0, arrowLength, w, h, arrow);
        }
        int top = clamp(cy - h / 2, safe.top, safe.bottom - h);
        int arrow = arrowOn(top, top + h, cy, arrowBase, radius) - top;
        if (side == Side.RIGHT) {
            return new ItemMenuPlacement(side, edge - arrowLength, top, w + arrowLength, h, arrowLength, 0, w, h,
                    arrow);
        }
        return new ItemMenuPlacement(side, edge - w, top, w + arrowLength, h, 0, 0, w, h, arrow);
    }

    /** The body's left edge for a menu above or below an item whose middle is at {@code cx}. */
    private static int bodyLeft(int[] lines, Area safe, int w, int cx, int arrowBase, int radius) {
        for (int i = lines.length - 1; i >= 0; i--) {
            int line = lines[i];
            if (line <= cx + TOLERANCE && line >= safe.left && line + w <= safe.right
                    && arrowFits(line, line + w, cx, arrowBase, radius)) {
                return line;
            }
        }
        for (int line : lines) {
            if (line >= cx - TOLERANCE && line <= safe.right && line - w >= safe.left
                    && arrowFits(line - w, line, cx, arrowBase, radius)) {
                return line - w;
            }
        }
        return clamp(cx - w / 2, safe.left, safe.right - w);
    }

    private static boolean arrowFits(int from, int to, int at, int arrowBase, int radius) {
        int margin = radius + arrowBase / 2;
        return at >= from + margin && at <= to - margin;
    }

    /** Where the arrow's middle goes on a body edge from {@code from} to {@code to} when it is to point at {@code at}. */
    static int arrowOn(int from, int to, int at, int arrowBase, int radius) {
        int margin = radius + arrowBase / 2;
        if (to - from < 2 * margin) {
            return (from + to) / 2;
        }
        return clamp(at, from + margin, to - margin);
    }

    /** The first line at or right of {@code x} ({@code x} itself when there is none). */
    private static int lineAtOrAfter(int[] lines, int x) {
        for (int line : lines) {
            if (line >= x - TOLERANCE) {
                return Math.max(line, x);
            }
        }
        return x;
    }

    /** The last line at or left of {@code x} ({@code x} itself when there is none). */
    private static int lineAtOrBefore(int[] lines, int x) {
        for (int i = lines.length - 1; i >= 0; i--) {
            if (lines[i] <= x + TOLERANCE) {
                return Math.min(lines[i], x);
            }
        }
        return x;
    }

    private static int clamp(int v, int min, int max) {
        return max < min ? min : Math.max(min, Math.min(max, v));
    }
}

package com.android.launcher66.settings;

/**
 * The geometry of the control "Icon position" (IconPlaceView): the launcher's icon in a square, with arrows from the icon to
 * the places it can be moved to.
 *
 * <p>The rules (the owner, 2026-12-22):
 * <ul>
 *   <li>The square has three by three places. The icon takes one and a half of the three fields, half of the square's side,
 *       so its middle moves by a quarter of the side at each step.</li>
 *   <li>An arrow points in each of the eight directions in which there is a place. A tap moves the icon one place that way;
 *       the arrows of the side it reached disappear and those of the opposite side grow.</li>
 *   <li>The heads of the horizontal and vertical arrows lie on the edges of the square, at the height or the width of the
 *       icon's middle, and move along the edges with it. The slanting ones leave the icon's middle at 45 degrees
 *       to both axes wherever the icon is, and their heads lie where they meet the circle inscribed in the square; with the
 *       icon in the middle all eight lie on the circle.</li>
 *   <li>The launcher's icon is round: an arrow starts at its edge, so with the icon in the middle all eight are as long.</li>
 *   <li>While the icon moves, its column and row are fractions, and an arrow fades with the way that is left.</li>
 *   <li>A touch need not hit a line. Round each arrow lies a margin that takes it too, as wide as it can be without lying
 *       over the margin of a neighbouring arrow: half of the way to the nearest one. A touch beside every margin counts by
 *       the field of the three by three it is in: that field is the way the icon goes from its own place ({@link #touched}).
 *       </li>
 * </ul>
 * All in shares of the square's side, from its top left corner. Pure Java, so that it has a test.
 */
final class IconPlaceArrows {

    /** The icon's side as a share of the square's. */
    static final float ICON = 0.5f;
    private static final float LAST = 2f;
    /** An arrow shorter than this fades. */
    private static final float SHORT = 0.04f;
    /** The radius of the circle inscribed in the square. */
    private static final double CIRCLE = 0.5;

    /** The directions as {dx, dy}. */
    static final int[][] DIRECTIONS = {{-1, -1}, {0, -1}, {1, -1}, {-1, 0}, {1, 0}, {-1, 1}, {0, 1}, {1, 1}};

    /** An arrow from the edge of the icon to its head; {@code strength} 0 for one that is not there, 1 for one that is. */
    record Arrow(float fromX, float fromY, float toX, float toY, float strength) {
        /** How far a point is from the arrow. */
        float distance(float x, float y) {
            float dx = toX - fromX, dy = toY - fromY;
            float length = dx * dx + dy * dy;
            float t = length == 0 ? 0 : Math.max(0, Math.min(1, ((x - fromX) * dx + (y - fromY) * dy) / length));
            return (float) Math.hypot(x - fromX - t * dx, y - fromY - t * dy);
        }
    }

    private IconPlaceArrows() {
    }

    /** The middle of the icon along one side of the square, for a column or a row from 0 to 2. */
    static float centre(float step) {
        return ICON / 2 + step * (1 - ICON) / LAST;
    }

    /**
     * The arrow in a direction.
     *
     * @param gap the space between the icon and the arrow
     */
    static Arrow arrow(float column, float row, int dx, int dy, float gap) {
        float x = centre(column), y = centre(row);
        float strength = Math.min(1, Math.min(left(column, dx), left(row, dy)));
        if (strength <= 0) return new Arrow(x, y, x, y, 0);
        boolean slanting = dx != 0 && dy != 0;
        float along = slanting ? toCircle(x, y, dx, dy) : 0;
        float toX = slanting ? x + dx * along : dx == 0 ? x : dx < 0 ? 0 : 1;
        float toY = slanting ? y + dy * along : dy == 0 ? y : dy < 0 ? 0 : 1;
        float wayX = toX - x, wayY = toY - y;
        float length = (float) Math.hypot(wayX, wayY);
        // From the edge of the round icon and the gap; never past the head
        float start = Math.min(1, (ICON / 2 + gap) / length);
        // A moving icon can reach a slanting head before its place: the arrow is gone when it does
        strength = Math.min(strength, (1 - start) * length / SHORT);
        return new Arrow(x + wayX * start, y + wayY * start, toX, toY, strength);
    }

    /**
     * How far along each axis the way at 45 degrees from a point meets the inscribed circle. The icon's middle is always
     * inside of it (at most 0.36 from the middle of the square), so there is one such place ahead.
     */
    private static float toCircle(float x, float y, int dx, int dy) {
        double fromX = x - 0.5, fromY = y - 0.5;
        // |from + t * (dx, dy)| = CIRCLE, with dx and dy 1 or -1: 2 t^2 + 2 b t + c = 0
        double b = fromX * dx + fromY * dy;
        double c = fromX * fromX + fromY * fromY - CIRCLE * CIRCLE;
        return (float) ((-b + Math.sqrt(b * b - 2 * c)) / 2);
    }

    private static float left(float step, int direction) {
        return direction == 0 ? 1 : direction < 0 ? step : LAST - step;
    }

    /** The least way between two arrows; those of one icon never cross, so it starts or ends at an end of one of them. */
    private static float between(Arrow a, Arrow b) {
        return Math.min(Math.min(a.distance(b.fromX, b.fromY), a.distance(b.toX, b.toY)),
                Math.min(b.distance(a.fromX, a.fromY), b.distance(a.toX, a.toY)));
    }

    /**
     * How far from an arrow of an icon at rest a touch still means it: half of the way to the nearest of the other arrows, so
     * that no two margins lie over each other.
     */
    static float margin(int column, int row, int[] direction, float gap) {
        Arrow arrow = arrow(column, row, direction[0], direction[1], gap);
        float least = Float.MAX_VALUE;
        for (int[] other : DIRECTIONS) {
            Arrow neighbour = arrow(column, row, other[0], other[1], gap);
            if (other != direction && neighbour.strength > 0) least = Math.min(least, between(arrow, neighbour));
        }
        return least / 2;
    }

    /**
     * The direction a touch at this point means: the arrow in whose margin it lies, else the way from the icon's place to the
     * field it is in; null in the icon's own field. A touch past an edge of the square counts for the field at that edge.
     */
    static int[] touched(int column, int row, float x, float y, float gap) {
        for (int[] direction : DIRECTIONS) {
            Arrow arrow = arrow(column, row, direction[0], direction[1], gap);
            if (arrow.strength > 0 && arrow.distance(x, y) < margin(column, row, direction, gap)) return direction;
        }
        int dx = Integer.signum(field(x) - column), dy = Integer.signum(field(y) - row);
        return dx == 0 && dy == 0 ? null : new int[]{dx, dy};
    }

    private static int field(float along) {
        return Math.max(0, Math.min(2, (int) Math.floor(along * 3)));
    }
}

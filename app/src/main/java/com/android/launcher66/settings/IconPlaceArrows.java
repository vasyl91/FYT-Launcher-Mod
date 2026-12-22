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
 *       icon's middle, and move along the edges with it. The heads of the slanting ones lie on the circle inscribed in the
 *       square, always at its slanting points; with the icon in the middle all eight lie on the circle.</li>
 *   <li>The launcher's icon is round: an arrow starts at its edge, so with the icon in the middle all eight are as long.</li>
 *   <li>While the icon moves, its column and row are fractions, and an arrow fades with the way that is left.</li>
 * </ul>
 * All in shares of the square's side, from its top left corner. Pure Java, so that it has a test.
 */
final class IconPlaceArrows {

    /** The icon's side as a share of the square's. */
    static final float ICON = 0.5f;
    private static final float LAST = 2f;
    /** An arrow shorter than this fades. */
    private static final float SHORT = 0.04f;
    private static final float DIAGONAL = (float) (0.5 * Math.sqrt(0.5));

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
        float toX = slanting ? 0.5f + dx * DIAGONAL : dx == 0 ? x : dx < 0 ? 0 : 1;
        float toY = slanting ? 0.5f + dy * DIAGONAL : dy == 0 ? y : dy < 0 ? 0 : 1;
        float wayX = toX - x, wayY = toY - y;
        float length = (float) Math.hypot(wayX, wayY);
        // From the edge of the round icon and the gap; never past the head
        float start = Math.min(1, (ICON / 2 + gap) / length);
        // A moving icon can reach a slanting head before its place: the arrow is gone when it does
        strength = Math.min(strength, (1 - start) * length / SHORT);
        return new Arrow(x + wayX * start, y + wayY * start, toX, toY, strength);
    }

    private static float left(float step, int direction) {
        return direction == 0 ? 1 : direction < 0 ? step : LAST - step;
    }

    /**
     * The direction a touch at this point means: the nearest arrow no farther than {@code reach}, null for none. A touch
     * in the square of the icon means none.
     */
    static int[] touched(int column, int row, float x, float y, float gap, float reach) {
        float inside = ICON / 2;
        if (Math.abs(x - centre(column)) < inside && Math.abs(y - centre(row)) < inside) return null;
        int[] nearest = null;
        float least = reach;
        for (int[] direction : DIRECTIONS) {
            Arrow arrow = arrow(column, row, direction[0], direction[1], gap);
            if (arrow.strength <= 0) continue;
            float distance = arrow.distance(x, y);
            if (distance <= least) {
                least = distance;
                nearest = direction;
            }
        }
        return nearest;
    }
}

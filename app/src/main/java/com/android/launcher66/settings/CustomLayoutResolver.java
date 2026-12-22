package com.android.launcher66.settings;

import java.util.ArrayList;
import java.util.List;

/**
 * Works out the layout actually used for the PiPs and widgets of one screen, from the rectangles
 * the user drew and the bars.
 *
 * <p>Step 1, on every screen: two user rectangles that <b>overlap</b> (share an area, {@link RectOverlap}; a common
 * edge or corner is no overlap, the rectangles stay as drawn) are fitted the way the bars fit an element. The one
 * that gives way (a widget gives way to a PiP, of two equals the later one) is
 * <ol>
 *   <li><b>moved</b> by the shortest way, in its own size, into free space: inside the room beside the bars, at least
 *       {@code gap} from every element that stays, and in no cell of the launcher database;</li>
 *   <li>when there is nowhere to go, <b>cut</b> to the largest part that keeps the gap to everything that stays, never
 *       below its minimum size;</li>
 *   <li>only if that is not possible <b>reset</b>, and the caller puts it into free space (first in its own size, then
 *       in the size of a reset, at last on the default position).</li>
 * </ol>
 *
 * <p>Step 2, on the screen with the bars. The order in which the bars are given way to:
 * <ol>
 *   <li>the element is <b>moved</b> into free space (up for the horizontal bar, left for the left
 *       bar), where free means no other element and no icon, folder or widget of the launcher
 *       database in the cells it would enter;</li>
 *   <li>what is still covered is <b>cut</b> (the edge at the bar), never below the minimum size;</li>
 *   <li>an element in the way is moved and cut in the same way, so it makes room - the bar's push
 *       travels through a chain of elements;</li>
 *   <li>only an element that cannot fit even then is <b>reset</b> - the caller puts it into free
 *       space.</li>
 * </ol>
 * A status bar shown again takes its room from the page as a bar does. Where no bar is at the bottom, the page's own
 * edge is then the limit of step 2 ({@link #pushedOffThePage}).
 *
 * The result is always computed from the user rectangles, never from an earlier result, so it
 * goes back to them when the bar shrinks or the vertical bar disappears, and the same input always
 * gives the same output. The statistics window is no part of it: it lies above everything and only the bars move it
 * (StatsBarFit).
 *
 * <p>Pure Java (no Android imports) so it is unit-tested on the JVM. Coordinates are the ones the
 * creator saves: the box the widgets live in, without the vertical bar and the status bar.
 */
public final class CustomLayoutResolver {

    /** No bar on this axis. */
    public static final int NO_LIMIT = Integer.MAX_VALUE;

    private static final int LEFT = 0;
    private static final int TOP = 1;
    private static final int RIGHT = 2;
    private static final int BOTTOM = 3;

    private CustomLayoutResolver() {
    }

    /** One PiP or widget. {@code left..bottom} is the user rectangle. */
    public static final class Element {
        public final String key;
        public final int left;
        public final int top;
        public final int right;
        public final int bottom;
        public final int minWidth;
        public final int minHeight;
        /** PiP: a reset restarts its app, so it wins against a widget. */
        public final boolean pip;
        /** Never set (fresh start): always reset. */
        public final boolean empty;

        public Element(String key, int left, int top, int right, int bottom, int minWidth, int minHeight,
                       boolean pip, boolean empty) {
            this.key = key;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.minWidth = minWidth;
            this.minHeight = minHeight;
            this.pip = pip;
            this.empty = empty;
        }
    }

    /** What the screen offers. */
    public static final class Env {
        /** Layout margin; elements keep at least {@code max(margin, 1)} between them. */
        public int margin = 5;
        /**
         * Vertical bar: the right edge may not pass {@code maxRight}. An element is affected when its
         * right edge is beyond {@code rightTrigger}.
         */
        public int maxRight = NO_LIMIT;
        public int rightTrigger = NO_LIMIT;
        /** Horizontal bar, the same for the bottom edge. */
        public int maxBottom = NO_LIMIT;
        public int bottomTrigger = NO_LIMIT;
        /**
         * Horizontal bar at the top: no element may start above {@code minTop}. One that does is moved
         * down by the difference (its size is kept), cut at the bottom if that is not enough room, and
         * reset only when it cannot be cut to its minimum.
         */
        public int minTop = Integer.MIN_VALUE;
        /** The lowest bottom edge the moved elements may reach when {@link #minTop} is set. */
        public int minTopBottomLimit = NO_LIMIT;
        /** The room beside the bars on this screen, for moving an overlapping element; null: it is cut, not moved. */
        public Bounds bounds;
        /** The cell grid and the occupied cells ([column][row]) of this screen; null: do not move. */
        public GridGeometry grid;
        public boolean[][] occupied;
        /** Width CellLayout adds to x on this screen (vertical bar on page 0). */
        public int verticalBarOffset;

        int gap() {
            return Math.max(margin, 1);
        }

        boolean canMove() {
            return grid != null && occupied != null && grid.isUsable();
        }
    }

    public static final class Result {
        /** {left, top, right, bottom} per element, in the order given. Meaningless where reset. */
        public final int[][] rects;
        public final boolean[] reset;
        /** Elements whose rectangle was cut because it overlapped another one (step 1). */
        public final boolean[] cut;
        /** Elements that were moved (by the shortest way, in their size) because they overlapped another one (step 1). */
        public final boolean[] moved;
        /** Index of the element an element gave way to in step 1, or -1. */
        public final int[] conflictWith;

        Result(int[][] rects, boolean[] reset, boolean[] cut, boolean[] moved, int[] conflictWith) {
            this.rects = rects;
            this.reset = reset;
            this.cut = cut;
            this.moved = moved;
            this.conflictWith = conflictWith;
        }
    }

    /**
     * Whether a status bar shown again explains why an element ends below the page: at least one does, and none by
     * more than {@code room}. A page of the other orientation is another matter, its rectangles stay as they are.
     *
     * @param pageHeight the height of the page with the status bar shown, px
     * @param room       the most the status bar can have taken from it, px
     */
    static boolean pushedOffThePage(List<Element> elements, int pageHeight, int room) {
        boolean pushed = false;
        for (Element e : elements) {
            if (e.empty || e.bottom <= pageHeight) continue;
            if (e.bottom > pageHeight + room) return false;
            pushed = true;
        }
        return pushed;
    }

    /**
     * @param elements in the order of Helpers.RECTANGLE_KEYS (ties are decided by it)
     */
    public static Result resolve(List<Element> elements, Env env) {
        int n = elements.size();
        int[][] r = new int[n][];
        boolean[] reset = new boolean[n];
        for (int i = 0; i < n; i++) {
            Element e = elements.get(i);
            r[i] = new int[] {e.left, e.top, e.right, e.bottom};
            reset[i] = e.empty;
        }

        boolean[] cut = new boolean[n];
        boolean[] moved = new boolean[n];
        int[] conflictWith = new int[n];
        java.util.Arrays.fill(conflictWith, -1);
        moveBelowTopBar(elements, r, reset, env);
        fitOverlapping(elements, r, reset, cut, moved, conflictWith, env);
        resolveAxis(elements, r, reset, env, false);
        resolveAxis(elements, r, reset, env, true);
        return new Result(r, reset, cut, moved, conflictWith);
    }

    // ---------------------------------------------------------------- step 0: the bar at the top

    private static void moveBelowTopBar(List<Element> els, int[][] r, boolean[] reset, Env env) {
        if (env.minTop == Integer.MIN_VALUE) return;
        for (int i = 0; i < r.length; i++) {
            Element el = els.get(i);
            if (reset[i] || r[i][TOP] >= env.minTop) continue;
            int shift = env.minTop - r[i][TOP];
            int bottom = r[i][BOTTOM] + shift;
            int limit = env.minTopBottomLimit;
            if (bottom > limit) {
                bottom = limit;       // cut at the bottom, the top corner stays below the bar
            }
            if (bottom - env.minTop < el.minHeight || bottom <= env.minTop) {
                reset[i] = true;
                continue;
            }
            r[i][TOP] = env.minTop;
            r[i][BOTTOM] = bottom;
        }
    }

    // ---------------------------------------------------------------- step 1: user rectangles

    /**
     * Two user rectangles that overlap: the one that gives way is moved by the shortest way, or cut to the room beside
     * the other, or reset when it cannot be cut, never both of them. The elements are taken PiPs first (resetting a PiP
     * restarts its app), of two equals the earlier one wins, and each is compared with what has been kept before it - so
     * the moved or cut one is judged by the rectangle it ends up with. Rectangles that only touch stay as drawn.
     */
    private static void fitOverlapping(List<Element> els, int[][] r, boolean[] reset, boolean[] cut, boolean[] moved,
                                       int[] conflictWith, Env env) {
        final int n = els.size();
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        java.util.Arrays.sort(order, (a, b) -> els.get(a).pip != els.get(b).pip
                ? (els.get(a).pip ? -1 : 1) : Integer.compare(a, b));

        List<Integer> kept = new ArrayList<>();
        for (int e : order) {
            if (reset[e]) continue;
            int first = -1;
            for (int k : kept) {
                if (overlaps(r[e], r[k])) {
                    first = k;
                    break;
                }
            }
            if (first < 0) {
                kept.add(e);
                continue;
            }
            conflictWith[e] = first;
            List<int[]> obstacles = keptRects(r, kept);
            int[] shifted = moveAway(r[e], obstacles, env);
            if (shifted != null) {
                r[e] = shifted;
                moved[e] = true;
                kept.add(e);
                continue;
            }
            int[] fitted = cutAway(els.get(e), r[e], obstacles, env.gap());
            if (fitted != null) {
                r[e] = fitted;
                cut[e] = true;
                kept.add(e);
            } else {
                reset[e] = true;
            }
        }
    }

    /**
     * The nearest free place for a rectangle of the same size: inside the room beside the bars, {@code gap} from the
     * obstacles and in no occupied cell ({@link #fits}). The candidates are the corners the reset uses (the margins, the
     * obstacles' edges moved by the gap, the lines of the cell grid), the place just beside each obstacle on its four
     * sides and the rectangle's own column and row, so that a move along one axis is found. The nearest is the one
     * with the smallest |dx| + |dy|; a tie goes to the move along x alone, then the smaller y, then the smaller x.
     *
     * @return {left, top, right, bottom}, or null when there is nowhere (or no room is known)
     */
    static int[] moveAway(int[] rect, List<int[]> obstacles, Env env) {
        Bounds bounds = env.bounds;
        if (bounds == null) {
            return null;
        }
        final int width = rect[RIGHT] - rect[LEFT];
        final int height = rect[BOTTOM] - rect[TOP];
        final int[] size = {width, height};
        final int gap = env.gap();
        java.util.TreeSet<Integer> xs = new java.util.TreeSet<>();
        java.util.TreeSet<Integer> ys = new java.util.TreeSet<>();
        for (int[] at : candidates(obstacles, env, bounds)) {
            xs.add(at[0]);
            ys.add(at[1]);
        }
        xs.add(rect[LEFT]);
        ys.add(rect[TOP]);
        for (int[] o : obstacles) {
            xs.add(o[LEFT] - gap - width);
            ys.add(o[TOP] - gap - height);
        }
        int[] best = null;
        long bestDistance = Long.MAX_VALUE;
        for (int y : ys) {
            for (int x : xs) {
                if (!fits(x, y, size, obstacles, env, bounds)) continue;
                long distance = (long) Math.abs(x - rect[LEFT]) + Math.abs(y - rect[TOP]);
                boolean better = best == null || distance < bestDistance;
                if (!better && distance == bestDistance) {
                    // the move along x alone first, then the smaller y, then the smaller x
                    boolean alongX = y == rect[TOP];
                    boolean bestAlongX = best[TOP] == rect[TOP];
                    if (alongX != bestAlongX) {
                        better = alongX;
                    } else if (y != best[TOP]) {
                        better = y < best[TOP];
                    } else {
                        better = x < best[LEFT];
                    }
                }
                if (better) {
                    bestDistance = distance;
                    best = new int[] {x, y, x + width, y + height};
                }
            }
        }
        return best;
    }

    private static List<int[]> keptRects(int[][] r, List<Integer> kept) {
        List<int[]> rects = new ArrayList<>();
        for (int k : kept) rects.add(r[k]);
        return rects;
    }

    /**
     * The largest part of {@code rect} that keeps {@code gap} to every obstacle and is not smaller
     * than the minimum of the element, or null when there is none. The edges of the best part are
     * either edges of the rectangle or the obstacles' edges moved by the gap, so trying every
     * combination of them is enough (there are at most nine elements). A tie goes to the smaller
     * left edge, then the smaller top edge.
     */
    static int[] cutAway(Element el, int[] rect, List<int[]> obstacles, int gap) {
        java.util.TreeSet<Integer> lefts = new java.util.TreeSet<>();
        java.util.TreeSet<Integer> rights = new java.util.TreeSet<>();
        java.util.TreeSet<Integer> tops = new java.util.TreeSet<>();
        java.util.TreeSet<Integer> bottoms = new java.util.TreeSet<>();
        lefts.add(rect[LEFT]);
        rights.add(rect[RIGHT]);
        tops.add(rect[TOP]);
        bottoms.add(rect[BOTTOM]);
        for (int[] o : obstacles) {
            lefts.add(o[RIGHT] + gap);
            rights.add(o[LEFT] - gap);
            tops.add(o[BOTTOM] + gap);
            bottoms.add(o[TOP] - gap);
        }
        int minW = Math.min(el.minWidth, rect[RIGHT] - rect[LEFT]);
        int minH = Math.min(el.minHeight, rect[BOTTOM] - rect[TOP]);

        int[] best = null;
        long bestArea = -1;
        for (int l : lefts) {
            if (l < rect[LEFT] || l >= rect[RIGHT]) continue;
            for (int t : tops) {
                if (t < rect[TOP] || t >= rect[BOTTOM]) continue;
                for (int rr : rights) {
                    if (rr > rect[RIGHT] || rr - l < Math.max(minW, 1)) continue;
                    for (int b : bottoms) {
                        if (b > rect[BOTTOM] || b - t < Math.max(minH, 1)) continue;
                        if (!apartFromAll(l, t, rr, b, obstacles, gap)) continue;
                        long area = (long) (rr - l) * (b - t);
                        // the sets are walked in ascending order, so on a tie the first one found
                        // has the smaller left and then the smaller top edge
                        if (area > bestArea) {
                            bestArea = area;
                            best = new int[] {l, t, rr, b};
                        }
                    }
                }
            }
        }
        return best;
    }

    private static boolean apartFromAll(int l, int t, int r, int b, List<int[]> obstacles, int gap) {
        for (int[] o : obstacles) {
            boolean apart = r + gap <= o[LEFT] || o[RIGHT] + gap <= l
                    || b + gap <= o[TOP] || o[BOTTOM] + gap <= t;
            if (!apart) return false;
        }
        return true;
    }

    private static boolean overlaps(int[] a, int[] b) {
        return RectOverlap.overlaps(a[LEFT], a[TOP], a[RIGHT], a[BOTTOM], b[LEFT], b[TOP], b[RIGHT], b[BOTTOM]);
    }

    // ---------------------------------------------------------------- step 2: one axis

    /**
     * Moves, cuts and where needed resets along one axis. The vertical case: the horizontal bar pushes
     * up. The horizontal one is the same with x for y: the vertical bar pushes to the left in the
     * coordinates of the box (on the screen the element stays to the right of the bar).
     */
    private static void resolveAxis(List<Element> els, int[][] r, boolean[] reset, Env env, boolean vertical) {
        final int lo = vertical ? TOP : LEFT;
        final int hi = vertical ? BOTTOM : RIGHT;
        final int limit = vertical ? env.maxBottom : env.maxRight;
        final int trigger = vertical ? env.bottomTrigger : env.rightTrigger;
        if (limit == NO_LIMIT) return;

        final int n = els.size();
        final int gap = env.gap();
        final boolean canMove = env.canMove();

        // Feasibility: reset the element the bar pushes out, one at a time, until the rest fits.
        int[][] s;
        int[] keep;
        int[] min;
        while (true) {
            s = copy(r);
            keep = new int[n];
            min = new int[n];
            computeReach(els, s, reset, env, vertical, canMove, keep, min);
            int worst = -1;
            for (int i = 0; i < n; i++) {
                if (reset[i] || s[i][hi] <= trigger) continue;
                if (min[i] + minLength(els.get(i), s[i], vertical) <= limit) continue;
                if (worst < 0 || s[i][hi] >= s[worst][hi]) {
                    worst = i;
                }
            }
            if (worst < 0) break;
            reset[worst] = true;
        }

        // From the bar upwards: move, then cut, then the elements in the way do the same.
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        final int[][] start = s;
        java.util.Arrays.sort(order, (a, b) -> start[a][hi] != start[b][hi]
                ? Integer.compare(start[b][hi], start[a][hi]) : Integer.compare(b, a));

        int[] newLo = new int[n];
        int[] newHi = new int[n];
        for (int i = 0; i < n; i++) {
            newLo[i] = s[i][lo];
            newHi[i] = s[i][hi];
        }
        for (int e : order) {
            Element el = els.get(e);
            if (reset[e]) continue;

            int allowed = s[e][hi] > trigger ? limit : NO_LIMIT;
            for (int a = 0; a < n; a++) {
                if (reset[a] || !above(s, e, a, vertical)) continue;
                allowed = Math.min(allowed, newLo[a] - spacing(s, e, a, vertical, gap));
            }
            if (s[e][hi] <= allowed) continue;

            int length = s[e][hi] - s[e][lo];
            int minLen = minLength(el, s[e], vertical);
            int over = s[e][hi] - allowed;
            // 1. move as far as the room above allows
            int to = canMove ? Math.max(s[e][lo] - over, keep[e]) : s[e][lo];
            int end = to + length;
            // 2. cut what still reaches past, never below the minimum
            if (end > allowed) {
                end = to + Math.max(minLen, allowed - to);
            }
            // 3. at the minimum and still too low: move further, the ones above make room
            if (end > allowed) {
                to = allowed - minLen;
                end = allowed;
            }
            newLo[e] = to;
            newHi[e] = end;
        }
        for (int i = 0; i < n; i++) {
            if (reset[i]) continue;
            r[i][lo] = newLo[i];
            r[i][hi] = newHi[i];
        }
    }

    /**
     * For every element the highest position it can reach when the elements above it only get out
     * of the way ({@code keep}: they keep their size) and when they are cut to their minimum
     * ({@code min}). Elements are taken from the top, so the ones above are done first.
     */
    private static void computeReach(List<Element> els, int[][] s, boolean[] reset, Env env,
                                     boolean vertical, boolean canMove, int[] keep, int[] min) {
        final int lo = vertical ? TOP : LEFT;
        final int hi = vertical ? BOTTOM : RIGHT;
        final int n = els.size();
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        java.util.Arrays.sort(order, (a, b) -> s[a][lo] != s[b][lo]
                ? Integer.compare(s[a][lo], s[b][lo]) : Integer.compare(a, b));

        for (int e : order) {
            if (reset[e]) continue;
            Element el = els.get(e);
            if (!canMove) {
                keep[e] = s[e][lo];
                min[e] = s[e][lo];
                continue;
            }
            // A bar at the top is the page's edge there: an element pushed up from the bottom stops below it
            int edge = vertical && env.minTop != Integer.MIN_VALUE ? env.minTop : env.margin;
            int floor = Math.min(edge, s[e][lo]);
            int base = Math.max(floor, ceilingFromGrid(s[e], env, vertical));
            int k = base;
            int m = base;
            for (int b = 0; b < n; b++) {
                if (reset[b] || !above(s, b, e, vertical)) continue;
                int sp = spacing(s, b, e, vertical, env.gap());
                k = Math.max(k, keep[b] + (s[b][hi] - s[b][lo]) + sp);
                m = Math.max(m, min[b] + minLength(els.get(b), s[b], vertical) + sp);
            }
            keep[e] = Math.min(k, s[e][lo]);
            min[e] = Math.min(m, s[e][lo]);
        }
    }

    /**
     * Highest lo edge at which the element does not enter a cell of the database items above (or
     * to the left of) the cells it covers now. The cells it covers now are not an obstacle: the
     * launcher moves what is there for a custom element anyway.
     */
    private static int ceilingFromGrid(int[] rect, Env env, boolean vertical) {
        GridGeometry g = env.grid;
        boolean[][] occ = env.occupied;
        int off = env.verticalBarOffset;
        if (vertical) {
            int c0 = g.colOf(rect[LEFT] + off);
            int c1 = g.colOf(rect[RIGHT] - 1 + off);
            for (int row = g.rowOf(rect[TOP]) - 1; row >= 0; row--) {
                for (int c = c0; c <= c1; c++) {
                    if (occ[c][row]) return g.rowStart(row + 1);
                }
            }
        } else {
            int r0 = g.rowOf(rect[TOP]);
            int r1 = g.rowOf(rect[BOTTOM] - 1);
            for (int col = g.colOf(rect[LEFT] + off) - 1; col >= 0; col--) {
                for (int row = r0; row <= r1; row++) {
                    if (occ[col][row]) return g.colStart(col + 1) - off;
                }
            }
        }
        return Integer.MIN_VALUE;
    }

    /** {@code b} is in the way of a move of {@code a} along the axis: it lies before it and shares its band. */
    private static boolean above(int[][] s, int b, int a, boolean vertical) {
        if (a == b) return false;
        int lo = vertical ? TOP : LEFT;
        int hi = vertical ? BOTTOM : RIGHT;
        int olo = vertical ? LEFT : TOP;
        int ohi = vertical ? RIGHT : BOTTOM;
        return s[b][olo] < s[a][ohi] && s[a][olo] < s[b][ohi] && s[b][hi] <= s[a][lo];
    }

    /** The space kept between two elements; never more than they had to start with. */
    private static int spacing(int[][] s, int b, int a, boolean vertical, int gap) {
        int lo = vertical ? TOP : LEFT;
        int hi = vertical ? BOTTOM : RIGHT;
        return Math.min(gap, s[a][lo] - s[b][hi]);
    }

    /** Minimum length along the axis; an element drawn smaller than its minimum keeps its size. */
    private static int minLength(Element el, int[] rect, boolean vertical) {
        return vertical ? Math.min(el.minHeight, rect[BOTTOM] - rect[TOP])
                : Math.min(el.minWidth, rect[RIGHT] - rect[LEFT]);
    }

    private static int[][] copy(int[][] r) {
        int[][] c = new int[r.length][];
        for (int i = 0; i < r.length; i++) c[i] = r[i].clone();
        return c;
    }

    // ---------------------------------------------------------------- reset into free space

    /** The room an element may be put into on its screen. */
    public static final class Bounds {
        public final int minLeft;
        public final int minTop;
        public final int maxRight;
        public final int maxBottom;

        public Bounds(int minLeft, int minTop, int maxRight, int maxBottom) {
            this.minLeft = minLeft;
            this.minTop = minTop;
            this.maxRight = maxRight;
            this.maxBottom = maxBottom;
        }
    }

    /**
     * Where a reset element goes: the first free place, not the fixed default one. Free means
     * inside the bounds, at least {@code gap} from the {@code obstacles} (the elements that stay
     * and the ones reset before) and in no cell of the launcher database.
     *
     * <p>The size it had is tried first, then the size of a reset. For each size the old default
     * position comes first, then the corners that touch the margins or the obstacles (and the
     * lines of the cell grid, where an empty part of a page starts), top to bottom, left to right.
     * When the cell grid or the occupied cells are not known, the database items cannot be
     * checked and only the bounds and the obstacles count; when nothing is free the result is the
     * default too, in the size of a reset - the launcher
     * then moves the standard items away from it.
     *
     * @param currentSize {width, height} of the element before, or null (never set)
     * @param resetSize   {width, height} of a reset
     * @param defaultPos  {x, y} the fixed default
     * @param obstacles   {left, top, right, bottom} each
     * @return {x, y, width, height}
     */
    public static int[] placeReset(int[] currentSize, int[] resetSize, int[] defaultPos,
                                   List<int[]> obstacles, Env env, Bounds bounds) {
        int[] fallback = {defaultPos[0], defaultPos[1], resetSize[0], resetSize[1]};

        List<int[]> sizes = new ArrayList<>();
        if (currentSize != null) {
            // Drawn bigger than the room: as big as the room is, but never under the minimum of a reset
            sizes.add(new int[] {
                    Math.max(resetSize[0], Math.min(currentSize[0], bounds.maxRight - bounds.minLeft)),
                    Math.max(resetSize[1], Math.min(currentSize[1], bounds.maxBottom - bounds.minTop))});
        }
        sizes.add(resetSize);

        for (int[] size : sizes) {
            if (fits(defaultPos[0], defaultPos[1], size, obstacles, env, bounds)) {
                return new int[] {defaultPos[0], defaultPos[1], size[0], size[1]};
            }
            for (int[] at : candidates(obstacles, env, bounds)) {
                if (fits(at[0], at[1], size, obstacles, env, bounds)) {
                    return new int[] {at[0], at[1], size[0], size[1]};
                }
            }
        }
        return fallback;
    }

    /** Whether a result of {@link #placeReset} ({x, y, width, height}) is in free space, not just the fallback. */
    public static boolean isFreeAt(int[] placed, List<int[]> obstacles, Env env, Bounds bounds) {
        return fits(placed[0], placed[1], new int[] {placed[2], placed[3]}, obstacles, env, bounds);
    }

    private static boolean fits(int x, int y, int[] size, List<int[]> obstacles, Env env, Bounds b) {
        int right = x + size[0];
        int bottom = y + size[1];
        if (x < b.minLeft || y < b.minTop || right > b.maxRight || bottom > b.maxBottom) return false;
        int gap = env.gap();
        for (int[] o : obstacles) {
            boolean apart = right + gap <= o[LEFT] || o[RIGHT] + gap <= x
                    || bottom + gap <= o[TOP] || o[BOTTOM] + gap <= y;
            if (!apart) return false;
        }
        if (!env.canMove()) return true;
        int[] cells = env.grid.cellsOf(x, y, right, bottom, env.verticalBarOffset);
        for (int c = cells[0]; c <= cells[2]; c++) {
            for (int rw = cells[1]; rw <= cells[3]; rw++) {
                if (env.occupied[c][rw]) return false;
            }
        }
        return true;
    }

    private static List<int[]> candidates(List<int[]> obstacles, Env env, Bounds b) {
        java.util.TreeSet<Integer> xs = new java.util.TreeSet<>();
        java.util.TreeSet<Integer> ys = new java.util.TreeSet<>();
        int gap = env.gap();
        xs.add(b.minLeft);
        ys.add(b.minTop);
        for (int[] o : obstacles) {
            xs.add(o[RIGHT] + gap);
            ys.add(o[BOTTOM] + gap);
        }
        if (env.canMove()) {
            for (int c = 0; c < env.grid.countX; c++) {
                xs.add(env.grid.colStart(c) - env.verticalBarOffset);
            }
            for (int rw = 0; rw < env.grid.countY; rw++) {
                ys.add(env.grid.rowStart(rw));
            }
        }
        List<int[]> list = new ArrayList<>();
        for (int y : ys) {           // top to bottom
            for (int x : xs) {       // left to right
                list.add(new int[] {x, y});
            }
        }
        return list;
    }

    /** Indexes of the elements that were not reset, in order. */
    public static List<Integer> kept(Result result) {
        List<Integer> kept = new ArrayList<>();
        for (int i = 0; i < result.reset.length; i++) {
            if (!result.reset[i]) kept.add(i);
        }
        return kept;
    }
}

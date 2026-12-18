package com.android.launcher66;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;

/**
 * Coordinates are hundredths of a percent of each widget dimension. Shared edges are legal.
 * Only visible items participate in fitting, collision checks and the gaps between facing sides.
 * Hidden items keep their last rectangle so a check followed by an uncheck is reversible.
 */
public abstract class HomeWidgetLayout<Part extends Enum<Part>> {
    public static final int SIZE = 10000;
    private static final int MIN = 500;
    private final EnumMap<Part, Box> boxes;
    private final EnumSet<Part> visible;

    protected HomeWidgetLayout(Class<Part> type) {
        boxes = new EnumMap<>(type);
        visible = EnumSet.allOf(type);
    }

    public record Box(int left, int top, int right, int bottom) {
        int start(boolean x) { return x ? left : top; }
        int end(boolean x) { return x ? right : bottom; }
        int center(boolean x) { return (start(x) + end(x)) / 2; }
        Box slice(boolean x, int start, int end) {
            return x ? new Box(start, top, end, bottom) : new Box(left, start, right, end);
        }
        boolean intersects(Box b) {
            return left < b.right && top < b.bottom && right > b.left && bottom > b.top;
        }
    }

    /** Parse the entire draft before replacing any defaults. Overlap is legal during rotation. */
    protected final void restore(String value) {
        if (value == null) return;
        String[] fields = value.split(",");
        if (fields.length != 1 + visible.size() * 4) return;
        try {
            int mask = Integer.parseInt(fields[0]);
            if (mask <= 0 || mask >= (1 << visible.size())) return;
            EnumMap<Part, Box> parsed = new EnumMap<>(boxes);
            int i = 1;
            for (Part p : visible) {
                Box b = new Box(Integer.parseInt(fields[i++]), Integer.parseInt(fields[i++]),
                        Integer.parseInt(fields[i++]), Integer.parseInt(fields[i++]));
                if (b.left < 0 || b.top < 0 || b.right > SIZE || b.bottom > SIZE
                        || b.left >= b.right || b.top >= b.bottom) return;
                parsed.put(p, b);
            }
            boxes.putAll(parsed);
            visible.removeIf(p -> (mask & (1 << p.ordinal())) == 0);
        } catch (NumberFormatException ignored) {
            // Malformed import. Keep the widget's defaults.
        }
    }

    public static int px(int coordinate, int size) {
        return Math.round(coordinate * (float) size / SIZE);
    }

    public String encode() {
        int mask = 0;
        for (Part p : visible) mask |= 1 << p.ordinal();
        StringBuilder text = new StringBuilder().append(mask);
        for (Box b : boxes.values()) {
            text.append(',').append(b.left).append(',').append(b.top).append(',').append(b.right).append(',').append(b.bottom);
        }
        return text.toString();
    }

    public Box box(Part p) { return boxes.get(p); }
    public void place(Part p, Box b) { boxes.put(p, b); }
    public boolean shown(Part p) { return visible.contains(p); }
    public int count() { return visible.size(); }

    public void show(Part p, boolean on) {
        if (on) visible.add(p);
        else if (count() > 1) visible.remove(p);
    }

    public boolean overlaps(Part part) {
        for (Part other : visible) {
            if (part != other && box(part).intersects(box(other))) return true;
        }
        return false;
    }

    private static int percent(int value) {
        return 100 * Math.max(0, Math.min(8, value));
    }

    public static Box content(int outerX, int outerY) {
        return content(outerX, outerY, outerX, outerY);
    }

    public static Box content(int left, int top, int right, int bottom) {
        return new Box(percent(left), percent(top), SIZE - percent(right), SIZE - percent(bottom));
    }

    public boolean valid(int outerX, int outerY, int inner) {
        return valid(content(outerX, outerY), inner);
    }

    public boolean valid(Box area, int inner) {
        List<Box> gaps = gaps(inner);
        for (Part p : visible) {
            Box b = box(p);
            if (overlaps(p) || b.left < area.left || b.top < area.top
                    || b.right > area.right || b.bottom > area.bottom) return false;
            for (Box gap : gaps) if (b.intersects(gap)) return false;
        }
        return true;
    }

    /** Split the common projection where a third item obscures the two sides from each other. */
    public List<Box> gaps(int inner) {
        List<Box> result = new ArrayList<>();
        int half = percent(inner) / 2;
        if (half == 0 || count() < 2) return result;
        for (Part a : visible) {
            for (Part b : visible) {
                if (a == b) continue;
                facing(result, box(a), box(b), true, half);
                facing(result, box(a), box(b), false, half);
            }
        }
        // In a T layout the two collinear strips stop at the perpendicular gap. Join them
        // through that gap unless a third rectangle occupies the junction.
        int count = result.size();
        for (int i = 0; i < count; i++) {
            for (int k = 0; k < count; k++) {
                if (i == k) continue;
                bridge(result, result.get(i), result.get(k), true, half * 2);
                bridge(result, result.get(i), result.get(k), false, half * 2);
            }
        }
        return result;
    }

    private void bridge(List<Box> out, Box a, Box b, boolean x, int width) {
        if (a.start(x) != b.start(x) || a.end(x) != b.end(x) || a.end(x) - a.start(x) != width) return;
        int from = a.end(!x), to = b.start(!x);
        if (to <= from || to - from > width) return;
        Box junction = a.slice(!x, from, to);
        for (Part p : visible) if (junction.intersects(box(p))) return;
        out.add(junction);
    }

    private void facing(List<Box> out, Box a, Box b, boolean x, int half) {
        if (a.end(x) > b.start(x)) return;
        int from = Math.max(a.start(!x), b.start(!x));
        int to = Math.min(a.end(!x), b.end(!x));
        if (from >= to) return;
        int mid = (a.end(x) + b.start(x)) / 2;
        Box band = a.slice(x, mid - half, mid + half);
        List<Box> obstacles = new ArrayList<>();
        for (Part p : visible) obstacles.add(box(p));
        obstacles.sort(Comparator.comparingInt(c -> c.start(!x)));
        for (Box c : obstacles) {
            if (c == a || c == b || c.start(x) >= b.start(x) || c.end(x) <= a.end(x)) continue;
            if (c.start(!x) > from) out.add(band.slice(!x, from, Math.min(to, c.start(!x))));
            from = Math.max(from, c.end(!x));
        }
        if (from < to) out.add(band.slice(!x, from, to));
    }

    /** Preserve rows, columns and T layouts by splitting at the widest separation first.
     * Even when all items coincide, reserve enough room for every subsequent split. */
    public void fit(int outerX, int outerY, int inner) {
        fit(content(outerX, outerY), inner);
    }

    public void fit(Box area, int inner) {
        fit(new ArrayList<>(visible), area, percent(inner));
    }

    private void fit(List<Part> items, Box area, int gap) {
        if (items.size() == 1) {
            place(items.get(0), area);
            return;
        }
        int best = Integer.MIN_VALUE;
        boolean axis = true;
        int index = 1;
        int middle = 0;
        for (boolean x : new boolean[]{true, false}) {
            items.sort(Comparator.comparingInt(p -> box(p).center(x)));
            for (int i = 1; i < items.size(); i++) {
                int end = 0, start = SIZE;
                for (int k = 0; k < items.size(); k++) {
                    Box b = box(items.get(k));
                    if (k < i) end = Math.max(end, b.end(x));
                    else start = Math.min(start, b.start(x));
                }
                if (start - end > best) {
                    best = start - end;
                    axis = x;
                    index = i;
                    middle = (start + end) / 2;
                }
            }
        }
        boolean x = axis;
        items.sort(Comparator.comparingInt(p -> box(p).center(x)));
        int low = area.start(x), high = area.end(x);
        int min = low + index * (MIN + gap) - gap / 2;
        int max = high - (items.size() - index) * (MIN + gap) + gap / 2;
        int cut = Math.max(min, Math.min(max, middle));
        fit(items.subList(0, index), area.slice(x, low, cut - gap / 2), gap);
        fit(items.subList(index, items.size()), area.slice(x, cut + gap / 2, high), gap);
    }
}

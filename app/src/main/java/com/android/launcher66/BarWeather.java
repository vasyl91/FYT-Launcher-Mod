package com.android.launcher66;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * What the bar's weather widget shows, from top to bottom ("Bars: Weather widget", the owner, 2026-12-23), as the lines of
 * the date widget are ordered ({@link BarDate}).
 *
 * <p>The rules:
 * <ul>
 *   <li>Every element has its place in the order, a hidden one too, and at least one is shown.</li>
 *   <li>An element has a row of its own. The city and the temperature share one while they are neighbours in the order and
 *       "City and temperature in one line" is on; the one that comes first is on the left.</li>
 *   <li>The rows take {@link #FILLED} of the height, shared by their weights, and the rest is spread in equal gaps. A text
 *       that is fitted to its room has a somewhat higher row, at the cost of the others.</li>
 *   <li>The default order with nothing fitted is the layout the bar has without this class (custom_layout_two_user).</li>
 * </ul>
 */
public final class BarWeather {
    public enum Part {
        ICON("icon"), CONDITIONS("conditions"), CITY("city"), TEMPERATURE("temperature");

        private final String id;

        Part(String id) {
            this.id = id;
        }
    }

    /** A row of the widget: its elements from left to right, its top and its height as shares of the widget's height. */
    record Row(List<Part> parts, float top, float height) {
    }

    static final float FILLED = 0.9f;
    static final float ICON_WEIGHT = 0.4f;
    static final float TEXT_WEIGHT = 0.25f;
    static final float FITTED_WEIGHT = 0.3f;
    /** The city's share of the width of the row it has with the temperature. */
    static final float CITY_WIDTH = 0.7f;

    private final List<Part> order = new ArrayList<>();
    private final EnumSet<Part> checked = EnumSet.noneOf(Part.class);

    /** A minus marks a hidden element. An empty or damaged selection shows everything. */
    public BarWeather(String stored) {
        if (stored != null) {
            for (String token : stored.split(",")) {
                for (Part part : Part.values()) {
                    if (order.contains(part)) continue;
                    if (token.equals(part.id)) {
                        order.add(part);
                        checked.add(part);
                    } else if (token.equals("-" + part.id)) {
                        order.add(part);
                    }
                }
            }
        }
        boolean none = checked.isEmpty();
        for (Part part : Part.values()) {
            if (!order.contains(part)) {
                order.add(part);
                checked.add(part);
            }
        }
        if (none) Collections.addAll(checked, Part.values());
    }

    public boolean shown(Part part) {
        return checked.contains(part);
    }

    public boolean canToggle(Part part) {
        return !shown(part) || checked.size() > 1;
    }

    public boolean setShown(Part part, boolean show) {
        if (show) return checked.add(part);
        return canToggle(part) && checked.remove(part);
    }

    public List<Part> parts(boolean visible) {
        List<Part> result = new ArrayList<>();
        for (Part part : order) {
            if (shown(part) == visible) result.add(part);
        }
        return result;
    }

    /** The positions are those of the shown elements; the hidden ones keep their places. */
    public void moveShown(int from, int to) {
        List<Part> active = parts(true);
        active.add(to, active.remove(from));
        int next = 0;
        for (int i = 0; i < order.size(); i++) {
            if (shown(order.get(i))) order.set(i, active.get(next++));
        }
    }

    public String encode() {
        List<String> parts = new ArrayList<>();
        for (Part part : order) parts.add(shown(part) ? part.id : "-" + part.id);
        return String.join(",", parts);
    }

    /** @param together "City and temperature in one line" */
    List<Row> rows(boolean together, Set<Part> fitted) {
        List<List<Part>> lines = new ArrayList<>();
        for (Part part : parts(true)) {
            List<Part> last = lines.isEmpty() ? null : lines.get(lines.size() - 1);
            if (together && last != null && last.size() == 1 && share(part) && share(last.get(0))) last.add(part);
            else lines.add(new ArrayList<>(List.of(part)));
        }
        float weights = 0f;
        for (List<Part> line : lines) weights += weight(line, fitted);
        float gap = (1f - FILLED) / (lines.size() + 1);
        float top = gap;
        List<Row> rows = new ArrayList<>();
        for (List<Part> line : lines) {
            float height = FILLED * weight(line, fitted) / weights;
            rows.add(new Row(line, top, height));
            top += height + gap;
        }
        return rows;
    }

    private static boolean share(Part part) {
        return part == Part.CITY || part == Part.TEMPERATURE;
    }

    private static float weight(List<Part> line, Set<Part> fitted) {
        if (line.contains(Part.ICON)) return ICON_WEIGHT;
        return Collections.disjoint(line, fitted) ? TEXT_WEIGHT : FITTED_WEIGHT;
    }

    /** The width of an element as a share of its row's. */
    static float width(Row row, Part part) {
        if (row.parts().size() == 1) return 1f;
        return part == Part.CITY ? CITY_WIDTH : 1f - CITY_WIDTH;
    }
}

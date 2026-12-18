package com.android.launcher66;

import com.android.launcher66.settings.Keys;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

/** The widget's top-to-bottom order, including the places reserved for hidden lines. */
public final class BarDate {
    public enum Part {
        DATE("date", Keys.BAR_DATE_FORMAT, "MM-dd", "dd.MM", "dd/MM", "MM/dd", "dd-MM",
                "dd.MM.yyyy", "dd/MM/yyyy", "MM/dd/yyyy", "dd-MM-yyyy", "yyyy-MM-dd",
                "yyyy/MM/dd", "yyyy.MM.dd", "yyyy - MM - dd", "MM月dd日", "d MMM", "d MMMM yyyy"),
        WEEKDAY("weekday", Keys.BAR_WEEKDAY_FORMAT, "EEE", "EEEE"),
        TIME("time", Keys.BAR_TIME_FORMAT, "HH:mm", "H:mm", "hh:mm a", "h:mm a", "HH:mm:ss", "hh:mm:ss a");

        private final String id;
        public final String formatKey;
        public final List<String> patterns;

        Part(String id, String formatKey, String... patterns) {
            this.id = id;
            this.formatKey = formatKey;
            this.patterns = Collections.unmodifiableList(Arrays.asList(patterns));
        }

        /** Only known patterns may reach a formatter, including after a settings import. */
        public String pattern(String stored) {
            return patterns.contains(stored) ? stored : patterns.get(0);
        }
    }

    private final List<Part> order = new ArrayList<>();
    private final EnumSet<Part> checked = EnumSet.noneOf(Part.class);

    /** A minus marks a hidden line. An empty or damaged selection must never leave the widget blank. */
    public BarDate(String stored) {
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
        for (Part part : Part.values()) {
            if (!order.contains(part)) order.add(part);
        }
        if (checked.isEmpty()) {
            checked.add(Part.DATE);
            checked.add(Part.WEEKDAY);
        }
    }

    public List<Part> order() {
        return Collections.unmodifiableList(order);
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

    /** Drag positions refer to the active list. Leave hidden slots intact for re-enabling. */
    public void moveShown(int from, int to) {
        List<Part> active = parts(true);
        active.add(to, active.remove(from));
        int next = 0;
        for (int i = 0; i < order.size(); i++) {
            if (shown(order.get(i))) order.set(i, active.get(next++));
        }
    }

    public String encode() {
        List<String> lines = new ArrayList<>();
        for (Part part : order) {
            lines.add(shown(part) ? part.id : "-" + part.id);
        }
        return String.join(",", lines);
    }
}

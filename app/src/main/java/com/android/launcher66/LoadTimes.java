package com.android.launcher66;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * The time each step of one load of the model took, for its log line. On the A55 the workspace took 2.5-7.2 s and the
 * app list about 14 s after an unlock (December 2026), and the log did not say where: the loader's own timings are
 * logged only on eng and userdebug builds (LauncherModel.DEBUG_LOADERS). This measures without new reads or binder
 * calls: only the clock.
 *
 * <p>Two kinds of entries, in the order they first come: a step ({@link #mark}) takes the time since the step before
 * it; a sum ({@link #add}) adds up a part of many items, such as a check per row, and moves no step.
 *
 * <p>Plain Java; one load's thread only.
 */
final class LoadTimes {

    private final LongSupplier clock;
    private final Map<String, Long> entries = new LinkedHashMap<>();
    private long last;

    LoadTimes(LongSupplier clock) {
        this.clock = clock;
        this.last = clock.getAsLong();
    }

    /** The time since the last step (or the start) is this step's; a step that comes again adds to it. */
    void mark(String step) {
        long now = clock.getAsLong();
        entries.merge(step, now - last, Long::sum);
        last = now;
    }

    /** The clock now, as the start of a part that {@link #add} sums. */
    long now() {
        return clock.getAsLong();
    }

    /** Adds the time since {@code since} to the sum of this name; the steps are not moved. */
    void add(String sum, long since) {
        entries.merge(sum, clock.getAsLong() - since, Long::sum);
    }

    /** A time measured elsewhere, as an entry of its own. */
    void put(String name, long ms) {
        entries.merge(name, ms, Long::sum);
    }

    /** "name ms" for every entry, in order, as {@code "favorites 120, query 40, verdict 2100"}; empty for none. */
    String summary() {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, Long> entry : entries.entrySet()) {
            if (text.length() > 0) {
                text.append(", ");
            }
            text.append(entry.getKey()).append(' ').append(entry.getValue());
        }
        return text.toString();
    }
}

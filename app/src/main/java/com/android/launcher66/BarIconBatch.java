package com.android.launcher66;

import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Both bars ask on the main thread, one worker drains the requests. Keep each component
 * until its result reaches the UI, including the time spent reading the bar rows.
 */
final class BarIconBatch {
    record Icon(String packageName, String className) {}

    record Refresh(boolean bottom, boolean left) {}

    private final Set<Icon> requested = new LinkedHashSet<>();
    private final ArrayDeque<Icon> pending = new ArrayDeque<>();
    private boolean bottom;
    private boolean left;

    /** Only the first request needs to schedule a worker. */
    synchronized boolean request(Icon icon, boolean vertical) {
        if (vertical) left = true;
        else bottom = true;
        if (!requested.add(icon)) return false;
        pending.addLast(icon);
        return requested.size() == 1;
    }

    synchronized Icon next() {
        return pending.pollFirst();
    }

    /** Package changes invalidate even a result currently on its way back to the main thread. */
    synchronized void invalidate() {
        pending.clear();
        pending.addAll(requested);
    }

    /** Null means more work arrived since the worker saw an empty queue. */
    synchronized Refresh finish() {
        if (!pending.isEmpty()) return null;
        Refresh refresh = new Refresh(bottom, left);
        reset();
        return refresh;
    }

    synchronized void reset() {
        requested.clear();
        pending.clear();
        bottom = left = false;
    }
}

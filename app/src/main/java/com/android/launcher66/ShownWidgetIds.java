package com.android.launcher66;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The ids of the widgets the launcher shows: those its host made a view for and has not deleted, in the order the
 * views were made. The launcher's own list, not the system's (AppWidgetHost.getAppWidgetIds()), which lists only the
 * widgets that the host's id owns (WidgetHostId). Rules:
 * <ul>
 *   <li>A view made again for the same widget (a page bound again) keeps one entry.</li>
 *   <li>A widget deleted, or all of them when the host clears its views, leaves the list.</li>
 *   <li>Thread safe: views are made on the main thread, widgets deleted on worker threads, and the list read by
 *       WidgetBootRefresh's thread.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class ShownWidgetIds {

    private final Set<Integer> mIds = new LinkedHashSet<>();

    synchronized void shown(int appWidgetId) {
        mIds.add(appWidgetId);
    }

    synchronized void deleted(int appWidgetId) {
        mIds.remove(appWidgetId);
    }

    synchronized void clear() {
        mIds.clear();
    }

    synchronized int[] toArray() {
        return mIds.stream().mapToInt(Integer::intValue).toArray();
    }
}

package com.android.launcher66;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The active notifications of each app, as the item menu and the notifications dialog show them (round 35).
 *
 * <p>The rules:
 * <ul>
 *   <li>The menu shows notifications counted by the badge and active progress notifications. Each progress notification
 *   omitted by the badge adds one to the menu count. Group summaries are excluded.</li>
 *   <li>The newest first, by the time each was posted; two of the same time by their keys, so the order holds.</li>
 *   <li>What is cancelled with some notifications ({@link #keysToCancel}): those of them that can be swiped away, and the
 *   summary of a group none of whose other members stays, as the system's panel clears a group with its last member.</li>
 *   <li>A snapshot is made by {@link BadgeModel} on its thread and only read after that; it lives in memory only.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class AppNotifications {

    static final AppNotifications EMPTY = new AppNotifications(Collections.<String, List<Row>>emptyMap());

    /** A progress notification can carry a bar, or just a status supplied by the app. */
    record Progress(int max, int value, boolean indeterminate) {
        static final Progress TEXT_ONLY = new Progress(0, 0, false);

        boolean hasBar() {
            return indeterminate || max > 0;
        }
    }

    /** One active notification. */
    static final class Row {
        final String key;
        final String packageName;
        final long postTime;
        /** The group it is in (the system's key of the group), null when it is in none. */
        final String group;
        /** Whether the user may swipe it away (not ongoing, no "no clear" flag). */
        final boolean clearable;
        final BadgeCounts.Entry entry;
        final NotificationText text;
        final Progress progress;

        Row(String key, String packageName, long postTime, String group, boolean clearable, BadgeCounts.Entry entry,
                NotificationText text) {
            this(key, packageName, postTime, group, clearable, entry, text, null);
        }

        Row(String key, String packageName, long postTime, String group, boolean clearable, BadgeCounts.Entry entry,
                NotificationText text, Progress progress) {
            this.key = key;
            this.packageName = packageName;
            this.postTime = postTime;
            this.group = group;
            this.clearable = clearable;
            this.entry = entry;
            this.text = text == null ? NotificationText.EMPTY : text;
            this.progress = progress;
        }

        /** Whether the menu and the dialog show it. */
        boolean shown() {
            return key != null && !entry.groupSummary && (progress != null || BadgeCounts.countOf(entry) > 0);
        }
    }

    /** Every notification of each app, summaries included, the newest first. */
    private final Map<String, List<Row>> mByPackage;

    private AppNotifications(Map<String, List<Row>> byPackage) {
        mByPackage = byPackage;
    }

    static AppNotifications of(List<Row> rows) {
        Map<String, List<Row>> byPackage = new HashMap<>();
        for (Row row : rows) {
            if (row == null || row.packageName == null || row.key == null) {
                continue;
            }
            List<Row> list = byPackage.get(row.packageName);
            if (list == null) {
                list = new ArrayList<>();
                byPackage.put(row.packageName, list);
            }
            list.add(row);
        }
        for (List<Row> list : byPackage.values()) {
            Collections.sort(list, (a, b) -> {
                if (a.postTime != b.postTime) {
                    return a.postTime > b.postTime ? -1 : 1;
                }
                return a.key.compareTo(b.key);
            });
        }
        return byPackage.isEmpty() ? EMPTY : new AppNotifications(byPackage);
    }

    boolean isEmpty() {
        return mByPackage.isEmpty();
    }

    /** The app's notifications the menu and the dialog show, the newest first. */
    List<Row> shown(String packageName) {
        List<Row> all = packageName == null ? null : mByPackage.get(packageName);
        if (all == null) {
            return Collections.emptyList();
        }
        List<Row> shown = new ArrayList<>();
        for (Row row : all) {
            if (row.shown()) {
                shown.add(row);
            }
        }
        return shown;
    }

    /** At most {@code max} of the newest notifications of the app. */
    List<Row> previews(String packageName, int max) {
        List<Row> shown = shown(packageName);
        return shown.size() <= max ? shown : new ArrayList<>(shown.subList(0, max));
    }

    /** The notification count in this app's menu. */
    int count(String packageName) {
        int sum = 0;
        for (Row row : shown(packageName)) {
            sum += Math.max(1, BadgeCounts.countOf(row.entry));
        }
        return sum;
    }

    /** The notification count in a folder's menu. */
    int count(Collection<String> packageNames) {
        int sum = 0;
        for (String pkg : packageNames) {
            sum += count(pkg);
        }
        return sum;
    }

    /** At most {@code max} of the newest notifications of all these apps together. */
    List<Row> previews(Collection<String> packageNames, int max) {
        List<Row> all = new ArrayList<>();
        for (String pkg : packageNames) {
            all.addAll(previews(pkg, max));   // no app can have more than max in the top max
        }
        Collections.sort(all, (a, b) -> {
            if (a.postTime != b.postTime) {
                return a.postTime > b.postTime ? -1 : 1;
            }
            return a.key.compareTo(b.key);
        });
        return all.size() <= max ? all : new ArrayList<>(all.subList(0, max));
    }

    /** The package among these that has a shown notification with this key, or null. */
    String packageOfShown(Collection<String> packageNames, String key) {
        for (String pkg : packageNames) {
            if (hasShown(pkg, key)) {
                return pkg;
            }
        }
        return null;
    }

    /**
     * The newest shown notification of each of these apps (none for an app without one), the newest first, two of the
     * same time by their keys.
     */
    List<Row> newestPerApp(Collection<String> packageNames) {
        List<Row> newest = new ArrayList<>();
        for (String pkg : packageNames) {
            List<Row> shown = shown(pkg);
            if (!shown.isEmpty()) {
                newest.add(shown.get(0));   // the list is already the newest first
            }
        }
        Collections.sort(newest, (a, b) -> {
            if (a.postTime != b.postTime) {
                return a.postTime > b.postTime ? -1 : 1;
            }
            return a.key.compareTo(b.key);
        });
        return newest;
    }

    /**
     * What to cancel when the user dismisses these notifications of the app: those of them that can be swiped away, and
     * the summary (if it can be swiped away) of each of their groups that would have no other member left.
     */
    Set<String> keysToCancel(String packageName, Collection<String> keys) {
        Set<String> cancel = new LinkedHashSet<>();
        List<Row> all = packageName == null ? null : mByPackage.get(packageName);
        if (all == null || keys == null) {
            return cancel;
        }
        Set<String> groups = new HashSet<>();
        for (Row row : all) {
            if (keys.contains(row.key) && row.clearable && !row.entry.groupSummary) {
                cancel.add(row.key);
                if (row.group != null) {
                    groups.add(row.group);
                }
            }
        }
        if (groups.isEmpty()) {
            return cancel;
        }
        // A DownloadProvider group can have members displayed under different requesting apps.
        List<Row> summaries = new ArrayList<>();
        for (List<Row> rows : mByPackage.values()) {
            for (Row row : rows) {
                if (!groups.contains(row.group)) {
                    continue;
                }
                if (row.entry.groupSummary && row.clearable) {
                    summaries.add(row);
                } else if (!row.entry.groupSummary && !cancel.contains(row.key)) {
                    groups.remove(row.group);
                }
            }
        }
        for (Row summary : summaries) {
            if (groups.contains(summary.group)) {
                cancel.add(summary.key);
            }
        }
        return cancel;
    }

    /** Whether the app has a notification with this key that is shown. */
    boolean hasShown(String packageName, String key) {
        for (Row row : shown(packageName)) {
            if (row.key.equals(key)) {
                return true;
            }
        }
        return false;
    }
}

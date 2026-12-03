package com.android.launcher66;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The notifications the user dismissed in the notifications dialog that the system has not yet taken away (round 35).
 *
 * <p>The rule: a dismissed notification leaves the list at once and does not come back from a snapshot read before the
 * system removed it. A key is forgotten as soon as a snapshot no longer has it (the removal is confirmed), so an app that
 * posts the same notification again shows it again. Pure Java, so that it has a test. Main thread.
 */
final class DismissedKeys {

    private final Set<String> mKeys = new HashSet<>();

    void add(Collection<String> keys) {
        mKeys.addAll(keys);
    }

    /** The rows without the dismissed ones; a dismissed key these rows no longer have is forgotten. */
    List<AppNotifications.Row> filter(List<AppNotifications.Row> rows) {
        Set<String> present = new HashSet<>();
        for (AppNotifications.Row row : rows) {
            present.add(row.key);
        }
        mKeys.retainAll(present);
        List<AppNotifications.Row> kept = new ArrayList<>(rows.size());
        for (AppNotifications.Row row : rows) {
            if (!mKeys.contains(row.key)) {
                kept.add(row);
            }
        }
        return kept;
    }

    boolean isEmpty() {
        return mKeys.isEmpty();
    }
}

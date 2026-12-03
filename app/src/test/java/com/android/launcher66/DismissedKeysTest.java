package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

class DismissedKeysTest {

    private static AppNotifications.Row row(String key) {
        return new AppNotifications.Row(key, "p", 1, null, true,
                new BadgeCounts.Entry("p", 1, false, false, false, true), NotificationText.EMPTY);
    }

    private static List<String> keys(List<AppNotifications.Row> rows) {
        List<String> keys = new ArrayList<>();
        for (AppNotifications.Row r : rows) {
            keys.add(r.key);
        }
        return keys;
    }

    @Test
    void aDismissedNotificationDoesNotComeBackFromAnOldReading() {
        DismissedKeys dismissed = new DismissedKeys();
        dismissed.add(Collections.singletonList("a"));
        assertEquals(Collections.singletonList("b"), keys(dismissed.filter(Arrays.asList(row("a"), row("b")))));
        assertEquals(Collections.singletonList("b"), keys(dismissed.filter(Arrays.asList(row("a"), row("b")))));
    }

    @Test
    void aRemovalConfirmedIsForgottenSoTheSameNotificationPostedAgainShows() {
        DismissedKeys dismissed = new DismissedKeys();
        dismissed.add(Collections.singletonList("a"));
        assertEquals(Collections.singletonList("b"), keys(dismissed.filter(Collections.singletonList(row("b")))));
        assertTrue(dismissed.isEmpty());
        assertEquals(Arrays.asList("a", "b"), keys(dismissed.filter(Arrays.asList(row("a"), row("b")))));
    }
}

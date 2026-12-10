package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class AppNotificationsTest {

    private static AppNotifications.Row row(String key, String pkg, long time, int number) {
        return new AppNotifications.Row(key, pkg, time, null, true,
                new BadgeCounts.Entry(pkg, number, false, false, false, true), NotificationText.EMPTY);
    }

    private static AppNotifications.Row grouped(String key, String pkg, long time, String group, boolean summary,
            boolean clearable) {
        return new AppNotifications.Row(key, pkg, time, group, clearable,
                new BadgeCounts.Entry(pkg, 0, summary, false, false, true), NotificationText.EMPTY);
    }

    private static List<String> keys(List<AppNotifications.Row> rows) {
        List<String> keys = new ArrayList<>();
        for (AppNotifications.Row r : rows) {
            keys.add(r.key);
        }
        return keys;
    }

    @Test
    void theRowsAreTheNotificationsTheBadgeCountsAndItsNumberIsTheBadgesNumber() {
        List<AppNotifications.Row> rows = Arrays.asList(
                row("m1", "mail", 10, 3),
                row("m2", "mail", 20, 0),
                grouped("ms", "mail", 30, "g", true, true),
                new AppNotifications.Row("m3", "mail", 40, null, false,
                        new BadgeCounts.Entry("mail", 1, false, true, false, true), NotificationText.EMPTY),
                new AppNotifications.Row("m4", "mail", 50, null, true,
                        new BadgeCounts.Entry("mail", 1, false, false, false, false), NotificationText.EMPTY),
                row("c1", "chat", 5, 1));
        AppNotifications notes = AppNotifications.of(rows);
        assertEquals(Arrays.asList("m2", "m1"), keys(notes.shown("mail")));
        List<BadgeCounts.Entry> entries = new ArrayList<>();
        for (AppNotifications.Row r : rows) {
            entries.add(r.entry);
        }
        Map<String, Integer> badges = BadgeCounts.count(entries);
        assertEquals((int) badges.get("mail"), notes.count("mail"));
        assertEquals(4, notes.count("mail"));
        assertEquals(1, notes.count("chat"));
        assertEquals(0, notes.count("music"));
        assertTrue(notes.shown("music").isEmpty());
        assertTrue(notes.shown(null).isEmpty());
    }

    @Test
    void thePreviewsAreTheTwoNewestAndTheNumberStaysWhole() {
        AppNotifications notes = AppNotifications.of(Arrays.asList(
                row("a", "p", 100, 1), row("b", "p", 300, 1), row("c", "p", 200, 1)));
        assertEquals(Arrays.asList("b", "c"), keys(notes.previews("p", 2)));
        assertEquals(3, notes.count("p"));
        assertEquals(Arrays.asList("b", "c", "a"), keys(notes.shown("p")));
        assertEquals(Collections.singletonList("b"), keys(notes.previews("p", 1)));
    }

    @Test
    void twoOfTheSameTimeKeepTheOrderOfTheirKeys() {
        AppNotifications notes = AppNotifications.of(Arrays.asList(row("z", "p", 7, 1), row("a", "p", 7, 1)));
        assertEquals(Arrays.asList("a", "z"), keys(notes.shown("p")));
    }

    @Test
    void theSummaryGoesWithTheLastMemberOfItsGroup() {
        AppNotifications notes = AppNotifications.of(Arrays.asList(
                grouped("s", "p", 1, "g", true, true),
                grouped("a", "p", 2, "g", false, true),
                grouped("b", "p", 3, "g", false, true),
                grouped("x", "p", 4, null, false, true)));
        assertEquals(new HashSet<>(Collections.singletonList("a")),
                notes.keysToCancel("p", Collections.singletonList("a")));
        assertEquals(new HashSet<>(Arrays.asList("a", "b", "s")), notes.keysToCancel("p", Arrays.asList("a", "b")));
        assertEquals(new HashSet<>(Arrays.asList("a", "b", "s", "x")),
                notes.keysToCancel("p", Arrays.asList("a", "b", "x")));
    }

    @Test
    void aProviderGroupSummaryStaysWhileAnotherAppsDownloadIsActive() {
        AppNotifications notes = AppNotifications.of(Arrays.asList(
                grouped("summary", "provider", 1, "provider-group", true, true),
                grouped("finished", "provider", 2, "provider-group", false, true),
                grouped("download", "requester", 3, "provider-group", false, false)));
        assertEquals(Collections.singleton("finished"), notes.keysToCancel("provider", Collections.singleton("finished")));
    }

    @Test
    void whatCannotBeSwipedAwayIsNotCancelledAndKeepsItsGroup() {
        AppNotifications notes = AppNotifications.of(Arrays.asList(
                grouped("s", "p", 1, "g", true, true),
                grouped("a", "p", 2, "g", false, true),
                grouped("fixed", "p", 3, "g", false, false)));
        assertEquals(new HashSet<>(Collections.singletonList("a")),
                notes.keysToCancel("p", Arrays.asList("a", "fixed")));
        assertTrue(notes.keysToCancel("other", Collections.singletonList("a")).isEmpty());
    }

    @Test
    void aSnapshotWithoutRowsIsEmpty() {
        assertTrue(AppNotifications.of(Collections.<AppNotifications.Row>emptyList()).isEmpty());
        assertFalse(AppNotifications.of(Collections.singletonList(row("a", "p", 1, 1))).isEmpty());
        assertTrue(AppNotifications.of(Collections.singletonList(row("a", "p", 1, 1))).hasShown("p", "a"));
        assertFalse(AppNotifications.of(Collections.singletonList(row("a", "p", 1, 1))).hasShown("p", "b"));
    }

    @Test
    void severalAppsHaveTheSumOfTheirNumbersAndTheNewestTogether() {
        AppNotifications notes = AppNotifications.of(Arrays.asList(
                row("a1", "a", 100, 1), row("a2", "a", 300, 1),
                row("b1", "b", 200, 1), row("b2", "b", 250, 1)));
        List<String> apps = Arrays.asList("a", "b", "none");
        assertEquals(4, notes.count(apps));
        assertEquals(0, notes.count(Collections.<String>emptyList()));
        assertEquals(Arrays.asList("a2", "b2"), keys(notes.previews(apps, 2)));
        assertEquals(Arrays.asList("a2", "b2", "b1", "a1"), keys(notes.previews(apps, 10)));
    }

    @Test
    void theNewestOfEachAppIsOneForEveryAppThatHasOne() {
        AppNotifications notes = AppNotifications.of(Arrays.asList(
                row("a1", "a", 100, 1), row("a2", "a", 300, 1), row("b1", "b", 200, 1),
                // a notification the badge does not count is no notification of the app
                new AppNotifications.Row("z1", "z", 999, null, true,
                        new BadgeCounts.Entry("z", 1, false, false, false, false), NotificationText.EMPTY)));
        assertEquals(Arrays.asList("a2", "b1"), keys(notes.newestPerApp(Arrays.asList("a", "b", "z", "none"))));
        assertTrue(notes.newestPerApp(Collections.<String>emptyList()).isEmpty());
    }

    @Test
    void theNewestOfEachAppKeepTheOrderOfTheirKeysAtTheSameTime() {
        AppNotifications notes = AppNotifications.of(Arrays.asList(row("z", "a", 7, 1), row("m", "b", 7, 1)));
        assertEquals(Arrays.asList("m", "z"), keys(notes.newestPerApp(Arrays.asList("a", "b"))));
    }

    @Test
    void theAppOfAShownNotificationIsFoundByItsKey() {
        AppNotifications notes = AppNotifications.of(Arrays.asList(row("a1", "a", 1, 1), row("b1", "b", 2, 1)));
        List<String> apps = Arrays.asList("a", "b");
        assertEquals("b", notes.packageOfShown(apps, "b1"));
        assertEquals("a", notes.packageOfShown(apps, "a1"));
        assertEquals(null, notes.packageOfShown(apps, "missing"));
        assertEquals(null, notes.packageOfShown(Collections.<String>emptyList(), "a1"));
    }
}

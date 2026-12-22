package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.content.Context;
import android.os.Process;
import android.service.notification.StatusBarNotification;
import android.view.ViewGroup;
import android.widget.ProgressBar;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class NotificationProgressTest {
    private final Context context = RuntimeEnvironment.getApplication();

    private Notification.Builder transfer() {
        return new Notification.Builder(context, "transfers").setContentTitle("map.zip").setOngoing(true);
    }

    private AppNotifications.Row row(String publisher, String tag, Notification.Builder builder) {
        Notification n = builder.build();
        StatusBarNotification sbn = new StatusBarNotification(publisher, publisher, 7, tag, Process.myUid(),
                0, 0, n, Process.myUserHandle(), 1000L);
        BadgeCounts.Entry entry = new BadgeCounts.Entry(publisher, n.number,
                (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0, (n.flags & Notification.FLAG_ONGOING_EVENT) != 0,
                (n.flags & Notification.FLAG_FOREGROUND_SERVICE) != 0, false);
        return NotificationExtras.row(sbn, entry);
    }

    private ProgressBar menuBar(AppNotifications.Row row) {
        ViewGroup view = (ViewGroup) ItemMenuContent.notificationRow(context, row, 16f, "Maps", null, v -> {});
        return (ProgressBar) view.getChildAt(view.getChildCount() - 1);
    }

    @Test
    public void anOngoingTransferFollowsThePostedProgressAndLeavesWhenWithdrawn() {
        Notification.Builder builder = transfer();
        AppNotifications.Row waiting = row("maps", null, builder.setProgress(0, 0, true));
        AppNotifications snapshot = AppNotifications.of(Collections.singletonList(waiting));
        assertEquals("the badge's number is the menu's", 1, BadgeCounts.countOf(waiting.entry));
        assertEquals(1, snapshot.count("maps"));
        assertTrue(menuBar(snapshot.previews("maps", 2).get(0)).isIndeterminate());
        assertTrue(snapshot.keysToCancel("maps", Collections.singleton(waiting.key)).isEmpty());

        for (int value : new int[]{0, 370, 1000}) {
            AppNotifications.Row updated = row("maps", null, builder.setProgress(1000, value, false));
            snapshot = AppNotifications.of(Collections.singletonList(updated));
            assertEquals(waiting.key, updated.key);
            assertEquals(1, snapshot.count("maps"));
            ProgressBar bar = menuBar(snapshot.newestPerApp(Arrays.asList("maps", "mail")).get(0));
            assertFalse(bar.isIndeterminate());
            assertEquals(1000, bar.getMax());
            assertEquals(value, bar.getProgress());
        }
        snapshot = AppNotifications.of(Collections.singletonList(row("maps", null, builder.setProgress(0, 0, false))));
        assertEquals(0, snapshot.count("maps"));
        assertFalse(AppNotifications.EMPTY.hasShown("maps", waiting.key));
    }

    @Test
    public void textOnlyProgressIsShownAndGroupSummariesAreSkipped() {
        Notification.Builder builder = transfer().setCategory(Notification.CATEGORY_PROGRESS);
        AppNotifications.Row status = row("maps", null, builder);
        assertTrue(status.shown());
        assertFalse(status.progress.hasBar());
        assertFalse(row("maps", null, builder.setGroup("downloads").setGroupSummary(true)).shown());
    }

    @Test
    public void activeAndQueuedSystemDownloadsBelongToTheRequestingApp() {
        String provider = "com.android.providers.downloads";
        Notification.Builder builder = transfer();
        for (String tag : Arrays.asList("1:com.example.maps", "2:com.example.maps")) {
            AppNotifications.Row download = row(provider, tag, builder);
            AppNotifications snapshot = AppNotifications.of(Collections.singletonList(download));
            assertTrue(snapshot.hasShown("com.example.maps", download.key));
            assertFalse(snapshot.hasShown(provider, download.key));
            assertEquals(1, (int) BadgeCounts.count(Collections.singletonList(download.entry)).get("com.example.maps"));
        }
        assertEquals(provider, row(provider, "3:27", builder).packageName);
        assertEquals("mail", row("mail", "1:com.example.maps", builder).packageName);
    }
}

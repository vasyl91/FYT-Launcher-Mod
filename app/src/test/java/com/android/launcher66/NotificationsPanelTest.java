package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The content of the notifications dialog (round 35): the app's name on top, every notification the badge counts, "Clear"
 * at the bottom, the empty state, a height the dialog keeps between half and 70 % of the safe area, a tap that asks to
 * open a notification and a swipe that takes away only one that can be cleared.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w1080dp-h2340dp-port-mdpi")
public class NotificationsPanelTest {

    /** What the panel asked of its dialog, in order. */
    private static final class Recorder implements NotificationsPanel.Listener {
        final List<String> calls = new ArrayList<>();

        @Override
        public void onClear() {
            calls.add("clear");
        }

        @Override
        public void onOpen(String key) {
            calls.add("open " + key);
        }

        @Override
        public void onSwiped(String key) {
            calls.add("swiped " + key);
        }
    }

    private static AppNotifications.Row note(String key, long time) {
        return note(key, time, true);
    }

    private static AppNotifications.Row note(String key, long time, boolean clearable) {
        return new AppNotifications.Row(key, "p.mail", time, null, clearable,
                new BadgeCounts.Entry("p.mail", 1, false, false, false, true),
                NotificationText.of(null, "Title " + key, "Text " + key, null, null, null, null));
    }

    private static List<AppNotifications.Row> notes(int n) {
        List<AppNotifications.Row> rows = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            rows.add(note("k" + i, 1000L * (n - i)));
        }
        return rows;
    }

    private static boolean bold(TextView text) {
        return text.getTypeface() == Typeface.DEFAULT_BOLD || text.getTypeface() != null && text.getTypeface().isBold();
    }

    @Test
    public void theNameOnTopEveryNotificationAndClear() {
        Context context = RuntimeEnvironment.getApplication();
        NotificationsPanel panel = new NotificationsPanel(context);
        panel.setTitle("Mail");
        panel.setRows(notes(3));
        assertEquals("Mail", panel.title().getText().toString());
        assertEquals(3, panel.list().getAdapter().getItemCount());
        assertEquals(View.GONE, panel.empty().getVisibility());
        assertEquals(context.getString(R.string.notifications_clear), panel.clear().getText().toString());
        assertTrue(panel.clear().isEnabled());
        assertTrue(bold(panel.title()));
        assertTrue(bold(panel.clear()));
        float label = ItemMenuContent.labelPx(context);
        float scale = ItemMenuContent.fontScale(context);
        assertEquals(label * 1.3f * scale, panel.title().getTextSize(), 0.01f);
        assertEquals(label * 1.3f * scale, panel.clear().getTextSize(), 0.01f);
    }

    @Test
    public void withoutNotificationsTheListSaysSoAndClearDoesNothing() {
        Context context = RuntimeEnvironment.getApplication();
        NotificationsPanel panel = new NotificationsPanel(context);
        Recorder recorder = new Recorder();
        panel.setListener(recorder);
        panel.setRows(Collections.<AppNotifications.Row>emptyList());
        assertEquals(View.VISIBLE, panel.empty().getVisibility());
        assertEquals(context.getString(R.string.notifications_none), panel.empty().getText().toString());
        assertFalse(panel.clear().isEnabled());
        panel.clear().performClick();
        assertTrue(recorder.calls.isEmpty());
        panel.setRows(notes(1));
        panel.clear().performClick();
        assertEquals(Collections.singletonList("clear"), recorder.calls);
    }

    @Test
    public void aNotificationThatCannotBeClearedDoesNotMoveAndStays() {
        NotificationsPanel panel = new NotificationsPanel(RuntimeEnvironment.getApplication());
        Recorder recorder = new Recorder();
        panel.setListener(recorder);
        List<AppNotifications.Row> rows = new ArrayList<>();
        rows.add(note("ongoing", 2000L, false));
        rows.add(note("mail", 1000L, true));
        panel.setRows(rows);

        assertEquals(0, panel.swipeDirs(0));
        assertFalse(panel.swipe(0));
        assertEquals(2, panel.rows().size());
        assertEquals(2, panel.list().getAdapter().getItemCount());
        assertTrue(recorder.calls.isEmpty());

        assertEquals(androidx.recyclerview.widget.ItemTouchHelper.RIGHT, panel.swipeDirs(1));
        assertTrue(panel.swipe(1));
        assertEquals(Collections.singletonList("swiped mail"), recorder.calls);
        assertEquals(1, panel.rows().size());
        assertEquals("ongoing", panel.rows().get(0).key);
        assertEquals(View.GONE, panel.empty().getVisibility());
        assertEquals(0, panel.swipeDirs(5));
        assertFalse(panel.swipe(-1));
    }

    @Test
    public void theLastNotificationSwipedAwayLeavesTheEmptyState() {
        NotificationsPanel panel = new NotificationsPanel(RuntimeEnvironment.getApplication());
        panel.setRows(notes(1));
        assertTrue(panel.swipe(0));
        assertTrue(panel.rows().isEmpty());
        assertEquals(View.VISIBLE, panel.empty().getVisibility());
        assertFalse(panel.clear().isEnabled());
    }

    @Test
    public void aTapAsksToOpenThatNotification() {
        NotificationsPanel panel = new NotificationsPanel(RuntimeEnvironment.getApplication());
        Recorder recorder = new Recorder();
        panel.setListener(recorder);
        panel.setRows(notes(3));
        panel.open(1);
        panel.open(7);
        assertEquals(Collections.singletonList("open k1"), recorder.calls);
        androidx.recyclerview.widget.RecyclerView.ViewHolder holder =
                panel.list().getAdapter().createViewHolder(panel.list(), 0);
        assertTrue("a notification can be tapped", holder.itemView.isClickable());
    }

    @Test
    public void theDialogsHeightStaysBetweenHalfAnd70PercentOfTheSafeArea() {
        Context context = RuntimeEnvironment.getApplication();
        ItemMenuSize.Dialog box = ItemMenuSize.dialog(1080, 2340, 0, 80, 1080, 2290);
        for (int n : new int[] {0, 1, 3, 40}) {
            NotificationsPanel panel = new NotificationsPanel(context);
            panel.setTitle("Mail");
            panel.setRows(notes(n));
            int height = box.height(panel.naturalHeight(box.width));
            assertTrue(n + " notifications: " + height, height >= box.minHeight && height <= box.maxHeight);
        }
        NotificationsPanel many = new NotificationsPanel(context);
        many.setRows(notes(40));
        assertEquals("forty do not fit: the list scrolls in the tallest dialog", box.maxHeight,
                box.height(many.naturalHeight(box.width)));
    }
}

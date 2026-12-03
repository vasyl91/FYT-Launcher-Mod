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
 * at the bottom, the empty state, and a height the dialog keeps between half and 70 % of the safe area.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w1080dp-h2340dp-port-mdpi")
public class NotificationsPanelTest {

    private static AppNotifications.Row note(String key, long time) {
        return new AppNotifications.Row(key, "p.mail", time, null, true,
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
        List<String> cleared = new ArrayList<>();
        panel.setListener(() -> cleared.add("clear"));
        panel.setRows(Collections.<AppNotifications.Row>emptyList());
        assertEquals(View.VISIBLE, panel.empty().getVisibility());
        assertEquals(context.getString(R.string.notifications_none), panel.empty().getText().toString());
        assertFalse(panel.clear().isEnabled());
        panel.clear().performClick();
        assertTrue(cleared.isEmpty());
        panel.setRows(notes(1));
        panel.clear().performClick();
        assertEquals(Collections.singletonList("clear"), cleared);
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

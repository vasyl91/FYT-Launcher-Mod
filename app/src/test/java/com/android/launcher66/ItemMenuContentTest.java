package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The rows of the item menu (round 35): one row for each action with its icon and its bold text, the actions parted by
 * lines across 90 % of the menu, the text at the size asked for and the icon a quarter larger.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w1080dp-h2340dp-port-mdpi")
public class ItemMenuContentTest {

    private static TextView textOf(View row) {
        ViewGroup group = (ViewGroup) row;
        return (TextView) group.getChildAt(1);
    }

    @Test
    public void aFolderHasOneRowRemove() {
        Context context = RuntimeEnvironment.getApplication();
        LinearLayout rows = ItemMenuContent.actions(context,
                Collections.singletonList(ItemMenuRows.Action.REMOVE), 39f, action -> { });
        assertEquals(1, rows.getChildCount());
        assertEquals(context.getString(R.string.item_menu_remove), textOf(rows.getChildAt(0)).getText().toString());
    }

    @Test
    public void anAppHasRemoveAndAppInfoInBoldParted() {
        Context context = RuntimeEnvironment.getApplication();
        List<ItemMenuRows.Action> taps = new ArrayList<>();
        LinearLayout rows = ItemMenuContent.actions(context,
                Arrays.asList(ItemMenuRows.Action.REMOVE, ItemMenuRows.Action.APP_INFO), 39f, taps::add);
        assertEquals(3, rows.getChildCount());
        assertTrue(rows.getChildAt(1) instanceof ItemMenuContent.Divider);
        assertEquals(0.9f, ((ItemMenuContent.Divider) rows.getChildAt(1)).share, 0.0001f);
        TextView remove = textOf(rows.getChildAt(0));
        TextView info = textOf(rows.getChildAt(2));
        assertEquals(context.getString(R.string.item_menu_app_info), info.getText().toString());
        for (TextView text : new TextView[] {remove, info}) {
            assertEquals(39f, text.getTextSize(), 0.01f);
            assertTrue(text.getTypeface() != null && text.getTypeface().isBold()
                    || text.getTypeface() == Typeface.DEFAULT_BOLD);
        }
        ImageView icon = (ImageView) ((ViewGroup) rows.getChildAt(0)).getChildAt(0);
        assertEquals(Math.round(39f * 1.25f), icon.getLayoutParams().width);
        rows.getChildAt(2).performClick();
        rows.getChildAt(0).performClick();
        assertEquals(Arrays.asList(ItemMenuRows.Action.APP_INFO, ItemMenuRows.Action.REMOVE), taps);
    }

    private static AppNotifications.Row note(String key, long time, String title, String text) {
        return new AppNotifications.Row(key, "p.mail", time, null, true,
                new BadgeCounts.Entry("p.mail", 1, false, false, false, true),
                NotificationText.of(null, title, text, null, null, null, null));
    }

    /**
     * Three notifications: the header has the badge's whole number, the two newest are shown, each under a line, and
     * the section starts with the thick line across the whole menu. Texts at the size asked for (115 %), bold.
     */
    @Test
    public void theSectionHasTheWholeNumberAndTheTwoNewest() {
        Context context = RuntimeEnvironment.getApplication();
        AppNotifications notes = AppNotifications.of(Arrays.asList(note("a", 1, "Old", "first"),
                note("b", 3, "New", "third"), note("c", 2, "", "")));
        LinearLayout rows = ItemMenuContent.actions(context,
                Collections.singletonList(ItemMenuRows.Action.REMOVE), 39f, action -> { });
        List<String> taps = new ArrayList<>();
        ItemMenuContent.addNotifications(rows, notes.count("p.mail"), notes.previews("p.mail", ItemMenuRows.PREVIEWS),
                34.5f, "Mail", taps::add);
        assertEquals(1 + 2 + 2 * 2, rows.getChildCount());
        ItemMenuContent.Divider thick = (ItemMenuContent.Divider) rows.getChildAt(1);
        assertEquals(1f, thick.share, 0.0001f);
        TextView header = (TextView) rows.getChildAt(2);
        assertEquals(ItemMenuContent.SECTION_HEADER, header.getTag());
        assertEquals(context.getString(R.string.item_menu_notifications, 3), header.getText().toString());
        assertEquals(34.5f, header.getTextSize(), 0.01f);
        assertEquals(0.9f, ((ItemMenuContent.Divider) rows.getChildAt(3)).share, 0.0001f);
        ViewGroup newest = (ViewGroup) rows.getChildAt(4);
        assertEquals("b", newest.getTag());
        assertEquals("New", ((TextView) newest.getChildAt(0)).getText().toString());
        assertEquals("third", ((TextView) newest.getChildAt(1)).getText().toString());
        for (int i = 0; i < newest.getChildCount(); i++) {
            TextView text = (TextView) newest.getChildAt(i);
            assertEquals(34.5f, text.getTextSize(), 0.01f);
            assertTrue(text.getTypeface() == Typeface.DEFAULT_BOLD || text.getTypeface().isBold());
        }
        // Neither a title nor a text: the item's name stands for it
        ViewGroup empty = (ViewGroup) rows.getChildAt(6);
        assertEquals("c", empty.getTag());
        assertEquals("Mail", ((TextView) empty.getChildAt(0)).getText().toString());
        empty.performClick();
        assertEquals(Collections.singletonList("c"), taps);
    }

    @Test
    public void theActionTextIs130PercentOfTheLabelTimesTheFontScale() {
        Context context = RuntimeEnvironment.getApplication();
        float label = ItemMenuContent.labelPx(context);
        assertTrue(label >= 12f);
        float scale = ItemMenuContent.fontScale(context);
        assertEquals(label * 1.3f * scale,
                ItemMenuSize.textPx(label, ItemMenuSize.ACTION_TEXT, scale), 0.01f);
    }
}

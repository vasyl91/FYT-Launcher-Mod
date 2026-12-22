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

    /** The user's size takes the texts, the icons and the margins with it, and leaves the lines of one dp. */
    @Test
    public void theUsersSizeScalesTheRowsAndNotTheLines() {
        Context context = RuntimeEnvironment.getApplication();
        android.content.SharedPreferences prefs =
                androidx.preference.PreferenceManager.getDefaultSharedPreferences(context);
        prefs.edit().clear().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true).commit();
        List<ItemMenuRows.Action> actions = Arrays.asList(ItemMenuRows.Action.REMOVE, ItemMenuRows.Action.APP_INFO);
        float standard = ItemMenuContent.menuTextPx(context, ItemMenuSize.ACTION_TEXT);
        assertEquals(ItemMenuSize.textPx(ItemMenuContent.labelPx(context), ItemMenuSize.ACTION_TEXT,
                ItemMenuContent.fontScale(context)), standard, 0.001f);
        LinearLayout before = ItemMenuContent.actions(context, actions, standard, action -> { });
        prefs.edit().putInt(PopupMenuSize.KEY, 150).commit();
        float large = ItemMenuContent.menuTextPx(context, ItemMenuSize.ACTION_TEXT);
        LinearLayout after = ItemMenuContent.actions(context, actions, large, action -> { });
        assertEquals(standard * 1.5f, large, 0.01f);
        ViewGroup small = (ViewGroup) before.getChildAt(0), big = (ViewGroup) after.getChildAt(0);
        assertEquals(small.getPaddingLeft() * 1.5f, big.getPaddingLeft(), 1f);
        assertEquals(small.getPaddingTop() * 1.5f, big.getPaddingTop(), 1f);
        assertEquals(small.getChildAt(0).getLayoutParams().width * 1.5f,
                big.getChildAt(0).getLayoutParams().width, 1f);
        assertEquals(before.getChildAt(1).getLayoutParams().height, after.getChildAt(1).getLayoutParams().height);
        assertEquals(ItemMenuContent.dp(context, 16f), small.getPaddingLeft());
        prefs.edit().clear().commit();
    }

    private static AppNotifications.Row note(String key, long time, String title, String text) {
        return new AppNotifications.Row(key, "p.mail", time, null, true,
                new BadgeCounts.Entry("p.mail", 1, false, false, false, true),
                NotificationText.of(null, title, text, null, null, null, null));
    }

    /**
     * Three notifications: the header has the badge's whole number, the two newest are shown, each under a line, in 
     * a folder, the title is prefixed with the app's name and a colon and the section starts with the thick line across 
     * the whole menu. Texts at the size asked for (115 %), bold.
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
                34.5f, "Mail", null, taps::add);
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

    private static AppNotifications.Row noteOf(String key, String pkg, long time, String title, String text) {
        return new AppNotifications.Row(key, pkg, time, null, true,
                new BadgeCounts.Entry(pkg, 1, false, false, false, true),
                NotificationText.of(null, title, text, null, null, null, null));
    }

    /**
     * A folder's rows: the app's name, a colon and the title on the first line, the text under it; a notification without
     * a title has the app's name alone; the newest app first.
     */
    @Test
    public void aFoldersRowsStartWithTheNameOfTheirApp() {
        Context context = RuntimeEnvironment.getApplication();
        AppNotifications notes = AppNotifications.of(Arrays.asList(
                noteOf("m", "p.mail", 3, "OpenAi", "New sign-in"),
                noteOf("c", "p.chat", 2, "", "hi")));
        LinearLayout rows = ItemMenuContent.actions(context,
                Collections.singletonList(ItemMenuRows.Action.REMOVE), 39f, action -> { });
        List<String> taps = new ArrayList<>();
        ItemMenuContent.AppNames names = pkg -> "p.mail".equals(pkg) ? "Gmail" : "Chat";
        ItemMenuContent.addNotifications(rows, 2, notes.newestPerApp(Arrays.asList("p.mail", "p.chat")),
                34.5f, "Folder", names, taps::add);
        assertEquals(1 + 2 + 2 * 2, rows.getChildCount());
        ViewGroup mail = (ViewGroup) rows.getChildAt(4);
        assertEquals("m", mail.getTag());
        assertEquals("Gmail: OpenAi", ((TextView) mail.getChildAt(0)).getText().toString());
        assertEquals("New sign-in", ((TextView) mail.getChildAt(1)).getText().toString());
        ViewGroup chat = (ViewGroup) rows.getChildAt(6);
        assertEquals("Chat", ((TextView) chat.getChildAt(0)).getText().toString());
        assertEquals("hi", ((TextView) chat.getChildAt(1)).getText().toString());
        chat.performClick();
        assertEquals(Collections.singletonList("c"), taps);
    }

    /** An app without a name leaves the row as it was: the folder's name stands for an empty notification. */
    @Test
    public void anAppWithoutANameLeavesTheRowAsItWas() {
        Context context = RuntimeEnvironment.getApplication();
        AppNotifications notes = AppNotifications.of(Collections.singletonList(noteOf("m", "p.mail", 1, "", "")));
        LinearLayout rows = ItemMenuContent.actions(context,
                Collections.singletonList(ItemMenuRows.Action.REMOVE), 39f, action -> { });
        ItemMenuContent.addNotifications(rows, 1, notes.newestPerApp(Collections.singletonList("p.mail")),
                34.5f, "Folder", pkg -> null, key -> { });
        ViewGroup row = (ViewGroup) rows.getChildAt(4);
        assertEquals("Folder", ((TextView) row.getChildAt(0)).getText().toString());
    }
}

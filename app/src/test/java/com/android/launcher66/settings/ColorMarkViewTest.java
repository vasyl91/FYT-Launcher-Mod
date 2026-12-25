package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.text.Layout;
import android.text.Spanned;
import android.view.View;
import android.widget.TextView;

import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.BackgroundChoice;
import com.android.launcher66.DrawerFolderLook;
import com.android.launcher66.FolderLook;
import com.android.launcher66.PopupAppearance;
import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.ThemeAccent;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** The mark of the colour at the end of the title of every row that sets one (ColorMark, the owner, 2026-12-25). */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w1080dp-h2340dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ColorMarkViewTest {
    private static final int CHOSEN = 0xff336699;

    private SharedPreferences prefs;
    private ActivityController<SettingsActivity> controller;

    @Before public void open() {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).commit();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
    }

    @After public void close() {
        controller.pause().stop().destroy();
    }

    private <T extends PreferenceFragmentCompat> T show(T page) {
        controller.get().getSupportFragmentManager().beginTransaction().replace(android.R.id.content, page).commitNow();
        ShadowLooper.idleMainLooper();
        return page;
    }

    private LayoutSettings page(String name) {
        LayoutSettings page = new LayoutSettings();
        page.setArguments(LayoutSettings.arguments(name));
        return show(page);
    }

    /** The title of the row as the list draws it. */
    private static TextView title(PreferenceFragmentCompat page, String key) {
        PreferenceGroupAdapter rows = (PreferenceGroupAdapter) page.getListView().getAdapter();
        int row = rows.getPreferenceAdapterPosition(key);
        assertTrue(key + " is a row of the page", row >= 0);
        PreferenceViewHolder holder = rows.onCreateViewHolder(page.getListView(), rows.getItemViewType(row));
        rows.onBindViewHolder(holder, row);
        return holder.itemView.findViewById(android.R.id.title);
    }

    private static void unhide(PreferenceFragmentCompat page, String key) {
        for (androidx.preference.Preference row = page.findPreference(key); row != null; row = row.getParent()) {
            row.setVisible(true);
        }
    }

    /** The colour of the mark at the end of a row's title, null without one. */
    static Integer mark(PreferenceFragmentCompat page, String key) {
        return mark(title(page, key));
    }

    private static Integer mark(TextView title) {
        if (!(title.getText() instanceof Spanned text)) return null;
        ColorMark[] marks = text.getSpans(0, text.length(), ColorMark.class);
        if (marks.length == 0) return null;
        assertEquals("one mark", 1, marks.length);
        assertEquals("at the end", text.length(), text.getSpanEnd(marks[0]));
        return marks[0].color;
    }

    @Test public void theRowsOfTheCreatorShowTheirColours() {
        prefs.edit().putInt(ThemeAccent.KEY, CHOSEN).putInt(Keys.WIDGETS_TINT_COLOR, CHOSEN + 1)
                .putInt(Keys.BAR_TINT_COLOR, CHOSEN + 2).putString("stats_color", "#112233").commit();
        String[][] backgrounds = {{Keys.WIDGETS_BACKGROUND, Keys.WIDGETS_SELECTED_BACKGROUND},
                {Keys.BAR_BACKGROUND, Keys.BAR_SELECTED_BACKGROUND},
                {Keys.VERTICAL_BAR_BACKGROUND, Keys.VERTICAL_BAR_SELECTED_BACKGROUND},
                {Keys.STATS_BACKGROUND, Keys.STATS_SELECTED_BACKGROUND}};
        SettingsFragmentSecond creator = new SettingsFragmentSecond();
        show(creator);
        // Some of them are hidden with what they belong to; that is not what is asked here
        for (String[] background : backgrounds) unhide(creator, background[0]);
        unhide(creator, Keys.COLOR_PICKER);
        ShadowLooper.idleMainLooper();
        for (String[] background : backgrounds) assertNull(background[0], mark(creator, background[0]));
        assertEquals(Integer.valueOf(CHOSEN), mark(creator, ThemeAccent.KEY));
        assertEquals(Integer.valueOf(CHOSEN + 1), mark(creator, Keys.WIDGETS_TINT));
        assertEquals(Integer.valueOf(CHOSEN + 2), mark(creator, Keys.BAR_TINT));
        assertEquals(Integer.valueOf(0xff112233), mark(creator, Keys.COLOR_PICKER));

        SharedPreferences.Editor edit = prefs.edit().remove(ThemeAccent.KEY).remove(Keys.WIDGETS_TINT_COLOR);
        for (int i = 0; i < backgrounds.length; i++) {
            edit.putString(backgrounds[i][1], BackgroundChoice.CUSTOM)
                    .putInt(BackgroundChoice.colorKey(backgrounds[i][1]), 0x80445566 + i);
        }
        edit.commit();
        for (int i = 0; i < backgrounds.length; i++) {
            assertEquals(backgrounds[i][0], Integer.valueOf(0x80445566 + i), mark(creator, backgrounds[i][0]));
        }
        assertEquals("the default one", Integer.valueOf(ThemeAccent.DEFAULT), mark(creator, ThemeAccent.KEY));
        assertEquals("the widgets' own", Integer.valueOf(Color.WHITE), mark(creator, Keys.WIDGETS_TINT));
        prefs.edit().remove(Keys.BAR_TINT_COLOR).commit();
        assertEquals("the bar's own", Integer.valueOf(Color.WHITE), mark(creator, Keys.BAR_TINT));
        prefs.edit().putString(Keys.WIDGETS_SELECTED_BACKGROUND, "bg_custom_2")
                .putString(Keys.STATS_SELECTED_BACKGROUND, BackgroundChoice.NONE).commit();
        assertNull("a picture is no colour", mark(creator, Keys.WIDGETS_BACKGROUND));
        assertNull("nor is no background", mark(creator, Keys.STATS_BACKGROUND));
    }

    @Test public void theOtherPagesShowTheirColoursToo() {
        assertEquals("white until one is chosen", Integer.valueOf(Color.WHITE),
                mark(page("home_icons"), Keys.WORKSPACE_TEXT_COLOR));
        prefs.edit().putInt(Keys.WORKSPACE_TEXT_COLOR, CHOSEN).putInt(Keys.ALL_APPS_TEXT_COLOR, CHOSEN + 1).commit();
        assertEquals(Integer.valueOf(CHOSEN), mark(page("home_icons"), Keys.WORKSPACE_TEXT_COLOR));
        assertEquals(Integer.valueOf(CHOSEN + 1), mark(page("drawer_icons"), Keys.ALL_APPS_TEXT_COLOR));

        assertEquals("the names of the icons", Integer.valueOf(CHOSEN), mark(page("home_folders"), FolderLook.TEXT_COLOR));
        prefs.edit().putInt(FolderLook.TEXT_COLOR, CHOSEN + 2).putInt(DrawerFolderLook.TEXT_COLOR, CHOSEN + 3)
                .putString(Keys.FOLDERS_SELECTED_BACKGROUND, BackgroundChoice.CUSTOM)
                .putInt(Keys.FOLDERS_CUSTOM_BACKGROUND_COLOR, CHOSEN + 4)
                .putString(Keys.DRAWER_FOLDERS_BACKGROUND, BackgroundChoice.CUSTOM)
                .putInt(BackgroundChoice.colorKey(Keys.DRAWER_FOLDERS_BACKGROUND), CHOSEN + 5).commit();
        LayoutSettings folders = page("home_folders");
        assertEquals(Integer.valueOf(CHOSEN + 2), mark(folders, FolderLook.TEXT_COLOR));
        assertEquals(Integer.valueOf(CHOSEN + 4), mark(folders, Keys.FOLDERS_BACKGROUND));
        DrawerFoldersFragment drawer = show(new DrawerFoldersFragment());
        assertEquals(Integer.valueOf(CHOSEN + 3), mark(drawer, DrawerFolderLook.TEXT_COLOR));
        assertEquals(Integer.valueOf(CHOSEN + 5), mark(drawer, Keys.DRAWER_FOLDERS_BACKGROUND));

        prefs.edit().putInt("popup_color", Color.WHITE).commit();
        LayoutSettings popup = page("popup_editor");
        assertEquals(Integer.valueOf(Color.WHITE), mark(popup, "popup_color"));
        assertEquals("the text that is read on it", Integer.valueOf(Color.BLACK), mark(popup, PopupAppearance.TEXT_COLOR));
    }

    @Test public void theMarkOfARowOnTheScreenFollowsTheColour() {
        LayoutSettings popup = page("popup_editor");
        androidx.recyclerview.widget.RecyclerView list = popup.getListView();
        list.setItemAnimator(null);
        layOut(list);
        PreferenceGroupAdapter rows = (PreferenceGroupAdapter) list.getAdapter();
        int row = rows.getPreferenceAdapterPosition(PopupAppearance.TEXT_COLOR);
        list.scrollToPosition(row);
        layOut(list);
        assertEquals(Integer.valueOf(Color.WHITE), shown(list, row));
        prefs.edit().putInt(PopupAppearance.TEXT_COLOR, CHOSEN).commit();
        ShadowLooper.idleMainLooper();
        layOut(list);
        assertEquals(Integer.valueOf(CHOSEN), shown(list, row));
        assertEquals("the title itself is as it was", "Text and icons",
                String.valueOf(popup.findPreference(PopupAppearance.TEXT_COLOR).getTitle()).substring(0, 14));
    }

    private static Integer shown(androidx.recyclerview.widget.RecyclerView list, int row) {
        androidx.recyclerview.widget.RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(row);
        assertNotNull(holder);
        return mark(holder.itemView.findViewById(android.R.id.title));
    }

    private static void layOut(View list) {
        list.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(4000, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, 1000, 4000);
        ShadowLooper.idleMainLooper();
    }

    @Test public void theMarkIsDrawnAfterTheLastWordAndNeverStartsALineAlone() {
        TextView title = new TextView(controller.get());
        title.setLayoutParams(new android.view.ViewGroup.LayoutParams(-2, -2));
        title.setTextSize(20);
        title.setTextColor(Color.WHITE);
        // From a width that holds the longest word with the mark; a narrower one has to break inside it
        int narrowest = (int) Math.ceil(title.getPaint().measureText("color") + title.getTextSize() * 1.5f) + 4;
        for (int width = narrowest; width < narrowest + 340; width += 7) {
            title.setText("Icon text color");
            int height = lines(title, width);
            ColorMark.show(title, Color.RED);
            lines(title, width);
            Layout layout = title.getLayout();
            int last = layout.getLineCount() - 1;
            String line = title.getText().subSequence(layout.getLineStart(last), layout.getLineEnd(last)).toString();
            assertTrue(width + ": \"" + line + "\"", line.contains("r"));
            if (layout.getLineCount() == 1) assertEquals("the row keeps its height", height, title.getMeasuredHeight());
        }
        int wide = narrowest + 340;
        lines(title, wide);
        title.layout(0, 0, title.getMeasuredWidth(), title.getMeasuredHeight());
        Bitmap drawn = Bitmap.createBitmap(wide, title.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        title.draw(new Canvas(drawn));
        int red = 0;
        int firstRed = Integer.MAX_VALUE;
        int lastWhite = 0;
        for (int x = 0; x < wide; x++) {
            for (int y = 0; y < drawn.getHeight(); y++) {
                int pixel = drawn.getPixel(x, y);
                if (pixel == Color.RED) {
                    red++;
                    firstRed = Math.min(firstRed, x);
                } else if (pixel == Color.WHITE && red == 0) {
                    lastWhite = x;
                }
            }
        }
        assertTrue("a filled circle", red > 100);
        assertFalse("after the text", firstRed <= lastWhite);
    }

    private static int lines(TextView title, int width) {
        title.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
        return title.getMeasuredHeight();
    }
}

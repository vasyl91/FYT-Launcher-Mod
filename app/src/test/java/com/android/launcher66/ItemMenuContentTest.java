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

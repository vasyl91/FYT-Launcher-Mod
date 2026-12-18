package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.BarDate.Part;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.time.Duration;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "en-w2000dp-h1200dp-land-mdpi")
public class BarDateFragmentViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private ActivityController<SettingsActivity> controller;
    private SharedPreferences prefs;
    private BarDateFragment screen;
    private RecyclerView list;
    private RecyclerView off;

    @Before
    public void open() {
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity activity = controller.get();
        prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).apply();
        openWidget();
    }

    private void openWidget() {
        screen = new BarDateFragment();
        controller.get().getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, screen).commitNow();
        list = screen.requireView().findViewById(R.id.bar_order_list);
        off = screen.requireView().findViewById(R.id.bar_order_disabled_list);
        idle();
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
    }

    @After
    public void close() {
        controller.pause().stop().destroy();
    }

    private View row(int position) {
        int count = list.getAdapter().getItemCount();
        RecyclerView.ViewHolder holder = position <= count
                ? list.findViewHolderForAdapterPosition(position - 1)
                : off.findViewHolderForAdapterPosition(position - count - 1);
        assertNotNull(holder);
        return holder.itemView;
    }

    private CheckBox check(int position) {
        return row(position).findViewById(R.id.bar_order_check);
    }

    @Test
    public void onlyTheScreenHeadingNamesTheBar() {
        TextView title = screen.requireView().findViewById(R.id.bar_order_title);
        assertEquals("Date and time widget (Bar)", title.getText().toString());
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        idle();
        SettingsFragmentSecond settings = (SettingsFragmentSecond) controller.get()
                .getSupportFragmentManager().findFragmentById(android.R.id.content);
        assertEquals("Date and time widget", settings.findPreference(Keys.BAR_DATE_WIDGET).getTitle());
    }

    @Test
    @Config(qualifiers = "pl-rPL-w1200dp-h800dp-land-mdpi")
    public void reopeningWithHiddenLinesKeepsTheirPlacesAndUsesTheLocalizedTitle() {
        prefs.edit().putString(Keys.BAR_DATE_LINES, "-time,weekday,-date").apply();
        openWidget();
        TextView title = screen.requireView().findViewById(R.id.bar_order_title);
        assertEquals("Widget daty i czasu (Pasek)", title.getText().toString());
        assertEquals(1, list.getAdapter().getItemCount());
        assertEquals(2, off.getAdapter().getItemCount());
        assertEquals(screen.getString(R.string.bar_time), check(2).getContentDescription());
        check(2).performClick();
        idle();
        assertEquals(screen.getString(R.string.bar_time), check(1).getContentDescription());
        assertEquals("time,weekday,-date", prefs.getString(Keys.BAR_DATE_LINES, null));
    }

    @Test
    public void formatsKeepTheirIndentAndEndWithASeparatorAboveRestore() {
        View root = screen.requireView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(4000, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1400, 4000);
        RecyclerView formats = screen.getListView();
        int[] lower = new int[2];
        int[] heading = new int[2];
        off.getLocationOnScreen(lower);
        formats.getLocationOnScreen(heading);
        assertEquals(heading[1], lower[1] + off.getHeight());
        View handle = row(1).findViewById(R.id.bar_order_handle);
        int[] box = new int[2];
        int[] order = new int[2];
        check(1).getLocationOnScreen(box);
        list.getLocationOnScreen(order);
        int inset = list.getWidth() - (box[0] - order[0]) - check(1).getWidth();
        assertEquals(inset, handle.getLeft(), 1);
        View line = root.findViewById(R.id.bar_order_divider);
        assertTrue(line.isShown());
        assertEquals(inset, line.getLeft(), 1);
        assertEquals(inset, list.getWidth() - line.getRight(), 1);
        assertTrue(line.getTop() > list.getBottom());
        assertEquals(16 * root.getResources().getDisplayMetrics().density, off.getTop() - line.getBottom(), 1);
        assertEquals(24 * handle.getResources().getDisplayMetrics().density,
                row(2).getTop() - row(1).getTop() - handle.getHeight(), 2);
        assertEquals(12, formats.getChildCount());
        assertEquals(inset, formats.getChildAt(0).getPaddingStart(), 1);
        int firstTitle = -1;
        for (int i = 1; i <= 3; i++) {
            View item = formats.getChildAt(i);
            int[] title = new int[2];
            int[] summary = new int[2];
            item.findViewById(android.R.id.title).getLocationOnScreen(title);
            item.findViewById(android.R.id.summary).getLocationOnScreen(summary);
            if (i == 1) firstTitle = title[0];
            assertEquals(firstTitle, title[0]);
            assertEquals(title[0], summary[0]);
            assertEquals(inset, title[0] - order[0], 1);
        }
        Preference separator = screen.getPreferenceScreen().getPreference(3);
        assertEquals(R.layout.preference_separator, separator.getLayoutResource());
        assertFalse(separator.isSelectable());
        View content = screen.requireView().findViewById(R.id.bar_date_content);
        View footer = screen.requireView().findViewById(R.id.bar_order_default);
        assertTrue(footer.isShown());
        int[] contentOrigin = new int[2];
        int[] lastOrigin = new int[2];
        content.getLocationOnScreen(contentOrigin);
        View divider = formats.getChildAt(11);
        divider.getLocationOnScreen(lastOrigin);
        assertEquals(contentOrigin[1] + content.getHeight(),
                lastOrigin[1] + divider.getHeight() + ((RecyclerView.LayoutParams) divider.getLayoutParams()).bottomMargin, 1);
        assertEquals(((View) content.getParent()).getHeight(), content.getHeight());

        root.measure(View.MeasureSpec.makeMeasureSpec(1400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1400, 720);
        assertTrue("the short screen scrolls", ((View) content.getParent()).canScrollVertically(1));
        assertTrue("restore stays in reach", ((View) footer.getParent()).getBottom() <= root.getHeight());
    }

    @Test
    public void restoreConfirmsAndResetsOnlyTheWidgetIncludingAllFormats() {
        dragSecondToTop();
        check(3).performClick();
        idle();
        check(1).performClick();
        idle();
        check(1).performClick();
        idle();
        for (Part part : Part.values()) {
            ListPreference pref = screen.findPreference(part.formatKey);
            pref.setValueIndex(1);
        }
        prefs.edit().putFloat(Keys.DATE_LAND_WIDTH, 0.14f).apply();
        View restore = screen.requireView().findViewById(R.id.bar_order_default);
        restore.performClick();
        idle();
        AlertDialog confirm = (AlertDialog) ShadowDialog.getLatestDialog();
        confirm.getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        idle();
        assertEquals("-weekday,-date,time", prefs.getString(Keys.BAR_DATE_LINES, null));
        assertFalse(check(1).isEnabled());
        assertEquals(screen.getString(R.string.bar_time), check(1).getContentDescription());
        for (Part part : Part.values()) {
            assertEquals(part.patterns.get(1), prefs.getString(part.formatKey, null));
        }
        restore.performClick();
        idle();
        confirm = (AlertDialog) ShadowDialog.getLatestDialog();
        confirm.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
        assertFalse(prefs.contains(Keys.BAR_DATE_LINES));
        assertEquals(screen.getString(R.string.bar_element_date), check(1).getContentDescription());
        assertTrue(check(1).isChecked());
        assertTrue(check(2).isChecked());
        assertFalse(check(3).isChecked());
        assertTrue(check(3).isEnabled());
        assertEquals(0.14f, prefs.getFloat(Keys.DATE_LAND_WIDTH, 0f), 0f);
        for (Part part : Part.values()) {
            assertFalse(prefs.contains(part.formatKey));
            ListPreference pref = screen.findPreference(part.formatKey);
            assertEquals(part.patterns.get(0), pref.getValue());
            assertEquals(pref.getEntries()[0], pref.getSummary());
            pref.setValueIndex(1);
            assertEquals(part.patterns.get(1), prefs.getString(part.formatKey, null));
        }
    }

    @Test
    public void onlyTheLastTickIsLockedAndAllThreeCanBeSelected() {
        assertEquals(View.GONE, row(1).findViewById(R.id.bar_order_color).getVisibility());
        assertTrue(check(1).isChecked());
        assertTrue(check(2).isChecked());
        assertFalse(check(3).isChecked());
        row(1).findViewById(R.id.bar_order_check_area).performClick();
        idle();
        assertEquals(1, list.getAdapter().getItemCount());
        assertEquals(2, off.getAdapter().getItemCount());
        assertEquals(screen.getString(R.string.bar_weekday), check(1).getContentDescription());
        assertFalse(check(1).isEnabled());
        assertEquals(screen.getString(R.string.bar_element_date), check(2).getContentDescription());
        assertFalse(check(2).isChecked());
        assertTrue(check(2).isEnabled());
        int grey = screen.requireContext().getColor(R.color.gray_medium);
        TextView name = row(2).findViewById(R.id.bar_order_name);
        assertEquals(grey, name.getCurrentTextColor());
        assertEquals(grey, check(2).getButtonTintList().getDefaultColor());
        assertEquals(0.38f, row(2).findViewById(R.id.bar_order_handle).getAlpha(), 0.001f);
        row(1).findViewById(R.id.bar_order_check_area).performClick();
        idle();
        assertTrue(check(1).isChecked());
        assertEquals("-date,weekday,-time", prefs.getString(Keys.BAR_DATE_LINES, null));
        check(3).performClick();
        idle();
        assertTrue(check(1).isEnabled());
        check(3).performClick();
        idle();
        assertEquals(View.GONE, off.getVisibility());
        assertEquals(screen.getString(R.string.bar_element_date), check(1).getContentDescription());
        assertEquals(1f, row(1).findViewById(R.id.bar_order_handle).getAlpha(), 0f);
        assertEquals("date,weekday,time", prefs.getString(Keys.BAR_DATE_LINES, null));
    }

    @Test
    public void draggingAcrossAHiddenLinePreservesItsSlotWhenCheckedAgain() {
        check(3).performClick();
        idle();
        check(2).performClick();
        idle();
        assertEquals(screen.getString(R.string.bar_time), check(2).getContentDescription());
        assertEquals(screen.getString(R.string.bar_weekday), check(3).getContentDescription());
        dragSecondToTop();
        assertEquals("time,-weekday,date", prefs.getString(Keys.BAR_DATE_LINES, null));
        check(3).performClick();
        idle();
        assertEquals("time,weekday,date", prefs.getString(Keys.BAR_DATE_LINES, null));
        assertEquals(screen.getString(R.string.bar_weekday), check(2).getContentDescription());
    }

    @Test
    public void draggingTheHandleReordersLinesAndKeepsTheirTicks() {
        dragSecondToTop();
        assertEquals("weekday,date,-time", prefs.getString(Keys.BAR_DATE_LINES, null));
        assertEquals(screen.getString(R.string.bar_weekday), check(1).getContentDescription());
    }

    private void dragSecondToTop() {
        View handle = row(2).findViewById(R.id.bar_order_handle);
        int[] point = new int[2];
        int[] origin = new int[2];
        handle.getLocationOnScreen(point);
        list.getLocationOnScreen(origin);
        float x = point[0] - origin[0] + handle.getWidth() / 2f;
        float y = point[1] - origin[1] + handle.getHeight() / 2f;
        float distance = row(2).getHeight() * 1.1f;
        long start = SystemClock.uptimeMillis();
        touch(start, MotionEvent.ACTION_DOWN, x, y);
        for (int step = 1; step <= 5; step++) {
            touch(start, MotionEvent.ACTION_MOVE, x, y - distance * step / 5);
        }
        touch(start, MotionEvent.ACTION_UP, x, y - distance);
        idle();
    }

    private void touch(long start, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, y, 0);
        list.dispatchTouchEvent(event);
        event.recycle();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(32));
    }

    @Test
    public void aFormatChoicePersistsAndTheSummaryShowsItsExample() {
        ListPreference time = screen.findPreference(Keys.BAR_TIME_FORMAT);
        assertNotNull(time);
        assertEquals("HH:mm", time.getValue());
        assertEquals(time.getEntries()[0], time.getSummary());
        time.performClick();
        idle();
        AlertDialog choices = (AlertDialog) ShadowDialog.getLatestDialog();
        int index = time.findIndexOfValue("hh:mm a");
        choices.getListView().performItemClick(null, index, index);
        idle();
        assertFalse(choices.isShowing());
        assertEquals("hh:mm a", prefs.getString(Keys.BAR_TIME_FORMAT, null));
        assertEquals(time.getEntries()[index], time.getSummary());
    }
}

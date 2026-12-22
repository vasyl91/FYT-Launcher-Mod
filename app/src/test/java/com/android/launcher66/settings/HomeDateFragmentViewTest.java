package com.android.launcher66.settings;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.KeyEvent;
import android.graphics.drawable.ColorDrawable;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.ListPreference;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.BarDate.Part;
import com.android.launcher66.HomeDateLayout;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.ThemeAccent;
import com.fyt.widget.HomeDateWidget;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

import java.time.Duration;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "en-w1200dp-h800dp-land-mdpi")
public class HomeDateFragmentViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private ActivityController<SettingsActivity> controller;
    private SharedPreferences prefs;
    private HomeDateFragment page;
    private HomeDatePreview preview;

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
    }

    @Before public void open() {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.USER_DATE, false)
                .putInt(ThemeAccent.KEY, 0xffcc6633)
                .putString(Keys.BAR_DATE_FORMAT, "dd/MM").putInt("dateTopLeftX", 10)
                .putInt("dateTopRightX", 510).putInt("dateTopLeftY", 30).putInt("dateBottomLeftY", 230).apply();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        idle();
        SettingsActivity activity = controller.get();
        SettingsFragmentSecond second = new SettingsFragmentSecond();
        activity.getSupportFragmentManager().beginTransaction().replace(android.R.id.content, second).commitNow();
        idle();
        CustomWidgetSwitchPreference row = second.findPreference(Keys.USER_DATE);
        assertEquals(second.getString(R.string.home_date_summary), row.getSummary());
        row.performClick();
        idle();
        assertFalse(row.isChecked());
        page = (HomeDateFragment) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        preview = page.requireView().findViewById(R.id.home_date_preview);
    }

    @After public void close() {
        if (controller != null) controller.pause().stop().destroy();
        HomeDateExit.pending = null;
    }

    private CheckBox check(Part part) {
        ViewGroup rows = page.requireView().findViewById(R.id.home_date_checks);
        return (CheckBox) rows.getChildAt(part.ordinal());
    }

    private GridValueBar slider(String key) {
        RecyclerView list = page.getListView();
        int position = ((PreferenceGroup.PreferencePositionCallback) list.getAdapter()).getPreferenceAdapterPosition(key);
        return list.findViewHolderForAdapterPosition(position).itemView.findViewById(R.id.grid_value_bar);
    }

    private void back() {
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        idle();
    }

    private AlertDialog dialog() {
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(dialog.isShowing());
        return dialog;
    }

    @Test public void landscapePreviewUsesTheInsetHeightAndScrollsWithTheSettings() {
        View root = page.requireView();
        assertEquals("Date and time widget (Home)", ((TextView) root.findViewById(R.id.bar_order_title)).getText());
        HomeDateScroll scroll = root.findViewById(R.id.home_date_scroll);
        View wall = root.findViewById(R.id.home_date_wallpaper);
        int gap = root.getResources().getDimensionPixelSize(R.dimen.popup_gap);
        for (int h : new int[]{1200, 360}) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1000, h);
            assertEquals(2.5f * preview.getHeight(), preview.getWidth(), 2);
            assertEquals(preview.getHeight() + 2 * gap, wall.getHeight(), 1);
            assertEquals(scroll.getWidth() - 2 * gap, wall.getWidth());
            // The preferred three quarters of the height, or less where the widget would not be whole.
            int widest = scroll.getWidth() - 4 * gap;
            float highest = scroll.getHeight() - 2 * (gap + 12 * root.getResources().getDisplayMetrics().density);
            assertEquals(Math.min(scroll.getHeight() * .75f, Math.min(widest / 2.5f, highest)), preview.getHeight(), 2);
            assertTrue(preview.getWidth() <= widest);
            assertWhole(scroll);
            scroll.scrollTo(0, 0);
            int[] before = new int[2], after = new int[2];
            preview.getLocationInWindow(before);
            scroll.scrollTo(0, 9999);
            preview.getLocationInWindow(after);
            assertEquals(scroll.getChildAt(0).getHeight() > scroll.getHeight(), scroll.getScrollY() > 0);
            assertEquals(before[1] - scroll.getScrollY(), after[1]);
        }
    }

    @Test public void aNewCreatorRectangleTakesPrecedenceAndATallLandscapeWidgetIsWhole() {
        prefs.edit().putInt("dateTopRightX", 110).putInt("dateBottomLeftY", 230).apply();
        HomeDateScroll scroll = page.requireView().findViewById(R.id.home_date_scroll);
        scroll.requestLayout();
        idle();
        assertTrue(preview.getWidth() <= scroll.getWidth() * .5f + 1);
        assertEquals(preview.getWidth() * 2, preview.getHeight(), 2);
        assertWhole(scroll);
    }

    /** Every edge of the widget is on the wallpaper, and the wallpaper fits the viewport. */
    private void assertWhole(View scroll) {
        View wall = page.requireView().findViewById(R.id.home_date_wallpaper);
        int[] outer = new int[2], inner = new int[2];
        wall.getLocationInWindow(outer);
        preview.getLocationInWindow(inner);
        assertTrue(inner[0] >= outer[0] && inner[1] >= outer[1]);
        assertTrue(inner[0] + preview.getWidth() <= outer[0] + wall.getWidth());
        assertTrue(inner[1] + preview.getHeight() <= outer[1] + wall.getHeight());
        assertTrue(wall.getHeight() <= scroll.getHeight());
    }

    @Test @Config(qualifiers = "en-w480dp-h840dp-port-mdpi")
    public void portraitUsesEqualSideGapsForWideWidgetsAndShowsTallOnesWhole() {
        HomeDateScroll scroll = page.requireView().findViewById(R.id.home_date_scroll);
        int gap = page.getResources().getDimensionPixelSize(R.dimen.popup_gap);
        assertEquals(scroll.getWidth() - 4 * gap, preview.getWidth());
        prefs.edit().putInt("dateTopRightX", 110).apply();
        scroll.requestLayout();
        idle();
        float highest = scroll.getHeight() - 2 * (gap + 12 * page.getResources().getDisplayMetrics().density);
        assertEquals(Math.min(scroll.getWidth() * .75f, highest / 2), preview.getWidth(), 1);
        assertEquals(preview.getWidth() * 2, preview.getHeight(), 2);
        assertWhole(scroll);
    }

    @Test public void fixedChecksControlLiveWidgetAndOnlyOneLocksTheInnerSlider() {
        assertFalse(preview.hasOnClickListeners());
        assertFalse(preview.isLongClickable());
        int first = check(Part.DATE).getTop();
        check(Part.DATE).performClick();
        check(Part.WEEKDAY).performClick();
        idle();
        assertEquals(first, check(Part.DATE).getTop());
        assertEquals(1, preview.getChildCount());
        assertFalse(check(Part.TIME).isEnabled());
        assertTrue(check(Part.DATE).isEnabled());
        assertEquals(page.requireContext().getColor(R.color.gray_medium), check(Part.DATE).getCurrentTextColor());
        assertFalse(slider(Keys.HOME_DATE_INNER).isEnabled());
        assertEquals(8, slider(Keys.HOME_DATE_OUTER_X).getMax());
        check(Part.DATE).performClick();
        idle();
        assertTrue(slider(Keys.HOME_DATE_INNER).isEnabled());
        ListPreference time = page.findPreference(Keys.HOME_TIME_FORMAT);
        time.setValue("HH:mm:ss");
        idle();
        TextView clock = preview.findViewById(R.id.digit_clock);
        assertEquals(8, clock.getText().length());
        back();
        assertTrue(controller.get().getSupportFragmentManager().findFragmentById(android.R.id.content)
                instanceof SettingsFragmentSecond);
        View widget = controller.get().getLayoutInflater().inflate(R.layout.absolute_time, null);
        controller.get().addContentView(widget, new ViewGroup.LayoutParams(500, 200));
        idle();
        HomeDateWidget actual = widget.findViewById(R.id.ll_time);
        assertEquals(2, actual.getChildCount());
        assertNull(actual.findViewById(R.id.curWeek));
        TextView actualTime = actual.findViewById(R.id.digit_clock);
        assertEquals(8, actualTime.getText().length());
        assertEquals(350, actualTime.getWidth());
        assertEquals("dd/MM", prefs.getString(Keys.BAR_DATE_FORMAT, null));
    }

    private void drag(float from, float to, float y) {
        long start = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action,
                    (action == MotionEvent.ACTION_DOWN ? from : to) * preview.getWidth(), y * preview.getHeight(), 0);
            preview.dispatchTouchEvent(event);
            event.recycle();
            idle();
        }
    }

    @Test public void discardAfterOverlapRestoresFormatsTextFittingAndThePreviousLayout() {
        check(Part.WEEKDAY).performClick();
        idle();
        drag(.85f, .55f, .25f);
        TextView day = preview.findViewById(R.id.date);
        assertEquals(Color.RED, ((ColorDrawable) day.getBackground()).getColor());
        assertEquals(Color.BLACK, day.getCurrentTextColor());
        ListPreference date = page.findPreference(Keys.HOME_DATE_FORMAT);
        date.setValue("dd.MM.yyyy");
        page.findPreference("home_date_fit_time").performClick();
        assertFalse(prefs.getBoolean("home_date_fit_time", true));
        idle();
        assertEquals(10, ((TextView) preview.findViewById(R.id.date)).getText().length());
        back();
        assertEquals(page.getString(R.string.home_date_warning),
                ((TextView) dialog().findViewById(android.R.id.message)).getText().toString());
        dialog().getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
        assertFalse(prefs.contains(Keys.HOME_DATE_LAYOUT));
        assertFalse(prefs.contains(Keys.HOME_DATE_FORMAT));
        assertFalse(prefs.contains("home_date_fit_time"));
        assertEquals("dd/MM", prefs.getString(Keys.BAR_DATE_FORMAT, null));
    }

    @Test public void edgeDragAndMarginCollisionCanBeFittedOnExitWithoutChangingThePreview() {
        drag(.699f, .55f, .50f);
        View clock = preview.findViewById(R.id.digit_clock);
        assertEquals(.55f * preview.getWidth(), clock.getWidth(), 2);
        step(slider(Keys.HOME_DATE_OUTER_X));
        idle();
        assertEquals(1, prefs.getInt(Keys.HOME_DATE_OUTER_X, 0));
        assertEquals(Color.TRANSPARENT, ((ColorDrawable) clock.getBackground()).getColor());
        back();
        View left = dialog().getButton(DialogInterface.BUTTON_NEUTRAL);
        View right = dialog().getButton(DialogInterface.BUTTON_POSITIVE);
        assertEquals(left.getTop(), right.getTop());
        assertTrue(left.getRight() < right.getLeft());
        assertTrue(left.getLeft() < ((View) left.getParent()).getWidth() / 10);
        assertTrue(right.getRight() > ((View) right.getParent()).getWidth() * .9f);
        left.performClick();
        idle();
        HomeDateLayout saved = HomeDateLayout.decode(prefs.getString(Keys.HOME_DATE_LAYOUT, null));
        assertTrue(saved.valid(1, 0, 0));
        assertEquals(100, saved.box(Part.TIME).left());
        assertEquals(6250, saved.box(Part.TIME).right(), 30);
        assertEquals(0, clock.getLeft());
    }

    private void step(GridValueBar bar) {
        bar.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT, new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT));
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "pl-rPL-w480dp-h840dp-port-mdpi")
    public void marginsAreIndependentAndPaintWithTheSameAlphaWithoutCoveringEachOther() {
        assertEquals("Widget daty i czasu (Ekran główny)",
                ((TextView) page.requireView().findViewById(R.id.bar_order_title)).getText());
        PreferenceGroup margins = (PreferenceGroup) page.getPreferenceScreen().getPreference(0);
        assertEquals(4, margins.getPreferenceCount());
        assertEquals(R.layout.preference_separator_within,
                page.getPreferenceScreen().getPreference(1).getLayoutResource());
        GridValueBar horizontal = slider(Keys.HOME_DATE_OUTER_X);
        View second = page.getListView().getChildAt(2).findViewById(R.id.home_date_second_slider);
        GridValueBar vertical = second.findViewById(R.id.grid_value_bar);
        for (int i = 0; i < 4; i++) step(horizontal);
        for (int i = 0; i < 6; i++) step(vertical);
        for (int i = 0; i < 8; i++) step(slider(Keys.HOME_DATE_INNER));
        idle();
        assertEquals(4, prefs.getInt(Keys.HOME_DATE_OUTER_X, 0));
        assertEquals(6, prefs.getInt(Keys.HOME_DATE_OUTER_Y, 0));
        assertEquals(8, prefs.getInt(Keys.HOME_DATE_INNER, 0));
        preview.setBackground(null);
        int w = preview.getWidth(), h = preview.getHeight();
        Bitmap image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        preview.draw(new Canvas(image));
        int gap = image.getPixel(Math.round(.675f * w), h / 4);
        int edge = image.getPixel(Math.round(.675f * w), 2);
        assertEquals(0x99, Color.alpha(gap));
        assertEquals(0x99000000, edge);
        // Bitmap stores premultiplied channels, so reading back a translucent color can round by one.
        int accent = ThemeAccent.color(page.requireContext());
        assertEquals(0xffcc6633, accent);
        assertEquals(Color.red(accent), Color.red(gap), 1);
        assertEquals(Color.green(accent), Color.green(gap), 1);
        assertEquals(Color.blue(accent), Color.blue(gap), 1);
        margins.getPreference(3).performClick();
        idle();
        HomeDateLayout saved = HomeDateLayout.decode(prefs.getString(Keys.HOME_DATE_LAYOUT, null));
        assertTrue(saved.valid(4, 6, 8));
        assertEquals(new HomeDateLayout.Box(400, 600, 6600, 9400), saved.box(Part.TIME));
        image.eraseColor(Color.TRANSPARENT);
        preview.draw(new Canvas(image));
        assertEquals(gap, image.getPixel(Math.round(.70f * w), h / 2));
    }

    @Test public void splitMarginsFitEachEdgeAndDiscardClearsEvenTheInactiveSliders() {
        PreferenceGroup margins = (PreferenceGroup) page.getPreferenceScreen().getPreference(0);
        androidx.preference.SwitchPreferenceCompat split = page.findPreference(Keys.HOME_DATE_SPLIT_MARGINS);
        assertSame(split, margins.getPreference(0));
        assertFalse(split.isChecked());
        step(slider(Keys.HOME_DATE_OUTER_X));
        split.performClick();
        idle();
        View row = page.getListView().getChildAt(2);
        int[] ids = {R.id.home_date_first_slider, R.id.home_date_second_slider,
                R.id.home_date_third_slider, R.id.home_date_fourth_slider};
        for (int i = 0; i < ids.length; i++) {
            GridValueBar bar = row.findViewById(ids[i]).findViewById(R.id.grid_value_bar);
            assertTrue(bar.isShown());
            assertEquals(i < 2 ? 1 : 0, bar.getProgress());
            for (int n = bar.getProgress(); n < i + 1; n++) step(bar);
        }
        step(slider(Keys.HOME_DATE_INNER));
        margins.getPreference(3).performClick();
        idle();
        String stored = prefs.getString(Keys.HOME_DATE_LAYOUT, null);
        HomeDateLayout layout = HomeDateLayout.decode(stored);
        assertEquals(100, layout.box(Part.TIME).left());
        assertEquals(9800, layout.box(Part.DATE).right());
        assertEquals(300, layout.box(Part.TIME).top());
        assertEquals(9600, layout.box(Part.WEEKDAY).bottom());
        split.performClick();
        idle();
        assertEquals(1, slider(Keys.HOME_DATE_OUTER_X).getProgress());
        assertEquals(View.GONE, row.findViewById(R.id.home_date_third_slider).getVisibility());
        split.performClick();
        idle();
        step(slider(Keys.HOME_DATE_OUTER_X));
        back();
        dialog().getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
        // Even a Center and save earlier in this visit belongs to the discarded session.
        assertFalse(prefs.contains(Keys.HOME_DATE_LAYOUT));
        assertFalse(prefs.contains(Keys.HOME_DATE_SPLIT_MARGINS));
        for (String key : new String[]{Keys.HOME_DATE_OUTER_X, Keys.HOME_DATE_OUTER_Y, Keys.HOME_DATE_INNER,
                Keys.HOME_DATE_OUTER_LEFT, Keys.HOME_DATE_OUTER_RIGHT, Keys.HOME_DATE_OUTER_TOP,
                Keys.HOME_DATE_OUTER_BOTTOM}) assertEquals(key, 0, prefs.getInt(key, 0));
    }

    @Test public void rotationKeepsTheConflictWithoutSavingIt() {
        check(Part.WEEKDAY).performClick();
        idle();
        drag(.85f, .5f, .25f);
        controller.recreate();
        idle();
        page = (HomeDateFragment) controller.get().getSupportFragmentManager().findFragmentById(android.R.id.content);
        assertFalse(check(Part.WEEKDAY).isChecked());
        assertFalse(prefs.contains(Keys.HOME_DATE_LAYOUT));
        back();
        assertEquals(page.getString(R.string.home_date_discard), dialog().getButton(DialogInterface.BUTTON_POSITIVE).getText());
        dialog().cancel();
    }

    @Test public void fitAndRestoreOnlyTouchHome() {
        check(Part.WEEKDAY).performClick();
        idle();
        ((ListPreference) page.findPreference(Keys.HOME_TIME_FORMAT)).setValue("H:mm");
        RecyclerView list = page.getListView();
        TextView fit = list.getChildAt(4).findViewById(android.R.id.title);
        TextView restore = page.requireView().findViewById(R.id.bar_order_default);
        assertEquals(restore.getClass(), fit.getClass());
        assertEquals(restore.getTextSize(), fit.getTextSize(), 0f);
        assertEquals(0xffcc6633, fit.getCurrentTextColor());
        int[] xy = new int[2];
        restore.getLocationInWindow(xy);
        int start = xy[0];
        fit.getLocationInWindow(xy);
        assertEquals(start, xy[0]);
        list.getChildAt(0).findViewById(android.R.id.title).getLocationInWindow(xy);
        int heading = xy[0];
        for (int i = 1; i < list.getChildCount() - 1; i++) {
            if (i == 4 || i == 5) continue; // Center button and its separator have no aligned row title.
            list.getChildAt(i).findViewById(android.R.id.title).getLocationInWindow(xy);
            assertEquals("row " + i, heading, xy[0]);
        }
        fit.performClick();
        idle();
        assertTrue(prefs.contains(Keys.HOME_DATE_LAYOUT));
        assertEquals(preview.getHeight(), preview.findViewById(R.id.date).getHeight());
        page.requireView().findViewById(R.id.bar_order_default).performClick();
        idle();
        dialog().getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
        assertEquals(3, preview.getChildCount());
        assertFalse(prefs.contains(Keys.HOME_DATE_LAYOUT));
        assertFalse(prefs.contains(Keys.HOME_TIME_FORMAT));
        assertEquals("dd/MM", prefs.getString(Keys.BAR_DATE_FORMAT, null));
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "pl-rPL-w360dp-h800dp-port-mdpi")
    public void narrowConfirmationKeepsTheActionsInOppositeCorners() {
        step(slider(Keys.HOME_DATE_INNER));
        idle();
        back();
        View left = dialog().getButton(DialogInterface.BUTTON_NEUTRAL);
        View right = dialog().getButton(DialogInterface.BUTTON_POSITIVE);
        assertEquals(left.getTop(), right.getTop());
        assertTrue(left.getRight() <= right.getLeft());
        dialog().cancel();
    }

    @Test public void earlyHomeNotificationOffersDiscardAndExitsSettings() {
        drag(.85f, .5f, .25f);
        step(slider(Keys.HOME_DATE_INNER));
        assertEquals(1, prefs.getInt(Keys.HOME_DATE_INNER, 0));
        SharedPreferences updates = controller.get().getSharedPreferences("LauncherPrefs", 0);
        long previous = updates.getLong(Keys.UPDATE_USER_PAGE, 0);
        controller.get().sendBroadcast(new android.content.Intent(android.content.Intent.ACTION_CLOSE_SYSTEM_DIALOGS)
                .putExtra(Keys.SYSTEM_DIALOG_REASON_KEY, Keys.SYSTEM_DIALOG_REASON_HOME_KEY));
        idle();
        assertEquals(previous, updates.getLong(Keys.UPDATE_USER_PAGE, 0));
        dialog().getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
        assertNotEquals(previous, updates.getLong(Keys.UPDATE_USER_PAGE, 0));
        assertTrue(controller.get().isFinishing());
        assertFalse(prefs.contains(Keys.HOME_DATE_LAYOUT));
        assertEquals(0, prefs.getInt(Keys.HOME_DATE_INNER, 0));
    }

    @Test public void homeReopeningForConfirmationKeepsTheOriginalValues() {
        page.findPreference("home_date_fit_weekday").performClick();
        ((ListPreference) page.findPreference(Keys.HOME_TIME_FORMAT)).setValue("H:mm");
        step(slider(Keys.HOME_DATE_INNER));
        idle();
        controller.pause().stop().destroy();
        controller = null;
        android.app.Activity home = Robolectric.buildActivity(android.app.Activity.class).setup().get();
        assertTrue(HomeDateExit.onHome(home));
        controller = Robolectric.buildActivity(SettingsActivity.class, shadowOf(home).getNextStartedActivity()).setup();
        idle();
        assertFalse(prefs.getBoolean("home_date_fit_weekday", true));
        assertEquals("H:mm", prefs.getString(Keys.HOME_TIME_FORMAT, null));
        dialog().getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
        assertFalse(prefs.contains("home_date_fit_weekday"));
        assertFalse(prefs.contains(Keys.HOME_TIME_FORMAT));
        assertFalse(prefs.contains(Keys.HOME_DATE_INNER));
        assertTrue(controller.get().isFinishing());
    }

    @Test public void homeReceivesTheDraftEvenWhenAndroidClosesSettingsFirst() {
        drag(.85f, .5f, .25f);
        controller.pause().stop().destroy();
        controller = null;
        assertNotNull(HomeDateExit.pending);
        android.app.Activity home = Robolectric.buildActivity(android.app.Activity.class).setup().get();
        HomeDateExit.onHome(home);
        android.content.Intent returned = shadowOf(home).getNextStartedActivity();
        controller = Robolectric.buildActivity(SettingsActivity.class, returned).setup();
        idle();
        assertTrue(controller.get().getSupportFragmentManager().findFragmentById(android.R.id.content)
                instanceof HomeDateFragment);
        assertFalse(controller.get().isFinishing());
        assertFalse(prefs.contains(Keys.HOME_DATE_LAYOUT));
        assertNull(HomeDateExit.pending);
        dialog().getButton(DialogInterface.BUTTON_NEUTRAL).performClick();
        idle();
        assertTrue(prefs.contains(Keys.HOME_DATE_LAYOUT));
        assertTrue(HomeDateLayout.decode(prefs.getString(Keys.HOME_DATE_LAYOUT, null)).valid(0, 0, 0));
    }
}

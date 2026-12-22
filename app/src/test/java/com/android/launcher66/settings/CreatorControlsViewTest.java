package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.text.Layout;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.ImageButton;

import androidx.fragment.app.Fragment;

import com.android.launcher66.Launcher;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.ThemeAccent;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowToast;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "pl-w1280dp-h720dp-land-mdpi")
public class CreatorControlsViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private ActivityController<SettingsActivity> controller;

    @Before public void open() {
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
    }

    @After public void close() {
        controller.pause().stop().destroy();
    }

    private View show(Fragment creator) {
        controller.get().getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, creator).commitNow();
        View root = creator.requireView();
        TextView name = root.findViewById(R.id.rectangle_name);
        name.setText("AppStats");
        assertTrue(name.isSelected());
        return root;
    }

    @Test public void confirmShowsTheCurrentAccentInBothEditors() {
        int accent = 0xff753091;
        // The layout fitter uses the dimensions supplied by the running home screen.
        Launcher.screenWidth = SettingsActivity.screenWidth;
        Launcher.screenHeight = SettingsActivity.screenHeight;
        Launcher.calculatedDateMinWidth = SettingsActivity.calculatedDateMinWidth;
        Launcher.calculatedDateMinHeight = SettingsActivity.calculatedDateMinHeight;
        android.content.SharedPreferences prefs = androidx.preference.PreferenceManager
                .getDefaultSharedPreferences(controller.get());
        prefs.edit()
                .putBoolean(Keys.USER_LAYOUT, true).putInt(ThemeAccent.KEY, accent)
                .putBoolean(Keys.USER_DATE, true).putInt(Keys.DATE_SCREEN, 1)
                .putBoolean(Keys.USER_MUSIC, false).putBoolean(Keys.USER_RADIO, false)
                .putBoolean(Keys.USER_STATS, false).apply();
        for (Fragment fragment : new Fragment[]{new CreatorAppStats(), CreatorScreen.newInstance(0)}) {
            View root = show(fragment);
            layout(root, 1280, 720);
            View canvas = ((ViewGroup) root.findViewById(R.id.creator_screen)).getChildAt(0);
            String key = fragment instanceof CreatorAppStats ? "appStats" : "date";
            int x = prefs.getInt(key + "TopLeftX", 5) + 10;
            int y = prefs.getInt(key + "TopLeftY", 5) + 10;
            for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
                MotionEvent event = MotionEvent.obtain(100, 100 + action, action, x, y, 0);
                boolean handled = canvas.onTouchEvent(event);
                event.recycle();
                assertTrue("select " + key, handled);
            }
            int count = ShadowToast.shownToastCount();
            root.findViewById(R.id.confirm_layout).performClick();
            assertEquals(key, count + 1, ShadowToast.shownToastCount());
            View toast = ShadowToast.getLatestToast().getView();
            TextView message = toast.findViewById(R.id.toast_text);
            assertEquals(controller.get().getString(R.string.layout_set), message.getText().toString());
            assertEquals(android.graphics.Color.WHITE, message.getCurrentTextColor());
            assertEquals(accent, ((GradientDrawable) toast.getBackground()).getColor().getDefaultColor());
        }
    }

    @Test public void blockedEdgesKeepTheOtherAxisFree() {
        RectF current = new RectF(5, 5, 1200, 80);
        assertEquals(null, StatsArrows.step(R.id.stats_up, current, 5, 5, 1100, 300));
        assertEquals(null, StatsArrows.step(R.id.stats_left, current, 5, 5, 1100, 300));
        assertEquals(null, StatsArrows.step(R.id.stats_right, current, 5, 5, 1100, 300));
        assertEquals(new RectF(5, 6, 1200, 81),
                StatsArrows.step(R.id.stats_down, current, 5, 5, 1100, 300));
        assertEquals(new RectF(5, 5, 1200, 80), current);
    }

    @Test public void arrowsTranslateAllCornersAndOnlyDoubleTapChangesTheStatsSize() {
        Launcher.screenWidth = SettingsActivity.screenWidth;
        Launcher.screenHeight = SettingsActivity.screenHeight;
        Launcher.calculatedStatsWidth = SettingsActivity.calculatedStatsWidth;
        Launcher.calculatedStatsHeight = SettingsActivity.calculatedStatsHeight;
        Launcher.calculatedDateMinWidth = SettingsActivity.calculatedDateMinWidth;
        Launcher.calculatedDateMinHeight = SettingsActivity.calculatedDateMinHeight;
        android.content.SharedPreferences prefs = androidx.preference.PreferenceManager
                .getDefaultSharedPreferences(controller.get());
        for (boolean app : new boolean[]{true, false}) {
            String key = app ? "appStats" : "stats";
            String selector = app ? Keys.APP_STATS_WIDTH_SELECTOR : Keys.STATS_WIDTH_SELECTOR;
            prefs.edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.USER_STATS, true)
                    .putBoolean(Keys.USER_DATE, true).putInt(Keys.DATE_SCREEN, 1).putInt(Keys.STATS_SCREEN, 1)
                    .putBoolean(Keys.USER_MUSIC, false).putBoolean(Keys.USER_RADIO, false)
                    .putInt(selector, 2).putInt(key + "TopLeftX", 100).putInt(key + "TopLeftY", 310)
                    .putInt(key + "TopRightX", 400).putInt(key + "TopRightY", 310)
                    .putInt(key + "BottomLeftX", 100).putInt(key + "BottomLeftY", 420)
                    .putInt(key + "BottomRightX", 400).putInt(key + "BottomRightY", 420).apply();
            View root = show(app ? new CreatorAppStats() : CreatorScreen.newInstance(0));
            layout(root, 1280, 720);
            View canvas = ((ViewGroup) root.findViewById(R.id.creator_screen)).getChildAt(0);
            int x = prefs.getInt(key + "TopLeftX", 5) + 10;
            int y = prefs.getInt(key + "TopLeftY", 5) + 10;
            tap(canvas, x, y, 100);
            assertEquals(key, View.VISIBLE, root.findViewById(R.id.stats_arrows).getVisibility());
            assertEquals(View.INVISIBLE, root.findViewById(R.id.creator_buttons).getVisibility());
            for (int[] move : new int[][]{{R.id.stats_right, 1, 0}, {R.id.stats_down, 0, 1},
                    {R.id.stats_left, -1, 0}, {R.id.stats_up, 0, -1}, {R.id.top_down, 0, 0}}) {
                RectF before = bounds(prefs, key);
                root.findViewById(move[0]).performClick();
                before.offset(move[1], move[2]);
                assertEquals(key, before, bounds(prefs, key));
                assertEquals(2, prefs.getInt(selector, -1));
            }
            tap(canvas, x, y, 1200);
            tap(canvas, x, y, 1300);
            assertEquals(0, prefs.getInt(selector, -1));
            if (!app) {
                tap(canvas, prefs.getInt("dateTopLeftX", 5) + 10, prefs.getInt("dateTopLeftY", 5) + 10, 2200);
                assertEquals(View.GONE, root.findViewById(R.id.stats_arrows).getVisibility());
                assertEquals(View.VISIBLE, root.findViewById(R.id.creator_buttons).getVisibility());
            }
        }
    }

    private static RectF bounds(android.content.SharedPreferences prefs, String key) {
        return new RectF(prefs.getInt(key + "TopLeftX", -1), prefs.getInt(key + "TopLeftY", -1),
                prefs.getInt(key + "BottomRightX", -1), prefs.getInt(key + "BottomRightY", -1));
    }

    private static void tap(View canvas, int x, int y, long time) {
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(time, time + action, action, x, y, 0);
            canvas.onTouchEvent(event);
            event.recycle();
        }
    }

    @Test public void statsAndHomeUseDifferentControlsInLandscape() {
        int accent = 0xff378249;
        androidx.preference.PreferenceManager.getDefaultSharedPreferences(controller.get()).edit()
                .putBoolean(Keys.USER_LAYOUT, true).putInt(ThemeAccent.KEY, accent).apply();
        View stats = show(new CreatorAppStats());
        checkBar(stats, 1280, 720, 118);
        assertEquals(View.VISIBLE, stats.findViewById(R.id.stats_arrows).getVisibility());
        assertEquals(View.INVISIBLE, stats.findViewById(R.id.creator_buttons).getVisibility());
        View home = show(CreatorScreen.newInstance(0));
        checkBar(home, 1280, 720, 118);
        assertEquals(View.GONE, home.findViewById(R.id.stats_arrows).getVisibility());
        for (View root : new View[]{stats, home}) {
            assertEquals(ThemeAccent.onButton(accent),
                    ((TextView) root.findViewById(R.id.confirm_layout)).getCurrentTextColor());
            assertEquals(accent, ((android.graphics.drawable.ColorDrawable)
                    root.findViewById(R.id.confirm_layout).getBackground()).getColor());
            for (int id : new int[]{R.id.top_up, R.id.top_down, R.id.bottom_up, R.id.bottom_down,
                    R.id.left_to_left, R.id.left_to_right, R.id.right_to_left, R.id.right_to_right}) {
                ImageButton button = root.findViewById(id);
                assertEquals(accent, button.getImageTintList().getDefaultColor());
                assertTrue(accent != button.getImageTintList().getColorForState(
                        new int[]{android.R.attr.state_pressed}, accent));
            }
        }
    }

    @Test @Config(qualifiers = "en-w390dp-h844dp-port-xxhdpi")
    public void statsFitsAfterInsetsAndTogglingTheBar() {
        View root = show(new CreatorAppStats());
        checkBar(root, 1080, 2340, 153);
        root.setPadding(35, 40, 35, 50);
        checkBar(root, 1080, 2340, 143);
        View bar = root.findViewById(R.id.creator_bar);
        bar.setVisibility(View.GONE);
        layout(root, 720, 1560);
        bar.setVisibility(View.VISIBLE);
        checkBar(root, 720, 1560, 92);
    }

    @Test @Config(qualifiers = "en-w390dp-h844dp-port-xxhdpi")
    public void sideArrowsMatchTheFullSizeOfTheTopArrowsOnThePhone() {
        View root = show(CreatorScreen.newInstance(0));
        HorizontalBarDimensions.applyExactHeight(root.findViewById(R.id.creator_bar), 157);
        checkBar(root, 1080, 2340, 157);
        assertEquals(100f, imageBounds(root.findViewById(R.id.left_to_left)).height(), 2f);
    }

    @Test @Config(qualifiers = "es-w1024dp-h600dp-land-mdpi")
    public void longSideLabelsFitAtBothSliderLimits() {
        View root = show(CreatorScreen.newInstance(1));
        View bar = root.findViewById(R.id.creator_bar);
        TextView left = bar.findViewById(R.id.left_button_string);
        HorizontalBarDimensions.applyExactHeight(bar, 48);
        checkBar(root, 1024, 600, 48);
        assertEquals(1, left.getLineCount());
        String word = left.getText().toString();
        assertTrue(word.length() > 5);
        HorizontalBarDimensions.applyExactHeight(bar, 120);
        checkBar(root, 1024, 600, 120);
        assertTrue(left.getLineCount() > 1);
        assertEquals(word, left.getText().toString().replace("\n", ""));
        HorizontalBarDimensions.applyExactHeight(bar, 48);
        checkBar(root, 1024, 600, 48);
        assertEquals(word, left.getText().toString());
    }

    @Test public void movingTheHomeBarToTheTopKeepsStatsAtTheBottom() {
        androidx.preference.PreferenceManager.getDefaultSharedPreferences(controller.get()).edit()
                .putBoolean(Keys.USER_LAYOUT, true)
                .putBoolean(Keys.HORIZONTAL_BAR_TOP, true).apply();
        View home = show(CreatorScreen.newInstance(0));
        checkBar(home, 800, 480, 79);
        assertEquals(0, home.findViewById(R.id.creator_bar).getTop());
        View stats = show(new CreatorAppStats());
        checkBar(stats, 800, 480, 79);
        assertEquals(480, stats.findViewById(R.id.creator_bar).getBottom());
    }

    private static void layout(View root, int width, int height) {
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
    }

    private static void checkBar(View root, int width, int height, int barHeight) {
        layout(root, width, height);
        ViewGroup bar = root.findViewById(R.id.creator_bar);
        assertEquals(barHeight, bar.getHeight(), 1);
        assertEquals(width - root.getPaddingLeft() - root.getPaddingRight(), bar.getWidth());
        checkChildren(bar);
        if (bar.findViewById(R.id.stats_arrows).getVisibility() == View.VISIBLE) {
            for (int id : new int[]{R.id.stats_up, R.id.stats_down, R.id.stats_left, R.id.stats_right}) {
                ImageButton arrow = bar.findViewById(id);
                assertTrue(arrow.hasOnClickListeners());
                imageBounds(arrow);
            }
            return;
        }
        RectF up = imageBounds(bar.findViewById(R.id.top_up));
        for (int id : new int[]{R.id.left_to_left, R.id.left_to_right, R.id.right_to_left, R.id.right_to_right}) {
            RectF side = imageBounds(bar.findViewById(id));
            assertEquals(up.width(), side.height(), 0.1f);
            assertEquals(up.height(), side.width(), 0.1f);
        }
        for (int id : new int[]{R.id.top_up, R.id.top_down, R.id.bottom_up, R.id.bottom_down,
                R.id.left_to_left, R.id.left_to_right, R.id.right_to_left, R.id.right_to_right,
                R.id.confirm_layout}) {
            assertTrue(bar.findViewById(id).hasOnClickListeners());
        }
    }

    private static RectF imageBounds(ImageButton button) {
        RectF bounds = new RectF(button.getDrawable().getBounds());
        button.getImageMatrix().mapRect(bounds);
        assertTrue(bounds.width() > 0 && bounds.height() > 0);
        assertEquals(button.getWidth() / 2f, bounds.centerX(), 0.5f);
        assertEquals(button.getHeight() / 2f, bounds.centerY(), 0.5f);
        return bounds;
    }

    private static void checkChildren(ViewGroup parent) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE && (child.getId() == R.id.creator_buttons
                    || child.getId() == R.id.stats_arrows)) continue;
            String id = child.getResources().getResourceEntryName(child.getId());
            assertEquals(id, View.VISIBLE, child.getVisibility());
            assertTrue(id, child.getWidth() > 0 && child.getHeight() > 0);
            assertTrue(id, child.getLeft() >= 0 && child.getRight() <= parent.getWidth());
            assertTrue(id, child.getTop() >= 0 && child.getBottom() <= parent.getHeight());
            if (i > 0) {
                View previous = parent.getChildAt(i - 1);
                assertTrue(id, previous.getVisibility() != View.VISIBLE || previous.getRight() <= child.getLeft() || previous.getBottom() <= child.getTop());
            }
            if (child instanceof ViewGroup) checkChildren((ViewGroup) child);
            if (child instanceof TextView) checkText((TextView) child, id);
        }
    }

    private static void checkText(TextView view, String id) {
        Layout text = view.getLayout();
        int width = view.getWidth() - view.getCompoundPaddingLeft() - view.getCompoundPaddingRight();
        int height = view.getHeight() - view.getCompoundPaddingTop() - view.getCompoundPaddingBottom();
        assertTrue(id + " height " + text.getHeight() + "/" + height, text.getHeight() <= height);
        assertEquals(id, view.getText().length(), text.getLineEnd(text.getLineCount() - 1));
        for (int i = 0; i < text.getLineCount(); i++) {
            assertEquals(id, 0, text.getEllipsisCount(i));
            assertTrue(id + " width " + text.getLineMax(i) + "/" + width, text.getLineMax(i) <= width + 1);
        }
    }
}

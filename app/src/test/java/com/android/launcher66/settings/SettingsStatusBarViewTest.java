package com.android.launcher66.settings;

import com.android.launcher66.LauncherStrictMode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Looper;
import android.os.SystemClock;
import android.view.DisplayCutout;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

import androidx.core.graphics.Insets;
import androidx.core.view.WindowInsetsCompat;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.StatusBarPeek;
import com.android.launcher66.TestLauncherApplication;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.util.ArrayList;
import java.util.List;

/**
 * "Show notification bar" off counts in the settings too (the owner, 2026-12-14, D-144): the bar is hidden there, the
 * pages keep no room for it, a change in "System bars" counts at once, "Stock layout" shows it, and a swipe up under a
 * bar shown for a while hides it without a tap on the row under the finger. With a camera cutout at the top (the A55,
 * 2026-12-15) a page and a creator screen keep no room for it either while the bar is hidden, and an open page follows the
 * room at the top of its window.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class, qualifiers = "w2000dp-h1200dp-land-mdpi")
public class SettingsStatusBarViewTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static SharedPreferences prefs() {
        return PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
    }

    private final List<ActivityController<SettingsActivity>> opened = new ArrayList<>();

    private SettingsActivity open() {
        ActivityController<SettingsActivity> activity = Robolectric.buildActivity(SettingsActivity.class).setup();
        opened.add(activity);
        idle();
        return activity.get();
    }

    /** One left open can be laid out during the next test, and reads its preferences from this one's folder, which is gone. */
    @After
    public void close() {
        for (ActivityController<SettingsActivity> activity : opened) activity.pause().stop().destroy();
        idle();
    }

    @Test
    public void destroyedSettingsRemoveTheirListenerFromTheSurvivingInsetsController() {
        var activity = Robolectric.buildActivity(SettingsActivity.class).setup();
        idle();
        SettingsActivity settings = activity.get();
        SettingsStatusBar bars = ReflectionHelpers.getField(settings, "mStatusBar");
        Object watch = ReflectionHelpers.getField(bars.peek(), "mControlWatch");
        java.util.List<?> listeners = ReflectionHelpers.getField(controller(settings),
                "mControllableInsetsChangedListeners");
        assertTrue(listeners.contains(watch));
        activity.recreate();
        idle();
        assertFalse(listeners.contains(watch));
        SettingsStatusBar current = ReflectionHelpers.getField(activity.get(), "mStatusBar");
        Object replacement = ReflectionHelpers.getField(current.peek(), "mControlWatch");
        java.util.List<?> active = ReflectionHelpers.getField(controller(activity.get()),
                "mControllableInsetsChangedListeners");
        assertTrue(active.contains(replacement));
        assertFalse(active.contains(watch));
        activity.pause().stop().destroy();
        assertFalse(active.contains(replacement));
    }

    private static WindowInsetsController controller(SettingsActivity activity) {
        return activity.getWindow().getDecorView().getWindowInsetsController();
    }

    /**
     * Insets as a phone with a camera cutout at the top gives them: the cutout counted in the system window insets, as
     * a window's own insets have it from Android 11 (WindowInsets' compat types: the system bars and the cutout).
     */
    private static WindowInsets phoneInsets(int statusBar, int cutout) {
        android.graphics.Insets cut = android.graphics.Insets.of(0, cutout, 0, 0);
        WindowInsets insets = new WindowInsets.Builder()
                .setInsets(WindowInsets.Type.statusBars(), android.graphics.Insets.of(0, statusBar, 0, 0))
                .setInsets(WindowInsets.Type.navigationBars(), android.graphics.Insets.of(0, 0, 0, 120))
                .setInsets(WindowInsets.Type.displayCutout(), cut)
                .setDisplayCutout(new DisplayCutout(cut, null, new Rect(500, 0, 580, cutout), null, null))
                .build();
        ReflectionHelpers.setField(insets, "mCompatInsetsTypes",
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
        return insets;
    }

    /** The window gets the insets and is laid out with them, as on a 1080 x 2340 phone. */
    private static void layOut(SettingsActivity activity, WindowInsets insets) {
        View decor = activity.getWindow().getDecorView();
        decor.dispatchApplyWindowInsets(insets);
        decor.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 1080, 2340);
        idle();
    }

    private static RecyclerView list(View view) {
        if (view instanceof RecyclerView) {
            return (RecyclerView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                RecyclerView found = list(group.getChildAt(i));
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    @Test
    public void aHiddenBarIsHiddenInTheSettingsTooAndAChangeCountsAtOnce() {
        prefs().edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean("show_status_bar", false).apply();
        SettingsActivity activity = open();

        assertTrue(activity.statusBarHiddenByUser());
        assertEquals("no room for it", 0, activity.statusBarRoom());
        assertEquals("a swipe brings it for a while", WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE,
                controller(activity).getSystemBarsBehavior());

        prefs().edit().putBoolean("show_status_bar", true).apply();
        idle();
        assertFalse(activity.statusBarHiddenByUser());
        layOut(activity, phoneInsets(110, 100));
        assertEquals("the room the bar takes in the window", 110, activity.statusBarRoom());
    }

    /** The widgets and the panes are fitted to this box when the settings are left (Helpers), before it is measured again. */
    @Test
    public void theRoomOfThePagesFollowsTheSwitchAtOnceAndOnlyTheSwitch() {
        prefs().edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean("show_status_bar", false).apply();
        int width = ReflectionHelpers.getStaticField(HorizontalBarDimensions.class, "sBarRootWidth");
        int height = ReflectionHelpers.getStaticField(HorizontalBarDimensions.class, "sBarRootHeight");
        HorizontalBarDimensions.publishBarRootSize(2000, 1200);
        try {
            SettingsActivity activity = open();
            assertEquals("opening the settings is no change", 1200, HorizontalBarDimensions.getBarRootHeight(1200, 0));
            SettingsStatusBar bars = ReflectionHelpers.getField(activity, "mStatusBar");
            int room = bars.peek().barHeight();
            assertTrue(room > 0);
            prefs().edit().putBoolean("show_status_bar", true).apply();
            idle();
            assertEquals(1200 - room, HorizontalBarDimensions.getBarRootHeight(1200, 0));
            assertEquals("2000x" + (1200 - room), prefs().getString(Keys.BAR_ROOT_BOX_LANDSCAPE, null));
            prefs().edit().putBoolean("show_status_bar", false).apply();
            idle();
            assertEquals(1200, HorizontalBarDimensions.getBarRootHeight(1200, 0));
        } finally {
            ReflectionHelpers.setStaticField(HorizontalBarDimensions.class, "sBarRootWidth", width);
            ReflectionHelpers.setStaticField(HorizontalBarDimensions.class, "sBarRootHeight", height);
        }
    }

    @Test
    public void theStockLayoutShowsTheBar() {
        prefs().edit().putBoolean(Keys.USER_LAYOUT, false).putBoolean("show_status_bar", false).apply();
        SettingsActivity activity = open();

        assertFalse(activity.statusBarHiddenByUser());
        layOut(activity, phoneInsets(110, 100));
        assertEquals(110, activity.statusBarRoom());
    }

    @Test
    public void theContentKeepsNoRoomForAHiddenBar() {
        WindowInsetsCompat insets = new WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 63, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 48))
                .build();
        WindowInsetsCompat hidden = SettingsStatusBar.withoutStatusBar(insets, true);
        assertEquals(0, hidden.getInsets(WindowInsetsCompat.Type.systemBars()).top);
        assertEquals("the navigation bar's room stays", 48, hidden.getInsets(WindowInsetsCompat.Type.systemBars()).bottom);
        assertSame(insets, SettingsStatusBar.withoutStatusBar(insets, false));
    }

    @Test
    public void norForACameraCutoutAtTheTopWhileTheBarIsHidden() {
        WindowInsetsCompat shown = WindowInsetsCompat.toWindowInsetsCompat(phoneInsets(110, 100));
        assertEquals("the bar's room", 110, SettingsStatusBar.contentTop(shown));

        WindowInsetsCompat given = WindowInsetsCompat.toWindowInsetsCompat(phoneInsets(0, 100));
        assertEquals("the cutout alone kept its room before", 100, SettingsStatusBar.contentTop(given));
        WindowInsetsCompat hidden = SettingsStatusBar.withoutStatusBar(given, true);
        assertEquals(0, SettingsStatusBar.contentTop(hidden));
        assertEquals(0, hidden.getInsets(WindowInsetsCompat.Type.displayCutout()).top);
        assertEquals("the navigation bar's room stays", 120,
                hidden.getInsets(WindowInsetsCompat.Type.systemBars()).bottom);

        WindowInsetsCompat side = new WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(90, 0, 0, 0))
                .build();
        assertEquals("a cutout at the side keeps its room", 90, SettingsStatusBar.withoutStatusBar(side, true)
                .getInsets(WindowInsetsCompat.Type.displayCutout()).left);
    }

    @Test
    public void aCreatorScreenKeepsNoRoomAtTheTopForAHiddenBarOrTheCutout() {
        WindowInsetsCompat hidden = WindowInsetsCompat.toWindowInsetsCompat(phoneInsets(0, 100));
        assertEquals(Insets.of(0, 0, 0, 120), SettingsStatusBar.creatorRoom(hidden, true));
        WindowInsetsCompat shown = WindowInsetsCompat.toWindowInsetsCompat(phoneInsets(110, 100));
        assertEquals(Insets.of(0, 110, 0, 120), SettingsStatusBar.creatorRoom(shown, false));
    }

    @Test
    public void theWindowIsLaidOutUnderTheCutoutWhileTheBarIsHidden() {
        prefs().edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean("show_status_bar", false).apply();
        SettingsActivity activity = open();
        assertEquals(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES,
                activity.getWindow().getAttributes().layoutInDisplayCutoutMode);

        prefs().edit().putBoolean("show_status_bar", true).apply();
        idle();
        assertEquals("the window's own mode again", WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT,
                activity.getWindow().getAttributes().layoutInDisplayCutoutMode);
    }

    /**
     * The page starts under the status bar, or at the top of the screen while the user hides it, and an open page follows a
     * change: it kept its old room before (KI-71). Its list starts where its title ends.
     */
    @Test
    public void thePageStartsUnderTheStatusBarAndFollowsIt() {
        prefs().edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean("show_status_bar", true).apply();
        SettingsActivity activity = open();
        layOut(activity, phoneInsets(110, 100));
        assertPageStartsAt(activity, 110);

        prefs().edit().putBoolean("show_status_bar", false).apply();
        idle();
        layOut(activity, phoneInsets(0, 100));
        assertPageStartsAt(activity, 0);

        prefs().edit().putBoolean("show_status_bar", true).apply();
        idle();
        layOut(activity, phoneInsets(110, 100));
        assertPageStartsAt(activity, 110);
    }

    private static void assertPageStartsAt(SettingsActivity activity, int top) {
        View heading = (View) activity.findViewById(com.android.launcher66.R.id.layout_settings_title).getParent();
        RecyclerView list = list(activity.findViewById(android.R.id.content));
        int[] at = new int[2];
        heading.getLocationInWindow(at);
        assertEquals(top, at[1]);
        list.getLocationInWindow(at);
        assertEquals(top + heading.getHeight(), at[1]);
        assertEquals(0, list.getPaddingTop());
    }

    /**
     * The whole of it, as on the A55: a swipe down from the top edge brings the bar, which the window takes as its own at
     * once, and a swipe up under it hides it again. Before, the window waited for the system's transient bar, which it
     * never hears of, and there was no surface.
     */
    @Test
    public void aSwipeFromTheEdgeBringsTheBarAndOneUpUnderItHidesIt() {
        prefs().edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean("show_status_bar", false).apply();
        SettingsActivity activity = open();
        StatusBarPeek peek = activity.statusBar().peek();
        assertFalse(peek.peeking());

        long t = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 300, 5, 0);
        MotionEvent move = MotionEvent.obtain(t, t + 30, MotionEvent.ACTION_MOVE, 301, 80, 0);
        MotionEvent up = MotionEvent.obtain(t, t + 60, MotionEvent.ACTION_UP, 301, 140, 0);
        assertEquals(StatusBarPeek.Touch.PASS, activity.statusBar().filterTouch(down));
        assertEquals("the system's swipe: no row gets it", StatusBarPeek.Touch.CANCEL,
                activity.statusBar().filterTouch(move));
        assertEquals(StatusBarPeek.Touch.SWALLOW, activity.statusBar().filterTouch(up));
        idle();
        assertTrue("the window's own bar", peek.peeking());
        assertTrue(peek.surfaceBottom() > 0);

        int under = peek.surfaceBottom() - 5;
        MotionEvent down2 = MotionEvent.obtain(t + 500, t + 500, MotionEvent.ACTION_DOWN, 300, under, 0);
        MotionEvent move2 = MotionEvent.obtain(t + 500, t + 540, MotionEvent.ACTION_MOVE, 301, under - 60, 0);
        MotionEvent up2 = MotionEvent.obtain(t + 500, t + 560, MotionEvent.ACTION_UP, 301, under - 80, 0);
        activity.statusBar().filterTouch(down2);
        assertEquals(StatusBarPeek.Touch.CANCEL, activity.statusBar().filterTouch(move2));
        activity.statusBar().filterTouch(up2);
        idle();
        assertFalse("hidden at once", peek.peeking());
        for (MotionEvent e : new MotionEvent[]{down, move, up, down2, move2, up2}) {
            e.recycle();
        }
    }

    @Test
    public void aSwipeUpUnderTheShownBarHidesItAndNoRowGetsIt() {
        prefs().edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean("show_status_bar", false).apply();
        SettingsActivity activity = open();
        StatusBarPeek peek = activity.statusBar().peek();
        peek.peek("test");
        assertTrue(peek.peeking());
        int under = peek.surfaceBottom() - 5;

        long t = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 300, under, 0);
        MotionEvent move = MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_MOVE, 301, under - 60, 0);
        MotionEvent up = MotionEvent.obtain(t, t + 60, MotionEvent.ACTION_UP, 301, under - 80, 0);
        assertEquals(StatusBarPeek.Touch.PASS, activity.statusBar().filterTouch(down));
        assertEquals(StatusBarPeek.Touch.CANCEL, activity.statusBar().filterTouch(move));
        assertEquals(StatusBarPeek.Touch.SWALLOW, activity.statusBar().filterTouch(up));
        idle();
        assertFalse("hidden at once", peek.peeking());
        down.recycle();
        move.recycle();
        up.recycle();
    }
}

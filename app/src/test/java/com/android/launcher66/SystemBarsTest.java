package com.android.launcher66;

import static android.view.MotionEvent.ACTION_CANCEL;
import static android.view.MotionEvent.ACTION_DOWN;
import static android.view.MotionEvent.ACTION_MOVE;
import static android.view.MotionEvent.ACTION_UP;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inspector.WindowInspector;
import android.widget.FrameLayout;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * "System bars" on the launcher's window (SystemBars, SystemBarRules), on the Android the tests of views run on (14):
 * the defaults leave the window as it was, a hidden status bar is a transient one with the page under it, and both
 * bars can be transparent whether the status bar is shown or not.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class SystemBarsTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final int THEME_FLAGS = WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
            | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION;

    private ActivityController<Activity> mController;
    private Activity mActivity;
    private Window mWindow;
    private View mRoot;

    @Before
    public void setUp() {
        mController = Robolectric.buildActivity(Activity.class).setup();
        mController.windowFocusChanged(true);
        mActivity = mController.get();
        mWindow = mActivity.getWindow();
        // The launcher's theme (AppTheme): windowTranslucentStatus and windowTranslucentNavigation
        mWindow.addFlags(THEME_FLAGS);
        mRoot = new FrameLayout(mActivity);
        mActivity.setContentView(mRoot);
    }

    private int flags() {
        return mWindow.getAttributes().flags;
    }

    private WindowInsetsController controller() {
        return mWindow.getDecorView().getWindowInsetsController();
    }

    @Test
    public void theDefaultsLeaveTheWindowAsItWas() {
        int flags = flags();
        int status = mWindow.getStatusBarColor();
        int navigation = mWindow.getNavigationBarColor();
        int cutout = mWindow.getAttributes().layoutInDisplayCutoutMode;
        int behaviour = controller().getSystemBarsBehavior();

        SystemBars bars = new SystemBars(mWindow);
        bars.apply(true, false, false, 3);
        bars.attach(mRoot, null);
        bars.apply(true, false, false, 3);

        assertEquals(flags, flags());
        assertEquals(status, mWindow.getStatusBarColor());
        assertEquals(navigation, mWindow.getNavigationBarColor());
        assertEquals(cutout, mWindow.getAttributes().layoutInDisplayCutoutMode);
        assertEquals(behaviour, controller().getSystemBarsBehavior());
        assertEquals("the flags the root view always had", SystemBars.LAYOUT_FLAGS, mRoot.getSystemUiVisibility());
    }

    @Test
    public void aHiddenStatusBarComesForAWhileWithASwipeAndThePageLiesUnderIt() {
        SystemBars bars = new SystemBars(mWindow);
        bars.apply(false, false, false, 3);
        bars.attach(mRoot, null);

        assertEquals("not the flag with which one swipe opened the notifications", 0,
                flags() & WindowManager.LayoutParams.FLAG_FULLSCREEN);
        assertEquals(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE, controller().getSystemBarsBehavior());
        assertEquals(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES,
                mWindow.getAttributes().layoutInDisplayCutoutMode);

        bars.apply(true, false, false, 3);
        assertEquals(WindowInsetsController.BEHAVIOR_DEFAULT, controller().getSystemBarsBehavior());
        assertEquals(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT,
                mWindow.getAttributes().layoutInDisplayCutoutMode);
    }

    @Test
    public void fastResumeRestoresHiddenPolicyAndIconsButPreservesATimedReveal() {
        SystemBars bars = new SystemBars(mWindow);
        bars.apply(false, "transparent", "dark", false, 4);
        bars.attach(mRoot, null);
        StatusBarPeek peek = bars.peek();
        peek.setOnScreen(true);
        try {
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
            controller().setSystemBarsAppearance(0, light);
            controller().setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_DEFAULT);
            peek.onResume();
            assertEquals(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE,
                    controller().getSystemBarsBehavior());
            assertEquals(light, controller().getSystemBarsAppearance() & light);
            peek.peek("test");
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2000));
            peek.onResume();
            assertTrue(peek.peeking());
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2000));
            assertFalse(peek.peeking());
        } finally {
            peek.setOnScreen(false);
            bars.release();
        }
    }

    @Test
    public void theStatusBarIsTransparentAlsoWhileItIsHidden() {
        SystemBars bars = new SystemBars(mWindow);
        bars.apply(false, true, false, 3);
        bars.attach(mRoot, null);

        assertEquals(0, flags() & WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
        assertTrue((flags() & WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS) != 0);
        assertEquals(Color.TRANSPARENT, mWindow.getStatusBarColor());

        bars.apply(false, false, false, 3);
        assertTrue("the theme's scrim again", (flags() & WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS) != 0);
    }

    @Test
    public void withTransparencyTheSwipedInBarIsTheWindowsOwnAndGoesAgain() {
        SystemBars bars = new SystemBars(mWindow);
        bars.apply(false, true, false, 3);
        bars.attach(mRoot, null);
        assertTrue("the launcher's window has the focus", mRoot.hasWindowFocus());

        bars.onStatusBarControl(true);
        bars.onStatusBarControl(false); // a transient bar took the control of the status bar
        assertFalse("looked at a little later, when a focus that went has gone", bars.statusBarShownBySwipe());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(SystemBarRules.TRANSIENT_CHECK_MS));
        assertTrue("the window's own, transparent bar", bars.statusBarShownBySwipe());

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(SystemBarRules.hideDelayMs(3)));
        assertFalse("hidden again", bars.statusBarShownBySwipe());
    }

    @Test
    public void withoutTransparencyTheSwipedInBarIsTheWindowsOwnTooForTheUsersTime() {
        SystemBars bars = new SystemBars(mWindow);
        bars.apply(false, false, false, 7);
        bars.attach(mRoot, null);
        bars.onStatusBarControl(true);
        bars.onStatusBarControl(false);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(SystemBarRules.TRANSIENT_CHECK_MS));
        assertTrue("taken over, so that it stays the user's time", bars.statusBarShownBySwipe());
        // The takeover ran somewhere within the idle above: the times count from the end of it
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(SystemBarRules.hideDelayMs(3) + 1000));
        assertTrue("longer than the 3 s of before", bars.statusBarShownBySwipe());
        shadowOf(Looper.getMainLooper()).idleFor(
                Duration.ofMillis(SystemBarRules.hideDelayMs(7) - SystemBarRules.hideDelayMs(3) - 1000));
        assertFalse("hidden again after the user's seconds", bars.statusBarShownBySwipe());
    }

    @Test
    public void withoutTheFocusTheSystemsBarStays() {
        SystemBars bars = new SystemBars(mWindow);
        bars.apply(false, true, false, 3);
        bars.attach(mRoot, null);
        bars.onStatusBarControl(true);
        bars.onStatusBarControl(false);
        mController.windowFocusChanged(false); // the item menu, the notifications, another app
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(SystemBarRules.TRANSIENT_CHECK_MS));
        assertFalse(bars.statusBarShownBySwipe());
    }

    @Test
    public void theNavigationBarIsTransparentWithoutTheThemesScrimAndComesBack() {
        mWindow.setNavigationBarDividerColor(Color.BLUE);
        int navigation = mWindow.getNavigationBarColor();
        SystemBars bars = new SystemBars(mWindow);
        bars.apply(true, false, true, 3);

        assertEquals("the colour is ignored with this flag", 0,
                flags() & WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
        assertEquals(Color.TRANSPARENT, mWindow.getNavigationBarColor());
        assertEquals(Color.TRANSPARENT, mWindow.getNavigationBarDividerColor());
        assertFalse("no scrim over a transparent bar of buttons", mWindow.isNavigationBarContrastEnforced());

        bars.apply(true, false, false, 3);
        assertTrue((flags() & WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION) != 0);
        assertEquals(navigation, mWindow.getNavigationBarColor());
        assertEquals(Color.BLUE, mWindow.getNavigationBarDividerColor());
        assertTrue(mWindow.isNavigationBarContrastEnforced());
    }

    @Test
    public void thePageKeepsNoRoomForAHiddenStatusBar() {
        DragLayer layer = new DragLayer(mActivity, null);
        View page = new View(mActivity);
        layer.addView(page, new FrameLayout.LayoutParams(100, 100));

        layer.fitSystemWindows(new Rect(0, 60, 0, 48));
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) page.getLayoutParams();
        assertEquals(60, params.topMargin);
        assertEquals(48, params.bottomMargin);

        layer.setStatusBarHidden(true);
        layer.fitSystemWindows(new Rect(0, 60, 0, 48));
        assertEquals("the status bar's room is the page's", 0, params.topMargin);
        assertEquals("the navigation bar keeps its room", 48, params.bottomMargin);

        layer.setStatusBarHidden(false);
        layer.fitSystemWindows(new Rect(0, 60, 0, 48));
        assertEquals(60, params.topMargin);
    }

    @Test public void iconChoiceAndAutomaticContrast() {
        assertTrue(StatusBarStyle.darkInk("auto", Color.WHITE));
        assertFalse(StatusBarStyle.darkInk("auto", Color.BLACK));
        assertTrue(StatusBarStyle.darkInk("dark", Color.BLACK));
        assertFalse(StatusBarStyle.darkInk("light", Color.WHITE));
        SystemBars bars = new SystemBars(mWindow);
        bars.apply(true, "theme", "dark", false, 3);
        bars.attach(mRoot, null);
        assertTrue((controller().getSystemBarsAppearance() & WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS) != 0);
        bars.apply(true, "transparent", "light", false, 3);
        assertEquals(0, controller().getSystemBarsAppearance() & WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
        bars.release();
    }

    @Test public void legacyBooleanNeverBecomesAStringPreference() {
        android.content.SharedPreferences prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(mActivity);
        CreatorPrefs gated = CreatorPrefs.of(prefs);
        prefs.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true).putBoolean("transparent_statusbar", true).apply();
        assertEquals("transparent", StatusBarStyle.background(gated));
        prefs.edit().putBoolean("transparent_statusbar", false).apply();
        assertEquals("theme", StatusBarStyle.background(gated));
        prefs.edit().putString("status_bar_background", "system").apply();
        assertEquals("system", StatusBarStyle.background(gated));
    }

    private static View windowNamed(String title) {
        return WindowInspector.getGlobalWindowViews().stream()
                .filter(v -> v.getLayoutParams() instanceof WindowManager.LayoutParams lp
                        && title.contentEquals(lp.getTitle()) && lp.y == 0)
                .findFirst().orElseThrow();
    }

    private static void touch(View view, long down, long time, int action, int y) {
        MotionEvent event = MotionEvent.obtain(down, time, action, 100, y, 0);
        try {
            assertTrue(view.dispatchTouchEvent(event));
        } finally {
            event.recycle();
        }
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test public void sameEdgeFinishesTheRevealAndAcceptsTheNextSwipeWithoutWaitingForANewWindow() {
        List<String> gestures = new ArrayList<>();
        List<Integer> pane = new ArrayList<>();
        mRoot.setOnTouchListener((v, event) -> {
            pane.add(event.getActionMasked());
            return true;
        });
        StatusBarSurfaceWindows strips = new StatusBarSurfaceWindows(mActivity,
                (x, y) -> new TouchHandOn.Target(mRoot, "pane"),
                () -> List.of(new Rect(0, 0, 320, 500)),
                (verdict, fired, action, y, t) -> gestures.add(fired + "/" + action), () -> null);
        int[] preparations = {0};
        strips.setOnEdgeDown(() -> preparations[0]++);
        try {
            strips.hiddenEdge(89, 157, "start");
            shadowOf(Looper.getMainLooper()).idle();
            View edge = windowNamed("StatusBarSurface");
            assertFalse("a direct touch on a higher bar still needs its detector", strips.ownsDown());
            touch(edge, 0, 0, ACTION_DOWN, 120);
            assertEquals(1, preparations[0]);
            assertTrue("the forwarded DOWN has an owner", strips.ownsDown());
            touch(edge, 0, 40, ACTION_MOVE, 220);
            strips.cover(267, "reveal in progress");
            touch(edge, 0, 60, ACTION_UP, 230);
            assertSame(edge, windowNamed("StatusBarSurface"));
            assertEquals(List.of("NONE/2", "NONE/1"), gestures);
            assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL), pane);
            WindowManager.LayoutParams lower = WindowInspector.getGlobalWindowViews().stream()
                    .filter(v -> v != edge && v.getLayoutParams() instanceof WindowManager.LayoutParams)
                    .map(v -> (WindowManager.LayoutParams) v.getLayoutParams())
                    .filter(lp -> "StatusBarSurface".contentEquals(lp.getTitle()))
                    .findFirst().orElseThrow();
            assertEquals(157, lower.y);
            assertEquals(267, lower.y + lower.height);

            touch(edge, 100, 100, ACTION_DOWN, 130);
            touch(edge, 100, 140, ACTION_MOVE, 60);
            strips.hiddenEdge(89, 157, "hiding");
            touch(edge, 100, 160, ACTION_UP, 5);
            assertSame(edge, windowNamed("StatusBarSurface"));
            touch(edge, 180, 180, ACTION_DOWN, 10);
            assertEquals(2, preparations[0]);
            touch(edge, 180, 220, ACTION_UP, 100);
            assertEquals(List.of("NONE/2", "NONE/1", "HIDE_BAR/2", "HIDE_BAR/1", "NONE/1"), gestures);
            assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL, ACTION_DOWN, ACTION_CANCEL, ACTION_DOWN, ACTION_CANCEL), pane);
            assertFalse(strips.ownsDown());
            strips.cover(0, "bar always shown or input monitor active");
            assertFalse(edge.isAttachedToWindow());
        } finally {
            strips.release();
        }
    }

    @Test public void aDirectPaneSwipeRevealsTheBarButAForwardedDownHasOnlyOneOwner() {
        List<Integer> child = new ArrayList<>();
        List<Integer> gestures = new ArrayList<>();
        int[] pageChecks = {0};
        StatusBarSurfaceWindows strips = new StatusBarSurfaceWindows(mActivity,
                (x, y) -> new TouchHandOn.Target(mRoot, "pane"), List::of,
                (verdict, fired, action, y, t) -> gestures.add(action),
                () -> { pageChecks[0]++; return null; });
        FrameLayout pane = strips.newPaneRoot();
        View display = new View(mActivity);
        display.setOnTouchListener((v, event) -> {
            child.add(event.getActionMasked());
            if (event.getActionMasked() == ACTION_DOWN) v.getParent().requestDisallowInterceptTouchEvent(true);
            return true;
        });
        pane.addView(display);
        mActivity.setContentView(pane);
        mRoot = pane;
        try {
            strips.hiddenEdge(89, 157, "start");
            shadowOf(Looper.getMainLooper()).idle();
            assertTrue(strips.covering());
            // Samsung 16:32:28.018: the dispatcher chose the pane after the edge's first draw.
            touch(pane, 0, 0, ACTION_DOWN, 120);
            touch(pane, 0, 35, ACTION_MOVE, 190);
            touch(pane, 0, 76, ACTION_UP, 220);
            assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL), child);
            assertEquals(List.of(ACTION_MOVE, ACTION_UP), gestures);
            assertEquals("below the actual bar, no paging", 0, pageChecks[0]);

            child.clear();
            gestures.clear();
            touch(pane, 100, 100, ACTION_DOWN, 157);
            touch(pane, 100, 160, ACTION_UP, 260);
            assertEquals(List.of(ACTION_DOWN, ACTION_UP), child);
            assertTrue(gestures.isEmpty());

            View edge = windowNamed("StatusBarSurface");
            touch(edge, 200, 200, ACTION_DOWN, 75);
            touch(edge, 200, 250, ACTION_UP, 190);
            assertEquals("only the edge checked paging", 1, pageChecks[0]);
            assertEquals(List.of(ACTION_UP), gestures);
            strips.release();
            touch(pane, 300, 300, ACTION_DOWN, 120);
            touch(pane, 300, 350, ACTION_UP, 230);
            assertEquals("no detection after stop", List.of(ACTION_UP), gestures);
        } finally {
            strips.release();
        }
    }

    @Test public void theFirstTouchKeepsTheEdgeWindowWhereNoMonitorCanRun() {
        List<String> gestures = new ArrayList<>();
        StatusBarSurfaceWindows strips = new StatusBarSurfaceWindows(mActivity,
                (x, y) -> new TouchHandOn.Target(mRoot, "pane"), List::of,
                (verdict, fired, action, y, t) -> gestures.add(fired + "/" + action), () -> null);
        try {
            strips.hiddenEdge(89, 157, "start");
            shadowOf(Looper.getMainLooper()).idle();
            View edge = windowNamed("StatusBarSurface");
            strips.onHomeTouched();
            shadowOf(Looper.getMainLooper()).idle();
            assertSame(edge, windowNamed("StatusBarSurface"));
            assertFalse("no monitor: the home's own gestures stay as they are", strips.monitorOwns(10));
            touch(edge, 0, 0, ACTION_DOWN, 20);
            touch(edge, 0, 40, ACTION_MOVE, 120);
            touch(edge, 0, 60, ACTION_UP, 130);
            assertEquals(List.of("NONE/2", "NONE/1"), gestures);
        } finally {
            strips.release();
        }
    }

    @Test public void shortAndLongTouchesStayWithThePaneAcrossVisibilityChanges() {
        List<Integer> pane = new ArrayList<>();
        mRoot.setOnTouchListener((v, event) -> {
            pane.add(event.getActionMasked());
            return true;
        });
        StatusBarSurfaceWindows strips = new StatusBarSurfaceWindows(mActivity,
                (x, y) -> new TouchHandOn.Target(mRoot, "pane"), List::of,
                (verdict, fired, action, y, t) -> org.junit.Assert.fail("Unexpected swipe " + fired), () -> null);
        try {
            strips.hiddenEdge(89, 157, "start");
            shadowOf(Looper.getMainLooper()).idle();
            View edge = windowNamed("StatusBarSurface");
            touch(edge, 0, 0, ACTION_DOWN, 120);
            strips.cover(267, "shown");
            touch(edge, 0, 60, ACTION_UP, 120);
            touch(edge, 100, 100, ACTION_DOWN, 120);
            strips.hiddenEdge(89, 157, "timeout");
            long afterHold = 101L + android.view.ViewConfiguration.getLongPressTimeout();
            touch(edge, 100, afterHold, ACTION_MOVE, 235);
            touch(edge, 100, afterHold + 20, ACTION_UP, 235);
            assertEquals(List.of(ACTION_DOWN, ACTION_UP, ACTION_DOWN, ACTION_MOVE, ACTION_UP), pane);
        } finally {
            strips.release();
        }
    }

    @Test public void hiddenAndShownStatusWindowsRetireWithoutLeavingASecondGestureOwner() {
        java.util.List<TopEdgeSwipe.Verdict> gestures = new java.util.ArrayList<>();
        StatusBarSurfaceWindows strips = new StatusBarSurfaceWindows(mActivity,
                (x, y) -> new TouchHandOn.Target(mRoot, "home"),
                () -> java.util.List.of(new Rect(0, 0, 320, 500)),
                (verdict, fired, action, y, t) -> gestures.add(verdict), () -> null);
        try {
            strips.hiddenEdge(80, 140, "test");
            shadowOf(Looper.getMainLooper()).idle();
            assertTrue(strips.covering());
            View edge = windowNamed("StatusBarSurface");
            assertEquals(140, edge.getLayoutParams().height);
            MotionEvent down = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 100, 120, 0);
            MotionEvent up = MotionEvent.obtain(0, 80, MotionEvent.ACTION_UP, 100, 240, 0);
            try {
                edge.dispatchTouchEvent(down);
                edge.dispatchTouchEvent(up);
                shadowOf(Looper.getMainLooper()).idle();
                assertEquals(java.util.List.of(TopEdgeSwipe.Verdict.CANCEL), gestures);
            } finally {
                down.recycle();
                up.recycle();
            }
            strips.cover(240, "test");
            assertFalse(strips.covering());
            strips.hiddenEdge(80, 140, "test");
            assertTrue(strips.covering());
        } finally {
            strips.release();
        }
        assertFalse(strips.covering());
    }

    @Test public void homeThemeIsReadyBeforeTheFirstSwipeAndStaysOffScreenBetweenSwipes() {
        SystemBars bars = new SystemBars(mWindow);
        bars.apply(false, "theme", "dark", false, 4);
        bars.attach(mRoot, null);
        StatusBarPeek peek = bars.peek();
        peek.setOnScreen(true);
        try {
            shadowOf(Looper.getMainLooper()).idle();
            View fill = windowNamed("LauncherStatusBarBackground");
            assertTrue(fill.isAttachedToWindow());
            assertEquals(-peek.barHeight(), fill.getTranslationY(), .01f);
            peek.onEdgeSwipe();
            assertSame(fill, windowNamed("LauncherStatusBarBackground"));
            assertEquals(0f, fill.getTranslationY(), .01f);
            peek.hidePeek("test");
            shadowOf(Looper.getMainLooper()).idle();
            assertSame(fill, windowNamed("LauncherStatusBarBackground"));
            assertEquals(-peek.barHeight(), fill.getTranslationY(), .01f);
            peek.setOnScreen(false);
            assertFalse(fill.isAttachedToWindow());
        } finally {
            peek.setOnScreen(false);
            bars.release();
        }
    }

    @Test public void themeIsOpaqueAbovePanesAndItsStripParksWhenHiddenAndRetiresWhenTransparent() {
        StatusBarStyle style = new StatusBarStyle(mWindow, Color.WHITE);
        style.apply("theme", "auto");
        style.progress(1f, 89, true);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        View fill = style.fillForTest();
        assertTrue(fill.isAttachedToWindow());
        WindowManager.LayoutParams lp = (WindowManager.LayoutParams) fill.getLayoutParams();
        assertEquals(89, lp.height);
        assertTrue((lp.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0);
        int color = ((android.graphics.drawable.ColorDrawable) fill.getBackground()).getColor();
        assertEquals(255, Color.alpha(color));
        assertEquals(StatusBarSampler.blend(new int[]{Color.WHITE}, ThemeAccent.color(mActivity)), color);
        style.progress(0.5f, 89, true);
        assertEquals(-44.5f, fill.getTranslationY(), .01f);
        style.progress(0f, 89, true);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertTrue(fill.isAttachedToWindow());
        assertEquals(-89f, fill.getTranslationY(), .01f);
        style.progress(1f, 89, true);
        shadowOf(Looper.getMainLooper()).idle();
        assertSame(fill, style.fillForTest());
        assertTrue(style.fillForTest().isAttachedToWindow());
        style.apply("transparent", "dark");
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertFalse(fill.isAttachedToWindow());
        style.release();
    }

    private static long windowsNamed(String title) {
        return WindowInspector.getGlobalWindowViews().stream()
                .filter(v -> v.getLayoutParams() instanceof WindowManager.LayoutParams lp
                        && title.contentEquals(lp.getTitle()) && v.isAttachedToWindow())
                .count();
    }

    private boolean lightStatusBar() {
        return (controller().getSystemBarsAppearance() & WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS) != 0;
    }

    @Test public void theHomesStatusBarKeepsTheThemeUntilItIsStableAndThenChangesOnce() {
        // The owner, 2026-12-19: with every step of the load the bar changed its colour
        int flags = flags();
        int status = mWindow.getStatusBarColor();
        boolean light = lightStatusBar();
        SystemBars bars = new SystemBars(mWindow);
        bars.holdStyleUntilStable();
        bars.setWallpaperColor(Color.BLUE);
        bars.apply(true, "theme", "dark", false, 3);
        bars.attach(mRoot, null);
        StatusBarPeek peek = bars.peek();
        peek.setOnScreen(true);
        try {
            shadowOf(Looper.getMainLooper()).idle();
            bars.setWallpaperColor(Color.RED);
            bars.setBackdrop(Color.GREEN);
            shadowOf(Looper.getMainLooper()).idle();
            assertTrue(bars.styleHeld());
            assertEquals("the window's bar is the theme's", flags, flags());
            assertEquals(status, mWindow.getStatusBarColor());
            assertEquals("the icons keep the theme's tint", light, lightStatusBar());
            assertEquals("no fill window", 0, windowsNamed("LauncherStatusBarBackground"));

            bars.releaseStyle();
            shadowOf(Looper.getMainLooper()).idle();
            assertFalse(bars.styleHeld());
            assertEquals(0, flags() & WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
            assertTrue("dark icons, as chosen", lightStatusBar());
            View fill = windowNamed("LauncherStatusBarBackground");
            assertEquals("the latest wallpaper colour, at once", Color.RED,
                    ((android.graphics.drawable.ColorDrawable) fill.getBackground()).getColor());
            bars.releaseStyle();
            assertSame("a second release changes nothing", fill, windowNamed("LauncherStatusBarBackground"));
        } finally {
            peek.setOnScreen(false);
            bars.release();
        }
    }

    @Test public void aSampledColourIsMeasuredBeforeTheHeldStyleComes() {
        SystemBars bars = new SystemBars(mWindow);
        bars.holdStyleUntilStable();
        // No wallpaper colour: the colour is measured from the screen
        bars.apply(true, "theme", "auto", false, 3);
        bars.attach(mRoot, null);
        StatusBarPeek peek = bars.peek();
        peek.setOnScreen(true);
        try {
            shadowOf(Looper.getMainLooper()).idle();
            bars.releaseStyle();
            shadowOf(Looper.getMainLooper()).idle();
            // The measurement does not come here: the style comes at the time limit, not before
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(StatusBarStyle.RELEASE_MEASURE_MAX_MS - 50));
            assertEquals(0, windowsNamed("LauncherStatusBarBackground"));
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100));
            assertFalse(bars.styleHeld());
            assertEquals(1, windowsNamed("LauncherStatusBarBackground"));
        } finally {
            peek.setOnScreen(false);
            bars.release();
        }
    }

    @Test public void theFillIsRaisedOverANewSiblingWithoutAGap() {
        // The A55, 2026-12-19 21:24: removed and added again, the bar flickered at every swipe of the drawer
        StatusBarStyle style = new StatusBarStyle(mWindow, Color.WHITE);
        style.setWallpaperColor(Color.BLUE);
        style.apply("theme", "dark");
        style.progress(1f, 89, false);
        shadowOf(Looper.getMainLooper()).idle();
        View old = style.fillForTest();
        assertTrue(old.isAttachedToWindow());
        WindowManager.LayoutParams sibling = new WindowManager.LayoutParams(
                ((WindowManager.LayoutParams) old.getLayoutParams()).type);
        StatusBarStyle.raiseAbove(mWindow.getWindowManager(), sibling);
        View raised = style.fillForTest();
        assertTrue("a new strip", raised != old);
        assertTrue("the old one stays until the new one has drawn", old.isAttachedToWindow());
        assertEquals(((android.graphics.drawable.ColorDrawable) old.getBackground()).getColor(),
                ((android.graphics.drawable.ColorDrawable) raised.getBackground()).getColor());
        assertEquals(old.getTranslationY(), raised.getTranslationY(), .01f);
        assertEquals(89, raised.getLayoutParams().height);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(StatusBarStyle.RAISED_OLD_STRIP_MAX_MS + 50));
        assertFalse("then it goes", old.isAttachedToWindow());
        assertTrue(raised.isAttachedToWindow());
        assertSame(raised, style.fillForTest());
        style.release();
        assertFalse(raised.isAttachedToWindow());
    }
}

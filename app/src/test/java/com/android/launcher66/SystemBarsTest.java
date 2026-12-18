package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Looper;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.time.Duration;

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
        int navigation = mWindow.getNavigationBarColor();
        SystemBars bars = new SystemBars(mWindow);
        bars.apply(true, false, true, 3);

        assertEquals("the colour is ignored with this flag", 0,
                flags() & WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
        assertEquals(Color.TRANSPARENT, mWindow.getNavigationBarColor());
        assertFalse("no scrim over a transparent bar of buttons", mWindow.isNavigationBarContrastEnforced());

        bars.apply(true, false, false, 3);
        assertTrue((flags() & WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION) != 0);
        assertEquals(navigation, mWindow.getNavigationBarColor());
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

    @Test public void hiddenAndShownStatusWindowsRetireWithoutLeavingASecondGestureOwner() {
        StatusBarSurfaceWindows strips = new StatusBarSurfaceWindows(mActivity,
                (x, y) -> new TouchHandOn.Target(mRoot, "home"),
                () -> java.util.List.of(new Rect(0, 0, 320, 500)),
                (verdict, fired, action, y, t) -> {}, () -> null);
        try {
            strips.hiddenEdge(80, "test");
            assertTrue(strips.covering());
            strips.cover(240, "test");
            assertFalse(strips.covering());
            strips.hiddenEdge(80, "test");
            assertTrue(strips.covering());
        } finally {
            strips.release();
        }
        assertFalse(strips.covering());
    }

    @Test public void themeIsOpaqueAbovePanesAndItsStripRetiresWhenHiddenOrTransparent() {
        StatusBarStyle style = new StatusBarStyle(mWindow, Color.WHITE);
        style.apply("theme", "auto");
        style.progress(1f, 89);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        View fill = style.fillForTest();
        assertTrue(fill.isAttachedToWindow());
        WindowManager.LayoutParams lp = (WindowManager.LayoutParams) fill.getLayoutParams();
        assertEquals(89, lp.height);
        assertTrue((lp.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0);
        int color = ((android.graphics.drawable.ColorDrawable) fill.getBackground()).getColor();
        assertEquals(255, Color.alpha(color));
        assertEquals(StatusBarSampler.blend(new int[]{Color.WHITE}, ThemeAccent.color(mActivity)), color);
        style.progress(0.5f, 89);
        assertEquals(-44.5f, fill.getTranslationY(), .01f);
        style.progress(0f, 89);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertFalse(fill.isAttachedToWindow());
        org.junit.Assert.assertNull(style.fillForTest());
        style.progress(1f, 89);
        shadowOf(Looper.getMainLooper()).idle();
        org.junit.Assert.assertNotSame(fill, style.fillForTest());
        assertTrue(style.fillForTest().isAttachedToWindow());
        style.apply("transparent", "dark");
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertFalse(fill.isAttachedToWindow());
        style.release();
    }
}

package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.util.ReflectionHelpers.getField;
import static org.robolectric.util.ReflectionHelpers.setField;

import android.app.Application;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inspector.WindowInspector;

import com.android.launcher66.settings.Keys;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;

/** The page indicator's window: that the start has no part in it, what it lies above, and what it follows. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "w1280dp-h720dp-land-mdpi")
public class HomePageIndicatorTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final int PAGES = 4;

    private Application app;
    private Launcher home;
    private HomePrefs prefs;

    @Before public void setup() {
        app = RuntimeEnvironment.getApplication();
        prefs = HomePrefs.of(app);
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.PAGE_INDICATOR, true).apply();
        ReflectionHelpers.setStaticField(HomePageIndicator.class, "sInstance", null);
        home = launcher();
    }

    private Launcher launcher() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 720, 1280, 1280, 720, 1280, 720);
        launcher.mPrefs = prefs;
        setField(launcher, "mDragController", new DragController(launcher));
        launcher.mDragLayer = new DragLayer(launcher, null);
        launcher.mWorkspace = new Workspace(launcher, null);
        while (launcher.mWorkspace.getChildCount() < PAGES) launcher.mWorkspace.addView(new CellLayout(launcher));
        ReflectionHelpers.<Rect>getField(launcher.mWorkspace, "mViewport").set(0, 0, 1280, 720);
        // The window of an activity on the screen, without the launcher's own start
        View decor = launcher.getWindow().getDecorView();
        launcher.getWindowManager().addView(decor, new WindowManager.LayoutParams(1280, 720,
                WindowManager.LayoutParams.TYPE_BASE_APPLICATION, 0, PixelFormat.OPAQUE));
        Launcher.mLauncher = launcher;
        launcher.mWorkspaceLoading = false;
        idle(100);
        return launcher;
    }

    @After public void end() {
        HomePageIndicator.turned(app, false);
        Launcher.mLauncher = null;
    }

    private static void idle(long ms) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private static HomePageIndicator indicator() {
        return ReflectionHelpers.getStaticField(HomePageIndicator.class, "sInstance");
    }

    private static View strip() {
        return indicator() == null ? null : getField(indicator(), "mStrip");
    }

    /** Started, and the home in front long enough. */
    private View shown() {
        HomePageIndicator.start(app);
        indicator().onActivityResumed(home);
        idle(6_000);
        assertNotNull(strip());
        return strip();
    }

    private void launcherDraws() {
        home.getWindow().getDecorView().getViewTreeObserver().dispatchOnPreDraw();
    }

    // ---------------------------------------------------------------- the start has no part in it

    @Test public void offNothingIsMade() {
        prefs.edit().remove(Keys.PAGE_INDICATOR).apply();
        HomePageIndicator.start(app);
        assertNull(indicator());
    }

    @Test public void itWaitsForTheHomeToBeBoundAndSomeMore() {
        home.mWorkspaceLoading = true;
        HomePageIndicator.start(app);
        indicator().onActivityResumed(home);
        idle(30_000);
        assertNull("the home is still loading", strip());
        home.mWorkspaceLoading = false;
        idle(1_000);
        assertNull("just bound", strip());
        idle(3_000);
        assertNotNull(strip());
    }

    @Test public void aNewActivityOfTheLauncherIsAStartOfItsOwn() {
        View old = shown();
        indicator().onActivityPaused(home);
        indicator().onActivityDestroyed(home);
        assertFalse(old.isAttachedToWindow());
        Launcher next = launcher();
        next.mWorkspaceLoading = true;
        indicator().onActivityCreated(next, null);
        indicator().onActivityResumed(next);
        idle(10_000);
        assertNull(strip());
        next.mWorkspaceLoading = false;
        idle(4_000);
        assertNotNull(strip());
    }

    @Test public void theLauncherLeavingBeforeItIsUpLeavesNothing() {
        HomePageIndicator.start(app);
        indicator().onActivityResumed(home);
        idle(200);
        indicator().onActivityPaused(home);
        idle(10_000);
        assertNull(strip());
    }

    // ---------------------------------------------------------------- the window

    @Test public void itTakesNoTouchAndLiesInTheLayerOfTheBars() {
        View strip = shown();
        WindowManager.LayoutParams params = (WindowManager.LayoutParams) strip.getLayoutParams();
        int through = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        assertEquals(through, params.flags & through);
        assertEquals(WindowLayers.type(WindowLayers.Window.PAGE_INDICATOR), params.type);
        assertEquals(WindowManager.LayoutParams.MATCH_PARENT, params.width);
        assertEquals(Gravity.TOP | Gravity.LEFT, params.gravity);
        Point screen = LauncherApplication.getRealScreenSize();
        PageIndicatorLook look = PageIndicatorLook.of(home, prefs);
        assertEquals(look.containerHeight(screen), params.height);
        assertEquals(look.top(home, prefs, screen), params.y);
    }

    @Test public void itFollowsThePagesInTheSameDraw() {
        View strip = shown();
        assertEquals(PAGES, (int) getField(strip, "pages"));
        for (int scroll : new int[] {0, 320, 1280, 3 * 1280}) {
            setField(home.mWorkspace, "mUnboundedScrollX", scroll);
            launcherDraws();
            assertEquals(scroll / 1280f, getField(strip, "position"), 0f);
        }
        setField(home.mWorkspace, "mUnboundedScrollX", 3 * 1280 + 640);
        launcherDraws();
        assertEquals("no further than the last page", 3f, getField(strip, "position"), 0f);
        prefs.edit().putBoolean("infinite_scroll", true).apply();
        launcherDraws();
        assertEquals("on the ring half way to the first", 3.5f, getField(strip, "position"), 0f);
        assertTrue(getField(strip, "ring"));
    }

    @Test public void itIsAwayWithTheDrawerAndBackWithTheHome() {
        View strip = shown();
        assertEquals(View.VISIBLE, strip.getVisibility());
        home.mState = Launcher.State.APPS_CUSTOMIZE;
        launcherDraws();
        assertEquals(View.INVISIBLE, strip.getVisibility());
        home.mState = Launcher.State.WORKSPACE;
        launcherDraws();
        assertEquals(View.VISIBLE, strip.getVisibility());
    }

    @Test public void aBarAddedLaterGoesUnderItAndNothingElseDoes() {
        View strip = shown();
        idle(3_000);
        launcherDraws();
        idle(100);
        assertSame("alone it stays as it is", strip, strip());

        WindowManager.LayoutParams own = (WindowManager.LayoutParams) strip.getLayoutParams();
        window(WindowLayers.type(WindowLayers.Window.PANE), own);
        idle(1_000);
        launcherDraws();
        idle(100);
        assertSame("a pane is in a lower layer", strip, strip());

        View bar = window(WindowLayers.type(WindowLayers.Window.AUTO_HIDE_BAR), own);
        idle(1_000);
        launcherDraws();
        idle(1_000);
        View raised = strip();
        assertNotSame(strip, raised);
        assertFalse("the old one is away", strip.isAttachedToWindow());
        assertTrue(WindowInspector.getGlobalWindowViews().indexOf(raised)
                > WindowInspector.getGlobalWindowViews().indexOf(bar));
        launcherDraws();
        idle(3_000);
        assertSame("once", raised, strip());
    }

    @Test public void turnedOffWhileItIsAddedAgainBothWindowsGo() {
        View strip = shown();
        ReflectionHelpers.callInstanceMethod(indicator(), "raise");
        View raised = strip();
        assertNotSame(strip, raised);
        assertTrue("the old one is there until the new one has drawn", strip.isAttachedToWindow());
        HomePageIndicator.turned(app, false);
        assertFalse(strip.isAttachedToWindow());
        assertFalse(raised.isAttachedToWindow());
        idle(1_000);
    }

    private View window(int type, WindowManager.LayoutParams place) {
        View view = new View(home);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(1280, place.height, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.y = place.y;
        home.getWindowManager().addView(view, params);
        return view;
    }

    // ---------------------------------------------------------------- the settings

    @Test public void backFromTheSettingsItHasTheNewLook() {
        View strip = shown();
        indicator().onActivityPaused(home);
        prefs.edit().putString(Keys.PAGE_INDICATOR_STYLE, PageIndicatorStyle.LINE.id)
                .putInt(Keys.PAGE_INDICATOR_SIZE, 200).putFloat(Keys.PAGE_INDICATOR_PLACE, 0f).apply();
        indicator().onActivityResumed(home);
        idle(50);
        assertSame(strip, strip());
        WindowManager.LayoutParams params = (WindowManager.LayoutParams) strip.getLayoutParams();
        assertEquals(0, params.y);
        Point screen = LauncherApplication.getRealScreenSize();
        assertEquals(PageIndicatorGeometry.containerHeight(PageIndicatorLook.standardBar(screen), 200), params.height);
    }

    @Test public void theSwitchTurnsItOffAndOn() {
        View strip = shown();
        indicator().onActivityPaused(home);
        HomePageIndicator.turned(app, false);
        assertNull(indicator());
        assertFalse(strip.isAttachedToWindow());

        HomePageIndicator.turned(app, true);
        indicator().onActivityResumed(home);
        idle(700);
        assertNotNull("no start to wait for", strip());
    }

    @Test public void theStockLayoutHasNone() {
        View strip = shown();
        indicator().onActivityPaused(home);
        prefs.edit().putBoolean(Keys.USER_LAYOUT, false).apply();
        indicator().onActivityResumed(home);
        idle(5_000);
        assertNull(strip());
        assertFalse(strip.isAttachedToWindow());
    }
}

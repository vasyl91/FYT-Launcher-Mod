package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Looper;
import android.view.Display;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;

import com.syu.util.WindowHost;
import org.robolectric.util.ReflectionHelpers;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * The drawer's picture moves above the PiP panes in a window of the top layer that takes no touch (D-146); the drawer
 * stops drawing in its own window only once the picture is on the screen, and the overlay goes two frames after it is let
 * go, unless it is shown again meanwhile.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class DrawerOverlayTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    /** A window manager that records its windows. */
    private static final class Recorder implements WindowManager {
        final List<View> windows = new ArrayList<>();
        final List<LayoutParams> params = new ArrayList<>();
        int adds;

        @Override
        public void addView(View view, ViewGroup.LayoutParams p) {
            adds++;
            windows.add(view);
            params.add((LayoutParams) p);
        }

        @Override
        public void updateViewLayout(View view, ViewGroup.LayoutParams p) {
        }

        @Override
        public void removeView(View view) {
            removeViewImmediate(view);
        }

        @Override
        public void removeViewImmediate(View view) {
            int i = windows.indexOf(view);
            if (i >= 0) {
                windows.remove(i);
                params.remove(i);
            }
        }

        @Override
        public Display getDefaultDisplay() {
            return null;
        }
    }

    private final Recorder mWindows = new Recorder();
    private View mDrawer;
    private DrawerOverlay mOverlay;
    private int mShown;
    private int mFailed;

    private static void idle(long ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    @Before
    public void setUp() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        mDrawer = new View(activity);
        root.addView(mDrawer, new FrameLayout.LayoutParams(800, 1200));
        activity.setContentView(root);
        idle(100);
        mOverlay = new DrawerOverlay(activity, mWindows);
    }

    private void show() {
        assertTrue(mOverlay.show(mDrawer, mDrawer::draw, new DrawerWallpaper().snapshot(0.5f), () -> mShown++, () -> mFailed++));
        idle(0);
    }

    /** The drawer's own window draws nothing meanwhile, so what changes in it has to be asked for here (DrawerIcons). */
    @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void aPictureThatComesWhileTheDrawerSlidesInIsDrawn() {
        DrawerOverlay overlay = new DrawerOverlay((Activity) mDrawer.getContext());
        overlay.refresh();
        int[] draws = {0};
        assertTrue(overlay.show(mDrawer, canvas -> draws[0]++, null, () -> {}, () -> {}));
        idle(50);
        View content = ((ViewGroup) ((ViewGroup) overlay.rootForTest()).getChildAt(0)).getChildAt(0);
        content.draw(new Canvas(Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)));
        assertFalse(content.isDirty());
        overlay.follow(100, 1, .5f);
        assertFalse("moving it draws nothing anew", content.isDirty());
        overlay.refresh();
        assertTrue(content.isDirty());
        overlay.releaseNow();
        overlay.refresh();
    }

    @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void closingTheDrawerLeavesTheFixedThemeStripInPlaceAndClearFromTheFirstFrame() {
        Activity activity = (Activity) mDrawer.getContext();
        StatusBarStyle style = new StatusBarStyle(activity.getWindow(), Color.WHITE);
        DrawerOverlay overlay = new DrawerOverlay(activity);
        try {
            style.setWallpaperColor(Color.BLUE);
            style.apply("theme", "dark");
            style.progress(1f, 60, false);
            idle(50);
            View strip = style.fillForTest();
            assertNotNull(strip);
            assertEquals(60, StatusBarStyle.fixedFillHeight(activity.getWindowManager()));
            assertTrue(overlay.show(mDrawer, canvas -> canvas.drawColor(Color.RED), null, () -> {}, () -> {}));
            overlay.follow(0, 1, .5f);
            idle(50);
            assertTrue(strip == style.fillForTest());
            View frame = overlay.rootForTest();
            Bitmap image = Bitmap.createBitmap(frame.getWidth(), frame.getHeight(), Bitmap.Config.ARGB_8888);
            for (float offset : new float[]{0f, 90f}) {
                overlay.follow(offset, 1, .5f);
                image.eraseColor(Color.TRANSPARENT);
                frame.draw(new Canvas(image));
                assertEquals(0, Color.alpha(image.getPixel(100, 59)));
                assertTrue(Color.alpha(image.getPixel(100, 60)) > 0);
            }
            overlay.releaseNow();
            assertTrue(strip == style.fillForTest());
            assertTrue(strip.isAttachedToWindow());
            style.progress(1f, 60, true);
            assertEquals(0, StatusBarStyle.fixedFillHeight(activity.getWindowManager()));
            style.progress(1f, 60, false);
            style.apply("transparent", "dark");
            assertEquals(0, StatusBarStyle.fixedFillHeight(activity.getWindowManager()));
        } finally {
            overlay.releaseNow();
            style.release();
        }
    }

    @Test
    public void theOverlayLiesAboveThePanesAndTakesNoTouch() {
        show();
        assertEquals(1, mWindows.windows.size());
        WindowManager.LayoutParams params = mWindows.params.get(0);
        assertEquals(WindowLayers.ABOVE_SUB_PANEL, params.type);
        assertTrue(params.type > WindowLayers.PANEL);
        assertTrue("no touch", (params.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0);
        assertTrue("no focus", (params.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0);
        assertEquals(0, params.windowAnimations);
    }

    @Test
    public void theDrawerStopsDrawingOnlyOnceThePictureIsOnTheScreen() {
        show();
        assertEquals("not before its frame", 0, mShown);
        assertFalse(mOverlay.onScreen());
        mOverlay.frameDrawnForTest();
        assertEquals("the frame after", 0, mShown);
        idle(50);
        assertEquals(1, mShown);
        assertTrue(mOverlay.onScreen());
        assertEquals(0, mFailed);
    }

    @Test
    public void thePictureFollowsTheDrawer() {
        show();
        mOverlay.follow(300f, 0.5f, 0.2f);
        View picture = mOverlay.pictureForTest();
        assertNotNull(picture);
        assertEquals(300f, picture.getTranslationY(), 0f);
        assertEquals(0.5f, picture.getAlpha(), 0f);
    }

    @Test
    public void aReleasedOverlayWaitsForTheDrawerAndFades() {
        show();
        mOverlay.frameDrawnForTest();
        idle(50);
        mOverlay.releaseAfter(mDrawer);
        assertEquals("still there for the drawer's own frame", 1, mWindows.windows.size());
        // The recording window manager never attaches a renderer. Submit the drawer frame explicitly.
        mOverlay.frameDrawnForTest();
        idle(20);
        assertTrue(mWindows.windows.isEmpty());
        assertFalse(mOverlay.active());
    }

    /** A close cut by an opening lets the overlay go and shows it again in one turn: the window stays. */
    @Test
    public void aShowBeforeItGoesKeepsTheWindow() {
        show();
        mOverlay.frameDrawnForTest();
        idle(50);
        mOverlay.releaseAfter(mDrawer);
        show();
        idle(100);
        assertEquals(1, mWindows.windows.size());
        assertEquals("added once", 1, mWindows.adds);
        assertEquals("already submitted, no extra wait for closing", 2, mShown);
        assertTrue(mOverlay.active());
    }

    @Test public void videoStaysInPlaceButTouchesReachTheDrawerUntilRelease() {
        WindowHost host = new WindowHost((Activity) mDrawer.getContext());
        for (String name : List.of("first", "dual")) {
            Object pane = ReflectionHelpers.getField(host, name);
            java.util.concurrent.atomic.AtomicBoolean visible = ReflectionHelpers.getField(pane, "visible");
            visible.set(true);
            ReflectionHelpers.setField(pane, "wm", mWindows);
            ReflectionHelpers.setField(pane, "root", mDrawer.getParent());
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams();
            lp.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            ReflectionHelpers.setField(pane, "lp", lp);
            host.setDrawerAbove(true);
            assertTrue((lp.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0);
            assertTrue(visible.get());
            host.setDrawerAbove(false);
            assertEquals(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, lp.flags);
            visible.set(false);
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void staticWallpaperKeepsItsPixelsThroughHandoffAndTheNextClose() {
        AppsCustomizeTabHost host = new AppsCustomizeTabHost(mDrawer.getContext(), null);
        host.layout(0, 0, 40, 60);
        DrawerWallpaper wallpaper = new DrawerWallpaper();
        Bitmap image = Bitmap.createBitmap(80, 60, Bitmap.Config.ARGB_8888);
        image.eraseColor(0xff937755);
        image.setPixel(50, 20, 0xff143758);
        ReflectionHelpers.setField(wallpaper, "bitmap", image);
        host.setDrawerWallpaper(wallpaper);
        DrawerWallpaper.Backdrop backdrop = wallpaper.snapshot(1f);
        Bitmap overlay = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(overlay);
        backdrop.draw(canvas, 40, 60, 0);
        host.drawForOverlay(canvas);
        assertEquals(0xff143758, overlay.getPixel(10, 20));
        Bitmap live = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888);
        Canvas screen = new Canvas(live);
        host.holdBackdrop(backdrop);
        for (int step = 0; step < 4; step++) {
            if (step == 1) host.fadeBackdrop();
            if (step == 2) idle(250);
            if (step == 3) ReflectionHelpers.setField(host, "mInSlide", true);
            live.eraseColor(Color.BLACK);
            host.draw(screen);
            assertTrue("same brightness and crop at step " + step, overlay.sameAs(live));
        }
        org.junit.Assert.assertNull(ReflectionHelpers.getField(host, "mHandoffFade"));
        wallpaper.clear();
        live.eraseColor(Color.BLACK);
        host.draw(screen);
        assertEquals(Color.BLACK, live.getPixel(10, 20));
    }

    @Test public void onlyTheFallbackFadesAndAnotherGestureCanReleaseItImmediately() {
        AppsCustomizeTabHost host = new AppsCustomizeTabHost(mDrawer.getContext(), null);
        DrawerWallpaper.Backdrop backdrop = new DrawerWallpaper().snapshot(.5f);
        host.holdBackdrop(backdrop);
        host.fadeBackdrop();
        idle(40);
        assertEquals(1f, host.getAlpha(), 0f);
        host.clearHandoff();
        host.holdBackdrop(backdrop);
        idle(300);
        assertEquals(backdrop, ReflectionHelpers.getField(host, "mHandoff"));
        host.fadeBackdrop();
        idle(300);
        org.junit.Assert.assertNull(ReflectionHelpers.getField(host, "mHandoff"));
        assertEquals(1f, host.getAlpha(), 0f);
    }

    @Test public void staleCoverCannotFinishAnOpeningTakenOverByTheFinger() {
        show();
        mOverlay.frameDrawnForTest();
        idle(50);
        int[] completed = {0};
        mOverlay.whenCovered(() -> completed[0]++);
        mOverlay.frameDrawnForTest();
        mOverlay.cancelCover();
        mOverlay.follow(200, 1, .4f);
        idle(DrawerOverlay.SHOWN_DEADLINE_MS + 50);
        assertEquals(0, completed[0]);
        assertEquals(0, mFailed);
        assertTrue(mOverlay.onScreen());
        assertEquals(200f, mOverlay.pictureForTest().getTranslationY(), 0f);
        mOverlay.releaseNow();
    }

    @Test
    public void noFrameInTimeLetsTheDrawerMoveInItsOwnWindow() {
        show();
        idle(DrawerOverlay.SHOWN_DEADLINE_MS + 50);
        assertEquals(1, mFailed);
        assertEquals(0, mShown);
        assertTrue(mWindows.windows.isEmpty());
        mOverlay.frameDrawnForTest();
        idle(50);
        assertEquals("too late", 0, mShown);
    }

    @Test
    public void releasedAtOnceWhenTheLauncherGoes() {
        show();
        mOverlay.releaseNow();
        assertTrue(mWindows.windows.isEmpty());
        assertFalse(mOverlay.active());
    }

    @Test public void releaseDropsEvenAFrameWaitingForLayout() {
        mDrawer.requestLayout();
        assertTrue(mOverlay.show(mDrawer, mDrawer::draw, null, () -> mShown++, () -> mFailed++));
        assertTrue(mWindows.windows.isEmpty());
        mOverlay.releaseNow();
        org.junit.Assert.assertNull(mOverlay.rootForTest());
        idle(DrawerOverlay.SHOWN_DEADLINE_MS + 50);
        assertEquals(0, mFailed);
    }

    @Test public void detachedPanelIsNotRetainedOrReused() {
        show();
        View frame = mOverlay.rootForTest();
        mWindows.removeViewImmediate(frame);
        ReflectionHelpers.callInstanceMethod(frame, "onDetachedFromWindow");
        idle(10);
        assertEquals(1, mFailed);
        assertFalse(mOverlay.active());
        org.junit.Assert.assertNull(mOverlay.rootForTest());
        show();
        org.junit.Assert.assertNotSame(frame, mOverlay.rootForTest());
        mOverlay.releaseNow();
        org.junit.Assert.assertNull(mOverlay.rootForTest());
    }

    @Test public void aColdFirstFrameMayTakeLongerThan250ms() {
        show();
        idle(410);
        assertEquals(0, mFailed);
        mOverlay.frameDrawnForTest();
        idle(20);
        assertEquals(1, mShown);
        assertTrue(mOverlay.onScreen());
    }

    @Test public void wallpaperAndAppsShareOneFadeInBothDirections() {
        show();
        View root = mOverlay.rootForTest();
        root.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 800, 1200);
        View sheet = mOverlay.pictureForTest();
        assertTrue(sheet.getClipToOutline());
        assertEquals(800, sheet.getWidth());
        assertEquals(1200, sheet.getHeight());
        for (float open : new float[]{0f, .25f, .5f, .75f, 1f, .5f, .25f, 0f}) {
            float top = 1200 * (1f - open);
            mOverlay.follow(top, DrawerOverlayRule.sheetAlpha(open), DrawerOverlayRule.shade(open, true));
            assertEquals(Math.min(1f, .1f + 1.8f * open), sheet.getAlpha(), .001f);
            assertEquals(top, sheet.getTranslationY(), .001f);
            android.graphics.Outline outline = new android.graphics.Outline();
            sheet.getOutlineProvider().getOutline(sheet, outline);
            assertEquals(open < 1f, outline.getRadius() > 0f);
        }
        assertEquals(0f, DrawerOverlayRule.topRadius(0, 2, 1080), 0);
        assertEquals(48f, DrawerOverlayRule.topRadius(100, 2, 1080), 0);
        assertEquals(24f, DrawerOverlayRule.topRadius(48, 2, 1080), .001f);
    }
}

package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.Looper;
import android.view.Display;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * The drawer's picture moves above the PiP panes in a window of the top layer that takes no touch (D-146); the drawer
 * stops drawing in its own window only once the picture is on the screen, and the overlay goes two frames after it is let
 * go, unless it is shown again meanwhile.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class DrawerOverlayTest {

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
        assertTrue(mOverlay.active());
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
}

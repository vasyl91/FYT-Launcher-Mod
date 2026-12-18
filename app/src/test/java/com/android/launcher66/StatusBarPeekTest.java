package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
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
 * The status bar the user hides, shown for a while (D-144): by the home screen's first swipe down or by the system's
 * swipe, for the user's seconds, gone at once when asked; nothing of it while the user wants the bar shown.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class StatusBarPeekTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private ActivityController<Activity> mController;
    private View mRoot;
    private StatusBarPeek mPeek;
    private final List<Boolean> mReports = new ArrayList<>();

    @Before
    public void setUp() {
        mController = Robolectric.buildActivity(Activity.class).setup();
        mController.windowFocusChanged(true);
        Activity activity = mController.get();
        mRoot = new FrameLayout(activity);
        activity.setContentView(mRoot);
        mPeek = new StatusBarPeek(activity.getWindow(), "test");
        mPeek.setListener(mReports::add);
    }

    private static void idle(long ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    @Test
    public void theFirstSwipeShowsTheHiddenBarForTheUsersSeconds() {
        mPeek.setHideAfterSeconds(5);
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        assertFalse(mPeek.peeking());

        mPeek.peek("test");
        assertTrue(mPeek.peeking());
        idle(SystemBarRules.hideDelayMs(5) - 1);
        assertTrue(mPeek.peeking());
        idle(1);
        assertFalse("gone after the user's seconds", mPeek.peeking());
        assertEquals("told when it came and when it went", List.of(true, false), mReports);
    }

    /**
     * The window takes the bar the moment it sees the swipe down from the top edge: on Android 11+ it never hears the
     * system's transient bar come (it keeps a fake control of the bar), so it was never its own and had no surface (the
     * A55, 2026-12-15).
     */
    @Test
    public void aSwipeFromTheTopEdgeMakesTheBarTheWindowsOwn() {
        mPeek.setHideAfterSeconds(4);
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);

        mPeek.onTopSwipe(TopEdgeSwipe.Action.NONE);
        assertTrue(mPeek.peeking());
        assertTrue("the surface under it", mPeek.surfaceBottom() > 0);
        idle(SystemBarRules.hideDelayMs(4));
        assertFalse("gone after the user's seconds", mPeek.peeking());
        assertEquals(List.of(true, false), mReports);
    }

    @Test
    public void aSwipeFromTheTopEdgeDoesNothingWhileTheUserWantsTheBarShown() {
        mPeek.setHidden(false);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        mPeek.onTopSwipe(TopEdgeSwipe.Action.NONE);
        assertFalse(mPeek.peeking());
        assertTrue(mReports.isEmpty());
    }

    @Test
    public void aSwipeUpHidesItAtOnce() {
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        mPeek.peek("test");
        mPeek.hidePeek("test");
        assertFalse(mPeek.peeking());
        idle(SystemBarRules.hideDelayMs(15));
        assertEquals(List.of(true, false), mReports);
    }

    @Test
    public void itStaysWhileAnotherWindowHasTheFocusAndGoesAfterItCameBack() {
        mPeek.setHideAfterSeconds(3);
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        mPeek.peek("test");
        mController.windowFocusChanged(false); // the notifications over it
        idle(SystemBarRules.hideDelayMs(3));
        assertTrue("not hidden under the notifications", mPeek.peeking());

        mController.windowFocusChanged(true);
        mPeek.onWindowFocusChanged(true);
        idle(SystemBarRules.hideDelayMs(3));
        assertFalse(mPeek.peeking());
    }

    /**
     * The launcher applies the settings and rebuilds its views at every resume, and a FYT unit resumes it by itself: the
     * bar went before the user's time (the owner, 2026-12-15). Within its time it stays, and goes at that time.
     */
    @Test
    public void aResumeWithinTheBarsTimeKeepsIt() {
        mPeek.setHideAfterSeconds(10);
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        mPeek.peek("test");
        idle(4000);

        mPeek.setHidden(true);                         // Launcher.applySystemBarSettings() at the resume
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);  // setupViews() at recreateView()
        assertTrue("still within its time", mPeek.peeking());
        idle(SystemBarRules.hideDelayMs(10) - 4000 - 1);
        assertTrue(mPeek.peeking());
        idle(1);
        assertFalse("gone at the time it had from the start", mPeek.peeking());
        assertEquals(List.of(true, false), mReports);
    }

    /** Once its time is over (it waited for the focus), a resume hides it at once, as the user wants it. */
    @Test
    public void aResumeAfterTheBarsTimeHidesIt() {
        mPeek.setHideAfterSeconds(3);
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        mPeek.peek("test");
        mController.windowFocusChanged(false); // another app over it
        idle(SystemBarRules.hideDelayMs(3));
        assertTrue(mPeek.peeking());

        mPeek.setHidden(true);
        assertFalse(mPeek.peeking());
    }

    /**
     * A FYT unit's pinned PiP keeps the focus from the launcher's window whatever the user touches (PinnedPipFocus): the
     * bar waited for a focus that never came (the 7862, 2026-12-15). With none while it was shown, it goes at its time.
     */
    @Test
    public void aWindowWithoutTheFocusHidesTheBarAtItsTime() {
        mController.windowFocusChanged(false);
        mPeek.setHideAfterSeconds(6);
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        mPeek.peek("test");
        assertTrue(mPeek.peeking());
        idle(SystemBarRules.hideDelayMs(6));
        assertFalse("gone at its time", mPeek.peeking());
    }

    @Test
    public void theSystemsBarIsTakenOverWhateverTheTransparency() {
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        mPeek.onStatusBarControl(true);
        mPeek.onStatusBarControl(false); // a transient bar took the control
        idle(SystemBarRules.TRANSIENT_CHECK_MS);
        assertTrue(mPeek.peeking());
        assertEquals(List.of(true), mReports);
    }

    @Test
    public void nothingPeeksWhileTheUserWantsTheBarShown() {
        mPeek.setHidden(false);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        mPeek.peek("test");
        assertFalse(mPeek.peeking());
        mPeek.onStatusBarControl(true);
        mPeek.onStatusBarControl(false);
        idle(SystemBarRules.TRANSIENT_CHECK_MS);
        assertFalse(mPeek.peeking());
        assertTrue(mReports.isEmpty());
    }

    /** The windows over the PiP panes lie there only while the bar is shown (the A55, 2026-12-15). */
    @Test
    public void theWindowsOverThePanesComeAndGoWithTheBar() {
        List<Integer> covers = new ArrayList<>();
        mPeek.setOnScreen(true);
        mPeek.setSurfaceWindows(new StatusBarPeek.SurfaceWindows() {
            @Override
            public void cover(int surfaceBottom, String why) {
                covers.add(surfaceBottom);
            }

            @Override
            public void hiddenEdge(int height, int revealZone, String why) {
                assertEquals(mPeek.edgeZone(), revealZone);
                assertTrue(revealZone >= height);
                covers.add(-height);
            }

            @Override
            public void release() {
                covers.add(0);
            }

            @Override
            public boolean covering() {
                return false;
            }
        });
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        assertTrue(mPeek.barHeight() > 0);
        assertEquals(-mPeek.barHeight(), (int) covers.get(covers.size() - 1));

        mPeek.peek("test");
        assertEquals("down to the surface's bottom", mPeek.surfaceBottom(), (int) covers.get(covers.size() - 1));
        assertTrue(mPeek.surfaceBottom() > 0);

        mPeek.hidePeek("test");
        assertEquals(-mPeek.barHeight(), (int) covers.get(covers.size() - 1));
        mPeek.setOnScreen(false);
        assertEquals(0, (int) covers.get(covers.size() - 1));
        mPeek.setOnScreen(true);
        assertEquals(-mPeek.barHeight(), (int) covers.get(covers.size() - 1));
        mPeek.setHidden(false);
        assertEquals(0, (int) covers.get(covers.size() - 1));
    }

    /**
     * Back from another app the bar goes at once (the owner, 2026-12-15): the one shown before the launcher was left
     * ends, and the window asks for the hidden bar again at its first focus, once.
     */
    @Test
    public void aReturnFromAnotherAppHidesTheBarAtOnce() {
        mPeek.setOnScreen(true);
        mPeek.setHideAfterSeconds(15);
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        mPeek.peek("test");
        mController.windowFocusChanged(false); // another app comes
        mPeek.onWindowFocusChanged(false);
        mPeek.setOnScreen(false);
        idle(2000);

        mPeek.setOnScreen(true);
        assertFalse("the bar shown before has gone", mPeek.peeking());
        assertEquals("asked for again at the focus, not before", 0, mPeek.returnHides());
        mController.windowFocusChanged(true);
        mPeek.onWindowFocusChanged(true);
        assertEquals(1, mPeek.returnHides());
        mPeek.onWindowFocusChanged(true);
        mPeek.onStatusBarControl(true);
        assertEquals("once per return", 1, mPeek.returnHides());
    }

    /** A FYT unit stops and starts the launcher within ~80 ms at a wake: a bar within its time stays (ef56509). */
    @Test
    public void aBriefStopKeepsTheBar() {
        mPeek.setOnScreen(true);
        mPeek.setHideAfterSeconds(15);
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        mPeek.peek("test");
        mPeek.setOnScreen(false);
        idle(80);
        mPeek.setOnScreen(true);
        assertTrue(mPeek.peeking());
        assertEquals(0, mPeek.returnHides());
    }

    /** Nothing happens on a return while the user wants the bar shown. */
    @Test
    public void aReturnLeavesABarTheUserWantsShown() {
        mPeek.setOnScreen(true);
        mPeek.setHidden(false);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        mPeek.setOnScreen(false);
        idle(2000);
        mPeek.setOnScreen(true);
        mPeek.onWindowFocusChanged(true);
        assertEquals(0, mPeek.returnHides());
    }

    private void attachWithVisibleInsets() {
        Activity activity = mController.get();
        mRoot = new FrameLayout(activity) {
            @Override public WindowInsets getRootWindowInsets() {
                return new WindowInsets.Builder().setVisible(WindowInsets.Type.statusBars(), true).build();
            }
        };
        activity.setContentView(mRoot);
        mPeek.setOnScreen(true);
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        mPeek.onStatusBarControl(true);
    }

    @Test public void visibleBarAfterControlThenFocusGetsOneCorrection() {
        attachWithVisibleInsets();
        mPeek.onWindowFocusChanged(false);
        mController.windowFocusChanged(false);
        mPeek.onStatusBarControl(false);
        mPeek.setOnScreen(false);
        idle(1200);
        mPeek.setOnScreen(true);
        mPeek.onStatusBarControl(true);
        assertEquals(1, mPeek.returnHides());
        mController.windowFocusChanged(true);
        mPeek.onWindowFocusChanged(true);
        idle(550);
        assertEquals(2, mPeek.returnHides());
        idle(2000);
        assertEquals("no polling", 2, mPeek.returnHides());
        assertTrue(mReports.isEmpty());
    }

    @Test public void focusReturnWithoutStopDoesNotTurnOldControlLossIntoASwipe() {
        attachWithVisibleInsets();
        mPeek.onStatusBarControl(false);
        mPeek.onWindowFocusChanged(false);
        mPeek.onWindowFocusChanged(true);
        idle(200);
        assertFalse(mPeek.peeking());
        mPeek.onStatusBarControl(true);
        idle(550);
        assertEquals(1, mPeek.returnHides());
        mPeek.onWindowFocusChanged(false);
        mPeek.onWindowFocusChanged(true);
        mPeek.peek("new gesture");
        idle(600);
        assertTrue(mPeek.peeking());
        assertEquals(1, mPeek.returnHides());
    }

    @Test public void aLateCheckCannotInterruptADragOrRunOffScreen() {
        attachWithVisibleInsets();
        mPeek.setMoverForTest(new FakeMover());
        mPeek.onWindowFocusChanged(true);
        assertTrue(mPeek.followDown(10, 1000));
        idle(600);
        assertTrue(mPeek.following());
        mPeek.onContentChanged("cancel");
        mPeek.onWindowFocusChanged(true);
        mPeek.setOnScreen(false);
        idle(600);
        assertEquals(0, mPeek.returnHides());
    }

    /** The window's insets controller, faked: it may always move the bar, and records where it was put. */
    private static final class FakeMover implements StatusBarDrag.Mover {
        final List<Float> positions = new ArrayList<>();
        Boolean released;
        boolean refuse;
        /** What the controller's onCancelled runs: the system took the bar. */
        Runnable lost;

        @Override
        public void take(boolean shownNow, Runnable onReady, Runnable onLost) {
            lost = onLost;
            if (refuse) {
                onLost.run();
                return;
            }
            onReady.run();
        }

        @Override
        public void moveTo(float shown) {
            positions.add(shown);
        }

        @Override
        public void release(boolean shown, Runnable onDone) {
            released = shown;
            onDone.run();
        }

        @Override
        public void cancel() {
        }

        float last() {
            return positions.get(positions.size() - 1);
        }
    }

    private FakeMover hiddenBarWithFakeMover(int seconds) {
        FakeMover mover = new FakeMover();
        mPeek.setMoverForTest(mover);
        mPeek.setHideAfterSeconds(seconds);
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        assertTrue(mPeek.barHeight() > 0);
        return mover;
    }

    @Test
    public void aSingleDiagonalMoveRevealsOnceWithoutCompetingWithSystemUi() {
        FakeMover mover = hiddenBarWithFakeMover(4);
        float y = 5 + Math.max(100, mPeek.barHeight());
        MotionEvent down = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 300, 5, 0);
        MotionEvent move = MotionEvent.obtain(0, 60, MotionEvent.ACTION_MOVE, 340, y, 0);
        MotionEvent up = MotionEvent.obtain(0, 85, MotionEvent.ACTION_UP, 340, y, 0);
        try {
            assertEquals(StatusBarPeek.Touch.PASS, mPeek.filterTouch(down));
            assertEquals(StatusBarPeek.Touch.CANCEL, mPeek.filterTouch(move));
            assertEquals(StatusBarPeek.Touch.SWALLOW, mPeek.filterTouch(up));
        } finally {
            down.recycle();
            move.recycle();
            up.recycle();
        }
        idle(50);
        assertTrue("no fractional reveal for SystemUI to cancel", mover.positions.isEmpty());
        assertTrue(mPeek.peeking());
        assertEquals(List.of(true), mReports);
        idle(4000);
        assertEquals(List.of(true, false), mReports);
    }

    @Test public void edgeRevealTakesFractionalControlOnlyOnReversal() {
        FakeMover mover = hiddenBarWithFakeMover(4);
        int h = mPeek.barHeight();
        mPeek.onTopGesture(TopEdgeSwipe.Verdict.CANCEL, TopEdgeSwipe.Action.NONE,
                MotionEvent.ACTION_MOVE, h, 100);
        mPeek.followTouch(MotionEvent.ACTION_MOVE, 4 * h, 200);
        mPeek.followTouch(MotionEvent.ACTION_MOVE, 4 * h - 1, 210);
        assertTrue(mPeek.peeking());
        assertTrue(mover.positions.isEmpty());
        mPeek.followTouch(MotionEvent.ACTION_MOVE, 3.5f * h, 300);
        assertEquals(.5f, mover.last(), .001f);
        mPeek.followTouch(MotionEvent.ACTION_UP, 3 * h, 400);
        idle(300);
        assertEquals(Boolean.FALSE, mover.released);
        assertEquals(List.of(true, false), mReports);
    }

    @Test public void aNewHomeEdgeSwipeWinsBeforeThePreviousHideCallbackArrives() {
        FakeMover mover = hiddenBarWithFakeMover(4);
        mPeek.setOnScreen(true);
        StatusBarSurfaceWindows strips = new StatusBarSurfaceWindows(mController.get(), null,
                List::of, mPeek::onTopGesture, () -> null);
        mPeek.setSurfaceWindows(strips);
        try {
            idle(50);
            mPeek.peek("first");
            int h = mPeek.barHeight();
            mPeek.onTopGesture(TopEdgeSwipe.Verdict.CANCEL, TopEdgeSwipe.Action.HIDE_BAR,
                    MotionEvent.ACTION_MOVE, 2 * h, 100);
            mPeek.followTouch(MotionEvent.ACTION_MOVE, 0, 130);
            mPeek.followTouch(MotionEvent.ACTION_UP, 0, 140);
            assertEquals(Boolean.FALSE, mover.released);
            assertTrue("the next DOWN can already reveal", strips.covering());
            mPeek.onTopGesture(TopEdgeSwipe.Verdict.CANCEL, TopEdgeSwipe.Action.NONE,
                    MotionEvent.ACTION_MOVE, h, 180);
            assertTrue(mPeek.following());
            idle(100);
            assertTrue("stale hide ignored", mPeek.peeking());
            mPeek.followTouch(MotionEvent.ACTION_UP, 2 * h, 240);
            idle(3999);
            assertTrue(mPeek.peeking());
            idle(1);
            assertFalse(mPeek.peeking());
            assertEquals(List.of(true, false), mReports);
        } finally {
            mPeek.setOnScreen(false);
        }
    }

    @Test public void losingFocusBeforeLiftCannotLeaveAnUntimedBar() {
        hiddenBarWithFakeMover(4);
        mPeek.setOnScreen(true);
        mPeek.onTopGesture(TopEdgeSwipe.Verdict.CANCEL, TopEdgeSwipe.Action.NONE,
                MotionEvent.ACTION_MOVE, 55, 100);
        assertTrue(mPeek.following());
        mPeek.onWindowFocusChanged(false);
        mPeek.followTouch(MotionEvent.ACTION_UP, 180, 130);
        mPeek.onResume();
        mPeek.onWindowFocusChanged(true);
        idle(550);
        assertFalse(mPeek.following());
        assertFalse(mPeek.peeking());
        assertEquals(List.of(true, false), mReports);
    }

    /** The home screen's swipe down moves the bar as far as the finger went, and it settles shown (D-145). */
    @Test
    public void theBarFollowsTheHomeSwipeDownAndSettlesShown() {
        FakeMover mover = hiddenBarWithFakeMover(5);
        int bar = mPeek.barHeight();
        assertTrue(mPeek.followDown(100f, 1000L));
        mPeek.followTouch(MotionEvent.ACTION_MOVE, 100f + bar * 0.6f, 2000L);
        assertEquals(0.6f, mover.last(), 1e-3);
        assertFalse("not shown for a while before it settles", mPeek.peeking());

        mPeek.followTouch(MotionEvent.ACTION_UP, 100f + bar * 0.6f, 2500L);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(Boolean.TRUE, mover.released);
        assertEquals(1f, mover.last(), 1e-3);
        assertTrue(mPeek.peeking());
        assertEquals(List.of(true), mReports);
        idle(SystemBarRules.hideDelayMs(5));
        assertFalse("gone at the user's time", mPeek.peeking());
    }

    @Test
    public void aFingerThatGoesBackLeavesTheBarHidden() {
        FakeMover mover = hiddenBarWithFakeMover(5);
        int bar = mPeek.barHeight();
        assertTrue(mPeek.followDown(100f, 1000L));
        mPeek.followTouch(MotionEvent.ACTION_MOVE, 100f + bar, 2000L);
        assertEquals(1f, mover.last(), 1e-3);
        mPeek.followTouch(MotionEvent.ACTION_MOVE, 100f, 3000L);
        assertEquals(0f, mover.last(), 1e-3);
        mPeek.followTouch(MotionEvent.ACTION_UP, 100f, 3500L);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(Boolean.FALSE, mover.released);
        assertFalse(mPeek.peeking());
        assertTrue(mReports.isEmpty());
    }

    @Test
    public void aSwipeUpUnderTheBarHidesItWithTheFinger() {
        FakeMover mover = hiddenBarWithFakeMover(5);
        int bar = mPeek.barHeight();
        mPeek.peek("test");
        mPeek.onTopGesture(TopEdgeSwipe.Verdict.CANCEL, TopEdgeSwipe.Action.HIDE_BAR, MotionEvent.ACTION_MOVE, 300f,
                1000L);
        assertTrue("shown while the finger holds it", mPeek.peeking());
        mPeek.onTopGesture(TopEdgeSwipe.Verdict.SWALLOW, TopEdgeSwipe.Action.HIDE_BAR, MotionEvent.ACTION_MOVE,
                300f - bar * 0.7f, 2000L);
        assertEquals(0.3f, mover.last(), 1e-3);
        mPeek.onTopGesture(TopEdgeSwipe.Verdict.SWALLOW, TopEdgeSwipe.Action.HIDE_BAR, MotionEvent.ACTION_UP,
                300f - bar * 0.7f, 2500L);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(Boolean.FALSE, mover.released);
        assertFalse(mPeek.peeking());
        assertEquals(List.of(true, false), mReports);
    }

    /** A swipe up that a move back down undid leaves the bar shown, and does not open the notifications (D-145). */
    @Test
    public void aSwipeUpThatComesBackLeavesTheBarShown() {
        FakeMover mover = hiddenBarWithFakeMover(5);
        int bar = mPeek.barHeight();
        mPeek.peek("test");
        mPeek.onTopGesture(TopEdgeSwipe.Verdict.CANCEL, TopEdgeSwipe.Action.HIDE_BAR, MotionEvent.ACTION_MOVE, 300f,
                1000L);
        mPeek.onTopGesture(TopEdgeSwipe.Verdict.SWALLOW, TopEdgeSwipe.Action.HIDE_BAR, MotionEvent.ACTION_MOVE,
                300f - bar, 2000L);
        mPeek.onTopGesture(TopEdgeSwipe.Verdict.SWALLOW, TopEdgeSwipe.Action.HIDE_BAR, MotionEvent.ACTION_MOVE,
                300f + 2 * bar, 3000L);
        assertEquals(1f, mover.last(), 1e-3);
        mPeek.onTopGesture(TopEdgeSwipe.Verdict.SWALLOW, TopEdgeSwipe.Action.HIDE_BAR, MotionEvent.ACTION_UP,
                300f + 2 * bar, 3500L);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(Boolean.TRUE, mover.released);
        assertTrue(mPeek.peeking());
        assertEquals("never hidden on the way", List.of(true), mReports);
    }

    /** The bar's time does not take it from under the finger: it goes the user's time after the finger let it go. */
    @Test
    public void theBarsTimeWaitsForTheFinger() {
        hiddenBarWithFakeMover(3);
        mPeek.peek("test");
        mPeek.onTopGesture(TopEdgeSwipe.Verdict.CANCEL, TopEdgeSwipe.Action.HIDE_BAR, MotionEvent.ACTION_MOVE, 300f,
                1000L);
        idle(SystemBarRules.hideDelayMs(3) + 500);
        assertTrue(mPeek.following());
        assertTrue(mPeek.peeking());

        mPeek.onTopGesture(TopEdgeSwipe.Verdict.SWALLOW, TopEdgeSwipe.Action.HIDE_BAR, MotionEvent.ACTION_UP, 300f,
                5000L);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertTrue("left where it was: shown", mPeek.peeking());
        idle(SystemBarRules.hideDelayMs(3));
        assertFalse(mPeek.peeking());
    }

    /**
     * The system takes the bar from the window during a drag (its own show of the bar cancels the window's control): the
     * bar comes on a later turn, never from within the controller's callback, where a show threw and took the launcher
     * down (the owner's A55 log of 2026-12-15).
     */
    @Test
    public void aBarTheSystemTakesComesOnALaterTurn() {
        FakeMover mover = hiddenBarWithFakeMover(5);
        int bar = mPeek.barHeight();
        assertTrue(mPeek.followDown(100f, 1000L));
        mPeek.followTouch(MotionEvent.ACTION_MOVE, 100f + bar * 0.3f, 1100L);
        mover.lost.run();
        assertFalse("not from within the controller's callback", mPeek.peeking());
        assertTrue(mPeek.following());
        idle(0);
        assertTrue(mPeek.peeking());
        assertEquals(List.of(true), mReports);
    }

    /** Where the window may not move the bar, it comes and goes at once, as before. */
    @Test
    public void deniedControlStillFollowsReversalsUntilLift() {
        FakeMover mover = hiddenBarWithFakeMover(5);
        mover.refuse = true;
        int bar = mPeek.barHeight();
        assertTrue(mPeek.followDown(10f, 1000L));
        idle(1);
        assertTrue(mPeek.peeking());
        mPeek.followTouch(MotionEvent.ACTION_MOVE, 10 + 9 * bar, 1300);
        mPeek.followTouch(MotionEvent.ACTION_MOVE, 10 + 8 * bar, 1500);
        idle(1);
        assertFalse(mPeek.peeking());
        mPeek.followTouch(MotionEvent.ACTION_MOVE, 10 + 9 * bar, 1900);
        idle(1);
        assertTrue(mPeek.peeking());
        mPeek.followTouch(MotionEvent.ACTION_UP, 10 + 9 * bar, 2000);
        idle(1);
        assertFalse(mPeek.following());
        assertTrue(mover.positions.isEmpty());
    }

    @Test public void reversalAfterTheSystemTakesTheBarUsesTheSameFinger() {
        FakeMover mover = hiddenBarWithFakeMover(5);
        int h = mPeek.barHeight();
        mPeek.followDown(0, 0);
        mPeek.followTouch(MotionEvent.ACTION_MOVE, 10 * h, 100);
        mover.lost.run();
        idle(5);
        assertTrue(mPeek.peeking());
        mPeek.followTouch(MotionEvent.ACTION_MOVE, 9.5f * h, 200);
        assertEquals(0.5f, mover.last(), 1e-3);
        mPeek.followTouch(MotionEvent.ACTION_UP, 9 * h, 300);
        idle(300);
        assertFalse(mPeek.peeking());
        assertEquals(Boolean.FALSE, mover.released);
    }

    @Test public void changingPageEndsThePeekAndDropsQueuedLoss() {
        FakeMover mover = hiddenBarWithFakeMover(5);
        mPeek.peek("edge");
        mPeek.onContentChanged("workspace swipe");
        assertFalse(mPeek.peeking());
        mPeek.followDown(0, 0);
        mover.lost.run();
        mPeek.onContentChanged("drawer at top");
        idle(100);
        assertFalse(mPeek.peeking());
        assertFalse(mPeek.following());
        mPeek.setHidden(false);
        mPeek.onContentChanged("folder opened");
        assertFalse(mPeek.hidden());
    }

    @Test
    public void showingTheBarAgainEndsAPeek() {
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        mPeek.peek("test");
        mPeek.setHidden(false);
        assertFalse(mPeek.peeking());
        assertEquals(List.of(true, false), mReports);
    }
}

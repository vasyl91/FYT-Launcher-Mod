package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.Looper;
import android.view.View;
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
@Config(application = TestLauncherApplication.class)
public class StatusBarPeekTest {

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
        mPeek.setSurfaceWindows(new StatusBarPeek.SurfaceWindows() {
            @Override
            public void cover(int surfaceBottom, String why) {
                covers.add(surfaceBottom);
            }

            @Override
            public boolean covering() {
                return false;
            }
        });
        mPeek.setHidden(true);
        mPeek.attach(mRoot, SystemBars.LAYOUT_FLAGS);
        assertTrue("none while the bar is hidden", covers.stream().allMatch(c -> c == 0));

        mPeek.peek("test");
        assertEquals("down to the surface's bottom", mPeek.surfaceBottom(), (int) covers.get(covers.size() - 1));
        assertTrue(mPeek.surfaceBottom() > 0);

        mPeek.hidePeek("test");
        assertEquals("gone with the bar", 0, (int) covers.get(covers.size() - 1));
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

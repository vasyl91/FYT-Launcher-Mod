package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * The app drawer moved by the finger (the owner, 2026-12-15, D-145): it follows the finger both ways, goes where the
 * gesture aimed when it went far enough and was not flung back, and else goes back; a drawer the finger brought back up
 * stays open.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class DrawerDragTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final float FLING = 1000f;

    /** The Launcher's held opening and closing, faked. */
    private static final class FakeHost implements DrawerDrag.Host {
        final List<String> calls = new ArrayList<>();
        float at = -1f;
        boolean holdFails;
        boolean taken;
        boolean opening;

        @Override public float takeOpening() {
            return opening ? at : -1f;
        }
        boolean preparing;
        Runnable pending;

        @Override public void whenReady(boolean target, Runnable settle) {
            if (preparing) pending = settle;
            else settle.run();
        }

        @Override
        public boolean start(boolean fromOpen) {
            if (holdFails) {
                return false;
            }
            calls.add(fromOpen ? "close" : "open fresh");
            at = fromOpen ? 1f : 0f;
            return true;
        }

        @Override
        public boolean showAt(float open) {
            if (taken) {
                return false;
            }
            at = open;
            return true;
        }

        @Override
        public void finish(boolean opens) {
            calls.add("finish " + (opens ? "open" : "closed") + " at " + at);
        }
    }

    private final FakeHost mHost = new FakeHost();
    private final DrawerDrag mDrag = new DrawerDrag(mHost, FLING);

    private static void idle(long ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    @Test
    public void anOpeningFarEnoughOpensFromWhereTheFingerLeftIt() {
        assertTrue(mDrag.begin(false, 1000f, 0L, 1000));
        mDrag.move(300f, 1000L);
        assertEquals("one to one with the finger", 0.7f, mHost.at, 1e-3);
        mDrag.end(300f, 1500L, true);
        assertTrue(mDrag.active());
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("open fresh", "finish open at 1.0"), mHost.calls);
        assertFalse(mDrag.active());
    }

    /** The finger brought the opening back: the drawer goes back down in the very same transition. */
    @Test
    public void anOpeningTheFingerBroughtBackCloses() {
        assertTrue(mDrag.begin(false, 1000f, 0L, 1000));
        mDrag.move(600f, 1000L);
        mDrag.move(950f, 2000L);
        assertEquals(0.05f, mHost.at, 1e-3);
        mDrag.end(950f, 2500L, true);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("open fresh", "finish closed at 0.0"), mHost.calls);
    }

    @Test
    public void aFlingBackUndoesAnOpeningFarEnough() {
        assertTrue(mDrag.begin(false, 1000f, 0L, 1000));
        mDrag.move(500f, 1000L);
        mDrag.move(560f, 1050L); // 1200 px/s down at the end
        mDrag.end(560f, 1050L, true);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("open fresh", "finish closed at 0.0"), mHost.calls);
    }

    /**
     * A fast swipe up opens the drawer even where the swipe's own rule judged it short (the owner's A55 log of
     * 2026-12-15: "far enough false, 5318 px/s up: settles closed").
     */
    @Test
    public void aFingerStillGoingUpOpensIt() {
        assertTrue(mDrag.begin(false, 1000f, 0L, 1000));
        mDrag.move(950f, 1000L);
        mDrag.move(880f, 1020L); // 3500 px/s up
        mDrag.end(880f, 1020L, true);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("open fresh", "finish open at 1.0"), mHost.calls);
    }

    /** A swipe down on the open drawer that the finger brought back up leaves it open (the owner, 2026-12-15). */
    @Test
    public void aClosingTheFingerBroughtBackStaysOpen() {
        assertTrue(mDrag.begin(true, 300f, 0L, 1000));
        mDrag.move(600f, 1000L);
        assertEquals(0.7f, mHost.at, 1e-3);
        mDrag.move(320f, 2000L);
        mDrag.end(320f, 2500L, true);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("close", "finish open at 1.0"), mHost.calls);
    }

    @Test
    public void aClosingFarEnoughCloses() {
        assertTrue(mDrag.begin(true, 300f, 0L, 1000));
        mDrag.move(900f, 1000L);
        mDrag.end(900f, 1500L, true);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("close", "finish closed at 0.0"), mHost.calls);
    }

    @Test
    public void aCancelledGestureGoesBack() {
        assertTrue(mDrag.begin(false, 1000f, 0L, 1000));
        mDrag.move(400f, 1000L);
        mDrag.end(400f, 1500L, false);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("open fresh", "finish closed at 0.0"), mHost.calls);
    }

    /** Back or the home button took the drawer: the finger lets it go, and the other change counts. */
    @Test
    public void anotherChangeTakesTheDrawerFromTheFinger() {
        assertTrue(mDrag.begin(false, 1000f, 0L, 1000));
        mHost.taken = true;
        mDrag.move(300f, 1000L);
        assertFalse(mDrag.active());
        mDrag.end(300f, 1500L, true);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("open fresh"), mHost.calls);
    }

    @Test
    public void whereTheDrawerCannotBeHeldTheSwipeDoesWhatItDidBefore() {
        mHost.holdFails = true;
        assertFalse(mDrag.begin(false, 1000f, 0L, 1000));
        assertFalse(mDrag.active());
    }

    @Test
    public void onlyPastHalfwayChangesTheStateInEitherDirection() {
        for (boolean fromOpen : new boolean[] {false, true}) {
            for (int travel : new int[] {10, 380, 490, 500, 510, 690, 990, 1000}) {
                float y = fromOpen ? travel : 1000 - travel;
                assertTrue(mDrag.begin(fromOpen, fromOpen ? 0f : 1000f, 0L, 1000));
                mDrag.move(y, 1000L);
                assertTrue(mDrag.following());
                mDrag.end(y, 1300L, true);
                idle(320);
                assertEquals(fromOpen != (travel > 500) ? 1f : 0f, mHost.at, 0f);
            }
        }
    }

    @Test
    public void aShortFastSwipeDownClosesEvenAtTheThreshold() {
        assertTrue(mDrag.begin(true, 0f, 0L, 1000));
        mDrag.end(80f, 80L, true);
        idle(320);
        assertEquals(0f, mHost.at, 0f);
    }

    @Test public void aDownFlingTakesOverTheOpeningWithoutANewWindowOrJump() {
        assertTrue(mDrag.begin(false, 1000, 0, 1000));
        mDrag.move(280, 100);
        mDrag.end(280, 105, true);
        mHost.opening = true;
        float current = mHost.at;
        assertTrue(mDrag.begin(true, 400, 110, 1000));
        mDrag.move(460, 130);
        idle(350);
        assertEquals(current - .06f, mHost.at, .001f);
        mDrag.end(520, 160, true);
        idle(350);
        assertEquals(List.of("open fresh", "finish closed at 0.0"), mHost.calls);
    }

    @Test public void secondTouchDuringLastFrameCanCancelBackToOpen() {
        mHost.at = 1f;
        mHost.opening = true;
        assertTrue(mDrag.begin(true, 200, 30, 1000));
        mDrag.move(900, 200);
        mDrag.end(900, 210, false);
        idle(350);
        assertEquals(List.of("finish open at 1.0"), mHost.calls);
    }

    @Test public void aFlingWaitsForTheFirstFrameAndStaleCallbacksCannotMoveTheNextDrawer() {
        mHost.preparing = true;
        assertTrue(mDrag.begin(false, 1000, 0, 1000));
        mDrag.move(900, 45);
        mDrag.end(900, 50, true);
        idle(420);
        assertEquals(.1f, mHost.at, .001f);
        assertTrue(mDrag.active());
        Runnable old = mHost.pending;
        mDrag.cancel();
        assertTrue(mDrag.begin(false, 1000, 900, 1000));
        mDrag.move(800, 950);
        mDrag.end(800, 960, true);
        old.run();
        idle(300);
        assertEquals(.2f, mHost.at, .001f);
        mHost.pending.run();
        idle(300);
        assertEquals(1f, mHost.at, .001f);
        assertFalse(mDrag.active());
    }
}

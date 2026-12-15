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
@Config(application = TestLauncherApplication.class)
public class DrawerDragTest {

    private static final float FLING = 500f;

    /** The Launcher's held opening and closing, faked. */
    private static final class FakeHost implements DrawerDrag.Host {
        final List<String> calls = new ArrayList<>();
        float at = -1f;
        boolean opens;
        boolean holdFails;
        boolean taken;

        @Override
        public boolean holdOpen(float open, boolean fresh) {
            if (holdFails) {
                return false;
            }
            calls.add("open " + (fresh ? "fresh" : "again"));
            opens = true;
            at = open;
            return true;
        }

        @Override
        public boolean holdClose(float open) {
            if (holdFails) {
                return false;
            }
            calls.add("close");
            opens = false;
            at = open;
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
        public void finishHeld() {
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
        mDrag.move(700f, 1000L);
        assertEquals("one to one with the finger", 0.3f, mHost.at, 1e-3);
        mDrag.end(700f, 1500L, true, true);
        assertTrue(mDrag.active());
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("open fresh", "finish open at 1.0"), mHost.calls);
        assertFalse(mDrag.active());
    }

    /** The finger brought the opening back: the drawer goes back down, through the closing, so the state is right. */
    @Test
    public void anOpeningTheFingerBroughtBackCloses() {
        assertTrue(mDrag.begin(false, 1000f, 0L, 1000));
        mDrag.move(600f, 1000L);
        mDrag.move(950f, 2000L);
        assertEquals(0.05f, mHost.at, 1e-3);
        mDrag.end(950f, 2500L, true, false);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("open fresh", "close", "finish closed at 0.0"), mHost.calls);
    }

    @Test
    public void aFlingBackUndoesAnOpeningFarEnough() {
        assertTrue(mDrag.begin(false, 1000f, 0L, 1000));
        mDrag.move(500f, 1000L);
        mDrag.move(560f, 1050L); // 1200 px/s down at the end
        mDrag.end(560f, 1050L, true, true);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("open fresh", "close", "finish closed at 0.0"), mHost.calls);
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
        mDrag.end(880f, 1020L, true, false);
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
        mDrag.end(320f, 2500L, true, false);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("close", "open again", "finish open at 1.0"), mHost.calls);
    }

    @Test
    public void aClosingFarEnoughCloses() {
        assertTrue(mDrag.begin(true, 300f, 0L, 1000));
        mDrag.move(500f, 1000L);
        mDrag.end(500f, 1500L, true, true);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("close", "finish closed at 0.0"), mHost.calls);
    }

    @Test
    public void aCancelledGestureGoesBack() {
        assertTrue(mDrag.begin(false, 1000f, 0L, 1000));
        mDrag.move(400f, 1000L);
        mDrag.end(400f, 1500L, false, true);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("open fresh", "close", "finish closed at 0.0"), mHost.calls);
    }

    /** Back or the home button took the drawer: the finger lets it go, and the other change counts. */
    @Test
    public void anotherChangeTakesTheDrawerFromTheFinger() {
        assertTrue(mDrag.begin(false, 1000f, 0L, 1000));
        mHost.taken = true;
        mDrag.move(700f, 1000L);
        assertFalse(mDrag.active());
        mDrag.end(700f, 1500L, true, true);
        idle(SwipeFollow.FULL_SETTLE_MS + 50);
        assertEquals(List.of("open fresh"), mHost.calls);
    }

    @Test
    public void whereTheDrawerCannotBeHeldTheSwipeDoesWhatItDidBefore() {
        mHost.holdFails = true;
        assertFalse(mDrag.begin(false, 1000f, 0L, 1000));
        assertFalse(mDrag.active());
    }
}

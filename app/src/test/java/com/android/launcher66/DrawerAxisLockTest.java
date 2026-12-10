package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The way of one touch on the drawer's pages (DrawerAxisLock, D-136). */
class DrawerAxisLockTest {

    private static final float SLOP = 21f;

    private DrawerAxisLock lock;

    @BeforeEach
    void newTouch() {
        lock = new DrawerAxisLock();
    }

    @Test
    void withinTheSlopNothingIsDecided() {
        assertEquals(DrawerAxisLock.UNDECIDED, lock.update(15f, 10f, SLOP));
        assertEquals(DrawerAxisLock.UNDECIDED, lock.update(-20f, 0f, SLOP));
        assertEquals(DrawerAxisLock.UNDECIDED, lock.update(0f, 21f, SLOP), "at the slop, not past it");
    }

    @Test
    void aSwipeDownIsVerticalAndNeverMovesThePages() {
        assertEquals(DrawerAxisLock.VERTICAL, lock.update(9f, 30f, SLOP), "a little sideways drift on the way down");
        assertEquals(DrawerAxisLock.VERTICAL, lock.update(200f, 40f, SLOP), "the decision holds");
        assertTrue(lock.vertical());
        assertFalse(lock.sideways());
    }

    @Test
    void aSwipeUpIsVerticalToo() {
        assertEquals(DrawerAxisLock.VERTICAL, lock.update(-5f, -40f, SLOP));
    }

    @Test
    void aSwipeSidewaysMovesThePagesAndNeverCloses() {
        assertEquals(DrawerAxisLock.SIDEWAYS, lock.update(-30f, 8f, SLOP));
        assertEquals(DrawerAxisLock.SIDEWAYS, lock.update(-30f, 300f, SLOP), "the decision holds");
        assertTrue(lock.sideways());
        assertFalse(lock.vertical());
    }

    @Test
    void aSlantOf45DegreesIsVertical() {
        assertEquals(DrawerAxisLock.VERTICAL, lock.update(30f, 30f, SLOP));
        lock.reset();
        assertEquals(DrawerAxisLock.VERTICAL, lock.update(-30f, -30f, SLOP));
    }

    @Test
    void aNewTouchStartsUndecided() {
        lock.update(0f, 50f, SLOP);
        lock.reset();
        assertEquals(DrawerAxisLock.UNDECIDED, lock.axis());
        assertEquals(DrawerAxisLock.SIDEWAYS, lock.update(50f, 0f, SLOP));
    }
}

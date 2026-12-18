package com.android.launcher66;

import static com.android.launcher66.HiddenStatusEdge.Route.*;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class HiddenStatusEdgeTest {
    private final HiddenStatusEdge edge = new HiddenStatusEdge(10, 500);

    @Test public void swipeDownAboveAnyPaneOwnsTheRestEvenWhenTheBarAppears() {
        for (int x : new int[]{0, 540, 1079}) {
            assertEquals(PASS, edge.event(0, x, 88, 0, 1, 89, true));
            assertEquals(REVEAL, edge.event(2, x+12, 120, 45, 1, 89, true));
            assertEquals(REVEAL, edge.event(2, x+80, 80, 60, 1, 0, false));
            assertEquals(REVEAL, edge.event(1, x, 20, 200, 1, 0, false));
            assertEquals(PASS, edge.current());
        }
    }

    @Test public void aFastDownwardFlickCanFirstCrossSlopOnLift() {
        edge.event(0, 300, 73, 0, 1, 89, true);
        assertEquals(REVEAL, edge.event(1, 325, 170, 85, 1, 89, true));
        assertEquals(PASS, edge.current());
        edge.event(0, 300, 73, 100, 1, 89, true);
        assertEquals(PASS, edge.event(3, 325, 170, 185, 1, 89, true));
    }

    @Test public void wholeEdgePagesOnlyWithPermissionAndPreference() {
        for (int y : new int[]{0, 44, 88, 89}) {
            for (boolean pages : new boolean[]{true, false}) {
                edge.event(0, 1050, y, 0, 1, 89, pages);
                HiddenStatusEdge.Route expected = pages && y < 89 ? PAGE : PASS;
                assertEquals(expected, edge.event(2, 1000, y+1, 20, 1, 89, pages));
                assertEquals(expected, edge.event(3, 1000, y+1, 30, 1, 89, pages));
                assertEquals(PASS, edge.current());
            }
        }
    }

    @Test public void tapsLongPressUpAndMultiTouchStayWithTheTarget() {
        edge.event(0, 5, 25, 0, 1, 89, true);
        assertEquals(PASS, edge.event(1, 5, 29, 100, 1, 89, true));
        edge.event(0, 5, 25, 0, 1, 89, true);
        assertEquals(PASS, edge.event(2, 5, 120, 501, 1, 89, true));
        edge.event(0, 5, 25, 0, 1, 89, true);
        assertEquals(PASS, edge.event(2, 5, 3, 51, 1, 89, true));
        edge.event(0, 5, 25, 0, 1, 89, true);
        assertEquals(PASS, edge.event(5, 5, 25, 10, 2, 89, true));
        assertEquals(PASS, edge.event(2, 5, 100, 20, 1, 89, true));
    }
}

package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** The control "Icon position" by the owner's words of 2026-12-22. */
class IconPlaceArrowsTest {

    private static final float GAP = 0.02f;
    private static final float E = 0.0001f;

    private static IconPlaceArrows.Arrow arrow(float column, float row, int dx, int dy) {
        return IconPlaceArrows.arrow(column, row, dx, dy, GAP);
    }

    private static List<String> shown(float column, float row) {
        List<String> shown = new ArrayList<>();
        for (int[] d : IconPlaceArrows.DIRECTIONS) {
            if (arrow(column, row, d[0], d[1]).strength() > 0) shown.add(d[0] + "," + d[1]);
        }
        return shown;
    }

    private static float length(IconPlaceArrows.Arrow a) {
        return (float) Math.hypot(a.toX() - a.fromX(), a.toY() - a.fromY());
    }

    @Test
    void inTheMiddleAllEightHeadsLieOnTheInscribedCircle() {
        assertEquals(8, shown(1, 1).size());
        for (int[] d : IconPlaceArrows.DIRECTIONS) {
            IconPlaceArrows.Arrow a = arrow(1, 1, d[0], d[1]);
            assertEquals(0.5f, Math.hypot(a.toX() - 0.5, a.toY() - 0.5), E);
            assertEquals(0.25f - GAP, length(a), E, "all as long");
        }
    }

    @Test
    void inTheUpperLeftCornerThreeArrowsAreLeftAndLonger() {
        assertEquals(List.of("1,0", "0,1", "1,1"), shown(0, 0));
        assertEquals(0.25f, IconPlaceArrows.centre(0), E);
        IconPlaceArrows.Arrow right = arrow(0, 0, 1, 0);
        assertEquals(1f, right.toX(), E);
        assertEquals(0.25f, right.toY(), E, "along the edge with the icon's middle");
        IconPlaceArrows.Arrow down = arrow(0, 0, 0, 1);
        assertEquals(0.25f, down.toX(), E);
        assertEquals(1f, down.toY(), E);
        IconPlaceArrows.Arrow slanting = arrow(0, 0, 1, 1);
        assertEquals(arrow(1, 1, 1, 1).toX(), slanting.toX(), E, "its head stays on the circle");
        assertEquals(arrow(1, 1, 1, 1).toY(), slanting.toY(), E);
        assertTrue(length(right) > length(arrow(1, 1, 1, 0)) + 0.2f);
        assertTrue(length(down) > length(arrow(1, 1, 0, 1)) + 0.2f);
        assertTrue(length(slanting) > length(arrow(1, 1, 1, 1)) + 0.2f);
    }

    @Test
    void atTheMiddleOfAnEdgeTheArrowsOfThatSideAreGone() {
        assertEquals(List.of("-1,0", "1,0", "-1,1", "0,1", "1,1"), shown(1, 0));
        assertEquals(List.of("-1,-1", "0,-1", "-1,0", "-1,1", "0,1"), shown(2, 1));
    }

    @Test
    void aSlantingArrowIsAlwaysAt45DegreesWithItsHeadOnTheCircle() {
        int seen = 0;
        for (float column = 0; column <= 2; column += 0.25f) {
            for (float row = 0; row <= 2; row += 0.25f) {
                for (int[] d : IconPlaceArrows.DIRECTIONS) {
                    IconPlaceArrows.Arrow a = arrow(column, row, d[0], d[1]);
                    if (d[0] == 0 || d[1] == 0 || a.strength() == 0) continue;
                    seen++;
                    float wayX = a.toX() - IconPlaceArrows.centre(column), wayY = a.toY() - IconPlaceArrows.centre(row);
                    assertEquals(Math.abs(wayX), Math.abs(wayY), E, "45 degrees to both axes");
                    assertTrue(wayX * d[0] > 0 && wayY * d[1] > 0);
                    assertEquals(0.5f, Math.hypot(a.toX() - 0.5, a.toY() - 0.5), E, "on the inscribed circle");
                }
            }
        }
        assertTrue(seen > 100);
        // At the middle of the upper edge the two that are left are longer than from the middle, and mirror each other
        IconPlaceArrows.Arrow left = arrow(1, 0, -1, 1), right = arrow(1, 0, 1, 1);
        assertEquals(1f, left.toX() + right.toX(), E);
        assertEquals(left.toY(), right.toY(), E);
        assertTrue(length(left) > length(arrow(1, 1, -1, 1)) + 0.1f);
        for (int place = 0; place < 9; place++) {
            for (int[] d : IconPlaceArrows.DIRECTIONS) {
                float strength = arrow(place % 3, place / 3, d[0], d[1]).strength();
                assertTrue(strength == 0 || strength == 1, "at rest an arrow is there or not");
            }
        }
    }

    @Test
    void anArrowStartsOutsideTheIconAndFadesOnTheWay() {
        for (float column = 0; column <= 2; column += 0.25f) {
            for (float row = 0; row <= 2; row += 0.25f) {
                for (int[] d : IconPlaceArrows.DIRECTIONS) {
                    IconPlaceArrows.Arrow a = arrow(column, row, d[0], d[1]);
                    assertTrue(a.strength() >= 0 && a.strength() <= 1);
                    if (a.strength() == 0) continue;
                    double away = Math.hypot(a.fromX() - IconPlaceArrows.centre(column),
                            a.fromY() - IconPlaceArrows.centre(row));
                    assertEquals(IconPlaceArrows.ICON / 2 + GAP, away, E);
                    assertTrue(a.toX() >= -E && a.toX() <= 1 + E && a.toY() >= -E && a.toY() <= 1 + E);
                }
            }
        }
        assertEquals(0.25f, arrow(0.25f, 1, -1, 0).strength(), E);
    }

    @Test
    void aTouchMeansTheNearestArrowAndNoneOnTheIcon() {
        for (int[] d : IconPlaceArrows.DIRECTIONS) {
            IconPlaceArrows.Arrow a = arrow(1, 1, d[0], d[1]);
            assertArrayEquals(d, IconPlaceArrows.touched(1, 1, a.toX(), a.toY(), GAP, 0.12f));
        }
        assertNull(IconPlaceArrows.touched(1, 1, 0.5f, 0.5f, GAP, 0.12f));
        for (int[] d : IconPlaceArrows.DIRECTIONS) {
            IconPlaceArrows.Arrow a = arrow(1, 1, d[0], d[1]);
            assertArrayEquals(d, IconPlaceArrows.touched(1, 1, a.fromX(), a.fromY(), GAP, 0.12f), "its start beside the icon");
        }
        assertNull(IconPlaceArrows.touched(0, 0, 1f, 0f, GAP, 0.12f), "a corner far from every arrow");
        assertArrayEquals(new int[]{1, 1}, IconPlaceArrows.touched(0, 0, 0.7f, 0.7f, GAP, 0.12f));
    }
}

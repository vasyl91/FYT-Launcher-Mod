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
    void aTouchOnAnArrowOrInItsMarginMeansTheArrow() {
        for (int place = 0; place < 9; place++) {
            int column = place % 3, row = place / 3;
            for (int[] d : IconPlaceArrows.DIRECTIONS) {
                IconPlaceArrows.Arrow a = arrow(column, row, d[0], d[1]);
                if (a.strength() == 0) continue;
                float margin = IconPlaceArrows.margin(column, row, d, GAP);
                assertTrue(margin > 0.09f, "nearly a tenth of the square on each side of the line: " + margin);
                float length = length(a);
                float acrossX = -(a.toY() - a.fromY()) / length, acrossY = (a.toX() - a.fromX()) / length;
                for (float along = 0; along <= 1; along += 0.1f) {
                    float x = a.fromX() + along * (a.toX() - a.fromX()), y = a.fromY() + along * (a.toY() - a.fromY());
                    for (float beside : new float[]{0, 0.98f * margin, -0.98f * margin}) {
                        assertArrayEquals(d, IconPlaceArrows.touched(column, row, x + beside * acrossX,
                                y + beside * acrossY, GAP), "place " + place);
                    }
                }
            }
        }
    }

    @Test
    void theMarginsOfTwoArrowsNeverLieOverEachOther() {
        for (int place = 0; place < 9; place++) {
            int column = place % 3, row = place / 3;
            for (int ix = -5; ix <= 105; ix++) {
                for (int iy = -5; iy <= 105; iy++) {
                    int taken = 0;
                    for (int[] d : IconPlaceArrows.DIRECTIONS) {
                        IconPlaceArrows.Arrow a = arrow(column, row, d[0], d[1]);
                        if (a.strength() > 0 && a.distance(ix / 100f, iy / 100f)
                                < IconPlaceArrows.margin(column, row, d, GAP) - E) taken++;
                    }
                    assertTrue(taken <= 1, "place " + place + " at " + ix + ", " + iy);
                }
            }
        }
    }

    @Test
    void aTouchBesideEveryMarginCountsByItsField() {
        // From the middle each field is its own way; past an edge of the square the field at that edge counts
        assertArrayEquals(new int[]{-1, -1}, IconPlaceArrows.touched(1, 1, 0.01f, 0.01f, GAP));
        assertArrayEquals(new int[]{1, -1}, IconPlaceArrows.touched(1, 1, 1.05f, -0.05f, GAP));
        // From the corner the field to the right of the next one is still the way to the right, the others slant or go down
        assertArrayEquals(new int[]{1, 0}, IconPlaceArrows.touched(0, 0, 1f, 0f, GAP));
        assertArrayEquals(new int[]{0, 1}, IconPlaceArrows.touched(0, 0, 0f, 1f, GAP));
        assertArrayEquals(new int[]{1, 1}, IconPlaceArrows.touched(0, 0, 1f, 1f, GAP));
        assertArrayEquals(new int[]{-1, 1}, IconPlaceArrows.touched(2, 1, 0f, 1f, GAP));
    }

    @Test
    void onlyTheIconsOwnFieldMeansNothing() {
        for (int place = 0; place < 9; place++) {
            int column = place % 3, row = place / 3;
            assertNull(IconPlaceArrows.touched(column, row, (column + 0.5f) / 3, (row + 0.5f) / 3, GAP));
            for (int field = 0; field < 9; field++) {
                if (field == place) continue;
                int[] d = IconPlaceArrows.touched(column, row, (field % 3 + 0.5f) / 3, (field / 3 + 0.5f) / 3, GAP);
                assertTrue(arrow(column, row, d[0], d[1]).strength() == 1, "a way there is: " + place + " to " + field);
            }
        }
    }
}

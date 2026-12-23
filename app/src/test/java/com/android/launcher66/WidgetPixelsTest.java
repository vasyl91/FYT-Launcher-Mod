package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.WidgetPixels.Painted;

import org.junit.jupiter.api.Test;

class WidgetPixelsTest {
    private static final int CARD = 0x336699;

    /** One pixel of a picture. */
    private interface Picture {
        int at(int x, int y);
    }

    /** The share of a pixel a rectangle with round corners covers. */
    private static float covered(float x, float y, float left, float top, float right, float bottom, float radius) {
        float dx = Math.max(Math.max(left + radius - x, x - (right - radius)), 0f);
        float dy = Math.max(Math.max(top + radius - y, y - (bottom - radius)), 0f);
        if (x < left || y < top || x > right || y > bottom) return 0f;
        return dx > 0f && dy > 0f ? Math.max(0f, Math.min(1f, radius - (float) Math.hypot(dx, dy) + 0.5f)) : 1f;
    }

    private static Picture card(int w, int h, int margin, float radius, int alpha) {
        return (x, y) -> Math.round(alpha * covered(x + 0.5f, y + 0.5f, margin, margin, w - margin, h - margin, radius))
                << 24 | CARD;
    }

    private static Painted painted(int w, int h, Picture picture) {
        int[] rows = new int[3 * w], columns = new int[3 * h];
        for (int i = 0; i < 3; i++) {
            for (int x = 0; x < w; x++) rows[i * w + x] = picture.at(x, (int) (h * WidgetPixels.LINES[i]));
            for (int y = 0; y < h; y++) columns[3 * y + i] = picture.at((int) (w * WidgetPixels.LINES[i]), y);
        }
        return WidgetPixels.painted(rows, w, columns, h);
    }

    @Test void aCardIsFoundWithItsRoundCornersAndWithoutItsMargins() {
        assertEquals(new Painted(0, 0, 400, 200, true), painted(400, 200, card(400, 200, 0, 60, 255)));
        assertEquals(new Painted(12, 12, 388, 188, true), painted(400, 200, card(400, 200, 12, 30, 255)));
        assertEquals(new Painted(0, 0, 400, 200, true), painted(400, 200, card(400, 200, 0, 0, 40)));
        assertEquals(new Painted(0, 0, 400, 80, true), painted(400, 80, card(400, 80, 0, 40, 255)), "a pill");
        assertEquals(new Painted(0, 0, 80, 400, true), painted(80, 400, card(80, 400, 0, 40, 255)), "standing");
    }

    @Test void aShadowIsNotPartOfTheCard() {
        Picture card = card(400, 200, 10, 30, 255);
        Picture shadow = (x, y) -> {
            int away = Math.min(Math.min(x, y), Math.min(399 - x, 199 - y));
            int painted = card.at(x, y);
            return painted >>> 24 > 0 ? painted : Math.min(80, 8 * away) << 24;
        };
        assertEquals(new Painted(10, 10, 390, 190, true), painted(400, 200, shadow));
    }

    @Test void aTranslucentCardWithTextInItIsOneCard() {
        Picture card = card(400, 200, 0, 30, 60);
        Painted found = painted(400, 200, (x, y) -> x > 100 && x < 300 && y > 40 && y < 160 && x % 9 < 4 ? -1 : card.at(x, y));
        assertEquals(new Painted(0, 0, 400, 200, true), found);
    }

    @Test void aDialADrawnTextAndNothingAreNoCards() {
        for (int size : new int[] {60, 120, 300, 500}) {
            assertFalse(painted(size, size, card(size, size, 0, size / 2f, 255)).card(), "a dial of " + size);
        }
        Painted text = painted(400, 200, (x, y) -> x > 60 && x < 340 && (x + y / 3) % 90 < 30 && y > 40 && y < 150 ? -1 : 0);
        assertFalse(text.card());
        assertNull(painted(400, 200, (x, y) -> 0x0A000000));
    }

    // ---------------------------------------------------------------- the corners

    private static int[] corner(int side, Picture picture) {
        int[] pixels = new int[side * side];
        for (int y = 0; y < side; y++) for (int x = 0; x < side; x++) pixels[y * side + x] = picture.at(x, y);
        return pixels;
    }

    /** The alpha with the filling over the picture. */
    private static float together(int below, int over) {
        float a = (below >>> 24) / 255f, b = (over >>> 24) / 255f;
        return 255f * (b + a * (1f - b));
    }

    @Test void aRounderCornerIsFilledUpToTheChosenOne() {
        for (int alpha : new int[] {255, 90}) for (int radius : new int[] {0, 20}) {
            int side = 100;
            int[] painted = corner(side, card(400, 200, 0, 60, alpha));
            int[] filling = WidgetPixels.filling(painted, side, radius, false, 3);
            assertNotNull(filling);
            for (int y = 0; y < side; y++) for (int x = 0; x < side; x++) {
                int i = y * side + x;
                if (filling[i] != 0) assertEquals(CARD, filling[i] & 0xFFFFFF);
                if (x >= radius || y >= radius || Math.hypot(radius - x - .5, radius - y - .5) <= radius) {
                    assertEquals(alpha, together(painted[i], filling[i]), alpha * 0.05f, x + "," + y);
                }
            }
            assertEquals(radius == 0, filling[0] != 0, "outside of the chosen corner there is nothing");
        }
    }

    @Test void aCornerThatIsNotRounderIsLeftAlone() {
        for (float radius : new float[] {20f, 20.5f, 24f, 60f}) {
            assertNull(WidgetPixels.filling(corner(100, card(400, 200, 0, 20, 255)), 100, radius, false, 3));
        }
        assertNull(WidgetPixels.filling(corner(100, card(400, 200, 0, 0, 255)), 100, 0, false, 3));
        assertNull(WidgetPixels.filling(corner(100, (x, y) -> 0), 100, 20, false, 3));
        assertNull(WidgetPixels.filling(new int[16], 4, 20, false, 3));
    }

    @Test void theColourIsNotThatOfTheBorder() {
        Picture outer = card(400, 200, 0, 60, 255), inner = card(400, 200, 2, 58, 255);
        int[] painted = corner(100, (x, y) -> inner.at(x, y) >>> 24 > 200 ? inner.at(x, y) : outer.at(x, y) & 0xFF000000 | 0xFF0000);
        int[] filling = WidgetPixels.filling(painted, 100, 10, false, 5);
        assertEquals(CARD, filling[5 * 100 + 5] & 0xFFFFFF);
    }

    @Test void withoutACutTheFillingHasTheChosenCornerItself() {
        int[] painted = corner(100, card(400, 200, 0, 60, 255));
        int[] free = WidgetPixels.filling(painted, 100, 20, true, 3), cut = WidgetPixels.filling(painted, 100, 20, false, 3);
        int softer = 0;
        for (int i = 0; i < free.length; i++) {
            assertTrue(free[i] >>> 24 <= cut[i] >>> 24);
            if (free[i] >>> 24 < cut[i] >>> 24) softer++;
        }
        assertTrue(softer > 10 && softer < 100, "only along the arc: " + softer);
    }

    @Test void aPillIsFilledToARectangle() {
        int[] painted = corner(40, card(400, 80, 0, 40, 255));
        int[] filling = WidgetPixels.filling(painted, 40, 10, false, 3);
        for (int at = 5; at < 40; at++) {
            assertEquals(255f, together(painted[at * 40 + 5], filling[at * 40 + 5]), 1f);
            assertEquals(255f, together(painted[5 * 40 + at], filling[5 * 40 + at]), 1f);
        }
    }
}

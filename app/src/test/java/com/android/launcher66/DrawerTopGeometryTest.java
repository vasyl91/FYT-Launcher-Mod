package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The drawer's top looks on every screen as on the A55 in portrait (the owner, 2026-12-02): the A55 keeps the pixels it
 * had (the box 48 dp, the strip 14% of its shorter side, the gap 8 dp, the text 16 sp), in both orientations; the 7862
 * gets the same shares of its screen.
 */
class DrawerTopGeometryTest {

    private static final float A55 = 2.8125f;

    @Test
    void theA55KeepsItsPixelsInBothOrientations() {
        for (DrawerTopGeometry g : new DrawerTopGeometry[] {DrawerTopGeometry.of(1080, 2340, A55),
                DrawerTopGeometry.of(2340, 1080, A55)}) {
            assertEquals(Math.round(48 * A55), g.box());
            assertEquals(Math.round(1080 * 0.14f), g.strip());
            assertEquals(Math.round(8 * A55), g.gap());
            assertEquals(16 * A55, g.textPx(1f), 0.01f);
            assertEquals(16 * A55 * 1.3f, g.textPx(1.3f), 0.01f, "with the user's font scale, as sp");
        }
    }

    @Test
    void the7862GetsTheA55sSharesOfItsScreen() {
        DrawerTopGeometry g = DrawerTopGeometry.of(2000, 1200, 1.5f);
        assertEquals(115, g.box());
        assertEquals(129, g.strip());
        assertEquals(19, g.gap());
        assertEquals(g.box() / 2000f, 135f / 2340f, 0.001f);
        assertEquals(g.strip() / 2000f, 151f / 2340f, 0.001f);
        assertTrue(g.strip() < Math.round(1200 * 0.14f), "lower than the strip was");
        assertTrue(g.box() > Math.round(48 * 1.5f), "taller than the box was");
    }

    @Test
    void neverSmallerThanTheScreensDp() {
        DrawerTopGeometry small = DrawerTopGeometry.of(720, 1280, 2f);
        assertEquals(96, small.box(), "48 dp");
        assertEquals(16, small.gap(), "8 dp");
        DrawerTopGeometry unknown = DrawerTopGeometry.of(0, 0, 2f);
        assertEquals(96, unknown.box());
        assertEquals(0, unknown.px(0f));
    }
}

package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** How a picture fills an icon shape (IconShapeFit). */
class IconShapeFitTest {
    private static final int SIZE = 100;
    private static final int BLUE = 0xFF2050C0;
    private static final int WHITE_LOGO = 0xFFFFFFFF;

    /** A disc of {@code fill} with a white square logo in its middle, on a clear picture with a margin. */
    private static int[] disc(int fill, int radius) {
        int[] argb = new int[SIZE * SIZE];
        float c = SIZE / 2f;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float dx = x + .5f - c, dy = y + .5f - c;
                if (dx * dx + dy * dy <= radius * radius) argb[y * SIZE + x] = fill;
                if (Math.abs(dx) < radius / 3f && Math.abs(dy) < radius / 3f) argb[y * SIZE + x] = WHITE_LOGO;
            }
        }
        return argb;
    }

    @Test void aDiscWithALogoIsFilledAndTheShapeTakesTheDiscsBoxInItsColour() {
        IconShapeFit fit = IconShapeFit.of(disc(BLUE, 44), SIZE, SIZE);
        assertTrue(fit.filled);
        assertEquals(BLUE, fit.background);
        assertEquals(88f, fit.side, 1f);
        assertEquals(6f, fit.boxLeft, 1f);
        assertEquals(6f, fit.boxTop, 1f);
        assertEquals(1f, fit.scale, 0f);
        assertEquals(0f, fit.dx, 0f);
        assertEquals(0f, fit.dy, 0f);
    }

    @Test void aLogoReachingTheRimOnAFewRaysDoesNotTintTheRim() {
        int[] argb = disc(BLUE, 44);
        // A red bar from the middle to the right edge of the disc.
        for (int y = 47; y < 53; y++) for (int x = 50; x < 94; x++) argb[y * SIZE + x] = 0xFFFF0000;
        IconShapeFit fit = IconShapeFit.of(argb, SIZE, SIZE);
        assertEquals(BLUE, fit.background);
        for (int rim : fit.rims) assertEquals(BLUE, rim);
    }

    @Test void aGradientGoesOnPastTheOldOutlineWithoutASeam() {
        int[] argb = new int[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++) {
            int red = Math.round(255f * y / (SIZE - 1));
            for (int x = 0; x < SIZE; x++) {
                float dx = x + .5f - 50, dy = y + .5f - 50;
                if (dx * dx + dy * dy <= 44 * 44) argb[y * SIZE + x] = 0xFF000000 | red << 16 | 0x40;
            }
        }
        IconShapeFit fit = IconShapeFit.of(argb, SIZE, SIZE);
        assertTrue(fit.filled);
        int[] backdrop = fit.backdrop(argb, SIZE, SIZE);
        int top = (backdrop[5 * SIZE + 50] >> 16) & 0xFF, bottom = (backdrop[94 * SIZE + 50] >> 16) & 0xFF;
        assertTrue(top < 40 && bottom > 215, top + " at the top, " + bottom + " at the bottom");
        // The square's corners, outside the disc, continue the colour of the rim next to them.
        int topLeft = (backdrop[7 * SIZE + 7] >> 16) & 0xFF, bottomRight = (backdrop[92 * SIZE + 92] >> 16) & 0xFF;
        assertTrue(topLeft < 90 && bottomRight > 165, topLeft + " top left, " + bottomRight + " bottom right");
    }

    @Test void aFreeStandingLogoHasAWhiteBackdrop() {
        int[] argb = new int[SIZE * SIZE];
        for (int y = 45; y < 55; y++) for (int x = 20; x < 80; x++) argb[y * SIZE + x] = BLUE;
        int[] backdrop = IconShapeFit.of(argb, SIZE, SIZE).backdrop(argb, SIZE, SIZE);
        for (int c : backdrop) assertEquals(IconShapeFit.WHITE, c);
    }

    @Test void aFullPictureTakesTheWholeBox() {
        int[] argb = new int[SIZE * SIZE];
        java.util.Arrays.fill(argb, BLUE);
        IconShapeFit fit = IconShapeFit.of(argb, SIZE, SIZE);
        assertTrue(fit.filled);
        assertEquals(0f, fit.boxLeft, 0f);
        assertEquals(SIZE, fit.side, 0f);
    }

    @Test void aThinLogoIsFreeStandingOnWhiteAtSeventyPercentOfTheShape() {
        int[] argb = new int[SIZE * SIZE];
        // A plus sign: it covers little of its box.
        for (int y = 20; y < 80; y++) for (int x = 45; x < 55; x++) argb[y * SIZE + x] = BLUE;
        for (int y = 45; y < 55; y++) for (int x = 20; x < 80; x++) argb[y * SIZE + x] = BLUE;
        IconShapeFit fit = IconShapeFit.of(argb, SIZE, SIZE);
        assertFalse(fit.filled);
        assertEquals(IconShapeFit.WHITE, fit.background);
        assertEquals(90f, fit.side, 0.01f);
        assertEquals(5f, fit.boxLeft, 0.01f);
        // The logo's 60px become 70% of the 90px shape, centred.
        assertEquals(63f / 60f, fit.scale, 0.001f);
        assertEquals(50f, 50f * fit.scale + fit.dx, 0.01f);
        assertEquals(50f, 50f * fit.scale + fit.dy, 0.01f);
    }

    @Test void aSmallLogoIsNotEnlargedPastTheLimit() {
        int[] argb = new int[SIZE * SIZE];
        for (int y = 45; y < 55; y++) for (int x = 40; x < 60; x++) argb[y * SIZE + x] = BLUE;
        IconShapeFit fit = IconShapeFit.of(argb, SIZE, SIZE);
        assertFalse(fit.filled);
        assertEquals(IconShapeFit.MOST_ENLARGED, fit.scale, 0f);
    }

    @Test void softShadowsDoNotCount() {
        int[] argb = disc(BLUE, 40);
        for (int i = 0; i < argb.length; i++) if (argb[i] == 0) argb[i] = 0x40000000;
        IconShapeFit fit = IconShapeFit.of(argb, SIZE, SIZE);
        assertTrue(fit.filled);
        assertEquals(80f, fit.side, 1f);
    }

    @Test void anEmptyPictureGetsAWhiteShape() {
        IconShapeFit fit = IconShapeFit.of(new int[SIZE * SIZE], SIZE, SIZE);
        assertFalse(fit.filled);
        assertEquals(IconShapeFit.WHITE, fit.background);
        assertEquals(90f, fit.side, 0.01f);
    }
}

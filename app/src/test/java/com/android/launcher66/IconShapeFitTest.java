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
        assertFalse(fit.needsRimBlending());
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
        assertTrue(fit.needsRimBlending());
        int[] backdrop = fit.backdrop(argb, SIZE, SIZE);
        int top = (backdrop[5 * SIZE + 50] >> 16) & 0xFF, bottom = (backdrop[94 * SIZE + 50] >> 16) & 0xFF;
        assertTrue(top < 40 && bottom > 215, top + " at the top, " + bottom + " at the bottom");
        // The square's corners, outside the disc, continue the colour of the rim next to them.
        int topLeft = (backdrop[7 * SIZE + 7] >> 16) & 0xFF, bottomRight = (backdrop[92 * SIZE + 92] >> 16) & 0xFF;
        assertTrue(topLeft < 90 && bottomRight > 165, topLeft + " top left, " + bottomRight + " bottom right");
    }

    @Test void aFreeStandingLogoHasOneBackdropInItsOwnHue() {
        int[] argb = new int[SIZE * SIZE];
        for (int y = 45; y < 55; y++) for (int x = 20; x < 80; x++) argb[y * SIZE + x] = BLUE;
        IconShapeFit fit = IconShapeFit.of(argb, SIZE, SIZE);
        for (int c : fit.backdrop(argb, SIZE, SIZE)) assertEquals(fit.background, c);
        assertLightTintOfBlue(fit.background);
    }

    /** A light colour, not white, whose blue is its strongest channel and whose red its weakest, as in BLUE. */
    private static void assertLightTintOfBlue(int color) {
        int r = (color >> 16) & 0xFF, g = (color >> 8) & 0xFF, b = color & 0xFF;
        assertTrue(color != IconShapeFit.WHITE, "a colour of its own, not white");
        assertTrue(b > g && g > r, Integer.toHexString(color) + " has the hue of the logo");
        assertTrue(r > 180, Integer.toHexString(color) + " is light");
    }

    /** A plus sign of {@code color}: it covers little of its box, so it is a free-standing logo. */
    private static int[] plus(int color) {
        int[] argb = new int[SIZE * SIZE];
        for (int y = 20; y < 80; y++) for (int x = 45; x < 55; x++) argb[y * SIZE + x] = color;
        for (int y = 45; y < 55; y++) for (int x = 20; x < 80; x++) argb[y * SIZE + x] = color;
        return argb;
    }

    @Test void allChannelValuesKeepTheirExactLuminance() {
        for (int v = 0; v <= 255; v++) {
            float c = v / 255f;
            double linear = c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
            assertEquals(0.2126 * linear, IconShapeFit.luminance(0xff000000 | v << 16));
            assertEquals(0.7152 * linear, IconShapeFit.luminance(0xff000000 | v << 8));
            assertEquals(0.0722 * linear, IconShapeFit.luminance(0xff000000 | v));
        }
    }

    @Test void aWhiteOrAYellowLogoGetsADarkBackground() {
        int white = IconShapeFit.matching(plus(WHITE_LOGO), SIZE, SIZE);
        int grey = (white >> 16) & 0xFF;
        assertEquals(grey, (white >> 8) & 0xFF);
        assertEquals(grey, white & 0xFF);
        assertTrue(grey < 100, Integer.toHexString(white) + " is a dark grey");
        int yellow = IconShapeFit.matching(plus(0xFFFFEB3B), SIZE, SIZE);
        assertTrue(IconShapeFit.contrast(IconShapeFit.luminance(yellow), IconShapeFit.luminance(0xFFFFEB3B)) > 3,
                Integer.toHexString(yellow) + " under a yellow logo");
        int r = (yellow >> 16) & 0xFF, g = (yellow >> 8) & 0xFF, b = yellow & 0xFF;
        assertTrue(r > b && g > b, Integer.toHexString(yellow) + " keeps the yellow hue");
    }

    @Test void aBlackLogoGetsALightGrey() {
        int color = IconShapeFit.matching(plus(0xFF000000), SIZE, SIZE);
        assertEquals((color >> 16) & 0xFF, color & 0xFF);
        assertTrue((color & 0xFF) > 200, Integer.toHexString(color));
    }

    @Test void theMainColourOfAManyColouredLogoWins() {
        int[] argb = plus(0xFF2E7D32);
        // a small red dot does not outweigh the green
        for (int y = 47; y < 53; y++) for (int x = 47; x < 53; x++) argb[y * SIZE + x] = 0xFFE53935;
        int color = IconShapeFit.matching(argb, SIZE, SIZE);
        int r = (color >> 16) & 0xFF, g = (color >> 8) & 0xFF, b = color & 0xFF;
        assertTrue(g > r && g > b, Integer.toHexString(color) + " is green");
    }

    @Test void hslGivesTheKnownColours() {
        assertEquals(0xFFFF0000, IconShapeFit.hsl(0, 1, 0.5f));
        assertEquals(0xFF00FF00, IconShapeFit.hsl(120, 1, 0.5f));
        assertEquals(0xFF0000FF, IconShapeFit.hsl(240, 1, 0.5f));
        assertEquals(0xFF808080, IconShapeFit.hsl(200, 0, 0.5f));
    }

    @Test void aFullPictureTakesTheWholeBox() {
        int[] argb = new int[SIZE * SIZE];
        java.util.Arrays.fill(argb, BLUE);
        IconShapeFit fit = IconShapeFit.of(argb, SIZE, SIZE);
        assertTrue(fit.filled);
        assertEquals(0f, fit.boxLeft, 0f);
        assertEquals(SIZE, fit.side, 0f);
    }

    @Test void aThinLogoIsFreeStandingAtSeventyPercentOfTheShape() {
        IconShapeFit fit = IconShapeFit.of(plus(BLUE), SIZE, SIZE);
        assertFalse(fit.filled);
        assertLightTintOfBlue(fit.background);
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

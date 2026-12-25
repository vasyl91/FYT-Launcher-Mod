package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.function.IntBinaryOperator;

/** The sign of an app's icon for the apps that an icon pack does not have (IconGlyph). */
class IconGlyphTest {
    private static final int SIDE = 144, MIDDLE = SIDE / 2;

    private static int[] picture(IntBinaryOperator color) {
        int[] pixels = new int[SIDE * SIDE];
        for (int i = 0; i < pixels.length; i++) pixels[i] = color.applyAsInt(i % SIDE, i / SIDE);
        return pixels;
    }

    private static boolean box(int x, int y, int half) {
        return Math.abs(x - MIDDLE) <= half && Math.abs(y - MIDDLE) <= half;
    }

    private static int at(int[] sign, int x, int y) {
        return sign[y * SIDE + x];
    }

    @Test
    void aLogoIsTheSignOnADarkAndOnALightGround() {
        for (int[] pair : new int[][] {{0xff101010, 0xffffffff}, {0xffffffff, 0xff101010}, {0xffffd000, 0xffd02020}}) {
            int[] sign = IconGlyph.of(picture((x, y) -> box(x, y, 20) ? pair[1] : pair[0]), SIDE, false);
            assertNotNull(sign);
            assertEquals(255, at(sign, MIDDLE, MIDDLE));
            assertEquals(0, at(sign, MIDDLE, 30));
            assertEquals(0, at(sign, 0, 0));
        }
    }

    /** The two colours are read as exactly as they are drawn, on lines two pixels wide with soft edges too. */
    @Test
    void thePairOfAPackIsReadFromItsIcons() {
        for (int[] pair : new int[][] {{0xff101010, 0xffffffff}, {0xffe0e8f8, 0xff203060}, {0xff0a0a10, 0xffb0c0ff}}) {
            int[] icon = picture((x, y) -> {
                int away = Math.max(Math.abs(x - MIDDLE), Math.abs(y - MIDDLE));
                return away == 25 || away == 26 ? pair[1] : away == 24 || away == 27 ? mix(pair[0], pair[1]) : pair[0];
            });
            org.junit.jupiter.api.Assertions.assertArrayEquals(new int[] {pair[1], pair[0]}, IconGlyph.pair(icon, SIDE, false));
            int[] lines = picture((x, y) -> box(x, y, 26) && !box(x, y, 24) ? pair[1] : 0);
            for (boolean free : new boolean[] {true, false}) {
                org.junit.jupiter.api.Assertions.assertArrayEquals(new int[] {pair[1]}, IconGlyph.pair(lines, SIDE, free));
            }
        }
        assertNull(IconGlyph.pair(picture((x, y) -> 0xff305070), SIDE, false), "one colour");
        assertNull(IconGlyph.pair(picture((x, y) -> 0), SIDE, true), "nothing");
        assertNull(IconGlyph.pair(picture((x, y) -> !box(x, y, 25) ? 0xffffffff
                : 0xff << 24 | (x * 9 & 0xFF) << 16 | (y * 7 & 0xFF) << 8 | (x * y & 0xFF)), SIDE, false), "all colours");
    }

    private static int mix(int a, int b) {
        return 0xff << 24 | ((a >> 16 & 255) + (b >> 16 & 255)) / 2 << 16 | ((a >> 8 & 255) + (b >> 8 & 255)) / 2 << 8
                | ((a & 255) + (b & 255)) / 2;
    }

    @Test
    void aPackHasAPairWhenMostOfItsIconsAreInIt() {
        int[] one = {0xffffffff, 0xff102030}, shade = {0xfffafafa, 0xff142434}, other = {0xffff0000, 0xff102030},
                lines = {0xffffffff};
        assertEquals(one, IconGlyph.common(java.util.List.of(one, shade, other)));
        assertNull(IconGlyph.common(java.util.List.of(one, other)));
        assertNull(IconGlyph.common(java.util.Arrays.asList(one, null)));
        assertNull(IconGlyph.common(java.util.List.of(one, lines)));
        assertEquals(lines, IconGlyph.common(java.util.List.of(lines)));
        assertNull(IconGlyph.common(java.util.List.of()));
    }

    @Test
    void aGradientFromSideToSideIsGroundAndTheSignOverItHasOneShade() {
        int[] sign = IconGlyph.of(picture((x, y) -> box(x, y, 22) ? 0xffffffff
                : 0xff000000 | (0x40 + x) << 16 | 0x30 << 8 | (0xf0 - y)), SIDE, false);
        assertNotNull(sign);
        for (int x = 0; x < SIDE; x++) assertEquals(0, at(sign, x, 20), "ground at " + x);
        assertEquals(255, at(sign, MIDDLE - 20, MIDDLE + 20));
        assertEquals(255, at(sign, MIDDLE + 20, MIDDLE - 20));
    }

    /** The pack's icons have one colour, but two parts of a logo must not become one blot. */
    @Test
    void thePartsOfALogoThatStandOutLessAreFainter() {
        int[] sign = IconGlyph.of(picture((x, y) -> !box(x, y, 22) ? 0xffffffff : x < MIDDLE ? 0xff000000 : 0xffa0a0a0),
                SIDE, false);
        assertNotNull(sign);
        assertEquals(255, at(sign, MIDDLE - 10, MIDDLE));
        int faint = at(sign, MIDDLE + 10, MIDDLE);
        assertTrue(faint >= 255 * IconGlyph.FAINTEST - 2 && faint < 180, "faint part " + faint);
    }

    @Test
    void aLogoThatReachesTheRimLeavesTheGroundWhatItIs() {
        // A bar across the whole icon, over a quarter of the rim
        int[] sign = IconGlyph.of(picture((x, y) -> Math.abs(y - MIDDLE) < 12 ? 0xff2040ff : 0xffffffff), SIDE, false);
        assertNotNull(sign);
        assertEquals(255, at(sign, 40, MIDDLE));
        assertEquals(0, at(sign, 40, 40));
    }

    @Test
    void aFreeLogoIsItsOwnOpacityWhateverItsColorIs() {
        for (int color : new int[] {0xff000000, 0xffffffff, 0xff20c060}) {
            int[] sign = IconGlyph.of(picture((x, y) -> box(x, y, 30) ? color : 0), SIDE, true);
            assertNotNull(sign);
            assertEquals(255, at(sign, MIDDLE, MIDDLE));
            assertEquals(0, at(sign, 5, 5));
        }
        assertNull(IconGlyph.of(picture((x, y) -> 0), SIDE, true), "an empty picture");
    }

    @Test
    void aPictureWithoutAGroundKeepsItsShadesAndItsRimIsTheGround() {
        // Rings from a dark rim to a bright middle, in two halves so that no plane fits the rim
        int[] sign = IconGlyph.of(picture((x, y) -> {
            int away = (int) Math.hypot(x - MIDDLE, y - MIDDLE);
            int bright = Math.max(0, 230 - away * 4) + ((x / 6 + y / 6) % 2 == 0 ? 0 : 25);
            return 0xff000000 | bright << 16 | bright << 8 | ((x + y) % 24 < 12 ? bright : 90);
        }), SIDE, false);
        assertNotNull(sign);
        assertTrue(at(sign, MIDDLE, MIDDLE) > 200);
        assertTrue(at(sign, MIDDLE, 26) < 80);
    }

    @Test
    void aPlainPictureHasNoSign() {
        assertNull(IconGlyph.of(picture((x, y) -> 0xff3366cc), SIDE, false));
        assertNull(IconGlyph.of(picture((x, y) -> 0), SIDE, false));
    }
}

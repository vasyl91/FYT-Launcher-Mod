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

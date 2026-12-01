package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BarWindowWidthsTest {

    private static BarShares.Result usual(boolean portrait, BarOrder.Element... hidden) {
        BarOrder.Element[] all = BarOrder.Element.values();
        float[] widths = new float[all.length];
        boolean[] off = new boolean[all.length];
        for (BarOrder.Element e : all) {
            widths[e.ordinal()] = BarShares.usual(e, portrait);
        }
        for (BarOrder.Element e : hidden) {
            off[e.ordinal()] = true;
        }
        return BarShares.of(widths, off);
    }

    @Test
    void theWindowTakesTheWidthsOfThePagesBar() {
        BarShares.Result shares = usual(false);
        int[] widths = BarWindowWidths.of(2000, shares);
        assertArrayEquals(new int[] {180, 879, 601, 100, 240}, widths);
    }

    @Test
    void aHiddenDrawerButtonHasNoRoomAndNobodyTakesIt() {
        BarShares.Result shares = usual(false, BarOrder.Element.DRAWER);
        int[] widths = BarWindowWidths.of(2000, shares);
        assertEquals(0, widths[0], "the button has no room");
        assertEquals(Math.round(2000 * BarShares.usual(BarOrder.Element.APPS, false)), widths[1],
                "the apps list keeps the width it was given");
    }

    @Test
    void aHiddenMusicWidgetHasNoRoomInTheWindow() {
        BarShares.Result shares = usual(true, BarOrder.Element.MUSIC);
        int[] widths = BarWindowWidths.of(1080, shares);
        assertEquals(0, widths[2]);
        assertTrue(widths[0] > 0, "the button stays");
        assertTrue(widths[3] > 0, "the date is in the portrait bar too");
    }
}

package com.android.launcher66;

import static com.android.launcher66.BarOrder.Element.APPS;
import static com.android.launcher66.BarOrder.Element.DATE;
import static com.android.launcher66.BarOrder.Element.DRAWER;
import static com.android.launcher66.BarOrder.Element.MUSIC;
import static com.android.launcher66.BarOrder.Element.WEATHER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BarSharesTest {

    private static final float EPS = 0.0005f;

    private static float[] usualWidths(boolean portrait) {
        BarOrder.Element[] all = BarOrder.Element.values();
        float[] widths = new float[all.length];
        for (BarOrder.Element e : all) {
            widths[e.ordinal()] = BarShares.usual(e, portrait);
        }
        return widths;
    }

    private static boolean[] hidden(BarOrder.Element... elements) {
        boolean[] hidden = new boolean[BarOrder.Element.values().length];
        for (BarOrder.Element e : elements) {
            hidden[e.ordinal()] = true;
        }
        return hidden;
    }

    @Test
    void theUsualSharesAreTheOwnersAndAddUpToTheWholeBarInBothOrientations() {
        assertEquals(0.09f, BarShares.usual(DRAWER, false), EPS);
        assertEquals(0.4395f, BarShares.usual(APPS, false), EPS);
        assertEquals(0.3005f, BarShares.usual(MUSIC, false), EPS);
        assertEquals(0.05f, BarShares.usual(DATE, false), EPS);
        assertEquals(0.12f, BarShares.usual(WEATHER, false), EPS);
        assertEquals(0.08f, BarShares.usual(DRAWER, true), EPS);
        assertEquals(0.438f, BarShares.usual(APPS, true), EPS);
        assertEquals(0.29f, BarShares.usual(MUSIC, true), EPS);
        assertEquals(0.062f, BarShares.usual(DATE, true), EPS);
        assertEquals(0.13f, BarShares.usual(WEATHER, true), EPS);
        for (boolean portrait : new boolean[] {false, true}) {
            BarShares.Result r = BarShares.of(usualWidths(portrait), hidden());
            assertEquals(1f, r.total(), 0.0001f, "portrait " + portrait);
        }
    }

    @Test
    void anElementHasTheWidthItWasGiven() {
        float[] widths = {0.1f, 0.3f, 0.3f, 0.1f, 0.2f};
        BarShares.Result r = BarShares.of(widths, hidden());
        assertEquals(0.1f, r.share(DRAWER), EPS);
        assertEquals(0.3f, r.share(APPS), EPS);
        assertEquals(0.3f, r.share(MUSIC), EPS);
        assertEquals(0.1f, r.share(DATE), EPS);
        assertEquals(0.2f, r.share(WEATHER), EPS);
        assertEquals(5, r.shownCount());
    }

    @Test
    void aHiddenElementHasNoWidthAndItsRoomIsNotGivenAway() {
        BarShares.Result r = BarShares.of(usualWidths(false), hidden(DATE, WEATHER));
        assertEquals(0f, r.share(DATE), EPS);
        assertEquals(0f, r.share(WEATHER), EPS);
        assertFalse(r.shown(DATE));
        assertFalse(r.shown(WEATHER));
        assertEquals(BarShares.usual(MUSIC, false), r.share(MUSIC), EPS);
        assertEquals(1f - 0.05f - 0.12f, r.total(), 0.0001f);
    }

    @Test
    void aNegativeWidthCountsAsNone() {
        float[] widths = {0.1f, -0.3f, 0.3f, 0.1f, 0.2f};
        assertEquals(0f, BarShares.of(widths, hidden()).share(APPS), EPS);
    }

    @Test
    void everythingHiddenLeavesNothing() {
        BarShares.Result r = BarShares.of(usualWidths(false), hidden(DRAWER, APPS, MUSIC, DATE, WEATHER));
        assertTrue(r.empty());
        assertEquals(0f, r.total(), EPS);
    }

    @Test
    void theBarIsEmptyOnlyWithEveryElementHidden() {
        assertTrue(BarShares.empty(true, true, true, true, true));
        assertFalse(BarShares.empty(false, true, true, true, true));
        assertFalse(BarShares.empty(true, true, true, true, false));
    }

    @Test
    void everyElementHasItsOwnWidthKeyPerOrientation() {
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (BarOrder.Element e : BarOrder.Element.values()) {
            keys.add(BarShares.widthKey(e, false));
            keys.add(BarShares.widthKey(e, true));
        }
        assertEquals(10, keys.size());
        assertEquals("date_port_width", BarShares.widthKey(DATE, true));
        assertEquals("music_land_width", BarShares.widthKey(MUSIC, false));
    }
}

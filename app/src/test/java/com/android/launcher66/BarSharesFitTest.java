package com.android.launcher66;

import static com.android.launcher66.BarOrder.Element.APPS;
import static com.android.launcher66.BarOrder.Element.DATE;
import static com.android.launcher66.BarOrder.Element.DRAWER;
import static com.android.launcher66.BarOrder.Element.MUSIC;
import static com.android.launcher66.BarOrder.Element.WEATHER;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

/**
 * The widths fit the bar (BarShares.fit) and an element turned off gives its width to its neighbours
 * (BarShares.withoutElement), round 32: the elements shown are never wider than the bar together, the last ones of the
 * order narrowed first, none below its minimum; what fits is left as it is.
 */
class BarSharesFitTest {

    private static final float EPS = 0.00011f;

    private static float[] widths(float drawer, float apps, float music, float date, float weather) {
        return new float[] {drawer, apps, music, date, weather};
    }

    private static boolean[] hidden(BarOrder.Element... elements) {
        boolean[] hidden = new boolean[BarOrder.Element.values().length];
        for (BarOrder.Element e : elements) {
            hidden[e.ordinal()] = true;
        }
        return hidden;
    }

    private static float total(float[] widths, boolean[] hidden) {
        float sum = 0f;
        for (BarOrder.Element e : BarOrder.Element.values()) {
            sum += hidden[e.ordinal()] ? 0f : widths[e.ordinal()];
        }
        return sum;
    }

    @Test
    void widthsThatFitAreLeftAsTheyAre() {
        float[] usual = widths(0.09f, 0.4395f, 0.3005f, 0.05f, 0.12f);
        assertArrayEquals(usual, BarShares.fit(BarOrder.DEFAULT, usual, hidden(), false), 0f);
        float[] narrower = widths(0.09f, 0.3f, 0.3f, 0.05f, 0.12f);
        assertArrayEquals(narrower, BarShares.fit(BarOrder.DEFAULT, narrower, hidden(), false), 0f);
    }

    @Test
    void tooWideNarrowsTheLastElementsFirstDownToTheirMinimum() {
        // 0.1 too much: the weather (the last) gives what it has above 85% of 0.12, the date the rest
        float[] wide = widths(0.09f, 0.4395f, 0.3005f, 0.1f, 0.17f);
        float[] fitted = BarShares.fit(BarOrder.DEFAULT, wide, hidden(), false);
        assertEquals(1f, total(fitted, hidden()), EPS);
        assertEquals(0.12f * 0.85f, fitted[WEATHER.ordinal()], EPS);
        assertEquals(0.068f, fitted[DATE.ordinal()], EPS);
        assertEquals(0.3005f, fitted[MUSIC.ordinal()], 0f);
        assertEquals(0.4395f, fitted[APPS.ordinal()], 0f);
    }

    @Test
    void theUserOrderSaysWhichElementIsLast() {
        List<BarOrder.Element> order = Arrays.asList(WEATHER, DATE, MUSIC, APPS, DRAWER);
        float[] wide = widths(0.12f, 0.4395f, 0.3005f, 0.05f, 0.12f);   // the drawer button 0.03 too wide
        float[] fitted = BarShares.fit(order, wide, hidden(), false);
        assertEquals(1f, total(fitted, hidden()), EPS);
        assertEquals(0.09f, fitted[DRAWER.ordinal()], EPS);
        assertEquals(0.12f, fitted[WEATHER.ordinal()], 0f);
    }

    @Test
    void aHiddenElementNeitherCountsNorIsNarrowed() {
        float[] wide = widths(0.09f, 0.5f, 0.4f, 0.05f, 0.2f);
        boolean[] hidden = hidden(WEATHER);
        float[] fitted = BarShares.fit(BarOrder.DEFAULT, wide, hidden, false);
        assertEquals(0.2f, fitted[WEATHER.ordinal()], 0f);
        assertEquals(1f, total(fitted, hidden), EPS);
    }

    @Test
    void anElementAtItsMinimumGivesNoMoreAndTheOnesBeforeItAreNarrowedInstead() {
        float[] huge = widths(0.9f, 0.9f, 0.9f, 0.9f, 0.9f);
        float[] fitted = BarShares.fit(BarOrder.DEFAULT, huge, hidden(), true);
        float minimums = 0f;
        for (BarOrder.Element e : new BarOrder.Element[] {APPS, MUSIC, DATE, WEATHER}) {
            assertEquals(BarShares.minimum(e, true), fitted[e.ordinal()], EPS, e.name());
            minimums += fitted[e.ordinal()];
        }
        // The first element is narrowed only as far as the bar needs
        assertEquals(1f - minimums, fitted[DRAWER.ordinal()], EPS);
        assertEquals(1f, total(fitted, hidden()), EPS);
    }

    @Test
    void theMinimumsAreTheSlidersOnes() {
        assertEquals(0.85f, BarShares.minOfUsual(DRAWER), 0f);
        assertEquals(0.85f, BarShares.minOfUsual(DATE), 0f);
        assertEquals(0.85f, BarShares.minOfUsual(WEATHER), 0f);
        assertEquals(0.7f, BarShares.minOfUsual(APPS), 0f);
        assertEquals(0.7f, BarShares.minOfUsual(MUSIC), 0f);
        assertEquals(0.4395f * 0.7f, BarShares.minimum(APPS, false), EPS);
    }

    @Test
    void anElementTurnedOffGivesHalfItsWidthToEachNeighbour() {
        float[] usual = widths(0.09f, 0.4395f, 0.3005f, 0.05f, 0.12f);
        float[] after = BarShares.withoutElement(BarOrder.DEFAULT, DATE, usual);
        assertEquals(0.3255f, after[MUSIC.ordinal()], EPS);
        assertEquals(0.145f, after[WEATHER.ordinal()], EPS);
        assertEquals(0.05f, after[DATE.ordinal()], 0f);   // kept for the time it is turned on again
        assertEquals(1f, total(after, hidden(DATE)), EPS);
    }

    @Test
    void anElementAtAnEndGivesAllOfItsWidthToItsOnlyNeighbour() {
        float[] usual = widths(0.09f, 0.4395f, 0.3005f, 0.05f, 0.12f);
        float[] after = BarShares.withoutElement(BarOrder.DEFAULT, WEATHER, usual);
        assertEquals(0.17f, after[DATE.ordinal()], EPS);
        after = BarShares.withoutElement(BarOrder.DEFAULT, DRAWER, usual);
        assertEquals(0.5295f, after[APPS.ordinal()], EPS);
    }

    @Test
    void anElementNotShownChangesNothing() {
        float[] usual = widths(0.08f, 0.438f, 0.29f, 0.062f, 0.13f);
        List<BarOrder.Element> shown = Arrays.asList(DRAWER, APPS, MUSIC, WEATHER);
        assertArrayEquals(usual, BarShares.withoutElement(shown, DATE, usual), 0f);
    }

    @Test
    void ofFitsTheWidthsToTheBar() {
        float[] wide = widths(0.09f, 0.4395f, 0.3005f, 0.1f, 0.17f);
        BarShares.Result r = BarShares.of(wide, hidden(), BarOrder.DEFAULT, false);
        assertEquals(1f, r.total(), EPS);
    }
}

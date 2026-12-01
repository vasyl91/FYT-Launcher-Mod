package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.android.launcher66.BarOrder.Element;

import org.junit.Test;

/** The date is off by default in portrait; its neighbours then have its width. */
public class BarSharesInitialTest {

    @Test
    public void onlyTheDateInPortraitIsOffByDefault() {
        assertTrue(BarShares.hiddenByDefault(Element.DATE, true));
        assertFalse(BarShares.hiddenByDefault(Element.DATE, false));
        for (Element e : Element.values()) {
            if (e != Element.DATE) {
                assertFalse(e.toString(), BarShares.hiddenByDefault(e, true));
                assertFalse(e.toString(), BarShares.hiddenByDefault(e, false));
            }
        }
    }

    @Test
    public void portraitWithoutTheDateAddsUpToOne() {
        float sum = 0f;
        for (Element e : Element.values()) {
            if (e != Element.DATE) {
                sum += BarShares.initial(e, true, true);
            }
        }
        assertEquals(1f, sum, 0.0001f);
    }

    @Test
    public void theDatesNeighboursInTheDefaultOrderTakeItsWidthHalfEach() {
        float half = BarShares.usual(Element.DATE, true) / 2f;
        assertEquals(BarShares.usual(Element.MUSIC, true) + half, BarShares.initial(Element.MUSIC, true, true), 0.0001f);
        assertEquals(BarShares.usual(Element.WEATHER, true) + half, BarShares.initial(Element.WEATHER, true, true), 0.0001f);
        assertEquals(BarShares.usual(Element.DRAWER, true), BarShares.initial(Element.DRAWER, true, true), 0f);
        assertEquals(BarShares.usual(Element.APPS, true), BarShares.initial(Element.APPS, true, true), 0f);
    }

    @Test
    public void theUsualWidthsStayWhereTheDateIsOnOrTheScreenIsLandscape() {
        for (Element e : Element.values()) {
            assertEquals(BarShares.usual(e, true), BarShares.initial(e, true, false), 0f);
            assertEquals(BarShares.usual(e, false), BarShares.initial(e, false, true), 0f);
            assertEquals(BarShares.usual(e, false), BarShares.initial(e, false, false), 0f);
        }
        // the date keeps its own width for the time it is turned on
        assertEquals(BarShares.usual(Element.DATE, true), BarShares.initial(Element.DATE, true, true), 0f);
    }
}

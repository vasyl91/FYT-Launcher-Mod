package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WidgetBarPlanTest {

    @Test
    void theLargeWeatherSharesDependOnlyOnTheSharesOfTheLayoutFile() {
        float[] once = WidgetBarPlan.largeWeatherShares(0.2f, 0.4f);
        // The rows grow by 15%, the icon gives way twice that growth
        assertEquals(0.23f, once[0], 0.0001f);
        assertEquals(0.34f, once[1], 0.0001f);
        // Ten calls with the same input give the same answer: nothing grows at a refresh
        float[] again = once;
        for (int i = 0; i < 10; i++) {
            again = WidgetBarPlan.largeWeatherShares(0.2f, 0.4f);
        }
        assertEquals(once[0], again[0], 0f);
        assertEquals(once[1], again[1], 0f);
    }

    @Test
    void theIconKeepsMostOfItsHeight() {
        float[] shares = WidgetBarPlan.largeWeatherShares(0.5f, 0.3f);
        assertEquals(0.3f * WidgetBarPlan.WEATHER_ICON_MIN_SHARE, shares[1], 0.0001f);
    }

    @Test
    void theBlockOfButtonsBesideTheTextTakesItsShareOfTheRoom() {
        assertEquals(0.35f, WidgetBarPlan.besideButtonsShare(false, false), 0f);
        assertEquals(0.35f, WidgetBarPlan.besideButtonsShare(true, false), 0f);
        assertEquals(0.40f, WidgetBarPlan.besideButtonsShare(false, true), 0f);
        assertEquals(0.50f, WidgetBarPlan.besideButtonsShare(true, true), 0f);
    }

    @Test
    void aFittedListIsAsWideAsItsIconsOfTheWidthTheUserGaveIt() {
        // 2 of 8 icons: the list keeps a quarter of the width it was given
        assertEquals(0.4395f / 4f, WidgetBarPlan.appsShare(0.4395f, false, true, 2, 8), 0.0001f);
        assertEquals(0.30f / 2f, WidgetBarPlan.appsShare(0.30f, false, true, 4, 8), 0.0001f);
    }

    @Test
    void theListKeepsItsWidthWhenItShowsAllItHasRoomForOrIsNotFitted() {
        assertEquals(0.4395f, WidgetBarPlan.appsShare(0.4395f, false, true, 8, 8), 0.0001f);
        assertEquals(0.4395f, WidgetBarPlan.appsShare(0.4395f, false, false, 2, 8), 0.0001f, "the switch off");
        assertEquals(0.438f, WidgetBarPlan.appsShare(0.438f, false, true, 0, 4), 0.0001f, "nothing counted yet");
    }

    @Test
    void aHiddenListHasNoWidthWhetherOrNotItIsFitted() {
        assertEquals(0f, WidgetBarPlan.appsShare(0.4395f, true, true, 3, 8), 0.0001f, "hidden wins over fitted");
        assertEquals(0f, WidgetBarPlan.appsShare(0.4395f, true, false, 3, 8), 0.0001f);
    }

    @Test
    void anElementWhoseHeightComesFromItsWidthKeepsItsHeight() {
        float ratio = WidgetBarPlan.keptRatio(0.295f, 0.438f, 0.438f / 2f);
        assertEquals(0.295f * 2f, ratio, 0.0001f);
        // height = width x ratio, the same as at the usual width
        assertEquals(1080 * 0.438f * 0.295f, 1080 * (0.438f / 2f) * ratio, 0.01f);
        assertEquals(0.95f, WidgetBarPlan.keptRatio(0.95f, 0.13f, 0f), 0.0001f, "no width: the ratio as it is");
    }

    @Test
    void theListIsHiddenOnlyInTheUserLayout() {
        assertTrue(WidgetBarPlan.appsHidden(true, true));
        assertFalse(WidgetBarPlan.appsHidden(false, true), "the stock layout: the list is always shown");
        assertFalse(WidgetBarPlan.appsHidden(true, false));
    }
}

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
    void aFittedTileIsTheTightestPitchOfTwoIcons() {
        // 140 px icons: 175 px tiles, the icon a quarter apart, and the icon keeps its size in it (80 % of the tile)
        assertEquals(175, WidgetBarPlan.fittedTilePx(140, 879, 2));
        assertEquals(140, (int) (175 * BarCapacity.ICON_FILL));
        // Rounded up: 94 px icons in 118 px tiles, not 117, where the icon would lose a pixel
        assertEquals(118, WidgetBarPlan.fittedTilePx(94, 473, 4));
        assertTrue((int) (118 * BarCapacity.ICON_FILL) >= 94);
        // Never wider than the list the user gave it over its icons (the fewest a bar shows exceed its width)
        assertEquals(100, WidgetBarPlan.fittedTilePx(140, 500, 5));
        assertEquals(175, WidgetBarPlan.fittedTilePx(140, 0, 3), "the list's width not known");
        assertEquals(0, WidgetBarPlan.fittedTilePx(0, 879, 3), "nothing to count from");
        assertEquals(0, WidgetBarPlan.fittedTilePx(140, 879, 0));
    }

    @Test
    void aFittedListIsAsWideAsItsTilesNeverWiderThanTheUserGaveIt() {
        // 2 tiles of 175 px and a pixel, of a 2000 px screen
        assertEquals(351f / 2000f, WidgetBarPlan.fittedAppsShare(0.4395f, 2, 175, 2000), 0.00001f);
        // All the icons it has room for: still as wide as they are, which can be less than the width given
        assertEquals(876f / 2000f, WidgetBarPlan.fittedAppsShare(0.4395f, 5, 175, 2000), 0.00001f);
        assertEquals(0.30f, WidgetBarPlan.fittedAppsShare(0.30f, 5, 175, 2000), 0.00001f, "never wider");
        assertEquals(0.4395f, WidgetBarPlan.fittedAppsShare(0.4395f, 2, 175, 0), 0f, "the screen not known yet");
        assertEquals(0.4395f, WidgetBarPlan.fittedAppsShare(0.4395f, 0, 175, 2000), 0f, "nothing counted yet");
    }

    private static float[] widths(float drawer, float apps, float music, float date, float weather) {
        return new float[] {drawer, apps, music, date, weather};
    }

    @Test
    void allCombinationsOfVisibleElementsKeepTheirProportionsAndTotalWidth() {
        int apps = BarOrder.Element.APPS.ordinal();
        float[] original = widths(0.09f, 0.4395f, 0.3005f, 0.05f, 0.12f);
        for (int mask = 0; mask < (1 << original.length); mask++) {
            boolean[] hidden = new boolean[original.length];
            float other = 0;
            for (int i = 0; i < original.length; i++) {
                hidden[i] = (mask & (1 << i)) != 0;
                if (i != apps && !hidden[i]) other += original[i];
            }
            assertEquals(other > 0, WidgetBarPlan.fitHasTaker(hidden));
            float[] result = original.clone();
            WidgetBarPlan.giveUpAppsRoom(result, hidden, 0.2f);
            boolean fits = !hidden[apps] && other > 0f;
            float total = 0f;
            for (int i = 0; i < result.length; i++) {
                if (!fits || hidden[i]) assertEquals(original[i], result[i], 0f);
                else if (i == apps) assertEquals(0.2f, result[i], 0f);
                else assertEquals(1f + (original[apps] - 0.2f) / other, result[i] / original[i], 0.00001f);
                if (!hidden[i]) total += result[i];
            }
            assertEquals(other + (hidden[apps] ? 0f : original[apps]), total, 0.00001f);
        }
    }

    @Test
    void sharesAreEqualWhenNoRecipientHasAWidthAndTheListNeverExpands() {
        float[] widths = widths(0f, 0.4f, 0f, 0f, 0f);
        boolean[] hidden = {false, false, false, true, true};
        WidgetBarPlan.giveUpAppsRoom(widths, hidden, 0.2f);
        WidgetBarPlan.giveUpAppsRoom(widths, hidden, 0.25f);
        assertEquals(0.1f, widths[BarOrder.Element.DRAWER.ordinal()], 0.00001f);
        assertEquals(0.1f, widths[BarOrder.Element.MUSIC.ordinal()], 0.00001f);
        assertEquals(0.2f, widths[BarOrder.Element.APPS.ordinal()], 0f);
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

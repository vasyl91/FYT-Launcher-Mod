package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The usual shares of BarShares are those the rest of the bar's code counts with. */
class BarSharesUsualTest {

    @Test
    void theAppsSharesAreTheOnesOfBarCapacity() {
        assertEquals(BarCapacity.RECYCLER_W_WIDGET_LANDSCAPE, BarShares.APPS_LAND);
        assertEquals(BarCapacity.RECYCLER_W_WIDGET_PORTRAIT, BarShares.APPS_PORT);
    }
}

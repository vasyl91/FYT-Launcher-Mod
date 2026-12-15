package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * The home screen and the screen creator count the horizontal bar on the same box: with the status bar the user
 * hides, the home screen takes no room for it off the screen (the owner, 2026-12-15: the creator's rectangles did
 * not line up above a bar at the bottom).
 */
class PageStatusBarHeightTest {

    @Test
    void aShownBarTakesItsHeightAHiddenOneNothing() {
        assertEquals(40, HorizontalBarDimensions.pageStatusBarHeight(true, 40));
        assertEquals(0, HorizontalBarDimensions.pageStatusBarHeight(false, 40));
    }

    @Test
    void withTheBarHiddenTheHomeScreensBarIsTheCreatorsOne() {
        // The 7862 in landscape: the home screen counts on the screen, the creator on the page's measured box,
        // which is the whole height while the bar is hidden.
        int home = HorizontalBarDimensions.computeBarHeight(null, false, 2000, 1200,
                HorizontalBarDimensions.pageStatusBarHeight(false, 40));
        int creator = HorizontalBarDimensions.computeBarHeight(null, false, 2000, 1200, 0);
        assertEquals(creator, home);
    }

    @Test
    void withTheBarShownTheHomeScreensBarIsTheCreatorsOneOnTheBoxBelowIt() {
        int home = HorizontalBarDimensions.computeBarHeight(null, false, 2000, 1200,
                HorizontalBarDimensions.pageStatusBarHeight(true, 40));
        int creator = HorizontalBarDimensions.computeBarHeight(null, false, 2000, 1160, 0);
        assertEquals(creator, home);
    }

    @Test
    void inPortraitTheStatusBarTakesNothingEitherWay() {
        assertEquals(HorizontalBarDimensions.computeBarHeight(null, true, 1080, 2340, 0),
                HorizontalBarDimensions.computeBarHeight(null, true, 1080, 2340,
                        HorizontalBarDimensions.pageStatusBarHeight(true, 40)));
    }
}

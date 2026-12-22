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
    void theKnownBoxFollowsTheSwitchAndIsNeverTallerThanTheScreen() {
        assertEquals(1160, HorizontalBarDimensions.heightAfterToggle(1200, 40, false, 1200));
        assertEquals(1200, HorizontalBarDimensions.heightAfterToggle(1160, 40, true, 1200));
        assertEquals(2226, HorizontalBarDimensions.heightAfterToggle(2116, 110, true, 2340), "a navigation bar below");
        assertEquals(1200, HorizontalBarDimensions.heightAfterToggle(1190, 40, true, 1200));
        assertEquals(1240, HorizontalBarDimensions.heightAfterToggle(1200, 40, true, 0), "the screen is not known");
    }

    @Test
    void inPortraitTheStatusBarTakesNothingEitherWay() {
        assertEquals(HorizontalBarDimensions.computeBarHeight(null, true, 1080, 2340, 0),
                HorizontalBarDimensions.computeBarHeight(null, true, 1080, 2340,
                        HorizontalBarDimensions.pageStatusBarHeight(true, 40)));
    }
}

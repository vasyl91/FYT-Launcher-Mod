package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Which badges the drawer's badge layer draws (DrawerBadgeRules, D-135). */
class DrawerBadgeRulesTest {

    @Test
    void anIconWithItsPictureInTheContentShowsItsBadge() {
        assertTrue(DrawerBadgeRules.shows(120f, 100f));
        assertTrue(DrawerBadgeRules.shows(100f, 100f), "at the content's top");
        assertTrue(DrawerBadgeRules.shows(99.5f, 100f), "rounding");
    }

    @Test
    void aRowScrolledUnderTheSearchBarOrTheTabsLeavesNoBadgeAboveThem() {
        assertFalse(DrawerBadgeRules.shows(98f, 100f));
        assertFalse(DrawerBadgeRules.shows(-40f, 100f));
    }

    @Test
    void onlyIconsSeenWithinTheContentsWidthAreLookedAt() {
        assertTrue(DrawerBadgeRules.inWidth(10f, 90f, 0f, 1000f));
        assertTrue(DrawerBadgeRules.inWidth(-40f, 40f, 0f, 1000f), "a page sliding out");
        assertTrue(DrawerBadgeRules.inWidth(960f, 1040f, 0f, 1000f), "a page sliding in");
        assertFalse(DrawerBadgeRules.inWidth(1000f, 1080f, 0f, 1000f), "the next page");
        assertFalse(DrawerBadgeRules.inWidth(-80f, 0f, 0f, 1000f), "the page before");
    }
}

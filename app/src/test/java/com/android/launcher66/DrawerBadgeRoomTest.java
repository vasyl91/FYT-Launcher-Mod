package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The room above the vertical list's first row for the badges (DrawerBadgeRoom, D-135). */
class DrawerBadgeRoomTest {

    @Test
    void theRoomIsTheBadgesFarthestReachAndOneDp() {
        // 100 px icon: the largest badge is 40 px high and stands a quarter of it, 10 px, above the icon; 1 dp is 2 px
        assertEquals(12, DrawerBadgeRoom.topPx(100, 0.25f, true, 2f));
        assertEquals(22, DrawerBadgeRoom.topPx(100, 0.5f, true, 2f), "the largest offset");
    }

    @Test
    void theRoomFollowsTheShareChosen() {
        assertTrue(DrawerBadgeRoom.topPx(140, 0.5f, true, 2.625f) > DrawerBadgeRoom.topPx(140, 0.05f, true, 2.625f));
    }

    @Test
    void theRoomIsTheSettingsPreviewsMargin() {
        int icon = 147;
        float density = 2.625f;
        assertEquals((int) Math.ceil(BadgeGeometry.maxOutside(icon, BadgeGeometry.MAX_OUTSIDE_SHARE) + density),
                DrawerBadgeRoom.topPx(icon, BadgeGeometry.MAX_OUTSIDE_SHARE, true, density));
    }

    @Test
    void noRoomWithoutBadgesOrWithoutAnIcon() {
        assertEquals(0, DrawerBadgeRoom.topPx(100, 0.25f, false, 2f));
        assertEquals(0, DrawerBadgeRoom.topPx(0, 0.25f, true, 2f));
    }
}

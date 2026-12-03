package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ItemMenuSizeTest {

    @Test
    void theMenuIsHalfTheWidthInPortraitAndAQuarterInLandscape() {
        assertEquals(540, ItemMenuSize.menuWidth(1080, 2340));
        assertEquals(585, ItemMenuSize.menuWidth(2340, 1080));
        assertEquals(500, ItemMenuSize.menuWidth(2000, 1200));
        assertEquals(500, ItemMenuSize.menuWidth(1000, 1000));
    }

    @Test
    void theBodyIsItsContentUpToHalfTheSafeArea() {
        assertEquals(1105, ItemMenuSize.maxBodyHeight(2210));
        assertEquals(300, ItemMenuSize.bodyHeight(300, 2210));
        assertEquals(1105, ItemMenuSize.bodyHeight(5000, 2210));
    }

    @Test
    void theTextsAreSharesOfTheLabelTimesTheFontScale() {
        assertEquals(39f, ItemMenuSize.textPx(30f, ItemMenuSize.ACTION_TEXT, 1f), 0.001f);
        assertEquals(34.5f, ItemMenuSize.textPx(30f, ItemMenuSize.NOTIFICATION_TEXT, 1f), 0.001f);
        assertEquals(44.85f, ItemMenuSize.textPx(30f, ItemMenuSize.NOTIFICATION_TEXT, 1.3f), 0.001f);
        assertEquals(39f, ItemMenuSize.textPx(30f, ItemMenuSize.ACTION_TEXT, 0f), 0.001f);
    }

    @Test
    void theDialogIsNinetyPercentWideUnderTheStatusBar() {
        // The A55 in portrait: status bar 80, navigation bar 50
        ItemMenuSize.Dialog d = ItemMenuSize.dialog(1080, 2340, 0, 80, 1080, 2290);
        assertEquals(54, d.x);
        assertEquals(972, d.width);
        assertEquals(80 + 54, d.y);
        assertEquals(1105, d.minHeight);
        assertEquals(1547, d.maxHeight);
        assertEquals(1105, d.height(100));
        assertEquals(1300, d.height(1300));
        assertEquals(1547, d.height(3000));
        assertTrue(d.y + d.maxHeight <= 2290);
    }

    @Test
    void theDialogKeepsToTheSafeAreaInLandscape() {
        // The 7862: 2000 x 1200, status bar 40
        ItemMenuSize.Dialog d = ItemMenuSize.dialog(2000, 1200, 0, 40, 2000, 1200);
        assertEquals(100, d.x);
        assertEquals(1800, d.width);
        assertEquals(100, d.y);
        assertEquals(580, d.minHeight);
        assertEquals(812, d.maxHeight);
        // A cut-out wider than the margin on the left and a navigation bar on the right
        ItemMenuSize.Dialog cut = ItemMenuSize.dialog(2340, 1080, 150, 0, 2210, 1080);
        assertEquals(150, cut.x);
        assertEquals(2210 - 150, cut.width);
        // A safe area too short for 70 % under the gap: never past its bottom
        ItemMenuSize.Dialog low = ItemMenuSize.dialog(1000, 100, 0, 0, 1000, 100);
        assertTrue(low.y + low.maxHeight <= 100);
        assertTrue(low.minHeight <= low.maxHeight);
    }
}

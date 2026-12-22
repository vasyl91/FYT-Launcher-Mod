package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ItemMenuSizeTest {

    @Test
    void theMenuIsHalfTheWidthInPortraitAndAQuarterInLandscape() {
        assertEquals(540, ItemMenuSize.menuWidth(1080, 2340, 1f));
        assertEquals(585, ItemMenuSize.menuWidth(2340, 1080, 1f));
        assertEquals(500, ItemMenuSize.menuWidth(2000, 1200, 1f));
        assertEquals(500, ItemMenuSize.menuWidth(1000, 1000, 1f));
        assertEquals(378, ItemMenuSize.menuWidth(1080, 2340, 0.7f));
        assertEquals(878, ItemMenuSize.menuWidth(2340, 1080, 1.5f));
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
    void onAFytUnitTheLabelIsTheGridsOwnAtItsDensity() {
        // The 7862 (240 dpi) keeps its own density: the label of 28 px as the grid draws it, at least 12 dp (18 px)
        assertEquals(28f, ItemMenuSize.labelPx(28f, 1f, 1.5f), 0.001f);
        assertEquals(18f, ItemMenuSize.labelPx(10f, 1f, 1.5f), 0.001f);
    }

    @Test
    void onAFytUnitTheActionsAreNoLargerThanASettingsTitle() {
        // The 7862 (1.5 px per dp): a settings title is 24 px, the label 28 px would give actions of 36.4 px
        float cap = ItemMenuSize.fytLabelCap(1.5f);
        assertEquals(24f, ItemMenuSize.textPx(Math.min(28f, cap), ItemMenuSize.ACTION_TEXT, 1f), 0.001f);
        // The notifications stay a little smaller, about a summary's 14 sp
        assertEquals(21.23f, ItemMenuSize.textPx(Math.min(28f, cap), ItemMenuSize.NOTIFICATION_TEXT, 1f), 0.01f);
        // A smaller label stays as it is
        assertEquals(15.6f * 1.5f, ItemMenuSize.textPx(Math.min(18f, cap), ItemMenuSize.ACTION_TEXT, 1f), 0.001f);
    }

    @Test
    void onA2000By1200ScreenTheTextsAreAThirdLarger() {
        assertEquals(1.3f, ItemMenuSize.screenTextScale(2000, 1200), 0.0001f);
        assertEquals(1.3f, ItemMenuSize.screenTextScale(1200, 2000), 0.0001f);
        assertEquals(1f, ItemMenuSize.screenTextScale(1920, 1200), 0.0001f);
        assertEquals(1f, ItemMenuSize.screenTextScale(2000, 1080), 0.0001f);
        assertEquals(1f, ItemMenuSize.screenTextScale(2340, 1080), 0.0001f);
        // The 7862 (1.5 px per dp): the actions held to a settings title's 24 px become 31.2 px
        float label = ItemMenuSize.screenTextScale(2000, 1200) * Math.min(28f, ItemMenuSize.fytLabelCap(1.5f));
        assertEquals(31.2f, ItemMenuSize.textPx(label, ItemMenuSize.ACTION_TEXT, 1f), 0.001f);
    }

    @Test
    void elsewhereTheLabelIsTheSameShareOfTheShorterSideAsOnTheReferencePhone() {
        // The reference phone (1080 px, 450 dpi): the setting as it is, at least 12 of its dp
        assertEquals(40f, ItemMenuSize.labelPx(40f, 1f, 2.8125f), 0.001f);
        assertEquals(33.75f, ItemMenuSize.labelPx(20f, 1f, 2.8125f), 0.001f);
        // A 1440 px phone: a third larger, the floor too
        assertEquals(53.333f, ItemMenuSize.labelPx(40f, 1440f / 1080f, 2.8125f * 1440f / 1080f), 0.001f);
        assertEquals(45f, ItemMenuSize.labelPx(20f, 1440f / 1080f, 2.8125f * 1440f / 1080f), 0.001f);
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

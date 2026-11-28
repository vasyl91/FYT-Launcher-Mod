package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ShortcutRowsTest {

    @Test
    void threeInARowInPortraitSixInLandscape() {
        assertEquals(3, ShortcutRows.perRow(false));
        assertEquals(6, ShortcutRows.perRow(true));
    }

    @Test
    void eachTakesTheRowsShare() {
        assertEquals(300, ShortcutRows.cellWidth(900, false));
        assertEquals(300, ShortcutRows.cellWidth(1800, true));
        assertEquals(1, ShortcutRows.cellWidth(0, false), "never an empty place");
    }

    @Test
    void theIconIsAShareOfItsPlaceAndNoLargerThanAnAppIcon() {
        assertEquals(60, ShortcutRows.iconSize(100, 0));
        assertEquals(60, ShortcutRows.iconSize(100, 150));
        assertEquals(144, ShortcutRows.iconSize(300, 144), "an app icon at most");
    }

    @Test
    void thePreviewIsDrawnAtLeastAsLargeAsAnAppIconSoTheIconIsNotCutOff() {
        assertEquals(144, ShortcutRows.previewBox(60, 144));
        assertEquals(200, ShortcutRows.previewBox(200, 144));
        assertEquals(60, ShortcutRows.previewBox(60, 0));
    }
}

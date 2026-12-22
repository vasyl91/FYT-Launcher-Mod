package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PopupMenuSizeTest {

    @Test
    void theSizeIsHeldToTheRangeOnAStepOfFive() {
        assertEquals(100, PopupMenuSize.percent(PopupMenuSize.DEFAULT));
        assertEquals(70, PopupMenuSize.percent(0));
        assertEquals(150, PopupMenuSize.percent(1000));
        assertEquals(105, PopupMenuSize.percent(104));
        assertEquals(1f, PopupMenuSize.factor(100), 0f);
        assertEquals(1.5f, PopupMenuSize.factor(150), 0f);
        assertEquals(16, PopupMenuSize.maxProgress());
        for (int i = 0; i <= PopupMenuSize.maxProgress(); i++) {
            assertEquals(70 + 5 * i, PopupMenuSize.fromProgress(i));
            assertEquals(i, PopupMenuSize.progress(70 + 5 * i));
        }
    }

    @Test
    void thePreviewKeepsItsScaleAndItsHeightAtEverySize() {
        // Three rows of 400 px at 100 % and a scene of 0.75: the preview has room for 150 %
        for (int percent = 70; percent <= 150; percent += 5) {
            int rows = 4 * percent;
            assertEquals(450, PopupMenuSize.previewHeight(0.75f, rows, percent));
            assertEquals(0.75f, PopupMenuSize.previewScale(0.75f, rows, percent, 450), 0.0001f);
            // A low screen: held to what the standard size fits in, so a larger menu still looks larger
            assertEquals(0.5f, PopupMenuSize.previewScale(0.75f, rows, percent, 200), 0.0001f);
        }
        assertTrue(PopupMenuSize.previewScale(0.75f, 0, 100, 0) > 0f);
    }
}

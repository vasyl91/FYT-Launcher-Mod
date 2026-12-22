package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class IconTextSizeTest {

    @Test
    void theStandardIsWhatTheLauncherWorksOutAtItsStart() {
        // Launcher.calculateAdaptiveTextSize(longSide, 28) and (longSide, 18)
        assertEquals(28, IconTextSize.standardPx(false, 2000));
        assertEquals(18, IconTextSize.standardPx(true, 2000));
        assertEquals((int) (28 * Math.sqrt(1024 / 2000.0)), IconTextSize.standardPx(false, 1024));
        assertEquals((int) (18 * Math.sqrt(2340 / 2000.0)), IconTextSize.standardPx(true, 2340));
        assertEquals(28, IconTextSize.standardPx(false, 0), "a screen not measured yet");
    }

    @Test
    void aHundredPerCentIsTheStandardOfEachPlace() {
        assertEquals(28, IconTextSize.px(28, 100));
        assertEquals(18, IconTextSize.px(18, 100));
        assertEquals(20, IconTextSize.px(28, 70));
        assertEquals(27, IconTextSize.px(18, 150));
        assertEquals(27, IconTextSize.px(18, 400), "outside the range is its nearest end");
    }

    @Test
    void everyStepComesBackFromWhatIsStored() {
        for (int standard : new int[]{9, 12, 18, 19, 20, 28, 30}) {
            int before = 0;
            for (int progress = 0; progress <= PopupMenuSize.maxProgress(); progress++) {
                int percent = PopupMenuSize.fromProgress(progress);
                int px = IconTextSize.px(standard, percent);
                assertEquals(percent, IconTextSize.percent(px, standard, percent));
                assertTrue(px >= before);
                before = px;
            }
        }
    }

    @Test
    void aSizeTypedInEarlierPutsTheSliderAtTheNearestStep() {
        assertEquals(100, IconTextSize.percent(0, 28, 0), "nothing stored");
        assertEquals(125, IconTextSize.percent(35, 28, 0));
        assertEquals(150, IconTextSize.percent(50, 28, 0));
        assertEquals(70, IconTextSize.percent(5, 28, 0));
        assertEquals(125, IconTextSize.percent(35, 28, 80), "the stored percentage did not give this size");
    }
}

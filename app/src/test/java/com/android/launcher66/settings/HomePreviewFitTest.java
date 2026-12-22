package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HomePreviewFitTest {

    private static final int GAP = 16;
    private static final int PAD = 12;

    @Test
    void thePreferredSizeStaysWhereItFits() {
        // On its side: three quarters of the height, or half the width of a tall widget
        assertEquals(675, HomePreviewFit.width(1000, 600, 1.5f, false, GAP, PAD));
        assertEquals(200, HomePreviewFit.width(400, 900, .5f, false, GAP, PAD));
        // Upright: between equal gaps, or three quarters of the width of a tall widget
        assertEquals(480 - 4 * GAP, HomePreviewFit.width(480, 840, 2.5f, true, GAP, PAD));
        assertEquals(360, HomePreviewFit.width(480, 840, .5f, true, GAP, PAD));
    }

    @Test
    void aWideWidgetOnItsSideEndsAtTheGapsInsteadOfPastTheScreen() {
        assertEquals(1024 - 4 * GAP, HomePreviewFit.width(1024, 600, 4f, false, GAP, PAD));
    }

    @Test
    void theWidgetIsWholeAtAnyShapeAndSize() {
        for (boolean portrait : new boolean[]{true, false}) {
            for (int[] size : new int[][]{{1024, 520}, {1920, 960}, {2000, 1000}, {480, 700}, {720, 1500}, {600, 300}}) {
                for (float ratio : new float[]{.2f, .5f, 1f, 1.5f, 3f, 6f, 12f}) {
                    int w = HomePreviewFit.width(size[0], size[1], ratio, portrait, GAP, PAD);
                    int h = HomePreviewFit.height(w, ratio);
                    String at = size[0] + "x" + size[1] + " ratio " + ratio;
                    assertTrue(w <= size[0] - 4 * GAP, at + " width " + w);
                    assertTrue(h <= size[1] - 2 * (GAP + PAD) + 1, at + " height " + h);
                    assertEquals(ratio, w / (float) h, ratio * .05f, at);
                }
            }
        }
    }

    @Test
    void aViewportWithoutRoomStillHasAPreview() {
        assertEquals(1, HomePreviewFit.width(40, 40, 2f, false, GAP, PAD));
        assertEquals(1, HomePreviewFit.height(1, 5f));
    }
}

package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** One picture of the dragged item at a time (round 32: a widget dragged fast showed two). */
class DragImagesTest {

    @Test
    void withThePlacedOverlayTheInLayerViewDrawsNothing() {
        assertFalse(DragImages.inLayerDrawn(true, true));
    }

    @Test
    void withoutTheOverlayOrBeforeItIsPlacedTheInLayerViewDraws() {
        assertTrue(DragImages.inLayerDrawn(false, true));
    }

    @Test
    void theDropsAnimationIsTheInLayerViews() {
        assertTrue(DragImages.inLayerDrawn(true, false));
        assertTrue(DragImages.inLayerDrawn(false, false));
    }
}

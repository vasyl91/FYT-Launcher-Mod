package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** The surface under a shown status bar lies over the parts of the PiP panes that are in it (the A55, 2026-12-15). */
class SurfaceStripsTest {

    @Test
    void aPaneAcrossTheSurfaceIsCoveredDownToItsBottom() {
        List<int[]> strips = SurfaceStrips.over(List.of(new int[] {100, 40, 900, 600}), 240);
        assertEquals(1, strips.size());
        assertArrayEquals(new int[] {100, 40, 900, 240}, strips.get(0));
    }

    @Test
    void aPaneWithinTheSurfaceIsCoveredWhole() {
        List<int[]> strips = SurfaceStrips.over(List.of(new int[] {0, 10, 300, 200}), 240);
        assertArrayEquals(new int[] {0, 10, 300, 200}, strips.get(0));
    }

    @Test
    void aPaneBelowTheSurfaceOrWithoutAreaHasNoWindow() {
        assertTrue(SurfaceStrips.over(List.of(new int[] {0, 240, 300, 600}), 240).isEmpty());
        assertTrue(SurfaceStrips.over(List.of(new int[] {300, 0, 300, 200}), 240).isEmpty());
    }

    @Test
    void withoutASurfaceThereAreNone() {
        assertTrue(SurfaceStrips.over(List.of(new int[] {0, 0, 300, 600}), 0).isEmpty());
    }

    @Test
    void eachPaneHasItsOwnInTheirOrder() {
        List<int[]> strips = SurfaceStrips.over(List.of(new int[] {0, 0, 500, 600}, new int[] {500, 100, 1000, 600}),
                240);
        assertEquals(2, strips.size());
        assertArrayEquals(new int[] {0, 0, 500, 240}, strips.get(0));
        assertArrayEquals(new int[] {500, 100, 1000, 240}, strips.get(1));
    }
}

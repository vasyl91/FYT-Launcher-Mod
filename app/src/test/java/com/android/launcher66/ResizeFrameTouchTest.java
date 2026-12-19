package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A finger down inside a resize frame keeps it; outside every frame it puts them away (ResizeFrameTouch). */
class ResizeFrameTouchTest {

    private static final int[][] FRAME = {{100, 200, 400, 500}};

    @Test
    void insideTheAreaIsOnTheFrame() {
        assertTrue(ResizeFrameTouch.onAnyFrame(FRAME, 100f, 200f));
        assertTrue(ResizeFrameTouch.onAnyFrame(FRAME, 250f, 350f));
        assertTrue(ResizeFrameTouch.onAnyFrame(FRAME, 399.5f, 499.5f));
    }

    @Test
    void outsideTheAreaIsNot() {
        assertFalse(ResizeFrameTouch.onAnyFrame(FRAME, 99.9f, 300f));
        assertFalse(ResizeFrameTouch.onAnyFrame(FRAME, 400f, 300f));
        assertFalse(ResizeFrameTouch.onAnyFrame(FRAME, 250f, 500f));
        assertFalse(ResizeFrameTouch.onAnyFrame(FRAME, 250f, 199f));
    }

    @Test
    void anyOfSeveralFramesCounts() {
        int[][] two = {{0, 0, 10, 10}, {50, 50, 60, 60}};
        assertTrue(ResizeFrameTouch.onAnyFrame(two, 55f, 55f));
        assertFalse(ResizeFrameTouch.onAnyFrame(two, 30f, 30f));
    }

    @Test
    void noFramesNoArea() {
        assertFalse(ResizeFrameTouch.onAnyFrame(null, 0f, 0f));
        assertFalse(ResizeFrameTouch.onAnyFrame(new int[0][], 0f, 0f));
        assertFalse(ResizeFrameTouch.onAnyFrame(new int[][] {null, {1, 2}}, 1f, 1f));
    }
}

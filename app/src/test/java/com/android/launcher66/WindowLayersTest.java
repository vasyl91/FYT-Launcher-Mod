package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.WindowLayers.Window;

import org.junit.jupiter.api.Test;

class WindowLayersTest {

    @Test
    void theAutoHideBarAndItsHandleAreInTheTopLayer() {
        assertEquals(WindowLayers.ABOVE_SUB_PANEL, WindowLayers.type(Window.AUTO_HIDE_BAR));
        assertEquals(WindowLayers.ABOVE_SUB_PANEL, WindowLayers.type(Window.EDGE_HANDLE));
        assertEquals(WindowLayers.ABOVE_SUB_PANEL, WindowLayers.type(Window.VERTICAL_BAR));
        assertEquals(WindowLayers.ABOVE_SUB_PANEL, WindowLayers.type(Window.BAR_ON_EVERY_PAGE));
        assertTrue(WindowLayers.type(Window.EDGE_HANDLE) > WindowLayers.type(Window.PANE), "above the PiP panes");
        assertTrue(WindowLayers.type(Window.EDGE_HANDLE) > WindowLayers.type(Window.HOME_STATS), "above the statistics");
    }

    @Test
    void theSurfaceUnderTheShownStatusBarLiesAboveThePanes() {
        assertEquals(WindowLayers.ABOVE_SUB_PANEL, WindowLayers.type(Window.STATUS_BAR_SURFACE));
        assertTrue(WindowLayers.type(Window.STATUS_BAR_SURFACE) > WindowLayers.type(Window.PANE),
                "a swipe over a PiP reaches it (the A55, 2026-12-15)");
        assertFalse(WindowLayers.handleRaisedAfter(Window.STATUS_BAR_SURFACE));
    }

    /** The drawer's picture moves above the PiP panes, the bars and the statistics (the owner, 2026-12-15, D-146). */
    @Test
    void theDrawerOverlayLiesAboveThePanes() {
        assertEquals(WindowLayers.ABOVE_SUB_PANEL, WindowLayers.type(Window.DRAWER_OVERLAY));
        assertTrue(WindowLayers.type(Window.DRAWER_OVERLAY) > WindowLayers.type(Window.PANE));
        assertTrue(WindowLayers.type(Window.DRAWER_OVERLAY) > WindowLayers.type(Window.HOME_STATS));
        assertFalse(WindowLayers.handleRaisedAfter(Window.DRAWER_OVERLAY), "the handle is not put above it");
    }

    /** The page indicator lies above everything of the home screen but the drawer and the statistics (2026-12-23). */
    @Test
    void thePageIndicatorIsInTheLayerOfTheBars() {
        assertEquals(WindowLayers.ABOVE_SUB_PANEL, WindowLayers.type(Window.PAGE_INDICATOR));
        assertTrue(WindowLayers.type(Window.PAGE_INDICATOR) > WindowLayers.type(Window.PANE));
        assertFalse(WindowLayers.handleRaisedAfter(Window.PAGE_INDICATOR), "it is not one of the bars");
    }

    @Test
    void theHandleIsAddedAgainAfterTheBarsOnEveryPage() {
        assertTrue(WindowLayers.handleRaisedAfter(Window.VERTICAL_BAR), "the revealed bar's handle over the vertical bar");
        assertTrue(WindowLayers.handleRaisedAfter(Window.BAR_ON_EVERY_PAGE));
        assertFalse(WindowLayers.handleRaisedAfter(Window.AUTO_HIDE_BAR), "the revealed bar stays above its handle");
        assertFalse(WindowLayers.handleRaisedAfter(Window.EDGE_HANDLE));
        assertFalse(WindowLayers.handleRaisedAfter(Window.PANE), "a pane is in a lower layer anyway");
        assertFalse(WindowLayers.handleRaisedAfter(Window.HOME_STATS));
    }

    @Test
    void theTypesAreTheFrameworksSubWindowTypes() {
        assertEquals(1000, WindowLayers.PANEL);   // FIRST_SUB_WINDOW
        assertEquals(WindowLayers.PANEL + 2, WindowLayers.SUB_PANEL);
        assertEquals(WindowLayers.PANEL + 5, WindowLayers.ABOVE_SUB_PANEL);
    }
}

package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.jupiter.api.Test;

/**
 * A widget's resize frame stays for a finger down inside it and goes for one outside it, and the touch goes on
 * (ResizeFrameTouch, the owner, 2026-12-19). Building the whole launcher with a widget and its frame would take a
 * device, so the places that decide are read from their sources.
 */
class ResizeFrameRulesTest {

    private static String source(String name) throws IOException {
        // Gradle runs the tests in the module's directory
        return new String(Files.readAllBytes(Paths.get("src/main/java/com/android/launcher66/" + name)));
    }

    /** The body of the first method whose declaration contains this text, braces matched. */
    private static String body(String source, String declaration) {
        int at = source.indexOf(declaration);
        assertTrue(at >= 0, "no " + declaration);
        int open = source.indexOf('{', at);
        int depth = 0;
        for (int i = open; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '{') depth++;
            if (c == '}' && --depth == 0) return source.substring(open, i + 1);
        }
        throw new AssertionError("no end of " + declaration);
    }

    @Test
    void onlyAFingerDownBesideTheFramePutsItAwayOnTheHomeScreen() throws IOException {
        String dragLayer = source("DragLayer.java");
        String down = body(dragLayer, "private boolean handleTouchDown(MotionEvent ev, boolean intercept)");
        assertTrue(down.contains("if (intercept && !onFrame)"), down);
        assertTrue(down.indexOf("onFrame = true") < down.indexOf("clearResizeFrames("), down);
        // Before, every event that was not a handle's put the frames away, even a finger on the widget inside them
        assertFalse(body(dragLayer, "public boolean onInterceptTouchEvent(MotionEvent ev)")
                .contains("ResizeFrames("));
    }

    @Test
    void theDrawerAndASwipeOfThePagesTakeTheFrameAPauseLeavesIt() throws IOException {
        // A gesture that began inside the frame: the frame would stay behind, over nothing
        String launcher = source("Launcher.java");
        for (String declaration : new String[] {
                "void showAllApps(boolean animated, AppsCustomizePagedView.ContentType contentType,",
                "boolean beginAllAppsDrag(float rawY, long time)",
                "void openAllAppsBySwipe()"}) {
            assertTrue(body(launcher, declaration).contains("clearWidgetFramesForDrawer()"), declaration);
        }
        assertFalse(body(launcher, "protected void onPause()").contains("ResizeFrames("));
        String workspace = source("Workspace.java");
        assertTrue(body(workspace, "protected void determineScrollingStart(MotionEvent ev)")
                .contains("clearResizeFrames(\"the pages move\")"));
        // A page that snaps by itself (leaving the overview brings a frame) leaves it
        assertFalse(body(workspace, "protected void onPageBeginMoving()").contains("ResizeFrames("));
    }

    @Test
    void aBarPutsTheFrameAwayOnlyBesideIt() throws IOException {
        String bar = body(source("Launcher.java"), "boolean touchDownOutsideHome(long downTime, float rawX, float rawY)");
        assertTrue(bar.contains("!dragLayer.isOnResizeFrame(rawX, rawY)"), bar);
        assertTrue(body(source("BarSwipeFrame.java"), "private boolean handle(MotionEvent ev)")
                .contains("HomeWindowHandOn.dispatch(this, ev)"));
        assertTrue(body(source("VerticalBarWindow.java"), "private boolean handle(MotionEvent event)")
                .contains("Launcher.isOnWidgetFrameNow("));
    }

    @Test
    void aPickedUpItemOrAnotherFrameTakesItAway() throws IOException {
        assertTrue(body(source("Workspace.java"), "public void onDragStart(final DragSource source")
                .contains("clearResizeFrames(\""));
        String add = body(source("DragLayer.java"), "public void addResizeFrame(");
        assertTrue(add.indexOf("clearResizeFrames(") < add.indexOf("mResizeFrames.add("), add);
    }

    @Test
    void aFrameThatIsBeingResizedStays() throws IOException {
        String clear = body(source("DragLayer.java"), "boolean clearResizeFrames(String why)");
        assertTrue(clear.contains("isWidgetBeingResized()"), clear);
        assertTrue(clear.contains("clearAllResizeFrames()"), clear);
    }

    @Test
    void aTapBesideTheMenuOrTheFrameOnlyClosesThemAndTheRestGoesOn() throws IOException {
        // The owner, 2026-12-19, evening: a single tap only closes; a swipe or a long press goes on (OutsideTap)
        String dragLayer = source("DragLayer.java");
        String down = body(dragLayer, "private boolean handleTouchDown(MotionEvent ev, boolean intercept)");
        assertTrue(down.contains("outsideTap().down(menuClosed || frameGone || folder == FolderDown.CLOSED"), down);
        // The finger down that closed the menu is no longer taken from the views, in an open folder neither: the folder
        // is the frame of the touch (the owner, 2026-12-19, night)
        assertFalse(down.contains("if (menuClosed && (drawerFolder != null"), down);
        assertTrue(down.contains("folderTouchDown(ev, x, y)"), down);
        String overlay = body(source("FolderOverlayWindow.java"), "public boolean onTouchEvent(MotionEvent event)");
        assertFalse(overlay.contains("closeItemMenuForTouch"), overlay);
        assertTrue(body(source("Folder.java"), "public boolean onLongClick(View v)").contains("touchClosedMenuOf(v)"));
        assertTrue(body(source("DrawerFolder.java"), "boolean longClick(View icon)").contains("touchClosedMenuOf(icon)"));
        assertTrue(body(dragLayer, "public boolean dispatchTouchEvent(MotionEvent ev)").contains(".endsTap("));
        for (String bar : new String[] {"BarSwipeFrame.java", "VerticalBarWindow.java", "HorizontalBarEdgeHandle.java"}) {
            assertTrue(source(bar).contains("menuTouch.endsTap("), bar);
        }
        // A long press on the item whose menu the touch closed picks it up
        assertTrue(body(source("Launcher.java"), "public boolean onLongClick(View v)")
                .contains("mDragLayer.touchClosedMenuOf(itemUnderLongClick)"));
    }
}

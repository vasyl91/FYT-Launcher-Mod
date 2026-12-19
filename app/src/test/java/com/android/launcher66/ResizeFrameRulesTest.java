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
    void theDrawerAPageMoveAndAPauseLeaveTheFrame() throws IOException {
        String launcher = source("Launcher.java");
        for (String declaration : new String[] {
                "void showAllApps(boolean animated, AppsCustomizePagedView.ContentType contentType,",
                "boolean beginAllAppsDrag(float rawY, long time)",
                "void openAllAppsBySwipe()",
                "protected void onPause()"}) {
            assertFalse(body(launcher, declaration).contains("ResizeFrames("), declaration);
        }
        assertFalse(body(source("Workspace.java"), "protected void onPageBeginMoving()").contains("ResizeFrames("));
    }

    @Test
    void aBarPutsTheFrameAwayOnlyBesideIt() throws IOException {
        String bar = body(source("Launcher.java"), "boolean touchDownOutsideHome(long downTime, float rawX, float rawY)");
        assertTrue(bar.contains("!dragLayer.isOnResizeFrame(rawX, rawY)"), bar);
        assertTrue(body(source("BarSwipeFrame.java"), "public boolean dispatchTouchEvent(MotionEvent ev)")
                .contains("HomeWindowHandOn.dispatch(this, ev)"));
        assertTrue(body(source("VerticalBarWindow.java"), "public boolean dispatchTouchEvent(MotionEvent event)")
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
        String clear = body(source("DragLayer.java"), "void clearResizeFrames(String why)");
        assertTrue(clear.contains("isWidgetBeingResized()"), clear);
        assertTrue(clear.contains("clearAllResizeFrames()"), clear);
    }
}

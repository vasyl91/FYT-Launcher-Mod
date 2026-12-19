package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.jupiter.api.Test;

/**
 * A widget's resize frame lives only until the next action outside it (Launcher.clearWidgetFrames, the owner,
 * 2026-12-19). The places that start such an action put it away; building the whole launcher for each would take a
 * device, so their sources are read.
 */
class ResizeFrameExitsTest {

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
    void theDrawerABarAPauseAndAPageMovePutTheFrameAway() throws IOException {
        String launcher = source("Launcher.java");
        for (String declaration : new String[] {
                "void showAllApps(boolean animated, AppsCustomizePagedView.ContentType contentType,",
                "boolean beginAllAppsDrag(float rawY, long time)",
                "void openAllAppsBySwipe()",
                "boolean touchDownOutsideHome(long downTime)",
                "protected void onPause()"}) {
            assertTrue(body(launcher, declaration).contains("clearWidgetFrames(\""), declaration);
        }
        assertTrue(body(source("Workspace.java"), "protected void onPageBeginMoving()")
                .contains("clearWidgetFrames(\""));
    }

    @Test
    void aFrameIsAddedAfterTheOverviewIsLeft() throws IOException {
        // Leaving the overview can snap the pages, and a page that moves puts the frames away
        String add = body(source("DragLayer.java"), "public void addResizeFrame(");
        assertTrue(add.indexOf("exitOverviewMode(") < add.indexOf("mResizeFrames.add("), add);
    }

    @Test
    void aFrameThatIsBeingResizedStays() throws IOException {
        String clear = body(source("Launcher.java"), "void clearWidgetFrames(String why)");
        assertTrue(clear.contains("isWidgetBeingResized()"), clear);
        assertTrue(clear.contains("clearAllResizeFrames()"), clear);
    }
}

package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class IconPackMissesTest {

    private static final String PACK = "com.donnnno.arcticons.you.play";
    private static final String CAMERA = "com.sec.android.app.camera/.Camera";

    @Test
    void eachPackAndActivityIsLoggedOnce() {
        IconPackMisses misses = new IconPackMisses();

        assertTrue(misses.first(PACK, CAMERA));
        assertFalse(misses.first(PACK, CAMERA), "the next bind of the same icon");
        assertTrue(misses.first("another.pack", CAMERA), "another pack is another question");
    }

    @Test
    void aProcessWritesAtMostTheLimit() {
        IconPackMisses misses = new IconPackMisses();
        int logged = 0;
        for (int i = 0; i < IconPackMisses.MAX_LINES * 2; i++) {
            if (misses.first(PACK, "com.example.app" + i + "/.Main")) {
                logged++;
            }
        }
        assertEquals(IconPackMisses.MAX_LINES, logged);
    }

    @Test
    void theLineSaysWhichPackWhichAppAndWhy() {
        assertEquals("pack " + PACK + " gives no icon for " + CAMERA + ": its appfilter does not name it, nor its"
                        + " package; the app's own icon is shown",
                IconPackMisses.message(PACK, CAMERA, IconPackMisses.Reason.NOT_IN_FILTER, null));
        assertTrue(IconPackMisses.message(PACK, CAMERA, IconPackMisses.Reason.NOT_IN_FILTER,
                "by the launcher's saved index of the pack").contains("(by the launcher's saved index of the pack)"));
        assertTrue(IconPackMisses.message(PACK, CAMERA, IconPackMisses.Reason.NO_DRAWABLE, "samsung_camera")
                .contains("names the drawable \"samsung_camera\", which the pack does not have"));
        assertTrue(IconPackMisses.message(PACK, CAMERA, IconPackMisses.Reason.FAILED,
                "\"samsung_camera\": android.content.res.Resources$NotFoundException")
                .contains("failed: \"samsung_camera\": android.content.res.Resources$NotFoundException"));
        assertTrue(IconPackMisses.message(PACK, "home item 12", IconPackMisses.Reason.NO_COMPONENT,
                "action android.media.action.STILL_IMAGE_CAMERA, package null").contains("opens no app's activity"));
        assertTrue(IconPackMisses.message(PACK, "home item 12", IconPackMisses.Reason.CHOSEN_BY_USER,
                "the original icon").contains("chosen in Edit shortcut (the original icon)"));
    }
}

package com.syu.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.jupiter.api.Test;

/**
 * The Shizuku VD host starts without the debugger's options, in debug builds too: with them its process connected
 * 10-18 s after the bind on the A55 (December 2026). Shizuku's arguments cannot be read back from a built object here,
 * so the source is read.
 */
class ShizukuHostArgsTest {

    private static String source() throws IOException {
        // Gradle runs the tests in the module's directory
        return new String(Files.readAllBytes(Paths.get("src/main/java/com/syu/util/WindowHostVdShizuku.java")));
    }

    @Test
    void theHostIsNeverDebuggable() throws IOException {
        String source = source();
        assertTrue(source.contains(".debuggable(false)"), "the host's arguments say debuggable(false)");
        assertFalse(source.contains(".debuggable(BuildConfig.DEBUG)"));
        assertFalse(source.contains(".debuggable(true)"));
    }

    @Test
    void theTimeFromTheBindToTheConnectionIsLogged() throws IOException {
        String source = source();
        int bind = source.indexOf("Shizuku.bindUserService(");
        assertTrue(bind > 0);
        assertTrue(source.lastIndexOf("sBindAt = SystemClock.elapsedRealtime();", bind) > 0, "the bind's time is kept");
        assertTrue(source.contains("ms after the bind"));
    }
}

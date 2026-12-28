package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class StartupPlaybackTest {
    private final StartupPlayback playback = new StartupPlayback();
    private final ArrayDeque<Runnable> reader = new ArrayDeque<>();
    private final ArrayDeque<Runnable> main = new ArrayDeque<>();
    private final List<Boolean> shown = new ArrayList<>();

    private void request(boolean value) {
        playback.request(reader::add, main::add, () -> value, shown::add);
    }

    @Test void bothBarsShareTheReadAndLaterInflationGetsTheAnswerImmediately() {
        request(false);
        request(true);
        assertEquals(1, reader.size());
        reader.remove().run();
        assertTrue(shown.isEmpty());
        main.remove().run();
        assertTrue(playback.hasAnswer());
        request(true);
        assertTrue(reader.isEmpty());
        assertEquals(List.of(false, false), shown);
    }

    @Test void staleReadCannotOverwriteANewerSessionOrAUserAction() {
        request(false);
        reader.remove().run();
        playback.invalidate();
        request(true);
        reader.remove().run();
        main.remove().run();
        assertTrue(shown.isEmpty());
        main.remove().run();
        assertEquals(List.of(true), shown);
        playback.invalidate();
        request(false);
        playback.invalidate();
        reader.remove().run();
        main.remove().run();
        assertFalse(playback.hasAnswer());
        assertEquals(List.of(true), shown);
    }
}

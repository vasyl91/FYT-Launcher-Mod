package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class OwnLogTailTest {

    @Test
    void theCommandDumpsThisProcessesLinesFromATime() {
        assertEquals(Arrays.asList("logcat", "-d", "-b", "main", "-v", "threadtime", "--pid=4321", "-T",
                "12-19 02:00:18.412"), OwnLogTail.command("main", 4321, "12-19 02:00:18.412"));
    }

    @Test
    void withoutATimeItTakesWhatLogdHolds() {
        assertEquals(Arrays.asList("logcat", "-d", "-b", "main", "-v", "threadtime", "--pid=7"),
                OwnLogTail.command("main", 7, null));
    }

    @Test
    void itsLimitsAreSmall() {
        // On the capture's own thread, after the full part was cut on time (D-84): it must not hold the end long
        assertTrue(OwnLogTail.MAX_MS <= 5_000L);
        assertEquals(20_000, OwnLogTail.MAX_LINES);
    }

    @Test
    void theLinesAroundItSayWhatItIs() {
        assertEquals("===== the launcher's own log (--pid) from 12-19 02:00:18.412 to the end of the capture:"
                + " the full part above was cut =====", OwnLogTail.header("12-19 02:00:18.412"));
        assertEquals("===== end of the launcher's own log, lines=12 =====", OwnLogTail.footer(12, false, null));
        assertEquals("===== end of the launcher's own log, lines=20000 (cut at 20000 lines or 5 s) =====",
                OwnLogTail.footer(20_000, true, null));
        assertEquals("===== the launcher's own log could not be read (IOException), lines=0 =====",
                OwnLogTail.footer(0, false, "IOException"));
    }
}

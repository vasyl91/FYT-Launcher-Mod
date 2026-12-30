package com.android.launcher66;

import static org.junit.Assert.*;

import org.junit.Test;

public class FytStartupConfigTest {
    @Test public void knownPlayersNeverProbeTheOtherDevice() {
        java.util.function.BooleanSupplier unexpected = () -> { throw new AssertionError("Package query"); };
        assertFalse(FytPlatform.usesMediaPlayer(FytPlatform.Chipset.FYT_7862, unexpected));
        assertFalse(FytPlatform.usesMediaPlayer(FytPlatform.Chipset.FYT_8581, unexpected));
        assertFalse(FytPlatform.usesMediaPlayer(FytPlatform.Chipset.NOT_FYT, unexpected));
        assertTrue(FytPlatform.usesMediaPlayer(FytPlatform.Chipset.FYT_7870, unexpected));
        assertTrue(FytPlatform.usesMediaPlayer(FytPlatform.Chipset.UNKNOWN_FYT, () -> true));
        assertFalse(FytPlatform.usesMediaPlayer(FytPlatform.Chipset.UNKNOWN_FYT, () -> false));
    }

    @Test public void rejectAPartialReadAndKeepZeroAsAValidSetting() {
        for (int missing : new int[]{10, 9, 11, 13}) {
            assertNull(FytStartupConfig.Values.read(key -> key == missing ? Integer.MIN_VALUE : 0));
        }
        assertEquals(new FytStartupConfig.Values(10, 9, 11, 13), FytStartupConfig.Values.read(key -> key));
        assertEquals(new FytStartupConfig.Values(0, 0, 0, 0), FytStartupConfig.Values.read(key -> 0));
    }
}

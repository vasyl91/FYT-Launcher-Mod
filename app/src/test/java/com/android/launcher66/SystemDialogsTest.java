package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The recents open from the page they were pressed on; the home key and the rest move the pages as before. */
class SystemDialogsTest {

    private static final String CLOSE = SystemDialogs.CLOSE_SYSTEM_DIALOGS;

    @Test
    void theRecentAppsKeyLeavesThePagesWhereTheyAre() {
        assertFalse(SystemDialogs.movesToDefaultPage(CLOSE, "recentapps", false));
    }

    @Test
    void theHomeKeyAndOtherReasonsMoveThePagesAsBefore() {
        assertTrue(SystemDialogs.movesToDefaultPage(CLOSE, "homekey", false));
        assertTrue(SystemDialogs.movesToDefaultPage(CLOSE, null, false));
        assertTrue(SystemDialogs.movesToDefaultPage(CLOSE, "globalactions", false));
        assertTrue(SystemDialogs.movesToDefaultPage("com.lsec.pipdie", null, false));
    }

    @Test
    void theLaunchersOwnPipRestartLeavesThePagesWhereTheyAre() {
        assertFalse(SystemDialogs.movesToDefaultPage("com.lsec.pipdie", null, true));
    }

    @Test
    void recentappsAsTheReasonOfAnotherBroadcastIsNotTheKey() {
        assertTrue(SystemDialogs.movesToDefaultPage("com.lsec.pipdie", "recentapps", false));
    }
}

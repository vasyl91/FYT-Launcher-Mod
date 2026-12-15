package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SystemBarRulesTest {

    @Test
    void theShownBarStaysTheUsersSecondsWithinTheSlidersRange() {
        assertEquals(3000L, SystemBarRules.hideDelayMs(com.android.launcher66.settings.Keys.STATUS_BAR_HIDE_TIMEOUT_DEFAULT),
                "3 s unless the slider moved, as always");
        assertEquals(10000L, SystemBarRules.hideDelayMs(10));
        assertEquals(3000L, SystemBarRules.hideDelayMs(0), "never shorter than the slider allows");
        assertEquals(15000L, SystemBarRules.hideDelayMs(99), "never longer than the slider allows");
        assertEquals(com.android.launcher66.settings.AutoHideSeekBarPreference.MIN_VALUE, SystemBarRules.MIN_HIDE_SECONDS);
        assertEquals(com.android.launcher66.settings.AutoHideSeekBarPreference.MAX_VALUE, SystemBarRules.MAX_HIDE_SECONDS);
    }

    @Test
    void aHiddenStatusBarKeepsNoRoomAtTheTop() {
        assertEquals(0, SystemBarRules.layoutTop(true, 63), "the bar's room, or a cutout's, is the page's");
        assertEquals(63, SystemBarRules.layoutTop(false, 63), "a shown bar keeps its room, as before");
    }

    @Test
    void onlyTheDefaultCutoutModeChangesAndOnlyWhileTheBarIsHidden() {
        assertEquals(SystemBarRules.CUTOUT_SHORT_EDGES,
                SystemBarRules.cutoutMode(SystemBarRules.CUTOUT_DEFAULT, true));
        assertEquals(SystemBarRules.CUTOUT_DEFAULT, SystemBarRules.cutoutMode(SystemBarRules.CUTOUT_DEFAULT, false));
        assertEquals(3, SystemBarRules.cutoutMode(3, true), "a window laid out into every cutout stays so");
        assertEquals(2, SystemBarRules.cutoutMode(2, true), "a window kept out of the cutout stays so");
    }

    @Test
    void theSystemHidesTheBarAgainFromAndroid11() {
        for (int sdk = 26; sdk <= 29; sdk++) {
            assertFalse(SystemBarRules.transientBars(sdk), "Android " + sdk + ": the launcher hides it again");
        }
        for (int sdk = 30; sdk <= 36; sdk++) {
            assertTrue(SystemBarRules.transientBars(sdk), "Android " + sdk + ": a transient bar");
        }
    }

    @Test
    void theBarGoesAgainOnlyWhileTheLauncherHasTheFocus() {
        assertTrue(SystemBarRules.rehide(true, true, true, true));
        assertFalse(SystemBarRules.rehide(true, true, false, true), "not while the notifications are open over it");
        assertFalse(SystemBarRules.rehide(true, false, true, true), "it is hidden already");
        assertFalse(SystemBarRules.rehide(false, true, true, true), "the user wants it shown");
    }

    /** A FYT unit's pinned PiP keeps the focus from the launcher's window: no focus to wait for (the 7862, 2026-12-15). */
    @Test
    void aWindowThatHadNoFocusWhileTheBarWasShownDoesNotWaitForIt() {
        assertTrue(SystemBarRules.rehide(true, true, false, false), "the bar goes at its time");
        assertFalse(SystemBarRules.rehide(false, true, false, false), "the user wants it shown");
        assertFalse(SystemBarRules.rehide(true, false, false, false), "it is hidden already");
    }

    @Test
    void aTransientBarBecomesTheWindowsOwnWithTheFocusTransparentOrNot() {
        assertTrue(SystemBarRules.ownBarForSwipe(true, false, true, true), "so that it stays the user's time");
        assertFalse(SystemBarRules.ownBarForSwipe(false, false, true, true), "the bar is shown anyway");
        assertFalse(SystemBarRules.ownBarForSwipe(true, true, true, true), "taken over already");
        assertFalse(SystemBarRules.ownBarForSwipe(true, false, false, true), "the control came back");
        assertFalse(SystemBarRules.ownBarForSwipe(true, false, true, false),
                "a dialog, the notifications or another app took the control with the focus");
    }

    @Test
    void theMonitorWatchesTheShownBarWhileTheLauncherIsOnTheScreenFocusedOrNot() {
        assertTrue(SystemBarRules.monitorWatches(true, true, true, true, false));
        assertTrue(SystemBarRules.monitorWatches(true, false, true, true, false),
                "a FYT unit's pinned PiP keeps the focus: the monitor watches all the same");
        assertTrue(SystemBarRules.monitorWatches(true, true, false, true, false), "the settings tell no more than the focus");
        assertFalse(SystemBarRules.monitorWatches(true, false, false, true, false), "another app in front");
        assertFalse(SystemBarRules.monitorWatches(false, true, true, true, false), "no bar shown, nothing to watch");
        assertFalse(SystemBarRules.monitorWatches(true, true, true, false, false), "no monitor on a phone");
        assertFalse(SystemBarRules.monitorWatches(true, true, true, true, true), "it could not be made");
    }

    @Test
    void theWindowsOverThePanesLieThereOnlyWhileTheBarIsShownAndNoMonitorWatches() {
        assertEquals(240, SystemBarRules.surfaceWindowsBottom(true, false, 240));
        assertEquals(0, SystemBarRules.surfaceWindowsBottom(true, true, 240), "the monitor sees the touches over a pane");
        assertEquals(0, SystemBarRules.surfaceWindowsBottom(false, false, 240), "only while the bar is shown");
    }

    /** Back from another app the bar goes at once; a FYT unit's own brief stop at a wake is no return (2026-12-15). */
    @Test
    void theBarGoesOnAReturnFromAnotherAppButNotAfterABriefStop() {
        assertTrue(SystemBarRules.hideOnReturn(true, SystemBarRules.BRIEF_STOP_MS));
        assertTrue(SystemBarRules.hideOnReturn(true, 60_000L));
        assertFalse(SystemBarRules.hideOnReturn(true, 80L), "the ROM's own stop and start at a wake");
        assertFalse(SystemBarRules.hideOnReturn(false, 60_000L), "the user wants the bar shown");
    }

    @Test
    void theFirstSwipeDownBringsTheHiddenBarAndTheSecondTheNotifications() {
        assertEquals(SystemBarRules.DownSwipe.BAR, SystemBarRules.downSwipe(true, false));
        assertEquals(SystemBarRules.DownSwipe.SHADE, SystemBarRules.downSwipe(true, true), "the bar is shown now");
        assertEquals(SystemBarRules.DownSwipe.SHADE, SystemBarRules.downSwipe(false, false), "a bar always shown");
    }
}

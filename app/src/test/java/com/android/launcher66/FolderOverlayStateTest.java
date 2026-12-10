package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The folder overlay window over the launcher's life (FolderOverlayState's rules, round 36). */
class FolderOverlayStateTest {

    @Test
    void theCallbacksAreRegisteredOnceAndRemovedOnce() {
        FolderOverlayState state = new FolderOverlayState();
        assertTrue(state.show());
        assertFalse(state.show());
        assertTrue(state.hideNow());
        assertFalse(state.hideNow());
        // a folder opened again registers them again
        assertTrue(state.show());
    }

    @Test
    void aShowWhileAHideIsPendingKeepsOneRegistration() {
        FolderOverlayState state = new FolderOverlayState();
        assertTrue(state.show());
        state.hideLater();
        assertFalse(state.show());
        assertFalse(state.hidePending());
        assertTrue(state.hideNow());
    }

    @Test
    void anOpenFolderComesBackAfterTheLaunchersStop() {
        FolderOverlayState state = new FolderOverlayState();
        state.show();
        assertEquals(FolderOverlayState.OnStop.DETACH, state.onStopped());
        assertTrue(state.attachOnStart());
    }

    @Test
    void aWindowThatWasToGoGoesAtTheStopAndDoesNotComeBack() {
        FolderOverlayState state = new FolderOverlayState();
        state.show();
        state.hideLater();
        assertEquals(FolderOverlayState.OnStop.HIDE, state.onStopped());
        assertFalse(state.attachOnStart());
        assertTrue(state.hideNow());
        assertFalse(state.attachOnStart());
        assertFalse(state.wanted());
    }

    @Test
    void aClosedFolderDoesNotComeBack() {
        FolderOverlayState state = new FolderOverlayState();
        state.show();
        state.hideNow();
        assertFalse(state.attachOnStart());
    }

    @Test
    void anAppStartedFromTheFolderTakesTheWindowAtOnceAndTheLauncherBringsItBack() {
        FolderOverlayState state = new FolderOverlayState();
        state.show();
        assertTrue(state.yieldToApp());
        state.paused();
        assertFalse(state.attachAfterYield(), "the launcher was paused: the app is coming");
        assertEquals(FolderOverlayState.OnStop.DETACH, state.onStopped());
        state.started();
        assertTrue(state.attachOnStart(), "back home, the folder still open");
        assertFalse(state.attachOnResume(), "already back at the start");
    }

    @Test
    void anAppThatShowedNothingBringsTheWindowBackAtTheResume() {
        FolderOverlayState state = new FolderOverlayState();
        state.show();
        assertTrue(state.yieldToApp());
        state.paused();
        assertTrue(state.attachOnResume());
        assertFalse(state.attachAfterYield(), "once");
    }

    @Test
    void withoutAPauseTheWindowComesBackAfterAWhile() {
        FolderOverlayState state = new FolderOverlayState();
        state.show();
        assertTrue(state.yieldToApp());
        assertTrue(state.attachAfterYield());
        assertFalse(state.attachAfterYield(), "once");
    }

    @Test
    void aFolderClosedMeanwhileDoesNotComeBack() {
        FolderOverlayState state = new FolderOverlayState();
        assertFalse(state.yieldToApp(), "no folder open");
        state.show();
        assertTrue(state.yieldToApp());
        state.hideNow();
        assertFalse(state.attachAfterYield());
        assertFalse(state.attachOnResume());
        state.show();
        state.hideLater();
        assertFalse(state.yieldToApp(), "a window that is to go anyway");
    }
}

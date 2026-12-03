package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

/** A tap on a notification in the notifications dialog (round 35): what is sent, what is cancelled, what stays. */
class NotificationClickTest {

    private static final List<String> KEY_AND_SUMMARY = Arrays.asList("k1", "summary");

    @Test
    void aNotificationTheSystemNoLongerHasIsDroppedAndTheDialogStays() {
        assertEquals(NotificationClick.Step.GONE, NotificationClick.step(false, false));
        assertEquals(NotificationClick.Step.GONE, NotificationClick.step(false, true));
        assertTrue(NotificationClick.dropsRow(NotificationClick.Result.GONE));
        assertFalse(NotificationClick.closesDialog(NotificationClick.Result.GONE));
        assertTrue(NotificationClick.toCancel(NotificationClick.Result.GONE, true, KEY_AND_SUMMARY).isEmpty());
    }

    @Test
    void withoutAContentIntentATapDoesNothing() {
        assertEquals(NotificationClick.Step.NO_ACTION, NotificationClick.step(true, false));
        assertFalse(NotificationClick.closesDialog(NotificationClick.Result.NO_ACTION));
        assertFalse(NotificationClick.dropsRow(NotificationClick.Result.NO_ACTION));
        assertTrue(NotificationClick.toCancel(NotificationClick.Result.NO_ACTION, true, KEY_AND_SUMMARY).isEmpty());
    }

    @Test
    void aSentIntentClosesTheDialogAndAutoCancelTakesTheNotificationAndItsEmptiedSummary() {
        assertEquals(NotificationClick.Step.SEND, NotificationClick.step(true, true));
        assertTrue(NotificationClick.closesDialog(NotificationClick.Result.OPENED));
        assertFalse(NotificationClick.dropsRow(NotificationClick.Result.OPENED));
        assertEquals(new LinkedHashSet<>(KEY_AND_SUMMARY),
                NotificationClick.toCancel(NotificationClick.Result.OPENED, true, KEY_AND_SUMMARY));
    }

    @Test
    void withoutAutoCancelTheNotificationStays() {
        assertTrue(NotificationClick.toCancel(NotificationClick.Result.OPENED, false, KEY_AND_SUMMARY).isEmpty());
    }

    @Test
    void aCancelledOrRefusedIntentLeavesEverythingAsItWas() {
        assertFalse(NotificationClick.closesDialog(NotificationClick.Result.FAILED));
        assertFalse(NotificationClick.dropsRow(NotificationClick.Result.FAILED));
        assertTrue(NotificationClick.toCancel(NotificationClick.Result.FAILED, true, KEY_AND_SUMMARY).isEmpty());
    }

    @Test
    void aNotificationThatCannotBeClearedHasNothingPreparedSoNothingIsCancelled() {
        // AppNotifications.keysToCancel gives nothing for a row that is not clearable.
        assertTrue(NotificationClick.toCancel(NotificationClick.Result.OPENED, true,
                Collections.<String>emptyList()).isEmpty());
        assertTrue(NotificationClick.toCancel(NotificationClick.Result.OPENED, true, null).isEmpty());
    }
}

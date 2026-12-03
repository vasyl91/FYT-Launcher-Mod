package com.android.launcher66;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;

/**
 * What a tap on a notification in the notifications dialog does (round 35), decided without Android so that it has a
 * test. {@link NotificationActions#open} carries it out on the badges' model's thread.
 *
 * <p>The rules (the owner, 2026-12-03: "a tap does what a tap in the system's panel does"):
 * <ul>
 *   <li>The notification is read again from the system first: the one the dialog shows may have gone meanwhile
 *       ({@link Step#GONE}). It is then taken out of the list and the dialog stays open.</li>
 *   <li>A notification without a content intent does nothing when tapped, as in the system's panel
 *       ({@link Step#NO_ACTION}); the dialog stays open.</li>
 *   <li>Otherwise its content intent is sent ({@link Step#SEND}). Only when that worked ({@link Result#OPENED}) does
 *       the dialog close, and only then is a notification with {@code FLAG_AUTO_CANCEL} taken away, with the summary
 *       of a group it empties, as the system's panel does.</li>
 *   <li>A content intent its app cancelled meanwhile, or one the system refused ({@link Result#FAILED}), leaves the
 *       notification and the dialog as they are.</li>
 * </ul>
 */
final class NotificationClick {

    /** What to do with the notification as the system has it now. */
    enum Step { GONE, NO_ACTION, SEND }

    /** How the tap ended. */
    enum Result { OPENED, GONE, NO_ACTION, FAILED }

    private NotificationClick() {
    }

    static Step step(boolean present, boolean hasContentIntent) {
        if (!present) {
            return Step.GONE;
        }
        return hasContentIntent ? Step.SEND : Step.NO_ACTION;
    }

    /**
     * The keys to cancel after the tap: those prepared for an auto-cancel ({@link AppNotifications#keysToCancel} of the
     * tapped key) when the content intent was sent and the notification asks for it, none otherwise.
     */
    static Collection<String> toCancel(Result result, boolean autoCancel, Collection<String> keysIfAutoCancel) {
        if (result != Result.OPENED || !autoCancel || keysIfAutoCancel == null) {
            return Collections.emptySet();
        }
        return new LinkedHashSet<>(keysIfAutoCancel);
    }

    /** Whether the dialog closes: only when what the notification opens is on its way. */
    static boolean closesDialog(Result result) {
        return result == Result.OPENED;
    }

    /** Whether the row leaves the list at once: the system no longer has the notification. */
    static boolean dropsRow(Result result) {
        return result == Result.GONE;
    }
}

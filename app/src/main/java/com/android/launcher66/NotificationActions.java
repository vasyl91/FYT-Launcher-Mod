package com.android.launcher66;

import android.service.notification.NotificationListenerService;
import android.util.Log;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * What the notifications dialog ({@code NotificationsDialog}) does to the system's notifications (round 35).
 *
 * <p>The rules:
 * <ul>
 *   <li>Every call to the notification listener service runs on the badges' model's thread
 *       ({@link BadgeModel#withService}), never on the main thread.</li>
 *   <li>Without the service (access revoked, not connected) nothing happens and nothing is asked for: no request for
 *       the permission.</li>
 *   <li>Nothing of a notification's content is logged: only how many and why.</li>
 * </ul>
 */
final class NotificationActions {

    private static final String TAG = "NotificationActions";

    private NotificationActions() {
    }

    /** Takes these notifications away as a swipe in the system's shade does (Clear, and the swipe of a row). */
    static void cancel(Collection<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return;
        }
        final List<String> copy = new ArrayList<>(keys);
        BadgeModel.get().withService(service -> cancel(service, copy));
    }

    private static void cancel(NotificationListenerService service, List<String> keys) {
        if (service == null) {
            Log.i(TAG, "No notification listener: " + keys.size() + " not cancelled");
            return;
        }
        int failed = 0;
        for (String key : keys) {
            try {
                service.cancelNotification(key);
            } catch (RuntimeException e) {
                // The listener lost its access meanwhile (SecurityException) or the system is going down
                failed++;
            }
        }
        Log.i(TAG, "Cancelled " + (keys.size() - failed) + " of " + keys.size() + " notifications");
    }
}

package com.android.launcher66;

import android.app.ActivityOptions;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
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

    /** How a tap ended, on the main thread. */
    interface Opened {
        void done(NotificationClick.Result result);
    }

    private NotificationActions() {
    }

    /**
     * Opens what this notification opens. {@code cancelIfAutoCancel} are the keys to take away when the notification
     * asks for it ({@link AppNotifications#keysToCancel} of this key, read on the main thread); {@code done} is called
     * on the main thread with the result.
     */
    static void open(Context context, final String key, Collection<String> cancelIfAutoCancel, final Opened done) {
        final Context app = context.getApplicationContext();
        final List<String> cancel = new ArrayList<>(cancelIfAutoCancel);
        final Handler main = new Handler(Looper.getMainLooper());
        BadgeModel.get().withService(service -> {
            NotificationClick.Result result = open(service, app, key, cancel);
            main.post(() -> done.done(result));
        });
    }

    private static NotificationClick.Result open(NotificationListenerService service, Context context, String key,
            List<String> cancelIfAutoCancel) {
        if (service == null) {
            Log.i(TAG, "No notification listener: nothing opened");
            return NotificationClick.Result.GONE;
        }
        Notification notification = null;
        try {
            StatusBarNotification[] found = service.getActiveNotifications(new String[] {key});
            if (found != null) {
                for (StatusBarNotification sbn : found) {
                    if (sbn != null && key.equals(sbn.getKey())) {
                        notification = sbn.getNotification();
                        break;
                    }
                }
            }
        } catch (RuntimeException e) {
            // The listener lost its access meanwhile (SecurityException) or the system is going down
            Log.w(TAG, "The notification could not be read: " + e);
            return NotificationClick.Result.FAILED;
        }
        NotificationClick.Step step = NotificationClick.step(notification != null,
                notification != null && notification.contentIntent != null);
        if (step == NotificationClick.Step.GONE) {
            Log.i(TAG, "Open: the notification is gone");
            return NotificationClick.Result.GONE;
        }
        if (step == NotificationClick.Step.NO_ACTION) {
            Log.i(TAG, "Open: the notification has nothing to open");
            return NotificationClick.Result.NO_ACTION;
        }
        boolean autoCancel = (notification.flags & Notification.FLAG_AUTO_CANCEL) != 0;
        NotificationClick.Result result;
        try {
            notification.contentIntent.send(context, 0, null, null, null, null, startOptions());
            result = NotificationClick.Result.OPENED;
        } catch (PendingIntent.CanceledException e) {
            Log.i(TAG, "Open: its app cancelled the notification's intent");
            result = NotificationClick.Result.FAILED;
        } catch (RuntimeException e) {
            Log.w(TAG, "Open: the notification's intent could not be sent: " + e);
            result = NotificationClick.Result.FAILED;
        }
        Collection<String> cancel = NotificationClick.toCancel(result, autoCancel, cancelIfAutoCancel);
        Log.i(TAG, "Open: " + result + ", auto-cancel " + autoCancel + ", " + cancel.size() + " to cancel");
        if (!cancel.isEmpty()) {
            cancel(service, new ArrayList<>(cancel));
        }
        return result;
    }

    /** The launcher lends the notification's intent its permission to start an activity (Android 14 and later). */
    private static Bundle startOptions() {
        int mode = WidgetConfigure.backgroundStartMode(Build.VERSION.SDK_INT);
        if (mode == WidgetConfigure.NO_MODE || Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return null;
        }
        return ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(mode).toBundle();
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

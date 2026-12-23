package com.android.launcher66;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.util.Log;

import com.android.launcher66.settings.StateAccessibilityService;

import java.lang.reflect.Method;

/**
 * Opens the notification shade of the system, or its quick settings, from the home screen ("Expand notifications" and
 * "Expand quick settings", {@link GestureActions}).
 *
 * <p>Two ways, the first that works is used and logged: the status bar service's {@code expandNotificationsPanel()} and
 * {@code expandSettingsPanel()} (methods of the platform that apps may call with the normal permission
 * {@code EXPAND_STATUS_BAR}; they are not in the SDK, so they are looked up by name and may be refused on a newer
 * Android, as the second is to an app from Android 10 on), and, where the launcher's accessibility service is on, the
 * system's own global action. On an FYT unit the framework shows its panel of quick settings instead of notifications,
 * which it keeps blocked. Main thread.
 */
final class StatusBarPanel {

    private static final String TAG = "StatusBarPanel";
    private static final String NOTIFICATIONS = "expandNotificationsPanel";
    private static final String QUICK_SETTINGS = "expandSettingsPanel";

    private StatusBarPanel() {
    }

    /** Opens the shade; whether one of the ways worked. */
    static boolean expand(Context context) {
        return open(context, NOTIFICATIONS, AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS);
    }

    /** Opens the quick settings; whether one of the ways worked. */
    static boolean expandQuickSettings(Context context) {
        return open(context, QUICK_SETTINGS, AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS);
    }

    /** Whether the quick settings open without the accessibility service: the platform's method is there for this app. */
    static boolean quickSettingsWithoutService() {
        try {
            method(QUICK_SETTINGS);
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    private static Method method(String name) throws ReflectiveOperationException {
        return Class.forName("android.app.StatusBarManager").getMethod(name);
    }

    private static boolean open(Context context, String method, int globalAction) {
        try {
            Object service = context.getSystemService("statusbar");
            if (service != null) {
                method(method).invoke(service);
                Log.i(TAG, "Opened through StatusBarManager." + method + "()");
                return true;
            }
        } catch (Throwable t) {
            Log.w(TAG, "StatusBarManager." + method + "() did not work: " + t);
        }
        if (StateAccessibilityService.perform(globalAction)) {
            Log.i(TAG, "Opened through the accessibility service instead of " + method + "()");
            return true;
        }
        Log.w(TAG, "No way for " + method + "() (no StatusBarManager, no accessibility service)");
        return false;
    }
}

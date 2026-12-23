package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import com.android.launcher66.AllAppsList;
import com.android.launcher66.AppInfo;
import com.android.launcher66.DoubleTapActions;
import com.android.launcher66.GestureAction;
import com.android.launcher66.GestureChoice;
import com.android.launcher66.GestureInput;
import com.android.launcher66.LauncherApplication;
import com.android.launcher66.R;

import java.util.List;

/**
 * The names and the icons of the gestures and of the actions, and what the settings say about a choice. The icons are the
 * owner's motifs in the line of the popup menu's icons ({@code ic_menu_*}), white, so that a row can tint them.
 */
final class GestureLooks {

    private GestureLooks() {
    }

    static int name(GestureInput input) {
        return switch (input) {
            case SWIPE_UP -> R.string.gesture_swipe_up;
            case SWIPE_DOWN -> R.string.gesture_swipe_down;
            case SWIPE_LEFT -> R.string.gesture_swipe_left;
            case SWIPE_RIGHT -> R.string.gesture_swipe_right;
            case DOUBLE_TAP -> R.string.gesture_double_tap;
            case DOUBLE_TAP_SWIPE_UP -> R.string.gesture_double_tap_swipe_up;
            case DOUBLE_TAP_SWIPE_DOWN -> R.string.gesture_double_tap_swipe_down;
            case TWO_FINGER_SWIPE_UP -> R.string.gesture_two_finger_swipe_up;
            case TWO_FINGER_SWIPE_DOWN -> R.string.gesture_two_finger_swipe_down;
            case PINCH_IN -> R.string.gesture_pinch_in;
            case PINCH_OUT -> R.string.gesture_pinch_out;
            case ROTATE_COUNTERCLOCKWISE -> R.string.gesture_rotate_counterclockwise;
            case ROTATE_CLOCKWISE -> R.string.gesture_rotate_clockwise;
            default -> throw new IllegalArgumentException("No row for " + input);
        };
    }

    static int icon(GestureInput input) {
        return switch (input) {
            case SWIPE_UP -> R.drawable.ic_gesture_swipe_up;
            case SWIPE_DOWN -> R.drawable.ic_gesture_swipe_down;
            case SWIPE_LEFT -> R.drawable.ic_gesture_swipe_left;
            case SWIPE_RIGHT -> R.drawable.ic_gesture_swipe_right;
            case DOUBLE_TAP -> R.drawable.ic_gesture_double_tap;
            case DOUBLE_TAP_SWIPE_UP -> R.drawable.ic_gesture_double_tap_up;
            case DOUBLE_TAP_SWIPE_DOWN -> R.drawable.ic_gesture_double_tap_down;
            case TWO_FINGER_SWIPE_UP -> R.drawable.ic_gesture_two_up;
            case TWO_FINGER_SWIPE_DOWN -> R.drawable.ic_gesture_two_down;
            case PINCH_IN -> R.drawable.ic_gesture_pinch_in;
            case PINCH_OUT -> R.drawable.ic_gesture_pinch_out;
            case ROTATE_COUNTERCLOCKWISE -> R.drawable.ic_gesture_rotate_left;
            case ROTATE_CLOCKWISE -> R.drawable.ic_gesture_rotate_right;
            default -> throw new IllegalArgumentException("No row for " + input);
        };
    }

    static int name(GestureAction action) {
        return switch (action) {
            case NONE -> R.string.action_none;
            case APP_DRAWER -> R.string.all_apps_category;
            case DEFAULT_PAGE -> R.string.gesture_default_page;
            case JUMP_TO_PAGE -> R.string.gesture_jump_to_page;
            case DESKTOP_PREVIEWS -> R.string.gesture_desktop_previews;
            case RECENT_APPS -> R.string.gesture_recent_apps;
            case NOTIFICATIONS -> R.string.gesture_notifications;
            case QUICK_SETTINGS -> R.string.gesture_quick_settings;
            case TOGGLE_STATUS_BAR -> R.string.gesture_toggle_status_bar;
            case TOGGLE_DOCK -> R.string.gesture_toggle_dock;
            case SCREEN_LOCK -> R.string.gesture_screen_lock;
            case SCREEN_OFF -> R.string.gesture_screen_off;
            case ASSISTANT -> R.string.gesture_assistant;
            case LAUNCHER_SETTINGS -> R.string.launcher_settings;
        };
    }

    static int icon(GestureAction action) {
        return switch (action) {
            case NONE -> R.drawable.ic_action_none;
            case APP_DRAWER -> R.drawable.ic_action_app_drawer;
            case DEFAULT_PAGE -> R.drawable.ic_action_default_page;
            case JUMP_TO_PAGE -> R.drawable.ic_action_jump_to_page;
            case DESKTOP_PREVIEWS -> R.drawable.ic_action_desktop_previews;
            case RECENT_APPS -> R.drawable.ic_action_recent_apps;
            case NOTIFICATIONS -> R.drawable.ic_action_notifications;
            case QUICK_SETTINGS -> R.drawable.ic_action_quick_settings;
            case TOGGLE_STATUS_BAR -> R.drawable.ic_action_status_bar;
            case TOGGLE_DOCK -> R.drawable.ic_action_dock;
            case SCREEN_LOCK -> R.drawable.ic_action_screen_lock;
            case SCREEN_OFF -> R.drawable.ic_action_screen_off;
            case ASSISTANT -> R.drawable.ic_action_assistant;
            case LAUNCHER_SETTINGS -> R.mipmap.ic_settings;
        };
    }

    /** Whether the icon is a line drawing that takes the colour of the text; the launcher's own icon has its colours. */
    static boolean tinted(GestureAction action) {
        return action != GestureAction.LAUNCHER_SETTINGS;
    }

    /** What a row says under its name: the choice, and why it cannot work now. */
    static String summary(Context context, SharedPreferences prefs, GestureChoice choice) {
        if (choice.kind == GestureChoice.Kind.APP) return appName(context, choice);
        if (choice.shortcut()) return shortcutName(context, choice);
        String text = context.getString(name(choice.action));
        if (choice.is(GestureAction.JUMP_TO_PAGE)) return text + ": " + choice.page;
        String reason = unavailable(context, prefs, choice.action);
        return reason == null ? text : text + "\n" + reason;
    }

    /** The name of the app of a choice; one that went away says so. Its package while the launcher has no list of apps. */
    private static String appName(Context context, GestureChoice choice) {
        List<AppInfo> apps = AllAppsList.snapshot();
        for (AppInfo app : apps) {
            if (app.title != null && choice.equals(GestureAppList.choice(app))) return app.title.toString();
        }
        return apps.isEmpty() ? choice.packageName() : context.getString(R.string.activity_not_found);
    }

    /** The name a shortcut had when it was chosen; one whose app went away says so. */
    private static String shortcutName(Context context, GestureChoice choice) {
        try {
            context.getPackageManager().getApplicationInfo(choice.owner, 0);
            return choice.name.isEmpty() ? choice.owner : choice.name;
        } catch (PackageManager.NameNotFoundException gone) {
            return context.getString(R.string.activity_not_found);
        }
    }

    /** Why an action cannot work on this device with its settings now; null when it can. */
    static String unavailable(Context context, SharedPreferences prefs, GestureAction action) {
        switch (action) {
            case TOGGLE_STATUS_BAR:
                return !prefs.getBoolean("show_status_bar", true) ? null
                        : context.getString(R.string.gesture_needs_off, context.getString(R.string.status_visible));
            case TOGGLE_DOCK:
                return prefs.getBoolean(Keys.DISPLAY_HORIZONTAL_BAR, true)
                        && prefs.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false) ? null
                        : context.getString(R.string.gesture_needs_on, context.getString(R.string.auto_hide_horizontal_bar));
            case SCREEN_LOCK:
                return DoubleTapActions.lockAvailable() || DoubleTapActions.adminAvailable(context) ? null
                        : context.getString(R.string.action_unavailable);
            default:
                return null;
        }
    }

    /** What is different about an action on this device; null for nothing. */
    static String note(Context context, GestureAction action) {
        return action == GestureAction.NOTIFICATIONS && LauncherApplication.isFytDevice()
                ? context.getString(R.string.gesture_notifications_fyt) : null;
    }
}

package com.android.launcher66;

/**
 * The launcher's own actions for a gesture or the Home button ("Actions"), in the order of the list (the owner's plan,
 * 2026-12-23): the launcher, the bars and the system, the screen, the rest. {@link GestureActions} does them. Pure Java.
 */
public enum GestureAction {

    NONE("none"),
    APP_DRAWER("app_drawer"),
    DEFAULT_PAGE("default_page"),
    JUMP_TO_PAGE("jump_to_page"),
    DESKTOP_PREVIEWS("desktop_previews"),
    RECENT_APPS("recent_apps"),
    NOTIFICATIONS("notifications"),
    QUICK_SETTINGS("quick_settings"),
    TOGGLE_STATUS_BAR("toggle_status_bar"),
    TOGGLE_DOCK("toggle_dock"),
    SCREEN_LOCK("screen_lock"),
    SCREEN_OFF("screen_off"),
    ASSISTANT("assistant"),
    LAUNCHER_SETTINGS("launcher_settings");

    /** The name in the stored value (GestureChoice); it never changes. */
    public final String id;

    GestureAction(String id) {
        this.id = id;
    }

    /** The action of a stored name; {@link #NONE} for a name this version does not know. */
    public static GestureAction of(String id) {
        for (GestureAction action : values()) {
            if (action.id.equals(id)) return action;
        }
        return NONE;
    }

    /** Whether the action has "Haptic feedback" of its own. */
    public boolean hasHaptic() {
        return this == NOTIFICATIONS || this == QUICK_SETTINGS;
    }
}

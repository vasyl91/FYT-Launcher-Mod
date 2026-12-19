package com.android.launcher66;

import android.content.SharedPreferences;
import java.util.List;
import java.util.Locale;

/**
 * Optional actions shared by the item menu and its settings ("Popup menu", "Actions").
 *
 * <p>Two lists: the drawer's applies to the drawer's menu, the home's to every other app's menu, so to the home screen's
 * and to both bars' (the owner, 2026-12-19; {@link ItemMenuRows#takesPopupActions}). A bar's app has no
 * {@link AppInfo}: its actions go by its package ({@link PopupOperations#perform}).
 */
public enum PopupAction {
    UNINSTALL(ItemMenuRows.Action.UNINSTALL, R.string.delete_target_uninstall_label, R.drawable.ic_menu_uninstall),
    STORE(ItemMenuRows.Action.STORE, R.string.action_store, R.drawable.ic_menu_store),
    CLOSE(ItemMenuRows.Action.CLOSE, R.string.action_close, R.drawable.ic_menu_close),
    RELAUNCH(ItemMenuRows.Action.RELAUNCH, R.string.action_relaunch, R.drawable.ic_menu_relaunch),
    SAVE(ItemMenuRows.Action.SAVE, R.string.action_save, R.drawable.ic_menu_save);

    private final ItemMenuRows.Action action;
    public final int label;
    public final int icon;

    PopupAction(ItemMenuRows.Action action, int label, int icon) {
        this.action = action;
        this.label = label;
        this.icon = icon;
    }

    public String key(boolean drawer) {
        return (drawer ? "popup_drawer_" : "popup_home_") + name().toLowerCase(Locale.ROOT);
    }

    public boolean enabled(SharedPreferences prefs, boolean drawer) {
        return prefs.getBoolean(key(drawer), drawer && this == UNINSTALL);
    }

    static void configure(List<ItemMenuRows.Action> actions, SharedPreferences prefs, boolean drawer) {
        if (!UNINSTALL.enabled(prefs, drawer)) actions.remove(UNINSTALL.action);
        else if (!drawer) actions.add(1, UNINSTALL.action);
        for (PopupAction option : values()) {
            if (option != UNINSTALL && option.enabled(prefs, drawer)) actions.add(option.action);
        }
    }
}

package com.android.launcher66;

import java.util.ArrayList;
import java.util.List;

/**
 * Which rows the menu of a long press on a home-screen item ({@code ItemMenu}) has.
 *
 * <p>The rules (the owner, 2026-12-03, round 35):
 * <ul>
 *   <li>{@link Action#REMOVE} for every item of the home screen: it takes the item off the home screen and uninstalls
 *       nothing. An icon in the app drawer has {@link Action#UNINSTALL} in its place.</li>
 *   <li>{@link Action#UNINSTALL} for an icon in the app drawer: it uninstalls an app if the system allows it.</li>
 *   <li>{@link Action#WIDGETS} for an icon or a widget whose app is not the launcher and has a widget or a shortcut in
 *       the widget picker; never for a folder.</li>
 *   <li>{@link Action#APP_INFO} for an icon or a widget whose app is known and is not the launcher; never for a folder,
 *       which has no app of its own.</li>
 *   <li>The actions come in that order: Remove (or Uninstall and Hide in the drawer), Widgets, App info.</li>
 *   <li>Under them the notifications ({@link #showsNotifications}): for an icon, a widget or a folder (the notifications
 *       of all its apps, ff34ff7), only with the notification badges and "Notifications in popup menu" both on (owner's
 *       answer: none without the badges), and only when the item has visible notifications. The section header
 *       includes active progress notifications in its count.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class ItemMenuRows {

    /** What was long-pressed. */
    enum Kind {
        /** An app or a shortcut. */
        ICON,
        /** An app in the app drawer. */
        ICON_DRAWER,
        WIDGET,
        FOLDER
    }

    enum Action {
        REMOVE,
        CHOOSE_APP, SELECT_APPS, EDIT_FOLDER, STORE, CLOSE, RELAUNCH, SAVE, EDIT,
        UNINSTALL,
        HIDE,
        WIDGETS,
        APP_INFO
    }

    /** The notifications the menu shows at most; the dialog shows them all. */
    static final int PREVIEWS = 2;

    private ItemMenuRows() {
    }

    /**
     * Whether the menu has the notifications' section.
     *
     * @param count the number reported by the notification menu
     */
    static boolean showsNotifications(Kind kind, boolean badges, boolean popup, int count) {
        return badges && popup && count > 0;
    }

    /**
     * The actions of the menu.
     *
     * @param pkg           the item's app, or null when unknown
     * @param launcherPkg   the launcher's own package
     * @param offersWidgets whether the app has a widget or a shortcut in the widget picker
     */
    static List<Action> actions(Kind kind, String pkg, String launcherPkg, boolean offersWidgets) {
        List<Action> actions = new ArrayList<>();
        if (kind == Kind.ICON_DRAWER) {
            actions.add(Action.UNINSTALL);
            if (pkg != null && !pkg.isEmpty()) {
                actions.add(Action.HIDE);
            }
        } else {
            actions.add(Action.REMOVE);
        }
        if (kind != Kind.FOLDER && ownApp(pkg, launcherPkg) && offersWidgets) {
            actions.add(Action.WIDGETS);
        }
        if (kind != Kind.FOLDER && ownApp(pkg, launcherPkg)) {
            actions.add(Action.APP_INFO);
        }
        return actions;
    }

    /**
     * Whether the menu takes the optional actions of "Popup menu" ({@link PopupAction}): an app's icon, known by its
     * package, on the home screen, in the drawer and on both bars. A bar's app is an {@link Kind#ICON}, so its menu takes
     * the actions checked under "Home" (the owner, 2026-12-19: the bars' menus had none of them).
     */
    static boolean takesPopupActions(Kind kind, String pkg) {
        return pkg != null && (kind == Kind.ICON || kind == Kind.ICON_DRAWER);
    }

    /** Whether the item stands for an app of its own: known and not the launcher. */
    static boolean ownApp(String pkg, String launcherPkg) {
        return pkg != null && !pkg.isEmpty() && !pkg.equals(launcherPkg);
    }
}

package com.android.launcher66;

import java.util.ArrayList;
import java.util.List;

/**
 * Which rows the menu of a long press on a home-screen item ({@code ItemMenu}) has.
 *
 * <p>The rules (the owner, 2026-12-03, round 35):
 * <ul>
 *   <li>{@link Action#REMOVE} for every item: it takes the item off the home screen and uninstalls nothing.</li>
 *   <li>{@link Action#WIDGETS} for an icon or a widget whose app is not the launcher and has a widget or a shortcut in
 *       the widget picker; never for a folder.</li>
 *   <li>{@link Action#APP_INFO} for an icon or a widget whose app is known and is not the launcher; never for a
 *       folder.</li>
 *   <li>The actions come in that order: Remove, Widgets, App info.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class ItemMenuRows {

    /** What was long-pressed. */
    enum Kind {
        /** An app or a shortcut. */
        ICON,
        WIDGET,
        FOLDER
    }

    enum Action {
        REMOVE,
        WIDGETS,
        APP_INFO
    }

    private ItemMenuRows() {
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
        actions.add(Action.REMOVE);
        if (kind != Kind.FOLDER && ownApp(pkg, launcherPkg) && offersWidgets) {
            actions.add(Action.WIDGETS);
        }
        if (kind != Kind.FOLDER && ownApp(pkg, launcherPkg)) {
            actions.add(Action.APP_INFO);
        }
        return actions;
    }

    /** Whether the item stands for an app of its own: known and not the launcher. */
    static boolean ownApp(String pkg, String launcherPkg) {
        return pkg != null && !pkg.isEmpty() && !pkg.equals(launcherPkg);
    }
}

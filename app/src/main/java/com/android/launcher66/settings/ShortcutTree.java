package com.android.launcher66.settings;

import com.android.launcher66.AppSearch;
import com.android.launcher66.GestureChoice;

import java.util.ArrayList;
import java.util.List;

/**
 * The rows of "Shortcuts" on the choice screen: the apps that have some and, under an open one, its shortcuts.
 *
 * <p>The rules:
 * <ul>
 *   <li>One app is open at a time: opening another closes it, a second tap closes it too.</li>
 *   <li>The search looks at the names of the apps and of the shortcuts. An app found by its own name keeps all its
 *       shortcuts. An app found by its shortcuts is open and shows those only.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class ShortcutTree {

    /** A shortcut: one its app publishes comes as a choice, for one the app makes on request there is the activity to ask. */
    static final class Shortcut {
        final String name;
        final GestureChoice choice;
        final String maker;

        private Shortcut(String name, GestureChoice choice, String maker) {
            this.name = name;
            this.choice = choice;
            this.maker = maker;
        }

        static Shortcut published(String pkg, String name, String id) {
            return new Shortcut(name, GestureChoice.shortcutId(pkg, name, id), null);
        }

        static Shortcut made(String name, String maker) {
            return new Shortcut(name, null, maker);
        }
    }

    static final class App {
        final String pkg;
        final String name;
        final List<Shortcut> shortcuts = new ArrayList<>();

        App(String pkg, String name) {
            this.pkg = pkg;
            this.name = name;
        }
    }

    /** One row: an app with the number of its shortcuts, or, with a {@code shortcut}, one of them. */
    record Row(App app, Shortcut shortcut, int count, boolean open) {
    }

    private final List<App> apps;
    private String open;
    private String query = "";

    /** @param open the package of the app that is open at first, null for none */
    ShortcutTree(List<App> apps, String open) {
        this.apps = apps;
        this.open = open;
    }

    void toggle(App app) {
        open = app.pkg.equals(open) ? null : app.pkg;
    }

    /** The package of the open app; null for none. */
    String open() {
        return open;
    }

    void search(String text) {
        query = text;
    }

    List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        for (App app : apps) {
            boolean named = AppSearch.matches(app.name, query);
            List<Shortcut> shown = named ? app.shortcuts : AppSearch.filter(app.shortcuts, shortcut -> shortcut.name, query);
            if (shown.isEmpty()) continue;
            boolean isOpen = !named || app.pkg.equals(open);
            rows.add(new Row(app, null, shown.size(), isOpen));
            if (isOpen) for (Shortcut shortcut : shown) rows.add(new Row(app, shortcut, 0, false));
        }
        return rows;
    }
}

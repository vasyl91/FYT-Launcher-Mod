package com.android.launcher66;

import android.content.SharedPreferences;

import com.android.launcher66.settings.Keys;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Drawer folders are independent of workspace item ids and of the tab membership rules. */
public final class DrawerFolders {
    public enum Order { ALPHABETICAL, FIRST, LAST }

    public static final class Entry {
        public final int id;
        public int tab;
        public boolean enabled = true;
        public boolean keepInTab;
        public String name = "";
        public final Set<String> packages = new LinkedHashSet<>();

        private Entry(int id) {
            this.id = id;
        }

        public void rename(String value) {
            String clean = DrawerTabs.cleanName(value);
            name = clean == null ? "" : clean;
        }

        void reorderVisible(List<String> visible) {
            Set<String> shown = new LinkedHashSet<>(visible);
            List<String> order = new ArrayList<>();
            int next = 0;
            for (String pkg : packages) {
                order.add(shown.contains(pkg) ? visible.get(next++) : pkg);
            }
            select(order);
        }

        public void select(Collection<String> apps) {
            packages.clear();
            packages.addAll(apps);
        }
    }

    private final LinkedHashMap<Integer, Entry> folders = new LinkedHashMap<>();
    private int nextId = 1;
    public Order order = Order.ALPHABETICAL;

    public Entry add() {
        Entry entry = new Entry(nextId++);
        folders.put(entry.id, entry);
        return entry;
    }

    public Entry get(int id) {
        return folders.get(id);
    }

    public void remove(int id) {
        folders.remove(id);
    }

    public List<Entry> inTab(int tab) {
        List<Entry> result = new ArrayList<>();
        for (Entry entry : folders.values()) {
            if (entry.tab == tab) result.add(entry);
        }
        return result;
    }

    /** Only enabled folders in this tab can hide standalone icons. Editing a folder releases its own claim. */
    Set<String> exclusivePackages(int tab, int editing) {
        Set<String> result = new LinkedHashSet<>();
        for (Entry entry : folders.values()) {
            if (entry.tab == tab && entry.id != editing && entry.enabled && !entry.keepInTab) {
                result.addAll(entry.packages);
            }
        }
        return result;
    }

    /** Keep folder ids stable across edits, including deletion of the last folder. */
    public String serialize() {
        StringBuilder out = new StringBuilder("v1\t").append(nextId).append('\t').append(order.name());
        for (Entry entry : folders.values()) {
            out.append(entry.keepInTab ? "\nshared\t" : "\nf\t").append(entry.id).append('\t').append(entry.tab)
                    .append('\t').append(entry.enabled ? 1 : 0).append('\t').append(DrawerTabs.enc(entry.name));
            for (String pkg : entry.packages) out.append('\t').append(DrawerTabs.enc(pkg));
        }
        return out.toString();
    }

    static DrawerFolders parse(String stored, DrawerTabs tabs) {
        DrawerFolders result = new DrawerFolders();
        if (stored == null || stored.isEmpty()) return result;
        List<Integer> ids = tabs.ids();
        for (String line : stored.split("\n")) {
            String[] fields = line.split("\t", -1);
            try {
                if ("v1".equals(fields[0]) && fields.length >= 3) {
                    result.nextId = Math.max(result.nextId, Integer.parseInt(fields[1]));
                    result.order = Order.valueOf(fields[2]);
                } else if (("f".equals(fields[0]) || "shared".equals(fields[0])) && fields.length >= 5) {
                    int id = Integer.parseInt(fields[1]);
                    if (id <= 0 || result.get(id) != null) continue;
                    Entry entry = new Entry(id);
                    int tab = Integer.parseInt(fields[2]);
                    entry.tab = ids.contains(tab) ? tab : DrawerTabs.MAIN;
                    entry.keepInTab = "shared".equals(fields[0]);
                    entry.enabled = "1".equals(fields[3]);
                    entry.rename(DrawerTabs.dec(fields[4]));
                    for (int i = 5; i < fields.length; i++) {
                        String pkg = DrawerTabs.dec(fields[i]);
                        if (!pkg.isEmpty()) entry.packages.add(pkg);
                    }
                    result.folders.put(id, entry);
                    result.nextId = Math.max(result.nextId, id + 1);
                }
            } catch (IllegalArgumentException ignored) {
                // A damaged record must not discard the other folders.
            }
        }
        return result;
    }

    public static DrawerFolders load(SharedPreferences prefs, DrawerTabs tabs) {
        return parse(CreatorPrefs.of(prefs).getString(Keys.DRAWER_FOLDERS, ""), tabs);
    }

    public void save(SharedPreferences prefs) {
        prefs.edit().putString(Keys.DRAWER_FOLDERS, serialize()).apply();
    }
}

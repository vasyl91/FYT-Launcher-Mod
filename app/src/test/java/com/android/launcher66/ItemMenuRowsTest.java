package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.Test;

class ItemMenuRowsTest {

    private static final String LAUNCHER = "com.android.launcher66";

    @Test
    void aFolderHasOnlyRemove() {
        assertEquals(Collections.singletonList(ItemMenuRows.Action.REMOVE),
                ItemMenuRows.actions(ItemMenuRows.Kind.FOLDER, null, LAUNCHER, false));
        assertEquals(Collections.singletonList(ItemMenuRows.Action.REMOVE),
                ItemMenuRows.actions(ItemMenuRows.Kind.FOLDER, "com.app", LAUNCHER, true));
    }

    @Test
    void anAppOrAWidgetHasRemoveThenAppInfo() {
        assertEquals(Arrays.asList(ItemMenuRows.Action.REMOVE, ItemMenuRows.Action.APP_INFO),
                ItemMenuRows.actions(ItemMenuRows.Kind.ICON, "com.app", LAUNCHER, false));
        assertEquals(Arrays.asList(ItemMenuRows.Action.REMOVE, ItemMenuRows.Action.APP_INFO),
                ItemMenuRows.actions(ItemMenuRows.Kind.WIDGET, "com.clock", LAUNCHER, false));
    }

    @Test
    void anAppWithWidgetsHasWidgetsBetweenRemoveAndAppInfo() {
        assertEquals(Arrays.asList(ItemMenuRows.Action.REMOVE, ItemMenuRows.Action.WIDGETS,
                ItemMenuRows.Action.APP_INFO), ItemMenuRows.actions(ItemMenuRows.Kind.ICON, "com.app", LAUNCHER, true));
        assertEquals(Arrays.asList(ItemMenuRows.Action.REMOVE, ItemMenuRows.Action.WIDGETS,
                ItemMenuRows.Action.APP_INFO),
                ItemMenuRows.actions(ItemMenuRows.Kind.WIDGET, "com.clock", LAUNCHER, true));
        // Never for the launcher itself, an unknown app or a folder
        assertEquals(Collections.singletonList(ItemMenuRows.Action.REMOVE),
                ItemMenuRows.actions(ItemMenuRows.Kind.ICON, LAUNCHER, LAUNCHER, true));
        assertEquals(Collections.singletonList(ItemMenuRows.Action.REMOVE),
                ItemMenuRows.actions(ItemMenuRows.Kind.ICON, null, LAUNCHER, true));
    }

    @Test
    void theNotificationsOnlyWithBothSwitchesAndOneTheBadgeCounts() {
        assertTrue(ItemMenuRows.showsNotifications(ItemMenuRows.Kind.ICON, true, true, 1));
        assertTrue(ItemMenuRows.showsNotifications(ItemMenuRows.Kind.WIDGET, true, true, 3));
        assertTrue(ItemMenuRows.showsNotifications(ItemMenuRows.Kind.FOLDER, true, true, 3), "a folder: the sum of its apps");
        assertFalse(ItemMenuRows.showsNotifications(ItemMenuRows.Kind.FOLDER, true, true, 0));
        assertFalse(ItemMenuRows.showsNotifications(ItemMenuRows.Kind.FOLDER, false, true, 3), "not without the badges");
        assertFalse(ItemMenuRows.showsNotifications(ItemMenuRows.Kind.ICON, false, true, 3), "not without the badges");
        assertFalse(ItemMenuRows.showsNotifications(ItemMenuRows.Kind.ICON, true, false, 3));
        assertFalse(ItemMenuRows.showsNotifications(ItemMenuRows.Kind.ICON, true, true, 0));
        assertEquals(2, ItemMenuRows.PREVIEWS);
    }

    @Test
    void anUnknownAppOrTheLauncherHasNoAppInfo() {
        assertEquals(Collections.singletonList(ItemMenuRows.Action.REMOVE),
                ItemMenuRows.actions(ItemMenuRows.Kind.ICON, null, LAUNCHER, false));
        assertEquals(Collections.singletonList(ItemMenuRows.Action.REMOVE),
                ItemMenuRows.actions(ItemMenuRows.Kind.ICON, "", LAUNCHER, false));
        assertEquals(Collections.singletonList(ItemMenuRows.Action.REMOVE),
                ItemMenuRows.actions(ItemMenuRows.Kind.WIDGET, LAUNCHER, LAUNCHER, false));
        assertTrue(ItemMenuRows.ownApp("com.app", LAUNCHER));
        assertFalse(ItemMenuRows.ownApp(LAUNCHER, LAUNCHER));
    }

    /** An app's menu on the home screen, in the drawer and on both bars takes the actions of "Popup menu". */
    @Test
    void appsOfTheHomeTheDrawerAndTheBarsTakeThePopupActions() {
        // A bar's app is an ICON with its package (ItemMenu.showForBar)
        assertTrue(ItemMenuRows.takesPopupActions(ItemMenuRows.Kind.ICON, "com.app"));
        assertTrue(ItemMenuRows.takesPopupActions(ItemMenuRows.Kind.ICON_DRAWER, "com.app"));
        assertFalse(ItemMenuRows.takesPopupActions(ItemMenuRows.Kind.ICON, null), "an app that is not known");
        assertFalse(ItemMenuRows.takesPopupActions(ItemMenuRows.Kind.WIDGET, "com.clock"));
        assertFalse(ItemMenuRows.takesPopupActions(ItemMenuRows.Kind.FOLDER, "com.app"));
    }

    /** The home's list of "Popup menu": Uninstall after the first row, the others at the end, in their order. */
    @Test
    void theHomesListAddsWhatIsCheckedUnderHome() {
        java.util.Map<String, Object> stored = new java.util.HashMap<>();
        stored.put(PopupAction.UNINSTALL.key(false), true);
        stored.put(PopupAction.STORE.key(false), true);
        stored.put(PopupAction.SAVE.key(true), true);   // the drawer's: not the home's
        java.util.List<ItemMenuRows.Action> bar = ItemMenuRows.actions(ItemMenuRows.Kind.ICON, "com.app", LAUNCHER, false);
        PopupAction.configure(bar, new MapPrefs(stored), false);
        assertEquals(Arrays.asList(ItemMenuRows.Action.REMOVE, ItemMenuRows.Action.UNINSTALL,
                ItemMenuRows.Action.APP_INFO, ItemMenuRows.Action.STORE), bar);
    }

    /** Stored preferences in a map, for reading only. */
    private static final class MapPrefs implements android.content.SharedPreferences {
        private final java.util.Map<String, Object> stored;

        MapPrefs(java.util.Map<String, Object> stored) {
            this.stored = stored;
        }

        @Override public java.util.Map<String, ?> getAll() { return stored; }
        @Override public String getString(String k, String d) { return (String) stored.getOrDefault(k, d); }
        @SuppressWarnings("unchecked")
        @Override public java.util.Set<String> getStringSet(String k, java.util.Set<String> d) {
            return (java.util.Set<String>) stored.getOrDefault(k, d);
        }
        @Override public int getInt(String k, int d) { return (Integer) stored.getOrDefault(k, d); }
        @Override public long getLong(String k, long d) { return (Long) stored.getOrDefault(k, d); }
        @Override public float getFloat(String k, float d) { return (Float) stored.getOrDefault(k, d); }
        @Override public boolean getBoolean(String k, boolean d) { return (Boolean) stored.getOrDefault(k, d); }
        @Override public boolean contains(String k) { return stored.containsKey(k); }
        @Override public Editor edit() { throw new UnsupportedOperationException(); }
        @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) { }
        @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) { }
    }
}

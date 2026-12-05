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
}

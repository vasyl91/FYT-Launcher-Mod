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
                ItemMenuRows.actions(ItemMenuRows.Kind.FOLDER, null, LAUNCHER));
        assertEquals(Collections.singletonList(ItemMenuRows.Action.REMOVE),
                ItemMenuRows.actions(ItemMenuRows.Kind.FOLDER, "com.app", LAUNCHER));
    }

    @Test
    void anAppOrAWidgetHasRemoveThenAppInfo() {
        assertEquals(Arrays.asList(ItemMenuRows.Action.REMOVE, ItemMenuRows.Action.APP_INFO),
                ItemMenuRows.actions(ItemMenuRows.Kind.ICON, "com.app", LAUNCHER));
        assertEquals(Arrays.asList(ItemMenuRows.Action.REMOVE, ItemMenuRows.Action.APP_INFO),
                ItemMenuRows.actions(ItemMenuRows.Kind.WIDGET, "com.clock", LAUNCHER));
    }

    @Test
    void anUnknownAppOrTheLauncherHasNoAppInfo() {
        assertEquals(Collections.singletonList(ItemMenuRows.Action.REMOVE),
                ItemMenuRows.actions(ItemMenuRows.Kind.ICON, null, LAUNCHER));
        assertEquals(Collections.singletonList(ItemMenuRows.Action.REMOVE),
                ItemMenuRows.actions(ItemMenuRows.Kind.ICON, "", LAUNCHER));
        assertEquals(Collections.singletonList(ItemMenuRows.Action.REMOVE),
                ItemMenuRows.actions(ItemMenuRows.Kind.WIDGET, LAUNCHER, LAUNCHER));
        assertTrue(ItemMenuRows.ownApp("com.app", LAUNCHER));
        assertFalse(ItemMenuRows.ownApp(LAUNCHER, LAUNCHER));
    }
}

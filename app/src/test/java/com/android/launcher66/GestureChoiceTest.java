package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

class GestureChoiceTest {

    private static GestureChoice again(GestureChoice choice) {
        GestureChoice read = GestureChoice.parse(choice.store());
        assertEquals(choice, read, choice.store());
        assertEquals(choice.hashCode(), read.hashCode());
        return read;
    }

    @Test
    void theStoredValuesStayWhatTheyAre() {
        assertEquals("action:none", GestureChoice.NONE.store());
        assertEquals("action:app_drawer", GestureChoice.action(GestureAction.APP_DRAWER).store());
        assertEquals("action:notifications:haptic",
                GestureChoice.action(GestureAction.NOTIFICATIONS).withHaptic(true).store());
        assertEquals("action:jump_to_page:4", GestureChoice.action(GestureAction.JUMP_TO_PAGE).withPage(4).store());
        assertEquals("app:com.example/com.example.Main", GestureChoice.app("com.example/com.example.Main").store());
        assertEquals("shortcut:id:com.example:New+chat%3A+Ola:id%3A7",
                GestureChoice.shortcutId("com.example", "New chat: Ola", "id:7").store());
    }

    @Test
    void everyChoiceIsReadBackAsItWasStored() {
        for (GestureAction action : GestureAction.values()) {
            GestureChoice choice = again(GestureChoice.action(action));
            assertTrue(choice.is(action));
            assertNull(choice.packageName());
            assertFalse(choice.shortcut());
            again(choice.withHaptic(true));
        }
        assertEquals(12, again(GestureChoice.action(GestureAction.JUMP_TO_PAGE).withPage(12)).page);
        GestureChoice app = again(GestureChoice.app("com.example/.Main"));
        assertEquals("com.example", app.packageName());
        assertFalse(app.none(), "an app is a choice of its own, not the action None");
        // A shortcut's intent and name may hold anything the format itself uses
        String intent = "#Intent;action=android.intent.action.VIEW;S.text=a%3Ab+c;end";
        GestureChoice shortcut = again(GestureChoice.shortcutIntent("com.example", "Żółć: 100% + 中文", intent));
        assertEquals("com.example", shortcut.packageName());
        assertEquals("Żółć: 100% + 中文", shortcut.name);
        assertEquals(intent, shortcut.target);
        assertTrue(shortcut.shortcut());
        again(GestureChoice.shortcutId("com.example", "", "x"));
    }

    @Test
    void aValueThatCannotBeReadIsNone() {
        for (String stored : new String[] {null, "", "none", "app:", "action:", "action:later_version", "shortcut:id:a:b",
                "shortcut:id::name:id", "shortcut:intent:com.example:name:", "shortcut:id:a:%zz:b", "shortcut:other:a:b:c"}) {
            GestureChoice choice = GestureChoice.parse(stored);
            assertTrue(choice.none(), String.valueOf(stored));
            assertSame(GestureChoice.NONE, choice, String.valueOf(stored));
        }
    }

    @Test
    void anOptionBelongsToItsActionOnly() {
        GestureChoice drawer = GestureChoice.action(GestureAction.APP_DRAWER);
        assertSame(drawer, drawer.withHaptic(true));
        assertSame(drawer, drawer.withPage(3));
        assertFalse(GestureChoice.parse("action:app_drawer:haptic:3").haptic);
        assertEquals(0, GestureChoice.parse("action:app_drawer:haptic:3").page);
        GestureChoice jump = GestureChoice.action(GestureAction.JUMP_TO_PAGE);
        assertEquals(1, jump.page, "the first page until one is chosen");
        assertEquals(1, GestureChoice.parse("action:jump_to_page:zero").page);
        assertSame(jump, jump.withPage(0));
        assertFalse(GestureChoice.action(GestureAction.QUICK_SETTINGS).withHaptic(true).withHaptic(false).haptic);
    }

    @Test
    void theLogDoesNotRepeatAShortcutsIntent() {
        String text = GestureChoice.shortcutIntent("com.example", "Ola", "tel:123").toString();
        assertEquals("shortcut of com.example", text);
    }

    @Test
    void everyKeyAndEveryIdIsItsOwn() {
        Set<String> keys = new HashSet<>();
        for (GestureInput input : GestureInput.values()) {
            assertTrue(keys.add(input.key), input.key);
            assertSame(input, GestureInput.of(input.key));
        }
        assertNull(GestureInput.of("swipe_up_app_drawer"));
        Set<String> ids = new HashSet<>();
        for (GestureAction action : GestureAction.values()) {
            assertTrue(ids.add(action.id), action.id);
            assertSame(action, GestureAction.of(action.id));
        }
    }
}

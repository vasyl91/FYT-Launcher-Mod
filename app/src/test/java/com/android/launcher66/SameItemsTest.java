package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The app drawer's list is built again only when what it shows changed (round 32: less work before the drawer slides
 * in): the same apps in the same order with the same icons and titles are the same list; an app's info is compared as
 * the very object, its title and the colour as values.
 */
class SameItemsTest {

    private static final class Info {
    }

    @Test
    void theSameObjectsAndEqualValuesAreTheSameList() {
        Info a = new Info();
        Info b = new Info();
        List<Object> before = Arrays.asList(a, "Alpha", b, "Beta", 0xffffffff);
        List<Object> now = Arrays.asList(a, new String("Alpha"), b, new StringBuilder("Beta").toString(),
                Integer.valueOf(0xffffffff));
        assertTrue(SameItems.of(before, now));
    }

    @Test
    void anotherObjectEqualOrNotIsAnotherList() {
        Info a = new Info();
        assertFalse(SameItems.of(Arrays.asList(a, "Alpha"), Arrays.asList(new Info(), "Alpha")));
        assertFalse(SameItems.of(Arrays.asList(a, "Alpha"), Arrays.asList(a, "Alpha 2")), "a title changed");
        assertFalse(SameItems.of(Arrays.asList(a, 1), Arrays.asList(a, 2)), "the colour changed");
    }

    @Test
    void theOrderAndTheLengthCount() {
        Info a = new Info();
        Info b = new Info();
        assertFalse(SameItems.of(Arrays.asList(a, b), Arrays.asList(b, a)));
        assertFalse(SameItems.of(Arrays.asList(a, b), Collections.singletonList(a)));
        assertFalse(SameItems.of(new ArrayList<>(), null));
        assertTrue(SameItems.of(new ArrayList<>(), new ArrayList<>()));
    }

    @Test
    void aValueIsNotTheSameAsAnotherTypeWithTheSameText() {
        assertFalse(SameItems.of(Collections.singletonList(1), Collections.singletonList(1L)));
        assertFalse(SameItems.of(Collections.singletonList("1"), Collections.singletonList(1)));
    }
}

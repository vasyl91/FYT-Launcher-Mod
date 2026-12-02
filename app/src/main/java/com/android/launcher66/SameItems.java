package com.android.launcher66;

import java.util.List;

/**
 * Whether a list a view was given is the one it shows already, so that the view need not be built again: the same
 * objects in the same order (the very same object, not an equal one, as an app's info is changed in place), values such
 * as a title or a colour compared by what they are. Pure Java, so that it has a test.
 */
final class SameItems {

    private SameItems() {
    }

    /** Whether {@code now} holds what {@code before} holds, item by item. */
    static boolean of(List<?> before, List<?> now) {
        if (before == null || now == null || before.size() != now.size()) {
            return false;
        }
        for (int i = 0; i < now.size(); i++) {
            if (!same(before.get(i), now.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean same(Object a, Object b) {
        if (a == b) {
            return true;
        }
        // A value made again (a title's String, a boxed colour) is the same when it is equal
        return (a instanceof CharSequence || a instanceof Number || a instanceof Boolean)
                && a.getClass() == b.getClass() && a.toString().equals(b.toString());
    }
}

package com.android.launcher66;

import java.util.ArrayList;
import java.util.List;

/**
 * What a tap on an app's row of the widget list changes (WidgetsListView.toggle), without anything of Android, so that
 * it has a test.
 *
 * <p>The rules (the owner on the A55, 2026-12-02: "opening an app moves it to the top of the screen; it should keep its
 * place"):
 * <ul>
 *   <li>The row that was tapped stays where it is on the screen: the list is scrolled so that its top is where it was
 *       before the tap, whether an app above it closes (its content leaves) or not. Nothing else moves the list.</li>
 *   <li>Only what changes is told to the list ({@link #changes}): the content of the app that closes is removed, the
 *       content of the app that opens is inserted under its row, and the two rows are bound again (their arrows). A
 *       change of the whole list bound every item again, the open content too, whose cells were built anew and lost
 *       their previews.</li>
 * </ul>
 * The list's positions: a row for every app (a "group"), and the open app's content right under its row.
 */
final class ListToggle {

    /** One change of the list's items, in the order RecyclerView is told them. */
    static final class Change {
        static final int REMOVED = 0;
        static final int INSERTED = 1;
        static final int CHANGED = 2;

        final int kind;
        final int position;

        Change(int kind, int position) {
            this.kind = kind;
            this.position = position;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Change && ((Change) o).kind == kind && ((Change) o).position == position;
        }

        @Override
        public int hashCode() {
            return kind * 31 + position;
        }

        @Override
        public String toString() {
            return (kind == REMOVED ? "removed " : kind == INSERTED ? "inserted " : "changed ") + position;
        }
    }

    private ListToggle() {
    }

    /** The position of a group's row while {@code openGroup} is open (-1: none): one lower under the open content. */
    static int rowPosition(int group, int openGroup) {
        return openGroup >= 0 && openGroup < group ? group + 1 : group;
    }

    /** The group open after a tap on {@code tapped}'s row: it opens, unless it was the one open, which closes. */
    static int openAfter(int tapped, int openGroup) {
        return tapped == openGroup ? -1 : tapped;
    }

    /**
     * The changes from the list with {@code oldOpen} open to the one with {@code newOpen} open (-1: none), each told in
     * the positions of the list as the changes before it left it.
     */
    static List<Change> changes(int oldOpen, int newOpen) {
        List<Change> changes = new ArrayList<>();
        if (oldOpen == newOpen) {
            return changes;
        }
        if (oldOpen >= 0) {
            changes.add(new Change(Change.REMOVED, oldOpen + 1));
            changes.add(new Change(Change.CHANGED, oldOpen));
        }
        if (newOpen >= 0) {
            changes.add(new Change(Change.CHANGED, newOpen));
            changes.add(new Change(Change.INSERTED, newOpen + 1));
        }
        return changes;
    }
}

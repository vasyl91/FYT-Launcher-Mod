package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

/** The rows of the apps' shortcuts: one app open at a time, and what the search shows. */
class ShortcutTreeTest {

    private ShortcutTree.App drive;
    private ShortcutTree.App maps;
    private ShortcutTree tree;

    @BeforeEach void apps() {
        drive = new ShortcutTree.App("p.drive", "Drive");
        drive.shortcuts.add(ShortcutTree.Shortcut.published("p.drive", "Scan", "scan"));
        drive.shortcuts.add(ShortcutTree.Shortcut.published("p.drive", "Upload", "upload"));
        maps = new ShortcutTree.App("p.maps", "Maps");
        maps.shortcuts.add(ShortcutTree.Shortcut.made("Directions", "p.maps/p.maps.Create"));
        maps.shortcuts.add(ShortcutTree.Shortcut.published("p.maps", "Drive home", "home"));
        tree = new ShortcutTree(List.of(drive, maps), null);
    }

    /** "Drive 2" for an app, with "+" while it is open, "- Scan" for a shortcut. */
    private List<String> rows() {
        return tree.rows().stream().map(row -> row.shortcut() == null
                ? row.app().name + " " + row.count() + (row.open() ? "+" : "") : "- " + row.shortcut().name)
                .collect(Collectors.toList());
    }

    @Test void oneAppIsOpenAtATime() {
        assertEquals(List.of("Drive 2", "Maps 2"), rows());
        tree.toggle(drive);
        assertEquals(List.of("Drive 2+", "- Scan", "- Upload", "Maps 2"), rows());
        tree.toggle(maps);
        assertEquals(List.of("Drive 2", "Maps 2+", "- Directions", "- Drive home"), rows());
        tree.toggle(maps);
        assertEquals(List.of("Drive 2", "Maps 2"), rows());
        assertNull(tree.open());
    }

    @Test void theAppOfTheCurrentChoiceIsOpenAtFirst() {
        tree = new ShortcutTree(List.of(drive, maps), "p.maps");
        assertEquals(List.of("Drive 2", "Maps 2+", "- Directions", "- Drive home"), rows());
    }

    @Test void theSearchFindsAppsByTheirNameAndShortcutsByTheirs() {
        tree.search("drive");
        assertEquals(List.of("Drive 2", "Maps 1+", "- Drive home"), rows());
        tree.search("SCÁN");
        assertEquals(List.of("Drive 1+", "- Scan"), rows());
        tree.search("nothing like that");
        assertEquals(List.of(), rows());
        tree.search(" ");
        assertEquals(List.of("Drive 2", "Maps 2"), rows());
    }

    @Test void aPublishedShortcutIsAChoiceAndAMadeOneHasItsMaker() {
        assertEquals("shortcut:id:p.drive:Scan:scan", drive.shortcuts.get(0).choice.store());
        assertNull(drive.shortcuts.get(0).maker);
        assertEquals("p.maps/p.maps.Create", maps.shortcuts.get(0).maker);
        assertNull(maps.shortcuts.get(0).choice);
    }
}

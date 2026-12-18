package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class DrawerFoldersTest {
    @Test void unnamedAndDisabledSurviveEditsAndDeletionOfTheAssignedTab() {
        DrawerTabs tabs = new DrawerTabs();
        int other = tabs.add("Other", false);
        DrawerFolders folders = new DrawerFolders();
        DrawerFolders.Entry empty = folders.add();
        empty.rename("   ");
        DrawerFolders.Entry music = folders.add();
        music.tab = other;
        music.rename("  A + B\t🎶  ");
        music.enabled = false;
        music.packages.add("music");
        folders.order = DrawerFolders.Order.LAST;
        String stored = folders.serialize();
        DrawerFolders loaded = DrawerFolders.parse(stored, tabs);
        assertEquals(stored, loaded.serialize());
        assertEquals("", loaded.get(empty.id).name);
        assertTrue(loaded.get(empty.id).packages.isEmpty());
        assertEquals("A + B\t🎶", loaded.inTab(other).get(0).name);
        assertFalse(loaded.get(music.id).enabled);
        tabs.delete(other);
        loaded = DrawerFolders.parse(stored, tabs);
        assertEquals(2, loaded.inTab(DrawerTabs.MAIN).size());
        assertEquals(Collections.singleton("music"), loaded.get(music.id).packages);
        loaded.remove(music.id);
        assertTrue(DrawerFolders.parse(loaded.serialize(), tabs).add().id > music.id);
    }

    @Test void releaseAndSharingAreLocalAndNeverRewriteOtherSelections() {
        DrawerTabs tabs = new DrawerTabs();
        int other = tabs.add("Work", false);
        tabs.setPackages(other, Collections.singleton("a"));
        List<DrawerAppList.App> apps = Arrays.asList(new DrawerAppList.App("a", "Alpha"),
                new DrawerAppList.App("b", "Beta"));
        DrawerFolders folders = new DrawerFolders();
        DrawerFolders.Entry first = folders.add(), second = folders.add();
        first.tab = second.tab = other;
        first.packages.add("a");
        assertFalse(first.keepInTab);
        assertTrue(DrawerAppList.forDrawerFolder(tabs, apps, second.packages, folders, other, second.id).rows().isEmpty());
        assertEquals(2, DrawerAppList.forDrawerFolder(tabs, apps, new LinkedHashSet<>(), folders, 0, 0).rows().size());
        tabs.setRepeat(DrawerTabs.Repeat.EXCEPT_MAIN);
        assertEquals("b", DrawerAppList.forDrawerFolder(tabs, apps, new LinkedHashSet<>(), folders, 0, 0).rows().get(0).pkg);
        tabs.setKeepInMain(other, true);
        assertEquals(2, DrawerAppList.forDrawerFolder(tabs, apps, new LinkedHashSet<>(), folders, 0, 0).rows().size());
        first.keepInTab = true;
        assertTrue(DrawerFolders.parse(folders.serialize(), tabs).get(first.id).keepInTab);
        DrawerAppList picker = DrawerAppList.forDrawerFolder(tabs, apps, second.packages, folders, other, second.id);
        assertEquals(1, picker.rows().size());
        picker.toggle("a");
        first.keepInTab = false;
        tabs.setPackages(other, Collections.emptySet());
        picker = DrawerAppList.forDrawerFolder(tabs, apps, second.packages, folders, other, second.id);
        assertTrue(picker.isChecked(picker.rows().get(0).pkg));
        picker.toggle("a");
        assertTrue(second.packages.isEmpty());
        assertEquals(Collections.singleton("a"), first.packages);
        tabs.setPackages(other, Collections.singleton("a"));
        first.enabled = false;
        assertEquals(1, DrawerAppList.forDrawerFolder(tabs, apps, second.packages, folders, other, second.id).rows().size());
        assertTrue(folders.exclusivePackages(other, 0).isEmpty());
    }

    @Test void reorderPreservesHiddenAndUnavailablePackages() {
        DrawerFolders folders = new DrawerFolders();
        DrawerFolders.Entry entry = folders.add();
        entry.select(Arrays.asList("a", "unavailable", "b", "c"));
        entry.reorderVisible(Arrays.asList("c", "a", "b"));
        assertEquals(Arrays.asList("c", "unavailable", "a", "b"),
                new java.util.ArrayList<>(DrawerFolders.parse(folders.serialize(), new DrawerTabs()).get(entry.id).packages));
    }

    @Test void homePickerIsIndependentOfTabsAndKeepsHiddenSelectionsWhileFiltering() {
        DrawerTabs tabs = new DrawerTabs();
        tabs.setRepeat(DrawerTabs.Repeat.NONE);
        tabs.setPackages(tabs.add("Other", false), Collections.singleton("a"));
        tabs.setHidden(Collections.singleton("h"));
        List<DrawerAppList.App> apps = Arrays.asList(new DrawerAppList.App("a", "Łódź"),
                new DrawerAppList.App("h", "Hidden"), new DrawerAppList.App("b", "7 Days"));
        Set<String> selected = new LinkedHashSet<>(Collections.singleton("h"));
        DrawerAppList list = DrawerAppList.forFolder(tabs, apps, selected);
        assertEquals(2, list.rows().size());
        assertEquals("L", list.search("lodz").get(0).letter());
        assertEquals("#", list.search("7").get(0).letter());
        list.toggle("a");
        list.setShowHidden(true);
        assertTrue(list.isChecked("h"));
        assertTrue(list.isChecked("a"));
        assertTrue(tabs.isHidden("h"));
        assertEquals(Collections.singleton("a"), tabs.packagesOf(1));
    }
}

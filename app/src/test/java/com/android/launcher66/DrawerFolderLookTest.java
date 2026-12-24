package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.settings.Keys;

import org.junit.jupiter.api.Test;

import java.util.Map;

/** The arithmetic and the keys of the look of the drawer's folders (DrawerFolderLook). */
class DrawerFolderLookTest {

    @Test void onlyALargerNameNeedsMoreRoom() {
        assertEquals(0, DrawerFolderLook.extraRoom(20, 20, 4));
        assertEquals(0, DrawerFolderLook.extraRoom(20, 12, 4));
        assertEquals(0, DrawerFolderLook.extraRoom(20, 0, 4), "no name of the folders");
        assertEquals(15, DrawerFolderLook.extraRoom(20, 35, 4));
        assertEquals(39, DrawerFolderLook.extraRoom(0, 35, 4), "the icons have no names and no space for them");
        assertEquals(0, DrawerFolderLook.extraRoom(0, 0, 4));
    }

    @Test void theUsualFolderKeepsItsFourPlaces() {
        FolderLook usual = FolderLook.with(FolderLook.DEFAULT_SHAPE, FolderPreviewLayout.GRID_4);
        assertTrue(DrawerFolderLook.usual(usual));
        assertEquals(0f, DrawerFolderLook.inset(usual));
        FolderPreviewLayout.Place[] places = DrawerFolderLook.places(usual, 9);
        assertEquals(4, places.length);
        // 18 % from the edge, 51 % for the second one, 31 % large
        assertEquals(0.18f, places[0].x() - places[0].size() / 2, 0.001f);
        assertEquals(0.51f, places[3].y() - places[3].size() / 2, 0.001f);
        assertEquals(0.31f, places[1].size(), 0.001f);
        assertEquals(3, DrawerFolderLook.places(usual, 3).length);
        assertFalse(DrawerFolderLook.usual(FolderLook.with("Round", FolderPreviewLayout.GRID_4)));
        assertFalse(DrawerFolderLook.usual(FolderLook.with(FolderLook.DEFAULT_SHAPE, FolderPreviewLayout.STACK)));
    }

    @Test void itsKeysAreItsOwnAndTheCreators() {
        for (String key : new String[] {DrawerFolderLook.SHAPE, DrawerFolderLook.LAYOUT, DrawerFolderLook.LABEL,
                DrawerFolderLook.TEXT_SIZE, DrawerFolderLook.TEXT_PERCENT, DrawerFolderLook.TEXT_COLOR}) {
            assertTrue(DrawerFolderLook.owns(key), key);
            assertFalse(FolderLook.owns(key), key);
            assertTrue(CreatorKeys.contains(key), key);
        }
        assertFalse(DrawerFolderLook.owns(Keys.DRAWER_FOLDERS));
        assertFalse(DrawerFolderLook.stored(Map.of(Keys.DRAWER_FOLDERS, "", Keys.DRAWER_FOLDER_GRID, true)));
        assertTrue(DrawerFolderLook.stored(Map.of(DrawerFolderLook.LABEL, false)));
    }
}

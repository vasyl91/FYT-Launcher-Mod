package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

class FolderGridTest {

    // the home screen's grid of a landscape unit: 10 columns, 6 rows

    @Test
    void theOwnGridGrowsNearlySquareFromTheOneThatIsThere() {
        // a folder that was 1 x 1 gets its icons one after another
        assertArrayEquals(new int[] {1, 1}, FolderGrid.own(1, 1, 1, 10, 6));
        assertArrayEquals(new int[] {2, 1}, FolderGrid.own(2, 1, 1, 10, 6));
        assertArrayEquals(new int[] {2, 2}, FolderGrid.own(3, 2, 1, 10, 6));
        assertArrayEquals(new int[] {3, 2}, FolderGrid.own(5, 2, 2, 10, 6));
        assertArrayEquals(new int[] {3, 3}, FolderGrid.own(9, 3, 2, 10, 6));
    }

    @Test
    void theOwnGridStopsAtTheHomeScreensColumnsAndRows() {
        int[] grid = FolderGrid.own(40, 6, 6, 10, 6);
        assertArrayEquals(new int[] {7, 6}, grid);
        assertArrayEquals(new int[] {10, 6}, FolderGrid.own(60, 10, 6, 10, 6));
        // more icons than room: the grid is the largest there is
        assertArrayEquals(new int[] {10, 6}, FolderGrid.own(99, 10, 6, 10, 6));
    }

    @Test
    void theOwnGridShrinksWhenIconsLeave() {
        assertArrayEquals(new int[] {2, 2}, FolderGrid.own(4, 4, 4, 10, 6));
        assertArrayEquals(new int[] {1, 1}, FolderGrid.own(1, 3, 3, 10, 6));
    }

    @Test
    void theHomeGridSizesTheFolderAsItsOwnGridDoes() {
        // the size and the order of filling are those of own(), not the whole width of the screen
        assertArrayEquals(new int[] {1, 1}, FolderGrid.followGrid(1, 1, 1, 10, 6));
        assertArrayEquals(new int[] {2, 1}, FolderGrid.followGrid(2, 1, 1, 10, 6));
        assertArrayEquals(new int[] {2, 2}, FolderGrid.followGrid(3, 2, 1, 10, 6));
        assertArrayEquals(new int[] {3, 2}, FolderGrid.followGrid(5, 2, 2, 10, 6));
        assertArrayEquals(new int[] {3, 3}, FolderGrid.followGrid(9, 3, 2, 10, 6));
        assertArrayEquals(FolderGrid.own(40, 6, 6, 10, 6), FolderGrid.followGrid(40, 6, 6, 10, 6));
    }

    @Test
    void theHomeGridShrinksWhenIconsLeave() {
        assertArrayEquals(new int[] {2, 2}, FolderGrid.followGrid(4, 4, 4, 10, 6));
        assertArrayEquals(new int[] {1, 1}, FolderGrid.followGrid(1, 3, 3, 10, 6));
    }

    @Test
    void theHomeGridStopsAtTheHomeScreensColumnsAndRows() {
        // landscape: 10 columns, 6 rows
        assertArrayEquals(new int[] {10, 6}, FolderGrid.followGrid(99, 10, 6, 10, 6));
        // portrait: 6 columns, 10 rows
        assertArrayEquals(new int[] {3, 3}, FolderGrid.followGrid(7, 3, 2, 6, 10));
        // a small home screen: the folder never gets larger than it
        assertArrayEquals(new int[] {4, 4}, FolderGrid.followGrid(40, 4, 4, 4, 4));
    }

    @Test
    void aBrokenHomeGridIsOneCellAtLeast() {
        assertArrayEquals(new int[] {1, 1}, FolderGrid.followGrid(5, 1, 1, 0, 0));
    }
}

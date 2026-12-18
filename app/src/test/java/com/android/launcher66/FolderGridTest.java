package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FolderGridTest {

    private static int[] followGrid(int count, int minimum, int cell, int maxX, int maxY) {
        return FolderGrid.followGrid(count, FolderGrid.firstColumns(minimum, cell, maxX), maxX, maxY);
    }

    @Test
    void onlyStrictlyLargerSideGapsAddOneColumn() {
        assertFalse(FolderGrid.needsExtraColumn(20, 6, 6, 17));
        assertFalse(FolderGrid.needsExtraColumn(20, 6, 6, 16));
        assertTrue(FolderGrid.needsExtraColumn(20, 6, 6, 15));
        assertFalse(FolderGrid.needsExtraColumn(21, 6, 6, 16));
        assertFalse(FolderGrid.needsExtraColumn(20, 8, 6, 16));
        int start = FolderGrid.firstColumns(180, 80, 10) + 1;
        assertArrayEquals(new int[] {3, 1}, FolderGrid.followGrid(3, start, 10, 6));
        assertArrayEquals(new int[] {3, 2}, FolderGrid.followGrid(4, start, 10, 6));
        assertArrayEquals(new int[] {3, 3}, FolderGrid.followGrid(9, start, 10, 6));
        assertArrayEquals(new int[] {4, 3}, FolderGrid.followGrid(10, start, 10, 6));
    }

    // the home screen's grid of a landscape unit: 10 columns, 6 rows

    @Test
    void theOwnGridGrowsNearlySquareFromTheOneThatIsThere() {
        // a folder that was 1 x 1 gets its icons one after another
        assertArrayEquals(new int[] {1, 1}, FolderGrid.own(1, 1, 1, 10, 6));
        assertArrayEquals(new int[] {2, 1}, FolderGrid.own(2, 1, 1, 10, 6));
        assertArrayEquals(new int[] {3, 1}, FolderGrid.own(3, 2, 1, 10, 6));
        assertArrayEquals(new int[] {3, 2}, FolderGrid.own(5, 2, 2, 10, 6));
        assertArrayEquals(new int[] {3, 3}, FolderGrid.own(9, 3, 2, 10, 6));
    }

    @Test
    void fourthIconStartsTheSecondRowAndTenthStartsTheFourthColumn() {
        assertArrayEquals(new int[] {3, 2}, FolderGrid.own(4, 3, 1, 10, 6));
        assertArrayEquals(new int[] {3, 3}, FolderGrid.own(7, 3, 2, 10, 6));
        assertArrayEquals(new int[] {4, 3}, FolderGrid.own(10, 3, 3, 10, 6));
        assertArrayEquals(new int[] {2, 2}, FolderGrid.own(3, 2, 1, 2, 6));
        assertArrayEquals(new int[] {4, 1}, FolderGrid.own(4, 3, 1, 6, 1));
    }

    @Test
    void switchingToANarrowerGridHonoursTheNewColumnLimit() {
        assertArrayEquals(new int[] {3, 5}, followGrid(14, 180, 36, 3, 6));
        assertArrayEquals(new int[] {4, 4}, FolderGrid.own(14, 3, 5, 6, 4));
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
        assertArrayEquals(new int[] {3, 2}, FolderGrid.own(4, 4, 4, 10, 6));
        assertArrayEquals(new int[] {1, 1}, FolderGrid.own(1, 3, 3, 10, 6));
    }

    @Test
    void followGridCountsOnlyFullCellsInTheMinimumContentWidth() {
        assertArrayEquals(new int[] {2, 2}, followGrid(3, 180, 80, 10, 6));
        assertArrayEquals(new int[] {3, 1}, followGrid(3, 180, 60, 10, 6));
        assertArrayEquals(new int[] {3, 2}, followGrid(4, 180, 46, 10, 6));
        assertArrayEquals(new int[] {4, 1}, followGrid(4, 180, 45, 10, 6));
        assertArrayEquals(new int[] {4, 1}, followGrid(4, 506, 126, 10, 6));
        assertArrayEquals(new int[] {3, 2}, followGrid(4, 506, 127, 10, 6));
    }

    @Test
    void followGridFillsTheInitialSquareThenGrowsToTheNextOne() {
        assertArrayEquals(new int[] {1, 1}, followGrid(1, 180, 45, 10, 6));
        assertArrayEquals(new int[] {4, 2}, followGrid(5, 180, 45, 10, 6));
        assertArrayEquals(new int[] {4, 4}, followGrid(16, 180, 45, 10, 6));
        assertArrayEquals(new int[] {5, 4}, followGrid(17, 180, 45, 10, 6));
        assertArrayEquals(new int[] {3, 2}, followGrid(5, 180, 80, 10, 6));
        assertArrayEquals(new int[] {1, 1}, followGrid(1, 180, 200, 10, 6));
        assertArrayEquals(new int[] {2, 1}, followGrid(2, 180, 200, 10, 6));
    }

    @Test
    void theHomeGridStopsAtTheHomeScreensColumnsAndRows() {
        // landscape: 10 columns, 6 rows
        assertArrayEquals(new int[] {10, 6}, followGrid(99, 180, 80, 10, 6));
        // portrait: 6 columns, 10 rows
        assertArrayEquals(new int[] {3, 3}, followGrid(7, 180, 60, 6, 10));
        // a small home screen: the folder never gets larger than it
        assertArrayEquals(new int[] {4, 4}, followGrid(40, 180, 30, 4, 4));
        assertArrayEquals(new int[] {3, 2}, followGrid(4, 180, 30, 3, 6));
    }

    @Test
    void aBrokenHomeGridIsOneCellAtLeast() {
        assertArrayEquals(new int[] {1, 1}, followGrid(5, 180, 0, 0, 0));
    }
}

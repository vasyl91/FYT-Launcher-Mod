package com.android.launcher66;

/**
 * Home and drawer folders fill the first row, then grow to a square before adding a column.
 * Empty trailing cells and rows do not take space.
 */
final class FolderGrid {

    private FolderGrid() {
    }

    /**
     * The folder's own grid for {@code count} icons, from the grid it has now; at most {@code maxX} columns and
     * {@code maxY} rows. Returns {columns, rows}.
     */
    static int[] own(int count, int countX, int countY, int maxX, int maxY) {
        return arrange(count, countX, countY, maxX, maxY, 3);
    }

    /** Count whole screen cells inside the narrowest folder, excluding its side padding. */
    static int firstColumns(int minWidthPx, int cellWidthPx, int maxX) {
        int fit = cellWidthPx > 0 ? Math.max(1, minWidthPx / cellWidthPx) : 1;
        return Math.min(fit, Math.max(1, maxX));
    }

    /** Compare the centred original row only, even when the previous layout was wider. */
    static boolean needsExtraColumn(int spareWidth, int left, int right, int top) {
        int spare = Math.max(0, spareWidth);
        return Math.min(left + spare / 2, right + spare - spare / 2) > top;
    }

    static int[] followGrid(int count, int start, int maxX, int maxY) {
        return arrange(count, 0, 0, Math.max(1, maxX), Math.max(1, maxY), start);
    }

    private static int[] arrange(int count, int countX, int countY, int maxX, int maxY, int start) {
        // The user may have switched grids since the folder was last opened.
        countX = Math.min(countX, maxX);
        countY = Math.min(countY, maxY);
        // Fill the first row before starting a second, even when shrinking a larger folder.
        int firstRow = Math.min(Math.max(1, count), Math.min(start, maxX));
        if (firstRow > 0 && count <= firstRow * Math.min(firstRow, maxY)) {
            return new int[] {firstRow, Math.max(1, (count + firstRow - 1) / firstRow)};
        }
        boolean done = false;
        while (!done) {
            int oldCountX = countX;
            int oldCountY = countY;
            if (countX * countY < count) {
                // Current grid is too small, expand it
                if ((countX <= countY || countY == maxY) && countX < maxX) {
                    countX++;
                } else if (countY < maxY) {
                    countY++;
                }
                if (countY == 0) {
                    countY++;
                }
            } else if ((countY - 1) * countX >= count && countY >= countX) {
                countY = Math.max(0, countY - 1);
            } else if ((countX - 1) * countY >= count) {
                countX = Math.max(0, countX - 1);
            }
            done = countX == oldCountX && countY == oldCountY;
        }
        return new int[] {countX, countY};
    }
}

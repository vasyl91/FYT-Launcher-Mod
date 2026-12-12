package com.android.launcher66;

import static org.junit.Assert.*;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class HalfGridTest {
    private CellLayout page() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        ReflectionHelpers.setField(launcher, "mDragController", new DragController(launcher));
        CellLayout page = new CellLayout(launcher);
        page.setGridSize(4, 3);
        page.setCellDimensions(100, 80);
        page.setPadding(10, 4, 0, 0);
        return page;
    }

    @Test public void previewSnapsOnEitherAxisAndKeepsTheWholeWidgetOnScreen() {
        CellLayout page = page();
        assertEquals(new Rect(0, 0, 2, 2), page.snappedSlot(60, 44, 1, 1, null));
        assertEquals(new Rect(1, 0, 3, 2), page.snappedSlot(110, 44, 1, 1, null));
        assertEquals(new Rect(1, 1, 3, 3), page.snappedSlot(110, 84, 1, 1, null));
        assertEquals(new Rect(2, 1, 4, 3), page.snappedSlot(160, 84, 1, 1, null));
        assertEquals(new Rect(1, 1, 5, 5), page.snappedSlot(160, 124, 2, 2, null));
        assertEquals(new Rect(4, 2, 8, 6), page.snappedSlot(900, 600, 2, 2, null));
        assertEquals(new Rect(0, 0, 8, 6), page.snappedSlot(-80, -90, 4, 3, null));
        assertNull(page.snappedSlot(50, 50, 5, 1, null));
    }

    @Test public void neighbouringHalfSlotsCanTouchButCannotIntersect() {
        CellLayout page = page();
        View first = new View(page.getContext());
        CellLayout.LayoutParams lp = new CellLayout.LayoutParams(0, 0, 1, 1);
        lp.halfCell = HalfGrid.X;
        page.addViewToCellLayout(first, -1, 1, lp, true);
        assertNull(page.snappedSlot(160, 44, 1, 1, null));
        assertNotNull(page.snappedSlot(160, 44, 1, 1, first));
        assertEquals(new Rect(3, 0, 5, 2), page.snappedSlot(210, 44, 1, 1, null));
        View next = new View(page.getContext());
        CellLayout.LayoutParams adjacent = new CellLayout.LayoutParams(1, 0, 1, 1);
        adjacent.halfCell = HalfGrid.X;
        page.addViewToCellLayout(next, -1, 2, adjacent, true);
        page.removeView(first);
        assertTrue(page.isOccupied(1, 0));
        assertFalse(page.isOccupied(0, 0));
    }

    @Test public void movingThePointerWithinASlotKeepsTheDragPictureStillUntilTheNextHalfStep() {
        CellLayout page = page();
        Launcher launcher = (Launcher) page.getContext();
        DragLayer layer = new DragLayer(launcher, null);
        launcher.mDragLayer = layer;
        Workspace workspace = new Workspace(launcher, null);
        workspace.disableLayoutTransitions();
        layer.addView(workspace);
        workspace.addView(page);
        workspace.setCurrentPage(0);
        DropTarget.DragObject drag = new DropTarget.DragObject();
        drag.dragInfo = new ShortcutInfo();
        Bitmap icon = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888);
        drag.dragView = new DragView(launcher, icon, 10, 10, 0, 0, 20, 20, 1);
        drag.xOffset = 10 + launcher.getResources().getDimensionPixelSize(R.dimen.dragViewOffsetX);
        drag.yOffset = 10 + launcher.getResources().getDimensionPixelSize(R.dimen.dragViewOffsetY);
        drag.y = 84;
        for (int x : new int[]{102, 117, 153}) {
            drag.x = x;
            drag.dragView.move(x, drag.y);
            workspace.onDragOver(drag);
            boolean next = x == 153;
            assertEquals(new Rect(next ? 2 : 1, 1, next ? 4 : 3, 3), page.previewSlot());
            assertEquals(next ? 150f : 100f, drag.dragView.getTranslationX(), 0.01f);
            assertEquals(74f, drag.dragView.getTranslationY(), 0.01f);
        }
        workspace.setCurrentDropLayout(null);
        assertNull(page.previewSlot());
    }

    @Test public void shiftedFolderCanBeTargetedFromEitherSideOfTheOldGridLine() {
        CellLayout page = page();
        View folder = new View(page.getContext());
        folder.setTag(new FolderInfo());
        CellLayout.LayoutParams lp = new CellLayout.LayoutParams(0, 0, 1, 1);
        lp.halfCell = HalfGrid.X | HalfGrid.Y;
        page.addViewToCellLayout(folder, -1, 1, lp, true);
        for (int delta : new int[]{-1, 1}) {
            int[] cell = {1, 1};
            assertEquals(Math.sqrt(2), page.folderTargetDistance(110 + delta, 84 + delta, cell), 0.01);
            assertArrayEquals(new int[]{0, 0}, cell);
        }
    }

    @Test public void persistedHalvesAndLegacyIntegersLayOutWithTheSameCellSize() {
        try (SQLiteDatabase db = SQLiteDatabase.create(null)) {
            db.execSQL("CREATE TABLE items (cellX INTEGER, cellY INTEGER)");
            db.execSQL("INSERT INTO items VALUES (1, 2)");
            ItemInfo item = new ItemInfo();
            item.container = LauncherSettings.Favorites.CONTAINER_DESKTOP;
            item.halfCell = HalfGrid.X | HalfGrid.Y;
            ContentValues values = new ContentValues();
            item.updateValuesWithCoordinates(values, 1, 2);
            db.insertOrThrow("items", null, values);
            try (Cursor rows = db.rawQuery("SELECT cellX, cellY FROM items ORDER BY rowid", null)) {
                for (int half : new int[]{0, HalfGrid.X | HalfGrid.Y}) {
                    assertTrue(rows.moveToNext());
                    item.readCoordinates(rows, 0, 1);
                    assertEquals(half, item.halfCell);
                    CellLayout.LayoutParams lp = new CellLayout.LayoutParams(item.cellX, item.cellY, 2, 1);
                    lp.rowPadding = false;
                    lp.halfCell = item.halfCell;
                    lp.setup(101, 81, 2, 2, false, 5);
                    assertEquals(103 + (half == 0 ? 0 : 52), lp.x);
                    assertEquals(166 + (half == 0 ? 0 : 42), lp.y);
                    assertEquals(204, lp.width);
                    assertEquals(81, lp.height);
                }
            }
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void markersFollowCornersAndOnlyPaintOriginalIntersections() {
        Bitmap image = Bitmap.createBitmap(420, 400, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        HalfGrid grid = new HalfGrid(2);
        grid.draw(canvas, new Rect(6, 6, 12, 10), 10, 10, 40, 40, 9, 9);
        assertEquals(255, Color.alpha(image.getPixel(130, 130)));
        assertEquals(153, Color.alpha(image.getPixel(90, 130)));
        assertEquals(77, Color.alpha(image.getPixel(50, 130)));
        assertEquals(255, Color.alpha(image.getPixel(170, 130)));
        assertEquals(0, Color.alpha(image.getPixel(90, 90)));
        image.eraseColor(Color.TRANSPARENT);
        grid.draw(canvas, new Rect(7, 7, 13, 11), 10, 10, 40, 40, 9, 9);
        assertEquals(0, Color.alpha(image.getPixel(150, 150)));
        assertEquals(153, Color.alpha(image.getPixel(130, 130)));
        assertEquals(77, Color.alpha(image.getPixel(90, 130)));
    }
}

package com.android.launcher66;

import static org.junit.Assert.assertEquals;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.view.MotionEvent;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class DrawerIconDragTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Test public void fittedIconStaysUnderTouchWhileOnlyTheOutlineSnaps() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        DragController controller = new DragController(launcher);
        ReflectionHelpers.setField(launcher, "mDragController", controller);
        DragLayer layer = launcher.mDragLayer = new DragLayer(launcher, null);
        layer.layout(0, 0, 800, 480);
        controller.setScrollView(layer);
        Workspace workspace = launcher.mWorkspace = new Workspace(launcher, null);
        ReflectionHelpers.setField(workspace, "mDragController", controller);
        workspace.disableLayoutTransitions();
        layer.addView(workspace);
        CellLayout page = new CellLayout(launcher);
        page.setGridSize(8, 5);
        page.setCellDimensions(100, 80);
        page.setPadding(10, 4, 0, 0);
        workspace.addView(page);
        workspace.setCurrentPage(workspace.indexOfChild(page));

        AppsCustomizePagedView drawer = new AppsCustomizePagedView(launcher, null);
        PagedViewIcon icon = new PagedViewIcon(launcher);
        FastBitmapDrawable picture = new FastBitmapDrawable(Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888));
        picture.setBounds(0, 0, 48, 48);
        icon.setCompoundDrawables(null, picture, null, null);
        icon.setTag(new AppInfo());
        icon.layout(0, 0, 120, 110);
        MotionEvent down = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 612, 276, 0);
        controller.onInterceptTouchEvent(down);
        down.recycle();
        workspace.beginDragShared(icon, drawer, 1f);
        DragView view = controller.getDragView();
        assertEquals(new Rect(1, 1, 49, 49), view.getDragRegion());
        assertEquals(612f, view.getTranslationX() + 25, 0.01f);
        assertEquals(276f, view.getTranslationY() + 25, 0.01f);

        DropTarget.DragObject drag = ReflectionHelpers.getField(controller, "mDragObject");
        assertEquals(24, drag.xOffset);
        assertEquals(24, drag.yOffset);
        assertEquals(page, workspace.getCurrentDropLayout());
        for (int x : new int[]{317, 302, 257, 117}) {
            MotionEvent move = MotionEvent.obtain(0, 500, MotionEvent.ACTION_MOVE, x, 87, 0);
            controller.onTouchEvent(move);
            move.recycle();
            drag.x = x;
            drag.y = 87;
            workspace.onDragOver(drag);
            assertEquals(x, view.getTranslationX() + 25, 0.01f);
            assertEquals(87f, view.getTranslationY() + 25, 0.01f);
            int left = x >= 300 ? 5 : x >= 250 ? 4 : 1;
            Rect expected = new Rect(left, 1, left + 2, 3);
            assertEquals("pointer x=" + x, expected, page.previewSlot());
        }
    }
}

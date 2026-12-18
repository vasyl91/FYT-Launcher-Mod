package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.android.launcher66.settings.Keys;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class,
        shadows = {LauncherStrictMode.Screens.class, IconThemesTest.TestPack.class})
public class FolderHomeIconTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static class Preview extends FolderIcon {
        int redraws;
        Preview(Launcher launcher) { super(launcher); }
        @Override public void invalidate() {
            super.invalidate();
            redraws++;
        }
    }

    @Test public void closedFolderRedrawsAndKeepsTheHomePackFilterOnEveryLayer() throws Exception {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        ReflectionHelpers.setField(launcher, "mDragController", new DragController(launcher));
        HomePrefs prefs = HomePrefs.of(launcher);
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).apply();
        IconTarget.HOME.select(prefs, launcher.getPackageName(), true);
        IconTarget.DRAWER.select(prefs, "", false);
        IconThemes.invalidate(launcher.getPackageName());
        Preview preview = new Preview(launcher);
        ImageView background = new ImageView(launcher);
        background.setLayoutParams(new LinearLayout.LayoutParams(100, 100));
        ReflectionHelpers.setField(preview, "mPreviewBackground", background);
        Folder folder = new Folder(launcher, null);
        folder.setFolderIcon(preview);
        ReflectionHelpers.setField(preview, "mFolder", folder);
        folder.mContent = new CellLayout(launcher);
        folder.mContent.setGridSize(2, 1);
        for (int i = 0; i < 2; i++) {
            AppInfo app = new AppInfo();
            app.title = "Example";
            app.intent = new Intent().setClassName("example.app", "example.app.Main");
            if (i == 0) app.iconBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
            ShortcutInfo info = app.makeShortcut();
            assertSame(app.iconBitmap, info.cachedIcon());
            info.cellX = i;
            info.cellY = 0;
            assertTrue(folder.createAndAddShortcut(info));
            ((BubbleTextView) folder.getItemAt(i)).setFitIconPx(62);
        }
        folder.mItemsInvalidated = true;
        int before = preview.redraws;
        IconThemesTest.drainIconLoader();
        assertTrue("closed preview needs a redraw after loading", preview.redraws > before);
        Canvas canvas = new Canvas(Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888));
        for (int i = 0; i < 2; i++) {
            BubbleTextView item = (BubbleTextView) folder.getItemAt(i);
            DrawableWrapper pending = (DrawableWrapper) item.getCompoundDrawables()[1];
            Drawable themed = pending.getDrawable();
            ColorFilter tint = themed.getColorFilter();
            assertNotNull(tint);
            preview.dispatchDraw(canvas);
            preview.dispatchDraw(canvas);
            assertSame(tint, themed.getColorFilter());
            assertEquals(new Rect(0, 0, 62, 62), themed.getBounds());
        }
    }
}

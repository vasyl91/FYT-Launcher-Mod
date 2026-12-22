package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Looper;
import android.view.View;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w800dp-h480dp-land-mdpi",
        shadows = LauncherStrictMode.Screens.class)
public class DrawerFolderCopyTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private Launcher home;
    private SharedPreferences prefs;
    private DrawerFolderItem item;
    private CellLayout page;
    private final AtomicLong ids = new AtomicLong(100);

    @Before public void setup() {
        home = Robolectric.buildActivity(Launcher.class).get();
        prefs = home.mPrefs = HomePrefs.of(home);
        prefs.edit().clear().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true).apply();
        LauncherAppState.setApplicationContext(home);
        LauncherAppState state = LauncherAppState.getInstance();
        state.initDynamicGrid(home, 800, 480, 800, 480, 800, 480);
        ReflectionHelpers.setField(home, "mModel", state.getModel());
        Utilities.setIconSize(40);
        DragController controller = new DragController(home);
        ReflectionHelpers.setField(home, "mDragController", controller);
        home.mDragLayer = new DragLayer(home, null);
        home.mDragLayer.setup(home, controller);
        home.mDragLayer.setId(R.id.drag_layer);
        controller.setScrollView(home.mDragLayer);
        home.setContentView(home.mDragLayer);
        Workspace workspace = home.mWorkspace = new Workspace(home, null);
        ReflectionHelpers.setField(workspace, "mDragController", controller);
        controller.setDragScoller(workspace);
        workspace.disableLayoutTransitions();
        workspace.insertNewWorkspaceScreen(17);
        page = workspace.getScreenWithId(17);
        workspace.setCurrentPage(workspace.indexOfChild(page));

        DrawerFolders folders = new DrawerFolders();
        DrawerFolders.Entry entry = folders.add();
        entry.rename("Travel");
        List<AppInfo> installed = new ArrayList<>();
        List<String> packages = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            AppInfo app = new AppInfo();
            app.title = "App " + i;
            app.componentName = new ComponentName("test.member" + i, "Main");
            app.intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(app.componentName);
            app.itemType = LauncherSettings.Favorites.ITEM_TYPE_APPLICATION;
            app.iconBitmap = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888);
            installed.add(app);
            packages.add(app.getPackageName());
        }
        Collections.reverse(packages);
        entry.select(packages);
        item = (DrawerFolderItem) DrawerFolderItem.merge(Collections.emptyList(), installed,
                new DrawerTabs(), folders, DrawerTabs.MAIN).get(0);
    }

    private <T> T worker(Callable<T> code) throws Exception {
        FutureTask<T> task = new FutureTask<>(code);
        LauncherModel.runOnWorkerThread(task);
        return task.get(12, TimeUnit.SECONDS);
    }

    @After public void close() throws Exception {
        worker(() -> {
            java.lang.ref.WeakReference<LauncherProvider> ref =
                    ReflectionHelpers.getStaticField(LauncherAppState.class, "sLauncherProvider");
            LauncherProvider provider = ref == null ? null : ref.get();
            if (provider != null) {
                android.database.sqlite.SQLiteOpenHelper db = ReflectionHelpers.getField(provider, "mOpenHelper");
                db.close();
            }
            return null;
        });
    }

    private void restyle(AppInfo app) throws Exception {
        ShortcutRestyle.applyToDrawer(home, app.componentName);
        FutureTask<Void> done = new FutureTask<>(() -> null);
        ShortcutEditor.later(done);
        done.get(10, TimeUnit.SECONDS);
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static android.graphics.drawable.LayerDrawable preview(PagedViewIcon view) {
        return (android.graphics.drawable.LayerDrawable) view.getCompoundDrawables()[1];
    }

    @Test public void editingAnExclusiveMemberRefreshesPagedAndVerticalPreviewsAndReset() throws Exception {
        home.mAppsCustomizeTabHost = new AppsCustomizeTabHost(home, null);
        PagedViewIcon paged = new PagedViewIcon(home);
        paged.applyFromApplicationInfo(item, true, null);
        home.mAppsCustomizeTabHost.addView(paged);
        AppsVerticalView vertical = new AppsVerticalView(home);
        home.mAppsCustomizeTabHost.addView(vertical);
        vertical.setApps(List.of(item));
        vertical.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY));
        vertical.layout(0, 0, 640, 320);
        PagedViewIcon other = (PagedViewIcon) vertical.list().getChildAt(0);
        assertNotNull(other);
        PagedViewIcon unrelated = new PagedViewIcon(home);
        unrelated.applyFromApplicationInfo(item.members.get(6), true, null);
        home.mAppsCustomizeTabHost.addView(unrelated);
        Drawable untouched = unrelated.getCompoundDrawables()[1];
        Drawable original = preview(paged), originalVertical = preview(other);
        original.setBounds(0, 0, 62, 62);
        restyle(item.members.get(4)); // Outside the first four
        assertSame(original, preview(paged));
        assertSame(originalVertical, preview(other));

        AppInfo member = item.members.get(2);
        String key = ShortcutEditor.key(member.componentName);
        String name = LegacyIcons.savedName("drawer-preview", false);
        File file = new File(home.getFilesDir(), name);
        worker(() -> {
            try (FileOutputStream stream = new FileOutputStream(file)) {
                member.iconBitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
            }
            return null;
        });
        prefs.edit().putString(key + "mode", name).putString(key + "label", "Renamed").apply();
        FolderInfo independent = copy();
        restyle(member);
        Drawable edited = preview(paged), editedVertical = preview(other);
        assertNotSame(original, edited);
        assertNotSame(originalVertical, editedVertical);
        assertTrue(preview(paged).getDrawable(3) instanceof android.graphics.drawable.BitmapDrawable);
        assertTrue(preview(other).getDrawable(3) instanceof android.graphics.drawable.BitmapDrawable);
        assertEquals(62, edited.getBounds().width());
        assertEquals("Travel", paged.getText().toString());
        assertEquals("Travel", other.getText().toString());
        prefs.edit().remove(key + "mode").remove(key + "label").apply();
        restyle(member);
        assertNotSame(edited, preview(paged));
        assertNotSame(editedVertical, preview(other));
        assertSame(member.iconBitmap, ((FastBitmapDrawable) preview(paged).getDrawable(3)).getBitmap());
        assertSame(member.iconBitmap, ((FastBitmapDrawable) preview(other).getDrawable(3)).getBitmap());
        assertSame(untouched, unrelated.getCompoundDrawables()[1]);
        assertEquals("Renamed", ShortcutEditor.label(home, independent.contents.get(2)));
        assertEquals(name, prefs.getString("shortcut_style_" + independent.contents.get(2).id + "_mode", null));
    }

    @Test public void previewSkipsMissingBitmapsAndDoesNotPaintARecycledView() throws Exception {
        item.members.get(0).iconBitmap = null;
        assertTrue(ShortcutRestyle.showsApp(item, item.members.get(4).componentName));
        assertFalse(ShortcutRestyle.showsApp(item, item.members.get(0).componentName));
        home.mAppsCustomizeTabHost = new AppsCustomizeTabHost(home, null);
        PagedViewIcon recycled = new PagedViewIcon(home);
        recycled.applyFromApplicationInfo(item, true, null);
        home.mAppsCustomizeTabHost.addView(recycled);
        ShortcutRestyle.applyToDrawer(home, item.members.get(4).componentName);
        recycled.applyFromApplicationInfo(item.members.get(5), true, null);
        Drawable replacement = recycled.getCompoundDrawables()[1];
        restyle(item.members.get(4));
        assertSame(replacement, recycled.getCompoundDrawables()[1]);
    }

    private FolderInfo copy() {
        return DrawerFolderCopy.create(home, item, ids::incrementAndGet);
    }

    private FolderIcon icon(FolderInfo folder) {
        return FolderIcon.fromXml(R.layout.folder_icon, home, page, folder, null);
    }

    @Test public void separateNamesIntentsIdsOrderAndHomeOverridesSurviveChangesOnEitherSide() {
        AppInfo first = item.members.get(0);
        String drawer = ShortcutEditor.key(first.componentName);
        prefs.edit().putString(drawer + "label", "My app").putString(drawer + "mode", "original").apply();
        FolderInfo a = copy(), b = copy();
        assertNotEquals(a.id, b.id);
        assertEquals(7, a.contents.size());
        assertTrue(DrawerFolderCopy.followsHome(prefs, a.id));
        for (int i = 0; i < 7; i++) {
            ShortcutInfo child = a.contents.get(i);
            assertEquals(a.id, child.container);
            assertNotEquals(child.id, b.contents.get(i).id);
            assertEquals(item.members.get(i).componentName, child.intent.getComponent());
            assertNotSame(item.members.get(i).intent, child.intent);
            assertEquals(i, child.cellY);
        }
        item.folder.rename("Changed");
        prefs.edit().putString(drawer + "label", "Changed").remove(drawer + "mode").apply();
        assertEquals("Travel", a.title);
        assertEquals("My app", ShortcutEditor.label(home, a.contents.get(0)));
        assertEquals("original", prefs.getString("shortcut_style_102_mode", ""));
        assertFalse(prefs.contains("shortcut_style_103_mode"));
        ShortcutEditor.removeStyle(home, a.contents.get(0).id);
        a.setTitle("Work");
        a.contents.get(0).intent.setComponent(null);
        a.contents.remove(1);
        assertEquals(7, item.members.size());
        assertEquals("Changed", item.folder.name);
        assertEquals(first.componentName, first.intent.getComponent());
        assertEquals("My app", ShortcutEditor.label(home, b.contents.get(0)));
        assertEquals("Changed", ShortcutEditor.label(home, first));
        assertEquals("Travel", b.title);
    }

    @Test public void savedAdaptivePictureLivesUntilLastCopyResetsItsOwnStyle() throws Exception {
        String name = LegacyIcons.savedName("folder-copy", true);
        String from = ShortcutEditor.key(item.members.get(0).componentName);
        File file = new File(home.getFilesDir(), name);
        worker(() -> {
            try (FileOutputStream stream = new FileOutputStream(file)) {
                item.members.get(0).iconBitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
            }
            return null;
        });
        prefs.edit().putString(from + "mode", name).apply();
        FolderInfo a = copy(), b = copy();
        ReflectionHelpers.callStaticMethod(ShortcutEditor.class, "removeStyle",
                ReflectionHelpers.ClassParameter.from(android.content.Context.class, home),
                ReflectionHelpers.ClassParameter.from(String.class, from));
        ShortcutEditor.removeStyle(home, a.contents.get(0).id);
        assertTrue(afterImageWork(file));
        assertEquals(name, prefs.getString("shortcut_style_" + b.contents.get(0).id + "_mode", null));
        assertFalse(LegacyIcons.savedLegacy(name));
        ShortcutEditor.removeStyle(home, b.contents.get(0).id);
        assertFalse(afterImageWork(file));
    }

    private boolean afterImageWork(File file) throws Exception {
        FutureTask<Boolean> result = new FutureTask<>(file::exists);
        ShortcutEditor.later(result);
        return result.get(10, TimeUnit.SECONDS);
    }

    @Test @Config(shadows = {DrawerFoldersViewTest.Database.class, LauncherStrictMode.Screens.class})
    public void previewBuildsThreePicturesAndNoPanelUntilFirstOpen() {
        FolderInfo info = copy();
        Collections.reverse(info.contents);
        FolderIcon icon = icon(info);
        Drawable[] preview = ReflectionHelpers.getField(icon, "mClosedPreview");
        assertEquals(3, preview.length);
        int exact = View.MeasureSpec.makeMeasureSpec(96, View.MeasureSpec.EXACTLY);
        icon.measure(exact, exact);
        icon.layout(0, 0, 96, 96);
        icon.draw(new Canvas(Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)));
        assertFalse(icon.hasBoundContent());
        info.setTitle("New title");
        assertFalse(icon.hasBoundContent());
        Folder folder = icon.getFolder();
        assertNull(ReflectionHelpers.getField(icon, "mClosedPreview"));
        assertTrue(icon.hasBoundContent());
        assertSame(folder, icon.getFolder());
        assertEquals(7, folder.getItemCount());
        assertEquals(2, info.listeners.size());
        assertTrue((boolean) ReflectionHelpers.getField(folder, "mFollowApplied"));
        for (int i = 0; i < item.members.size(); i++) {
            ShortcutInfo shortcut = (ShortcutInfo) folder.getItemsInReadingOrder().get(i).getTag();
            assertEquals(item.members.get(i).componentName, shortcut.intent.getComponent());
        }
    }

    @Test @Config(shadows = {DrawerFoldersViewTest.Database.class, LauncherStrictMode.Screens.class})
    public void editBeforeFirstOpenUsesOriginalChildrenAndBindsOnlyOnce() {
        FolderInfo info = copy();
        FolderIcon icon = icon(info);
        ShortcutInfo removed = info.contents.get(1);
        info.remove(removed);
        assertTrue(icon.hasBoundContent());
        assertEquals(6, icon.getFolder().getItemCount());
        info.add(removed);
        assertEquals(7, icon.getFolder().getItemCount());
        assertEquals(7, info.contents.size());
        assertNull(info.prepareForEdit);
        info.unbind();
        assertTrue(info.listeners.isEmpty());
    }

    @Test public void closedFolderReleasesItsPendingEditOnUnbind() {
        FolderInfo info = copy();
        FolderIcon icon = icon(info);
        info.unbind();
        assertNull(info.prepareForEdit);
        assertFalse(icon.hasBoundContent());
        assertTrue(info.listeners.isEmpty());
    }

    @Test public void unavailableFolderHasNoCopyOrUninstallTarget() {
        assertFalse(DeleteDropTarget.willAcceptDrop(item));
        item.members.clear();
        assertFalse(item.canCopy());
        assertThrows(IllegalArgumentException.class, this::copy);
        assertFalse(home.mWorkspace.addExternalItemToScreen(item, page));
        assertEquals(0, page.getShortcutsAndWidgets().getChildCount());
        assertEquals(100, ids.get());
    }

    @Test public void longPressOnPageStartsCopyDragWithoutCreatingHomeItems() {
        checkDrag(false);
    }

    @Test public void verticalListAlsoStartsCopyDragWithoutCreatingHomeItems() {
        checkDrag(true);
    }

    private void checkDrag(boolean vertical) {
        home.mState = Launcher.State.APPS_CUSTOMIZE;
        DragController controller = home.getDragController();
        AppsCustomizePagedView drawer = new AppsCustomizePagedView(home, null);
        drawer.setup(home, controller);
        ReflectionHelpers.setField(home, "mAppsCustomizeContent", drawer);
        PagedViewIcon source = new PagedViewIcon(home);
        source.applyFromApplicationInfo(item, false, null);
        DragLayer layer = home.mDragLayer;
        layer.addView(source, new DragLayer.LayoutParams(100, 100));
        View decor = home.getWindow().getDecorView();
        home.getWindowManager().addView(decor, home.getWindow().getAttributes());
        try {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(32));
            layer.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY));
            layer.layout(0, 0, 800, 480);
            assertTrue(source.isAttachedToWindow());
            ReflectionHelpers.setField(ReflectionHelpers.getField(source, "mAttachInfo"), "mInTouchMode", true);
            android.view.MotionEvent down = android.view.MotionEvent.obtain(0, 0,
                    android.view.MotionEvent.ACTION_DOWN, 300, 240, 0);
            controller.onInterceptTouchEvent(down);
            down.recycle();
            if (vertical) {
                AppsCustomizeTabHost tabs = new AppsCustomizeTabHost(home, null);
                tabs.setId(R.id.apps_customize_pane);
                AppsVerticalView list = new AppsVerticalView(home);
                list.setId(R.id.apps_vertical);
                tabs.addView(list);
                layer.addView(tabs, new DragLayer.LayoutParams(800, 480));
                assertSame(list, ReflectionHelpers.callInstanceMethod(drawer, "vertical"));
                AppsVerticalView.Host host = ReflectionHelpers.getField(list, "mHost");
                assertTrue(host.onIconLongClick(source));
            } else {
                assertTrue(drawer.onLongClick(source));
            }
            assertTrue(controller.isDragging());
            DropTarget.DragObject drag = ReflectionHelpers.getField(controller, "mDragObject");
            assertSame(item, drag.dragInfo);
            assertSame(drawer, drag.dragSource);
            controller.cancelDrag();
            assertFalse(controller.isDragging());
            assertEquals(7, item.members.size());
            assertEquals(0, page.getShortcutsAndWidgets().getChildCount());
        } finally {
            home.getWindowManager().removeViewImmediate(decor);
        }
    }

    @Test @Config(shadows = {DrawerFoldersViewTest.Database.class, LauncherStrictMode.Screens.class})
    public void homeGridCellMeasurementIsReusedAndDifferentIconSizesDoNotCollide() {
        Folder folder = icon(copy()).getFolder();
        android.util.SparseArray<?> sizes = ReflectionHelpers.getField(home.folderCells, "sizes");
        int oldSize = sizes.size();
        assertTrue(oldSize > 0);
        Object measured = sizes.get(Utilities.sIconTextureWidth);
        assertNotNull(measured);
        icon(copy()).getFolder();
        assertSame(measured, sizes.get(Utilities.sIconTextureWidth));
        DeviceProfile grid = LauncherAppState.getInstance().getDynamicGrid().getDeviceProfile();
        int larger = Utilities.sIconTextureWidth + 18;
        int[] dimensions = ReflectionHelpers.callInstanceMethod(folder, "itemCellSize",
                ReflectionHelpers.ClassParameter.from(DeviceProfile.class, grid),
                ReflectionHelpers.ClassParameter.from(int.class, larger));
        assertEquals(larger + grid.edgeMarginPx * 3, dimensions[0]);
        assertNotSame(measured, sizes.get(larger));
        assertSame(measured, sizes.get(Utilities.sIconTextureWidth));
    }

    @Test @Config(shadows = {DrawerFoldersViewTest.Database.class, LauncherStrictMode.Screens.class})
    public void openingAndClosingSingleChildCopyPreservesTheFolderName() {
        item.members.subList(1, item.members.size()).clear();
        FolderInfo info = copy();
        FolderIcon icon = icon(info);
        Folder panel = icon.getFolder();
        assertEquals(1, panel.getItemCount());
        ReflectionHelpers.callInstanceMethod(panel, "onCloseComplete");
        assertFalse(panel.isDestroyed());
        assertEquals("Travel", info.title);
        assertSame(panel, icon.getFolder());
    }

    @Test public void conflictingRowRollsBackTheEntireFolder() throws Exception {
        FolderInfo info = copy();
        info.container = LauncherSettings.Favorites.CONTAINER_DESKTOP;
        info.screenId = 17;
        info.cellX = info.cellY = 0;
        android.content.ContentValues parent = new android.content.ContentValues();
        info.onAddToDatabase(parent);
        parent.put("_id", info.id);
        info.contents.get(6).id = info.contents.get(1).id;
        worker(() -> {
            Uri uri = LauncherSettings.Favorites.CONTENT_URI_NO_NOTIFICATION;
            assertThrows(RuntimeException.class, () -> DrawerFolderCopy.insert(home, parent, info.contents));
            try (Cursor rows = home.getContentResolver().query(uri, null, "_id=? OR container=?",
                    new String[] {"101", "101"}, null)) {
                assertNotNull(rows);
                assertEquals(0, rows.getCount());
            }
            return null;
        });
        DrawerFolderCopy.discard(home, info);
        assertFalse(DrawerFolderCopy.followsHome(prefs, info.id));
    }

    @Test public void workspaceDropPersistsParentAndAllMembersAndKeepsSource() throws Exception {
        Uri uri = LauncherSettings.Favorites.CONTENT_URI_NO_NOTIFICATION;
        worker(() -> {
            home.getContentResolver().getType(uri);
            return null;
        });
        assertTrue(home.mWorkspace.addExternalItemToScreen(item, page));
        FolderIcon icon = (FolderIcon) page.getShortcutsAndWidgets().getChildAt(0);
        assertFalse(icon.hasBoundContent());
        FolderInfo folder = icon.getFolderInfo();
        assertEquals(17, folder.screenId);
        ArrayList<ComponentName> unique = new ArrayList<>();
        home.mWorkspace.getUniqueIntents(page, unique, null, false);
        assertEquals(7, unique.size());
        assertFalse(icon.hasBoundContent());
        assertEquals(7, item.members.size());
        assertEquals(7, folder.contents.size());
        worker(() -> {
            assertSame(folder, LauncherModel.sBgFolders.get(folder.id));
            try (Cursor c = home.getContentResolver().query(uri, null, "_id=? OR container=?",
                    new String[] {Long.toString(folder.id), Long.toString(folder.id)}, "_id ASC")) {
                assertNotNull(c);
                assertEquals(8, c.getCount());
                assertTrue(c.moveToFirst());
                assertEquals("Travel", c.getString(c.getColumnIndexOrThrow("title")));
                assertEquals(17L, c.getLong(c.getColumnIndexOrThrow("screen")));
                for (int i = 0; i < item.members.size(); i++) {
                    assertTrue(c.moveToNext());
                    assertEquals(folder.id, c.getLong(c.getColumnIndexOrThrow("container")));
                    assertEquals(item.members.get(i).componentName,
                            Intent.parseUri(c.getString(c.getColumnIndexOrThrow("intent")), 0).getComponent());
                }
            }
            return null;
        });
    }
}

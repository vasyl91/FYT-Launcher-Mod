package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.PopupWindow;
import android.view.MotionEvent;
import org.robolectric.util.ReflectionHelpers;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.settings.DrawerAppsFragment;
import com.android.launcher66.settings.DrawerFoldersFragment;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.SettingsActivity;
import com.android.launcher66.settings.SettingsFragmentSecond;
import com.android.launcher66.settings.SettingsTextScale;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowDialog;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w2000dp-h1200dp-land-mdpi",
        shadows = LauncherStrictMode.Screens.class)
public class DrawerFoldersViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private SettingsActivity activity;
    private SharedPreferences prefs;
    private DrawerTabs tabs;

    private static AppInfo app(String title) {
        AppInfo app = new AppInfo();
        app.title = title;
        app.componentName = new ComponentName("p." + title, "Main");
        app.intent = new Intent(Intent.ACTION_MAIN).setComponent(app.componentName);
        return app;
    }

    @Before public void setup() {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).apply();
        tabs = new DrawerTabs();
        AllAppsList.data = new ArrayList<>(Arrays.asList(app("Alpha"), app("Apricot"), app("Zoo")));
    }

    @After public void clear() {
        AllAppsList.data = new ArrayList<>();
    }

    private org.robolectric.android.controller.ActivityController<SettingsActivity> controller;

    private void open() {
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        activity = controller.get();
        activity.getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new DrawerFoldersFragment()).commitNow();
        idle();
        assertEquals(activity.getString(R.string.drawer_folders),
                ((android.widget.TextView) activity.findViewById(R.id.drawer_settings_title)).getText());
    }

    private void idle() { shadowOf(Looper.getMainLooper()).idle(); }

    private View row(int listId, int position) {
        RecyclerView list = activity.findViewById(listId);
        RecyclerView.Adapter<RecyclerView.ViewHolder> adapter = list.getAdapter();
        RecyclerView.ViewHolder holder = adapter.onCreateViewHolder(list, adapter.getItemViewType(position));
        adapter.onBindViewHolder(holder, position);
        return holder.itemView;
    }

    private View folderRow(int position) { return row(R.id.drawer_tabs_list, position); }
    private View appRow(int position) { return row(R.id.drawer_apps_list, position); }
    private AlertDialog dialog() {
        idle();
        return (AlertDialog) ShadowDialog.getLatestDialog();
    }

    @Test public void placeholderAndEmptyFolderToggleAndConfirmedDelete() {
        open();
        assertFalse(folderRow(1).findViewById(R.id.tab_edit).isEnabled());
        folderRow(0).findViewById(R.id.drawer_tabs_add).performClick();
        assertEquals(View.VISIBLE, dialog().findViewById(R.id.drawer_tab_keep_row).getVisibility());
        assertFalse(((CheckBox) dialog().findViewById(R.id.drawer_tab_keep_check)).isChecked());
        dialog().findViewById(R.id.folder_ok).performClick();
        idle();
        View row = folderRow(1);
        assertEquals("<no name>", ((TextView) row.findViewById(R.id.tab_name)).getText().toString());
        CheckBox check = row.findViewById(R.id.folder_enabled);
        assertTrue(check.isChecked());
        check.performClick();
        assertFalse(DrawerFolders.load(prefs, tabs).get(1).enabled);
        assertTrue(row.getAlpha() < 1f);
        row.findViewById(R.id.tab_delete).performClick();
        assertNotNull(DrawerFolders.load(prefs, tabs).get(1));
        dialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        assertNull(DrawerFolders.load(prefs, tabs).get(1));
        assertFalse(folderRow(1).isEnabled());
    }

    @Test public void groupsFollowReorderedTabsAndMiscellaneousEditsOnlyDrawerSettings() {
        int work = tabs.add("Work", false);
        tabs.move(1, 0);
        DrawerTabsStore.save(prefs, tabs);
        DrawerFolders folders = new DrawerFolders();
        folders.add().rename("Personal");
        DrawerFolders.Entry other = folders.add();
        other.tab = work;
        other.rename("Tools");
        folders.save(prefs);
        open();
        View header = folderRow(0);
        TextView category = header.findViewById(R.id.drawer_tabs_header_title);
        assertEquals("Folders creator", category.getText());
        assertEquals(View.VISIBLE, category.getVisibility());
        assertEquals(View.VISIBLE, header.findViewById(R.id.drawer_tabs_add).getVisibility());
        TextView heading = folderRow(1).findViewById(R.id.drawer_tabs_header_title);
        assertEquals("Tab: Work", heading.getText());
        assertEquals(activity.getColor(R.color.white), heading.getCurrentTextColor());
        assertSame(android.graphics.Typeface.DEFAULT_BOLD, heading.getTypeface());
        assertEquals("Tools", ((TextView) folderRow(2).findViewById(R.id.tab_name)).getText());
        assertEquals("Personal", ((TextView) folderRow(4).findViewById(R.id.tab_name)).getText());
        folderRow(7).performClick();
        assertTrue(prefs.getBoolean(Keys.DRAWER_FOLDER_GRID, false));
        assertFalse(prefs.getBoolean(Keys.FOLDER_FOLLOW_GRID, false));
        folderRow(8).performClick();
        dialog().getListView().performItemClick(null, 2, 2);
        idle();
        assertEquals(DrawerFolders.Order.LAST, DrawerFolders.load(prefs, tabs).order);
        prefs.edit().putBoolean(Keys.USER_LAYOUT, false).apply();
        assertNull(DrawerFolders.load(prefs, tabs).get(other.id));
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).apply();
        assertEquals("Tools", DrawerFolders.load(prefs, tabs).get(other.id).name);
    }

    @Test public void draftKeepsNameTabAndCheckedAppsAndUsesSearchAndAccentHeaders() {
        int other = tabs.add("Work", false);
        tabs.setPackages(other, Arrays.asList("p.Alpha", "p.Apricot"));
        DrawerTabsStore.save(prefs, tabs);
        prefs.edit().putInt(ThemeAccent.KEY, 0xff33bb99).apply();
        open();
        folderRow(0).findViewById(R.id.drawer_tabs_add).performClick();
        AlertDialog editor = dialog();
        EditText name = editor.findViewById(R.id.drawer_tab_name);
        assertEquals(0xff33bb99, name.getBackgroundTintList().getDefaultColor());
        assertEquals(0x6633bb99, name.getHighlightColor());
        name.setText("Tools");
        editor.findViewById(R.id.drawer_tab_keep_row).performClick();
        int[] a = new int[2], b = new int[2], c = new int[2];
        View left = editor.findViewById(R.id.folder_select_apps);
        View middle = editor.findViewById(R.id.folder_select_tab);
        left.getLocationInWindow(a);
        middle.getLocationInWindow(b);
        editor.findViewById(R.id.folder_cancel).getLocationInWindow(c);
        assertEquals(b[0] - a[0] - left.getWidth(), c[0] - b[0] - middle.getWidth(), 1);
        middle.performClick();
        idle();
        android.widget.ListView choices = dialog().getListView();
        android.widget.CheckedTextView selected = (android.widget.CheckedTextView) choices.getChildAt(0);
        assertEquals(0xff33bb99, selected.getCheckMarkTintList()
                .getColorForState(new int[]{android.R.attr.state_checked}, 0));
        choices.performItemClick(null, 1, 1);
        editor.findViewById(R.id.folder_select_apps).performClick();
        idle();
        assertEquals(2, ((RecyclerView) activity.findViewById(R.id.drawer_apps_list)).getAdapter().getItemCount());
        TextView letter = appRow(0).findViewById(R.id.drawer_app_letter);
        assertEquals("A", letter.getText().toString());
        assertEquals(ThemeAccent.color(activity), letter.getCurrentTextColor());
        assertEquals(View.GONE, appRow(1).findViewById(R.id.drawer_app_letter).getVisibility());
        AppSearchBar search = activity.findViewById(R.id.drawer_apps_search);
        EditText query = ReflectionHelpers.getField(search, "mField");
        assertEquals(0x6633bb99, query.getHighlightColor());
        search.type("RIC");
        assertEquals("Apricot", ((TextView) appRow(0).findViewById(R.id.drawer_app_name)).getText().toString());
        appRow(0).performClick();
        activity.getOnBackPressedDispatcher().onBackPressed();
        idle();
        assertNull(DrawerFolders.load(prefs, tabs).get(1));
        editor = dialog();
        assertTrue(editor.isShowing());
        editor.findViewById(R.id.folder_ok).performClick();
        idle();
        DrawerFolders.Entry folder = DrawerFolders.load(prefs, tabs).get(1);
        assertEquals("Tools", folder.name);
        assertEquals(Collections.singleton("p.Apricot"), folder.packages);
        assertEquals(other, folder.tab);
        assertTrue(folder.keepInTab);
        assertEquals(tabs.packagesOf(other), DrawerTabsStore.load(prefs, null).packagesOf(other));
        assertEquals("Tab: Work", ((TextView) folderRow(1).findViewById(R.id.drawer_tabs_header_title)).getText().toString());
    }

    @Test public void rotationInPickerPreservesDraftSearchAndCancelDiscardsEverything() {
        open();
        folderRow(0).findViewById(R.id.drawer_tabs_add).performClick();
        AlertDialog editor = dialog();
        ((EditText) editor.findViewById(R.id.drawer_tab_name)).setText("Draft");
        editor.findViewById(R.id.folder_select_apps).performClick();
        idle();
        ((AppSearchBar) activity.findViewById(R.id.drawer_apps_search)).type("Zoo");
        appRow(0).performClick();
        RuntimeEnvironment.setQualifiers("w384dp-h832dp-port-450dpi");
        controller.recreate();
        activity = controller.get();
        idle();
        assertEquals("Zoo", ((AppSearchBar) activity.findViewById(R.id.drawer_apps_search)).query());
        assertTrue(((CheckBox) appRow(0).findViewById(R.id.drawer_app_check)).isChecked());
        activity.getOnBackPressedDispatcher().onBackPressed();
        editor = dialog();
        assertTrue(editor.isShowing());
        assertEquals("Draft", ((EditText) editor.findViewById(R.id.drawer_tab_name)).getText().toString());
        for (int id : new int[]{R.id.folder_select_apps, R.id.folder_select_tab, R.id.folder_cancel, R.id.folder_ok}) {
            android.graphics.Rect visible = new android.graphics.Rect();
            View button = editor.findViewById(id);
            assertTrue(button.getGlobalVisibleRect(visible));
            assertEquals(button.getWidth(), visible.width());
        }
        editor.findViewById(R.id.folder_cancel).performClick();
        idle();
        assertNull(DrawerFolders.load(prefs, tabs).get(1));
    }

    @Test public void openFolderPickerReturnsItsOwnSelectionWithoutWritingTabs() {
        Intent intent = DrawerAppsFragment.folderIntent(RuntimeEnvironment.getApplication(), 34, true,
                "Home", Collections.singleton("p.Alpha"));
        activity = Robolectric.buildActivity(SettingsActivity.class, intent).setup().get();
        idle();
        assertTrue(((CheckBox) appRow(0).findViewById(R.id.drawer_app_check)).isChecked());
        appRow(0).performClick();
        appRow(2).performClick();
        activity.getOnBackPressedDispatcher().onBackPressed();
        Intent result = shadowOf(activity).getResultIntent();
        assertEquals(34, result.getLongExtra(DrawerAppsFragment.FOLDER_ID, -1));
        assertTrue(result.getBooleanExtra(DrawerAppsFragment.HOME_FOLDER, false));
        assertEquals(Collections.singletonList("p.Zoo"), result.getStringArrayListExtra(DrawerAppsFragment.FOLDER_APPS));
        assertFalse(prefs.contains(Keys.DRAWER_TABS));
    }

    @Test public void directPickerKeepsOldSelectionsAndReleasesUnsharedAppsWhenDisabled() {
        int work = tabs.add("Work", false);
        tabs.setPackages(work, Arrays.asList("p.Alpha", "p.Apricot"));
        DrawerTabsStore.save(prefs, tabs);
        DrawerFolders folders = new DrawerFolders();
        DrawerFolders.Entry a = folders.add(), b = folders.add();
        a.tab = b.tab = work;
        a.packages.add("p.Alpha");
        b.packages.add("p.Alpha");
        folders.save(prefs);
        Intent intent = DrawerAppsFragment.folderIntent(RuntimeEnvironment.getApplication(), b.id, false,
                "B", b.packages);
        activity = Robolectric.buildActivity(SettingsActivity.class, intent).setup().get();
        idle();
        RecyclerView rows = activity.findViewById(R.id.drawer_apps_list);
        assertEquals(2, rows.getAdapter().getItemCount());
        assertTrue(((CheckBox) appRow(0).findViewById(R.id.drawer_app_check)).isChecked());
        appRow(0).performClick();
        assertEquals(1, rows.getAdapter().getItemCount());
        assertEquals("Apricot", ((TextView) appRow(0).findViewById(R.id.drawer_app_name)).getText().toString());
        activity.getOnBackPressedDispatcher().onBackPressed();
        assertTrue(shadowOf(activity).getResultIntent().getStringArrayListExtra(DrawerAppsFragment.FOLDER_APPS).isEmpty());
        assertTrue(DrawerFolders.load(prefs, tabs).get(a.id).packages.contains("p.Alpha"));
        a.enabled = false;
        b.packages.clear();
        folders.save(prefs);
        List<AppInfo> all = AllAppsList.snapshot();
        List<AppInfo> shown = DrawerFolderItem.merge(all.subList(0, 2), all, tabs, folders, work);
        assertEquals(3, shown.size());
        assertTrue(shown.contains(all.get(0)));
        assertTrue(((DrawerFolderItem) shown.get(0)).members.isEmpty());
        assertEquals(b.id, ((DrawerFolderItem) shown.get(0)).folder.id);
    }

    @Test public void foldersHaveThreePositionsAndNeverExposeHiddenApps() {
        DrawerFolders folders = new DrawerFolders();
        DrawerFolders.Entry folder = folders.add();
        folder.rename("Ant");
        folder.keepInTab = true;
        folder.packages.addAll(Arrays.asList("p.Alpha", "p.Zoo", "absent"));
        tabs.setHidden(Collections.singleton("p.Zoo"));
        List<AppInfo> installed = AllAppsList.snapshot();
        List<AppInfo> visible = installed.subList(0, 2);
        for (DrawerFolders.Order order : DrawerFolders.Order.values()) {
            folders.order = order;
            List<AppInfo> items = DrawerFolderItem.merge(visible, installed, tabs, folders, DrawerTabs.MAIN);
            assertEquals(3, items.size());
            DrawerFolderItem item = (DrawerFolderItem) items.get(order == DrawerFolders.Order.FIRST ? 0
                    : order == DrawerFolders.Order.LAST ? 2 : 1);
            assertEquals(Collections.singletonList(visible.get(0)), item.members);
        }
        folder.keepInTab = false;
        assertEquals(2, DrawerFolderItem.merge(visible, installed, tabs, folders, DrawerTabs.MAIN).size());
        assertEquals(2, visible.size());
        folder.enabled = false;
        assertSame(visible, DrawerFolderItem.merge(visible, installed, tabs, folders, DrawerTabs.MAIN));
    }

    private static void assertEqualFolderGaps(Folder folder) {
        android.graphics.Rect field = new android.graphics.Rect();
        View name = folder.findViewById(R.id.folder_name);
        android.graphics.drawable.InsetDrawable frame = (android.graphics.drawable.InsetDrawable) name.getBackground();
        frame.setBounds(0, 0, name.getWidth(), name.getHeight());
        field.set(frame.getDrawable().getBounds());
        float scale = name.getResources().getDisplayMetrics().density;
        assertEquals(Math.round(2 * scale), field.top);
        assertEquals(Math.round(4 * scale), name.getHeight() - field.bottom);
        assertEquals(0, name.getMinimumHeight());
        int padding = name.getResources().getDimensionPixelSize(R.dimen.folder_name_padding);
        assertEquals(padding, name.getPaddingTop());
        assertEquals(padding, name.getPaddingBottom());
        folder.offsetDescendantRectToMyCoords(name, field);
        float density = folder.getResources().getDisplayMetrics().density;
        boolean framed = folder.getBackground() instanceof android.graphics.drawable.NinePatchDrawable;
        int panelTop = framed ? Math.round(6 * density) : 0;
        int panelBottom = folder.getHeight() - (framed ? Math.round(10 * density) : 0);
        int first = Integer.MAX_VALUE, last = 0;
        android.widget.ScrollView scroll = folder.findViewById(R.id.scroll_view);
        for (int i = 0; i < folder.getItemCount(); i++) {
            TextView icon = (TextView) folder.getItemAt(i);
            android.graphics.Rect cell = new android.graphics.Rect();
            icon.getDrawingRect(cell);
            folder.offsetDescendantRectToMyCoords(icon, cell);
            android.graphics.drawable.Drawable image = icon.getCompoundDrawables()[1];
            int[] visible = VisibleBounds.pixels(IconBounds.of(image),
                    image.getBounds().width(), image.getBounds().height());
            first = Math.min(first, cell.top + icon.getPaddingTop() + visible[1]);
            android.graphics.Rect text = new android.graphics.Rect();
            String label = icon.getText().toString();
            icon.getPaint().getTextBounds(label, 0, label.length(), text);
            int descent = text.isEmpty() ? icon.getPaint().getFontMetricsInt().descent : text.bottom;
            last = Math.max(last, Math.min(cell.bottom, cell.top + icon.getBaseline() + descent));
        }
        int gap = first - panelTop;
        assertTrue(gap > 0);
        assertEquals("below name", gap, panelBottom - field.bottom, 1);
        int originalScroll = scroll.getScrollY();
        scroll.scrollTo(0, Integer.MAX_VALUE / 2);
        assertEquals("above name at end of list", gap, field.top - (last - scroll.getScrollY()), 1);
        scroll.scrollTo(0, originalScroll);
    }

    private static void assertIndependentGrid(Folder folder, int columns) {
        assertEquals(columns, folder.mContent.getCountX());
        assertEquals((folder.getItemCount() + columns - 1) / columns, folder.mContent.getCountY());
        boolean framed = folder.getBackground() instanceof android.graphics.drawable.NinePatchDrawable;
        float density = folder.getResources().getDisplayMetrics().density;
        int side = framed ? Math.round(8 * density) : 0;
        int previous = side;
        int bottom = 0;
        int gap = 0;
        for (int i = 0; i < columns; i++) {
            TextView cell = (TextView) folder.getItemAt(i);
            android.graphics.Rect rect = new android.graphics.Rect();
            cell.getDrawingRect(rect);
            folder.offsetDescendantRectToMyCoords(cell, rect);
            int size = cell.getCompoundDrawables()[1].getBounds().width();
            int left = rect.left + (rect.width() - size) / 2;
            if (i == 0) {
                gap = rect.top + cell.getPaddingTop() - (framed ? Math.round(6 * density) : 0);
                assertTrue(gap > 0);
            }
            assertEquals("gap before icon " + i, gap, left - previous, 1);
            previous = left + size;
            android.graphics.Rect ink = new android.graphics.Rect();
            String label = cell.getText().toString();
            cell.getPaint().getTextBounds(label, 0, label.length(), ink);
            int descent = ink.isEmpty() ? cell.getPaint().getFontMetricsInt().descent : ink.bottom;
            bottom = Math.max(bottom, rect.top + cell.getBaseline() + descent);
        }
        assertEquals("gap after last icon", gap, folder.getWidth() - side - previous, 1);
        if (folder.getItemCount() > columns) {
            View next = folder.getItemAt(columns);
            android.graphics.Rect rect = new android.graphics.Rect();
            next.getDrawingRect(rect);
            folder.offsetDescendantRectToMyCoords(next, rect);
            assertEquals("gap between rows", gap, rect.top + next.getPaddingTop() - bottom, 1);
        }
    }

    private Folder showDrawerFolder(Launcher launcher, DrawerFolderItem item) {
        return showDrawerFolder(launcher, item, 800, 480);
    }

    private Folder showDrawerFolder(Launcher launcher, DrawerFolderItem item, int width, int height) {
        return showDrawerFolder(launcher, item, width, height, 100);
    }

    private Folder showDrawerFolder(Launcher launcher, DrawerFolderItem item, int width, int height, int cellWidth) {
        return showDrawerFolder(launcher, item, width, height, cellWidth, 0);
    }

    private Folder showDrawerFolder(Launcher launcher, DrawerFolderItem item, int width, int height,
                                    int cellWidth, int paddingTop) {
        DragController controller = new DragController(launcher);
        ReflectionHelpers.setField(launcher, "mDragController", controller);
        DragLayer layer = launcher.mDragLayer = new DragLayer(launcher, null);
        layer.setup(launcher, controller);
        layer.setId(R.id.drag_layer);
        launcher.setContentView(layer);
        layer.layout(0, 0, width, height);
        PagedViewIcon source = new PagedViewIcon(launcher);
        source.setPadding(0, paddingTop, 0, 0);
        source.setTag(item);
        DragLayer.LayoutParams params = new DragLayer.LayoutParams(cellWidth, 100);
        params.customPosition = true;
        params.x = 130;
        params.y = 220;
        layer.addView(source, params);
        layoutLayer(layer, width, height);
        AppsCustomizePagedView drawer = new AppsCustomizePagedView(launcher, null);
        drawer.setup(launcher, controller);
        ReflectionHelpers.setField(launcher, "mAppsCustomizeContent", drawer);
        new DrawerFolder(launcher, drawer, source).show();
        layoutLayer(layer, width, height);
        Folder folder = (Folder) layer.getChildAt(layer.getChildCount() - 1);
        folder.setScaleX(1);
        folder.setScaleY(1);
        return folder;
    }

    private void layoutLayer(DragLayer layer, int width, int height) {
        layer.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        layer.layout(0, 0, width, height);
    }

    @Test public void longPressThenLeavingFolderTransfersTheSameGestureToWorkspace() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState app = LauncherAppState.getInstance();
        app.initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        ReflectionHelpers.setField(launcher, "mModel", app.getModel());
        launcher.mPrefs = HomePrefs.of(launcher);
        launcher.mState = Launcher.State.APPS_CUSTOMIZE;
        DrawerFolders folders = new DrawerFolders();
        DrawerFolders.Entry entry = folders.add();
        entry.select(Arrays.asList("p.Alpha", "p.Apricot"));
        folders.save(prefs);
        List<AppInfo> installed = AllAppsList.snapshot();
        for (AppInfo icon : installed) icon.iconBitmap = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888);
        DrawerFolderItem item = (DrawerFolderItem) DrawerFolderItem.merge(
                Collections.emptyList(), installed, tabs, folders, DrawerTabs.MAIN).get(0);
        Folder folder = showDrawerFolder(launcher, item);
        DragLayer layer = launcher.mDragLayer;
        DragController controller = launcher.getDragController();
        controller.setScrollView(layer);
        Workspace workspace = launcher.mWorkspace = new Workspace(launcher, null);
        ReflectionHelpers.setField(workspace, "mDragController", controller);
        workspace.disableLayoutTransitions();
        workspace.insertNewWorkspaceScreen(17);
        workspace.setCurrentPage(workspace.indexOfChild(workspace.getScreenWithId(17)));
        View decor = launcher.getWindow().getDecorView();
        launcher.getWindowManager().addView(decor, launcher.getWindow().getAttributes());
        try {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(32));
            layoutLayer(layer, 800, 480);
            View icon = folder.getItemAt(0);
            assertTrue(icon.isAttachedToWindow());
            ReflectionHelpers.setField(ReflectionHelpers.getField(icon, "mAttachInfo"), "mInTouchMode", true);
            android.graphics.Rect at = new android.graphics.Rect();
            layer.getDescendantRectRelativeToSelf(icon, at);
            MotionEvent down = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, at.centerX(), at.centerY(), 0);
            layer.dispatchTouchEvent(down);
            down.recycle();
            assertTrue(icon.performLongClick());
            assertTrue(launcher.isItemMenuShowing());
            assertTrue(layer.menuDragArmedFor(icon));
            MotionEvent move = MotionEvent.obtain(0, 600, MotionEvent.ACTION_MOVE, 700, 260, 0);
            layer.dispatchTouchEvent(move);
            move.recycle();
            assertFalse(launcher.isItemMenuShowing());
            assertTrue(controller.isDragging());
            assertNull(folder.getParent());
            DropTarget.DragObject drag = ReflectionHelpers.getField(controller, "mDragObject");
            assertSame(installed.get(0), drag.dragInfo);
            assertTrue(drag.dragSource instanceof AppsCustomizePagedView);
            assertEquals(Arrays.asList("p.Alpha", "p.Apricot"),
                    new ArrayList<>(DrawerFolders.load(prefs, tabs).get(entry.id).packages));
        } finally {
            launcher.closeItemMenu();
            launcher.getWindowManager().removeViewImmediate(decor);
        }
    }

    @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void fourthAppInDrawerStartsANewRowWithTheSameGapAndEditorHeight() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        DrawerFolders folders = new DrawerFolders();
        DrawerFolders.Entry entry = folders.add();
        List<AppInfo> apps = Arrays.asList(app("ABC"), app("TV"), app("FM"), app("Play"));
        for (AppInfo app : apps) {
            entry.packages.add(app.getPackageName());
            app.iconBitmap = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888);
            app.iconBitmap.eraseColor(Color.BLUE);
        }
        DrawerFolderItem item = (DrawerFolderItem) DrawerFolderItem.merge(
                Collections.emptyList(), apps, tabs, folders, DrawerTabs.MAIN).get(0);
        AppInfo fourth = item.members.remove(3);
        Folder oneRow = showDrawerFolder(launcher, item);
        assertEqualFolderGaps(oneRow);
        assertIndependentGrid(oneRow, 3);
        int height = oneRow.getHeight();
        int editor = oneRow.mFolderName.getHeight();
        launcher.mDragLayer.drawerFolder.dismiss();
        item.members.add(fourth);
        Folder twoRows = showDrawerFolder(launcher, item);
        assertTrue(twoRows.getHeight() > height);
        assertEquals(editor, twoRows.mFolderName.getHeight());
        assertEqualFolderGaps(twoRows);
        assertIndependentGrid(twoRows, 3);
        launcher.mDragLayer.drawerFolder.dismiss();
        prefs.edit().putBoolean(Keys.DRAWER_FOLDER_GRID, true).apply();
        Utilities.setIconSize(40);
        for (int cellWidth : new int[]{80, 46, 45}) {
            Folder follow = showDrawerFolder(launcher, item, 800, 480, cellWidth);
            assertEquals(cellWidth, follow.mContent.getCellWidth());
            assertFourAppsFollowGrid(follow, cellWidth == 80 ? 3 : 4, editor);
            launcher.mDragLayer.drawerFolder.dismiss();
        }
        // A flat panel has 12 px of padding. At two 80 px columns the centred
        // row has B = 12 + 10 + 20 = 42. A top padding of 30 gives G = 42.
        prefs.edit().putString(Keys.DRAWER_FOLDERS_BACKGROUND, "bg_custom_10").apply();
        for (int top : new int[]{29, 30, 31}) {
            Folder follow = showDrawerFolder(launcher, item, 800, 480, 80, top);
            assertFourAppsFollowGrid(follow, top == 29 ? 3 : 2, editor);
            launcher.mDragLayer.drawerFolder.dismiss();
        }
        Utilities.setIconSize(24);
        Folder small = showDrawerFolder(launcher, item, 800, 480, 46);
        assertFourAppsFollowGrid(small, 4, editor);
        assertEquals(46, small.mContent.getCellWidth());
        int expanded = small.getWidth();
        small.requestLayout();
        layoutLayer(launcher.mDragLayer, 800, 480);
        assertEquals(expanded, small.getWidth());
        assertSideGapsMatchTop(small);
    }

    @Test public void drawerSpreadsOnlyAShortSingleRowWhenFollowingGrid() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        Utilities.setIconSize(40);
        prefs.edit().putBoolean(Keys.DRAWER_FOLDER_GRID, true).apply();
        DrawerFolders folders = new DrawerFolders();
        DrawerFolders.Entry entry = folders.add();
        for (AppInfo app : AllAppsList.data) {
            entry.packages.add(app.getPackageName());
            app.iconBitmap = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888);
            app.iconBitmap.eraseColor(Color.BLUE);
        }
        DrawerFolderItem item = (DrawerFolderItem) DrawerFolderItem.merge(
                Collections.emptyList(), AllAppsList.snapshot(), tabs, folders, DrawerTabs.MAIN).get(0);
        for (int count = 3; count >= 1; count--) {
            Folder row = showDrawerFolder(launcher, item, 800, 480, 45);
            assertEvenRow(row, count, 45);
            row.requestLayout();
            layoutLayer(launcher.mDragLayer, 800, 480);
            assertEvenRow(row, count, 45);
            launcher.mDragLayer.drawerFolder.dismiss();
            prefs.edit().putString(Keys.DRAWER_FOLDERS_BACKGROUND, "bg_custom_10").apply();
            if (count == 3) {
                // A = 3, B = 12 + 21 + 3 = 36, G = 12 + top.
                for (int top : new int[]{23, 24, 25}) {
                    Folder boundary = showDrawerFolder(launcher, item, 800, 480, 46, top);
                    if (top < 24) {
                        assertEvenRow(boundary, 3, 46);
                    } else {
                        assertEquals(0, boundary.mContent.getWidthGap());
                        assertEquals(204, boundary.getWidth());
                    }
                    launcher.mDragLayer.drawerFolder.dismiss();
                }
            } else if (count == 2) {
                // Two full cells with a 50 px gap between their 40 px icons.
                Folder tight = showDrawerFolder(launcher, item, 800, 480, 90);
                assertEvenRow(tight, 2, 90, 230);
                launcher.mDragLayer.drawerFolder.dismiss();
            }
            item.members.remove(count - 1);
        }
    }

    private static void assertEvenRow(Folder folder, int count, int cellWidth) {
        assertEvenRow(folder, count, cellWidth, 204);
    }

    private static void assertEvenRow(Folder folder, int count, int cellWidth, int folderWidth) {
        assertEquals(1, folder.mContent.getCountY());
        assertEquals(count, folder.mContent.getCountX());
        assertEquals(cellWidth, folder.mContent.getCellWidth());
        assertEquals(folderWidth, folder.getWidth());
        assertEqualFolderGaps(folder);
        int side = folder.getBackground() instanceof android.graphics.drawable.NinePatchDrawable ? 8 : 0;
        int previous = side;
        int gap = 0;
        for (int i = 0; i < count; i++) {
            TextView item = (TextView) folder.getItemAt(i);
            android.graphics.Rect rect = new android.graphics.Rect();
            item.getDrawingRect(rect);
            folder.offsetDescendantRectToMyCoords(item, rect);
            android.graphics.drawable.Drawable icon = item.getCompoundDrawables()[1];
            int width = icon.getBounds().width();
            int[] visible = VisibleBounds.pixels(IconBounds.of(icon), width, width);
            int left = rect.left + (rect.width() - width) / 2 + visible[0];
            if (i == 0) gap = left - side;
            assertEquals("gap before icon " + i, gap, left - previous, 1);
            previous = left + visible[2];
        }
        assertEquals("right side", gap, folder.getWidth() - side - previous, 1);
    }

    @Test public void drawerFolderReordersOnlyOnDropAndEditOpensTheFolderScreen() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        DrawerFolders folders = new DrawerFolders();
        DrawerFolders.Entry entry = folders.add();
        entry.select(Arrays.asList("p.Alpha", "p.Apricot", "p.Zoo"));
        folders.save(prefs);
        List<AppInfo> installed = AllAppsList.snapshot();
        for (AppInfo app : installed) app.iconBitmap = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888);
        DrawerFolderItem item = (DrawerFolderItem) DrawerFolderItem.merge(
                Collections.emptyList(), installed, tabs, folders, DrawerTabs.MAIN).get(0);
        prefs.edit().putString(Keys.DRAWER_FOLDERS_BACKGROUND, "bg_custom_10").apply();
        Folder folder = showDrawerFolder(launcher, item);
        assertEqualFolderGaps(folder);
        assertIndependentGrid(folder, 3);
        DragLayer layer = launcher.mDragLayer;
        android.graphics.Rect target = new android.graphics.Rect();
        layer.getDescendantRectRelativeToSelf(folder.getItemAt(1), target);
        for (int action : new int[]{MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_UP}) {
            layer.drawerFolder.beginDrag(folder.getItemAt(0));
            for (int step : new int[]{MotionEvent.ACTION_MOVE, action}) {
                MotionEvent event = MotionEvent.obtain(0, 0, step, target.centerX(), target.centerY(), 0);
                assertTrue(layer.drawerFolder.drag(event));
                event.recycle();
            }
            assertEquals(action == MotionEvent.ACTION_CANCEL ? "p.Alpha" : "p.Apricot",
                    DrawerFolders.load(prefs, tabs).get(entry.id).packages.iterator().next());
        }
        assertSame(installed.get(1), folder.getItemAt(0).getTag());
        folder.findViewById(R.id.folder_more).performClick();
        PopupWindow popup = ReflectionHelpers.getField(folder, "mAppsMenu");
        popup.getContentView().findViewWithTag(ItemMenuRows.Action.EDIT_FOLDER).performClick();
        Intent edit = shadowOf(launcher).getNextStartedActivity();
        assertTrue(edit.getBooleanExtra(DrawerFoldersFragment.OPEN_FOLDERS, false));
        activity = Robolectric.buildActivity(SettingsActivity.class, edit).setup().get();
        idle();
        assertTrue(activity.getSupportFragmentManager().findFragmentById(android.R.id.content)
                instanceof DrawerFoldersFragment);
        activity.getOnBackPressedDispatcher().onBackPressed();
        assertTrue(activity.isFinishing());
    }

    @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void drawerClipsEvenASquarePictureAtAllFourCorners() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        DrawerFolders folders = new DrawerFolders();
        folders.add().packages.add("p.Alpha");
        prefs.edit().putString(Keys.DRAWER_FOLDERS_BACKGROUND, "bg_custom_10").apply();
        List<AppInfo> installed = AllAppsList.snapshot();
        installed.get(0).iconBitmap = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888);
        DrawerFolderItem item = (DrawerFolderItem) DrawerFolderItem.merge(
                Collections.emptyList(), installed, tabs, folders, DrawerTabs.MAIN).get(0);
        Folder folder = showDrawerFolder(launcher, item);
        assertEqualFolderGaps(folder);
        int w = folder.getWidth(), h = folder.getHeight();
        android.graphics.Bitmap rendered = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
        try {
            folder.draw(new android.graphics.Canvas(rendered));
            assertTrue(Color.alpha(rendered.getPixel(w / 2, 1)) > 0);
            for (int x : new int[]{0, w - 1}) {
                for (int y : new int[]{0, h - 1}) {
                    assertEquals(0, Color.alpha(rendered.getPixel(x, y)));
                }
            }
        } finally {
            rendered.recycle();
        }
    }

    @Test public void moreInTheDrawerLetsOnlyAnOutsideTapCloseBoth() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        DrawerFolders folders = new DrawerFolders();
        folders.add().packages.add("p.Alpha");
        List<AppInfo> installed = AllAppsList.snapshot();
        installed.get(0).iconBitmap = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888);
        DrawerFolderItem item = (DrawerFolderItem) DrawerFolderItem.merge(
                Collections.emptyList(), installed, tabs, folders, DrawerTabs.MAIN).get(0);
        Folder folder = showDrawerFolder(launcher, item);
        DragLayer layer = launcher.mDragLayer;
        View under = new View(launcher);
        layer.addView(under, 0);
        under.layout(0, 0, 800, 480);
        List<Integer> events = new ArrayList<>();
        View.OnTouchListener record = (v, e) -> { events.add(e.getActionMasked()); return true; };
        under.setOnTouchListener(record);
        View icon = folder.getItemAt(0);
        icon.setOnTouchListener(record);
        android.graphics.Rect at = new android.graphics.Rect();
        layer.getDescendantRectRelativeToSelf(icon, at);
        for (boolean inside : new boolean[]{true, false}) {
            events.clear();
            folder.findViewById(R.id.folder_more).performClick();
            PopupWindow popup = ReflectionHelpers.getField(folder, "mAppsMenu");
            assertTrue(popup.isShowing());
            assertFalse(popup.isFocusable());
            for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
                MotionEvent ev = MotionEvent.obtain(100, 100 + action * 50, action,
                        inside ? at.centerX() : 780, inside ? at.centerY() : 300, 0);
                layer.dispatchTouchEvent(ev);
                ev.recycle();
            }
            assertFalse(popup.isShowing());
            assertEquals(inside, layer.drawerFolder != null);
            assertEquals(Arrays.asList(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_CANCEL), events);
        }
    }

    @Test public void drawerFolderCommitsRenameAndOpensItsPickerFromMore() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        DrawerFolders folders = new DrawerFolders();
        DrawerFolders.Entry entry = folders.add();
        entry.packages.add("p.Alpha");
        folders.save(prefs);
        List<AppInfo> installed = AllAppsList.snapshot();
        installed.get(0).iconBitmap = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888);
        DrawerFolderItem item = (DrawerFolderItem) DrawerFolderItem.merge(
                Collections.emptyList(), installed, tabs, folders, DrawerTabs.MAIN).get(0);
        Folder folder = showDrawerFolder(launcher, item);
        assertTrue(folder.getLeft() + folder.getWidth() / 2 < 400);
        assertEquals(1, folder.getItemCount());
        assertEqualFolderGaps(folder);
        assertTrue(folder.findViewById(R.id.scroll_view).getPaddingTop() > 0);
        EditText name = folder.findViewById(R.id.folder_name);
        name.setText("My apps");
        folder.findViewById(R.id.folder_more).performClick();
        assertEquals("My apps", DrawerFolders.load(prefs, tabs).get(entry.id).name);
        PopupWindow popup = ReflectionHelpers.getField(folder, "mAppsMenu");
        assertTrue(popup.isShowing());
        assertNotNull(popup.getContentView().findViewWithTag(ItemMenuRows.Action.EDIT_FOLDER));
        popup.getContentView().findViewWithTag(ItemMenuRows.Action.SELECT_APPS).performClick();
        idle();
        assertNull(folder.getParent());
        Intent picker = shadowOf(launcher).getNextStartedActivityForResult().intent;
        assertFalse(picker.getBooleanExtra(DrawerAppsFragment.HOME_FOLDER, true));
        assertEquals(entry.id, picker.getLongExtra(DrawerAppsFragment.FOLDER_ID, -1));
        assertEquals(Collections.singletonList("p.Alpha"), picker.getStringArrayListExtra(DrawerAppsFragment.FOLDER_APPS));
    }

    @org.robolectric.annotation.Implements(value = LauncherModel.class, isInAndroidSdk = false)
    public static class Database {
        static int inserts, deletes, moves;

        @org.robolectric.annotation.Implementation
        protected static void addItemToDatabase(android.content.Context context, ItemInfo item, long container,
                                              long screen, int x, int y, boolean notify) {
            item.id = ++inserts;
            item.container = container;
            item.cellX = x;
            item.cellY = y;
        }

        @org.robolectric.annotation.Implementation
        protected static void deleteItemFromDatabase(android.content.Context context, ItemInfo item) {
            deletes++;
        }

        @org.robolectric.annotation.Implementation
        protected static void moveItemInDatabase(android.content.Context context, ItemInfo item, long container,
                                                long screen, int x, int y) {
            moves++;
        }
    }

    public static class HomeFolderLauncher extends Launcher {
        @Override void closeFolder(Folder folder) {
            folder.getInfo().opened = false;
        }
    }

    private static Folder createHomeFolder(Launcher launcher) {
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        DragController controller = new DragController(launcher);
        ReflectionHelpers.setField(launcher, "mDragController", controller);
        launcher.mDragLayer = new DragLayer(launcher, null);
        launcher.mDragLayer.setId(R.id.drag_layer);
        launcher.setContentView(launcher.mDragLayer);
        Folder folder = Folder.fromXml(launcher);
        folder.setFolderIcon(new FolderIcon(launcher));
        folder.setDragController(controller);
        return folder;
    }

    @Test @Config(shadows = {Database.class, LauncherStrictMode.Screens.class})
    public void closedHomeFolderSuppliesItsPreviewWithoutMeasuringOrRewritingCorrectPositions() {
        Launcher launcher = Robolectric.buildActivity(HomeFolderLauncher.class).get();
        Folder folder = createHomeFolder(launcher);
        Utilities.setIconSize(40);
        FolderInfo info = new FolderInfo();
        info.id = 42;
        info.title = "Work";
        for (int i = 1; i >= 0; i--) {
            AppInfo app = AllAppsList.data.get(i);
            app.iconBitmap = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888);
            ShortcutInfo item = app.makeShortcut();
            item.id = i + 1;
            item.container = info.id;
            item.screenId = 0;
            item.cellX = i;
            item.cellY = 0;
            info.contents.add(item);
        }
        Database.moves = 0;
        folder.bind(info);
        assertEquals(0, Database.moves);
        assertEquals(0, folder.getMeasuredWidth());
        assertTrue(((DragLayer.LayoutParams) folder.getLayoutParams()).customPosition);
        assertEquals(2, folder.getItemsInReadingOrder().size());
        TextView first = (TextView) folder.getItemsInReadingOrder().get(0);
        assertEquals(1, ((ShortcutInfo) first.getTag()).id);
        assertNotNull(first.getCompoundDrawables()[1]);
        layoutHomeFolder(folder);
        assertTrue(folder.getMeasuredWidth() > 0);

        Folder another = createHomeFolder(launcher);
        info.contents.get(1).cellX = 4;
        another.bind(info);
        assertEquals(1, info.contents.get(1).cellX);
        assertTrue(Database.moves > 0);
    }

    @Test @Config(shadows = {Database.class, LauncherStrictMode.Screens.class})
    public void homeResizesTheFolderForTheFourthIconAndKeepsTheEditorWhenSwitchingGrids() {
        Launcher launcher = Robolectric.buildActivity(HomeFolderLauncher.class).get();
        Folder folder = createHomeFolder(launcher);
        Utilities.setIconSize(40);
        LauncherAppState.getInstance().getDynamicGrid().getDeviceProfile().cellHeightPx = 80;
        FolderInfo info = new FolderInfo();
        info.id = 42;
        info.title = "Work";
        for (AppInfo app : AllAppsList.data) {
            app.iconBitmap = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888);
            ShortcutInfo shortcut = app.makeShortcut();
            shortcut.id = info.contents.size() + 1;
            shortcut.container = info.id;
            info.contents.add(shortcut);
        }
        folder.bind(info);
        layoutHomeFolder(folder);
        assertIndependentGrid(folder, 3);
        int editor = folder.mFolderName.getHeight();
        int height = folder.getHeight();
        AppInfo fourth = app("Maps");
        fourth.iconBitmap = AllAppsList.data.get(0).iconBitmap;
        info.add(fourth.makeShortcut());
        layoutHomeFolder(folder);
        assertSame(folder.getItemAt(3), folder.mContent.getChildAt(0, 1));
        assertIndependentGrid(folder, 3);
        assertEquals(editor, folder.mFolderName.getHeight());
        assertTrue(folder.getHeight() > height);

        prefs.edit().putBoolean(Keys.FOLDER_FOLLOW_GRID, true).putInt(Keys.WORKSPACE_GRID_LONG, 10).apply();
        // The folder may be bound before the workspace gets its final width.
        folder.animateOpen();
        Workspace workspace = launcher.mWorkspace = new Workspace(launcher, null);
        ReflectionHelpers.setField(workspace, "mDragController", launcher.getDragController());
        workspace.disableLayoutTransitions();
        workspace.insertNewWorkspaceScreen(17);
        CellLayout page = workspace.getScreenWithId(17);
        workspace.setCurrentPage(workspace.indexOfChild(page));
        page.setPadding(10, 0, 10, 0);
        for (int cellWidth : new int[]{80, 45, 46, 50, 80}) {
            page.layout(0, 0, 10 * cellWidth + 20, 480);
            folder.animateOpen();
            layoutHomeFolder(folder);
            assertEquals(cellWidth, folder.mContent.getCellWidth());
            assertEquals(cellWidth, folder.getItemAt(0).getWidth());
            assertFourAppsFollowGrid(folder, cellWidth == 80 ? 3 : 4, editor);
        }
        info.remove(info.contents.get(3));
        for (int cellWidth : new int[]{45, 44, 46, 45}) {
            page.layout(0, 0, 10 * cellWidth + 20, 480);
            folder.animateOpen();
            layoutHomeFolder(folder);
            assertEvenRow(folder, 3, cellWidth);
        }
        page.layout(0, 0, 480, 960);
        folder.animateOpen();
        layoutHomeFolder(folder);
        assertEquals(0, folder.mContent.getWidthGap());
        page.layout(0, 0, 470, 480);
        folder.animateOpen();
        layoutHomeFolder(folder);
        assertEvenRow(folder, 3, 45);
        info.add(fourth.makeShortcut());
        layoutHomeFolder(folder);
        assertFourAppsFollowGrid(folder, 4, editor);
        page.layout(0, 0, 820, 960);
        folder.animateOpen();
        layoutHomeFolder(folder);
        assertFourAppsFollowGrid(folder, 2, editor);
        page.layout(0, 0, 820, 480);
        folder.animateOpen();
        layoutHomeFolder(folder);
        assertFourAppsFollowGrid(folder, 3, editor);

        // The visible sides of a picture need not have the same inset. With
        // 4 px at the left, 2 at the right and 1 at the top, both sides must
        // meet the upper gap even when the visible image is off centre.
        android.graphics.Bitmap picture = android.graphics.Bitmap.createBitmap(40, 40,
                android.graphics.Bitmap.Config.ARGB_8888);
        for (int x = 4; x < 38; x++) {
            for (int y = 1; y < 40; y++) picture.setPixel(x, y, Color.BLUE);
        }
        for (int i = 0; i < folder.getItemCount(); i++) {
            FastBitmapDrawable icon = new FastBitmapDrawable(picture);
            icon.setBounds(0, 0, 40, 40);
            ((TextView) folder.getItemAt(i)).setCompoundDrawables(null, icon, null, null);
        }
        page.layout(0, 0, 820, 816);
        folder.animateOpen();
        layoutHomeFolder(folder);
        assertFourAppsFollowGrid(folder, 3, editor);
        prefs.edit().putBoolean(Keys.FOLDER_FOLLOW_GRID, false).apply();
        folder.animateOpen();
        layoutHomeFolder(folder);
        assertIndependentGrid(folder, 3);
    }

    private static void assertFourAppsFollowGrid(Folder folder, int columns, int editor) {
        assertEquals(0, ((FolderContent) folder.mContent).itemGap());
        assertEquals(columns, folder.mContent.getCountX());
        assertEquals((4 + columns - 1) / columns, folder.mContent.getCountY());
        int base = 180 / folder.mContent.getCellWidth();
        if (columns > base) {
            assertEquals(base + 1, columns);
            assertTrue("wider folder: " + folder.getWidth(), folder.getWidth() > 204);
            assertSideGapsMatchTop(folder);
        } else {
            assertEquals(180, folder.getWidth() - folder.getPaddingLeft() - folder.getPaddingRight());
        }
        for (int i = 0; i < 4; i++) {
            assertSame(folder.getItemAt(i), folder.mContent.getChildAt(i % columns, i / columns));
        }
        assertEquals(editor, folder.mFolderName.getHeight());
        assertEqualFolderGaps(folder);
    }

    private static void assertSideGapsMatchTop(Folder folder) {
        boolean framed = folder.getBackground() instanceof android.graphics.drawable.NinePatchDrawable;
        int side = framed ? 8 : 0;
        int left = Integer.MAX_VALUE, right = 0, top = Integer.MAX_VALUE;
        for (int i = 0; i < folder.getItemCount(); i++) {
            TextView item = (TextView) folder.getItemAt(i);
            android.graphics.Rect r = new android.graphics.Rect();
            item.getDrawingRect(r);
            folder.offsetDescendantRectToMyCoords(item, r);
            android.graphics.drawable.Drawable icon = item.getCompoundDrawables()[1];
            int width = icon.getBounds().width();
            int[] visible = VisibleBounds.pixels(IconBounds.of(icon), width, width);
            int start = r.left + (r.width() - width) / 2 + visible[0];
            left = Math.min(left, start);
            right = Math.max(right, start + visible[2]);
            top = Math.min(top, r.top + item.getPaddingTop() + visible[1]);
        }
        int gap = top - (framed ? 6 : 0);
        assertEquals("left side", gap, left - side, 1);
        assertEquals("right side", gap, folder.getWidth() - side - right, 1);
    }

    private static void layoutHomeFolder(Folder folder) {
        folder.measure(0, 0);
        folder.layout(0, 0, folder.getMeasuredWidth(), folder.getMeasuredHeight());
        assertEqualFolderGaps(folder);
    }

    @Test @Config(shadows = {Database.class, LauncherStrictMode.Screens.class})
    public void homeFolderAppliesSelectionInPlaceAndKeepsShortcutsOutsideThePicker() {
        Database.inserts = Database.deletes = 0;
        Launcher launcher = Robolectric.buildActivity(HomeFolderLauncher.class).get();
        Folder folder = createHomeFolder(launcher);
        FolderInfo info = new FolderInfo();
        info.id = 42;
        info.title = "Work";
        for (AppInfo app : AllAppsList.data) {
            app.itemType = LauncherSettings.Favorites.ITEM_TYPE_APPLICATION;
            app.iconBitmap = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888);
        }
        ShortcutInfo custom = AllAppsList.data.get(0).makeShortcut();
        custom.itemType = LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT;
        custom.id = 56;
        custom.container = info.id;
        info.contents.add(custom);
        folder.bind(info);
        folder.applySelection(new java.util.HashSet<>(Arrays.asList("p.Apricot", "p.Zoo")));
        assertEquals(2, Database.inserts);
        assertEquals(3, folder.getItemCount());
        assertSame(custom, info.contents.get(0));
        layoutHomeFolder(folder);
        assertIndependentGrid(folder, 3);
        ShortcutInfo zoo = info.contents.get(2);
        folder.applySelection(Collections.singleton("p.Zoo"));
        assertEquals(2, Database.inserts);
        assertEquals(1, Database.deletes);
        assertSame(zoo, info.contents.get(1));
        layoutHomeFolder(folder);
        assertIndependentGrid(folder, 2);
        assertTrue(folder.findViewById(R.id.folder_more).getWidth() > 0);
        assertTrue(folder.findViewById(R.id.folder_name).getWidth() > 0);
        info.opened = true;
        folder.findViewById(R.id.folder_more).performClick();
        PopupWindow popup = ReflectionHelpers.getField(folder, "mAppsMenu");
        assertTrue(popup.isShowing());
        popup.getContentView().findViewWithTag(ItemMenuRows.Action.EDIT_FOLDER).performClick();
        assertFalse(info.opened);
        assertFalse(popup.isShowing());
        Intent edit = shadowOf(launcher).getNextStartedActivity();
        assertHomeSettingsFocus(edit);
    }

    @Test @Config(shadows = {Database.class, LauncherStrictMode.Screens.class})
    public void homeFolderIsRemovedOrReplacedAtTheOriginalCell() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        DragController controller = new DragController(launcher);
        ReflectionHelpers.setField(launcher, "mDragController", controller);
        launcher.mDragLayer = new DragLayer(launcher, null);
        launcher.mDragLayer.setId(R.id.drag_layer);
        launcher.setContentView(launcher.mDragLayer);
        Workspace workspace = launcher.mWorkspace = new Workspace(launcher, null);
        ReflectionHelpers.setField(workspace, "mDragController", controller);
        workspace.disableLayoutTransitions();
        workspace.insertNewWorkspaceScreen(17);
        CellLayout page = workspace.getScreenWithId(17);
        for (int count : new int[]{0, 1}) {
            Database.inserts = Database.deletes = 0;
            Folder folder = Folder.fromXml(launcher);
            FolderIcon icon = new FolderIcon(launcher);
            folder.setFolderIcon(icon);
            folder.setDragController(controller);
            FolderInfo info = new FolderInfo();
            info.id = 42;
            info.title = "Work";
            info.container = LauncherSettings.Favorites.CONTAINER_DESKTOP;
            info.screenId = 17;
            info.cellX = info.cellY = 1;
            icon.setTag(info);
            page.addViewToCellLayout(icon, -1, 42, new CellLayout.LayoutParams(1, 1, 1, 1), true);
            for (AppInfo app : AllAppsList.data) {
                app.itemType = LauncherSettings.Favorites.ITEM_TYPE_APPLICATION;
                app.iconBitmap = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888);
                ShortcutInfo shortcut = app.makeShortcut();
                shortcut.id = info.contents.size() + 1;
                shortcut.container = info.id;
                info.contents.add(shortcut);
            }
            folder.bind(info);
            folder.applySelection(count == 0 ? Collections.emptySet() : Collections.singleton("p.Zoo"));
            assertTrue(folder.isDestroyed());
            assertEquals(4 - count, Database.deletes);
            assertNull(icon.getParent());
            if (count == 0) assertNull(page.getChildAt(1, 1));
            else assertSame(info.contents.get(0), page.getChildAt(1, 1).getTag());
        }
    }

    @Test @Config(qualifiers = "w832dp-h384dp-land-450dpi")
    public void phoneOverflowUsesThePopupMenuLook() {
        checkOverflow();
        checkScrollableFolder(2340, 1080);
    }

    @Test @Config(qualifiers = "w1333dp-h800dp-land-240dpi")
    public void headUnitOverflowUsesThePopupMenuLook() {
        ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", FytPlatform.Chipset.FYT_7862);
        ReflectionHelpers.setStaticField(ScreenScale.class, "sApplies", null);
        checkOverflow();
        checkScrollableFolder(2000, 1200);
    }

    private void checkScrollableFolder(int width, int height) {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        Launcher.app_icon_size = Math.round(width * 0.066f);
        LauncherAppState.getInstance().initDynamicGrid(launcher, width, height, width, height, width, height);
        DrawerFolders folders = new DrawerFolders();
        DrawerFolders.Entry entry = folders.add();
        List<AppInfo> installed = new ArrayList<>();
        android.graphics.Bitmap picture = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888);
        picture.eraseColor(Color.BLUE);
        for (int i = 0; i < 80; i++) {
            AppInfo member = app("App" + i);
            member.iconBitmap = picture;
            installed.add(member);
            entry.packages.add(member.getPackageName());
        }
        DrawerFolderItem item = (DrawerFolderItem) DrawerFolderItem.merge(
                Collections.emptyList(), installed, tabs, folders, DrawerTabs.MAIN).get(0);
        Folder folder = showDrawerFolder(launcher, item, width, height);
        assertTrue(folder.findViewById(R.id.scroll_view).canScrollVertically(1));
        assertEqualFolderGaps(folder);
        assertIndependentGrid(folder, folder.mContent.getCountX());
        View name = folder.findViewById(R.id.folder_name);
        View button = folder.findViewById(R.id.folder_more);
        assertEquals(name.getTop() + name.getHeight() / 2, button.getTop() + button.getHeight() / 2, 1);
    }

    @Test @Config(qualifiers = "w384dp-h832dp-port-450dpi")
    public void homeFolderSettingsCenterBothRowsOnAPhoneInPortrait() {
        assertHomeSettingsFocus(SettingsFragmentSecond.homeFolderIntent(RuntimeEnvironment.getApplication()));
    }

    @Test @Config(qualifiers = "w1333dp-h800dp-land-240dpi")
    public void homeFolderSettingsCenterBothRowsWithLargeTextOnTheHeadUnit() {
        ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", FytPlatform.Chipset.FYT_7862);
        ReflectionHelpers.setStaticField(ScreenScale.class, "sApplies", null);
        prefs.edit().putInt(SettingsTextScale.KEY, SettingsTextScale.MAX).apply();
        assertHomeSettingsFocus(SettingsFragmentSecond.homeFolderIntent(RuntimeEnvironment.getApplication()));
    }

    private void assertHomeSettingsFocus(Intent intent) {
        assertEquals(SettingsActivity.class.getName(), intent.getComponent().getClassName());
        // Advance the animation explicitly. Otherwise setup() runs through both pulses.
        ShadowChoreographer.setPaused(true);
        controller = Robolectric.buildActivity(SettingsActivity.class, intent).setup();
        activity = controller.get();
        advanceFrames(6);
        SettingsFragmentSecond screen = (SettingsFragmentSecond)
                activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        RecyclerView list = screen.getListView();
        androidx.preference.PreferenceGroupAdapter adapter =
                (androidx.preference.PreferenceGroupAdapter) list.getAdapter();
        View first = list.getLayoutManager().findViewByPosition(
                adapter.getPreferenceAdapterPosition(Keys.FOLDERS_BACKGROUND));
        View last = list.getLayoutManager().findViewByPosition(
                adapter.getPreferenceAdapterPosition(Keys.FOLDER_FOLLOW_GRID));
        assertNotNull(first);
        assertNotNull(last);
        assertEquals(list.getPaddingTop() + list.getHeight() - list.getPaddingBottom(),
                first.getTop() + last.getBottom(), 2);
        int decorations = list.getItemDecorationCount();
        Object focus = ReflectionHelpers.getField(screen, "folderFocus");
        android.animation.ValueAnimator pulse = ReflectionHelpers.getField(focus, "pulse");
        int peaks = 0;
        boolean bright = false;
        for (int frame = 0; frame < 90; frame++) {
            advanceFrames(1);
            boolean lit = (int) pulse.getAnimatedValue() > 24;
            if (lit && !bright) peaks++;
            bright = lit;
        }
        assertEquals(2, peaks);
        assertFalse(pulse.isRunning());
        assertEquals(list.getPaddingTop() + list.getHeight() - list.getPaddingBottom(),
                first.getTop() + last.getBottom(), 2);
        // The pulse is over, the scrim over the other rows stays (FolderSettingsFocus)
        assertEquals(decorations, list.getItemDecorationCount());
        assertFalse(prefs.getBoolean(Keys.FOLDER_FOLLOW_GRID, false));
        activity.getOnBackPressedDispatcher().onBackPressed();
        assertTrue(activity.isFinishing());
        controller.pause().stop().destroy();
    }

    /** A folder's "Edit": its settings alone can be changed, and the list does not scroll (the owner, 2026-12-19). */
    @Test @Config(qualifiers = "w384dp-h832dp-port-450dpi")
    public void homeFolderSettingsAreTheOnlyOnesThatCanBeChanged() {
        controller = Robolectric.buildActivity(SettingsActivity.class,
                SettingsFragmentSecond.homeFolderIntent(RuntimeEnvironment.getApplication())).setup();
        activity = controller.get();
        advanceFrames(120);
        RecyclerView list = folderList();
        androidx.preference.PreferenceGroupAdapter adapter =
                (androidx.preference.PreferenceGroupAdapter) list.getAdapter();
        View background = list.getLayoutManager().findViewByPosition(
                adapter.getPreferenceAdapterPosition(Keys.FOLDERS_BACKGROUND));
        View followGrid = list.getLayoutManager().findViewByPosition(
                adapter.getPreferenceAdapterPosition(Keys.FOLDER_FOLLOW_GRID));
        View below = list.getLayoutManager().findViewByPosition(
                adapter.getPreferenceAdapterPosition(Keys.FOLDER_FOLLOW_GRID) + 1);
        assertNotNull(background);
        assertNotNull(followGrid);
        assertNotNull("a row under the folder's ones is on the screen", below);
        String belowKey = adapter.getItem(adapter.getPreferenceAdapterPosition(Keys.FOLDER_FOLLOW_GRID) + 1).getKey();

        // The list is locked: no scroll either way, and a drag moves nothing
        assertFalse(list.getLayoutManager().canScrollVertically());
        assertFalse(list.canScrollVertically(1));
        assertFalse(list.canScrollVertically(-1));
        int top = background.getTop();
        drag(list, followGrid, -400);
        assertEquals(top, background.getTop());

        // A row outside takes no touch and no key focus; the folder's row does
        assertFalse(below.isFocusable());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS, below.getImportantForAccessibility());
        java.util.Map<String, ?> before = new java.util.HashMap<>(prefs.getAll());
        tap(list, below);
        assertEquals("nothing outside the folder's rows changes", before.get(belowKey), prefs.getAll().get(belowKey));
        assertTrue(followGrid.isFocusable());
        tap(list, followGrid);
        assertTrue(prefs.getBoolean(Keys.FOLDER_FOLLOW_GRID, false));

        // The scrim is drawn over the list
        Object focus = ReflectionHelpers.getField(activity.getSupportFragmentManager()
                .findFragmentById(android.R.id.content), "folderFocus");
        boolean drawn = false;
        for (int i = 0; i < list.getItemDecorationCount(); i++) drawn |= list.getItemDecorationAt(i) == focus;
        assertTrue(drawn);
        controller.pause().stop().destroy();
    }

    /** The mode holds after a turn of the screen, without a second pulse. */
    @Test @Config(qualifiers = "w384dp-h832dp-port-450dpi")
    public void homeFolderSettingsStayAloneAfterATurn() {
        controller = Robolectric.buildActivity(SettingsActivity.class,
                SettingsFragmentSecond.homeFolderIntent(RuntimeEnvironment.getApplication())).setup();
        advanceFrames(120);
        controller.recreate();
        activity = controller.get();
        advanceFrames(20);
        RecyclerView list = folderList();
        androidx.preference.PreferenceGroupAdapter adapter =
                (androidx.preference.PreferenceGroupAdapter) list.getAdapter();
        View first = list.getLayoutManager().findViewByPosition(
                adapter.getPreferenceAdapterPosition(Keys.FOLDERS_BACKGROUND));
        View last = list.getLayoutManager().findViewByPosition(
                adapter.getPreferenceAdapterPosition(Keys.FOLDER_FOLLOW_GRID));
        assertNotNull(first);
        assertNotNull(last);
        assertEquals(list.getPaddingTop() + list.getHeight() - list.getPaddingBottom(),
                first.getTop() + last.getBottom(), 2);
        assertFalse(list.canScrollVertically(1));
        assertFalse(list.canScrollVertically(-1));
        Object focus = ReflectionHelpers.getField(activity.getSupportFragmentManager()
                .findFragmentById(android.R.id.content), "folderFocus");
        android.animation.ValueAnimator pulse = ReflectionHelpers.getField(focus, "pulse");
        assertFalse(pulse.isStarted());
        controller.pause().stop().destroy();
    }

    /** The second screen opened from the first scrolls and takes every touch as before. */
    @Test @Config(qualifiers = "w384dp-h832dp-port-450dpi")
    public void theSecondScreenOpenedAsUsualIsWhole() {
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        activity = controller.get();
        activity.getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new SettingsFragmentSecond()).commitNow();
        advanceFrames(10);
        RecyclerView list = folderList();
        assertTrue(list.getLayoutManager().canScrollVertically());
        assertTrue(list.canScrollVertically(1));
        assertNull(ReflectionHelpers.getField(activity.getSupportFragmentManager()
                .findFragmentById(android.R.id.content), "folderFocus"));
        controller.pause().stop().destroy();
    }

    private RecyclerView folderList() {
        return ((SettingsFragmentSecond) activity.getSupportFragmentManager()
                .findFragmentById(android.R.id.content)).getListView();
    }

    private static void tap(RecyclerView list, View row) {
        float x = row.getLeft() + row.getWidth() / 2f;
        float y = row.getTop() + row.getHeight() / 2f;
        long now = android.os.SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP, x, y, 0);
        list.dispatchTouchEvent(down);
        list.dispatchTouchEvent(up);
        down.recycle();
        up.recycle();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static void drag(RecyclerView list, View row, int dy) {
        float x = row.getLeft() + row.getWidth() / 2f;
        float y = row.getTop() + row.getHeight() / 2f;
        long now = android.os.SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        list.dispatchTouchEvent(down);
        down.recycle();
        for (int step = 1; step <= 10; step++) {
            MotionEvent move = MotionEvent.obtain(now, now + 16L * step, MotionEvent.ACTION_MOVE, x,
                    y + dy * step / 10f, 0);
            list.dispatchTouchEvent(move);
            move.recycle();
        }
        MotionEvent up = MotionEvent.obtain(now, now + 200, MotionEvent.ACTION_UP, x, y + dy, 0);
        list.dispatchTouchEvent(up);
        up.recycle();
        advanceFrames(30);
    }

    private static void advanceFrames(int frames) {
        for (int i = 0; i < frames; i++) shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16));
    }

    private void checkOverflow() {
        prefs.edit().putInt("popup_color", Color.WHITE).putInt(PopupAppearance.TEXT_COLOR, 0xff225588).apply();
        activity = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        androidx.preference.PreferenceFragmentCompat first = (androidx.preference.PreferenceFragmentCompat)
                activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        assertNull(first.findPreference("popup_editor"));
        assertNull(first.findPreference(Keys.NOTIFICATION_BADGES));
        android.widget.FrameLayout window = new android.widget.FrameLayout(activity);
        View footer = LayoutInflater.from(activity).inflate(R.layout.folder_footer, window, false);
        android.widget.ImageButton anchor = footer.findViewById(R.id.folder_more);
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(-1, -2);
        lp.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.END;
        window.addView(footer, lp);
        activity.addContentView(window, new android.view.ViewGroup.LayoutParams(-1, -1));
        idle();
        PopupWindow popup = FolderFooter.menu(anchor, () -> {}, () -> {});
        idle();
        android.view.ViewGroup row = popup.getContentView().findViewWithTag(ItemMenuRows.Action.SELECT_APPS);
        TextView text = (TextView) row.getChildAt(1);
        assertEquals(0xff225588, text.getCurrentTextColor());
        assertNotNull(((android.widget.ImageView) row.getChildAt(0)).getColorFilter());
        assertEquals(activity.getString(R.string.select_apps), text.getText());
        android.view.ViewGroup preview = (android.view.ViewGroup) PopupAppearance.preview(activity, true);
        android.view.ViewGroup example = (android.view.ViewGroup) preview.getChildAt(0);
        assertEquals(((TextView) example.getChildAt(1)).getTextSize(), text.getTextSize(), 0.01f);
        assertEquals(example.getPaddingTop(), row.getPaddingTop());
        assertEquals(example.getChildAt(0).getLayoutParams().width, row.getChildAt(0).getLayoutParams().width);
        int[] button = new int[2], menu = new int[2];
        anchor.getLocationOnScreen(button);
        popup.getContentView().getLocationOnScreen(menu);
        assertTrue(popup.getHeight() > 0);
        int topDot = button[1] + anchor.getPaddingTop()
                + Math.round((anchor.getHeight() - anchor.getPaddingTop() - anchor.getPaddingBottom()) / 6f);
        int stroke = Math.max(1, ItemMenuContent.dp(activity, 1));
        assertEquals(topDot, menu[1] + popup.getHeight() - stroke / 2f, 1f);
        android.view.ViewGroup edit = popup.getContentView().findViewWithTag(ItemMenuRows.Action.EDIT_FOLDER);
        assertEquals("Edit", ((TextView) edit.getChildAt(1)).getText().toString());
        android.view.ViewGroup shortcut = (android.view.ViewGroup) ItemMenuContent.actionRow(
                activity, ItemMenuRows.Action.EDIT, text.getTextSize(), v -> {});
        assertEquals("Edit shortcut", ((TextView) shortcut.getChildAt(1)).getText().toString());
        popup.dismiss();
        prefs.edit().remove(PopupAppearance.TEXT_COLOR).apply();
        assertEquals(Color.BLACK, PopupAppearance.textColor(prefs));
    }

    @Test public void footerContrastsWithTheBackground() {
        View footer = LayoutInflater.from(RuntimeEnvironment.getApplication()).inflate(R.layout.folder_footer, null);
        EditText name = footer.findViewById(R.id.folder_name);
        name.measure(0, 0);
        int originalHeight = name.getMeasuredHeight();
        FolderFooter.style(footer, new ColorDrawable(Color.WHITE));
        assertEquals(Color.BLACK, name.getCurrentTextColor());
        FolderFooter.style(footer, new ColorDrawable(Color.BLACK));
        assertEquals(Color.WHITE, name.getCurrentTextColor());
        name.measure(0, 0);
        assertEquals(originalHeight, name.getMeasuredHeight());
    }
}

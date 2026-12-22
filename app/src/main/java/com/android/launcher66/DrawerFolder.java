package com.android.launcher66;

import android.content.Intent;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ScrollView;

import com.android.launcher66.settings.DrawerFoldersFragment;
import com.android.launcher66.settings.SettingsActivity;

import java.util.ArrayList;
import java.util.List;

/** A transient Folder in the launcher's DragLayer. Its members are drawer apps, never database shortcuts. */
final class DrawerFolder {
    private final Launcher launcher;
    private final AppsCustomizePagedView drawer;
    private final DragLayer layer;
    private final PagedViewIcon source;
    private final DrawerFolderItem item;
    private final Folder folder;
    private final ScrollView scroll;
    private final Rect anchor = new Rect();
    private final Rect bounds = new Rect();
    private final List<Rect> cells = new ArrayList<>();
    private int from = -1;
    private int to;
    private int initialScroll;
    private int x, y;
    private boolean changed;

    DrawerFolder(Launcher launcher, AppsCustomizePagedView drawer, PagedViewIcon source) {
        this.launcher = launcher;
        this.drawer = drawer;
        this.source = source;
        layer = launcher.getDragLayer();
        item = (DrawerFolderItem) source.getTag();
        folder = Folder.fromXml(launcher);
        scroll = folder.findViewById(R.id.scroll_view);
        folder.bindDrawer(this, item, source);
    }

    // The open grid lives in the drag layer, outside the drawer's tab host.
    void findApp(android.content.ComponentName app, List<PagedViewIcon> out) {
        ShortcutRestyle.findApp(folder, app, out);
    }

    void show() {
        layer.getDescendantRectRelativeToSelf(source, anchor);
        DragLayer.LayoutParams params = new DragLayer.LayoutParams(0, 0);
        params.customPosition = true;
        layer.drawerFolder = this;
        layer.addView(folder, params);
        folder.requestFocus();
        folder.animateOpen();
    }

    void position(DragLayer.LayoutParams params, int width, int height) {
        params.width = width;
        params.height = height;
        params.x = Math.max(0, Math.min(anchor.centerX() - width / 2, layer.getWidth() - width));
        params.y = Math.max(0, Math.min(anchor.centerY() - height / 2, layer.getHeight() - height));
        folder.setPivotX(anchor.centerX() - params.x);
        folder.setPivotY(anchor.centerY() - params.y);
    }

    /** Whether the point, in the DragLayer, is on the folder. */
    boolean contains(int x, int y) {
        folder.getHitRect(bounds);
        return bounds.contains(x, y);
    }

    /** Ends the editing of the folder's name; false when it was not being edited. */
    boolean endNameEditing() {
        if (!folder.isEditingName()) return false;
        folder.dismissEditingName();
        return true;
    }

    void dismiss() {
        if (layer.drawerFolder != this) return;
        layer.drawerFolder = null;
        folder.closeAppsMenu(-1);
        layer.disarmMenuDrag();
        folder.removeCallbacks(autoScroll);
        if (folder.isEditingName()) folder.dismissEditingName();
        else commitName();
        launcher.closeItemMenu();
        layer.removeView(folder);
        if (changed) drawer.syncTabs();
    }

    void commitName() {
        String name = folder.mFolderName.getText().toString();
        if (item.folder.name.equals(name)) return;
        item.folder.rename(name);
        save(false);
    }

    private void save(boolean order) {
        HomePrefs prefs = HomePrefs.of(launcher);
        DrawerFolders folders = DrawerFolders.load(prefs, DrawerTabsStore.load(prefs, null));
        DrawerFolders.Entry current = folders.get(item.folder.id);
        if (current == null) return;
        if (order) current.select(item.folder.packages);
        else current.rename(item.folder.name);
        folders.save(prefs);
        changed = true;
    }

    void selectApps() {
        dismiss();
        launcher.selectFolderApps(item.folder.id, false, item.folder.name, item.folder.packages);
    }

    void edit() {
        dismiss();
        launcher.startActivity(new Intent(launcher, SettingsActivity.class)
                .putExtra(DrawerFoldersFragment.OPEN_FOLDERS, true));
    }

    void launch(View icon) {
        drawer.onClick(icon);
        dismiss();
    }

    boolean longClick(View icon) {
        if (folder.isEditingName()) folder.dismissEditingName();
        // A long press of the touch that closed this icon's menu picks the icon up, as on the home screen (the owner,
        // 2026-12-19); any other opens its menu
        if (layer.touchClosedMenuOf(icon) || !launcher.openDrawerItemMenu(icon)) beginDrag(icon);
        return true;
    }

    boolean dragging() {
        return from >= 0;
    }

    /** Freeze the cell positions for this gesture. Preview the insertion by translating the
     * views only, so a cancellation or a drag to the workspace cannot change membership/order. */
    void beginDrag(View icon) {
        cells.clear();
        initialScroll = scroll.getScrollY();
        for (int i = 0; i < folder.getItemCount(); i++) {
            View child = folder.getItemAt(i);
            Rect cell = new Rect();
            layer.getDescendantRectRelativeToSelf(child, cell);
            cells.add(cell);
            if (child == icon) from = to = i;
        }
        icon.setTranslationZ(ItemMenuContent.dp(launcher, 4));
    }

    boolean drag(MotionEvent event) {
        if (!dragging()) return false;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_CANCEL) {
            resetDrag();
            return true;
        }
        if (action != MotionEvent.ACTION_MOVE && action != MotionEvent.ACTION_UP) return true;
        x = Math.round(event.getX());
        y = Math.round(event.getY());
        folder.getHitRect(bounds);
        if (!bounds.contains(x, y)) {
            View icon = folder.getItemAt(from);
            resetDrag();
            // The real icon must still be attached when Workspace captures the drag bitmap.
            if (drawer.beginVerticalDrag(icon)) {
                dismiss();
                launcher.getDragController().onTouchEvent(event);
            }
            return true;
        }
        preview();
        if (action == MotionEvent.ACTION_UP) {
            int start = from, end = to;
            resetDrag();
            if (start != end) reorder(start, end);
        }
        return true;
    }

    private final Runnable autoScroll = this::preview;

    private void preview() {
        folder.removeCallbacks(autoScroll);
        layer.getDescendantRectRelativeToSelf(scroll, bounds);
        int edge = Math.min(bounds.height() / 4, ItemMenuContent.dp(launcher, 32));
        int direction = y < bounds.top + edge ? -1 : y > bounds.bottom - edge ? 1 : 0;
        if (direction != 0 && scroll.canScrollVertically(direction)) {
            scroll.scrollBy(0, direction * ItemMenuContent.dp(launcher, 6));
            folder.postOnAnimation(autoScroll);
        }
        int dy = scroll.getScrollY() - initialScroll;
        long best = Long.MAX_VALUE;
        for (int i = 0; i < cells.size(); i++) {
            Rect cell = cells.get(i);
            int dx = x - cell.centerX(), delta = y + dy - cell.centerY();
            long distance = (long) dx * dx + (long) delta * delta;
            if (distance < best) {
                best = distance;
                to = i;
            }
        }
        for (int i = 0; i < cells.size(); i++) {
            View child = folder.getItemAt(i);
            Rect origin = cells.get(i);
            int target = i > from && i <= to ? i - 1 : i < from && i >= to ? i + 1 : i;
            Rect dest = cells.get(target);
            child.setTranslationX((i == from ? x : dest.centerX()) - origin.centerX());
            child.setTranslationY((i == from ? y + dy : dest.centerY()) - origin.centerY());
        }
    }

    private void resetDrag() {
        folder.removeCallbacks(autoScroll);
        for (int i = 0; i < cells.size(); i++) {
            View icon = folder.getItemAt(i);
            icon.setTranslationX(0);
            icon.setTranslationY(0);
            icon.setTranslationZ(0);
        }
        from = -1;
    }

    private void reorder(int start, int end) {
        item.members.add(end, item.members.remove(start));
        List<String> visible = new ArrayList<>();
        for (AppInfo app : item.members) visible.add(app.getPackageName());
        // Retain unavailable or hidden members in their own slots.
        item.folder.reorderVisible(visible);
        save(true);
        for (int i = Math.min(start, end); i <= Math.max(start, end); i++) {
            PagedViewIcon icon = (PagedViewIcon) folder.getItemAt(i);
            int textColor = icon.getCurrentTextColor();
            icon.applyFromApplicationInfo(item.members.get(i), true, null);
            icon.setTextColor(textColor);
        }
    }
}

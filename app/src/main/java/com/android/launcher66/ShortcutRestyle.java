package com.android.launcher66;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.List;

/**
 * Shows the name and picture saved in "Edit shortcut" on the views of that one shortcut: on the home screen's pages,
 * in the dock and in folders. Nothing else is bound again.
 *
 * <p>Until 2026-12-14 a saved shortcut reloaded the whole model, and every icon of the home screen was made again:
 * the owner saw all of them blink for a changed name or picture. Now only the edited shortcut's views change.
 *
 * <p>The rules:
 * <ul>
 *   <li>The views are found on the main thread, by the shortcut's id; the new picture is made off it, on the
 *       editor's own thread (ShortcutEditor's io), because the app's own icon comes from the PackageManager (a disk
 *       read on Samsung) and a picture of the user's may still have to be read from its file; the editor writes
 *       that file on the same thread, so it is there by then. The views are changed on the main thread.</li>
 *   <li>A folder's preview is drawn from the views in the folder, so it is redrawn once one of them changed.</li>
 *   <li>Without a launcher, or with the shortcut on no page that is made, nothing is done: the next bind reads the
 *       saved style anyway (BubbleTextView, Folder).</li>
 * </ul>
 */
final class ShortcutRestyle {
    private ShortcutRestyle() {}

    /** A view of the shortcut and the folder icon to redraw with it, if it is in a folder. */
    static final class Target {
        final BubbleTextView view;
        final ShortcutInfo info;
        final FolderIcon folder;

        Target(BubbleTextView view, ShortcutInfo info, FolderIcon folder) {
            this.view = view;
            this.info = info;
            this.folder = folder;
        }
    }

    /** Main thread. */
    static void apply(Launcher launcher, long id) {
        Workspace workspace = launcher == null ? null : launcher.getWorkspace();
        if (workspace == null || id < 0) return;
        List<Target> targets = new ArrayList<>();
        for (ViewGroup container : workspace.getAllShortcutAndWidgetContainers()) find(container, id, targets);
        if (targets.isEmpty()) return;
        Context app = launcher.getApplicationContext();
        IconCache cache = LauncherAppState.getInstance().getIconCache();
        List<Bitmap> bases = new ArrayList<>();
        for (Target target : targets) bases.add(target.info.getIcon(cache));
        ShortcutEditor.later(() -> {
            List<Drawable> pictures = new ArrayList<>();
            for (int i = 0; i < targets.size(); i++) {
                pictures.add(ShortcutEditor.drawable(app, targets.get(i).info, Utilities.createIconDrawable(bases.get(i))));
            }
            launcher.runOnUiThread(() -> {
                if (launcher.isDestroyed()) return;
                for (int i = 0; i < targets.size(); i++) {
                    Target target = targets.get(i);
                    // A view that was bound to another item meanwhile is left alone
                    if (target.view.getTag() != target.info) continue;
                    target.view.applyShortcutStyle(pictures.get(i), ShortcutEditor.label(app, target.info));
                    if (target.folder != null) target.folder.invalidate();
                }
            });
        });
    }

    /** The views of shortcut {@code id} in one page or the dock, and in the folders there. */
    static void find(ViewGroup container, long id, List<Target> out) {
        for (int i = 0; i < container.getChildCount(); i++) {
            View child = container.getChildAt(i);
            if (child instanceof BubbleTextView && matches(child.getTag(), id)) {
                out.add(new Target((BubbleTextView) child, (ShortcutInfo) child.getTag(), null));
            } else if (child instanceof FolderIcon) {
                FolderIcon icon = (FolderIcon) child;
                Folder folder = icon.getFolder();
                if (folder == null) continue;
                for (View item : folder.getItemsInReadingOrder()) {
                    if (item instanceof BubbleTextView && matches(item.getTag(), id)) {
                        out.add(new Target((BubbleTextView) item, (ShortcutInfo) item.getTag(), icon));
                    }
                }
            }
        }
    }

    private static boolean matches(Object tag, long id) {
        return tag instanceof ShortcutInfo && ((ShortcutInfo) tag).id == id;
    }
}

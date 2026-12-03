package com.android.launcher66;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.List;

/**
 * The menu a long press on a home-screen item opens (round 35): an app or a shortcut, a widget or a folder.
 *
 * <p>The rules (the owner, 2026-12-03):
 * <ul>
 *   <li>The menu points at the item with an arrow; where it lies is {@link ItemMenuPlacement}, its sizes
 *       {@link ItemMenuSize}, its rows {@link ItemMenuRows} and their look {@link ItemMenuContent}.</li>
 *   <li>The long press opens the menu and no drag. A move past the touch slop closes it and drags the item, a lift keeps
 *       it, a cancel closes it ({@link MenuDragGate}, in {@link DragLayer}). The menu and a drag are never both
 *       there.</li>
 *   <li>The menu takes no touch while the finger of its long press is still down.</li>
 *   <li>A touch outside the menu closes it and does nothing else on the home screen ({@link #closedByTouch}); on a bar's
 *       window the bar works. Back closes it. So do leaving the home screen, the drawer, the overview, a folder, a page
 *       moving, a new size of the screen and a new loading of the items.</li>
 *   <li>An action closes the menu, then acts.</li>
 * </ul>
 *
 * <p>The window is a dialog of the launcher's activity that takes no focus: it lies over the launcher's window and the
 * bars' windows (sub-windows of the launcher's window) and leaves the keys and the focus to the launcher, so the long
 * press and the back key work as before. Main thread only.
 */
final class ItemMenu {

    private static final String TAG = "ItemMenu";

    private final Launcher mLauncher;
    private Dialog mDialog;
    private CellLayout.CellInfo mCellInfo;
    private ItemInfo mItem;
    private ItemMenuRows.Kind mKind;
    private String mPackage;
    private long mOutsideDownTime = Long.MIN_VALUE;

    ItemMenu(Launcher launcher) {
        mLauncher = launcher;
    }

    boolean isShowing() {
        return mDialog != null;
    }

    /** The long-pressed item's cell, for the drag that a move starts; null without a menu. */
    CellLayout.CellInfo cellInfo() {
        return mCellInfo;
    }

    /** What a long-pressed view is, or null when it has no menu. */
    static ItemMenuRows.Kind kindOf(Object tag) {
        if (tag instanceof FolderInfo) {
            return ItemMenuRows.Kind.FOLDER;
        }
        if (tag instanceof LauncherAppWidgetInfo) {
            return ItemMenuRows.Kind.WIDGET;
        }
        if (tag instanceof ShortcutInfo) {
            return ItemMenuRows.Kind.ICON;
        }
        return null;
    }

    /** The app an item stands for, or null. */
    static String packageOf(Object tag) {
        if (tag instanceof LauncherAppWidgetInfo) {
            android.content.ComponentName provider = ((LauncherAppWidgetInfo) tag).providerName;
            return provider != null ? provider.getPackageName() : null;
        }
        if (tag instanceof ShortcutInfo) {
            return BadgeViews.packageOf(((ShortcutInfo) tag).getIntent());
        }
        return null;
    }

    /**
     * Opens the menu of the cell's item.
     *
     * @param fingerDown whether the finger of the long press is still down: the menu then takes no touch until it is
     *                   lifted ({@link #onGestureKept})
     * @return false when the item has no menu (the caller drags it as before)
     */
    boolean show(CellLayout.CellInfo cellInfo, boolean fingerDown) {
        close();
        View cell = cellInfo.cell;
        Object tag = cell != null ? cell.getTag() : null;
        ItemMenuRows.Kind kind = kindOf(tag);
        if (kind == null || !cell.isAttachedToWindow() || mLauncher.isFinishing()) {
            return false;
        }
        Context context = mLauncher;
        String pkg = packageOf(tag);
        // Widgets only for an app the widget picker has; asked only for an app of its own, as the row needs one
        boolean offersWidgets = kind != ItemMenuRows.Kind.FOLDER && ItemMenuRows.ownApp(pkg, context.getPackageName())
                && Boolean.TRUE.equals(mLauncher.offersWidgets(pkg));
        List<ItemMenuRows.Action> actions = ItemMenuRows.actions(kind, pkg, context.getPackageName(), offersWidgets);

        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        Point real = LauncherApplication.getRealScreenSize();
        int screenWidth = real.x > 0 && real.y > 0 ? real.x : dm.widthPixels;
        int screenHeight = real.x > 0 && real.y > 0 ? real.y : dm.heightPixels;
        ItemMenuPlacement.Area safe = safeArea(screenWidth, screenHeight);
        DrawerTopGeometry units = AppSearchBar.topGeometry(context);
        int radius = units.px(ItemMenuSize.RADIUS);
        int arrowLength = units.px(ItemMenuSize.ARROW_LENGTH);
        int arrowBase = units.px(ItemMenuSize.ARROW_BASE);
        int stroke = Math.max(1, Math.round(dm.density));
        int width = Math.min(ItemMenuSize.menuWidth(screenWidth, screenHeight), safe.width());

        float textPx = ItemMenuSize.textPx(ItemMenuContent.labelPx(context), ItemMenuSize.ACTION_TEXT,
                ItemMenuContent.fontScale(context));
        LinearLayout rows = ItemMenuContent.actions(context, actions, textPx, this::onAction);
        rows.measure(View.MeasureSpec.makeMeasureSpec(Math.max(1, width - 2 * stroke), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int content = rows.getMeasuredHeight() + 2 * stroke;
        int firstRow = rows.getChildCount() > 0 ? rows.getChildAt(0).getMeasuredHeight() + 2 * stroke : content;
        int bodyHeight = ItemMenuSize.bodyHeight(content, safe.height());

        int[] at = new int[2];
        cell.getLocationOnScreen(at);
        ItemMenuPlacement.Area item = new ItemMenuPlacement.Area(at[0], at[1], at[0] + cell.getWidth(),
                at[1] + cell.getHeight());
        ItemMenuPlacement placement = ItemMenuPlacement.place(item, gridLines(cell), safe, width, bodyHeight,
                firstRow, arrowLength, arrowBase, radius);

        ItemMenuPanelDrawable panel = new ItemMenuPanelDrawable(ContextCompat.getColor(context, R.color.dark_surface),
                ContextCompat.getColor(context, R.color.gray_medium), stroke, radius);
        panel.setShape(placement.side, new Rect(placement.bodyX, placement.bodyY,
                placement.bodyX + placement.bodyWidth, placement.bodyY + placement.bodyHeight), placement.arrowAt,
                arrowLength, arrowBase);
        FrameLayout root = new FrameLayout(context);
        root.setBackground(panel);
        root.setPadding(placement.bodyX + stroke, placement.bodyY + stroke,
                placement.windowWidth - placement.bodyX - placement.bodyWidth + stroke,
                placement.windowHeight - placement.bodyY - placement.bodyHeight + stroke);
        ItemMenuContent.Scroll scroll = new ItemMenuContent.Scroll(context, Math.max(0, radius - stroke));
        scroll.addView(rows, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        Dialog dialog = new Dialog(context, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar) {
            @Override
            public boolean onTouchEvent(MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_OUTSIDE) {
                    onOutsideTouch(event);
                    return true;
                }
                return super.onTouchEvent(event);
            }
        };
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(root);
        dialog.setCanceledOnTouchOutside(false);
        Window window = dialog.getWindow();
        if (window == null) {
            return false;
        }
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setElevation(0f);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | (fingerDown ? WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE : 0));
        WindowManager.LayoutParams params = window.getAttributes();
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = placement.windowX;
        params.y = placement.windowY;
        params.width = placement.windowWidth;
        params.height = placement.windowHeight;
        params.windowAnimations = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.setFitInsetsTypes(0);
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        window.setAttributes(params);

        mDialog = dialog;
        mCellInfo = cellInfo;
        mItem = (ItemInfo) tag;
        mKind = kind;
        mPackage = pkg;
        try {
            dialog.show();
        } catch (RuntimeException e) {
            // The activity's window is going away (a bad token): no menu, the item is dragged as before
            Log.w(TAG, "The menu could not be shown: " + e);
            mDialog = null;
            mCellInfo = null;
            mItem = null;
            return false;
        }
        Log.i(TAG, "Menu of a " + kind + " " + placement.side + " at " + placement.windowX + "," + placement.windowY
                + " " + placement.windowWidth + "x" + placement.windowHeight + " in " + safe);
        root.post(() -> correctPlace(dialog, root, placement.windowX, placement.windowY));
        return true;
    }

    /**
     * Some systems put a window a little off where it was asked to be (the bars' windows learn the same shift,
     * VerticalBarWindow): once laid out, the menu is moved by what it is off, so its arrow points at the item.
     */
    private void correctPlace(Dialog dialog, View root, int x, int y) {
        if (dialog != mDialog || !root.isAttachedToWindow()) {
            return;
        }
        int[] at = new int[2];
        root.getLocationOnScreen(at);
        int dx = x - at[0];
        int dy = y - at[1];
        Window window = dialog.getWindow();
        if ((dx == 0 && dy == 0) || window == null) {
            return;
        }
        WindowManager.LayoutParams params = window.getAttributes();
        params.x += dx;
        params.y += dy;
        window.setAttributes(params);
        Log.i(TAG, "The menu's window was off by " + dx + "," + dy + ": moved");
    }

    /** The screen without the system bars and the cut-out, from the launcher's window. */
    private ItemMenuPlacement.Area safeArea(int screenWidth, int screenHeight) {
        View root = mLauncher.getDragLayer().getRootView();
        int[] at = new int[2];
        root.getLocationOnScreen(at);
        int width = root.getWidth() > 0 ? root.getWidth() : screenWidth;
        int height = root.getHeight() > 0 ? root.getHeight() : screenHeight;
        Insets insets = Insets.NONE;
        WindowInsetsCompat windowInsets = ViewCompat.getRootWindowInsets(root);
        if (windowInsets != null) {
            insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
        }
        return new ItemMenuPlacement.Area(at[0] + insets.left, at[1] + insets.top, at[0] + width - insets.right,
                at[1] + height - insets.bottom);
    }

    /** The left and right edge of every column of the cell's page, on the screen. */
    private int[] gridLines(View cell) {
        CellLayout layout = mLauncher.getWorkspace().getParentCellLayoutForView(cell);
        if (layout == null) {
            return new int[0];
        }
        int[] at = new int[2];
        layout.getLocationOnScreen(at);
        int columns = layout.getCountX();
        int[] lines = new int[2 * columns];
        Rect rect = new Rect();
        for (int c = 0; c < columns; c++) {
            layout.cellToRect(c, 0, 1, 1, rect);
            lines[2 * c] = at[0] + rect.left;
            lines[2 * c + 1] = at[0] + rect.right;
        }
        return lines;
    }

    /** The finger of the long press was lifted without a drag: the menu now takes touches. */
    void onGestureKept() {
        Dialog dialog = mDialog;
        if (dialog == null || dialog.getWindow() == null) {
            return;
        }
        dialog.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        // A widget also gets its resize frame, as after a drop where it was
        View cell = mCellInfo != null ? mCellInfo.cell : null;
        if (cell instanceof LauncherAppWidgetHostView && mItem instanceof LauncherAppWidgetInfo
                && ((LauncherAppWidgetHostView) cell).getAppWidgetInfo() != null) {
            CellLayout layout = mLauncher.getWorkspace().getParentCellLayoutForView(cell);
            if (layout != null) {
                mLauncher.getDragLayer().addResizeFrame(mItem, (LauncherAppWidgetHostView) cell, layout);
            }
        }
    }

    private void onOutsideTouch(MotionEvent event) {
        mOutsideDownTime = event.getDownTime();
        close();
    }

    /**
     * Whether the touch that went down at this time closed the menu from outside: the launcher's window gets the same
     * touch and must not act on it.
     */
    boolean closedByTouch(long downTime) {
        return downTime == mOutsideDownTime;
    }

    void close() {
        Dialog dialog = mDialog;
        mDialog = null;
        mCellInfo = null;
        mItem = null;
        mKind = null;
        mPackage = null;
        DragLayer dragLayer = mLauncher.getDragLayer();
        if (dragLayer != null) {
            dragLayer.disarmMenuDrag();
        }
        if (dialog != null) {
            try {
                dialog.dismiss();
            } catch (RuntimeException e) {
                // The activity's window went first: nothing is left to take away
                Log.w(TAG, "The menu could not be dismissed: " + e);
            }
        }
    }

    private void onAction(ItemMenuRows.Action action) {
        View cell = mCellInfo != null ? mCellInfo.cell : null;
        ItemInfo item = mItem;
        String pkg = mPackage;
        close();
        if (cell == null || item == null) {
            return;
        }
        Log.i(TAG, "Action " + action);
        switch (action) {
            case REMOVE:
                mLauncher.removeFromItemMenu(cell, item);
                break;
            case WIDGETS:
                if (pkg != null) {
                    mLauncher.showWidgetsFor(pkg);
                }
                break;
            case APP_INFO:
                if (pkg != null) {
                    mLauncher.startApplicationDetailsActivity(pkg);
                }
                break;
            default:
                break;
        }
    }
}

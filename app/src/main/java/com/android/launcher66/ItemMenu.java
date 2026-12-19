package com.android.launcher66;

import android.app.Dialog;
import android.appwidget.AppWidgetHostView;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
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
import android.widget.AdapterView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.android.launcher66.settings.Keys;
import com.android.recycler.AppListBean;

import java.util.ArrayList;
import java.util.Collections;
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
 *   <li>A finger down outside the menu closes it, on the home screen ({@link #closedByTouch}) and on the bars' own
 *       windows. A single tap of it does nothing else; a swipe, a second finger or a long press goes on at once, and a
 *       long press on the item whose menu it closed picks the item up ({@link OutsideTap}, the owner, 2026-12-19).
 *       Inside an open folder the whole touch only closes the menu, so that the folder stays. Back closes it. So do leaving the home screen, the drawer, the overview, a folder, a page
 *       moving, a new size of the screen and a new loading of the items.</li>
 *   <li>An action closes the menu, then acts.</li>
 *   <li>The app's notifications ({@link ItemMenuRows#showsNotifications}) follow the badges' model while the menu is
 *       open: a notification that comes or goes changes the section, and the menu is measured and placed again.</li>
 * </ul>
 *
 * <p>The window is a dialog of the launcher's activity that takes no focus: it lies over the launcher's window and the
 * bars' windows (sub-windows of the launcher's window) and leaves the keys and the focus to the launcher, so the long
 * press and the back key work as before. Main thread only.
 */
final class ItemMenu {

    private static final String TAG = "ItemMenu";

    private final Launcher mLauncher;
    private final Runnable mOnNotifications = this::onNotificationsChanged;

    private Dialog mDialog;
    private FrameLayout mRoot;
    private ItemMenuContent.Scroll mScroll;
    private ItemMenuPanelDrawable mPanel;
    private CellLayout.CellInfo mCellInfo;
    /** The view the menu points at: the home screen's cell, or an icon of the app drawer. */
    private View mAnchor;
    /** Whether the menu is of an icon of the app drawer (no cell, no grid; "Remove" is "Uninstall"). */
    private boolean mFromDrawer;
    /**
     * Whether the menu is of an icon inside an open folder: the same rows as for an icon of the home screen, no
     * cell and no grid. It does not close the folder, and the folder does not close with a touch that closes the menu.
     */
    private boolean mFromFolder;
    private Runnable mRemoveFromBar;
    private Runnable mChooseApp;
    private ItemInfo mItem;
    private ItemMenuRows.Kind mKind;
    private String mPackage;
    /** The apps whose notifications the menu shows: the item's own, or those inside a folder. */
    private List<String> mPackages = Collections.emptyList();
    private boolean mOffersWidgets;
    /** What the notifications' section shows, so that an unchanged model does not lay the menu out again. */
    private String mShownNotifications;
    /** What the system put the window off by (correctPlace), kept for the menu's later places. */
    private int mShiftX;
    private int mShiftY;
    /**
     * What the system put the window off by, learned per kind of window (the menu of an icon of a folder is a system
     * overlay, the other menus are application windows), so that the next menu is asked for the place that is right
     * and does not have to be moved after it shows.
     */
    private int mLearnedAppX;
    private int mLearnedAppY;
    private int mLearnedOverlayX;
    private int mLearnedOverlayY;
    private boolean mOverlayWindow;
    /** Whether the window still has FLAG_NOT_TOUCHABLE (the finger of the long press is down). */
    private boolean mNotTouchable;
    /** Where the menu's window is meant to be on the screen, without any shift. */
    private int mTargetX;
    private int mTargetY;
    private long mOutsideDownTime = Long.MIN_VALUE;
    /** The view whose menu the touch outside at mOutsideDownTime closed. */
    private View mOutsideAnchor;
    /** When a touch outside closed a menu of an icon of a folder (uptime), see {@link #justClosedFromFolderByTouch}. */
    private long mOutsideFromFolderAt;   // 0: never
    private static final long FOLDER_KEEP_AFTER_OUTSIDE_MS = 300;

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

    /** The view the menu points at (a cell of the home screen or an icon of the drawer); null without a menu. */
    View anchor() {
        return mAnchor;
    }

    /** Whether the menu is of an icon of the app drawer; false without a menu. */
    boolean isFromDrawer() {
        return mFromDrawer;
    }

    /** Whether the menu is of an icon inside an open folder; false without a menu. */
    boolean isFromFolder() {
        return mFromFolder;
    }

    /**
     * Whether a touch outside closed the menu of an icon of a folder an instant ago. That touch must not close the
     * folder too, whatever the order in which the windows get it ({@link Launcher#closeFolder()} asks).
     */
    boolean justClosedFromFolderByTouch() {
        long at = mOutsideFromFolderAt;
        return at != 0 && android.os.SystemClock.uptimeMillis() - at < FOLDER_KEEP_AFTER_OUTSIDE_MS;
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
        if (tag instanceof AppInfo) {
            return ItemMenuRows.Kind.ICON_DRAWER;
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
        if (tag instanceof AppInfo) {
            return BadgeViews.packageOf(((AppInfo) tag).intent);
        }
        return null;
    }

    /** The apps whose notifications an item stands for: its own, or each app inside a folder. */
    static List<String> packagesOf(Object tag) {
        List<String> pkgs = new ArrayList<>();
        if (tag instanceof FolderInfo) {
            for (ShortcutInfo child : ((FolderInfo) tag).contents) {
                String p = BadgeViews.packageOf(child.getIntent());
                if (p != null && !pkgs.contains(p)) {
                    pkgs.add(p);
                }
            }
        } else {
            String p = packageOf(tag);
            if (p != null) {
                pkgs.add(p);
            }
        }
        return pkgs;
    }

    /** What the section previews: for a folder the newest of each app inside, else the newest few of the app. */
    private List<AppNotifications.Row> previewsOf(AppNotifications notes) {
        return mKind == ItemMenuRows.Kind.FOLDER
                ? notes.newestPerApp(mPackages)
                : notes.previews(mPackages, ItemMenuRows.PREVIEWS);
    } 

    /**
     * Opens the menu of the cell's item.
     *
     * @param fingerDown whether the finger of the long press is still down: the menu then takes no touch until it is
     *                   lifted ({@link #onGestureKept})
     * @return false when the item has no menu (the caller drags it as before)
     */
    boolean show(CellLayout.CellInfo cellInfo, boolean fingerDown) {
        return open(cellInfo.cell, cellInfo, false, false, fingerDown);
    }

    /**
     * Opens the menu of an icon of the app drawer ({@link PagedViewIcon}); its "Remove" is "Uninstall" there, and it has no grid
     * lines to keep to. Same rules as for {@link #show}.
     *
     * @return false when the icon has no menu (the caller drags it as before)
     */
    boolean showForDrawer(View icon, boolean fingerDown) {
        return open(icon, null, true, false, fingerDown);
    }

    /**
     * Opens the menu of an icon inside an open folder: the rows of an icon of the home screen ("Remove" takes the icon
     * out of the folder and uninstalls nothing). The folder stays open. Same rules as for {@link #show}.
     *
     * @return false when the icon has no menu (the caller drags it as before)
     */
    boolean showForFolder(View icon, boolean fingerDown) {
        return open(icon, null, false, true, fingerDown);
    }

    private boolean open(View cell, CellLayout.CellInfo cellInfo, boolean fromDrawer, boolean fromFolder,
            boolean fingerDown) {
        return open(cell, cellInfo, fromDrawer, fromFolder, fingerDown, null, null, null);
    }

    boolean showForBar(View icon, AppListBean app, Runnable remove, Runnable chooseApp) {
        return open(icon, null, false, false, false, app, remove, chooseApp);
    }

    private boolean open(View cell, CellLayout.CellInfo cellInfo, boolean fromDrawer, boolean fromFolder,
            boolean fingerDown, AppListBean barApp, Runnable remove, Runnable chooseApp) {
        close();
        Object tag = cell != null && barApp == null ? cell.getTag() : null;
        ItemMenuRows.Kind kind = barApp == null ? kindOf(tag) : ItemMenuRows.Kind.ICON;
        if (kind == null || cell == null || !cell.isAttachedToWindow() || mLauncher.isFinishing()) {
            return false;
        }
        Context context = mLauncher;
        String pkg = barApp == null ? packageOf(tag) : barApp.packageName;
        mRemoveFromBar = remove;
        mChooseApp = chooseApp;
        mCellInfo = cellInfo;
        mAnchor = cell;
        mFromDrawer = fromDrawer;
        mFromFolder = fromFolder;
        mItem = (ItemInfo) tag;
        mKind = kind;
        mPackage = pkg;
        mPackages = barApp == null ? packagesOf(tag) : Collections.singletonList(pkg);
        // Widgets only for an app the widget picker has; asked only for an app of its own, as the row needs one
        mOffersWidgets = kind != ItemMenuRows.Kind.FOLDER && ItemMenuRows.ownApp(pkg, context.getPackageName())
                && Boolean.TRUE.equals(mLauncher.offersWidgets(pkg));
        mShiftX = 0;
        mShiftY = 0;
        mOverlayWindow = false;
        if (mFromDrawer && actionsFor().isEmpty() && notificationCount(BadgeModel.get().notifications()) <= 0) {
            // Nothing the drawer's menu could offer: the icon is dragged as before
            forget();
            return false;
        }

        mPanel = PopupAppearance.panel(context);
        mRoot = new FrameLayout(context);
        mRoot.setBackground(mPanel);
        mScroll = new ItemMenuContent.Scroll(context, Math.max(0, radius(context) - stroke(context)));
        mRoot.addView(mScroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        ItemMenuPlacement placement = layOut();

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
        dialog.setContentView(mRoot);
        dialog.setCanceledOnTouchOutside(false);
        Window window = dialog.getWindow();
        if (window == null) {
            forget();
            return false;
        }
        if (fromFolder) {
            // The open folder is shown over the other windows (FolderOverlayWindow, a system overlay): the menu of
            // its icon must lie over that, and an application window would be under it
            Folder folder = Folder.containing(cell);
            if (folder != null && folder.isOverlayShown()) {
                window.setType(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE);
                mOverlayWindow = true;
            }
        }
        mShiftX = mOverlayWindow ? mLearnedOverlayX : mLearnedAppX;
        mShiftY = mOverlayWindow ? mLearnedOverlayY : mLearnedAppY;
        mTargetX = placement.windowX;
        mTargetY = placement.windowY;
        // The menu of an icon of a folder (a system overlay window) is touchable from the start. A window of that kind
        // that is not touchable was not shown whole until the flag went, as the finger of the long press was lifted
        // (onGestureKept). The gesture that is on is the folder's own: the new window does not get it either way.
        final boolean notTouchable = fingerDown && !fromFolder;
        mNotTouchable = notTouchable;
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setElevation(0f);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | (notTouchable ? WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE : 0));
        WindowManager.LayoutParams params = window.getAttributes();
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.windowAnimations = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.setFitInsetsTypes(0);
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        place(params, placement);
        window.setAttributes(params);

        mDialog = dialog;
        // Not seen until the system has put the window where it was asked (correctPlace) : it then grows out of the
        // item, instead of showing up and jumping
        mRoot.setAlpha(0f);
        final int[] itemAt = new int[2];
        cell.getLocationOnScreen(itemAt);
        final float shownScale = shownScale(cell);
        final float itemX = itemAt[0] + cell.getWidth() * shownScale / 2f;
        final float itemY = itemAt[1] + (iconBottom(cell, itemAt[1]) - itemAt[1]) / 2f;
        try {
            dialog.show();
        } catch (RuntimeException e) {
            // The activity's window is going away (a bad token): no menu, the item is dragged as before
            Log.w(TAG, "The menu could not be shown: " + e);
            forget();
            return false;
        }
        BadgeModel.get().addListener(mOnNotifications);
        Log.i(TAG, "Menu of a " + kind + " " + placement.side + " at " + placement.windowX + "," + placement.windowY
                + " " + placement.windowWidth + "x" + placement.windowHeight);
        View root = mRoot;
        final int targetX = placement.windowX;
        final int targetY = placement.windowY;
        root.post(() -> {
            correctPlace(dialog, root, targetX, targetY);
            if (dialog.getWindow() != null) {
                // The window is laid out again once the menu is on the screen, as it was when the finger was lifted
                dialog.getWindow().setAttributes(dialog.getWindow().getAttributes());
            }
            revealWhenPlaced(dialog, root, targetX, targetY, itemX, itemY, REVEAL_WAIT_FRAMES);
        });
        return true;
    }

    private static final long REVEAL_MS = 170;
    private static final float REVEAL_FROM_SCALE = 0.85f;

    private static final int REVEAL_WAIT_FRAMES = 10;

    /**
     * The menu is shown when its window is where it was asked to be: a window the system moved after correctPlace
     * is still on its way for a frame or two, and showing the menu then is what looked like a jump.
     */
    private void revealWhenPlaced(Dialog dialog, View root, int targetX, int targetY, float itemX, float itemY,
            int framesLeft) {
        root.postOnAnimation(() -> {
            if (dialog != mDialog || !root.isAttachedToWindow()) {
                root.setAlpha(1f);
                return;
            }
            int[] at = new int[2];
            root.getLocationOnScreen(at);
            if ((at[0] == targetX && at[1] == targetY) || framesLeft <= 0) {
                revealMenu(dialog, root, itemX, itemY);
            } else {
                revealWhenPlaced(dialog, root, targetX, targetY, itemX, itemY, framesLeft - 1);
            }
        });
    }

    /** The menu grows and fades in from the item it points at. */
    private void revealMenu(Dialog dialog, View root, float itemX, float itemY) {
        if (dialog != mDialog || !root.isAttachedToWindow()) {
            root.setAlpha(1f);
            return;
        }
        int[] at = new int[2];
        root.getLocationOnScreen(at);
        root.setPivotX(Math.max(0f, Math.min(root.getWidth(), itemX - at[0])));
        root.setPivotY(Math.max(0f, Math.min(root.getHeight(), itemY - at[1])));
        root.setScaleX(REVEAL_FROM_SCALE);
        root.setScaleY(REVEAL_FROM_SCALE);
        root.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(REVEAL_MS)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f)).start();
    }

    private static int stroke(Context context) {
        return Math.max(1, ItemMenuContent.dp(context, 1));
    }

    private static int radius(Context context) {
        return PopupAppearance.radius(context);
    }

    /**
     * Builds the rows for the item and the model as they are now, measures them and places the menu: the panel's shape
     * and the content's padding are set here, the window's place is returned.
     */
    private ItemMenuPlacement layOut() {
        Context context = mLauncher;
        View cell = mAnchor;
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        Point real = LauncherApplication.getRealScreenSize();
        int screenWidth = real.x > 0 && real.y > 0 ? real.x : dm.widthPixels;
        int screenHeight = real.x > 0 && real.y > 0 ? real.y : dm.heightPixels;
        ItemMenuPlacement.Area safe = safeArea(screenWidth, screenHeight);
        int radius = radius(context);
        int arrowLength = ItemMenuContent.dp(context, ItemMenuSize.ARROW_LENGTH);
        int arrowBase = ItemMenuContent.dp(context, ItemMenuSize.ARROW_BASE);
        int stroke = stroke(context);
        int width = Math.min(ItemMenuSize.menuWidth(screenWidth, screenHeight), safe.width());

        float label = ItemMenuContent.labelPx(context);
        float scale = ItemMenuContent.fontScale(context);
        List<ItemMenuRows.Action> actions = actionsFor();
        LinearLayout rows = ItemMenuContent.actions(context, actions,
                ItemMenuSize.textPx(label, ItemMenuSize.ACTION_TEXT, scale), this::onAction);
        mShownNotifications = addNotifications(rows, ItemMenuSize.textPx(label, ItemMenuSize.NOTIFICATION_TEXT, scale));
        PopupAppearance.applyContrast(rows);
        mScroll.removeAllViews();
        mScroll.addView(rows, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        rows.measure(View.MeasureSpec.makeMeasureSpec(Math.max(1, width - 2 * stroke), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int content = rows.getMeasuredHeight() + 2 * stroke;
        int firstRow = rows.getChildCount() > 0 ? rows.getChildAt(0).getMeasuredHeight() + 2 * stroke : content;
        int bodyHeight = ItemMenuSize.bodyHeight(content, safe.height());

        int[] at = new int[2];
        cell.getLocationOnScreen(at);
        // The part of the cell the item is shown in: a scaled widget is smaller than its view (same as its resize frame)
        float shown = shownScale(cell);
        int shownWidth = (int) (cell.getWidth() * shown);
        int shownHeight = (int) (cell.getHeight() * shown);
        ItemMenuPlacement.Area item = new ItemMenuPlacement.Area(at[0], at[1], at[0] + shownWidth, at[1] + shownHeight);
        // The arrow of a menu below ends at the icon's own bottom edge, not under its label; a widget has no label
        int anchorBottom = cell instanceof AppWidgetHostView ? item.bottom : iconBottom(cell, at[1]);
        ItemMenuPlacement placement = ItemMenuPlacement.place(item, anchorBottom,
                mCellInfo == null ? new int[0] : gridLines(cell), safe, width, bodyHeight, firstRow, arrowLength,
                arrowBase, radius);
        mPanel.setShape(placement.side, new Rect(placement.bodyX, placement.bodyY,
                placement.bodyX + placement.bodyWidth, placement.bodyY + placement.bodyHeight), placement.arrowAt,
                arrowLength, arrowBase);
        mRoot.setPadding(placement.bodyX + stroke, placement.bodyY + stroke,
                placement.windowWidth - placement.bodyX - placement.bodyWidth + stroke,
                placement.windowHeight - placement.bodyY - placement.bodyHeight + stroke);
        return placement;
    }

    /**
     * The menu's actions for the item as it is now. In the drawer the first of them, {@link ItemMenuRows.Action#REMOVE},
     * is "Uninstall" (its label is delete_target_uninstall_label there, see {@link #onAction}).
     */
    private List<ItemMenuRows.Action> actionsFor() {
        List<ItemMenuRows.Action> actions = ItemMenuRows.actions(mKind, mPackage, mLauncher.getPackageName(), mOffersWidgets);
        boolean creatorOn = CreatorPrefs.of(HomePrefs.of(mLauncher)).creatorOn();
        if (mFromDrawer && !creatorOn) {
            actions.remove(ItemMenuRows.Action.HIDE);
        }
        if (ItemMenuRows.takesPopupActions(mKind, mPackage)) {
            // The drawer's list in the drawer, the home's on the home screen and on both bars (PopupAction)
            PopupAction.configure(actions, HomePrefs.of(mLauncher), mFromDrawer);
            // "Edit shortcut" only with the user layout: "Stock layout" shows no name or picture of its own (the
            // owner, 2026-12-14), so an edit there would change nothing that can be seen
            if (creatorOn && !mFromDrawer && mItem instanceof ShortcutInfo && mItem.id >= 0
                    && ((ShortcutInfo)mItem).intent != null && ((ShortcutInfo)mItem).intent.getComponent() != null) {
                actions.add(ItemMenuRows.Action.EDIT);
            }
            // The drawer's apps too: their name and picture in the drawer (ShortcutEditor, the owner, 2026-12-14)
            if (creatorOn && mFromDrawer && mItem instanceof AppInfo && ((AppInfo) mItem).componentName != null) {
                actions.add(ItemMenuRows.Action.EDIT);
            }
        }
        // A bar's app: "Choose app" next to "Remove from bar", before the actions of "Popup menu"
        if (mChooseApp != null) {
            actions.add(1, ItemMenuRows.Action.CHOOSE_APP);
        }
        return actions;
    }

    /**
     * The bottom edge of the icon / folder preview / widget on the screen, without the label under it. Falls back to
     * the cell's bottom when the view has no such part.
     */
    private static int iconBottom(View cell, int cellTop) {
        int bottom = cellTop + cell.getHeight();
        if (cell instanceof TextView) {
            // A shortcut or a drawer icon: the icon is the drawable above the text, drawn at the top padding
            TextView text = (TextView) cell;
            android.graphics.drawable.Drawable icon = text.getCompoundDrawables()[1];
            if (icon != null) {
                Rect bounds = icon.getBounds();
                int height = bounds.height() > 0 ? bounds.height() : icon.getIntrinsicHeight();
                if (height > 0) {
                    return Math.min(bottom, cellTop + text.getPaddingTop() + height);
                }
            }
        } else if (cell instanceof ViewGroup) {
            // A folder: the preview is the child that is not the label
            ViewGroup group = (ViewGroup) cell;
            int found = -1;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (!(child instanceof TextView) && child.getVisibility() == View.VISIBLE) {
                    found = Math.max(found, child.getBottom());
                }
            }
            if (found > 0) {
                return Math.min(bottom, cellTop + found);
            }
        }
        return bottom;
    }

    /**
     * How much smaller than its cell a widget is shown (a widget fitted to its cells is drawn scaled down from the view's
     * top left corner, as the resize frame does it, AppWidgetResizeFrame#snapToWidget); 1 for everything else.
     */
    private static float shownScale(View cell) {
        if (cell instanceof LauncherAppWidgetHostView) {
            LauncherAppWidgetHostView host = (LauncherAppWidgetHostView) cell;
            if (LauncherAppWidgetHostView.isScaled(host)) {
                float scale = host.getScaleToFit();
                if (scale > 0f) {
                    return scale;
                }
            }
        }
        return 1f;
    }

    /** The app's number of notifications when the menu has the section, else 0. */
    private int notificationCount(AppNotifications notes) {
        SharedPreferences prefs = HomePrefs.of(mLauncher);
        int count = notes.count(mPackages);
        return ItemMenuRows.showsNotifications(mKind, BadgeStyle.enabled(prefs),
                prefs.getBoolean(Keys.BADGES_POPUP_NOTIFICATIONS, true), count) ? count : 0;
    }

    /** What the section shows (null: no section), so that a model that changed nothing for this app leaves the menu. */
    private static String shown(int count, List<AppNotifications.Row> previews) {
        if (count <= 0) {
            return null;
        }
        StringBuilder shown = new StringBuilder().append(count);
        for (AppNotifications.Row row : previews) {
            shown.append('\n').append(row.key).append('\n').append(row.text.title).append('\n').append(row.text.text);
            if (row.progress != null && row.progress.hasBar()) {
                shown.append('\n').append(row.progress);
            }
        }
        return shown.toString();
    }

    /** Adds the app's notifications when the menu has them, and returns what they are ({@link #shown}). */
    private String addNotifications(LinearLayout rows, float textPx) {
        AppNotifications notes = BadgeModel.get().notifications();
        int count = notificationCount(notes);
        if (count <= 0) {
            return null;
        }
        List<AppNotifications.Row> previews = previewsOf(notes);
        CharSequence fallback = mItem != null && mItem.title != null ? mItem.title : mPackage;
        ItemMenuContent.AppNames appNames = mKind == ItemMenuRows.Kind.FOLDER ? mLauncher::appNameOf : null;
        ItemMenuContent.addNotifications(rows, count, previews, textPx, fallback, appNames, this::onNotification);
        return shown(count, previews);
    }

    /** The badges' model changed: the section follows it, and the menu is measured and placed again if it changed. */
    private void onNotificationsChanged() {
        Dialog dialog = mDialog;
        if (dialog == null || dialog.getWindow() == null || mAnchor == null || !mAnchor.isAttachedToWindow()) {
            return;
        }
        String before = mShownNotifications;
        AppNotifications notes = BadgeModel.get().notifications();
        int count = notificationCount(notes);
        String now = shown(count, count > 0 ? previewsOf(notes)
                : Collections.<AppNotifications.Row>emptyList());
        if (before == null ? now == null : before.equals(now)) {
            return;
        }
        WindowManager.LayoutParams params = dialog.getWindow().getAttributes();
        place(params, layOut());
        dialog.getWindow().setAttributes(params);
    }

    private void place(WindowManager.LayoutParams params, ItemMenuPlacement placement) {
        params.x = placement.windowX + mShiftX;
        params.y = placement.windowY + mShiftY;
        params.width = placement.windowWidth;
        params.height = placement.windowHeight;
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
        mShiftX += dx;
        mShiftY += dy;
        if (mOverlayWindow) {
            mLearnedOverlayX = mShiftX;
            mLearnedOverlayY = mShiftY;
        } else {
            mLearnedAppX = mShiftX;
            mLearnedAppY = mShiftY;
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
        if (mNotTouchable) {
            mNotTouchable = false;
            dialog.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        }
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
        mOutsideAnchor = mAnchor;
        if (mFromFolder) {
            mOutsideFromFolderAt = android.os.SystemClock.uptimeMillis();
        }
        close();
    }

    /**
     * Whether the touch that went down at this time closed the menu from outside: the launcher's window gets the same
     * touch and must not act on it.
     */
    boolean closedByTouch(long downTime) {
        return downTime == mOutsideDownTime;
    }

    /**
     * The view whose menu the touch that went down at this time closes or closed: the menu's while it is shown, the one
     * a touch outside closed otherwise; null for none. A long press of that touch on it picks it up.
     */
    View anchorForTouch(long downTime) {
        if (mDialog != null) {
            return mAnchor;
        }
        return closedByTouch(downTime) ? mOutsideAnchor : null;
    }

    void close() {
        Dialog dialog = mDialog;
        forget();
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

    private void forget() {
        BadgeModel.get().removeListener(mOnNotifications);
        mDialog = null;
        mRoot = null;
        mScroll = null;
        mPanel = null;
        mCellInfo = null;
        mAnchor = null;
        mFromDrawer = false;
        mFromFolder = false;
        mNotTouchable = false;
        mRemoveFromBar = null;
        mChooseApp = null;
        mItem = null;
        mKind = null;
        mPackage = null;
        mPackages = Collections.emptyList();
        mShownNotifications = null;
    }

    /** The menu of an icon of an open folder closes the folder too, at once, whatever row was tapped. */
    private void closeFolderAfterTap(Folder folder) {
        if (folder != null && folder.getParent() != null && folder.getInfo() != null && folder.getInfo().opened) {
            if (folder.isEditingName()) {
                folder.dismissEditingName();   // the keyboard of the name goes with the folder
            }
            mLauncher.closeFolder(folder);
        }
    }

    private void onAction(ItemMenuRows.Action action) {
        View cell = mAnchor;
        ItemInfo item = mItem;
        String pkg = mPackage;
        Runnable removeFromBar = mRemoveFromBar;
        Runnable chooseApp = mChooseApp;
        boolean fromDrawer = mFromDrawer;
        Folder folder = mFromFolder && cell != null ? Folder.containing(cell) : null;
        close();
        if (cell == null || (item == null && removeFromBar == null)) {
            closeFolderAfterTap(folder);
            return;
        }
        // A widget's resize frame (added when the finger of the long press was lifted) is put away before the action acts:
        // it commits the widget's size while the widget is still there, and does not stay over a place that is empty
        DragLayer dragLayer = mLauncher.getDragLayer();
        if (dragLayer != null) {
            dragLayer.clearAllResizeFrames();
        }
        Log.i(TAG, "Action " + action);
        switch (action) {
            case CHOOSE_APP:
                chooseApp.run();
                break;
            case REMOVE:
                if (removeFromBar != null) {
                    removeFromBar.run();
                } else if (fromDrawer) {
                    // The drawer's icon is not on a screen: its item is "Uninstall"
                    if (item instanceof AppInfo) {
                        AppInfo appInfo = (AppInfo) item;
                        mLauncher.startApplicationUninstallActivity(appInfo.componentName, appInfo.flags);
                    }
                } else {
                    mLauncher.removeFromItemMenu(cell, item);
                }
                break;
            case STORE: case CLOSE: case RELAUNCH: case SAVE: case UNINSTALL:
                if (action == ItemMenuRows.Action.UNINSTALL && item instanceof AppInfo) {
                    AppInfo app = (AppInfo) item;
                    mLauncher.startApplicationUninstallActivity(app.componentName, app.flags);
                } else PopupOperations.perform(mLauncher,pkg,action);
                break;
            case EDIT:
                if (item instanceof ShortcutInfo) ShortcutEditor.open(mLauncher,(ShortcutInfo)item);
                else if (item instanceof AppInfo) ShortcutEditor.open(mLauncher,(AppInfo)item);
                break;
            case HIDE:
                SharedPreferences prefs = HomePrefs.of(mLauncher);
                if (fromDrawer && pkg != null && CreatorPrefs.of(prefs).creatorOn()) {
                    DrawerTabs tabs = DrawerTabsStore.load(prefs, null);
                    if (tabs.hidden().add(pkg)) {
                        DrawerTabsStore.save(prefs, tabs);
                    }
                }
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
        closeFolderAfterTap(folder);
    }

    /** A tap on a notification of the menu: the menu goes, and the dialog with all of the app's notifications comes. */
    private void onNotification(String key) {
        String pkg = BadgeModel.get().notifications().packageOfShown(mPackages, key);
        if (pkg == null) {
            pkg = mPackage;
        }
        CharSequence title = mKind == ItemMenuRows.Kind.FOLDER ? null : (mItem != null ? mItem.title : null);
        Folder folder = mFromFolder && mAnchor != null ? Folder.containing(mAnchor) : null;
        close();
        closeFolderAfterTap(folder);
        if (pkg != null) {
            mLauncher.showNotificationsOf(pkg, title);
        }
    }
}

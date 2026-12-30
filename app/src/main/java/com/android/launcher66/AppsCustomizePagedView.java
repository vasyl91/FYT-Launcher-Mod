package com.android.launcher66;

import static android.content.Context.MODE_PRIVATE;

import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.Toast;


import com.android.async.AsyncTask;
import com.android.launcher66.DropTarget.DragObject;
import com.android.launcher66.settings.DrawerAppsFragment;
import com.android.launcher66.settings.DrawerTabDialogs;
import com.android.launcher66.settings.Helpers;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.SettingsActivity;
import com.android.recycler.AppListBean;
import com.syu.util.WindowUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import share.Config;

/**
 * A simple callback interface which also provides the results of the task.
 */
interface AsyncTaskCallback {
    void run(AppsCustomizeAsyncTask task, AsyncTaskPageData data);
}

/**
 * The data needed to perform either of the custom AsyncTasks.
 */
class AsyncTaskPageData {
    enum Type {
        LoadWidgetPreviewData
    }

    AsyncTaskPageData(int p, ArrayList<Object> l, int cw, int ch, AsyncTaskCallback bgR,
            AsyncTaskCallback postR, WidgetPreviewLoader w) {
        page = p;
        items = l;
        generatedImages = new ArrayList<>();
        maxImageWidth = cw;
        maxImageHeight = ch;
        doInBackgroundCallback = bgR;
        postExecuteCallback = postR;
        widgetPreviewLoader = w;
    }
    void cleanup(boolean cancelled) {
        // Clean up any references to source/generated bitmaps
        if (generatedImages != null) {
            if (cancelled) {
                for (int i = 0; i < generatedImages.size(); i++) {
                    widgetPreviewLoader.recycleBitmap(items.get(i), generatedImages.get(i));
                }
            }
            generatedImages.clear();
        }
    }
    int page;
    ArrayList<Object> items;
    ArrayList<Bitmap> sourceImages;
    ArrayList<Bitmap> generatedImages;
    int maxImageWidth;
    int maxImageHeight;
    AsyncTaskCallback doInBackgroundCallback;
    AsyncTaskCallback postExecuteCallback;
    WidgetPreviewLoader widgetPreviewLoader;
}

/**
 * A generic template for an async task used in AppsCustomize.
 */
class AppsCustomizeAsyncTask extends AsyncTask<AsyncTaskPageData, Void, AsyncTaskPageData> {
    AppsCustomizeAsyncTask(int p, AsyncTaskPageData.Type ty) {
        page = p;
        threadPriority = Process.THREAD_PRIORITY_DEFAULT;
        dataType = ty;
    }

    @Override
    protected AsyncTaskPageData doInBackground(AsyncTaskPageData[] params) {
        if (params.length != 1) return null;
        // Load each of the widget previews in the background
        params[0].doInBackgroundCallback.run(this, params[0]);
        return params[0];
    }

    @Override
    protected void onProgress(Void[] progress) {
        //
    }

    @Override
    protected void onPostExecute(AsyncTaskPageData result) {
        // All the widget previews are loaded, so we can just callback to inflate the page
        result.postExecuteCallback.run(this, result);
    }

    @Override
    protected void onBackgroundError(Exception e) {

    }

    void setThreadPriority(int p) {
        threadPriority = p;
    }
    void syncThreadPriority() {
        Process.setThreadPriority(threadPriority);
    }

    // The page that this async task is associated with
    AsyncTaskPageData.Type dataType;
    int page;
    int threadPriority;
}

/**
 * The Apps/Customize page that displays all the applications, widgets, and shortcuts.
 */
public class AppsCustomizePagedView extends PagedViewWithDraggableItems implements
        View.OnClickListener, View.OnKeyListener, DragSource,
        PagedViewIcon.PressedCallback, PagedViewWidget.ShortPressListener,
        LauncherTransitionable {
    static final String TAG = "AppsCustomizePagedView";

    /**
     * The different content types that this paged view can show.
     */
    public enum ContentType {
        Applications,
        Widgets
    }
    private ContentType mContentType = ContentType.Applications;

    // Refs
    private Launcher mLauncher;
    private DragController mDragController;
    private final LayoutInflater mLayoutInflater;
    private final PackageManager mPackageManager;

    // Save and Restore
    private int mSaveInstanceStateItemIndex = -1;
    private PagedViewIcon mPressedIcon;

    // Content
    private ArrayList<AppInfo> mApps;
    /** Every app of the drawer, sorted; {@link #mApps} is what shows of them (the search field of F3 narrows it). */
    private ArrayList<AppInfo> mAllApps = new ArrayList<AppInfo>();
    /** What was typed in the search field; empty shows every app. */
    private String mQuery = "";
    private ArrayList<Object> mWidgets;
    /** The picker received its first result, even if there were no matching widgets. */
    private boolean mWidgetsListed;

    // Caching
    private Canvas mCanvas;
    private IconCache mIconCache;

    // Dimens
    private int mContentWidth, mContentHeight;
    private int mWidgetCountX, mWidgetCountY;
    private int mWidgetWidthGap, mWidgetHeightGap;
    private PagedViewCellLayout mWidgetSpacingLayout;
    private int mNumAppsPages;
    private int mNumWidgetPages;

    // Relating to the scroll and overscroll effects
    Workspace.ZInterpolator mZInterpolator = new Workspace.ZInterpolator(0.5f);
    private static float CAMERA_DISTANCE = 6500;
    private static float TRANSITION_SCALE_FACTOR = 0.74f;
    private static float TRANSITION_PIVOT = 0.65f;
    private static float TRANSITION_MAX_ROTATION = 22;
    private static final boolean PERFORM_OVERSCROLL_ROTATION = true;
    private AccelerateInterpolator mAlphaInterpolator = new AccelerateInterpolator(0.9f);
    private DecelerateInterpolator mLeftScreenAlphaInterpolator = new DecelerateInterpolator(4);

    public static boolean DISABLE_ALL_APPS = false;

    // Previews & outlines
    ArrayList<AppsCustomizeAsyncTask> mRunningTasks;
    private static final int sPageSleepDelay = 200;

    private Runnable mInflateWidgetRunnable = null;
    private Runnable mBindWidgetRunnable = null;
    static final int WIDGET_NO_CLEANUP_REQUIRED = -1;
    static final int WIDGET_PRELOAD_PENDING = 0;
    static final int WIDGET_BOUND = 1;
    static final int WIDGET_INFLATED = 2;
    int mWidgetCleanupState = WIDGET_NO_CLEANUP_REQUIRED;
    int mWidgetLoadingId = -1;
    PendingAddWidgetInfo mCreateWidgetInfo = null;
    private boolean mDraggingWidget = false;

    private Toast mWidgetInstructionToast;

    // Deferral of loading widget previews during launcher transitions
    private boolean mInTransition;
    private ArrayList<AsyncTaskPageData> mDeferredSyncWidgetPageItems =
        new ArrayList<AsyncTaskPageData>();
    private ArrayList<Runnable> mDeferredPrepareLoadWidgetPreviewsTasks =
        new ArrayList<Runnable>();

    private Rect mTmpRect = new Rect();

    // Used for drawing shortcut previews
    BitmapCache mCachedShortcutPreviewBitmap = new BitmapCache();
    PaintCache mCachedShortcutPreviewPaint = new PaintCache();
    CanvasCache mCachedShortcutPreviewCanvas = new CanvasCache();

    // Used for drawing widget previews
    CanvasCache mCachedAppWidgetPreviewCanvas = new CanvasCache();
    RectCache mCachedAppWidgetPreviewSrcRect = new RectCache();
    RectCache mCachedAppWidgetPreviewDestRect = new RectCache();
    PaintCache mCachedAppWidgetPreviewPaint = new PaintCache();

    WidgetPreviewLoader mWidgetPreviewLoader;

    private boolean mDrawerLayoutPending;
    private boolean mInBulkBind;
    private boolean mNeedToUpdatePageCountsAndInvalidateData;
   
    private static String[] containsWidgets = {"com.syu.music.MAppWidget"};
    private Helpers helpers = new Helpers();

    public AppsCustomizePagedView(Context context, AttributeSet attrs) {
        super(context, attrs);
        StartupTiming.Layout profile = context instanceof Launcher home ? home.startupLayout : null;
        long start = profile == null ? 0 : android.os.SystemClock.uptimeMillis();
        mLayoutInflater = LayoutInflater.from(context);
        mPackageManager = context.getPackageManager();
        mApps = new ArrayList<AppInfo>();
        mWidgets = new ArrayList<Object>();
        mIconCache = (LauncherAppState.getInstance()).getIconCache();
        mCanvas = new Canvas();
        mRunningTasks = new ArrayList<AppsCustomizeAsyncTask>();

        // Save the default widget preview background
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.AppsCustomizePagedView, 0, 0);
        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
        mWidgetWidthGap = mWidgetHeightGap = grid.edgeMarginPx;
        mWidgetCountX = a.getInt(R.styleable.AppsCustomizePagedView_widgetCountX, 2);
        mWidgetCountY = a.getInt(R.styleable.AppsCustomizePagedView_widgetCountY, 2);
        a.recycle();
        mWidgetSpacingLayout = new PagedViewCellLayout(getContext());

        // The padding on the non-matched dimension for the default widget preview icons
        // (top + bottom)
        mFadeInAdjacentScreens = false;

        // Unless otherwise specified this view is important for accessibility.
        if (getImportantForAccessibility() == View.IMPORTANT_FOR_ACCESSIBILITY_AUTO) {
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        }
        if (profile != null) {
            long now = android.os.SystemClock.uptimeMillis();
            profile.drawerInflated += now - start;
            profile.throughDrawer = now - profile.inflateAt;
            profile.throughDrawerCpu = StartupTiming.cpuMillis() - profile.inflateCpu;
        }
    }

    @Override
    protected void init() {
        super.init();
        mCenterPagesVertically = false;

        Context context = getContext();
        Resources r = context.getResources();
        setDragSlopeThreshold(r.getInteger(R.integer.config_appsCustomizeDragSlopeThreshold)/100f);
    }

    /** Returns the item index of the center item on this page so that we can restore to this
     *  item index when we rotate. */
    private int getMiddleComponentIndexOnCurrentPage() {
        int i = -1;
        if (getPageCount() > 0) {
            int currentPage = getCurrentPage();
            if (mContentType == ContentType.Applications) {
                AppsCustomizeCellLayout layout = (AppsCustomizeCellLayout) getPageAt(currentPage);
                ShortcutAndWidgetContainer childrenLayout = layout.getShortcutsAndWidgets();
                int numItemsPerPage = mCellCountX * mCellCountY;
                int childCount = childrenLayout.getChildCount();
                if (childCount > 0) {
                    i = (currentPage * numItemsPerPage) + (childCount / 2);
                }
            } else if (mContentType == ContentType.Widgets) {
                int numApps = mApps.size();
                PagedViewGridLayout layout = (PagedViewGridLayout) getPageAt(currentPage);
                int numItemsPerPage = mWidgetCountX * mWidgetCountY;
                int childCount = layout.getChildCount();
                if (childCount > 0) {
                    i = numApps +
                        (currentPage * numItemsPerPage) + (childCount / 2);
                }
            } else {
                throw new RuntimeException("Invalid ContentType");
            }
        }
        return i;
    }

    /** Get the index of the item to restore to if we need to restore the current page. */
    int getSaveInstanceStateIndex() {
        if (mSaveInstanceStateItemIndex == -1) {
            mSaveInstanceStateItemIndex = getMiddleComponentIndexOnCurrentPage();
        }
        return mSaveInstanceStateItemIndex;
    }

    /** Returns the page in the current orientation which is expected to contain the specified
     *  item index. */
    int getPageForComponent(int index) {
        if (index < 0) return 0;

        if (index < mApps.size()) {
            int numItemsPerPage = mCellCountX * mCellCountY;
            return (index / numItemsPerPage);
        } else {
            int numItemsPerPage = mWidgetCountX * mWidgetCountY;
            return (index - mApps.size()) / numItemsPerPage;
        }
    }

    /** Restores the page for an item at the specified index */
    void restorePageForIndex(int index) {
        if (index < 0) return;
        mSaveInstanceStateItemIndex = index;
    }

    private void updateWidgetPageCount() {
        mNumWidgetPages = (int) Math.ceil(mWidgets.size() /
                (float) (mWidgetCountX * mWidgetCountY));
    }

    private void updatePageCounts() {
        updateWidgetPageCount();
        if (mTabLists != null) {
            // Every tab's pages one after another (TabPages): a swipe to the next tab is a page's scroll
            int[] counts = new int[mTabLists.size()];
            for (int t = 0; t < counts.length; t++) {
                counts[t] = mTabLists.get(t).size();
            }
            mTabPages = TabPages.of(counts, mCellCountX * mCellCountY);
            mNumAppsPages = mTabPages.total();
        } else {
            mTabPages = null;
            mNumAppsPages = (int) Math.ceil((float) mApps.size() / (mCellCountX * mCellCountY));
        }
    }

    /**
     * "Rows" or "Columns" of "App drawer" changed (F1): the pages are made again for the new grid, when it is another one.
     */
    void refreshGrid() {
        LauncherAppState app = LauncherAppState.getInstanceNoCreate();
        if (app == null || app.getDynamicGrid() == null || mWidgetSpacingLayout == null) {
            return;
        }
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
        grid.updateAllAppsGrid(getResources());
        mBadgeRoom = null;
        ensureDrawerGeometry(grid);
        mDrawerPagesDirty = true;
        requestLayout();
        syncVertical();
    }

    private DrawerBadgeRoom mBadgeRoom;
    private int mDrawerIconHeight;
    private float mDrawerTextSp;
    private int mDrawerContentHeight;
    private int mDrawerSide;
    private boolean mDrawerPagesDirty;

    private void ensureDrawerGeometry(DeviceProfile grid) {
        int icon = Math.max(0, Math.round(Utilities.sIconTextureHeight * HomePrefs.of(getContext()).getInt("drawer_icon_scale",100) / 100f));
        float textSp = grid.labelTextSizeSp();
        if (mBadgeRoom != null && mDrawerIconHeight == icon && mDrawerTextSp == textSp) {
            return;
        }
        mDrawerIconHeight = icon;
        mDrawerTextSp = textSp;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        DrawerTopGeometry top = AppSearchBar.topGeometry(getContext());
        BadgeStyle style = BadgeModel.get().style(getContext());
        mBadgeRoom = new DrawerBadgeRoom(icon, style.enabled, style.position, dm.density,
                top.labelGap(), top.gap());
        mDrawerSide = ScrollerSize.sidePadding(mPageLayoutPaddingLeft, mPageLayoutPaddingRight,
                ScrollerSize.drawerBand(dm.widthPixels, dm.heightPixels, dm.density));

        // Measure the actual single-line label style, including font scaling and font padding.
        PagedViewIcon sample = (PagedViewIcon) mLayoutInflater.inflate(R.layout.apps_customize_application, this, false);
        sample.setLabelLayout(textSp, mBadgeRoom.labelGap);
        Drawable picture = new android.graphics.drawable.ColorDrawable();
        picture.setBounds(0, 0, icon, icon);
        sample.setCompoundDrawables(null, picture, null, null);
        sample.setLabel("Ag");
        sample.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
        mDrawerContentHeight = sample.getMeasuredHeight();
    }

    protected void onDataReady(int width, int height) {
        if (mWidgetPreviewLoader == null) {
            mWidgetPreviewLoader = new WidgetPreviewLoader(mLauncher);
        }

        mWidgetSpacingLayout.setPadding(mPageLayoutPaddingLeft, mPageLayoutPaddingTop,
                mPageLayoutPaddingRight, mPageLayoutPaddingBottom);
        updatePageCounts();

        // Force a measure to update recalculate the gaps
        int widthSpec = MeasureSpec.makeMeasureSpec(mContentWidth, MeasureSpec.AT_MOST);
        int heightSpec = MeasureSpec.makeMeasureSpec(mContentHeight, MeasureSpec.AT_MOST);
        mWidgetSpacingLayout.measure(widthSpec, heightSpec);

        AppsCustomizeTabHost host = (AppsCustomizeTabHost) getTabHost();
        final boolean hostIsTransitioning = host.isTransitioning();

        // Restore the page: in its tab, when the tabs' pages follow one another
        int page = getPageForComponent(mSaveInstanceStateItemIndex);
        if (mTabPages != null) {
            int tab = currentTabIndex();
            page = mTabPages.firstPage(tab) + Math.min(Math.max(0, page), mTabPages.pagesOf(tab) - 1);
        }
        invalidatePageData(Math.max(0, page), hostIsTransitioning);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        if (width <= 0 || height <= 0) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }
        DeviceProfile grid = LauncherAppState.getInstance().getDynamicGrid().getDeviceProfile();
        int rows = grid.allAppsNumRows;
        int cols = grid.allAppsNumCols;
        boolean apps = mContentType == ContentType.Applications;
        if (apps) {
            ensureDrawerGeometry(grid);
            SharedPreferences prefs = HomePrefs.of(getContext());
            GridMargins.Sides margins = GridMargins.sides(prefs, GridMargins.DRAWER);
            int across = width - 2 * mDrawerSide;
            int down = height - mPageLayoutPaddingTop - mBadgeRoom.firstRowTop
                    - mPageLayoutPaddingBottom - mInsets.top - mInsets.bottom;
            setPadding(mDrawerSide + GridMargins.pixels(across, margins.left()),
                    mPageLayoutPaddingTop + mBadgeRoom.firstRowTop + GridMargins.pixels(down, margins.top()),
                    mDrawerSide + GridMargins.pixels(across, margins.right()),
                    mPageLayoutPaddingBottom + GridMargins.pixels(down, margins.bottom()));
        } else {
            setPadding(grid.edgeMarginPx, 2 * grid.edgeMarginPx, grid.edgeMarginPx, 2 * grid.edgeMarginPx);
        }
        mContentWidth = Math.max(0, width - getPaddingLeft() - getPaddingRight());
        mContentHeight = Math.max(0, height - getPaddingTop() - getPaddingBottom() - mInsets.top - mInsets.bottom);
        if (apps && mContentHeight > 0) {
            // CellLayout divides the whole page among these rows, including the last, partial page of apps.
            rows = DrawerRows.pageRows(mContentHeight, rows, mDrawerContentHeight + mBadgeRoom.rowGap);
        }
        boolean rebuild = mCellCountX != cols || mCellCountY != rows || (apps && mDrawerPagesDirty);
        int oldCapacity = mCellCountX * mCellCountY;
        mCellCountX = cols;
        mCellCountY = rows;
        if (apps) {
            mDrawerPagesDirty = false;
        }
        if (!isDataReady()) {
            // The picker is queried later. The horizontal drawer can already show its apps.
            if (apps ? !mDrawerLayoutPending && !mApps.isEmpty() : !mWidgets.isEmpty()) {
                setDataIsReady();
                setMeasuredDimension(width, height);
                onDataReady(width, height);
            }
        } else if (rebuild) {
            int current = Math.max(0, getCurrentPage());
            int tab = mTabPages == null ? 0 : mTabPages.tabOf(current);
            int index = mTabPages == null ? current * oldCapacity : mTabPages.offsetOf(current);
            updatePageCounts();
            int page = index / Math.max(1, rows * cols);
            if (mTabPages != null) {
                page = mTabPages.firstPage(tab) + Math.min(page, mTabPages.pagesOf(tab) - 1);
            }
            setMeasuredDimension(width, height);
            invalidatePageData(apps ? page : current, false);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }    

    private boolean isFilterWidgets(String appName) {
        for (int i = 0; i < containsWidgets.length; i++) {
            if (appName.contains(containsWidgets[i])) {
                return true;
            }
        }
        return false;
    }

    public void onPackagesUpdated(ArrayList<Object> widgetsAndShortcuts) {
        if (LauncherApplication.isFytDevice() && FytStartupConfig.deferPicker(() -> {
            if (mLauncher != null && mLauncher == Launcher.getLauncher() && !mLauncher.isDestroyed()
                    && !mLauncher.isFinishing() && mLauncher.findViewById(R.id.apps_customize_pane_content) == this) {
                onPackagesUpdated(widgetsAndShortcuts);
            }
        })) return;
        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();

        // Get the list of widgets and shortcuts
        ArrayList<Object> next = new ArrayList<>();
        for (Object o : widgetsAndShortcuts) {
            if (o instanceof AppWidgetProviderInfo widget) {
                if (app.shouldShowAppOrWidgetProvider(widget.provider) && !isFilterWidgets(widget.provider.getClassName()) && (Config.CUSTOMER_ID != 8 || (!widget.provider.getPackageName().contains("antutu") && !widget.provider.getPackageName().contains("ludashi"))))  {
                    Launcher.fillWidgetSize(widget);
                    if (widget.minWidth > 0 && widget.minHeight > 0) {
                        // Ensure that all widgets we show can be added on a workspace of this size
                        int[] spanXY = Launcher.getSpanForWidget(mLauncher, widget);
                        int[] minSpanXY = Launcher.getMinSpanForWidget(mLauncher, widget);
                        int minSpanX = Math.min(spanXY[0], minSpanXY[0]);
                        int minSpanY = Math.min(spanXY[1], minSpanXY[1]);
                        if (minSpanX <= (int) grid.numColumns && minSpanY <= (int) grid.numRows) {
                            Boolean bFlag = true;
                            if (!LauncherApplication.sApp.getResources().getBoolean(R.bool.apps_widget_design) && widget.provider.getPackageName() != null && widget.provider.getPackageName().contains("com.android.launcher")) {
                                bFlag = false;
                            }
                            if (bFlag.booleanValue()) {
                                if (widget.provider.getPackageName().contains("com.android.launcher")) {
                                    int a = LauncherApplication.sApp.getResources().getInteger(R.integer.apps_launcher_packagename);
                                    String widgetpackagename = "com.android.launcher" + a;
                                    if (widget.provider.getPackageName().contains(widgetpackagename)) {
                                        next.add(widget);
                                    }
                                } else {
                                    next.add(widget);
                                }
                            }
                        } else {
                            Log.e(TAG, "Widget " + widget.provider + " can not fit on this device (" +
                                  widget.minWidth + ", " + widget.minHeight + ")");
                        }
                    } else {
                        Log.e(TAG, "Widget " + widget.provider + " has invalid dimensions (" +
                              widget.minWidth + ", " + widget.minHeight + ")");
                    }
                }
            } else {
                // just add shortcuts
                next.add(o);
            }
        }
        // LauncherModel.PackageUpdatedTask reports every package it hears of, and a wake brings
        // bluetooth, gms and wellbeing "updating" again: the list is the same then, and rebuilding
        // the pages for it was done twice in a row (capture 26-10-2026 19:43:08 and 19:43:31).
        if (mWidgetsListed && sameWidgets(mWidgets, next)) {
            Log.d(TAG, "onPackagesUpdated: the same " + next.size() + " widgets and shortcuts, pages kept");
            return;
        }
        mWidgets.clear();
        mWidgets.addAll(next);
        mWidgetsListed = true;
        if (mContentType == ContentType.Widgets) {
            updatePageCountsAndInvalidateData();
        } else {
            // setContentType builds the picker from this list. Keep the current app pages.
            updateWidgetPageCount();
        }
    }

    /**
     * Whether an app has a widget or a shortcut in the drawer's list of widgets (the item menu's Widgets, round 35);
     * null while that list has not been loaded yet.
     */
    Boolean offersWidgets(String packageName) {
        if (!mWidgetsListed || packageName == null) {
            return mWidgetsListed ? Boolean.FALSE : null;
        }
        for (Object widget : mWidgets) {
            if (packageName.equals(mWidgetsListHost.packageOf(widget))) {
                return Boolean.TRUE;
            }
        }
        return Boolean.FALSE;
    }

    /**
     * An app's name as the drawer shows it, or null when the drawer does not have the app: no call to the package
     * manager, so the main thread reads nothing from the disk (the notifications dialog, round 35).
     */
    CharSequence appTitle(String packageName) {
        if (packageName == null) {
            return null;
        }
        for (AppInfo app : mAllApps) {
            if (packageName.equals(app.getPackageName()) && app.title != null && app.title.length() > 0) {
                return app.title;
            }
        }
        return null;
    }

    /** Opens an app's row in the list of widgets (the item menu's Widgets); a layout without that list keeps its pages. */
    void openWidgetsOf(String packageName) {
        WidgetsListView list = widgetsList();
        if (list != null) {
            list.openApp(packageName);
        }
    }

    /** The same providers and shortcut activities in the same order. */
    static boolean sameWidgets(java.util.List<Object> current, java.util.List<Object> next) {
        if (current.size() != next.size()) return false;
        for (int i = 0; i < next.size(); i++) {
            if (!widgetKey(current.get(i)).equals(widgetKey(next.get(i)))) return false;
        }
        return true;
    }

    private static String widgetKey(Object o) {
        if (o instanceof AppWidgetProviderInfo widget && widget.provider != null) {
            return widget.provider.flattenToString();
        }
        if (o instanceof android.content.pm.ResolveInfo info && info.activityInfo != null) {
            return info.activityInfo.packageName + "/" + info.activityInfo.name;
        }
        // Not known to identify itself: never equal to another object, so the pages are rebuilt.
        return "?" + System.identityHashCode(o);
    }

    public void setBulkBind(boolean bulkBind) {
        if (bulkBind) {
            mInBulkBind = true;
        } else {
            mInBulkBind = false;
            if (mNeedToUpdatePageCountsAndInvalidateData) {
                updatePageCountsAndInvalidateData();
            }
        }
    }

    public void updatePageCountsAndInvalidateData() {
        mDrawerLayoutPending = false;
        if (mInBulkBind) {
            mNeedToUpdatePageCountsAndInvalidateData = true;
        } else {
            updatePageCounts();
            invalidateOnDataChange();
            mNeedToUpdatePageCountsAndInvalidateData = false;
        }
        syncVertical();
    }

    // ---- the drawer scrolling vertically (F2: AppsVerticalView), the default; the pager is the horizontal one

    private AppsVerticalView mVertical;

    private AppsVerticalView vertical() {
        if (mVertical == null) {
            AppsCustomizeTabHost host = getTabHost();
            View found = host == null ? null : host.findViewById(R.id.apps_vertical);
            if (found instanceof AppsVerticalView) {
                mVertical = (AppsVerticalView) found;
                mVertical.setTabSwipe(mTabSwipe);
                mVertical.setDismissListener(this::dismissBySwipe);
                mVertical.setCloseDrag(new AppsVerticalView.CloseDrag() {
                    @Override
                    public boolean begin(float rawY, long time) {
                        return mayDismissBySwipe() && mLauncher.beginAllAppsCloseDrag(rawY, time);
                    }

                    @Override
                    public void follow(android.view.MotionEvent event) {
                        mLauncher.dragAllApps(event);
                    }
                });
                mVertical.setHost(new AppsVerticalView.Host() {
                    @Override
                    public void onIconClick(View icon) {
                        AppsCustomizePagedView.this.onClick(icon);
                    }

                    @Override
                    public boolean onIconLongClick(View icon) {
                        if (icon.getTag() instanceof DrawerFolderItem folder) {
                            return !folder.canCopy() || beginVerticalDrag(icon);
                        }
                        // The item menu first; the drag starts when the finger moves on (dragFromItemMenu)
                        mMenuFromVertical = true;
                        if (mLauncher.openDrawerItemMenu(icon)) {
                            return true;
                        }
                        return beginVerticalDrag(icon);
                    }

                    @Override
                    public void onIconTouch(View icon, android.view.MotionEvent event) {
                        if (event.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                            // The pager's dragging state is cleared by a touch on the pager only: a touch in the list
                            // clears it too, or the pager would not scroll after a drag from the list
                            cancelDragging();
                        }
                        AppsCustomizePagedView.this.onTouch(icon, event);
                    }

                    @Override
                    public PagedViewIcon.PressedCallback pressedCallback() {
                        return AppsCustomizePagedView.this;
                    }
                });
            }
        }
        return mVertical;
    }

    private AppSearchBar mSearch;

    /** The search field at the top of the drawer (F3): shown with "App drawer: Search bar" on, for the apps. */
    private void syncSearch() {
        if (mSearch == null) {
            AppsCustomizeTabHost host = getTabHost();
            View found = host == null ? null : host.findViewById(R.id.apps_search);
            if (found instanceof AppSearchBar) {
                mSearch = (AppSearchBar) found;
                mSearch.setListener(query -> setQuery(query));
            }
        }
        if (mSearch == null) {
            return;
        }
        SharedPreferences prefs = HomePrefs.of(getContext());
        boolean wanted = mContentType == ContentType.Applications && !DISABLE_ALL_APPS
                && CreatorPrefs.of(prefs).getBoolean(Keys.ALL_APPS_SEARCH, false);
        mSearch.setVisibility(wanted ? View.VISIBLE : View.GONE);
        applySpacing();
        if (!wanted && !mQuery.isEmpty()) {
            mSearch.clear();
            setQuery("");
        }
    }

    /** Closing the drawer empties the search field. */
    private void clearSearch() {
        if (mSearch != null) {
            mSearch.clear();
        }
        setQuery("");
    }

    // ---- the drawer's tabs (F6: DrawerTabs, DrawerTabStrip)

    private DrawerTabs mTabs = new DrawerTabs();
    private DrawerFolders mFolders = new DrawerFolders();
    boolean dismissDrawerFolder() {
        DragLayer layer = mLauncher == null ? null : mLauncher.getDragLayer();
        if (layer == null || layer.drawerFolder == null) return false;
        layer.drawerFolder.dismiss();
        return true;
    }

    /** The tab the drawer shows; the main tab again when the one chosen is gone (deleted in the settings). */
    private int mTabId = DrawerTabs.MAIN;
    private DrawerTabStrip mStrip;
    /** What the drawer shows of the tabs when it was last made: the model and the tab, to tell a change. */
    private String mTabsKey = "";

    private List<String> installedPackages() {
        List<String> packages = new ArrayList<>();
        for (AppInfo info : mAllApps) {
            String pkg = info.getPackageName();
            if (pkg != null && !pkg.isEmpty()) {
                packages.add(pkg);
            }
        }
        return packages;
    }

    /** Reads the tabs and the hidden apps; with "Stock layout" the model is the one with only the main tab. */
    private void loadTabs() {
        SharedPreferences prefs = HomePrefs.of(getContext());
        mTabs = DrawerTabsStore.load(prefs, installedPackages());
        mFolders = DrawerFolders.load(prefs, mTabs);
        if (!mTabs.ids().contains(mTabId)) {
            mTabId = DrawerTabs.MAIN;
        }
    }

    /**
     * The pager's apps, tab by tab in the strip's order, while the horizontal drawer shows every tab's pages one after
     * another (TabPages); null otherwise: the vertical drawer, one tab, the widgets, or a search (which looks in the tab
     * that is shown).
     */
    private List<List<AppInfo>> mTabLists;
    private TabPages mTabPages;

    private boolean continuousTabs() {
        return mContentType == ContentType.Applications && !DISABLE_ALL_APPS && mStripShown && mTabs.count() >= 2
                && (mQuery == null || mQuery.isEmpty()) && !verticalWanted();
    }

    /**
     * "App drawer: Infinite scroll" (the owner, 2026-12-23) as it was when the last touch came down. Only a touch reads it,
     * so the drawer is made, filled and opened as without it (claude/STARTUP_PROTECTION.md).
     */
    private boolean mInfinite;

    private boolean infiniteWanted() {
        return HomePrefs.of(getContext()).getBoolean(Keys.DRAWER_INFINITE_SCROLL, false);
    }

    /** A touch came down: the pages go round their ends from here on, or no longer. */
    private void readInfiniteScroll() {
        boolean wanted = mContentType == ContentType.Applications && getVisibility() == View.VISIBLE && infiniteWanted();
        if (wanted == mInfinite) return;
        mInfinite = wanted;
        // The pages past the ends are filled before a finger can bring them
        if (circularEnabled()) loadAssociatedPages(getCurrentPage());
    }

    /** During a search in a tab the swipe past the last page goes to the next tab, not to the first page. */
    @Override
    protected boolean circularEnabled() {
        return mInfinite && mContentType == ContentType.Applications && getChildCount() > 1
                && (mTabPages != null || !tabsShown());
    }

    private boolean tabsShown() {
        return mStrip != null && mStrip.getVisibility() == View.VISIBLE && mStrip.count() >= 2;
    }

    /** The first and the last page side by side, while the pages go round their ends. */
    private boolean atSeam() {
        return circularEnabled() && (mOverScrollX < 0 || mOverScrollX > mMaxScrollX);
    }

    @Override
    protected void loadAssociatedPages(int page, boolean immediateAndOnly) {
        int count = getChildCount();
        if (!circularEnabled() || !mContentIsRefreshable || page < 0 || page >= count
                || count <= sLookBehindPageCount + sLookAheadPageCount + 1) {
            super.loadAssociatedPages(page, immediateAndOnly);
            return;
        }
        for (int i = 0; i < count; i++) {
            if (PageWindow.holds(i, page, count, sLookAheadPageCount, true)) continue;
            Page layout = (Page) getPageAt(i);
            if (layout.getPageChildCount() > 0) layout.removeAllViewsOnPage();
            mDirtyPageContent.set(i, true);
        }
        for (int i = 0; i < count; i++) {
            if (i != page && immediateAndOnly || !mDirtyPageContent.get(i)
                    || !PageWindow.holds(i, page, count, sLookAheadPageCount, true)) continue;
            syncPageItems(i, i == page && immediateAndOnly);
            mDirtyPageContent.set(i, false);
        }
    }

    /**
     * PagedView centres its pages. With "Split margins" the sides can differ, and the pages go to their own side; the
     * scroll of each page stays as it is.
     */
    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        int shift = (getPaddingLeft() - getPaddingRight()) / 2;
        if (shift == 0 || !isDataReady()) return;
        for (int i = 0; i < getChildCount(); i++) {
            View page = getChildAt(i);
            if (page.getVisibility() != GONE) page.offsetLeftAndRight(shift);
        }
    }

    /** The place of the tab shown now in the strip. */
    private int currentTabIndex() {
        return Math.max(0, mTabs.ids().indexOf(mTabId));
    }

    /** The apps of a tab: the hidden ones never, and in another tab only the tab's own. */
    private List<AppInfo> inTab(int tabId, List<AppInfo> all) {
        return DrawerFolderItem.merge(tabApps(tabId, all), all, mTabs, mFolders, tabId);
    }

    private List<AppInfo> tabApps(int tabId, List<AppInfo> all) {
        if (mTabs.hidden().isEmpty() && !mTabs.hasStrip()) {
            return all;
        }
        List<String> packages = new ArrayList<>(all.size());
        for (AppInfo info : all) {
            packages.add(info.getPackageName());
        }
        Set<String> allowed = new HashSet<>(mTabs.appsOf(tabId, packages));
        List<AppInfo> shown = new ArrayList<>(all.size());
        for (AppInfo info : all) {
            if (allowed.contains(info.getPackageName())) {
                shown.add(info);
            }
        }
        return shown;
    }

    private DrawerTabStrip strip() {
        if (mStrip == null) {
            AppsCustomizeTabHost host = getTabHost();
            View found = host == null ? null : host.findViewById(R.id.apps_tab_strip);
            if (found instanceof DrawerTabStrip) {
                mStrip = (DrawerTabStrip) found;
                mStrip.setListener(new DrawerTabStrip.Listener() {
                    @Override
                    public void onTabSelected(int id) {
                        showTab(id, false);
                    }

                    @Override
                    public void onSelectedTabTapped(int id) {
                        editTab(id);
                    }
                });
            }
        }
        return mStrip;
    }

    /**
     * The tabs as the settings have them now: the strip is shown with two tabs or more, above or below the apps; the
     * apps are those of the tab. Nothing is made again when nothing of the tabs changed since the last time.
     */
    void syncTabs() {
        syncTabs(false);
    }

    /**
     * As {@link #syncTabs()}; {@code opening}: the drawer is being opened, and opens on the first tab of the list, or on
     * the main tab with "Always open the main tab" (DrawerTabs.openingTab, the owner, 2026-12-03), not on the tab shown
     * last.
     */
    private void syncTabs(boolean opening) {
        loadTabs();
        SharedPreferences prefs = HomePrefs.of(getContext());
        if (opening) {
            int tab = DrawerTabs.openingTab(mTabs.ids(),
                    CreatorPrefs.of(prefs).getBoolean(Keys.DRAWER_OPEN_ON_MAIN, false));
            if (tab != mTabId) {
                Log.d(TAG, "Drawer opens on the tab " + tab + " (shown last: " + mTabId + ")");
                mTabId = tab;
            }
        }
        boolean top = !"bottom".equals(CreatorPrefs.of(prefs).getString(Keys.DRAWER_TAB_BAR_POSITION, "top"));
        DrawerTabStrip strip = strip();
        boolean wanted = strip != null && mContentType == ContentType.Applications && !DISABLE_ALL_APPS && mTabs.hasStrip();
        if (strip != null) {
            if (wanted) {
                placeStrip(strip, top);
                List<Integer> ids = mTabs.ids();
                List<String> names = new ArrayList<>(ids.size());
                for (int id : ids) {
                    names.add(tabName(id));
                }
                strip.setAccent(ThemeAccent.color(getContext()));
                strip.setTabs(ids, names, Math.max(0, ids.indexOf(mTabId)));
            }
            strip.setVisibility(wanted ? View.VISIBLE : View.GONE);
        }
        mStripOnTop = top;
        mStripShown = wanted;
        applySpacing();
        String key = tabsKey();
        boolean continuous = continuousTabs();
        if (!key.equals(mTabsKey) || continuous != (mTabLists != null)) {
            mTabsKey = key;
            applyFilter();
            updatePageCountsAndInvalidateData();
        }
        if (mTabPages != null && getPageCount() > 0 && mTabPages.tabOf(getCurrentPage()) != currentTabIndex()) {
            // The tab shown is on its first page: the one the drawer opens on, or one chosen in the settings
            setCurrentPage(Math.min(getPageCount() - 1, mTabPages.firstPage(currentTabIndex())));
        }
    }

    private boolean mStripOnTop = true;
    private boolean mStripShown;

    private String tabsKey() {
        return mTabs.serialize() + "|" + mFolders.serialize() + "|" + mTabId + "|" + mStripOnTop + "|" + mStripShown;
    }

    private String tabName(int id) {
        return mTabs.nameOf(id, getContext().getString(R.string.drawer_tab_main),
                getContext().getString(R.string.drawer_tab_default));
    }

    /** One gap between the search bar, the strip and the apps (DrawerSpacing), as they are shown now. */
    private void applySpacing() {
        AppsCustomizeTabHost host = getTabHost();
        View content = host == null ? null : host.findViewById(android.R.id.tabcontent);
        if (content == null) {
            return;
        }
        boolean search = mSearch != null && mSearch.getVisibility() == View.VISIBLE;
        boolean strip = mStrip != null && mStrip.getVisibility() == View.VISIBLE;
        // The gap of the drawer's top: as on the A55 on every screen (DrawerTopGeometry)
        int gap = AppSearchBar.topGeometry(getContext()).gap();
        DrawerSpacing spacing = DrawerSpacing.of(search, strip, mStripOnTop, gap);
        if (mSearch != null) {
            mSearch.setPadding(mSearch.getPaddingLeft(), mSearch.getPaddingTop(), mSearch.getPaddingRight(),
                    spacing.searchBottom);
        }
        if (mStrip != null) {
            margins(mStrip, spacing.stripTop, spacing.stripBottom);
        }
        margins(content, spacing.appsTop, spacing.appsBottom);
        logTop(content);
    }

    private String mTopLogged;

    /**
     * One line with where the drawer's top lies once it is laid out (the status bar's inset, the search bar, the strip,
     * the apps), when it changed: to see on the 7862 whether the drawer lies under its status bar (round 32).
     */
    private void logTop(View content) {
        content.post(() -> {
            AppsCustomizeTabHost host = getTabHost();
            String line = "Drawer top: inset " + (host == null ? "?" : host.insetTop())
                    + ", search " + frame(mSearch) + ", strip " + frame(mStrip) + ", apps from " + onScreenTop(content)
                    + " (screen unit " + AppSearchBar.topGeometry(getContext()).unit + " px)";
            if (!line.equals(mTopLogged)) {
                mTopLogged = line;
                Log.i(TAG, line);
            }
        });
    }

    private static String frame(View view) {
        if (view == null || view.getVisibility() != View.VISIBLE) {
            return "none";
        }
        return onScreenTop(view) + "+" + view.getHeight();
    }

    private static int onScreenTop(View view) {
        int[] at = new int[2];
        view.getLocationOnScreen(at);
        return at[1];
    }

    private static void margins(View view, int top, int bottom) {
        if (!(view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) {
            return;
        }
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        if (lp.topMargin != top || lp.bottomMargin != bottom) {
            lp.topMargin = top;
            lp.bottomMargin = bottom;
            view.setLayoutParams(lp);
        }
    }

    /** The strip above the apps or below them: its place among the pane's children. */
    private static void placeStrip(DrawerTabStrip strip, boolean top) {
        strip.setBarOnTop(top);
        if (!(strip.getParent() instanceof ViewGroup)) {
            return;
        }
        ViewGroup parent = (ViewGroup) strip.getParent();
        View content = parent.findViewById(android.R.id.tabcontent);
        if (content == null) {
            return;
        }
        boolean above = parent.indexOfChild(strip) < parent.indexOfChild(content);
        if (top && !above) {
            parent.removeView(strip);
            parent.addView(strip, parent.indexOfChild(content));
        } else if (!top && above) {
            parent.removeView(strip);
            parent.addView(strip);
        }
    }

    /** Shows a tab: its apps, from the first page (or the last one, when a drag past the first page came here). */
    private void showTab(int id, boolean lastPage) {
        if (id == mTabId || !mTabs.ids().contains(id)) {
            return;
        }
        if (mTabPages != null && mTabLists != null && getVisibility() == View.VISIBLE) {
            // Every tab's pages are in the pager: the pages slide to the tab's first, as from page to page
            // A tap shows the tab's first page at once; sliding there went through every page in between (the owner,
            // 2026-11-28). A swipe between tabs still slides (TabPages)
            int index = mTabs.ids().indexOf(id);
            selectTab(index);
            showTabPage(Math.min(getPageCount() - 1, mTabPages.firstPage(index)));
            return;
        }
        if (mLauncher != null && !mLauncher.drawerSliding()) mLauncher.endStatusPeek("drawer tab");
        mTabId = id;
        mTabsKey = tabsKey();
        applyFilter();
        updatePageCountsAndInvalidateData();
        if (mVertical != null) {
            mVertical.scrollToTop();
        }
        DrawerTabStrip strip = strip();
        if (strip != null) {
            strip.select(Math.max(0, mTabs.ids().indexOf(mTabId)), true);
        }
        // The page of the new tab now, with its pages around it filled now: the data were made anew around the page the
        // old tab was on, and the page set only later (a post) was empty until the next swipe loaded it (the owner on the
        // A55, 2026-11-27). Once more after the layout, which the new page count asks for.
        final boolean last = lastPage;
        showTabPage(DrawerTabGeometry.pageAfterTab(last, getPageCount()));
        post(() -> showTabPage(DrawerTabGeometry.pageAfterTab(last, getPageCount())));
    }

    @Override protected void onPageBeginMoving() {
        super.onPageBeginMoving();
        if (mLauncher != null && !mLauncher.drawerSliding()) mLauncher.endStatusPeek("drawer page");
    }

    private void selectTab(int index) {
        if (index < 0 || index >= mTabs.count()) {
            return;
        }
        if (mLauncher != null && !mLauncher.drawerSliding()
                && mTabId != mTabs.ids().get(index)) {
            mLauncher.endStatusPeek("drawer tab");
        }
        mTabId = mTabs.ids().get(index);
        if (mTabLists != null && index < mTabLists.size()) {
            mApps = new ArrayList<>(mTabLists.get(index));
        }
        mTabsKey = tabsKey();
        DrawerTabStrip strip = strip();
        if (strip != null) {
            strip.select(index, true);
        }
    }

    /** The page shown, with the fraction of the way to the next one, from the scroll. */
    private float pagePosition() {
        int count = getChildCount();
        if (count == 0) {
            return 0f;
        }
        int x = getScrollX();
        if (circularEnabled() && (x < 0 || x > mMaxScrollX)) {
            float past = (x < 0 ? -x : x - mMaxScrollX) / (float) Math.max(1, getViewportWidth());
            return (x < 0) != isLayoutRtl() ? -past : count - 1 + past;
        }
        for (int i = 0; i < count - 1; i++) {
            int a = getScrollForPage(i);
            int b = getScrollForPage(i + 1);
            if (x < b) {
                return b > a ? i + (x - a) / (float) (b - a) : i;
            }
        }
        return count - 1;
    }

    /** A page of the tab just shown: there at once, any page animation ended, it and its neighbours filled. */
    private void showTabPage(int page) {
        if (getPageCount() <= 0) {
            return;
        }
        setCurrentPage(page);
        loadAssociatedPages(getCurrentPage());
    }

    /** A tap on the tab that is selected: its dialog, as in the tab creator (the owner, 2026-11-25). */
    private void editTab(int id) {
        final Context context = getContext();
        SharedPreferences prefs = HomePrefs.of(context);
        DrawerTabDialogs.showEdit(context, mTabs, prefs, id, new DrawerTabDialogs.Host() {
            @Override
            public void changed() {
                syncTabs();
            }

            @Override
            public void openApps(int tab) {
                context.startActivity(DrawerAppsFragment.intent(context, tab));
            }
        });
    }

    private final AppsVerticalView.TabSwipe mTabSwipe = new AppsVerticalView.TabSwipe() {
        @Override
        public boolean canSwipe() {
            return tabsShown();
        }

        @Override
        public boolean hasTab(int direction) {
            return nextTab(direction) != mTabs.ids().indexOf(mTabId);
        }

        private int nextTab(int direction) {
            return DrawerTabGeometry.target(mTabs.ids().indexOf(mTabId), direction, mTabs.count(), infiniteWanted());
        }

        @Override
        public List<AppInfo> appsForSwipe(int direction) {
            return filteredApps(mTabs.ids().get(nextTab(direction)));
        }

        @Override
        public void onSwipeProgress(float fraction) {
            if (mStrip != null) {
                float position = mTabs.ids().indexOf(mTabId) - fraction;
                mStrip.followPosition(infiniteWanted() ? DrawerTabGeometry.around(position, mTabs.count()) : position);
            }
        }

        @Override
        public void onSwipeCommit(int direction) {
            showTab(mTabs.ids().get(nextTab(direction)), false);
        }

        @Override
        public void onSwipeCancel() {
            if (mStrip != null) {
                mStrip.select(Math.max(0, mTabs.ids().indexOf(mTabId)), true);
            }
        }
    };

    private float mDownX;
    private float mDownY;
    /**
     * Where the touch came down, on the screen: the lift of a swipe down that moves the drawer (D-145) is judged there,
     * as the pages go down with the finger and their own coordinates hardly change.
     */
    private float mDownRawX;
    private float mDownRawY;
    private long mDownTime;
    private int mDownPage;
    /** The touch began on the pager showing the apps (the horizontal drawer): a swipe down may close the drawer. */
    private boolean mDismissArmed;
    /** Which way the touch goes: only a sideways one moves the pages, only one up or down closes (D-136). */
    private final DrawerAxisLock mAxis = new DrawerAxisLock();
    /** The touch went up or down after the pager had taken it: the pager had its cancel and gets no more of it. */
    private boolean mPagerLetGo;
    /** A closing the finger held kept the search (onLauncherTransitionPrepare): it empties when the drawer is gone. */
    private boolean mClearSearchWhenGone;
    /** The rest of the touch moves the drawer down (D-145): the pages get none of it. */
    private boolean mClosingBySwipe;
    private DrawerSwipeDismiss mCloseFallback;

    /**
     * A swipe down closed the drawer: from the top of the vertical list (AppsVerticalView), or anywhere on the pager (the
     * horizontal drawer). Not while an icon is dragged or its menu is open, or the drawer is moving.
     */
    private void dismissBySwipe() {
        if (!mayDismissBySwipe()) {
            return;
        }
        Log.i(TAG, "Swipe down: the drawer closes");
        mLauncher.closeAllAppsBySwipe();
    }

    /** Whether a swipe down may close the drawer now: its apps shown, no icon dragged, no menu open, nothing moving. */
    private boolean mayDismissBySwipe() {
        if (mLauncher == null || !mLauncher.isAllAppsVisible() || mContentType != ContentType.Applications) {
            return false;
        }
        if (mLauncher.getWorkspace() == null || mLauncher.getWorkspace().isSwitchingState()) {
            return false;
        }
        DragController drag = mLauncher.getDragController();
        return !((drag != null && drag.isDragging()) || mLauncher.isItemMenuShowing());
    }

    /**
     * The pages move only with a touch that went sideways (D-136): the pager's own start, at 8 px of sideways drift
     * without a look at the way up or down, moved the pages under a swipe down that closed the drawer.
     */
    @Override
    protected void determineScrollingStart(android.view.MotionEvent ev) {
        if (mAxis.sideways()) {
            super.determineScrollingStart(ev);
        }
    }

    /**
     * With the pager (the horizontal drawer) the next tab comes after the last page and the previous one before the first:
     * a drag past the end of the pages, a quarter of the width or a fling, changes the tab (the owner, 2026-11-25).
     *
     * <p>Each touch goes one way (DrawerAxisLock, D-136): sideways it moves the pages and may change the tab, up or
     * down it may close the drawer and never moves the pages. A pager that took the touch at its start (its pages were
     * still settling) gets a cancel, which snaps them back, when the touch goes up or down.
     *
     * <p>A swipe down moves the drawer with the finger from the move past the slop (D-145,
     * DrawerSwipeDismiss.startsFollow): the pager gets a cancel and the Launcher the rest of the touch. Where the drawer
     * cannot follow, the swipe closes it at the lift, as before.
     */
    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        int action = ev.getActionMasked();
        float slop = android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop();
        if (action == android.view.MotionEvent.ACTION_DOWN) {
            mDownX = ev.getX();
            mDownY = ev.getY();
            mDownRawX = ev.getRawX();
            mDownRawY = ev.getRawY();
            mDownTime = ev.getEventTime();
            mDownPage = getCurrentPage();
            mDismissArmed = getVisibility() == View.VISIBLE && mContentType == ContentType.Applications
                    && !DISABLE_ALL_APPS;
            mAxis.reset();
            mPagerLetGo = false;
            mClosingBySwipe = false;
            mCloseFallback = null;
            readInfiniteScroll();
        } else if (action == android.view.MotionEvent.ACTION_POINTER_DOWN
                || action == android.view.MotionEvent.ACTION_CANCEL) {
            mDismissArmed = false;
        } else if (action == android.view.MotionEvent.ACTION_MOVE || action == android.view.MotionEvent.ACTION_UP) {
            boolean wasVertical = mAxis.vertical();
            if (mAxis.update(ev.getX() - mDownX, ev.getY() - mDownY, slop) == DrawerAxisLock.SIDEWAYS) {
                mDismissArmed = false;
            } else if (mAxis.vertical() && !wasVertical && mTouchState == TOUCH_STATE_SCROLLING) {
                android.view.MotionEvent cancel = android.view.MotionEvent.obtain(ev);
                cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                mPagerLetGo = true;
            }
        }
        if (mClosingBySwipe) {
            // The rest of a swipe down that moves the drawer (D-145): the pages get none of it
            boolean ends = action == android.view.MotionEvent.ACTION_UP
                    || action == android.view.MotionEvent.ACTION_CANCEL;
            if (action == android.view.MotionEvent.ACTION_MOVE || ends) {
                mLauncher.dragAllApps(ev);
            }
            if (ends) {
                mClosingBySwipe = false;
            }
            return true;
        }
        if ((action == android.view.MotionEvent.ACTION_MOVE || action == android.view.MotionEvent.ACTION_UP)
                && mDismissArmed && mAxis.vertical() && mCloseFallback == null
                && DrawerSwipeDismiss.startsFollow(ev.getRawX() - mDownRawX, ev.getRawY() - mDownRawY, slop)) {
            // A swipe down on the pager moves the drawer from here on (D-145)
            if (mayDismissBySwipe() && mLauncher.beginAllAppsCloseDrag(mDownRawY, mDownTime)) {
                mClosingBySwipe = action != android.view.MotionEvent.ACTION_UP;
                mDismissArmed = false;
                if (!mPagerLetGo) {
                    android.view.MotionEvent cancel = android.view.MotionEvent.obtain(ev);
                    cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);
                    cancel.recycle();
                }
                mPagerLetGo = false;
                mLauncher.dragAllApps(ev);
                return true;
            }
            mCloseFallback = new DrawerSwipeDismiss(true, mDownRawY, mDownTime, getRootView().getHeight());
        }
        if (mCloseFallback != null && action == android.view.MotionEvent.ACTION_MOVE) {
            mCloseFallback.track(ev);
        }
        boolean handled;
        if (mPagerLetGo && action != android.view.MotionEvent.ACTION_DOWN) {
            // The rest of a touch that went up or down after the pager had it: the pager had its cancel
            handled = true;
            if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
                mPagerLetGo = false;
            }
        } else {
            handled = super.dispatchTouchEvent(ev);
        }
        if (action == android.view.MotionEvent.ACTION_UP && mDismissArmed && mCloseFallback != null) {
            mDismissArmed = false;
            mCloseFallback.track(ev);
            if (mCloseFallback.commits(getResources().getDisplayMetrics().density)) dismissBySwipe();
            return handled;
        }
        if (action == android.view.MotionEvent.ACTION_UP && mAxis.sideways() && getVisibility() == View.VISIBLE
                && mTabPages == null
                && mStrip != null && mStrip.getVisibility() == View.VISIBLE && mStrip.count() >= 2) {
            float dx = ev.getX() - mDownX;
            long dt = Math.max(1L, ev.getEventTime() - mDownTime);
            float vx = dx / dt * 1000f;
            int direction = DrawerTabGeometry.swipeDirection(dx, vx, Math.max(1, getWidth()),
                    600f * getResources().getDisplayMetrics().density);
            int last = Math.max(0, getPageCount() - 1);
            boolean pastTheEnd = (direction > 0 && mDownPage == last && getCurrentPage() == last)
                    || (direction < 0 && mDownPage == 0 && getCurrentPage() == 0);
            if (pastTheEnd && mTabSwipe.hasTab(direction)) {
                int to = DrawerTabGeometry.target(mTabs.ids().indexOf(mTabId), direction, mTabs.count(), mInfinite);
                showTab(mTabs.ids().get(to), direction < 0);
            }
        }
        return handled;
    }

    // ---- the widgets as a list of apps (G1: WidgetsListView), instead of the pager's widget pages

    private WidgetsListView mWidgetsList;
    /** The previews of the list, one at a time, never on the main thread (KI-46). */
    private java.util.concurrent.ExecutorService mListPreviews;

    private WidgetsListView widgetsList() {
        if (mWidgetsList == null) {
            AppsCustomizeTabHost host = getTabHost();
            View found = host == null ? null : host.findViewById(R.id.widgets_list);
            if (found instanceof WidgetsListView) {
                mWidgetsList = (WidgetsListView) found;
                mWidgetsList.setHost(mWidgetsListHost);
            }
        }
        return mWidgetsList;
    }

    /** The widgets show as the list, the pager stays for the apps (the pager's widget pages are not shown then). */
    /**
     * The part of a preview that can be seen (VisibleBounds): the bitmap of a preview is as large as the box it was made
     * for, the widget's picture drawn in it at the top, in the middle. Off the main thread; the cached bitmap is untouched.
     */
    private static Bitmap visiblePart(Bitmap preview) {
        int w = preview.getWidth();
        int h = preview.getHeight();
        int[] pixels = new int[w * h];
        preview.getPixels(pixels, 0, w, 0, 0, w, h);
        int[] crop = VisibleBounds.pixels(VisibleBounds.of(pixels, w, h), w, h);
        if (crop[0] == 0 && crop[1] == 0 && crop[2] == w && crop[3] == h) {
            return preview;
        }
        return Bitmap.createBitmap(preview, crop[0], crop[1], crop[2], crop[3]);
    }

    /** The drag in progress began in the widget list: a drop that places it closes the open app there. */
    private boolean mDraggingFromList;

    /** A long press of a widget or a shortcut of the list: dragged as from a page, without the pager's checks. */
    private boolean beginListDrag(View v) {
        DragController drag = mLauncher.getDragController();
        if (!v.isInTouchMode() || !mLauncher.isAllAppsVisible() || !mLauncher.isDraggingEnabled()
                || (drag != null && drag.isDragging())) {
            Log.i(TAG, "Widget list: no drag of " + v.getTag());
            return false;
        }
        cancelDragging();
        boolean started = beginDragging(v);
        mDraggingFromList = started;
        Log.i(TAG, "Widget list: " + (started ? "dragging " : "no drag (no preview yet) of ") + v.getTag());
        return started;
    }

    /**
     * The size each widget's or shortcut's cell of the list took when its preview was last shown, with the box it was
     * shown in: {boxWidth, boxHeight, width, height}, keyed by its info (weakly: a new list of widgets lets the old
     * ones go). Main thread.
     */
    private final java.util.Map<Object, int[]> mListPreviewSizes = new java.util.WeakHashMap<>();

    private final WidgetsListView.Host mWidgetsListHost = new WidgetsListView.Host() {
        @Override
        public int[] knownPreviewSize(Object rawInfo, int boxWidth, int boxHeight) {
            int[] known = mListPreviewSizes.get(rawInfo);
            return known != null && known[0] == boxWidth && known[1] == boxHeight
                    ? new int[] {known[2], known[3]} : null;
        }

        @Override
        public View makeCell(Object rawInfo, ViewGroup parent, int width, int height) {
            PagedViewWidget widget = (PagedViewWidget) mLayoutInflater.inflate(R.layout.apps_customize_widget, parent,
                    false);
            if (rawInfo instanceof AppWidgetProviderInfo) {
                AppWidgetProviderInfo info = (AppWidgetProviderInfo) rawInfo;
                PendingAddItemInfo createItemInfo = new PendingAddWidgetInfo(info, null, null);
                int[] spanXY = Launcher.getSpanForWidget(mLauncher, info);
                createItemInfo.spanX = spanXY[0];
                createItemInfo.spanY = spanXY[1];
                int[] minSpanXY = Launcher.getMinSpanForWidget(mLauncher, info);
                createItemInfo.minSpanX = minSpanXY[0];
                createItemInfo.minSpanY = minSpanXY[1];
                widget.applyFromAppWidgetProviderInfo(info, -1, spanXY, mWidgetPreviewLoader);
                widget.setTag(createItemInfo);
                widget.setShortPressListener(AppsCustomizePagedView.this);
            } else if (rawInfo instanceof ResolveInfo) {
                ResolveInfo info = (ResolveInfo) rawInfo;
                PendingAddItemInfo createItemInfo = new PendingAddShortcutInfo(info.activityInfo);
                createItemInfo.itemType = LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT;
                createItemInfo.componentName = new ComponentName(info.activityInfo.packageName, info.activityInfo.name);
                widget.applyFromResolveInfo(mPackageManager, info, mWidgetPreviewLoader);
                widget.setTag(createItemInfo);
            }
            widget.setOnClickListener(AppsCustomizePagedView.this);
            widget.setOnLongClickListener(v -> beginListDrag(v));
            widget.setOnTouchListener(AppsCustomizePagedView.this);
            widget.setOnKeyListener(AppsCustomizePagedView.this);
            // The preview alone, without the pager's card and labels (WidgetsListView writes its own lines)
            widget.useInList();
            return widget;
        }

        @Override
        public void loadPreview(View cell, Object rawInfo, int boxWidth, int boxHeight) {
            if (!(cell instanceof PagedViewWidget) || mWidgetPreviewLoader == null || boxWidth <= 0 || boxHeight <= 0) {
                return;
            }
            final PagedViewWidget widget = (PagedViewWidget) cell;
            // The box the list gives, not the cell's laid-out size: it is 0 when the open app is bound again after it
            // was scrolled off, and its previews stayed empty (the owner, 2026-11-28)
            int[] size = {boxWidth, boxHeight};
            if (rawInfo instanceof ResolveInfo) {
                // The loader draws a shortcut's icon at the app icon's size in the box's corner: a smaller box cut the
                // icon off (the owner, 2026-11-28). It is drawn whole, and the seen part is fitted into the box below.
                int side = ShortcutRows.previewBox(Math.max(boxWidth, boxHeight), mWidgetPreviewLoader.appIconSize());
                size = new int[] {side, side};
            }
            // The pager's widget pages are not shown while the list is: the loader takes the list's size
            mWidgetPreviewLoader.setPreviewSize(size[0], size[1], mWidgetSpacingLayout);
            final Object tag = widget.getTag();
            if (mListPreviews == null) {
                mListPreviews = java.util.concurrent.Executors.newSingleThreadExecutor();
            }
            final WidgetPreviewLoader loader = mWidgetPreviewLoader;
            // The cell's own size goes with the request: the next cell sets another one before this runs
            final int width = size[0];
            final int height = size[1];
            mListPreviews.execute(() -> {
                final Bitmap preview = loader.getPreview(rawInfo, width, height);
                if (preview == null) {
                    return;
                }
                // The preview is drawn into a bitmap as large as the box: only the part that can be seen is shown, so
                // the cell is as large as the widget looks (the owner, 2026-11-27: a card much larger than the widget)
                final Bitmap seen = visiblePart(preview);
                widget.post(() -> {
                    if (widget.getTag() == tag && widget.isAttachedToWindow()) {
                        widget.applyListPreview(new FastBitmapDrawable(seen), boxWidth, boxHeight);
                        // The cell made again for it starts at this size (WidgetsListView.Host.knownPreviewSize)
                        int[] fitted = WidgetGroups.fitIn(seen.getWidth(), seen.getHeight(), boxWidth, boxHeight);
                        mListPreviewSizes.put(rawInfo, new int[] {boxWidth, boxHeight, fitted[0], fitted[1]});
                    }
                });
            });
        }

        @Override
        public android.graphics.drawable.Drawable appIcon(String packageName) {
            for (AppInfo app : mAllApps) {
                if (packageName.equals(app.getPackageName()) && app.iconBitmap != null) {
                    return new FastBitmapDrawable(app.iconBitmap);
                }
            }
            return null;
        }

        @Override
        public String appLabel(String packageName) {
            for (AppInfo app : mAllApps) {
                if (packageName.equals(app.getPackageName()) && app.title != null) {
                    return app.title.toString();
                }
            }
            try {
                return mPackageManager.getApplicationLabel(mPackageManager.getApplicationInfo(packageName, 0)).toString();
            } catch (android.content.pm.PackageManager.NameNotFoundException e) {
                return packageName;
            }
        }

        @Override
        public String entryLabel(Object rawInfo) {
            if (rawInfo instanceof AppWidgetProviderInfo) {
                return ((AppWidgetProviderInfo) rawInfo).loadLabel(mPackageManager);
            }
            if (rawInfo instanceof ResolveInfo) {
                CharSequence label = ((ResolveInfo) rawInfo).loadLabel(mPackageManager);
                return label == null ? "" : label.toString();
            }
            return "";
        }

        @Override
        public String packageOf(Object rawInfo) {
            if (rawInfo instanceof AppWidgetProviderInfo && ((AppWidgetProviderInfo) rawInfo).provider != null) {
                return ((AppWidgetProviderInfo) rawInfo).provider.getPackageName();
            }
            if (rawInfo instanceof ResolveInfo && ((ResolveInfo) rawInfo).activityInfo != null) {
                return ((ResolveInfo) rawInfo).activityInfo.packageName;
            }
            return null;
        }

        @Override
        public int[] entrySpan(Object rawInfo) {
            return rawInfo instanceof AppWidgetProviderInfo
                    ? Launcher.getSpanForWidget(mLauncher, (AppWidgetProviderInfo) rawInfo) : null;
        }

        @Override
        public CharSequence entryDescription(Object rawInfo) {
            if (!(rawInfo instanceof AppWidgetProviderInfo)
                    || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) {
                return null;
            }
            try {
                return ((AppWidgetProviderInfo) rawInfo).loadDescription(getContext());
            } catch (RuntimeException e) {
                return null;   // a provider whose description cannot be read has none to show
            }
        }

        @Override
        public boolean isShortcut(Object rawInfo) {
            return rawInfo instanceof ResolveInfo;
        }
    };

    /** Whether the apps are shown in the vertical list: "App drawer: Scrolling direction" is vertical (the default). */
    private boolean verticalWanted() {
        SharedPreferences prefs = HomePrefs.of(getContext());
        return mContentType == ContentType.Applications && !DISABLE_ALL_APPS
                && !"horizontal".equals(CreatorPrefs.of(prefs).getString(Keys.ALL_APPS_SCROLL, "vertical"));
    }

    /**
     * The vertical list or the pager shows the apps, by the setting; the list gets the pager's own sorted apps and the grid of
     * "Rows" and "Columns". Without the list (a layout that has none) the pager stays.
     */
    private void syncVertical() {
        syncSearch();
        AppsVerticalView list = vertical();
        WidgetsListView widgets = widgetsList();
        // One rule for the three views (DrawerContent): exactly one of them shows the content. The widgets' list
        // is decided here too, or opening the drawer on the widgets (onLauncherTransitionPrepare) showed the pager
        // again under the list
        DrawerContent.Shown shown = DrawerContent.shown(mContentType == ContentType.Widgets, verticalWanted(),
                list != null, widgets != null);
        if (list != null) {
            if (shown == DrawerContent.Shown.APPS_LIST) {
                LauncherAppState app = LauncherAppState.getInstanceNoCreate();
                if (app != null && app.getDynamicGrid() != null) {
                    DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
                    ensureDrawerGeometry(grid);
                    list.setGrid((int) grid.allAppsNumCols, (int) grid.allAppsNumRows);
                    list.setLabelLayout(mDrawerTextSp, mBadgeRoom);
                    list.setContentPadding(mDrawerSide, mPageLayoutPaddingTop + mBadgeRoom.firstRowTop,
                            mDrawerSide, mPageLayoutPaddingBottom);
                }
                list.setApps(mApps);
                list.setVisibility(View.VISIBLE);
            } else {
                list.setVisibility(View.GONE);
            }
        }
        if (widgets != null) {
            if (shown == DrawerContent.Shown.WIDGETS_LIST) {
                widgets.setWidgets(mWidgets);
                widgets.setVisibility(View.VISIBLE);
            } else if (widgets.getVisibility() != View.GONE) {
                widgets.setVisibility(View.GONE);
                widgets.reset();
            }
        }
        boolean pagerShown = DrawerContent.fillsPages(shown);
        int pager = pagerShown ? View.VISIBLE : View.INVISIBLE;
        if (getVisibility() != pager) {
            setVisibility(pager);
        }
        if (pagerShown && mPageItemsLeftEmpty) {
            // Its pages were left empty while a list covered it: filled now that it is shown
            mPageItemsLeftEmpty = false;
            Log.i(TAG, "The drawer's pages are filled now that the pager is shown");
            invalidatePageData(Math.max(0, getCurrentPage()), false);
        }
    }

    /** The pager's pages were left without their icons or previews while a list covered it (syncPageItems). */
    private boolean mPageItemsLeftEmpty;

    /** Whether a list covers the pager now: only syncVertical makes it INVISIBLE, and only for that. */
    private boolean pagerCovered() {
        return getVisibility() == View.INVISIBLE;
    }

    /** Whether the pager shows the content (no list covers it), as syncVertical decided it last. */
    boolean pagerShown() {
        return !pagerCovered();
    }

    @Override
    public void onClick(View v) {
        // When we have exited all apps or are in transition, disregard clicks
        if (!mLauncher.isAllAppsVisible() ||
                mLauncher.getWorkspace().isSwitchingState()) return;

        if (v instanceof PagedViewIcon) {
            if (v.getTag() instanceof DrawerFolderItem) {
                dismissDrawerFolder();
                new DrawerFolder(mLauncher, this, (PagedViewIcon) v).show();
                return;
            }
            helpers.setInOverviewMode(false);
            helpers.setListOpen(false);
            helpers.setInAllApps(false);
            helpers.setInWidgets(false);
            helpers.setInRecent(false);
            // Animate some feedback to the click
            final AppInfo appInfo = (AppInfo) v.getTag();

            // Lock the drawable state to pressed until we return to Launcher
            if (mPressedIcon != null) {
                mPressedIcon.lockDrawableState();
            }
            mLauncher.startActivitySafely(v, appInfo.intent, appInfo);
            if (Stats.ENABLE_STATS) {
                mLauncher.getStats().recordLaunch(appInfo.intent);
            }
            AppListBean bean = new AppListBean(appInfo.title.toString(), appInfo.getPackageName(), appInfo.getClassName());
            if (appInfo.getClassName().equals("com.android.launcher66.settings.SettingsActivity")) {
                Intent settingsIntent = new Intent(this.mLauncher, SettingsActivity.class);
                settingsIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                this.mLauncher.startActivity(settingsIntent);
            }

            if (appInfo.getClassName().contains("com.syu.radio")) {
                this.mLauncher.stopMusic();
            } 
            
            SharedPreferences prefs = HomePrefs.of(getContext());
            boolean userLayout = prefs.getBoolean(Keys.USER_LAYOUT, false);
            boolean userStats = prefs.getBoolean(Keys.USER_STATS, false);
            mLauncher.refreshLeftCycle(bean);
            if (userLayout && userStats)  {
                SharedPreferences statsPrefs = AppsCustomizePagedView.this.getContext().getSharedPreferences("AppStatsPrefs", MODE_PRIVATE);
                Set<String> apps = new HashSet<>(statsPrefs.getStringSet("stats_apps", new HashSet<String>()));
                if (apps.contains(appInfo.getPackageName())) {
                    if (mLauncher.mAppsCustomizeTabHost != null) {
                        mLauncher.mAppsCustomizeTabHost.setVisibility(View.GONE);
                    }
                    helpers.setAllAppsShouldBeVisible(true);
                    helpers.setForegroundAppOpened(true);
                    Intent intent = new Intent(Keys.STATS_APP_FOREGROUND);
                    SysCalls.sendBroadcast(LauncherApplication.sApp, intent);
                }                    
            }
        } else if (v instanceof PagedViewWidget) {
            // Let the user know that they have to long press to add a widget
            if (mWidgetInstructionToast != null) {
                mWidgetInstructionToast.cancel();
            }
            mWidgetInstructionToast = Toast.makeText(getContext(),R.string.long_press_widget_to_add,
                Toast.LENGTH_SHORT);
            mWidgetInstructionToast.show();

            // Create a little animation to show that the widget can move
            float offsetY = getResources().getDimensionPixelSize(R.dimen.dragViewOffsetY);
            final ImageView p = (ImageView) v.findViewById(R.id.widget_preview);
            AnimatorSet bounce = LauncherAnimUtils.createAnimatorSet();
            ValueAnimator tyuAnim = LauncherAnimUtils.ofFloat(p, "translationY", offsetY);
            tyuAnim.setDuration(125);
            ValueAnimator tydAnim = LauncherAnimUtils.ofFloat(p, "translationY", 0f);
            tydAnim.setDuration(100);
            bounce.play(tyuAnim).before(tydAnim);
            bounce.setInterpolator(new AccelerateInterpolator());
            bounce.start();
        }
    }

    public boolean onKey(View v, int keyCode, KeyEvent event) {
        return FocusHelper.handleAppsCustomizeKeyEvent(v,  keyCode, event);
    }

    /*
     * PagedViewWithDraggableItems implementation
     */
    @Override
    protected void determineDraggingStart(android.view.MotionEvent ev) {
        // Disable dragging by pulling an app down for now.
    }

    /**
     * A long press of an icon in the vertical list (VerticalDrag): the icon is dragged to the home screen, as from a page
     * of the pager, without the pager's checks of its own pages.
     */
    boolean beginVerticalDrag(View v) {
        DragController drag = mLauncher.getDragController();
        String refusal = VerticalDrag.refusal(v.isInTouchMode(), mLauncher.isAllAppsVisible(),
                mLauncher.getWorkspace() == null || mLauncher.getWorkspace().isSwitchingState(),
                mLauncher.isDraggingEnabled(), v instanceof PagedViewIcon, drag != null && drag.isDragging());
        if (refusal != null) {
            Log.i(TAG, "Vertical drawer: no drag of " + v.getTag() + ", " + refusal);
            return false;
        }
        Log.i(TAG, "Vertical drawer: dragging " + v.getTag() + " to the home screen");
        beginDraggingApplication(v);
        enterSpringLoadedSoon();
        return true;
    }

    /**
     * Into the spring-loaded mode (the drawer gives way to the pages) shortly after a drag began, to keep the UI thread
     * free for the drag's start; not when the drag has been cancelled meanwhile.
     */
    private void enterSpringLoadedSoon() {
        postDelayed(new Runnable() {
            @Override
            public void run() {
                if (mLauncher == null || mLauncher.getDragController() == null) {
                    return;
                }
                if (mLauncher.getDragController().isDragging()) {
                    // Reset the alpha on the dragged icon before we drag
                    resetDrawableState();

                    // Go into spring loaded mode (must happen before we startDrag())
                    mLauncher.enterSpringLoadedDragMode();
                }
            }
        }, 150);
    }

    private void beginDraggingApplication(View v) {
        mLauncher.getWorkspace().onDragStartedWithItem(v);
        mLauncher.getWorkspace().beginDragShared(v, this, 1.0f);
    }

    Bundle getDefaultOptionsForWidget(Launcher launcher, PendingAddWidgetInfo info) {
        Bundle options = null;
        AppWidgetResizeFrame.getWidgetSizeRanges(mLauncher, info.spanX, info.spanY, mTmpRect);
        Rect padding = AppWidgetHostView.getDefaultPaddingForWidget(mLauncher,
                info.componentName, null);

        float density = getResources().getDisplayMetrics().density;
        int xPaddingDips = (int) ((padding.left + padding.right) / density);
        int yPaddingDips = (int) ((padding.top + padding.bottom) / density);

        options = new Bundle();
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
                mTmpRect.left - xPaddingDips);
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
                mTmpRect.top - yPaddingDips);
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,
                mTmpRect.right - xPaddingDips);
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,
                mTmpRect.bottom - yPaddingDips);
        return options;
    }

    private void preloadWidget(final PendingAddWidgetInfo info) {
        final AppWidgetProviderInfo pInfo = info.info;
        final Bundle options = getDefaultOptionsForWidget(mLauncher, info);

        if (pInfo.configure != null) {
            info.bindOptions = options;
            return;
        }

        mWidgetCleanupState = WIDGET_PRELOAD_PENDING;
        mBindWidgetRunnable = new Runnable() {
            @Override
            public void run() {
                if (mLauncher == null || mLauncher.getAppWidgetHost() == null) {
                    return;
                }
                mWidgetLoadingId = mLauncher.getAppWidgetHost().allocateAppWidgetId();
                // Options will be null for platforms with JB or lower, so this serves as an
                // SDK level check.
                if (options == null) {
                    if (AppWidgetManager.getInstance(mLauncher).bindAppWidgetIdIfAllowed(
                            mWidgetLoadingId, info.componentName)) {
                        mWidgetCleanupState = WIDGET_BOUND;
                    }
                } else {
                    if (AppWidgetManager.getInstance(mLauncher).bindAppWidgetIdIfAllowed(
                            mWidgetLoadingId, info.componentName, options)) {
                        mWidgetCleanupState = WIDGET_BOUND;
                    }
                }
            }
        };
        post(mBindWidgetRunnable);

        mInflateWidgetRunnable = new Runnable() {
            @Override
            public void run() {
                if (mWidgetCleanupState != WIDGET_BOUND) {
                    return;
                }
                if (mLauncher == null || mLauncher.getAppWidgetHost() == null
                        || mLauncher.getWorkspace() == null || mLauncher.getDragLayer() == null) {
                    return;
                }
                AppWidgetHostView hostView = mLauncher.
                        getAppWidgetHost().createView(getContext(), mWidgetLoadingId, pInfo);
                info.boundWidget = hostView;
                mWidgetCleanupState = WIDGET_INFLATED;
                hostView.setVisibility(INVISIBLE);
                int[] unScaledSize = mLauncher.getWorkspace().estimateItemSize(info.spanX,
                        info.spanY, false);

                // We want the first widget layout to be the correct size. This will be important
                // for width size reporting to the AppWidgetManager.
                DragLayer.LayoutParams lp = new DragLayer.LayoutParams(unScaledSize[0],
                        unScaledSize[1]);
                lp.x = lp.y = 0;
                lp.customPosition = true;
                hostView.setLayoutParams(lp);
                mLauncher.getDragLayer().addView(hostView);
            }
        };
        post(mInflateWidgetRunnable);
    }

    @Override
    public void onShortPress(View v) {
        // We are anticipating a long press, and we use this time to load bind and instantiate
        // the widget. This will need to be cleaned up if it turns out no long press occurs.
        if (mCreateWidgetInfo != null) {
            // Just in case the cleanup process wasn't properly executed. This shouldn't happen.
            cleanupWidgetPreloading(false);
        }
        mCreateWidgetInfo = new PendingAddWidgetInfo((PendingAddWidgetInfo) v.getTag());
        preloadWidget(mCreateWidgetInfo);
    }

    private void cleanupWidgetPreloading(boolean widgetWasAdded) {
        if (!widgetWasAdded) {
            // If the widget was not added, we may need to do further cleanup.
            PendingAddWidgetInfo info = mCreateWidgetInfo;
            mCreateWidgetInfo = null;

            if (mWidgetCleanupState == WIDGET_PRELOAD_PENDING) {
                // We never did any preloading, so just remove pending callbacks to do so
                removeCallbacks(mBindWidgetRunnable);
                removeCallbacks(mInflateWidgetRunnable);
            } else if (mWidgetCleanupState == WIDGET_BOUND) {
                 // Delete the widget id which was allocated
                if (mWidgetLoadingId != -1 && mLauncher != null && mLauncher.getAppWidgetHost() != null) {
                    mLauncher.getAppWidgetHost().deleteAppWidgetId(mWidgetLoadingId);
                }

                // We never got around to inflating the widget, so remove the callback to do so.
                removeCallbacks(mInflateWidgetRunnable);
            } else if (mWidgetCleanupState == WIDGET_INFLATED) {
                // Delete the widget id which was allocated
                if (mWidgetLoadingId != -1 && mLauncher != null && mLauncher.getAppWidgetHost() != null) {
                    mLauncher.getAppWidgetHost().deleteAppWidgetId(mWidgetLoadingId);
                }

                // The widget was inflated and added to the DragLayer -- remove it.
                AppWidgetHostView widget = info.boundWidget;
                if (mLauncher != null && mLauncher.getDragLayer() != null) {
                    mLauncher.getDragLayer().removeView(widget);
                }
            }
        }
        mWidgetCleanupState = WIDGET_NO_CLEANUP_REQUIRED;
        mWidgetLoadingId = -1;
        mCreateWidgetInfo = null;
        PagedViewWidget.resetShortPressTarget();
    }

    @Override
    public void cleanUpShortPress(View v) {
        if (!mDraggingWidget) {
            cleanupWidgetPreloading(false);
        }
    }

    /** Temporary diagnostics for the oversized widget drag image. */
    static final String DBG_TAG = "WidgetDragDbg";

    /**
     * How much bigger than the preview in the widget tray the drag image may get.
     * This is the knob to turn if the dragged widget feels too small or too big.
     */
    private static final float DRAG_PREVIEW_SCALE = 1.25f;

    /**
     * Rough size of a spanX x spanY item on the spring loaded workspace. Used when
     * Workspace.estimateItemSize() cannot tell us (it returns 0x0 while the workspace
     * has not been laid out, which is exactly what happens when the widget tray is open).
     */
    private int[] estimateWorkspaceItemSize(int spanX, int spanY) {
        int width = Integer.MAX_VALUE;
        int height = Integer.MAX_VALUE;
        try {
            DeviceProfile grid =
                    LauncherAppState.getInstance().getDynamicGrid().getDeviceProfile();
            int columns = Math.max(1, (int) grid.numColumns);
            int rows = Math.max(1, (int) grid.numRows);
            DisplayMetrics dm = getResources().getDisplayMetrics();
            // The workspace is shrunk while something is being dragged onto it.
            final float springLoadedShrink = 0.7f;
            width = (int) (dm.widthPixels * springLoadedShrink * Math.max(1, spanX) / columns);
            height = (int) (dm.heightPixels * springLoadedShrink * Math.max(1, spanY) / rows);
        } catch (Exception e) {
            Log.w(TAG, "Could not estimate the workspace item size", e);
        }
        return new int[] { Math.max(1, width), Math.max(1, height) };
    }

    private boolean beginDraggingWidget(View v) {
        mDraggingWidget = true;
        Log.d(DBG_TAG, "---- beginDraggingWidget BUILD_MARKER=fix3 ----");
        // Get the widget preview as the drag representation
        ImageView image = (ImageView) v.findViewById(R.id.widget_preview);
        PendingAddItemInfo createItemInfo = (PendingAddItemInfo) v.getTag();

        // If the ImageView doesn't have a drawable yet, the widget preview hasn't been loaded and
        // we abort the drag.
        if (image.getDrawable() == null) {
            mDraggingWidget = false;
            return false;
        }

        // Compose the drag image
        Bitmap preview;
        Bitmap outline;
        float scale = 1f;
        Point previewPadding = null;

        if (createItemInfo instanceof PendingAddWidgetInfo) {
            // This can happen in some weird cases involving multi-touch. We can't start dragging
            // the widget if this is null, so we break out.
            if (mCreateWidgetInfo == null) {
                mDraggingWidget = false;
                return false;
            }

            PendingAddWidgetInfo createWidgetInfo = mCreateWidgetInfo;
            createItemInfo = createWidgetInfo;
            int spanX = createItemInfo.spanX;
            int spanY = createItemInfo.spanY;
            int[] size = mLauncher.getWorkspace().estimateItemSize(spanX, spanY,
                    true);

            Drawable previewDrawable = image.getDrawable();

            // The tray bitmap (previewDrawable) is far bigger than the preview drawn
            // inside it - the image is centred and the rest is empty. Basing the limit on
            // the bitmap therefore allowed a drag image several times bigger than what the
            // user sees in the tray, so use the size of the drawn content instead.
            int[] trayContent = mWidgetPreviewLoader.previewSizeInTray(spanX, spanY);
            int maxWidth = (int) (trayContent[0] * DRAG_PREVIEW_SCALE);
            int maxHeight = (int) (trayContent[1] * DRAG_PREVIEW_SCALE);

            // Second limit: the room the widget will really take on the workspace.
            int[] workspaceSize = (size != null && size.length >= 2 && size[0] > 0 && size[1] > 0)
                    ? size : estimateWorkspaceItemSize(spanX, spanY);
            maxWidth = Math.max(1, Math.min(maxWidth, workspaceSize[0]));
            maxHeight = Math.max(1, Math.min(maxHeight, workspaceSize[1]));

            Log.d(DBG_TAG, "span=" + spanX + "x" + spanY
                    + " estimateItemSize=" + (size == null ? "null"
                            : (size.length >= 2 ? size[0] + "x" + size[1] : "len" + size.length))
                    + " workspaceSize=" + workspaceSize[0] + "x" + workspaceSize[1]
                    + " trayBitmap=" + previewDrawable.getIntrinsicWidth() + "x"
                    + previewDrawable.getIntrinsicHeight()
                    + " trayContent=" + trayContent[0] + "x" + trayContent[1]
                    + " -> maxWidth=" + maxWidth + " maxHeight=" + maxHeight);

            int[] previewSizeBeforeScale = new int[1];

            // The last argument disables the tray upscale: the drag image has to match
            // the space the widget will really take on the workspace.
            preview = mWidgetPreviewLoader.generateWidgetPreview(createWidgetInfo.componentName,
                    createWidgetInfo.previewImage, createWidgetInfo.icon, spanX, spanY,
                    maxWidth, maxHeight, null, previewSizeBeforeScale, false);

            if (preview == null || preview.getWidth() <= 0 || preview.getHeight() <= 0) {
                // Nothing sensible to drag - abort instead of crashing further down.
                mDraggingWidget = false;
                return false;
            }

            // Compare the size of the drag preview to the preview in the AppsCustomize
            // tray - the tray one is drawn upscaled, so ask the loader for its real width.
            int previewWidthInAppsCustomize = mWidgetPreviewLoader.previewWidthInTray(
                    previewSizeBeforeScale[0], spanX);
            scale = previewWidthInAppsCustomize / (float) preview.getWidth();

            // The bitmap in the AppsCustomize tray is always the the same size, so there
            // might be extra pixels around the preview itself - this accounts for that
            if (previewWidthInAppsCustomize < previewDrawable.getIntrinsicWidth()) {
                int padding =
                        (previewDrawable.getIntrinsicWidth() - previewWidthInAppsCustomize) / 2;
                previewPadding = new Point(padding, 0);
            }
        } else {
            PendingAddShortcutInfo createShortcutInfo = (PendingAddShortcutInfo) v.getTag();
            Drawable icon = mIconCache.getFullResIcon(createShortcutInfo.shortcutActivityInfo);
            // Same guard as for widgets: an icon without an intrinsic size reports -1.
            int iconWidth = icon.getIntrinsicWidth() > 0
                    ? icon.getIntrinsicWidth() : Math.max(1, mLauncher.getResources()
                            .getDimensionPixelSize(android.R.dimen.app_icon_size));
            int iconHeight = icon.getIntrinsicHeight() > 0
                    ? icon.getIntrinsicHeight() : iconWidth;
            preview = Bitmap.createBitmap(iconWidth, iconHeight, Bitmap.Config.ARGB_8888);

            mCanvas.setBitmap(preview);
            mCanvas.save();
            WidgetPreviewLoader.renderDrawableToBitmap(icon, preview, 0, 0,
                    iconWidth, iconHeight);
            mCanvas.restore();
            mCanvas.setBitmap(null);
            createItemInfo.spanX = createItemInfo.spanY = 1;
        }

        // Don't clip alpha values for the drag outline if we're using the default widget preview
        boolean clipAlpha = !(createItemInfo instanceof PendingAddWidgetInfo &&
                (((PendingAddWidgetInfo) createItemInfo).previewImage == 0));

        // Save the preview for the outline generation, then dim the preview
        outline = Bitmap.createScaledBitmap(preview, preview.getWidth(), preview.getHeight(),
                false);

        DisplayMetrics dm = getResources().getDisplayMetrics();
        Log.d(DBG_TAG, "FINAL dragBitmap=" + preview.getWidth() + "x" + preview.getHeight()
                + " startScale=" + scale
                + " screen=" + dm.widthPixels + "x" + dm.heightPixels
                + " padding=" + previewPadding);

        // Start the drag
        mLauncher.lockScreenOrientation();
        mLauncher.getWorkspace().onDragStartedWithItem(createItemInfo, outline, clipAlpha);
        mDragController.startDrag(image, preview, this, createItemInfo,
                DragController.DRAG_ACTION_COPY, previewPadding, scale);
        outline.recycle();
        preview.recycle();
        return true;
    }

    /** The menu of the long-pressed icon was opened from the vertical list (else from a page of the pager). */
    private boolean mMenuFromVertical;
    /** A drag is begun by the item menu (the finger moved on): the long press must not open the menu again. */
    private boolean mBeginningFromMenu;

    /**
     * The finger of an item menu's long press moved on: the menu is gone, the icon is dragged to the home screen as it
     * is without a menu ({@link Launcher#dragFromItemMenu}).
     */
    void beginDraggingFromMenu(View icon) {
        DrawerFolder folder = mLauncher.getDragLayer().drawerFolder;
        if (folder != null && Folder.containing(icon) != null) {
            folder.beginDrag(icon);
            return;
        }
        if (mMenuFromVertical) {
            beginVerticalDrag(icon);
            return;
        }
        mBeginningFromMenu = true;
        try {
            beginDragging(icon);
        } finally {
            mBeginningFromMenu = false;
        }
    }

    @Override
    protected boolean beginDragging(final View v) {
        boolean folder = v.getTag() instanceof DrawerFolderItem;
        if (folder && !((DrawerFolderItem) v.getTag()).canCopy()) return false;
        if (v instanceof PagedViewIcon && !folder && !mBeginningFromMenu) {
            // A long press of a page's icon opens the item menu; no drag yet
            mMenuFromVertical = false;
            if (mLauncher.openDrawerItemMenu(v)) {
                return true;
            }
        }
        if (!super.beginDragging(v)) return false;

        if (v instanceof PagedViewIcon) {
            beginDraggingApplication(v);
        } else if (v instanceof PagedViewWidget) {
            if (!beginDraggingWidget(v)) {
                return false;
            }
        }

        // We delay entering spring-loaded mode slightly to make sure the UI
        // thready is free of any work.
        enterSpringLoadedSoon();

        return true;
    }

    /**
     * Clean up after dragging.
     *
     * @param target where the item was dragged to (can be null if the item was flung)
     */
    private void endDragging(View target, boolean isFlingToDelete, boolean success) {
        if (isFlingToDelete || !success || (target != mLauncher.getWorkspace() &&
                !(target instanceof DeleteDropTarget))) {
            // Exit spring loaded mode if we have not successfully dropped or have not handled the
            // drop in Workspace
            mLauncher.exitSpringLoadedDragMode();
        }
        mLauncher.unlockScreenOrientation(false);
    }

    @Override
    public View getContent() {
        return null;
    }

    @Override
    public void onLauncherTransitionPrepare(Launcher l, boolean animated, boolean toWorkspace) {
        if (BuildConfig.DEBUG && l != null) l.noteDrawerTransition(toWorkspace);
        if (!toWorkspace) finishDrawerLayout();
        mInTransition = true;
        mClearSearchWhenGone = false;
        if (l != null && l.drawerKeepsItsPlace()) {
            // The finger holds this change and may take it back (D-145): the drawer stays as it is, its tab and its
            // search included, so that it comes back to its place; the search empties once the drawer is gone
            if (toWorkspace) {
                cancelAllTasks();
                mClearSearchWhenGone = true;
            }
            return;
        }
        if (toWorkspace) {
            cancelAllTasks();
            // closing the drawer empties the search field
            clearSearch();
        } else {
            // opening it: the settings of the list, of the search field and of the tabs as they are now, on the tab it
            // opens on
            syncTabs(true);
            syncVertical();
            if (mContentType == ContentType.Applications) DrawerIcons.opening(l);
        }
    }

    @Override
    public void onLauncherTransitionStart(Launcher l, boolean animated, boolean toWorkspace) {
    }

    @Override
    public void onLauncherTransitionStep(Launcher l, float t) {
    }

    @Override
    public void onLauncherTransitionEnd(Launcher l, boolean animated, boolean toWorkspace) {
        mInTransition = false;
        if (toWorkspace && mClearSearchWhenGone) {
            clearSearch();
        }
        mClearSearchWhenGone = false;
        for (AsyncTaskPageData d : mDeferredSyncWidgetPageItems) {
            onSyncWidgetPageItems(d);
        }
        mDeferredSyncWidgetPageItems.clear();
        for (Runnable r : mDeferredPrepareLoadWidgetPreviewsTasks) {
            r.run();
        }
        mDeferredPrepareLoadWidgetPreviewsTasks.clear();
        mForceDrawAllChildrenNextFrame = !toWorkspace;
    }

    @Override
    public void onDropCompleted(View target, DragObject d, boolean isFlingToDelete,
            boolean success) {
        // Return early and wait for onFlingToDeleteCompleted if this was the result of a fling
        if (isFlingToDelete) return;

        endDragging(target, false, success);
        helpers.setInOverviewMode(false);
        if (mDraggingFromList) {
            mDraggingFromList = false;
            WidgetsListView list = success ? widgetsList() : null;
            if (list != null) {
                list.collapse();
                Log.i(TAG, "Widget list: dropped, the open app closed");
            }
        }
        // Display an error message if the drag failed due to there not being enough space on the
        // target layout we were dropping on.
        if (!success) {
            boolean showOutOfSpaceMessage = false;
            if (target instanceof Workspace) {
                int currentScreen = mLauncher.getCurrentWorkspaceScreen();
                Workspace workspace = (Workspace) target;
                CellLayout layout = (CellLayout) workspace.getChildAt(currentScreen);
                ItemInfo itemInfo = (ItemInfo) d.dragInfo;
                if (layout != null) {
                    layout.calculateSpans(itemInfo);
                    showOutOfSpaceMessage =
                            !layout.findCellForSpan(null, itemInfo.spanX, itemInfo.spanY);
                }
            }

            d.deferDragViewCleanupPostAnimation = false;
        }
        cleanupWidgetPreloading(success);
        mDraggingWidget = false;
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!helpers.isFirstPreferenceWindow() 
                    && !helpers.isWallpaperWindow() 
                    && !helpers.isInOverviewMode()) {
                    
                    helpers.setWidgetDropPip(true);
                    Log.i("onDropCompleted()", "startMapPip");
                    WindowUtil.startMapPip(false, 250);
                }
            }
        }, 1000);
    }

    @Override
    public void onFlingToDeleteCompleted() {
        // We just dismiss the drag when we fling, so cleanup here
        endDragging(null, true, true);
        cleanupWidgetPreloading(false);
        mDraggingWidget = false;
        mDraggingFromList = false;
    }

    @Override
    public boolean supportsFlingToDelete() {
        return true;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        cancelAllTasks();
    }

    /** Gives back the memory of the widget previews the drawer keeps, as onTrimMemory() asks. */
    public void trimPreviews(int level) {
        if (mWidgetPreviewLoader != null) {
            mWidgetPreviewLoader.trimMemory(level);
        }
    }

    public void clearAllWidgetPages() {
        cancelAllTasks();
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            View v = getPageAt(i);
            if (v instanceof PagedViewGridLayout) {
                ((PagedViewGridLayout) v).removeAllViewsOnPage();
                mDirtyPageContent.set(i, true);
            }
        }
    }

    private void cancelAllTasks() {
        // Clean up all the async tasks
        Iterator<AppsCustomizeAsyncTask> iter = mRunningTasks.iterator();
        while (iter.hasNext()) {
            AppsCustomizeAsyncTask task = (AppsCustomizeAsyncTask) iter.next();
            task.cancel(false);
            iter.remove();
            mDirtyPageContent.set(task.page, true);

            // We've already preallocated the views for the data to load into, so clear them as well
            View v = getPageAt(task.page);
            if (v instanceof PagedViewGridLayout) {
                ((PagedViewGridLayout) v).removeAllViewsOnPage();
            }
        }
        mDeferredSyncWidgetPageItems.clear();
        mDeferredPrepareLoadWidgetPreviewsTasks.clear();
    }

    public void setContentType(ContentType type) {
        int page = getCurrentPage();
        if (mContentType != type) {
            page = 0;
            boolean widgets = type == ContentType.Widgets;
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) getLayoutParams();
            lp.setMargins(widgets ? getResources().getDimensionPixelSize(R.dimen.apps_customize_page_view_margin_left) : 0,
                    widgets ? Launcher.apps_customize_page_view_margin_top : 0,
                    widgets ? getResources().getDimensionPixelSize(R.dimen.apps_customize_page_view_margin_right) : 0,
                    widgets ? Launcher.apps_customize_page_view_margin_bottom : 0);
            setLayoutParams(lp);
        }
        mContentType = type;
        invalidatePageData(page, true);
        syncVertical();
        // the strip of tabs is for the apps only: the widgets have none
        syncTabs();
    }

    public ContentType getContentType() {
        return mContentType;
    }

    protected void snapToPage(int whichPage, int delta, int duration) {
        super.snapToPage(whichPage, delta, duration);

        // Update the thread priorities given the direction lookahead
        Iterator<AppsCustomizeAsyncTask> iter = mRunningTasks.iterator();
        while (iter.hasNext()) {
            AppsCustomizeAsyncTask task = (AppsCustomizeAsyncTask) iter.next();
            int pageIndex = task.page;
            if ((mNextPage > mCurrentPage && pageIndex >= mCurrentPage) ||
                (mNextPage < mCurrentPage && pageIndex <= mCurrentPage)) {
                task.setThreadPriority(getThreadPriorityForPage(pageIndex));
            } else {
                task.setThreadPriority(Process.THREAD_PRIORITY_LOWEST);
            }
        }
    }

    /*
     * Apps PagedView implementation
     */
    private void setVisibilityOnChildren(ViewGroup layout, int visibility) {
        int childCount = layout.getChildCount();
        for (int i = 0; i < childCount; ++i) {
            layout.getChildAt(i).setVisibility(visibility);
        }
    }
    private void setupPage(AppsCustomizeCellLayout layout) {
        layout.setGridSize(mCellCountX, mCellCountY);

        // Note: We force a measure here to get around the fact that when we do layout calculations
        // immediately after syncing, we don't have a proper width.  That said, we already know the
        // expected page width, so we can actually optimize by hiding all the TextView-based
        // children that are expensive to measure, and let that happen naturally later.
        setVisibilityOnChildren(layout, View.GONE);
        int widthSpec = MeasureSpec.makeMeasureSpec(mContentWidth, MeasureSpec.AT_MOST);
        int heightSpec = MeasureSpec.makeMeasureSpec(mContentHeight, MeasureSpec.AT_MOST);
        layout.setMinimumWidth(getPageContentWidth());
        layout.measure(widthSpec, heightSpec);
        setVisibilityOnChildren(layout, View.VISIBLE);
    }

    public void syncAppsPageItems(int page, boolean immediate) {
        // ensure that we have the right number of items on the pages
        final boolean isRtl = isLayoutRtl();
        int numCells = mCellCountX * mCellCountY;
        int startIndex = page * numCells;
        List<AppInfo> source = mApps;
        if (mTabPages != null && mTabLists != null) {
            // The page's tab and where its apps start in it (TabPages)
            source = mTabLists.get(Math.min(mTabLists.size() - 1, mTabPages.tabOf(page)));
            startIndex = mTabPages.offsetOf(page);
        }
        int endIndex = Math.min(startIndex + numCells, source.size());
        Log.d(TAG, String.format("page:%d startIndex:%d endIndex:%d", page, startIndex, endIndex));
        AppsCustomizeCellLayout layout = (AppsCustomizeCellLayout) getPageAt(page);

        layout.removeAllViewsOnPage();
        ArrayList<Object> items = new ArrayList<Object>();
        ArrayList<Bitmap> images = new ArrayList<Bitmap>();
        for (int i = startIndex; i < endIndex; ++i) {
            AppInfo info = source.get(i);
            PagedViewIcon icon = (PagedViewIcon) mLayoutInflater.inflate(
                    R.layout.apps_customize_application, layout, false);
            icon.setLabelLayout(mDrawerTextSp, mBadgeRoom.labelGap);
            icon.applyFromApplicationInfo(info, true, this);
            icon.setOnClickListener(this);
            icon.setOnLongClickListener(this);
            icon.setOnTouchListener(this);
            icon.setOnKeyListener(this);

            int index = i - startIndex;
            int x = index % mCellCountX;
            int y = index / mCellCountX;
            if (isRtl) {
                x = mCellCountX - x - 1;
            }
            boolean isAddSuccess = layout.addViewToCellLayout(icon, -1, i, new CellLayout.LayoutParams(x,y, 1,1), false);
            //Log.d(TAG, String.format("isAddSuccess:%s index:%d x:%d y:%d app:%s", (isAddSuccess ? "true" : "false"), i, x, y, info.title));
            items.add(info);
            images.add(info.iconBitmap);
        }

        enableHwLayersOnVisiblePages();
    }

    /**
     * A helper to return the priority for loading of the specified widget page.
     */
    private int getWidgetPageLoadPriority(int page) {
        // If we are snapping to another page, use that index as the target page index
        int toPage = mCurrentPage;
        if (mNextPage > -1) {
            toPage = mNextPage;
        }

        // We use the distance from the target page as an initial guess of priority, but if there
        // are no pages of higher priority than the page specified, then bump up the priority of
        // the specified page.
        Iterator<AppsCustomizeAsyncTask> iter = mRunningTasks.iterator();
        int minPageDiff = Integer.MAX_VALUE;
        while (iter.hasNext()) {
            AppsCustomizeAsyncTask task = (AppsCustomizeAsyncTask) iter.next();
            minPageDiff = Math.abs(task.page - toPage);
        }

        int rawPageDiff = Math.abs(page - toPage);
        return rawPageDiff - Math.min(rawPageDiff, minPageDiff);
    }
    /**
     * Return the appropriate thread priority for loading for a given page (we give the current
     * page much higher priority)
     */
    private int getThreadPriorityForPage(int page) {
        // TODO-APPS_CUSTOMIZE: detect number of cores and set thread priorities accordingly below
        int pageDiff = getWidgetPageLoadPriority(page);
        if (pageDiff <= 0) {
            return Process.THREAD_PRIORITY_LESS_FAVORABLE;
        } else if (pageDiff <= 1) {
            return Process.THREAD_PRIORITY_LOWEST;
        } else {
            return Process.THREAD_PRIORITY_LOWEST;
        }
    }
    private int getSleepForPage(int page) {
        int pageDiff = getWidgetPageLoadPriority(page);
        return Math.max(0, pageDiff * sPageSleepDelay);
    }
    /**
     * Creates and executes a new AsyncTask to load a page of widget previews.
     */
    private void prepareLoadWidgetPreviewsTask(int page, ArrayList<Object> widgets,
            int cellWidth, int cellHeight, int cellCountX) {

        // Prune all tasks that are no longer needed
        Iterator<AppsCustomizeAsyncTask> iter = mRunningTasks.iterator();
        while (iter.hasNext()) {
            AppsCustomizeAsyncTask task = (AppsCustomizeAsyncTask) iter.next();
            int taskPage = task.page;
            if (taskPage < getAssociatedLowerPageBound(mCurrentPage) ||
                    taskPage > getAssociatedUpperPageBound(mCurrentPage)) {
                task.cancel(false);
                iter.remove();
            } else {
                task.setThreadPriority(getThreadPriorityForPage(taskPage));
            }
        }

        // We introduce a slight delay to order the loading of side pages so that we don't thrash
        final int sleepMs = getSleepForPage(page);
        AsyncTaskPageData pageData = new AsyncTaskPageData(page, widgets, cellWidth, cellHeight,
            new AsyncTaskCallback() {
                @Override
                public void run(AppsCustomizeAsyncTask task, AsyncTaskPageData data) {
                    try {
                        try {
                            Thread.sleep(sleepMs);
                        } catch (Exception e) {}
                        loadWidgetPreviewsInBackground(task, data);
                    } finally {
                        if (task.isCancelled()) {
                            data.cleanup(true);
                        }
                    }
                }
            },
            new AsyncTaskCallback() {
                @Override
                public void run(AppsCustomizeAsyncTask task, AsyncTaskPageData data) {
                    mRunningTasks.remove(task);
                    if (task.isCancelled()) return;
                    // do cleanup inside onSyncWidgetPageItems
                    onSyncWidgetPageItems(data);
                }
            }, mWidgetPreviewLoader);

        // Ensure that the task is appropriately prioritized and runs in parallel
        AppsCustomizeAsyncTask t = new AppsCustomizeAsyncTask(page,
                AsyncTaskPageData.Type.LoadWidgetPreviewData);
        t.setThreadPriority(getThreadPriorityForPage(page));
        t.executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR, pageData);
        mRunningTasks.add(t);
    }

    /*
     * Widgets PagedView implementation
     */
    private void setupPage(PagedViewGridLayout layout) {
        // Note: We force a measure here to get around the fact that when we do layout calculations
        // immediately after syncing, we don't have a proper width.
        int widthSpec = MeasureSpec.makeMeasureSpec(mContentWidth, MeasureSpec.AT_MOST);
        int heightSpec = MeasureSpec.makeMeasureSpec(mContentHeight, MeasureSpec.AT_MOST);
        layout.setMinimumWidth(getPageContentWidth());
        layout.measure(widthSpec, heightSpec);
    }

    public void syncWidgetPageItems(final int page, final boolean immediate) {
        int numItemsPerPage = mWidgetCountX * mWidgetCountY;

        // Calculate the dimensions of each cell we are giving to each widget
        final ArrayList<Object> items = new ArrayList<Object>();
        int contentWidth = mContentWidth;
        final int cellWidth = ((contentWidth - mPageLayoutPaddingLeft - mPageLayoutPaddingRight
                - ((mWidgetCountX - 1) * mWidgetWidthGap)) / mWidgetCountX);
        int contentHeight = mContentHeight;
        final int cellHeight = ((contentHeight - mPageLayoutPaddingTop - mPageLayoutPaddingBottom
                - ((mWidgetCountY - 1) * mWidgetHeightGap)) / mWidgetCountY);

        // Prepare the set of widgets to load previews for in the background
        int offset = page * numItemsPerPage;
        for (int i = offset; i < Math.min(offset + numItemsPerPage, mWidgets.size()); ++i) {
            items.add(mWidgets.get(i));
        }

        // Prepopulate the pages with the other widget info, and fill in the previews later
        final PagedViewGridLayout layout = (PagedViewGridLayout) getPageAt(page);
        layout.setColumnCount(layout.getCellCountX());
        for (int i = 0; i < items.size(); ++i) {
            Object rawInfo = items.get(i);
            PendingAddItemInfo createItemInfo = null;
            PagedViewWidget widget = (PagedViewWidget) mLayoutInflater.inflate(
                    R.layout.apps_customize_widget, layout, false);
            if (rawInfo instanceof AppWidgetProviderInfo) {
                // Fill in the widget information
                AppWidgetProviderInfo info = (AppWidgetProviderInfo) rawInfo;
                createItemInfo = new PendingAddWidgetInfo(info, null, null);

                // Determine the widget spans and min resize spans.
                int[] spanXY = Launcher.getSpanForWidget(mLauncher, info);
                createItemInfo.spanX = spanXY[0];
                createItemInfo.spanY = spanXY[1];
                int[] minSpanXY = Launcher.getMinSpanForWidget(mLauncher, info);
                createItemInfo.minSpanX = minSpanXY[0];
                createItemInfo.minSpanY = minSpanXY[1];

                widget.applyFromAppWidgetProviderInfo(info, -1, spanXY, mWidgetPreviewLoader);
                widget.setTag(createItemInfo);
                widget.setShortPressListener(this);
            } else if (rawInfo instanceof ResolveInfo) {
                // Fill in the shortcuts information
                ResolveInfo info = (ResolveInfo) rawInfo;
                createItemInfo = new PendingAddShortcutInfo(info.activityInfo);
                createItemInfo.itemType = LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT;
                createItemInfo.componentName = new ComponentName(info.activityInfo.packageName,
                        info.activityInfo.name);
                widget.applyFromResolveInfo(mPackageManager, info, mWidgetPreviewLoader);
                widget.setTag(createItemInfo);
            }
            widget.setOnClickListener(this);
            widget.setOnLongClickListener(this);
            widget.setOnTouchListener(this);
            widget.setOnKeyListener(this);

            // Layout each widget
            int ix = i % mWidgetCountX;
            int iy = i / mWidgetCountX;
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(iy, GridLayout.START),
                    GridLayout.spec(ix, GridLayout.TOP));
            lp.width = cellWidth;
            lp.height = cellHeight;
            lp.setGravity(Gravity.TOP | Gravity.START);
            if (ix > 0) lp.leftMargin = mWidgetWidthGap;
            if (iy > 0) lp.topMargin = mWidgetHeightGap;
            layout.addView(widget, lp);
        }

        // wait until a call on onLayout to start loading, because
        // PagedViewWidget.getPreviewSize() will return 0 if it hasn't been laid out
        // TODO: can we do a measure/layout immediately?
        layout.setOnLayoutListener(new Runnable() {
            public void run() {
                // Load the widget previews
                int maxPreviewWidth = cellWidth;
                int maxPreviewHeight = cellHeight;
                if (layout.getChildCount() > 0) {
                    PagedViewWidget w = (PagedViewWidget) layout.getChildAt(0);
                    int[] maxSize = w.getPreviewSize();
                    maxPreviewWidth = maxSize[0];
                    maxPreviewHeight = maxSize[1];
                }

                mWidgetPreviewLoader.setPreviewSize(
                        maxPreviewWidth, maxPreviewHeight, mWidgetSpacingLayout);
                // Never read on the main thread, the page shown first included (PreviewLoadStart)
                if (PreviewLoadStart.of(immediate, mInTransition) == PreviewLoadStart.When.NOW) {
                    prepareLoadWidgetPreviewsTask(page, items,
                            maxPreviewWidth, maxPreviewHeight, mWidgetCountX);
                } else {
                    mDeferredPrepareLoadWidgetPreviewsTasks.add(this);
                }
                layout.setOnLayoutListener(null);
            }
        });
    }
    private void loadWidgetPreviewsInBackground(AppsCustomizeAsyncTask task,
            AsyncTaskPageData data) {
        // Runs on the background task's thread only: previews are never loaded on the main thread
        // (PreviewLoadStart)
        if (task != null) {
            // Ensure that this task starts running at the correct priority
            task.syncThreadPriority();
        }

        // Load each of the widget/shortcut previews
        ArrayList<Object> items = data.items;
        ArrayList<Bitmap> images = data.generatedImages;
        int count = items.size();
        for (int i = 0; i < count; ++i) {
            if (task != null) {
                // Ensure we haven't been cancelled yet
                if (task.isCancelled()) break;
                // Before work on each item, ensure that this task is running at the correct
                // priority
                task.syncThreadPriority();
            }

            // At the size this page's task was made for, whatever was set since (the list sets its cells' sizes)
            images.add(mWidgetPreviewLoader.getPreview(items.get(i), data.maxImageWidth, data.maxImageHeight));
        }
    }

    private void onSyncWidgetPageItems(AsyncTaskPageData data) {
        if (mInTransition) {
            mDeferredSyncWidgetPageItems.add(data);
            return;
        }
        try {
            int page = data.page;
            PagedViewGridLayout layout = (PagedViewGridLayout) getPageAt(page);

            ArrayList<Object> items = data.items;
            int count = items.size();
            for (int i = 0; i < count; ++i) {
                PagedViewWidget widget = (PagedViewWidget) layout.getChildAt(i);
                if (widget != null) {
                    Bitmap preview = data.generatedImages.get(i);
                    widget.applyPreview(new FastBitmapDrawable(preview), i);
                }
            }

            enableHwLayersOnVisiblePages();

            // Update all thread priorities
            Iterator<AppsCustomizeAsyncTask> iter = mRunningTasks.iterator();
            while (iter.hasNext()) {
                AppsCustomizeAsyncTask task = (AppsCustomizeAsyncTask) iter.next();
                int pageIndex = task.page;
                task.setThreadPriority(getThreadPriorityForPage(pageIndex));
            }
        } finally {
            data.cleanup(false);
        }
    }

    @Override
    public void syncPages() {
        disablePagedViewAnimations();

        removeAllViews();
        cancelAllTasks();

        Context context = getContext();
        if (mContentType == ContentType.Applications) {
            for (int i = 0; i < mNumAppsPages; ++i) {
                AppsCustomizeCellLayout layout = new AppsCustomizeCellLayout(context);
                setupPage(layout);
                addView(layout, new PagedView.LayoutParams(LayoutParams.MATCH_PARENT,
                        LayoutParams.MATCH_PARENT));
            }
        } else if (mContentType == ContentType.Widgets) {
            for (int j = 0; j < mNumWidgetPages; ++j) {
                PagedViewGridLayout layout = new PagedViewGridLayout(context, mWidgetCountX,
                        mWidgetCountY);
                setupPage(layout);
                addView(layout, new PagedView.LayoutParams(LayoutParams.MATCH_PARENT,
                        LayoutParams.MATCH_PARENT));
            }
        } else {
            throw new RuntimeException("Invalid ContentType");
        }

        enablePagedViewAnimations();
    }

    @Override
    public void syncPageItems(int page, boolean immediate) {
        if (pagerCovered()) {
            // A list shows the content (DrawerContent): the page stays an empty frame until the pager is shown
            mPageItemsLeftEmpty = true;
            return;
        }
        if (mContentType == ContentType.Widgets) {
            syncWidgetPageItems(page, immediate);
        } else {
            syncAppsPageItems(page, immediate);
        }
    }

    // We want our pages to be z-ordered such that the further a page is to the left, the higher
    // it is in the z-order. This is important to insure touch events are handled correctly.
    View getPageAt(int index) {
        return getChildAt(indexToPage(index));
    }

    @Override
    protected int indexToPage(int index) {
        return getChildCount() - index - 1;
    }

    // In apps customize, we have a scrolling effect which emulates pulling cards off of a stack.
    @Override
    protected void screenScrolled(int screenCenter) {
        final boolean isRtl = isLayoutRtl();
        super.screenScrolled(screenCenter);
        if (mTabPages != null && mStrip != null && mStrip.getVisibility() == View.VISIBLE) {
            // The strip goes with the pages between two tabs, and stands while they move within one (TabPages)
            mStrip.followPosition(mTabPages.stripPosition(pagePosition(), mInfinite));
        }
        boolean seam = atSeam();

        for (int i = 0; i < getChildCount(); i++) {
            View v = getPageAt(i);
            if (v != null) {
                float scrollProgress = getScrollProgress(screenCenter, v, i);

                // Between tabs the two grids slide side by side, just as in the
                // vertical drawer. Keep the card effect within a single tab.
                // So do the last page and the first with "Infinite scroll".
                int adjacent = i + ((scrollProgress > 0) != isRtl ? 1 : -1);
                if (Math.abs(scrollProgress) < 1f && (seam || mTabPages != null
                        && mTabPages.tabOf(i) != mTabPages.tabOf(adjacent))) {
                    v.setTranslationX(0f);
                    v.setRotationY(0f);
                    v.setScaleX(1f);
                    v.setScaleY(1f);
                    v.setAlpha(1f);
                    v.setVisibility(VISIBLE);
                    continue;
                }

                float interpolatedProgress;
                float translationX;
                float maxScrollProgress = Math.max(0, scrollProgress);
                float minScrollProgress = Math.min(0, scrollProgress);

                if (isRtl) {
                    translationX = maxScrollProgress * v.getMeasuredWidth();
                    interpolatedProgress = mZInterpolator.getInterpolation(Math.abs(maxScrollProgress));
                } else {
                    translationX = minScrollProgress * v.getMeasuredWidth();
                    interpolatedProgress = mZInterpolator.getInterpolation(Math.abs(minScrollProgress));
                }
                float scale = (1 - interpolatedProgress) +
                        interpolatedProgress * TRANSITION_SCALE_FACTOR;

                float alpha;
                if (isRtl && (scrollProgress > 0)) {
                    alpha = mAlphaInterpolator.getInterpolation(1 - Math.abs(maxScrollProgress));
                } else if (!isRtl && (scrollProgress < 0)) {
                    alpha = mAlphaInterpolator.getInterpolation(1 - Math.abs(scrollProgress));
                } else {
                    //  On large screens we need to fade the page as it nears its leftmost position
                    alpha = mLeftScreenAlphaInterpolator.getInterpolation(1 - scrollProgress);
                }

                v.setCameraDistance(mDensity * CAMERA_DISTANCE);
                int pageWidth = v.getMeasuredWidth();
                int pageHeight = v.getMeasuredHeight();

                if (PERFORM_OVERSCROLL_ROTATION) {
                    float xPivot = isRtl ? 1f - TRANSITION_PIVOT : TRANSITION_PIVOT;
                    boolean isOverscrollingFirstPage = isRtl ? scrollProgress > 0 : scrollProgress < 0;
                    boolean isOverscrollingLastPage = isRtl ? scrollProgress < 0 : scrollProgress > 0;

                    if (i == 0 && isOverscrollingFirstPage) { // && !mIsSupportCircular) {
                        // Overscroll to the left
                        v.setPivotX(xPivot * pageWidth);
                        v.setRotationY(-TRANSITION_MAX_ROTATION * scrollProgress);
                        scale = 1.0f;
                        alpha = 1.0f;
                        // On the first page, we don't want the page to have any lateral motion
                        translationX = 0;
                    } else if (i == getChildCount() - 1 && isOverscrollingLastPage) { //  && !mIsSupportCircular) {
                        // Overscroll to the right
                        v.setPivotX((1 - xPivot) * pageWidth);
                        v.setRotationY(-TRANSITION_MAX_ROTATION * scrollProgress);
                        scale = 1.0f;
                        alpha = 1.0f;
                        // On the last page, we don't want the page to have any lateral motion.
                        translationX = 0;
                    } else {
                        v.setPivotY(pageHeight / 2.0f);
                        v.setPivotX(pageWidth / 2.0f);
                        v.setRotationY(0f);
                    }
                }

                v.setTranslationX(translationX);
                v.setScaleX(scale);
                v.setScaleY(scale);
                v.setAlpha(alpha);

                // If the view has 0 alpha, we set it to be invisible so as to prevent
                // it from accepting touches
                if (alpha == 0) {
                    v.setVisibility(INVISIBLE);
                } else if (v.getVisibility() != VISIBLE) {
                    v.setVisibility(VISIBLE);
                }
            }
        }

        enableHwLayersOnVisiblePages();
    }

    private void enableHwLayersOnVisiblePages() {
        final int screenCount = getChildCount();

        getVisiblePages(mTempVisiblePagesRange);
        int leftScreen = mTempVisiblePagesRange[0];
        int rightScreen = mTempVisiblePagesRange[1];
        int forceDrawScreen = -1;
        if (leftScreen == rightScreen) {
            // make sure we're caching at least two pages always
            if (rightScreen < screenCount - 1) {
                rightScreen++;
                forceDrawScreen = rightScreen;
            } else if (leftScreen > 0) {
                leftScreen--;
                forceDrawScreen = leftScreen;
            }
        } else {
            forceDrawScreen = leftScreen + 1;
        }

        for (int i = 0; i < screenCount; i++) {
            final View layout = (View) getPageAt(i);
            if (!(leftScreen <= i && i <= rightScreen &&
                    (i == forceDrawScreen || shouldDrawChild(layout)))) {
                layout.setLayerType(LAYER_TYPE_NONE, null);
            }
        }

        for (int i = 0; i < screenCount; i++) {
            final View layout = (View) getPageAt(i);

            if (leftScreen <= i && i <= rightScreen &&
                    (i == forceDrawScreen || shouldDrawChild(layout))) {
                if (layout.getLayerType() != LAYER_TYPE_HARDWARE) {
                    layout.setLayerType(LAYER_TYPE_HARDWARE, null);
                }
            }
        }
    }

    protected void overScroll(float amount) {
        acceleratedOverScroll(amount);
    }

    /**
     * Used by the parent to get the content width to set the tab bar to
     * @return
     */
    public int getPageContentWidth() {
        return mContentWidth;
    }

    /**
     * The pages start to slide to a page (the finger lifted, or a tap): with every tab's pages in the pager the strip
     * shows that page's tab at once, not only when they come to rest (the owner on the A55, 2026-11-28).
     */
    @Override
    protected void snapToPage(int whichPage, int delta, int duration, boolean immediate) {
        super.snapToPage(whichPage, delta, duration, immediate);
        if (mTabPages != null && getChildCount() > 0) {
            int index = mTabPages.tabOf(circularEnabled() ? Math.floorMod(whichPage, getChildCount())
                    : Math.max(0, Math.min(getChildCount() - 1, whichPage)));
            if (index != currentTabIndex()) {
                selectTab(index);
            }
        }
    }

    @Override
    protected void onPageEndMoving() {
        super.onPageEndMoving();
        if (mTabPages != null) {
            // The pages came to rest on a page of another tab: that tab is the one shown now
            int index = mTabPages.tabOf(getCurrentPage());
            if (index != currentTabIndex()) {
                selectTab(index);
            } else if (mStrip != null) {
                mStrip.select(index, true);
            }
        }
        mForceDrawAllChildrenNextFrame = true;
        // We reset the save index when we change pages so that it will be recalculated on next
        // rotation
        mSaveInstanceStateItemIndex = -1;
    }

    /*
     * AllAppsView implementation
     */
    public void setup(Launcher launcher, DragController dragController) {
        mLauncher = launcher;
        mDragController = dragController;
    }

    /**
     * We should call thise method whenever the core data changes (mApps, mWidgets) so that we can
     * appropriately determine when to invalidate the PagedView page data.  In cases where the data
     * has yet to be set, we can requestLayout() and wait for onDataReady() to be called in the
     * next onMeasure() pass, which will trigger an invalidatePageData() itself.
     */
    private void invalidateOnDataChange() {
        if (!isDataReady()) {
            // The next measure checks the data for the current content type.
            requestLayout();
        } else {
            cancelAllTasks();
            invalidatePageData();
        }
    }

    public void setApps(ArrayList<AppInfo> list) {
        if (DISABLE_ALL_APPS) return;
        list.sort(LauncherModel.getAppNameComparator());
        setOrderedApps(list, false);
    }

    // Only the first, hidden drawer can wait. Its app data, tabs and search are usable
    // immediately. Opening it before the last widget must also populate the views.
    void setOrderedApps(ArrayList<AppInfo> list, boolean delayViews) {
        if (DISABLE_ALL_APPS) return;
        mAllApps = list;
        loadTabs();
        applyFilter();
        mDrawerLayoutPending = delayViews && !isDataReady() && mContentType == ContentType.Applications;
        if (!mDrawerLayoutPending) updatePageCountsAndInvalidateData();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (mDrawerLayoutPending && visibility == VISIBLE && isShown()) finishDrawerLayout();
    }

    /** Every app, whatever the tab, the folders or the search show; none before the views were made for the first time. */
    List<AppInfo> boundApps() {
        return mDrawerLayoutPending ? java.util.Collections.emptyList() : mAllApps;
    }

    void finishDrawerLayout() {
        if (!mDrawerLayoutPending) return;
        long start = android.os.SystemClock.uptimeMillis();
        updatePageCountsAndInvalidateData();
        long end = android.os.SystemClock.uptimeMillis();
        Log.d(TAG, "Drawer views updated in " + (end - start) + " ms (uptime " + end + ")");
        if (BuildConfig.DEBUG) {
            com.android.launcher66.settings.LogcatWorker.noteStartup("Drawer views",
                    "deferred=true updatedAt=" + end + " updateMs=" + (end - start));
        }
    }

    /** What shows of the apps: all of them, or those whose name matches the search field ({@link AppSearch}). */
    private List<AppInfo> filteredApps(int tab) {
        return AppSearch.filter(inTab(tab, mAllApps), info -> info.title == null ? "" : info.title.toString(), mQuery);
    }

    private void applyFilter() {
        List<AppInfo> shown = filteredApps(mTabId);
        mApps = shown == mAllApps ? mAllApps : new ArrayList<AppInfo>(shown);
        if (continuousTabs()) {
            List<List<AppInfo>> lists = new ArrayList<>();
            for (int id : mTabs.ids()) {
                lists.add(id == mTabId ? mApps : new ArrayList<>(inTab(id, mAllApps)));
            }
            mTabLists = lists;
        } else {
            mTabLists = null;
        }
    }

    /** The search field changed: the list and the pages narrow to the apps that match (the pages start again). */
    void setQuery(String query) {
        String q = query == null ? "" : query;
        if (q.equals(mQuery)) {
            return;
        }
        mQuery = q;
        applyFilter();
        updatePageCountsAndInvalidateData();
        if (mVertical != null) {
            mVertical.scrollToTop();
        }
    }
    private void addAppsWithoutInvalidate(ArrayList<AppInfo> list) {
        // We add it in place, in alphabetical order
        int count = list.size();
        for (int i = 0; i < count; ++i) {
            AppInfo info = list.get(i);
            int index = Collections.binarySearch(mAllApps, info, LauncherModel.getAppNameComparator());
            if (index < 0) {
                mAllApps.add(-(index + 1), info);
            }
        }
    }
    public void addApps(ArrayList<AppInfo> list) {
        if (!DISABLE_ALL_APPS) {
            addAppsWithoutInvalidate(list);
            applyFilter();
            updatePageCountsAndInvalidateData();
        }
    }
    private int findAppByComponent(List<AppInfo> list, AppInfo item) {
        ComponentName removeComponent = item.intent.getComponent();
        int length = list.size();
        for (int i = 0; i < length; ++i) {
            AppInfo info = list.get(i);
            if (info.intent.getComponent().equals(removeComponent)) {
                return i;
            }
        }
        return -1;
    }
    private void removeAppsWithoutInvalidate(ArrayList<AppInfo> list) {
        // loop through all the apps and remove apps that have the same component
        int length = list.size();
        for (int i = 0; i < length; ++i) {
            AppInfo info = list.get(i);
            int removeIndex = findAppByComponent(mAllApps, info);
            if (removeIndex > -1) {
                mAllApps.remove(removeIndex);
            }
        }
    }
    public void removeApps(ArrayList<AppInfo> appInfos) {
        if (!DISABLE_ALL_APPS) {
            removeAppsWithoutInvalidate(appInfos);
            applyFilter();
            updatePageCountsAndInvalidateData();
        }
    }
    public void updateApps(ArrayList<AppInfo> list) {
        // We remove and re-add the updated applications list because it's properties may have
        // changed (ie. the title), and this will ensure that the items will be in their proper
        // place in the list.
        if (!DISABLE_ALL_APPS) {
            removeAppsWithoutInvalidate(list);
            addAppsWithoutInvalidate(list);
            applyFilter();
            updatePageCountsAndInvalidateData();
        }
    }

    public void reset() {
        // If we have reset, then we should not continue to restore the previous state
        mSaveInstanceStateItemIndex = -1;
        if (mVertical != null) {
            mVertical.scrollToTop();
        }
        clearSearch();

        AppsCustomizeTabHost tabHost = getTabHost();
        String tag = tabHost.getCurrentTabTag();
        if (tag != null) {
            if (!tag.equals(tabHost.getTabTagForContentType(ContentType.Applications))) {
                tabHost.setCurrentTabFromContent(ContentType.Applications);
            }
        }

        if (mCurrentPage != 0) {
            invalidatePageData(0);
        }
    }

    private AppsCustomizeTabHost getTabHost() {
        return (AppsCustomizeTabHost) mLauncher.findViewById(R.id.apps_customize_pane);
    }

    public void dumpState() {
        // TODO: Dump information related to current list of Applications, Widgets, etc.
        AppInfo.dumpApplicationInfoList(TAG, "mApps", mApps);
        dumpAppWidgetProviderInfoList(TAG, "mWidgets", mWidgets);
    }

    private void dumpAppWidgetProviderInfoList(String tag, String label,
            ArrayList<Object> list) {
        Log.d(tag, label + " size=" + list.size());
        for (Object i: list) {
            if (i instanceof AppWidgetProviderInfo) {
                AppWidgetProviderInfo info = (AppWidgetProviderInfo) i;
                Log.d(tag, "   label=\"" + info.loadLabel(mPackageManager) + "\" previewImage=" + info.previewImage
                        + " resizeMode=" + info.resizeMode + " configure=" + info.configure
                        + " initialLayout=" + info.initialLayout
                        + " minWidth=" + info.minWidth + " minHeight=" + info.minHeight);
            } else if (i instanceof ResolveInfo) {
                ResolveInfo info = (ResolveInfo) i;
                Log.d(tag, "   label=\"" + info.loadLabel(mPackageManager) + "\" icon="
                        + info.icon);
            }
        }
    }

    public void surrender() {
        // TODO: If we are in the middle of any process (ie. for holographic outlines, etc) we
        // should stop this now.

        // Stop all background tasks
        cancelAllTasks();
    }

    @Override
    public void iconPressed(PagedViewIcon icon) {
        // Reset the previously pressed icon and store a reference to the pressed icon so that
        // we can reset it on return to Launcher (in Launcher.onResume())
        if (mPressedIcon != null) {
            mPressedIcon.resetDrawableState();
        }
        mPressedIcon = icon;
    }

    public void resetDrawableState() {
        if (mPressedIcon != null) {
            mPressedIcon.resetDrawableState();
            mPressedIcon = null;
        }
    }

    /*
     * We load an extra page on each side to prevent flashes from scrolling and loading of the
     * widget previews in the background with the AsyncTasks.
     */
    final static int sLookBehindPageCount = 2;
    final static int sLookAheadPageCount = 2;
    protected int getAssociatedLowerPageBound(int page) {
        final int count = getChildCount();
        int windowSize = Math.min(count, sLookBehindPageCount + sLookAheadPageCount + 1);
        int windowMinIndex = Math.max(Math.min(page - sLookBehindPageCount, count - windowSize), 0);
        return windowMinIndex;
    }
    protected int getAssociatedUpperPageBound(int page) {
        final int count = getChildCount();
        int windowSize = Math.min(count, sLookBehindPageCount + sLookAheadPageCount + 1);
        int windowMaxIndex = Math.min(Math.max(page + sLookAheadPageCount, windowSize - 1),
                count - 1);
        return windowMaxIndex;
    }

    protected String getCurrentPageDescription() {
        int page = getNextPage();
        int stringId = R.string.default_scroll_format;
        int count = 0;

        if (mContentType == ContentType.Applications) {
            stringId = R.string.apps_customize_apps_scroll_format;
            count = mNumAppsPages;
        } else if (mContentType == ContentType.Widgets) {
            stringId = R.string.apps_customize_widgets_scroll_format;
            count = mNumWidgetPages;
        } else {
            throw new RuntimeException("Invalid ContentType");
        }

        return String.format(getContext().getString(stringId), page + 1, count);
    }
}

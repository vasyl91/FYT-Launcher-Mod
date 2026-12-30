package com.android.launcher66;

import android.animation.Animator;
import android.animation.Animator.AnimatorListener;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.LayoutTransition;
import android.animation.ObjectAnimator;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.animation.ValueAnimator.AnimatorUpdateListener;
import android.app.WallpaperManager;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.PointF;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcelable;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.SparseArray;
import android.util.TypedValue;
import android.view.Choreographer;
import android.view.Display;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import androidx.core.view.OneShotPreDrawListener;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.widget.AbsoluteLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.FolderIcon.FolderRingAnimator;
import com.android.launcher66.Launcher.CustomContentCallbacks;
import com.android.launcher66.LauncherSettings.Favorites;
import com.android.launcher66.settings.BarLayouts;
import com.android.launcher66.settings.HorizontalBarDimensions;
import com.android.launcher66.settings.CanbusService;
import com.android.launcher66.settings.Helpers;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.PipEdgeTrim;
import com.android.launcher66.settings.StartPageRule;
import com.android.launcher66.settings.WorkspaceGrids;
import com.android.recycler.AppListDialogFragment;
import com.android.recycler.SimpleDividerDecoration;
import com.syu.util.WindowHost;
import com.syu.util.WindowUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

import share.Config;

/**
 * The workspace is a wide area with a wallpaper and a finite number of pages.
 * Each page contains a number of icons, folders or widgets the user can
 * interact with. A workspace is meant to be used with a fixed width only.
 */
public class Workspace extends SmoothPagedView
        implements DropTarget, DragSource, DragScroller, View.OnTouchListener,
        DragController.DragListener, LauncherTransitionable, ViewGroup.OnHierarchyChangeListener,
        Insettable {
    private static final String TAG = "Launcher.Workspace";

    // Y rotation to apply to the workspace screens
    private static final float WORKSPACE_OVERSCROLL_ROTATION = 24f;

    private static final int CHILDREN_OUTLINE_FADE_OUT_DELAY = 0;
    private static final int CHILDREN_OUTLINE_FADE_OUT_DURATION = 375;
    private static final int CHILDREN_OUTLINE_FADE_IN_DURATION = 100;

    private static final int BACKGROUND_FADE_OUT_DURATION = 350;
    private static final int ADJACENT_SCREEN_DROP_DURATION = 300;
    private static final int FLING_THRESHOLD_VELOCITY = 500;

    private static final float ALPHA_CUTOFF_THRESHOLD = 0.01f;

    // These animators are used to fade the children's outlines
    private ObjectAnimator mChildrenOutlineFadeInAnimation;
    private ObjectAnimator mChildrenOutlineFadeOutAnimation;
    private float mChildrenOutlineAlpha = 0;

    // These properties refer to the background protection gradient used for AllApps and Customize
    private ValueAnimator mBackgroundFadeInAnimation;
    private ValueAnimator mBackgroundFadeOutAnimation;
    private Drawable mBackground;
    boolean mDrawBackground = true;
    private float mBackgroundAlpha = 0;

    private static final long CUSTOM_CONTENT_GESTURE_DELAY = 200;
    private long mTouchDownTime = -1;
    private long mCustomContentShowTime = -1;

    private LayoutTransition mLayoutTransition;
    private final WallpaperManager mWallpaperManager;
    private IBinder mWindowToken;

    private final int mOriginalDefaultPage;
    private int mDefaultPage;

    private ShortcutAndWidgetContainer mDragSourceInternal;
    private static boolean sAccessibilityEnabled;

    // The screen id used for the empty screen always present to the right.
    private final static long EXTRA_EMPTY_SCREEN_ID = -201;
    private final static long CUSTOM_CONTENT_SCREEN_ID = -301;

    private final HashMap<Long, CellLayout> mWorkspaceScreens = new HashMap<>();
    private final ArrayList<Long> mScreenOrder = new ArrayList<>();

    /**
     * CellInfo for the cell that is currently being dragged
     */
    private CellLayout.CellInfo mDragInfo;

    /**
     * Target drop area calculated during last acceptDrop call.
     */
    private int[] mTargetCell = new int[2];
    private int mDragOverX = -1;
    private int mDragOverY = -1;

    static Rect mLandscapeCellLayoutMetrics = null;
    static Rect mPortraitCellLayoutMetrics = null;
    /** The rows and columns the two rectangles above were worked out for; another setting works them out again. */
    private static int sCellLayoutMetricsGrid;

    CustomContentCallbacks mCustomContentCallbacks;
    boolean mCustomContentShowing;
    private float mLastCustomContentScrollProgress = -1f;
    private String mCustomContentDescription = "";

    /**
     * The CellLayout that is currently being dragged over
     */
    private CellLayout mDragTargetLayout = null;
    /**
     * The CellLayout that we will show as glowing
     */
    private CellLayout mDragOverlappingLayout = null;

    /**
     * The CellLayout which will be dropped to
     */
    private CellLayout mDropToLayout = null;

    private Launcher mLauncher;
    private IconCache mIconCache;
    private DragController mDragController;

    // These are temporary variables to prevent having to allocate a new object just to
    // return an (x, y) value from helper functions. Do NOT use them to maintain other state.
    private final int[] mTempCell = new int[2];
    private final int[] mTempPt = new int[2];
    private final int[] mTempEstimate = new int[2];
    private float[] mDragViewVisualCenter = new float[2];
    private final float[] mTempCellLayoutCenterCoordinates = new float[2];
    private final Matrix mTempInverseMatrix = new Matrix();

    private SpringLoadedDragController mSpringLoadedDragController;
    private final float mSpringLoadedShrinkFactor;
    private final float mOverviewModeShrinkFactor;
    private final int mOverviewModePageOffset;

    // State variable that indicates whether the pages are small (ie when you're
    // in all apps or customize mode)

    enum State { NORMAL, SPRING_LOADED, SMALL, OVERVIEW}

    private State mState = State.NORMAL;
    private boolean mIsSwitchingState = false;

    boolean mAnimatingViewIntoPlace = false;
    boolean mIsDragOccuring = false;
    boolean mChildrenLayersEnabled = true;

    private boolean mStripScreensOnPageStopMoving = false;

    /** Is the user is dragging an item near the edge of a page? */
    private boolean mInScrollArea = false;

    private final HolographicOutlineHelper mOutlineHelper;
    private Bitmap mDragOutline = null;
    private final Rect mTempRect = new Rect();
    private final int[] mTempXY = new int[2];
    private final int[] mTempVisiblePagesRange = new int[2];
    private boolean mOverscrollTransformsSet;
    private float mLastOverscrollPivotX;
    public static final int DRAG_BITMAP_PADDING = 2;
    private final boolean mWorkspaceFadeInAdjacentScreens;

    WallpaperOffsetInterpolator mWallpaperOffset;
    private Runnable mDelayedResizeRunnable;
    private Runnable mDelayedSnapToPageRunnable;
    private final Point mDisplaySize = new Point();
    private final int mCameraDistance;

    // Variables relating to the creation of user folders by hovering shortcuts over shortcuts
    private static final int FOLDER_CREATION_TIMEOUT = 0;
    private static final int REORDER_TIMEOUT = 250;
    private final Alarm mFolderCreationAlarm = new Alarm();
    private final Alarm mReorderAlarm = new Alarm();
    private FolderRingAnimator mDragFolderRingAnimator = null;
    private FolderIcon mDragOverFolderIcon = null;
    private boolean mCreateUserFolderOnDrop = false;
    private boolean mAddToExistingFolderOnDrop = false;
    private final DropTarget.DragEnforcer mDragEnforcer;
    private float mMaxDistanceForFolderCreation;

    // Variables relating to touch disambiguation (scrolling workspace vs. scrolling a widget)
    private float mXDown;
    private float mYDown;
    final static float START_DAMPING_TOUCH_SLOP_ANGLE = (float) Math.PI / 6;
    final static float MAX_SWIPE_ANGLE = (float) Math.PI / 3;
    final static float TOUCH_SLOP_DAMPING_FACTOR = 4;

    // Relating to the animation of items being dropped externally
    public static final int ANIMATE_INTO_POSITION_AND_DISAPPEAR = 0;
    public static final int ANIMATE_INTO_POSITION_AND_REMAIN = 1;
    public static final int ANIMATE_INTO_POSITION_AND_RESIZE = 2;
    public static final int COMPLETE_TWO_STAGE_WIDGET_DROP_ANIMATION = 3;
    public static final int CANCEL_TWO_STAGE_WIDGET_DROP_ANIMATION = 4;

    // Related to dragging, folder creation and reordering
    private static final int DRAG_MODE_NONE = 0;
    private static final int DRAG_MODE_CREATE_FOLDER = 1;
    private static final int DRAG_MODE_ADD_TO_FOLDER = 2;
    private static final int DRAG_MODE_REORDER = 3;
    private int mDragMode = DRAG_MODE_NONE;
    private int mLastReorderX = -1;
    private int mLastReorderY = -1;

    private SparseArray<Parcelable> mSavedStates;
    private final ArrayList<Integer> mRestoredPages = new ArrayList<>();

    // These variables are used for storing the initial and final values during workspace animations
    private int mSavedScrollX;
    private float mSavedRotationY;
    private float mSavedTranslationX;

    private float mCurrentScale;
    private float mNewScale;
    private float[] mOldBackgroundAlphas;
    private float[] mOldAlphas;
    private float[] mNewBackgroundAlphas;
    private float[] mNewAlphas;
    private float mTransitionProgress;
    /** When the vertical bar's window began to fade with the drawer coming in (for the log). */
    private long mVerticalFadeStart;

    private Runnable mDeferredAction;
    private boolean mDeferDropAfterUninstall;
    private boolean mUninstallSuccessful;

    private Animator mWorkspaceAnim;

    public CellLayout[] customScreen = new CellLayout[LauncherApplication.sApp.getResources().getInteger(R.integer.apps_customepage_count)];
    public static int apps_customepage_count = LauncherApplication.sApp.getResources().getInteger(R.integer.apps_customepage_count);
    private SharedPreferences mPrefs;
    /** The layout creator's switch for the touch code (UserLayoutFlag): a field, not a read per touch. */
    private UserLayoutFlag mUserLayout;
    /** The swipes up and down of the home screen (HomeGestures). */
    private HomeGestures mHomeGestures;
    public AbsoluteLayout absoluteLayout;
    private final Handler stripHandler = new Handler(Looper.getMainLooper());
    private Runnable stripAction;
    private static final long STRIP_DELAY = 2500;
    /**
     * The screen an item dropped from the tray is on its way to, and since when. The item is added
     * only after the drop animation, often after the bind or configure activity too, and a strip
     * in between took the still empty screen: a new screen at the end was dropped from the
     * database and the workspace went to the one before it. Kept until the add ends, at most
     * SCREEN_AWAITING_ADD_MAX_MS.
     */
    private long mScreenAwaitingAdd = ItemInfo.NO_ID;
    private long mScreenAwaitingAddSince;
    private static final long SCREEN_AWAITING_ADD_MAX_MS = 120_000L;
    /** How many times in a row a plan of the model did not fit the pages; see applyScreenStrip(). */
    private int mStripRetries = 0;
    private static final int STRIP_MAX_RETRIES = 3;
    private final Helpers helpers = new Helpers();
    public static final long CUSTOM_CONTENT_SCREEN_ID1 = WorkspaceScreenPlan.USER_PAGE_ID;
    private View workspaceView;
    private final boolean isDebug;
    public boolean backPressed = false;
    private View overlayHorizontalBar;
    private WindowManager.LayoutParams overlayWindowParams;
    private WindowManager overlayWindowManager;
    private View mBarMusicWidget;
    private View mBarDateWidget;
    private View mBarWeatherWidget;
    private ImageView showBarIcon;
    private ImageView horizontalBarAllApps;
    private RecyclerView horizontalBarRecycler;
    private ImageView horizontalBarBg;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    private ScheduledFuture<?> autoHideFuture;
    /** "Horizontal bar text and button color": a colour, or ViewTint.NONE. */
    private int barTint = ViewTint.NONE;
    private boolean widgetBar = false;
    /**
     * "Display horizontal bar" (HorizontalBarPlacement): off, the user layout has no horizontal bar: the page takes the
     * layout without the widget bar, the bar's own views are gone, and no window, handle or button is made for it.
     */
    private boolean mHorizontalShown = true;
    private boolean autoHideHorizontalBar = false;
    private boolean isOverlayShowing = false;
    private boolean isOverlayAnimating = false;
    boolean pipInitialized = false;
    private final Object overlayLock = new Object();

    // Auto-hide bar transitions. The overlay slides in and out while whatever stands for the
    // hidden bar - the collapsed button with the vertical bar, the edge handle without it - fades the
    // other way, so no frame shows both of them or neither.
    private static final long BAR_SHOW_DURATION_MS = 220;
    private static final long BAR_HIDE_DURATION_MS = 180;
    private static final long COLLAPSED_BAR_FADE_OUT_MS = 120;
    private static final long EDGE_HANDLE_FADE_MS = 150;
    // The edge handle returns only in the second half of the slide-out. It is an overlay window:
    // when the bar goes away because an app is being launched (Launcher.cleanWidgetBar()), onPause()
    // hides it again before it can show above the incoming app.
    private static final long EDGE_HANDLE_RETURN_DELAY_MS = BAR_HIDE_DURATION_MS / 2;
    private static final float COLLAPSED_BUTTON_ALPHA = 0.5f;
    /** The overlay bar is shown or sliding in (false again as soon as it starts sliding out). */
    private boolean mBarRevealed = false;
    /** The overlay bar is sliding out; it is removed when the animation ends. */
    private boolean mOverlayHideAnimating = false;
    /** When a touch on the page put the auto-hide bar away, {@code SystemClock.uptimeMillis()} ({@link #toggleAutoHideBar}). */
    private long mBarTouchedAwayAt;
    /** A finger is on the overlay window (BarSwipeFrame). */
    private boolean mOverlayTouchHeld = false;
    /** The overlay bar has slid out, but its window stays until the finger is lifted. */
    private boolean mOverlayRemoveAtUp = false;
    /** The auto-hide timer ran out while a finger was on the overlay: hide it when lifted. */
    private boolean mOverlayHideAtUp = false;
    private final BarSwipeFrame.Host mBarSwipeHost = new BarSwipeFrame.Host() {
        @Override
        public boolean feed(MotionEvent e) {
            return handleExternalSwipe(e);
        }

        @Override
        public boolean isPaging() {
            return isExternalSwipePaging();
        }

        @Override
        public void onTouchStarted() {
            synchronized (overlayLock) {
                mOverlayTouchHeld = true;
            }
            mLauncher.mMusicWidget.onBarTouchDown();
        }

        @Override
        public void onPagingStarted() {
            hideOverlayForSwipe();
        }

        @Override
        public void onTouchEnded() {
            onOverlayTouchEnded();
        }
    };
    /**
     * 'Horizontal bar on every page' (HorizontalBarPlacement), read when the first page is built. Without
     * auto-hide the bar of the other pages is a persistent overlay (the bar's overlay window with
     * no timer); with it every page has the edge handle.
     */
    private boolean mEveryPage = false;
    /** The overlay window (shown, or in standby) is the persistent one, not the auto-hide bar. */
    private boolean mOverlayPersistent = false;
    /**
     * The persistent bar is shown by the overlay: the widgets of the bar are bound to its views.
     * In standby the window exists but the widgets belong to the page's own bar. It stays set while
     * the bar fades out (parking), until the widgets are given back.
     */
    private boolean mPersistentShown = false;
    /** The persistent bar is fading out to standby; counted as standby, so a new move can activate it. */
    private boolean mPersistentParking = false;
    /** Counts the changes that cancel a fade-out in progress: its end action must not run after them. */
    private int mPersistentGen = 0;
    /** The window being built is a standby one: invisible, not touchable, widgets left to the page's bar. */
    private boolean mBuildStandby = false;
    /** The vertical bar setting of the page that was built last. */
    private boolean mVerticalBar = false;
    /** The vertical bar and the edge handle are on the same side (BarLayout.sidesAgree()). */
    private boolean mBarSidesAgree = true;
    /** The collapsed bar of the first page has its button in the corner of the vertical bar (auto-hide). */
    private boolean mCollapsedButton = false;
    /** 'Vertical bar on every page' is on (and the vertical bar and the user layout with it). */
    private boolean mVerticalEveryPage = false;
    /** Adding the persistent overlay failed (no permission): not tried again until the page is rebuilt. */
    private boolean mPersistentFailed = false;
    /**
     * The first page built last has been laid out: the bars' windows, which take their places from it, may be
     * built. Set in that page's first frame (createUserPage()).
     */
    private boolean mFirstPageLaidOut = false;
    /** Auto-hide without the vertical bar, or with 'every page': the edge handle replaces the collapsed button. */
    private boolean mEdgeHandleMode = false;
    /** The launcher is resumed; set by Launcher.onPause() and onResume(). */
    private boolean mEdgeHandleHostVisible = false;
    private HorizontalBarEdgeHandle mEdgeHandle;

    private TextView titleText;
    private TextView artistText;
    private TextView cityText;
    private TextView weatherText;
    private TextView tempText;
    private TextView dateText;
    private TextView weekText;
    private int orientation;

    /**
     * Bar text fitting.
     *
     * The bar TextViews are declared with textSize="0sp" in XML, so they are visible ONLY after
     * adjustTextSize() has measured them. That used to happen exactly once, in a single post():
     * when the page was rebuilt while the window was stopped or still resizing after a wake,
     * the parent measured 0 (or a few px), the text stayed at 0sp (or ~1sp with a tiny
     * maxHeight), and nothing ever measured it again - only a full reload from the settings did.
     *
     * Each fitted TextView now keeps a layout listener on its parent and is refitted whenever
     * the parent gets a real size, a minimum size is enforced, and transient layouts are skipped.
     */
    private static final float BAR_TEXT_MIN_SP = 8f;
    /** The share of its slot the weather texts may fill. */
    private static final float BAR_WEATHER_SHARE = 0.65f;
    private static final float BAR_TEXT_MAX_SP = 300f;
    /** A parent lower than this fraction of the bar height is a transient layout - do not fit from it. */
    private static final float BAR_TEXT_MIN_PARENT_FRACTION = 0.25f;
    /** Safety net against a layout feedback loop: at most this many refits per window. */
    private static final int BAR_TEXT_MAX_REFITS_PER_WINDOW = 8;
    private static final long BAR_TEXT_REFIT_WINDOW_MS = 2000L;

    private static final class BarTextFit {
        final View parent;
        final float targetSize;
        View.OnLayoutChangeListener listener;
        /** Parent height the current text size was computed from; -1 = not fitted yet. */
        int fittedParentHeight = -1;
        long refitWindowStartMs = 0L;
        int refitsInWindow = 0;
        boolean refitLimitLogged = false;

        BarTextFit(View parent, float targetSize) {
            this.parent = parent;
            this.targetSize = targetSize;
        }
    }

    private final Map<TextView, BarTextFit> mBarTextFits = new HashMap<>();

    private final Runnable mBindPages = new Runnable() {
        @Override
        public void run() {
            if (mLauncher == null || mLauncher.getModel() == null) {
                return;
            }
            mLauncher.getModel().bindRemainingSynchronousPages();
        }
    };

    /**
     * Used to inflate the Workspace from XML.
     *
     * @param context The application's context.
     * @param attrs The attributes set containing the Workspace's customization values.
     */
    public Workspace(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    /**
     * Used to inflate the Workspace from XML.
     *
     * @param context The application's context.
     * @param attrs The attributes set containing the Workspace's customization values.
     * @param defStyle Unused.
     */
    public Workspace(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        long created = BuildConfig.DEBUG ? SystemClock.uptimeMillis() : 0;
        mContentIsRefreshable = false;

        mOutlineHelper = HolographicOutlineHelper.obtain(context);

        mDragEnforcer = new DropTarget.DragEnforcer(context);
        // With workspace, data is available straight from the get-go
        setDataIsReady();

        mLauncher = (Launcher) context;
        // The settings are in the field before the first touch: a touch can come before the first page is built.
        mPrefs = HomePrefs.of(context);
        mUserLayout = new UserLayoutFlag(mPrefs);
        mHomeGestures = new HomeGestures(this, this);
        final Resources res = getResources();
        mWorkspaceFadeInAdjacentScreens = res.getBoolean(R.bool.config_workspaceFadeAdjacentScreens);
        mFadeInAdjacentScreens = false;
        mWallpaperManager = WallpaperManager.getInstance(context);

        TypedArray a = context.obtainStyledAttributes(attrs,
                R.styleable.Workspace, defStyle, 0);
        mSpringLoadedShrinkFactor =
            res.getInteger(R.integer.config_workspaceSpringLoadShrinkPercentage) / 100.0f;
        mOverviewModeShrinkFactor =
                res.getInteger(R.integer.config_workspaceOverviewShrinkPercentage) / 100.0f;
        mOverviewModePageOffset = res.getDimensionPixelSize(R.dimen.overview_mode_page_offset);
        mCameraDistance = res.getInteger(R.integer.config_cameraDistance);
        mOriginalDefaultPage = mDefaultPage = a.getInt(R.styleable.Workspace_defaultScreen, 1);
        a.recycle();

        setOnHierarchyChangeListener(this);
        setHapticFeedbackEnabled(false);

        // startBinding removes every page. On a fresh home let bindScreens create
        // them once, in the final order, without waiting for a provider read here.
        if (mLauncher.deferWorkspaceScreens()) {
            Log.d(TAG, "Deferring initial workspace screens until bindScreens");
        } else {
            loadWorkspaceScreensFromProvider();
        }

        initWorkspace();
        
        // Disable multitouch across the workspace/all apps/customize tray
        setMotionEventSplittingEnabled(true);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        isDebug = BuildConfig.DEBUG;
        if (mLauncher.startupLayout != null) {
            StartupTiming.Layout profile = mLauncher.startupLayout;
            long now = SystemClock.uptimeMillis();
            profile.workspaceInflated += now - created;
            profile.throughWorkspace = now - profile.inflateAt;
            profile.throughWorkspaceCpu = StartupTiming.cpuMillis() - profile.inflateCpu;
        }
    }

    @Override
    public void setInsets(Rect insets) {
        mInsets.set(insets);
    }

    // estimate the size of a widget with spans hSpan, vSpan. return MAX_VALUE for each
    // dimension if unsuccessful
    public int[] estimateItemSize(int hSpan, int vSpan,
                                  boolean springLoaded) {
        int[] size = new int[2];
        if (getChildCount() > 0) {
            // Use the first non-custom page to estimate the child position
            CellLayout cl = (CellLayout) getChildAt(numCustomPages());
            Rect r = estimateItemPosition(cl, 0, 0, hSpan, vSpan);
            size[0] = r.width();
            size[1] = r.height();
            if (springLoaded) {
                size[0] *= (int) mSpringLoadedShrinkFactor;
                size[1] *= (int) mSpringLoadedShrinkFactor;
            }
            return size;
        } else {
            size[0] = Integer.MAX_VALUE;
            size[1] = Integer.MAX_VALUE;
            return size;
        }
    }

    public Rect estimateItemPosition(CellLayout cl,
                                     int hCell, int vCell, int hSpan, int vSpan) {
        Rect r = new Rect();
        if (cl == null) {
            Log.w(TAG, "estimateItemPosition: CellLayout is null; attempting fallback");
            if (getChildCount() > 0) {
                cl = (CellLayout) getChildAt(numCustomPages());
            }
            if (cl == null) {
                // Give a zero rect to avoid crash. Caller should handle this case.
                return r;
            }
        }
        cl.cellToRect(hCell, vCell, hSpan, vSpan, r);
        return r;
    }

    public void onDragStart(final DragSource source, Object info, int dragAction) {
        mIsDragOccuring = true;
        // A long press inside a resize frame keeps it until its widget is picked up: the widget leaves the frame
        // (ResizeFrameTouch); the drop brings a new one
        DragLayer frames = mLauncher != null ? mLauncher.getDragLayer() : null;
        if (frames != null) frames.clearResizeFrames("an item is picked up");
        updatePersistentBar("drag start");
        updateChildrenLayersEnabled(false);
        mLauncher.lockScreenOrientation();
        mLauncher.onInteractionBegin();
        setChildrenBackgroundAlphaMultipliers(1f);
        // Prevent any Un/InstallShortcutReceivers from updating the db while we are dragging
        InstallShortcutReceiver.enableInstallQueue();
        UninstallShortcutReceiver.enableUninstallQueue();
        post(() -> {
            if (mIsDragOccuring) {
                addExtraEmptyScreenOnDrag();
            }
        });
    }

    public void onDragEnd() {
        mIsDragOccuring = false;
        updatePersistentBar("drag end");
        // Once the drop is done: every item of every page lies wholly in its grid and in cells of its own
        // (PageFit, CellOverlap); one that does not is moved, and the log says which and from where
        post(() -> checkItemsOfPages("drag end"));
        updateChildrenLayersEnabled(false);
        mLauncher.unlockScreenOrientation(false);

        // Re-enable any Un/InstallShortcutReceiver and now process any queued items
        InstallShortcutReceiver.disableAndFlushInstallQueue(getContext());
        UninstallShortcutReceiver.disableAndFlushUninstallQueue(getContext());

        removeExtraEmptyScreen();
        mDragSourceInternal = null;
        mLauncher.onInteractionEnd();

        mReorderAlarm.setOnAlarmListener(null);
        if (mLauncher.mColdPip != null) post(() -> {
            if (mLauncher != null && mLauncher.mColdPip != null) mLauncher.mColdPip.request("drag end", false);
        });
    }

    /**
     * Initializes various states for this workspace.
     */
    protected void initWorkspace() {
        Context context = getContext();
        mCurrentPage = mDefaultPage;
        Launcher.setScreen(mCurrentPage);
        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
        mIconCache = app.getIconCache();
        setWillNotDraw(false);
        setClipChildren(false);
        setClipToPadding(false);
        setChildrenDrawnWithCacheEnabled(true);

        // This is a bit of a hack to account for the fact that we translate the workspace
        // up a bit, and still need to draw the background covering the whole screen.
        setMinScale(mOverviewModeShrinkFactor - 0.2f);
        setupLayoutTransition();

        try {
            mBackground = ContextCompat.getDrawable(context, R.drawable.apps_customize_bg);
        } catch (Resources.NotFoundException e) {
            // In this case, we will skip drawing background protection
        }

        mWallpaperOffset = new WallpaperOffsetInterpolator();
        Display display = mLauncher.getWindowManager().getDefaultDisplay();
        display.getSize(mDisplaySize);

        // grid.iconSizePx is the icon's pixels taken as dp (the density times the icon on a
        // phone), and the distance is kept so: it feels right as it is.
        mMaxDistanceForFolderCreation = (0.55f * grid.iconSizePx);
        mFlingThresholdVelocity = (int) (FLING_THRESHOLD_VELOCITY * mDensity);
    }

    private void loadWorkspaceScreensFromProvider() {
        long[] ids = WorkspaceScreensPreload.take();
        if (ids == null) {
            WorkspaceScreensPreload.Screens screens = WorkspaceScreensPreload.query(mLauncher.getContentResolver());
            if (screens != null) ids = screens.ids();
        }
        if (ids == null) {
            Log.w(TAG, "loadWorkspaceScreensFromProvider: query returned null");
            return;
        }
        // Clear existing in-memory maps (start clean)
        mScreenOrder.clear();
        mWorkspaceScreens.clear();

        for (long screenId : ids) {
            // Create the CellLayout page for this persisted id
            CellLayout page = (CellLayout) LayoutInflater.from(getContext())
                    .inflate(R.layout.workspace_screen, this, false);
            page.useWorkspaceGrid(false);

            // make sure layout params are correct for PagedView.
            LayoutParams lp = new LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            );
            page.setLayoutParams(lp);

            // put into maps and add view (append at end)
            mScreenOrder.add(screenId);
            mWorkspaceScreens.put(screenId, page);
            addView(page); // append (safe)
        }
    }

    private void setupLayoutTransition() {
        // We want to show layout transitions when pages are deleted, to close the gap.
        mLayoutTransition = new LayoutTransition();
        mLayoutTransition.enableTransitionType(LayoutTransition.DISAPPEARING);
        mLayoutTransition.enableTransitionType(LayoutTransition.CHANGE_DISAPPEARING);
        mLayoutTransition.disableTransitionType(LayoutTransition.APPEARING);
        mLayoutTransition.disableTransitionType(LayoutTransition.CHANGE_APPEARING);
        setLayoutTransition(mLayoutTransition);
    }

    void enableLayoutTransitions() {
        setLayoutTransition(mLayoutTransition);
    }
    void disableLayoutTransitions() {
        setLayoutTransition(null);
    }

    @Override
    protected int getScrollMode() {
        return SmoothPagedView.X_LARGE_MODE;
    }

    @Override
    public void onChildViewAdded(View parent, View child) {
        if (!(child instanceof CellLayout cl)) {
            throw new IllegalArgumentException("A Workspace can only have CellLayout children.");
        }
        cl.setOnInterceptTouchListener(this);
        cl.setClickable(true);
        cl.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        super.onChildViewAdded(parent, child);
    }

    protected boolean shouldDrawChild(View child) {
        final CellLayout cl = (CellLayout) child;
        return super.shouldDrawChild(child) &&
            (mIsSwitchingState ||
             cl.getShortcutsAndWidgets().getAlpha() > 0 ||
             cl.getBackgroundAlpha() > 0);
    }

    /**
     * @return The open folder on the current screen, or null if there is none
     */
    public Folder getOpenFolder() {
        DragLayer dragLayer = mLauncher.getDragLayer();
        int count = dragLayer.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = dragLayer.getChildAt(i);
            if (child instanceof Folder folder) {
                if (folder.getInfo() != null && folder.getInfo().opened)
                    return folder;
            }
        }
        return null;
    }

    public boolean isTouchActive() {
        return mTouchState != TOUCH_STATE_REST;
    }

    public void removeAllWorkspaceScreens() {
        // Disable all layout transitions before removing all pages to ensure that we don't get the
        // transition animations competing with us changing the scroll when we add pages or the
        // custom content screen
        disableLayoutTransitions();

        // Since we increment the current page when we call addCustomContentPage via bindScreens
        // (and other places), we need to adjust the current page back when we clear the pages
        if (hasCustomContent()) {
            removeCustomContentPage();
        }

        // Remove the pages and clear the screen models
        removeAllViews();
        mScreenOrder.clear();
        mWorkspaceScreens.clear();

        // Re-enable the layout transitions
        enableLayoutTransitions();
    }

    public long insertNewWorkspaceScreenBeforeEmptyScreen(long screenId) {
        // Find the index to insert this view into.  If the empty screen exists, then
        // insert it before that.
        int insertIndex = mScreenOrder.indexOf(EXTRA_EMPTY_SCREEN_ID);
        if (insertIndex < 0) {
            insertIndex = mScreenOrder.size();
        }
        return insertNewWorkspaceScreen(screenId, insertIndex);
    }

    public void insertNewWorkspaceScreen(long screenId) {
        insertNewWorkspaceScreen(screenId, getChildCount());
    }

    public long insertNewWorkspaceScreen(long screenId, int insertIndex) {
        // Check for duplicates
        if (mScreenOrder.contains(screenId)) {
            Log.e(TAG, "insertNewWorkspaceScreen: DUPLICATE! screen id=" + screenId + " already in mScreenOrder=" + mScreenOrder);
            return screenId;
        }
        
        if (mWorkspaceScreens.containsKey(screenId)) {
            Log.e(TAG, "insertNewWorkspaceScreen: screen id=" + screenId + " already in mWorkspaceScreens");
            return screenId;
        }

        // Create the CellLayout
        CellLayout newScreen = (CellLayout) LayoutInflater.from(getContext())
                .inflate(R.layout.workspace_screen, this, false);
        
        newScreen.setOnLongClickListener(mLongClickListener);
        newScreen.setOnClickListener(mLauncher);
        newScreen.setSoundEffectsEnabled(false);
        // The rows and columns of a page after the first, beside the bars that are on every page (WorkspaceGrid)
        newScreen.useWorkspaceGrid(false);
        
        // Add to data structures
        mScreenOrder.add(insertIndex, screenId);
        mWorkspaceScreens.put(screenId, newScreen);
        
        // Add view
        PagedView.LayoutParams lp = new PagedView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        );
        addView(newScreen, insertIndex, lp);
        
        return screenId;
    }

    public void createUserPage() {
        cleanupAllResources();
        cancelPendingAutoHide();
        clearWidgetReferences();
        mBarRevealed = false;
        helpers.setInAllApps(false);
        helpers.setInWidgets(false);
        helpers.setInOverviewMode(false);
        mPrefs = HomePrefs.of(this.getContext());
        mUserLayout.refresh();
        boolean verticalBar = mPrefs.getBoolean(Keys.VERTICAL_BAR, false);
        mVerticalBar = verticalBar;
        BarLayout sides = BarLayouts.sides(mPrefs, verticalBar);
        mBarSidesAgree = sides.sidesAgree();
        mCollapsedButton = sides.buttonShown();
        mVerticalEveryPage = verticalBar && BarLayouts.verticalEveryPage(mPrefs);
        // The widget bar is the bar of the user layout; the stock layout has none (D-85)
        widgetBar = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        mHorizontalShown = CreatorPrefs.of(mPrefs).getBoolean(Keys.DISPLAY_HORIZONTAL_BAR, true);
        if (!mHorizontalShown) {
            widgetBar = false;   // no bar, so no widgets in it
        }
        barTint = WidgetStyler.barTint(mPrefs);
        boolean userLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        boolean userStats = mPrefs.getBoolean(Keys.USER_STATS, false);
        orientation = getResources().getConfiguration().orientation;

        if (customScreen[0] != null) {
            mWorkspaceScreens.remove(CUSTOM_CONTENT_SCREEN_ID1);
            mScreenOrder.remove(CUSTOM_CONTENT_SCREEN_ID1);
            removeView(customScreen[0]);
        }

        customScreen[0] = (CellLayout) this.mLauncher.getLayoutInflater().inflate(R.layout.workspace_custom, null);
        // Before anything is put on it: the rows and columns of the first page, beside its bars (WorkspaceGrid)
        customScreen[0].useWorkspaceGrid(true);
        CellLayout workspaceLayout = this.mLauncher.findViewById(R.id.workspace_custom);

        if (userLayout) {
            if (verticalBar) {
                if (widgetBar) {
                    workspaceView = this.mLauncher.getLayoutInflater().inflate(R.layout.custom_layout_two_user_vertical, workspaceLayout, false);
                    customScreen[0].addView(workspaceView);
                } else {
                    workspaceView = this.mLauncher.getLayoutInflater().inflate(R.layout.custom_layout_one_user_vertical, workspaceLayout, false);
                    customScreen[0].addView(workspaceView);
                }
            } else {
                if (widgetBar) {
                    workspaceView = this.mLauncher.getLayoutInflater().inflate(R.layout.custom_layout_two_user, workspaceLayout, false);
                    customScreen[0].addView(workspaceView);
                } else {
                    workspaceView = this.mLauncher.getLayoutInflater().inflate(R.layout.custom_layout_one_user, workspaceLayout, false);
                    customScreen[0].addView(workspaceView);
                }
            }

            if (widgetBar) {
                // Before any view of the music widget is looked up: a hidden date or weather
                // replaces it with its wide variant, which has the same ids.
                WidgetBarLayout.apply(workspaceView, this.mLauncher.getLayoutInflater(), mPrefs,
                        orientation == Configuration.ORIENTATION_PORTRAIT);
                WidgetBarLayout.arrangeLines(workspaceView, mPrefs);
                mLauncher.removeCustomView("WS_Music_Two");
                mBarMusicWidget = workspaceView.findViewById(R.id.rl_music_two);
                mLauncher.initMusicBarView(mBarMusicWidget);
                mLauncher.preSetMusicWidgets();
                mBarWeatherWidget = workspaceView.findViewById(R.id.bar_widget_weather);
            }
            // The elements in the order chosen in the settings, tied as the window ties them (BarOrderLayout)
            BarOrderLayout.apply(workspaceView, mPrefs, orientation == Configuration.ORIENTATION_PORTRAIT);
            // After the widget bar has chosen its variant: the bars to their edges
            applyBarConstraints(workspaceView, verticalBar, true);
            
            horizontalBarAllApps = workspaceView.findViewById(R.id.rl_allapps);
            ViewTint.tintImage(horizontalBarAllApps, barTint);

            horizontalBarRecycler = workspaceView.findViewById(R.id.recycler_view);
            
            horizontalBarBg = workspaceView.findViewById(R.id.iv_list_bg);
            // Always set, the default too: the bar that is on screen then follows a choice back to it (BarBackground)
            horizontalBarBg.setImageDrawable(BarBackground.horizontal(getContext(), mPrefs,
                    CreatorPrefs.of(mPrefs).getBoolean(Keys.HORIZONTAL_BAR_TOP, false)));
            applyVerticalBarBackground(workspaceView);

            // Resizable horizontal bar (no-op when Keys.RESIZABLE_HORIZONTAL_BAR is off). Has to run before
            // toggleHorizontalBar(): hideNormalHorizontalBar() collapses iv_list_bg, and the XML size of
            // every bar view must be captured before anything overrides it.
            applyResizableHorizontalBar("createUserPage");

            autoHideHorizontalBar = mPrefs.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false);
            // Without the vertical bar there is no collapsed button: the bar is revealed through the
            // edge handle (HorizontalBarEdgeHandle), which updateEdgeHandle() shows and hides.
            mEveryPage = mPrefs.getBoolean(Keys.HORIZONTAL_BAR_EVERY_PAGE, false);
            mPersistentFailed = false;
        mVerticalWindowFailed = false;
            // With the vertical bar on the handle's side the first page has the collapsed button; the other
            // pages, if the bar is on every page, have the handle. With the vertical bar on the other side
            // than the handle, every page has the handle and the first one has no button.
            mEdgeHandleMode = autoHideHorizontalBar && (mEveryPage || !mCollapsedButton);
            if (!mHorizontalShown) {
                autoHideHorizontalBar = false;
                mEveryPage = false;
                mEdgeHandleMode = false;
                hideHorizontalBarViews();
                Log.i(TAG, "Display horizontal bar off: no horizontal bar on any page");
            }
            if (autoHideHorizontalBar) {
                toggleHorizontalBar();              
            }
        } else {
            mEdgeHandleMode = false;
            mEveryPage = false;
            // The creator's auto-hide: the field stays from a user layout this workspace was built with before
            autoHideHorizontalBar = false;
            workspaceView = this.mLauncher.getLayoutInflater().inflate(R.layout.custom_layout_one, workspaceLayout, false);
            customScreen[0].addView(workspaceView);
            applyBarConstraints(workspaceView, true);
            applyVerticalBarBackground(workspaceView);

            TextView naviTextSize = workspaceView.findViewById(R.id.tv_map);
            naviTextSize.setTextSize(TypedValue.COMPLEX_UNIT_SP, Launcher.textSizeTitle);
            // The welcome says what this device can do (WelcomeText)
            WelcomeText.Kind welcome = WelcomeText.kind(DeviceIdentity.is7870(), LauncherApplication.isFytDevice());
            naviTextSize.setText(welcome == WelcomeText.Kind.UNIT_7870 ? R.string.welcome_7870
                    : welcome == WelcomeText.Kind.FYT ? R.string.welcome_fyt : R.string.welcome_other);
            TextView dateTextSize = workspaceView.findViewById(R.id.date);
            dateTextSize.setTextSize(TypedValue.COMPLEX_UNIT_SP, Launcher.widgetTextSizeBasic);
            TextView weekTextSize = workspaceView.findViewById(R.id.curWeek);
            weekTextSize.setTextSize(TypedValue.COMPLEX_UNIT_SP, Launcher.widgetTextSizeBasic);

            View mUserMusicWidget = workspaceView.findViewById(R.id.rl_music);
            this.mLauncher.initMusicWidgetView(mUserMusicWidget);
            this.mLauncher.bindMusicWidgetOnclickListener(mUserMusicWidget);
            this.mLauncher.preSetMusicWidgets();
        }

        for (int i = 0; i < LauncherApplication.sApp.getResources().getInteger(R.integer.apps_customepage_count); i++) {
            mWorkspaceScreens.put(CUSTOM_CONTENT_SCREEN_ID1 - i, customScreen[i]);
            mScreenOrder.add(i, CUSTOM_CONTENT_SCREEN_ID1 - i);
            if (customScreen[i] != null) {
                ViewParent parent = customScreen[i].getParent();
                if ((parent instanceof ViewGroup)) {
                    if (userLayout) {
                        if (userStats)  {
                            Intent intent = new Intent(Keys.PIP_REMOVED);
                            SysCalls.sendBroadcast(LauncherApplication.sApp, intent);
                        }  
                    }
                    ((ViewGroup) parent).removeView(customScreen[i]);
                }
                addView(customScreen[i], i);
            }
        }

        if (userLayout) {
            if (verticalBar) {
                absoluteLayout = this.findViewById(R.id.user_layout_left);
            } else {
                absoluteLayout = this.findViewById(R.id.user_layout);
            }  
            // The widgets are positioned inside this box and the bar sits at its bottom edge, so
            // its size is the coordinate space Helpers has to test overlaps in.
            publishBarRootSize(absoluteLayout != null ? absoluteLayout : workspaceView);
        }
        // Never the stored text as it is: a broken or out-of-range value must not stop the page being built
        int startPage = StartPageRule.parse(mPrefs.getString(Keys.START_PAGE, "1"));
        if (StartPageRule.accepts(startPage, getChildCount())) {
            setCurrentPage(startPage - 1);
        } else {
            int index = getPageIndexForScreenId(CUSTOM_CONTENT_SCREEN_ID1);
            setCurrentPage(index);
        }

        if (userLayout && widgetBar) {
            // Music bar buttons
            mLauncher.bindMusicBarOnclickListener(mBarMusicWidget);

            // Weather
            mLauncher.initBarWeatherView(mBarWeatherWidget);

            mainHandler.post(() -> mLauncher.updateWeather());

            // Bar text sizes
            setWidgetBarTextView(workspaceView);
        } else {
            // No widget bar (or no user layout): the same call, which stops a weather manager that
            // was running for the bar and creates none (LauncherWeather.weatherNeeded()).
            mainHandler.post(() -> mLauncher.updateWeather());
        }

        mLauncher.startWorkspaceStats();

        // The bars on every page are their windows on this page too (PersistentBarWindow): the page's own bars of
        // that kind are hidden from its first frame, and the windows are built as it is drawn the first time,
        // when the places they take from it are measured. Nothing of these bars is seen twice, and none moves.
        hideEveryPageBarsOfNewPage(userLayout);

        // Re-sizes the handle for the new layout, or releases it if the layout does not use it.
        // createUserPage() runs within one frame, so the handle kept from the old layout does not
        // flicker even if something in between hid it.
        updateEdgeHandle("createUserPage", 0);

        invalidate();

        // recreateView() without a reload builds a new first page, and the elements of the model's
        // plan that live on it go with it. During a bind finishBindingItems() places them.
        if (!mLauncher.isWorkspaceLoading()) {
            mLauncher.placeCustomElements("createUserPage");
        }
    }

    private void setWidgetBarTextView(View barView) {
        // The music texts are sized by MusicWidgetSizer; only their colour is set here
        titleText = barView.findViewById(R.id.tv_musicName_two);
        artistText = barView.findViewById(R.id.tv_artist_two);
        cityText = barView.findViewById(R.id.weather_city1);
        // The user's arrangement sizes its texts itself
        final boolean arranged = cityText != null && cityText.getParent() instanceof BarWeatherLayout tile && tile.arranged();
        if (cityText != null && !arranged) {
            adjustTextSize(cityText, BAR_WEATHER_SHARE);
        }
        weatherText = barView.findViewById(R.id.weather_weather1);
        if (weatherText != null && !arranged) {
            adjustTextSize(weatherText, BAR_WEATHER_SHARE);
        }
        tempText = barView.findViewById(R.id.weather_temp1);
        if (tempText != null && !arranged) {
            adjustTextSize(tempText, BAR_WEATHER_SHARE);
        }
        applyBarTexts(barTint);
    }

    /** The texts of the bar's widgets: the chosen colour, or the colour they had (ViewTint). */
    private void applyBarTexts(int black) {
        ViewTint.tintText(titleText, black);
        ViewTint.tintText(artistText, black);
        ViewTint.tintText(cityText, black);
        ViewTint.tintText(weatherText, black);
        ViewTint.tintText(tempText, black);
        if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            ViewTint.tintText(dateText, black);
            ViewTint.tintText(weekText, black);
        }
    }

    /**
     * The look of the bar on the views that are on the screen now (WidgetStyler): the buttons of the page's bar and of
     * its window, the arrow of the collapsed button, the arrow in the corner of the vertical bar's window, and the
     * texts of the bar's widgets.
     */
    void applyBarStyle(WidgetStyle style, int[] count) {
        final int black = style.tint(WidgetStyle.Role.BAR_BUTTON);
        barTint = black;
        ViewTint.tintImage(horizontalBarAllApps, black);
        ViewTint.tintImage(showBarIcon, black);
        count[0] += (horizontalBarAllApps != null ? 1 : 0) + (showBarIcon != null ? 1 : 0);
        synchronized (overlayLock) {
            if (overlayHorizontalBar != null) {
                View allApps = overlayHorizontalBar.findViewById(R.id.rl_allapps);
                View showBar = overlayHorizontalBar.findViewById(R.id.show_bar);
                if (allApps instanceof ImageView) {
                    ViewTint.tintImage((ImageView) allApps, black);
                    count[0]++;
                }
                if (showBar instanceof ImageView) {
                    ViewTint.tintImage((ImageView) showBar, black);
                    count[0]++;
                }
            }
        }
        if (mVerticalWindow != null) {
            mVerticalWindow.setArrowTint(black);
        }
        applyBarTexts(style.tint(WidgetStyle.Role.BAR_TEXT));
        count[0] += 7;
        applyBarBackgrounds(count);
    }

    /**
     * The backgrounds of both bars on everything that shows them now: the first page's own bars, the window of the
     * horizontal bar, the window of the vertical bar and its corner. A new background is on the first page at
     * once, as it is in the windows, and does not wait for the page to be built again (BarBackground).
     */
    private void applyBarBackgrounds(int[] count) {
        if (mPrefs == null) {
            return;
        }
        final boolean top = CreatorPrefs.of(mPrefs).getBoolean(Keys.HORIZONTAL_BAR_TOP, false);
        if (horizontalBarBg != null) {
            horizontalBarBg.setImageDrawable(BarBackground.horizontal(getContext(), mPrefs, top));
            count[0]++;
        }
        if (workspaceView != null) {
            applyVerticalBarBackground(workspaceView);
            count[0]++;
        }
        synchronized (overlayLock) {
            if (overlayHorizontalBar != null) {
                View overlayBg = overlayHorizontalBar.findViewById(R.id.iv_list_bg);
                if (overlayBg instanceof ImageView) {
                    ((ImageView) overlayBg).setImageDrawable(BarBackground.horizontal(getContext(), mPrefs, top));
                    count[0]++;
                }
            }
        }
        if (mVerticalWindow != null) {
            mVerticalWindow.refreshBackgrounds();
            count[0]++;
        }
    }

    /**
     * Fits a bar TextView to its parent.
     *
     * Unlike the old single-shot version this keeps working after the first call: a layout
     * listener on the parent refits the text as soon as the parent gets a real size (for
     * example when the window finishes laying out after a wake), so a measurement taken from
     * a stopped or half-resized window can no longer leave the text at 0sp for good.
     */
    private void adjustTextSize(TextView textView, float targetSize) {
        if (textView == null || !(textView.getParent() instanceof View)) {
            return;
        }
        if (((View) textView.getParent()).getVisibility() == View.GONE) {
            return;   // a widget hidden in the settings (WidgetBarLayout): nothing to fit
        }

        BarTextFit fit = mBarTextFits.get(textView);
        if (fit == null || fit.parent != textView.getParent()) {
            if (fit != null && fit.listener != null) {
                fit.parent.removeOnLayoutChangeListener(fit.listener);
            }
            final BarTextFit created = new BarTextFit((View) textView.getParent(), targetSize);
            created.listener = (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if (mBarTextFits.get(textView) != created) {
                    return;
                }
                if (shouldRefitBarText(created, bottom - top)) {
                    textView.post(() -> fitBarText(textView, created));
                }
            };
            created.parent.addOnLayoutChangeListener(created.listener);
            mBarTextFits.put(textView, created);
            fit = created;
        }

        final BarTextFit target = fit;
        textView.post(() -> fitBarText(textView, target));
    }

    /**
     * Decides whether a parent layout change should trigger a refit.
     *
     * Growth always does (that is the recovery after a transient layout). Shrinking only does
     * when the parent height does not depend on its content - otherwise our own smaller text
     * could shrink the parent and start a feedback loop. A rate limit is the last safety net.
     */
    private boolean shouldRefitBarText(BarTextFit fit, int newParentHeight) {
        if (newParentHeight <= 0) {
            return false;
        }
        boolean needed;
        if (fit.fittedParentHeight < 0) {
            needed = true;
        } else if (newParentHeight > fit.fittedParentHeight + 2) {
            needed = true;
        } else if (newParentHeight < fit.fittedParentHeight - 2) {
            ViewGroup.LayoutParams lp = fit.parent.getLayoutParams();
            needed = lp == null || lp.height != ViewGroup.LayoutParams.WRAP_CONTENT;
        } else {
            needed = false;
        }
        if (!needed) {
            return false;
        }

        long now = SystemClock.uptimeMillis();
        if (now - fit.refitWindowStartMs > BAR_TEXT_REFIT_WINDOW_MS) {
            fit.refitWindowStartMs = now;
            fit.refitsInWindow = 0;
            fit.refitLimitLogged = false;
        }
        if (fit.refitsInWindow >= BAR_TEXT_MAX_REFITS_PER_WINDOW) {
            if (!fit.refitLimitLogged) {   // once per window, not on every blocked layout
                fit.refitLimitLogged = true;
                Log.w(TAG, "Bar text refit limit reached (" + BAR_TEXT_MAX_REFITS_PER_WINDOW + " in "
                        + BAR_TEXT_REFIT_WINDOW_MS + " ms), pausing refits");
            }
            return false;
        }
        fit.refitsInWindow++;
        return true;
    }

    private void fitBarText(TextView textView, BarTextFit fit) {
        if (textView == null || fit == null || mBarTextFits.get(textView) != fit) {
            return; // references were cleared or replaced in the meantime
        }
        if (!(fit.parent instanceof ViewGroup) || !fit.parent.isLaidOut()) {
            return; // the parent layout listener calls us again once it is laid out
        }

        ViewGroup parent = (ViewGroup) fit.parent;
        int parentHeight = parent.getHeight();
        if (parentHeight <= 0) {
            return;
        }

        int expectedBarHeight = getExpectedHorizontalBarHeight();
        if (expectedBarHeight > 0 && parentHeight < expectedBarHeight * BAR_TEXT_MIN_PARENT_FRACTION) {
            Log.w(TAG, "Bar text fit skipped: parent " + parentHeight + "px, bar " + expectedBarHeight
                    + "px - transient layout, waiting for a real one");
            return;
        }

        // Count the TextViews in the parent that take room
        int textViewCount = 0;
        for (int i = 0; i < parent.getChildCount(); i++) {
            if (parent.getChildAt(i) instanceof TextView
                    && parent.getChildAt(i).getVisibility() != View.GONE) {
                textViewCount++;
            }
        }
        if (textViewCount == 0) {
            return;
        }

        // Real height constraint per TextView (in px)
        int targetHeight = (int) (((float) parentHeight / textViewCount) * fit.targetSize);

        // Reserve space for TextView paddings so our measurement is the true text area
        int verticalPadding = textView.getCompoundPaddingTop() + textView.getCompoundPaddingBottom();
        int availableHeightForText = Math.max(0, targetHeight - verticalPadding);

        // Use textView's resources for display metrics (safer than getResources())
        DisplayMetrics dm = textView.getResources().getDisplayMetrics();
        TextPaint paint = new TextPaint(textView.getPaint());

        // The lower bound doubles as a floor: the text can never end up invisible again.
        float minSize = BAR_TEXT_MIN_SP;
        float maxSize = BAR_TEXT_MAX_SP;
        float bestSize = BAR_TEXT_MIN_SP;
        while (maxSize - minSize > 0.5f) {
            float testSize = (minSize + maxSize) / 2f;
            paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, testSize, dm));

            Paint.FontMetrics fm = paint.getFontMetrics();
            // Use full font bounds (bottom - top) to include descenders/extra glyph bounds
            float textHeight = fm.bottom - fm.top;

            if (textHeight <= availableHeightForText) {
                bestSize = testSize;
                minSize = testSize;
            } else {
                maxSize = testSize;
            }
        }

        float bestPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, bestSize, dm);
        paint.setTextSize(bestPx);
        Paint.FontMetrics bestMetrics = paint.getFontMetrics();
        int neededHeight = (int) Math.ceil(bestMetrics.bottom - bestMetrics.top) + verticalPadding;

        // Make sure TextView reserves font padding for descent/ascents
        textView.setIncludeFontPadding(true);
        // Never clamp below what the chosen size needs - a tiny maxHeight hid the text as well.
        textView.setMaxHeight(Math.max(targetHeight, neededHeight));
        if (Math.abs(textView.getTextSize() - bestPx) > 0.5f) {
            textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, bestSize);
        }
        fit.fittedParentHeight = parentHeight;
    }

    /**
     * Same bar height as hideNormalHorizontalBar() / showOverlayHorizontalBar(). Must follow the resizable
     * height: fitBarText() treats a parent below a quarter of this value as a transient layout and
     * skips it, so a stale (larger) value would leave the texts of a shrunken bar unfitted.
     */
    private int getExpectedHorizontalBarHeight() {
        int screenWidth = Launcher.screenWidth;
        int screenHeight = Launcher.screenHeight;
        if (screenWidth <= 0 || screenHeight <= 0) {
            return 0;
        }
        return getHorizontalBarHeight(screenWidth, screenHeight);
    }

    /**
     * Keeps HorizontalBarDimensions' copy of the bar root's size current, so the overlap checks in
     * Helpers use the bar that is really on screen instead of deriving it from the screen size
     * (which is larger by the system bars). Re-published on every layout, so a rotation or an
     * inset change updates it as well.
     */
    private void publishBarRootSize(final View barRoot) {
        if (barRoot == null) {
            return;
        }
        HorizontalBarDimensions.publishBarRootSize(barRoot.getWidth(), barRoot.getHeight());
        barRoot.addOnLayoutChangeListener((view, left, top, right, bottom,
                                           oldLeft, oldTop, oldRight, oldBottom) ->
                HorizontalBarDimensions.publishBarRootSize(right - left, bottom - top));
    }

    /**
     * Height of the horizontal bar for the current orientation, shared by the regular bar (inline in
     * workspaceView) and the auto-hide overlay.
     *
     * Shortest-edge rule, exactly as originally implemented: portrait uses the screen width,
     * landscape the screen height minus the status bar. Keys.RESIZABLE_HORIZONTAL_BAR switches the
     * multiplier from the hardcoded 0.142 / 0.1638 to the user value.
     */
    private int getHorizontalBarHeight(int screenWidth, int screenHeight) {
        if (mPrefs == null) {
            mPrefs = HomePrefs.of(getContext());
        }
        boolean portrait = orientation == Configuration.ORIENTATION_PORTRAIT;
        boolean resizableHorizontalBar = mPrefs.getBoolean(Keys.RESIZABLE_HORIZONTAL_BAR, false);
        if (!resizableHorizontalBar) {
            // Fallback: the original formula, unchanged.
            if (portrait) {
                return (int) (screenWidth * 0.142);
            }
            return (int) ((screenHeight - (mLauncher != null ? mLauncher.getPageStatusBarHeight() : 0)) * 0.1638);
        }
        int statusBarHeight = portrait ? 0 : (mLauncher != null ? mLauncher.getPageStatusBarHeight() : 0);
        return HorizontalBarDimensions.computeBarHeight(mPrefs, portrait, screenWidth, screenHeight, statusBarHeight);
    }

    /**
     * horizontalBarHeight relative to the bar the hardcoded multipliers would give. Exactly 1f when
     * Keys.RESIZABLE_HORIZONTAL_BAR is off or still at its default value.
     */
    private float getHorizontalBarScale(int screenWidth, int screenHeight, int horizontalBarHeight) {
        boolean portrait = orientation == Configuration.ORIENTATION_PORTRAIT;
        int statusBarHeight = portrait ? 0 : (mLauncher != null ? mLauncher.getPageStatusBarHeight() : 0);
        int legacyHeight = HorizontalBarDimensions.computeLegacyBarHeight(portrait, screenWidth, screenHeight, statusBarHeight);
        return legacyHeight > 0 ? (float) horizontalBarHeight / legacyHeight : 1f;
    }

    /**
     * Resizable horizontal bar for the regular (inline) bar of the user layout.
     *
     * Keys.RESIZABLE_HORIZONTAL_BAR off: no-op, custom_layout_*_user*.xml keeps sizing the bar
     * (layout_constraintHeight_percent in landscape, layout_constraintDimensionRatio in portrait).
     *
     * On: every view living in the bar gets an exact pixel height derived from
     * getHorizontalBarHeight(), after the XML ratio / percent that would fight it is cleared:
     *  - iv_list_bg: the bar height itself;
     *  - recycler_view, rl_music_two, bar_widget_date, bar_widget_weather: their XML height scaled
     *    by bar / XML bar, so each keeps its share of the bar (landscape: the full bar; portrait:
     *    the "H,0.295"-style ratios of their own width);
     *  - rl_allapps, show_bar: the visible (fitCenter) icon scales, the box width stays.
     * Widths are never changed: the horizontal budget of the bar, AppListAdapter's tile maths and
     * the collapsed width set by hideNormalHorizontalBar() all stay valid.
     *
     * Vertical bar: rl_vertical_bar is constrained to the top of iv_list_bg in the XML, so its height
     * follows automatically and needs no update here.
     *
     * Idempotent (each view's XML spec is captured once), so Launcher can call it on every
     * recycler rebind; it only requests a layout when a value actually changes.
     *
     * @return true if any LayoutParams changed.
     */
    public boolean applyResizableHorizontalBar(String source) {
        final View barRoot = workspaceView;
        if (barRoot == null || mLauncher == null) {
            return false;
        }
        if (mPrefs == null) {
            mPrefs = HomePrefs.of(getContext());
        }
        // With "Resizable horizontal bar" off too, at the default height (HorizontalBarDimensions.applyBarSizes)
        if (!mPrefs.getBoolean(Keys.USER_LAYOUT, false)) {
            return false;
        }

        ImageView barBackground = barRoot.findViewById(R.id.iv_list_bg);
        HorizontalBarDimensions.XmlSizeSpec barSpec = HorizontalBarDimensions.getXmlSpec(barBackground);
        if (barSpec == null) {
            return false;
        }
        int currentOrientation = getResources().getConfiguration().orientation;
        if (barSpec.orientation != currentOrientation || orientation != currentOrientation) {
            // Inflated for the other orientation; createUserPage() rebuilds it, don't mix the two.
            Log.w(TAG, "Resizable horizontal bar skipped (" + source + "): bar inflated for another orientation");
            return false;
        }

        int screenWidth = Launcher.screenWidth;
        int screenHeight = Launcher.screenHeight;
        if (screenWidth <= 0 || screenHeight <= 0) {
            return false;
        }
        // Parent of the bar views as the legacy maths sees it (see getHorizontalBarHeight()).
        int rootWidth = screenWidth;
        int rootHeight = screenHeight - mLauncher.getPageStatusBarHeight();

        int barHeight = getHorizontalBarHeight(screenWidth, screenHeight);
        boolean[] changedOut = new boolean[1];
        Float factor = HorizontalBarDimensions.applyBarSizes(barRoot, barHeight, rootWidth, rootHeight, changedOut);
        if (factor == null) {
            return false;
        }
        RecyclerView recycler = barRoot.findViewById(R.id.recycler_view);
        boolean changed = changedOut[0];
        if (changed) {
            Log.d(TAG, "Horizontal bar sized (" + source + "): " + barHeight
                    + "px, x" + factor + " of the XML bar");
            if (recycler != null) {
                recycler.invalidateItemDecorations();
            }
        }
        return changed;
    }

    private void clearBarTextFits() {
        for (BarTextFit fit : mBarTextFits.values()) {
            if (fit.listener != null) {
                fit.parent.removeOnLayoutChangeListener(fit.listener);
            }
        }
        mBarTextFits.clear();
    }

    /**
     * Checks the fitted bar texts and refits any that are unfitted or whose parent size has
     * changed since. Cheap - nothing is measured for texts that are already correct - so it is
     * safe to call on every return to the home screen.
     */
    public void verifyWidgetBarText(String source) {
        if (mLauncher != null) {
            mLauncher.refreshMusicSizes(); // the music texts are not among the fitted ones
        }
        if (mBarTextFits.isEmpty()) {
            return;
        }
        int scheduled = 0;
        for (Map.Entry<TextView, BarTextFit> entry : mBarTextFits.entrySet()) {
            final TextView textView = entry.getKey();
            final BarTextFit fit = entry.getValue();
            int parentHeight = fit.parent.getHeight();
            if (fit.fittedParentHeight < 0 || Math.abs(parentHeight - fit.fittedParentHeight) > 2) {
                fit.fittedParentHeight = -1;
                textView.post(() -> fitBarText(textView, fit));
                scheduled++;
            }
        }
        if (scheduled > 0) {
            Log.d(TAG, "Bar text verification (" + source + "): refitting " + scheduled + " view(s)");
        }
    }

    /**
     * Wake repair for the widget bar: rebinds the Launcher's references to the views that are
     * actually on screen, forces a fresh text fit and pushes the current music and weather data.
     */
    public void refreshWidgetBarAfterWake(String source) {
        if (mLauncher == null || workspaceView == null) {
            return;
        }
        if (mPrefs == null) {
            mPrefs = HomePrefs.of(getContext());
        }
        if (!widgetBar) {
            return;
        }
        // With auto-hide the texts live in the overlay window; setupOverlayWidgetBar() owns them.
        // (isOverlayShowing is no longer the test: it means "a window exists", and the persistent
        // window in standby has nothing bound to it.)
        if (mPersistentShown || mPrefs.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false)) {
            return;
        }

        View musicWidget = workspaceView.findViewById(R.id.rl_music_two);
        View weatherWidget = workspaceView.findViewById(R.id.bar_widget_weather);
        if (musicWidget != null) {
            mBarMusicWidget = musicWidget;
        }
        if (weatherWidget != null) {
            mBarWeatherWidget = weatherWidget;
        }

        for (BarTextFit fit : mBarTextFits.values()) {
            fit.fittedParentHeight = -1;   // force a full refit
            fit.refitsInWindow = 0;
            fit.refitLimitLogged = false;
        }
        setWidgetBarTextView(workspaceView);

        mLauncher.rebindBarWidgetsAfterWake(musicWidget, weatherWidget);
        mLauncher.refreshMusicSizes();
        Log.d(TAG, "Widget bar refreshed after wake: " + source);
    }

    /** The box the pages fill, on the screen, as last measured; see barBoxOnScreen(). */
    private final Rect mBarBox = new Rect();
    private final Rect mBarBoxApplied = new Rect();
    private final int[] mBarRootAt = new int[2];
    private boolean mBarBoxApplyPosted;

    private final int[] mBarBoxPageAt = new int[2];
    private View mBarBoxWatched;
    private final View.OnLayoutChangeListener mBarBoxListener =
            (v, l, t, r, b, ol, ot, or, ob) -> scheduleBarBoxCheck();

    /**
     * The box of the first page on the screen, where a bar at the top that is part of that page starts: below the
     * status bar and the camera cut-out, not in the cut-out at the side (see PageBox and TopBarFrame). The windows of
     * the auto-hide bar and of its handle start at the same place, so that they lie where the page's own bar lies.
     *
     * <p>It is the root of the page's layout that is measured (workspaceView, the parent of the bar), not the
     * workspace: the workspace is laid out from the very top of the launcher's window and only the layout of the
     * page starts below the status bar. While the workspace is not at rest (zoomed out, animating) the last
     * rectangle measured at rest is kept. Before the first layout it comes from the insets of the launcher's window.
     */
    Rect barBoxOnScreen() {
        watchBarBox();
        View root = workspaceView;
        View page = customScreen[0];
        boolean measurable = isAttachedToWindow() && root != null && page != null && root.isAttachedToWindow()
                && page.isAttachedToWindow() && root.getWidth() > 0 && root.getHeight() > 0
                && PageBox.atRest(mState == State.NORMAL, mIsSwitchingState, getScaleX() * page.getScaleX(),
                        getScaleY() * page.getScaleY(), isPageMoving(), mTouchState == TOUCH_STATE_REST,
                        page.getRotationY(), page.getTranslationX());
        if (measurable) {
            root.getLocationOnScreen(mBarRootAt);
            page.getLocationOnScreen(mBarBoxPageAt);
            int[] workspaceAt = new int[2];
            getLocationOnScreen(workspaceAt);
            // Where the page lies when it is the one shown: not the workspace's own left edge, which is far
            // to the left of the screen because the pager is measured wider than it (PageBox)
            int pageRestLeft = PageBox.pageRestLeft(workspaceAt[0], page.getLeft(),
                    getScrollForPage(indexOfChild(page)));
            PageBox.Box box = PageBox.of(mBarRootAt[0] - mBarBoxPageAt[0], mBarRootAt[1], root.getWidth(), pageRestLeft);
            mBarBox.set(box.left, box.top, box.right, box.top + root.getHeight());
            measurePageVerticalBar(root, pageRestLeft, mBarRootAt, mBarBoxPageAt);
        } else if (mBarBox.isEmpty()) {
            int left = 0;
            int top = mLauncher == null ? 0 : mLauncher.getPageStatusBarHeight();
            int right = Launcher.screenWidth;
            View decor = mLauncher == null ? null : mLauncher.getWindow().getDecorView();
            WindowInsets insets = decor == null ? null : decor.getRootWindowInsets();
            if (insets != null) {
                left = insets.getSystemWindowInsetLeft();
                // Without the room of a status bar the user hides, as DragLayer lays the page out
                top = SystemBarRules.layoutTop(mLauncher.statusBarHiddenBySetting(), insets.getSystemWindowInsetTop());
                right = Launcher.screenWidth - insets.getSystemWindowInsetRight();
            }
            mBarBox.set(left, top, Math.max(left, right), top);
        }
        return new Rect(mBarBox);
    }

    /**
     * The vertical bar of the first page on the screen, {left, top, right, bottom}, as if that page were shown (the
     * same way as the box: its place in the page plus the left edge of the page at rest). Null before it is measured or
     * without that bar. The window of the vertical bar on the other pages lies on this rectangle.
     */
    private int[] mPageVerticalBar;
    private final int[] mVerticalBarAt = new int[2];

    private void measurePageVerticalBar(View root, int pageRestLeft, int[] rootAt, int[] pageAt) {
        View bar = root.findViewById(R.id.rl_vertical_bar);
        if (bar == null) {
            mPageVerticalBar = null;
            return;
        }
        if (!bar.isAttachedToWindow() || bar.getWidth() <= 0 || bar.getHeight() <= 0) {
            return;   // not laid out yet: the last measurement stays
        }
        bar.getLocationOnScreen(mVerticalBarAt);
        int left = pageRestLeft + (mVerticalBarAt[0] - pageAt[0]);
        mPageVerticalBar = new int[] {left, mVerticalBarAt[1], left + bar.getWidth(),
                mVerticalBarAt[1] + bar.getHeight()};
    }

    /** Asks for the box again after every layout of the page's layout root (and after the page is built again). */
    private void watchBarBox() {
        if (workspaceView == mBarBoxWatched) {
            return;
        }
        if (mBarBoxWatched != null) {
            mBarBoxWatched.removeOnLayoutChangeListener(mBarBoxListener);
        }
        mBarBoxWatched = workspaceView;
        if (workspaceView != null) {
            workspaceView.addOnLayoutChangeListener(mBarBoxListener);
            scheduleBarBoxCheck();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        scheduleBarBoxCheck();
    }

    /**
     * The box can change without the workspace changing its own size (the insets, a cut-out at another
     * side after a rotation), so every layout asks once; a change moves the windows of the bar at the top.
     */
    private void scheduleBarBoxCheck() {
        if (mBarBoxApplyPosted) {
            return;
        }
        mBarBoxApplyPosted = true;
        post(() -> {
            mBarBoxApplyPosted = false;
            applyBarBoxChange();
        });
    }

    private void applyBarBoxChange() {
        Rect box = barBoxOnScreen();
        if (box.equals(mBarBoxApplied)) {
            return;
        }
        mBarBoxApplied.set(box);
        if (mPrefs == null || !CreatorPrefs.of(mPrefs).getBoolean(Keys.HORIZONTAL_BAR_TOP, false)) {
            return;
        }
        Log.i(TAG, "Horizontal bar at the top: box " + box.left + "," + box.top + "," + box.right + ","
                + box.bottom + " on screen");
        synchronized (overlayLock) {
            if (overlayHorizontalBar != null && overlayWindowParams != null && overlayWindowManager != null
                    && overlayHorizontalBar.isAttachedToWindow()) {
                TopBarFrame.Overlay frame = TopBarFrame.overlay(box.left, box.top, box.right);
                overlayWindowParams.x = frame.x;
                overlayWindowParams.y = frame.y;
                overlayWindowParams.width = frame.width;
                // A copy with the height the window really has, as setOverlayTouchable() does
                WindowManager.LayoutParams params = new WindowManager.LayoutParams();
                params.copyFrom(overlayWindowParams);
                int height = overlayHorizontalBar.getHeight();
                if (height > 0) {
                    params.height = height;
                }
                try {
                    overlayWindowManager.updateViewLayout(overlayHorizontalBar, params);
                } catch (Exception e) {
                    Log.w(TAG, "The bar at the top could not follow the box", e);
                }
            }
        }
        if (mEdgeHandle != null) {
            applyEdgeHandleGeometry();
        }
    }

    /** The horizontal bar at the top and the vertical bar at the right, as chosen (BarConstraints). */
    private void applyBarConstraints(View layoutRoot, boolean verticalBarOn) {
        applyBarConstraints(layoutRoot, verticalBarOn, false);
    }

    /**
     * @param autoHideApplies the layout is the first page of the user layout, where the horizontal bar may be
     *                        collapsed and then leave the corner of the vertical bar free
     */
    private void applyBarConstraints(View layoutRoot, boolean verticalBarOn, boolean autoHideApplies) {
        watchBarBox();   // the page's layout root may be a new one: its layout moves the bar's windows
        if (!(layoutRoot instanceof androidx.constraintlayout.widget.ConstraintLayout)) {
            return;
        }
        boolean top = CreatorPrefs.of(mPrefs).getBoolean(Keys.HORIZONTAL_BAR_TOP, false);
        boolean right = verticalBarOn && BarLayouts.sides(mPrefs, true).right;
        // An auto-hide bar with no button in the corner leaves it free: the vertical bar fills it; so does no
        // horizontal bar at all ("Display horizontal bar" off)
        boolean fullHeight = verticalBarOn && ((autoHideApplies && !BarLayouts.sides(mPrefs, true).cornerTaken())
                || !mHorizontalShown);
        // The first page of the user layout: its vertical bar as wide as the launcher counts it (BarConstraints)
        int verticalWidth = autoHideApplies && verticalBarOn ? Launcher.calculatedVerticalBarWidth : 0;
        BarConstraints.apply((androidx.constraintlayout.widget.ConstraintLayout) layoutRoot, R.id.iv_list_bg, 0, top,
                right, fullHeight, verticalWidth);
        // The arrow of the collapsed button points to the middle of the screen: turned when the bar is on the right
        View arrow = layoutRoot.findViewById(R.id.show_bar);
        if (arrow != null) {
            arrow.setRotation(right ? 180f : 0f);
        }
    }

    /** The background chosen for the vertical bar ("Choose background for vertical bar"); hotseat_bg is its own. */
    private void applyVerticalBarBackground(View root) {
        View bar = root == null ? null : root.findViewById(R.id.rl_vertical_bar);
        if (bar == null) {
            return;
        }
        // Turned for the side the bar is on (BackgroundAngle); the bar and its icons are not
        bar.setBackground(BarBackground.vertical(getContext(), mPrefs, BarLayouts.sides(mPrefs, true).right));
    }

    /** The first page's own horizontal bar, gone ("Display horizontal bar" off): its views take no room. */
    private void hideHorizontalBarViews() {
        if (workspaceView == null) {
            return;
        }
        for (int id : new int[] {R.id.iv_list_bg, R.id.rl_allapps, R.id.show_bar, R.id.recycler_view}) {
            View view = workspaceView.findViewById(id);
            if (view != null) {
                view.setVisibility(View.GONE);
            }
        }
    }

    public void toggleHorizontalBar() {
        if (!mHorizontalShown) {
            return;   // no bar to show or hide
        }
        synchronized (overlayLock) {
            // Prevent multiple simultaneous calls
            if (isOverlayAnimating) {
                return;
            }
            if (workspaceView == null || horizontalBarAllApps == null) {
                return;
            }

            showBarIcon = workspaceView.findViewById(R.id.show_bar);

            if (horizontalBarAllApps.getVisibility() == View.VISIBLE) {
                // Hide the normal horizontal bar
                hideNormalHorizontalBar(getCollapsedBarWidth());
            } else {
                // Prevent showing if already showing
                if (isOverlayShowing) {
                    return;
                }
                isOverlayAnimating = true;

                // The collapsed button (or the edge handle) stays until the overlay has drawn its
                // first frame; startOverlayShowTransition() fades it out while the bar slides in.
                // Hiding it here left a gap while the overlay was being built.
                hideInlineBarWidgets();
                // Show using overlay
                showOverlayHorizontalBar();
            }
        }
    }

    public void hideHorizontalBar() {
        hideNormalHorizontalBar(getCollapsedBarWidth());
        hideOverlayHorizontalBar();
    }

    /** Whether the bar that hides by itself is shown and not on its way out. */
    boolean autoHideBarShown() {
        synchronized (overlayLock) {
            return autoHideHorizontalBar && isOverlayShowing && !mOverlayHideAnimating;
        }
    }

    /**
     * "Toggle dock" of a gesture (GestureActions): the auto-hide bar comes as its button or handle brings it, or goes. A
     * touch on the page puts a bar that is shown away at its DOWN ({@link #setupOverlayView}): one that went since the
     * gesture began has been toggled by it and stays away.
     *
     * @param since when the gesture began, {@code SystemClock.uptimeMillis()}
     * @return false where the page has no bar that hides by itself
     */
    boolean toggleAutoHideBar(long since) {
        if (!autoHideHorizontalBar || HorizontalBarPlacement.bar(placementPage(), mEveryPage, true, verticalBarOnShownPage(),
                mBarSidesAgree, false, mPrefs.getBoolean(Keys.USER_LAYOUT, false), mHorizontalShown)
                == HorizontalBarPlacement.Bar.NONE) {
            return false;
        }
        if (mBarTouchedAwayAt >= since) {
            return true;
        }
        if (isOverlayShowing) {
            hideAutoHideBarIfShown("a gesture");
        } else {
            toggleHorizontalBar();
            HomePageIndicator.barToggled();
        }
        return true;
    }

    /** Width of the collapsed button (vertical bar only): the vertical bar's (VerticalBarDimensions). */
    private int getCollapsedBarWidth() {
        return Launcher.calculatedVerticalBarWidth;
    }

    private void hideInlineBarWidgets() {
        if (!widgetBar || workspaceView == null) {
            return;
        }
        // In both orientations; a widget hidden in the settings (GONE) stays so (WidgetBarLayout.hideWidgetsForCollapse)
        View[] widgets = WidgetBarLayout.hideWidgetsForCollapse(workspaceView);
        mBarMusicWidget = widgets[0];
        mBarWeatherWidget = widgets[1];
        mBarDateWidget = widgets[2];
    }

    private void hideNormalHorizontalBar(int collapsedWidth) {
        if (workspaceView == null || horizontalBarRecycler == null || horizontalBarAllApps == null
                || horizontalBarBg == null) {
            return;
        }
        if (showBarIcon == null) {
            showBarIcon = workspaceView.findViewById(R.id.show_bar);
        }

        horizontalBarRecycler.animate()
                .alpha(0f)
                .setDuration(0)
                .withEndAction(() -> horizontalBarRecycler.setVisibility(
                        WidgetBarLayout.appsHidden(mPrefs) ? View.GONE : View.INVISIBLE))
                .start();

        if (mEdgeHandleMode && !mCollapsedButton) {
            // No collapsed button without the vertical bar on the handle's side: nothing of the inline bar stays on screen,
            // the edge handle stands for it.
            horizontalBarAllApps.animate().cancel();
            horizontalBarAllApps.setAlpha(0f);
            horizontalBarAllApps.setVisibility(View.INVISIBLE);
            fadeView(horizontalBarBg, 0f, 0);
            fadeView(showBarIcon, 0f, 0);
            mPageButtonAlpha = 0f;
            mPageStripAlpha = 0f;
            hideInlineBarWidgets();
            return;
        }

        horizontalBarAllApps.animate()
                .alpha(0f)
                .setDuration(0)
                .withEndAction(() -> {
                    horizontalBarAllApps.setVisibility(View.INVISIBLE);
                    // One collapsed bar: not the page's while the vertical bar's window draws it (pageCollapsedShown)
                    mCollapsedButtonWanted = true;
                    barTint = WidgetStyler.barTint(mPrefs);
                    ViewTint.tintImage(showBarIcon, barTint);
                    syncPageCollapsedBar(0, true);
                })
                .start();

        hideInlineBarWidgets();

        final int screenWidth = Launcher.screenWidth;
        final int screenHeight = Launcher.screenHeight;
        // Resizable when Keys.RESIZABLE_HORIZONTAL_BAR is on, the original formula otherwise. With the
        // feature on, applyResizableHorizontalBar() has already cleared the XML ratio of iv_list_bg.
        final int horizontalBarHeight = getHorizontalBarHeight(screenWidth, screenHeight);
        Log.d("HorizontalBar", "Before: width=" + horizontalBarBg.getWidth() + ", height=" + horizontalBarBg.getHeight());
        ValueAnimator widthAnim = ValueAnimator.ofInt(horizontalBarBg.getWidth(), collapsedWidth);
        widthAnim.addUpdateListener(animator -> {
            ViewGroup.LayoutParams params = horizontalBarBg.getLayoutParams();
            params.width = (int) animator.getAnimatedValue();
            params.height = horizontalBarHeight;
            horizontalBarBg.setLayoutParams(params);
        });
        widthAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        widthAnim.setDuration(0);
        widthAnim.start();

        ObjectAnimator scaleDownX = ObjectAnimator.ofFloat(showBarIcon, "scaleX", 1f, 0.85f, 1f);
        ObjectAnimator scaleDownY = ObjectAnimator.ofFloat(showBarIcon, "scaleY", 1f, 0.85f, 1f);
        scaleDownX.setDuration(0);
        scaleDownY.setDuration(0);
        scaleDownX.start();
        scaleDownY.start();
        Log.d("HorizontalBar", "After: width=" + horizontalBarBg.getWidth() + ", height=" + horizontalBarBg.getHeight());
    }

    private void showOverlayHorizontalBar() {
        if (!mHorizontalShown) {
            return;
        }
        synchronized (overlayLock) {
            if (overlayHorizontalBar != null) {
                if (isOverlayShowing) {
                    return;
                } else {
                    cleanupOverlayImmediately();
                }
            }
            // The launcher's own window manager: a panel is added to the launcher's window (BarWindows)
            overlayWindowManager = mLauncher != null ? mLauncher.getWindowManager()
                    : (WindowManager) getContext().getSystemService(Context.WINDOW_SERVICE);

            // Calculate dimensions - same height as the regular bar (resizable when enabled). The
            // window, the inset listener and forceOriginalSizes() below all derive from it.
            int screenWidth = Launcher.screenWidth;
            int screenHeight = Launcher.screenHeight;
            final int horizontalBarHeight = getHorizontalBarHeight(screenWidth, screenHeight);
            // The content is sized from the width of the window: at the top that is the box, which a
            // cut-out at the side makes narrower than the screen.
            final boolean topBar = CreatorPrefs.of(mPrefs).getBoolean(Keys.HORIZONTAL_BAR_TOP, false);
            final int barWidth = topBar ? Math.max(1, barBoxOnScreen().width()) : screenWidth;

            // Create overlay window parameters
            overlayWindowParams = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    horizontalBarHeight,
                    // A sub-window of the launcher's window, under every floating button and over the panes; the
                    // auto-hide bar above everything else of the launcher, the vertical bar too (WindowLayers)
                    WindowLayers.type(mOverlayPersistent ? WindowLayers.Window.BAR_ON_EVERY_PAGE
                            : WindowLayers.Window.AUTO_HIDE_BAR),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            // A window in standby takes no touch; the page below gets all of it
                            | (mBuildStandby ? WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE : 0),
                    PixelFormat.TRANSLUCENT
            );

            // Only touch layoutInDisplayCutoutMode on API 28+ (Android P) to avoid Lint/runtime issues
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                overlayWindowParams.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            }

            // At the top the bar sits below the status bar (the inset listener moves the window)
            if (topBar) {
                // From the top of the box the pages fill, and as wide as it: not under the status bar
                // and not in the cut-out at the side (TopBarFrame)
                Rect box = barBoxOnScreen();
                TopBarFrame.Overlay frame = TopBarFrame.overlay(box.left, box.top, box.right);
                overlayWindowParams.gravity = Gravity.TOP | Gravity.LEFT;
                overlayWindowParams.x = frame.x;
                overlayWindowParams.y = frame.y;
                overlayWindowParams.width = frame.width;
                if (!box.equals(mBarBoxApplied)) {
                    mBarBoxApplied.set(box);
                    Log.i(TAG, "Horizontal bar at the top: box " + box.left + "," + box.top + "," + box.right
                            + "," + box.bottom + " on screen");
                }
            } else {
                overlayWindowParams.gravity = Gravity.BOTTOM;
                overlayWindowParams.y = 0;
            }
            // No system window animation: the bar slides itself, in step with the collapsed
            // button / edge handle (startOverlayShowTransition(), hideOverlayHorizontalBar()).
            overlayWindowParams.windowAnimations = 0;

            LayoutInflater inflater = LayoutInflater.from(getContext());

            // Choose layout based on widgetBar setting. The layout sits in a frame that lets a
            // horizontal swipe on this window page the workspace (BarSwipeFrame).
            final View barContent = inflater.inflate(
                    widgetBar ? R.layout.custom_layout_two_user : R.layout.custom_layout_one_user, null);
            if (widgetBar) {
                WidgetBarLayout.apply(barContent, inflater, mPrefs,
                        orientation == Configuration.ORIENTATION_PORTRAIT);
                WidgetBarLayout.arrangeLines(barContent, mPrefs);
            }
            applyBarConstraints(barContent, false);
            final BarSwipeFrame barFrame = new BarSwipeFrame(this, mBarSwipeHost);
            barFrame.setBarContent(barContent, horizontalBarHeight, topBar);
            overlayHorizontalBar = barFrame;
            barFrame.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) {}
                @Override public void onViewDetachedFromWindow(View v) {
                    v.removeOnAttachStateChangeListener(this);
                    // Let normal removal finish before checking whether the system took the window.
                    mainHandler.post(() -> {
                        if (overlayHorizontalBar == v && !v.isAttachedToWindow()) {
                            cleanupOverlayImmediately(true);
                        }
                    });
                }
            });

            ImageView overlayAllApps = overlayHorizontalBar.findViewById(R.id.rl_allapps);
            barTint = WidgetStyler.barTint(mPrefs);
            ViewTint.tintImage(overlayAllApps, barTint);

            // Setup the overlay view
            setupOverlayView(barWidth, horizontalBarHeight);
            prepareOverlayForShow();

            // Add to window manager
            try {
                // Both in the top layer (WindowLayers): the auto-hide bar, added at each reveal, lies highest
                BarWindows.addEveryPageBar(overlayWindowManager, overlayHorizontalBar, overlayWindowParams,
                        mOverlayPersistent ? "Persistent horizontal bar window" : "Auto-hide horizontal bar window");
                if (mOverlayPersistent) {
                    raiseEdgeHandle(WindowLayers.Window.BAR_ON_EVERY_PAGE, "horizontal bar on every page");
                }
                isOverlayShowing = true;
                final View addedBar = overlayHorizontalBar;
                barFrame.post(barFrame::requestMissingInsets);
                logTopBarRects(addedBar);
                if (mOverlayPersistent && mBuildStandby) {
                    // Built and laid out in advance, invisible: showing it is a change of alpha
                    // (activatePersistentOverlay()).
                    overlayHorizontalBar.setAlpha(0f);
                    BarWindows.applyRootVisibility(overlayHorizontalBar);
                    overlayHorizontalBar.setTranslationY(0f);
                    primeStandbyWindowAfterLayout(addedBar);
                } else if (mOverlayPersistent) {
                    // Where the page's own bar is, which is hidden: it is there at once, no slide.
                    // No timer.
                    overlayHorizontalBar.setAlpha(1f);
                    overlayHorizontalBar.setTranslationY(0f);
                } else {
                    startOverlayShowTransition();
                    setupAutoHideForOverlay();
                }
            } catch (Exception e) {
                Log.e("OverlayHorizontalBar", "Failed to add overlay view", e);
                if (mOverlayPersistent && BarWindows.parentReady(mLauncher)) {
                    // Not tried again until the page is rebuilt; without the launcher's window the next
                    // update tries again
                    mPersistentFailed = true;
                }
                cleanupOverlayImmediately();
            } finally {
                isOverlayAnimating = false;
            }
            final Launcher launcher = mLauncher;
            if (launcher != null && !mBuildStandby) {
                mainHandler.post(() -> {
                    launcher.updateWeather();
                    launcher.enableRecycler();
                });
            }
        }
    }

    /**
     * A window in standby is bound to the widgets once, after its first layout, so that the music
     * widget's sizer and the text fits are computed for its own views; then the widgets go back to
     * the page's own bar. Activating it later changes no size.
     */
    private void primeStandbyWindowAfterLayout(final View bar) {
        NextViewPass.layout(bar, () -> mainHandler.post(() -> primeStandbyWindow(bar)));
    }

    private void primeStandbyWindow(View bar) {
        synchronized (overlayLock) {
            if (bar != overlayHorizontalBar || !mOverlayPersistent || mPersistentShown || mPersistentParking
                    || !widgetBar) {
                return;
            }
        }
        setupOverlayWidgetBar();
        // The widgets of the bar belong to the page's own bar while the window is in standby
        refreshWidgetBarAfterWake("persistent bar standby");
    }

    private boolean mTopBarRectsLogged;

    /**
     * Once, when the bar at the top has been drawn for the first time: where the bar of the page lies and where
     * the window's bar lies, on the screen. They must be the same rectangle; this is the line to look at when
     * they are not.
     */
    private void logTopBarRects(View windowRoot) {
        if (mTopBarRectsLogged || workspaceView == null || !CreatorPrefs.of(mPrefs).getBoolean(Keys.HORIZONTAL_BAR_TOP, false)) {
            return;
        }
        final View windowBg = windowRoot.findViewById(R.id.iv_list_bg);
        final View pageBg = workspaceView.findViewById(R.id.iv_list_bg);
        if (windowBg == null || pageBg == null) {
            return;
        }
        windowBg.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (r - l <= 0 || b - t <= 0 || !v.isAttachedToWindow() || !pageBg.isAttachedToWindow()) {
                    return;
                }
                v.removeOnLayoutChangeListener(this);
                mTopBarRectsLogged = true;
                int[] page = new int[2];
                int[] overlay = new int[2];
                pageBg.getLocationOnScreen(page);
                v.getLocationOnScreen(overlay);
                Log.i(TAG, "Top bar: page " + page[0] + "," + page[1] + "," + (page[0] + pageBg.getWidth()) + ","
                        + (page[1] + pageBg.getHeight()) + ", overlay " + overlay[0] + "," + overlay[1] + ","
                        + (overlay[0] + v.getWidth()) + "," + (overlay[1] + v.getHeight()));
            }
        });
    }

    private void setupOverlayView(int screenWidth, int horizontalBarHeight) {
        AbsoluteLayout userLayout = overlayHorizontalBar.findViewById(R.id.user_layout);
        if (userLayout != null) {
            userLayout.setVisibility(View.GONE);
        }
        
        RecyclerView overlayRecycler = overlayHorizontalBar.findViewById(R.id.recycler_view);
        ImageView overlayAllApps = overlayHorizontalBar.findViewById(R.id.rl_allapps);
        ImageView overlayBg = overlayHorizontalBar.findViewById(R.id.iv_list_bg);

        overlayBg.setImageDrawable(BarBackground.horizontal(getContext(), mPrefs,
                CreatorPrefs.of(mPrefs).getBoolean(Keys.HORIZONTAL_BAR_TOP, false)));
        
        forceOriginalSizes(screenWidth, horizontalBarHeight);
        
        // Setup RecyclerView
        overlayRecycler.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        if (horizontalBarRecycler.getAdapter() != null) {
            setupRecyclerView(horizontalBarRecycler, overlayRecycler);
        }
        
        // Setup widget bar if enabled (a standby window is bound later, see primeStandbyWindow())
        if (widgetBar && !mBuildStandby) {
            setupOverlayWidgetBar();
        }
        
        if (WidgetBarLayout.drawerHidden(mPrefs)) {
            // Hidden: no room and no tap, in the window as on the page (WidgetBarLayout.hideDrawer); first the listener,
            // which makes a view clickable even when it is null
            overlayAllApps.setOnClickListener(null);
            overlayAllApps.setClickable(false);
            overlayAllApps.setFocusable(false);
        } else overlayAllApps.setOnClickListener(v -> {
            // All apps first: the launcher state is then no longer WORKSPACE, so the edge handle
            // does not fade in behind the sliding bar.
            if (mLauncher != null) {
                mLauncher.onClickAllAppsButton();
            }
            if (!mOverlayPersistent) {
                hideOverlayHorizontalBar();
            }   // else all apps takes the persistent bar away itself (updatePersistentBar())
        });

        overlayHorizontalBar.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_OUTSIDE) {
                if (mOverlayPersistent) {
                    return false;   // a touch on the page does not put the page's bar away
                }
                mBarTouchedAwayAt = event.getEventTime();
                hideOverlayHorizontalBar();
                return true;
            }
            return false;
        });
    }

    private void setupOverlayWidgetBar() {
        ViewGroup musicWidget = overlayHorizontalBar.findViewById(R.id.rl_music_two);
        if (musicWidget != null) {
            mLauncher.initMusicBarView(musicWidget);
            mLauncher.preSetMusicWidgets();
            mLauncher.bindMusicBarOnclickListener(musicWidget);
        }

        ViewGroup weatherWidget = overlayHorizontalBar.findViewById(R.id.bar_widget_weather);
        if (weatherWidget != null) {
            mLauncher.initBarWeatherView(weatherWidget);
            mLauncher.showWeatherInfo();
        }
        
        setWidgetBarTextView(overlayHorizontalBar);
    }

    private void forceOriginalSizes(int screenWidth, int horizontalBarHeight) {
        // Auto-hide overlay. horizontalBarHeight is already the resizable height (showOverlayHorizontalBar);
        // barScale carries it into the one size the XML derives from a view's own width - the
        // portrait recycler - and is exactly 1f when Keys.RESIZABLE_HORIZONTAL_BAR is off.
        // Sized the same way with "Resizable horizontal bar" off: the scale is then 1 and nothing taller than the
        // bar (HorizontalBarDimensions.applyBarSizes)
        boolean resizableHorizontalBar = true;
        float barScale = getHorizontalBarScale(screenWidth, Launcher.screenHeight, horizontalBarHeight);
        if (widgetBar) {
            forceOriginalSizesLayoutTwo(screenWidth, horizontalBarHeight, resizableHorizontalBar, barScale);
        } else {
            forceOriginalSizesLayoutOne(screenWidth, horizontalBarHeight, resizableHorizontalBar, barScale);
        }
        // The elements' left and right anchors, in the order chosen in the settings, as on the page's bar
        BarOrderLayout.apply(overlayHorizontalBar, mPrefs, orientation == Configuration.ORIENTATION_PORTRAIT);
    }

    private void forceOriginalSizesLayoutOne(int screenWidth, int horizontalBarHeight,
                                             boolean resizableHorizontalBar, float barScale) {
        int allAppsWidth, allAppsHeight;
        int recyclerWidth, recyclerHeight;
        int showBarWidth, showBarHeight;
        
        if (orientation == Configuration.ORIENTATION_PORTRAIT) {
            allAppsWidth = (int) (screenWidth * 0.11);
            allAppsHeight = (int) (horizontalBarHeight * 0.67);
            
            recyclerWidth = (int) (screenWidth * 0.8795);
            recyclerHeight = (int) (recyclerWidth * 0.142);
            if (resizableHorizontalBar) {
                // XML "H,0.142" is a share of the recycler's own width and would ignore the bar
                // height - keep that share of the (resized) bar instead.
                recyclerHeight = Math.min(horizontalBarHeight, (int) (recyclerWidth * 0.142 * barScale));
            }
            
            showBarWidth = (int) (screenWidth * 0.06);
            showBarHeight = (int) (horizontalBarHeight * 0.67);
        } else {
            allAppsWidth = (int) (screenWidth * 0.11);
            allAppsHeight = (int) (horizontalBarHeight * 0.67);
            
            recyclerWidth = (int) (screenWidth * 0.8795);
            recyclerHeight = horizontalBarHeight;
            
            showBarWidth = (int) (screenWidth * 0.06);
            showBarHeight = (int) (horizontalBarHeight * 0.67);
        }
            
        // Apply forced dimensions
        ImageView overlayAllApps = overlayHorizontalBar.findViewById(R.id.rl_allapps);
        RecyclerView overlayRecycler = overlayHorizontalBar.findViewById(R.id.recycler_view);
        ImageView overlayShowBar = overlayHorizontalBar.findViewById(R.id.show_bar);
        ImageView overlayBg = overlayHorizontalBar.findViewById(R.id.iv_list_bg);
        
        // Force background to full size
        ViewGroup.LayoutParams bgParams = overlayBg.getLayoutParams();
        bgParams.width = screenWidth;
        bgParams.height = horizontalBarHeight;
        if (resizableHorizontalBar && bgParams instanceof ConstraintLayout.LayoutParams bgConstraintParams) {
            // Exact height wins: drop the XML "H,0.142" ratio / 0.1638 height percent.
            HorizontalBarDimensions.clearConflictingHeightRules(bgConstraintParams);
        }
        overlayBg.setLayoutParams(bgParams);
        
        // Force all apps button size
        ViewGroup.LayoutParams allAppsParams = overlayAllApps.getLayoutParams();
        if (allAppsParams instanceof ConstraintLayout.LayoutParams constraintParams) {
            constraintParams.width = allAppsWidth;
            constraintParams.height = allAppsHeight;
            constraintParams.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID;
            constraintParams.topToTop = ConstraintLayout.LayoutParams.PARENT_ID;
            if (resizableHorizontalBar) {
                HorizontalBarDimensions.clearConflictingHeightRules(constraintParams);
            }
            overlayAllApps.setLayoutParams(constraintParams);
        }
        
        // Force recycler view size
        ViewGroup.LayoutParams recyclerParams = overlayRecycler.getLayoutParams();
        if (recyclerParams instanceof ConstraintLayout.LayoutParams constraintParams) {
            constraintParams.width = recyclerWidth;
            constraintParams.height = recyclerHeight;
            constraintParams.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID;
            constraintParams.topToTop = ConstraintLayout.LayoutParams.PARENT_ID;
            if (resizableHorizontalBar) {
                HorizontalBarDimensions.clearConflictingHeightRules(constraintParams);
            }
            overlayRecycler.setLayoutParams(constraintParams);
        }
        
        // Force show bar icon size and position
        ViewGroup.LayoutParams showBarParams = overlayShowBar.getLayoutParams();
        if (showBarParams instanceof ConstraintLayout.LayoutParams constraintParams) {
            constraintParams.width = showBarWidth;
            constraintParams.height = showBarHeight;
            constraintParams.startToStart = ConstraintLayout.LayoutParams.PARENT_ID;
            constraintParams.endToEnd = ConstraintLayout.LayoutParams.PARENT_ID;
            constraintParams.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID;
            constraintParams.topToTop = ConstraintLayout.LayoutParams.PARENT_ID;
            if (resizableHorizontalBar) {
                HorizontalBarDimensions.clearConflictingHeightRules(constraintParams);
            }
            overlayShowBar.setLayoutParams(constraintParams);
        }
    }

    private void forceOriginalSizesLayoutTwo(int screenWidth, int horizontalBarHeight,
                                             boolean resizableHorizontalBar, float barScale) {
        final boolean portraitBar = orientation == Configuration.ORIENTATION_PORTRAIT;
        // Every element has the width the user gave it, as on the page's bar (WidgetBarLayout.apply); the window set the
        // usual widths again once, and a hidden drawer button came back in it
        final BarShares.Result shares = WidgetBarLayout.barShares(mPrefs, portraitBar);
        final int[] widths = BarWindowWidths.of(screenWidth, shares);
        int allAppsWidth = widths[0];
        int allAppsHeight = (int) (horizontalBarHeight * 0.67);
        int recyclerWidth = widths[1];
        int recyclerHeight;
        int showBarWidth = (int) (screenWidth * 0.06);
        int showBarHeight = (int) (horizontalBarHeight * 0.67);
        int musicWidgetWidth = widths[2];
        int dateWidgetWidth = widths[3];
        int weatherWidgetWidth = widths[4];

        if (portraitBar) {
            // The list keeps the height of its usual width, whatever width the user gave it (WidgetBarPlan.keptRatio)
            int usualRecyclerWidth = (int) (screenWidth * BarShares.usual(BarOrder.Element.APPS, true));
            recyclerHeight = (int) (usualRecyclerWidth * 0.295);
            if (resizableHorizontalBar) {
                // XML "H,0.295" is a share of the recycler's own width and would ignore the bar
                // height - keep that share of the (resized) bar instead.
                recyclerHeight = Math.min(horizontalBarHeight, (int) (usualRecyclerWidth * 0.295 * barScale));
            }
        } else {
            recyclerHeight = horizontalBarHeight;
        }
        final boolean noApps = WidgetBarLayout.appsHidden(mPrefs);
        
        // Apply forced dimensions
        ImageView overlayAllApps = overlayHorizontalBar.findViewById(R.id.rl_allapps);
        RecyclerView overlayRecycler = overlayHorizontalBar.findViewById(R.id.recycler_view);
        ImageView overlayShowBar = overlayHorizontalBar.findViewById(R.id.show_bar);
        ImageView overlayBg = overlayHorizontalBar.findViewById(R.id.iv_list_bg);
        ViewGroup musicWidget = overlayHorizontalBar.findViewById(R.id.rl_music_two);            
        ViewGroup weatherWidget = overlayHorizontalBar.findViewById(R.id.bar_widget_weather);
        
        // Force background to full size
        ViewGroup.LayoutParams bgParams = overlayBg.getLayoutParams();
        bgParams.width = screenWidth;
        bgParams.height = horizontalBarHeight;
        if (resizableHorizontalBar && bgParams instanceof ConstraintLayout.LayoutParams bgConstraintParams) {
            // Exact height wins: drop the XML "H,0.142" ratio / 0.1638 height percent.
            HorizontalBarDimensions.clearConflictingHeightRules(bgConstraintParams);
        }
        overlayBg.setLayoutParams(bgParams);
        
        // Force all apps button size
        ViewGroup.LayoutParams allAppsParams = overlayAllApps.getLayoutParams();
        if (allAppsParams instanceof ConstraintLayout.LayoutParams constraintParams) {
            constraintParams.width = allAppsWidth;
            constraintParams.height = allAppsHeight;
            constraintParams.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID;
            constraintParams.topToTop = ConstraintLayout.LayoutParams.PARENT_ID;
            if (resizableHorizontalBar) {
                HorizontalBarDimensions.clearConflictingHeightRules(constraintParams);
            }
            overlayAllApps.setLayoutParams(constraintParams);
        }
        
        // Force recycler view size
        ViewGroup.LayoutParams recyclerParams = overlayRecycler.getLayoutParams();
        if (noApps) {
            overlayRecycler.setVisibility(View.GONE);
        } else if (recyclerParams instanceof ConstraintLayout.LayoutParams constraintParams) {
            constraintParams.width = recyclerWidth;
            constraintParams.height = recyclerHeight;
            constraintParams.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID;
            constraintParams.topToTop = ConstraintLayout.LayoutParams.PARENT_ID;
            if (resizableHorizontalBar) {
                HorizontalBarDimensions.clearConflictingHeightRules(constraintParams);
            }
            overlayRecycler.setLayoutParams(constraintParams);
        }
        
        // Force music widget size
        if (musicWidget != null) {
            ViewGroup.LayoutParams musicParams = musicWidget.getLayoutParams();
            if (musicParams instanceof ConstraintLayout.LayoutParams constraintParams) {
                constraintParams.width = musicWidgetWidth;
                constraintParams.height = horizontalBarHeight;
                constraintParams.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID;
                constraintParams.topToTop = ConstraintLayout.LayoutParams.PARENT_ID;
                if (resizableHorizontalBar) {
                    HorizontalBarDimensions.clearConflictingHeightRules(constraintParams);
                }
                musicWidget.setLayoutParams(constraintParams);
            }
        }

        // Force date widget size
        {
            ViewGroup dateWidget = overlayHorizontalBar.findViewById(R.id.bar_widget_date);
            if (dateWidget != null) {
                ViewGroup.LayoutParams dateParams = dateWidget.getLayoutParams();
                if (dateParams instanceof ConstraintLayout.LayoutParams constraintParams) {
                    constraintParams.width = dateWidgetWidth;
                    constraintParams.height = horizontalBarHeight;
                    constraintParams.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID;
                    constraintParams.topToTop = ConstraintLayout.LayoutParams.PARENT_ID;
                    if (resizableHorizontalBar) {
                        HorizontalBarDimensions.clearConflictingHeightRules(constraintParams);
                    }
                    dateWidget.setLayoutParams(constraintParams);
                }
            }
        }        
        
        // Force weather widget size
        if (weatherWidget != null) {
            ViewGroup.LayoutParams weatherParams = weatherWidget.getLayoutParams();
            if (weatherParams instanceof ConstraintLayout.LayoutParams constraintParams) {
                constraintParams.width = weatherWidgetWidth;
                constraintParams.height = horizontalBarHeight;
                constraintParams.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID;
                constraintParams.topToTop = ConstraintLayout.LayoutParams.PARENT_ID;
                if (resizableHorizontalBar) {
                    HorizontalBarDimensions.clearConflictingHeightRules(constraintParams);
                }
                weatherWidget.setLayoutParams(constraintParams);
            }
        }
        
        // Force show bar icon size and position
        ViewGroup.LayoutParams showBarParams = overlayShowBar.getLayoutParams();
        if (showBarParams instanceof ConstraintLayout.LayoutParams constraintParams) {
            constraintParams.width = showBarWidth;
            constraintParams.height = showBarHeight;
            constraintParams.startToStart = ConstraintLayout.LayoutParams.PARENT_ID;
            constraintParams.endToEnd = ConstraintLayout.LayoutParams.PARENT_ID;
            constraintParams.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID;
            constraintParams.topToTop = ConstraintLayout.LayoutParams.PARENT_ID;
            if (resizableHorizontalBar) {
                HorizontalBarDimensions.clearConflictingHeightRules(constraintParams);
            }
            overlayShowBar.setLayoutParams(constraintParams);
        }
    }

    /**
     * The overlay that has been told, in the log, that its apps came after it was built. It is only a marker
     * for the log, so it must never outlive the overlay: clearOverlayReferences() lets go of it together with
     * the overlay itself. Kept past that point it held the removed window's whole view tree (BarSwipeFrame).
     */
    private View mAdapterLateLoggedFor;

    /**
     * The built-in bar has its apps (LauncherAppBars.setupRecyclerView calls this right after it
     * sets the adapter). An overlay that was built before them (the persistent bar after a return
     * from the settings with the home screen on another page than the first, which builds it at
     * once, while the apps are read a moment later) has a recycler without an adapter and would
     * stay empty until it is built again: it gets the adapter now.
     */
    public void onHorizontalBarAdapterReady() {
        if (overlayHorizontalBar == null || horizontalBarRecycler == null || horizontalBarRecycler.getAdapter() == null) {
            return;
        }
        RecyclerView overlayRecycler = overlayHorizontalBar.findViewById(R.id.recycler_view);
        if (overlayRecycler == null || overlayRecycler.getAdapter() == horizontalBarRecycler.getAdapter()) {
            return;
        }
        if (mAdapterLateLoggedFor != overlayHorizontalBar) {
            mAdapterLateLoggedFor = overlayHorizontalBar;
            Log.d(TAG, "Overlay bar: apps attached after it was built");
        }
        setupRecyclerView(horizontalBarRecycler, overlayRecycler);
    }

    private void setupRecyclerView(RecyclerView mBottomRecycler, RecyclerView mOverlayRecycler) {
        // setupOverlayView already installed the horizontal layout manager.
        if (mOverlayRecycler.getTag() == null) {
            mOverlayRecycler.addItemDecoration(new LauncherAppBars.OverlaySpacing());
            mOverlayRecycler.addItemDecoration(new SimpleDividerDecoration());
            mOverlayRecycler.setTag(1);
        }

        // No animations - the adapter is shared with the inline bar, and item animations
        // running on two RecyclerViews at once produce visible artefacts.
        if (mOverlayRecycler.getItemAnimator() != null) {
            mOverlayRecycler.setItemAnimator(null);
        }

        mOverlayRecycler.setAdapter(mBottomRecycler.getAdapter());
    }

    /** Initial state of a freshly built overlay: invisible, all-apps button in place of show_bar. */
    private void prepareOverlayForShow() {
        if (overlayHorizontalBar == null) return;

        // Nothing may show before startOverlayShowTransition() has moved the bar below the edge.
        overlayHorizontalBar.setAlpha(0f);
        overlayHorizontalBar.setVisibility(View.VISIBLE);

        // Show all apps icon in overlay
        ImageView overlayAllApps = overlayHorizontalBar.findViewById(R.id.rl_allapps);
        ImageView overlayShowBar = overlayHorizontalBar.findViewById(R.id.show_bar);
        if (overlayShowBar != null) {
            overlayShowBar.setVisibility(View.INVISIBLE);
        }
        if (overlayAllApps != null) {
            overlayAllApps.setVisibility(View.VISIBLE);
            overlayAllApps.setAlpha(1f);
        }
    }

    /**
     * Slides the freshly added overlay up from the bottom edge and fades the collapsed button (or
     * the edge handle) out meanwhile. Starts on the overlay's first frame: building the overlay
     * takes a while, and starting earlier either skipped the beginning of the animation or left a
     * moment with neither the button nor the bar on screen.
     */
    private void startOverlayShowTransition() {
        final View bar = overlayHorizontalBar;
        if (bar == null) return;

        OneShotPreDrawListener.add(bar, () -> {
            if (bar != overlayHorizontalBar || mOverlayHideAnimating) {
                return; // replaced, or already on its way out
            }

            // This frame is drawn below the edge; the slide starts from there.
            bar.setTranslationY(CreatorPrefs.of(mPrefs).getBoolean(Keys.HORIZONTAL_BAR_TOP, false) ? -bar.getHeight() : bar.getHeight());
            bar.setAlpha(1f);
            bar.animate()
                    .translationY(0f)
                    .setDuration(BAR_SHOW_DURATION_MS)
                    .setInterpolator(new DecelerateInterpolator(1.5f))
                    .start();

            // Bounce animation for all apps icon
            ImageView overlayAllApps = bar.findViewById(R.id.rl_allapps);
            if (overlayAllApps != null) {
                ObjectAnimator scaleUpX = ObjectAnimator.ofFloat(overlayAllApps, "scaleX", 1f, 1.1f, 1f);
                ObjectAnimator scaleUpY = ObjectAnimator.ofFloat(overlayAllApps, "scaleY", 1f, 1.1f, 1f);
                scaleUpX.setDuration(250);
                scaleUpY.setDuration(250);
                scaleUpX.start();
                scaleUpY.start();
            }

            mBarRevealed = true;
            setCollapsedBarShown(false, COLLAPSED_BAR_FADE_OUT_MS);
        });
    }

    public void hideOverlayHorizontalBar() {
        hideOverlayHorizontalBar(true);
    }

    /**
     * Puts the auto-hide bar away at once if it is on screen: an app is being opened (the launcher
     * is paused) or the user swiped over the status bar strip (StatusBarSwipeDetector). Neither
     * reaches the bar as ACTION_OUTSIDE - a tap inside the bar is not outside it, and the swipe
     * strip is a window above the bar, while only windows above the touched one get ACTION_OUTSIDE.
     * Does nothing without auto-hide or while the bar is hidden: hideOverlayHorizontalBar() alone would
     * also disable the inline recycler, i.e. the regular bar.
     */
    public void hideAutoHideBarIfShown(String reason) {
        synchronized (overlayLock) {
            if (!autoHideHorizontalBar || !isOverlayShowing || mOverlayHideAnimating) {
                return;
            }
        }
        Log.d(TAG, "Hiding the auto-hide bar: " + reason);
        hideOverlayHorizontalBar();
    }

    /**
     * Hides the overlay bar. Animated, it slides down while the collapsed button (or the edge
     * handle) fades in, and the window is removed when the slide ends; otherwise both happen at
     * once. A slide-in still running is taken over from where it is.
     */
    public void hideOverlayHorizontalBar(boolean animate) {
        hideOverlay(animate, false);
    }

    /**
     * A page or drawer swipe has started on the bar's window. The bar slides away as it does for a swipe on
     * the grid, but its window stays until the finger is lifted. Removing it, or changing its
     * flags, would cancel the gesture that is paging the workspace.
     */
    void hideOverlayForSwipe() {
        if (mOverlayPersistent || !isOverlayShowing) {
            return;   // the persistent bar stays while the pages move under the finger
        }
        Log.d(TAG, "Hiding the auto-hide bar after a swipe on the bar");
        hideOverlay(true, true);
    }

    /**
     * @param keepWindowUntilUp leave the window in place (and touchable) after the slide until the
     *                          finger on it is lifted; see {@link #hideOverlayForSwipe()}
     */
    private void hideOverlay(boolean animate, boolean keepWindowUntilUp) {
        // Also make sure to cancel any pending auto-hide
        cancelPendingAutoHide();

        long restoreDurationMs = 0;
        synchronized (overlayLock) {
            final View bar = overlayHorizontalBar;
            final WindowManager windowManager = overlayWindowManager;

            if (bar == null || windowManager == null) {
                // No overlay to hide, just reset state
                if (!mOverlayHideAnimating) {
                    isOverlayShowing = false;
                    isOverlayAnimating = false;
                }
                mBarRevealed = false;
            } else if (mOverlayHideAnimating) {
                // Already sliding out. Only a request to finish at once changes anything; a
                // cancelled animation does not run its end action.
                if (animate) {
                    return;
                }
                bar.animate().cancel();
                finishOverlayHide(bar, windowManager);
                return;
            } else if (isOverlayAnimating) {
                // The overlay is being built right now (toggleHorizontalBar()).
                return;
            } else {
                isOverlayAnimating = true;
                mOverlayHideAnimating = true;
                mBarRevealed = false;

                mOverlayHideAtUp = false;
                if (!keepWindowUntilUp) {
                    // Touches pass through while the bar slides out. The window gets no more of
                    // the gesture on it then, so it does not wait for the end of it either.
                    mOverlayTouchHeld = false;
                    setOverlayTouchable(false);
                }
                bar.animate().cancel();

                int distance = bar.getHeight();
                if (!animate || distance <= 0 || !bar.isAttachedToWindow()) {
                    onOverlaySlideOutEnded(bar, windowManager);
                } else {
                    restoreDurationMs = BAR_HIDE_DURATION_MS;
                    bar.animate()
                            .translationY(CreatorPrefs.of(mPrefs).getBoolean(Keys.HORIZONTAL_BAR_TOP, false) ? -distance : distance)
                            .setDuration(BAR_HIDE_DURATION_MS)
                            .setInterpolator(new AccelerateInterpolator(1.5f))
                            .withEndAction(() -> onOverlaySlideOutEnded(bar, windowManager))
                            .start();
                }
            }
        }

        // The collapsed button / edge handle fades in while the bar slides out.
        setCollapsedBarShown(true, restoreDurationMs);

        final Launcher launcher = mLauncher;
        if (launcher != null) {
            mainHandler.post(launcher::disableRecycler);
        }
    }

    /**
     * The slide-out is over. The bar is off the window by now, so a window that still has a finger
     * on it can wait for the end of that gesture without showing anything.
     */
    private void onOverlaySlideOutEnded(View bar, WindowManager windowManager) {
        synchronized (overlayLock) {
            if (mOverlayTouchHeld && bar == overlayHorizontalBar) {
                mOverlayRemoveAtUp = true;
                return;
            }
        }
        finishOverlayHide(bar, windowManager);
    }

    /** The gesture on the overlay window is over, or the window is gone. */
    private void onOverlayTouchEnded() {
        synchronized (overlayLock) {
            mOverlayTouchHeld = false;
            final View bar = overlayHorizontalBar;
            final WindowManager windowManager = overlayWindowManager;
            if (bar == null || windowManager == null) {
                return;
            }
            if (mOverlayRemoveAtUp) {
                mOverlayRemoveAtUp = false;
                // Posted: this runs in the dispatch of the window's last event.
                mainHandler.post(() -> {
                    synchronized (overlayLock) {
                        if (bar != overlayHorizontalBar) {
                            return;
                        }
                    }
                    finishOverlayHide(bar, windowManager);
                });
            } else if (mOverlayHideAtUp && isOverlayShowing && !mOverlayHideAnimating) {
                mOverlayHideAtUp = false;
                mainHandler.post(this::hideOverlayHorizontalBar);
            }
        }
    }

    /**
     * The auto-hide timer ran out. A bar with a finger on it stays, the finger is not left without
     * the bar it is using; it goes when the finger is lifted.
     */
    private void hideOverlayUnlessTouched() {
        synchronized (overlayLock) {
            if (mOverlayTouchHeld) {
                mOverlayHideAtUp = true;
                return;
            }
        }
        hideOverlayHorizontalBar();
    }

    /** End of a hide: detaches the shared adapter and removes the window. */
    private void finishOverlayHide(View bar, WindowManager windowManager) {
        synchronized (overlayLock) {
            if (bar != overlayHorizontalBar) {
                // Already cleaned up (cleanupOverlayImmediately()) and possibly replaced: only make
                // sure the old window is gone, the flags belong to the current overlay.
                try {
                    windowManager.removeView(bar);
                } catch (Exception ignored) {
                    // Already removed.
                }
                return;
            }
            // Clean up RecyclerView first to break the reference chain. Done only now: the bar
            // kept its icons while it was sliding out.
            cleanupOverlayRecyclerView();
            try {
                windowManager.removeView(bar);
            } catch (Exception e) {
                Log.e("OverlayHorizontalBar", "Error removing overlay", e);
            }
            // Clear all overlay references. isOverlayAnimating is still set here, which stops the
            // hideOverlayHorizontalBar() that Launcher.cleanWidgetBar() calls back into.
            clearOverlayReferences();
            isOverlayShowing = false;
            isOverlayAnimating = false;
            mOverlayHideAnimating = false;
        }
    }

    private void setOverlayTouchable(boolean touchable) {
        // Added is enough: the window is attached only at its first frame, and a change asked for before
        // that (a window parked or shown right after it was built) was dropped, leaving it as it was built
        if (overlayHorizontalBar == null || overlayWindowManager == null || overlayWindowParams == null
                || overlayHorizontalBar.getParent() == null) {
            return;
        }
        // A copy with the height the window really has. overlayWindowParams is also the root
        // view's own LayoutParams, whose height the inset listener in showOverlayHorizontalBar()
        // rewrites without ever resizing the window; pushing it here would resize the window in
        // the middle of the slide-out on devices with a bottom inset.
        WindowManager.LayoutParams params = new WindowManager.LayoutParams();
        params.copyFrom(overlayWindowParams);
        int height = overlayHorizontalBar.getHeight();
        if (height > 0) {
            params.height = height;
        }
        int flags = touchable
                ? params.flags & ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                : params.flags | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        if (flags == params.flags) {
            return;
        }
        params.flags = flags;
        overlayWindowParams.flags = flags;
        try {
            overlayWindowManager.updateViewLayout(overlayHorizontalBar, params);
        } catch (Exception e) {
            Log.w("OverlayHorizontalBar", "Could not update overlay flags", e);
        }
    }

    /**
     * Shows or hides what stands for the hidden bar: the edge handle without the vertical bar, the
     * collapsed bar background and its show_bar button with it. Auto-hide only.
     */
    /** The hidden horizontal bar's button is to be shown (setCollapsedBarShown): the bar is hidden. */
    private boolean mCollapsedButtonWanted;

    private void setCollapsedBarShown(boolean shown, long durationMs) {
        if (!autoHideHorizontalBar) {
            return;
        }
        mCollapsedButtonWanted = shown;
        if (mVerticalWindow != null) {
            // The button of the other pages, in the corner of the vertical bar's window
            mVerticalWindow.setButtonShown(shown, durationMs);
        }
        if (mEdgeHandleMode) {
            updateEdgeHandle(shown ? "bar hidden" : "bar shown", durationMs,
                    shown && durationMs > 0 ? EDGE_HANDLE_RETURN_DELAY_MS : 0);
            if (!mCollapsedButton) {
                return;
            }
            // With the vertical bar on the handle's side the first page has its collapsed button as well (every page).
        }
        if (workspaceView == null) {
            return;
        }
        if (showBarIcon == null) {
            showBarIcon = workspaceView.findViewById(R.id.show_bar);
        }
        if (shown && showBarIcon != null) {
            barTint = WidgetStyler.barTint(mPrefs);
            ViewTint.tintImage(showBarIcon, barTint);
        }
        syncPageCollapsedBar(durationMs, true);
    }

    /** The alpha the first page's button was last sent to (a fade under way is not cut short for the same one). */
    private float mPageButtonAlpha = -1f;
    /** The alpha the first page's collapsed strip (iv_list_bg) was last sent to, as {@link #mPageButtonAlpha}. */
    private float mPageStripAlpha = -1f;

    /**
     * The keyboard came or went (DragLayer): the bars' windows that show nothing are made invisible to the system over
     * it, or visible again (BarWindows.applyRootVisibility, HiddenWindows). One line says which of the launcher's windows
     * lie where, to see on the A55 what is over the keyboard.
     */
    void onImeShown(boolean shown) {
        if (mVerticalWindow != null) {
            mVerticalWindow.applyRootVisibility();
        }
        BarWindows.applyRootVisibility(overlayHorizontalBar);
        Log.i(TAG, "Keyboard " + (shown ? "shown" : "hidden") + ": vertical bar window "
                + windowLine(mVerticalWindow == null ? null : mVerticalWindow.view()) + ", horizontal bar window "
                + windowLine(overlayHorizontalBar));
    }

    /** A window's view for the log: none, or its visibility, its alpha and its place on the screen. */
    private static String windowLine(View root) {
        if (root == null || !root.isAttachedToWindow()) {
            return "none";
        }
        int[] at = new int[2];
        root.getLocationOnScreen(at);
        return (root.getVisibility() == View.VISIBLE ? "visible" : "invisible") + " alpha " + root.getAlpha() + " at "
                + at[0] + "," + at[1] + " " + root.getWidth() + "x" + root.getHeight();
    }

    /**
     * One collapsed bar for the hidden horizontal bar: the first page's own (strip and arrow) only while the vertical bar's
     * window does not draw it in its corner (HorizontalBarPlacement.pageCollapsedShown), whatever page is shown.
     */
    private boolean pageCollapsedShown() {
        return HorizontalBarPlacement.pageCollapsedShown(mCollapsedButtonWanted,
                mVerticalWindow != null && mVerticalWindow.isShown(), buttonOnFirstPage());
    }

    /** The first page's hidden bar is the button in the vertical bar's corner (at rest, whatever page is shown). */
    private boolean buttonOnFirstPage() {
        return HorizontalBarPlacement.bar(0, mEveryPage, autoHideHorizontalBar, true, mBarSidesAgree, false, true,
                mHorizontalShown) == HorizontalBarPlacement.Bar.BUTTON;
    }

    /**
     * The first page's collapsed bar again after the vertical bar's window was shown, parked or placed: the window takes
     * the button's place in its corner, or gives it back to the page.
     */
    private void syncPageButton() {
        syncPageCollapsedBar(0, false);
    }

    /**
     * Sets the first page's collapsed strip and arrow by {@link #pageCollapsedShown()}.
     *
     * @param always set them even where they were last sent to the same alpha (a new collapse, a reveal's return)
     */
    private void syncPageCollapsedBar(long durationMs, boolean always) {
        if (!autoHideHorizontalBar || (mEdgeHandleMode && !mCollapsedButton) || workspaceView == null) {
            return;
        }
        if (showBarIcon == null) {
            showBarIcon = workspaceView.findViewById(R.id.show_bar);
        }
        boolean shown = pageCollapsedShown();
        float button = shown ? COLLAPSED_BUTTON_ALPHA : 0f;
        float strip = shown ? 1f : 0f;
        if (!always && button == mPageButtonAlpha && strip == mPageStripAlpha) {
            return;
        }
        boolean changed = button != mPageButtonAlpha || strip != mPageStripAlpha;
        mPageButtonAlpha = button;
        mPageStripAlpha = strip;
        fadeView(showBarIcon, button, durationMs);
        fadeView(horizontalBarBg, strip, durationMs);
        if (changed) {
            Log.d(TAG, "Hidden horizontal bar on the first page: strip and arrow " + (shown ? "shown" : "hidden")
                    + " (bar hidden " + mCollapsedButtonWanted + ", vertical bar window shown "
                    + (mVerticalWindow != null && mVerticalWindow.isShown()) + ", its corner the button "
                    + buttonOnFirstPage() + ", page " + getCurrentPage() + ")");
        }
    }

    private static void fadeView(View view, float alpha, long durationMs) {
        if (view == null) return;
        view.animate().cancel();
        if (durationMs <= 0) {
            view.setAlpha(alpha);
            view.setVisibility(alpha > 0f ? View.VISIBLE : View.INVISIBLE);
            return;
        }
        if (alpha > 0f) {
            if (view.getVisibility() != View.VISIBLE) {
                view.setAlpha(0f);
                view.setVisibility(View.VISIBLE);
            }
            view.animate()
                    .alpha(alpha)
                    .setDuration(durationMs)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        } else {
            view.animate()
                    .alpha(0f)
                    .setDuration(durationMs)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> view.setVisibility(View.INVISIBLE))
                    .start();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Edge handle (auto-hide without the vertical bar)
    // ---------------------------------------------------------------------------------------------

    /** Called by Launcher.onResume() / onPause(): the launcher is (no longer) in front. */
    public void setEdgeHandleHostVisible(boolean visible) {
        mEdgeHandleHostVisible = visible;
        endExternalSwipe(visible ? "resume" : "pause");
        // Hidden at once when leaving: the next activity is already coming in on top.
        updateEdgeHandle(visible ? "resume" : "pause", visible ? EDGE_HANDLE_FADE_MS : 0);
    }

    /** Whether the launcher is in front, as {@link #setEdgeHandleHostVisible} was told last. */
    boolean hostVisible() {
        return mEdgeHandleHostVisible;
    }

    /** Re-evaluates whether the edge handle belongs on screen, e.g. after a launcher state change. */
    public void updateEdgeHandle(String reason) {
        updateEdgeHandle(reason, EDGE_HANDLE_FADE_MS);
    }

    /** @param durationMs how long the handle fades in or out, 0 for at once (the drawer coming in, D-132) */
    void updateEdgeHandle(String reason, long durationMs) {
        updateEdgeHandle(reason, durationMs, 0);
    }

    private void updateEdgeHandle(String reason, long durationMs, long showDelayMs) {
        // The persistent bar follows the same events (pages moving or settling, all apps, overview,
        // pause and resume), so it is decided in the same place; and so do the windows of the surface under a
        // shown status bar, which lie over the PiP panes.
        updatePersistentBar(reason);
        if (mLauncher != null) {
            mLauncher.refreshStatusBarSurface(reason);
        }
        if (!mEdgeHandleMode) {
            releaseEdgeHandle();
            return;
        }
        if (shouldShowEdgeHandle()) {
            if (mEdgeHandle == null) {
                mEdgeHandle = new HorizontalBarEdgeHandle(mLauncher != null ? mLauncher : getContext(), this::onEdgeHandleTriggered,
                        this::findHandOnTarget, lost -> {
                            if (mEdgeHandle == lost) mEdgeHandle = null;
                        });
            }
            applyEdgeHandleGeometry();
            if (mEdgeHandle.show(durationMs, showDelayMs)) {
                Log.d(TAG, "Edge handle shown (" + reason + ")");
            }
        } else if (mEdgeHandle != null && mEdgeHandle.hide(durationMs)) {
            Log.d(TAG, "Edge handle hidden (" + reason + ")");
        }
    }

    /**
     * Where the collapsed button used to be visible: the launcher in front, its home screen (the
     * page that holds the bar) at rest, and the bar itself put away.
     */
    private boolean shouldShowEdgeHandle() {
        return mEdgeHandleHostVisible
                && !mBarRevealed
                && workspaceView != null
                && mLauncher != null
                && homeInFront()
                && mState == State.NORMAL
                && HorizontalBarPlacement.bar(placementPage(), mEveryPage, true, verticalBarOnShownPage(), mBarSidesAgree, isPageMoving(),
                        mPrefs.getBoolean(Keys.USER_LAYOUT, false), mHorizontalShown)
                        == HorizontalBarPlacement.Bar.HANDLE;
    }

    /** 0 for the first page of the home screen (the one with the bar), 1 for any other. */
    private int placementPage() {
        return getCurrentPage() == getPageIndexForScreenId(CUSTOM_CONTENT_SCREEN_ID1) ? 0 : 1;
    }

    /** The geometry last logged, so that the log line comes once per change. */
    private int mEdgeHandleStripLogged = -1;
    private int mEdgeHandleTouchLogged = -1;
    private boolean mEdgeHandleTopLogged;
    private boolean mEdgeHandleRightLogged;

    private void applyEdgeHandleGeometry() {
        if (mPrefs == null) {
            mPrefs = HomePrefs.of(getContext());
        }
        int screenWidth = Launcher.screenWidth;
        int screenHeight = Launcher.screenHeight;
        int longerEdge = Math.max(screenWidth, screenHeight);
        int stripWidth = Math.max(1, Math.round(longerEdge * HorizontalBarEdgeHandle.STRIP_WIDTH_FRACTION));
        // The window that catches the swipe is as wide as the vertical bar and computed like it, as a
        // share of the screen, so the swipe starts where the bar would be on any display. Only a
        // swipe inwards (to the right from the left edge, to the left from the right one) is taken there; a tap or a drag is handed to what is below, so it does
        // not have to stop short of a widget next to the strip. The width is the one Helpers uses
        // for the first page: what the launcher measured, else the formula of the layouts.
        int barHeight = getHorizontalBarHeight(screenWidth, screenHeight);
        boolean portrait = orientation == Configuration.ORIENTATION_PORTRAIT;
        float verticalBarWidth = Launcher.calculatedVerticalBarWidth > 0
                ? Launcher.calculatedVerticalBarWidth
                : PipEdgeTrim.computeVerticalBarWidth(portrait, screenWidth, screenHeight, barHeight);
        int touchWidth = EdgeHandleGeometry.touchWidth(stripWidth, verticalBarWidth);
        final boolean handleOnTop = CreatorPrefs.of(mPrefs).getBoolean(Keys.HORIZONTAL_BAR_TOP, false);
        final boolean handleOnRight = BarLayouts.sides(mPrefs, mVerticalBar).handleRight;
        if (stripWidth != mEdgeHandleStripLogged || touchWidth != mEdgeHandleTouchLogged
                || handleOnTop != mEdgeHandleTopLogged || handleOnRight != mEdgeHandleRightLogged) {
            mEdgeHandleStripLogged = stripWidth;
            mEdgeHandleTouchLogged = touchWidth;
            mEdgeHandleTopLogged = handleOnTop;
            mEdgeHandleRightLogged = handleOnRight;
            Log.i(TAG, "Edge handle geometry: " + (handleOnRight ? "right" : "left") + " "
                    + (handleOnTop ? "top" : "bottom") + ", strip " + stripWidth + " px, touch "
                    + touchWidth + " px");
        }
        if (handleOnTop) {
            Rect box = barBoxOnScreen();
            TopBarFrame.Handle at = TopBarFrame.handle(box.left, box.top, box.right, screenWidth, handleOnRight);
            mEdgeHandle.setPlacement(true, handleOnRight, at.x, at.y);
        } else {
            mEdgeHandle.setPlacement(false, handleOnRight, 0, 0);
        }
        mEdgeHandle.setGeometry(stripWidth, touchWidth,
                barHeight,
                WidgetStyle.isDark(WidgetStyler.barTint(mPrefs)));
    }

    TouchHandOn.Target statusTarget(int x, int y) {
        TouchHandOn.Target bar = TouchHandOn.hit(mVerticalWindow == null ? null : mVerticalWindow.view(), x, y);
        if (bar == null) bar = TouchHandOn.hit(overlayHorizontalBar, x, y);
        return bar != null ? bar : findHandOnTarget(x, y);
    }

    /**
     * What a touch that the edge handle or the surface under a shown status bar does not take belongs to: a pane under
     * it, else the launcher.
     */
    TouchHandOn.Target findHandOnTarget(int rawX, int rawY) {
        if (mLauncher == null) {
            return null;
        }
        WindowHost host = mLauncher.getWindowHost();
        View pane = host == null ? null : host.paneRootAt(rawX, rawY);
        if (pane != null) {
            View embedded = host.embeddedViewAt(rawX, rawY);
            if (embedded == null) {
                return new TouchHandOn.Target(pane, "pane");
            }
            if (WindowHost.isHostedView(embedded)) {
                return new TouchHandOn.Target(pane, "pane vd", EdgePassRoute.TargetKind.VD_VIEW, null, -1);
            }
            int displayId = WindowHost.activityViewDisplayId(embedded);
            return new TouchHandOn.Target(pane, "pane av display " + displayId,
                    EdgePassRoute.TargetKind.ACTIVITY_VIEW, embedded, displayId);
        }
        return new TouchHandOn.Target(mLauncher.getWindow().getDecorView(), "launcher");
    }

    private void onEdgeHandleTriggered() {
        if (!mEdgeHandleMode || !shouldShowEdgeHandle()) {
            return;
        }
        toggleHorizontalBar();
        HomePageIndicator.barToggled();
    }

    private void releaseEdgeHandle() {
        if (mEdgeHandle != null) {
            mEdgeHandle.release();
            mEdgeHandle = null;
        }
    }

    // ---------------------------------------------------------------------------------------------
    // 'Horizontal bar on every page', without auto-hide: the persistent overlay
    // ---------------------------------------------------------------------------------------------

    /** The check of every page of the home screen (CellLayout.resolveOverlappingItems()). */
    void checkItemsOfPages(String reason) {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child instanceof CellLayout) {
                ((CellLayout) child).resolveOverlappingItems(reason);
            }
        }
    }

    /**
     * The first page has just been built: its own bars that are on every page are hidden at once, before its
     * first frame, and the bars' windows are built in that frame (see createUserPage()).
     */
    private void hideEveryPageBarsOfNewPage(boolean userLayout) {
        mFirstPageLaidOut = false;
        final View page = workspaceView;
        if (page == null) {
            return;
        }
        boolean horizontal = userLayout && mEveryPage && !autoHideHorizontalBar;
        boolean vertical = userLayout && mVerticalBar && mVerticalEveryPage;
        // Nothing of the page built before is held any more (its views are gone)
        mHorizontalSwap.windowLeaving();
        mVerticalSwap.windowLeaving();
        if (horizontal) {
            mHorizontalSwap.hideNow(pageBarViews(true));
        }
        if (vertical) {
            mVerticalSwap.hideNow(pageBarViews(false));
        }
        final long builtAt = SystemClock.uptimeMillis();
        final boolean any = horizontal || vertical;
        if (any) {
            Log.i(TAG, "Bars on every page: the first page's own " + (horizontal && vertical ? "bars are"
                    : horizontal ? "horizontal bar is" : "vertical bar is") + " hidden, their windows are the bars");
        }
        if (!inNextFrame(page, true, () -> {
            if (page != workspaceView) {
                return;   // built again meanwhile: that page has its own step
            }
            mFirstPageLaidOut = true;
            if (any) {
                Log.i(TAG, "Bars on every page: the first page is laid out " + (SystemClock.uptimeMillis() - builtAt)
                        + " ms after it was built, the windows are built in its first frame");
            }
            updatePersistentBar("first page laid out");
        })) {
            mFirstPageLaidOut = true;
        }
    }

    /** The list of the vertical bar has been made (LauncherAppBars): the vertical bar's window shows it too. */
    public void onVerticalBarListReady() {
        if (mVerticalWindow != null && mVerticalWindow.exists()) {
            mVerticalWindow.rebindAdapter();
        }
    }

    /** Called when something that puts the persistent bar away or brings it back has changed. */
    public void updatePersistentBar() {
        updatePersistentBar("changed");
    }

    /**
     * The bar on every page is the bar's overlay window, built like the auto-hide bar but with no
     * timer and not put away by a touch outside it or a swipe on it. HorizontalBarPlacement says
     * when it is there: on every page, the first one too, at rest and while the pages move, which
     * move under it; the first page's own bar is hidden meanwhile. Nothing is built, shown or
     * swapped while the pages move (PersistentBarWindow). It is put away, and comes back
     * after, where it would lie over what the launcher shows by itself: in all apps and in the
     * overview, while something is dragged, while a folder or the list of apps (opened from the bar)
     * is open. An app in front changes nothing: the window is a sub-window of the launcher's and goes
     * and comes with it (PersistentBarWindow).
     */
    private void updatePersistentBar(String reason) {
        // Before a window is put away: its picture for the pages that are small now (BarGhostRule)
        updateBarPictures(reason);
        updateVerticalBarWindow(reason);
        boolean mode = mEveryPage && !autoHideHorizontalBar && workspaceView != null && mLauncher != null
                && mPrefs != null && mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        HorizontalBarPlacement.Bar bar = mode
                ? HorizontalBarPlacement.bar(placementPage(), true, false, verticalBarOnShownPage(), mBarSidesAgree, isPageMoving(), true,
                        mHorizontalShown)
                : HorizontalBarPlacement.Bar.NONE;   // the mode check above includes the user layout
        // A sub-window of the launcher's window needs that window, not the permission to draw over other
        // apps; it stays while an app is in front (PersistentBarWindow)
        // Not before the first page has been laid out: the window takes its place from it (barBoxOnScreen())
        boolean permitted = mode && mFirstPageLaidOut && !mPersistentFailed && BarWindows.parentReady(mLauncher);
        PersistentBarWindow.State target = PersistentBarWindow.target(mode, permitted,
                bar == HorizontalBarPlacement.Bar.PERSISTENT_OVERLAY, mode && persistentBarFree());
        PersistentBarWindow.Action action = PersistentBarWindow.action(persistentState(), target, isPageMoving());
        switch (action) {
            case REMOVE:
                hidePersistentOverlay(0, reason);
                break;
            case BUILD_STANDBY:
                showPersistentOverlay(reason, true);
                // Invisible: the first page's own bar is the bar meanwhile (the overview, a drag, a folder)
                mHorizontalSwap.windowLeaving();
                break;
            case BUILD_SHOWN:
                showPersistentOverlay(reason, false);
                if (persistentState() == PersistentBarWindow.State.SHOWN) {
                    hidePageBarUnderWindow(true, overlayHorizontalBar);
                }
                break;
            case ACTIVATE:
                activatePersistentOverlay(reason);
                break;
            case PARK:
                // The first page's bar is under it again, in the same rectangle: no fade
                parkPersistentOverlay(reason);
                break;
            default:
                break;
        }
        syncPageButton();
        // The first page's own bar is hidden from the moment the page is built (createUserPage()); with no
        // window to be the bar - the option off, or the window could not be added - it is the bar again.
        if (persistentState() == PersistentBarWindow.State.NONE && mHorizontalSwap.pageBarHidden()
                && (!mode || mPersistentFailed)) {
            mHorizontalSwap.windowLeaving();
            Log.i(TAG, "Horizontal bar of the first page shown again: " + (mode ? "its window could not be added"
                    : "no bar on every page"));
        }
        // A window shown while the drawer slides away has the drawer's progress, not its whole alpha (D-133)
        if (mDrawerLeaving) {
            applyDrawerReveal(true);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // The pictures of the bars on the pages after the first, while the pages are small (BarGhostRule)
    // ---------------------------------------------------------------------------------------------

    private boolean mBarPicturesShown;
    /** The pictures are about to go: decided once the call that set the new state is over. */
    private boolean mBarPicturesLeaving;
    private PageBarGhost.Shot mHorizontalBarPicture;
    private PageBarGhost.Shot mVerticalBarPicture;

    /**
     * Puts the pictures of the bars on the pages after the first while the pages are small, and takes them
     * away when the pages are at full size again. Called with everything that puts the bars' windows away
     * or brings them back, and when a change of size has ended.
     */
    private void updateBarPictures(String reason) {
        boolean small = mState == State.OVERVIEW || mState == State.SPRING_LOADED;
        boolean aside = barWindowsAsideAtFullSize();
        boolean wanted = BarGhostRule.shown(small, mIsSwitchingState, aside) && mPrefs != null && mLauncher != null
                && mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        if (!wanted) {
            if (mBarPicturesShown && !mBarPicturesLeaving) {
                // The state is set before the way back to full size is marked as begun: looked at again
                // once this call is over, when the way back (if there is one) has begun. Its end clears.
                mBarPicturesLeaving = true;
                post(() -> {
                    mBarPicturesLeaving = false;
                    boolean stillSmall = mState == State.OVERVIEW || mState == State.SPRING_LOADED;
                    if (!BarGhostRule.shown(stillSmall, mIsSwitchingState, barWindowsAsideAtFullSize())) {
                        clearBarPictures(reason);
                    }
                });
            } else if (!mBarPicturesShown) {
                clearBarPictures(reason);
            }
            return;
        }
        boolean horizontalStays = WorkspaceGrids.reserve(mPrefs, false) == HorizontalBarPlacement.Reserve.ROW;
        boolean verticalStays = WorkspaceGrids.verticalBar(mPrefs, false);
        if (mBarPicturesShown) {
            // Already up: only a page made since (the empty one for a drag) is given them too
            putBarPicturesOnPages(horizontalStays, verticalStays);
            return;
        }
        if (!small && !aside) {
            return;   // none is put up on the way back to full size
        }
        if (!BarGhostRule.onPage(false, horizontalStays) && !BarGhostRule.onPage(false, verticalStays)) {
            return;
        }
        PageBarGhost.Shot horizontal = horizontalStays && mOverlayPersistent
                ? PageBarGhost.record(overlayHorizontalBar) : null;
        PageBarGhost.Shot vertical = verticalStays && mVerticalWindow != null
                ? mVerticalWindow.recordAtFullHeight() : null;   // the pages after the first: whole height
        if (vertical == null && verticalStays && workspaceView != null) {
            // No window yet (the first page not laid out yet): the first page's own bar has the same strip
            vertical = PageBarGhost.record(workspaceView.findViewById(R.id.rl_vertical_bar));
        }
        if (horizontal == null && vertical == null) {
            Log.i(TAG, "No picture of the bars for the small pages (" + reason + "): horizontal "
                    + (horizontalStays ? (mOverlayPersistent ? "window not laid out" : "no window") : "not on them")
                    + ", vertical " + (verticalStays ? "nothing to record" : "not on them"));
            return;
        }
        mHorizontalBarPicture = horizontal;
        mVerticalBarPicture = vertical;
        mBarPicturesShown = true;
        int pages = putBarPicturesOnPages(horizontalStays, verticalStays);
        Log.d(TAG, "Pictures of the bars on " + pages + " small pages (" + reason + "): horizontal "
                + (horizontal != null) + ", vertical " + (vertical != null));
    }

    /** Gives every page after the first the pictures, each in the strip its bar has there (BarLayout). */
    private int putBarPicturesOnPages(boolean horizontalStays, boolean verticalStays) {
        int pages = 0;
        Rect horizontalAt = new Rect();
        Rect verticalAt = new Rect();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (!(child instanceof CellLayout) || !((CellLayout) child).isLaterWorkspacePage()
                    || child.getWidth() <= 0 || child.getHeight() <= 0) {
                continue;
            }
            BarLayout bars = BarLayouts.of(mPrefs, child.getWidth(), child.getHeight(),
                    mLauncher.getHorizontalBarHeight(), Launcher.calculatedVerticalBarWidth, verticalStays, horizontalStays);
            horizontalAt.set(0, bars.horizontalBarTop(), child.getWidth(), bars.horizontalBarBottom());
            int[] band = bars.verticalWindow(false);
            verticalAt.set(band[0], band[1], band[2], band[3]);
            ((CellLayout) child).barGhost().show(mHorizontalBarPicture, horizontalAt, mVerticalBarPicture, verticalAt);
            pages++;
        }
        return pages;
    }

    /** Takes the pictures off the pages and frees them. */
    private void clearBarPictures(String reason) {
        if (!mBarPicturesShown && mHorizontalBarPicture == null && mVerticalBarPicture == null) {
            return;
        }
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child instanceof CellLayout) {
                PageBarGhost ghost = ((CellLayout) child).barGhostIfAny();
                if (ghost != null) {
                    ghost.clear();
                }
            }
        }
        if (mHorizontalBarPicture != null) {
            mHorizontalBarPicture.release();
            mHorizontalBarPicture = null;
        }
        if (mVerticalBarPicture != null) {
            mVerticalBarPicture.release();
            mVerticalBarPicture = null;
        }
        mBarPicturesShown = false;
        Log.d(TAG, "Pictures of the bars taken off the pages (" + reason + ")");
    }

    // ---------------------------------------------------------------------------------------------
    // The first page's own bars under the bars' windows (PageBarSwap)
    // ---------------------------------------------------------------------------------------------

    private static final PageBarSwap.Alpha<View> VIEW_ALPHA = new PageBarSwap.Alpha<View>() {
        @Override
        public float get(View view) {
            return view.getAlpha();
        }

        @Override
        public void set(View view, float alpha) {
            view.setAlpha(alpha);
        }
    };
    private final PageBarSwap<View> mHorizontalSwap = new PageBarSwap<>(VIEW_ALPHA);
    private final PageBarSwap<View> mVerticalSwap = new PageBarSwap<>(VIEW_ALPHA);

    /**
     * Hides the first page's own bar once the bar's window, just shown over it, has drawn itself: one bar is
     * seen while the pages move, and it does not move.
     *
     * @param horizontal the horizontal bar, or the vertical one
     * @param window     the root of the window that was shown
     */
    private void hidePageBarUnderWindow(boolean horizontal, View window) {
        final PageBarSwap<View> swap = horizontal ? mHorizontalSwap : mVerticalSwap;
        if (!mEdgeHandleHostVisible) {
            // The launcher is not in front: both come back on screen together, so at once (PageBarSwap)
            swap.hideNow(pageBarViews(horizontal));
            Log.d(TAG, (horizontal ? "Horizontal" : "Vertical") + " bar of the first page hidden under its window"
                    + " while the launcher is not in front");
            return;
        }
        final int token = swap.windowShown();
        final long shownAt = SystemClock.uptimeMillis();
        // In the window's own frame, waiting for it to be in a window if it is not yet (PageBarSwap)
        inNextFrame(window, true, () -> {
            if (swap.windowDrawn(token, pageBarViews(horizontal))) {
                Log.d(TAG, (horizontal ? "Horizontal" : "Vertical") + " bar of the first page hidden under its window"
                        + " after " + (SystemClock.uptimeMillis() - shownAt) + " ms");
            }
        });
    }

    /**
     * The views of one bar in the first page's layout: the vertical bar itself, or every other child but the
     * box of the user's elements (the horizontal bar, its button, list and widgets).
     */
    private List<View> pageBarViews(boolean horizontal) {
        List<View> views = new ArrayList<>();
        if (!(workspaceView instanceof ViewGroup)) {
            return views;
        }
        ViewGroup root = (ViewGroup) workspaceView;
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            int id = child.getId();
            if (child instanceof androidx.constraintlayout.widget.Guideline
                    || id == R.id.user_layout || id == R.id.user_layout_left) {
                continue;
            }
            if ((id == R.id.rl_vertical_bar) != horizontal) {
                views.add(child);
            }
        }
        return views;
    }

    /**
     * Runs {@code then} in the next frame of {@code view}'s window, as that frame is about to be drawn
     * (OnPreDrawListener): in the same pass of the choreographer as the frame, not after the queue of the main
     * thread. A step posted after the draw waited behind everything else on the main thread, which on the 7862
     * (the panes moved with the pages, 180-280 ms a frame) was some 900 ms of two bars at the start of a move.
     *
     * @param waitForAttach a view that is not in a window yet: wait for it to be attached and run in its first
     *                      frame (a bar's window built at the start of a move); otherwise nothing is run
     * @return false when nothing will be run
     */
    private static boolean inNextFrame(View view, boolean waitForAttach, Runnable then) {
        if (view == null) {
            return false;
        }
        if (!waitForAttach && !view.isAttachedToWindow()) return false;
        OneShotPreDrawListener.add(view, then);
        view.invalidate();
        return true;
    }

    // ---------------------------------------------------------------------------------------------
    // 'Vertical bar on every page': the window of the vertical bar on the pages that have none of their own
    // ---------------------------------------------------------------------------------------------

    private VerticalBarWindow mVerticalWindow;
    private boolean mVerticalWindowFailed;
    /** The placement last logged, so that the log line comes once per change. */
    private String mVerticalPlacementLogged;

    /** Whether the vertical bar is on the page that is shown (VerticalBarPlacement.onPage). */
    private boolean verticalBarOnShownPage() {
        return VerticalBarPlacement.onPage(mVerticalBar, placementPage(), mVerticalEveryPage,
                mPrefs != null && mPrefs.getBoolean(Keys.USER_LAYOUT, false));
    }

    private PersistentBarWindow.State verticalWindowState() {
        if (mVerticalWindow == null || !mVerticalWindow.exists()) {
            return PersistentBarWindow.State.NONE;
        }
        return mVerticalWindow.isShown() ? PersistentBarWindow.State.SHOWN : PersistentBarWindow.State.STANDBY;
    }

    /**
     * The same decisions as for the horizontal bar's window (PersistentBarWindow, the same triggers and the
     * same rules for when something else is in its place), for the window of the vertical bar.
     */
    private void updateVerticalBarWindow(String reason) {
        boolean userLayout = mPrefs != null && mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        boolean mode = mVerticalBar && mVerticalEveryPage && userLayout && workspaceView != null && mLauncher != null;
        VerticalBarPlacement.Bar bar = mode
                ? VerticalBarPlacement.bar(placementPage(), true, isPageMoving(), true)
                : VerticalBarPlacement.Bar.NONE;
        logVerticalPlacement(mode, bar);
        // Not before the first page has been laid out: the window lies on its measured bar (VerticalWindowFrame)
        boolean permitted = mode && mFirstPageLaidOut && !mVerticalWindowFailed && BarWindows.parentReady(mLauncher);
        PersistentBarWindow.State target = PersistentBarWindow.target(mode, permitted,
                bar == VerticalBarPlacement.Bar.PERSISTENT_OVERLAY, mode && persistentBarFree());
        boolean drawerComing = drawerComing();
        PersistentBarWindow.Action action = PersistentBarWindow.verticalAction(verticalWindowState(), target,
                isPageMoving(), drawerComing);
        if (drawerComing && action == PersistentBarWindow.Action.NOTHING
                && verticalWindowState() == PersistentBarWindow.State.SHOWN && target != PersistentBarWindow.State.SHOWN) {
            Log.d(TAG, "Persistent vertical bar: stays until the drawer is in (" + reason + ")");
            return;
        }
        switch (action) {
            case REMOVE:
                removeVerticalWindow(reason);
                break;
            case BUILD_STANDBY:
                buildVerticalWindow(reason, true);
                // Invisible: the first page's own bar is the bar meanwhile (the overview, a drag, a folder)
                mVerticalSwap.windowLeaving();
                break;
            case BUILD_SHOWN:
                buildVerticalWindow(reason, false);
                if (verticalWindowState() == PersistentBarWindow.State.SHOWN) {
                    hidePageBarUnderWindow(false, mVerticalWindow.view());
                }
                break;
            case ACTIVATE:
                mVerticalFrameLogged = null;   // logged at each activation
                placeVerticalWindow();
                mVerticalWindow.setShown(true);
                hidePageBarUnderWindow(false, mVerticalWindow.view());
                Log.d(TAG, "Persistent vertical bar: shown (" + reason + ") on page " + getCurrentPage());
                break;
            case PARK: {
                // The first page's own bar first, the window after the page has drawn it (PageBarSwap)
                final int swap = mVerticalSwap.windowLeaving();
                final VerticalBarWindow window = mVerticalWindow;
                window.park();
                // Under the drawer or with the launcher not in front: at once (PersistentBarWindow.parkWaitsForPage)
                boolean drawerIn = mLauncher != null && mLauncher.mState == Launcher.State.APPS_CUSTOMIZE;
                final long parkedAt = SystemClock.uptimeMillis();
                if (!PersistentBarWindow.parkWaitsForPage(mEdgeHandleHostVisible, drawerIn)
                        || !inNextFrame(workspaceView, false, () -> {
                    if (mVerticalSwap.current(swap)) {
                        window.finishPark();
                        Log.d(TAG, "Persistent vertical bar: gone " + (SystemClock.uptimeMillis() - parkedAt)
                                + " ms after it was parked, with the page's frame");
                    }
                })) {
                    window.finishPark();
                    Log.d(TAG, "Persistent vertical bar: gone at once (" + (drawerIn ? "under the drawer" : "launcher "
                            + "not in front") + ")");
                }
                Log.d(TAG, "Persistent vertical bar: parked (" + reason + ")");
                break;
            }
            default:
                // Not while the pages move: the window stays where it was put, and is placed again when they settle
                // (onPageEndMoving -> updateEdgeHandle) - a frame worked out from the page of a swipe lay a bar's
                // width inside the screen (A55, 2026-11-24)
                if (mVerticalWindow != null && mVerticalWindow.exists() && !isPageMoving()) {
                    placeVerticalWindow();   // the page's shape may have changed (a horizontal bar, the button)
                }
                break;
        }
        syncPageButton();
        // The first page's own bar is hidden from the moment the page is built (createUserPage()); with no
        // window to be the bar - the option off, or the window could not be added - it is the bar again.
        if (verticalWindowState() == PersistentBarWindow.State.NONE && mVerticalSwap.pageBarHidden()
                && (!mode || mVerticalWindowFailed)) {
            mVerticalSwap.windowLeaving();
            Log.i(TAG, "Vertical bar of the first page shown again: " + (mode ? "its window could not be added"
                    : "no bar on every page"));
        }
    }

    private void logVerticalPlacement(boolean mode, VerticalBarPlacement.Bar bar) {
        if (!mode) {
            mVerticalPlacementLogged = null;
            return;
        }
        String now = "page " + getCurrentPage() + ": "
                + (bar == VerticalBarPlacement.Bar.EMBEDDED ? "embedded"
                : bar == VerticalBarPlacement.Bar.PERSISTENT_OVERLAY ? "overlay" : "none");
        if (!now.equals(mVerticalPlacementLogged)) {
            mVerticalPlacementLogged = now;
            Log.i(TAG, "Vertical bar on " + now);
        }
    }

    /** {x, y, width, height} of the window on the screen, for the page that is shown; withCorner[0]: it takes the button's corner. */
    private int[] verticalWindowFrame(boolean[] withCorner) {
        Rect box = barBoxOnScreen();
        int page = placementPage();
        boolean autoHide = mPrefs.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false);
        // With the horizontal bar on the first page only the window has the whole height on every page, and the
        // bar inside it leaves the corner to that bar where it lies across it (VerticalBarCorner)
        boolean horizontalOnPage = !verticalCornerApplies()
                && HorizontalBarPlacement.reserve(page, mEveryPage, autoHide, true, mHorizontalShown)
                != HorizontalBarPlacement.Reserve.NONE;
        // At rest: the button does not flicker while the pages move
        withCorner[0] = HorizontalBarPlacement.bar(page, mEveryPage, autoHide, true, mBarSidesAgree, false, true,
                mHorizontalShown) == HorizontalBarPlacement.Bar.BUTTON;
        int screenWidth = Launcher.screenWidth;
        int screenHeight = Launcher.screenHeight;
        int barHeight = getHorizontalBarHeight(screenWidth, screenHeight);
        boolean portrait = orientation == Configuration.ORIENTATION_PORTRAIT;
        float width = Launcher.calculatedVerticalBarWidth > 0
                ? Launcher.calculatedVerticalBarWidth
                : PipEdgeTrim.computeVerticalBarWidth(portrait, screenWidth, screenHeight, barHeight);
        BarLayout layout = BarLayouts.of(mPrefs, box.width(), box.height(), barHeight, Math.round(width), true,
                horizontalOnPage);
        int[] w = layout.verticalWindow(withCorner[0]);
        // The side and the width are those of the first page's bar, as measured (VerticalWindowFrame)
        int[] pageBar = mPageVerticalBar == null ? null : new int[] {mPageVerticalBar[0], mPageVerticalBar[2]};
        return VerticalWindowFrame.of(pageBar, w, box.left, box.top, box.right).toArray();
    }

    private String mVerticalFrameLogged;

    /** The frame the window is put on, and the bar of the first page it must lie where. @param force log even if unchanged */
    private void logVerticalFrame(int[] frame, boolean force) {
        BarLayout sides = BarLayouts.sides(mPrefs, true);
        int[] bar = mPageVerticalBar;
        String line = "side " + (sides.right ? "right" : "left") + ", page bar "
                + (bar == null ? "not measured" : bar[0] + "," + bar[1] + "," + bar[2] + "," + bar[3])
                + ", frame " + frame[0] + "," + frame[1] + "," + frame[2] + "," + frame[3];
        if (force || !line.equals(mVerticalFrameLogged)) {
            mVerticalFrameLogged = line;
            Log.i(TAG, "Persistent vertical bar frame: " + line);
        }
    }

    private void placeVerticalWindow() {
        boolean[] corner = new boolean[1];
        int[] frame = verticalWindowFrame(corner);
        mVerticalWindow.rebindAdapter();
        logVerticalFrame(frame, false);
        mVerticalWindow.setFrame(frame, corner[0], BarLayouts.sides(mPrefs, true).right, Launcher.screenWidth);
        updateVerticalCorner(false, "placed");
    }

    /** The vertical bar on every page with the horizontal bar on the first page only (VerticalBarCorner). */
    private boolean verticalCornerApplies() {
        return mPrefs != null && VerticalBarCorner.applies(mVerticalBar, mVerticalEveryPage, mEveryPage,
                mPrefs.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false), mPrefs.getBoolean(Keys.USER_LAYOUT, false),
                mHorizontalShown);
    }

    /** Whether the corner was last given to the horizontal bar, for the log line at each change. */
    private Boolean mVerticalCornerCoveredLogged;

    /**
     * Gives the corner to the first page's horizontal bar while it lies across the vertical bar's strip, and to the
     * vertical bar as soon as it does not (VerticalBarCorner). Called in every frame of a move and when the window
     * is placed.
     *
     * @param animate in a short animation (the pages are moving), else at once
     */
    private void updateVerticalCorner(boolean animate, String reason) {
        if (mVerticalWindow == null || !mVerticalWindow.exists()) {
            return;
        }
        if (!verticalCornerApplies()) {
            mVerticalWindow.setCornerInset(0, true, false);
            mVerticalCornerCoveredLogged = null;
            return;
        }
        int[] edges = mVerticalWindow.horizontalEdges();
        int page = getPageIndexForScreenId(CUSTOM_CONTENT_SCREEN_ID1);
        if (edges == null || page < 0 || page >= getChildCount()) {
            return;
        }
        Rect box = mBarBox.isEmpty() ? barBoxOnScreen() : mBarBox;
        // Past the last page with "Infinite scroll" the first page comes in beside the seam: the corner follows it there
        int shift = VerticalBarCorner.shift(getScrollForPage(page), getScrollX(), seamShiftForPage(page, getScrollX()));
        boolean covered = VerticalBarCorner.covered(box.left + shift, box.right + shift, edges[0], edges[1]);
        int inset = covered ? verticalCornerHeight(box) : 0;
        boolean top = CreatorPrefs.of(mPrefs).getBoolean(Keys.HORIZONTAL_BAR_TOP, false);
        if (mVerticalWindow.setCornerInset(inset, top, animate)
                && (mVerticalCornerCoveredLogged == null || mVerticalCornerCoveredLogged != covered)) {
            mVerticalCornerCoveredLogged = covered;
            Log.i(TAG, "Vertical bar: the corner is " + (covered ? "the first page's horizontal bar's"
                    : "the vertical bar's") + " (" + reason + "), " + inset + " px");
        }
    }

    /** The corner's height: the vertical bar's window on the other pages against the first page (BarLayout). */
    private int verticalCornerHeight(Rect box) {
        int barHeight = getHorizontalBarHeight(Launcher.screenWidth, Launcher.screenHeight);
        boolean portrait = orientation == Configuration.ORIENTATION_PORTRAIT;
        float width = Launcher.calculatedVerticalBarWidth > 0
                ? Launcher.calculatedVerticalBarWidth
                : PipEdgeTrim.computeVerticalBarWidth(portrait, Launcher.screenWidth, Launcher.screenHeight, barHeight);
        int[] others = BarLayouts.of(mPrefs, box.width(), box.height(), barHeight, Math.round(width), true, false)
                .verticalWindow(false);
        int[] first = BarLayouts.of(mPrefs, box.width(), box.height(), barHeight, Math.round(width), true, true)
                .verticalWindow(false);
        return VerticalBarCorner.inset(others[3] - others[1], first[3] - first[1]);
    }

    private void buildVerticalWindow(String reason, boolean standby) {
        if (mLauncher == null) {
            return;
        }
        // The list of the bar may not be there yet: the window takes it when it is (onVerticalBarListReady()),
        // as the first page's bar does
        boolean[] corner = new boolean[1];
        int[] frame = verticalWindowFrame(corner);
        // Without the horizontal bar there is no collapsed button to keep a corner for
        boolean autoHide = mHorizontalShown && mPrefs.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false);
        int cornerSize = autoHide && mBarSidesAgree ? getHorizontalBarHeight(Launcher.screenWidth, Launcher.screenHeight) : 0;
        BarLayout sides = BarLayouts.sides(mPrefs, true);
        if (mVerticalWindow == null) {
            mVerticalWindow = new VerticalBarWindow(mLauncher, this::onVerticalButtonTapped);
        }
        if (frame[2] <= 0 || frame[3] <= 0) {
            return;
        }
        logVerticalFrame(frame, true);
        if (!mVerticalWindow.build(frame, cornerSize, sides.top, corner[0], sides.right, standby,
                Launcher.screenWidth)) {
            if (BarWindows.parentReady(mLauncher)) {
                mVerticalWindowFailed = true;   // tried again after the next rebuild
            }
            return;
        }
        updateVerticalCorner(false, "built");
        raiseEdgeHandle(WindowLayers.Window.VERTICAL_BAR, "vertical bar's window");
        Log.d(TAG, (standby ? "Persistent vertical bar: window built, in standby (" : "Persistent vertical bar: shown (")
                + reason + ")" + (standby ? "" : " on page " + getCurrentPage()));
    }

    /** The edge handle above a window of its layer just added (WindowLayers.handleRaisedAfter). */
    private void raiseEdgeHandle(WindowLayers.Window added, String what) {
        if (mEdgeHandle != null && WindowLayers.handleRaisedAfter(added)) {
            mEdgeHandle.raise(what);
        }
    }

    private void removeVerticalWindow(String reason) {
        mVerticalSwap.windowLeaving();   // the first page's own bar is seen again
        if (mVerticalWindow != null && mVerticalWindow.exists()) {
            mVerticalWindow.remove();
            Log.d(TAG, "Persistent vertical bar: removed (" + reason + ")");
        }
        mVerticalPlacementLogged = null;
    }

    /** The button in the corner of the window is the collapsed bar's button: it reveals the bar. */
    private void onVerticalButtonTapped() {
        if (mLauncher != null) {
            mLauncher.onClickShowBarButton();
        }
    }

    /** What the window is now. A bar that is fading out to standby counts as standby. */
    private PersistentBarWindow.State persistentState() {
        if (!mOverlayPersistent || overlayHorizontalBar == null) {
            return PersistentBarWindow.State.NONE;
        }
        return mPersistentShown && !mPersistentParking
                ? PersistentBarWindow.State.SHOWN : PersistentBarWindow.State.STANDBY;
    }

    /** Whether nothing else the launcher shows is in the persistent bar's place now. */
    /**
     * The pages are going to the app drawer's state and the drawer is not wholly in yet: from the change of state
     * (before the launcher's own state says all apps) to the end of the transition (PersistentBarWindow.verticalAction).
     */
    private boolean drawerComing() {
        return mState == State.SMALL && mLauncher != null
                && (mIsSwitchingState || mLauncher.mState != Launcher.State.APPS_CUSTOMIZE);
    }

    /** The app drawer slides away from a swipe down (D-133): the bars' windows follow it ({@link #drawerLeaving}). */
    private boolean mDrawerLeaving;
    /** Their alpha meanwhile (PersistentBarWindow.drawerReveal). */
    private float mDrawerReveal = 1f;

    /**
     * The app drawer slides down and out (a swipe down), and the home screen comes back with it: the bars' windows are
     * shown (activated) as soon as the launcher is back at the workspace, as before, but as much as the drawer has gone
     * and without touch, until the slide has ended (D-133). Called by the launcher at the start of the close and at its
     * end, a cut one too; the end gives the windows their whole alpha and their touch.
     */
    void drawerLeaving(boolean leaving) {
        if (leaving) {
            mDrawerLeaving = true;
            mDrawerReveal = PersistentBarWindow.drawerReveal(0f);
            applyDrawerReveal(true);
        } else if (mDrawerLeaving) {
            mDrawerLeaving = false;
            mDrawerReveal = 1f;
            endDrawerReveal();
        }
    }

    boolean isDrawerLeaving() {
        return mDrawerLeaving;
    }

    /** A step of the drawer's slide: @param drawerGone 0 at its start, 1 at its end */
    void drawerLeavingStep(float drawerGone) {
        if (!mDrawerLeaving) {
            return;
        }
        mDrawerReveal = PersistentBarWindow.drawerReveal(drawerGone);
        applyDrawerReveal(false);
    }

    /**
     * @param touch the windows' touch is taken too: at the start and after each decision on the windows (an
     *              activation makes them touchable), not at each step, since a change of a window costs a layout pass
     */
    private void applyDrawerReveal(boolean touch) {
        synchronized (overlayLock) {
            final View bar = overlayHorizontalBar;
            if (bar != null && mOverlayPersistent && mPersistentShown && !mPersistentParking) {
                bar.animate().cancel();
                bar.setAlpha(mDrawerReveal);
                BarWindows.applyRootVisibility(bar);
                if (touch) {
                    setOverlayTouchable(false);
                }
            }
        }
        if (mVerticalWindow != null) {
            mVerticalWindow.fadeForDrawer(mDrawerReveal);
        }
    }

    private void endDrawerReveal() {
        synchronized (overlayLock) {
            final View bar = overlayHorizontalBar;
            if (bar != null && mOverlayPersistent && mPersistentShown && !mPersistentParking) {
                bar.setAlpha(1f);
                BarWindows.applyRootVisibility(bar);
                setOverlayTouchable(true);
            }
        }
        if (mVerticalWindow != null) {
            mVerticalWindow.endDrawerFade();
        }
    }

    private boolean persistentBarFree() {
        // Only at rest (PageBox.atRest): on the way back from the overview the state is normal at its start,
        // while the pages are still small; the window comes back at its end (onTransitionEnd()), at full size
        if (!PageBox.atRest(mState == State.NORMAL, mIsSwitchingState, getScaleX(), getScaleY())
                || !homeInFront()) {
            return false;
        }
        return !barWindowsAside();
    }

    /**
     * The launcher shows its home screen: in its own state, or under the drawer that slides over it after a swipe or
     * under the finger, which leaves the home screen, its bars and the panes where they are until it is in (D-146).
     */
    private boolean homeInFront() {
        return mLauncher != null
                && (mLauncher.mState == Launcher.State.WORKSPACE || mLauncher.homeUnderDrawer());
    }

    /**
     * Whether the bars' windows step aside for something the launcher shows over the pages: an item being
     * moved, an open folder, the list of apps of a bar.
     */
    private boolean barWindowsAside() {
        if (mIsDragOccuring || getOpenFolder() != null) {
            return true;
        }
        if (mDragController != null && mDragController.isDragging()) {
            return true;
        }
        try {
            return AppListDialogFragment.isListDialogShowing(mLauncher.getSupportFragmentManager());
        } catch (RuntimeException e) {
            return true;   // the activity is going away
        }
    }

    /**
     * The windows step aside while the home screen is shown at full size (BarGhostRule): the pages after the
     * first show the pictures of the bars meanwhile.
     */
    private boolean barWindowsAsideAtFullSize() {
        return mLauncher != null && mLauncher.mState == Launcher.State.WORKSPACE && barWindowsAside();
    }

    /**
     * Builds the window, at rest (PersistentBarWindow). In standby it is invisible, takes no touch and
     * leaves the widgets to the page's own bar; otherwise it is the bar.
     */
    private void showPersistentOverlay(String reason, boolean standby) {
        synchronized (overlayLock) {
            if (isOverlayShowing || isOverlayAnimating || overlayHorizontalBar != null
                    || horizontalBarAllApps == null) {
                return;
            }
            Log.d(TAG, (standby ? "Persistent horizontal bar window built, in standby (" : "Persistent horizontal bar shown (")
                    + reason + ")" + (standby ? "" : " on page " + getCurrentPage()));
            mOverlayPersistent = true;
            isOverlayAnimating = true;
            mBuildStandby = standby;
            mPersistentGen++;
            // The inline bar stays as it is: hidden under the window, or the bar while it is in standby.
            long startedAt = StartupTiming.begin("Home.persistentBar");
            try {
                showOverlayHorizontalBar();
            } finally {
                StartupTiming.end("Home.persistentBar", startedAt);
                mBuildStandby = false;
            }
            if (!isOverlayShowing) {
                mOverlayPersistent = false;
            } else {
                mPersistentShown = !standby;
                mPersistentParking = false;
            }
        }
    }

    /**
     * STANDBY to SHOWN, at rest: the widgets are bound to the window, alpha 1, touchable. No inflation,
     * no addView, no weather fetch, no enableRecycler.
     */
    private void activatePersistentOverlay(String reason) {
        synchronized (overlayLock) {
            final View bar = overlayHorizontalBar;
            if (bar == null || !mOverlayPersistent) {
                return;
            }
            long started = SystemClock.uptimeMillis();
            mPersistentGen++;   // a fade-out that is running must not finish after this
            mPersistentParking = false;
            bar.animate().cancel();
            if (!mPersistentShown) {
                if (widgetBar) {
                    setupOverlayWidgetBar();
                    mLauncher.mMusicWidget.updateFavoriteButtonState();
                }
                mPersistentShown = true;
            }
            bar.setTranslationY(0f);
            bar.setAlpha(1f);
            BarWindows.applyRootVisibility(bar);
            setOverlayTouchable(true);
            hidePageBarUnderWindow(true, bar);
            Log.d(TAG, "Persistent horizontal bar shown (" + reason + ") on page " + getCurrentPage()
                    + ", from standby in " + (SystemClock.uptimeMillis() - started) + " ms");
        }
    }

    /**
     * SHOWN to STANDBY. Touches pass through at once; the first page's own bar is seen again, and the window
     * goes after the page has drawn it (PageBarSwap); then the widgets go back to the page's own bar. The
     * window and its adapter stay.
     */
    private void parkPersistentOverlay(String reason) {
        synchronized (overlayLock) {
            final View bar = overlayHorizontalBar;
            if (bar == null || !mOverlayPersistent || mPersistentParking) {
                return;
            }
            Log.d(TAG, "Persistent horizontal bar parked (" + reason + ")");
            final int gen = ++mPersistentGen;
            mPersistentParking = true;
            mOverlayTouchHeld = false;
            setOverlayTouchable(false);
            bar.animate().cancel();
            // The first page's own bar is seen again first; the window goes after the page has drawn it
            mHorizontalSwap.windowLeaving();
            final Runnable end = () -> {
                synchronized (overlayLock) {
                    if (gen != mPersistentGen || bar != overlayHorizontalBar) {
                        return;   // activated again, or the window is gone
                    }
                    bar.setAlpha(0f);
                    BarWindows.applyRootVisibility(bar);
                    mPersistentShown = false;
                    mPersistentParking = false;
                }
                // The widgets of the bar are the page's own bar's again (the same as after a wake)
                refreshWidgetBarAfterWake("persistent bar parked");
            };
            // The launcher not in front, or the drawer coming in (the home screen is gone at once, D-132): nothing of
            // the page is seen, so at once (PageBarSwap, PersistentBarWindow.parkWaitsForPage)
            if (!bar.isAttachedToWindow()
                    || !PersistentBarWindow.parkWaitsForPage(mEdgeHandleHostVisible, mState == State.SMALL)
                    || !inNextFrame(workspaceView, false, end)) {
                bar.setAlpha(0f);
                BarWindows.applyRootVisibility(bar);
                mainHandler.post(end);
            }
        }
    }

    /** @param fadeMs fade out for that long, 0 for at once */
    private void hidePersistentOverlay(long fadeMs, String reason) {
        synchronized (overlayLock) {
            final View bar = overlayHorizontalBar;
            final WindowManager windowManager = overlayWindowManager;
            if (!mOverlayPersistent) {
                return;
            }
            mPersistentGen++;   // a fade-out to standby that is running must not finish after this
            mHorizontalSwap.windowLeaving();   // the first page's own bar is seen again
            if (bar == null || windowManager == null) {
                mOverlayPersistent = false;
                return;
            }
            if (mOverlayHideAnimating) {
                if (fadeMs <= 0) {
                    bar.animate().cancel();
                    finishPersistentHide(bar, windowManager);
                }
                return;
            }
            if (isOverlayAnimating) {
                return;   // still being built; the next update takes it away
            }
            Log.d(TAG, "Persistent horizontal bar hidden (" + reason + ")");
            isOverlayAnimating = true;
            mOverlayHideAnimating = true;
            // Touches pass through while it fades: the page below is what the finger is on.
            mOverlayTouchHeld = false;
            setOverlayTouchable(false);
            bar.animate().cancel();
            if (fadeMs <= 0 || !bar.isAttachedToWindow()) {
                finishPersistentHide(bar, windowManager);
            } else {
                bar.animate()
                        .alpha(0f)
                        .setDuration(fadeMs)
                        .withEndAction(() -> finishPersistentHide(bar, windowManager))
                        .start();
            }
        }
    }

    /** Removes the persistent overlay and gives the widget bar's views back to the page's own bar. */
    private void finishPersistentHide(View bar, WindowManager windowManager) {
        finishOverlayHide(bar, windowManager);
        // clearOverlayReferences() let go of the music and weather views of the overlay; the bar of
        // the first page is the one that is bound again (the same as after a wake).
        mainHandler.post(() -> refreshWidgetBarAfterWake("persistent bar removed"));
    }

    private void clearOverlayReferences() {
        mHorizontalSwap.windowLeaving();   // no window is over the first page's own bar any more
        if (mLauncher != null) {
            mLauncher.clearBarWidgetReferences();
            mLauncher.removeCustomView(Config.WS_Music_Two);
            mLauncher.cleanWidgetBar();
        }
        
        // Clear widget references that might point to overlay views
        clearWidgetReferences();
        
        // Clear overlay view references
        overlayHorizontalBar = null;
        mAdapterLateLoggedFor = null;
        overlayWindowParams = null;
        overlayWindowManager = null;
        mOverlayPersistent = false;
        mPersistentShown = false;
        mPersistentParking = false;
        mOverlayTouchHeld = false;
        mOverlayRemoveAtUp = false;
        mOverlayHideAtUp = false;
        
        // Re-initialize widget references to point to normal workspace views
        if (workspaceView != null && widgetBar) {
            mBarMusicWidget = workspaceView.findViewById(R.id.rl_music_two);
            mBarWeatherWidget = workspaceView.findViewById(R.id.bar_widget_weather);
            mBarDateWidget = workspaceView.findViewById(R.id.bar_widget_date);
            
            // Re-initialize text views
            setWidgetBarTextView(workspaceView);
        }
    }

    private void cleanupOverlayImmediately() {
        cleanupOverlayImmediately(false);
    }

    private void cleanupOverlayImmediately(boolean alreadyDetached) {
        synchronized (overlayLock) {
            // Both flags guard against re-entry: clearOverlayReferences() calls
            // Launcher.cleanWidgetBar(), which calls hideOverlayHorizontalBar() again.
            isOverlayAnimating = true;
            mOverlayHideAnimating = true;
            if (overlayHorizontalBar != null) {
                overlayHorizontalBar.animate().cancel();
                try {
                    cleanupOverlayRecyclerView();
                } catch (RuntimeException e) {
                    Log.w("OverlayHorizontalBar", "Could not clear the overlay list", e);
                }
                if (!alreadyDetached && overlayWindowManager != null) {
                    try {
                        overlayWindowManager.removeView(overlayHorizontalBar);
                    } catch (RuntimeException e) {
                        Log.e("OverlayHorizontalBar", "Error in immediate cleanup", e);
                    }
                }
            }
            clearOverlayReferences();
            isOverlayShowing = false;
            isOverlayAnimating = false;
            mOverlayHideAnimating = false;
            mBarRevealed = false;
        }
        cancelPendingAutoHide();
    }

    private void cleanupOverlayRecyclerView() {
        if (overlayHorizontalBar == null) return;

        RecyclerView overlayRecycler = overlayHorizontalBar.findViewById(R.id.recycler_view);
        if (overlayRecycler != null) {
            // Detach the shared adapter. The second argument keeps the view pool from being
            // reused across the two RecyclerViews, so no stale binding survives the swap.
            if (overlayRecycler.getAdapter() != null) {
                overlayRecycler.swapAdapter(null, true);
            }

            for (int i = overlayRecycler.getItemDecorationCount() - 1; i >= 0; i--) {
                overlayRecycler.removeItemDecorationAt(i);
            }

            overlayRecycler.clearOnScrollListeners();
            overlayRecycler.setOnTouchListener(null);
            overlayRecycler.setOnClickListener(null);
            overlayRecycler.setLayoutManager(null);
            overlayRecycler.setTag(null);
        }

        cleanupOverlayWidgetBar();
    }

    private void cleanupOverlayWidgetBar() {
        if (overlayHorizontalBar == null) return;
        
        if (mLauncher != null) {
            mLauncher.clearBarWidgetReferences();
            mLauncher.removeCustomView(Config.WS_Music_Two);
        }
        
        // Cleanup music widget
        ViewGroup musicWidget = overlayHorizontalBar.findViewById(R.id.rl_music_two);
        if (musicWidget != null) {
            cleanupViewGroupRecursively(musicWidget);
        }
        
        // Cleanup weather widget  
        ViewGroup weatherWidget = overlayHorizontalBar.findViewById(R.id.bar_widget_weather);
        if (weatherWidget != null) {
            cleanupViewGroupRecursively(weatherWidget);
        }
        
        // Cleanup date widget
        ViewGroup dateWidgetToClean = overlayHorizontalBar.findViewById(R.id.bar_widget_date);
        if (dateWidgetToClean != null) {
            cleanupViewGroupRecursively(dateWidgetToClean);
        }
    }

    private void cleanupViewGroupRecursively(ViewGroup viewGroup) {
        if (viewGroup == null) return;
        
        // Clear listeners from the parent
        viewGroup.setOnClickListener(null);
        viewGroup.setOnTouchListener(null);
        viewGroup.setOnLongClickListener(null);
        
        // Recursively cleanup all children
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View child = viewGroup.getChildAt(i);
            if (child instanceof ViewGroup) {
                cleanupViewGroupRecursively((ViewGroup) child);
            } else {
                // Clear listeners from child views
                child.setOnClickListener(null);
                child.setOnTouchListener(null);
                child.setOnLongClickListener(null);
            }
        }
    }

    private void cleanupAllResources() {
        // Cancel any pending operations
        cancelPendingAutoHide();
        removeVerticalWindow("page rebuilt");
        
        // Clean up overlay
        if (isOverlayShowing) {
            cleanupOverlayImmediately();
        }
        
        // Clean up widget references
        clearWidgetReferences();
        
        // Clean up workspace view references
        if (workspaceView != null) {
            cleanupViewGroupRecursively((ViewGroup) workspaceView);
            workspaceView = null;
        }
        
        // Clear RecyclerView adapter references
        if (horizontalBarRecycler != null) {
            horizontalBarRecycler.setAdapter(null);
            horizontalBarRecycler.setLayoutManager(null);
        }
        
        // Clear other view references
        horizontalBarAllApps = null;
        horizontalBarRecycler = null;
        horizontalBarBg = null;
        showBarIcon = null;
        mPageButtonAlpha = -1f;   // a new page's button is set anew
        mPageStripAlpha = -1f;
        absoluteLayout = null;
    }

    private void setupAutoHideForOverlay() {
        if (mPrefs == null) {
            mPrefs = HomePrefs.of(getContext());
        }
        autoHideHorizontalBar = mPrefs.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false);
        if (autoHideHorizontalBar) {
            scheduleAutoHide();
        }
    }

    public void scheduleAutoHide() {
        cancelPendingAutoHide();
        if (mOverlayPersistent) {
            return;   // no timer: the bar of the other pages stays
        }
        int autoHideTimeout = mPrefs.getInt(Keys.AUTO_HIDE_TIMEOUT, 3);
        autoHideFuture = scheduler.schedule(() -> {
            synchronized (overlayLock) {
                if (isOverlayShowing && !isOverlayAnimating) {
                    mainHandler.post(this::hideOverlayUnlessTouched);
                }
            }
        }, autoHideTimeout, TimeUnit.SECONDS);
    }

    public void cancelPendingAutoHide() {
        if (autoHideFuture != null && !autoHideFuture.isDone()) {
            autoHideFuture.cancel(false);
        }
    }

    public void clearWidgetReferences() {
        // Layout listeners hold the bar TextViews - drop them together with the references.
        clearBarTextFits();

        // Clear instance references
        mBarMusicWidget = null;
        mBarWeatherWidget = null; 
        mBarDateWidget = null;
        titleText = null;
        artistText = null;
        cityText = null;
        weatherText = null;
        tempText = null;
        dateText = null;
        weekText = null;
        
        if (mLauncher != null) {
            mLauncher.weatherCity1 = null;
            mLauncher.weatherImg1 = null;
            mLauncher.weatherWeather1 = null;
            mLauncher.weatherTemp1 = null;
        }
    }

    public void onWorkspaceDestroy() {
        mLauncher = null;
        Choreographer.getInstance().removeFrameCallback(mPaneFrame);
        mPaneFramePosted = false;
        // Nothing queued by this workspace may run once its Launcher is gone: the delayed strip and
        // PiP restarts read mLauncher, which is null from here on.
        stripHandler.removeCallbacksAndMessages(null);
        mainHandler.removeCallbacksAndMessages(null);
        mIconCache = null;
        mDragController = null;

        hideOverlayHorizontalBar(false);
        cancelPendingAutoHide();
        clearWidgetReferences();
        mEdgeHandleMode = false;
        releaseEdgeHandle();
        removeVerticalWindow("workspace released");
        // The pictures of the bars on the small pages are bitmaps: freed with the windows they were taken of
        clearBarPictures("workspace released");
        mAdapterLateLoggedFor = null;

        // Nullify local view references
        absoluteLayout = null;
        workspaceView = null;

        // Clear the static customScreen array to release the old Activity's Views
        if (customScreen != null) {
            for (int i = 0; i < customScreen.length; i++) {
                if (customScreen[i] != null) {
                    customScreen[i].removeAllViews();
                    customScreen[i] = null;
                }
            }
        }

        if (mBindPages != null) {
            removeCallbacks(mBindPages);
        }

        try {
            Class<?> dateClass = Class.forName("com.fyt.widget.Date");
            java.lang.reflect.Field dateField = dateClass.getDeclaredField("mDate");
            dateField.setAccessible(true);
            dateField.set(null, null);
        } catch (Exception e) {
            Log.w(TAG, "Could not clear static Date reference: " + e.getMessage());
        }
    }

    public void createCustomContentPage() {
        Log.i("PAGE", "createCustomContentPage()");
        CellLayout customScreen = (CellLayout)
                mLauncher.getLayoutInflater().inflate(R.layout.workspace_screen, null);

        mWorkspaceScreens.put(CUSTOM_CONTENT_SCREEN_ID, customScreen);
        mScreenOrder.add(0, CUSTOM_CONTENT_SCREEN_ID);

        addFullScreenPage(customScreen);

        // Ensure that the current page and default page are maintained.
        mDefaultPage = mOriginalDefaultPage + 1;

        if (mRestorePage != INVALID_RESTORE_PAGE) {
            mRestorePage = mRestorePage + 1;
        } else {
            setCurrentPage(getCurrentPage() + 1);
        }
    }

    public void removeCustomContentPage() {
        CellLayout customScreen = getScreenWithId(CUSTOM_CONTENT_SCREEN_ID);
        if (customScreen == null) {
            throw new RuntimeException("Expected custom content screen to exist");
        }

        mWorkspaceScreens.remove(CUSTOM_CONTENT_SCREEN_ID);
        mScreenOrder.remove(CUSTOM_CONTENT_SCREEN_ID);
        removeView(customScreen);

        if (mCustomContentCallbacks != null) {
            mCustomContentCallbacks.onScrollProgressChanged(0);
            mCustomContentCallbacks.onHide();
        }

        mCustomContentCallbacks = null;

        // Ensure that the current page and default page are maintained.
        mDefaultPage = mOriginalDefaultPage - 1;

        if (mRestorePage != INVALID_RESTORE_PAGE) {
            mRestorePage = mRestorePage - 1;
        } else {
            setCurrentPage(getCurrentPage() - 1);
        }
    }

    public void addToCustomContentPage(View customContent, CustomContentCallbacks callbacks,
            String description) {
        if (getPageIndexForScreenId(CUSTOM_CONTENT_SCREEN_ID) < 0) {
            throw new RuntimeException("Expected custom content screen to exist");
        }

        // Add the custom content to the full screen custom page
        CellLayout customScreen = getScreenWithId(CUSTOM_CONTENT_SCREEN_ID);
        int spanX = customScreen.getCountX();
        int spanY = customScreen.getCountY();
        CellLayout.LayoutParams lp = new CellLayout.LayoutParams(0, 0, spanX, spanY);
        lp.canReorder  = false;
        lp.isFullscreen = true;
        if (customContent instanceof Insettable) {
            ((Insettable)customContent).setInsets(mInsets);
        }
        customScreen.removeAllViews();
        customScreen.addViewToCellLayout(customContent, 0, 0, lp, true);
        mCustomContentDescription = description;

        mCustomContentCallbacks = callbacks;
    }

    public void addExtraEmptyScreenOnDrag() {
        if (!HomePrefs.of(getContext()).getBoolean(Keys.USER_LAYOUT, false)) {
            return;
        }
        boolean lastChildOnScreen = false;
        boolean childOnFinalScreen = false;

        if (mDragSourceInternal != null) {
            if (mDragSourceInternal.getChildCount() == 1) {
                lastChildOnScreen = true;
            }
            CellLayout cl = (CellLayout) mDragSourceInternal.getParent();
            if (indexOfChild(cl) == getChildCount() - 1) {
                childOnFinalScreen = true;
            }
        }

        // If this is the last item on the final screen
        if (lastChildOnScreen && childOnFinalScreen) {
            return;
        }
        if (!mWorkspaceScreens.containsKey(EXTRA_EMPTY_SCREEN_ID)) {
            insertNewWorkspaceScreen(EXTRA_EMPTY_SCREEN_ID);
        }
    }

    public boolean addExtraEmptyScreen() {
        if (!mWorkspaceScreens.containsKey(EXTRA_EMPTY_SCREEN_ID)) {
            insertNewWorkspaceScreen(EXTRA_EMPTY_SCREEN_ID);
            return true;
        }
        return false;
    }

    public void removeExtraEmptyScreen() {
        if (!mIsDragOccuring && hasExtraEmptyScreen()) {
            CellLayout cl = mWorkspaceScreens.get(EXTRA_EMPTY_SCREEN_ID);
            int index = indexOfChild(cl);
            int next = getNextPage();
            mWorkspaceScreens.remove(EXTRA_EMPTY_SCREEN_ID);
            mScreenOrder.remove(EXTRA_EMPTY_SCREEN_ID);
            removeView(cl);
            if (next >= index) {
                setCurrentPage(Math.max(0, next - 1));
            }
        }
    }

    public boolean hasExtraEmptyScreen() {
        int nScreens = getChildCount();
        nScreens = nScreens - numCustomPages();
        return mWorkspaceScreens.containsKey(EXTRA_EMPTY_SCREEN_ID) && nScreens > 1;
    }

    /** See mScreenAwaitingAdd. */
    void holdScreenForAdd(long screenId) {
        mScreenAwaitingAdd = screenId;
        mScreenAwaitingAddSince = SystemClock.uptimeMillis();
    }

    /** The add from the tray ended, added or not; see mScreenAwaitingAdd. */
    public void releaseScreenForAdd() {
        if (mScreenAwaitingAdd != ItemInfo.NO_ID) {
            mScreenAwaitingAdd = ItemInfo.NO_ID;
            triggerStripEmptyScreens("pending add finished", false);
        }
    }

    private long screenIdForDrop(CellLayout target) {
        if (target == null || target != mWorkspaceScreens.get(EXTRA_EMPTY_SCREEN_ID)) {
            return getIdForScreen(target);
        }
        int index = indexOfChild(target);
        long newId = LauncherAppState.getLauncherProvider().generateNewScreenId();
        mWorkspaceScreens.remove(EXTRA_EMPTY_SCREEN_ID);
        mWorkspaceScreens.put(newId, target);
        mScreenOrder.set(index, newId);

        // Update the page indicator marker
        if (getPageIndicator() != null) {
            getPageIndicator().updateMarker(index, getPageIndicatorMarker(index));
        }

        // Update the model for the new screen
        mLauncher.getModel().updateWorkspaceScreenOrder(mLauncher, mScreenOrder);
        return newId;
    }

    public CellLayout getScreenWithId(long screenId) {
        return mWorkspaceScreens.get(screenId);
    }

    public boolean isScreenStateReadyForCustomElements() {
        int childCount = getChildCount();
        if (childCount <= 0 || mScreenOrder.isEmpty() || mWorkspaceScreens.isEmpty()) {
            return false;
        }
        if (mScreenOrder.size() < childCount) {
            return false;
        }
        for (int i = 0; i < childCount; i++) {
            View child = getChildAt(i);
            if (!(child instanceof CellLayout) || !canResolveScreenId((CellLayout) child)) {
                return false;
            }
        }
        return true;
    }

    public boolean canResolveScreenId(CellLayout layout) {
        if (layout == null) {
            return false;
        }
        for (Map.Entry<Long, CellLayout> e : mWorkspaceScreens.entrySet()) {
            if (e.getValue() == layout) {
                return true;
            }
        }
        int index = indexOfChild(layout);
        return index >= 0 && index < mScreenOrder.size();
    }

    public long getIdForScreen(CellLayout layout) {
        if (layout == null) {
            Log.w(TAG, "getIdForScreen(): null layout; returning extra empty screen id");
            return EXTRA_EMPTY_SCREEN_ID;
        }
        // 1) Check existing mapping
        for (Map.Entry<Long, CellLayout> e : mWorkspaceScreens.entrySet()) {
            if (e.getValue() == layout) {
                return e.getKey();
            }
        }

        // 2) Infer ID from mScreenOrder / child index
        int index = indexOfChild(layout);
        if (index >= 0 && index < mScreenOrder.size()) {
            long screenId = mScreenOrder.get(index);
            // Repair missing map
            mWorkspaceScreens.put(screenId, layout);
            return screenId;
        }

        // 3) Check if layout is already present elsewhere in mScreenOrder
        for (Map.Entry<Long, CellLayout> entry : mWorkspaceScreens.entrySet()) {
            if (entry.getValue() != layout && mScreenOrder.contains(entry.getKey())) {
                // skip IDs already assigned to other layouts
            }
        }

        // 4) The layout has no ID, which should not happen: every page is created with one. It gets
        // an id from the same source as every screen, but only the map knows it; the order and the
        // table are the model's.
        long newId = LauncherAppState.getLauncherProvider().generateNewScreenId();
        mWorkspaceScreens.put(newId, layout);
        Log.e(TAG, "getIdForScreen(): a page without an id got screenId=" + newId);
        return newId;
    }

    public int getPageIndexForScreenId(long screenId) {
        return indexOfChild(mWorkspaceScreens.get(screenId));
    }

    public long getScreenIdForPageIndex(int index) {
        if (0 <= index && index < mScreenOrder.size()) {
            return mScreenOrder.get(index);
        }
        return -1;
    }

    ArrayList<Long> getScreenOrder() {
        return mScreenOrder;
    }

    /**
     * This function might be called in multiple places. It's puropse is to avoid 
     * calling stripEmptyScreens() few times in a very short succesion
     */
    public void triggerStripEmptyScreens(String sourceClass, boolean instant) {
        if (stripAction != null) {
            stripHandler.removeCallbacks(stripAction);
        }
        
        stripAction = () -> stripEmptyScreens(sourceClass);
        
        if (instant) {
            stripHandler.post(stripAction);
        } else {
            stripHandler.postDelayed(stripAction, STRIP_DELAY);
        }
    }

    /** Placement can move the last item off a page after the loader planned the screens. */
    public void onWorkspaceLoadFinished() {
        triggerStripEmptyScreens("Workspace, after load", true);
    }

    /**
     * Asks the model which screens are empty. The workspace does not judge a page by its views: the
     * model knows what the database holds on every screen and which screens the custom elements
     * live on, and answers with a plan that applyScreenStrip() carries out.
     */
    public void stripEmptyScreens(String sourceClass) {
        if (mLauncher != null && mLauncher.isWorkspaceLoading()) {
            // During a bind, pages whose items are not bound yet look empty to the model too: it
            // plans from the database, but the page list it was asked about is half built.
            Log.d(TAG, "Screen strip deferred, workspace is loading (" + sourceClass + ")");
            return;
        }
        if (getChildCount() <= 0 || mScreenOrder.isEmpty()) {
            Log.w(TAG, "Screen strip skipped, the screens are not ready (" + sourceClass + ")");
            return;
        }
        if (isPageMoving()) {
            mStripScreensOnPageStopMoving = true;
            return;
        }
        mPrefs = HomePrefs.of(getContext());
        if (!mPrefs.getBoolean(Keys.USER_LAYOUT, false)) {
            // The screens are not bound to the table without the user layout.
            return;
        }

        HashSet<Long> keep = new HashSet<>();
        if (mScreenAwaitingAdd != ItemInfo.NO_ID) {
            if (SystemClock.uptimeMillis() - mScreenAwaitingAddSince < SCREEN_AWAITING_ADD_MAX_MS) {
                keep.add(mScreenAwaitingAdd);
            } else {
                mScreenAwaitingAdd = ItemInfo.NO_ID;
            }
        }
        mLauncher.getModel().planScreenStrip(mLauncher, getRealScreenOrder(), keep, sourceClass);
    }

    /** The screens in the order of the pages, without the user page and the extra empty screen. */
    private ArrayList<Long> getRealScreenOrder() {
        ArrayList<Long> order = new ArrayList<>();
        for (Long id : mScreenOrder) {
            if (id != null && id >= 0) {
                order.add(id);
            }
        }
        return order;
    }

    /**
     * Carries out a plan of the model: removes the pages it names and moves the page numbers of the
     * elements, the start page and the pinned PiP in the same step, so that the number in a
     * preference minus one is the index of the page, as everything that reads them assumes.
     *
     * The plan was made for the screens in basedOn. If the pages are not those any more, or a page
     * to remove holds a launcher item, the plan is not applied (not partly, the numbers were
     * worked out for all of it) and a new one is asked for.
     */
    void applyScreenStrip(WorkspaceScreenPlan.Result plan, ArrayList<Long> basedOn, String source) {
        if (mLauncher.isWorkspaceLoading()) {
            return;
        }
        if (plan.removed.isEmpty() && plan.prefChanges.isEmpty()) {
            mStripRetries = 0;
            return;
        }
        if (isPageMoving()) {
            mStripScreensOnPageStopMoving = true;
            return;
        }
        String mismatch = null;
        if (plan.removed.contains(mScreenAwaitingAdd)
                && SystemClock.uptimeMillis() - mScreenAwaitingAddSince < SCREEN_AWAITING_ADD_MAX_MS) {
            // A widget configuration may have started since the worker took its snapshot.
            triggerStripEmptyScreens(source, false);
            return;
        }
        if (!getRealScreenOrder().equals(basedOn)) {
            mismatch = "the pages changed meanwhile";
        } else {
            for (Long id : plan.removed) {
                CellLayout page = mWorkspaceScreens.get(id);
                if (page == null) {
                    continue;
                }
                ShortcutAndWidgetContainer container = page.getShortcutsAndWidgets();
                for (int i = 0; i < container.getChildCount(); i++) {
                    if (page.isMovableLauncherItem(container.getChildAt(i))) {
                        mismatch = "screen " + id + " still holds an item";
                        break;
                    }
                }
                if (mismatch != null) {
                    break;
                }
            }
        }
        if (mismatch != null) {
            if (++mStripRetries > STRIP_MAX_RETRIES) {
                Log.w(TAG, "Screen strip given up (" + source + "): " + mismatch);
                mStripRetries = 0;
                return;
            }
            Log.d(TAG, "Screen strip asked again (" + source + "): " + mismatch);
            triggerStripEmptyScreens(source, false);
            return;
        }
        mStripRetries = 0;

        int currentPage = getNextPage();
        int pageShift = 0;
        for (Long id : plan.removed) {
            CellLayout page = mWorkspaceScreens.remove(id);
            mScreenOrder.remove(id);
            if (page != null) {
                if (indexOfChild(page) < currentPage - pageShift) {
                    pageShift++;
                }
                removeView(page);
            }
        }

        // The numbers change in the same step as the pages.
        CustomElementPrefs.apply(HomePrefs.of(getContext()),
                plan.prefChanges);
        mLauncher.getModel().updateWorkspaceScreenOrder(mLauncher, mScreenOrder);
        setCurrentPage(Math.max(0, currentPage - pageShift));
        Log.i(TAG, "Screen strip (" + source + "): removed=" + plan.removed + " order="
                + plan.order + " prefs=" + plan.prefChanges);
        // The panes follow their placeholders now, not at the next scroll: the scroll offset may be
        // the same as before, and then nothing else moves them.
        if (!ownsPaneScroll()) return;
        WindowUtil.onPaneScreensChanged();

        mainHandler.postDelayed(() -> {
            if (!ownsPaneScroll() || mLauncher.mAppsCustomizeTabHost == null) {
                return;
            }
            // Once more after the layout of the remaining pages.
            WindowUtil.onPaneScreensChanged();
            if (!helpers.allAppsVisibility(mLauncher.mAppsCustomizeTabHost.getVisibility())) {
                WindowUtil.startMapPip(false);
            }
        }, 250);
    }

    // Only the synchronous insertion of a partial, off-screen shortcut batch
    // can defer a workspace traversal. Other layout requests always go through.
    private boolean mInHiddenBatch;
    private boolean mShortcutLayoutPending;
    private boolean mMeasuredPendingShortcuts;
    private final Runnable mShortcutLayout = this::requestShortcutLayout;

    private void requestShortcutLayout() {
        StartupTiming.Layout profile = mLauncher == null ? null : mLauncher.startupLayout;
        if (profile == null) requestLayout();
        else {
            if (profile.firstExpiry < 0) profile.firstExpiry = SystemClock.uptimeMillis();
            profile.during(StartupTiming.Layout.FALLBACK, this::requestLayout);
        }
        if (mLauncher != null && mLauncher.mWorkspace == this && !mLauncher.mPaused
                && mLauncher.bindingStartupShortcuts()) {
            mLauncher.mAppBars.firstSetup.joinLayout(false);
        }
    }

    boolean canGroupShortcuts(ArrayList<ItemInfo> items, int start, int end) {
        if (end >= items.size() || !isAttachedToWindow() || !isLaidOut()
                || isPageMoving() || isSmall() || mIsSwitchingState || getCurrentPage() != getNextPage()) {
            return false;
        }
        View visible = getChildAt(getCurrentPage());
        if (visible == null) return false;
        for (int i = start; i < end; i++) {
            ItemInfo item = items.get(i);
            if (item.container != LauncherSettings.Favorites.CONTAINER_DESKTOP || item.screenId < 0) return false;
            CellLayout page = getScreenWithId(item.screenId);
            if (page == null || page == visible) return false;
        }
        return true;
    }

    void beginHiddenBatch() {
        mInHiddenBatch = true;
    }

    void endHiddenBatch() {
        mInHiddenBatch = false;
        mMeasuredPendingShortcuts = false;
        // The last batch requests layout normally. A slow or cancelled load
        // must still lay out inserted children. Never extend an existing timer.
        if (!mShortcutLayoutPending) {
            mShortcutLayoutPending = true;
            postDelayed(mShortcutLayout, 64);
        }
    }

    // View configuration dispatch can take place outside the Activity callback.
    @Override public void dispatchConfigurationChanged(Configuration configuration) {
        StartupTiming.Layout profile = mLauncher == null ? null : mLauncher.startupLayout;
        if (profile == null) super.dispatchConfigurationChanged(configuration);
        else profile.during(StartupTiming.Layout.CONFIG, () -> super.dispatchConfigurationChanged(configuration));
    }

    @Override public void requestLayout() {
        StartupTiming.Layout profile = mLauncher == null ? null : mLauncher.startupLayout;
        if (profile != null) profile.request(mInHiddenBatch);
        if (mInHiddenBatch) return;
        if (mShortcutLayoutPending) {
            mShortcutLayoutPending = false;
            removeCallbacks(mShortcutLayout);
        }
        super.requestLayout();
    }

    void addInScreen(View child, long container, long screenId, int x, int y, int spanX, int spanY) {
        addInScreen(child, container, screenId, x, y, spanX, spanY, false, false);
    }

    // At bind time, we use the rank (screenId) to compute x and y for hotseat items.
    // See implementation for parameter definition.
    void addInScreenFromBind(View child, long container, long screenId, int x, int y, int spanX, int spanY) {
        addInScreen(child, container, screenId, x, y, spanX, spanY, false, true);
    }

    // See implementation for parameter definition.
    void addInScreen(View child, long container, long screenId, int x, int y, int spanX, int spanY, boolean insert) {
        addInScreen(child, container, screenId, x, y, spanX, spanY, insert, false);
    }

    /**
     * Adds the specified child in the specified screen. The position and dimension of
     * the child are defined by x, y, spanX and spanY.
     *
     * @param child The child to add in one of the workspace's screens.
     * @param screenId The screen in which to add the child.
     * @param x The X position of the child in the screen's grid.
     * @param y The Y position of the child in the screen's grid.
     * @param spanX The number of cells spanned horizontally by the child.
     * @param spanY The number of cells spanned vertically by the child.
     * @param insert When true, the child is inserted at the beginning of the children list.
     * @param computeXYFromRank When true, we use the rank (stored in screenId) to compute
     *                          the x and y position in which to place hotseat items. Otherwise
     *                          we use the x and y position to compute the rank.
     */
    void addInScreen(View child, long container, long screenId, int x, int y, int spanX, int spanY, boolean insert, boolean computeXYFromRank) {
        if (screenId < 0) {
            screenId = CUSTOM_CONTENT_SCREEN_ID1;
        }
        if (spanX <= 0 || spanY <= 0) {
            Log.e("WIDGET", "Invalid spans: " + spanX + "x" + spanY);
            return;
        }

        CellLayout layout;
        if (container == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
            if (getScreenWithId(screenId) == null) {
                Log.w(TAG, "Workspace: screenId " + screenId + " not found; creating missing workspace screen");
                try {
                    // Try to insert a workspace screen with the requested id so the item can be added.
                    insertNewWorkspaceScreenBeforeEmptyScreen(screenId);
                } catch (Exception e) {
                    Log.e(TAG, "Failed to create workspace screen for id=" + screenId, e);
                    new Throwable().printStackTrace();
                    return;
                }
                // sanity-check: if still null, bail out (shouldn't happen)
                if (getScreenWithId(screenId) == null) {
                    Log.e(TAG, "Failed to obtain CellLayout for newly created screenId " + screenId);
                    new Throwable().printStackTrace();
                    return;
                }
            }
            getScreenWithId(screenId);
            child.setOnKeyListener(new IconKeyEventListener());
        }
        if (screenId == EXTRA_EMPTY_SCREEN_ID) {
            // This should never happen
            throw new RuntimeException("Screen id should not be EXTRA_EMPTY_SCREEN_ID");
        }
        if (container == LauncherSettings.Favorites.CONTAINER_HOTSEAT) {
            layout = mLauncher.getHotseat().getLayout();
            child.setOnKeyListener(null);

            // Hide folder title in the hotseat
            if (child instanceof FolderIcon) {
                ((FolderIcon) child).setTextVisible(false);
            }

            if (computeXYFromRank) {
                x = mLauncher.getHotseat().getCellXFromOrder((int) screenId);
                y = mLauncher.getHotseat().getCellYFromOrder((int) screenId);
            } else {
                screenId = mLauncher.getHotseat().getOrderInHotseat(x, y);
            }
        } else {
            // Show folder title if not in the hotseat
            if (child instanceof FolderIcon) {
                ((FolderIcon) child).setTextVisible(true);
            }
            layout = getScreenWithId(screenId);
            child.setOnKeyListener(new IconKeyEventListener());
        }

        ViewGroup.LayoutParams genericLp = child.getLayoutParams();
        CellLayout.LayoutParams lp;
        if (genericLp == null || !(genericLp instanceof CellLayout.LayoutParams)) {
            lp = new CellLayout.LayoutParams(x, y, spanX, spanY);
        } else {
            lp = (CellLayout.LayoutParams) genericLp;
            // The view's own params (a widget bound again, an item moved from another page): its temporary
            // cell is set too, or the one from before would still be the one laid out (LayoutParams.setCell)
            lp.setCell(x, y, spanX, spanY);
        }

        lp.halfCell = container == LauncherSettings.Favorites.CONTAINER_DESKTOP
                && child.getTag() instanceof ItemInfo item ? item.halfCell : 0;
        if (spanX < 0 && spanY < 0) {
            lp.isLockedToGrid = false;
        }

        // Get the canonical child id to uniquely represent this view in this screen
        int childId = LauncherModel.getCellLayoutChildId(container, screenId, x, y, spanX, spanY);
        boolean markCellsAsOccupied = !(child instanceof Folder);
        if (!layout.addViewToCellLayout(child, insert ? 0 : -1, childId, lp, markCellsAsOccupied)) {
            // TODO: This branch occurs when the workspace is adding views
            // outside of the defined grid
            // maybe we should be deleting these items from the LauncherModel?
            Launcher.addDumpLog(TAG, "Failed to add to item at (" + lp.cellX + "," + lp.cellY + ") to CellLayout", true);
        }

        if (!(child instanceof Folder)) {
            child.setHapticFeedbackEnabled(false);
            child.setOnLongClickListener(mLongClickListener);
        }
        if (child instanceof DropTarget) {
            mDragController.addDropTarget((DropTarget) child);
        }
    }

    /**
     * Called directly from a CellLayout (not by the framework), after we've been added as a
     * listener via setOnInterceptTouchEventListener(). This allows us to tell the CellLayout
     * that it should intercept touch events, which is not something that is normally supported.
     */
    @Override
    public boolean onTouch(View v, MotionEvent event) {
        return (isSmall() || !isFinishedSwitchingState())
                || (!isSmall() && indexOfChild(v) != mCurrentPage);
    }

    public boolean isSwitchingState() {
        return mIsSwitchingState;
    }

    /** This differs from isSwitchingState in that we take into account how far the transition
     *  has completed. */
    public boolean isFinishedSwitchingState() {
        return !mIsSwitchingState || (mTransitionProgress > 0.5f);
    }

    protected void onWindowVisibilityChanged (int visibility) {
        mLauncher.onWindowVisibilityChanged(visibility);
    }

    @Override
    public boolean dispatchUnhandledMove(View focused, int direction) {
        if (isSmall() || !isFinishedSwitchingState()) {
            // when the home screens are shrunken, shouldn't allow side-scrolling
            return false;
        }
        return super.dispatchUnhandledMove(focused, direction);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (TouchOwner.claimed()) {
            return false;   // the position slider of the music widget has this touch, pages and taps included
        }
        switch (ev.getAction() & MotionEvent.ACTION_MASK) {
        case MotionEvent.ACTION_DOWN:
            mXDown = ev.getX();
            mYDown = ev.getY();
            mTouchDownTime = System.currentTimeMillis();
            break;
        case MotionEvent.ACTION_POINTER_UP:
        case MotionEvent.ACTION_UP:
            if (mTouchState == TOUCH_STATE_REST) {
                final CellLayout currentPage = (CellLayout) getChildAt(mCurrentPage);
                if (!currentPage.lastDownOnOccupiedCell()) {
                    onWallpaperTap(ev);
                    if (mHomeGestures != null && ev.getActionMasked() == MotionEvent.ACTION_UP) {
                        mHomeGestures.onEmptyTap(ev);
                    }
                }
            }
        }
        return super.onInterceptTouchEvent(ev);
    }

    /** Window dispatch runs before children can block interception. External paging skips it. */
    HomeGestures homeGestures() {
        return mHomeGestures;
    }

    /**
     * "Allow widgets to overlap" or "Freeform widgets" changed: the cells taken are counted anew on every page (a
     * widget takes none with the first), and the widgets are drawn over or among the icons.
     */
    void onWidgetRulesChanged() {
        for (int i = 0; i < getChildCount(); i++) {
            if (getChildAt(i) instanceof CellLayout) {
                ((CellLayout) getChildAt(i)).rebuildOccupied();
            }
        }
    }

    /**
     * "Allow widgets to overlap" was turned off (D7, GridRefit): on each page the icons and folders stay, and the widgets,
     * from the top left, stay if their cells are free, else go to the nearest free place of their size, else are removed.
     * The database follows (asynchronously, as every move); every removal is logged.
     */
    void refitWidgetsToGrid() {
        for (int p = 0; p < getChildCount(); p++) {
            if (!(getChildAt(p) instanceof CellLayout)) {
                continue;
            }
            CellLayout page = (CellLayout) getChildAt(p);
            List<GridRefit.Item> items = new ArrayList<>();
            Map<Long, View> views = new HashMap<>();
            ShortcutAndWidgetContainer container = page.getShortcutsAndWidgets();
            for (int i = 0; i < container.getChildCount(); i++) {
                View child = container.getChildAt(i);
                if (!page.isMovableLauncherItem(child)) {
                    continue;
                }
                ItemInfo info = (ItemInfo) child.getTag();
                CellLayout.LayoutParams lp = (CellLayout.LayoutParams) child.getLayoutParams();
                items.add(new GridRefit.Item(info.id, 2 * lp.cellX + HalfGrid.x(lp.halfCell),
                        2 * lp.cellY + HalfGrid.y(lp.halfCell), 2 * lp.cellHSpan, 2 * lp.cellVSpan,
                        child instanceof LauncherAppWidgetHostView));
                views.put(info.id, child);
            }
            for (GridRefit.Move move : GridRefit.refit(items, 2 * page.getCountX(), 2 * page.getCountY())) {
                View view = views.get(move.id);
                if (view == null) {
                    continue;
                }
                ItemInfo info = (ItemInfo) view.getTag();
                CellLayout.LayoutParams lp = (CellLayout.LayoutParams) view.getLayoutParams();
                if (move.removed) {
                    Log.w(TAG, "Widgets no longer overlap: no room for " + info + " on page " + p + ", removed");
                    container.removeView(view);
                    LauncherModel.deleteItemFromDatabase(mLauncher, info);
                    if (info instanceof LauncherAppWidgetInfo) {
                        final LauncherAppWidgetInfo widgetInfo = (LauncherAppWidgetInfo) info;
                        mLauncher.removeAppWidget(widgetInfo);
                        final LauncherAppWidgetHost host = mLauncher.getAppWidgetHost();
                        new Thread("deleteAppWidgetId") {
                            @Override
                            public void run() {
                                if (host != null) {
                                    host.deleteAppWidgetId(widgetInfo.appWidgetId);
                                }
                                WidgetFrames.remove(mLauncher, widgetInfo.appWidgetId);
                            }
                        }.start();
                    }
                } else if (move.moved) {
                    Log.i(TAG, "Widgets no longer overlap: " + info + " moved from " + lp.cellX + "," + lp.cellY
                            + " to " + move.cellX + "," + move.cellY + " on page " + p);
                    lp.setCell(move.cellX / 2, move.cellY / 2, lp.cellHSpan, lp.cellVSpan);
                    lp.halfCell = info.halfCell = HalfGrid.flags(move.cellX, move.cellY);
                    if (view instanceof LauncherAppWidgetHostView) {
                        // the frame it had was for the place it has left
                        WidgetFrames.remove(mLauncher, ((LauncherAppWidgetHostView) view).getAppWidgetId());
                    }
                    LauncherModel.modifyItemInDatabase(mLauncher, info, info.container, info.screenId, lp.cellX,
                            lp.cellY, info.spanX, info.spanY);
                }
            }
            page.rebuildOccupied();
        }
    }

    /** A tap on empty space that no page took (PagedView): a candidate for the double tap (HomeGestures). */
    @Override
    protected void onUnhandledTap(MotionEvent ev) {
        super.onUnhandledTap(ev);
        if (mHomeGestures != null && ev.getActionMasked() == MotionEvent.ACTION_UP) {
            mHomeGestures.onEmptyTap(ev);
        }
    }

    /** The launcher this workspace belongs to (HomeGestures). */
    Launcher homeLauncher() {
        return mLauncher;
    }

    /** The settings, null before the workspace is made (HomeGestures). */
    SharedPreferences homePrefs() {
        return mPrefs;
    }

    /**
     * The view of the current page at a point of this view's coordinates (an icon, a folder, a widget), or null
     * for empty space (HomeGestures).
     */
    View itemAt(float x, float y) {
        if (getChildCount() == 0 || getCurrentPage() < 0 || getCurrentPage() >= getChildCount()
                || !(getChildAt(getCurrentPage()) instanceof CellLayout)) {
            return null;
        }
        CellLayout page = (CellLayout) getChildAt(getCurrentPage());
        ShortcutAndWidgetContainer items = page.getShortcutsAndWidgets();
        if (items == null) {
            return null;
        }
        float px = x + getScrollX() - page.getLeft() - items.getLeft();
        float py = y - page.getTop() - items.getTop();
        for (int i = items.getChildCount() - 1; i >= 0; i--) {
            View child = items.getChildAt(i);
            if (child.getVisibility() == View.VISIBLE && px >= child.getLeft() && px <= child.getRight()
                    && py >= child.getTop() && py <= child.getBottom()) {
                return child;
            }
        }
        return null;
    }

    private final int[] mHomeLocation = new int[2];

    /** Hosted panes normally get their own input. Also leave their placeholders alone. */
    boolean onPip(float rawX, float rawY) {
        getLocationOnScreen(mHomeLocation);
        View item = itemAt(rawX - mHomeLocation[0], rawY - mHomeLocation[1]);
        return item != null && getChildAt(getCurrentPage()) instanceof CellLayout page
                && page.isPipPlaceholder(item);
    }

    // Status bar swipe strip (StatusBarSwipeDetector): its touches run through this view's own
    // paging (handleExternalSwipe()), so the pages follow the finger as on the workspace itself.
    private boolean mExternalSwipeTracking = false;   // a strip gesture is in progress
    private boolean mExternalSwipeScrolling = false;  // ... and the paging has taken it over
    private float mExternalSwipeOffsetX;
    private float mExternalSwipeOffsetY;
    private final int[] mExternalSwipeLocation = new int[2];

    /**
     * Runs a touch event of the status bar swipe strip through the workspace's own paging, the way
     * ViewGroup delivers a touch that started on a page: onInterceptTouchEvent() decides when a
     * horizontal swipe begins (touch slop, swipe angle), then onTouchEvent() moves the pages with
     * the finger and snaps them with the fling velocity on release. Nothing inside the pages sees
     * these events, so no widget under the strip is tapped.
     *
     * The strip lies above the pages, in the status bar, and the paging ignores gestures that start
     * outside of it. The gesture is therefore anchored at the vertical middle of the workspace:
     * horizontally the finger position is taken 1:1, vertically only its relative movement, which
     * is all the swipe angle check needs.
     *
     * @param event an event of any window; only its raw (screen) position is used
     * @return false if the workspace cannot be paged now (all apps, overview, an open folder, the
     *         launcher not in front); the rest of that gesture is then ignored as well
     */
    public boolean handleExternalSwipe(MotionEvent event) {
        final int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            mExternalSwipeScrolling = false;
            mExternalSwipeTracking = canPageFromExternalSwipe();
            if (!mExternalSwipeTracking) {
                return false;
            }
            getLocationOnScreen(mExternalSwipeLocation);
            // From the event's window to this view; the same offset holds for every pointer.
            mExternalSwipeOffsetX = event.getRawX() - event.getX() - mExternalSwipeLocation[0];
            mExternalSwipeOffsetY = getHeight() / 2f - event.getY();
        } else if (!mExternalSwipeTracking) {
            return false;
        }

        final MotionEvent ev = MotionEvent.obtain(event);
        ev.offsetLocation(mExternalSwipeOffsetX, mExternalSwipeOffsetY);
        try {
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    if (onInterceptTouchEvent(ev)) {
                        // The pages are still settling from the previous swipe: caught, as a touch
                        // on the workspace catches them.
                        mExternalSwipeScrolling = true;
                        onExternalSwipeDownWhileSettling(ev);
                    }
                    break;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (mExternalSwipeScrolling) {
                        onTouchEvent(ev); // snaps the pages, with the fling velocity
                    } else {
                        // Not a page swipe: end it quietly. As ACTION_UP it would count as a tap on
                        // the wallpaper (onInterceptTouchEvent()).
                        ev.setAction(MotionEvent.ACTION_CANCEL);
                        onInterceptTouchEvent(ev);
                    }
                    mExternalSwipeTracking = false;
                    mExternalSwipeScrolling = false;
                    break;

                case MotionEvent.ACTION_MOVE:
                    if (mExternalSwipeScrolling) {
                        onTouchEvent(ev);
                    } else if (onInterceptTouchEvent(ev)) {
                        // A page swipe from here on: the workspace takes the gesture over, as when
                        // it intercepts a touch that started on a page.
                        mExternalSwipeScrolling = true;
                    }
                    break;

                default:
                    // Further fingers only matter once the pages are moving (active pointer changes).
                    if (mExternalSwipeScrolling) {
                        onTouchEvent(ev);
                    }
                    break;
            }
        } finally {
            ev.recycle();
        }
        return true;
    }

    /**
     * onTouchEvent() for the ACTION_DOWN that catches settling pages (it stops their animation),
     * without this view's own click and long click: a press on the strip must not open the
     * overview (Launcher.onLongClick()). Only ACTION_DOWN can start either of them.
     */
    private void onExternalSwipeDownWhileSettling(MotionEvent ev) {
        final boolean clickable = isClickable();
        final boolean longClickable = isLongClickable();
        setClickable(false);
        setLongClickable(false);
        try {
            onTouchEvent(ev);
        } finally {
            setClickable(clickable);
            setLongClickable(longClickable);
        }
    }

    /**
     * A gesture fed from a bar's window (or the status bar strip) that has not ended - the launcher left
     * in the middle of it - is ended here, so that the next touch on a bar does not count as its rest and
     * the pages are not left half way.
     */
    void endExternalSwipe(String reason) {
        if (!mExternalSwipeTracking) {
            return;
        }
        boolean paging = mExternalSwipeScrolling;
        long now = SystemClock.uptimeMillis();
        MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0);
        handleExternalSwipe(cancel);
        cancel.recycle();
        Log.d(TAG, "A swipe fed from a bar's window had not ended (" + reason + "), ended now"
                + (paging ? ": the pages settle" : ""));
    }

    /** The paging has taken the status bar strip's or the auto-hide bar's gesture over. */
    boolean isExternalSwipePaging() {
        return mExternalSwipeTracking && mExternalSwipeScrolling;
    }

    boolean canPageFromExternalSwipe() {
        return mEdgeHandleHostVisible // set while the launcher is in front
                && mLauncher != null
                && mLauncher.mState == Launcher.State.WORKSPACE
                && mState == State.NORMAL
                && !mIsSwitchingState
                && getOpenFolder() == null
                && isAttachedToWindow()
                && getWidth() > 0
                && getHeight() > 0;
    }

    /**
     * Re-inflates every widget after an orientation change.
     *
     * Upstream guards each view with LauncherAppWidgetHostView.isReinflateRequired(), which only
     * answers true when the orientation differs from the one the view was inflated in. That guard
     * is missing here, so this ran in full on EVERY onResume: removeAppWidget() + removeView() +
     * bindAppWidget() for all eight widgets, 150-450 ms of main thread each, landing right before
     * the PiP panes are built. It is also what emptied the host-view cache between resumes.
     *
     * A head unit does not rotate, so with the orientation check this becomes a no-op.
     */
    private int mLastReinflateOrientation = android.content.res.Configuration.ORIENTATION_UNDEFINED;

    protected void reinflateWidgetsIfNecessary() {
        final int orientation = getResources().getConfiguration().orientation;
        if (mLastReinflateOrientation == android.content.res.Configuration.ORIENTATION_UNDEFINED) {
            // First call after construction: the widgets were just inflated in this orientation.
            mLastReinflateOrientation = orientation;
            return;
        }
        if (orientation == mLastReinflateOrientation) {
            return;
        }
        Log.i(TAG, "reinflateWidgetsIfNecessary: orientation changed, re-inflating widgets");
        mLastReinflateOrientation = orientation;

        final int clCount = getChildCount();
        for (int i = 0; i < clCount; i++) {
            CellLayout cl = (CellLayout) getChildAt(i);
            ShortcutAndWidgetContainer swc = cl.getShortcutsAndWidgets();
            final int itemCount = swc.getChildCount();
            for (int j = 0; j < itemCount; j++) {
                View v = swc.getChildAt(j);
                if (v != null) {
                    if (v.getTag() instanceof LauncherAppWidgetInfo) {
                        LauncherAppWidgetInfo info = (LauncherAppWidgetInfo) v.getTag();
                        LauncherAppWidgetHostView lahv = (LauncherAppWidgetHostView) info.hostView;
                        if (lahv != null) {
                            mLauncher.removeAppWidget(info);
                            // Remove the current widget which is inflated with the wrong orientation
                            cl.removeView(lahv);
                            mLauncher.bindAppWidget(info);
                        }
                    }
                }
            }
        }
    }

    @Override
    protected void determineScrollingStart(MotionEvent ev) {
        if (!isFinishedSwitchingState()) return;
        if (TouchOwner.claimed()) return;   // the position slider of the music widget has this touch

        float deltaX = ev.getX() - mXDown;
        float absDeltaX = Math.abs(deltaX);
        float absDeltaY = Math.abs(ev.getY() - mYDown);

        if (Float.compare(absDeltaX, 0f) == 0) return;

        float slope = absDeltaY / absDeltaX;
        float theta = (float) Math.atan(slope);

        if (absDeltaX > mTouchSlop || absDeltaY > mTouchSlop) {
            cancelCurrentPageLongPress();
        }

        boolean passRightSwipesToCustomContent =
                (mTouchDownTime - mCustomContentShowTime) > CUSTOM_CONTENT_GESTURE_DELAY;

        boolean userLayout = mUserLayout.get();
        boolean swipeInIgnoreDirection;
        if (userLayout) {
            swipeInIgnoreDirection = isLayoutRtl() ? deltaX < 0 : deltaX > 0;
        } else {
            swipeInIgnoreDirection = true;
        }
        if (theta > MAX_SWIPE_ANGLE) {
            // Above MAX_SWIPE_ANGLE, we don't want to ever start scrolling the workspace
            return;
        } else if (theta > START_DAMPING_TOUCH_SLOP_ANGLE) {
            // Above START_DAMPING_TOUCH_SLOP_ANGLE and below MAX_SWIPE_ANGLE, we want to
            // increase the touch slop to make it harder to begin scrolling the workspace. This
            // results in vertically scrolling widgets to more easily. The higher the angle, the
            // more we increase touch slop.
            theta -= START_DAMPING_TOUCH_SLOP_ANGLE;
            float extraRatio = (float)
                    Math.sqrt((theta / (MAX_SWIPE_ANGLE - START_DAMPING_TOUCH_SLOP_ANGLE)));
            super.determineScrollingStart(ev, 1 + TOUCH_SLOP_DAMPING_FACTOR * extraRatio);
        } else {
            // Below START_DAMPING_TOUCH_SLOP_ANGLE, we don't do anything special
            super.determineScrollingStart(ev);
        }
        if (mTouchState == TOUCH_STATE_SCROLLING) {
            // A swipe that began inside a widget's resize frame moves the pages away from under the frame; one that
            // began beside it put the frame away at its finger down (ResizeFrameTouch)
            DragLayer frames = mLauncher != null ? mLauncher.getDragLayer() : null;
            if (frames != null) frames.clearResizeFrames("the pages move");
        }
    }

    /**
     * Moves the PiP panes in the ANIMATION phase of every frame the pages move in, with the
     * position the pages will have in the draw of that frame (PagedView.scrollXForThisFrame()).
     *
     * The panes used to follow only from the draw (computeScroll(), screenScrolled()), which is the
     * TRAVERSAL phase. updateViewLayout() called there schedules the pane window's pass for the
     * next frame, because Choreographer takes the callbacks of a phase at the start of the frame:
     * the pane window got its position a frame after the page was drawn, and WindowManager applies
     * it later still. At 120 Hz and a quick snap that is a visible gap, the pane trails the page.
     * Called in the ANIMATION phase, the pass of the pane window falls into the same frame as the
     * draw of the pages.
     *
     * The position is predicted, not read from mScroller.computeScrollOffset(): that would finish
     * the scroller in the last frame, the draw would skip its closing scrollTo(), and the page would
     * stop short of its place. The draws still push the position as before; for the same value the
     * equality filter in WindowUtil makes that a no-op, and a scroll the prediction does not cover
     * (a fling) goes through them as it did.
     *
     * On the Galaxy A55 the panes were already faster with the window animations off than with them
     * on, and still behind the pages; this is the part of the delay that remained.
     */
    private boolean mPaneFramePosted = false;

    // A previous activity can stay attached with its snap unfinished. WindowUtil and
    // CanbusService address the current launcher, so never feed them that old scroll.
    boolean ownsPaneScroll() {
        return mLauncher != null && mLauncher == Launcher.getLauncher() && mLauncher.getWorkspace() == this;
    }

    private final Choreographer.FrameCallback mPaneFrame = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long frameTimeNanos) {
            mPaneFramePosted = false;
            if (!ownsPaneScroll() || !isPageMoving() || !isAttachedToWindow()) {
                return; // the callback ends with the scroll
            }
            int scrollX = scrollXForThisFrame();
            // The stats first: before Android 14 each window's move is a relayout() the main
            // thread waits for in its pass, and these passes run in the order they were asked
            // for. Behind the panes' (a VirtualDisplay each) the stats missed the vsync the page
            // and the panes were shown in, on the 7862.
            CanbusService.onPagesFrame(scrollX);
            WindowUtil.updatePipPositionsForScroll(scrollX);
            postPaneFrame();
        }
    };

    private void postPaneFrame() {
        if (!mPaneFramePosted) {
            mPaneFramePosted = true;
            Choreographer.getInstance().postFrameCallback(mPaneFrame);
        }
    }

    protected void onPageBeginMoving() {
        if (mShortcutLayoutPending) requestLayout();
        super.onPageBeginMoving();
        Log.i(TAG, "onPageBeginMoving()");
        // Round 35: the item menu points at an item of the page that moves away
        if (mLauncher != null) mLauncher.closeItemMenu();
        if (mLauncher != null) mLauncher.endStatusPeek("workspace swipe");
        if (ownsPaneScroll()) {
            WindowUtil.onPagesBeginMoving();
            postPaneFrame();
            if (getChildCount() > 1) WindowUtil.removePinnedPip();
        }
        if (isHardwareAccelerated()) {
            updateChildrenLayersEnabled(false);
        } else {
            if (mNextPage != INVALID_PAGE) {
                // we're snapping to a particular screen
                enableChildrenCache(mCurrentPage, mNextPage);
            } else {
                // this is when user is actively dragging a particular screen, they might
                // swipe it either left or right (but we won't advance by more than one screen)
                enableChildrenCache(mCurrentPage - 1, mCurrentPage + 1);
            }
        }

        // Only show page outlines as we pan if we are on large screen
        if (LauncherAppState.getInstance().isScreenLarge()) {
            showOutlines();
        }

        // If we are not fading in adjacent screens, we still need to restore the alpha in case the
        // user scrolls while we are transitioning (should not affect dispatchDraw optimizations)
        if (!mWorkspaceFadeInAdjacentScreens) {
            for (int i = 0; i < getChildCount(); ++i) {
                ((CellLayout) getPageAt(i)).setShortcutAndWidgetAlpha(1f);
            }
        }

        // The collapsed button used to scroll away with its page; the handle steps aside instead.
        updateEdgeHandle("page moving");
    }

    protected void onPageEndMoving() {
        super.onPageEndMoving(); 
        if (ownsPaneScroll()) WindowUtil.onPagesSettled();
        if (mLauncher != null && mLauncher.mColdPip != null) mLauncher.mColdPip.request("page settled", false);
        /*Log.d(TAG, "onPageEndMoving: " + "isInOverviewMode() = " + String.valueOf(helpers.isInOverviewMode())
                                       + "; openedFromOverviewBoolean() = " + String.valueOf(helpers.openedFromOverviewBoolean())
                                       + "; getChildCount() = " + String.valueOf(getChildCount())
                                       + "; isDragging() = " + String.valueOf(mDragController.isDragging())
                                       + "; allAppsVisibility() = " + String.valueOf(helpers.allAppsVisibility(Launcher.mAppsCustomizeTabHost.getVisibility())));*/

        backPressed = false;

        mainHandler.postDelayed(()-> {
            if (mLauncher == null || mLauncher.mAppsCustomizeTabHost == null) {
                return;
            }
            if (ownsPaneScroll() && !isPageMoving() && !pipInitialized
                && !helpers.isInOverviewMode() 
                && !helpers.openedFromOverviewBoolean() 
                && getChildCount() > 1 
                && !mDragController.isDragging()
                && !helpers.allAppsVisibility(mLauncher.mAppsCustomizeTabHost.getVisibility())) {
                
                Log.d("onPageEndMoving", "openPinnedPip()");
                WindowUtil.openPinnedPip();
            }
            pipInitialized = false;
        }, 250);

        if (isHardwareAccelerated()) {
            updateChildrenLayersEnabled(false);
        } else {
            clearChildrenCache();
        }

        if (mDragController.isDragging()) {
            if (isSmall()) {
                // If we are in springloaded mode, then force an event to check if the current touch
                // is under a new page (to scroll to)
                mDragController.forceTouchMove();
            }
        } else {
            // If we are not mid-dragging, hide the page outlines if we are on a large screen
            if (LauncherAppState.getInstance().isScreenLarge()) {
                hideOutlines();
            }
        }

        if (mDelayedResizeRunnable != null) {
            mDelayedResizeRunnable.run();
            mDelayedResizeRunnable = null;
        }

        if (mDelayedSnapToPageRunnable != null) {
            mDelayedSnapToPageRunnable.run();
            mDelayedSnapToPageRunnable = null;
        }
        if (mStripScreensOnPageStopMoving) {
            triggerStripEmptyScreens("Workspace, onPageEndMoving()", false);
            mStripScreensOnPageStopMoving = false;
        }

        if (mLauncher != null) mLauncher.updateBarBackdrop();
        updateEdgeHandle("page settled");
    }

    @Override
    protected void onPageScrollPosition(int offset) {
        if (ownsPaneScroll()) WindowUtil.updatePipPositionsForScroll(offset);
    }

    private int mLastBarPage = INVALID_PAGE;

    @Override
    protected void notifyPageSwitchListener() {
        super.notifyPageSwitchListener();
        if (mLastBarPage != mCurrentPage) {
            // onPageBeginMoving already ended the old peek. A new edge swipe can
            // arrive on the final frame before the scroller commits mCurrentPage.
            if (mLastBarPage != INVALID_PAGE && mLauncher != null && !isPageMoving()) {
                mLauncher.endStatusPeek("page changed");
            }
            mLastBarPage = mCurrentPage;
        }
        Launcher.setScreen(mCurrentPage);

        if (hasCustomContent() && getNextPage() == 0 && !mCustomContentShowing) {
            mCustomContentShowing = true;
            if (mCustomContentCallbacks != null) {
                mCustomContentCallbacks.onShow();
                mCustomContentShowTime = System.currentTimeMillis();
                mLauncher.updateVoiceButtonProxyVisible(false);
            }
        } else if (hasCustomContent() && getNextPage() != 0 && mCustomContentShowing) {
            mCustomContentShowing = false;
            if (mCustomContentCallbacks != null) {
                mCustomContentCallbacks.onHide();
                mLauncher.resetQSBScroll();
                mLauncher.updateVoiceButtonProxyVisible(false);
            }
        }
        if (getPageIndicator() != null) {
            getPageIndicator().setContentDescription(getPageIndicatorDescription());
        }
    }

    protected CustomContentCallbacks getCustomContentCallbacks() {
        return mCustomContentCallbacks;
    }

    protected void setWallpaperDimension() {
        WallpaperPickerActivity.suggestWallpaperDimension(mLauncher.getResources(),
                mLauncher.getApplicationContext(), mLauncher.getWindowManager(), mWallpaperManager);
    }

    protected void snapToPage(int whichPage, Runnable r) {
        if (mDelayedSnapToPageRunnable != null) {
            mDelayedSnapToPageRunnable.run();
        }
        mDelayedSnapToPageRunnable = r;
        snapToPage(whichPage, SLOW_PAGE_SNAP_ANIMATION_DURATION);
    }

    protected void snapToScreenId(long screenId, Runnable r) {
        snapToPage(getPageIndexForScreenId(screenId), r);
    }

    class WallpaperOffsetInterpolator implements Choreographer.FrameCallback {
        float mFinalOffset = 0.0f;
        float mCurrentOffset = 0.5f; // to force an initial update
        boolean mWaitingForUpdate;
        Choreographer mChoreographer;
        Interpolator mInterpolator;
        boolean mAnimating;
        long mAnimationStartTime;
        float mAnimationStartOffset;
        private final int ANIMATION_DURATION = 250;
        // Don't use all the wallpaper for parallax until you have at least this many pages
        private final int MIN_PARALLAX_PAGE_SPAN = 3;
        int mNumScreens;

        public WallpaperOffsetInterpolator() {
            mChoreographer = Choreographer.getInstance();
            mInterpolator = new DecelerateInterpolator(1.5f);
        }

        @Override
        public void doFrame(long frameTimeNanos) {
            updateOffset(false);
        }

        private void updateOffset(boolean force) {
            if (mWaitingForUpdate || force) {
                mWaitingForUpdate = false;
                if (computeScrollOffset() && mWindowToken != null) {
                    try {
                        mWallpaperManager.setWallpaperOffsets(mWindowToken,
                                mWallpaperOffset.getCurrX(), 0.5f);
                        setWallpaperOffsetSteps();
                    } catch (IllegalArgumentException e) {
                        Log.e(TAG, "Error updating wallpaper offset: " + e);
                    }
                }
            }
        }

        public boolean computeScrollOffset() {
            final float oldOffset = mCurrentOffset;
            if (mAnimating) {
                long durationSinceAnimation = System.currentTimeMillis() - mAnimationStartTime;
                float t0 = durationSinceAnimation / (float) ANIMATION_DURATION;
                float t1 = mInterpolator.getInterpolation(t0);
                mCurrentOffset = mAnimationStartOffset +
                        (mFinalOffset - mAnimationStartOffset) * t1;
                mAnimating = durationSinceAnimation < ANIMATION_DURATION;
            } else {
                mCurrentOffset = mFinalOffset;
            }

            if (Math.abs(mCurrentOffset - mFinalOffset) > 0.0000001f) {
                scheduleUpdate();
            }
            if (Math.abs(oldOffset - mCurrentOffset) > 0.0000001f) {
                return true;
            }
            return false;
        }

        private float wallpaperOffsetForCurrentScroll() {
            if (getChildCount() <= 1) {
                return 0;
            }

            // Exclude the leftmost page
            int emptyExtraPages = numEmptyScreensToIgnore();
            int firstIndex = numCustomPages();
            // Exclude the last extra empty screen (if we have > MIN_PARALLAX_PAGE_SPAN pages)
            int lastIndex = getChildCount() - 1 - emptyExtraPages;
            if (isLayoutRtl()) {
                int temp = firstIndex;
                firstIndex = lastIndex;
                lastIndex = temp;
            }

            int firstPageScrollX = getScrollForPage(firstIndex);
            int scrollRange = getScrollForPage(lastIndex) - firstPageScrollX;
            if (scrollRange == 0) {
                return 0;
            } else {
                // TODO: do different behavior if it's  a live wallpaper?
                // Sometimes the left parameter of the pages is animated during a layout transition;
                // this parameter offsets it to keep the wallpaper from animating as well
                int offsetForLayoutTransitionAnimation = isLayoutRtl() ?
                        getPageAt(getChildCount() - 1).getLeft() - getFirstChildLeft() : 0;
                // Again, we adjust the wallpaper offset to be consistent between values of mLayoutScale
                int tempScrollX = getScrollX();
                if (/*mIsSupportCircular &&*/ tempScrollX < 0) {
                    tempScrollX = -tempScrollX;
                    tempScrollX *= (getChildCount() - 1);
                } else if (/*mIsSupportCircular &&*/ tempScrollX > scrollRange) {
                    tempScrollX = tempScrollX - scrollRange;
                    tempScrollX *= (getChildCount() - 1);
                }
                int adjustedScroll =
                        tempScrollX - firstPageScrollX - offsetForLayoutTransitionAnimation;
                float offset = Math.min(1, adjustedScroll / (float) scrollRange);
                offset = Math.max(0, offset);
                // Don't use up all the wallpaper parallax until you have at least
                // MIN_PARALLAX_PAGE_SPAN pages
                int numScrollingPages = getNumScreensExcludingEmptyAndCustom();
                int parallaxPageSpan = Math.max(MIN_PARALLAX_PAGE_SPAN, numScrollingPages - 1);
                // On RTL devices, push the wallpaper offset to the right if we don't have enough
                // pages (ie if numScrollingPages < MIN_PARALLAX_PAGE_SPAN)
                int padding = isLayoutRtl() ? parallaxPageSpan - numScrollingPages + 1 : 0;
                if(/*mIsSupportCircular &&*/ getScrollX() > scrollRange){
                    offset = 1 - offset;
                }
                return offset * (padding + numScrollingPages - 1) / parallaxPageSpan;
            }
        }

        private int numEmptyScreensToIgnore() {
            int numScrollingPages = getChildCount() - numCustomPages();
            if (numScrollingPages >= MIN_PARALLAX_PAGE_SPAN && hasExtraEmptyScreen()) {
                return 1;
            } else {
                return 0;
            }
        }

        private int getNumScreensExcludingEmptyAndCustom() {
            int numScrollingPages = getChildCount() - numEmptyScreensToIgnore() - numCustomPages();
            return numScrollingPages;
        }

        public void syncWithScroll() {
            float offset = wallpaperOffsetForCurrentScroll();
            mWallpaperOffset.setFinalX(offset);
            updateOffset(true);
        }

        public float getCurrX() {
            return mCurrentOffset;
        }

        public float getFinalX() {
            return mFinalOffset;
        }

        private void animateToFinal() {
            mAnimating = true;
            mAnimationStartOffset = mCurrentOffset;
            mAnimationStartTime = System.currentTimeMillis();
        }

        private void setWallpaperOffsetSteps() {
            // Set wallpaper offset steps (1 / (number of screens - 1))
            mWallpaperManager.setWallpaperOffsetSteps(1.0f / (getChildCount() - 1), 1.0f);
        }

        public void setFinalX(float x) {
            scheduleUpdate();
            mFinalOffset = Math.max(0f, Math.min(x, 1.0f));
            if (getNumScreensExcludingEmptyAndCustom() != mNumScreens) {
                if (mNumScreens > 0) {
                    // Don't animate if we're going from 0 screens
                    animateToFinal();
                }
                mNumScreens = getNumScreensExcludingEmptyAndCustom();
            }
        }

        private void scheduleUpdate() {
            if (!mWaitingForUpdate) {
                mChoreographer.postFrameCallback(this);
                mWaitingForUpdate = true;
            }
        }

        public void jumpToFinal() {
            mCurrentOffset = mFinalOffset;
        }
    }

    @Override
    public void computeScroll() {
        super.computeScroll();
        mWallpaperOffset.syncWithScroll();
        
        // Update PiP positions during fling animation
        onPageScrollPosition(mUnboundedScrollX);
    }

    void showOutlines() {
        if (!isSmall() && !mIsSwitchingState) {
            if (mChildrenOutlineFadeOutAnimation != null) mChildrenOutlineFadeOutAnimation.cancel();
            if (mChildrenOutlineFadeInAnimation != null) mChildrenOutlineFadeInAnimation.cancel();
            mChildrenOutlineFadeInAnimation = LauncherAnimUtils.ofFloat(this, "childrenOutlineAlpha", 1.0f);
            mChildrenOutlineFadeInAnimation.setDuration(CHILDREN_OUTLINE_FADE_IN_DURATION);
            mChildrenOutlineFadeInAnimation.start();
        }
    }

    void hideOutlines() {
        if (!isSmall() && !mIsSwitchingState) {
            if (mChildrenOutlineFadeInAnimation != null) mChildrenOutlineFadeInAnimation.cancel();
            if (mChildrenOutlineFadeOutAnimation != null) mChildrenOutlineFadeOutAnimation.cancel();
            mChildrenOutlineFadeOutAnimation = LauncherAnimUtils.ofFloat(this, "childrenOutlineAlpha", 0.0f);
            mChildrenOutlineFadeOutAnimation.setDuration(CHILDREN_OUTLINE_FADE_OUT_DURATION);
            mChildrenOutlineFadeOutAnimation.setStartDelay(CHILDREN_OUTLINE_FADE_OUT_DELAY);
            mChildrenOutlineFadeOutAnimation.start();
        }
    }

    public void showOutlinesTemporarily(boolean back) {
        if (!mIsPageMoving && !isTouchActive()) {
            backPressed = true;
            snapToPage(mCurrentPage);
        }
    }

    public void setChildrenOutlineAlpha(float alpha) {
        mChildrenOutlineAlpha = alpha;
        for (int i = 0; i < getChildCount(); i++) {
            CellLayout cl = (CellLayout) getChildAt(i);
            cl.setBackgroundAlpha(alpha);
        }
    }

    public float getChildrenOutlineAlpha() {
        return mChildrenOutlineAlpha;
    }

    void disableBackground() {
        mDrawBackground = false;
    }
    void enableBackground() {
        mDrawBackground = true;
    }

    private void animateBackgroundGradient(float finalAlpha, boolean animated) {
        if (mBackground == null) return;
        if (mBackgroundFadeInAnimation != null) {
            mBackgroundFadeInAnimation.cancel();
            mBackgroundFadeInAnimation = null;
        }
        if (mBackgroundFadeOutAnimation != null) {
            mBackgroundFadeOutAnimation.cancel();
            mBackgroundFadeOutAnimation = null;
        }
        float startAlpha = getBackgroundAlpha();
        if (finalAlpha != startAlpha) {
            if (animated) {
                mBackgroundFadeOutAnimation =
                        LauncherAnimUtils.ofFloat(this, startAlpha, finalAlpha);
                mBackgroundFadeOutAnimation.addUpdateListener(new AnimatorUpdateListener() {
                    public void onAnimationUpdate(ValueAnimator animation) {
                        setBackgroundAlpha(((Float) animation.getAnimatedValue()).floatValue());
                    }
                });
                mBackgroundFadeOutAnimation.setInterpolator(new DecelerateInterpolator(1.5f));
                mBackgroundFadeOutAnimation.setDuration(BACKGROUND_FADE_OUT_DURATION);
                mBackgroundFadeOutAnimation.start();
            } else {
                setBackgroundAlpha(finalAlpha);
            }
        }
    }

    public void setBackgroundAlpha(float alpha) {
        if (alpha != mBackgroundAlpha) {
            mBackgroundAlpha = alpha;
            invalidate();
        }
    }

    public float getBackgroundAlpha() {
        return mBackgroundAlpha;
    }

    float backgroundAlphaInterpolator(float r) {
        float pivotA = 0.1f;
        float pivotB = 0.4f;
        if (r < pivotA) {
            return 0;
        } else if (r > pivotB) {
            return 1.0f;
        } else {
            return (r - pivotA)/(pivotB - pivotA);
        }
    }

    private void updatePageAlphaValues(int screenCenter) {
        boolean isInOverscroll = (mOverScrollX < 0 || mOverScrollX > mMaxScrollX) && !circularEnabled();
        if (mWorkspaceFadeInAdjacentScreens &&
                mState == State.NORMAL &&
                !mIsSwitchingState &&
                !isInOverscroll) {
            for (int i = 0; i < getChildCount(); i++) {
                CellLayout child = (CellLayout) getChildAt(i);
                if (child != null) {
                    float scrollProgress = getScrollProgress(screenCenter, child, i);
                    float alpha = 1 - Math.abs(scrollProgress);
                    child.getShortcutsAndWidgets().setAlpha(alpha);
                    if (!mIsDragOccuring) {
                        child.setBackgroundAlphaMultiplier(
                                backgroundAlphaInterpolator(Math.abs(scrollProgress)));
                    } else {
                        child.setBackgroundAlphaMultiplier(1f);
                    }
                }
            }
        }
    }

    private void setChildrenBackgroundAlphaMultipliers(float a) {
        for (int i = 0; i < getChildCount(); i++) {
            CellLayout child = (CellLayout) getChildAt(i);
            child.setBackgroundAlphaMultiplier(a);
        }
    }

    public boolean hasCustomContent() {
        return (mScreenOrder.size() > 0 && mScreenOrder.get(0) == CUSTOM_CONTENT_SCREEN_ID);
    }

    public boolean hasMyCustomContent() {
        return this.mScreenOrder.size() > LauncherApplication.sApp.getResources().getInteger(R.integer.apps_customepage_count) + (-1) && this.mScreenOrder.get(0).longValue() == CUSTOM_CONTENT_SCREEN_ID1;
    }

    public int numCustomPages() {
        return hasCustomContent() ? 1 : 0;
    }

    public boolean isOnOrMovingToCustomContent() {
        return hasCustomContent() && getNextPage() == 0;
    }

    private void updateStateForCustomContent(int screenCenter) {
        float translationX = 0;
        float progress = 0;
        if (hasCustomContent()) {
            int index = mScreenOrder.indexOf(CUSTOM_CONTENT_SCREEN_ID);

            int scrollDelta = getScrollX() - getScrollForPage(index) -
                    getLayoutTransitionOffsetForPage(index);
            float scrollRange = getScrollForPage(index + 1) - getScrollForPage(index);
            translationX = scrollRange - scrollDelta;
            progress = (scrollRange - scrollDelta) / scrollRange;

            if (isLayoutRtl()) {
                translationX = Math.min(0, translationX);
            } else {
                translationX = Math.max(0, translationX);
            }
            progress = Math.max(0, progress);
        }

        if (Float.compare(progress, mLastCustomContentScrollProgress) == 0) return;

        CellLayout cc = mWorkspaceScreens.get(CUSTOM_CONTENT_SCREEN_ID);
        if (progress > 0 && cc.getVisibility() != VISIBLE && !isSmall()) {
            cc.setVisibility(VISIBLE);
        }

        mLastCustomContentScrollProgress = progress;

        setBackgroundAlpha(progress * 0.8f);

        if (mLauncher.getHotseat() != null) {
            mLauncher.getHotseat().setTranslationX(translationX);
        }

        if (getPageIndicator() != null) {
            getPageIndicator().setTranslationX(translationX);
        }

        if (mCustomContentCallbacks != null) {
            mCustomContentCallbacks.onScrollProgressChanged(progress);
        }
    }

    @Override
    protected OnClickListener getPageIndicatorClickListener() {
        AccessibilityManager am = (AccessibilityManager)
                getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (!am.isTouchExplorationEnabled()) {
            return null;
        }
        OnClickListener listener = new OnClickListener() {
            @Override
            public void onClick(View arg0) {
                enterOverviewMode();
            }
        };
        return listener;
    }

    @Override
    protected void screenScrolled(int screenCenter) {
        final boolean isRtl = isLayoutRtl();
        super.screenScrolled(screenCenter);

        updatePageAlphaValues(screenCenter);
        updateStateForCustomContent(screenCenter);
        enableHwLayersOnVisiblePages();

        // Update PiP positions based on scroll
        onPageScrollPosition(mUnboundedScrollX);
        if (mState == State.NORMAL && mVerticalWindow != null) {
            // The vertical bar takes the corner or gives it back as the first page's horizontal bar moves
            updateVerticalCorner(true, "pages moving");
        }

        boolean shouldOverScroll = !circularEnabled() && ((mOverScrollX < 0 && (!hasCustomContent() || isLayoutRtl())) ||
                (mOverScrollX > mMaxScrollX && (!hasCustomContent() || !isLayoutRtl())));

        if (shouldOverScroll) {
            int index = 0;
            float pivotX = 0f;
            final float leftBiasedPivot = 0.25f;
            final float rightBiasedPivot = 0.75f;
            final int lowerIndex = 0;
            final int upperIndex = getChildCount() - 1;

            final boolean isLeftPage = mOverScrollX < 0;
            index = (!isRtl && isLeftPage) || (isRtl && !isLeftPage) ? lowerIndex : upperIndex;
            pivotX = isLeftPage ? rightBiasedPivot : leftBiasedPivot;

            CellLayout cl = (CellLayout) getChildAt(index);
            if (cl != null) {
                float scrollProgress = getScrollProgress(screenCenter, cl, index);
                cl.setOverScrollAmount(Math.abs(scrollProgress), isLeftPage);
                float rotation = -WORKSPACE_OVERSCROLL_ROTATION * scrollProgress;
                cl.setRotationY(rotation);

                if (!mOverscrollTransformsSet || Float.compare(mLastOverscrollPivotX, pivotX) != 0) {
                    mOverscrollTransformsSet = true;
                    mLastOverscrollPivotX = pivotX;
                    cl.setCameraDistance(mDensity * mCameraDistance);
                    cl.setPivotX(cl.getMeasuredWidth() * pivotX);
                    cl.setPivotY(cl.getMeasuredHeight() * 0.5f);
                    cl.setOverscrollTransformsDirty(true);
                }
            } else {
                Log.w(TAG, "--Workspace.screenScrolled() cellLayout is null, index = " + index);
            }
        } else {
            if (mOverscrollTransformsSet) {
                mOverscrollTransformsSet = false;
                CellLayout firstLayout = (CellLayout) getChildAt(0);
                CellLayout lastLayout = getChildCount() > 0 ? (CellLayout) getChildAt(getChildCount() - 1) : null;
                if (firstLayout != null) {
                    firstLayout.resetOverscrollTransforms();
                }
                if (lastLayout != null) {
                    lastLayout.resetOverscrollTransforms();
                }
            }
        }
    }

    @Override
    protected void overScroll(float amount) {
        acceleratedOverScroll(amount);
    }

    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mWindowToken = getWindowToken();
        computeScroll();
        // A relaunch that keeps its window attaches the views inside setContentView(), before setup() gives the drag
        // controller (A55, 2026-11-27): setup() hands it the token then
        if (mDragController != null) {
            mDragController.setWindowToken(mWindowToken);
        }
    }

    protected void onDetachedFromWindow() {
        if (mShortcutLayoutPending) requestLayout();
        mHomeGestures.cancel();
        if (mPaneFramePosted) {
            Choreographer.getInstance().removeFrameCallback(mPaneFrame);
            mPaneFramePosted = false;
        }
        super.onDetachedFromWindow();
        mWindowToken = null;
    }

    protected void onResume() {
        if (getPageIndicator() != null) {
            // In case accessibility state has changed, we need to perform this on every
            // attach to window
            OnClickListener listener = getPageIndicatorClickListener();
            if (listener != null) {
                getPageIndicator().setOnClickListener(listener);
            }
        }
        AccessibilityManager am = (AccessibilityManager)
                getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        sAccessibilityEnabled = am.isEnabled();

        setEdgeHandleHostVisible(true);
    }

    private boolean reuseHiddenMeasures;
    private int reusedMeasures;

    // A bar can request a new workspace pass halfway through a cold bind. Always
    // lay out the pages in order, even when a hidden grid kept its measurements.
    @Override
    protected void measurePage(View page, int widthSpec, int heightSpec) {
        if (reuseHiddenMeasures && page != getChildAt(mCurrentPage)
                && page instanceof CellLayout grid && grid.canReuseGridMeasure(widthSpec, heightSpec)) {
            if (BuildConfig.DEBUG) reusedMeasures++;
            return;
        }
        super.measurePage(page, widthSpec, heightSpec);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        long started = StartupTiming.duringShortcuts(mLauncher);
        StartupTiming.Layout profile = mLauncher == null ? null : mLauncher.startupLayout;
        long begin = profile == null ? 0 : SystemClock.uptimeMillis();
        long cpu = profile == null ? 0 : StartupTiming.cpuMillis();
        mMeasuredPendingShortcuts = mShortcutLayoutPending;
        reuseHiddenMeasures = mLauncher != null && mLauncher.bindingStartupShortcuts()
                && !mFirstLayout && isAttachedToWindow() && isLaidOut()
                && mTouchState == TOUCH_STATE_REST && !isPageMoving() && !isSmall()
                && !mIsSwitchingState && getCurrentPage() == getNextPage();
        if (BuildConfig.DEBUG) reusedMeasures = 0;
        try {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        } finally {
            reuseHiddenMeasures = false;
        }
        if (started >= 0) StartupTiming.reportDuringShortcuts("Home.measure", started, reusedMeasures);
        if (profile != null) {
            if (profile.firstExpiry >= 0 && profile.expiryToMeasureMs < 0) {
                profile.expiryToMeasureMs = begin - profile.firstExpiry;
            }
            profile.measures++;
            profile.measureMs += SystemClock.uptimeMillis() - begin;
            profile.traversalCpu += StartupTiming.cpuMillis() - cpu;
        }
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        long started = StartupTiming.duringShortcuts(mLauncher);
        StartupTiming.Layout profile = mLauncher == null ? null : mLauncher.startupLayout;
        long begin = profile == null ? 0 : SystemClock.uptimeMillis();
        long cpu = profile == null ? 0 : StartupTiming.cpuMillis();
        if (mFirstLayout && mCurrentPage >= 0 && mCurrentPage < getChildCount()) {
            mWallpaperOffset.syncWithScroll();
            mWallpaperOffset.jumpToFinal();
        }
        super.onLayout(changed, left, top, right, bottom);
        // A parent (e.g. the bar) may have already measured AND laid out this
        // batch. Cancel only its redundant timer, never a child's layout request.
        if (mShortcutLayoutPending && mMeasuredPendingShortcuts && !mInHiddenBatch
                && !isPageMoving() && !mIsSwitchingState && !isSmall() && allPagesLaidOut()) {
            mShortcutLayoutPending = false;
            removeCallbacks(mShortcutLayout);
            if (profile != null) profile.absorbed++;
        }
        if (profile != null) {
            profile.layouts++;
            profile.layoutMs += SystemClock.uptimeMillis() - begin;
            profile.traversalCpu += StartupTiming.cpuMillis() - cpu;
        }
        StartupTiming.reportDuringShortcuts("Home.layout", started);
    }

    private boolean allPagesLaidOut() {
        for (int i = 0; i < getChildCount(); i++) {
            View page = getChildAt(i);
            if (!page.isLaidOut() || page.isLayoutRequested()) return false;
            if (page instanceof CellLayout grid && grid.getShortcutsAndWidgets().isLayoutRequested()) return false;
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        // Draw the background gradient if necessary
        if (mBackground != null && mBackgroundAlpha > 0.0f && mDrawBackground) {
            int alpha = (int) (mBackgroundAlpha * 255);
            mBackground.setAlpha(alpha);
            mBackground.setBounds(getScrollX(), 0, getScrollX() + getMeasuredWidth(),
                    getMeasuredHeight());
            mBackground.draw(canvas);
        }

        super.onDraw(canvas);

        // Call back to LauncherModel to finish binding after the first draw
        post(mBindPages);
    }

    boolean isDrawingBackgroundGradient() {
        return (mBackground != null && mBackgroundAlpha > 0.0f && mDrawBackground);
    }

    @Override
    protected boolean onRequestFocusInDescendants(int direction, Rect previouslyFocusedRect) {
        if (!mLauncher.isAllAppsVisible()) {
            final Folder openFolder = getOpenFolder();
            if (openFolder != null) {
                return openFolder.requestFocus(direction, previouslyFocusedRect);
            } else {
                return super.onRequestFocusInDescendants(direction, previouslyFocusedRect);
            }
        }
        return false;
    }

    @Override
    public int getDescendantFocusability() {
        if (isSmall()) {
            return ViewGroup.FOCUS_BLOCK_DESCENDANTS;
        }
        return super.getDescendantFocusability();
    }

    @Override
    public void addFocusables(ArrayList<View> views, int direction, int focusableMode) {
        if (!mLauncher.isAllAppsVisible()) {
            final Folder openFolder = getOpenFolder();
            if (openFolder != null) {
                openFolder.addFocusables(views, direction);
            } else {
                super.addFocusables(views, direction, focusableMode);
            }
        }
    }

    public boolean isSmall() {
        return mState == State.SMALL || mState == State.SPRING_LOADED || mState == State.OVERVIEW;
    }

    void enableChildrenCache(int fromPage, int toPage) {
        if (fromPage > toPage) {
            final int temp = fromPage;
            fromPage = toPage;
            toPage = temp;
        }

        final int screenCount = getChildCount();

        fromPage = Math.max(fromPage, 0);
        toPage = Math.min(toPage, screenCount - 1);

        for (int i = fromPage; i <= toPage; i++) {
            final CellLayout layout = (CellLayout) getChildAt(i);
            layout.setChildrenDrawnWithCacheEnabled(true);
            layout.setChildrenDrawingCacheEnabled(true);
        }
    }

    void clearChildrenCache() {
        final int screenCount = getChildCount();
        for (int i = 0; i < screenCount; i++) {
            final CellLayout layout = (CellLayout) getChildAt(i);
            layout.setChildrenDrawnWithCacheEnabled(false);
            // In software mode, we don't want the items to continue to be drawn into bitmaps
            if (!isHardwareAccelerated()) {
                layout.setChildrenDrawingCacheEnabled(false);
            }
        }
    }

    private void updateChildrenLayersEnabled(boolean force) {
        boolean small = mState == State.SMALL || mState == State.OVERVIEW || mIsSwitchingState;
        boolean enableChildrenLayers = force || small || mAnimatingViewIntoPlace || isPageMoving();

        if (enableChildrenLayers != mChildrenLayersEnabled) {
            mChildrenLayersEnabled = enableChildrenLayers;
            if (mChildrenLayersEnabled) {
                enableHwLayersOnVisiblePages();
            } else {
                for (int i = 0; i < getPageCount(); i++) {
                    final CellLayout cl = (CellLayout) getChildAt(i);
                    cl.enableHardwareLayer(false);
                }
            }
        }
    }

    private void enableHwLayersOnVisiblePages() {
        if (mChildrenLayersEnabled) {
            final int screenCount = getChildCount();
            getVisiblePages(mTempVisiblePagesRange);
            int leftScreen = mTempVisiblePagesRange[0];
            int rightScreen = mTempVisiblePagesRange[1];
            if (leftScreen == rightScreen) {
                // make sure we're caching at least two pages always
                if (rightScreen < screenCount - 1) {
                    rightScreen++;
                } else if (leftScreen > 0) {
                    leftScreen--;
                }
            }

            final CellLayout customScreen = mWorkspaceScreens.get(CUSTOM_CONTENT_SCREEN_ID);
            for (int i = 0; i < screenCount; i++) {
                final CellLayout layout = (CellLayout) getPageAt(i);

                // enable layers between left and right screen inclusive, except for the
                // customScreen, which may animate its content during transitions.
                boolean enableLayer = layout != customScreen &&
                        leftScreen <= i && i <= rightScreen && shouldDrawChild(layout);
                layout.enableHardwareLayer(enableLayer);
            }
        }
    }

    public void buildPageHardwareLayers() {
        // force layers to be enabled just for the call to buildLayer
        updateChildrenLayersEnabled(true);
        if (getWindowToken() != null) {
            final int childCount = getChildCount();
            for (int i = 0; i < childCount; i++) {
                CellLayout cl = (CellLayout) getChildAt(i);
                cl.buildHardwareLayer();
            }
        }
        updateChildrenLayersEnabled(false);
    }

    protected void onWallpaperTap(MotionEvent ev) {
        final int[] position = mTempCell;
        getLocationOnScreen(position);

        int pointerIndex = ev.getActionIndex();
        position[0] += (int) ev.getX(pointerIndex);
        position[1] += (int) ev.getY(pointerIndex);

        mWallpaperManager.sendWallpaperCommand(getWindowToken(),
                ev.getAction() == MotionEvent.ACTION_UP
                        ? WallpaperManager.COMMAND_TAP : WallpaperManager.COMMAND_SECONDARY_TAP,
                position[0], position[1], 0, null);
    }

    /*
     * This interpolator emulates the rate at which the perceived scale of an object changes
     * as its distance from a camera increases. When this interpolator is applied to a scale
     * animation on a view, it evokes the sense that the object is shrinking due to moving away
     * from the camera.
     */
    static class ZInterpolator implements TimeInterpolator {
        private float focalLength;

        public ZInterpolator(float foc) {
            focalLength = foc;
        }

        public float getInterpolation(float input) {
            return (1.0f - focalLength / (focalLength + input)) /
                (1.0f - focalLength / (focalLength + 1.0f));
        }
    }

    /*
     * The exact reverse of ZInterpolator.
     */
    static class InverseZInterpolator implements TimeInterpolator {
        private ZInterpolator zInterpolator;
        public InverseZInterpolator(float foc) {
            zInterpolator = new ZInterpolator(foc);
        }
        public float getInterpolation(float input) {
            return 1 - zInterpolator.getInterpolation(1 - input);
        }
    }

    /*
     * ZInterpolator compounded with an ease-out.
     */
    static class ZoomOutInterpolator implements TimeInterpolator {
        private final DecelerateInterpolator decelerate = new DecelerateInterpolator(0.75f);
        private final ZInterpolator zInterpolator = new ZInterpolator(0.13f);

        public float getInterpolation(float input) {
            return decelerate.getInterpolation(zInterpolator.getInterpolation(input));
        }
    }

    /*
     * InvereZInterpolator compounded with an ease-out.
     */
    static class ZoomInInterpolator implements TimeInterpolator {
        private final InverseZInterpolator inverseZInterpolator = new InverseZInterpolator(0.35f);
        private final DecelerateInterpolator decelerate = new DecelerateInterpolator(3.0f);

        public float getInterpolation(float input) {
            return decelerate.getInterpolation(inverseZInterpolator.getInterpolation(input));
        }
    }

    private final ZoomInInterpolator mZoomInInterpolator = new ZoomInInterpolator();

    /*
    *
    * We call these methods (onDragStartedWithItemSpans/onDragStartedWithSize) whenever we
    * start a drag in Launcher, regardless of whether the drag has ever entered the Workspace
    *
    * These methods mark the appropriate pages as accepting drops (which alters their visual
    * appearance).
    *
    */
    public void onDragStartedWithItem(View v) {
        final Canvas canvas = new Canvas();

        // The outline is used to visualize where the item will land if dropped
        mDragOutline = createDragOutline(v, canvas, DRAG_BITMAP_PADDING, 1.0f);
    }

    public void onDragStartedWithItem(PendingAddItemInfo info, Bitmap b, boolean clipAlpha) {
        final Canvas canvas = new Canvas();

        int[] size = estimateItemSize(info.spanX, info.spanY, false);

        // The outline is used to visualize where the item will land if dropped
        mDragOutline = createDragOutline(b, canvas, DRAG_BITMAP_PADDING, size[0],
                size[1], clipAlpha);
    }

    public void exitWidgetResizeMode() {
        DragLayer dragLayer = mLauncher.getDragLayer();
        dragLayer.clearAllResizeFrames();
    }

    private void initAnimationArrays() {
        final int childCount = getChildCount();
        int mLastChildCount = -1;
        if (mLastChildCount == childCount) return;

        mOldBackgroundAlphas = new float[childCount];
        mOldAlphas = new float[childCount];
        mNewBackgroundAlphas = new float[childCount];
        mNewAlphas = new float[childCount];
    }

    Animator getChangeStateAnimation(final State state, boolean animated) {
        return getChangeStateAnimation(state, animated, 0, -1);
    }

    /**
     * The pages that can be moved in the overview: the user page, which holds the horizontal bar and
     * has no row in the screens table, stays first.
     */
    @Override
    protected void getReorderablePages(int[] range) {
        super.getReorderablePages(range);
        if (hasMyCustomContent()) {
            range[0] = Math.min(Math.max(range[0], 1), Math.max(0, getChildCount() - 1));
        }
    }

    @Override
    protected void getOverviewModePages(int[] range) {
        int start = numCustomPages();
        int end = getChildCount() - 1;

        range[0] = Math.max(0, Math.min(start, getChildCount() - 1));
        range[1] = Math.max(0,  end);
     }

    protected void onStartReordering() {
        super.onStartReordering();
        showOutlines();
        // Reordering handles its own animations, disable the automatic ones.
        disableLayoutTransitions();
    }

    protected void onEndReordering() {
        super.onEndReordering();

        hideOutlines();
        // Page numbers (from 1) = indexes in these lists + 1, the user page first.
        ArrayList<Long> oldPages = new ArrayList<>();
        oldPages.add(WorkspaceScreenPlan.USER_PAGE_ID);
        oldPages.addAll(getRealScreenOrder());

        int count = getChildCount();
        if (count > 0 && hasMyCustomContent() && mWorkspaceScreens.get(CUSTOM_CONTENT_SCREEN_ID1) != null
                && getChildAt(0) != mWorkspaceScreens.get(CUSTOM_CONTENT_SCREEN_ID1)) {
            // Not possible through getReorderablePages(); the first page is the user page anyway.
            Log.e(TAG, "Screens reordered with the user page away from the first place: putting it back");
            CellLayout userPage = mWorkspaceScreens.get(CUSTOM_CONTENT_SCREEN_ID1);
            removeView(userPage);
            addView(userPage, 0);
        }
        mScreenOrder.clear();
        for (int i = 0; i < count; i++) {
            CellLayout cl = ((CellLayout) getChildAt(i));
            Long id = null;
            for (Map.Entry<Long, CellLayout> entry : mWorkspaceScreens.entrySet()) {
                if (entry.getValue() == cl) {
                    id = entry.getKey();
                    break;
                }
            }
            mScreenOrder.add(id != null ? id : getIdForScreen(cl));
        }
        ArrayList<Long> newPages = new ArrayList<>();
        newPages.add(WorkspaceScreenPlan.USER_PAGE_ID);
        newPages.addAll(getRealScreenOrder());

        // The elements, the start page and the pinned PiP go with their screens.
        SharedPreferences prefs = HomePrefs.of(getContext());
        LinkedHashMap<String, Integer> refs = new LinkedHashMap<>();
        for (Map.Entry<CustomElement, Integer> entry : CustomElementPrefs.requestedPages(prefs).entrySet()) {
            refs.put(entry.getKey().screenKey, entry.getValue());
        }
        refs.putAll(CustomElementPrefs.pageRefs(prefs));
        List<WorkspaceScreenPlan.PrefChange> changes =
                WorkspaceScreenPlan.remapAfterReorder(oldPages, newPages, refs);
        CustomElementPrefs.apply(prefs, changes);
        Log.i(TAG, "Screens reordered: order=" + getRealScreenOrder() + " prefs=" + changes);

        if (prefs.getBoolean(Keys.USER_LAYOUT, false)) {
            mLauncher.getModel().updateWorkspaceScreenOrder(mLauncher, mScreenOrder);
        }

        // Re-enable auto layout transitions for page deletion.
        enableLayoutTransitions();
    }

    public boolean isInOverviewMode() {
        return mState == State.OVERVIEW;
    }

    public boolean enterOverviewMode() {
        if (mLauncher != null) mLauncher.endStatusPeek("overview change");
        // Do not allow to enter if widget has been long clicked
        if (helpers.isWidgetClickedBool()) return false;
        // Round 35: the item menu belongs to the normal home screen
        if (mLauncher != null) mLauncher.closeItemMenu();
        // Refused while the pages are held, before anything says the overview is open. Pages
        // caught again while they snap take the down themselves (TOUCH_STATE_SCROLLING), so the
        // Workspace's own long press is armed, and holding them fires it. This check used to come
        // after the flag and OVERVIEW_MODE_OPEN: the overview never opened, yet isInOverviewMode()
        // stayed true until something else cleared it (the app drawer, a new resume), so
        // onPageEndMoving() no longer opened the pinned PiP and CanbusService kept the stats
        // window removed (log 28-10-2026 00:57).
        if (mTouchState != TOUCH_STATE_REST) {
            return false;
        }

        helpers.setInOverviewMode(true);
        helpers.setListOpen(false);
        mPrefs = HomePrefs.of(getContext());
        boolean userLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        boolean userStats = mPrefs.getBoolean(Keys.USER_STATS, false);
        if (userLayout && userStats)  { 
            helpers.setForegroundAppOpened(false);
            helpers.setInAllApps(false);
            helpers.setInWidgets(false);
            helpers.setInRecent(false);
            Intent intentOverviewMode = new Intent(Keys.OVERVIEW_MODE_OPEN);
            SysCalls.sendBroadcast(LauncherApplication.sApp, intentOverviewMode);
        }
        if (!LauncherApplication.sApp.getResources().getBoolean(R.bool.wallpaper_show)) {
            return true;
        }
        WindowUtil.removePip();
        exitWidgetResizeMode();
        enableOverviewMode(true, -1, true);
        return true;
    }

    public void exitOverviewMode(boolean animated) {
        exitOverviewMode(-1, animated);
    }

    public void exitOverviewMode(int snapPage, boolean animated) {
        if (mLauncher != null) mLauncher.endStatusPeek("overview change");
        helpers.setInOverviewMode(false);
        helpers.setListOpen(false);
        mPrefs = HomePrefs.of(getContext());
        boolean userLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        boolean userStats = mPrefs.getBoolean(Keys.USER_STATS, false);
        if (userLayout && userStats)  {        
            helpers.setForegroundAppOpened(false);
            helpers.setInAllApps(false);
            helpers.setInWidgets(false);
            helpers.setInRecent(false);
            Intent intentOverviewMode = new Intent(Keys.OVERVIEW_MODE_CLOSE);
            SysCalls.sendBroadcast(LauncherApplication.sApp, intentOverviewMode);
        }

        mainHandler.postDelayed(()-> {
            Log.d("exitOverviewMode", "startMapPip");
            WindowUtil.startMapPip(false);
        }, 250);

        enableOverviewMode(false, snapPage, animated);
    } 

    private void enableOverviewMode(boolean enable, int snapPage, boolean animated) {
        State finalState = Workspace.State.OVERVIEW;
        if (!enable) {
            finalState = Workspace.State.NORMAL;
        }

        if (mWorkspaceAnim != null) {
            mWorkspaceAnim.setDuration(0);
            mWorkspaceAnim.cancel();
            mWorkspaceAnim = null;
        }

        mWorkspaceAnim = getChangeStateAnimation(finalState, animated, 0, snapPage);
        if (mWorkspaceAnim != null) {
            onTransitionPrepare();
            mWorkspaceAnim.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator arg0) {
                    onTransitionEnd();
                    mWorkspaceAnim = null;
                }

                @Override
                public void onAnimationCancel(Animator animation) {
                    mWorkspaceAnim = null;
                }
            });
            mWorkspaceAnim.start();
        }
    }

    int getOverviewModeTranslationY() {
        int childHeight = getNormalChildHeight();
        int viewPortHeight = getViewportHeight();
        int scaledChildHeight = (int) (mOverviewModeShrinkFactor * childHeight);

        int offset = (viewPortHeight - scaledChildHeight) / 2;
        int offsetDelta = mOverviewModePageOffset - offset + mInsets.top;

        return offsetDelta;
    }

    boolean shouldVoiceButtonProxyBeVisible() {
        if (isOnOrMovingToCustomContent()) {
            return false;
        }
        if (mState != State.NORMAL) {
            return false;
        }
        return true;
    }

    public void updateInteractionForState() {
        if (mState != State.NORMAL) {
            mLauncher.onInteractionBegin();
        } else {
            mLauncher.onInteractionEnd();
        }
    }

    private void setState(State state) {
        mState = state;
        updateInteractionForState();
        updateAccessibilityFlags();
        updateEdgeHandle("workspace state " + state);
        if (state == State.NORMAL) {
            // A change without an animation sets the pages' size after this; the bars' windows wait for full size
            // (persistentBarFree()), and an animated change brings them back at its end (onTransitionEnd())
            post(() -> updatePersistentBar("workspace state NORMAL, after the change"));
        }
    }

    private void updateAccessibilityFlags() {
        int accessible = mState == State.NORMAL ?
                View.IMPORTANT_FOR_ACCESSIBILITY_YES :
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS;
        setImportantForAccessibility(accessible);
    }

    Animator getChangeStateAnimation(final State state, boolean animated, int delay, int snapPage) {
        if (mState == state) {
            return null;
        }

        // Initialize animation arrays for the first time if necessary
        initAnimationArrays();

        AnimatorSet anim = animated ? LauncherAnimUtils.createAnimatorSet() : null;

        final State oldState = mState;
        final boolean oldStateIsNormal = (oldState == State.NORMAL);
        final boolean oldStateIsSpringLoaded = (oldState == State.SPRING_LOADED);
        final boolean oldStateIsSmall = (oldState == State.SMALL);
        final boolean oldStateIsOverview = (oldState == State.OVERVIEW);
        setState(state);
        final boolean stateIsNormal = (state == State.NORMAL);
        final boolean stateIsSpringLoaded = (state == State.SPRING_LOADED);
        final boolean stateIsSmall = (state == State.SMALL);
        final boolean stateIsOverview = (state == State.OVERVIEW);
        float finalBackgroundAlpha = (stateIsSpringLoaded || stateIsOverview) ? 1.0f : 0f;
        float finalHotseatAndPageIndicatorAlpha = (stateIsOverview || stateIsSmall) ? 0f : 1f;
        float finalOverviewPanelAlpha = stateIsOverview ? 1f : 0f;
        float finalSearchBarAlpha = !stateIsNormal ? 0f : 1f;
        float finalWorkspaceTranslationY = stateIsOverview ? getOverviewModeTranslationY() : 0;

        boolean workspaceToAllApps = (oldStateIsNormal && stateIsSmall);
        boolean allAppsToWorkspace = (oldStateIsSmall && stateIsNormal);
        boolean workspaceToOverview = (oldStateIsNormal && stateIsOverview);
        boolean overviewToWorkspace = (oldStateIsOverview && stateIsNormal);

        mNewScale = 1.0f;

        if (oldStateIsOverview) {
            disableFreeScroll(snapPage);
        } else if (stateIsOverview) {
            enableFreeScroll();
        }

        if (state != State.NORMAL) {
            if (stateIsSpringLoaded) {
                mNewScale = mSpringLoadedShrinkFactor;
            } else if (stateIsOverview) {
                mNewScale = mOverviewModeShrinkFactor;
            } else if (stateIsSmall){
                mNewScale = mOverviewModeShrinkFactor - 0.3f;
            }
            if (workspaceToAllApps) {
                updateChildrenLayersEnabled(false);
            }
        }

        final int duration;
        if (workspaceToAllApps) {
            duration = getResources().getInteger(R.integer.config_workspaceUnshrinkTime);
        } else if (workspaceToOverview || overviewToWorkspace) {
            duration = getResources().getInteger(R.integer.config_overviewTransitionTime);
        } else {
            duration = getResources().getInteger(R.integer.config_appsCustomizeWorkspaceShrinkTime);
        }

        for (int i = 0; i < getChildCount(); i++) {
            final CellLayout cl = (CellLayout) getChildAt(i);
            boolean isCurrentPage = (i == getNextPage());
            float initialAlpha = cl.getShortcutsAndWidgets().getAlpha();
            float finalAlpha = stateIsSmall ? 0f : 1f;

            // If we are animating to/from the small state, then hide the side pages and fade the
            // current page in
            if (!mIsSwitchingState) {
                if (workspaceToAllApps || allAppsToWorkspace) {
                    if (allAppsToWorkspace && isCurrentPage) {
                        initialAlpha = 0f;
                    } else if (!isCurrentPage) {
                        initialAlpha = finalAlpha = 0f;
                    }
                    cl.setShortcutAndWidgetAlpha(initialAlpha);
                }
            }

            mOldAlphas[i] = initialAlpha;
            mNewAlphas[i] = finalAlpha;
            if (animated) {
                mOldBackgroundAlphas[i] = cl.getBackgroundAlpha();
                mNewBackgroundAlphas[i] = finalBackgroundAlpha;
            } else {
                cl.setBackgroundAlpha(finalBackgroundAlpha);
                cl.setShortcutAndWidgetAlpha(finalAlpha);
            }
        }

        final View searchBar = mLauncher.getQsbBar();
        final View overviewPanel = mLauncher.getOverviewPanel();
        final View hotseat = mLauncher.getHotseat();
        if (animated) {
            anim.setDuration(duration);
            LauncherViewPropertyAnimator scale = new LauncherViewPropertyAnimator(this);
            scale.scaleX(mNewScale)
                .scaleY(mNewScale)
                .translationY(finalWorkspaceTranslationY)
                .setInterpolator(mZoomInInterpolator);
            anim.play(scale);
            for (int index = 0; index < getChildCount(); index++) {
                final int i = index;
                final CellLayout cl = (CellLayout) getChildAt(i);
                float currentAlpha = cl.getShortcutsAndWidgets().getAlpha();
                if (mOldAlphas[i] == 0 && mNewAlphas[i] == 0) {
                    cl.setBackgroundAlpha(mNewBackgroundAlphas[i]);
                    cl.setShortcutAndWidgetAlpha(mNewAlphas[i]);
                } else {
                    if (mOldAlphas[i] != mNewAlphas[i] || currentAlpha != mNewAlphas[i]) {
                        LauncherViewPropertyAnimator alphaAnim =
                            new LauncherViewPropertyAnimator(cl.getShortcutsAndWidgets());
                        alphaAnim.alpha(mNewAlphas[i])
                            .setInterpolator(mZoomInInterpolator);
                        anim.play(alphaAnim);
                    }
                    if (mOldBackgroundAlphas[i] != 0 ||
                        mNewBackgroundAlphas[i] != 0) {
                        ValueAnimator bgAnim =
                                LauncherAnimUtils.ofFloat(cl, 0f, 1f);
                        bgAnim.setInterpolator(mZoomInInterpolator);
                        bgAnim.addUpdateListener(new LauncherAnimatorUpdateListener() {
                                public void onAnimationUpdate(float a, float b) {
                                    cl.setBackgroundAlpha(
                                            a * mOldBackgroundAlphas[i] +
                                            b * mNewBackgroundAlphas[i]);
                                }
                            });
                        anim.play(bgAnim);
                    }
                }
            }
            ObjectAnimator pageIndicatorAlpha = null;
            if (getPageIndicator() != null) {
                pageIndicatorAlpha = ObjectAnimator.ofFloat(getPageIndicator(), "alpha",
                        finalHotseatAndPageIndicatorAlpha);
            }
            ObjectAnimator hotseatAlpha = ObjectAnimator.ofFloat(hotseat, "alpha",
                    finalHotseatAndPageIndicatorAlpha);
            ObjectAnimator searchBarAlpha = ObjectAnimator.ofFloat(searchBar,
                    "alpha", finalSearchBarAlpha);
            ObjectAnimator overviewPanelAlpha = ObjectAnimator.ofFloat(overviewPanel,
                    "alpha", finalOverviewPanelAlpha);

            overviewPanelAlpha.addListener(new AlphaUpdateListener(overviewPanel));
            hotseatAlpha.addListener(new AlphaUpdateListener(hotseat));
            searchBarAlpha.addListener(new AlphaUpdateListener(searchBar));

            if (workspaceToOverview) {
                hotseatAlpha.setInterpolator(new DecelerateInterpolator(2));
            } else if (overviewToWorkspace) {
                overviewPanelAlpha.setInterpolator(new DecelerateInterpolator(2));
            }

            if (getPageIndicator() != null) {
                pageIndicatorAlpha.addListener(new AlphaUpdateListener(getPageIndicator()));
            }

            anim.play(overviewPanelAlpha);
            anim.play(hotseatAlpha);
            anim.play(searchBarAlpha);
            anim.play(pageIndicatorAlpha);
            anim.setStartDelay(delay);
        } else {
            overviewPanel.setAlpha(finalOverviewPanelAlpha);
            AlphaUpdateListener.updateVisibility(overviewPanel);
            hotseat.setAlpha(finalHotseatAndPageIndicatorAlpha);
            AlphaUpdateListener.updateVisibility(hotseat);
            if (getPageIndicator() != null) {
                getPageIndicator().setAlpha(finalHotseatAndPageIndicatorAlpha);
                AlphaUpdateListener.updateVisibility(getPageIndicator());
            }
            searchBar.setAlpha(finalSearchBarAlpha);
            AlphaUpdateListener.updateVisibility(searchBar);
            updateCustomContentVisibility();
            setScaleX(mNewScale);
            setScaleY(mNewScale);
            setTranslationY(finalWorkspaceTranslationY);
        }
        mLauncher.updateVoiceButtonProxyVisible(false);

        if (stateIsSpringLoaded) {
            // Right now we're covered by Apps Customize
            // Show the background gradient immediately, so the gradient will
            // be showing once AppsCustomize disappears
            animateBackgroundGradient(getResources().getInteger(
                    R.integer.config_appsCustomizeSpringLoadedBgAlpha) / 100f, false);
        } else if (stateIsOverview) {
            animateBackgroundGradient(getResources().getInteger(
                    R.integer.config_appsCustomizeSpringLoadedBgAlpha) / 100f, true);
        } else {
            // Fade the background gradient away
            animateBackgroundGradient(0f, animated);
        }
        return anim;
    }

    static class AlphaUpdateListener implements AnimatorUpdateListener, AnimatorListener {
        View view;
        public AlphaUpdateListener(View v) {
            view = v;
        }

        @Override
        public void onAnimationUpdate(ValueAnimator arg0) {
            updateVisibility(view);
        }

        public static void updateVisibility(View view) {
            // We want to avoid the extra layout pass by setting the views to GONE unless
            // accessibility is on, in which case not setting them to GONE causes a glitch.
            int invisibleState = sAccessibilityEnabled ? GONE : INVISIBLE;
            if (view.getAlpha() < ALPHA_CUTOFF_THRESHOLD && view.getVisibility() != invisibleState) {
                view.setVisibility(invisibleState);
            } else if (view.getAlpha() > ALPHA_CUTOFF_THRESHOLD
                    && view.getVisibility() != VISIBLE) {
                view.setVisibility(VISIBLE);
            }
        }

        @Override
        public void onAnimationCancel(Animator arg0) {
        }

        @Override
        public void onAnimationEnd(Animator arg0) {
            updateVisibility(view);
        }

        @Override
        public void onAnimationRepeat(Animator arg0) {
        }

        @Override
        public void onAnimationStart(Animator arg0) {
            // We want the views to be visible for animation, so fade-in/out is visible
            view.setVisibility(VISIBLE);
        }
    }

    @Override
    public void onLauncherTransitionPrepare(Launcher l, boolean animated, boolean toWorkspace) {
        onTransitionPrepare();
        // The home screen goes at once when the drawer comes in (D-132): the vertical bar's window with it, in the
        // same frame, and it takes no touch; it is parked at the end of the transition as before
        if (!toWorkspace && mVerticalWindow != null && drawerComing()
                && mVerticalWindow.fadeForDrawer(PersistentBarWindow.ALPHA_DRAWER_COMING)) {
            mVerticalFadeStart = SystemClock.uptimeMillis();
        }
    }

    @Override
    public void onLauncherTransitionStart(Launcher l, boolean animated, boolean toWorkspace) {
    }

    @Override
    public void onLauncherTransitionStep(Launcher l, float t) {
        mTransitionProgress = t;
    }

    @Override
    public void onLauncherTransitionEnd(Launcher l, boolean animated, boolean toWorkspace) {
        onTransitionEnd();
    }

    private void onTransitionPrepare() {
        mIsSwitchingState = true;

        // Invalidate here to ensure that the pages are rendered during the state change transition.
        invalidate();

        updateChildrenLayersEnabled(false);
        hideCustomContentIfNecessary();
    }

    void updateCustomContentVisibility() {
        int visibility = mState == Workspace.State.NORMAL ? VISIBLE : INVISIBLE;
        if (hasCustomContent()) {
            mWorkspaceScreens.get(CUSTOM_CONTENT_SCREEN_ID).setVisibility(visibility);
        }
    }

    void showCustomContentIfNecessary() {
        boolean show  = mState == Workspace.State.NORMAL;
        if (show && hasCustomContent()) {
            mWorkspaceScreens.get(CUSTOM_CONTENT_SCREEN_ID).setVisibility(VISIBLE);
        }
    }

    void hideCustomContentIfNecessary() {
        boolean hide  = mState != Workspace.State.NORMAL;
        if (hide && hasCustomContent()) {
            mWorkspaceScreens.get(CUSTOM_CONTENT_SCREEN_ID).setVisibility(INVISIBLE);
        }
    }

    private void onTransitionEnd() {
        mIsSwitchingState = false;
        // At full size again: the bars' windows are back, their pictures on the pages go (BarGhostRule)
        boolean stillSmall = mState == State.OVERVIEW || mState == State.SPRING_LOADED;
        if (!BarGhostRule.shown(stillSmall, false, barWindowsAsideAtFullSize())) {
            clearBarPictures("transition end");
        }
        // The bars' windows waited for the end (persistentBarFree()); the page is measured at rest again first
        barBoxOnScreen();
        updatePersistentBar("transition end");
        // A vertical bar that faded with the drawer: parked by now, or whole again if the drawer did not come in
        if (mVerticalWindow != null && mVerticalWindow.endDrawerFade()) {
            Log.d(TAG, "Persistent vertical bar: faded with the drawer, transition ended "
                    + (SystemClock.uptimeMillis() - mVerticalFadeStart) + " ms after the fade began"
                    + (mVerticalWindow.isShown() ? "; shown again, the drawer did not come in" : ""));
        }
        // A check of the home screen that waited for the end judges now (HomeLayoutRecovery)
        if (mLauncher != null) {
            mLauncher.mHomeRecovery.onHomeChanged();
        }
        updateChildrenLayersEnabled(false);
        // The code in getChangeStateAnimation to determine initialAlpha and finalAlpha will ensure
        // ensure that only the current page is visible during (and subsequently, after) the
        // transition animation.  If fade adjacent pages is disabled, then re-enable the page
        // visibility after the transition animation.
        if (!mWorkspaceFadeInAdjacentScreens) {
            for (int i = 0; i < getChildCount(); i++) {
                final CellLayout cl = (CellLayout) getChildAt(i);
                cl.setShortcutAndWidgetAlpha(1f);
            }
        }
        showCustomContentIfNecessary();
    }

    @Override
    public View getContent() {
        return this;
    }

    /**
     * Draw the View v into the given Canvas.
     *
     * @param v the view to draw
     * @param destCanvas the canvas to draw on
     * @param padding the horizontal and vertical padding to use when drawing
     */
    private void drawDragView(View v, Canvas destCanvas, int padding, boolean pruneToDrawable) {
        final Rect clipRect = mTempRect;
        v.getDrawingRect(clipRect);

        destCanvas.save();
        if (v instanceof TextView && pruneToDrawable) {
            Drawable d = ((TextView) v).getCompoundDrawables()[1];
            clipRect.set(0, 0, d.getIntrinsicWidth() + padding, d.getIntrinsicHeight() + padding);
            destCanvas.translate(padding / 2, padding / 2);
            d.draw(destCanvas);
        } else if (v instanceof FolderIcon) {
            FolderIcon folder = (FolderIcon) v;
            folder.getPreviewBounds(clipRect);
            destCanvas.translate(padding / 2 - clipRect.left, padding / 2 - clipRect.top);
            destCanvas.clipRect(clipRect);
            folder.drawDragPreview(destCanvas);
        } else {
            if (v instanceof BubbleTextView) {
                final BubbleTextView tv = (BubbleTextView) v;
                clipRect.bottom = tv.getExtendedPaddingTop() - (int) BubbleTextView.PADDING_V +
                        tv.getLayout().getLineTop(0);
            } else if (v instanceof TextView) {
                final TextView tv = (TextView) v;
                clipRect.bottom = tv.getExtendedPaddingTop() - tv.getCompoundDrawablePadding() +
                        tv.getLayout().getLineTop(0);
            }
            destCanvas.translate(-v.getScrollX() + padding / 2, -v.getScrollY() + padding / 2);
            destCanvas.clipRect(clipRect);
            v.draw(destCanvas);

        }
        destCanvas.restore();
    }

    /**
     * Returns a new bitmap to show when the given View is being dragged around.
     * Responsibility for the bitmap is transferred to the caller.
     */
    public Bitmap createDragBitmap(View v, Canvas canvas, int padding) {
        Bitmap b;

        if (v instanceof TextView) {
            Drawable d = ((TextView) v).getCompoundDrawables()[1];
            // PagedViewIcon sizes the drawable to the drawer grid, independently of its texture.
            boolean fitted = v instanceof PagedViewIcon && !d.getBounds().isEmpty();
            int width = fitted ? d.getBounds().width() : d.getIntrinsicWidth();
            int height = fitted ? d.getBounds().height() : d.getIntrinsicHeight();
            b = Bitmap.createBitmap(width + padding, height + padding, Bitmap.Config.ARGB_8888);
        } else if (v instanceof FolderIcon) {
            ((FolderIcon) v).getPreviewBounds(mTempRect);
            b = Bitmap.createBitmap(mTempRect.width() + padding, mTempRect.height() + padding,
                    Bitmap.Config.ARGB_8888);
        } else {
            b = Bitmap.createBitmap(
                    v.getWidth() + padding, v.getHeight() + padding, Bitmap.Config.ARGB_8888);
        }

        canvas.setBitmap(b);
        drawDragView(v, canvas, padding, true);
        canvas.setBitmap(null);

        return b;
    }

    void startDrag(CellLayout.CellInfo cellInfo) {
        View child = cellInfo.cell;
        if (!child.isInTouchMode()) {
            return;
        }
        mDragInfo = cellInfo;
        child.setVisibility(INVISIBLE);
        CellLayout layout = cellLayoutOf(child);
        if (layout == null) return;
        layout.prepareChildForDrag(child);
        child.clearFocus();
        child.setPressed(false);
        final Canvas canvas = new Canvas();
        
        // Identify view type for scaling
        boolean isWidget = LauncherAppWidgetHostView.isScaled(child);

        float widgetScaleFactor = ScreenScale.widgetScale();
        float widgetScale = isWidget ? widgetScaleFactor : 1.0f;
        
        // Create scaled drag outline. A widget where widgets may overlap goes exactly where it is let go and holds no
        // cells (LoadPlacement): no cells are outlined for it, from the first moment of the drag on
        if (LoadPlacement.takesCells(child instanceof LauncherAppWidgetHostView, FreeformWidgets.overlapOn(mLauncher))) {
            mDragOutline = createDragOutline(child, canvas, DRAG_BITMAP_PADDING, widgetScale);
        } else {
            mDragOutline = null;
            boolean seen = layout.dropDragOutlinesNow();
            Log.i(TAG, "startDrag(): overlapping widget " + child.getTag() + ", no outline"
                    + (seen ? " (one was still seen, dropped)" : ""));
        }
        
        beginDragShared(child, this, widgetScale);
    }

    /** Whether this view is the item of a page being dragged now (it is hidden until the drop). */
    boolean isDragSource(View view) {
        return view != null && mIsDragOccuring && mDragInfo != null && mDragInfo.cell == view;
    }

    public void beginDragShared(View child, DragSource source, float widgetScale) {
        // Create original drag bitmap
        Bitmap originalBitmap = createDragBitmap(child, new Canvas(), DRAG_BITMAP_PADDING);
        if (child instanceof PagedViewIcon && child.getTag() instanceof AppInfo) {
            mDragController.startDrawerIconDrag(originalBitmap, source, (AppInfo) child.getTag(),
                    DRAG_BITMAP_PADDING / 2);
            return;
        }
        Bitmap finalBitmap = originalBitmap;

        final int bmpWidth = originalBitmap.getWidth();

        // Apply scaling only to widgets
        if (widgetScale != 1.0f) {
            int newWidth = (int)(originalBitmap.getWidth() * widgetScale);
            int newHeight = (int)(originalBitmap.getHeight() * widgetScale);
            Bitmap scaledBitmap = Bitmap.createBitmap(newWidth, newHeight, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(scaledBitmap);
            canvas.scale(widgetScale, widgetScale);
            canvas.drawBitmap(originalBitmap, 0, 0, null);
            originalBitmap.recycle();
            finalBitmap = scaledBitmap;
        }

        // Calculate position for the widgets
        float baseScale = mLauncher.getDragLayer().getLocationInDragLayer(child, mTempXY);
        int dragLayerX, dragLayerY;
        if (widgetScale != 1.0f) {
            float childCenterX = mTempXY[0] + (child.getWidth() * baseScale) / 2;
            float childCenterY = mTempXY[1] + (child.getHeight() * baseScale) / 2;
            dragLayerX = Math.round(childCenterX - finalBitmap.getWidth() / 2);
            dragLayerY = Math.round(childCenterY - finalBitmap.getHeight() / 2);
        } else {
            dragLayerX = Math.round(mTempXY[0] - (finalBitmap.getWidth() - baseScale * child.getWidth()) / 2);
            dragLayerY = Math.round(mTempXY[1] - (finalBitmap.getHeight() - baseScale * child.getHeight()) / 2 - DRAG_BITMAP_PADDING / 2);
        }

        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
        Point dragVisualizeOffset = null;
        Rect dragRect = null;
        if (child instanceof BubbleTextView || child instanceof PagedViewIcon) {
            // The icon as drawn: grid.iconSizePx is Launcher.workspaceIconAndFolderSize (pixels)
            // taken as dp, so on a phone it was the density times too large, and the outline,
            // centred by it, showed about an icon's width left of where the icon landed (on FYT
            // units, at a density of 1.5, half an icon).
            int iconSize = grid.iconSizePx;
            Drawable icon = ((TextView) child).getCompoundDrawables()[1];
            if (icon != null && icon.getBounds().width() > 0) {
                iconSize = icon.getBounds().width();
            }
            int top = child.getPaddingTop();
            int left = (bmpWidth - iconSize) / 2;
            int right = left + iconSize;
            int bottom = top + iconSize;
            dragLayerY += top;
            // Note: The drag region is used to calculate drag layer offsets, but the
            // dragVisualizeOffset in addition to the dragRect (the size) to position the outline.
            dragVisualizeOffset = new Point(-DRAG_BITMAP_PADDING / 2, DRAG_BITMAP_PADDING / 2);
            dragRect = new Rect(left, top, right, bottom);
        } else if (child instanceof FolderIcon) {
            ((FolderIcon) child).getPreviewBounds(mTempRect);
            int inset = DRAG_BITMAP_PADDING / 2;
            dragLayerX = Math.round(mTempXY[0] + baseScale * mTempRect.left) - inset;
            dragLayerY = Math.round(mTempXY[1] + baseScale * mTempRect.top) - inset;
            dragRect = new Rect(inset, inset, inset + mTempRect.width(), inset + mTempRect.height());
            dragVisualizeOffset = new Point(-inset, mTempRect.top - child.getPaddingTop() - inset);
        }

        // Clear the pressed state if necessary
        if (child instanceof BubbleTextView) {
            BubbleTextView icon = (BubbleTextView) child;
            icon.clearPressedOrFocusedBackground();
        }

        // Start drag operation
        mDragController.startDrag(
            finalBitmap, 
            dragLayerX, 
            dragLayerY, 
            source, 
            child.getTag(),
            DragController.DRAG_ACTION_MOVE, 
            dragVisualizeOffset, 
            dragRect,
            1.0f
        );

        if (child.getParent() instanceof ShortcutAndWidgetContainer) {
            mDragSourceInternal = (ShortcutAndWidgetContainer) child.getParent();
        }
    }

    /**
     * Returns a new bitmap to be used as the object outline, e.g. to visualize the drop location.
     * Responsibility for the bitmap is transferred to the caller.
     */   
    private Bitmap createDragOutline(View v, Canvas canvas, int padding, float scale) {
        // Calculate scaled dimensions
        int width = (int)((v.getWidth() + padding) * scale);
        int height = (int)((v.getHeight() + padding) * scale);
        if (v instanceof FolderIcon) {
            ((FolderIcon) v).getPreviewBounds(mTempRect);
            width = mTempRect.width() + padding;
            height = mTempRect.height() + padding;
        }
        final Bitmap b = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        canvas.setBitmap(b);
        canvas.save();
        canvas.scale(scale, scale);
        drawDragView(v, canvas, padding, true);
        canvas.restore();

        if (!isDebug) {
        // Apply outline effect
            final int outlineColor = ContextCompat.getColor(getContext(), R.color.outline_color);
            mOutlineHelper.applyMediumExpensiveOutlineWithBlur(b, canvas, outlineColor, outlineColor);
        }
        canvas.setBitmap(null);
        return b;
    }
     
     /**
     * Returns a new bitmap to be used as the object outline, e.g. to visualize the drop location.
     * Responsibility for the bitmap is transferred to the caller.
     */
    private Bitmap createDragOutline(Bitmap orig, Canvas canvas, int padding, int w, int h, boolean clipAlpha) {
        final int outlineColor = ContextCompat.getColor(getContext(), R.color.outline_color);
        final Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        canvas.setBitmap(b);

        Rect src = new Rect(0, 0, orig.getWidth(), orig.getHeight());
        float scaleFactor = Math.min((w - padding) / (float) orig.getWidth(),
                (h - padding) / (float) orig.getHeight());
        int scaledWidth = (int) (scaleFactor * orig.getWidth());
        int scaledHeight = (int) (scaleFactor * orig.getHeight());
        Rect dst = new Rect(0, 0, scaledWidth, scaledHeight);

        // Center the image
        dst.offset((w - scaledWidth) / 2, (h - scaledHeight) / 2);

        canvas.drawBitmap(orig, src, dst, null);
        mOutlineHelper.applyMediumExpensiveOutlineWithBlur(b, canvas, outlineColor, outlineColor, clipAlpha);
        canvas.setBitmap(null);

        return b;
    }

    void addApplicationShortcut(ShortcutInfo info, CellLayout target, long container, long screenId,
            int cellX, int cellY, boolean insertAtFirst, int intersectX, int intersectY) {
        View view = mLauncher.createShortcut(R.layout.application, target, (ShortcutInfo) info);

        final int[] cellXY = new int[2];
        target.findCellForSpanThatIntersects(cellXY, 1, 1, intersectX, intersectY);
        addInScreen(view, container, screenId, cellXY[0], cellXY[1], 1, 1, insertAtFirst);

        LauncherModel.addOrMoveItemInDatabase(mLauncher, info, container, screenId, cellXY[0],
                cellXY[1]);
    }

    public boolean transitionStateShouldAllowDrop() {
        return ((!isSwitchingState() || mTransitionProgress > 0.5f) && mState != State.SMALL);
    }

    private boolean usesSnap(CellLayout layout, ItemInfo item) {
        return layout.getParent() == this && (item.itemType != LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET
                || !FreeformWidgets.enabled(mLauncher));
    }

    private Rect snappedSlot(CellLayout layout, ItemInfo item, View child) {
        if (!usesSnap(layout, item)) return null;
        return layout.snappedSlot(mDragViewVisualCenter[0], mDragViewVisualCenter[1],
                item.spanX, item.spanY, child);
    }

    /** Preview, acceptance and commit use the same rectangle and keep the provider's span. */
    private void useSnappedSlot(Rect slot, int[] resultSpan) {
        mTargetCell[0] = slot.left / 2;
        mTargetCell[1] = slot.top / 2;
        if (resultSpan != null) {
            resultSpan[0] = slot.width() / 2;
            resultSpan[1] = slot.height() / 2;
        }
    }

    private void snapDragPicture(CellLayout page, DragView view) {
        Rect slot = page.previewSlot();
        if (slot == null) return;
        Rect bounds = estimateItemPosition(page, slot.left / 2, slot.top / 2, slot.width() / 2, slot.height() / 2);
        page.offsetForHalfCell(bounds, HalfGrid.flags(slot.left, slot.top));
        int[] center = {bounds.centerX(), bounds.centerY()};
        if (mDragInfo != null && mDragInfo.cell instanceof FolderIcon) {
            page.getCurrentOutlineCenter(center);
        }
        mLauncher.getDragLayer().getDescendantCoordRelativeToSelf(page, center, true);
        view.snapVisualCenter(center[0], center[1]);
    }

    public boolean acceptDrop(DragObject d) {
        if (d.dragInfo instanceof DrawerFolderItem folder && !folder.canCopy()) return false;
        boolean userLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        if (userLayout) {
            // If it's an external drop (e.g. from All Apps), check if it should be accepted
            CellLayout dropTargetLayout = mDropToLayout;
            if (d.dragSource != this) {
                // Don't accept the drop if we're not over a screen at time of drop
                if (dropTargetLayout == null) {
                    return false;
                }
                if (!transitionStateShouldAllowDrop()) return false;

                mDragViewVisualCenter = getDragViewVisualCenter(d.x, d.y, d.xOffset, d.yOffset,
                        d.dragView, mDragViewVisualCenter);

                // We want the point to be mapped to the dragTarget.
                if (mLauncher.isHotseatLayout(dropTargetLayout)) {
                    mapPointFromSelfToHotseatLayout(mLauncher.getHotseat(), mDragViewVisualCenter);
                } else {
                    mapPointFromSelfToChild(dropTargetLayout, mDragViewVisualCenter, null);
                }

                if (snappedSlot(dropTargetLayout, (ItemInfo) d.dragInfo, null) != null) return true;
                int spanX = 1;
                int spanY = 1;
                if (mDragInfo != null) {
                    final CellLayout.CellInfo dragCellInfo = mDragInfo;
                    spanX = dragCellInfo.spanX;
                    spanY = dragCellInfo.spanY;
                } else {
                    final ItemInfo dragInfo = (ItemInfo) d.dragInfo;
                    spanX = dragInfo.spanX;
                    spanY = dragInfo.spanY;
                }

                int minSpanX = spanX;
                int minSpanY = spanY;
                if (d.dragInfo instanceof PendingAddWidgetInfo) {
                    // Never larger than the size it is dropped at (DropSpan)
                    minSpanX = DropSpan.min(((PendingAddWidgetInfo) d.dragInfo).minSpanX, spanX);
                    minSpanY = DropSpan.min(((PendingAddWidgetInfo) d.dragInfo).minSpanY, spanY);
                }

                mTargetCell = findNearestArea((int) mDragViewVisualCenter[0],
                        (int) mDragViewVisualCenter[1], minSpanX, minSpanY, dropTargetLayout,
                        mTargetCell);
                float distance = dropTargetLayout.folderTargetDistance(mDragViewVisualCenter[0],
                        mDragViewVisualCenter[1], mTargetCell);
                if (willCreateUserFolder((ItemInfo) d.dragInfo, dropTargetLayout,
                        mTargetCell, distance, true)) {
                    return true;
                }
                if (willAddToExistingUserFolder((ItemInfo) d.dragInfo, dropTargetLayout,
                        mTargetCell, distance)) {
                    return true;
                }

                int[] resultSpan = new int[2];
                mTargetCell = dropTargetLayout.createArea((int) mDragViewVisualCenter[0],
                        (int) mDragViewVisualCenter[1], minSpanX, minSpanY, spanX, spanY,
                        null, mTargetCell, resultSpan, CellLayout.MODE_ACCEPT_DROP);
                boolean foundCell = mTargetCell[0] >= 0 && mTargetCell[1] >= 0;

                // Don't accept the drop if there's no room for the item
                if (!foundCell) {
                    // Don't show the message if we are dropping on the AllApps button and the hotseat
                    // is full
                    boolean isHotseat = mLauncher.isHotseatLayout(dropTargetLayout);
                    if (mTargetCell != null && isHotseat) {
                        Hotseat hotseat = mLauncher.getHotseat();
                        if (hotseat.isAllAppsButtonRank(
                                hotseat.getOrderInHotseat(mTargetCell[0], mTargetCell[1]))) {
                            return false;
                        }
                    }

                    mLauncher.showOutOfSpaceMessage(isHotseat);
                    return false;
                }
            }

            return true;            
        }
        mLauncher.showOutOfSpaceMessage(false);
        return false; 
    }

    boolean willCreateUserFolder(ItemInfo info, CellLayout target, int[] targetCell, float
            distance, boolean considerTimeout) {
        if (distance > mMaxDistanceForFolderCreation) return false;
        View dropOverView = target.getChildAt(targetCell[0], targetCell[1]);

        if (dropOverView != null) {
            CellLayout.LayoutParams lp = (CellLayout.LayoutParams) dropOverView.getLayoutParams();
            if (lp.useTmpCoords && (lp.tmpCellX != lp.cellX || lp.tmpCellY != lp.tmpCellY)) {
                return false;
            }
        }

        boolean hasntMoved = false;
        if (mDragInfo != null) {
            hasntMoved = dropOverView == mDragInfo.cell;
        }

        if (dropOverView == null || hasntMoved || (considerTimeout && !mCreateUserFolderOnDrop)) {
            return false;
        }

        boolean aboveShortcut = (dropOverView.getTag() instanceof ShortcutInfo);
        boolean willBecomeShortcut =
                (info.itemType == LauncherSettings.Favorites.ITEM_TYPE_APPLICATION ||
                info.itemType == LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT);

        return (aboveShortcut && willBecomeShortcut);
    }

    boolean willAddToExistingUserFolder(Object dragInfo, CellLayout target, int[] targetCell,
            float distance) {
        if (distance > mMaxDistanceForFolderCreation) return false;
        View dropOverView = target.getChildAt(targetCell[0], targetCell[1]);

        if (dropOverView != null) {
            CellLayout.LayoutParams lp = (CellLayout.LayoutParams) dropOverView.getLayoutParams();
            if (lp.useTmpCoords && (lp.tmpCellX != lp.cellX || lp.tmpCellY != lp.tmpCellY)) {
                return false;
            }
        }

        if (dropOverView instanceof FolderIcon) {
            FolderIcon fi = (FolderIcon) dropOverView;
            if (fi.acceptDrop(dragInfo)) {
                return true;
            }
        }
        return false;
    }

    boolean createUserFolderIfNecessary(View newView, long container, CellLayout target,
            int[] targetCell, float distance, boolean external, DragView dragView,
            Runnable postAnimationRunnable) {
        if (distance > mMaxDistanceForFolderCreation) return false;
        View v = target.getChildAt(targetCell[0], targetCell[1]);

        boolean hasntMoved = false;
        if (mDragInfo != null) {
            CellLayout cellParent = getParentCellLayoutForView(mDragInfo.cell);
            hasntMoved = (mDragInfo.cellX == targetCell[0] &&
                    mDragInfo.cellY == targetCell[1]) && (cellParent == target);
        }

        if (v == null || hasntMoved || !mCreateUserFolderOnDrop) return false;
        mCreateUserFolderOnDrop = false;
        final long screenId = (targetCell == null) ? mDragInfo.screenId : getIdForScreen(target);

        boolean aboveShortcut = (v.getTag() instanceof ShortcutInfo);
        boolean willBecomeShortcut = (newView.getTag() instanceof ShortcutInfo);

        if (aboveShortcut && willBecomeShortcut) {
            ShortcutInfo sourceInfo = (ShortcutInfo) newView.getTag();
            ShortcutInfo destInfo = (ShortcutInfo) v.getTag();
            // if the drag started here, we need to remove it from the workspace
            if (!external) {
                getParentCellLayoutForView(mDragInfo.cell).removeView(mDragInfo.cell);
            }

            Rect folderLocation = new Rect();
            float scale = mLauncher.getDragLayer().getDescendantRectRelativeToSelf(v, folderLocation);
            target.removeView(v);

            FolderIcon fi =
                mLauncher.addFolder(target, container, screenId, targetCell[0], targetCell[1], destInfo.halfCell);
            destInfo.cellX = -1;
            destInfo.cellY = -1;
            sourceInfo.cellX = -1;
            sourceInfo.cellY = -1;

            // If the dragView is null, we can't animate
            boolean animate = dragView != null;
            if (animate) {
                fi.performCreateAnimation(destInfo, v, sourceInfo, dragView, folderLocation, scale,
                        postAnimationRunnable);
            } else {
                fi.addItem(destInfo);
                fi.addItem(sourceInfo);
            }
            return true;
        }
        return false;
    }

    boolean addToExistingFolderIfNecessary(View newView, CellLayout target, int[] targetCell,
            float distance, DragObject d, boolean external) {
        if (distance > mMaxDistanceForFolderCreation) return false;

        View dropOverView = target.getChildAt(targetCell[0], targetCell[1]);
        if (!mAddToExistingFolderOnDrop) return false;
        mAddToExistingFolderOnDrop = false;

        if (dropOverView instanceof FolderIcon) {
            FolderIcon fi = (FolderIcon) dropOverView;
            if (fi.acceptDrop(d.dragInfo)) {
                fi.onDrop(d);

                // if the drag started here, we need to remove it from the workspace
                if (!external) {
                    getParentCellLayoutForView(mDragInfo.cell).removeView(mDragInfo.cell);
                }
                return true;
            }
        }
        return false;
    }

    /**
     * The CellLayout that owns a child, or null when the child has been detached.
     *
     * A drag can outlive its page: stripEmptyScreens() or a rebind during the gesture detaches the
     * view, and the drop then dereferences a null parent.
     */
    private static CellLayout cellLayoutOf(View child) {
        if (child == null) return null;
        ViewParent p = child.getParent();
        if (p == null) return null;
        ViewParent gp = p.getParent();
        return (gp instanceof CellLayout) ? (CellLayout) gp : null;
    }

    public void onDrop(final DragObject d) {      
        mDragViewVisualCenter = getDragViewVisualCenter(d.x, d.y, d.xOffset, d.yOffset, d.dragView,
                mDragViewVisualCenter);

        CellLayout dropTargetLayout = mDropToLayout;

        if (d.dragInfo instanceof Intent) {
            Intent intent = (Intent) d.dragInfo;
            PackageManager pm = mLauncher.getPackageManager();
            ResolveInfo resolveInfo = pm.resolveActivity(intent, 0);
            
            if (resolveInfo != null) {
                AppInfo appInfo = new AppInfo(pm, resolveInfo, mIconCache, new HashMap<>());
                ShortcutInfo shortcutInfo = new ShortcutInfo(appInfo);
                shortcutInfo.setIcon(mIconCache.getIcon(intent));
                shortcutInfo.spanX = 1;
                shortcutInfo.spanY = 1;
                d.dragInfo = shortcutInfo;
            } else {
                Log.e(TAG, "Failed to resolve intent: " + intent);
                return;
            }
        }

        // We want the point to be mapped to the dragTarget.
        if (dropTargetLayout != null) {
            if (mLauncher.isHotseatLayout(dropTargetLayout)) {
                Log.d(TAG,"onDrop()  is hotset layout mDragViewVisualCenter = "+mDragViewVisualCenter);
                mapPointFromSelfToHotseatLayout(mLauncher.getHotseat(), mDragViewVisualCenter);
            } else {
                mapPointFromSelfToChild(dropTargetLayout, mDragViewVisualCenter, null);
            }
        }

        int snapScreen = -1;
        boolean resizeOnDrop = false;
        boolean freeformDrop = false;
        if (d.dragSource != this) {
            Log.d(TAG,"onDrop()  d.dragSource = " + d.dragSource);
            final int[] touchXY = new int[] { (int) mDragViewVisualCenter[0],
                    (int) mDragViewVisualCenter[1] };
            onDropExternal(touchXY, d.dragInfo, dropTargetLayout, false, d);
            triggerStripEmptyScreens("Workspace, onDrop(), 1", true);
        } else if (mDragInfo != null) {
            final View cell = mDragInfo.cell;
            Log.d(TAG,"onDrop()  mDragInfo = " + mDragInfo);

            Runnable resizeRunnable = null;
            if (dropTargetLayout != null && !d.cancelled) {
                // Move internally
                boolean hasMovedLayouts = (getParentCellLayoutForView(cell) != dropTargetLayout);
                boolean hasMovedIntoHotseat = mLauncher.isHotseatLayout(dropTargetLayout);
                long container = hasMovedIntoHotseat ?
                        LauncherSettings.Favorites.CONTAINER_HOTSEAT :
                        LauncherSettings.Favorites.CONTAINER_DESKTOP;
                long screenId = (mTargetCell[0] < 0) ?
                        mDragInfo.screenId : getIdForScreen(dropTargetLayout);
                int spanX = mDragInfo != null ? mDragInfo.spanX : 1;
                int spanY = mDragInfo != null ? mDragInfo.spanY : 1;
                // First we find the cell nearest to point at which the item is
                // dropped, without any consideration to whether there is an item there.

                mTargetCell = findNearestArea((int) mDragViewVisualCenter[0], (int)
                        mDragViewVisualCenter[1], spanX, spanY, dropTargetLayout, mTargetCell);
                float distance = dropTargetLayout.folderTargetDistance(mDragViewVisualCenter[0],
                        mDragViewVisualCenter[1], mTargetCell);

                // If the item being dropped is a shortcut and the nearest drop
                // cell also contains a shortcut, then create a folder with the two shortcuts.
                Rect slot = snappedSlot(dropTargetLayout, (ItemInfo) d.dragInfo, cell);
                if (slot == null && !mInScrollArea && createUserFolderIfNecessary(cell, container,
                        dropTargetLayout, mTargetCell, distance, false, d.dragView, null)) {
                    triggerStripEmptyScreens("Workspace, onDrop(), 2", false);
                    return;
                }

                if (slot == null && addToExistingFolderIfNecessary(cell, dropTargetLayout, mTargetCell,
                        distance, d, false)) {
                    triggerStripEmptyScreens("Workspace, onDrop(), 3", false);
                    return;
                } else {
                    promptFolderFullIfNecessary(dropTargetLayout, mTargetCell, (ItemInfo) d.dragInfo);
                }

                // Aside from the special case where we're dropping a shortcut onto a shortcut,
                // we need to find the nearest cell location that is vacant
                ItemInfo item = (ItemInfo) d.dragInfo;
                // The item's minimum, never larger than the size it has (DropSpan)
                int minSpanX = DropSpan.min(item.minSpanX, item.spanX);
                int minSpanY = DropSpan.min(item.minSpanY, item.spanY);

                int[] resultSpan = new int[2];
                if (slot != null) {
                    dropTargetLayout.revertTempState();
                    useSnappedSlot(slot, resultSpan);
                } else if (cell instanceof LauncherAppWidgetHostView && !hasMovedIntoHotseat
                        && FreeformWidgets.overlapOn(mLauncher)) {
                    // "Allow widgets to overlap": a widget takes no cell, nothing is pushed aside (a reorder shown before
                    // is given up), and it goes to the pixels it is let go at (placeOnDrop below), the cells nearest
                    // to the drop only standing for it until then
                    mReorderAlarm.cancelAlarm();
                    dropTargetLayout.revertTempState();
                    mTargetCell = findNearestArea((int) mDragViewVisualCenter[0], (int) mDragViewVisualCenter[1],
                            spanX, spanY, dropTargetLayout, mTargetCell);
                    resultSpan[0] = spanX;
                    resultSpan[1] = spanY;
                } else {
                    mTargetCell = dropTargetLayout.createArea((int) mDragViewVisualCenter[0],
                            (int) mDragViewVisualCenter[1], minSpanX, minSpanY, spanX, spanY, cell,
                            mTargetCell, resultSpan, CellLayout.MODE_ON_DROP);
                }

                boolean foundCell = mTargetCell[0] >= 0 && mTargetCell[1] >= 0;
                // A place with no room at all (over the PiP panes, say) can come back as a
                // cell with a 0 span: taken as the widget's new size it crashed the drop.
                if (foundCell && !DropSpan.usable(mTargetCell[0], mTargetCell[1], resultSpan[0], resultSpan[1])) {
                    Log.w(TAG, "onDrop(): no room at " + mTargetCell[0] + "," + mTargetCell[1]
                            + " (span " + resultSpan[0] + "x" + resultSpan[1] + "), back to where it was");
                    foundCell = false;
                    mTargetCell[0] = mTargetCell[1] = -1;
                }
                // The page of this result, not of the last drag-over's: the cell is the target page's, and an
                // item put on the page it came from with a cell of another grid lay outside it (PageFit)
                screenId = foundCell ? screenIdForDrop(dropTargetLayout) : mDragInfo.screenId;

                // if the widget resizes on drop
                if (foundCell && (cell instanceof AppWidgetHostView) &&
                        (resultSpan[0] != item.spanX || resultSpan[1] != item.spanY)) {
                    resizeOnDrop = true;
                    item.spanX = resultSpan[0];
                    item.spanY = resultSpan[1];
                    AppWidgetHostView awhv = (AppWidgetHostView) cell;
                    AppWidgetResizeFrame.updateWidgetSizeRanges(awhv, mLauncher, resultSpan[0],
                            resultSpan[1]);
                }

                if (getScreenIdForPageIndex(mCurrentPage) != screenId && !hasMovedIntoHotseat) {
                    snapScreen = getPageIndexForScreenId(screenId);
                    snapToPage(snapScreen);
                }

                if (foundCell) {
                    final ItemInfo info = (ItemInfo) cell.getTag();
                    info.halfCell = slot == null ? 0 : HalfGrid.flags(slot.left, slot.top);
                    if (hasMovedLayouts) {
                        // Reparent the view
                        if(getParentCellLayoutForView(cell) != null){
                            getParentCellLayoutForView(cell).removeView(cell);
                        }else{
                            Log.w(TAG,"when onDrop,the parent cell layout is null!");
                        }
                        addInScreen(cell, container, screenId, mTargetCell[0], mTargetCell[1],
                                info.spanX, info.spanY);
                    }

                    // update the item's position after drop
                    CellLayout.LayoutParams lp = (CellLayout.LayoutParams) cell.getLayoutParams();
                    lp.cellX = lp.tmpCellX = mTargetCell[0];
                    lp.cellY = lp.tmpCellY = mTargetCell[1];
                    lp.halfCell = info.halfCell;
                    lp.cellHSpan = item.spanX;
                    lp.cellVSpan = item.spanY;
                    lp.isLockedToGrid = true;
                    cell.setId(LauncherModel.getCellLayoutChildId(container, mDragInfo.screenId,
                            mTargetCell[0], mTargetCell[1], mDragInfo.spanX, mDragInfo.spanY));

                    // "Freeform widgets": the widget keeps the pixels it was let go at (FreePlace); the database gets the
                    // cells it lies over
                    if (container != LauncherSettings.Favorites.CONTAINER_HOTSEAT
                            && cell instanceof LauncherAppWidgetHostView && FreeformWidgets.enabled(mLauncher)) {
                        int[] cells = FreeformWidgets.placeOnDrop(dropTargetLayout, (LauncherAppWidgetHostView) cell,
                                mDragViewVisualCenter, mTargetCell, item.spanX, item.spanY, !resizeOnDrop);
                        lp.cellX = lp.tmpCellX = mTargetCell[0] = cells[0];
                        lp.cellY = lp.tmpCellY = mTargetCell[1] = cells[1];
                        lp.cellHSpan = item.spanX = cells[2];
                        lp.cellVSpan = item.spanY = cells[3];
                        // The cells taken follow the ones it lies over, not those the grid found for the drop
                        dropTargetLayout.rebuildOccupied();
                        freeformDrop = true;
                    }

                    if (container != LauncherSettings.Favorites.CONTAINER_HOTSEAT &&
                            cell instanceof LauncherAppWidgetHostView) {
                        final CellLayout cellLayout = dropTargetLayout;
                        // We post this call so that the widget has a chance to be placed
                        // in its final location

                        final LauncherAppWidgetHostView hostView = (LauncherAppWidgetHostView) cell;
                        AppWidgetProviderInfo pinfo = hostView.getAppWidgetInfo();
                        if (pinfo != null) {
                            final Runnable addResizeFrame = new Runnable() {
                                public void run() {
                                    DragLayer dragLayer = mLauncher.getDragLayer();
                                    dragLayer.addResizeFrame(info, hostView, cellLayout);
                                }
                            };
                            resizeRunnable = (new Runnable() {
                                public void run() {
                                    if (!isPageMoving()) {
                                        addResizeFrame.run();
                                    } else {
                                        mDelayedResizeRunnable = addResizeFrame;
                                    }
                                }
                            });
                        }
                    }

                    dropTargetLayout.rebuildOccupied();
                    LauncherModel.modifyItemInDatabase(mLauncher, info, container, screenId, lp.cellX,
                            lp.cellY, item.spanX, item.spanY);
                } else {
                    // If we can't find a drop location, we return the item to its original position:
                    // the one it was dragged from (mDragInfo), whatever the search wrote meanwhile, and the
                    // page it is dropped on gives up the reorder it showed (DropSpan)
                    dropTargetLayout.revertTempState();
                    CellLayout.LayoutParams lp = (CellLayout.LayoutParams) cell.getLayoutParams();
                    if (mDragInfo.cellX >= 0 && mDragInfo.cellY >= 0) {
                        lp.cellX = lp.tmpCellX = mDragInfo.cellX;
                        lp.cellY = lp.tmpCellY = mDragInfo.cellY;
                    }
                    lp.useTmpCoords = false;
                    mTargetCell[0] = lp.cellX;
                    mTargetCell[1] = lp.cellY;
                    CellLayout layout = cellLayoutOf(cell);
                    if (layout != null) {
                        layout.markCellsAsOccupiedForView(cell);
                        layout.requestLayout();
                    }
                }
            }

            final CellLayout parent = cellLayoutOf(cell);
            if (parent == null) {
                // Detached mid-gesture: there is nothing left to animate into place, and reading
                // through a null parent is what threw in onDrop().
                Log.w(TAG, "onDrop(): dropped view is no longer attached, skipping animation");
                if (d != null && d.dragView != null) d.deferDragViewCleanupPostAnimation = false;
                mDragInfo = null;
                return;
            }
            final Runnable finalResizeRunnable = resizeRunnable;
            // Prepare it to be animated into its new position
            // This must be called after the view has been re-parented
            final Runnable onCompleteRunnable = new Runnable() {
                @Override
                public void run() {
                    mAnimatingViewIntoPlace = false;
                    updateChildrenLayersEnabled(false);
                    if (finalResizeRunnable != null) {
                        finalResizeRunnable.run();
                    }
                    triggerStripEmptyScreens("Workspace, onDrop(), 4", true);
                }
            };
            mAnimatingViewIntoPlace = true;
            if (freeformDrop) {
                // The animation goes to the cells; the widget is where the user put it: it simply appears there
                d.deferDragViewCleanupPostAnimation = false;
                cell.setVisibility(VISIBLE);
                onCompleteRunnable.run();
            } else if (d.dragView.hasDrawn()) {
                final ItemInfo info = (ItemInfo) cell.getTag();
                if (info.itemType == LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET) {
                    int animationType = resizeOnDrop ? ANIMATE_INTO_POSITION_AND_RESIZE :
                            ANIMATE_INTO_POSITION_AND_DISAPPEAR;
                    animateWidgetDrop(info, parent, d.dragView,
                            onCompleteRunnable, animationType, cell, false);
                } else {
                    int duration = snapScreen < 0 ? -1 : ADJACENT_SCREEN_DROP_DURATION;
                    mLauncher.getDragLayer().animateViewIntoPosition(d.dragView, cell, duration,
                            onCompleteRunnable, this);
                }
            } else {
                d.deferDragViewCleanupPostAnimation = false;
                cell.setVisibility(VISIBLE);
            }
            parent.onDropChild(cell);
        }
    }

    public void setFinalScrollForPageChange(int pageIndex) {
        CellLayout cl = (CellLayout) getChildAt(pageIndex);
        if (cl != null) {
            mSavedScrollX = getScrollX();
            mSavedTranslationX = cl.getTranslationX();
            mSavedRotationY = cl.getRotationY();
            final int newX = getScrollForPage(pageIndex);
            setScrollX(newX);
            cl.setTranslationX(0f);
            cl.setRotationY(0f);
        }
    }

    public void resetFinalScrollForPageChange(int pageIndex) {
        if (pageIndex >= 0) {
            CellLayout cl = (CellLayout) getChildAt(pageIndex);
            setScrollX(mSavedScrollX);
            cl.setTranslationX(mSavedTranslationX);
            cl.setRotationY(mSavedRotationY);
        }
    }

    public void getViewLocationRelativeToSelf(View v, int[] location) {
        getLocationInWindow(location);
        int x = location[0];
        int y = location[1];

        v.getLocationInWindow(location);
        int vX = location[0];
        int vY = location[1];

        location[0] = vX - x;
        location[1] = vY - y;
    }

    public void onDragEnter(DragObject d) {
        mDragEnforcer.onDragEnter();
        mCreateUserFolderOnDrop = false;
        mAddToExistingFolderOnDrop = false;

        mDropToLayout = null;
        CellLayout layout = getCurrentDropLayout();
        setCurrentDropLayout(layout);
        setCurrentDragOverlappingLayout(layout);

        // Because we don't have space in the Phone UI (the CellLayouts run to the edge) we
        // don't need to show the outlines
        if (LauncherAppState.getInstance().isScreenLarge()) {
            showOutlines();
        }
    }

    /** Return a rect that has the cellWidth/cellHeight (left, top), and
     * widthGap/heightGap (right, bottom) */
    static Rect getCellLayoutMetrics(Launcher launcher, int orientation) {
        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();

        Resources res = launcher.getResources();
        Display display = launcher.getWindowManager().getDefaultDisplay();
        Point smallestSize = new Point();
        Point largestSize = new Point();
        display.getCurrentSizeRange(smallestSize, largestSize);
        // The cells of a page without bars, as the user set them (WorkspaceGrid)
        final SharedPreferences gridPrefs = HomePrefs.of(launcher);
        int countX = WorkspaceGrids.columns(gridPrefs, orientation == CellLayout.LANDSCAPE);
        int countY = WorkspaceGrids.rows(gridPrefs, orientation == CellLayout.LANDSCAPE);
        int gridSetting = WorkspaceGrids.longCells(gridPrefs) * 100 + WorkspaceGrids.shortCells(gridPrefs);
        if (gridSetting != sCellLayoutMetricsGrid) {
            sCellLayoutMetricsGrid = gridSetting;
            mLandscapeCellLayoutMetrics = null;
            mPortraitCellLayoutMetrics = null;
        }
        int constrainedLongEdge = largestSize.y;
        int constrainedShortEdge = smallestSize.y;
        if (orientation == CellLayout.LANDSCAPE) {
            if (mLandscapeCellLayoutMetrics == null) {
                Rect padding = grid.getWorkspacePadding(CellLayout.LANDSCAPE);
                int width = constrainedLongEdge - padding.left - padding.right;
                int height = constrainedShortEdge - padding.top - padding.bottom;
                mLandscapeCellLayoutMetrics = new Rect();
                mLandscapeCellLayoutMetrics.set(
                        grid.calculateCellWidth(width, countX),
                        grid.calculateCellHeight(height, countY), 0, 0);
            }
            return mLandscapeCellLayoutMetrics;
        } else if (orientation == CellLayout.PORTRAIT) {
            if (mPortraitCellLayoutMetrics == null) {
                Rect padding = grid.getWorkspacePadding(CellLayout.PORTRAIT);
                int width = constrainedShortEdge - padding.left - padding.right;
                int height = constrainedLongEdge - padding.top - padding.bottom;
                mPortraitCellLayoutMetrics = new Rect();
                mPortraitCellLayoutMetrics.set(
                        grid.calculateCellWidth(width, countX),
                        grid.calculateCellHeight(height, countY), 0, 0);
            }
            return mPortraitCellLayoutMetrics;
        }
        return null;
    }

    public void onDragExit(DragObject d) {
        mDragEnforcer.onDragExit();

        // Here we store the final page that will be dropped to, if the workspace in fact
        // receives the drop
        if (mInScrollArea) {
            if (isPageMoving()) {
                // If the user drops while the page is scrolling, we should use that page as the
                // destination instead of the page that is being hovered over.
                mDropToLayout = (CellLayout) getPageAt(getNextPage());
            } else {
                mDropToLayout = mDragOverlappingLayout;
            }
        } else {
            mDropToLayout = mDragTargetLayout;
        }

        if (mDragMode == DRAG_MODE_CREATE_FOLDER) {
            mCreateUserFolderOnDrop = true;
        } else if (mDragMode == DRAG_MODE_ADD_TO_FOLDER) {
            mAddToExistingFolderOnDrop = true;
        }

        // Reset the scroll area and previous drag target
        onResetScrollArea();
        setCurrentDropLayout(null);
        setCurrentDragOverlappingLayout(null);

        mSpringLoadedDragController.cancel();

        if (!mIsPageMoving) {
            hideOutlines();
        }
    }

    void setCurrentDropLayout(CellLayout layout) {
        if (mDragTargetLayout != null) {
            mDragTargetLayout.revertTempState();
            mDragTargetLayout.onDragExit();
        }
        mDragTargetLayout = layout;
        if (mDragTargetLayout != null) {
            mDragTargetLayout.onDragEnter();
        }
        cleanupReorder(true);
        cleanupFolderCreation();
        setCurrentDropOverCell(-1, -1);
    }

    void setCurrentDragOverlappingLayout(CellLayout layout) {
        if (mDragOverlappingLayout != null) {
            mDragOverlappingLayout.setIsDragOverlapping(false);
        }
        mDragOverlappingLayout = layout;
        if (mDragOverlappingLayout != null) {
            mDragOverlappingLayout.setIsDragOverlapping(true);
        }
        invalidate();
    }

    void setCurrentDropOverCell(int x, int y) {
        if (x != mDragOverX || y != mDragOverY) {
            mDragOverX = x;
            mDragOverY = y;
            setDragMode(DRAG_MODE_NONE);
        }
    }

    void setDragMode(int dragMode) {
        if (dragMode != mDragMode) {
            if (dragMode == DRAG_MODE_NONE) {
                cleanupAddToFolder();
                // We don't want to cancel the re-order alarm every time the target cell changes
                // as this feels to slow / unresponsive.
                cleanupReorder(false);
                cleanupFolderCreation();
            } else if (dragMode == DRAG_MODE_ADD_TO_FOLDER) {
                cleanupReorder(true);
                cleanupFolderCreation();
            } else if (dragMode == DRAG_MODE_CREATE_FOLDER) {
                cleanupAddToFolder();
                cleanupReorder(true);
            } else if (dragMode == DRAG_MODE_REORDER) {
                cleanupAddToFolder();
                cleanupFolderCreation();
            }
            mDragMode = dragMode;
        }
    }

    private void cleanupFolderCreation() {
        if (mDragFolderRingAnimator != null) {
            mDragFolderRingAnimator.animateToNaturalState();
            mDragFolderRingAnimator = null;
        }
        mFolderCreationAlarm.setOnAlarmListener(null);
        mFolderCreationAlarm.cancelAlarm();
    }

    private void cleanupAddToFolder() {
        if (mDragOverFolderIcon != null) {
            mDragOverFolderIcon.onDragExit(null);
            mDragOverFolderIcon = null;
        }
    }

    private void cleanupReorder(boolean cancelAlarm) {
        // Any pending reorders are canceled
        if (cancelAlarm) {
            mReorderAlarm.cancelAlarm();
        }
        mLastReorderX = -1;
        mLastReorderY = -1;
    }

   /*
    *
    * Convert the 2D coordinate xy from the parent View's coordinate space to this CellLayout's
    * coordinate space. The argument xy is modified with the return result.
    *
    * if cachedInverseMatrix is not null, this method will just use that matrix instead of
    * computing it itself; we use this to avoid redundant matrix inversions in
    * findMatchingPageForDragOver
    *
    */
   void mapPointFromSelfToChild(View v, float[] xy, Matrix cachedInverseMatrix) {
       xy[0] = xy[0] - v.getLeft();
       xy[1] = xy[1] - v.getTop();
   }

   boolean isPointInSelfOverHotseat(int x, int y, Rect r) {
       if (r == null) {
           r = new Rect();
       }
       mTempPt[0] = x;
       mTempPt[1] = y;
       mLauncher.getDragLayer().getDescendantCoordRelativeToSelf(this, mTempPt, true);

       LauncherAppState app = LauncherAppState.getInstance();
       DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
       r = grid.getHotseatRect();
       if (r.contains(mTempPt[0], mTempPt[1])) {
           return true;
       }
       return false;
   }

   void mapPointFromSelfToHotseatLayout(Hotseat hotseat, float[] xy) {
       mTempPt[0] = (int) xy[0];
       mTempPt[1] = (int) xy[1];
       mLauncher.getDragLayer().getDescendantCoordRelativeToSelf(this, mTempPt, true);
       mLauncher.getDragLayer().mapCoordInSelfToDescendent(hotseat.getLayout(), mTempPt);

       xy[0] = mTempPt[0];
       xy[1] = mTempPt[1];
   }

   /*
    *
    * Convert the 2D coordinate xy from this CellLayout's coordinate space to
    * the parent View's coordinate space. The argument xy is modified with the return result.
    *
    */
   void mapPointFromChildToSelf(View v, float[] xy) {
       xy[0] += v.getLeft();
       xy[1] += v.getTop();
   }

   static private float squaredDistance(float[] point1, float[] point2) {
        float distanceX = point1[0] - point2[0];
        float distanceY = point2[1] - point2[1];
        return distanceX * distanceX + distanceY * distanceY;
   }

    /*
     *
     * This method returns the CellLayout that is currently being dragged to. In order to drag
     * to a CellLayout, either the touch point must be directly over the CellLayout, or as a second
     * strategy, we see if the dragView is overlapping any CellLayout and choose the closest one
     *
     * Return null if no CellLayout is currently being dragged over
     *
     */
    private CellLayout findMatchingPageForDragOver(
            DragView dragView, float originX, float originY, boolean exact) {
        // We loop through all the screens (ie CellLayouts) and see which ones overlap
        // with the item being dragged and then choose the one that's closest to the touch point
        final int screenCount = getChildCount();
        CellLayout bestMatchingScreen = null;
        float smallestDistSoFar = Float.MAX_VALUE;

        for (int i = 0; i < screenCount; i++) {
            // The custom content screen is not a valid drag over option
            if (mScreenOrder.get(i) == CUSTOM_CONTENT_SCREEN_ID) {
                continue;
            }

            CellLayout cl = (CellLayout) getChildAt(i);

            final float[] touchXy = {originX, originY};
            // Transform the touch coordinates to the CellLayout's local coordinates
            // If the touch point is within the bounds of the cell layout, we can return immediately
            cl.getMatrix().invert(mTempInverseMatrix);
            mapPointFromSelfToChild(cl, touchXy, mTempInverseMatrix);

            if (touchXy[0] >= 0 && touchXy[0] <= cl.getWidth() &&
                    touchXy[1] >= 0 && touchXy[1] <= cl.getHeight()) {
                return cl;
            }

            if (!exact) {
                // Get the center of the cell layout in screen coordinates
                final float[] cellLayoutCenter = mTempCellLayoutCenterCoordinates;
                cellLayoutCenter[0] = cl.getWidth()/2;
                cellLayoutCenter[1] = cl.getHeight()/2;
                mapPointFromChildToSelf(cl, cellLayoutCenter);

                touchXy[0] = originX;
                touchXy[1] = originY;

                // Calculate the distance between the center of the CellLayout
                // and the touch point
                float dist = squaredDistance(touchXy, cellLayoutCenter);

                if (dist < smallestDistSoFar) {
                    smallestDistSoFar = dist;
                    bestMatchingScreen = cl;
                }
            }
        }
        return bestMatchingScreen;
    }

    // This is used to compute the visual center of the dragView. This point is then
    // used to visualize drop locations and determine where to drop an item. The idea is that
    // the visual center represents the user's interpretation of where the item is, and hence
    // is the appropriate point to use when determining drop location.
    private float[] getDragViewVisualCenter(int x, int y, int xOffset, int yOffset,
            DragView dragView, float[] recycle) {
        float res[];
        if (recycle == null) {
            res = new float[2];
        } else {
            res = recycle;
        }

        // First off, the drag view has been shifted in a way that is not represented in the
        // x and y values or the x/yOffsets. Here we account for that shift.
        x += getResources().getDimensionPixelSize(R.dimen.dragViewOffsetX);
        y += getResources().getDimensionPixelSize(R.dimen.dragViewOffsetY);

        // These represent the visual top and left of drag view if a dragRect was provided.
        // If a dragRect was not provided, then they correspond to the actual view left and
        // top, as the dragRect is in that case taken to be the entire dragView.
        // R.dimen.dragViewOffsetY.
        int left = x - xOffset;
        int top = y - yOffset;

        // In order to find the visual center, we shift by half the dragRect
        res[0] = left + dragView.getDragRegion().width() / 2;
        res[1] = top + dragView.getDragRegion().height() / 2;

        return res;
    }

    private boolean isDragWidget(DragObject d) {
        return (d.dragInfo instanceof LauncherAppWidgetInfo ||
                d.dragInfo instanceof PendingAddWidgetInfo);
    }
    private boolean isExternalDragWidget(DragObject d) {
        return d.dragSource != this && isDragWidget(d);
    }

    public void onDragOver(DragObject d) {
        // Skip drag over events while we are dragging over side pages
        if (mInScrollArea || mIsSwitchingState || mState == State.SMALL) return;

        Rect r = new Rect();
        CellLayout layout = null;
        ItemInfo item = (ItemInfo) d.dragInfo;
        if (item == null) {
            mDragController.cancelDrag();
            return;
        }

        // Ensure that we have proper spans for the item that we are dropping
        if (item.spanX < 0 || item.spanY < 0) throw new RuntimeException("Improper spans found");
        mDragViewVisualCenter = getDragViewVisualCenter(d.x, d.y, d.xOffset, d.yOffset,
            d.dragView, mDragViewVisualCenter);

        final View child = (mDragInfo == null) ? null : mDragInfo.cell;
        // Identify whether we have dragged over a side page
        if (isSmall()) {
            if (mLauncher.getHotseat() != null && !isExternalDragWidget(d)) {
                if (isPointInSelfOverHotseat(d.x, d.y, r)) {
                    layout = mLauncher.getHotseat().getLayout();
                }
            }
            if (layout == null) {
                layout = findMatchingPageForDragOver(d.dragView, d.x, d.y, false);
            }
            if (layout != mDragTargetLayout) {
                setCurrentDropLayout(layout);
                setCurrentDragOverlappingLayout(layout);

                boolean isInSpringLoadedMode = (mState == State.SPRING_LOADED);
                if (isInSpringLoadedMode) {
                    if (mLauncher.isHotseatLayout(layout)) {
                        mSpringLoadedDragController.cancel();
                    } else {
                        mSpringLoadedDragController.setAlarm(mDragTargetLayout);
                    }
                }
            }
        } else {
            // Test to see if we are over the hotseat otherwise just use the current page
            if (mLauncher.getHotseat() != null && !isDragWidget(d)) {
                if (isPointInSelfOverHotseat(d.x, d.y, r)) {
                    layout = mLauncher.getHotseat().getLayout();
                }
            }
            if (layout == null) {
                layout = getCurrentDropLayout();
            }
            if (layout != mDragTargetLayout) {
                setCurrentDropLayout(layout);
                setCurrentDragOverlappingLayout(layout);
            }
        }

        // Handle the drag over
        if (mDragTargetLayout != null) {
            // We want the point to be mapped to the dragTarget.
            if (mLauncher.isHotseatLayout(mDragTargetLayout)) {
                mapPointFromSelfToHotseatLayout(mLauncher.getHotseat(), mDragViewVisualCenter);
            } else {
                mapPointFromSelfToChild(mDragTargetLayout, mDragViewVisualCenter, null);
            }

            ItemInfo info = (ItemInfo) d.dragInfo;
            // A drawer app follows the pointer. Only its drop outline tracks the grid,
            // including when a delayed reorder makes space for it.
            boolean snapPicture = !(item instanceof AppInfo);
            Rect slot = snappedSlot(mDragTargetLayout, item, child);
            if (slot != null) {
                useSnappedSlot(slot, null);
                setCurrentDropOverCell(mTargetCell[0], mTargetCell[1]);
                setDragMode(DRAG_MODE_NONE);
                cleanupReorder(true);
                cleanupFolderCreation();
                mDragTargetLayout.revertTempState();
                int halfCell = HalfGrid.flags(slot.left, slot.top);
                mDragTargetLayout.visualizeDropLocation(child, mDragOutline,
                        (int) mDragViewVisualCenter[0], (int) mDragViewVisualCenter[1],
                        mTargetCell[0], mTargetCell[1], item.spanX, item.spanY, false,
                        d.dragView.getDragVisualizeOffset(), d.dragView.getDragRegion(),
                        halfCell);
                if (snapPicture) snapDragPicture(mDragTargetLayout, d.dragView);
                return;
            }

            // The item's minimum, never larger than the size it has (DropSpan)
            int minSpanX = DropSpan.min(item.minSpanX, item.spanX);
            int minSpanY = DropSpan.min(item.minSpanY, item.spanY);

            mTargetCell = findNearestArea((int) mDragViewVisualCenter[0],
                    (int) mDragViewVisualCenter[1], minSpanX, minSpanY,
                    mDragTargetLayout, mTargetCell);
            int reorderX = mTargetCell[0];
            int reorderY = mTargetCell[1];

            float targetCellDistance = mDragTargetLayout.folderTargetDistance(
                    mDragViewVisualCenter[0], mDragViewVisualCenter[1], mTargetCell);

            setCurrentDropOverCell(mTargetCell[0], mTargetCell[1]);
            final View dragOverView = mDragTargetLayout.getChildAt(mTargetCell[0],
                    mTargetCell[1]);

            manageFolderFeedback(info, mDragTargetLayout, mTargetCell,
                    targetCellDistance, dragOverView);

            boolean nearestDropOccupied = mDragTargetLayout.isNearestDropLocationOccupied((int)
                    mDragViewVisualCenter[0], (int) mDragViewVisualCenter[1], item.spanX,
                    item.spanY, child, mTargetCell);

            // "Allow widgets to overlap": a widget of the page goes exactly where it is let go, over whatever lies
            // there (FreeformWidgets.placeOnDrop): nothing is pushed aside while it moves, and no cells are outlined,
            // the dragged widget itself shows where it lands
            boolean widgetOverlap = child instanceof LauncherAppWidgetHostView
                    && !mLauncher.isHotseatLayout(mDragTargetLayout) && FreeformWidgets.overlapOn(mLauncher);
            if (widgetOverlap) {
                mReorderAlarm.cancelAlarm();
                mDragTargetLayout.revertTempState();
                if (mDragTargetLayout.dropDragOutlinesNow()) {
                    Log.i(TAG, "onDragOver(): an outline was seen under an overlapping widget, dropped");
                }
            } else if (!nearestDropOccupied) {
                mDragTargetLayout.visualizeDropLocation(child, mDragOutline,
                        (int) mDragViewVisualCenter[0], (int) mDragViewVisualCenter[1],
                        mTargetCell[0], mTargetCell[1], item.spanX, item.spanY, false,
                        d.dragView.getDragVisualizeOffset(), d.dragView.getDragRegion());
            } else if ((mDragMode == DRAG_MODE_NONE || mDragMode == DRAG_MODE_REORDER)
                    && !mReorderAlarm.alarmPending() && (mLastReorderX != reorderX ||
                    mLastReorderY != reorderY)) {

                // Otherwise, if we aren't adding to or creating a folder and there's no pending
                // reorder, then we schedule a reorder
                mDragTargetLayout.clearDragOutlines();
                ReorderAlarmListener listener = new ReorderAlarmListener(snapPicture && usesSnap(mDragTargetLayout, item),
                        minSpanX, minSpanY, item.spanX, item.spanY, d.dragView, child);
                mReorderAlarm.setOnAlarmListener(listener);
                mReorderAlarm.setAlarm(REORDER_TIMEOUT);
            }

            if (snapPicture && (!nearestDropOccupied || mDragMode == DRAG_MODE_REORDER)
                    && usesSnap(mDragTargetLayout, item)) {
                snapDragPicture(mDragTargetLayout, d.dragView);
            }

            if (mDragMode == DRAG_MODE_CREATE_FOLDER || mDragMode == DRAG_MODE_ADD_TO_FOLDER ||
                    !nearestDropOccupied) {
                if (mDragTargetLayout != null) {
                    mDragTargetLayout.revertTempState();
                }
            }
        }
    }

    private void manageFolderFeedback(ItemInfo info, CellLayout targetLayout,
            int[] targetCell, float distance, View dragOverView) {
        boolean userFolderPending = willCreateUserFolder(info, targetLayout, targetCell, distance,
                false);

        if (mDragMode == DRAG_MODE_NONE && userFolderPending &&
                !mFolderCreationAlarm.alarmPending()) {
            mFolderCreationAlarm.setOnAlarmListener(new
                    FolderCreationAlarmListener(targetLayout, targetCell[0], targetCell[1]));
            mFolderCreationAlarm.setAlarm(FOLDER_CREATION_TIMEOUT);
            return;
        }

        boolean willAddToFolder =
                willAddToExistingUserFolder(info, targetLayout, targetCell, distance);

        if (willAddToFolder && mDragMode == DRAG_MODE_NONE) {
            mDragOverFolderIcon = ((FolderIcon) dragOverView);
            mDragOverFolderIcon.onDragEnter(info);
            if (targetLayout != null) {
                targetLayout.clearDragOutlines();
            }
            setDragMode(DRAG_MODE_ADD_TO_FOLDER);
            return;
        }

        if (mDragMode == DRAG_MODE_ADD_TO_FOLDER && !willAddToFolder) {
            setDragMode(DRAG_MODE_NONE);
        }
        if (mDragMode == DRAG_MODE_CREATE_FOLDER && !userFolderPending) {
            setDragMode(DRAG_MODE_NONE);
        }

        return;
    }

    class FolderCreationAlarmListener implements OnAlarmListener {
        CellLayout layout;
        int cellX;
        int cellY;

        public FolderCreationAlarmListener(CellLayout layout, int cellX, int cellY) {
            this.layout = layout;
            this.cellX = cellX;
            this.cellY = cellY;
        }

        public void onAlarm(Alarm alarm) {
            if (mDragFolderRingAnimator != null) {
                // This shouldn't happen ever, but just in case, make sure we clean up the mess.
                mDragFolderRingAnimator.animateToNaturalState();
            }
            mDragFolderRingAnimator = new FolderRingAnimator(mLauncher, null);
            mDragFolderRingAnimator.setCell(cellX, cellY);
            mDragFolderRingAnimator.setCellLayout(layout);
            mDragFolderRingAnimator.animateToAcceptState();
            layout.showFolderAccept(mDragFolderRingAnimator);
            layout.clearDragOutlines();
            setDragMode(DRAG_MODE_CREATE_FOLDER);
        }
    }

    class ReorderAlarmListener implements OnAlarmListener {
        final boolean snap;
        int minSpanX, minSpanY, spanX, spanY;
        DragView dragView;
        View child;

        public ReorderAlarmListener(boolean snap, int minSpanX, int minSpanY, int spanX,
                int spanY, DragView dragView, View child) {
            this.snap = snap;
            this.minSpanX = minSpanX;
            this.minSpanY = minSpanY;
            this.spanX = spanX;
            this.spanY = spanY;
            this.child = child;
            this.dragView = dragView;
        }

        public void onAlarm(Alarm alarm) {
            int[] resultSpan = new int[2];
            mTargetCell = findNearestArea((int) mDragViewVisualCenter[0],
                    (int) mDragViewVisualCenter[1], minSpanX, minSpanY, mDragTargetLayout,
                    mTargetCell);
            mLastReorderX = mTargetCell[0];
            mLastReorderY = mTargetCell[1];

            mTargetCell = mDragTargetLayout.createArea((int) mDragViewVisualCenter[0],
                (int) mDragViewVisualCenter[1], minSpanX, minSpanY, spanX, spanY,
                child, mTargetCell, resultSpan, CellLayout.MODE_DRAG_OVER);

            if (mTargetCell[0] < 0 || mTargetCell[1] < 0) {
                mDragTargetLayout.revertTempState();
            } else {
                setDragMode(DRAG_MODE_REORDER);
            }

            boolean resize = resultSpan[0] != spanX || resultSpan[1] != spanY;
            mDragTargetLayout.visualizeDropLocation(child, mDragOutline,
                (int) mDragViewVisualCenter[0], (int) mDragViewVisualCenter[1],
                mTargetCell[0], mTargetCell[1], resultSpan[0], resultSpan[1], resize,
                dragView.getDragVisualizeOffset(), dragView.getDragRegion());
            if (snap) snapDragPicture(mDragTargetLayout, dragView);
        }
    }

    @Override
    public void getHitRectRelativeToDragLayer(Rect outRect) {
        // We want the workspace to have the whole area of the display (it will find the correct
        // cell layout to drop to in the existing drag/drop logic.
        mLauncher.getDragLayer().getDescendantRectRelativeToSelf(this, outRect);
    }

    /**
     * Add the item specified by dragInfo to the given layout.
     * @return true if successful
     */
    public boolean addExternalItemToScreen(ItemInfo dragInfo, CellLayout layout) {
        if (dragInfo instanceof DrawerFolderItem folder && !folder.canCopy()) return false;
        if (layout.findCellForSpan(mTempEstimate, dragInfo.spanX, dragInfo.spanY)) {
            onDropExternal(dragInfo.dropPos, (ItemInfo) dragInfo, (CellLayout) layout, false);
            return true;
        }
        mLauncher.showOutOfSpaceMessage(mLauncher.isHotseatLayout(layout));
        return false;
    }

    private void onDropExternal(int[] touchXY, Object dragInfo,
            CellLayout cellLayout, boolean insertAtFirst) {
        onDropExternal(touchXY, dragInfo, cellLayout, insertAtFirst, null);
    }

    /**
     * Drop an item that didn't originate on one of the workspace screens.
     * It may have come from Launcher (e.g. from all apps or customize), or it may have
     * come from another app altogether.
     *
     * NOTE: This can also be called when we are outside of a drag event, when we want
     * to add an item to one of the workspace screens.
     */
    private void onDropExternal(final int[] touchXY, final Object dragInfo,
            final CellLayout cellLayout, boolean insertAtFirst, DragObject d) {
        final Runnable exitSpringLoadedRunnable = new Runnable() {
            @Override
            public void run() {
                mLauncher.exitSpringLoadedDragModeDelayed(true, false, null);
            }
        };

        ItemInfo info = null;
        if (dragInfo instanceof Intent) {
            // Convert Intent to ShortcutInfo via ResolveInfo and AppInfo
            Intent intent = (Intent) dragInfo;
            PackageManager pm = mLauncher.getPackageManager();
            ResolveInfo resolveInfo = pm.resolveActivity(intent, 0);
            if (resolveInfo != null) {
                // Create AppInfo using ResolveInfo
                AppInfo appInfo = new AppInfo(pm, resolveInfo, mIconCache, new HashMap<>());
                // Create ShortcutInfo from AppInfo
                ShortcutInfo shortcutInfo = new ShortcutInfo(appInfo);
                // Set the icon using IconCache
                Bitmap icon = mIconCache.getIcon(intent);
                shortcutInfo.setIcon(icon);
                info = shortcutInfo;
            } else {
                Log.e(TAG, "Could not resolve intent: " + intent);
                return;
            }
        } else if (dragInfo instanceof ItemInfo) {
            info = (ItemInfo) dragInfo;
        } else {
            Log.e(TAG, "Invalid dragInfo type: " + dragInfo.getClass().getSimpleName());
            return;
        }

        int spanX = info.spanX;
        int spanY = info.spanY;
        if (mDragInfo != null) {
            spanX = mDragInfo.spanX;
            spanY = mDragInfo.spanY;
        }

        final long container = mLauncher.isHotseatLayout(cellLayout) ?
                LauncherSettings.Favorites.CONTAINER_HOTSEAT :
                    LauncherSettings.Favorites.CONTAINER_DESKTOP;
        final long screenId = screenIdForDrop(cellLayout);
        if (!mLauncher.isHotseatLayout(cellLayout)
                && screenId != getScreenIdForPageIndex(mCurrentPage)
                && mState != State.SPRING_LOADED) {
            snapToScreenId(screenId, null);
        }

        Rect slot = null;
        if (d != null) {
            slot = snappedSlot(cellLayout, info, null);
        } else if (touchXY != null && usesSnap(cellLayout, info)) {
            slot = cellLayout.snappedSlot(touchXY[0], touchXY[1], info.spanX, info.spanY, null);
        }
        int halfCell = slot == null ? 0 : HalfGrid.flags(slot.left, slot.top);
        if (info instanceof PendingAddItemInfo) {
            final PendingAddItemInfo pendingInfo = (PendingAddItemInfo) dragInfo;
            if (container == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                holdScreenForAdd(screenId);
            }

            boolean findNearestVacantCell = true;
            if (slot == null && pendingInfo.itemType == LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT) {
                mTargetCell = findNearestArea((int) touchXY[0], (int) touchXY[1], spanX, spanY,
                        cellLayout, mTargetCell);
                float distance = cellLayout.folderTargetDistance(mDragViewVisualCenter[0],
                        mDragViewVisualCenter[1], mTargetCell);
                if (willCreateUserFolder((ItemInfo) d.dragInfo, cellLayout, mTargetCell,
                        distance, true) || willAddToExistingUserFolder((ItemInfo) d.dragInfo,
                                cellLayout, mTargetCell, distance)) {
                    findNearestVacantCell = false;
                } else {
                    promptFolderFullIfNecessary(cellLayout, mTargetCell, pendingInfo);
                }
            }

            final ItemInfo item = (ItemInfo) d.dragInfo;
            boolean updateWidgetSize = false;
            if (findNearestVacantCell) {
                // The item's minimum, never larger than the size it has (DropSpan)
                int minSpanX = DropSpan.min(item.minSpanX, item.spanX);
                int minSpanY = DropSpan.min(item.minSpanY, item.spanY);
                int[] resultSpan = new int[2];
                if (slot != null) {
                    cellLayout.revertTempState();
                    useSnappedSlot(slot, resultSpan);
                } else if (pendingInfo.itemType == LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET
                        && container == LauncherSettings.Favorites.CONTAINER_DESKTOP
                        && FreeformWidgets.overlapOn(mLauncher)) {
                    // "Allow widgets to overlap": the widget goes to the cells nearest to the drop, nothing is pushed aside
                    mTargetCell = findNearestArea((int) mDragViewVisualCenter[0], (int) mDragViewVisualCenter[1],
                            info.spanX, info.spanY, cellLayout, mTargetCell);
                    resultSpan[0] = info.spanX;
                    resultSpan[1] = info.spanY;
                } else {
                    mTargetCell = cellLayout.createArea((int) mDragViewVisualCenter[0],
                            (int) mDragViewVisualCenter[1], minSpanX, minSpanY, info.spanX, info.spanY,
                            null, mTargetCell, resultSpan, CellLayout.MODE_ON_DROP_EXTERNAL);
                }

                if (mTargetCell[0] < 0 || mTargetCell[1] < 0) return;
                if (resultSpan[0] != item.spanX || resultSpan[1] != item.spanY) {
                    updateWidgetSize = true;
                }
                item.spanX = resultSpan[0];
                item.spanY = resultSpan[1];
            }

            pendingInfo.halfCell = halfCell;
            final int[] dropCell = mTargetCell.clone();
            Runnable onAnimationCompleteRunnable = new Runnable() {
                @Override
                public void run() {
                    // When dragging and dropping from customization tray, we deal with creating
                    // widgets/shortcuts/folders in a slightly different way
                    switch (pendingInfo.itemType) {
                    case LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET:
                        int span[] = new int[2];
                        span[0] = item.spanX;
                        span[1] = item.spanY;
                        mLauncher.addAppWidgetFromDrop((PendingAddWidgetInfo) pendingInfo,
                                container, screenId, dropCell, span, null);
                        break;
                    case LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT:
                        mLauncher.processShortcutFromDrop(pendingInfo.componentName,
                                container, screenId, dropCell, null, halfCell);
                        break;
                    default:
                        throw new IllegalStateException("Unknown item type: " +
                                pendingInfo.itemType);
                    }
                }
            };
            View finalView = pendingInfo.itemType == LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET
                    ? ((PendingAddWidgetInfo) pendingInfo).boundWidget : null;

            if (finalView instanceof AppWidgetHostView && updateWidgetSize) {
                AppWidgetHostView awhv = (AppWidgetHostView) finalView;
                AppWidgetResizeFrame.updateWidgetSizeRanges(awhv, mLauncher, item.spanX,
                        item.spanY);
            }

            int animationStyle = ANIMATE_INTO_POSITION_AND_DISAPPEAR;
            if (pendingInfo.itemType == LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET &&
                    ((PendingAddWidgetInfo) pendingInfo).info.configure != null) {
                animationStyle = ANIMATE_INTO_POSITION_AND_REMAIN;
            }
            animateWidgetDrop(info, cellLayout, d.dragView, onAnimationCompleteRunnable,
                    animationStyle, finalView, true);
        } else {
            // Do not allocate ids, copy preferences or create views for a cancelled drag.
            DrawerFolderItem sourceFolder = info instanceof DrawerFolderItem source ? source : null;
            View view = null;

            switch (info.itemType) {
            case LauncherSettings.Favorites.ITEM_TYPE_APPLICATION:
            case LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT:
                if (info.container == NO_ID && info instanceof AppInfo) {
                    // Came from all apps -- make a copy
                    info = new ShortcutInfo((AppInfo) info);
                }
                // Ensure we're using the converted ShortcutInfo for Intent case
                view = mLauncher.createShortcut(R.layout.application, cellLayout, (ShortcutInfo) info);
                view.setTag(info); // Explicitly set the correct tag
                break;
            case LauncherSettings.Favorites.ITEM_TYPE_FOLDER:
                if (sourceFolder == null) {
                    view = FolderIcon.fromXml(R.layout.folder_icon, mLauncher, cellLayout,
                            (FolderInfo) info, mIconCache);
                }
                break;
            default:
                throw new IllegalStateException("Unknown item type: " + info.itemType);
            }

            // First we find the cell nearest to point at which the item is
            // dropped, without any consideration to whether there is an item there.
            if (sourceFolder == null && slot == null && touchXY != null) {
                mTargetCell = findNearestArea((int) touchXY[0], (int) touchXY[1], spanX, spanY,
                        cellLayout, mTargetCell);
                float distance = cellLayout.folderTargetDistance(mDragViewVisualCenter[0],
                        mDragViewVisualCenter[1], mTargetCell);
                d.postAnimationRunnable = exitSpringLoadedRunnable;
                if (createUserFolderIfNecessary(view, container, cellLayout, mTargetCell, distance,
                        true, d.dragView, d.postAnimationRunnable)) {
                    return;
                }
                if (addToExistingFolderIfNecessary(view, cellLayout, mTargetCell, distance, d,
                        true)) {
                    return;
                }  else {
                    promptFolderFullIfNecessary(cellLayout, mTargetCell, info);
                }
            }

            if (slot != null) {
                cellLayout.revertTempState();
                useSnappedSlot(slot, null);
            } else if (touchXY != null) {
                // when dragging and dropping, just find the closest free spot
                mTargetCell = cellLayout.createArea((int) mDragViewVisualCenter[0],
                        (int) mDragViewVisualCenter[1], 1, 1, 1, 1,
                        null, mTargetCell, null, CellLayout.MODE_ON_DROP_EXTERNAL);
            } else {
                if (!cellLayout.findCellForSpan(mTargetCell, 1, 1)) return;
            }
            if (mTargetCell[0] < 0 || mTargetCell[1] < 0) return;
            if (sourceFolder != null) {
                if (!sourceFolder.canCopy()) return;
                FolderInfo copy = DrawerFolderCopy.create(mLauncher, sourceFolder,
                        LauncherAppState.getLauncherProvider()::generateNewItemId);
                info = copy;
                view = FolderIcon.fromXml(R.layout.folder_icon, mLauncher, cellLayout, copy, mIconCache);
            }
            info.halfCell = halfCell;
            addInScreen(view, container, screenId, mTargetCell[0], mTargetCell[1], info.spanX,
                    info.spanY, insertAtFirst);
            if (sourceFolder != null && view.getParent() == null) {
                DrawerFolderCopy.discard(mLauncher, (FolderInfo) info);
                mLauncher.showOutOfSpaceMessage(mLauncher.isHotseatLayout(cellLayout));
                return;
            }
            cellLayout.onDropChild(view);
            CellLayout.LayoutParams lp = (CellLayout.LayoutParams) view.getLayoutParams();
            cellLayout.getShortcutsAndWidgets().measureChild(view);

            if (sourceFolder != null) {
                mLauncher.saveDrawerFolder((FolderInfo) info, container, screenId, lp.cellX, lp.cellY);
            } else {
                LauncherModel.addOrMoveItemInDatabase(mLauncher, info, container, screenId,
                        lp.cellX, lp.cellY);
            }

            if (d != null && d.dragView != null) {
                // We wrap the animation call in the temporary set and reset of the current
                // cellLayout to its final transform -- this means we animate the drag view to
                // the correct final location.
                setFinalTransitionTransform(cellLayout);
                mLauncher.getDragLayer().animateViewIntoPosition(d.dragView, view,
                        exitSpringLoadedRunnable);
                resetTransitionTransform(cellLayout);
            }
        }
    }

    private String resolveTitle(Intent intent) {
        PackageManager pm = mLauncher.getPackageManager();
        ActivityInfo activityInfo = intent.resolveActivityInfo(pm, 0);
        return activityInfo != null ?
                activityInfo.loadLabel(pm).toString() :
                intent.getComponent().getClassName();
    }

    /** The widget drawn at its cells' size; null when that size is empty. */
    public Bitmap createWidgetBitmap(ItemInfo widgetInfo, View layout) {
        int[] unScaledSize = estimateItemSize(widgetInfo.spanX,
                widgetInfo.spanY, false);
        if (unScaledSize[0] <= 0 || unScaledSize[1] <= 0
                || unScaledSize[0] == Integer.MAX_VALUE || unScaledSize[1] == Integer.MAX_VALUE) {
            Log.w(TAG, "createWidgetBitmap: no size for a " + widgetInfo.spanX + "x"
                    + widgetInfo.spanY + " widget");
            return null;
        }
        int visibility = layout.getVisibility();
        layout.setVisibility(VISIBLE);

        int width = MeasureSpec.makeMeasureSpec(unScaledSize[0], MeasureSpec.EXACTLY);
        int height = MeasureSpec.makeMeasureSpec(unScaledSize[1], MeasureSpec.EXACTLY);
        Bitmap b = Bitmap.createBitmap(unScaledSize[0], unScaledSize[1],
                Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);

        layout.measure(width, height);
        layout.layout(0, 0, unScaledSize[0], unScaledSize[1]);
        layout.draw(c);
        c.setBitmap(null);
        layout.setVisibility(visibility);
        return b;
    }

    private void getFinalPositionForDropAnimation(int[] loc, float[] scaleXY,
            DragView dragView, CellLayout layout, ItemInfo info, int[] targetCell,
            boolean external, boolean scale) {

        // Try to resolve missing layout
        if (layout == null) {
            Log.w(TAG, "getFinalPositionForDropAnimation: layout is null. Trying to resolve from ItemInfo: container="
                    + info.container + " screenId=" + info.screenId);
            if (info.container == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                layout = getScreenWithId(info.screenId);
                if (layout == null && getChildCount() > 0) {
                    // fallback to first non-custom page
                    layout = (CellLayout) getChildAt(numCustomPages());
                    Log.w(TAG, "Falling back to page index " + numCustomPages());
                }
            } else if (info.container == LauncherSettings.Favorites.CONTAINER_HOTSEAT) {
                layout = mLauncher.getHotseat().getLayout();
            }
        }

        if (layout == null) {
            // Still null: abort animation in a safe way
            Log.e(TAG, "getFinalPositionForDropAnimation: Unable to resolve CellLayout; aborting drop animation");
            loc[0] = loc[1] = 0;
            scaleXY[0] = scaleXY[1] = 1f;
            return;
        }
 
        int spanX = info.spanX;
        int spanY = info.spanY;

        Rect r = estimateItemPosition(layout, targetCell[0], targetCell[1], spanX, spanY);
        layout.offsetForHalfCell(r, info.halfCell);
        loc[0] = r.left;
        loc[1] = r.top;

        setFinalTransitionTransform(layout);
        float cellLayoutScale =
                mLauncher.getDragLayer().getDescendantCoordRelativeToSelf(layout, loc, true);
        resetTransitionTransform(layout);

        float dragViewScaleX;
        float dragViewScaleY;
        if (scale) {
            dragViewScaleX = (1.0f * r.width()) / dragView.getMeasuredWidth();
            dragViewScaleY = (1.0f * r.height()) / dragView.getMeasuredHeight();
        } else {
            dragViewScaleX = 1f;
            dragViewScaleY = 1f;
        }

        // The animation will scale the dragView about its center, so we need to center about
        // the final location.
        loc[0] -= (dragView.getMeasuredWidth() - cellLayoutScale * r.width()) / 2;
        loc[1] -= (dragView.getMeasuredHeight() - cellLayoutScale * r.height()) / 2;

        scaleXY[0] = dragViewScaleX * cellLayoutScale;
        scaleXY[1] = dragViewScaleY * cellLayoutScale;
    }

    public void animateWidgetDrop(ItemInfo info, CellLayout cellLayout, DragView dragView,
            final Runnable onCompleteRunnable, int animationType, final View finalView,
            boolean external) {

        helpers.setWidgetDropPip(true);
        mainHandler.postDelayed(()-> {
            if (!helpers.isInOverviewMode()) {
                Log.d("animateWidgetDrop", "startMapPip");
                WindowUtil.startMapPip(false);
            }
        }, 250);

        Rect from = new Rect();
        mLauncher.getDragLayer().getViewRectRelativeToSelf(dragView, from);

        int[] finalPos = new int[2];
        float scaleXY[] = new float[2];
        boolean scalePreview = !(info instanceof PendingAddShortcutInfo);
        getFinalPositionForDropAnimation(finalPos, scaleXY, dragView, cellLayout, info, mTargetCell,
                external, scalePreview);

        Resources res = mLauncher.getResources();
        int duration = res.getInteger(R.integer.config_dropAnimMaxDuration) - 200;

        // In the case where we've prebound the widget, we remove it from the DragLayer
        if (finalView instanceof AppWidgetHostView && external) {
            Log.d(TAG, "6557954 Animate widget drop, final view is appWidgetHostView");
            mLauncher.getDragLayer().removeView(finalView);
        }
        Bitmap crossFadeBitmap = null;
        if ((animationType == ANIMATE_INTO_POSITION_AND_RESIZE || external) && finalView != null) {
            crossFadeBitmap = createWidgetBitmap(info, finalView);
        }
        if (crossFadeBitmap != null) {
            dragView.setCrossFadeBitmap(crossFadeBitmap);
            dragView.crossFade((int) (duration * 0.8f));
        } else if (info.itemType == LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET && external) {
            scaleXY[0] = scaleXY[1] = Math.min(scaleXY[0],  scaleXY[1]);
        }

        DragLayer dragLayer = mLauncher.getDragLayer();
        if (animationType == CANCEL_TWO_STAGE_WIDGET_DROP_ANIMATION) {
            mLauncher.getDragLayer().animateViewIntoPosition(dragView, finalPos, 0f, 0.1f, 0.1f,
                    DragLayer.ANIMATION_END_DISAPPEAR, onCompleteRunnable, duration);
        } else {
            int endStyle;
            if (animationType == ANIMATE_INTO_POSITION_AND_REMAIN) {
                endStyle = DragLayer.ANIMATION_END_REMAIN_VISIBLE;
            } else {
                endStyle = DragLayer.ANIMATION_END_DISAPPEAR;;
            }

            Runnable onComplete = new Runnable() {
                @Override
                public void run() {
                    if (finalView != null) {
                        finalView.setVisibility(VISIBLE);
                    }
                    if (onCompleteRunnable != null) {
                        onCompleteRunnable.run();
                    }
                }
            };
            dragLayer.animateViewIntoPosition(dragView, from.left, from.top, finalPos[0],
                    finalPos[1], 1, 1, 1, scaleXY[0], scaleXY[1], onComplete, endStyle,
                    duration, this);
        }  
    }

    public void setFinalTransitionTransform(CellLayout layout) {
        if (isSwitchingState()) {
            mCurrentScale = getScaleX();
            setScaleX(mNewScale);
            setScaleY(mNewScale);
        }
    }
    public void resetTransitionTransform(CellLayout layout) {
        if (isSwitchingState()) {
            setScaleX(mCurrentScale);
            setScaleY(mCurrentScale);
        }
    }

    /**
     * Return the current {@link CellLayout}, correctly picking the destination
     * screen while a scroll is in progress.
     */
    public CellLayout getCurrentDropLayout() {
        return (CellLayout) getChildAt(getNextPage());
    }

    /**
     * Return the current CellInfo describing our current drag; this method exists
     * so that Launcher can sync this object with the correct info when the activity is created/
     * destroyed
     *
     */
    public CellLayout.CellInfo getDragInfo() {
        return mDragInfo;
    }

    public int getRestorePage() {
        return getNextPage() - numCustomPages();
    }

    /**
     * Calculate the nearest cell where the given object would be dropped.
     *
     * pixelX and pixelY should be in the coordinate system of layout
     */
    private int[] findNearestArea(int pixelX, int pixelY,
            int spanX, int spanY, CellLayout layout, int[] recycle) {
        return layout.findNearestArea(
                pixelX, pixelY, spanX, spanY, recycle);
    }

    void setup(DragController dragController) {
        mSpringLoadedDragController = new SpringLoadedDragController(mLauncher);
        mDragController = dragController;
        if (mWindowToken != null) {
            // Already attached (a relaunch that kept its window): the token onAttachedToWindow() could not give
            dragController.setWindowToken(mWindowToken);
        }

        // hardware layers on children are enabled on startup, but should be disabled until
        // needed
        updateChildrenLayersEnabled(false);
        setWallpaperDimension();
    }

    /**
     * Called at the end of a drag which originated on the workspace.
     */
    public void onDropCompleted(final View target, final DragObject d,
            final boolean isFlingToDelete, final boolean success) {
        if (mDeferDropAfterUninstall) {
            mDeferredAction = new Runnable() {
                    public void run() {
                        onDropCompleted(target, d, isFlingToDelete, success);
                        mDeferredAction = null;
                    }
                };
            return;
        }

        boolean beingCalledAfterUninstall = mDeferredAction != null;

        if (success && !(beingCalledAfterUninstall && !mUninstallSuccessful)) {
            if (target != this && mDragInfo != null) {
                // If we move the item to anything not on the Workspace, check if any empty
                // screens need to be removed. If we dropped back on the workspace, this will
                // be done post drop animation.
                removeHomeItemView(mDragInfo.cell, "Workspace, onDropCompleted()");
            }
        } else if (mDragInfo != null) {
            CellLayout cellLayout;
            if (mLauncher.isHotseatLayout(target)) {
                cellLayout = mLauncher.getHotseat().getLayout();
            } else {
                cellLayout = getScreenWithId(mDragInfo.screenId);
            }
            if(cellLayout != null){
                cellLayout.onDropChild(mDragInfo.cell);
            }else{
                Log.w(TAG,"onDropCompleted: but cellLayout is null!");
            }
            /* @} */
        }
        if ((d.cancelled || (beingCalledAfterUninstall && !mUninstallSuccessful))
                && mDragInfo.cell != null) {
            mDragInfo.cell.setVisibility(VISIBLE);
        }
        mDragOutline = null;

        if (mDragInfo != null && mDragInfo.cell != null) {
            mDragInfo.cell = null;
        }
        mDragInfo = null;
    }

    /**
     * Takes an item's view off its page, as when it was dropped somewhere else (on Remove, in a folder): the view, its
     * drop target, and a page left empty by it. The item menu's Remove uses it too (round 35).
     */
    void removeHomeItemView(View cell, String reason) {
        CellLayout parentCell = getParentCellLayoutForView(cell);
        if (parentCell != null) {
            parentCell.removeView(cell);
        }
        if (cell instanceof DropTarget) {
            mDragController.removeDropTarget((DropTarget) cell);
        }
        triggerStripEmptyScreens(reason, true);
    }

    public void deferCompleteDropAfterUninstallActivity() {
        mDeferDropAfterUninstall = true;
    }

    /// maybe move this into a smaller part
    public void onUninstallActivityReturned(boolean success) {
        mDeferDropAfterUninstall = false;
        mUninstallSuccessful = success;
        if (mDeferredAction != null) {
            mDeferredAction.run();
        }
    }

    void updateItemLocationsInDatabase(CellLayout cl) {
        int count = cl.getShortcutsAndWidgets().getChildCount();

        if (!mLauncher.isHotseatLayout(cl) && !canResolveScreenId(cl)) {
            Log.w(TAG, "updateItemLocationsInDatabase: screen id not ready, skipping update");
            return;
        }

        long screenId = getIdForScreen(cl);
        int container = Favorites.CONTAINER_DESKTOP;

        if (mLauncher.isHotseatLayout(cl)) {
            screenId = -1;
            container = Favorites.CONTAINER_HOTSEAT;
        }

        for (int i = 0; i < count; i++) {
            View v = cl.getShortcutsAndWidgets().getChildAt(i);
            // Not every child is a launcher item (custom elements, views tagged with an Intent);
            // a plain cast threw ClassCastException here.
            if (!(v.getTag() instanceof ItemInfo)) {
                continue;
            }
            ItemInfo info = (ItemInfo) v.getTag();
            if (info.requiresDbUpdate) {
                info.requiresDbUpdate = false;
                LauncherModel.modifyItemInDatabase(mLauncher, info, container, screenId, info.cellX,
                        info.cellY, info.spanX, info.spanY);
            }
        }
    }

    ArrayList<ComponentName> getUniqueComponents(boolean stripDuplicates, ArrayList<ComponentName> duplicates) {
        ArrayList<ComponentName> uniqueIntents = new ArrayList<ComponentName>();
        getUniqueIntents((CellLayout) mLauncher.getHotseat().getLayout(), uniqueIntents, duplicates, false);
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            CellLayout cl = (CellLayout) getChildAt(i);
            getUniqueIntents(cl, uniqueIntents, duplicates, false);
        }
        return uniqueIntents;
    }

    void getUniqueIntents(CellLayout cl, ArrayList<ComponentName> uniqueIntents,
            ArrayList<ComponentName> duplicates, boolean stripDuplicates) {
        int count = cl.getShortcutsAndWidgets().getChildCount();

        ArrayList<View> children = new ArrayList<View>();
        for (int i = 0; i < count; i++) {
            View v = cl.getShortcutsAndWidgets().getChildAt(i);
            children.add(v);
        }

        for (int i = 0; i < count; i++) {
            View v = children.get(i);
            try {
                ItemInfo info = (ItemInfo) v.getTag();
                // Null check required as the AllApps button doesn't have an item info
                if (info instanceof ShortcutInfo) {
                    ShortcutInfo si = (ShortcutInfo) info;
                    ComponentName cn = si.intent.getComponent();

                    Uri dataUri = si.intent.getData();
                    // If dataUri is not null / empty or if this component isn't one that would
                    // have previously showed up in the AllApps list, then this is a widget-type
                    // shortcut, so ignore it.
                    if (dataUri != null && !dataUri.equals(Uri.EMPTY)) {
                        continue;
                    }

                    if (!uniqueIntents.contains(cn)) {
                        uniqueIntents.add(cn);
                    } else {
                        if (stripDuplicates) {
                            cl.removeViewInLayout(v);
                            LauncherModel.deleteItemFromDatabase(mLauncher, si);
                        }
                        if (duplicates != null) {
                            duplicates.add(cn);
                        }
                    }
                }
                if (v instanceof FolderIcon) {
                    FolderIcon fi = (FolderIcon) v;
                    // Reading the model should not inflate every unopened folder on upgrade.
                    FolderInfo folder = fi.getFolderInfo();
                    for (ShortcutInfo si : new ArrayList<>(folder.contents)) {
                        if (si.intent == null) continue;
                        ComponentName cn = si.intent.getComponent();
                        Uri dataUri = si.intent.getData();
                        if (dataUri != null && !dataUri.equals(Uri.EMPTY)) continue;
                        if (!uniqueIntents.contains(cn)) {
                            uniqueIntents.add(cn);
                        } else {
                            if (stripDuplicates) {
                                folder.remove(si);
                                LauncherModel.deleteItemFromDatabase(mLauncher, si);
                            }
                            if (duplicates != null) duplicates.add(cn);
                        }
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "ItemInfo error: " + e.getMessage());
            }
        }
    }

    void saveWorkspaceToDb() {
        saveWorkspaceScreenToDb((CellLayout) mLauncher.getHotseat().getLayout());
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            CellLayout cl = (CellLayout) getChildAt(i);
            saveWorkspaceScreenToDb(cl);
        }
    }

    void saveWorkspaceScreenToDb(CellLayout cl) {
        int count = cl.getShortcutsAndWidgets().getChildCount();

        if (!mLauncher.isHotseatLayout(cl) && !canResolveScreenId(cl)) {
            Log.w(TAG, "saveWorkspaceScreenToDb: screen id not ready, skipping screen");
            return;
        }

        long screenId = getIdForScreen(cl);
        int container = Favorites.CONTAINER_DESKTOP;

        Hotseat hotseat = mLauncher.getHotseat();
        if (mLauncher.isHotseatLayout(cl)) {
            screenId = -1;
            container = Favorites.CONTAINER_HOTSEAT;
        }

        for (int i = 0; i < count; i++) {
            View v = cl.getShortcutsAndWidgets().getChildAt(i);
            // Null for the AllApps button and for children that are not launcher items
            ItemInfo info = v.getTag() instanceof ItemInfo ? (ItemInfo) v.getTag() : null;
            if (info != null) {
                int cellX = info.cellX;
                int cellY = info.cellY;
                if (container == Favorites.CONTAINER_HOTSEAT) {
                    cellX = hotseat.getCellXFromOrder((int) info.screenId);
                    cellY = hotseat.getCellYFromOrder((int) info.screenId);
                }
                LauncherModel.addItemToDatabase(mLauncher, info, container, screenId, cellX,
                        cellY, false);
            }
            if (v instanceof FolderIcon) {
                FolderIcon fi = (FolderIcon) v;
                fi.getFolder().addItemLocationsInDatabase();
            }
        }
    }

    @Override
    public boolean supportsFlingToDelete() {
        return true;
    }

    @Override
    public void onFlingToDelete(DragObject d, int x, int y, PointF vec) {
        // Do nothing
    }

    @Override
    public void onFlingToDeleteCompleted() {
        // Do nothing
    }

    public boolean isDropEnabled() {
        return true;
    }

    @Override
    protected void onRestoreInstanceState(Parcelable state) {
        super.onRestoreInstanceState(state);
        Launcher.setScreen(mCurrentPage);
    }

    @Override
    protected void dispatchRestoreInstanceState(SparseArray<Parcelable> container) {
        // We don't dispatch restoreInstanceState to our children using this code path.
        // Some pages will be restored immediately as their items are bound immediately, and
        // others we will need to wait until after their items are bound.
        mSavedStates = container;
    }

    public void restoreInstanceStateForChild(int child) {
        if (mSavedStates != null) {
            mRestoredPages.add(child);
            CellLayout cl = (CellLayout) getChildAt(child);
            cl.restoreInstanceState(mSavedStates);
        }
    }

    public void restoreInstanceStateForRemainingPages() {
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            if (!mRestoredPages.contains(i)) {
                restoreInstanceStateForChild(i);
            }
        }
        mRestoredPages.clear();
        mSavedStates = null;
    }

    public android.graphics.drawable.Drawable previewBar(boolean horizontal) {
        PageBarGhost.Shot shot = horizontal ? PageBarGhost.record(overlayHorizontalBar)
                : mVerticalWindow == null ? null : mVerticalWindow.recordAtFullHeight();
        if (!horizontal && shot == null && workspaceView != null)
            shot = PageBarGhost.record(workspaceView.findViewById(R.id.rl_vertical_bar));
        if (shot == null) return null;
        if (shot.bitmap != null) return new android.graphics.drawable.BitmapDrawable(getResources(), shot.bitmap);
        android.graphics.Picture picture = shot.picture;
        return new android.graphics.drawable.PictureDrawable(picture) {
            @Override public void draw(Canvas canvas) {
                if (android.os.Build.VERSION.SDK_INT >= 28 && picture.requiresHardwareAcceleration()
                        && !canvas.isHardwareAccelerated()) return;
                canvas.drawPicture(picture, getBounds());
            }
        };
    }

    @Override protected boolean circularEnabled() {
        return getChildCount() > 1 && (mState == State.NORMAL || mState == State.OVERVIEW)
                && !isReordering(false) && !mIsDragOccuring && !hasExtraEmptyScreen()
                && mPrefs != null && mPrefs.getBoolean("infinite_scroll", false);
    }

    @Override
    public void scrollLeft() {
        if (!isSmall() && !mIsSwitchingState) {
            super.scrollLeft();
        }
        Folder openFolder = getOpenFolder();
        if (openFolder != null) {
            openFolder.completeDragExit();
        }
    }

    @Override
    public void scrollRight() {
        if (!isSmall() && !mIsSwitchingState) {
            super.scrollRight();
        }
        Folder openFolder = getOpenFolder();
        if (openFolder != null) {
            openFolder.completeDragExit();
        }
    }

    @Override
    public boolean onEnterScrollArea(int x, int y, int direction) {
        // Ignore the scroll area if we are dragging over the hot seat
        boolean isPortrait = !LauncherAppState.isScreenLandscape(getContext());
        if (mLauncher.getHotseat() != null && isPortrait) {
            Rect r = new Rect();
            mLauncher.getHotseat().getHitRect(r);
            if (r.contains(x, y)) {
                return false;
            }
        }

        boolean result = false;
        if (!isSmall() && !mIsSwitchingState && getOpenFolder() == null) {
            mInScrollArea = true;

            final int page = getNextPage() +
                       (direction == DragController.SCROLL_LEFT ? -1 : 1);
            // We always want to exit the current layout to ensure parity of enter / exit
            setCurrentDropLayout(null);

            if (0 <= page && page < getChildCount()) {
                // Ensure that we are not dragging over to the custom content screen
                if (getScreenIdForPageIndex(page) == CUSTOM_CONTENT_SCREEN_ID) {
                    return false;
                }

                CellLayout layout = (CellLayout) getChildAt(page);
                setCurrentDragOverlappingLayout(layout);

                // Workspace is responsible for drawing the edge glow on adjacent pages,
                // so we need to redraw the workspace when this may have changed.
                invalidate();
                result = true;
            }
        }
        return result;
    }

    @Override
    public boolean onExitScrollArea() {
        boolean result = false;
        if (mInScrollArea) {
            invalidate();
            CellLayout layout = getCurrentDropLayout();
            setCurrentDropLayout(layout);
            setCurrentDragOverlappingLayout(layout);

            result = true;
            mInScrollArea = false;
        }
        return result;
    }

    private void onResetScrollArea() {
        setCurrentDragOverlappingLayout(null);
        mInScrollArea = false;
    }

    /**
     * Returns a specific CellLayout
     */
    CellLayout getParentCellLayoutForView(View v) {
        ArrayList<CellLayout> layouts = getWorkspaceAndHotseatCellLayouts();
        for (CellLayout layout : layouts) {
            if (layout.getShortcutsAndWidgets().indexOfChild(v) > -1) {
                return layout;
            }
        }
        return null;
    }

    /**
     * Returns a list of all the CellLayouts in the workspace.
     */
    ArrayList<CellLayout> getWorkspaceAndHotseatCellLayouts() {
        ArrayList<CellLayout> layouts = new ArrayList<CellLayout>();
        int screenCount = getChildCount();
        for (int screen = 0; screen < screenCount; screen++) {
            layouts.add(((CellLayout) getChildAt(screen)));
        }
        if (mLauncher.getHotseat() != null) {
            layouts.add(mLauncher.getHotseat().getLayout());
        }
        return layouts;
    }

    /**
     * We should only use this to search for specific children.  Do not use this method to modify
     * ShortcutsAndWidgetsContainer directly. Includes ShortcutAndWidgetContainers from
     * the hotseat and workspace pages
     */
    ArrayList<ShortcutAndWidgetContainer> getAllShortcutAndWidgetContainers() {
        ArrayList<ShortcutAndWidgetContainer> childrenLayouts =
                new ArrayList<ShortcutAndWidgetContainer>();
        int screenCount = getChildCount();
        for (int screen = 0; screen < screenCount; screen++) {
            childrenLayouts.add(((CellLayout) getChildAt(screen)).getShortcutsAndWidgets());
        }
        if (mLauncher.getHotseat() != null) {
            childrenLayouts.add(mLauncher.getHotseat().getLayout().getShortcutsAndWidgets());
        }
        return childrenLayouts;
    }

    public Folder getFolderForTag(Object tag) {
        ArrayList<ShortcutAndWidgetContainer> childrenLayouts =
                getAllShortcutAndWidgetContainers();
        for (ShortcutAndWidgetContainer layout: childrenLayouts) {
            int count = layout.getChildCount();
            for (int i = 0; i < count; i++) {
                View child = layout.getChildAt(i);
                if (child instanceof Folder) {
                    Folder f = (Folder) child;
                    if (f.getInfo() == tag && f.getInfo().opened) {
                        return f;
                    }
                }
            }
        }
        return null;
    }

    public View getViewForTag(Object tag) {
        ArrayList<ShortcutAndWidgetContainer> childrenLayouts =
                getAllShortcutAndWidgetContainers();
        for (ShortcutAndWidgetContainer layout: childrenLayouts) {
            int count = layout.getChildCount();
            for (int i = 0; i < count; i++) {
                View child = layout.getChildAt(i);
                if (child.getTag() == tag) {
                    return child;
                }
            }
        }
        return null;
    }

    void clearDropTargets() {
        ArrayList<ShortcutAndWidgetContainer> childrenLayouts =
                getAllShortcutAndWidgetContainers();
        for (ShortcutAndWidgetContainer layout: childrenLayouts) {
            int childCount = layout.getChildCount();
            for (int j = 0; j < childCount; j++) {
                View v = layout.getChildAt(j);
                if (v instanceof DropTarget) {
                    mDragController.removeDropTarget((DropTarget) v);
                }
            }
        }
    }

    // Removes ALL items that match a given package name, this is usually called when a package
    // has been removed and we want to remove all components (widgets, shortcuts, apps) that
    // belong to that package.
    void removeItemsByPackageName(final ArrayList<String> packages) {
        final HashSet<String> packageNames = new HashSet<String>();
        packageNames.addAll(packages);

        // Filter out all the ItemInfos that this is going to affect
        final HashSet<ItemInfo> infos = new HashSet<ItemInfo>();
        final HashSet<ComponentName> cns = new HashSet<ComponentName>();
        ArrayList<CellLayout> cellLayouts = getWorkspaceAndHotseatCellLayouts();
        for (CellLayout layoutParent : cellLayouts) {
            ViewGroup layout = layoutParent.getShortcutsAndWidgets();
            int childCount = layout.getChildCount();
            for (int i = 0; i < childCount; ++i) {
                View view = layout.getChildAt(i);
                if (view.getTag() instanceof ItemInfo) {
                    infos.add((ItemInfo) view.getTag());
                }

            }
        }
        LauncherModel.ItemInfoFilter filter = new LauncherModel.ItemInfoFilter() {
            @Override
            public boolean filterItem(ItemInfo parent, ItemInfo info,
                                      ComponentName cn) {
                if (packageNames.contains(cn.getPackageName())) {
                    cns.add(cn);
                    return true;
                }
                return false;
            }
        };
        LauncherModel.filterItemInfos(infos, filter);

        // Remove the affected components
        removeItemsByComponentName(cns);
    }

    // Removes items that match the application info specified, when applications are removed
    // as a part of an update, this is called to ensure that other widgets and application
    // shortcuts are not removed.
    void removeItemsByApplicationInfo(final ArrayList<AppInfo> appInfos) {
        // Just create a hash table of all the specific components that this will affect
        HashSet<ComponentName> cns = new HashSet<ComponentName>();
        for (AppInfo info : appInfos) {
            cns.add(info.componentName);
        }

        // Remove all the things
        removeItemsByComponentName(cns);
    }

    void removeItemsByComponentName(final HashSet<ComponentName> componentNames) {
        ArrayList<CellLayout> cellLayouts = getWorkspaceAndHotseatCellLayouts();
        for (final CellLayout layoutParent: cellLayouts) {
            final ViewGroup layout = layoutParent.getShortcutsAndWidgets();

            final HashMap<ItemInfo, View> children = new HashMap<ItemInfo, View>();
            for (int j = 0; j < layout.getChildCount(); j++) {
                final View view = layout.getChildAt(j);
                if (view.getTag() instanceof ItemInfo) {
                    children.put((ItemInfo) view.getTag(), view);
                }
            }

            final ArrayList<View> childrenToRemove = new ArrayList<View>();
            final HashMap<FolderInfo, ArrayList<ShortcutInfo>> folderAppsToRemove =
                    new HashMap<FolderInfo, ArrayList<ShortcutInfo>>();
            LauncherModel.ItemInfoFilter filter = new LauncherModel.ItemInfoFilter() {
                @Override
                public boolean filterItem(ItemInfo parent, ItemInfo info,
                                          ComponentName cn) {
                    if (parent instanceof FolderInfo) {
                        if (componentNames.contains(cn)) {
                            FolderInfo folder = (FolderInfo) parent;
                            ArrayList<ShortcutInfo> appsToRemove;
                            if (folderAppsToRemove.containsKey(folder)) {
                                appsToRemove = folderAppsToRemove.get(folder);
                            } else {
                                appsToRemove = new ArrayList<ShortcutInfo>();
                                folderAppsToRemove.put(folder, appsToRemove);
                            }
                            appsToRemove.add((ShortcutInfo) info);
                            return true;
                        }
                    } else {
                        if (componentNames.contains(cn)) {
                            childrenToRemove.add(children.get(info));
                            return true;
                        }
                    }
                    return false;
                }
            };
            LauncherModel.filterItemInfos(children.keySet(), filter);

            // Remove all the apps from their folders
            for (FolderInfo folder : folderAppsToRemove.keySet()) {
                ArrayList<ShortcutInfo> appsToRemove = folderAppsToRemove.get(folder);
                for (ShortcutInfo info : appsToRemove) {
                    folder.remove(info);
                }
            }

            // Remove all the other children
            for (View child : childrenToRemove) {
                // Note: We can not remove the view directly from CellLayoutChildren as this
                // does not re-mark the spaces as unoccupied.
                layoutParent.removeViewInLayout(child);
                if (child instanceof DropTarget) {
                    mDragController.removeDropTarget((DropTarget) child);
                }
            }

            if (childrenToRemove.size() > 0) {
                layout.requestLayout();
                layout.invalidate();
            }
        }

        // Strip all the empty screens
        triggerStripEmptyScreens("Workspace, removeItemsByComponentName()", false);
    }

    void updateShortcuts(ArrayList<AppInfo> apps) {
        ArrayList<ShortcutAndWidgetContainer> childrenLayouts = getAllShortcutAndWidgetContainers();
        for (ShortcutAndWidgetContainer layout: childrenLayouts) {
            int childCount = layout.getChildCount();
            for (int j = 0; j < childCount; j++) {
                final View view = layout.getChildAt(j);
                Object tag = view.getTag();
                try {
                     if (tag instanceof ShortcutInfo && LauncherModel.isShortcutInfoUpdateable((ItemInfo) tag)) {
                        ShortcutInfo info = (ShortcutInfo) tag;

                        final Intent intent = info.intent;
                        final ComponentName name = intent.getComponent();
                        final int appCount = apps.size();
                        for (int k = 0; k < appCount; k++) {
                            AppInfo app = apps.get(k);
                            if (app.componentName.equals(name)) {
                                BubbleTextView shortcut = (BubbleTextView) view;
                                info.updateIcon(mIconCache);
                                info.title = app.title.toString();
                                shortcut.applyFromShortcutInfo(info, mIconCache);
                            }
                        }
                    }                   
                } catch (Exception e) {
                    Log.i(TAG, "updateShortcuts error: " + e.getMessage());
                }
            }
        }
    }

    private void moveToScreen(int page, boolean animate) {
        if (!isSmall()) {
            if (animate) {
                snapToPage(page);
            } else {
                setCurrentPage(page);
            }
        }
        View child = getChildAt(page);
        if (child != null) {
            child.requestFocus();
        }
    }

    /** "Jump to page" of a gesture (GestureActions): the page counted as the start page is; false where there is none. */
    boolean moveToPage(int number) {
        if (!StartPageRule.accepts(number, getChildCount())) return false;
        moveToScreen(number - 1, true);
        return true;
    }

    void moveToDefaultScreen(boolean animate) {
        mPrefs = HomePrefs.of(LauncherApplication.sApp);
        int startPage = StartPageRule.parse(mPrefs.getString(Keys.START_PAGE, "1"));
        if (StartPageRule.accepts(startPage, getChildCount())) {
            moveToScreen(startPage - 1, animate);
        } else {
            int index = getPageIndexForScreenId(CUSTOM_CONTENT_SCREEN_ID1);
            moveToScreen(index, animate);
        }
    }

    void moveToCustomContentScreen(boolean animate) {
        if (hasCustomContent()) {
            int ccIndex = getPageIndexForScreenId(CUSTOM_CONTENT_SCREEN_ID);
            if (animate) {
                snapToPage(ccIndex);
            } else {
                setCurrentPage(ccIndex);
            }
            View child = getChildAt(ccIndex);
            if (child != null) {
                child.requestFocus();
            }
         }
    }

    @Override
    protected PageIndicator.PageMarkerResources getPageIndicatorMarker(int pageIndex) {
        long screenId = getScreenIdForPageIndex(pageIndex);
        if (screenId == EXTRA_EMPTY_SCREEN_ID) {
            int count = mScreenOrder.size() - numCustomPages();
            if (count > 1) {
                return new PageIndicator.PageMarkerResources(R.drawable.ic_pageindicator_current,
                        R.drawable.ic_pageindicator_add);
            }
        }

        return super.getPageIndicatorMarker(pageIndex);
    }

    @Override
    public void syncPages() {
    }

    @Override
    public void syncPageItems(int page, boolean immediate) {
    }

    protected String getPageIndicatorDescription() {
        String settings = getResources().getString(R.string.settings_button_text);
        return getCurrentPageDescription() + ", " + settings;
    }

    protected String getCurrentPageDescription() {
        int page = getNextPage();
        int delta = numCustomPages();
        if (hasCustomContent() && getNextPage() == 0) {
            return mCustomContentDescription;
        }
        return String.format(getContext().getString(R.string.workspace_scroll_format),
                page + 1 - delta, getChildCount() - delta);
    }

    public void getLocationInDragLayer(int[] loc) {
        mLauncher.getDragLayer().getLocationInDragLayer(this, loc);
    }

    private void promptFolderFullIfNecessary(CellLayout target, int[] targetCell, ItemInfo dragInfo) {
        if (dragInfo.itemType == LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT ||
                dragInfo.itemType == LauncherSettings.Favorites.ITEM_TYPE_APPLICATION) {
            View dropOverView = target.getChildAt(targetCell[0], targetCell[1]);
            if (dropOverView instanceof FolderIcon) {
                FolderIcon fi = (FolderIcon) dropOverView;
                if (fi.getFolder().isFull()) {
                    Toast.makeText(getContext(), getContext().getResources().getString(R.string.prompt_folder_full),
                            Toast.LENGTH_SHORT).show();
                }
            }
        }
    }

    public boolean isReadyForOverviewMode() {
        return getNormalChildHeight() != 0;
    }
}

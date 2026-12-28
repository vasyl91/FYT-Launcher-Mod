package com.android.launcher66;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.animation.ValueAnimator.AnimatorUpdateListener;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.Log;
import android.util.SparseArray;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewDebug;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.animation.Animation;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LayoutAnimationController;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.android.launcher66.FolderIcon.FolderRingAnimator;
import com.android.launcher66.settings.BarLayouts;
import com.android.launcher66.settings.GridGeometry;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.WorkspaceGrids;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Stack;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CellLayout extends ViewGroup implements View.OnLongClickListener {
    static final String TAG = "CellLayout";

    private Launcher mLauncher;
    private final HalfGrid mHalfGrid;
    private Rect mPreviewSlot;
    private int mCellWidth;
    private int mCellHeight;
    private int mFixedCellWidth;
    private int mFixedCellHeight;

    private int mCountX;
    private int mCountY;

    private int mOriginalWidthGap;
    private int mOriginalHeightGap;
    private int mWidthGap;
    private int mHeightGap;
    private int mMaxGap;
    private boolean mScrollingTransformsDirty = false;

    private final Rect mRect = new Rect();
    private final CellInfo mCellInfo = new CellInfo();

    // These are temporary variables to prevent having to allocate a new object just to
    // return an (x, y) value from helper functions. Do NOT use them to maintain other state.
    private final int[] mTmpXY = new int[2];
    private final int[] mTmpPoint = new int[2];
    int[] mTempLocation = new int[2];

    boolean[][] mOccupied;
    boolean[][] mTmpOccupied;
    private boolean mLastDownOnOccupiedCell = false;

    private OnTouchListener mInterceptTouchListener;

    private ArrayList<FolderRingAnimator> mFolderOuterRings = new ArrayList<FolderRingAnimator>();
    private int[] mFolderLeaveBehindCell = {-1, -1};

    private float FOREGROUND_ALPHA_DAMPER = 0.65f;
    private int mForegroundAlpha = 0;
    private float mBackgroundAlpha;
    private float mBackgroundAlphaMultiplier = 1.0f;

    private Drawable mNormalBackground;
    private Drawable mActiveGlowBackground;
    private Drawable mOverScrollForegroundDrawable;
    private Drawable mOverScrollLeft;
    private Drawable mOverScrollRight;
    private Rect mBackgroundRect;
    private Rect mForegroundRect;
    private int mForegroundPadding;

    // These values allow a fixed measurement to be set on the CellLayout.
    private int mFixedWidth = -1;
    private int mFixedHeight = -1;

    // If we're actively dragging something over this screen, mIsDragOverlapping is true
    private boolean mIsDragOverlapping = false;
    boolean mUseActiveGlowBackground = false;

    // These arrays are used to implement the drag visualization on x-large screens.
    // They are used as circular arrays, indexed by mDragOutlineCurrent.
    private Rect[] mDragOutlines = new Rect[4];
    private float[] mDragOutlineAlphas = new float[mDragOutlines.length];
    private InterruptibleInOutAnimator[] mDragOutlineAnims =
            new InterruptibleInOutAnimator[mDragOutlines.length];

    // Used as an index into the above 3 arrays; indicates which is the most current value.
    private final Rect[] mDebugDropFields = BuildConfig.DEBUG ? new Rect[mDragOutlines.length] : null;
    private int mDragOutlineCurrent = 0;
    private final Paint mDragOutlinePaint = new Paint();

    private BubbleTextView mPressedOrFocusedIcon;

    private HashMap<CellLayout.LayoutParams, Animator> mReorderAnimators = new
            HashMap<CellLayout.LayoutParams, Animator>();
    private HashMap<View, ReorderHintAnimation>
            mShakeAnimators = new HashMap<View, ReorderHintAnimation>();

    private boolean mItemPlacementDirty = false;

    // When a drag operation is in progress, holds the nearest cell to the touch point
    private final int[] mDragCell = new int[2];

    private boolean mDragging = false;

    private TimeInterpolator mEaseOutInterpolator;
    private ShortcutAndWidgetContainer mShortcutsAndWidgets;

    private boolean mIsHotseat = false;
    private float mHotseatScale = 1f;

    public static final int MODE_DRAG_OVER = 0;
    public static final int MODE_ON_DROP = 1;
    public static final int MODE_ON_DROP_EXTERNAL = 2;
    public static final int MODE_ACCEPT_DROP = 3;
    private static final boolean DESTRUCTIVE_REORDER = false;
    private static final boolean DEBUG_VISUALIZE_OCCUPIED = false;

    static final int LANDSCAPE = 0;
    static final int PORTRAIT = 1;

    private static final float REORDER_HINT_MAGNITUDE = 0.12f;
    private static final int REORDER_ANIMATION_DURATION = 150;
    private float mReorderHintAnimationMagnitude;

    private ArrayList<View> mIntersectingViews = new ArrayList<View>();
    private Rect mOccupiedRect = new Rect();
    private int[] mDirectionVector = new int[2];
    int[] mPreviousReorderDirection = new int[2];
    private static final int INVALID_DIRECTION = -100;
    private DropTarget.DragEnforcer mDragEnforcer;

    private Rect mTempRect = new Rect();

    private final static PorterDuffXfermode sAddBlendMode =
            new PorterDuffXfermode(PorterDuff.Mode.ADD);
    private final static Paint sPaint = new Paint();

    /**
     * The strips the bars take from this page, in pixels (WorkspaceGrid): the cells share what is left
     * between them. All zero for a grid that is no page of the home screen (the hotseat, a folder).
     */
    private int mGridInsetLeft;
    private int mGridInsetTop;
    private int mGridInsetRight;
    private int mGridInsetBottom;
    /** Whether this is the first page of the home screen, one of the others, or no page at all (null). */
    private Boolean mFirstPage;
    private final float widgetScaleFactor = ScreenScale.widgetScale();

    private View mUserDateWidget = null;
    private View mUserMusicWidget = null;
    private View mUserRadioWidget = null;
    private View mDualPipPlaceholder = null;
    private View mFirstPipPlaceholder = null;
    private View mSecondPipPlaceholder = null;
    private View mThirdPipPlaceholder = null;
    private View mFourthPipPlaceholder = null;
    private View mStatsPlaceholder = null;
    private String selectedBackground;

    private SharedPreferences prefs;
    private boolean verticalBar = false;

    /** The custom elements the model put on this page; see Launcher.placeCustomElements(). */
    private EnumSet<CustomElement> mAssignedElements = EnumSet.noneOf(CustomElement.class);
    /**
     * Elements whose placement threw. They are skipped and count as placed, so one broken element
     * neither kills the launcher nor makes HomeLayoutRecovery retry it forever; a new assignment
     * (setCustomElements) tries them again.
     */
    private final EnumSet<CustomElement> mFailedElements = EnumSet.noneOf(CustomElement.class);
    /** The one post that places the assigned elements is queued. */
    private boolean mPlacementPosted = false;
    private final Runnable mPlacementRunnable = new Runnable() {
        @Override
        public void run() {
            mPlacementPosted = false;
            // Each page gets its own main-loop turn. A radio or music view can be
            // expensive, so let a finished drawer list through between these turns.
            if (mLauncher != null && mLauncher.mModel != null) mLauncher.mModel.deliverDrawerBetweenPages();
            placeAssignedElements();
        }
    };
    private HashMap<View, int[]> mUserWidgetPositions = new HashMap<>();
    private HashMap<View, int[]> mUserWidgetCells = new HashMap<>();
    private HashMap<View, int[]> mPipPlaceholderCells = new HashMap<>();
    private HashMap<View, int[]> mStatsCells = new HashMap<>();

    public CellLayout(Context context) {
        this(context, null);
        setOnLongClickListener(this);
    }

    public CellLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
        setOnLongClickListener(this);
    }

    public CellLayout(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        mDragEnforcer = new DropTarget.DragEnforcer(context);

        // A ViewGroup usually does not draw, but CellLayout needs to draw a rectangle to show
        // the user where a dragged item will land when dropped.
        setWillNotDraw(false);
        setClipToPadding(false);
        mLauncher = (Launcher) context;

        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.CellLayout, defStyle, 0);

        mHalfGrid = new HalfGrid(getResources().getDisplayMetrics().density);
        mCellWidth = mCellHeight = -1;
        mFixedCellHeight = mFixedCellHeight = -1;
        mWidthGap = mOriginalWidthGap = 0;
        mHeightGap = mOriginalHeightGap = 0;
        mMaxGap = Integer.MAX_VALUE;
        mCountX = (int) grid.numColumns;
        mCountY = (int) grid.numRows;
        mOccupied = new boolean[mCountX][mCountY];
        mTmpOccupied = new boolean[mCountX][mCountY];
        mPreviousReorderDirection[0] = INVALID_DIRECTION;
        mPreviousReorderDirection[1] = INVALID_DIRECTION;

        a.recycle();

        setAlwaysDrawnWithCacheEnabled(false);

        final Resources res = getResources();
        mHotseatScale = (float) grid.hotseatIconSize / grid.iconSize;

        mNormalBackground = ContextCompat.getDrawable(getContext(), R.drawable.screenpanel);
        mActiveGlowBackground = ContextCompat.getDrawable(getContext(), R.drawable.screenpanel_hover);

        mOverScrollLeft = ContextCompat.getDrawable(getContext(), R.drawable.overscroll_glow_left);
        mOverScrollRight = ContextCompat.getDrawable(getContext(), R.drawable.overscroll_glow_right);
        mForegroundPadding =
                res.getDimensionPixelSize(R.dimen.workspace_overscroll_drawable_padding);

        mReorderHintAnimationMagnitude = (REORDER_HINT_MAGNITUDE *
                grid.iconSizePx);

        mNormalBackground.setFilterBitmap(true);
        mActiveGlowBackground.setFilterBitmap(true);

        // Initialize the data structures used for the drag visualization.
        mEaseOutInterpolator = new DecelerateInterpolator(2.5f); // Quint ease out
        mDragCell[0] = mDragCell[1] = -1;
        for (int i = 0; i < mDragOutlines.length; i++) {
            mDragOutlines[i] = new Rect(-1, -1, -1, -1);
            if (BuildConfig.DEBUG) mDebugDropFields[i] = new Rect();
        }

        // When dragging things around the home screens, we show a green outline of
        // where the item will land. The outlines gradually fade out, leaving a trail
        // behind the drag path.
        // Set up all the animations that are used to implement this fading.
        final int duration = res.getInteger(R.integer.config_dragOutlineFadeTime);
        final float fromAlphaValue = 0;
        final float toAlphaValue = (float)res.getInteger(R.integer.config_dragOutlineMaxAlpha);

        Arrays.fill(mDragOutlineAlphas, fromAlphaValue);

        for (int i = 0; i < mDragOutlineAnims.length; i++) {
            final InterruptibleInOutAnimator anim =
                new InterruptibleInOutAnimator(this, duration, fromAlphaValue, toAlphaValue);
            anim.getAnimator().setInterpolator(mEaseOutInterpolator);
            final int thisIndex = i;
            anim.getAnimator().addUpdateListener(new AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator animation) {
                    final Bitmap outline = (Bitmap)anim.getTag();

                    // If an animation is started and then stopped very quickly, we can still
                    // get spurious updates we've cleared the tag. Guard against this.
                    if (outline == null) {
                        @SuppressWarnings("all") // suppress dead code warning
                        final boolean debug = false;
                        if (debug) {
                            Object val = animation.getAnimatedValue();
                            Log.d(TAG, "anim " + thisIndex + " update: " + val +
                                     ", isStopped " + anim.isStopped());
                        }
                        if (animation.isRunning()) {
                            // Try to prevent it from continuing to run
                            animation.cancel();
                        }
                    } else {
                        mDragOutlineAlphas[thisIndex] = (Float) animation.getAnimatedValue();
                        CellLayout.this.invalidate();
                    }
                }
            });
            // The animation holds a reference to the drag outline bitmap as long is it's
            // running. This way the bitmap can be GCed when the animations are complete.
            anim.getAnimator().addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    if ((Float) ((ValueAnimator) animation).getAnimatedValue() == 0f) {
                        anim.setTag(null);
                    }
                }
            });
            mDragOutlineAnims[i] = anim;
        }

        mBackgroundRect = new Rect();
        mForegroundRect = new Rect();

        mShortcutsAndWidgets = new ShortcutAndWidgetContainer(context);
        mShortcutsAndWidgets.setCellDimensions(mCellWidth, mCellHeight, mWidthGap, mHeightGap,
                mCountX, mCountY);

        addView(mShortcutsAndWidgets);
        setOnLongClickListener(this);
    }

    @Override
    public boolean onLongClick(View v) {
        if (mLauncher == null || mLauncher.getWorkspace() == null) {
            return true;
        }
        if (!(v instanceof CellLayout) || mLauncher.getWorkspace().isInOverviewMode()) {
            return true;
        }
        if (mLauncher.getWorkspace().enterOverviewMode()) {
            mLauncher.hideHotseat(true);
            mLauncher.getWorkspace().performHapticFeedback(0, 1);
            return true;
        }
        mLauncher.showHotseat(true);
        return false;
    }

    public void enableHardwareLayer(boolean hasLayer) {
        mShortcutsAndWidgets.setLayerType(hasLayer ? LAYER_TYPE_HARDWARE : LAYER_TYPE_NONE, sPaint);
    }

    public void buildHardwareLayer() {
        // causes warnings and imo has no effect
        //mShortcutsAndWidgets.buildLayer();
    }

    public float getChildrenScale() {
        return mIsHotseat ? mHotseatScale : 1.0f;
    }

    /** Whether the top rows sit lower by the workspace's top padding (see LayoutParams). */
    public void setRowPadding(boolean rowPadding) {
        mShortcutsAndWidgets.setRowPadding(rowPadding);
    }

    public void setCellDimensions(int width, int height) {
        mFixedCellWidth = mCellWidth = width;
        mFixedCellHeight = mCellHeight = height;
        mShortcutsAndWidgets.setCellDimensions(mCellWidth, mCellHeight, mWidthGap, mHeightGap,
                mCountX, mCountY);
    }

    /** Extra space between fixed folder cells. Keep drop coordinates and child positions in sync. */
    void setFixedColumnGap(int gap) {
        if (gap == mWidthGap) return;
        mOriginalWidthGap = mWidthGap = gap;
        mShortcutsAndWidgets.setCellDimensions(mCellWidth, mCellHeight, mWidthGap, mHeightGap,
                mCountX, mCountY);
        mShortcutsAndWidgets.forceLayout();
        forceLayout();
    }

    public void setGridSize(int x, int y) {
        mCountX = x;
        mCountY = y;
        mOccupied = new boolean[mCountX][mCountY];
        mTmpOccupied = new boolean[mCountX][mCountY];
        mTempRectStack.clear();
        mShortcutsAndWidgets.setCellDimensions(mCellWidth, mCellHeight, mWidthGap, mHeightGap,
                mCountX, mCountY);
        requestLayout();
    }

    /**
     * Makes this a page of the home screen with the grid of such a page: the rows and columns the user
     * chose, less the row and the column of the bars that stay on it, laid out beside the bars' strips
     * (WorkspaceGrid). Called when the page is made, before anything is put on it: the cells that are
     * taken are forgotten here. A change of the settings builds the pages anew (Launcher.recreateView()).
     *
     * @param firstPage the first page, which has the bars of its own; the others have those set to be
     *                  on every page
     */
    public void useWorkspaceGrid(boolean firstPage) {
        SharedPreferences p = HomePrefs.of(getContext());
        // The orientation as the loader reads it (LauncherModel), so that a page and its items agree
        boolean landscape = WorkspaceGrids.landscape(LauncherApplication.sApp);
        WorkspaceGrid.Cells cells = WorkspaceGrids.cells(p, landscape, firstPage);
        int barHeight = mLauncher != null ? mLauncher.getHorizontalBarHeight() : 0;
        int[] insets = WorkspaceGrids.insets(p, landscape, firstPage, barHeight, Launcher.calculatedVerticalBarWidth);
        mFirstPage = firstPage;
        // For the size of the icons, which is one for all pages (IconFit): the grid of the other kind of
        // page, the height of a label, and whether the user changed the grid at all
        mOtherCells = WorkspaceGrids.cells(p, landscape, !firstPage);
        mOtherInsets = WorkspaceGrids.insets(p, landscape, !firstPage, barHeight, Launcher.calculatedVerticalBarWidth);
        mDefaultGrid = WorkspaceGrids.longCells(p) == WorkspaceGrid.DEFAULT_LONG
                && WorkspaceGrids.shortCells(p) == WorkspaceGrid.DEFAULT_SHORT;
        mIconLabelPx = iconLabelHeight(p);
        mBarInsets = insets;
        mGridGeometryValid = false;
        mMargins = GridMargins.sides(p, GridMargins.HOME);
        mIconScale = p.getInt("home_icon_scale", 100);
        int place = IconPlace.chosen(p, false);
        if (place != IconPlace.NONE) {
            mShortcutsAndWidgets.setIconPlace(place, FolderLook.nameRoomPx(p));
        }
        mGridInsetLeft = insets[0];
        mGridInsetTop = insets[1];
        mGridInsetRight = insets[2];
        mGridInsetBottom = insets[3];
        mShortcutsAndWidgets.setGridOffset(mGridInsetLeft, mGridInsetTop);
        setGridSize(cells.countX, cells.countY);
        Log.i(TAG, (firstPage ? "First page" : "Page") + " grid " + cells + ", strips of the bars "
                + java.util.Arrays.toString(insets));
    }

    /** The grid and the bars' strips of the other kind of page (the first one, or the others); see IconFit. */
    private WorkspaceGrid.Cells mOtherCells;
    private int[] mOtherInsets;
    private int[] mBarInsets;
    private GridMargins.Sides mMargins = GridMargins.Sides.NONE;
    private int mIconScale;
    private boolean mDefaultGrid = true;
    private int mIconLabelPx;
    private boolean mGridGeometryValid;
    private int mGridPageWidth, mGridPageHeight, mPeerCellWidth, mPeerCellHeight;

    // Both sets of margins and the peer grid are fixed by useWorkspaceGrid. Adding
    // shortcuts changes which children need measuring, not those dimensions.
    private void updateGridGeometry(int width, int height) {
        if (mGridGeometryValid && mGridPageWidth == width && mGridPageHeight == height) return;
        int[] edges = GridMargins.edges(width, height, mBarInsets, mMargins);
        mGridInsetLeft = edges[0];
        mGridInsetTop = edges[1];
        mGridInsetRight = edges[2];
        mGridInsetBottom = edges[3];
        int[] other = GridMargins.edges(width, height, mOtherInsets, mMargins);
        mPeerCellWidth = WorkspaceGrid.cellSize(width, other[0], other[2], mOtherCells.countX);
        mPeerCellHeight = WorkspaceGrid.cellSize(height, other[1], other[3], mOtherCells.countY);
        mGridPageWidth = width;
        mGridPageHeight = height;
        mGridGeometryValid = true;
    }

    /**
     * The height the label below an icon takes: one line of the text size the user set for the home screen, or of the
     * folders' names where that is larger (FolderLook), nothing with "Label" off for both (IconLabels).
     */
    public static int iconLabelHeight(SharedPreferences p) {
        float textPx;
        try {
            textPx = FolderLook.nameRoomPx(p);
        } catch (NumberFormatException e) {
            textPx = Launcher.textSizeWorkspace;
        }
        if (textPx <= 0) {
            return 0;
        }
        android.text.TextPaint paint = new android.text.TextPaint();
        paint.setTypeface(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL));
        paint.setTextSize(textPx);
        Paint.FontMetrics metrics = paint.getFontMetrics();
        return (int) Math.ceil(metrics.bottom - metrics.top);
    }

    /**
     * The size of the icons on this page: the standard one, or smaller where the cells of a denser grid
     * cannot hold it with its label, and the same on every page (IconFit).
     */
    private int fitIconPx() {
        int standard = Utilities.sIconTextureWidth;
        if (mFirstPage == null || mOtherCells == null || standard <= 0) {
            return 0;
        }
        int width = Math.min(mCellWidth, mPeerCellWidth);
        int height = Math.min(mCellHeight, mPeerCellHeight);
        int px = GridMargins.homeIconSize(standard, width, height, mIconLabelPx, mIconScale,
                mMargins.none(), mDefaultGrid);
        return px == standard ? 0 : px;
    }

    /** The picture of the bars on this page while the pages are small (BarGhostRule); made when first needed. */
    private PageBarGhost mBarGhost;

    /** Whether this is a page of the home screen after the first one. */
    boolean isLaterWorkspacePage() {
        return mFirstPage != null && !mFirstPage;
    }

    /** The view that shows the pictures of the bars on this page, on top of everything else of the page. */
    PageBarGhost barGhost() {
        if (mBarGhost == null) {
            mBarGhost = new PageBarGhost(getContext());
            addView(mBarGhost);
        }
        return mBarGhost;
    }

    /** The picture view if this page has one already, else null: nothing is made just to be cleared. */
    PageBarGhost barGhostIfAny() {
        return mBarGhost;
    }

    /** The x of the first cell in this view: after the padding and a bar at the left. */
    private int gridLeft() {
        return getPaddingLeft() + mShortcutsAndWidgets.gridOffsetX();
    }

    /** The y of the first cell in this view: after the padding and a bar at the top. */
    private int gridTop() {
        return getPaddingTop() + mGridInsetTop;
    }

    // Set whether or not to invert the layout horizontally if the layout is in RTL mode.
    public void setInvertIfRtl(boolean invert) {
        mShortcutsAndWidgets.setInvertIfRtl(invert);
    }

    private void invalidateBubbleTextView(BubbleTextView icon) {
        invalidate();
    }

    void setOverScrollAmount(float r, boolean left) {
        if (left && mOverScrollForegroundDrawable != mOverScrollLeft) {
            mOverScrollForegroundDrawable = mOverScrollLeft;
        } else if (!left && mOverScrollForegroundDrawable != mOverScrollRight) {
            mOverScrollForegroundDrawable = mOverScrollRight;
        }

        r *= FOREGROUND_ALPHA_DAMPER;
        mForegroundAlpha = (int) Math.round((r * 255));
        mOverScrollForegroundDrawable.setAlpha(mForegroundAlpha);
        invalidate();
    }

    void setPressedOrFocusedIcon(BubbleTextView icon) {
        // We draw the pressed or focused BubbleTextView's background in CellLayout because it
        // requires an expanded clip rect (due to the glow's blur radius)
        BubbleTextView oldIcon = mPressedOrFocusedIcon;
        mPressedOrFocusedIcon = icon;
        if (oldIcon != null) {
            invalidateBubbleTextView(oldIcon);
        }
        if (mPressedOrFocusedIcon != null) {
            invalidateBubbleTextView(mPressedOrFocusedIcon);
        }
    }

    void setIsDragOverlapping(boolean isDragOverlapping) {
        if (mIsDragOverlapping != isDragOverlapping) {
            mIsDragOverlapping = isDragOverlapping;
            setUseActiveGlowBackground(mIsDragOverlapping);
            invalidate();
        }
    }

    void setUseActiveGlowBackground(boolean use) {
        mUseActiveGlowBackground = use;
    }

    boolean getIsDragOverlapping() {
        return mIsDragOverlapping;
    }

    protected void setOverscrollTransformsDirty(boolean dirty) {
        mScrollingTransformsDirty = dirty;
    }

    protected void resetOverscrollTransforms() {
        if (mScrollingTransformsDirty) {
            setOverscrollTransformsDirty(false);
            setTranslationX(0);
            setRotationY(0);
            // It doesn't matter if we pass true or false here, the important thing is that we
            // pass 0, which results in the overscroll drawable not being drawn any more.
            setOverScrollAmount(0, false);
            setPivotX(getMeasuredWidth() / 2);
            setPivotY(getMeasuredHeight() / 2);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        // When we're large, we are either drawn in a "hover" state (ie when dragging an item to
        // a neighboring page) or with just a normal background (if backgroundAlpha > 0.0f)
        // When we're small, we are either drawn normally or in the "accepts drops" state (during
        // a drag). However, we also drag the mini hover background *over* one of those two
        // backgrounds
        if (mBackgroundAlpha > 0.0f) {
            Drawable bg;

            if (mUseActiveGlowBackground) {
                // In the mini case, we draw the active_glow bg *over* the active background
                bg = mActiveGlowBackground;
            } else {
                bg = mNormalBackground;
            }

            bg.setAlpha((int) (mBackgroundAlpha * mBackgroundAlphaMultiplier * 255));
            bg.setBounds(mBackgroundRect);
            bg.draw(canvas);
        }

        final Paint paint = mDragOutlinePaint;
        for (int i = 0; i < mDragOutlines.length; i++) {
            final float alpha = mDragOutlineAlphas[i];
            if (alpha > 0) {
                final Rect r = mDragOutlines[i];
                mTempRect.set(r);
                Utilities.scaleRectAboutCenter(mTempRect, getChildrenScale());
                final Bitmap b = (Bitmap) mDragOutlineAnims[i].getTag();
                paint.setAlpha((int)(alpha + .5f));
                if (BuildConfig.DEBUG) {
                    paint.setColor(Color.RED);
                    paint.setAlpha((int) (alpha + .5f));
                    canvas.drawRect(mDebugDropFields[i], paint);
                }
                canvas.drawBitmap(b, null, mTempRect, paint);
            }
        }

        // We draw the pressed or focused BubbleTextView's background in CellLayout because it
        // requires an expanded clip rect (due to the glow's blur radius)
        if (mPressedOrFocusedIcon != null) {
            final int padding = mPressedOrFocusedIcon.getPressedOrFocusedBackgroundPadding();
            final Bitmap b = mPressedOrFocusedIcon.getPressedOrFocusedBackground();
            if (b != null) {
                // The icon's place is in the container, which lies at the page's corner
                int left = getPaddingLeft();
                int top = getPaddingTop();
                canvas.drawBitmap(b,
                        mPressedOrFocusedIcon.getLeft() + left - padding,
                        mPressedOrFocusedIcon.getTop() + top - padding,
                        null);
            }
        }

        if (DEBUG_VISUALIZE_OCCUPIED) {
            int[] pt = new int[2];
            ColorDrawable cd = new ColorDrawable(Color.RED);
            cd.setBounds(0, 0,  mCellWidth, mCellHeight);
            for (int i = 0; i < mCountX; i++) {
                for (int j = 0; j < mCountY; j++) {
                    if (mOccupied[i][j]) {
                        cellToPoint(i, j, pt);
                        canvas.save();
                        canvas.translate(pt[0], pt[1]);
                        cd.draw(canvas);
                        canvas.restore();
                    }
                }
            }
        }

        int previewOffset = FolderRingAnimator.sPreviewSize;

        // The folder outer / inner ring image(s)
        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
        for (int i = 0; i < mFolderOuterRings.size(); i++) {
            FolderRingAnimator fra = mFolderOuterRings.get(i);

            Drawable d;
            int width, height;
            cellToPoint(fra.mCellX, fra.mCellY, mTempLocation);
            View child = getChildAt(fra.mCellX, fra.mCellY);

            if (child != null) {
                int half = ((LayoutParams) child.getLayoutParams()).halfCell;
                int centerX = mTempLocation[0] + mCellWidth / 2 + HalfGrid.offset(HalfGrid.x(half), mCellWidth + mWidthGap);
                int centerY = mTempLocation[1] + HalfGrid.offset(HalfGrid.y(half), mCellHeight + mHeightGap) + previewOffset / 2 +
                        child.getPaddingTop() + grid.folderBackgroundOffset;
                float[] placed = placedIconCentre(((LayoutParams) child.getLayoutParams()).cellX,
                        ((LayoutParams) child.getLayoutParams()).cellY, half);
                if (placed != null) {
                    centerX = Math.round(placed[0]);
                    centerY = Math.round(placed[1]);
                }

                // Draw outer ring, if it exists
                if (FolderIcon.HAS_OUTER_RING) {
                    d = fra.outerRing();
                    width = (int) (fra.getOuterRingSize() * getChildrenScale());
                    height = width;
                    canvas.save();
                    canvas.translate(centerX - width / 2, centerY - height / 2);
                    d.setBounds(0, 0, width, height);
                    d.draw(canvas);
                    canvas.restore();
                }

                // Draw inner ring
                d = fra.innerRing();
                width = (int) (fra.getInnerRingSize() * getChildrenScale());
                height = width;
                canvas.save();
                canvas.translate(centerX - width / 2, centerY - width / 2);
                d.setBounds(0, 0, width, height);
                d.draw(canvas);
                canvas.restore();
            }
        }

        if (mFolderLeaveBehindCell[0] >= 0 && mFolderLeaveBehindCell[1] >= 0) {
            Drawable d = FolderIcon.sSharedFolderLeaveBehind;
            int width = d.getIntrinsicWidth();
            int height = d.getIntrinsicHeight();

            cellToPoint(mFolderLeaveBehindCell[0], mFolderLeaveBehindCell[1], mTempLocation);
            View child = getChildAt(mFolderLeaveBehindCell[0], mFolderLeaveBehindCell[1]);
            if (child != null) {
                int half = ((LayoutParams) child.getLayoutParams()).halfCell;
                int centerX = mTempLocation[0] + mCellWidth / 2 + HalfGrid.offset(HalfGrid.x(half), mCellWidth + mWidthGap);
                int centerY = mTempLocation[1] + HalfGrid.offset(HalfGrid.y(half), mCellHeight + mHeightGap) + previewOffset / 2 +
                        child.getPaddingTop() + grid.folderBackgroundOffset;
                float[] placed = placedIconCentre(((LayoutParams) child.getLayoutParams()).cellX,
                        ((LayoutParams) child.getLayoutParams()).cellY, half);
                if (placed != null) {
                    centerX = Math.round(placed[0]);
                    centerY = Math.round(placed[1]);
                }

                canvas.save();
                canvas.translate(centerX - width / 2, centerY - width / 2);
                d.setBounds(0, 0, width, height);
                d.draw(canvas);
                canvas.restore();
            }
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (mPreviewSlot != null) {
            mHalfGrid.draw(canvas, mPreviewSlot, gridLeft(), gridTop(), mCellWidth + mWidthGap,
                    mCellHeight + mHeightGap, mCountX, mCountY);
        }
        if (mForegroundAlpha > 0) {
            mOverScrollForegroundDrawable.setBounds(mForegroundRect);
            mOverScrollForegroundDrawable.draw(canvas);
        }
    }

    public void showFolderAccept(FolderRingAnimator fra) {
        mFolderOuterRings.add(fra);
    }

    public void hideFolderAccept(FolderRingAnimator fra) {
        if (mFolderOuterRings.contains(fra)) {
            mFolderOuterRings.remove(fra);
        }
        invalidate();
    }

    public void setFolderLeaveBehindCell(int x, int y) {
        mFolderLeaveBehindCell[0] = x;
        mFolderLeaveBehindCell[1] = y;
        invalidate();
    }

    public void clearFolderLeaveBehind() {
        mFolderLeaveBehindCell[0] = -1;
        mFolderLeaveBehindCell[1] = -1;
        invalidate();
    }

    @Override
    public boolean shouldDelayChildPressedState() {
        return false;
    }

    public void restoreInstanceState(SparseArray<Parcelable> states) {
        try{
            dispatchRestoreInstanceState(states);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        /* @} */
    }

    @Override
    public void cancelLongPress() {
        super.cancelLongPress();

        // Cancel long press for all children
        final int count = getChildCount();
        for (int i = 0; i < count; i++) {
            final View child = getChildAt(i);
            child.cancelLongPress();
        }
    }

    public void setOnInterceptTouchListener(View.OnTouchListener listener) {
        mInterceptTouchListener = listener;
    }

    int getCountX() {
        return mCountX;
    }

    int getCountY() {
        return mCountY;
    }

    public void setIsHotseat(boolean isHotseat) {
        mIsHotseat = isHotseat;
        mShortcutsAndWidgets.setIsHotseat(isHotseat);
    }

    public boolean addViewToCellLayout(View child, int index, int childId, LayoutParams params,
            boolean markCells) {
        final LayoutParams lp = params;

        // Hotseat icons - remove text
        if (child instanceof BubbleTextView) {
            BubbleTextView bubbleChild = (BubbleTextView) child;
            bubbleChild.setTextVisibility(!mIsHotseat);
        }

        child.setScaleX(getChildrenScale());
        child.setScaleY(getChildrenScale());

        // Generate an id for each view, this assumes we have at most 256x256 cells
        // per workspace screen
        if (lp.cellX >= 0 && lp.cellX <= mCountX - 1 && lp.cellY >= 0 && lp.cellY <= mCountY - 1) {
            // If the horizontal or vertical span is set to -1, it is taken to
            // mean that it spans the extent of the CellLayout
            if (lp.cellHSpan < 0) lp.cellHSpan = mCountX;
            if (lp.cellVSpan < 0) lp.cellVSpan = mCountY;
            if (!mIsHotseat && lp.isLockedToGrid
                    && !PageFit.inGrid(lp.cellX, lp.cellY, lp.cellHSpan, lp.cellVSpan, mCountX, mCountY)) {
                // Only the top left cell was ever checked here: the rest of the item lay outside the page
                // (PageFit); the page's check brings it back once the page is complete
                Log.w(TAG, "Added partly outside the grid " + mCountX + "x" + mCountY + ": "
                        + (child.getTag() instanceof ItemInfo ? describeItem((ItemInfo) child.getTag()) : "a view")
                        + " at " + lp.cellX + "," + lp.cellY + " " + lp.cellHSpan + "x" + lp.cellVSpan);
            }

            child.setId(childId);

            mShortcutsAndWidgets.addView(child, index, lp);

            if (markCells) markCellsAsOccupiedForView(child);

            return true;
        }
        return false;
    }

    @Override
    public void removeAllViews() {
        clearOccupiedCells();
        mShortcutsAndWidgets.removeAllViews();
    }

    @Override
    public void removeAllViewsInLayout() {
        if (mShortcutsAndWidgets.getChildCount() > 0) {
            clearOccupiedCells();
            mShortcutsAndWidgets.removeAllViewsInLayout();
        }
    }

    public void removeViewWithoutMarkingCells(View view) {
        mShortcutsAndWidgets.removeView(view);
    }

    @Override
    public void removeView(View view) {
        markCellsAsUnoccupiedForView(view);
        mShortcutsAndWidgets.removeView(view);
    }


    @Override
    public void removeViewInLayout(View view) {
        markCellsAsUnoccupiedForView(view);
        mShortcutsAndWidgets.removeViewInLayout(view);
    }

    @Override
    public void removeViews(int start, int count) {
        for (int i = start; i < start + count; i++) {
            markCellsAsUnoccupiedForView(mShortcutsAndWidgets.getChildAt(i));
        }
        mShortcutsAndWidgets.removeViews(start, count);
    }

    @Override
    public void removeViewsInLayout(int start, int count) {
        for (int i = start; i < start + count; i++) {
            markCellsAsUnoccupiedForView(mShortcutsAndWidgets.getChildAt(i));
        }
        mShortcutsAndWidgets.removeViewsInLayout(start, count);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getParent() instanceof Workspace) {
            Workspace workspace = (Workspace) getParent();
            if (workspace.canResolveScreenId(this)) {
                mCellInfo.screenId = workspace.getIdForScreen(this);
            }
        }
    }

    public void setTagToCellInfoForPoint(int touchX, int touchY) {
        final CellInfo cellInfo = mCellInfo;
        Rect frame = mRect;
        final int x = touchX + getScrollX();
        final int y = touchY + getScrollY();
        final int count = mShortcutsAndWidgets.getChildCount();

        boolean found = false;
        for (int i = count - 1; i >= 0; i--) {
            final View child = mShortcutsAndWidgets.getChildAt(i);
            final LayoutParams lp = (LayoutParams) child.getLayoutParams();

            if ((child.getVisibility() == VISIBLE || child.getAnimation() != null) &&
                    lp.isLockedToGrid) {
                if (LauncherAppWidgetHostView.isScaled(child)) {
                    // Where the widget is drawn: the hit rect has the scale and the centring
                    // translation of ShortcutAndWidgetContainer.onLayout() in it. It is relative
                    // to that container, which sits in this view at its own left and top. (The
                    // formula here before was fitted to a scale of 1.75 and missed the widget
                    // altogether at any other.)
                    child.getHitRect(frame);
                    frame.offset(mShortcutsAndWidgets.getLeft(), mShortcutsAndWidgets.getTop());
                } else {
                    float scale = child.getScaleX();
                    frame.set(child.getLeft(), child.getTop(), child.getRight(), child.getBottom());
                    // The child hit rect is relative to the CellLayoutChildren parent, so we need
                    // to offset that by this CellLayout's padding to test an (x,y) point that is
                    // relative to this view.
                    frame.offset(getPaddingLeft(), getPaddingTop());
                    frame.inset((int) (frame.width() * (1f - scale) / 2),
                            (int) (frame.height() * (1f - scale) / 2));
                }
                if (frame.contains(x, y)) {
                    cellInfo.cell = child;
                    cellInfo.cellX = lp.cellX;
                    cellInfo.cellY = lp.cellY;
                    cellInfo.spanX = lp.cellHSpan;
                    cellInfo.spanY = lp.cellVSpan;
                    found = true;
                    break;
                }
            }
        }

        mLastDownOnOccupiedCell = found;

        if (!found) {
            final int cellXY[] = mTmpXY;
            pointToCellExact(x, y, cellXY);

            cellInfo.cell = null;
            cellInfo.cellX = cellXY[0];
            cellInfo.cellY = cellXY[1];
            cellInfo.spanX = 1;
            cellInfo.spanY = 1;
        }
        setTag(cellInfo);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        // First we clear the tag to ensure that on every touch down we start with a fresh slate,
        // even in the case where we return early. Not clearing here was causing bugs whereby on
        // long-press we'd end up picking up an item from a previous drag operation.
        final int action = ev.getAction();

        if (action == MotionEvent.ACTION_DOWN) {
            clearTagCellInfo();
        }

        if (mInterceptTouchListener != null && mInterceptTouchListener.onTouch(this, ev)) {
            return true;
        }

        if (action == MotionEvent.ACTION_DOWN) {
            setTagToCellInfoForPoint((int) ev.getX(), (int) ev.getY());
        }

        return false;
    }

    private void clearTagCellInfo() {
        final CellInfo cellInfo = mCellInfo;
        cellInfo.cell = null;
        cellInfo.cellX = -1;
        cellInfo.cellY = -1;
        cellInfo.spanX = 0;
        cellInfo.spanY = 0;
        setTag(cellInfo);
    }

    public CellInfo getTag() {
        return (CellInfo) super.getTag();
    }

    /**
     * Given a point, return the cell that strictly encloses that point
     * @param x X coordinate of the point
     * @param y Y coordinate of the point
     * @param result Array of 2 ints to hold the x and y coordinate of the cell
     */
    void pointToCellExact(int x, int y, int[] result) {
        final int hStartPadding = gridLeft();
        final int vStartPadding = gridTop();

        result[0] = (x - hStartPadding) / (mCellWidth + mWidthGap);
        result[1] = (y - vStartPadding) / (mCellHeight + mHeightGap);

        final int xAxis = mCountX;
        final int yAxis = mCountY;

        if (result[0] < 0) result[0] = 0;
        if (result[0] >= xAxis) result[0] = xAxis - 1;
        if (result[1] < 0) result[1] = 0;
        if (result[1] >= yAxis) result[1] = yAxis - 1;
    }

    /**
     * Given a point, return the cell that most closely encloses that point
     * @param x X coordinate of the point
     * @param y Y coordinate of the point
     * @param result Array of 2 ints to hold the x and y coordinate of the cell
     */
    void pointToCellRounded(int x, int y, int[] result) {
        pointToCellExact(x + (mCellWidth / 2), y + (mCellHeight / 2), result);
    }

    /**
     * Given a cell coordinate, return the point that represents the upper left corner of that cell
     *
     * @param cellX X coordinate of the cell
     * @param cellY Y coordinate of the cell
     *
     * @param result Array of 2 ints to hold the x and y coordinate of the point
     */
    void cellToPoint(int cellX, int cellY, int[] result) {
        final int hStartPadding = gridLeft();
        final int vStartPadding = gridTop();

        result[0] = hStartPadding + cellX * (mCellWidth + mWidthGap);
        // Apply extra padding only to the first row
        if (cellY == 0) {
            result[1] = vStartPadding + 20 + cellY * (mCellHeight + mHeightGap);
        } else {
            result[1] = vStartPadding + cellY * (mCellHeight + mHeightGap);
        }
    }

    /**
     * Given a cell coordinate, return the point that represents the center of the cell
     *
     * @param cellX X coordinate of the cell
     * @param cellY Y coordinate of the cell
     *
     * @param result Array of 2 ints to hold the x and y coordinate of the point
     */
    void cellToCenterPoint(int cellX, int cellY, int[] result) {
        regionToCenterPoint(cellX, cellY, 1, 1, result);
    }

    /**
     * Given a cell coordinate and span return the point that represents the center of the regio
     *
     * @param cellX X coordinate of the cell
     * @param cellY Y coordinate of the cell
     *
     * @param result Array of 2 ints to hold the x and y coordinate of the point
     */
    void regionToCenterPoint(int cellX, int cellY, int spanX, int spanY, int[] result) {
        final int hStartPadding = gridLeft();
        final int vStartPadding = gridTop();
        result[0] = hStartPadding + cellX * (mCellWidth + mWidthGap) +
                (spanX * mCellWidth + (spanX - 1) * mWidthGap) / 2;
        result[1] = vStartPadding + cellY * (mCellHeight + mHeightGap) +
                (spanY * mCellHeight + (spanY - 1) * mHeightGap) / 2;
    }

     /**
     * Given a cell coordinate and span fills out a corresponding pixel rect
     *
     * @param cellX X coordinate of the cell
     * @param cellY Y coordinate of the cell
     * @param result Rect in which to write the result
     */
     void regionToRect(int cellX, int cellY, int spanX, int spanY, Rect result) {
        final int hStartPadding = gridLeft();
        final int vStartPadding = gridTop();
        final int left = hStartPadding + cellX * (mCellWidth + mWidthGap);
        final int top = vStartPadding + cellY * (mCellHeight + mHeightGap);
        result.set(left, top, left + (spanX * mCellWidth + (spanX - 1) * mWidthGap),
                top + (spanY * mCellHeight + (spanY - 1) * mHeightGap));
    }

    /** Folder actions address the icon by its stored cell, even when its centre lies on
     * the boundary between two or four original cells. */
    float folderTargetDistance(float x, float y, int[] cell) {
        for (int i = 0; i < mShortcutsAndWidgets.getChildCount(); i++) {
            View child = mShortcutsAndWidgets.getChildAt(i);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.halfCell == 0 || !(child.getTag() instanceof ShortcutInfo
                    || child.getTag() instanceof FolderInfo)) continue;
            Rect area = new Rect();
            regionToRect(lp.cellX, lp.cellY, 1, 1, area);
            offsetForHalfCell(area, lp.halfCell);
            if (area.contains((int) x, (int) y)) {
                cell[0] = lp.cellX;
                cell[1] = lp.cellY;
                float[] icon = placedIconCentre(lp.cellX, lp.cellY, lp.halfCell);
                if (icon != null) return (float) Math.hypot(x - icon[0], y - icon[1]);
                return (float) Math.hypot(x - area.exactCenterX(), y - area.exactCenterY());
            }
        }
        View child = getChildAt(cell[0], cell[1]);
        if (child != null && ((LayoutParams) child.getLayoutParams()).halfCell != 0) {
            return Float.MAX_VALUE;
        }
        return getDistanceFromCell(x, y, cell);
    }

    /** The middle of the picture of an icon in this cell with "Icon position" chosen (IconPlace), null without. */
    private float[] placedIconCentre(int cellX, int cellY, int halfCell) {
        IconPlace.Box box = mShortcutsAndWidgets.iconBox(cellX, cellY, halfCell);
        return box == null ? null : new float[] {getPaddingLeft() + box.x() + box.width() / 2f,
                getPaddingTop() + box.y() + mShortcutsAndWidgets.iconPx() / 2f};
    }

    public float getDistanceFromCell(float x, float y, int[] cell) {
        float[] icon = placedIconCentre(cell[0], cell[1], 0);
        if (icon != null) {
            return (float) Math.hypot(x - icon[0], y - icon[1]);
        }
        cellToCenterPoint(cell[0], cell[1], mTmpPoint);
        float distance = (float) Math.sqrt( Math.pow(x - mTmpPoint[0], 2) +
                Math.pow(y - mTmpPoint[1], 2));
        return distance;
    }

    int getCellWidth() {
        return mCellWidth;
    }

    int getCellHeight() {
        return mCellHeight;
    }

    int getWidthGap() {
        return mWidthGap;
    }

    int getHeightGap() {
        return mHeightGap;
    }

    Rect getContentRect(Rect r) {
        if (r == null) {
            r = new Rect();
        }
        int left = getPaddingLeft();
        int top = getPaddingTop();
        int right = left + getWidth() - getPaddingLeft() - getPaddingRight();
        int bottom = top + getHeight() - getPaddingTop() - getPaddingBottom();
        r.set(left, top, right, bottom);
        return r;
    }

    /** Return a rect that has the cellWidth/cellHeight (left, top), and
     * widthGap/heightGap (right, bottom) */
    static void getMetrics(Rect metrics, int paddedMeasureWidth,
            int paddedMeasureHeight, int countX, int countY) {
        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
        metrics.set(grid.calculateCellWidth(paddedMeasureWidth, countX),
                grid.calculateCellHeight(paddedMeasureHeight, countY), 0, 0);
    }

    public void setFixedSize(int width, int height) {
        mFixedWidth = width;
        mFixedHeight = height;
    }

    private int measuredWidthSpec, measuredHeightSpec;

    boolean canReuseGridMeasure(int width, int height) {
        return isLaidOut() && !isLayoutRequested()
                && width == measuredWidthSpec && height == measuredHeightSpec
                && MeasureSpec.getMode(width) == MeasureSpec.EXACTLY
                && MeasureSpec.getMode(height) == MeasureSpec.EXACTLY
                && getWidth() == MeasureSpec.getSize(width) && getWidth() == getMeasuredWidth()
                && getHeight() == MeasureSpec.getSize(height) && getHeight() == getMeasuredHeight()
                && !mShortcutsAndWidgets.isLayoutRequested();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (BuildConfig.DEBUG) android.os.Trace.beginSection("Home.cells.measure");
        try {
            measureCells(widthMeasureSpec, heightMeasureSpec);
            measuredWidthSpec = widthMeasureSpec;
            measuredHeightSpec = heightMeasureSpec;
        } finally {
            if (BuildConfig.DEBUG) android.os.Trace.endSection();
        }
    }

    private void measureCells(int widthMeasureSpec, int heightMeasureSpec) {
        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();

        int widthSpecMode = MeasureSpec.getMode(widthMeasureSpec);
        int heightSpecMode = MeasureSpec.getMode(heightMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int heightSize =  MeasureSpec.getSize(heightMeasureSpec);
        int childWidthSize = widthSize - (getPaddingLeft() + getPaddingRight());
        int childHeightSize = heightSize - (getPaddingTop() + getPaddingBottom());
        if (mBarInsets != null) {
            updateGridGeometry(childWidthSize, childHeightSize);
        }
        if (mFixedCellWidth < 0 || mFixedCellHeight < 0) {
            // The cells share what the bars leave of the page; the children below keep the whole page
            int cw = grid.calculateCellWidth(
                    Math.max(mCountX, childWidthSize - mGridInsetLeft - mGridInsetRight), mCountX);
            int ch = grid.calculateCellHeight(
                    Math.max(mCountY, childHeightSize - mGridInsetTop - mGridInsetBottom), mCountY);
            if (cw != mCellWidth || ch != mCellHeight) {
                mCellWidth = cw;
                mCellHeight = ch;
                mShortcutsAndWidgets.setCellDimensions(mCellWidth, mCellHeight, mWidthGap,
                        mHeightGap, mCountX, mCountY);
            }
            if (mFirstPage != null) {
                mShortcutsAndWidgets.setFitIconPxWhileMeasuring(fitIconPx());
            }
        }

        int newWidth = childWidthSize;
        int newHeight = childHeightSize;
        if (mFixedWidth > 0 && mFixedHeight > 0) {
            newWidth = mFixedWidth;
            newHeight = mFixedHeight;
        } else if (widthSpecMode == MeasureSpec.UNSPECIFIED || heightSpecMode == MeasureSpec.UNSPECIFIED) {
            throw new RuntimeException("CellLayout cannot have UNSPECIFIED dimensions");
        }

        int numWidthGaps = mCountX - 1;
        int numHeightGaps = mCountY - 1;

        if (mOriginalWidthGap < 0 || mOriginalHeightGap < 0) {
            int hSpace = childWidthSize;
            int vSpace = childHeightSize;
            int hFreeSpace = hSpace - (mCountX * mCellWidth);
            int vFreeSpace = vSpace - (mCountY * mCellHeight);
            mWidthGap = Math.min(mMaxGap, numWidthGaps > 0 ? (hFreeSpace / numWidthGaps) : 0);
            mHeightGap = Math.min(mMaxGap,numHeightGaps > 0 ? (vFreeSpace / numHeightGaps) : 0);
            mShortcutsAndWidgets.setCellDimensions(mCellWidth, mCellHeight, mWidthGap,
                    mHeightGap, mCountX, mCountY);
        } else {
            mWidthGap = mOriginalWidthGap;
            mHeightGap = mOriginalHeightGap;
        }
        // The cells are centred in the width beside the bars, the page's other children are not (WorkspaceGrid):
        // the pixels left over when that width, of the width this view is about to take, is shared among the columns
        int ownWidth = mFixedWidth > 0 && mFixedHeight > 0 ? newWidth : widthSize;
        int slackX = ownWidth - getPaddingLeft() - getPaddingRight() - mGridInsetLeft - mGridInsetRight
                - (mCountX * mCellWidth) - Math.max(0, numWidthGaps) * mWidthGap;
        mShortcutsAndWidgets.setGridOffsetWhileMeasuring(WorkspaceGrid.firstCellX(mGridInsetLeft, slackX),
                mGridInsetTop);
        int count = getChildCount();
        int maxWidth = 0;
        int maxHeight = 0;
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            int childWidthMeasureSpec = MeasureSpec.makeMeasureSpec(newWidth,
                    MeasureSpec.EXACTLY);
            int childheightMeasureSpec = MeasureSpec.makeMeasureSpec(newHeight,
                    MeasureSpec.EXACTLY);
            child.measure(childWidthMeasureSpec, childheightMeasureSpec);
            maxWidth = Math.max(maxWidth, child.getMeasuredWidth());
            maxHeight = Math.max(maxHeight, child.getMeasuredHeight());
        }
        if (mFixedWidth > 0 && mFixedHeight > 0) {
            setMeasuredDimension(maxWidth, maxHeight);
        } else {
            setMeasuredDimension(widthSize, heightSize);
        }
        publishGridGeometry();
    }

    /**
     * Tells the settings (Helpers, which decides where custom widgets and PiPs may move) how the
     * cells are laid out. The first page has one grid and all the others another (the bars differ),
     * so the last one measured of each kind wins. A grid that is no page (a folder, the hotseat) tells nothing.
     */
    private void publishGridGeometry() {
        if (mCellWidth <= 0 || mCellHeight <= 0 || mFirstPage == null) return;
        GridGeometry grid = new GridGeometry(gridLeft(), gridTop(),
                mCellWidth + mWidthGap, mCellHeight + mHeightGap, mCountX, mCountY);
        if (grid.isUsable() && !grid.sameAs(GridGeometry.published(mFirstPage))) {
            GridGeometry.publish(mFirstPage, grid);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (BuildConfig.DEBUG) android.os.Trace.beginSection("Home.cells.layout");
        try {
            layoutCells(changed, l, t, r, b);
        } finally {
            if (BuildConfig.DEBUG) android.os.Trace.endSection();
        }
    }

    private void layoutCells(boolean changed, int l, int t, int r, int b) {
        // Every child has the whole page from its corner: the layout of the first page with its bars, and the
        // container of the cells, which begins and centres the cells itself (setGridOffset(), WorkspaceGrid)
        int left = getPaddingLeft();
        int top = getPaddingTop();
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            child.layout(left, top,
                    left + r - l,
                    top + b - t);
        }
        scheduleCustomElementPlacement();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);

        // Expand the background drawing bounds by the padding baked into the background drawable
        Rect padding = new Rect();
        mNormalBackground.getPadding(padding);
        mBackgroundRect.set(-padding.left, -padding.top, w + padding.right, h + padding.bottom);

        mForegroundRect.set(mForegroundPadding, mForegroundPadding,
                w - mForegroundPadding, h - mForegroundPadding);

        // The elements wait for the size of the page; this is the moment it is known.
        scheduleCustomElementPlacement();
    }

    /**
     * The custom elements the model assigned to this page (WorkspaceScreenPlan). They are placed
     * once the page has its size, in one post; the page is the model's plan carried out, it does
     * not look at the preferences to decide which element belongs to it.
     */
    public void setCustomElements(EnumSet<CustomElement> elements) {
        mAssignedElements = (elements == null || elements.isEmpty())
                ? EnumSet.noneOf(CustomElement.class)
                : EnumSet.copyOf(elements);
        mFailedElements.clear();
        scheduleCustomElementPlacement();
    }

    /** Whether the model assigned any custom element to this page. */
    public boolean hostsCustomElements() {
        return !mAssignedElements.isEmpty();
    }

    /** The page is measured and its cell metrics are known. */
    private boolean hasPlacementMetrics() {
        return mCellWidth > 0 && mCellHeight > 0 && mCountX > 0 && mCountY > 0
                && getWidth() > 0 && getHeight() > 0;
    }

    /**
     * Queues the placement when everything it needs is there; otherwise onSizeChanged() and
     * onLayout() call this again. A post, because both run inside a layout pass.
     */
    private void scheduleCustomElementPlacement() {
        if (mAssignedElements.isEmpty() || mPlacementPosted || areAssignedElementsPlaced()) {
            return;
        }
        if (!hasPlacementMetrics() || !(getParent() instanceof Workspace)) {
            return;
        }
        mPlacementPosted = true;
        post(mPlacementRunnable);
    }

    /**
     * An element is assigned, not placed yet, and what it waits for is the size of the page or the
     * queued post. A placement that was tried and failed is not "pending": the recovery asks again.
     */
    public boolean isCustomElementPlacementPending() {
        if (mAssignedElements.isEmpty() || areAssignedElementsPlaced()) {
            return false;
        }
        return mPlacementPosted || !hasPlacementMetrics();
    }

    private boolean areAssignedElementsPlaced() {
        for (CustomElement element : mAssignedElements) {
            if (mFailedElements.contains(element)) {
                continue;
            }
            if (!isCustomElementAttached(getCustomElementView(element))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether a child of the page takes its cells (CustomElement.takesCells): every one but the placeholder
     * of the statistics window, which only says where the window lies. It is left out of every reorder and of
     * the cells taken, so an icon or a widget can be dropped under the window.
     */
    boolean takesCells(View child) {
        if (child instanceof LauncherAppWidgetHostView && FreeformWidgets.overlapOn(getContext())) {
            return false;   // "Allow widgets to overlap": a widget takes no cell, icons may lie under it
        }
        return child == null || child != mStatsPlaceholder || CustomElement.STATS.takesCells();
    }

    /** The cells taken, counted anew from the children (after "Allow widgets to overlap" or the grid rule changed). */
    void rebuildOccupied() {
        for (int x = 0; x < mCountX; x++) {
            for (int y = 0; y < mCountY; y++) {
                mOccupied[x][y] = false;
            }
        }
        for (int i = 0; i < mShortcutsAndWidgets.getChildCount(); i++) {
            markCellsAsOccupiedForView(mShortcutsAndWidgets.getChildAt(i));
        }
        mShortcutsAndWidgets.invalidateDrawOrder();
        requestLayout();
    }

    private View getCustomElementView(CustomElement element) {
        switch (element) {
            case DATE:
                return mUserDateWidget;
            case MUSIC:
                return mUserMusicWidget;
            case RADIO:
                return mUserRadioWidget;
            case STATS:
                return mStatsPlaceholder;
            default:
                return getPipPlaceholder(element.label);
        }
    }

    /** Places every element assigned to this page that is not on it yet. */
    private void placeAssignedElements() {
        if (mAssignedElements.isEmpty() || mLauncher == null) {
            return;
        }
        Workspace workspace = mLauncher.getWorkspace();
        int pageIndex = workspace != null ? workspace.indexOfChild(this) : -1;
        if (pageIndex < 0) {
            return;
        }
        if (mLauncher.isWorkspaceLoading()) {
            // finishBindingItems() places the elements once every icon of the page is bound, so the
            // conflict handling sees them all.
            return;
        }
        prefs = HomePrefs.of(getContext());
        if (!prefs.getBoolean(Keys.USER_LAYOUT, false)) {
            clearDetachedCustomElementRefs();
            return;
        }
        if (!hasPlacementMetrics()) {
            return;
        }
        clearDetachedCustomElementRefs();
        StringBuilder placed = new StringBuilder();
        for (CustomElement element : mAssignedElements) {
            if (mFailedElements.contains(element)
                    || isCustomElementAttached(getCustomElementView(element))) {
                continue;
            }
            try {
                switch (element) {
                    case DATE:
                    case MUSIC:
                    case RADIO:
                        placeCustomWidget(element, pageIndex);
                        break;
                    case STATS:
                        addStatsPlaceholder(Keys.STATS_SCREEN);
                        break;
                    default:
                        addPipPlaceholder(element.label, element.geometryPrefix, element.screenKey);
                        break;
                }
                View view = getCustomElementView(element);
                if (isCustomElementAttached(view) && view.getLayoutParams() instanceof LayoutParams) {
                    LayoutParams lp = (LayoutParams) view.getLayoutParams();
                    placed.append(placed.length() == 0 ? "" : ", ").append(element.label).append(" [")
                            .append(lp.cellX).append(',').append(lp.cellY).append(' ')
                            .append(lp.cellHSpan).append('x').append(lp.cellVSpan).append(']');
                }
            } catch (RuntimeException e) {
                Log.e(TAG, "Custom element " + element.label + " could not be placed on page "
                        + (pageIndex + 1) + ", skipped", e);
                mFailedElements.add(element);
                // Drop the reference of a view that was created but never attached.
                clearDetachedCustomElementRefs();
            }
        }
        if (placed.length() > 0) {
            Log.i(TAG, "Custom elements on page " + (pageIndex + 1) + " (screen "
                    + workspace.getIdForScreen(this) + "): " + placed);
        }
        // Every element is in place: two items never share a cell (CellOverlap)
        resolveOverlappingItems("elements placed");
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(mPlacementRunnable);
        mPlacementPosted = false;
    }

    @Override
    protected void setChildrenDrawingCacheEnabled(boolean enabled) {
        mShortcutsAndWidgets.setChildrenDrawingCacheEnabled(enabled);
    }

    @Override
    protected void setChildrenDrawnWithCacheEnabled(boolean enabled) {
        mShortcutsAndWidgets.setChildrenDrawnWithCacheEnabled(enabled);
    }

    public float getBackgroundAlpha() {
        return mBackgroundAlpha;
    }

    public void setBackgroundAlphaMultiplier(float multiplier) {
        if (mBackgroundAlphaMultiplier != multiplier) {
            mBackgroundAlphaMultiplier = multiplier;
            invalidate();
        }
    }

    public float getBackgroundAlphaMultiplier() {
        return mBackgroundAlphaMultiplier;
    }

    public void setBackgroundAlpha(float alpha) {
        if (mBackgroundAlpha != alpha) {
            mBackgroundAlpha = alpha;
            invalidate();
        }
    }

    public void setShortcutAndWidgetAlpha(float alpha) {
        final int childCount = getChildCount();
        for (int i = 0; i < childCount; i++) {
            getChildAt(i).setAlpha(alpha);
        }
    }

    public ShortcutAndWidgetContainer getShortcutsAndWidgets() {
        if (getChildCount() > 0) {
            return (ShortcutAndWidgetContainer) getChildAt(0);
        }
        return null;
    }

    public View getChildAt(int x, int y) {
        return mShortcutsAndWidgets.getChildAt(x, y);
    }

    public boolean animateChildToPosition(final View child, int cellX, int cellY, int duration,
            int delay, boolean permanent, boolean adjustOccupied) {
        ShortcutAndWidgetContainer clc = getShortcutsAndWidgets();
        boolean[][] occupied = mOccupied;
        if (!permanent) {
            occupied = mTmpOccupied;
        }

        if (clc.indexOfChild(child) != -1) {
            final LayoutParams lp = (LayoutParams) child.getLayoutParams();
            final ItemInfo info;
            try {
                info = (ItemInfo) child.getTag();
            } catch (Exception e) {
                Log.e(TAG, "animateChildToPosition error: " + e.getMessage());
                return false;
            }

            // We cancel any existing animations
            if (mReorderAnimators.containsKey(lp)) {
                mReorderAnimators.get(lp).cancel();
                mReorderAnimators.remove(lp);
            }

            final int oldX = lp.x;
            final int oldY = lp.y;
            if (adjustOccupied) {
                occupied[lp.cellX][lp.cellY] = false;
                occupied[cellX][cellY] = true;
            }
            lp.isLockedToGrid = true;
            if (permanent) {
                // For good: the temporary cell too (LayoutParams.setCell)
                lp.cellX = lp.tmpCellX = info.cellX = cellX;
                lp.cellY = lp.tmpCellY = info.cellY = cellY;
            } else {
                lp.tmpCellX = cellX;
                lp.tmpCellY = cellY;
            }
            clc.setupLp(lp, child);
            lp.isLockedToGrid = false;
            final int newX = lp.x;
            final int newY = lp.y;

            lp.x = oldX;
            lp.y = oldY;

            // Exit early if we're not actually moving the view
            if (oldX == newX && oldY == newY) {
                lp.isLockedToGrid = true;
                return true;
            }

            ValueAnimator va = LauncherAnimUtils.ofFloat(child, 0f, 1f);
            va.setDuration(duration);
            mReorderAnimators.put(lp, va);

            va.addUpdateListener(new AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    float r = ((Float) animation.getAnimatedValue()).floatValue();
                    lp.x = (int) ((1 - r) * oldX + r * newX);
                    lp.y = (int) ((1 - r) * oldY + r * newY);
                    child.requestLayout();
                }
            });
            va.addListener(new AnimatorListenerAdapter() {
                boolean cancelled = false;
                public void onAnimationEnd(Animator animation) {
                    // If the animation was cancelled, it means that another animation
                    // has interrupted this one, and we don't want to lock the item into
                    // place just yet.
                    if (!cancelled) {
                        lp.isLockedToGrid = true;
                        child.requestLayout();
                    }
                    if (mReorderAnimators.containsKey(lp)) {
                        mReorderAnimators.remove(lp);
                    }
                }
                public void onAnimationCancel(Animator animation) {
                    cancelled = true;
                }
            });
            va.setStartDelay(delay);
            va.start();
            return true;
        }
        return false;
    }

    /**
     * Estimate where the top left cell of the dragged item will land if it is dropped.
     *
     * @param originX The X value of the top left corner of the item
     * @param originY The Y value of the top left corner of the item
     * @param spanX The number of horizontal cells that the item spans
     * @param spanY The number of vertical cells that the item spans
     * @param result The estimated drop cell X and Y.
     */
    void estimateDropCell(int originX, int originY, int spanX, int spanY, int[] result) {
        final int countX = mCountX;
        final int countY = mCountY;

        // pointToCellRounded takes the top left of a cell but will pad that with
        // cellWidth/2 and cellHeight/2 when finding the matching cell
        pointToCellRounded(originX, originY, result);

        // If the item isn't fully on this screen, snap to the edges
        int rightOverhang = result[0] + spanX - countX;
        if (rightOverhang > 0) {
            result[0] -= rightOverhang; // Snap to right
        }
        result[0] = Math.max(0, result[0]); // Snap to left
        int bottomOverhang = result[1] + spanY - countY;
        if (bottomOverhang > 0) {
            result[1] -= bottomOverhang; // Snap to bottom
        }
        result[1] = Math.max(0, result[1]); // Snap to top
    }

    /** Returns the nearest half-cell anchor when its whole footprint is free. Occupied targets
     * continue through folder creation and the existing reorder/resize solver. */
    Rect snappedSlot(float x, float y, int spanX, int spanY, View ignore) {
        int left = HalfGrid.nearest(x, gridLeft(), mCellWidth + mWidthGap, mWidthGap, spanX, mCountX);
        int top = HalfGrid.nearest(y, gridTop(), mCellHeight + mHeightGap, mHeightGap, spanY, mCountY);
        if (left < 0 || top < 0) return null;
        Rect slot = new Rect(left, top, left + 2 * spanX, top + 2 * spanY);
        return slotVacant(slot, ignore) ? slot : null;
    }

    boolean slotVacant(Rect slot, View ignore) {
        if (slot.left < 0 || slot.top < 0 || slot.right > 2 * mCountX || slot.bottom > 2 * mCountY
                || slot.isEmpty()) return false;
        if (shouldExcludeFirstBottomCell() && Rect.intersects(slot,
                HalfGrid.bounds(cornerCellX(), cornerCellY(), 1, 1, 0))) return false;
        for (int i = 0; i < mShortcutsAndWidgets.getChildCount(); i++) {
            View child = mShortcutsAndWidgets.getChildAt(i);
            if (child == ignore || !takesCells(child)) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int childX = 2 * lp.cellX + HalfGrid.x(lp.halfCell);
            int childY = 2 * lp.cellY + HalfGrid.y(lp.halfCell);
            if (slot.intersects(childX, childY, childX + 2 * lp.cellHSpan,
                    childY + 2 * lp.cellVSpan)) return false;
        }
        return true;
    }

    void visualizeDropLocation(View v, Bitmap dragOutline, int originX, int originY, int cellX,
            int cellY, int spanX, int spanY, boolean resize, Point dragOffset, Rect dragRegion) {
        visualizeDropLocation(v, dragOutline, originX, originY, cellX, cellY, spanX, spanY,
                resize, dragOffset, dragRegion, 0);
    }

    void visualizeDropLocation(View v, Bitmap dragOutline, int originX, int originY, int cellX,
            int cellY, int spanX, int spanY, boolean resize, Point dragOffset, Rect dragRegion, int halfCell) {
        final int oldDragCellX = mDragCell[0];
        final int oldDragCellY = mDragCell[1];

        // No outline, nothing to show: a widget dragged where widgets may overlap has none (LoadPlacement), and every
        // way on below measures the outline
        if (cellX < 0 || cellY < 0 || spanX <= 0 || spanY <= 0) {
            clearDragOutlines();
            return;
        }
        Rect slot = HalfGrid.bounds(cellX, cellY, spanX, spanY, halfCell);
        boolean changed = !slot.equals(mPreviewSlot);
        if (getParent() instanceof Workspace && changed) {
            mPreviewSlot = slot;
            invalidate();
        }
        if (dragOutline == null) {
            return;
        }

        if (cellX != oldDragCellX || cellY != oldDragCellY
                || (mPreviewSlot != null && changed)) {
            mDragCell[0] = cellX;
            mDragCell[1] = cellY;
            // Find the top left corner of the rect the object will occupy
            final int[] topLeft = mTmpPoint;
            cellToPoint(cellX, cellY, topLeft);

            int left = topLeft[0];
            int top = topLeft[1];


            if (v != null && dragOffset == null) {
                // When drawing the drag outline, it did not account for margin offsets
                // added by the view's parent.
                MarginLayoutParams lp = (MarginLayoutParams) v.getLayoutParams();
                left += lp.leftMargin;
                //top += lp.topMargin;

                // Offsets due to the size difference between the View and the dragOutline.
                // There is a size difference to account for the outer blur, which may lie
                // outside the bounds of the view.
                //top += (v.getHeight() - dragOutline.getHeight()) / 2;
                // We center about the x axis
                left += ((mCellWidth * spanX) + ((spanX - 1) * mWidthGap)
                        - dragOutline.getWidth()) / 2;
            } else {
                if (dragOffset != null && dragRegion != null) {
                    // Center the drag region *horizontally* in the cell and apply a drag
                    // outline offset
                    left += dragOffset.x + ((mCellWidth * spanX) + ((spanX - 1) * mWidthGap)
                             - dragRegion.width()) / 2;
                    // The icon sits centred in a cell taller than its content (measureChild()
                    // pads it by the same amount): without this the outline showed at the top of
                    // the cell, above where the icon lands. FYT cells fit their content (no
                    // padding), phones' are taller.
                    int cHeight = getShortcutsAndWidgets().getCellContentHeight();
                    int cellPaddingY = (int) Math.max(0, ((mCellHeight - cHeight) / 2f));
                    top += dragOffset.y + cellPaddingY;
                    // With "Icon position" chosen the outline shows where the icon will stand (IconPlace); the half
                    // cell is added below
                    IconPlace.Box box = spanX == 1 && spanY == 1 && !resize && !(v instanceof LauncherAppWidgetHostView)
                            ? mShortcutsAndWidgets.iconBox(cellX, cellY, 0) : null;
                    if (box != null) {
                        left = getPaddingLeft() + box.x() + dragOffset.x + (box.width() - dragRegion.width()) / 2;
                        top = getPaddingTop() + box.y() + dragOffset.y;
                    }
                } else {
                    // Center the drag outline in the cell
                    left += ((mCellWidth * spanX) + ((spanX - 1) * mWidthGap)
                            - dragOutline.getWidth()) / 2;
                    //top += ((mCellHeight * spanY) + ((spanY - 1) * mHeightGap)
                            //- dragOutline.getHeight()) / 2;
                }
            }
            final int oldIndex = mDragOutlineCurrent;
            mDragOutlineAnims[oldIndex].animateOut();
            mDragOutlineCurrent = (oldIndex + 1) % mDragOutlines.length;
            Rect r = mDragOutlines[mDragOutlineCurrent];
            r.set(left, top, left + dragOutline.getWidth(), top + dragOutline.getHeight());
            if (resize) {
                cellToRect(cellX, cellY, spanX, spanY, r);
            }

            if (BuildConfig.DEBUG) {
                Rect field = mDebugDropFields[mDragOutlineCurrent];
                cellToRect(cellX, cellY, spanX, spanY, field);
                offsetForHalfCell(field, halfCell);
            }
            offsetForHalfCell(r, halfCell);
            mDragOutlineAnims[mDragOutlineCurrent].setTag(dragOutline);
            mDragOutlineAnims[mDragOutlineCurrent].animateIn();
        }
    }

    void getCurrentOutlineCenter(int[] center) {
        Rect outline = mDragOutlines[mDragOutlineCurrent];
        center[0] = outline.centerX();
        center[1] = outline.centerY();
    }

    void offsetForHalfCell(Rect rect, int halfCell) {
        rect.offset(HalfGrid.offset(HalfGrid.x(halfCell), mCellWidth + mWidthGap),
                HalfGrid.offset(HalfGrid.y(halfCell), mCellHeight + mHeightGap));
    }

    Rect previewSlot() {
        return mPreviewSlot;
    }

    private void clearPreviewSlot() {
        if (mPreviewSlot != null) {
            mPreviewSlot = null;
            invalidate();
        }
    }

    public void clearDragOutlines() {
        clearPreviewSlot();
        final int oldIndex = mDragOutlineCurrent;
        mDragOutlineAnims[oldIndex].animateOut();
        mDragCell[0] = mDragCell[1] = -1;
    }

    /**
     * Every outline gone at once, without the fade of {@link #clearDragOutlines} (900 ms): a widget dragged where widgets
     * may overlap shows no outline at all (the owner on the A55, 2026-11-28: a picture of the widget stayed on the grid
     * for a second or two when its drag began).
     *
     * @return whether an outline was still seen
     */
    boolean dropDragOutlinesNow() {
        clearPreviewSlot();
        boolean seen = false;
        for (int i = 0; i < mDragOutlineAnims.length; i++) {
            seen |= mDragOutlineAlphas[i] > 0f;
            mDragOutlineAnims[i].cancel();
            mDragOutlineAnims[i].setTag(null);
            mDragOutlineAlphas[i] = 0f;
        }
        mDragCell[0] = mDragCell[1] = -1;
        if (seen) {
            invalidate();
        }
        return seen;
    }

    /**
     * Find a vacant area that will fit the given bounds nearest the requested
     * cell location. Uses Euclidean distance to score multiple vacant areas.
     *
     * @param pixelX The X location at which you want to search for a vacant area.
     * @param pixelY The Y location at which you want to search for a vacant area.
     * @param spanX Horizontal span of the object.
     * @param spanY Vertical span of the object.
     * @param result Array in which to place the result, or null (in which case a new array will
     *        be allocated)
     * @return The X, Y cell of a vacant area that can contain this object,
     *         nearest the requested location.
     */
    int[] findNearestVacantArea(int pixelX, int pixelY, int spanX, int spanY,
            int[] result) {
        return findNearestVacantArea(pixelX, pixelY, spanX, spanY, null, result);
    }

    /**
     * Find a vacant area that will fit the given bounds nearest the requested
     * cell location. Uses Euclidean distance to score multiple vacant areas.
     *
     * @param pixelX The X location at which you want to search for a vacant area.
     * @param pixelY The Y location at which you want to search for a vacant area.
     * @param minSpanX The minimum horizontal span required
     * @param minSpanY The minimum vertical span required
     * @param spanX Horizontal span of the object.
     * @param spanY Vertical span of the object.
     * @param result Array in which to place the result, or null (in which case a new array will
     *        be allocated)
     * @return The X, Y cell of a vacant area that can contain this object,
     *         nearest the requested location.
     */
    int[] findNearestVacantArea(int pixelX, int pixelY, int minSpanX, int minSpanY, int spanX,
            int spanY, int[] result, int[] resultSpan) {
        return findNearestVacantArea(pixelX, pixelY, minSpanX, minSpanY, spanX, spanY, null,
                result, resultSpan);
    }

    /**
     * Find a vacant area that will fit the given bounds nearest the requested
     * cell location. Uses Euclidean distance to score multiple vacant areas.
     *
     * @param pixelX The X location at which you want to search for a vacant area.
     * @param pixelY The Y location at which you want to search for a vacant area.
     * @param spanX Horizontal span of the object.
     * @param spanY Vertical span of the object.
     * @param ignoreOccupied If true, the result can be an occupied cell
     * @param result Array in which to place the result, or null (in which case a new array will
     *        be allocated)
     * @return The X, Y cell of a vacant area that can contain this object,
     *         nearest the requested location.
     */
    int[] findNearestArea(int pixelX, int pixelY, int spanX, int spanY, View ignoreView,
            boolean ignoreOccupied, int[] result) {
        return findNearestArea(pixelX, pixelY, spanX, spanY,
                spanX, spanY, ignoreView, ignoreOccupied, result, null, mOccupied);
    }

    private final Stack<Rect> mTempRectStack = new Stack<Rect>();
    private void lazyInitTempRectStack() {
        if (mTempRectStack.isEmpty()) {
            for (int i = 0; i < mCountX * mCountY; i++) {
                mTempRectStack.push(new Rect());
            }
        }
    }

    private void recycleTempRects(Stack<Rect> used) {
        while (!used.isEmpty()) {
            mTempRectStack.push(used.pop());
        }
    }

    /** The sides of the bars and of the handle, from the one place that reads them (BarLayouts). */
    private BarLayout barSides() {
        // Kept between changes of the settings: the search for a cell asks for every move (TouchSettings)
        return TouchSettings.barSides(getContext());
    }

    /**
     * The cell the auto-hide bar reserves: the corner on the handle's side, which is where the handle
     * lies and, when the vertical bar is on the same side, the collapsed bar's button.
     */
    private int cornerCellX() {
        return barSides().cornerCellX(mCountX);
    }

    private int cornerCellY() {
        return barSides().cornerCellY(mCountY);
    }

    /**
     * Whether the auto-hide bar's handle keeps the corner cell of this page, while it is the page shown.
     * The row of a bar that does not hide is no question for a search: it is not in the grid of the page
     * at all (WorkspaceGrid, useWorkspaceGrid()).
     */
    private boolean shouldExcludeFirstBottomCell() {
        int page = shownWorkspacePage();
        return page >= 0 && TouchSettings.cornerCell(getContext(), page == 0);
    }

    /**
     * The index of this page when it is a page of the workspace and the one shown now, else -1.
     * Only the page itself: a folder's grid is a CellLayout too, and with a page shown it lost its
     * last row (or its first bottom cell), which in a new folder's 1 x 1 grid is the only cell --
     * the items got no cell and no view, and the drop crashed in Folder.hideItem().
     */
    private int shownWorkspacePage() {
        Workspace workspace = mLauncher.getWorkspace();
        if (workspace == null || workspace.getChildCount() == 0) {
            return -1;
        }
        int index = workspace.indexOfChild(this);
        return index >= 0 && workspace.getCurrentPage() == index ? index : -1;
    }

    /**
     * Find a vacant area that will fit the given bounds nearest the requested
     * cell location. Uses Euclidean distance to score multiple vacant areas.
     *
     * @param pixelX The X location at which you want to search for a vacant area.
     * @param pixelY The Y location at which you want to search for a vacant area.
     * @param minSpanX The minimum horizontal span required
     * @param minSpanY The minimum vertical span required
     * @param spanX Horizontal span of the object.
     * @param spanY Vertical span of the object.
     * @param ignoreOccupied If true, the result can be an occupied cell
     * @param result Array in which to place the result, or null (in which case a new array will
     *        be allocated)
     * @return The X, Y cell of a vacant area that can contain this object,
     *         nearest the requested location.
     */
    int[] findNearestArea(int pixelX, int pixelY, int minSpanX, int minSpanY, int spanX, int spanY,
            View ignoreView, boolean ignoreOccupied, int[] result, int[] resultSpan,
            boolean[][] occupied) {
        lazyInitTempRectStack();
        // mark space take by ignoreView as available (method checks if ignoreView is null)
        markCellsAsUnoccupiedForView(ignoreView, occupied);

        // For items with a spanX / spanY > 1, the passed in point (pixelX, pixelY) corresponds
        // to the center of the item, but we are searching based on the top-left cell, so
        // we translate the point over to correspond to the top-left.
        pixelX -= (mCellWidth + mWidthGap) * (spanX - 1) / 2f;
        pixelY -= (mCellHeight + mHeightGap) * (spanY - 1) / 2f;

        // Keep track of best-scoring drop area
        final int[] bestXY = result != null ? result : new int[2];
        double bestDistance = Double.MAX_VALUE;
        final Rect bestRect = new Rect(-1, -1, -1, -1);
        final Stack<Rect> validRegions = new Stack<Rect>();

        final int countX = mCountX;
        final int countY;
        // Only the corner cell of an auto-hide bar is left out; a bar's row is not in the grid. The
        // preferences are looked up once: this runs hundreds of times for one move of a reorder
        if (prefs == null) {
            prefs = HomePrefs.of(getContext());
        }
        boolean shouldExcludeFirstCell = shouldExcludeFirstBottomCell();

        final int cornerX = cornerCellX();
        final int cornerY = cornerCellY();
        final int firstRow = 0;
        countY = mCountY;

        if (minSpanX <= 0 || minSpanY <= 0 || spanX <= 0 || spanY <= 0 ||
                spanX < minSpanX || spanY < minSpanY) {
            // No area for such sizes: -1, -1 as for a full page, not the 0,0 the array starts with (DropSpan)
            bestXY[0] = -1;
            bestXY[1] = -1;
            if (resultSpan != null) {
                resultSpan[0] = -1;
                resultSpan[1] = -1;
            }
            markCellsAsOccupiedForView(ignoreView, occupied);
            return bestXY;
        }

        for (int y = firstRow; y < countY - (minSpanY - 1); y++) {
            inner:
            for (int x = 0; x < countX - (minSpanX - 1); x++) {
                // Check if this is the excluded corner cell
                if (shouldExcludeFirstCell && y == cornerY && x == cornerX) {
                    continue inner; // Skip the first cell in bottom row
                }
                int ySize = -1;
                int xSize = -1;
                if (ignoreOccupied) {
                    // First, let's see if this thing fits anywhere
                    for (int i = 0; i < minSpanX; i++) {
                        for (int j = 0; j < minSpanY; j++) {
                            // Also check if any part of the span would cover the excluded cell
                            if (shouldExcludeFirstCell && (y + j) == cornerY && (x + i) == cornerX) {
                                continue inner;
                            }
                            if (occupied[x + i][y + j]) {
                                continue inner;
                            }
                        }
                    }
                    xSize = minSpanX;
                    ySize = minSpanY;

                    // We know that the item will fit at _some_ acceptable size, now let's see
                    // how big we can make it. We'll alternate between incrementing x and y spans
                    // until we hit a limit.
                    boolean incX = true;
                    boolean hitMaxX = xSize >= spanX;
                    boolean hitMaxY = ySize >= spanY;
                    while (!(hitMaxX && hitMaxY)) {
                        if (incX && !hitMaxX) {
                            for (int j = 0; j < ySize; j++) {
                                if (x + xSize > countX -1 || occupied[x + xSize][y + j]) {
                                    // We can't move out horizontally
                                    hitMaxX = true;
                                }
                            }
                            if (!hitMaxX) {
                                xSize++;
                            }
                        } else if (!hitMaxY) {
                            for (int i = 0; i < xSize; i++) {
                                if (y + ySize > countY - 1 || occupied[x + i][y + ySize]) {
                                    // We can't move out vertically
                                    hitMaxY = true;
                                }
                            }
                            if (!hitMaxY) {
                                ySize++;
                            }
                        }
                        hitMaxX |= xSize >= spanX;
                        hitMaxY |= ySize >= spanY;
                        incX = !incX;
                    }
                    incX = true;
                    hitMaxX = xSize >= spanX;
                    hitMaxY = ySize >= spanY;
                }
                final int[] cellXY = mTmpXY;
                cellToCenterPoint(x, y, cellXY);

                // We verify that the current rect is not a sub-rect of any of our previous
                // candidates. In this case, the current rect is disqualified in favour of the
                // containing rect.
                Rect currentRect = mTempRectStack.pop();
                currentRect.set(x, y, x + xSize, y + ySize);
                boolean contained = false;
                for (Rect r : validRegions) {
                    if (r.contains(currentRect)) {
                        contained = true;
                        break;
                    }
                }
                validRegions.push(currentRect);
                double distance = Math.sqrt(Math.pow(cellXY[0] - pixelX, 2)
                        + Math.pow(cellXY[1] - pixelY, 2));

                if ((distance <= bestDistance && !contained) ||
                        currentRect.contains(bestRect)) {
                    bestDistance = distance;
                    bestXY[0] = x;
                    bestXY[1] = y;
                    if (resultSpan != null) {
                        resultSpan[0] = xSize;
                        resultSpan[1] = ySize;
                    }
                    bestRect.set(currentRect);
                }
            }
        }
        // re-mark space taken by ignoreView as occupied
        markCellsAsOccupiedForView(ignoreView, occupied);

        // Return -1, -1 if no suitable location found
        if (bestDistance == Double.MAX_VALUE) {
            bestXY[0] = -1;
            bestXY[1] = -1;
        }
        recycleTempRects(validRegions);
        return bestXY;
    }

     /**
     * Find a vacant area that will fit the given bounds nearest the requested
     * cell location, and will also weigh in a suggested direction vector of the
     * desired location. This method computers distance based on unit grid distances,
     * not pixel distances.
     *
     * @param cellX The X cell nearest to which you want to search for a vacant area.
     * @param cellY The Y cell nearest which you want to search for a vacant area.
     * @param spanX Horizontal span of the object.
     * @param spanY Vertical span of the object.
     * @param direction The favored direction in which the views should move from x, y
     * param exactDirectionOnly If this parameter is true, then only solutions where the direction
     *        matches exactly. Otherwise we find the best matching direction.
     * param occoupied The array which represents which cells in the CellLayout are occupied
     * @param blockOccupied The array which represents which cells in the specified block (cellX,
     *        cellY, spanX, spanY) are occupied. This is used when try to move a group of views.
     * @param result Array in which to place the result, or null (in which case a new array will
     *        be allocated)
     * @return The X, Y cell of a vacant area that can contain this object,
     *         nearest the requested location.
     */
    private int[] findNearestArea(int cellX, int cellY, int spanX, int spanY, int[] direction,
            boolean[][] occupied, boolean blockOccupied[][], int[] result) {
        // Keep track of best-scoring drop area
        final int[] bestXY = result != null ? result : new int[2];
        float bestDistance = Float.MAX_VALUE;
        int bestDirectionScore = Integer.MIN_VALUE;

        final int countX = mCountX;
        final int countY;
        // Only the corner cell of an auto-hide bar is left out; a bar's row is not in the grid. The
        // preferences are looked up once: this runs hundreds of times for one move of a reorder
        if (prefs == null) {
            prefs = HomePrefs.of(getContext());
        }
        boolean shouldExcludeFirstCell = shouldExcludeFirstBottomCell();

        final int cornerX = cornerCellX();
        final int cornerY = cornerCellY();
        final int firstRow = 0;
        countY = mCountY;

        for (int y = firstRow; y < countY - (spanY - 1); y++) {
            inner:
            for (int x = 0; x < countX - (spanX - 1); x++) {
                // Check if this is the excluded corner cell
                if (shouldExcludeFirstCell && y == cornerY && x == cornerX) {
                    continue inner;
                }

                // First, let's see if this thing fits anywhere
                for (int i = 0; i < spanX; i++) {
                    for (int j = 0; j < spanY; j++) {
                        // Check if any part of the span would cover the excluded cell
                        if (shouldExcludeFirstCell && (y + j) == cornerY && (x + i) == cornerX) {
                            continue inner;
                        }
                        if (occupied[x + i][y + j] && (blockOccupied == null || blockOccupied[i][j])) {
                            continue inner;
                        }
                    }
                }

                float distance = (float)
                        Math.sqrt((x - cellX) * (x - cellX) + (y - cellY) * (y - cellY));
                int[] curDirection = mTmpPoint;
                computeDirectionVector(x - cellX, y - cellY, curDirection);
                // The direction score is just the dot product of the two candidate direction
                // and that passed in.
                int curDirectionScore = direction[0] * curDirection[0] +
                        direction[1] * curDirection[1];
                boolean exactDirectionOnly = false;
                boolean directionMatches = direction[0] == curDirection[0] &&
                        direction[0] == curDirection[0];
                if ((directionMatches || !exactDirectionOnly) &&
                        Float.compare(distance,  bestDistance) < 0 || (Float.compare(distance,
                        bestDistance) == 0 && curDirectionScore > bestDirectionScore)) {
                    bestDistance = distance;
                    bestDirectionScore = curDirectionScore;
                    bestXY[0] = x;
                    bestXY[1] = y;
                }
            }
        }

        // Return -1, -1 if no suitable location found
        if (bestDistance == Float.MAX_VALUE) {
            bestXY[0] = -1;
            bestXY[1] = -1;
        }
        return bestXY;
    }

    private boolean addViewToTempLocation(View v, Rect rectOccupiedByPotentialDrop,
            int[] direction, ItemConfiguration currentState) {
        CellAndSpan c = currentState.map.get(v);
        boolean success = false;
        markCellsForView(c.x, c.y, c.spanX, c.spanY, mTmpOccupied, false);
        markCellsForRect(rectOccupiedByPotentialDrop, mTmpOccupied, true);

        findNearestArea(c.x, c.y, c.spanX, c.spanY, direction, mTmpOccupied, null, mTempLocation);

        if (mTempLocation[0] >= 0 && mTempLocation[1] >= 0) {
            c.x = mTempLocation[0];
            c.y = mTempLocation[1];
            success = true;
        }
        markCellsForView(c.x, c.y, c.spanX, c.spanY, mTmpOccupied, true);
        return success;
    }

    /**
     * This helper class defines a cluster of views. It helps with defining complex edges
     * of the cluster and determining how those edges interact with other views. The edges
     * essentially define a fine-grained boundary around the cluster of views -- like a more
     * precise version of a bounding box.
     */
    private class ViewCluster {
        final static int LEFT = 0;
        final static int TOP = 1;
        final static int RIGHT = 2;
        final static int BOTTOM = 3;

        ArrayList<View> views;
        ItemConfiguration config;
        Rect boundingRect = new Rect();

        int[] leftEdge = new int[mCountY];
        int[] rightEdge = new int[mCountY];
        int[] topEdge = new int[mCountX];
        int[] bottomEdge = new int[mCountX];
        boolean leftEdgeDirty, rightEdgeDirty, topEdgeDirty, bottomEdgeDirty, boundingRectDirty;

        @SuppressWarnings("unchecked")
        public ViewCluster(ArrayList<View> views, ItemConfiguration config) {
            this.views = (ArrayList<View>) views.clone();
            this.config = config;
            resetEdges();
        }

        void resetEdges() {
            for (int i = 0; i < mCountX; i++) {
                topEdge[i] = -1;
                bottomEdge[i] = -1;
            }
            for (int i = 0; i < mCountY; i++) {
                leftEdge[i] = -1;
                rightEdge[i] = -1;
            }
            leftEdgeDirty = true;
            rightEdgeDirty = true;
            bottomEdgeDirty = true;
            topEdgeDirty = true;
            boundingRectDirty = true;
        }

        void computeEdge(int which, int[] edge) {
            int count = views.size();
            for (int i = 0; i < count; i++) {
                CellAndSpan cs = config.map.get(views.get(i));
                switch (which) {
                    case LEFT:
                        int left = cs.x;
                        for (int j = cs.y; j < cs.y + cs.spanY; j++) {
                            if (left < edge[j] || edge[j] < 0) {
                                edge[j] = left;
                            }
                        }
                        break;
                    case RIGHT:
                        int right = cs.x + cs.spanX;
                        for (int j = cs.y; j < cs.y + cs.spanY; j++) {
                            if (right > edge[j]) {
                                edge[j] = right;
                            }
                        }
                        break;
                    case TOP:
                        int top = cs.y;
                        for (int j = cs.x; j < cs.x + cs.spanX; j++) {
                            if (top < edge[j] || edge[j] < 0) {
                                edge[j] = top;
                            }
                        }
                        break;
                    case BOTTOM:
                        int bottom = cs.y + cs.spanY;
                        for (int j = cs.x; j < cs.x + cs.spanX; j++) {
                            if (bottom > edge[j]) {
                                edge[j] = bottom;
                            }
                        }
                        break;
                }
            }
        }

        boolean isViewTouchingEdge(View v, int whichEdge) {
            CellAndSpan cs = config.map.get(v);

            int[] edge = getEdge(whichEdge);

            switch (whichEdge) {
                case LEFT:
                    for (int i = cs.y; i < cs.y + cs.spanY; i++) {
                        if (edge[i] == cs.x + cs.spanX) {
                            return true;
                        }
                    }
                    break;
                case RIGHT:
                    for (int i = cs.y; i < cs.y + cs.spanY; i++) {
                        if (edge[i] == cs.x) {
                            return true;
                        }
                    }
                    break;
                case TOP:
                    for (int i = cs.x; i < cs.x + cs.spanX; i++) {
                        if (edge[i] == cs.y + cs.spanY) {
                            return true;
                        }
                    }
                    break;
                case BOTTOM:
                    for (int i = cs.x; i < cs.x + cs.spanX; i++) {
                        if (edge[i] == cs.y) {
                            return true;
                        }
                    }
                    break;
            }
            return false;
        }

        void shift(int whichEdge, int delta) {
            for (View v: views) {
                CellAndSpan c = config.map.get(v);
                switch (whichEdge) {
                    case LEFT:
                        c.x -= delta;
                        break;
                    case RIGHT:
                        c.x += delta;
                        break;
                    case TOP:
                        c.y -= delta;
                        break;
                    case BOTTOM:
                    default:
                        c.y += delta;
                        break;
                }
            }
            resetEdges();
        }

        public void addView(View v) {
            views.add(v);
            resetEdges();
        }

        public Rect getBoundingRect() {
            if (boundingRectDirty) {
                boolean first = true;
                for (View v: views) {
                    CellAndSpan c = config.map.get(v);
                    if (first) {
                        boundingRect.set(c.x, c.y, c.x + c.spanX, c.y + c.spanY);
                        first = false;
                    } else {
                        boundingRect.union(c.x, c.y, c.x + c.spanX, c.y + c.spanY);
                    }
                }
            }
            return boundingRect;
        }

        public int[] getEdge(int which) {
            switch (which) {
                case LEFT:
                    return getLeftEdge();
                case RIGHT:
                    return getRightEdge();
                case TOP:
                    return getTopEdge();
                case BOTTOM:
                default:
                    return getBottomEdge();
            }
        }

        public int[] getLeftEdge() {
            if (leftEdgeDirty) {
                computeEdge(LEFT, leftEdge);
            }
            return leftEdge;
        }

        public int[] getRightEdge() {
            if (rightEdgeDirty) {
                computeEdge(RIGHT, rightEdge);
            }
            return rightEdge;
        }

        public int[] getTopEdge() {
            if (topEdgeDirty) {
                computeEdge(TOP, topEdge);
            }
            return topEdge;
        }

        public int[] getBottomEdge() {
            if (bottomEdgeDirty) {
                computeEdge(BOTTOM, bottomEdge);
            }
            return bottomEdge;
        }

        PositionComparator comparator = new PositionComparator();
        class PositionComparator implements Comparator<View> {
            int whichEdge = 0;
            public int compare(View left, View right) {
                CellAndSpan l = config.map.get(left);
                CellAndSpan r = config.map.get(right);
                switch (whichEdge) {
                    case LEFT:
                        return (r.x + r.spanX) - (l.x + l.spanX);
                    case RIGHT:
                        return l.x - r.x;
                    case TOP:
                        return (r.y + r.spanY) - (l.y + l.spanY);
                    case BOTTOM:
                    default:
                        return l.y - r.y;
                }
            }
        }

        public void sortConfigurationForEdgePush(int edge) {
            comparator.whichEdge = edge;
            Collections.sort(config.sortedViews, comparator);
        }
    }

    private boolean pushViewsToTempLocation(ArrayList<View> views, Rect rectOccupiedByPotentialDrop,
            int[] direction, View dragView, ItemConfiguration currentState) {

        ViewCluster cluster = new ViewCluster(views, currentState);
        Rect clusterRect = cluster.getBoundingRect();
        int whichEdge;
        int pushDistance;
        boolean fail = false;

        // Determine the edge of the cluster that will be leading the push and how far
        // the cluster must be shifted.
        if (direction[0] < 0) {
            whichEdge = ViewCluster.LEFT;
            pushDistance = clusterRect.right - rectOccupiedByPotentialDrop.left;
        } else if (direction[0] > 0) {
            whichEdge = ViewCluster.RIGHT;
            pushDistance = rectOccupiedByPotentialDrop.right - clusterRect.left;
        } else if (direction[1] < 0) {
            whichEdge = ViewCluster.TOP;
            pushDistance = clusterRect.bottom - rectOccupiedByPotentialDrop.top;
        } else {
            whichEdge = ViewCluster.BOTTOM;
            pushDistance = rectOccupiedByPotentialDrop.bottom - clusterRect.top;
        }

        // Break early for invalid push distance.
        if (pushDistance <= 0) {
            return false;
        }

        // Mark the occupied state as false for the group of views we want to move.
        for (View v: views) {
            CellAndSpan c = currentState.map.get(v);
            markCellsForView(c.x, c.y, c.spanX, c.spanY, mTmpOccupied, false);
        }

        // We save the current configuration -- if we fail to find a solution we will revert
        // to the initial state. The process of finding a solution modifies the configuration
        // in place, hence the need for revert in the failure case.
        currentState.save();

        // The pushing algorithm is simplified by considering the views in the order in which
        // they would be pushed by the cluster. For example, if the cluster is leading with its
        // left edge, we consider sort the views by their right edge, from right to left.
        cluster.sortConfigurationForEdgePush(whichEdge);

        while (pushDistance > 0 && !fail) {
            for (View v: currentState.sortedViews) {
                // For each view that isn't in the cluster, we see if the leading edge of the
                // cluster is contacting the edge of that view. If so, we add that view to the
                // cluster.
                if (!cluster.views.contains(v) && v != dragView) {
                    if (cluster.isViewTouchingEdge(v, whichEdge)) {
                        LayoutParams lp = (LayoutParams) v.getLayoutParams();
                        if (!lp.canReorder) {
                            // The push solution includes the all apps button, this is not viable.
                            fail = true;
                            break;
                        }
                        cluster.addView(v);
                        CellAndSpan c = currentState.map.get(v);

                        // Adding view to cluster, mark it as not occupied.
                        markCellsForView(c.x, c.y, c.spanX, c.spanY, mTmpOccupied, false);
                    }
                }
            }
            pushDistance--;

            // The cluster has been completed, now we move the whole thing over in the appropriate
            // direction.
            cluster.shift(whichEdge, 1);
        }

        boolean foundSolution = false;
        clusterRect = cluster.getBoundingRect();

        // The row of a horizontal bar is not in the grid, so the grid's own edges are the limit
        final int fixedCountY = mCountY;
        final int fixedFirstRow = 0;

        // Due to the nature of the algorithm, the only check required to verify a valid solution
        // is to ensure that completed shifted cluster lies completely within the cell layout.
        if (!fail && clusterRect.left >= 0 && clusterRect.right <= mCountX && clusterRect.top >= fixedFirstRow &&
                clusterRect.bottom <= fixedCountY) {
            foundSolution = true;
        } else {
            currentState.restore();
        }

        // In either case, we set the occupied array as marked for the location of the views
        for (View v: cluster.views) {
            CellAndSpan c = currentState.map.get(v);
            markCellsForView(c.x, c.y, c.spanX, c.spanY, mTmpOccupied, true);
        }

        return foundSolution;
    }

    private boolean addViewsToTempLocation(ArrayList<View> views, Rect rectOccupiedByPotentialDrop,
            int[] direction, View dragView, ItemConfiguration currentState) {
        if (views.size() == 0) return true;

        boolean success = false;
        Rect boundingRect = null;
        // We construct a rect which represents the entire group of views passed in
        for (View v: views) {
            CellAndSpan c = currentState.map.get(v);
            if (boundingRect == null) {
                boundingRect = new Rect(c.x, c.y, c.x + c.spanX, c.y + c.spanY);
            } else {
                boundingRect.union(c.x, c.y, c.x + c.spanX, c.y + c.spanY);
            }
        }

        // Mark the occupied state as false for the group of views we want to move.
        for (View v: views) {
            CellAndSpan c = currentState.map.get(v);
            markCellsForView(c.x, c.y, c.spanX, c.spanY, mTmpOccupied, false);
        }

        boolean[][] blockOccupied = new boolean[boundingRect.width()][boundingRect.height()];
        int top = boundingRect.top;
        int left = boundingRect.left;
        // We mark more precisely which parts of the bounding rect are truly occupied, allowing
        // for interlocking.
        for (View v: views) {
            CellAndSpan c = currentState.map.get(v);
            markCellsForView(c.x - left, c.y - top, c.spanX, c.spanY, blockOccupied, true);
        }

        markCellsForRect(rectOccupiedByPotentialDrop, mTmpOccupied, true);

        findNearestArea(boundingRect.left, boundingRect.top, boundingRect.width(),
                boundingRect.height(), direction, mTmpOccupied, blockOccupied, mTempLocation);

        // If we successfuly found a location by pushing the block of views, we commit it
        if (mTempLocation[0] >= 0 && mTempLocation[1] >= 0) {
            int deltaX = mTempLocation[0] - boundingRect.left;
            int deltaY = mTempLocation[1] - boundingRect.top;
            for (View v: views) {
                CellAndSpan c = currentState.map.get(v);
                c.x += deltaX;
                c.y += deltaY;
            }
            success = true;
        }

        // In either case, we set the occupied array as marked for the location of the views
        for (View v: views) {
            CellAndSpan c = currentState.map.get(v);
            markCellsForView(c.x, c.y, c.spanX, c.spanY, mTmpOccupied, true);
        }
        return success;
    }

    private void markCellsForRect(Rect r, boolean[][] occupied, boolean value) {
        markCellsForView(r.left, r.top, r.width(), r.height(), occupied, value);
    }

    // This method tries to find a reordering solution which satisfies the push mechanic by trying
    // to push items in each of the cardinal directions, in an order based on the direction vector
    // passed.
    private boolean attemptPushInDirection(ArrayList<View> intersectingViews, Rect occupied,
            int[] direction, View ignoreView, ItemConfiguration solution) {
        if ((Math.abs(direction[0]) + Math.abs(direction[1])) > 1) {
            // If the direction vector has two non-zero components, we try pushing
            // separately in each of the components.
            int temp = direction[1];
            direction[1] = 0;

            if (pushViewsToTempLocation(intersectingViews, occupied, direction,
                    ignoreView, solution)) {
                return true;
            }
            direction[1] = temp;
            temp = direction[0];
            direction[0] = 0;

            if (pushViewsToTempLocation(intersectingViews, occupied, direction,
                    ignoreView, solution)) {
                return true;
            }
            // Revert the direction
            direction[0] = temp;

            // Now we try pushing in each component of the opposite direction
            direction[0] *= -1;
            direction[1] *= -1;
            temp = direction[1];
            direction[1] = 0;
            if (pushViewsToTempLocation(intersectingViews, occupied, direction,
                    ignoreView, solution)) {
                return true;
            }

            direction[1] = temp;
            temp = direction[0];
            direction[0] = 0;
            if (pushViewsToTempLocation(intersectingViews, occupied, direction,
                    ignoreView, solution)) {
                return true;
            }
            // revert the direction
            direction[0] = temp;
            direction[0] *= -1;
            direction[1] *= -1;

        } else {
            // If the direction vector has a single non-zero component, we push first in the
            // direction of the vector
            if (pushViewsToTempLocation(intersectingViews, occupied, direction,
                    ignoreView, solution)) {
                return true;
            }
            // Then we try the opposite direction
            direction[0] *= -1;
            direction[1] *= -1;
            if (pushViewsToTempLocation(intersectingViews, occupied, direction,
                    ignoreView, solution)) {
                return true;
            }
            // Switch the direction back
            direction[0] *= -1;
            direction[1] *= -1;

            // If we have failed to find a push solution with the above, then we try
            // to find a solution by pushing along the perpendicular axis.

            // Swap the components
            int temp = direction[1];
            direction[1] = direction[0];
            direction[0] = temp;
            if (pushViewsToTempLocation(intersectingViews, occupied, direction,
                    ignoreView, solution)) {
                return true;
            }

            // Then we try the opposite direction
            direction[0] *= -1;
            direction[1] *= -1;
            if (pushViewsToTempLocation(intersectingViews, occupied, direction,
                    ignoreView, solution)) {
                return true;
            }
            // Switch the direction back
            direction[0] *= -1;
            direction[1] *= -1;

            // Swap the components back
            temp = direction[1];
            direction[1] = direction[0];
            direction[0] = temp;
        }
        return false;
    }

    private boolean rearrangementExists(int cellX, int cellY, int spanX, int spanY, int[] direction,
            View ignoreView, ItemConfiguration solution) {
        // Return early if get invalid cell positions
        if (cellX < 0 || cellY < 0) return false;

        mIntersectingViews.clear();
        mOccupiedRect.set(cellX, cellY, cellX + spanX, cellY + spanY);

        // Mark the desired location of the view currently being dragged.
        if (ignoreView != null) {
            CellAndSpan c = solution.map.get(ignoreView);
            if (c != null) {
                c.x = cellX;
                c.y = cellY;
            }
        }
        Rect r0 = new Rect(cellX, cellY, cellX + spanX, cellY + spanY);
        Rect r1 = new Rect();
        for (View child: solution.map.keySet()) {
            if (child == ignoreView) continue;
            CellAndSpan c = solution.map.get(child);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            r1.set(c.x, c.y, c.x + c.spanX, c.y + c.spanY);
            if (Rect.intersects(r0, r1)) {
                if (!lp.canReorder) {
                    return false;
                }
                mIntersectingViews.add(child);
            }
        }

        // First we try to find a solution which respects the push mechanic. That is,
        // we try to find a solution such that no displaced item travels through another item
        // without also displacing that item.
        if (attemptPushInDirection(mIntersectingViews, mOccupiedRect, direction, ignoreView,
                solution)) {
            return true;
        }

        // Next we try moving the views as a block, but without requiring the push mechanic.
        if (addViewsToTempLocation(mIntersectingViews, mOccupiedRect, direction, ignoreView,
                solution)) {
            return true;
        }

        // Ok, they couldn't move as a block, let's move them individually
        for (View v : mIntersectingViews) {
            if (!addViewToTempLocation(v, mOccupiedRect, direction, solution)) {
                return false;
            }
        }
        return true;
    }

    /*
     * Returns a pair (x, y), where x,y are in {-1, 0, 1} corresponding to vector between
     * the provided point and the provided cell
     */
    private void computeDirectionVector(float deltaX, float deltaY, int[] result) {
        double angle = Math.atan(((float) deltaY) / deltaX);

        result[0] = 0;
        result[1] = 0;
        if (Math.abs(Math.cos(angle)) > 0.5f) {
            result[0] = (int) Math.signum(deltaX);
        }
        if (Math.abs(Math.sin(angle)) > 0.5f) {
            result[1] = (int) Math.signum(deltaY);
        }
    }

    private void copyOccupiedArray(boolean[][] occupied) {
        for (int i = 0; i < mCountX; i++) {
            for (int j = 0; j < mCountY; j++) {
                occupied[i][j] = mOccupied[i][j];
            }
        }
    }

    ItemConfiguration simpleSwap(int pixelX, int pixelY, int minSpanX, int minSpanY, int spanX,
            int spanY, int[] direction, View dragView, boolean decX, ItemConfiguration solution) {
        // Copy the current state into the solution. This solution will be manipulated as necessary.
        copyCurrentStateToSolution(solution, false);
        // Copy the current occupied array into the temporary occupied array. This array will be
        // manipulated as necessary to find a solution.
        copyOccupiedArray(mTmpOccupied);

        // We find the nearest cell into which we would place the dragged item, assuming there's
        // nothing in its way.
        int result[] = new int[2];
        result = findNearestArea(pixelX, pixelY, spanX, spanY, result);

        boolean success = false;
        // First we try the exact nearest position of the item being dragged,
        // we will then want to try to move this around to other neighbouring positions
        success = rearrangementExists(result[0], result[1], spanX, spanY, direction, dragView,
                solution);

        if (!success) {
            // We try shrinking the widget down to size in an alternating pattern, shrink 1 in
            // x, then 1 in y etc.
            if (spanX > minSpanX && (minSpanY == spanY || decX)) {
                return simpleSwap(pixelX, pixelY, minSpanX, minSpanY, spanX - 1, spanY, direction,
                        dragView, false, solution);
            } else if (spanY > minSpanY) {
                return simpleSwap(pixelX, pixelY, minSpanX, minSpanY, spanX, spanY - 1, direction,
                        dragView, true, solution);
            }
            solution.isSolution = false;
        } else {
            solution.isSolution = true;
            solution.dragViewX = result[0];
            solution.dragViewY = result[1];
            solution.dragViewSpanX = spanX;
            solution.dragViewSpanY = spanY;
        }
        return solution;
    }

    private void copyCurrentStateToSolution(ItemConfiguration solution, boolean temp) {
        int childCount = mShortcutsAndWidgets.getChildCount();
        for (int i = 0; i < childCount; i++) {
            View child = mShortcutsAndWidgets.getChildAt(i);
            if (!takesCells(child)) {
                continue;   // not an obstacle to any reorder, and never committed to mOccupied
            }
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            CellAndSpan c;
            if (temp) {
                c = new CellAndSpan(lp.tmpCellX, lp.tmpCellY, lp.cellHSpan, lp.cellVSpan);
            } else {
                c = new CellAndSpan(lp.cellX, lp.cellY, lp.cellHSpan, lp.cellVSpan);
            }
            solution.add(child, c);
        }
    }

    private void copySolutionToTempState(ItemConfiguration solution, View dragView) {
        for (int i = 0; i < mCountX; i++) {
            for (int j = 0; j < mCountY; j++) {
                mTmpOccupied[i][j] = false;
            }
        }

        int childCount = mShortcutsAndWidgets.getChildCount();
        for (int i = 0; i < childCount; i++) {
            View child = mShortcutsAndWidgets.getChildAt(i);
            if (child == dragView) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            CellAndSpan c = solution.map.get(child);
            if (c != null) {
                lp.tmpCellX = c.x;
                lp.tmpCellY = c.y;
                lp.cellHSpan = c.spanX;
                lp.cellVSpan = c.spanY;
                markCellsForView(c.x, c.y, c.spanX, c.spanY, mTmpOccupied, true);
            }
        }
        markCellsForView(solution.dragViewX, solution.dragViewY, solution.dragViewSpanX,
                solution.dragViewSpanY, mTmpOccupied, true);
    }

    private void animateItemsToSolution(ItemConfiguration solution, View dragView, boolean
            commitDragView) {

        boolean[][] occupied = DESTRUCTIVE_REORDER ? mOccupied : mTmpOccupied;
        for (int i = 0; i < mCountX; i++) {
            for (int j = 0; j < mCountY; j++) {
                occupied[i][j] = false;
            }
        }

        int childCount = mShortcutsAndWidgets.getChildCount();
        for (int i = 0; i < childCount; i++) {
            View child = mShortcutsAndWidgets.getChildAt(i);
            if (child == dragView) continue;
            CellAndSpan c = solution.map.get(child);
            if (c != null) {
                animateChildToPosition(child, c.x, c.y, REORDER_ANIMATION_DURATION, 0,
                        DESTRUCTIVE_REORDER, false);
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                markCellsForView(c.x, c.y, c.spanX + HalfGrid.x(lp.halfCell),
                        c.spanY + HalfGrid.y(lp.halfCell), occupied, true);
            }
        }
        if (commitDragView) {
            markCellsForView(solution.dragViewX, solution.dragViewY, solution.dragViewSpanX,
                    solution.dragViewSpanY, occupied, true);
        }
    }

    // This method starts or changes the reorder hint animations
    private void beginOrAdjustHintAnimations(ItemConfiguration solution, View dragView, int delay) {
        int childCount = mShortcutsAndWidgets.getChildCount();
        for (int i = 0; i < childCount; i++) {
            View child = mShortcutsAndWidgets.getChildAt(i);
            if (child == dragView) continue;
            CellAndSpan c = solution.map.get(child);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (c != null) {
                ReorderHintAnimation rha = new ReorderHintAnimation(child, lp.cellX, lp.cellY,
                        c.x, c.y, c.spanX, c.spanY);
                rha.animate();
            }
        }
    }

    // Class which represents the reorder hint animations. These animations show that an item is
    // in a temporary state, and hint at where the item will return to.
    class ReorderHintAnimation {
        View child;
        float finalDeltaX;
        float finalDeltaY;
        float initDeltaX;
        float initDeltaY;
        float finalScale;
        float initScale;
        private static final int DURATION = 300;
        Animator a;
        private boolean mIsWidget;
        // Add compensation variables for widget scaling
        private float mCompensationX;
        private float mCompensationY;

        public ReorderHintAnimation(View child, int cellX0, int cellY0, int cellX1, int cellY1,
                int spanX, int spanY) {
            regionToCenterPoint(cellX0, cellY0, spanX, spanY, mTmpPoint);
            final int x0 = mTmpPoint[0];
            final int y0 = mTmpPoint[1];
            regionToCenterPoint(cellX1, cellY1, spanX, spanY, mTmpPoint);
            final int x1 = mTmpPoint[0];
            final int y1 = mTmpPoint[1];
            final int dX = x1 - x0;
            final int dY = y1 - y0;
            finalDeltaX = 0;
            finalDeltaY = 0;
            if (dX == dY && dX == 0) {
            } else {
                if (dY == 0) {
                    finalDeltaX = - Math.signum(dX) * mReorderHintAnimationMagnitude;
                } else if (dX == 0) {
                    finalDeltaY = - Math.signum(dY) * mReorderHintAnimationMagnitude;
                } else {
                    double angle = Math.atan( (float) (dY) / dX);
                    finalDeltaX = (int) (- Math.signum(dX) *
                            Math.abs(Math.cos(angle) * mReorderHintAnimationMagnitude));
                    finalDeltaY = (int) (- Math.signum(dY) *
                            Math.abs(Math.sin(angle) * mReorderHintAnimationMagnitude));
                }
            }
            // Store view type
            mIsWidget = false;
            mIsWidget = LauncherAppWidgetHostView.isScaled(child);

            // Calculate compensation for widget scaling
            if (mIsWidget) {
                finalScale = widgetScaleFactor;
                // The widget's own centring translation (ShortcutAndWidgetContainer.onLayout()),
                // kept while it shakes.
                LauncherAppWidgetHostView hostView = (LauncherAppWidgetHostView) child;
                mCompensationX = hostView.getTranslationXForCentering();
                mCompensationY = hostView.getTranslationYForCentering();
                // Adjust initial translation to include compensation
                initDeltaX = child.getTranslationX() - mCompensationX;
                initDeltaY = child.getTranslationY() - mCompensationY;
            } else {
                finalScale = getChildrenScale() - 4.0f / child.getWidth();
                initDeltaX = child.getTranslationX();
                initDeltaY = child.getTranslationY();
            }
            initScale = child.getScaleX();
            this.child = child;
        }

        void animate() {
            if (mShakeAnimators.containsKey(child)) {
                ReorderHintAnimation oldAnimation = mShakeAnimators.get(child);
                oldAnimation.cancel();
                mShakeAnimators.remove(child);
                if (finalDeltaX == 0 && finalDeltaY == 0) {
                    completeAnimationImmediately();
                    return;
                }
            }
            if (finalDeltaX == 0 && finalDeltaY == 0) {
                return;
            }
            ValueAnimator va = LauncherAnimUtils.ofFloat(child, 0f, 1f);
            a = va;
            va.setRepeatMode(ValueAnimator.REVERSE);
            va.setRepeatCount(ValueAnimator.INFINITE);
            va.setDuration(DURATION);
            va.setStartDelay((int) (Math.random() * 60));
            va.addUpdateListener(new AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    float r = ((Float) animation.getAnimatedValue()).floatValue();
                    float x = r * finalDeltaX + (1 - r) * initDeltaX;
                    float y = r * finalDeltaY + (1 - r) * initDeltaY;
                    float s = mIsWidget ? finalScale :
                        (r * finalScale + (1 - r) * initScale);

                    // Apply compensation for widgets
                    if (mIsWidget) {
                        x += mCompensationX;
                        y += mCompensationY;
                    }

                    child.setTranslationX(x);
                    child.setTranslationY(y);
                    child.setScaleX(s);
                    child.setScaleY(s);
                }
            });
            va.addListener(new AnimatorListenerAdapter() {
                public void onAnimationRepeat(Animator animation) {
                    // We make sure to end only after a full period
                    initDeltaX = 0;
                    initDeltaY = 0;
                    initScale = getChildrenScale();
                }
            });
            va.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    // For widgets, maintain widgetScaleFactor scale after animation ends
                    if (mIsWidget) {
                        child.setScaleX(widgetScaleFactor);
                        child.setScaleY(widgetScaleFactor);
                        // Apply final compensation
                        child.setTranslationX(mCompensationX);
                        child.setTranslationY(mCompensationY);
                    }
                }
            });
            mShakeAnimators.put(child, this);
            va.start();
        }

        private void cancel() {
            if (a != null) {
                a.cancel();
            }
        }

        private void completeAnimationImmediately() {
            if (a != null) {
                a.cancel();
            }

            if (mIsWidget) {
                // For widgets: Reset to widgetScaleFactor scale with compensation
                child.setScaleX(widgetScaleFactor);
                child.setScaleY(widgetScaleFactor);
                child.setTranslationX(mCompensationX);
                child.setTranslationY(mCompensationY);
            } else {
                // For non-widgets: Animate back to original scale
                AnimatorSet s = LauncherAnimUtils.createAnimatorSet();
                a = s;
                s.playTogether(
                    LauncherAnimUtils.ofFloat(child, "scaleX", initScale),
                    LauncherAnimUtils.ofFloat(child, "scaleY", initScale),
                    LauncherAnimUtils.ofFloat(child, "translationX", 0f),
                    LauncherAnimUtils.ofFloat(child, "translationY", 0f)
                );
                s.setDuration(REORDER_ANIMATION_DURATION);
                s.setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f));
                s.start();
            }
        }
    }

    private void completeAndClearReorderHintAnimations() {
        for (ReorderHintAnimation a: mShakeAnimators.values()) {
            a.completeAnimationImmediately();
        }
        mShakeAnimators.clear();
    }

    private void commitTempPlacement() {
        commitTempPlacement(null);
    }

    /** @param skip a child whose cell is not committed (the view being dropped), or null */
    private void commitTempPlacement(View skip) {
        for (int i = 0; i < mCountX; i++) {
            for (int j = 0; j < mCountY; j++) {
                mOccupied[i][j] = mTmpOccupied[i][j];
            }
        }
        int childCount = mShortcutsAndWidgets.getChildCount();
        for (int i = 0; i < childCount; i++) {
            View child = mShortcutsAndWidgets.getChildAt(i);
            if (child == skip) {
                continue;
            }
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            Object tag = child.getTag();
            if (!(tag instanceof ItemInfo)) {
                // Not a launcher item (custom element, view tagged with something else): nothing
                // to commit. This used to return here and drop the rest of the reorder, which was
                // then never written to the database.
                continue;
            }
            ItemInfo info = (ItemInfo) tag;
            // We do a null check here because the item info can be null in the case of the
            // AllApps button in the hotseat.
            if (info != null) {
                if (info.cellX != lp.tmpCellX || info.cellY != lp.tmpCellY ||
                        info.spanX != lp.cellHSpan || info.spanY != lp.cellVSpan) {
                    info.requiresDbUpdate = true;
                }
                info.cellX = lp.cellX = lp.tmpCellX;
                info.cellY = lp.cellY = lp.tmpCellY;
                info.spanX = lp.cellHSpan;
                info.spanY = lp.cellVSpan;
            }
        }
        Workspace workspace = mLauncher != null ? mLauncher.getWorkspace() : null;
        if (workspace != null && workspace.canResolveScreenId(this)) {
            workspace.updateItemLocationsInDatabase(this);
        } else {
            Log.w(TAG, "commitTempPlacement: screen id not ready, skipped DB update");
        }
    }

    public void setUseTempCoords(boolean useTempCoords) {
        int childCount = mShortcutsAndWidgets.getChildCount();
        for (int i = 0; i < childCount; i++) {
            LayoutParams lp = (LayoutParams) mShortcutsAndWidgets.getChildAt(i).getLayoutParams();
            lp.useTmpCoords = useTempCoords;
        }
    }

    ItemConfiguration findConfigurationNoShuffle(int pixelX, int pixelY, int minSpanX, int minSpanY,
            int spanX, int spanY, View dragView, ItemConfiguration solution) {
        int[] result = new int[2];
        int[] resultSpan = new int[2];
        findNearestVacantArea(pixelX, pixelY, minSpanX, minSpanY, spanX, spanY, null, result,
                resultSpan);
        if (DropSpan.usable(result[0], result[1], resultSpan[0], resultSpan[1])) {
            copyCurrentStateToSolution(solution, false);
            solution.dragViewX = result[0];
            solution.dragViewY = result[1];
            solution.dragViewSpanX = resultSpan[0];
            solution.dragViewSpanY = resultSpan[1];
            solution.isSolution = true;
        } else {
            solution.isSolution = false;
        }
        return solution;
    }

    public void prepareChildForDrag(View child) {
        markCellsAsUnoccupiedForView(child);
    }

    /* This seems like it should be obvious and straight-forward, but when the direction vector
    needs to match with the notion of the dragView pushing other views, we have to employ
    a slightly more subtle notion of the direction vector. The question is what two points is
    the vector between? The center of the dragView and its desired destination? Not quite, as
    this doesn't necessarily coincide with the interaction of the dragView and items occupying
    those cells. Instead we use some heuristics to often lock the vector to up, down, left
    or right, which helps make pushing feel right.
    */
    private void getDirectionVectorForDrop(int dragViewCenterX, int dragViewCenterY, int spanX,
            int spanY, View dragView, int[] resultDirection) {
        int[] targetDestination = new int[2];

        findNearestArea(dragViewCenterX, dragViewCenterY, spanX, spanY, targetDestination);
        Rect dragRect = new Rect();
        regionToRect(targetDestination[0], targetDestination[1], spanX, spanY, dragRect);
        dragRect.offset(dragViewCenterX - dragRect.centerX(), dragViewCenterY - dragRect.centerY());

        Rect dropRegionRect = new Rect();
        getViewsIntersectingRegion(targetDestination[0], targetDestination[1], spanX, spanY,
                dragView, dropRegionRect, mIntersectingViews);

        int dropRegionSpanX = dropRegionRect.width();
        int dropRegionSpanY = dropRegionRect.height();

        regionToRect(dropRegionRect.left, dropRegionRect.top, dropRegionRect.width(),
                dropRegionRect.height(), dropRegionRect);

        int deltaX = (dropRegionRect.centerX() - dragViewCenterX) / spanX;
        int deltaY = (dropRegionRect.centerY() - dragViewCenterY) / spanY;

        if (dropRegionSpanX == mCountX || spanX == mCountX) {
            deltaX = 0;
        }
        if (dropRegionSpanY == mCountY || spanY == mCountY) {
            deltaY = 0;
        }

        if (deltaX == 0 && deltaY == 0) {
            // No idea what to do, give a random direction.
            resultDirection[0] = 1;
            resultDirection[1] = 0;
        } else {
            computeDirectionVector(deltaX, deltaY, resultDirection);
        }
    }

    // For a given cell and span, fetch the set of views intersecting the region.
    private void getViewsIntersectingRegion(int cellX, int cellY, int spanX, int spanY,
            View dragView, Rect boundingRect, ArrayList<View> intersectingViews) {
        if (boundingRect != null) {
            boundingRect.set(cellX, cellY, cellX + spanX, cellY + spanY);
        }
        intersectingViews.clear();
        Rect r0 = new Rect(cellX, cellY, cellX + spanX, cellY + spanY);
        Rect r1 = new Rect();
        final int count = mShortcutsAndWidgets.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = mShortcutsAndWidgets.getChildAt(i);
            if (child == dragView || !takesCells(child)) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            r1.set(lp.cellX, lp.cellY, lp.cellX + lp.cellHSpan + HalfGrid.x(lp.halfCell),
                    lp.cellY + lp.cellVSpan + HalfGrid.y(lp.halfCell));
            if (Rect.intersects(r0, r1)) {
                mIntersectingViews.add(child);
                if (boundingRect != null) {
                    boundingRect.union(r1);
                }
            }
        }
    }

    boolean isNearestDropLocationOccupied(int pixelX, int pixelY, int spanX, int spanY,
            View dragView, int[] result) {
        result = findNearestArea(pixelX, pixelY, spanX, spanY, result);
        getViewsIntersectingRegion(result[0], result[1], spanX, spanY, dragView, null,
                mIntersectingViews);
        return !mIntersectingViews.isEmpty();
    }

    void revertTempState() {
        if (!isItemPlacementDirty() || DESTRUCTIVE_REORDER) return;
        final int count = mShortcutsAndWidgets.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = mShortcutsAndWidgets.getChildAt(i);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.tmpCellX != lp.cellX || lp.tmpCellY != lp.cellY) {
                lp.tmpCellX = lp.cellX;
                lp.tmpCellY = lp.cellY;
                animateChildToPosition(child, lp.cellX, lp.cellY, REORDER_ANIMATION_DURATION,
                        0, false, false);
            }
        }
        completeAndClearReorderHintAnimations();
        setItemPlacementDirty(false);
    }

    boolean createAreaForResize(int cellX, int cellY, int spanX, int spanY,
            View dragView, int[] direction, boolean commit) {
        int[] pixelXY = new int[2];
        regionToCenterPoint(cellX, cellY, spanX, spanY, pixelXY);

        // First we determine if things have moved enough to cause a different layout
        ItemConfiguration swapSolution = simpleSwap(pixelXY[0], pixelXY[1], spanX, spanY,
                 spanX,  spanY, direction, dragView,  true,  new ItemConfiguration());

        checkHalfCellClearance(swapSolution, dragView, ((LayoutParams) dragView.getLayoutParams()).halfCell);
        setUseTempCoords(true);
        if (swapSolution.isSolution) {
            // If we're just testing for a possible location (MODE_ACCEPT_DROP), we don't bother
            // committing anything or animating anything as we just want to determine if a solution
            // exists
            copySolutionToTempState(swapSolution, dragView);
            setItemPlacementDirty(true);
            animateItemsToSolution(swapSolution, dragView, commit);

            if (commit) {
                commitTempPlacement();
                completeAndClearReorderHintAnimations();
                setItemPlacementDirty(false);
            } else {
                beginOrAdjustHintAnimations(swapSolution, dragView,
                        REORDER_ANIMATION_DURATION);
            }
            mShortcutsAndWidgets.requestLayout();
        }
        return swapSolution.isSolution;
    }

    int[] createArea(int pixelX, int pixelY, int minSpanX, int minSpanY, int spanX, int spanY,
            View dragView, int[] result, int resultSpan[], int mode) {
        // First we determine if things have moved enough to cause a different layout
        result = findNearestArea(pixelX, pixelY, spanX, spanY, result);

        if (resultSpan == null) {
            resultSpan = new int[2];
        }

        // When we are checking drop validity or actually dropping, we don't recompute the
        // direction vector, since we want the solution to match the preview, and it's possible
        // that the exact position of the item has changed to result in a new reordering outcome.
        if ((mode == MODE_ON_DROP || mode == MODE_ON_DROP_EXTERNAL || mode == MODE_ACCEPT_DROP)
               && mPreviousReorderDirection[0] != INVALID_DIRECTION) {
            mDirectionVector[0] = mPreviousReorderDirection[0];
            mDirectionVector[1] = mPreviousReorderDirection[1];
            // We reset this vector after drop
            if (mode == MODE_ON_DROP || mode == MODE_ON_DROP_EXTERNAL) {
                mPreviousReorderDirection[0] = INVALID_DIRECTION;
                mPreviousReorderDirection[1] = INVALID_DIRECTION;
            }
        } else {
            getDirectionVectorForDrop(pixelX, pixelY, spanX, spanY, dragView, mDirectionVector);
            mPreviousReorderDirection[0] = mDirectionVector[0];
            mPreviousReorderDirection[1] = mDirectionVector[1];
        }

        ItemConfiguration swapSolution = simpleSwap(pixelX, pixelY, minSpanX, minSpanY,
                 spanX,  spanY, mDirectionVector, dragView,  true,  new ItemConfiguration());

        // We attempt the approach which doesn't shuffle views at all
        ItemConfiguration noShuffleSolution = findConfigurationNoShuffle(pixelX, pixelY, minSpanX,
                minSpanY, spanX, spanY, dragView, new ItemConfiguration());

        // A solution with no size for the item is none (DropSpan)
        if (swapSolution.isSolution && !DropSpan.usable(swapSolution.dragViewX, swapSolution.dragViewY,
                swapSolution.dragViewSpanX, swapSolution.dragViewSpanY)) {
            swapSolution.isSolution = false;
        }
        checkHalfCellClearance(swapSolution, dragView, 0);
        checkHalfCellClearance(noShuffleSolution, dragView, 0);
        ItemConfiguration finalSolution = null;
        if (swapSolution.isSolution && swapSolution.area() >= noShuffleSolution.area()) {
            finalSolution = swapSolution;
        } else if (noShuffleSolution.isSolution) {
            finalSolution = noShuffleSolution;
        }

        boolean foundSolution = true;
        if (!DESTRUCTIVE_REORDER) {
            setUseTempCoords(true);
        }

        if (finalSolution != null) {
            result[0] = finalSolution.dragViewX;
            result[1] = finalSolution.dragViewY;
            resultSpan[0] = finalSolution.dragViewSpanX;
            resultSpan[1] = finalSolution.dragViewSpanY;

            // If we're just testing for a possible location (MODE_ACCEPT_DROP), we don't bother
            // committing anything or animating anything as we just want to determine if a solution
            // exists
            if (mode == MODE_DRAG_OVER || mode == MODE_ON_DROP || mode == MODE_ON_DROP_EXTERNAL) {
                if (!DESTRUCTIVE_REORDER) {
                    copySolutionToTempState(finalSolution, dragView);
                }
                setItemPlacementDirty(true);
                animateItemsToSolution(finalSolution, dragView, mode == MODE_ON_DROP);

                if (!DESTRUCTIVE_REORDER &&
                        (mode == MODE_ON_DROP || mode == MODE_ON_DROP_EXTERNAL)) {
                    // Not the dragged view: its place is the drop's to set, and its temporary cell was
                    // never set by this solution (DropSpan)
                    commitTempPlacement(dragView);
                    completeAndClearReorderHintAnimations();
                    setItemPlacementDirty(false);
                } else {
                    beginOrAdjustHintAnimations(finalSolution, dragView,
                            REORDER_ANIMATION_DURATION);
                }
            }
        } else {
            foundSolution = false;
            result[0] = result[1] = resultSpan[0] = resultSpan[1] = -1;
        }

        // A drop from outside is committed as one from the page is: the temporary cells are not used any more
        if ((mode == MODE_ON_DROP || mode == MODE_ON_DROP_EXTERNAL || !foundSolution) && !DESTRUCTIVE_REORDER) {
            setUseTempCoords(false);
        }

        mShortcutsAndWidgets.requestLayout();
        return result;
    }

    void setItemPlacementDirty(boolean dirty) {
        mItemPlacementDirty = dirty;
    }
    boolean isItemPlacementDirty() {
        return mItemPlacementDirty;
    }

    /** The reorder solver works in whole cells. Verify its proposed moves against the
     * exact bounds of shifted items before showing or committing the solution. */
    private void checkHalfCellClearance(ItemConfiguration solution, View dragView, int dropHalf) {
        if (!solution.isSolution) return;
        Rect drop = HalfGrid.bounds(solution.dragViewX, solution.dragViewY, solution.dragViewSpanX,
                solution.dragViewSpanY, dropHalf);
        for (View view : solution.sortedViews) {
            if (view == dragView) continue;
            LayoutParams lp = (LayoutParams) view.getLayoutParams();
            if (lp.halfCell == 0 && dropHalf == 0) continue;
            CellAndSpan c = solution.map.get(view);
            Rect r = HalfGrid.bounds(c.x, c.y, c.spanX, c.spanY, lp.halfCell);
            if (Rect.intersects(r, drop) || r.right > 2 * mCountX || r.bottom > 2 * mCountY) {
                solution.isSolution = false;
                return;
            }
            if (lp.halfCell == 0) continue;
            for (View other : solution.sortedViews) {
                if (other == view || other == dragView) continue;
                CellAndSpan o = solution.map.get(other);
                LayoutParams p = (LayoutParams) other.getLayoutParams();
                if (Rect.intersects(r, HalfGrid.bounds(o.x, o.y, o.spanX, o.spanY, p.halfCell))) {
                    solution.isSolution = false;
                    return;
                }
            }
        }
        if (drop.right > 2 * mCountX || drop.bottom > 2 * mCountY) solution.isSolution = false;
    }

    private class ItemConfiguration {
        HashMap<View, CellAndSpan> map = new HashMap<View, CellAndSpan>();
        private HashMap<View, CellAndSpan> savedMap = new HashMap<View, CellAndSpan>();
        ArrayList<View> sortedViews = new ArrayList<View>();
        boolean isSolution = false;
        int dragViewX, dragViewY, dragViewSpanX, dragViewSpanY;

        void save() {
            // Copy current state into savedMap
            for (View v: map.keySet()) {
                map.get(v).copy(savedMap.get(v));
            }
        }

        void restore() {
            // Restore current state from savedMap
            for (View v: savedMap.keySet()) {
                savedMap.get(v).copy(map.get(v));
            }
        }

        void add(View v, CellAndSpan cs) {
            map.put(v, cs);
            savedMap.put(v, new CellAndSpan());
            sortedViews.add(v);
        }

        int area() {
            return dragViewSpanX * dragViewSpanY;
        }
    }

    private class CellAndSpan {
        int x, y;
        int spanX, spanY;

        public CellAndSpan() {
        }

        public void copy(CellAndSpan copy) {
            copy.x = x;
            copy.y = y;
            copy.spanX = spanX;
            copy.spanY = spanY;
        }

        public CellAndSpan(int x, int y, int spanX, int spanY) {
            this.x = x;
            this.y = y;
            this.spanX = spanX;
            this.spanY = spanY;
        }

        public String toString() {
            return "(" + x + ", " + y + ": " + spanX + ", " + spanY + ")";
        }

    }

    /**
     * Find a vacant area that will fit the given bounds nearest the requested
     * cell location. Uses Euclidean distance to score multiple vacant areas.
     *
     * @param pixelX The X location at which you want to search for a vacant area.
     * @param pixelY The Y location at which you want to search for a vacant area.
     * @param spanX Horizontal span of the object.
     * @param spanY Vertical span of the object.
     * @param ignoreView Considers space occupied by this view as unoccupied
     * @param result Previously returned value to possibly recycle.
     * @return The X, Y cell of a vacant area that can contain this object,
     *         nearest the requested location.
     */
    int[] findNearestVacantArea(
            int pixelX, int pixelY, int spanX, int spanY, View ignoreView, int[] result) {
        return findNearestArea(pixelX, pixelY, spanX, spanY, ignoreView, true, result);
    }

    /**
     * Find a vacant area that will fit the given bounds nearest the requested
     * cell location. Uses Euclidean distance to score multiple vacant areas.
     *
     * @param pixelX The X location at which you want to search for a vacant area.
     * @param pixelY The Y location at which you want to search for a vacant area.
     * @param minSpanX The minimum horizontal span required
     * @param minSpanY The minimum vertical span required
     * @param spanX Horizontal span of the object.
     * @param spanY Vertical span of the object.
     * @param ignoreView Considers space occupied by this view as unoccupied
     * @param result Previously returned value to possibly recycle.
     * @return The X, Y cell of a vacant area that can contain this object,
     *         nearest the requested location.
     */
    int[] findNearestVacantArea(int pixelX, int pixelY, int minSpanX, int minSpanY,
            int spanX, int spanY, View ignoreView, int[] result, int[] resultSpan) {
        return findNearestArea(pixelX, pixelY, minSpanX, minSpanY, spanX, spanY, ignoreView, true,
                result, resultSpan, mOccupied);
    }

    /**
     * Find a starting cell position that will fit the given bounds nearest the requested
     * cell location. Uses Euclidean distance to score multiple vacant areas.
     *
     * @param pixelX The X location at which you want to search for a vacant area.
     * @param pixelY The Y location at which you want to search for a vacant area.
     * @param spanX Horizontal span of the object.
     * @param spanY Vertical span of the object.
     * param ignoreView Considers space occupied by this view as unoccupied
     * @param result Previously returned value to possibly recycle.
     * @return The X, Y cell of a vacant area that can contain this object,
     *         nearest the requested location.
     */
    int[] findNearestArea(
            int pixelX, int pixelY, int spanX, int spanY, int[] result) {
        return findNearestArea(pixelX, pixelY, spanX, spanY, null, false, result);
    }

    boolean existsEmptyCell() {
        return findCellForSpan(null, 1, 1);
    }

    /**
     * Finds the upper-left coordinate of the first rectangle in the grid that can
     * hold a cell of the specified dimensions. If intersectX and intersectY are not -1,
     * then this method will only return coordinates for rectangles that contain the cell
     * (intersectX, intersectY)
     *
     * @param cellXY The array that will contain the position of a vacant cell if such a cell
     *               can be found.
     * @param spanX The horizontal span of the cell we want to find.
     * @param spanY The vertical span of the cell we want to find.
     *
     * @return True if a vacant cell of the specified dimension was found, false otherwise.
     */
    boolean findCellForSpan(int[] cellXY, int spanX, int spanY) {
        return findCellForSpanThatIntersectsIgnoring(cellXY, spanX, spanY, -1, -1, null, mOccupied);
    }

    /**
     * Like above, but ignores any cells occupied by the item "ignoreView"
     *
     * @param cellXY The array that will contain the position of a vacant cell if such a cell
     *               can be found.
     * @param spanX The horizontal span of the cell we want to find.
     * @param spanY The vertical span of the cell we want to find.
     * @param ignoreView The home screen item we should treat as not occupying any space
     * @return
     */
    boolean findCellForSpanIgnoring(int[] cellXY, int spanX, int spanY, View ignoreView) {
        return findCellForSpanThatIntersectsIgnoring(cellXY, spanX, spanY, -1, -1,
                ignoreView, mOccupied);
    }

    /**
     * Like above, but if intersectX and intersectY are not -1, then this method will try to
     * return coordinates for rectangles that contain the cell [intersectX, intersectY]
     *
     * @param spanX The horizontal span of the cell we want to find.
     * @param spanY The vertical span of the cell we want to find.
     * param ignoreView The home screen item we should treat as not occupying any space
     * @param intersectX The X coordinate of the cell that we should try to overlap
     * @param intersectX The Y coordinate of the cell that we should try to overlap
     *
     * @return True if a vacant cell of the specified dimension was found, false otherwise.
     */
    boolean findCellForSpanThatIntersects(int[] cellXY, int spanX, int spanY,
            int intersectX, int intersectY) {
        return findCellForSpanThatIntersectsIgnoring(
                cellXY, spanX, spanY, intersectX, intersectY, null, mOccupied);
    }

    /**
     * The superset of the above two methods
     */
    boolean findCellForSpanThatIntersectsIgnoring(int[] cellXY, int spanX, int spanY,
            int intersectX, int intersectY, View ignoreView, boolean occupied[][]) {
        // mark space take by ignoreView as available (method checks if ignoreView is null)
        markCellsAsUnoccupiedForView(ignoreView, occupied);

        if (prefs == null) {
            prefs = HomePrefs.of(getContext());
        }
        boolean shouldExcludeFirstCell = shouldExcludeFirstBottomCell();
        final int excludedCornerX = cornerCellX();
        final int excludedCornerY = cornerCellY();

        boolean foundCell = false;
        while (true) {
            int startX = 0;
            if (intersectX >= 0) {
                startX = Math.max(startX, intersectX - (spanX - 1));
            }
            int endX = mCountX - (spanX - 1);
            if (intersectX >= 0) {
                endX = Math.min(endX, intersectX + (spanX - 1) + (spanX == 1 ? 1 : 0));
            }
            int startY = 0;
            if (intersectY >= 0) {
                startY = Math.max(startY, intersectY - (spanY - 1));
            }
            int endY = mCountY - (spanY - 1);
            if (intersectY >= 0) {
                endY = Math.min(endY, intersectY + (spanY - 1) + (spanY == 1 ? 1 : 0));
            }

            for (int y = startY; y < endY && !foundCell; y++) {
                inner:
                for (int x = startX; x < endX; x++) {
                    // Check if this is the excluded corner cell
                    if (shouldExcludeFirstCell && y == excludedCornerY && x == excludedCornerX) {
                        continue inner;
                    }

                    for (int i = 0; i < spanX; i++) {
                        for (int j = 0; j < spanY; j++) {
                            // Check if any part of the span would cover the excluded cell
                            if (shouldExcludeFirstCell && (y + j) == excludedCornerY && (x + i) == excludedCornerX) {
                                continue inner;
                            }
                            if (occupied[x + i][y + j]) {
                                // small optimization: we can skip to after the column we just found
                                // an occupied cell
                                x += i;
                                continue inner;
                            }
                        }
                    }
                    if (cellXY != null) {
                        cellXY[0] = x;
                        cellXY[1] = y;
                    }
                    foundCell = true;
                    break;
                }
            }
            if (intersectX == -1 && intersectY == -1) {
                break;
            } else {
                // if we failed to find anything, try again but without any requirements of
                // intersecting
                intersectX = -1;
                intersectY = -1;
                continue;
            }
        }

        // re-mark space taken by ignoreView as occupied
        markCellsAsOccupiedForView(ignoreView, occupied);
        return foundCell;
    }

    /**
     * A drag event has begun over this layout.
     * It may have begun over this layout (in which case onDragChild is called first),
     * or it may have begun on another layout.
     */
    void onDragEnter() {
        mDragEnforcer.onDragEnter();
        mDragging = true;
    }

    /**
     * Called when drag has left this CellLayout or has been completed (successfully or not)
     */
    void onDragExit() {
        clearPreviewSlot();
        mDragEnforcer.onDragExit();
        // This can actually be called when we aren't in a drag, e.g. when adding a new
        // item to this layout via the customize drawer.
        // Guard against that case.
        if (mDragging) {
            mDragging = false;
        }

        // Invalidate the drag data
        mDragCell[0] = mDragCell[1] = -1;
        mDragOutlineAnims[mDragOutlineCurrent].animateOut();
        mDragOutlineCurrent = (mDragOutlineCurrent + 1) % mDragOutlineAnims.length;
        revertTempState();
        setIsDragOverlapping(false);
    }

    /**
     * Mark a child as having been dropped.
     * At the beginning of the drag operation, the child may have been on another
     * screen, but it is re-parented before this method is called.
     *
     * @param child The child that is being dropped
     */
    void onDropChild(View child) {
        if (child != null) {
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            lp.dropped = true;
            child.requestLayout();
        }
    }

    /**
     * Computes a bounding rectangle for a range of cells
     *
     * @param cellX X coordinate of upper left corner expressed as a cell position
     * @param cellY Y coordinate of upper left corner expressed as a cell position
     * @param cellHSpan Width in cells
     * @param cellVSpan Height in cells
     * @param resultRect Rect into which to put the results
     */
    public void cellToRect(int cellX, int cellY, int cellHSpan, int cellVSpan, Rect resultRect) {
        final int cellWidth = mCellWidth;
        final int cellHeight = mCellHeight;
        final int widthGap = mWidthGap;
        final int heightGap = mHeightGap;

        final int hStartPadding = gridLeft();
        final int vStartPadding = gridTop();

        int width = cellHSpan * cellWidth + ((cellHSpan - 1) * widthGap);
        int height = cellVSpan * cellHeight + ((cellVSpan - 1) * heightGap);

        int x = hStartPadding + cellX * (cellWidth + widthGap);
        int y = vStartPadding + cellY * (cellHeight + heightGap);

        resultRect.set(x, y, x + width, y + height);
    }

    /**
     * Computes the required horizontal and vertical cell spans to always
     * fit the given rectangle.
     *
     * @param width Width in pixels
     * @param height Height in pixels
     * @param result An array of length 2 in which to store the result (may be null).
     */
    /** The side of the square cell rectToCell() counts widget spans in, in pixels. */
    public static int widgetCellSize() {
        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
        Rect padding = grid.getWorkspacePadding(grid.isLandscape ?
                CellLayout.LANDSCAPE : CellLayout.PORTRAIT);

        // Always assume we're working with the smallest span to make sure we
        // reserve enough space in both orientations.
        // The cells of a page of the home screen without bars, as the user set them (WorkspaceGrid)
        SharedPreferences p = HomePrefs.of(LauncherApplication.sApp);
        int parentWidth = grid.calculateCellWidth(grid.widthPx
                - padding.left - padding.right, WorkspaceGrids.columns(p, grid.isLandscape));
        int parentHeight = grid.calculateCellHeight(grid.heightPx
                - padding.top - padding.bottom, WorkspaceGrids.rows(p, grid.isLandscape));
        return Math.min(parentWidth, parentHeight);
    }

    public static int[] rectToCell(int width, int height, int[] result) {
        int smallerSize = widgetCellSize();

        // Always round up to next largest cell
        int spanX = (int) Math.ceil(width / (float) smallerSize);
        int spanY = (int) Math.ceil(height / (float) smallerSize);

        if (result == null) {
            return new int[] { spanX, spanY };
        }
        result[0] = spanX;
        result[1] = spanY;
        return result;
    }

    public int[] cellSpansToSize(int hSpans, int vSpans) {
        int[] size = new int[2];
        size[0] = hSpans * mCellWidth + (hSpans - 1) * mWidthGap;
        size[1] = vSpans * mCellHeight + (vSpans - 1) * mHeightGap;
        return size;
    }

    /**
     * Calculate the grid spans needed to fit given item
     */
    public void calculateSpans(ItemInfo info) {
        final int minWidth;
        final int minHeight;

        if (info instanceof LauncherAppWidgetInfo) {
            minWidth = ((LauncherAppWidgetInfo) info).minWidth;
            minHeight = ((LauncherAppWidgetInfo) info).minHeight;
        } else if (info instanceof PendingAddWidgetInfo) {
            minWidth = ((PendingAddWidgetInfo) info).minWidth;
            minHeight = ((PendingAddWidgetInfo) info).minHeight;
        } else {
            // It's not a widget, so it must be 1x1
            info.spanX = info.spanY = 1;
            return;
        }
        int[] spans = rectToCell(minWidth, minHeight, null);
        info.spanX = spans[0];
        info.spanY = spans[1];
    }

    /**
     * Find the first vacant cell, if there is one.
     *
     * @param vacant Holds the x and y coordinate of the vacant cell
     * @param spanX Horizontal cell span.
     * @param spanY Vertical cell span.
     *
     * @return True if a vacant cell was found
     */
    public boolean getVacantCell(int[] vacant, int spanX, int spanY) {

        return findVacantCell(vacant, spanX, spanY, mCountX, mCountY, mOccupied);
    }

    static boolean findVacantCell(int[] vacant, int spanX, int spanY,
            int xCount, int yCount, boolean[][] occupied) {

        for (int y = 0; y < yCount; y++) {
            for (int x = 0; x < xCount; x++) {
                boolean available = !occupied[x][y];
out:            for (int i = x; i < x + spanX - 1 && x < xCount; i++) {
                    for (int j = y; j < y + spanY - 1 && y < yCount; j++) {
                        available = available && !occupied[i][j];
                        if (!available) break out;
                    }
                }

                if (available) {
                    vacant[0] = x;
                    vacant[1] = y;
                    return true;
                }
            }
        }

        return false;
    }

    private void clearOccupiedCells() {
        for (int x = 0; x < mCountX; x++) {
            for (int y = 0; y < mCountY; y++) {
                mOccupied[x][y] = false;
            }
        }
    }

    public void onMove(View view, int newCellX, int newCellY, int newSpanX, int newSpanY) {
        markCellsAsUnoccupiedForView(view);
        markCellsForView(newCellX, newCellY, newSpanX, newSpanY, mOccupied, true);
    }

    public void markCellsAsOccupiedForView(View view) {
        markCellsAsOccupiedForView(view, mOccupied);
    }

    /**
     * Mark the cells taken by the supplied view as occupied in the supplied occupied[][] array.
     * Uses the view's "effective" coordinates (tmpCellX/tmpCellY when useTmpCoords==true,
     * otherwise cellX/cellY) to ensure temporary/resizing coordinates are honored.
     */
    public void markCellsAsOccupiedForView(View view, boolean[][] occupied) {
        if (view == null || view.getParent() != mShortcutsAndWidgets || !takesCells(view)) return;
        LayoutParams lp = (LayoutParams) view.getLayoutParams();

        // Use temporary coords if available (the resize/reorder flows set these).
        final int useX = (lp.useTmpCoords ? lp.tmpCellX : lp.cellX);
        final int useY = (lp.useTmpCoords ? lp.tmpCellY : lp.cellY);
        final int spanX = lp.cellHSpan + HalfGrid.x(lp.halfCell);
        final int spanY = lp.cellVSpan + HalfGrid.y(lp.halfCell);

        markCellsForView(useX, useY, spanX, spanY, occupied, true);
    }

    public void markCellsAsUnoccupiedForView(View view) {
        markCellsAsUnoccupiedForView(view, mOccupied);
    }

    /**
     * Unmark the cells taken by the supplied view in the supplied occupied[][] array.
     * Uses the view's "effective" coordinates (tmpCellX/tmpCellY when useTmpCoords==true).
     */
    public void markCellsAsUnoccupiedForView(View view, boolean occupied[][]) {
        if (view == null || view.getParent() != mShortcutsAndWidgets || !takesCells(view)) return;
        LayoutParams lp = (LayoutParams) view.getLayoutParams();

        final int useX = (lp.useTmpCoords ? lp.tmpCellX : lp.cellX);
        final int useY = (lp.useTmpCoords ? lp.tmpCellY : lp.cellY);
        final int spanX = lp.cellHSpan + HalfGrid.x(lp.halfCell);
        final int spanY = lp.cellVSpan + HalfGrid.y(lp.halfCell);

        markCellsForView(useX, useY, spanX, spanY, occupied, false);
        // Two legal half-step neighbours can share a coarse occupancy bit.
        if (lp.halfCell != 0) {
            for (int i = 0; i < mShortcutsAndWidgets.getChildCount(); i++) {
                View other = mShortcutsAndWidgets.getChildAt(i);
                if (other == view || !takesCells(other)) continue;
                LayoutParams p = (LayoutParams) other.getLayoutParams();
                int x = p.useTmpCoords ? p.tmpCellX : p.cellX;
                int y = p.useTmpCoords ? p.tmpCellY : p.cellY;
                int left = Math.max(x, useX), top = Math.max(y, useY);
                int right = Math.min(x + p.cellHSpan + HalfGrid.x(p.halfCell), useX + spanX);
                int bottom = Math.min(y + p.cellVSpan + HalfGrid.y(p.halfCell), useY + spanY);
                markCellsForView(left, top, right - left, bottom - top, occupied, true);
            }
        }
    }

    private void markCellsForView(int cellX, int cellY, int spanX, int spanY, boolean[][] occupied,
            boolean value) {
        if (cellX < 0 || cellY < 0) return;
        for (int x = cellX; x < cellX + spanX && x < mCountX; x++) {
            for (int y = cellY; y < cellY + spanY && y < mCountY; y++) {
                occupied[x][y] = value;
            }
        }
    }

    public int getDesiredWidth() {
        return getPaddingLeft() + getPaddingRight() + (mCountX * mCellWidth) +
                (Math.max((mCountX - 1), 0) * mWidthGap);
    }

    public int getDesiredHeight()  {
        return getPaddingTop() + getPaddingBottom() + (mCountY * mCellHeight) +
                (Math.max((mCountY - 1), 0) * mHeightGap);
    }

    public boolean isOccupied(int x, int y) {
        if (x < mCountX && y < mCountY) {
            return mOccupied[x][y];
        } else {
            throw new RuntimeException("Position exceeds the bound of this CellLayout");
        }
    }

    @Override
    public ViewGroup.LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new CellLayout.LayoutParams(getContext(), attrs);
    }

    @Override
    protected boolean checkLayoutParams(ViewGroup.LayoutParams p) {
        return p instanceof CellLayout.LayoutParams;
    }

    @Override
    protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) {
        return new CellLayout.LayoutParams(p);
    }

    public static class CellLayoutAnimationController extends LayoutAnimationController {
        public CellLayoutAnimationController(Animation animation, float delay) {
            super(animation, delay);
        }

        @Override
        protected long getDelayForView(View view) {
            return (int) (Math.random() * 150);
        }
    }

    public static class LayoutParams extends ViewGroup.MarginLayoutParams {
        /**
         * Whether the top rows are moved down by the workspace's top padding: on the workspace
         * only. In a folder it pushed each row over the next and the last over the folder's
         * name. Set by ShortcutAndWidgetContainer before every setup().
         */
        boolean rowPadding = true;

        /** The padding of its row the last setup() from cells gave the item (PageFit.heightInGrid()). */
        int rowPaddingApplied;

        /**
         * Horizontal location of the item in the grid.
         */
        @ViewDebug.ExportedProperty
        public int cellX;

        /**
         * Vertical location of the item in the grid.
         */
        @ViewDebug.ExportedProperty
        public int cellY;

        /**
         * Temporary horizontal location of the item in the grid during reorder
         */
        public int tmpCellX;
        int halfCell;

        /**
         * Temporary vertical location of the item in the grid during reorder
         */
        public int tmpCellY;

        /**
         * Indicates that the temporary coordinates should be used to layout the items
         */
        public boolean useTmpCoords;

        /**
         * Puts the item in a cell for good. The rule: outside a reorder under way the temporary cell is the cell,
         * so whatever cell is written outside a reorder is written to both ({@code useTmpCoords} may still be on
         * from the last reorder of the page, and the item is then laid out in its temporary cell). Writing the
         * cell alone left the old temporary cell in force: an item moved to another page, or a widget bound
         * again after a change of the grid, was drawn in a cell of the page or grid before, partly outside the
         * page (the owner, A55, 2026-11-16).
         */
        public void setCell(int x, int y, int spanX, int spanY) {
            halfCell = 0;
            cellX = tmpCellX = x;
            cellY = tmpCellY = y;
            cellHSpan = spanX;
            cellVSpan = spanY;
        }

        /**
         * Number of cells spanned horizontally by the item.
         */
        @ViewDebug.ExportedProperty
        public int cellHSpan;

        /**
         * Number of cells spanned vertically by the item.
         */
        @ViewDebug.ExportedProperty
        public int cellVSpan;

        /**
         * Indicates whether the item will set its x, y, width and height parameters freely,
         * or whether these will be computed based on cellX, cellY, cellHSpan and cellVSpan.
         */
        public boolean isLockedToGrid = true;

        /**
         * Indicates that this item should use the full extents of its parent.
         */
        public boolean isFullscreen = false;

        /**
         * Indicates whether this item can be reordered. Always true except in the case of the
         * the AllApps button.
         */
        public boolean canReorder = true;

        // X coordinate of the view in the layout.
        @ViewDebug.ExportedProperty
        int x;
        // Y coordinate of the view in the layout.
        @ViewDebug.ExportedProperty
        int y;

        boolean dropped;

        public LayoutParams(Context c, AttributeSet attrs) {
            super(c, attrs);
            cellHSpan = 1;
            cellVSpan = 1;
        }

        public LayoutParams(ViewGroup.LayoutParams source) {
            super(source);
            cellHSpan = 1;
            cellVSpan = 1;
        }

        public LayoutParams(LayoutParams source) {
            super(source);
            setCell(source.cellX, source.cellY, source.cellHSpan, source.cellVSpan);
            halfCell = source.halfCell;
        }

        public LayoutParams(int cellX, int cellY, int cellHSpan, int cellVSpan) {
            super(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
            // The temporary cell too: one left at 0,0 was the cell laid out while a reorder of the page was on
            setCell(cellX, cellY, cellHSpan, cellVSpan);
        }

        public void setup(int cellWidth, int cellHeight, boolean invertHorizontally, int colCount) {
            setup(cellWidth, cellHeight, invertHorizontally, colCount, 1.0f, 1.0f);
        }

        /**
         * Use this method, as opposed to {@link #setup(int, int, boolean, int)}, if the view needs
         * to be scaled.
         *
         * ie. In multi-window mode, we setup widgets so that they are measured and laid out
         * using their full/invariant device profile sizes.
         */
        public void setup(int cellWidth, int cellHeight, boolean invertHorizontally, int colCount,
                float cellScaleX, float cellScaleY) {
            if (isLockedToGrid) {
                final int myCellHSpan = cellHSpan;
                final int myCellVSpan = cellVSpan;
                int myCellX = useTmpCoords ? tmpCellX : cellX;
                int myCellY = useTmpCoords ? tmpCellY : cellY;

                if (invertHorizontally) {
                    myCellX = colCount - myCellX - cellHSpan;
                }

                x = myCellX * cellWidth + leftMargin + halfOffsetX(cellWidth, invertHorizontally);
                y = myCellY * cellHeight + topMargin + HalfGrid.offset(HalfGrid.y(halfCell), cellHeight);

                // padding for the first row and for consecutive rows so it doesn't look wierd
                int rowPadding = rowPadding(myCellY);
                y += rowPadding;

                // The widget is drawn that much lower: without it off its height it reached
                // over the row below.
                width = (int) (myCellHSpan * cellWidth / cellScaleX - leftMargin - rightMargin);
                height = (int) ((myCellVSpan * cellHeight - rowPadding) / cellScaleY - topMargin - bottomMargin);
            }
        }

        public void setup(int cellWidth, int cellHeight, int widthGap, int heightGap,
                boolean invertHorizontally, int colCount) {
            if (isLockedToGrid) {
                final int myCellHSpan = cellHSpan;
                final int myCellVSpan = cellVSpan;
                int myCellX = useTmpCoords ? tmpCellX : cellX;
                int myCellY = useTmpCoords ? tmpCellY : cellY;

                if (invertHorizontally) {
                    myCellX = colCount - myCellX - cellHSpan;
                }

                width = myCellHSpan * cellWidth + ((myCellHSpan - 1) * widthGap) -
                        leftMargin - rightMargin;
                height = myCellVSpan * cellHeight + ((myCellVSpan - 1) * heightGap) -
                        topMargin - bottomMargin;
                x = myCellX * (cellWidth + widthGap) + leftMargin
                        + halfOffsetX(cellWidth + widthGap, invertHorizontally);
                y = myCellY * (cellHeight + heightGap) + topMargin
                        + HalfGrid.offset(HalfGrid.y(halfCell), cellHeight + heightGap);

                // padding for the first row and for consecutive rows so it doesn't look wierd
                rowPaddingApplied = rowPadding(myCellY);
                y += rowPaddingApplied;
            }
        }

        private int halfOffsetX(int pitch, boolean inverted) {
            int offset = HalfGrid.offset(HalfGrid.x(halfCell), pitch);
            return inverted ? -offset : offset;
        }

        private int rowPadding(int cellY) {
            if (!rowPadding) return 0;
            if (cellY == 0) return Launcher.workspaceTopPadding;
            if (cellY == 1) return Launcher.workspaceTopPadding / 2;
            if (cellY == 2) return Launcher.workspaceTopPadding / 4;
            return 0;
        }

        public String toString() {
            return "(" + this.cellX + ", " + this.cellY + ")";
        }

        public void setWidth(int width) {
            this.width = width;
        }

        public int getWidth() {
            return width;
        }

        public void setHeight(int height) {
            this.height = height;
        }

        public int getHeight() {
            return height;
        }

        public void setX(int x) {
            this.x = x;
        }

        public int getX() {
            return x;
        }

        public void setY(int y) {
            this.y = y;
        }

        public int getY() {
            return y;
        }
    }

    // This class stores info for two purposes:
    // 1. When dragging items (mDragInfo in Workspace), we store the View, its cellX & cellY,
    //    its spanX, spanY, and the screen it is on
    // 2. When long clicking on an empty cell in a CellLayout, we save information about the
    //    cellX and cellY coordinates and which page was clicked. We then set this as a tag on
    //    the CellLayout that was long clicked
    static final class CellInfo {
        View cell;
        int cellX = -1;
        int cellY = -1;
        int spanX;
        int spanY;
        long screenId;
        long container;

        @Override
        public String toString() {
            return "Cell[view=" + (cell == null ? "null" : cell.getClass())
                    + ", x=" + cellX + ", y=" + cellY + "]";
        }
    }

    public boolean lastDownOnOccupiedCell() {
        return mLastDownOnOccupiedCell;
    }

    private boolean isViewAttachedToThisCellLayout(View view) {
        if (view == null || mShortcutsAndWidgets == null) {
            return false;
        }
        ViewParent parent = view.getParent();
        while (parent instanceof View) {
            if (parent == this || parent == mShortcutsAndWidgets) {
                return true;
            }
            parent = ((View) parent).getParent();
        }
        return false;
    }

    private boolean isCustomElementAttached(View view) {
        return isViewAttachedToThisCellLayout(view);
    }

    private void clearDetachedViewState(View view) {
        if (view == null) {
            return;
        }
        mUserWidgetCells.remove(view);
        mUserWidgetPositions.remove(view);
        mPipPlaceholderCells.remove(view);
        mStatsCells.remove(view);
    }

    private void clearDetachedCustomElementRefs() {
        if (mUserDateWidget != null && !isCustomElementAttached(mUserDateWidget)) {
            clearDetachedViewState(mUserDateWidget);
            mUserDateWidget = null;
        }
        if (mUserMusicWidget != null && !isCustomElementAttached(mUserMusicWidget)) {
            clearDetachedViewState(mUserMusicWidget);
            mUserMusicWidget = null;
        }
        if (mUserRadioWidget != null && !isCustomElementAttached(mUserRadioWidget)) {
            clearDetachedViewState(mUserRadioWidget);
            mUserRadioWidget = null;
        }
        if (mDualPipPlaceholder != null && !isCustomElementAttached(mDualPipPlaceholder)) {
            clearDetachedViewState(mDualPipPlaceholder);
            mDualPipPlaceholder = null;
        }
        if (mFirstPipPlaceholder != null && !isCustomElementAttached(mFirstPipPlaceholder)) {
            clearDetachedViewState(mFirstPipPlaceholder);
            mFirstPipPlaceholder = null;
        }
        if (mSecondPipPlaceholder != null && !isCustomElementAttached(mSecondPipPlaceholder)) {
            clearDetachedViewState(mSecondPipPlaceholder);
            mSecondPipPlaceholder = null;
        }
        if (mThirdPipPlaceholder != null && !isCustomElementAttached(mThirdPipPlaceholder)) {
            clearDetachedViewState(mThirdPipPlaceholder);
            mThirdPipPlaceholder = null;
        }
        if (mFourthPipPlaceholder != null && !isCustomElementAttached(mFourthPipPlaceholder)) {
            clearDetachedViewState(mFourthPipPlaceholder);
            mFourthPipPlaceholder = null;
        }
        if (mStatsPlaceholder != null && !isCustomElementAttached(mStatsPlaceholder)) {
            clearDetachedViewState(mStatsPlaceholder);
            mStatsPlaceholder = null;
        }
    }

    /**
     * A page without assigned elements is always healthy, measured or not. A page with them is
     * healthy when every one is on it, or when it is only waiting for its size or for the post.
     */
    public boolean hasHealthyCustomElements() {
        if (mAssignedElements.isEmpty()) {
            return true;
        }
        if (mLauncher == null || mLauncher.getWorkspace() == null) {
            return true;
        }
        SharedPreferences currentPrefs = HomePrefs.of(getContext());
        if (!currentPrefs.getBoolean(Keys.USER_LAYOUT, false)) {
            return true;
        }
        clearDetachedCustomElementRefs();
        return areAssignedElementsPlaced() || mPlacementPosted || !hasPlacementMetrics();
    }

    /** Creates the date, music or radio widget of this page and puts it in the grid. */
    private void placeCustomWidget(CustomElement element, int pageIndex) {
        int layout;
        switch (element) {
            case DATE:
                layout = R.layout.absolute_time;
                break;
            case MUSIC:
                layout = R.layout.absolute_music;
                break;
            default:
                layout = prefs.getBoolean(Keys.USER_LAYOUT, false) ? R.layout.home_radio : R.layout.absolute_radio;
                break;
        }
        selectedBackground = prefs.getString(Keys.WIDGETS_SELECTED_BACKGROUND, "bg_custom");
        View widget = mLauncher.getLayoutInflater().inflate(layout, null);
        WidgetStyler.setBackground(widget, WidgetStyler.current(prefs));
        switch (element) {
            case DATE:
                mUserDateWidget = widget;
                break;
            case MUSIC:
                mUserMusicWidget = widget;
                break;
            default:
                mUserRadioWidget = widget;
                break;
        }
        addCustomWidgetToGrid(element.label, widget, pageIndex);
    }

    private void addCustomWidgetToGrid(String prefix, View widgetView, int currentScreen) {
        if (getContext() instanceof Launcher) {
            Workspace workspace = ((Launcher) getContext()).getWorkspace();
            if (workspace == null || workspace.indexOfChild(this) < 0) {
                Log.i(TAG, prefix + " widget page detached, skipping");
                return;
            }
            if (!workspace.canResolveScreenId(this)) {
                // The recovery places the elements again when the screen is known.
                Log.w(TAG, prefix + " widget screen id not ready, not placed");
                return;
            }

            // Guard: check if this widget was already added
            if (widgetView.getParent() != null) {
                Log.w(TAG, prefix + " widget already has a parent, skipping");
                return;
            }

            int verticalBarWidth = mLauncher.calculatedVerticalBarWidth;
            int margin = Integer.parseInt(prefs.getString(Keys.LAYOUT_MARGIN, "5"));
            int dateMinWidth = mLauncher.calculatedDateMinWidth;
            int radioMinHeight = mLauncher.calculatedRadioMinHeight;
            int topLeftX, topRightX, topLeftY, bottomLeftY, width, height;

            switch (prefix) {
                case "date":
                    int dateMinHeight = mLauncher.calculatedDateMinHeight;
                    if (isVerticalBarOffsetActive(currentScreen)) {
                        topLeftX = prefs.getInt("dateTopLeftX", margin) + verticalBarWidth;
                        topRightX = prefs.getInt("dateTopRightX", margin + dateMinWidth) + verticalBarWidth;
                    } else {
                        topLeftX = prefs.getInt("dateTopLeftX", margin);
                        topRightX = prefs.getInt("dateTopRightX", margin + dateMinWidth);
                    }
                    topLeftY = prefs.getInt("dateTopLeftY", margin);
                    bottomLeftY = prefs.getInt("dateBottomLeftY", margin + dateMinHeight);
                    width = topRightX - topLeftX;
                    height = bottomLeftY - topLeftY;
                    break;

                case "music":
                    int mapMinWidth = mLauncher.calculatedPipMinWidth;
                    int musicMinWidth = mLauncher.calculatedMusicMinWidth;
                    int musicMinHeight = mLauncher.calculatedMusicMinHeight;
                    if (isVerticalBarOffsetActive(currentScreen)) {
                        topLeftX = prefs.getInt("musicTopLeftX", margin + mapMinWidth + margin) + verticalBarWidth;
                        topRightX = prefs.getInt("musicTopRightX", margin + mapMinWidth + margin + musicMinWidth) + verticalBarWidth;
                    } else {
                        topLeftX = prefs.getInt("musicTopLeftX", margin + mapMinWidth + margin);
                        topRightX = prefs.getInt("musicTopRightX", margin + mapMinWidth + margin + musicMinWidth);
                    }
                    topLeftY = prefs.getInt("musicTopLeftY", margin + radioMinHeight + margin);
                    bottomLeftY = prefs.getInt("musicBottomLeftY", margin + radioMinHeight + margin + musicMinHeight);
                    width = topRightX - topLeftX;
                    height = bottomLeftY - topLeftY;

                    // The size comes from MusicWidgetSizer (from the size of the widget); the colour here
                    setCalculatedTextColor(widgetView, R.id.tv_musicName);
                    setCalculatedTextColor(widgetView, R.id.tv_artist);
                    break;

                case "radio":
                    int radioMinWidth = mLauncher.calculatedRadioMinWidth;
                    if (isVerticalBarOffsetActive(currentScreen)) {
                        topLeftX = prefs.getInt("radioTopLeftX", margin + dateMinWidth + margin) + verticalBarWidth;
                        topRightX = prefs.getInt("radioTopRightX", margin + dateMinWidth + margin + radioMinWidth) + verticalBarWidth;
                    } else {
                        topLeftX = prefs.getInt("radioTopLeftX", margin + dateMinWidth + margin);
                        topRightX = prefs.getInt("radioTopRightX", margin + dateMinWidth + margin + radioMinWidth);
                    }
                    topLeftY = prefs.getInt("radioTopLeftY", margin);
                    bottomLeftY = prefs.getInt("radioBottomLeftY", margin + radioMinHeight);
                    width = topRightX - topLeftX;
                    height = bottomLeftY - topLeftY;

                    // The radio widget measures its own labels.
                    setCalculatedTextColor(widgetView, R.id.tv_unit);
                    setCalculatedTextColor(widgetView, R.id.tv_band);
                    setCalculatedTextColor(widgetView, R.id.tv_freq);
                    break;

                default:
                    Log.w(TAG, "Unknown widget prefix: " + prefix);
                    return;
            }

            // Shown wholly in the page (PageFit); the saved rectangle stays as the user made it
            int[] fit = fitElementToPage(prefix, topLeftX, topLeftY, width, height);
            topLeftX = fit[0];
            topLeftY = fit[1];
            width = fit[2];
            height = fit[3];
            topRightX = topLeftX + width;
            bottomLeftY = topLeftY + height;

            int[] startCell = new int[2];
            int[] endCell = new int[2];
            pointToCellExact(topLeftX, topLeftY, startCell);
            pointToCellExact(topRightX - 1, bottomLeftY - 1, endCell);

            startCell[0] = Math.max(0, Math.min(startCell[0], mCountX - 1));
            startCell[1] = Math.max(0, Math.min(startCell[1], mCountY - 1));
            endCell[0] = Math.max(0, Math.min(endCell[0], mCountX - 1));
            endCell[1] = Math.max(0, Math.min(endCell[1], mCountY - 1));

            int spanX = endCell[0] - startCell[0] + 1;
            int spanY = endCell[1] - startCell[1] + 1;

            // The items of the page are all bound by now, so what is in the way is known.
            handleConflictingViews(startCell[0], startCell[1], spanX, spanY);

            mUserWidgetCells.put(widgetView, new int[]{startCell[0], startCell[1], spanX, spanY});

            LayoutParams lp = new LayoutParams(startCell[0], startCell[1], spanX, spanY);
            lp.canReorder = false;
            lp.isLockedToGrid = true;
            lp.width = width;
            lp.height = height;
            lp.x = topLeftX;
            lp.y = topLeftY;

            mUserWidgetPositions.put(widgetView, new int[]{lp.x, lp.y, lp.width, lp.height});

            markCellsForView(startCell[0], startCell[1], spanX, spanY, mOccupied, true);
            long screenId = workspace.getIdForScreen(this);

            int childId = LauncherModel.getCellLayoutChildId(
                    LauncherSettings.Favorites.CONTAINER_DESKTOP,
                    screenId,
                    startCell[0], startCell[1], spanX, spanY
            );

            if (!isViewAttachedToThisCellLayout(widgetView)) {
                addViewToCellLayout(widgetView, 0, childId, lp, true);
            }
            switch (prefix) {
                case "date":
                    mLauncher.initDateWidgetView(widgetView);
                    break;
                case "music":
                    mLauncher.initMusicWidgetView(widgetView);
                    mLauncher.bindMusicWidgetOnclickListener(widgetView);
                    mLauncher.preSetMusicWidgets();
                    break;
                case "radio":
                    mLauncher.initRadioWidgetView(widgetView);
                    mLauncher.bindRadioWidgetOnclickListener();
                    View radio = widgetView.findViewById(R.id.rl_radio);
                    if (!(radio instanceof HomeRadioWidget)) RadioWidgetSizer.attach(radio);
                    break;
            }
        }
    }

    private View getPipPlaceholder(String pipType) {
        switch (pipType) {
            case "dual":
                return mDualPipPlaceholder;
            case "first":
                return mFirstPipPlaceholder;
            case "second":
                return mSecondPipPlaceholder;
            case "third":
                return mThirdPipPlaceholder;
            case "fourth":
                return mFourthPipPlaceholder;
            default:
                return null;
        }
    }

    private String getPipPreferenceKey(String pipType) {
        switch (pipType) {
            case "dual":
                return Keys.PIP_DUAL_KEY;
            case "first":
                return Keys.PIP_FIRST_KEY;
            case "second":
                return Keys.PIP_SECOND_KEY;
            case "third":
                return Keys.PIP_THIRD_KEY;
            case "fourth":
                return Keys.PIP_FOURTH_KEY;
            default:
                return "";
        }
    }

    private void setPipPlaceholder(String pipType, View placeholder) {
        switch (pipType) {
            case "dual":
                mDualPipPlaceholder = placeholder;
                break;
            case "first":
                mFirstPipPlaceholder = placeholder;
                break;
            case "second":
                mSecondPipPlaceholder = placeholder;
                break;
            case "third":
                mThirdPipPlaceholder = placeholder;
                break;
            case "fourth":
                mFourthPipPlaceholder = placeholder;
                break;
        }
    }

    private void addPipPlaceholder(String pipType, String pipKey, String screenKey) {
        if (getContext() instanceof Launcher) {
            Workspace workspace = ((Launcher) getContext()).getWorkspace();
            if (workspace == null || workspace.indexOfChild(this) < 0) {
                Log.i(TAG, pipType + " PiP placeholder page detached, skipping");
                return;
            }
            if (!workspace.canResolveScreenId(this)) {
                // The recovery places the elements again when the screen is known.
                Log.w(TAG, pipType + " PiP placeholder screen id not ready, not placed");
                return;
            }

            // The placement runs only on a measured page; this is for a direct call.
            if (mCellWidth <= 0 || mCellHeight <= 0 || mCountX <= 0 || mCountY <= 0) {
                return;
            }

            View existingPlaceholder = getPipPlaceholder(pipType);

            if (existingPlaceholder != null && isCustomElementAttached(existingPlaceholder)) {
                Log.w(TAG, pipType + " PIP placeholder already exists, skipping");
                return;
            } else if (existingPlaceholder != null) {
                clearDetachedViewState(existingPlaceholder);
                setPipPlaceholder(pipType, null);
            }

            // The model assigned this pane to this page, so the page is the one the pane lives on.
            int currentScreen = mLauncher.getWorkspace().indexOfChild(this);
            int pipScreen = currentScreen;

            int margin = Integer.parseInt(prefs.getString(Keys.LAYOUT_MARGIN, "5"));

            int verticalBarWidth = mLauncher.calculatedVerticalBarWidth;
            int pipMinWidth = mLauncher.calculatedPipMinWidth;
            int pipMinHeight = mLauncher.calculatedPipMinHeight;

            // Get bounds from preferences
            int topLeftX, topRightX;
            if (isVerticalBarOffsetActive(currentScreen)) {
                topLeftX = prefs.getInt(pipKey + "TopLeftX", margin) + verticalBarWidth;
                topRightX = prefs.getInt(pipKey + "TopRightX", margin + pipMinWidth) + verticalBarWidth;
            } else {
                topLeftX = prefs.getInt(pipKey + "TopLeftX", margin);
                topRightX = prefs.getInt(pipKey + "TopRightX", margin + pipMinWidth);
            }

            int topLeftY = prefs.getInt(pipKey + "TopLeftY", margin);
            int bottomLeftY = prefs.getInt(pipKey + "BottomLeftY", margin + pipMinHeight);

            int pipWidth = topRightX - topLeftX;
            int pipHeight = bottomLeftY - topLeftY;

            // Shown wholly in the page (PageFit); the pane follows the placeholder
            int[] fit = fitElementToPage(pipKey, topLeftX, topLeftY, pipWidth, pipHeight);
            topLeftX = fit[0];
            topLeftY = fit[1];
            pipWidth = fit[2];
            pipHeight = fit[3];
            topRightX = topLeftX + pipWidth;
            bottomLeftY = topLeftY + pipHeight;

            // Calculate cells
            int[] startCell = new int[2];
            int[] endCell = new int[2];
            pointToCellExact(topLeftX, topLeftY, startCell);
            pointToCellExact(topRightX - 1, bottomLeftY - 1, endCell);

            startCell[0] = Math.max(0, Math.min(startCell[0], mCountX - 1));
            startCell[1] = Math.max(0, Math.min(startCell[1], mCountY - 1));
            endCell[0] = Math.max(0, Math.min(endCell[0], mCountX - 1));
            endCell[1] = Math.max(0, Math.min(endCell[1], mCountY - 1));

            int spanX = endCell[0] - startCell[0] + 1;
            int spanY = endCell[1] - startCell[1] + 1;

            // Create placeholder view
            selectedBackground = prefs.getString(Keys.WIDGETS_SELECTED_BACKGROUND, "bg_custom");
            View placeholder = mLauncher.getLayoutInflater().inflate(R.layout.absolute_placeholder, null);
            WidgetStyler.setBackground(placeholder, WidgetStyler.current(prefs));

            handleConflictingViews(startCell[0], startCell[1], spanX, spanY);

            // Store reference based on type
            setPipPlaceholder(pipType, placeholder);

            // Store cell info
            mPipPlaceholderCells.put(placeholder, new int[]{startCell[0], startCell[1], spanX, spanY});

            // Create layout params
            CellLayout.LayoutParams lp = new CellLayout.LayoutParams(startCell[0], startCell[1], spanX, spanY);
            lp.canReorder = false;
            lp.isLockedToGrid = false;
            lp.width = pipWidth;
            lp.height = pipHeight;
            lp.x = topLeftX;
            lp.y = topLeftY;

            // Store absolute position
            // Below the page's top on the screen, where the creator puts it (Launcher.getPageTopOnScreen())
            mUserWidgetCells.put(placeholder, new int[]{lp.x, lp.y + mLauncher.getPageTopOnScreen(), lp.width, lp.height, pipScreen});

            // Mark cells as occupied BEFORE adding the view
            markCellsForView(startCell[0], startCell[1], spanX, spanY, mOccupied, true);
            long resolvedScreenId = workspace.getIdForScreen(this);

            int childId = LauncherModel.getCellLayoutChildId(
                LauncherSettings.Favorites.CONTAINER_DESKTOP,
                resolvedScreenId,
                startCell[0], startCell[1], spanX, spanY);

            if (!isViewAttachedToThisCellLayout(placeholder)) {
                addViewToCellLayout(placeholder, 0, childId, lp, false);
            }
        }
    }

    // Get placeholder position for WindowUtil
    public int[] getPipPlaceholderPosition(String pipType) {
        clearDetachedCustomElementRefs();
        View placeholder = getPipPlaceholder(pipType);

        if (isViewAttachedToThisCellLayout(placeholder) && mUserWidgetCells.containsKey(placeholder)) {
            return mUserWidgetCells.get(placeholder);
        }
        // The placeholder view is added late in the layout pass, while WindowUtil needs the geometry
        // as soon as the panes are built. Everything the attached view would report comes straight
        // from preferences, so compute it instead of making the caller guess.
        return computePipPlaceholderPosition(pipType);
    }

    /**
     * The geometry the placeholder for this pane would have, derived from preferences alone.
     *
     * Same inputs and same arithmetic as addPipPlaceholder(): the four corner preferences, the
     * layout margin, the vertical-bar offset and the status bar height. No measured cell metrics are
     * involved, which is why this is exact even before the CellLayout has laid anything out.
     *
     * @return {x, y, width, height} or null when this page does not host the pane.
     */
    public int[] computePipPlaceholderPosition(String pipType) {
        try {
            if (!(getContext() instanceof Launcher)) return null;
            if (prefs == null) {
                prefs = HomePrefs.of(getContext());
            }

            String pipKey = getPipPreferenceKey(pipType);
            if (pipKey == null || pipKey.isEmpty()) return null;

            // Same gates addPipPlaceholder() runs behind: a disabled pane has no placeholder, and
            // answering for one would hand WindowUtil geometry for something that is not shown.
            if (!prefs.getBoolean(Keys.USER_LAYOUT, false)) return null;
            if (!isPipTypeEnabled(pipType)) return null;

            Workspace workspace = ((Launcher) getContext()).getWorkspace();
            if (workspace == null) return null;
            int currentScreen = workspace.indexOfChild(this);
            if (currentScreen < 0) return null;

            String screenKey = getPipScreenKey(pipType);
            if (screenKey == null || screenKey.isEmpty()) return null;
            if (prefs.getInt(screenKey, 1) - 1 != currentScreen) return null;

            int margin = Integer.parseInt(prefs.getString(Keys.LAYOUT_MARGIN, "5"));
            int verticalBarWidth = mLauncher.calculatedVerticalBarWidth;
            int pipMinWidth = mLauncher.calculatedPipMinWidth;
            int pipMinHeight = mLauncher.calculatedPipMinHeight;

            int topLeftX, topRightX;
            if (isVerticalBarOffsetActive(currentScreen)) {
                topLeftX = prefs.getInt(pipKey + "TopLeftX", margin) + verticalBarWidth;
                topRightX = prefs.getInt(pipKey + "TopRightX", margin + pipMinWidth) + verticalBarWidth;
            } else {
                topLeftX = prefs.getInt(pipKey + "TopLeftX", margin);
                topRightX = prefs.getInt(pipKey + "TopRightX", margin + pipMinWidth);
            }

            int topLeftY = prefs.getInt(pipKey + "TopLeftY", margin);
            int bottomLeftY = prefs.getInt(pipKey + "BottomLeftY", margin + pipMinHeight);

            int width = topRightX - topLeftX;
            int height = bottomLeftY - topLeftY;
            if (width <= 0 || height <= 0) return null;

            // The same place in the page as addPipPlaceholder() gives it (PageFit), without its log line
            int[] fit = fitElementToPage(null, topLeftX, topLeftY, width, height);
            return new int[]{ fit[0], fit[1] + mLauncher.getPageTopOnScreen(), fit[2], fit[3] };
        } catch (Throwable t) {
            Log.w(TAG, "computePipPlaceholderPosition failed for " + pipType, t);
            return null;
        }
    }

    private boolean isPipTypeEnabled(String pipType) {
        switch (pipType) {
            case "dual":   return prefs.getBoolean(Keys.PIP_DUAL, false);
            case "first":  return prefs.getBoolean(Keys.PIP_FIRST, false);
            case "second": return prefs.getBoolean(Keys.PIP_SECOND, false);
            case "third":  return prefs.getBoolean(Keys.PIP_THIRD, false);
            case "fourth": return prefs.getBoolean(Keys.PIP_FOURTH, false);
            default:       return false;
        }
    }

    private String getPipScreenKey(String pipType) {
        switch (pipType) {
            case "dual":   return Keys.PIP_DUAL_SCREEN;
            case "first":  return Keys.PIP_FIRST_SCREEN;
            case "second": return Keys.PIP_SECOND_SCREEN;
            case "third":  return Keys.PIP_THIRD_SCREEN;
            case "fourth": return Keys.PIP_FOURTH_SCREEN;
            default:       return "";
        }
    }

    public void addStatsPlaceholder(String screenKey) {
        prefs = HomePrefs.of(getContext());
        if (!prefs.getBoolean(Keys.USER_LAYOUT, false) || !prefs.getBoolean(Keys.USER_STATS, false)) {
            clearDetachedCustomElementRefs();
            return;
        }
        if (getContext() instanceof Launcher) {
            Workspace workspace = ((Launcher) getContext()).getWorkspace();
            if (workspace == null || workspace.indexOfChild(this) < 0) {
                Log.i(TAG, "Stats placeholder page detached, skipping");
                return;
            }
            if (!workspace.canResolveScreenId(this)) {
                // The recovery places the elements again when the screen is known.
                Log.w(TAG, "Stats placeholder screen id not ready, not placed");
                return;
            }
            if (mCellWidth <= 0 || mCellHeight <= 0 || mCountX <= 0 || mCountY <= 0) {
                return;
            }
            clearDetachedCustomElementRefs();
            if (mStatsPlaceholder != null && isViewAttachedToThisCellLayout(mStatsPlaceholder)) {
                Log.w(TAG, "Stats placeholder already exists, skipping");
                return;
            }

            // The model assigned the statistics to this page.
            int currentScreen = mLauncher.getWorkspace().indexOfChild(this);
            int pipScreen = currentScreen;

            int margin = Integer.parseInt(prefs.getString(Keys.LAYOUT_MARGIN, "5"));

            // the saved rectangle as wide as the window (its size and the text it needs), which the cells are reserved from
            com.android.launcher66.settings.StatsWindowSize.syncSavedRectangle(getContext(), prefs, false);
            int verticalBarWidth = mLauncher.calculatedVerticalBarWidth;
            int statsWidth = mLauncher.calculatedStatsWidth;
            int statsHeight = mLauncher.calculatedStatsHeight;

            // Get bounds from preferences
            int topLeftX, topRightX;
            if (isVerticalBarOffsetActive(currentScreen)) {
                topLeftX = prefs.getInt("statsTopLeftX", margin) + verticalBarWidth;
                topRightX = prefs.getInt("statsTopRightX", margin + statsWidth) + verticalBarWidth;
            } else {
                topLeftX = prefs.getInt("statsTopLeftX", margin);
                topRightX = prefs.getInt("statsTopRightX", margin + statsWidth);
            }

            int topLeftY = prefs.getInt("statsTopLeftY", margin);
            int bottomLeftY = prefs.getInt("statsBottomLeftY", margin + statsHeight);

            // Calculate cells
            int[] startCell = new int[2];
            int[] endCell = new int[2];
            pointToCellExact(topLeftX, topLeftY, startCell);
            pointToCellExact(topRightX - 1, bottomLeftY - 1, endCell);

            startCell[0] = Math.max(0, Math.min(startCell[0], mCountX - 1));
            startCell[1] = Math.max(0, Math.min(startCell[1], mCountY - 1));
            endCell[0] = Math.max(0, Math.min(endCell[0], mCountX - 1));
            endCell[1] = Math.max(0, Math.min(endCell[1], mCountY - 1));

            int spanX = endCell[0] - startCell[0] + 1;
            int spanY = endCell[1] - startCell[1] + 1;

            // Create placeholder view
            View placeholder = new View(getContext());
            placeholder.setBackgroundColor(Color.TRANSPARENT);
            mStatsPlaceholder = placeholder;

            // Create layout params
            CellLayout.LayoutParams lp = new CellLayout.LayoutParams(startCell[0], startCell[1], spanX, spanY);
            lp.canReorder = false;
            lp.isLockedToGrid = false;
            lp.width = statsWidth;
            lp.height = statsHeight;
            lp.x = topLeftX;
            lp.y = topLeftY;

            // Store absolute position
            // Below the page's top on the screen, where the creator puts it (Launcher.getPageTopOnScreen())
            mStatsCells.put(placeholder, new int[]{lp.x, lp.y + mLauncher.getPageTopOnScreen(), lp.width, lp.height, pipScreen});
            long resolvedScreenId = workspace.getIdForScreen(this);

            int childId = LauncherModel.getCellLayoutChildId(
                LauncherSettings.Favorites.CONTAINER_DESKTOP,
                resolvedScreenId,
                startCell[0], startCell[1], spanX, spanY);

            if (!isViewAttachedToThisCellLayout(placeholder)) {
                addViewToCellLayout(placeholder, 0, childId, lp, false);
            }
        }
    }

    /**
     * verticalBar must be read from THIS page instance, not inherited from the setup host
     * (readCustomElementPrefs() sets the field only on the host).
     */
    private boolean isVerticalBarOffsetActive(int currentScreen) {
        SharedPreferences p = (prefs != null)
                ? prefs
                : HomePrefs.of(getContext());
        verticalBar = p.getBoolean(Keys.VERTICAL_BAR, false);
        // The page is shifted by the bar's width only when the bar is on its left. The bar is on the first
        // page, and with 'Vertical bar on every page' on the others
        return BarLayouts.verticalOnPage(p, currentScreen) && p.getBoolean(Keys.USER_LAYOUT, false)
                && !BarLayouts.sides(p, true).right;
    }

    public int[] getStatsPlaceholderPosition() {
        clearDetachedCustomElementRefs();
        if (isViewAttachedToThisCellLayout(mStatsPlaceholder) && mStatsCells.containsKey(mStatsPlaceholder)) {
            return mStatsCells.get(mStatsPlaceholder);
        }
        if (mAssignedElements.contains(CustomElement.STATS)) {
            // The placeholder is added a little after the page is built, while the statistics window
            // needs its place at once: same arithmetic as addStatsPlaceholder(), from preferences.
            return computeStatsPlaceholderPosition();
        }
        return null;
    }

    /**
     * Where addStatsPlaceholder() puts the statistics, without adding anything. Unlike it, this does
     * not call StatsWindowSize.syncSavedRectangle(), which writes preferences.
     *
     * @return {x, y, width, height, page} or null when this page does not host the statistics.
     */
    private int[] computeStatsPlaceholderPosition() {
        try {
            if (mLauncher == null || !mAssignedElements.contains(CustomElement.STATS)) {
                return null;
            }
            SharedPreferences p = HomePrefs.of(getContext());
            if (!p.getBoolean(Keys.USER_LAYOUT, false) || !p.getBoolean(Keys.USER_STATS, false)) {
                return null;
            }
            Workspace workspace = mLauncher.getWorkspace();
            int currentScreen = workspace != null ? workspace.indexOfChild(this) : -1;
            if (currentScreen < 0) {
                return null;
            }
            prefs = p;
            int margin = Integer.parseInt(p.getString(Keys.LAYOUT_MARGIN, "5"));
            int verticalBarWidth = mLauncher.calculatedVerticalBarWidth;
            int statsWidth = mLauncher.calculatedStatsWidth;
            int statsHeight = mLauncher.calculatedStatsHeight;
            int topLeftX = isVerticalBarOffsetActive(currentScreen)
                    ? p.getInt("statsTopLeftX", margin) + verticalBarWidth
                    : p.getInt("statsTopLeftX", margin);
            int topLeftY = p.getInt("statsTopLeftY", margin);
            return new int[]{topLeftX, topLeftY + mLauncher.getPageTopOnScreen(), statsWidth,
                    statsHeight, currentScreen};
        } catch (Throwable t) {
            Log.w(TAG, "computeStatsPlaceholderPosition failed", t);
            return null;
        }
    }

    // Helper methods
    private void setCalculatedTextColor(View view, int viewId) {
        TextView textView = view.findViewById(viewId);
        if (textView != null) {
            ViewTint.tintText(textView, WidgetStyler.current(prefs).tint(WidgetStyle.Role.WIDGET_TEXT));
        }
    }

    /**
     * The look of the custom widgets and the PiP placeholders of this page on the views that are on it now
     * (WidgetStyler): their background, and the texts of the music and radio widgets.
     */
    void applyWidgetStyle(WidgetStyle style, int[] count) {
        View[] roots = {mUserDateWidget, mUserMusicWidget, mUserRadioWidget, mDualPipPlaceholder,
                mFirstPipPlaceholder, mSecondPipPlaceholder, mThirdPipPlaceholder, mFourthPipPlaceholder};
        for (View root : roots) {
            if (root != null) {
                WidgetStyler.setBackground(root, style);
                count[0]++;
            }
        }
        int text = style.tint(WidgetStyle.Role.WIDGET_TEXT);
        if (mUserMusicWidget != null) {
            ViewTint.tintText(mUserMusicWidget.findViewById(R.id.tv_musicName), text);
            ViewTint.tintText(mUserMusicWidget.findViewById(R.id.tv_artist), text);
            count[0] += 2;
        }
        if (mUserRadioWidget != null) {
            ViewTint.tintText(mUserRadioWidget.findViewById(R.id.tv_unit), text);
            ViewTint.tintText(mUserRadioWidget.findViewById(R.id.tv_band), text);
            ViewTint.tintText(mUserRadioWidget.findViewById(R.id.tv_freq), text);
            count[0] += 3;
        }
    }

    /**
     * The names under the icons of this page, those of the folders' icons too, in the colour of "Icon text color"
     * (IconTextColor): what a change of the setting does at once, as the icons are made only when the page is bound.
     */
    void applyIconTextColor(int color, int[] count) {
        ShortcutAndWidgetContainer container = getShortcutsAndWidgets();
        if (container == null) {
            return;
        }
        for (int i = 0; i < container.getChildCount(); i++) {
            View child = container.getChildAt(i);
            if (child instanceof BubbleTextView) {
                ((BubbleTextView) child).setTextColor(color);
                count[0]++;
            } else if (child instanceof FolderIcon) {
                ((FolderIcon) child).setNameColor(color);
                count[0]++;
            }
        }
    }

    public int[] getUserWidgetPosition(View userWidget) {
        return mUserWidgetPositions.get(userWidget);
    }

    /**
     * The pixels {x, y, width, height} of a widget placed freely (FreeformWidgets) in the container of the page, from its
     * frame; null for any other view, while the setting is off, and for a widget that has no frame (it is in its cells).
     */
    int[] freeformRect(View child) {
        if (!(child instanceof LauncherAppWidgetHostView) || !FreeformWidgets.enabled(getContext())) {
            return null;
        }
        WidgetFrame frame = WidgetFrames.get(getContext(), ((LauncherAppWidgetHostView) child).getAppWidgetId());
        if (frame == null) {
            return null;
        }
        int w = mShortcutsAndWidgets.getMeasuredWidth() > 0 ? mShortcutsAndWidgets.getMeasuredWidth()
                : mShortcutsAndWidgets.getWidth();
        int h = mShortcutsAndWidgets.getMeasuredHeight() > 0 ? mShortcutsAndWidgets.getMeasuredHeight()
                : mShortcutsAndWidgets.getHeight();
        if (w <= 0 || h <= 0) {
            return null;
        }
        int[] px = frame.toPixels(w, h);
        return new int[] {px[0], px[1], Math.max(1, px[2] - px[0]), Math.max(1, px[3] - px[1])};
    }

    /** Whether a child is placed by pixels: an element of the creator or a widget placed freely. */
    boolean isPixelPlaced(View view) {
        return isUserWidget(view) || freeformRect(view) != null;
    }

    /**
     * The cells {cellX, cellY, spanX, spanY} that a pixel rectangle {x, y, width, height} of the container touches, however
     * little; null when it touches none.
     */
    int[] cellsCovering(int[] rect) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = -1;
        int maxY = -1;
        for (int x = 0; x < mCountX; x++) {
            for (int y = 0; y < mCountY; y++) {
                int[] c = mShortcutsAndWidgets.cellAreaRect(x, y, 1, 1);
                boolean touches = c[0] < rect[0] + rect[2] && rect[0] < c[0] + c[2]
                        && c[1] < rect[1] + rect[3] && rect[1] < c[1] + c[3];
                if (touches) {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
            }
        }
        return maxX < 0 ? null : new int[] {minX, minY, maxX - minX + 1, maxY - minY + 1};
    }

    /**
     * The edges of the grid's columns and rows in the container (FreePlace): {colLeft, colRight, rowTop, rowBottom}, each
     * an array in the order of the columns or rows.
     */
    int[][] cellEdges() {
        int[] colLeft = new int[mCountX];
        int[] colRight = new int[mCountX];
        int[] rowTop = new int[mCountY];
        int[] rowBottom = new int[mCountY];
        for (int x = 0; x < mCountX; x++) {
            int[] c = mShortcutsAndWidgets.cellAreaRect(x, 0, 1, 1);
            colLeft[x] = c[0];
            colRight[x] = c[0] + c[2];
        }
        for (int y = 0; y < mCountY; y++) {
            int[] c = mShortcutsAndWidgets.cellAreaRect(0, y, 1, 1);
            rowTop[y] = c[1];
            rowBottom[y] = c[1] + c[3];
        }
        return new int[][] {colLeft, colRight, rowTop, rowBottom};
    }

    /** The rectangles {left, top, width, height} of the PiP windows on this page, in the container (PipEdge). */
    java.util.List<int[]> pipRects() {
        java.util.List<int[]> rects = new ArrayList<>();
        for (View pip : new View[] {mDualPipPlaceholder, mFirstPipPlaceholder, mSecondPipPlaceholder,
                mThirdPipPlaceholder, mFourthPipPlaceholder}) {
            if (pip != null && pip.getParent() == mShortcutsAndWidgets && pip.getVisibility() == VISIBLE
                    && pip.getWidth() > 0 && pip.getHeight() > 0) {
                rects.add(new int[] {pip.getLeft(), pip.getTop(), pip.getWidth(), pip.getHeight()});
            }
        }
        return rects;
    }

    /** The cells the other items of the page hold, counted from them, the given view left out (FreePlace). */
    boolean[][] occupiedWithout(View view) {
        boolean[][] held = new boolean[mCountX][mCountY];
        for (int i = 0; i < mShortcutsAndWidgets.getChildCount(); i++) {
            View child = mShortcutsAndWidgets.getChildAt(i);
            if (child != view) {
                markCellsAsOccupiedForView(child, held);
            }
        }
        return held;
    }

    /** Whether these cells are free for this view: free, or held by the view itself. */
    boolean cellsVacantFor(View view, int cellX, int cellY, int spanX, int spanY) {
        if (!PageFit.inGrid(cellX, cellY, spanX, spanY, mCountX, mCountY)) {
            return false;
        }
        boolean[][] occupied = occupiedWithout(view);
        for (int x = cellX; x < cellX + spanX; x++) {
            for (int y = cellY; y < cellY + spanY; y++) {
                if (occupied[x][y]) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Whether no item holds a cell of the area (a widget in the middle of a resize has given its own cells up). */
    boolean cellsVacant(int cellX, int cellY, int spanX, int spanY) {
        if (!PageFit.inGrid(cellX, cellY, spanX, spanY, mCountX, mCountY)) {
            return false;
        }
        for (int x = cellX; x < cellX + spanX; x++) {
            for (int y = cellY; y < cellY + spanY; y++) {
                if (mOccupied[x][y]) {
                    return false;
                }
            }
        }
        return true;
    }

    boolean isPipPlaceholder(View view) {
        return mPipPlaceholderCells.containsKey(view);
    }

    public boolean isUserWidget(View view) {
        return view == mUserDateWidget || view == mUserMusicWidget || view == mUserRadioWidget
            || view == mDualPipPlaceholder || view == mFirstPipPlaceholder
            || view == mSecondPipPlaceholder || view == mThirdPipPlaceholder
            || view == mFourthPipPlaceholder || view == mStatsPlaceholder;
    }

    private static int getResId(String resName) {
        try {
            Field idField = R.drawable.class.getDeclaredField(resName);
            return idField.getInt(idField);
        } catch (Exception e) {
            return R.drawable.app_list_bg;
        }
    }

    /** A child that is a launcher item (icon, folder, widget), as opposed to a custom element. */
    boolean isMovableLauncherItem(View child) {
        return child != null && !isUserWidget(child)
                && child.getTag() instanceof ItemInfo
                && child.getLayoutParams() instanceof LayoutParams;
    }

    /**
     * With the auto-hiding bar, only the cell under its handle is taken, in the corner of a page
     * (WorkspaceGrid.cornerCell). A bar that does not hide takes a row, which is not in the grid at all.
     */
    private boolean isFirstBottomCellExcluded(int pageIndex) {
        return TouchSettings.cornerCell(getContext(), pageIndex == 0);
    }

    /** A copy of mOccupied with the corner cell of an auto-hide bar marked as taken. */
    private boolean[][] buildSearchOccupied(boolean excludeFirstCell) {
        boolean[][] occupied = new boolean[mCountX][mCountY];
        for (int x = 0; x < mCountX; x++) {
            for (int y = 0; y < mCountY; y++) {
                occupied[x][y] = mOccupied[x][y];
            }
        }
        if (excludeFirstCell && mCountX > 0 && mCountY > 0) {
            occupied[cornerCellX()][cornerCellY()] = true;
        }
        return occupied;
    }

    /** First free spanX x spanY area in occupied, scanning rows from the top. */
    private static boolean findVacantCells(boolean[][] occupied, int countX, int countY,
            int spanX, int spanY, int[] result) {
        if (spanX <= 0 || spanY <= 0 || spanX > countX || spanY > countY) {
            return false;
        }
        for (int y = 0; y + spanY <= countY; y++) {
            for (int x = 0; x + spanX <= countX; x++) {
                boolean free = true;
                for (int i = 0; i < spanX && free; i++) {
                    for (int j = 0; j < spanY; j++) {
                        if (occupied[x + i][y + j]) {
                            free = false;
                            break;
                        }
                    }
                }
                if (free) {
                    result[0] = x;
                    result[1] = y;
                    return true;
                }
            }
        }
        return false;
    }

    /** A free area on this page for an item moved here from another page. */
    private boolean findVacantCellsForItem(int pageIndex, int spanX, int spanY, int[] result) {
        if (mCountX <= 0 || mCountY <= 0 || mOccupied == null) {
            return false;
        }
        boolean[][] occupied = buildSearchOccupied(isFirstBottomCellExcluded(pageIndex));
        return findVacantCells(occupied, mCountX, mCountY, spanX, spanY, result);
    }

    /**
     * Moves an item that has no room left on this page to the first other page that has, keeping
     * its database row (only the screen and the cell change). Pages without custom elements come
     * first, as nothing will claim their cells later. The user page and the extra empty screen
     * have no persisted screen id and are skipped.
     */
    private boolean moveItemToAnotherPage(Workspace workspace, View view, ItemInfo info) {
        if (workspace == null || info.container != LauncherSettings.Favorites.CONTAINER_DESKTOP) {
            return false;
        }
        LayoutParams lp = (LayoutParams) view.getLayoutParams();
        int itemSpanX = Math.max(1, lp.cellHSpan);
        int itemSpanY = Math.max(1, lp.cellVSpan);
        int fromPage = workspace.indexOfChild(this);
        int[] cell = new int[2];
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < workspace.getChildCount(); i++) {
                View page = workspace.getChildAt(i);
                if (page == this || !(page instanceof CellLayout)) {
                    continue;
                }
                if (((CellLayout) page).hostsCustomElements() != (pass == 1)) {
                    continue;
                }
                CellLayout target = (CellLayout) page;
                if (!workspace.canResolveScreenId(target)) {
                    continue;
                }
                long screenId = workspace.getIdForScreen(target);
                if (screenId < 0) {
                    continue;
                }
                if (!target.findVacantCellsForItem(i, itemSpanX, itemSpanY, cell)) {
                    continue;
                }
                removeView(view);
                if (view instanceof DropTarget && mLauncher.getDragController() != null) {
                    // Workspace.addInScreen() registers it again.
                    mLauncher.getDragController().removeDropTarget((DropTarget) view);
                }
                info.halfCell = 0;
                LauncherModel.moveItemInDatabase(mLauncher, info,
                        LauncherSettings.Favorites.CONTAINER_DESKTOP, screenId, cell[0], cell[1]);
                workspace.addInScreen(view, LauncherSettings.Favorites.CONTAINER_DESKTOP, screenId,
                        cell[0], cell[1], itemSpanX, itemSpanY);
                workspace.triggerStripEmptyScreens("item moved to another page", false);
                Log.w(TAG, "Moved " + describeItem(info) + " from page " + fromPage + " to page "
                        + i + ": no room left next to the custom elements");
                return true;
            }
        }
        return false;
    }

    /**
     * An element of the creator moved into this page (PageFit.intoBox()): the page is the box the creator's
     * rectangles are in. Before the page has a size, the box the launcher measured last (HorizontalBarDimensions).
     *
     * @param what the element, for the log line; null for none
     */
    private int[] fitElementToPage(String what, int x, int y, int width, int height) {
        int boxWidth = getWidth() > 0 ? getWidth()
                : com.android.launcher66.settings.HorizontalBarDimensions.getBarRootWidth(Launcher.screenWidth);
        int boxHeight = getHeight() > 0 ? getHeight()
                : com.android.launcher66.settings.HorizontalBarDimensions.getBarRootHeight(Launcher.screenHeight,
                        mLauncher != null ? mLauncher.getPageStatusBarHeight() : 0);
        if (boxWidth <= 0 || boxHeight <= 0) {
            return new int[] {x, y, width, height};
        }
        int[] fit = PageFit.intoBox(x, y, width, height, boxWidth, boxHeight);
        if (what != null && (fit[0] != x || fit[1] != y || fit[2] != width || fit[3] != height)) {
            Log.w(TAG, "Custom element " + what + " at " + x + "," + y + " " + width + "x" + height
                    + " lay outside the page " + boxWidth + "x" + boxHeight + ", shown at " + fit[0] + "," + fit[1]
                    + " " + fit[2] + "x" + fit[3]);
        }
        return fit;
    }

    private static String describeItem(ItemInfo info) {
        CharSequence title = null;
        if (info instanceof ShortcutInfo) {
            title = ((ShortcutInfo) info).title;
        } else if (info instanceof FolderInfo) {
            title = ((FolderInfo) info).title;
        }
        return "'" + title + "' id=" + info.id + " type=" + info.itemType
                + " screen=" + info.screenId + " cell=" + info.cellX + "," + info.cellY;
    }

    /**
     * After the items and the page's own elements are in place, and after every drop and resize: an item that
     * does not lie wholly in the page's grid (PageFit), or that shares a cell with another (CellOverlap), is
     * moved, to the nearest free cells of this page, else to another page, else it leaves the page and keeps its
     * row in the database. The cells taken are counted anew from what stays. The log names the item, where it
     * was and why, so that the way it got there can be found.
     */
    void resolveOverlappingItems(String reason) {
        Workspace workspace = mLauncher != null ? mLauncher.getWorkspace() : null;
        int pageIndex = workspace != null ? workspace.indexOfChild(this) : -1;
        if (pageIndex < 0 || mCountX <= 0 || mCountY <= 0) {
            return;
        }
        List<View> items = new ArrayList<>();
        List<CellOverlap.Box> boxes = new ArrayList<>();
        int count = mShortcutsAndWidgets.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = mShortcutsAndWidgets.getChildAt(i);
            if (!isMovableLauncherItem(child)) {
                continue;
            }
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            items.add(child);
            boxes.add(new CellOverlap.Box(2 * lp.cellX + HalfGrid.x(lp.halfCell),
                    2 * lp.cellY + HalfGrid.y(lp.halfCell), 2 * lp.cellHSpan, 2 * lp.cellVSpan,
                    child instanceof LauncherAppWidgetHostView));
        }
        List<Integer> toMove = PageFit.toMove(boxes, 2 * mCountX, 2 * mCountY, FreeformWidgets.overlapOn(getContext()));
        if (toMove.isEmpty()) {
            return;
        }
        List<View> moving = new ArrayList<>();
        for (int index : toMove) {
            moving.add(items.get(index));
        }
        // The cells taken: everything that stays (the elements of the page too), not the items that move
        for (int x = 0; x < mCountX; x++) {
            for (int y = 0; y < mCountY; y++) {
                mOccupied[x][y] = false;
            }
        }
        for (int i = 0; i < count; i++) {
            View child = mShortcutsAndWidgets.getChildAt(i);
            if (!moving.contains(child)) {
                markCellsAsOccupiedForView(child);
            }
        }
        int relocated = 0;
        int[] cell = new int[2];
        boolean excludeFirstCell = isFirstBottomCellExcluded(pageIndex);
        for (View view : moving) {
            LayoutParams lp = (LayoutParams) view.getLayoutParams();
            ItemInfo info = (ItemInfo) view.getTag();
            String before = describeItem(info) + " " + lp.cellHSpan + "x" + lp.cellVSpan
                    + (PageFit.inGrid(lp.cellX, lp.cellY, lp.cellHSpan, lp.cellVSpan, mCountX, mCountY)
                            ? "" : " outside the grid " + mCountX + "x" + mCountY);
            if (findVacantCells(buildSearchOccupied(excludeFirstCell), mCountX, mCountY, lp.cellHSpan,
                    lp.cellVSpan, cell)) {
                lp.cellX = lp.tmpCellX = cell[0];
                lp.cellY = lp.tmpCellY = cell[1];
                lp.halfCell = info.halfCell = 0;
                info.cellX = cell[0];
                info.cellY = cell[1];
                info.requiresDbUpdate = true;
                markCellsAsOccupiedForView(view);
                relocated++;
                Log.w(TAG, "Item out of place on page " + (pageIndex + 1) + " (" + reason + "): " + before
                        + " moved to " + cell[0] + "," + cell[1]);
            } else if (moveItemToAnotherPage(workspace, view, info)) {
                Log.w(TAG, "Item out of place on page " + (pageIndex + 1) + " (" + reason + "): " + before
                        + " moved to another page");
            } else {
                Log.w(TAG, "Item out of place on page " + (pageIndex + 1) + " (" + reason + "): " + before
                        + " has no free cells on any page: not shown, kept in the database");
                removeView(view);
            }
        }
        if (relocated > 0) {
            mShortcutsAndWidgets.requestLayout();
            if (workspace.canResolveScreenId(this)) {
                workspace.updateItemLocationsInDatabase(this);
            }
        }
    }

    /**
     * Handle views that conflict with a custom element being placed.
     *
     * Every launcher item in the way is moved: to a free cell of this page if there is one,
     * otherwise to another page with room. Nothing is deleted here any more. This used to delete
     * every item it could not fit on this page from the database, and two bugs made that hit
     * icons that were in nobody's way:
     * - the horizontal bar rows were excluded according to the page the user was LOOKING at
     *   (shouldExcludeLastRow() -> getCurrentPage() == 0), so with the first page on screen the
     *   last row of every page with custom elements counted as covered by the bar;
     * - an item in such a row freed its own cell in the search copy, the search found that very
     *   cell, the excludeLastRow check then rejected it, and the item was deleted.
     * On a page whose upper part is taken by a PiP, every icon in the bottom row was lost that way.
     * If no page has room at all, the view leaves this page but the database row stays, so the
     * item comes back once there is space again.
     */
    private void handleConflictingViews(int cellX, int cellY, int spanX, int spanY) {
        Workspace workspace = mLauncher != null ? mLauncher.getWorkspace() : null;
        int pageIndex = workspace != null ? workspace.indexOfChild(this) : -1;
        if (pageIndex < 0) {
            // A page detached by a rebind (startBinding() removes every screen). Its views are
            // stale - their items are bound to the new pages - so nothing is moved from here.
            Log.i(TAG, "handleConflictingViews: page not attached, skipped");
            return;
        }

        ArrayList<View> conflictingViews = new ArrayList<>();
        Rect customRect = new Rect(cellX, cellY, cellX + spanX, cellY + spanY);

        // Find all launcher items that intersect with the custom element's area. Other children
        // (custom elements, views tagged with something else) belong to the page and stay.
        int count = mShortcutsAndWidgets.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = mShortcutsAndWidgets.getChildAt(i);
            // A widget that may overlap holds no cells: a creator element does not move it away (LoadPlacement)
            if (!isMovableLauncherItem(child) || !takesCells(child)) {
                continue;
            }
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            Rect childRect = new Rect(lp.cellX, lp.cellY,
                                      lp.cellX + lp.cellHSpan + HalfGrid.x(lp.halfCell),
                                      lp.cellY + lp.cellVSpan + HalfGrid.y(lp.halfCell));
            if (Rect.intersects(customRect, childRect)) {
                conflictingViews.add(child);
            }
        }

        // Items in the corner cell of an auto-hide bar. (The row of a bar that does not hide is not in
        // the grid; an item that had it was given another cell when the grid changed, GridOverflow.)
        prefs = HomePrefs.of(getContext());
        boolean excludeFirstCell = isFirstBottomCellExcluded(pageIndex);
        if (excludeFirstCell) {
            for (int i = 0; i < count; i++) {
                View child = mShortcutsAndWidgets.getChildAt(i);
                if (!isMovableLauncherItem(child) || conflictingViews.contains(child)) {
                    continue;
                }
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                int cornerX = cornerCellX();
                int cornerY = cornerCellY();
                boolean underBar = lp.cellX <= cornerX && cornerX < lp.cellX + lp.cellHSpan + HalfGrid.x(lp.halfCell)
                        && lp.cellY <= cornerY && cornerY < lp.cellY + lp.cellVSpan + HalfGrid.y(lp.halfCell);
                if (underBar) {
                    conflictingViews.add(child);
                }
            }
        }

        if (conflictingViews.isEmpty()) {
            return;
        }

        int relocated = 0;
        int movedAway = 0;
        int keptInDatabase = 0;
        int[] newLocation = new int[2];
        for (View view : conflictingViews) {
            LayoutParams lp = (LayoutParams) view.getLayoutParams();
            ItemInfo info = (ItemInfo) view.getTag();

            // Free the view's cells, then take the custom element's area again (they overlap).
            markCellsAsUnoccupiedForView(view);
            markCellsForView(cellX, cellY, spanX, spanY, mOccupied, true);

            // Built after the view's cells were freed, with the bar cells blocked again. The old
            // code freed them in its search copy too, so an item in the bar row found its own
            // cell, which the excludeLastRow check then rejected.
            boolean[][] searchOccupied = buildSearchOccupied(excludeFirstCell);
            if (findVacantCells(searchOccupied, mCountX, mCountY, lp.cellHSpan, lp.cellVSpan, newLocation)) {
                // For good: the temporary cell too (LayoutParams.setCell)
                lp.setCell(newLocation[0], newLocation[1], lp.cellHSpan, lp.cellVSpan);
                info.halfCell = 0;
                info.cellX = newLocation[0];
                info.cellY = newLocation[1];
                info.requiresDbUpdate = true;
                markCellsAsOccupiedForView(view);
                relocated++;
            } else if (moveItemToAnotherPage(workspace, view, info)) {
                movedAway++;
            } else {
                Log.w(TAG, "No free cells for " + describeItem(info)
                        + " on any page: not shown, kept in the database");
                removeView(view);
                keptInDatabase++;
            }
            // Removing a view frees its cells, and they overlap the custom element's area.
            markCellsForView(cellX, cellY, spanX, spanY, mOccupied, true);
        }

        if (relocated > 0 || movedAway > 0) {
            Log.i(TAG, "Custom element at [" + cellX + "," + cellY + "] " + spanX + "x" + spanY + ": "
                    + relocated + " relocated, " + movedAway + " moved to another page");
        }

        if (relocated > 0) {
            mShortcutsAndWidgets.requestLayout();
            if (workspace.canResolveScreenId(this)) {
                workspace.updateItemLocationsInDatabase(this);
            } else {
                Log.w(TAG, "handleConflictingViews: screen id not ready, skipped DB update");
            }
        }

        // Every item of the page is shown again: nothing hides them while a custom element is added. The item being
        // dragged stays hidden: shown again, it stood on the grid as a picture of itself until the drop.
        int total = mShortcutsAndWidgets.getChildCount();
        for (int i = 0; i < total; i++) {
            View child = mShortcutsAndWidgets.getChildAt(i);
            if (workspace.isDragSource(child)) {
                Log.i(TAG, "handleConflictingViews: the dragged " + child.getTag() + " stays hidden");
                continue;
            }
            child.setVisibility(View.VISIBLE);
        }

        // Keep rendering order correct
        mShortcutsAndWidgets.invalidate();
    }
}

package com.android.launcher66;

import android.app.WallpaperManager;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;

public class ShortcutAndWidgetContainer extends ViewGroup {
    static final String TAG = "CellLayoutChildren";
    private int mCellHeight;
    private int mCellWidth;
    private int mCountX;
    private int mCountY;
    private int mHeightGap;
    private boolean mInvertIfRtl;
    private boolean mIsHotseatLayout;
    private final int[] mTmpCellXY;
    private final WallpaperManager mWallpaperManager;
    private int mWidthGap;
    private Context mContext;
    private final float widgetScaleFactor = ScreenScale.widgetScale();

    private boolean mRowPadding = true;

    void setRowPadding(boolean rowPadding) {
        mRowPadding = rowPadding;
    }

    /** The size of the icons of this page (IconFit); 0 leaves every icon at its standard size. */
    private int mFitIconPx;

    /** The size this page gives its icons, 0 for the standard one (a folder that follows the home screen asks it). */
    int fitIconPx() {
        return mFitIconPx;
    }

    /** The page's size for its icons, smaller than the standard one where a denser grid needs it (IconFit). */
    void setFitIconPx(int px) {
        if (px != mFitIconPx) {
            mFitIconPx = px;
            requestLayout();
        }
    }

    /** CellLayout is about to measure us. Do not schedule another pass over the whole window. */
    void setFitIconPxWhileMeasuring(int px) {
        if (px != mFitIconPx) {
            mFitIconPx = px;
            forceLayout();
        }
    }

    /** "Icon position" of the home screen (IconPlace), NONE for icons that fill their cells as they always did. */
    private int mIconPlace = IconPlace.NONE;
    /** The text size of the names under the icons, 0 without names; read only with a place chosen. */
    private int mNamePx;

    /** For a page of the home screen, before anything is put on it. Folders and the bars keep their cells. */
    void setIconPlace(int place, int namePx) {
        mIconPlace = place;
        mNamePx = namePx;
    }

    boolean placesIcons() {
        return mIconPlace != IconPlace.NONE;
    }

    /** The side of an icon on this page. */
    int iconPx() {
        return mFitIconPx > 0 ? mFitIconPx : Utilities.sIconTextureWidth;
    }

    /**
     * After every setup() from cells: the view of an icon or of a folder takes its place in the cell. While it is
     * animated to another cell it is not locked to the grid, and keeps the size and the place it was given.
     */
    private void placeIcon(CellLayout.LayoutParams lp, View child) {
        if (mIconPlace == IconPlace.NONE || !lp.isLockedToGrid
                || !(child instanceof BubbleTextView || child instanceof FolderIcon)) {
            return;
        }
        IconPlace.Box box = IconPlace.box(new IconPlace.Box(lp.x, lp.y, lp.width, lp.height), iconPx(), 0,
                mNamePx, mIconPlace);
        lp.x = box.x();
        lp.y = box.y();
        lp.width = box.width();
        lp.height = box.height();
    }

    /** Where the view of an icon in this cell lies in this container with a place chosen, null without one. */
    IconPlace.Box iconBox(int cellX, int cellY, int halfCell) {
        if (mIconPlace == IconPlace.NONE) {
            return null;
        }
        CellLayout.LayoutParams lp = new CellLayout.LayoutParams(cellX, cellY, 1, 1);
        lp.halfCell = halfCell;
        lp.rowPadding = mRowPadding;
        lp.setup(mCellWidth, mCellHeight, mWidthGap, mHeightGap, invertLayoutHorizontally(), mCountX);
        keepInGrid(lp);
        offsetToGrid(lp);
        return IconPlace.box(new IconPlace.Box(lp.x, lp.y, lp.width, lp.height), iconPx(), 0, mNamePx, mIconPlace);
    }

    /** Where the first cell lies in this container: beside a bar at the left, below one at the top (WorkspaceGrid). */
    private int mGridOffsetX;
    private int mGridOffsetY;

    int gridOffsetX() {
        return mGridOffsetX;
    }

    /**
     * The bars' strips at the left and at the top of the page. The container itself keeps the whole page,
     * because the launcher's own elements are placed in it by pixels; only the cells start further in.
     */
    void setGridOffset(int x, int y) {
        if (x != mGridOffsetX || y != mGridOffsetY) {
            mGridOffsetX = x;
            mGridOffsetY = y;
            requestLayout();
        }
    }

    /**
     * The same, from the page's own measure, just before it measures this container: the container is measured
     * again (its children's places are computed there), without asking the whole window for another pass.
     */
    void setGridOffsetWhileMeasuring(int x, int y) {
        if (x != mGridOffsetX || y != mGridOffsetY) {
            mGridOffsetX = x;
            mGridOffsetY = y;
            forceLayout();
        }
    }

    public ShortcutAndWidgetContainer(Context context) {
        super(context);
        mContext = context;
        this.mTmpCellXY = new int[2];
        this.mInvertIfRtl = false;
        this.mWallpaperManager = WallpaperManager.getInstance(context);
        setChildrenDrawingOrderEnabled(true);
    }

    /** The order the children are drawn and touched in, computed when asked for; null when it has to be (see getChildDrawingOrder). */
    private int[] mDrawOrder;

    /** The widgets came or went, or "Allow widgets to overlap" changed: the order is worked out again. */
    void invalidateDrawOrder() {
        mDrawOrder = null;
        invalidate();
    }

    @Override
    public void onViewAdded(View child) {
        super.onViewAdded(child);
        mDrawOrder = null;
    }

    @Override
    public void onViewRemoved(View child) {
        super.onViewRemoved(child);
        mDrawOrder = null;
    }

    /**
     * With "Allow widgets to overlap" the widgets are drawn over the icons and folders, and so take the touch first (a view's
     * touch is offered to the child drawn last); in each kind the order of adding is kept. Without it, the order is the
     * children's own.
     */
    @Override
    protected int getChildDrawingOrder(int childCount, int drawingPosition) {
        int[] order = mDrawOrder;
        if (order == null || order.length != childCount) {
            order = new int[childCount];
            boolean widgetsOnTop = FreeformWidgets.overlapOn(getContext());
            int next = 0;
            if (widgetsOnTop) {
                for (int i = 0; i < childCount; i++) {
                    if (!(getChildAt(i) instanceof LauncherAppWidgetHostView)) {
                        order[next++] = i;
                    }
                }
                for (int i = 0; i < childCount; i++) {
                    if (getChildAt(i) instanceof LauncherAppWidgetHostView) {
                        order[next++] = i;
                    }
                }
            } else {
                for (int i = 0; i < childCount; i++) {
                    order[i] = i;
                }
            }
            mDrawOrder = order;
        }
        return order[drawingPosition];
    }

    public void setCellDimensions(int cellWidth, int cellHeight, int widthGap, int heightGap, int countX, int countY) {
        this.mCellWidth = cellWidth;
        this.mCellHeight = cellHeight;
        this.mWidthGap = widthGap;
        this.mHeightGap = heightGap;
        this.mCountX = countX;
        this.mCountY = countY;
    }

    public View getChildAt(int x, int y) {
        int count = getChildCount();
        CellLayout parent = getParent() instanceof CellLayout ? (CellLayout) getParent() : null;
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (parent != null && !parent.takesCells(child)) {
                continue;   // the statistics window: what lies in the cell is the icon under it
            }
            CellLayout.LayoutParams lp = (CellLayout.LayoutParams) child.getLayoutParams();
            if (lp.cellX <= x && x < lp.cellX + lp.cellHSpan && lp.cellY <= y && y < lp.cellY + lp.cellVSpan) {
                return child;
            }
        }
        return null;
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int count = getChildCount();
        int widthSpecSize = View.MeasureSpec.getSize(widthMeasureSpec);
        int heightSpecSize = View.MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension(widthSpecSize, heightSpecSize);
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() != View.GONE) {
                measureChild(child);
            }
        }
    }

    /**
     * The pixels {x, y, width, height} that the cells {cellX, cellY} spanning spanX x spanY have in this container, as an item
     * in those cells is laid out (the area a freely placed widget is limited to, FreeformWidgets).
     */
    int[] cellAreaRect(int cellX, int cellY, int spanX, int spanY) {
        CellLayout.LayoutParams lp = new CellLayout.LayoutParams(cellX, cellY, spanX, spanY);
        lp.rowPadding = mRowPadding;
        lp.setup(this.mCellWidth, this.mCellHeight, this.mWidthGap, this.mHeightGap, invertLayoutHorizontally(), this.mCountX);
        keepInGrid(lp);
        offsetToGrid(lp);
        return new int[] {lp.x, lp.y, lp.width, lp.height};
    }

    /**
     * A widget placed freely is drawn in its frame, whatever its cells are (FreeformWidgets): laid out at the frame's size
     * divided by its scale and scaled back (FreeformLayout), as a widget in its cells.
     *
     * @return the layout, or null for a view that is not placed freely
     */
    private FreeformLayout applyFreeform(CellLayout parent, View child, CellLayout.LayoutParams lp) {
        int[] rect = parent == null ? null : parent.freeformRect(child);
        if (rect == null) {
            return null;
        }
        FreeformLayout layout = FreeformLayout.of(rect[0], rect[1], rect[2], rect[3], freeformScale(child));
        lp.x = layout.x;
        lp.y = layout.y;
        lp.width = layout.width;
        lp.height = layout.height;
        return layout;
    }

    /** The scale a freely placed widget is drawn with: a widget's, as in its cells; 1 for anything else. */
    float freeformScale(View child) {
        return LauncherAppWidgetHostView.isScaled(child) ? widgetScaleFactor : 1f;
    }

    public void setupLp(CellLayout.LayoutParams lp, View child) {
        CellLayout parent = (CellLayout) getParent();
        FreeformLayout free = applyFreeform(parent, child, lp);

        // applyFreeform already read the frame. Use that result for this operation only.
        if (parent != null && (free != null || parent.isUserWidget(child))) {
            // For user widgets, preserve the exact position and size
            int[] position = parent.getUserWidgetPosition(child);
            if (position != null) {
                lp.x = position[0];
                lp.y = position[1];
                lp.width = position[2];
                lp.height = position[3];
            }
            // Don't recalculate based on cells for user widgets
            return;
        }
        
        // Normal setup for other views
        if (LauncherAppWidgetHostView.isScaled(child)) {
            // Widgets have their own scale
            lp.rowPadding = mRowPadding;
            lp.setup(mCellWidth, mCellHeight, invertLayoutHorizontally(), mCountX, widgetScaleFactor, widgetScaleFactor);
        } else {
            lp.rowPadding = mRowPadding;
            lp.setup(this.mCellWidth, this.mCellHeight, this.mWidthGap, this.mHeightGap, invertLayoutHorizontally(), this.mCountX);
            keepInGrid(lp);
        }
        offsetToGrid(lp);
        placeIcon(lp, child);
    }

    /**
     * After setup() from cells, before the offset: the padding of the first rows draws an item lower, and one that
     * reaches the last row would reach past the grid by it (PageFit.heightInGrid()).
     */
    private void keepInGrid(CellLayout.LayoutParams lp) {
        if (!lp.isLockedToGrid || mCountY <= 0) {
            return;
        }
        int gridBottom = mCountY * mCellHeight + (mCountY - 1) * mHeightGap;
        lp.height = PageFit.heightInGrid(lp.y, lp.height, lp.rowPaddingApplied, gridBottom);
    }

    /** After every setup() from cells: setup() counts from the container's corner, the cells start beside the bars. */
    private void offsetToGrid(CellLayout.LayoutParams lp) {
        if (lp.isLockedToGrid) {
            lp.x += mGridOffsetX;
            lp.y += mGridOffsetY;
        }
    }

    public void setInvertIfRtl(boolean invert) {
        this.mInvertIfRtl = invert;
    }

    public void setIsHotseat(boolean isHotseat) {
        this.mIsHotseatLayout = isHotseat;
    }

    int getCellContentWidth() {
        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
        return Math.min(getMeasuredHeight(), this.mIsHotseatLayout ? grid.hotseatCellWidthPx : grid.cellWidthPx);
    }

    int getCellContentHeight() {
        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
        return Math.min(getMeasuredHeight(), this.mIsHotseatLayout ? grid.hotseatCellHeightPx : grid.cellHeightPx);
    }

    private boolean invertLayoutHorizontally() {
        return this.mInvertIfRtl && isLayoutRtl();
    }

    public boolean isLayoutRtl() {
        return getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    }

    public void measureChild(View child) {
        CellLayout.LayoutParams lp = (CellLayout.LayoutParams) child.getLayoutParams();
        CellLayout parent = (CellLayout) getParent();
        FreeformLayout free = applyFreeform(parent, child, lp);

        // Check if this is a user widget (or one placed freely) - preserve exact sizing
        if (parent != null && (free != null || parent.isUserWidget(child))) {
            // Use the exact width and height already set
            int childWidthMeasureSpec = MeasureSpec.makeMeasureSpec(lp.width, MeasureSpec.EXACTLY);
            int childheightMeasureSpec = MeasureSpec.makeMeasureSpec(lp.height, MeasureSpec.EXACTLY);
            child.measure(childWidthMeasureSpec, childheightMeasureSpec);
            return;
        }
        
        // Normal measurement for other views
        if (!lp.isFullscreen) {
            if (LauncherAppWidgetHostView.isScaled(child)) {
                // Widgets have their own scale
                lp.rowPadding = mRowPadding;
                lp.setup(mCellWidth, mCellHeight, invertLayoutHorizontally(), mCountX, widgetScaleFactor, widgetScaleFactor);
                offsetToGrid(lp);
            } else {
                LauncherAppState app = LauncherAppState.getInstance();
                DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
                lp.rowPadding = mRowPadding;
                lp.setup(mCellWidth, mCellHeight, this.mWidthGap, this.mHeightGap, invertLayoutHorizontally(), this.mCountX);
                keepInGrid(lp);
                offsetToGrid(lp);
                placeIcon(lp, child);
                // The icon in the size its page has for it, before the child is measured (IconFit)
                if (!mIsHotseatLayout) {
                    if (child instanceof BubbleTextView) {
                        ((BubbleTextView) child).setFitIconPx(mFitIconPx);
                    } else if (child instanceof FolderIcon) {
                        ((FolderIcon) child).setFitIconPx(mFitIconPx, Utilities.sIconTextureWidth);
                    }
                }
                if (getParent() instanceof FolderContent folder && folder.itemGap() > 0) {
                    int gap = folder.itemGap();
                    child.setPadding(gap / 2, 0, gap - gap / 2, 0);
                } else if (!(child instanceof PagedViewIcon) || ((PagedViewIcon) child).usesFolderStyle()) {
                    int cHeight = Math.min(getMeasuredHeight(),
                            mIsHotseatLayout ? grid.hotseatCellHeightPx : grid.cellHeightPx);
                    int cellPaddingY = placesIcons() ? 0 : (int) Math.max(0.0f, (lp.height - cHeight) / 2.0f);
                    int cellPaddingX = (int) (grid.edgeMarginPx / 2.0f);
                    child.setPadding(cellPaddingX, cellPaddingY, cellPaddingX, 0);
                }
            }
        } else {
            lp.x = 0;
            lp.y = 0;
            lp.width = getMeasuredWidth();
            lp.height = getMeasuredHeight();
        }
        int childWidthMeasureSpec = MeasureSpec.makeMeasureSpec(lp.width, MeasureSpec.EXACTLY);
        int childheightMeasureSpec = MeasureSpec.makeMeasureSpec(lp.height, MeasureSpec.EXACTLY);
        child.measure(childWidthMeasureSpec, childheightMeasureSpec);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            final View child = getChildAt(i);
            if (child.getVisibility() != GONE) {
                CellLayout.LayoutParams lp = (CellLayout.LayoutParams) child.getLayoutParams();

                CellLayout parent = (CellLayout) getParent();
                FreeformLayout free = applyFreeform(parent, child, lp);
                if (free != null && child instanceof LauncherAppWidgetHostView) {
                    // Drawn in its frame: the scale and the translation of its layout, never those of its cells
                    LauncherAppWidgetHostView widget = (LauncherAppWidgetHostView) child;
                    widget.setScaleToFit(free.scale);
                    widget.setTranslationForCentering(free.translationX, free.translationY);
                }
                if (parent != null && (free != null || parent.isUserWidget(child))) {
                    // Use the exact stored position
                    int childLeft = lp.x;
                    int childTop = lp.y;
                    child.layout(childLeft, childTop, childLeft + lp.width, childTop + lp.height);
                    continue;
                }

                if (LauncherAppWidgetHostView.isScaled(child)) {
                    LauncherAppWidgetHostView lahv = (LauncherAppWidgetHostView) child;

                    // Scale and center the widget to fit within its cells: scaled about its
                    // centre, then moved back so it starts at the top left of its cells.
                    float scaleX = widgetScaleFactor;
                    float scaleY = widgetScaleFactor;

                    lahv.setScaleToFit(Math.min(scaleX, scaleY));
                    lahv.setTranslationForCentering(-(lp.width - (lp.width * scaleX)) / 2.0f,
                            -(lp.height - (lp.height * scaleY)) / 2.0f);
                }

                int childLeft = lp.x;
                int childTop = lp.y;
                child.layout(childLeft, childTop, childLeft + lp.width, childTop + lp.height);

                if (lp.dropped) {
                    lp.dropped = false;

                    final int[] cellXY = mTmpCellXY;
                    getLocationOnScreen(cellXY);
                    mWallpaperManager.sendWallpaperCommand(getWindowToken(),
                            WallpaperManager.COMMAND_DROP,
                            cellXY[0] + childLeft + lp.width / 2,
                            cellXY[1] + childTop + lp.height / 2, 0, null);
                }
            }
        }
    }

    @Override
    public boolean shouldDelayChildPressedState() {
        return false;
    }

    @Override
    public void requestChildFocus(View child, View focused) {
        super.requestChildFocus(child, focused);
        if (child != null) {
            Rect r = new Rect();
            child.getDrawingRect(r);
            requestRectangleOnScreen(r);
        }
    }

    @Override
    public void cancelLongPress() {
        super.cancelLongPress();
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            child.cancelLongPress();
        }
    }

    @Override
    protected void setChildrenDrawingCacheEnabled(boolean enabled) {
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            View view = getChildAt(i);
            view.setDrawingCacheEnabled(enabled);
            if (!view.isHardwareAccelerated() && enabled) {
                view.buildDrawingCache(true);
            }
        }
    }

    @Override
    protected void setChildrenDrawnWithCacheEnabled(boolean enabled) {
        super.setChildrenDrawnWithCacheEnabled(enabled);
    }
}

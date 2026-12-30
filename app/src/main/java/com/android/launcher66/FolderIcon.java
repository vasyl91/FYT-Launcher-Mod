package com.android.launcher66;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.animation.ValueAnimator.AnimatorUpdateListener;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.android.launcher66.DropTarget.DragObject;
import com.android.launcher66.FolderInfo.FolderListener;

import java.util.ArrayList;

/**
 * An icon that can appear on in the workspace representing an {@link UserFolder}.
 */
public class FolderIcon extends LinearLayout implements FolderListener {
    private Launcher mLauncher;
    private Folder mFolder;
    private Drawable[] mClosedPreview;
    private FolderInfo mInfo;
    private static boolean sStaticValuesDirty = true;

    private CheckLongPressHelper mLongPressHelper;

    // The number of icons to display in the
    private static final int NUM_ITEMS_IN_PREVIEW = 3;
    private static final int CONSUMPTION_ANIMATION_DURATION = 100;
    private static final int DROP_IN_ANIMATION_DURATION = 400;
    private static final int INITIAL_ITEM_ANIMATION_DURATION = 350;
    private static final int FINAL_ITEM_ANIMATION_DURATION = 200;

    // The degree to which the inner ring grows when accepting drop
    private static final float INNER_RING_GROWTH_FACTOR = 0.15f;

    // The degree to which the outer ring is scaled in its natural state
    private static final float OUTER_RING_GROWTH_FACTOR = 0.3f;

    // The amount of vertical spread between items in the stack [0...1]
    private static final float PERSPECTIVE_SHIFT_FACTOR = 0.24f;

    // Flag as to whether or not to draw an outer ring. Currently none is designed.
    public static final boolean HAS_OUTER_RING = true;

    // The degree to which the item in the back of the stack is scaled [0...1]
    // (0 means it's not scaled at all, 1 means it's scaled to nothing)
    private static final float PERSPECTIVE_SCALE_FACTOR = 0.35f;

    public static Drawable sSharedFolderLeaveBehind = null;

    /** The shape of the folder and the layout of the little icons ("Folders"). */
    private FolderLook mLook = FolderLook.USUAL;
    private ImageView mPreviewBackground;
    private BubbleTextView mFolderName;

    FolderRingAnimator mFolderRingAnimator = null;

    // These variables are all associated with the drawing of the preview; they are stored
    // as member variables for shared usage and to avoid computation on each frame
    private int mPreviewIconSize;
    private float mBaselineIconScale;
    private int mBaselineIconSize;
    private int mAvailableSpaceInPreview;
    private int mTotalWidth = -1;
    private int mPreviewOffsetX;
    private int mPreviewOffsetY;
    private float mMaxPerspectiveShift;
    boolean mAnimating = false;

    private PreviewItemDrawingParams mParams = new PreviewItemDrawingParams();
    private PreviewItemDrawingParams mAnimParams = new PreviewItemDrawingParams();
    private ArrayList<ShortcutInfo> mHiddenItems = new ArrayList<ShortcutInfo>();

    public FolderIcon(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public FolderIcon(Context context) {
        super(context);
        init();
    }

    private void init() {
        mLongPressHelper = new CheckLongPressHelper(this);
    }

    public boolean isDropEnabled() {
        final ViewGroup cellLayoutChildren = (ViewGroup) getParent();
        final ViewGroup cellLayout = (ViewGroup) cellLayoutChildren.getParent();
        final Workspace workspace = (Workspace) cellLayout.getParent();
        return !workspace.isSmall();
    }

    static FolderIcon fromXml(int resId, Launcher launcher, ViewGroup group,
            FolderInfo folderInfo, IconCache iconCache) {
        @SuppressWarnings("all") // suppress dead code warning
        final boolean error = INITIAL_ITEM_ANIMATION_DURATION >= DROP_IN_ANIMATION_DURATION;
        if (error) {
            throw new IllegalStateException("DROP_IN_ANIMATION_DURATION must be greater than " +
                    "INITIAL_ITEM_ANIMATION_DURATION, as sequencing of adding first two items " +
                    "is dependent on this");
        }

        FolderIcon icon = (FolderIcon) LayoutInflater.from(launcher).inflate(resId, group, false);
        if (BuildConfig.DEBUG && launcher.startupLayout != null
                && launcher.startupLayout.source == StartupTiming.Layout.FOLDER) {
            launcher.startupLayout.viewInflated();
        }
        icon.setClipToPadding(false);
        icon.mFolderName = (BubbleTextView) icon.findViewById(R.id.folder_icon_name);
        android.content.SharedPreferences prefs = HomePrefs.of(launcher);
        icon.mLook = FolderLook.of(prefs);
        FolderLook.applyToName(icon.mFolderName, prefs);
        icon.mFolderName.setText(folderInfo.title);
        icon.mPreviewBackground = (ImageView) icon.findViewById(R.id.preview_background);
        if (icon.mLook.shaped()) {
            icon.mPreviewBackground.setScaleType(ImageView.ScaleType.FIT_XY);
            icon.mPreviewBackground.setImageDrawable(icon.mLook.body(launcher));
        }
        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
        // Offset the preview background to center this view accordingly
        LinearLayout.LayoutParams lp =
                (LinearLayout.LayoutParams) icon.mPreviewBackground.getLayoutParams();
        lp.topMargin = grid.folderBackgroundOffset;
        lp.width = Launcher.workspaceIconAndFolderSize;
        lp.height = Launcher.workspaceIconAndFolderSize;

        icon.setTag(folderInfo);
        icon.setOnClickListener(launcher);
        icon.mInfo = folderInfo;
        icon.mLauncher = launcher;
        icon.setContentDescription(String.format(launcher.getString(R.string.folder_name_format),
                folderInfo.title));
        // Creation animations add the first two children to an empty folder.
        // A populated, closed folder needs only the pictures its layout shows.
        if (folderInfo.contents.isEmpty() || folderInfo.opened) {
            icon.getFolder();
        } else {
            icon.buildClosedPreview();
            folderInfo.prepareForEdit = icon::getFolder;
        }

        icon.mFolderRingAnimator = new FolderRingAnimator(launcher, icon);
        folderInfo.addListener(icon);

        return icon;
    }

    @Override
    protected Parcelable onSaveInstanceState() {
        sStaticValuesDirty = true;
        return super.onSaveInstanceState();
    }

    public static class FolderRingAnimator {
        public int mCellX;
        public int mCellY;
        private CellLayout mCellLayout;
        public float mOuterRingSize;
        public float mInnerRingSize;
        public FolderIcon mFolderIcon = null;
        public static Drawable sSharedOuterRingDrawable = null;
        public static Drawable sSharedInnerRingDrawable = null;
        public static int sPreviewSize = -1;
        public static int sPreviewPadding = -1;

        private ValueAnimator mAcceptAnimator;
        private ValueAnimator mNeutralAnimator;
        private final Context mContext;
        private final FolderLook mLook;
        /** The rings in the shape of the folders ("Folders"); not made while they have the usual one. */
        private Drawable mOuterShape;
        private Drawable mInnerShape;

        Drawable outerRing() {
            if (!mLook.shaped()) return sSharedOuterRingDrawable;
            if (mOuterShape == null) mOuterShape = mLook.body(mContext, mContext.getColor(R.color.folder_shape_outer_ring));
            return mOuterShape;
        }

        Drawable innerRing() {
            if (!mLook.shaped()) return sSharedInnerRingDrawable;
            if (mInnerShape == null) mInnerShape = mLook.body(mContext, mContext.getColor(R.color.folder_shape_inner_ring));
            return mInnerShape;
        }

        public FolderRingAnimator(Launcher launcher, FolderIcon folderIcon) {
            mFolderIcon = folderIcon;
            mContext = launcher;
            mLook = folderIcon != null ? folderIcon.mLook : FolderLook.of(HomePrefs.of(launcher));
            Resources res = launcher.getResources();
            // Each time: the icon size goes with the orientation.
            sPreviewSize = ringBaseSize();

            // We need to reload the static values when configuration changes in case they are
            // different in another configuration
            if (sStaticValuesDirty) {
                if (Looper.myLooper() != Looper.getMainLooper()) {
                    throw new RuntimeException("FolderRingAnimator loading drawables on non-UI thread "
                            + Thread.currentThread());
                }

                sPreviewPadding = res.getDimensionPixelSize(R.dimen.folder_preview_padding);
                sSharedOuterRingDrawable = ContextCompat.getDrawable(LauncherApplication.sApp, R.drawable.portal_ring_outer_holo);
                sSharedInnerRingDrawable = ContextCompat.getDrawable(LauncherApplication.sApp, R.drawable.portal_ring_inner_nolip_holo);
                sSharedFolderLeaveBehind = ContextCompat.getDrawable(LauncherApplication.sApp, R.drawable.portal_ring_rest);
                sStaticValuesDirty = false;
            }
        }

        /**
         * The rings' size at rest: the icon as drawn (Launcher.workspaceIconAndFolderSize, the
         * pixels a folder's preview has too) and the folder background's margin on each side,
         * as AOSP's folderIconSizePx. That one is the icon's pixels taken as dp, which made the
         * ring the density times too large and its centre too low (CellLayout centres it by
         * half of this). The rings themselves are RING_SCALE of it.
         */
        static int ringBaseSize() {
            DeviceProfile grid = LauncherAppState.getInstance().getDynamicGrid().getDeviceProfile();
            if (Launcher.workspaceIconAndFolderSize <= 0) return grid.folderIconSizePx;
            return Launcher.workspaceIconAndFolderSize - 2 * grid.folderBackgroundOffset;
        }

        /** A tenth larger than the icon and its margin, so the ring shows round the icon. */
        private static final float RING_SCALE = 1.1f;

        public void animateToAcceptState() {
            if (mNeutralAnimator != null) {
                mNeutralAnimator.cancel();
            }
            mAcceptAnimator = LauncherAnimUtils.ofFloat(mCellLayout, 0f, 1f);
            mAcceptAnimator.setDuration(CONSUMPTION_ANIMATION_DURATION);

            final int previewSize = Math.round(sPreviewSize * RING_SCALE);
            mAcceptAnimator.addUpdateListener(new AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator animation) {
                    final float percent = (Float) animation.getAnimatedValue();
                    mOuterRingSize = (1 + percent * OUTER_RING_GROWTH_FACTOR) * previewSize;
                    mInnerRingSize = (1 + percent * INNER_RING_GROWTH_FACTOR) * previewSize;
                    if (mCellLayout != null) {
                        mCellLayout.invalidate();
                    }
                }
            });
            mAcceptAnimator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationStart(Animator animation) {
                    if (mFolderIcon != null) {
                        mFolderIcon.mPreviewBackground.setVisibility(INVISIBLE);
                    }
                }
            });
            mAcceptAnimator.start();
        }

        public void animateToNaturalState() {
            if (mAcceptAnimator != null) {
                mAcceptAnimator.cancel();
            }
            mNeutralAnimator = LauncherAnimUtils.ofFloat(mCellLayout, 0f, 1f);
            mNeutralAnimator.setDuration(CONSUMPTION_ANIMATION_DURATION);

            final int previewSize = Math.round(sPreviewSize * RING_SCALE);
            mNeutralAnimator.addUpdateListener(new AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator animation) {
                    final float percent = (Float) animation.getAnimatedValue();
                    mOuterRingSize = (1 + (1 - percent) * OUTER_RING_GROWTH_FACTOR) * previewSize;
                    mInnerRingSize = (1 + (1 - percent) * INNER_RING_GROWTH_FACTOR) * previewSize;
                    if (mCellLayout != null) {
                        mCellLayout.invalidate();
                    }
                }
            });
            mNeutralAnimator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    if (mCellLayout != null) {
                        mCellLayout.hideFolderAccept(FolderRingAnimator.this);
                    }
                    if (mFolderIcon != null) {
                        mFolderIcon.mPreviewBackground.setVisibility(VISIBLE);
                    }
                }
            });
            mNeutralAnimator.start();
        }

        // Location is expressed in window coordinates
        public void getCell(int[] loc) {
            loc[0] = mCellX;
            loc[1] = mCellY;
        }

        // Location is expressed in window coordinates
        public void setCell(int x, int y) {
            mCellX = x;
            mCellY = y;
        }

        public void setCellLayout(CellLayout layout) {
            mCellLayout = layout;
        }

        public float getOuterRingSize() {
            return mOuterRingSize;
        }

        public float getInnerRingSize() {
            return mInnerRingSize;
        }
    }

    private void buildClosedPreview() {
        long startedAt = StartupTiming.begin("Home.folderPreview");
        long cpu = StartupTiming.cpuMillis();
        try {
            ArrayList<ShortcutInfo> ordered = new ArrayList<>(mInfo.contents);
            ordered.sort(java.util.Comparator.comparingInt((ShortcutInfo i) -> i.cellY)
                    .thenComparingInt(i -> i.cellX));
            mClosedPreview = new Drawable[mLook.layout.shown(ordered.size())];
            for (int i = 0; i < mClosedPreview.length; i++) {
                ShortcutInfo item = ordered.get(i);
                Drawable icon = ShortcutEditor.drawable(getContext(), item,
                        Utilities.createIconDrawable(item.cachedIcon()));
                mClosedPreview[i] = icon;
                icon.setCallback(this);
            }
        } finally {
            long previewCpu = StartupTiming.end("Home.folderPreview", startedAt, cpu);
            if (BuildConfig.DEBUG && mLauncher.startupLayout != null
                    && mLauncher.startupLayout.source == StartupTiming.Layout.FOLDER && mClosedPreview != null) {
                mLauncher.startupLayout.closedPreview(mClosedPreview.length, previewCpu);
            }
        }
    }

    @Override public void invalidateDrawable(Drawable who) {
        if (mClosedPreview != null) {
            for (Drawable d : mClosedPreview) {
                if (d == who) {
                    invalidate();
                    return;
                }
            }
        }
        super.invalidateDrawable(who);
    }

    boolean hasBoundContent() {
        return mFolder != null;
    }

    Folder getFolder() {
        if (mFolder == null && mInfo != null) {
            long startedAt = StartupTiming.begin("Home.folderContent");
            try {
                Folder folder = Folder.fromXml(mLauncher);
                folder.setDragController(mLauncher.getDragController());
                folder.setFolderIcon(this);
                mInfo.prepareForEdit = null;
                folder.bind(mInfo);
                mFolder = folder;
                if (mClosedPreview != null) {
                    for (Drawable d : mClosedPreview) d.setCallback(null);
                    mClosedPreview = null;
                    mParams.drawable = null;
                    invalidate();
                }
            } finally {
                StartupTiming.end("Home.folderContent", startedAt);
            }
        }
        return mFolder;
    }

    FolderInfo getFolderInfo() {
        return mInfo;
    }

    private boolean willAcceptItem(ItemInfo item) {
        final int itemType = item.itemType;
        return ((itemType == LauncherSettings.Favorites.ITEM_TYPE_APPLICATION ||
                itemType == LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT) &&
                item != mInfo && !mInfo.opened && !getFolder().isFull());
    }

    public boolean acceptDrop(Object dragInfo) {
        final ItemInfo item = (ItemInfo) dragInfo;
        return willAcceptItem(item) && !mFolder.isDestroyed();
    }

    public void addItem(ShortcutInfo item) {
        mInfo.add(item);
    }

    public void onDragEnter(Object dragInfo) {
        if (!acceptDrop(dragInfo)) return;
        CellLayout.LayoutParams lp = (CellLayout.LayoutParams) getLayoutParams();
        CellLayout layout = (CellLayout) getParent().getParent();
        mFolderRingAnimator.setCell(lp.cellX, lp.cellY);
        mFolderRingAnimator.setCellLayout(layout);
        mFolderRingAnimator.animateToAcceptState();
        layout.showFolderAccept(mFolderRingAnimator);
    }

    public void onDragOver(Object dragInfo) {
    }

    public void performCreateAnimation(final ShortcutInfo destInfo, final View destView,
            final ShortcutInfo srcInfo, final DragView srcView, Rect dstRect,
            float scaleRelativeToDragLayer, Runnable postAnimationRunnable) {

        // These correspond two the drawable and view that the icon was dropped _onto_
        Drawable animateDrawable = ((TextView) destView).getCompoundDrawables()[1];
        computePreviewDrawingParams(animateDrawable, destView.getMeasuredWidth());

        // This will animate the first item from it's position as an icon into its
        // position as the first item in the preview
        animateFirstItem(animateDrawable, INITIAL_ITEM_ANIMATION_DURATION, false, null);
        addItem(destInfo);

        // This will animate the dragView (srcView) into the new folder
        onDrop(srcInfo, srcView, dstRect, scaleRelativeToDragLayer, 1, postAnimationRunnable, null);
    }

    public void performDestroyAnimation(final View finalView, Runnable onCompleteRunnable) {
        Drawable animateDrawable = ((TextView) finalView).getCompoundDrawables()[1];
        computePreviewDrawingParams(animateDrawable, finalView.getMeasuredWidth());

        // This will animate the first item from it's position as an icon into its
        // position as the first item in the preview
        animateFirstItem(animateDrawable, FINAL_ITEM_ANIMATION_DURATION, true,
                onCompleteRunnable);
    }

    public void onDragExit(Object dragInfo) {
        onDragExit();
    }

    public void onDragExit() {
        mFolderRingAnimator.animateToNaturalState();
    }

    private void onDrop(final ShortcutInfo item, DragView animateView, Rect finalRect,
            float scaleRelativeToDragLayer, int index, Runnable postAnimationRunnable,
            DragObject d) {
        item.cellX = -1;
        item.cellY = -1;

        // Typically, the animateView corresponds to the DragView; however, if this is being done
        // after a configuration activity (ie. for a Shortcut being dragged from AllApps) we
        // will not have a view to animate
        if (animateView != null) {
            DragLayer dragLayer = mLauncher.getDragLayer();
            Rect from = new Rect();
            dragLayer.getViewRectRelativeToSelf(animateView, from);
            Rect to = finalRect;
            if (to == null) {
                to = new Rect();
                Workspace workspace = mLauncher.getWorkspace();
                // Set cellLayout and this to it's final state to compute final animation locations
                workspace.setFinalTransitionTransform((CellLayout) getParent().getParent());
                float scaleX = getScaleX();
                float scaleY = getScaleY();
                setScaleX(1.0f);
                setScaleY(1.0f);
                scaleRelativeToDragLayer = dragLayer.getDescendantRectRelativeToSelf(this, to);
                // Finished computing final animation locations, restore current state
                setScaleX(scaleX);
                setScaleY(scaleY);
                workspace.resetTransitionTransform((CellLayout) getParent().getParent());
            }

            int[] center = new int[2];
            float scale = getLocalCenterForIndex(index, center);
            center[0] = (int) Math.round(scaleRelativeToDragLayer * center[0]);
            center[1] = (int) Math.round(scaleRelativeToDragLayer * center[1]);

            to.offset(center[0] - animateView.getMeasuredWidth() / 2,
                      center[1] - animateView.getMeasuredHeight() / 2);

            float finalAlpha = index < mLook.layout.count ? 0.5f : 0f;

            float finalScale = scale * scaleRelativeToDragLayer;
            dragLayer.animateView(animateView, from, to, finalAlpha,
                    1, 1, finalScale, finalScale, DROP_IN_ANIMATION_DURATION,
                    new DecelerateInterpolator(2), new AccelerateInterpolator(2),
                    postAnimationRunnable, DragLayer.ANIMATION_END_DISAPPEAR, null);
            addItem(item);
            mHiddenItems.add(item);
            mFolder.hideItem(item);
            postDelayed(new Runnable() {
                public void run() {
                    mHiddenItems.remove(item);
                    mFolder.showItem(item);
                    invalidate();
                }
            }, DROP_IN_ANIMATION_DURATION);
        } else {
            addItem(item);
        }
    }

    public void onDrop(DragObject d) {
        ShortcutInfo item;
        if (d.dragInfo instanceof AppInfo) {
            // Came from all apps -- make a copy
            item = ((AppInfo) d.dragInfo).makeShortcut();
        } else {
            item = (ShortcutInfo) d.dragInfo;
        }
        getFolder().notifyDrop();
        onDrop(item, d.dragView, null, 1.0f, mInfo.contents.size(), d.postAnimationRunnable, d);
    }

    /** The size the page gave its icons (IconFit); 0 for the standard size. */
    private int mFitIconPx;

    /**
     * The page's size for its icons (IconFit): the folder's picture is made smaller by the same share as
     * the icons beside it, never larger than its standard size.
     *
     * @param px         the size of an icon on this page, 0 for the standard one
     * @param standardPx the standard size of an icon
     */
    void setFitIconPx(int px, int standardPx) {
        if (px == mFitIconPx || mPreviewBackground == null) {
            return;
        }
        mFitIconPx = px;
        int full = Launcher.workspaceIconAndFolderSize;
        int size = px > 0 && standardPx > 0 ? Math.min(full, Math.round(full * (float) px / standardPx)) : full;
        ViewGroup.LayoutParams lp = mPreviewBackground.getLayoutParams();
        if (size > 0 && (lp.width != size || lp.height != size)) {
            lp.width = size;
            lp.height = size;
            mPreviewBackground.setLayoutParams(lp);
            // The little icons inside are placed from the picture's size: worked out again at the next draw
            mTotalWidth = -1;
            invalidate();
        }
    }

    private void computePreviewDrawingParams(Drawable icon, int totalSize) {
        // Themed layers and the placeholder used while a pack loads can have no intrinsic size.
        int drawableSize = Math.max(1, icon.getBounds().width());
        if (mPreviewIconSize != drawableSize || mTotalWidth != totalSize) {
            LauncherAppState app = LauncherAppState.getInstance();
            DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();

            mPreviewIconSize = drawableSize;
            mTotalWidth = totalSize;

            final int previewSize = mPreviewBackground.getLayoutParams().height;
            final int previewPadding = FolderRingAnimator.sPreviewPadding;

            mAvailableSpaceInPreview = (previewSize - 2 * previewPadding);
            // cos(45) = 0.707  + ~= 0.1) = 0.8f
            int adjustedAvailableSpace = (int) ((mAvailableSpaceInPreview / 2) * (1 + 0.8f));

            int unscaledHeight = (int) (mPreviewIconSize * (1 + PERSPECTIVE_SHIFT_FACTOR));
            mBaselineIconScale = (1.0f * adjustedAvailableSpace / unscaledHeight);

            mBaselineIconSize = (int) (mPreviewIconSize * mBaselineIconScale);
            mMaxPerspectiveShift = mBaselineIconSize * PERSPECTIVE_SHIFT_FACTOR;

            mPreviewOffsetX = (mTotalWidth - mAvailableSpaceInPreview) / 2;
            mPreviewOffsetY = previewPadding + grid.folderBackgroundOffset;
        }
    }

    class PreviewItemDrawingParams {
        float transX;
        float transY;
        float scale;
        Drawable drawable;
    }

    private float getLocalCenterForIndex(int index, int[] center) {
        mParams = mLook.usual() ? computePreviewItemDrawingParams(Math.min(NUM_ITEMS_IN_PREVIEW, index), mParams)
                : previewItem(Math.min(mLook.layout.count - 1, index), Math.max(2, index + 1), mParams);

        mParams.transX += mPreviewOffsetX;
        mParams.transY += mPreviewOffsetY;
        float offsetX = mParams.transX + (mParams.scale * mPreviewIconSize) / 2;
        float offsetY = mParams.transY + (mParams.scale * mPreviewIconSize) / 2;

        center[0] = (int) Math.round(offsetX);
        center[1] = (int) Math.round(offsetY);
        return mParams.scale;
    }

    /**
     * Where the picture of an app lies in the closed folder.
     *
     * @param index its place among the apps, in reading order
     * @param apps  how many apps the folder shows or will show: a ring is divided by it
     */
    private PreviewItemDrawingParams previewItem(int index, int apps, PreviewItemDrawingParams params) {
        if (mLook.usual()) return computePreviewItemDrawingParams(index, params);
        FolderPreviewLayout.Place place = mLook.places(apps)[index];
        float view = mPreviewBackground.getLayoutParams().height;
        float edge = view * FolderLook.INSET, body = view - 2 * edge;
        float size = place.size() * body;
        if (params == null) params = new PreviewItemDrawingParams();
        // mPreviewOffsetX and mPreviewOffsetY already count the padding of the usual picture
        params.transX = edge + place.x() * body - size / 2 - FolderRingAnimator.sPreviewPadding;
        params.transY = edge + place.y() * body - size / 2 - FolderRingAnimator.sPreviewPadding + getPaddingTop();
        params.scale = size / mPreviewIconSize;
        return params;
    }

    private PreviewItemDrawingParams computePreviewItemDrawingParams(int index,
            PreviewItemDrawingParams params) {
        index = NUM_ITEMS_IN_PREVIEW - index - 1;
        float r = (index * 1.0f) / (NUM_ITEMS_IN_PREVIEW - 1);
        float scale = (1 - PERSPECTIVE_SCALE_FACTOR * (1 - r));

        float offset = (1 - r) * mMaxPerspectiveShift;
        float scaledSize = scale * mBaselineIconSize;
        float scaleOffsetCorrection = (1 - scale) * mBaselineIconSize;

        // We want to imagine our coordinates from the bottom left, growing up and to the
        // right. This is natural for the x-axis, but for the y-axis, we have to invert things.
        float transY = mAvailableSpaceInPreview - (offset + scaledSize + scaleOffsetCorrection) + getPaddingTop();
        float transX = offset + scaleOffsetCorrection;
        float totalScale = mBaselineIconScale * scale;
        if (params == null) params = new PreviewItemDrawingParams();
        params.transX = transX;
        params.transY = transY;
        params.scale = totalScale;
        return params;
    }

    private void drawPreviewItem(Canvas canvas, PreviewItemDrawingParams params) {
        Drawable d = params.drawable;
        if (d == null || d.getBounds().isEmpty()) return;
        // The open folder owns this drawable, including its Home icon mask and Material tint.
        // Transform the canvas so even nested layers retain their filters and original bounds.
        Rect bounds = d.getBounds();
        float size = params.scale * mPreviewIconSize;
        int save = canvas.save();
        canvas.translate(params.transX + mPreviewOffsetX, params.transY + mPreviewOffsetY);
        canvas.scale(size / bounds.width(), size / bounds.height());
        canvas.translate(-bounds.left, -bounds.top);
        d.draw(canvas);
        canvas.restoreToCount(save);
    }

    // ---- the notification badge (H1): the sum of the numbers of the apps in the folder

    private BadgeDrawable mBadge;
    private final BadgeViews.Host mBadgeHost = new BadgeViews.Host() {
        @Override
        public boolean showsPackage(java.util.Set<String> packages) {
            if (mInfo != null) {
                for (ShortcutInfo item : mInfo.contents) {
                    String pkg = BadgeViews.packageOf(item.getIntent());
                    if (pkg != null && packages.contains(pkg)) {
                        return true;
                    }
                }
            }
            return false;
        }

        @Override
        public void refreshBadge() {
            invalidate();
        }
    };

    /** The numbers of the apps in the folder, each app counted once. */
    private int badgeCount(BadgeModel model) {
        if (mInfo == null) {
            return 0;
        }
        java.util.Set<String> seen = new java.util.HashSet<>();
        int sum = 0;
        for (ShortcutInfo item : mInfo.contents) {
            String pkg = BadgeViews.packageOf(item.getIntent());
            if (pkg != null && seen.add(pkg)) {
                sum += model.count(pkg);
            }
        }
        return sum;
    }

    void getPreviewBounds(Rect bounds) {
        mPreviewBackground.getHitRect(bounds);
    }

    void drawDragPreview(Canvas canvas) {
        int visibility = mFolderName.getVisibility();
        mFolderName.setVisibility(INVISIBLE);
        try {
            super.draw(canvas);
        } finally {
            mFolderName.setVisibility(visibility);
        }
    }

    @Override
    public void draw(Canvas canvas) {
        super.draw(canvas);
        BadgeModel model = BadgeModel.get();
        int count = badgeCount(model);
        if (count <= 0 || mPreviewBackground == null) {
            return;
        }
        if (mBadge == null) {
            mBadge = new BadgeDrawable(getContext());
        }
        BadgeStyle style = model.style(getContext());

        int left = mPreviewBackground.getLeft();
        int top = mPreviewBackground.getTop();
        int right = mPreviewBackground.getRight();
        int bottom = mPreviewBackground.getBottom();
        mBadge.setBounds(left, top, right, bottom);
        mBadge.setVisible(null);
        mBadge.setSizeScale(1f);

        // The room is the icons' own, so that the offset acts the same on a folder and on the icons beside it:
        // above the picture as far as their room goes (at the share chosen now, as BubbleTextView), and sideways
        // as wide as a cell (the folder's view is wider than a cell).
        int overhang = (int) Math.ceil(BadgeGeometry.maxOutside(bottom - top, style.outsideShare));
        float halfCell = cellWidth() / 2f;
        float centerX = (left + right) / 2f;
        mBadge.setRoom(centerX - halfCell, top - overhang, centerX + halfCell, getScrollY() + getHeight());
        mBadge.set(count, style, BadgePlace.HOME, BadgeModel.iconTextColor(getContext()));
        mBadge.draw(canvas);
    }

    /** The width of a cell of the page the folder is on; its own width when it is not on one. */
    private int cellWidth() {
        ViewParent children = getParent();
        ViewParent layout = children == null ? null : children.getParent();
        if (layout instanceof CellLayout) {
            int w = ((CellLayout) layout).getCellWidth();
            if (w > 0) {
                return w;
            }
        }
        return getWidth();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        BadgeViews.register(mBadgeHost);
        ViewParent p = getParent();
        if (p instanceof ViewGroup) {
            ((ViewGroup) p).setClipChildren(false);
            ((ViewGroup) p).setClipToPadding(false);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        BadgeViews.unregister(mBadgeHost);
        super.onDetachedFromWindow();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);

        if (mClosedPreview != null) {
            computePreviewDrawingParams(mClosedPreview[0], getMeasuredWidth());
            for (int i = mClosedPreview.length - 1; i >= 0; i--) {
                mParams = previewItem(i, mClosedPreview.length, mParams);
                mParams.drawable = mClosedPreview[i];
                drawPreviewItem(canvas, mParams);
            }
            return;
        }
        if (mFolder == null) return;
        if (mFolder.getItemCount() == 0 && !mAnimating) return;

        ArrayList<View> items = mFolder.getItemsInReadingOrder();
        Drawable d;
        TextView v;

        // Update our drawing parameters if necessary
        if (mAnimating) {
            computePreviewDrawingParams(mAnimParams.drawable, getMeasuredWidth());
        } else {
            v = (TextView) items.get(0);
            d = v.getCompoundDrawables()[1];
            computePreviewDrawingParams(d, getMeasuredWidth());
        }

        int nItemsInPreview = mLook.layout.shown(items.size());
        if (!mAnimating) {
            for (int i = nItemsInPreview - 1; i >= 0; i--) {
                v = (TextView) items.get(i);
                if (!mHiddenItems.contains(v.getTag())) {
                    d = v.getCompoundDrawables()[1];
                    mParams = previewItem(i, nItemsInPreview, mParams);
                    mParams.drawable = d;
                    drawPreviewItem(canvas, mParams);
                }
            }
        } else {
            drawPreviewItem(canvas, mAnimParams);
        }
    }

    private void animateFirstItem(final Drawable d, int duration, final boolean reverse,
            final Runnable onCompleteRunnable) {
        final PreviewItemDrawingParams finalParams = previewItem(0, Math.max(2, mInfo.contents.size()), null);

        final float scale0 = 1.0f;
        final float transX0 = (mAvailableSpaceInPreview - mPreviewIconSize) / 2f;
        final float transY0 = transX0 + getPaddingTop();
        mAnimParams.drawable = d;

        ValueAnimator va = LauncherAnimUtils.ofFloat(this, 0f, 1.0f);
        va.addUpdateListener(new AnimatorUpdateListener(){
            public void onAnimationUpdate(ValueAnimator animation) {
                float progress = (Float) animation.getAnimatedValue();
                if (reverse) {
                    progress = 1 - progress;
                    mPreviewBackground.setAlpha(progress);
                }

                mAnimParams.transX = transX0 + progress * (finalParams.transX - transX0);
                mAnimParams.transY = transY0 + progress * (finalParams.transY - transY0);
                mAnimParams.scale = scale0 + progress * (finalParams.scale - scale0);
                invalidate();
            }
        });
        va.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationStart(Animator animation) {
                mAnimating = true;
            }
            @Override
            public void onAnimationEnd(Animator animation) {
                mAnimating = false;
                if (onCompleteRunnable != null) {
                    onCompleteRunnable.run();
                }
            }
        });
        va.setDuration(duration);
        va.start();
    }

    /** The colour of the name under the folder's icon ("Icon text color"), unless the folders have their own. */
    void setNameColor(int color) {
        if (FolderLook.hasTextColor(HomePrefs.of(getContext()))) return;
        mFolderName.setTextColor(color);
    }

    public void setTextVisible(boolean visible) {
        if (visible) {
            mFolderName.setVisibility(VISIBLE);
        } else {
            mFolderName.setVisibility(INVISIBLE);
        }
    }

    public boolean getTextVisible() {
        return mFolderName.getVisibility() == VISIBLE;
    }

    public void onItemsChanged() {
        invalidate();
        requestLayout();
    }

    public void onAdd(ShortcutInfo item) {
        invalidate();
        requestLayout();
    }

    public void onRemove(ShortcutInfo item) {
        invalidate();
        requestLayout();
    }

    public void onTitleChanged(CharSequence title) {
        mFolderName.setText(title.toString());
        setContentDescription(String.format(getContext().getString(R.string.folder_name_format),
                title));
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Call the superclass onTouchEvent first, because sometimes it changes the state to
        // isPressed() on an ACTION_UP
        boolean result = super.onTouchEvent(event);

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                mLongPressHelper.postCheckForLongPress();
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                mLongPressHelper.cancelLongPress();
                break;
        }
        return result;
    }

    @Override
    public void cancelLongPress() {
        super.cancelLongPress();

        mLongPressHelper.cancelLongPress();
    }
}

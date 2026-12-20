package com.android.launcher66;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.animation.ValueAnimator.AnimatorUpdateListener;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.AttributeSet;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;

/**
 * A ViewGroup that coordinates dragging across its descendants
 */
public class DragLayer extends FrameLayout implements ViewGroup.OnHierarchyChangeListener {
    private static final String TAG = "Launcher.DragLayer";
    private DragController mDragController;
    private int[] mTmpXY = new int[2];

    private int mXDown, mYDown;
    private Launcher mLauncher;

    // Variables relating to resizing widgets
    private final ArrayList<AppWidgetResizeFrame> mResizeFrames =
            new ArrayList<AppWidgetResizeFrame>();
    private AppWidgetResizeFrame mCurrentResizeFrame;

    // Variables relating to animation of views after drop
    private ValueAnimator mDropAnim = null;
    private ValueAnimator mFadeOutAnim = null;
    private TimeInterpolator mCubicEaseOutInterpolator = new DecelerateInterpolator(1.5f);
    private DragView mDropView = null;
    private int mAnchorViewInitialScrollX = 0;
    private View mAnchorView = null;

    private boolean mHoverPointClosesFolder = false;
    private Rect mHitRect = new Rect();
    private int mWorkspaceIndex = -1;
    private int mQsbIndex = -1;
    public static final int ANIMATION_END_DISAPPEAR = 0;
    public static final int ANIMATION_END_FADE_OUT = 1;
    public static final int ANIMATION_END_REMAIN_VISIBLE = 2;

    private TouchCompleteListener mTouchCompleteListener;

    private final Rect mInsets = new Rect();
    /** Whether fitSystemWindows() has laid the children out for the window's insets once. */
    private boolean mInsetsFitted;
    /** "Show notification bar" off (SystemBars): the page keeps no room for the status bar. */
    private boolean mStatusBarHidden;

    /**
     * Round 35: the rest of the gesture whose long press opened the item menu (ItemMenu). While it is armed this layer
     * takes the gesture from its children (no page scrolls, no click), and a move past the touch slop closes the menu
     * and starts the item's drag with that move (MenuDragGate).
     */
    DrawerFolder drawerFolder;
    private final MenuDragGate mMenuGate = new MenuDragGate();
    private boolean mFingerDown;
    private float mFingerDownX;
    private float mFingerDownY;
    /**
     * A touch whose finger down closed the item menu or put a resize frame away: a single tap of it does nothing else,
     * anything else goes on (OutsideTap). Made at the first touch, for the touch slop of the window's context.
     */
    private OutsideTap mOutsideTap;
    /** The item whose menu the finger that is down closed: a long press on it picks it up (Launcher.onLongClick). */
    private View mMenuClosedOf;

    /**
     * Used to create a new DragLayer from XML.
     *
     * @param context The application's context.
     * @param attrs The attributes set containing the Workspace's customization values.
     */
    public DragLayer(Context context, AttributeSet attrs) {
        super(context, attrs);

        // Disable multitouch across the workspace/all apps/customize tray
        setMotionEventSplittingEnabled(false);
        setChildrenDrawingOrderEnabled(true);
        setOnHierarchyChangeListener(this);

        mLeftHoverDrawable = ContextCompat.getDrawable(getContext(), R.drawable.page_hover_left_holo);
        mRightHoverDrawable = ContextCompat.getDrawable(getContext(), R.drawable.page_hover_right_holo);
    }

    public void setup(Launcher launcher, DragController controller) {
        mLauncher = launcher;
        mDragController = controller;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        return mDragController.dispatchKeyEvent(event) || super.dispatchKeyEvent(event);
    }

    /**
     * Tells the bars' windows when the keyboard comes or goes (BarWindows, HiddenWindows: from Android 12 a bar's window
     * that shows nothing must not be counted over it). Only looks: the insets go on as before.
     */
    @Override
    public android.view.WindowInsets onApplyWindowInsets(android.view.WindowInsets insets) {
        android.view.WindowInsets result = super.onApplyWindowInsets(insets);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && insets != null) {
            boolean ime = insets.isVisible(android.view.WindowInsets.Type.ime());
            if (BarWindows.setImeShown(ime) && mLauncher != null && mLauncher.getWorkspace() != null) {
                mLauncher.getWorkspace().onImeShown(ime);
            }
        }
        return result;
    }

    /**
     * SystemBars: whether the status bar is hidden. The page then takes the screen's whole height, the bar's room and a
     * camera cutout at the top included (SystemBarRules.layoutTop), so it does not move when the bar comes in for a while.
     */
    void setStatusBarHidden(boolean hidden) {
        if (mStatusBarHidden == hidden) {
            return;
        }
        mStatusBarHidden = hidden;
        requestApplyInsets();
    }

    @Override
    protected boolean fitSystemWindows(Rect windowInsets) {
        final Rect insets = new Rect(windowInsets);
        insets.top = SystemBarRules.layoutTop(mStatusBarHidden, insets.top);
        if (mStatusBarHidden && mInsetsFitted && insets.equals(mInsets)) {
            // Up to Android 10 the status bar a swipe shows changes the window's insets: the page stays as it is.
            return true;
        }
        final int n = getChildCount();
        for (int i = 0; i < n; i++) {
            final View child = getChildAt(i);
            final FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) child.getLayoutParams();
            if (child instanceof Insettable) {
                ((Insettable)child).setInsets(insets);
            } else {
                flp.topMargin += (insets.top - mInsets.top);
                flp.leftMargin += (insets.left - mInsets.left);
                flp.rightMargin += (insets.right - mInsets.right);
                flp.bottomMargin += (insets.bottom - mInsets.bottom);
            }
            child.setLayoutParams(flp);
        }
        mInsets.set(insets);
        mInsetsFitted = true;
        return true; // I'll take it from here
    }

    private boolean isEventOverFolderTextRegion(Folder folder, MotionEvent ev) {
        getDescendantRectRelativeToSelf(folder.getEditTextRegion(), mHitRect);
        if (mHitRect.contains((int) ev.getX(), (int) ev.getY())) {
            return true;
        }
        return false;
    }

    private boolean isEventOverFolder(Folder folder, MotionEvent ev) {
        getDescendantRectRelativeToSelf(folder, mHitRect);
        if (mHitRect.contains((int) ev.getX(), (int) ev.getY())) {
            return true;
        }
        return false;
    }

    private OutsideTap outsideTap() {
        if (mOutsideTap == null) {
            mOutsideTap = new OutsideTap(ViewConfiguration.get(getContext()).getScaledTouchSlop(),
                    ViewConfiguration.getLongPressTimeout());
        }
        return mOutsideTap;
    }

    /** Both the home folder and the drawer folder are direct children, even while mirrored over PiP. */
    boolean closeFolderMenu(long downTime) {
        for (int i = getChildCount() - 1; i >= 0; i--) {
            if (getChildAt(i) instanceof Folder folder && folder.closeAppsMenu(downTime)) return true;
        }
        return false;
    }

    private boolean handleTouchDown(MotionEvent ev, boolean intercept) {
        Rect hitRect = new Rect();
        int x = (int) ev.getX();
        int y = (int) ev.getY();

        // A finger down outside the item menu closes it, and one beside the resize frames puts them away. A single tap
        // of it does nothing else; a gesture or a long press goes on at once (OutsideTap, the owner, 2026-12-19). A
        // widget's resize handle, shown with the menu, starts a resize as before.
        View menuItem = null;
        boolean menuClosed = false;
        if (intercept) {
            outsideTap().reset();
            mMenuClosedOf = null;
            menuItem = mLauncher.itemMenuItemForTouch(ev.getDownTime());
            menuClosed = mLauncher.closeItemMenuForTouch(ev.getDownTime());
            menuClosed |= closeFolderMenu(ev.getDownTime());
        }

        boolean onFrame = false;
        for (AppWidgetResizeFrame child: mResizeFrames) {
            child.getHitRect(hitRect);
            if (hitRect.contains(x, y)) {
                onFrame = true;
                if (child.isOnFitToggle(x - child.getLeft(), y - child.getTop())) {
                    // Handled here: anything else on the frame would close it first. The same
                    // down comes again to onTouchEvent() once intercepted: toggled once only.
                    if (intercept) child.toggleFit();
                    return true;
                }
                if (child.beginResizeIfPointInRegion(x - child.getLeft(), y - child.getTop())) {
                    mCurrentResizeFrame = child;
                    mXDown = x;
                    mYDown = y;
                    requestDisallowInterceptTouchEvent(true);
                    return true;
                }
            }
        }
        boolean frameGone = false;
        if (intercept && !onFrame) {
            // A finger down beside every frame puts them away (ResizeFrameTouch); one inside keeps them, and closes
            // only the menu
            frameGone = clearResizeFrames("a touch beside it");
        }
        if (intercept) {
            // An open folder is the frame of the touch (the owner, 2026-12-19): one beside it closes it, one on it keeps
            // it and closes only the menu, and either goes on as the frame's does
            FolderDown folder = folderTouchDown(ev, x, y);
            if (folder == FolderDown.NAME_ENDED) {
                // The touch ends the editing of the folder's name and nothing else, as before
                return true;
            }
            mMenuClosedOf = menuClosed ? menuItem : null;
            outsideTap().down(menuClosed || frameGone || folder == FolderDown.CLOSED, ev.getRawX(), ev.getRawY(),
                    ev.getDownTime());
        }
        return false;
    }

    /** What a finger down did to the open folder, the home screen's or the app drawer's. */
    enum FolderDown { NONE, NAME_ENDED, CLOSED }

    /**
     * A finger down and the open folder, of the home screen or of the app drawer: the folder is the frame of the touch
     * (OutsideTap). Beside it, the folder closes, and the touch goes on to what is under it: a single tap does nothing
     * else, a swipe moves the page or the drawer, a long press is the long press of what is under the finger. On it,
     * the folder stays. While its name is edited, a touch beside the name (anywhere beside the folder) only ends the
     * editing and takes nothing else, as before.
     */
    private FolderDown folderTouchDown(MotionEvent ev, int x, int y) {
        DrawerFolder drawer = drawerFolder;
        if (drawer != null) {
            if (drawer.contains(x, y)) {
                return FolderDown.NONE;
            }
            if (drawer.endNameEditing()) {
                return FolderDown.NAME_ENDED;
            }
            drawer.dismiss();
            return FolderDown.CLOSED;
        }
        Workspace workspace = mLauncher.getWorkspace();
        Folder currentFolder = workspace != null ? workspace.getOpenFolder() : null;
        if (currentFolder == null) {
            return FolderDown.NONE;
        }
        if (currentFolder.isEditingName() && !isEventOverFolderTextRegion(currentFolder, ev)) {
            currentFolder.dismissEditingName();
            return FolderDown.NAME_ENDED;
        }
        if (isEventOverFolder(currentFolder, ev)) {
            return FolderDown.NONE;
        }
        mLauncher.closeFolder();
        return FolderDown.CLOSED;
    }

    /** A widget may disallow interception on DOWN. Its pending long press still ends on a
     * window-level cancellation, even when neither intercept nor onTouchEvent sees it. */
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            mFingerDown = false;
            mMenuClosedOf = null;
            if (mTouchCompleteListener != null) {
                mTouchCompleteListener.onTouchComplete();
                mTouchCompleteListener = null;
            }
        }
        if (action != MotionEvent.ACTION_DOWN && mOutsideTap != null && mOutsideTap.endsTap(action,
                ev.getPointerCount(), ev.getRawX(), ev.getRawY(), ev.getEventTime())) {
            // A single tap that closed the item menu or put a frame away does nothing else: no icon opens, no widget
            // is clicked (OutsideTap)
            MotionEvent cancel = MotionEvent.obtain(ev);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            try {
                return super.dispatchTouchEvent(cancel);
            } finally {
                cancel.recycle();
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    /**
     * Whether the finger that is down closed this item's menu: its long press then picks the item up instead of opening
     * the menu again (the owner, 2026-12-19).
     */
    boolean touchClosedMenuOf(View item) {
        return item != null && mFingerDown && item == mMenuClosedOf;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        int action = ev.getAction();

        if (action == MotionEvent.ACTION_DOWN) {
            mFingerDown = true;
            mFingerDownX = ev.getX();
            mFingerDownY = ev.getY();
            mMenuGate.disarm();
            if (handleTouchDown(ev, true)) {
                return true;
            }
        }
        if (drawerFolder != null && drawerFolder.dragging()) return drawerFolder.drag(ev);
        if (mMenuGate.armed()) {
            // The event that is taken from the children is not given to onTouchEvent(): it is handled here
            handleMenuGesture(ev);
            return true;
        }
        return mDragController.onInterceptTouchEvent(ev);
    }

    /**
     * Arms the deferred drag of the item whose long press opened the menu (round 35), from where the finger went down.
     *
     * @return false when no finger is down (a long press of a key): the menu then simply stays
     */
    boolean armMenuDrag(View item) {
        if (!mFingerDown) {
            return false;
        }
        mMenuGate.arm(item, mFingerDownX, mFingerDownY, ViewConfiguration.get(getContext()).getScaledTouchSlop());
        return true;
    }

    /** Whether the gesture that long-pressed this item opened its menu and is still going on. */
    boolean menuDragArmedFor(View item) {
        return mMenuGate.armedFor(item);
    }

    /** Whether a finger is on the launcher's window. */
    boolean isFingerDown() {
        return mFingerDown;
    }

    void disarmMenuDrag() {
        mMenuGate.disarm();
    }

    /** One event of the gesture whose long press opened the item menu: wait, drag, keep or close. */
    private boolean handleMenuGesture(MotionEvent ev) {
        if (!mMenuGate.armed()) {
            return false;
        }
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (mMenuGate.move(ev.getX(), ev.getY()) == MenuDragGate.Step.DRAG) {
                    mLauncher.dragFromItemMenu();
                    if (drawerFolder != null && drawerFolder.drag(ev)) return true;
                    if (mDragController.isDragging()) {
                        mDragController.onTouchEvent(ev);
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
                if (mMenuGate.up() == MenuDragGate.Step.KEEP) {
                    mLauncher.onItemMenuGestureKept();
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                if (mMenuGate.cancel() == MenuDragGate.Step.CANCEL) {
                    mLauncher.closeItemMenu();
                }
                break;
            default:
                break;
        }
        return true;
    }

    @Override
    public boolean onInterceptHoverEvent(MotionEvent ev) {
        if (mLauncher == null || mLauncher.getWorkspace() == null) {
            return false;
        }
        Folder currentFolder = mLauncher.getWorkspace().getOpenFolder();
        if (currentFolder == null) {
            return false;
        } else {
                AccessibilityManager accessibilityManager = (AccessibilityManager)
                        getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
            if (accessibilityManager.isTouchExplorationEnabled()) {
                final int action = ev.getAction();
                boolean isOverFolder;
                switch (action) {
                    case MotionEvent.ACTION_HOVER_ENTER:
                        isOverFolder = isEventOverFolder(currentFolder, ev);
                        if (!isOverFolder) {
                            sendTapOutsideFolderAccessibilityEvent(currentFolder.isEditingName());
                            mHoverPointClosesFolder = true;
                            return true;
                        } else if (isOverFolder) {
                            mHoverPointClosesFolder = false;
                        } else {
                            return true;
                        }
                    case MotionEvent.ACTION_HOVER_MOVE:
                        isOverFolder = isEventOverFolder(currentFolder, ev);
                        if (!isOverFolder && !mHoverPointClosesFolder) {
                            sendTapOutsideFolderAccessibilityEvent(currentFolder.isEditingName());
                            mHoverPointClosesFolder = true;
                            return true;
                        } else if (isOverFolder) {
                            mHoverPointClosesFolder = false;
                        } else {
                            return true;
                        }
                }
            }
        }
        return false;
    }

    private void sendTapOutsideFolderAccessibilityEvent(boolean isEditingName) {
        AccessibilityManager accessibilityManager = (AccessibilityManager)
                getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (accessibilityManager.isEnabled()) {
            int stringId = isEditingName ? R.string.folder_tap_to_rename : R.string.folder_tap_to_close;
            AccessibilityEvent event;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // For API level 33 and above
                event = new AccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED);
            } else {
                // For API levels below 33
                event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_FOCUSED);
            }
            onInitializeAccessibilityEvent(event);
            event.getText().add(getContext().getString(stringId));
            accessibilityManager.sendAccessibilityEvent(event);
        }
    }

    @Override
    public boolean onRequestSendAccessibilityEvent(View child, AccessibilityEvent event) {
        Folder currentFolder = mLauncher.getWorkspace().getOpenFolder();
        if (currentFolder != null) {
            if (child == currentFolder) {
                return super.onRequestSendAccessibilityEvent(child, event);
            }
            // Skip propagating onRequestSendAccessibilityEvent all for other children
            // when a folder is open
            return false;
        }
        return super.onRequestSendAccessibilityEvent(child, event);
    }

    @Override
    public void addChildrenForAccessibility(ArrayList<View> childrenForAccessibility) {
        Folder currentFolder = mLauncher.getWorkspace().getOpenFolder();
        if (currentFolder != null) {
            // Only add the folder as a child for accessibility when it is open
            childrenForAccessibility.add(currentFolder);
        } else {
            super.addChildrenForAccessibility(childrenForAccessibility);
        }
    }

    @Override
    public boolean onHoverEvent(MotionEvent ev) {
        // If we've received this, we've already done the necessary handling
        // in onInterceptHoverEvent. Return true to consume the event.
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        boolean handled = false;
        int action = ev.getAction();

        int x = (int) ev.getX();
        int y = (int) ev.getY();

        if (drawerFolder != null && drawerFolder.drag(ev)) return true;
        if (handleMenuGesture(ev)) {
            return true;
        }

        if (action == MotionEvent.ACTION_DOWN) {
            if (handleTouchDown(ev, false)) {
                return true;
            }
        }

        if (mCurrentResizeFrame != null) {
            handled = true;
            switch (action) {
                case MotionEvent.ACTION_MOVE:
                    mCurrentResizeFrame.visualizeResizeForDelta(x - mXDown, y - mYDown);
                    break;
                case MotionEvent.ACTION_CANCEL:
                case MotionEvent.ACTION_UP:
                    mCurrentResizeFrame.visualizeResizeForDelta(x - mXDown, y - mYDown);
                    mCurrentResizeFrame.onTouchUp();
                    mCurrentResizeFrame = null;
            }
        }
        if (handled) return true;
        return mDragController.onTouchEvent(ev);
    }

    /**
     * Determine the rect of the descendant in this DragLayer's coordinates
     *
     * @param descendant The descendant whose coordinates we want to find.
     * @param r The rect into which to place the results.
     * @return The factor by which this descendant is scaled relative to this DragLayer.
     */
    public float getDescendantRectRelativeToSelf(View descendant, Rect r) {
        mTmpXY[0] = 0;
        mTmpXY[1] = 0;
        float scale = getDescendantCoordRelativeToSelf(descendant, mTmpXY);

        r.set(mTmpXY[0], mTmpXY[1],
                (int) (mTmpXY[0] + scale * descendant.getMeasuredWidth()),
                (int) (mTmpXY[1] + scale * descendant.getMeasuredHeight()));
        return scale;
    }

    public float getLocationInDragLayer(View child, int[] loc) {
        loc[0] = 0;
        loc[1] = 0;
        return getDescendantCoordRelativeToSelf(child, loc);
    }

    public float getDescendantCoordRelativeToSelf(View descendant, int[] coord) {
        return getDescendantCoordRelativeToSelf(descendant, coord, false);
    }

    /**
     * Given a coordinate relative to the descendant, find the coordinate in this DragLayer's
     * coordinates.
     *
     * @param descendant The descendant to which the passed coordinate is relative.
     * @param coord The coordinate that we want mapped.
     * @param includeRootScroll Whether or not to account for the scroll of the root descendant:
     *          sometimes this is relevant as in a child's coordinates within the root descendant.
     * @return The factor by which this descendant is scaled relative to this DragLayer. Caution
     *         this scale factor is assumed to be equal in X and Y, and so if at any point this
     *         assumption fails, we will need to return a pair of scale factors.
     */
    public float getDescendantCoordRelativeToSelf(View descendant, int[] coord,
            boolean includeRootScroll) {
        return Utilities.getDescendantCoordRelativeToParent(descendant, this,
                coord, includeRootScroll);
    }

    /**
     * Inverse of {@link #getDescendantCoordRelativeToSelf(View, int[])}.
     */
    public float mapCoordInSelfToDescendent(View descendant, int[] coord) {
        return Utilities.mapCoordInSelfToDescendent(descendant, this, coord);
    }

    public void getViewRectRelativeToSelf(View v, Rect r) {
        int[] loc = new int[2];
        getLocationInWindow(loc);
        int x = loc[0];
        int y = loc[1];

        v.getLocationInWindow(loc);
        int vX = loc[0];
        int vY = loc[1];

        int left = vX - x;
        int top = vY - y;
        r.set(left, top, left + v.getMeasuredWidth(), top + v.getMeasuredHeight());
    }

    @Override
    public boolean dispatchUnhandledMove(View focused, int direction) {
        return mDragController.dispatchUnhandledMove(focused, direction);
    }

    public static class LayoutParams extends FrameLayout.LayoutParams {
        public int x, y;
        public boolean customPosition = false;

        /**
         * {@inheritDoc}
         */
        public LayoutParams(int width, int height) {
            super(width, height);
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

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // Round 35: the item menu and the notifications dialog were placed for the old size
        if (mLauncher != null && (oldw != 0 || oldh != 0)) {
            mLauncher.onHomeSizeChanged();
        }
    }

    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            final FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) child.getLayoutParams();
            if (flp instanceof LayoutParams) {
                final LayoutParams lp = (LayoutParams) flp;
                if (lp.customPosition) {
                    child.layout(lp.x, lp.y, lp.x + lp.width, lp.y + lp.height);
                }
            }
        }
    }

    public void clearAllResizeFrames() {
        if (mResizeFrames.size() > 0) {
            for (AppWidgetResizeFrame frame: mResizeFrames) {
                frame.commitResize();
                removeView(frame);
            }
            mResizeFrames.clear();
        }
    }

    public boolean hasResizeFrames() {
        return mResizeFrames.size() > 0;
    }

    public boolean isWidgetBeingResized() {
        return mCurrentResizeFrame != null;
    }

    /**
     * Puts the frames away (their sizes committed) and logs why; one that is being resized by its handle stays until
     * its finger is lifted. True when a frame went.
     */
    boolean clearResizeFrames(String why) {
        if (mResizeFrames.isEmpty() || isWidgetBeingResized()) {
            return false;
        }
        Log.i(TAG, "A widget's resize frame goes: " + why);
        clearAllResizeFrames();
        return true;
    }

    /** Whether a point on the screen lies in a resize frame's area (ResizeFrameTouch). */
    boolean isOnResizeFrame(float rawX, float rawY) {
        if (mResizeFrames.isEmpty()) {
            return false;
        }
        int[][] areas = new int[mResizeFrames.size()][];
        int[] at = new int[2];
        for (int i = 0; i < areas.length; i++) {
            AppWidgetResizeFrame frame = mResizeFrames.get(i);
            frame.getLocationOnScreen(at);
            areas[i] = new int[] {at[0], at[1], at[0] + frame.getWidth(), at[1] + frame.getHeight()};
        }
        return ResizeFrameTouch.onAnyFrame(areas, rawX, rawY);
    }

    public void addResizeFrame(ItemInfo itemInfo, LauncherAppWidgetHostView widget,
            CellLayout cellLayout) {
        AppWidgetResizeFrame resizeFrame = new AppWidgetResizeFrame(getContext(),
                widget, cellLayout, this);

        LayoutParams lp = new LayoutParams(-1, -1);
        lp.customPosition = true;

        // One frame at a time: a long press inside a frame keeps it (ResizeFrameTouch) and brings the widget's frame
        // again when its finger is lifted
        clearResizeFrames("another frame comes");
        addView(resizeFrame, lp);
        mResizeFrames.add(resizeFrame);
        mLauncher.getWorkspace().exitOverviewMode(false);

        resizeFrame.snapToWidget(false);
    }

    public void animateViewIntoPosition(DragView dragView, final View child) {
        animateViewIntoPosition(dragView, child, null);
    }

    public void animateViewIntoPosition(DragView dragView, final int[] pos, float alpha,
            float scaleX, float scaleY, int animationEndStyle, Runnable onFinishRunnable,
            int duration) {
        Rect r = new Rect();
        getViewRectRelativeToSelf(dragView, r);
        final int fromX = r.left;
        final int fromY = r.top;

        animateViewIntoPosition(dragView, fromX, fromY, pos[0], pos[1], alpha, 1, 1, scaleX, scaleY,
                onFinishRunnable, animationEndStyle, duration, null);
    }

    public void animateViewIntoPosition(DragView dragView, final View child,
            final Runnable onFinishAnimationRunnable) {
        animateViewIntoPosition(dragView, child, -1, onFinishAnimationRunnable, null);
    }

    public void animateViewIntoPosition(DragView dragView, final View child, int duration,
            final Runnable onFinishAnimationRunnable, View anchorView) {
        ShortcutAndWidgetContainer parentChildren = (ShortcutAndWidgetContainer) child.getParent();
        CellLayout.LayoutParams lp =  (CellLayout.LayoutParams) child.getLayoutParams();
        parentChildren.measureChild(child);

        Rect r = new Rect();
        getViewRectRelativeToSelf(dragView, r);

        if (LauncherAppWidgetHostView.isScaled(child)) {
            // The drag view is the widget at its drawn size already (Workspace.beginDragShared()):
            // it ends where the widget is drawn, the top left of its cells (scaled about its centre
            // and moved back by its centring translation), at the parents' scale only. Taken as
            // any other view, it grew by the widget scale before it landed.
            int[] at = { lp.x, lp.y };
            float parentScale = getDescendantCoordRelativeToSelf((View) child.getParent(), at);
            float childScale = child.getScaleX();
            float drawnWidth = child.getMeasuredWidth() * childScale * parentScale;
            float drawnHeight = child.getMeasuredHeight() * childScale * parentScale;
            int toX = Math.round(at[0] - (dragView.getMeasuredWidth() - drawnWidth) / 2f);
            int toY = Math.round(at[1] - (dragView.getMeasuredHeight() - drawnHeight) / 2f);
            final int fromX = r.left;
            final int fromY = r.top;
            child.setVisibility(INVISIBLE);
            Runnable onCompleteRunnable = () -> {
                child.setVisibility(VISIBLE);
                if (onFinishAnimationRunnable != null) {
                    onFinishAnimationRunnable.run();
                }
            };
            animateViewIntoPosition(dragView, fromX, fromY, toX, toY, 1, 1, 1, parentScale,
                    parentScale, onCompleteRunnable, ANIMATION_END_DISAPPEAR, duration, anchorView);
            return;
        }

        int coord[] = new int[2];
        float childScale = child.getScaleX();
        coord[0] = lp.x + (int) (child.getMeasuredWidth() * (1 - childScale) / 2);
        coord[1] = lp.y + (int) (child.getMeasuredHeight() * (1 - childScale) / 2);

        // Since the child hasn't necessarily been laid out, we force the lp to be updated with
        // the correct coordinates (above) and use these to determine the final location
        float scale = getDescendantCoordRelativeToSelf((View) child.getParent(), coord);
        // We need to account for the scale of the child itself, as the above only accounts for
        // for the scale in parents.
        scale *= childScale;
        int toX = coord[0];
        int toY = coord[1];
        if (child instanceof TextView) {
            TextView tv = (TextView) child;

            // The child may be scaled (always about the center of the view) so to account for it,
            // we have to offset the position by the scaled size.  Once we do that, we can center
            // the drag view about the scaled child view.
            toY += Math.round(scale * tv.getPaddingTop());
            toY -= dragView.getMeasuredHeight() * (1 - scale) / 2;
            toX -= (dragView.getMeasuredWidth() - Math.round(scale * child.getMeasuredWidth())) / 2;
        } else if (child instanceof FolderIcon) {
            Rect preview = new Rect();
            ((FolderIcon) child).getPreviewBounds(preview);
            toY += Math.round(scale * (preview.top - dragView.getDragRegionTop())
                    - (1 - scale) * dragView.getMeasuredHeight() / 2f);
            // Center in the x coordinate about the target's drawable
            toX -= (dragView.getMeasuredWidth() - Math.round(scale * child.getMeasuredWidth())) / 2;
        } else {
            toY -= (Math.round(scale * (dragView.getHeight() - child.getMeasuredHeight()))) / 2;
            toX -= (Math.round(scale * (dragView.getMeasuredWidth()
                    - child.getMeasuredWidth()))) / 2;
        }

        final int fromX = r.left;
        final int fromY = r.top;
        child.setVisibility(INVISIBLE);
        Runnable onCompleteRunnable = new Runnable() {
            public void run() {
                child.setVisibility(VISIBLE);
                if (onFinishAnimationRunnable != null) {
                    onFinishAnimationRunnable.run();
                }
            }
        };
        animateViewIntoPosition(dragView, fromX, fromY, toX, toY, 1, 1, 1, scale, scale,
                onCompleteRunnable, ANIMATION_END_DISAPPEAR, duration, anchorView);
    }

    public void animateViewIntoPosition(final DragView view, final int fromX, final int fromY,
            final int toX, final int toY, float finalAlpha, float initScaleX, float initScaleY,
            float finalScaleX, float finalScaleY, Runnable onCompleteRunnable,
            int animationEndStyle, int duration, View anchorView) {
        Rect from = new Rect(fromX, fromY, fromX +
                view.getMeasuredWidth(), fromY + view.getMeasuredHeight());
        Rect to = new Rect(toX, toY, toX + view.getMeasuredWidth(), toY + view.getMeasuredHeight());
        animateView(view, from, to, finalAlpha, initScaleX, initScaleY, finalScaleX, finalScaleY, duration,
                null, null, onCompleteRunnable, animationEndStyle, anchorView);
    }

    public void animateView(final DragView view, final Rect from, final Rect to,
            final float finalAlpha, final float initScaleX, final float initScaleY,
            final float finalScaleX, final float finalScaleY, int duration,
            final Interpolator motionInterpolator, final Interpolator alphaInterpolator,
            final Runnable onCompleteRunnable, final int animationEndStyle, View anchorView) {

        // Calculate the duration of the animation based on the object's distance
        final float dist = (float) Math.sqrt(Math.pow(to.left - from.left, 2) +
                Math.pow(to.top - from.top, 2));
        final Resources res = getResources();
        final float maxDist = (float) res.getInteger(R.integer.config_dropAnimMaxDist);

        // If duration < 0, this is a cue to compute the duration based on the distance
        if (duration < 0) {
            duration = res.getInteger(R.integer.config_dropAnimMaxDuration);
            if (dist < maxDist) {
                duration *= mCubicEaseOutInterpolator.getInterpolation(dist / maxDist);
            }
            duration = Math.max(duration, res.getInteger(R.integer.config_dropAnimMinDuration));
        }

        // Fall back to cubic ease out interpolator for the animation if none is specified
        TimeInterpolator interpolator = null;
        if (alphaInterpolator == null || motionInterpolator == null) {
            interpolator = mCubicEaseOutInterpolator;
        }

        // Animate the view
        final float initAlpha = view.getAlpha();
        final float dropViewScale = view.getScaleX();
        AnimatorUpdateListener updateCb = new AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                final float percent = (Float) animation.getAnimatedValue();
                final int width = view.getMeasuredWidth();
                final int height = view.getMeasuredHeight();

                float alphaPercent = alphaInterpolator == null ? percent :
                        alphaInterpolator.getInterpolation(percent);
                float motionPercent = motionInterpolator == null ? percent :
                        motionInterpolator.getInterpolation(percent);

                float initialScaleX = initScaleX * dropViewScale;
                float initialScaleY = initScaleY * dropViewScale;
                float scaleX = finalScaleX * percent + initialScaleX * (1 - percent);
                float scaleY = finalScaleY * percent + initialScaleY * (1 - percent);
                float alpha = finalAlpha * alphaPercent + initAlpha * (1 - alphaPercent);

                float fromLeft = from.left + (initialScaleX - 1f) * width / 2;
                float fromTop = from.top + (initialScaleY - 1f) * height / 2;

                int x = (int) (fromLeft + Math.round(((to.left - fromLeft) * motionPercent)));
                int y = (int) (fromTop + Math.round(((to.top - fromTop) * motionPercent)));

                int xPos = x - mDropView.getScrollX() + (mAnchorView != null
                        ? (mAnchorViewInitialScrollX - mAnchorView.getScrollX()) : 0);
                int yPos = y - mDropView.getScrollY();

                mDropView.setTranslationX(xPos);
                mDropView.setTranslationY(yPos);
                mDropView.setScaleX(scaleX);
                mDropView.setScaleY(scaleY);
                mDropView.setAlpha(alpha);
            }
        };
        animateView(view, updateCb, duration, interpolator, onCompleteRunnable, animationEndStyle,
                anchorView);
    }

    public void animateView(final DragView view, AnimatorUpdateListener updateCb, int duration,
            TimeInterpolator interpolator, final Runnable onCompleteRunnable,
            final int animationEndStyle, View anchorView) {
        // Clean up the previous animations
        if (mDropAnim != null) mDropAnim.cancel();
        if (mFadeOutAnim != null) mFadeOutAnim.cancel();

        // Show the drop view if it was previously hidden
        mDropView = view;
        mDropView.cancelAnimation();
        mDropView.resetLayoutParams();

        // Set the anchor view if the page is scrolling
        if (anchorView != null) {
            mAnchorViewInitialScrollX = anchorView.getScrollX();
        }
        mAnchorView = anchorView;

        // Create and start the animation
        mDropAnim = new ValueAnimator();
        mDropAnim.setInterpolator(interpolator);
        mDropAnim.setDuration(duration);
        mDropAnim.setFloatValues(0f, 1f);
        mDropAnim.addUpdateListener(updateCb);
        mDropAnim.addListener(new AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator animation) {
                if (onCompleteRunnable != null) {
                    onCompleteRunnable.run();
                }
                switch (animationEndStyle) {
                case ANIMATION_END_DISAPPEAR:
                    clearAnimatedView();
                    break;
                case ANIMATION_END_FADE_OUT:
                    fadeOutDragView();
                    break;
                case ANIMATION_END_REMAIN_VISIBLE:
                    break;
                }
            }
        });
        mDropAnim.start();
    }

    public void clearAnimatedView() {
        if (mDropAnim != null) {
            mDropAnim.cancel();
        }
        if (mDropView != null) {
            mDragController.onDeferredEndDrag(mDropView);
        }
        mDropView = null;
        invalidate();
    }

    public View getAnimatedView() {
        return mDropView;
    }

    private void fadeOutDragView() {
        mFadeOutAnim = new ValueAnimator();
        mFadeOutAnim.setDuration(150);
        mFadeOutAnim.setFloatValues(0f, 1f);
        mFadeOutAnim.removeAllUpdateListeners();
        mFadeOutAnim.addUpdateListener(new AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator animation) {
                final float percent = (Float) animation.getAnimatedValue();

                float alpha = 1 - percent;
                mDropView.setAlpha(alpha);
            }
        });
        mFadeOutAnim.addListener(new AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator animation) {
                if (mDropView != null) {
                    mDragController.onDeferredEndDrag(mDropView);
                }
                mDropView = null;
                invalidate();
            }
        });
        mFadeOutAnim.start();
    }

    @Override
    public void onChildViewAdded(View parent, View child) {
        updateChildIndices();
    }

    @Override
    public void onChildViewRemoved(View parent, View child) {
        updateChildIndices();
    }

    private void updateChildIndices() {
        if (mLauncher != null) {
            mWorkspaceIndex = indexOfChild(mLauncher.getWorkspace());
            mQsbIndex = indexOfChild(mLauncher.getSearchBar());
        }
    }

    @Override
    protected int getChildDrawingOrder(int childCount, int i) {
        // TODO: We have turned off this custom drawing order because it now effects touch
        // dispatch order. We need to sort that issue out and then decide how to go about this.
        if (true || LauncherAppState.isScreenLandscape(getContext()) ||
                mWorkspaceIndex == -1 || mQsbIndex == -1 ||
                mLauncher.getWorkspace().isDrawingBackgroundGradient()) {
            return i;
        }

        // This ensures that the workspace is drawn above the hotseat and qsb,
        // except when the workspace is drawing a background gradient, in which
        // case we want the workspace to stay behind these elements.
        if (i == mQsbIndex) {
            return mWorkspaceIndex;
        } else if (i == mWorkspaceIndex) {
            return mQsbIndex;
        } else {
            return i;
        }
    }

    private boolean mInScrollArea;
    private Drawable mLeftHoverDrawable;
    private Drawable mRightHoverDrawable;

    void onEnterScrollArea(int direction) {
        mInScrollArea = true;
        invalidate();
    }

    void onExitScrollArea() {
        mInScrollArea = false;
        invalidate();
    }

    /**
     * Note: this is a reimplementation of View.isLayoutRtl() since that is currently hidden api.
     */
    public boolean isLayoutRtl() {
        return getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);

        if (mInScrollArea && !LauncherAppState.getInstance().isScreenLarge()) {
            Workspace workspace = mLauncher.getWorkspace();
            int width = getMeasuredWidth();
            Rect childRect = new Rect();
            getDescendantRectRelativeToSelf(workspace.getChildAt(0), childRect);

            int page = workspace.getNextPage();
            final boolean isRtl = isLayoutRtl();
            CellLayout leftPage = (CellLayout) workspace.getChildAt(isRtl ? page + 1 : page - 1);
            CellLayout rightPage = (CellLayout) workspace.getChildAt(isRtl ? page - 1 : page + 1);

            if (leftPage != null && leftPage.getIsDragOverlapping()) {
                mLeftHoverDrawable.setBounds(0, childRect.top,
                        mLeftHoverDrawable.getIntrinsicWidth(), childRect.bottom);
                mLeftHoverDrawable.draw(canvas);
            } else if (rightPage != null && rightPage.getIsDragOverlapping()) {
                mRightHoverDrawable.setBounds(width - mRightHoverDrawable.getIntrinsicWidth(),
                        childRect.top, width, childRect.bottom);
                mRightHoverDrawable.draw(canvas);
            }
        }
    }

    public void setTouchCompleteListener(TouchCompleteListener listener) {
        mTouchCompleteListener = listener;
    }

    public interface TouchCompleteListener {
        public void onTouchComplete();
    }
}

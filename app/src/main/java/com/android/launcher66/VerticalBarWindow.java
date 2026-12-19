package com.android.launcher66;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Build;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.recyclerview.widget.RecyclerView;


import com.android.launcher66.settings.Keys;
import com.android.recycler.VerticalAppListAdapter;


/**
 * The vertical bar on every page ('Vertical bar on every page'), the first one too: the same bar as the
 * first page's, in a window above the pages. It lists the apps through the adapter of the first page's bar,
 * so a tap and a long press do what they do there, and it does not move while the pages do; the first
 * page's own bar is hidden meanwhile (PageBarSwap).
 *
 * <p>The window exists for as long as the mode is on and the launcher's window is there, in standby
 * (invisible, takes no touch) while something else takes the bar's place (the overview, a drag, a folder),
 * so that showing it again is a change of alpha and of touchability: no inflation and no addView.
 * {@link PersistentBarWindow} decides when; this class builds,
 * places and shows. When the page has the collapsed bar's button (auto-hide, the vertical bar and the
 * handle on the same side) the window takes the corner of the horizontal bar as well and draws the button
 * there.
 *
 * <p>Horizontal swipes page the workspace underneath the window. An app dragged from the home screen
 * cannot be dropped on it. Main thread only.
 */
final class VerticalBarWindow {

    private static final String TAG = "VerticalBarWindow";
    private static final float BUTTON_ALPHA = 0.5f;

    private final Launcher launcher;
    private final Runnable onButton;
    private final android.content.SharedPreferences prefs;
    private WindowManager windowManager;
    private LinearLayout root;
    private RecyclerView recycler;
    private View corner;
    private ImageView arrow;
    private WindowManager.LayoutParams params;
    private boolean shown;
    /** The window is fading with the app drawer coming in (fadeForDrawer), until the end of its transition. */
    private boolean drawerFading;
    /** {x, y, w, h} the window was put at, on the screen, and whether that is the right edge. */
    private int[] expected;
    private boolean expectedRight;
    /** Decides, after each layout and each move, whether the window lies where it was put (WindowPlacement). */
    private final WindowPlacement placement = new WindowPlacement();
    /** The shift added to the x and y because the window lay elsewhere than put (see checkPlacement()). */
    private int correction;
    private int correctionY;
    private boolean cornerOnTop;
    /** The bar's own view and the picture of the corner, kept to give them a new background (BarBackground). */
    private View barView;
    private ImageView cornerBackground;
    private boolean onRight;
    /**
     * The part of the window's height the bar leaves to the first page's horizontal bar (VerticalBarCorner):
     * transparent, its touches handed to the launcher's window. At the top or at the bottom of the window.
     */
    private int cornerInset;
    private boolean cornerInsetTop;
    private int cornerInsetTarget;
    private ValueAnimator cornerAnimator;
    /** How long the bar takes to grow into the corner or to give it back. */
    private static final long CORNER_MS = 180;

    VerticalBarWindow(Launcher launcher, Runnable onButton) {
        this.launcher = launcher;
        this.onButton = onButton;
        this.prefs = launcher.mPrefs != null ? launcher.mPrefs
                : HomePrefs.of(launcher);
    }

    boolean exists() {
        return root != null;
    }

    /** The window's view, for a picture of the bar while the pages are small (PageBarGhost); null without a window. */
    android.view.View view() {
        return root;
    }

    boolean isShown() {
        return root != null && shown;
    }

    /**
     * Adds the window. In standby it is invisible and takes no touch.
     *
     * @param frame      {x, y, width, height} on the screen
     * @param cornerSize height of the part for the collapsed bar's button (the height of the horizontal
     *                   bar), 0 when the horizontal bar cannot be collapsed here
     * @param cornerTop  the button part is above the bar (the horizontal bar is at the top)
     * @param withCorner the page has the button now, so the window takes the corner
     * @param right      the bar is at the right edge
     * @param displayWidth the width of the display, for the offset from the right edge
     * @return false if it could not be added (the launcher's window is not there)
     */
    boolean build(int[] frame, int cornerSize, boolean cornerTop, boolean withCorner, boolean right,
                  boolean standby, int displayWidth) {
        if (root != null) {
            return true;
        }
        Context context = launcher;
        // The launcher's own window manager: a panel is added to the launcher's window (BarWindows)
        windowManager = launcher.getWindowManager();
        if (windowManager == null) {
            return false;
        }
        LauncherAppBars bars = launcher.mAppBars;
        VerticalAppListAdapter adapter = bars.mVerticalAppListAdapter;
        root = new CornerPassLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        applyCornerInset();

        FrameLayout bar = new FrameLayout(context);
        barView = bar;
        onRight = right;
        applyBackground(bar);
        recycler = new RecyclerView(context);
        Launcher.EvenVerticalLayoutManager manager =
                new Launcher.EvenVerticalLayoutManager(context.getApplicationContext(), bars.leftCapacity());
        manager.setFollowsCapacity(false);
        recycler.setLayoutManager(manager);
        recycler.setItemAnimator(null);
        if (adapter != null) {
            recycler.setAdapter(adapter);
        }
        bars.installLeftRecyclerDecorations(recycler);
        bar.addView(recycler, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // The part for the button is always there when the bar can be collapsed, and is shown by the frame:
        // the window then does not have to be built again when the page changes
        cornerOnTop = cornerTop;
        if (cornerSize > 0) {
            corner = buildCorner(context, cornerTop);
            corner.setVisibility(withCorner ? View.VISIBLE : View.GONE);
            if (cornerTop) {
                root.addView(corner, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, cornerSize));
            }
        }
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        if (cornerSize > 0 && !cornerTop) {
            root.addView(corner, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, cornerSize));
        }
        if (arrow != null) {
            arrow.setRotation(right ? 180f : 0f);
        }

        // A sub-panel of the launcher's window: over the panes, under every floating button (BarWindows)
        params = new WindowManager.LayoutParams(frame[2], frame[3],
                BarWindows.EVERY_PAGE_TYPE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | (standby ? WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE : 0),
                PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        // From the edge the bar is on: the side is kept whatever the other edge's arithmetic is
        params.gravity = Gravity.TOP | (right ? Gravity.RIGHT : Gravity.LEFT);
        params.x = VerticalWindowFrame.offset(new VerticalWindowFrame.Frame(frame[0], frame[1], frame[2], frame[3]),
                realWidth(displayWidth), right);
        params.y = frame[1];
        params.windowAnimations = 0;
        expected = frame.clone();
        expectedRight = right;
        placement.frameChanged();
        // After every layout of the window, not once: the system may move it later (a swipe of the pages on the A55)
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> checkPlacement());
        root.getViewTreeObserver().addOnGlobalLayoutListener(this::checkPlacement);
        params.setTitle(TAG);
        root.setAlpha(standby ? 0f : 1f);
        BarWindows.applyRootVisibility(root);
        shown = !standby;
        try {
            BarWindows.addEveryPageBar(windowManager, root, params, "Vertical bar window");
        } catch (RuntimeException e) {
            Log.w(TAG, "The vertical bar window could not be added", e);
            clearWindow();
            return false;
        }
        return true;
    }

    private View buildCorner(Context context, boolean top) {
        FrameLayout cornerView = new FrameLayout(context);
        ImageView background = new ImageView(context);
        background.setScaleType(ImageView.ScaleType.FIT_XY);
        // The corner is the collapsed horizontal bar's: its background, turned as that bar's is
        background.setImageDrawable(BarBackground.horizontal(context, prefs, top));
        cornerBackground = background;
        cornerView.addView(background, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        arrow = new ImageView(context);
        arrow.setScaleType(ImageView.ScaleType.FIT_CENTER);
        arrow.setImageResource(R.drawable.show_bar);
        arrow.setAlpha(BUTTON_ALPHA);
        ViewTint.tintImage(arrow, WidgetStyler.barTint(prefs));
        FrameLayout.LayoutParams arrowParams = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER);
        int pad = Math.round(context.getResources().getDisplayMetrics().density * 8);
        arrow.setPadding(pad, pad, pad, pad);
        cornerView.addView(arrow, arrowParams);
        cornerView.setOnClickListener(v -> {
            if (onButton != null) {
                onButton.run();
            }
        });
        return cornerView;
    }

    private void applyBackground(View bar) {
        bar.setBackground(BarBackground.vertical(bar.getContext(), prefs, onRight));
    }

    /**
     * The place and the size, when they changed.
     *
     * @param frame      {x, y, width, height} on the screen
     * @param withCorner the page has the button now: the corner is part of the window
     */
    /**
     * The bar leaves {@code inset} px of the window's height to the first page's horizontal bar, or none
     * (VerticalBarCorner). The window keeps its frame; only the bar inside it grows or shrinks.
     *
     * @param top     the corner is at the top of the window (the horizontal bar is at the top)
     * @param animate in a short animation (while the pages move), else at once
     * @return whether the inset is to change
     */
    boolean setCornerInset(int inset, boolean top, boolean animate) {
        int target = Math.max(0, inset);
        if (target == cornerInsetTarget && top == cornerInsetTop) {
            return false;
        }
        cornerInsetTarget = target;
        cornerInsetTop = top;
        if (cornerAnimator != null) {
            cornerAnimator.cancel();
            cornerAnimator = null;
        }
        if (!animate || root == null || !root.isAttachedToWindow() || !shown) {
            cornerInset = target;
            applyCornerInset();
            return true;
        }
        ValueAnimator animator = ValueAnimator.ofInt(cornerInset, target);
        animator.setDuration(CORNER_MS);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            cornerInset = (int) a.getAnimatedValue();
            applyCornerInset();
        });
        cornerAnimator = animator;
        animator.start();
        return true;
    }

    private void applyCornerInset() {
        if (root != null) {
            root.setPadding(0, cornerInsetTop ? cornerInset : 0, 0, cornerInsetTop ? 0 : cornerInset);
        }
    }

    /**
     * The picture of the bar for the pages after the first while they are small (PageBarGhost): at the whole
     * height of the window, as the bar is on those pages. On the first page the bar leaves the corner to that
     * page's horizontal bar (VerticalBarCorner); recorded as it is, the picture was shorter by the corner on the
     * pages that have no horizontal bar (the owner, A55, 2026-11-16). The bar is laid out at the whole height,
     * recorded and laid out again with its inset in one step on the main thread: no frame is drawn in between,
     * so nothing changes on the screen.
     */
    PageBarGhost.Shot recordAtFullHeight() {
        if (root == null) {
            return null;
        }
        if (cornerInset <= 0) {
            return PageBarGhost.record(root);
        }
        int width = root.getWidth();
        int height = root.getHeight();
        if (width <= 0 || height <= 0) {
            return null;
        }
        root.setPadding(0, 0, 0, 0);
        layoutNow(width, height);
        try {
            return PageBarGhost.record(root);
        } finally {
            applyCornerInset();
            layoutNow(width, height);
        }
    }

    private void layoutNow(int width, int height) {
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(root.getLeft(), root.getTop(), root.getLeft() + width, root.getTop() + height);
    }

    /** The window's left and right edge on the screen, as last put; null before it is built. */
    int[] horizontalEdges() {
        return expected == null ? null : new int[] {expected[0], expected[0] + expected[2]};
    }

    /**
     * The window's root: a touch that starts in the corner the bar leaves free is the first page's horizontal
     * bar's, which lies under it, and goes to the launcher's window with its coordinates moved, as the edge handle
     * hands touches on (HorizontalBarEdgeHandle).
     */
    private final class CornerPassLayout extends LinearLayout {
        private boolean passing;
        /** A single tap that closes the item menu or a resize frame does nothing else on the bar (OutsideTap). */
        private final OutsideTap menuTouch;
        private final Workspace workspace = launcher.getWorkspace();
        private final HomeGestures home = new HomeGestures(workspace, this);
        private final BarSwipeDispatcher paging = new BarSwipeDispatcher(new BarSwipeDispatcher.Host() {
            @Override public boolean feed(MotionEvent event) {
                return workspace.handleExternalSwipe(event);
            }

            @Override public boolean isPaging() {
                return workspace.isExternalSwipePaging();
            }
        }, super::dispatchTouchEvent);
        /** A swipe down from the top edge that brings the hidden status bar is no tap on the bar (TopEdgeSwipe). */
        private final TopEdgeSwipe topEdge;

        CornerPassLayout(Context context) {
            super(context);
            topEdge = new TopEdgeSwipe(android.view.ViewConfiguration.get(context).getScaledTouchSlop(),
                    android.view.ViewConfiguration.getLongPressTimeout());
            menuTouch = new OutsideTap(android.view.ViewConfiguration.get(context).getScaledTouchSlop(),
                    android.view.ViewConfiguration.getLongPressTimeout());
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            if (event.getActionMasked() != MotionEvent.ACTION_DOWN && !passing && menuTouch.endsTap(
                    event.getActionMasked(), event.getPointerCount(), event.getRawX(), event.getRawY(),
                    event.getEventTime())) {
                // A single tap that closed the item menu or a frame does nothing else: the bar's views get a cancel
                MotionEvent cancel = MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                try {
                    return handle(cancel);
                } finally {
                    cancel.recycle();
                }
            }
            return handle(event);
        }

        private boolean handle(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                // The free corner, and a widget's resize frame under the bar (ResizeFrameTouch), are the launcher's
                passing = (cornerInset > 0 && (cornerInsetTop ? event.getY() < cornerInset
                        : event.getY() >= getHeight() - cornerInset))
                        || Launcher.isOnWidgetFrameNow(event.getRawX(), event.getRawY());
            }
            // A finger down closes the item menu, and a frame beside it; a single tap of it does nothing else on the bar
            // (OutsideTap). One handed on to the launcher's window is the DragLayer's, which closes the menu itself
            if (!passing && action == MotionEvent.ACTION_DOWN) {
                menuTouch.down(launcher.touchDownOutsideHome(event.getDownTime(), event.getRawX(), event.getRawY()),
                        event.getRawX(), event.getRawY(), event.getDownTime());
            }
            if (!passing) {
                // The launcher's window watches the touches handed on to it itself
                boolean down = action == MotionEvent.ACTION_DOWN;
                TopEdgeSwipe.Verdict edge = topEdge.onTouch(action, event.getRawX(), event.getRawY(),
                        event.getEventTime(), down ? launcher.topEdgeSwipeZone() : 0,
                        down ? launcher.topSurfaceBottom() : 0);
                if (edge == TopEdgeSwipe.Verdict.CANCEL) {
                    MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    home.dispatch(cancel, paging);
                    cancel.recycle();
                }
                if (edge != TopEdgeSwipe.Verdict.PASS) {
                    // Its start and the rest of it: the status bar follows the finger (StatusBarPeek.onTopGesture)
                    launcher.onTopGesture(edge, topEdge.firedAction(), action, event.getRawY(), event.getEventTime());
                    return true;
                }
                return home.dispatch(event, paging);
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                passing = false;
            }
            View target = launcher.getWindow() == null ? null : launcher.getWindow().getDecorView();
            if (target == null || !target.isAttachedToWindow()) {
                return true;
            }
            int[] windowAt = new int[2];
            int[] targetAt = new int[2];
            getLocationOnScreen(windowAt);
            target.getLocationOnScreen(targetAt);
            MotionEvent copy = MotionEvent.obtain(event);
            copy.offsetLocation(windowAt[0] - targetAt[0], windowAt[1] - targetAt[1]);
            try {
                target.dispatchTouchEvent(copy);
            } finally {
                copy.recycle();
            }
            return true;
        }

        @Override
        public void requestDisallowInterceptTouchEvent(boolean disallow) {
            paging.disallowIntercept(disallow);
            super.requestDisallowInterceptTouchEvent(disallow);
        }

        @Override
        protected void onDetachedFromWindow() {
            menuTouch.reset();
            home.cancel();
            paging.detach();
            super.onDetachedFromWindow();
            if (root == this) clearWindow();
        }
    }

    void setFrame(int[] frame, boolean withCorner, boolean right, int displayWidth) {
        if (root == null || params == null) {
            return;
        }
        if (corner != null) {
            int visibility = withCorner ? View.VISIBLE : View.GONE;
            if (corner.getVisibility() != visibility) {
                corner.setVisibility(visibility);
            }
        }
        int gravity = Gravity.TOP | (right ? Gravity.RIGHT : Gravity.LEFT);
        int x = VerticalWindowFrame.offset(new VerticalWindowFrame.Frame(frame[0], frame[1], frame[2], frame[3]),
                realWidth(displayWidth), right);
        if (expected == null || expected[0] != frame[0] || expected[1] != frame[1] || expected[2] != frame[2]
                || expected[3] != frame[3] || expectedRight != right) {
            // A new frame: what was learned about the old one (the shift, the reports) is not valid for it
            correction = 0;
            correctionY = 0;
            placement.frameChanged();
        }
        expected = frame.clone();
        expectedRight = right;
        if (params.gravity == gravity && params.x == x + correction && params.y == frame[1] + correctionY
                && params.width == frame[2] && params.height == frame[3]) {
            checkPlacementSoon();
            return;
        }
        params.gravity = gravity;
        params.x = x + correction;
        params.y = frame[1] + correctionY;
        params.width = frame[2];
        params.height = frame[3];
        update();
    }

    /**
     * The width the offset from the right edge is counted against: the launcher's window as it is now, not the
     * static {@code Launcher.screenWidth}, which {@code pipOverview()} overwrites with the metrics' width.
     */
    private int realWidth(int fallback) {
        int width = 0;
        try {
            if (windowManager != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    width = windowManager.getCurrentWindowMetrics().getBounds().width();
                } else {
                    android.graphics.Point size = new android.graphics.Point();
                    windowManager.getDefaultDisplay().getRealSize(size);
                    width = size.x;
                }
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "The width of the launcher's window is unknown, using " + fallback, e);
        }
        return width > 0 ? width : fallback;
    }

    /**
     * Where the window really is on the screen, against where it was put, after every layout of the window and
     * after every move of it (WindowPlacement). A window that lies elsewhere (on the other side, say, or a bar's
     * width inside the screen after a swipe of the pages) is moved by the difference, and the log says so.
     */
    private void checkPlacement() {
        if (root == null || params == null || expected == null || !root.isAttachedToWindow()
                || root.getWidth() <= 0) {
            return;
        }
        int[] at = new int[2];
        root.getLocationOnScreen(at);
        int[] shift = placement.check(at[0], at[1], expected[0], expected[1], expectedRight);
        if (shift == null) {
            return;
        }
        Log.w(TAG, "Persistent vertical bar window moved by the system to " + at[0] + "," + at[1]
                + " (launcher window at " + params.x + "," + params.y + ", width " + root.getWidth()
                + "), put back at " + expected[0] + "," + expected[1] + " (shift " + shift[0] + "," + shift[1]
                + ", attempt " + placement.attempts() + ")");
        correction += shift[0];
        correctionY += shift[1];
        params.x += shift[0];
        params.y += shift[1];
        update();
    }

    /** A check after the window has been laid out for the frame that was just put. */
    private void checkPlacementSoon() {
        if (root != null) {
            root.post(this::checkPlacement);
        }
    }

    /** A background chosen while the window is up: the bar's, and the horizontal bar's in the corner. */
    void refreshBackgrounds() {
        if (barView != null) {
            applyBackground(barView);
        }
        if (cornerBackground != null) {
            cornerBackground.setImageDrawable(
                    BarBackground.horizontal(cornerBackground.getContext(), prefs, cornerOnTop));
        }
    }

    /** The colour of the arrow follows "Bar text and button color" (WidgetStyler). */
    void setArrowTint(int tint) {
        ViewTint.tintImage(arrow, tint);
    }

    /** The button's arrow points to the middle of the screen: turned on the right. */
    void setArrowRotation(float degrees) {
        if (arrow != null) {
            arrow.setRotation(degrees);
        }
    }

    void setShown(boolean value) {
        if (root == null) {
            return;
        }
        shown = value;
        drawerFading = false;
        root.animate().cancel();
        root.setAlpha(value ? 1f : 0f);
        BarWindows.applyRootVisibility(root);
        setTouchable(value);
    }

    /** The window's view: visible or not over the keyboard (BarWindows.applyRootVisibility). */
    void applyRootVisibility() {
        BarWindows.applyRootVisibility(root);
    }

    /**
     * The first step of putting the window away: it counts as put away and takes no touch at once, but is
     * still seen until {@link #finishPark()}, so that the first page can draw its own bar under it first
     * (PageBarSwap).
     */
    void park() {
        if (root == null) {
            return;
        }
        shown = false;
        setTouchable(false);
    }

    /**
     * The window fades with the app drawer (PersistentBarWindow.ALPHA_DRAWER_COMING, Workspace's drawer close): still
     * shown, so that the first
     * page's own bar stays hidden under it, but takes no touch from the first step on. Only while it is shown; a park
     * or a removal ends it.
     *
     * @return whether this was the first step of the fade
     */
    boolean fadeForDrawer(float alpha) {
        if (root == null || !shown) {
            return false;
        }
        boolean first = !drawerFading;
        if (first) {
            drawerFading = true;
            root.animate().cancel();
            setTouchable(false);
        }
        root.setAlpha(alpha);
        BarWindows.applyRootVisibility(root);
        return first;
    }

    /**
     * The end of the drawer's transition: a window still shown (the drawer did not come in after all) is whole again
     * and takes touches; a parked one stays as the park left it.
     *
     * @return whether the window had faded with the drawer
     */
    boolean endDrawerFade() {
        if (!drawerFading) {
            return false;
        }
        drawerFading = false;
        if (root != null && shown) {
            root.setAlpha(1f);
            BarWindows.applyRootVisibility(root);
            setTouchable(true);
        }
        return true;
    }

    /** The second step: the window is invisible, unless it was shown again since {@link #park()}. */
    void finishPark() {
        if (root == null || shown) {
            return;
        }
        root.animate().cancel();
        root.setAlpha(0f);
        BarWindows.applyRootVisibility(root);
    }

    /** Fades the button part (not the bar) with the bar's reveal and return. */
    void setButtonShown(boolean visible, long durationMs) {
        if (corner == null) {
            return;
        }
        corner.animate().cancel();
        float alpha = visible ? 1f : 0f;
        if (durationMs <= 0) {
            corner.setAlpha(alpha);
        } else {
            corner.animate().alpha(alpha).setDuration(durationMs).start();
        }
        corner.setClickable(visible);
    }

    /** The first page's list changed: the window's recycler follows it. */
    void rebindAdapter() {
        if (recycler == null) {
            return;
        }
        VerticalAppListAdapter adapter = launcher.mAppBars.mVerticalAppListAdapter;
        if (adapter != null && recycler.getAdapter() != adapter) {
            recycler.setAdapter(adapter);
        }
    }

    void remove() {
        if (root == null) {
            return;
        }
        View retired = root;
        clearWindow();
        try {
            windowManager.removeViewImmediate(retired);
        } catch (RuntimeException e) {
            Log.w(TAG, "Removing the vertical bar window failed", e);
        }
    }

    // The launcher shares this adapter with the inline bar. Drop its RecyclerView observer
    // even if addView failed or Android dismissed the sub-window itself.
    private void clearWindow() {
        root.animate().cancel();
        if (cornerAnimator != null) {
            cornerAnimator.cancel();
            cornerAnimator = null;
        }
        cornerInset = 0;
        cornerInsetTarget = 0;
        if (recycler != null) recycler.setAdapter(null);
        root = null;
        recycler = null;
        corner = null;
        arrow = null;
        barView = null;
        cornerBackground = null;
        params = null;
        shown = false;
        drawerFading = false;
    }

    private void setTouchable(boolean touchable) {
        if (params == null) {
            return;
        }
        int flags = touchable
                ? params.flags & ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                : params.flags | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        if (flags == params.flags) {
            return;
        }
        params.flags = flags;
        update();
    }

    private void update() {
        try {
            windowManager.updateViewLayout(root, params);
        } catch (RuntimeException e) {
            Log.w(TAG, "Updating the vertical bar window failed", e);
            return;
        }
        // The system lays the window out after this call: where it lies is looked at once that is done
        checkPlacementSoon();
    }
}

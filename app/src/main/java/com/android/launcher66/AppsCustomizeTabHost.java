package com.android.launcher66;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.FloatEvaluator;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TabHost;
import android.widget.TabWidget;
import android.widget.TextView;

import com.syu.ipc.data.FinalCanbus;
import com.syu.util.JLog;

import java.util.ArrayList;

public class AppsCustomizeTabHost extends TabHost implements LauncherTransitionable, TabHost.OnTabChangeListener, Insettable {
    private static final String APPS_TAB_TAG = "APPS";
    static final String LOG_TAG = "AppsCustomizeTabHost";
    private static final String WIDGETS_TAB_TAG = "WIDGETS";
    private FrameLayout mAnimationBuffer;
    private AppsCustomizePagedView mAppsCustomizePane;
    private LinearLayout mContent;
    private boolean mInTransition;
    private final Rect mInsets;
    private final LayoutInflater mLayoutInflater;
    private Runnable mRelayoutAndMakeVisible;
    private boolean mResetAfterTransition;
    private ViewGroup mTabs;
    private ViewGroup mTabsContainer;
    private boolean mTransitioningToWorkspace;
    /**
     * The drawer is drawn in the overlay above the PiP panes while it moves (DrawerOverlay, D-146), not here: it still
     * lies here and takes the touches.
     */
    private boolean mDrawnElsewhere;
    private boolean mInSlide;
    /** The mirror calls draw on its hardware canvas. */
    private boolean mDrawingOverlay;
    private int mDrawCount;

    int drawCount() {
        return mDrawCount;
    }

    public AppsCustomizeTabHost(Context context, AttributeSet attrs) {
        super(context, attrs);
        this.mInsets = new Rect();
        this.mLayoutInflater = LayoutInflater.from(context);
        this.mRelayoutAndMakeVisible = new Runnable() { 
            @Override
            public void run() {
                AppsCustomizeTabHost.this.mTabs.requestLayout();
                AppsCustomizeTabHost.this.mTabsContainer.setAlpha(1.0f);
            }
        };
    }

    void setContentTypeImmediate(AppsCustomizePagedView.ContentType type) {
        setOnTabChangedListener(null);
        onTabChangedStart();
        onTabChangedEnd(type);
        setCurrentTabByTag(getTabTagForContentType(type));
        setOnTabChangedListener(this);
    }

    /** The top of the system's insets the drawer's content lies under (for a log line). */
    int insetTop() {
        return mInsets.top;
    }

    @Override
    public void setInsets(Rect insets) {
        this.mInsets.set(insets);
        FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) this.mContent.getLayoutParams();
        flp.topMargin = insets.top;
        flp.bottomMargin = insets.bottom;
        flp.leftMargin = insets.left;
        flp.rightMargin = insets.right;
        this.mContent.setLayoutParams(flp);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        setup();
        ViewGroup tabsContainer = (ViewGroup) findViewById(R.id.tabs_container);
        TabWidget tabs = getTabWidget();
        final AppsCustomizePagedView appsCustomizePane = (AppsCustomizePagedView) findViewById(R.id.apps_customize_pane_content);
        this.mTabs = tabs;
        this.mTabsContainer = tabsContainer;
        this.mAppsCustomizePane = appsCustomizePane;
        this.mAnimationBuffer = (FrameLayout) findViewById(R.id.animation_buffer);
        this.mContent = (LinearLayout) findViewById(R.id.apps_customize_content);
        if (tabs == null || this.mAppsCustomizePane == null) {
            throw new Resources.NotFoundException();
        }
        TabContentFactory contentFactory = new TabContentFactory() { 
            @Override
            public View createTabContent(String tag) {
                return appsCustomizePane;
            }
        };
        String label = getContext().getString(R.string.all_apps_button_label);
        TextView tabView = (TextView) this.mLayoutInflater.inflate(R.layout.tab_widget_indicator, (ViewGroup) tabs, false);
        tabView.setText(label);
        tabView.setContentDescription(label);
        tabView.setWidth(FinalCanbus.CAR_WC1_MZD6);
        tabView.setTextSize(20.0f);
        addTab(newTabSpec(APPS_TAB_TAG).setIndicator(tabView).setContent(contentFactory));
        String label2 = getContext().getString(R.string.widgets_tab_label);
        TextView tabView2 = (TextView) this.mLayoutInflater.inflate(R.layout.tab_widget_indicator, (ViewGroup) tabs, false);
        tabView2.setWidth(FinalCanbus.CAR_WC1_MZD6);
        tabView2.setText(label2);
        tabView2.setTextSize(20.0f);
        tabView2.setContentDescription(label2);
        addTab(newTabSpec(WIDGETS_TAB_TAG).setIndicator(tabView2).setContent(contentFactory));
        setOnTabChangedListener(this);
        AppsCustomizeTabKeyEventListener keyListener = new AppsCustomizeTabKeyEventListener();
        View lastTab = tabs.getChildTabViewAt(tabs.getTabCount() - 1);
        lastTab.setOnKeyListener(keyListener);
        View shopButton = findViewById(R.id.market_button);
        shopButton.setOnKeyListener(keyListener);
        this.mTabsContainer.setAlpha(0.0f);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        boolean remeasureTabWidth = this.mTabs.getLayoutParams().width <= 0;
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        if (remeasureTabWidth) {
            int contentWidth = this.mAppsCustomizePane.getPageContentWidth();
            if (contentWidth > 0 && this.mTabs.getLayoutParams().width != contentWidth) {
                this.mTabs.getLayoutParams().width = contentWidth;
                this.mRelayoutAndMakeVisible.run();
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (this.mInTransition && this.mTransitioningToWorkspace) {
            // A closing takes the touches from the drawer, except the swipe down that moves it (D-145): the list or the
            // pages follow it to its end, as the finger may bring the drawer back
            if (getContext() instanceof Launcher && ((Launcher) getContext()).allAppsFollowing()) {
                return super.onInterceptTouchEvent(ev);
            }
            return true;
        }
        return super.onInterceptTouchEvent(ev);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (this.mInTransition && this.mTransitioningToWorkspace) {
            return super.onTouchEvent(event);
        }
        if (event.getY() < this.mAppsCustomizePane.getBottom()) {
            return true;
        }
        return super.onTouchEvent(event);
    }

    
    public void onTabChangedStart() {
    }

    
    public void reloadCurrentPage() {
        mAppsCustomizePane.loadAssociatedPages(mAppsCustomizePane.getCurrentPage());
        mAppsCustomizePane.requestFocus();
    }

    
    public void onTabChangedEnd(AppsCustomizePagedView.ContentType type) {
        JLog.getInstance().i("onTabChangedEnd");
        mAppsCustomizePane.setContentType(type);
    }

    @Override
    public void onTabChanged(String tabId) {
        JLog.getInstance().i("onTabChanged");
        final AppsCustomizePagedView.ContentType type = getContentTypeForTabTag(tabId);
        Resources res = getResources();
        final int duration = res.getInteger(R.integer.config_tabTransitionDuration);
        post(new Runnable() { 
            @Override
            public void run() {
                if (AppsCustomizeTabHost.this.mAppsCustomizePane.getMeasuredWidth() <= 0 || AppsCustomizeTabHost.this.mAppsCustomizePane.getMeasuredHeight() <= 0) {
                    AppsCustomizeTabHost.this.reloadCurrentPage();
                    return;
                }
                int[] visiblePageRange = new int[2];
                AppsCustomizeTabHost.this.mAppsCustomizePane.getVisiblePages(visiblePageRange);
                if (visiblePageRange[0] == -1 && visiblePageRange[1] == -1) {
                    AppsCustomizeTabHost.this.reloadCurrentPage();
                    return;
                }
                ArrayList<View> visiblePages = new ArrayList<>();
                for (int i = visiblePageRange[0]; i <= visiblePageRange[1]; i++) {
                    visiblePages.add(AppsCustomizeTabHost.this.mAppsCustomizePane.getPageAt(i));
                }
                AppsCustomizeTabHost.this.mAnimationBuffer.scrollTo(AppsCustomizeTabHost.this.mAppsCustomizePane.getScrollX(), 0);
                for (int i2 = visiblePages.size() - 1; i2 >= 0; i2--) {
                    View child = visiblePages.get(i2);
                    if (child instanceof AppsCustomizeCellLayout) {
                        ((AppsCustomizeCellLayout) child).resetChildrenOnKeyListeners();
                    } else if (child instanceof PagedViewGridLayout) {
                        ((PagedViewGridLayout) child).resetChildrenOnKeyListeners();
                    }
                    PagedViewWidget.setDeletePreviewsWhenDetachedFromWindow(false);
                    AppsCustomizeTabHost.this.mAppsCustomizePane.removeView(child);
                    PagedViewWidget.setDeletePreviewsWhenDetachedFromWindow(true);
                    AppsCustomizeTabHost.this.mAnimationBuffer.setAlpha(1.0f);
                    AppsCustomizeTabHost.this.mAnimationBuffer.setVisibility(View.VISIBLE);
                    FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(child.getMeasuredWidth(), child.getMeasuredHeight());
                    p.setMargins(child.getLeft(), child.getTop(), 0, 0);
                    AppsCustomizeTabHost.this.mAnimationBuffer.addView(child, p);
                }
                AppsCustomizeTabHost.this.onTabChangedStart();
                AppsCustomizeTabHost.this.onTabChangedEnd(type);
                ObjectAnimator outAnim = LauncherAnimUtils.ofFloat(AppsCustomizeTabHost.this.mAnimationBuffer, "alpha", 0.0f);
                outAnim.addListener(new AnimatorListenerAdapter() { 
                    private void clearAnimationBuffer() {
                        AppsCustomizeTabHost.this.mAnimationBuffer.setVisibility(View.GONE);
                        PagedViewWidget.setRecyclePreviewsWhenDetachedFromWindow(false);
                        AppsCustomizeTabHost.this.mAnimationBuffer.removeAllViews();
                        PagedViewWidget.setRecyclePreviewsWhenDetachedFromWindow(true);
                    }

                    @Override
                    public void onAnimationEnd(Animator animation) {
                        clearAnimationBuffer();
                    }

                    @Override
                    public void onAnimationCancel(Animator animation) {
                        clearAnimationBuffer();
                    }
                });
                ObjectAnimator inAnim = LauncherAnimUtils.ofFloat(AppsCustomizeTabHost.this.mAppsCustomizePane, "alpha", 1.0f);
                inAnim.addListener(new AnimatorListenerAdapter() { 
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        AppsCustomizeTabHost.this.reloadCurrentPage();
                    }
                });
                AnimatorSet animSet = LauncherAnimUtils.createAnimatorSet();
                animSet.playTogether(outAnim, inAnim);
                animSet.setDuration(duration);
                animSet.start();
            }
        });
    }

    public void setCurrentTabFromContent(AppsCustomizePagedView.ContentType type) {
        setOnTabChangedListener(null);
        setCurrentTabByTag(getTabTagForContentType(type));
        setOnTabChangedListener(this);
    }

    public AppsCustomizePagedView.ContentType getContentTypeForTabTag(String tag) {
        if (tag.equals(APPS_TAB_TAG)) {
            return AppsCustomizePagedView.ContentType.Applications;
        }
        if (tag.equals(WIDGETS_TAB_TAG)) {
            return AppsCustomizePagedView.ContentType.Widgets;
        }
        return AppsCustomizePagedView.ContentType.Applications;
    }

    public String getTabTagForContentType(AppsCustomizePagedView.ContentType type) {
        if (type == AppsCustomizePagedView.ContentType.Applications) {
            return APPS_TAB_TAG;
        }
        if (type == AppsCustomizePagedView.ContentType.Widgets) {
            return WIDGETS_TAB_TAG;
        }
        return APPS_TAB_TAG;
    }

    @Override
    public int getDescendantFocusability() {
        if (getVisibility() != View.VISIBLE) {
            return 393216;
        }
        return super.getDescendantFocusability();
    }

    void reset() {
        if (!this.mInTransition) {
            this.mAppsCustomizePane.reset();
        }
    }

    private void enableAndBuildHardwareLayer() {
        if (isHardwareAccelerated()) {
            setLayerType(View.LAYER_TYPE_HARDWARE, null);
            
            // Build layer after view is properly laid out
            post(new Runnable() {
                @Override
                public void run() {
                    if (!mDrawnElsewhere && !mInSlide && getWindowToken() != null &&
                        getVisibility() == View.VISIBLE && 
                        getWidth() > 0 && 
                        getHeight() > 0) {
                        buildLayer();
                    }
                }
            });
        }
    }

    @Override
    public View getContent() {
        return this.mContent;
    }

    private DrawerWallpaper mWallpaper;
    private DrawerWallpaper.Backdrop mHandoff;
    private ValueAnimator mHandoffFade;
    private int mHandoffAlpha;

    void setDrawerWallpaper(DrawerWallpaper wallpaper) {
        mWallpaper = wallpaper;
        invalidate();
    }

    void holdBackdrop(DrawerWallpaper.Backdrop backdrop) {
        clearHandoff();
        mHandoff = backdrop;
        mHandoffAlpha = 255;
        invalidate();
    }

    void fadeBackdrop() {
        if (mHandoff == null) return;
        if (mWallpaper != null && mHandoff == mWallpaper.staticBackdrop()) {
            // Both windows draw the same bitmap. Fading it would reveal Android's differently
            // composited wallpaper and change the brightness even after the icons stopped.
            clearHandoff();
            return;
        }
        mHandoffFade = ValueAnimator.ofInt(255, 0).setDuration(160);
        mHandoffFade.addUpdateListener(a -> {
            mHandoffAlpha = (int) a.getAnimatedValue();
            invalidate();
        });
        mHandoffFade.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (animation == mHandoffFade) {
                    mHandoff = null;
                    mHandoffFade = null;
                    invalidate();
                }
            }
        });
        mHandoffFade.start();
    }

    void clearHandoff() {
        if (mHandoffFade != null) mHandoffFade.cancel();
        if (mHandoff != null) {
            mHandoff = null;
            invalidate();
        }
    }

    /** Whether the drawer is drawn in the overlay above the panes instead of here (DrawerOverlay, D-146). */
    void setDrawnElsewhere(boolean elsewhere) {
        if (mDrawnElsewhere != elsewhere) {
            mDrawnElsewhere = elsewhere;
            invalidate();
        }
    }

    /** Draws directly into the overlay, including while normal drawing is suppressed. */
    void drawForOverlay(Canvas canvas) {
        mDrawingOverlay = true;
        try {
            draw(canvas);
        } finally {
            mDrawingOverlay = false;
        }
    }

    @Override
    public void draw(Canvas canvas) {
        if (mDrawnElsewhere && !mDrawingOverlay) {
            return;
        }
        super.draw(canvas);
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        // A view group with nothing of its own to draw is drawn from here alone
        if (mDrawnElsewhere && !mDrawingOverlay) {
            return;
        }
        if (!mDrawingOverlay) {
            // A close leaves the stationary drawer visible until the overlay's first frame.
            if (mWallpaper != null && (!mInSlide || getTranslationY() == 0f)) {
                DrawerWallpaper.Backdrop image = mWallpaper.staticBackdrop();
                if (image != null && image != mHandoff) image.draw(canvas, getWidth(), getHeight(), 0);
            }
            if (mHandoff != null) mHandoff.draw(canvas, getWidth(), getHeight(), 0, mHandoffAlpha);
        }
        super.dispatchDraw(canvas);
        if (!mDrawingOverlay) mDrawCount++;
    }

    @Override
    public void onLauncherTransitionPrepare(Launcher l, boolean animated, boolean toWorkspace) {
        long started = android.os.SystemClock.uptimeMillis();
        this.mAppsCustomizePane.onLauncherTransitionPrepare(l, animated, toWorkspace);
        this.mInTransition = true;
        this.mTransitioningToWorkspace = toWorkspace;
        if (toWorkspace) {
            if (l == null || !l.drawerSliding()) revealWorkspace();
        } else {
            this.mContent.setVisibility(View.VISIBLE);
            // The pages only when the pager shows them: under a list they stay empty frames (syncPageItems), and
            // going through them is work done before the drawer slides in
            if (this.mAppsCustomizePane.pagerShown()) {
                this.mAppsCustomizePane.loadAssociatedPages(this.mAppsCustomizePane.getCurrentPage(), true);
            }
            mOpenPreparedAt = started;
            mOpenPreparedIn = android.os.SystemClock.uptimeMillis() - started;
        }
        if (this.mResetAfterTransition) {
            this.mAppsCustomizePane.reset();
            this.mResetAfterTransition = false;
        }
    }

    @Override
    public void onLauncherTransitionStart(Launcher l, boolean animated, boolean toWorkspace) {
        mInSlide = l != null && l.drawerSliding();
        if (animated && !mInSlide) {
            enableAndBuildHardwareLayer();
        }
        if (!toWorkspace && mOpenPreparedAt > 0) {
            mOpenStartedAfter = android.os.SystemClock.uptimeMillis() - mOpenPreparedAt;
        }
    }

    /** When the drawer's opening was prepared, how long that took, and when its animation started after that. */
    private long mOpenPreparedAt;
    private long mOpenPreparedIn;
    private long mOpenStartedAfter = -1;

    @Override
    public void onLauncherTransitionStep(Launcher l, float t) {
    }

    @Override
    public void onLauncherTransitionEnd(Launcher l, boolean animated, boolean toWorkspace) {
        this.mAppsCustomizePane.onLauncherTransitionEnd(l, animated, toWorkspace);
        this.mInTransition = false;
        if (animated && !mInSlide) {
            setLayerType(View.LAYER_TYPE_NONE, null);
        }
        mInSlide = false;
        if (!toWorkspace) {
            if (this.mAppsCustomizePane.pagerShown()) {
                this.mAppsCustomizePane.loadAssociatedPages(this.mAppsCustomizePane.getCurrentPage());
            }
            setVisibilityOfSiblingsWithLowerZOrder(4);
            if (mOpenPreparedAt > 0) {
                // To measure on the A55 what is left of the slow opening (the owner, 2026-12-02)
                android.util.Log.d(LOG_TAG, "Drawer opened: prepared in " + mOpenPreparedIn + " ms, animation from "
                        + mOpenStartedAfter + " ms, in at " + (android.os.SystemClock.uptimeMillis() - mOpenPreparedAt)
                        + " ms" + (animated ? "" : " (not animated)"));
                mOpenPreparedAt = 0;
                mOpenStartedAfter = -1;
            }
        }
    }

    void revealWorkspace() {
        setVisibilityOfSiblingsWithLowerZOrder(View.VISIBLE);
    }

    private void setVisibilityOfSiblingsWithLowerZOrder(int visibility) {
        ViewGroup parent = (ViewGroup) getParent();
        if (parent != null) {
            Launcher launcher = (Launcher) getContext();
            View overviewPanel = launcher.getOverviewPanel();
            int count = parent.getChildCount();
            if (!isChildrenDrawingOrderEnabled()) {
                for (int i = 0; i < count; i++) {
                    View child = parent.getChildAt(i);
                    if (child != this) {
                        if (launcher.mHotseat != child || LauncherApplication.sApp.getResources().getBoolean(R.bool.apps_hotseat_hide)) {
                            if (child.getVisibility() != View.GONE && child != overviewPanel) {
                                child.setVisibility(visibility);
                            }
                        } else {
                            return;
                        }
                    } else {
                        return;
                    }
                }
                return;
            }
            throw new RuntimeException("Failed; can't get z-order of views");
        }
    }

    public void onWindowVisible() {
        Launcher launcher = Launcher.getLauncher();
        if (launcher != null && launcher.isReturningHomeFromAllApps()) {
            return;
        }
        if (getVisibility() == View.VISIBLE) {
            this.mContent.setVisibility(View.VISIBLE);
            this.mAppsCustomizePane.loadAssociatedPages(this.mAppsCustomizePane.getCurrentPage(), true);
            this.mAppsCustomizePane.loadAssociatedPages(this.mAppsCustomizePane.getCurrentPage());
        }
    }

    public void onTrimMemory() {
        this.mContent.setVisibility(View.GONE);
        this.mAppsCustomizePane.clearAllWidgetPages();
    }

    boolean isTransitioning() {
        return this.mInTransition;
    }

    void alphaAnmi() {
        setBackgroundColor(Color.argb(0, 0, 0, 0));
        float finalAlpha = getResources().getInteger(R.integer.config_appsCustomizeSpringLoadedBgAlpha) / 100.0f;
        ValueAnimator bgAnimator = ValueAnimator.ofObject(new FloatEvaluator(), Float.valueOf(0.0f), Float.valueOf(finalAlpha));
        bgAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { 
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                int alpha = (int) (((Float) animation.getAnimatedValue()).floatValue() * 255.0f);
                AppsCustomizeTabHost.this.setBackgroundColor(Color.argb(alpha, 0, 0, 0));
            }
        });
        bgAnimator.setStartDelay(300L);
        bgAnimator.setDuration(1000L);
        bgAnimator.start();
    }
}

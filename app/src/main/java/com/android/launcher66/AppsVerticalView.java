package com.android.launcher66;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * The app drawer scrolling vertically (the owner, 2026-11-25, the default): the apps in the columns of "App drawer: Columns",
 * as many rows in view as "Rows" says, in one list that scrolls, with the fast scroller of the letters ({@link LetterScroller})
 * on its right. A row is never lower than an icon with its name and the drawer's gap below it ({@link DrawerRows}): where
 * "Rows" leaves less, fewer rows are in view and the list scrolls further (the owner, 2026-12-03, on the 7862).
 *
 * <p>It shows what the pager shows, the same icons ({@code apps_customize_application}, {@code PagedViewIcon}) in the same
 * look and text size, from the same list (AppsCustomizePagedView keeps the one source, sorted). A tap and a long press are
 * the pager's: this view only passes them on ({@link Host}), so the drag to the home screen is the one the pager has.
 * Main thread.
 */
public final class AppsVerticalView extends FrameLayout {

    /** What the pager does with the icons of this list. */
    interface Host {
        void onIconClick(View icon);

        boolean onIconLongClick(View icon);

        void onIconTouch(View icon, android.view.MotionEvent event);

        PagedViewIcon.PressedCallback pressedCallback();
    }

    /** How an item view is made and filled: the pager's icon, or another in a test. */
    interface IconBinder {
        View create(ViewGroup parent);

        void bind(View icon, AppInfo info, Host host);
    }

    private final LetterScroller mScroller;
    private Grid mList;
    private Grid mNeighbour;
    private int mNeighbourDirection;
    private int mSettlingDirection;
    private final List<String> mTitles = new ArrayList<>();
    private Host mHost;
    private IconBinder mBinder = new PagerIcons();
    private int mColumns = 4;
    private int mRows = 7;
    /** An icon with its name as it is drawn, measured on the first icon bound; 0 until then. */
    private int mContentHeight;
    /** The drawer's gap (DrawerTopGeometry), below the name of each row. */
    private int mRowGap;
    private int mLabelGap;
    private float mLabelSizeSp;
    private int mRoomHeight;
    /** The last line logged about raised rows, so that it is logged once per change. */
    private String mRowsLogged;

    public AppsVerticalView(Context context) {
        this(context, null);
    }

    public AppsVerticalView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setClipChildren(false);
        mRowGap = AppSearchBar.topGeometry(context).gap();
        mList = new Grid(null);
        addView(mList, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        mScroller = new LetterScroller(context);
        mScroller.setListener(this::scrollToFraction);
        addView(mScroller, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.END));
        setContentPadding(0, 0, 0, 0);
    }

    /** Both grids can become the active list. Only the active one drives the letter scroller. */
    private final class Grid extends RecyclerView {
        final GridLayoutManager manager = new GridLayoutManager(getContext(), mColumns);
        final List<AppInfo> apps = new ArrayList<>();
        final GridAdapter icons = new GridAdapter(apps);
        List<Object> shown;

        Grid(List<AppInfo> initial) {
            super(AppsVerticalView.this.getContext());
            if (initial != null) {
                apps.addAll(initial);
                shown = signature(apps);
            }
            setLayoutManager(manager);
            setItemAnimator(null);
            setAdapter(icons);
            setClipToPadding(false);
            setOverScrollMode(OVER_SCROLL_NEVER);
            setHasFixedSize(true);
            addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override public void onScrolled(@NonNull RecyclerView view, int dx, int dy) {
                    if (view == mList) followList();
                }
            });
            addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                if (v == mList) followList();
            });
        }
    }

    void setHost(Host host) {
        mHost = host;
    }

    /**
     * What the drawer's tabs ask of a sideways swipe on the list (F6): the list follows the finger, the strip's underline
     * with it; a swipe that is long enough, or a fling, changes the tab and the new tab's list comes in from the other side.
     */
    interface TabSwipe {
        /** Whether swipes change the tab now (there is a strip of two tabs or more). */
        boolean canSwipe();

        /** Whether there is a tab that way: +1 the next one, -1 the previous one. */
        boolean hasTab(int direction);

        List<AppInfo> appsForSwipe(int direction);

        /** The list is dragged: {@code fraction} of its width, positive to the right. */
        void onSwipeProgress(float fraction);

        /** The swipe ended on another tab; the drawer shows it, and the list comes in. */
        void onSwipeCommit(int direction);

        /** The swipe ended on the same tab. */
        void onSwipeCancel();
    }

    private TabSwipe mTabSwipe;
    private float mDownX;
    private float mDownY;
    private long mDownTime;
    private boolean mSwiping;
    private boolean mSwipeBlocked;
    private VelocityTracker mVelocity;
    private int mSlop = -1;

    void setTabSwipe(TabSwipe swipe) {
        mTabSwipe = swipe;
    }

    // ---- a swipe down with the list at its top closes the drawer

    private Runnable mDismiss;
    private boolean mDismissArmed;
    /**
     * Where the touch came down, on the screen: the drawer goes down with the finger while it follows it (D-145), so the
     * finger stays at one place of this view, and a swipe judged on the view's own coordinates never closed the drawer
     * (the owner's A55, 2026-12-15).
     */
    private float mDismissDownX;
    private float mDismissDownY;
    private long mDismissDownTime;

    /** What a swipe down from the top of the list does: the drawer closes (the pager decides if it may). */
    void setDismissListener(Runnable dismiss) {
        mDismiss = dismiss;
    }

    /** The drawer moved by a swipe down from the top of the list (D-145; the pager's, through the Launcher). */
    interface CloseDrag {
        /** The swipe down began (DrawerSwipeDismiss.startsFollow): the drawer follows the finger; false where it cannot. */
        boolean begin(float rawY, long time);

        /** A move or the end of it (MotionEvent's masked action). */
        void follow(MotionEvent event);
    }

    private CloseDrag mCloseDrag;
    /** The rest of the touch moves the drawer: the list gets none of it. */
    private boolean mClosing;
    private DrawerSwipeDismiss mCloseFallback;

    void setCloseDrag(CloseDrag drag) {
        mCloseDrag = drag;
    }

    /**
     * A swipe down from the top of the list moves the drawer from the move that makes it one (D-145): the list gets a
     * cancel, and the rest of the touch goes to the drawer. True when this event was the drawer's.
     */
    private boolean followClose(MotionEvent ev, int action) {
        if (mClosing) {
            boolean ends = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
            if (action == MotionEvent.ACTION_MOVE || ends) {
                mCloseDrag.follow(ev);
            }
            if (ends) {
                mClosing = false;
            }
            return true;
        }
        if ((action != MotionEvent.ACTION_MOVE && action != MotionEvent.ACTION_UP)
                || !mDismissArmed || mCloseFallback != null || mSwiping
                || mList.canScrollVertically(-1)) {
            return false;
        }
        if (mSlop < 0) {
            mSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        }
        if (!DrawerSwipeDismiss.startsFollow(ev.getRawX() - mDismissDownX, ev.getRawY() - mDismissDownY, mSlop)) {
            return false;
        }
        if (mCloseDrag == null || !mCloseDrag.begin(mDismissDownY, mDismissDownTime)) {
            mCloseFallback = new DrawerSwipeDismiss(true, mDismissDownY, mDismissDownTime, getRootView().getHeight());
            return false;
        }
        // A short flick may first leave the slop on UP. Cancel the icon before releasing the drawer.
        mClosing = action != MotionEvent.ACTION_UP;
        mDismissArmed = false;
        MotionEvent cancel = MotionEvent.obtain(ev);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        super.dispatchTouchEvent(cancel);
        cancel.recycle();
        mCloseDrag.follow(ev);
        return true;
    }

    /**
     * Watches the touch without taking it (the list scrolls, the icons click as before). A swipe closes the drawer only if
     * the list was at its top when the finger came down: a swipe that scrolled the list up to its top does not, the next
     * one does. A touch on the letters, a second finger and a sideways swipe never do.
     *
     * <p>Such a swipe moves the drawer with the finger from the move past the slop ({@link CloseDrag}, D-145); where
     * the drawer cannot follow, it closes the drawer at the lift, as before.
     */
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        // Finish an interrupted transition before hit testing or checking the scroll position.
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN && mNeighbour != null) finishSlide();
        if (mDismiss == null) {
            return super.dispatchTouchEvent(ev);
        }
        int action = ev.getActionMasked();
        boolean atTop = false;
        if (action == MotionEvent.ACTION_DOWN) {
            // before the list gets the touch: a fling it is in goes on until then
            atTop = !mList.canScrollVertically(-1);
            mClosing = false;
            mCloseFallback = null;
        } else if (followClose(ev, action)) {
            return true;
        }
        boolean handled = super.dispatchTouchEvent(ev);
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                boolean onLetters = mScroller.isTouching() || (mScroller.getVisibility() == VISIBLE
                        && ev.getX() >= getWidth() - (int) mScroller.band());
                mDismissArmed = atTop && !onLetters;
                mDismissDownX = ev.getRawX();
                mDismissDownY = ev.getRawY();
                mDismissDownTime = ev.getEventTime();
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                mDismissArmed = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (mSwiping || mList.canScrollVertically(-1)) {
                    mDismissArmed = false;
                } else if (mCloseFallback != null) {
                    mCloseFallback.track(ev);
                }
                break;
            case MotionEvent.ACTION_UP:
                if (mDismissArmed && mCloseFallback != null) {
                    mDismissArmed = false;
                    mCloseFallback.track(ev);
                    if (mCloseFallback.commits(getResources().getDisplayMetrics().density)) mDismiss.run();
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                mDismissArmed = false;
                break;
            default:
                break;
        }
        return handled;
    }

    private void track(MotionEvent ev) {
        if (mVelocity == null) {
            mVelocity = VelocityTracker.obtain();
        }
        mVelocity.addMovement(ev);
    }

    private void endTracking() {
        if (mVelocity != null) {
            mVelocity.recycle();
            mVelocity = null;
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (mTabSwipe == null) {
            return false;
        }
        if (mSlop < 0) {
            mSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        }
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownX = ev.getX();
                mDownY = ev.getY();
                mDownTime = ev.getEventTime();
                mSwiping = false;
                // a touch that starts on the letters is theirs: they forbid the interception on their own touch down
                mSwipeBlocked = !mTabSwipe.canSwipe();
                endTracking();
                track(ev);
                break;
            case MotionEvent.ACTION_MOVE:
                if (!mSwipeBlocked && !mSwiping) {
                    track(ev);
                    if (DrawerTabGeometry.sideways(ev.getX() - mDownX, ev.getY() - mDownY, mSlop)) {
                        mSwiping = true;
                        slide(ev.getX() - mDownX);
                        if (getParent() != null) {
                            getParent().requestDisallowInterceptTouchEvent(true);
                        }
                        return true;
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!mSwiping) {
                    endTracking();
                }
                break;
            default:
                break;
        }
        return mSwiping;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (!mSwiping) {
            if (mTabSwipe == null || mSwipeBlocked) return super.onTouchEvent(ev);
            // A second gesture can start before the new grid has had its first layout.
            // If no child took DOWN, we receive the rest directly, without interception.
            if (ev.getActionMasked() != MotionEvent.ACTION_DOWN) onInterceptTouchEvent(ev);
            return true;
        }
        track(ev);
        float dx = ev.getX() - mDownX;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                slide(dx);
                break;
            case MotionEvent.ACTION_UP:
                mVelocity.computeCurrentVelocity(1000);
                // the speed at the lift, or the average one of the whole swipe when that is the greater
                float atLift = mVelocity.getXVelocity();
                float average = dx / Math.max(1L, ev.getEventTime() - mDownTime) * 1000f;
                finishSwipe(dx, Math.abs(atLift) >= Math.abs(average) ? atLift : average);
                break;
            case MotionEvent.ACTION_CANCEL:
                finishSwipe(0f, 0f);
                break;
            default:
                break;
        }
        return true;
    }

    // Both grids use the same icon binder and geometry. Only bind the visible rows of the neighbour.
    private void slide(float dx) {
        int width = Math.max(1, getWidth());
        int direction = dx < 0 ? 1 : -1;
        if (dx == 0 || (direction != mNeighbourDirection && !mTabSwipe.hasTab(direction))) direction = 0;
        if (direction != mNeighbourDirection) {
            if (mNeighbour != null) removeView(mNeighbour);
            mNeighbour = null;
            mNeighbourDirection = direction;
            if (direction != 0) {
                mNeighbour = new Grid(mTabSwipe.appsForSwipe(direction));
                mNeighbour.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                mNeighbour.setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
                mNeighbour.setPadding(mList.getPaddingLeft(), mList.getPaddingTop(),
                        mList.getPaddingRight(), mList.getPaddingBottom());
                addView(mNeighbour, 1, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            }
        }
        float offset = direction == 0 ? 0f : Math.max(-width, Math.min(width, dx));
        mList.setTranslationX(offset);
        if (mNeighbour != null) mNeighbour.setTranslationX(offset + direction * width);
        mTabSwipe.onSwipeProgress(offset / width);
    }

    private void finishSlide() {
        int direction = mSettlingDirection;
        if (direction == 0 || direction != mNeighbourDirection || !mTabSwipe.hasTab(direction)) {
            resetSlide();
            if (direction != 0) mTabSwipe.onSwipeCancel();
            return;
        }

        // Keep the grid already on screen. The pager calls setApps again on commit,
        // so retain its bind-time signature to detect changes made during the swipe.
        Grid old = mList;
        mSettlingDirection = 0;
        mList = mNeighbour;
        mNeighbour = null;
        mNeighbourDirection = 0;
        old.animate().cancel();
        mList.animate().cancel();
        mList.setTranslationX(0f);
        mList.setImportantForAccessibility(old.getImportantForAccessibility());
        mList.setDescendantFocusability(old.getDescendantFocusability());
        removeView(old);
        updateTitles();
        followList();
        mTabSwipe.onSwipeCommit(direction);
    }

    private void resetSlide() {
        mSettlingDirection = 0;
        mList.animate().cancel();
        mList.setTranslationX(0f);
        if (mNeighbour != null) {
            mNeighbour.animate().cancel();
            removeView(mNeighbour);
            mNeighbour = null;
            mNeighbourDirection = 0;
        }
    }

    @Override protected void onDetachedFromWindow() {
        resetSlide();
        endTracking();
        mSwiping = false;
        super.onDetachedFromWindow();
    }

    void finishSwipe(float dx, float vx) {
        mSwiping = false;
        endTracking();
        final int width = Math.max(1, getWidth());
        float flingMin = 600f * getResources().getDisplayMetrics().density;
        final int direction = DrawerTabGeometry.swipeDirection(dx, vx, width, flingMin);
        boolean commit = direction != 0 && mTabSwipe.hasTab(direction);
        if (commit && direction != mNeighbourDirection) slide(-direction * Math.abs(dx));
        if (!commit) mTabSwipe.onSwipeCancel();
        mSettlingDirection = commit ? direction : 0;
        if (isAttachedToWindow() && mNeighbour != null) {
            float target = commit ? -direction * width : 0f;
            mNeighbour.animate().translationX(target + mNeighbourDirection * width).setDuration(140).start();
            Grid incoming = mNeighbour;
            mList.animate().translationX(target).setDuration(140).withEndAction(() -> {
                if (incoming == mNeighbour) finishSlide();
            }).start();
        } else {
            finishSlide();
        }
    }

    private void refreshGrids() {
        mList.icons.notifyDataSetChanged();
        if (mNeighbour != null) mNeighbour.icons.notifyDataSetChanged();
    }

    void setBinder(IconBinder binder) {
        mBinder = binder;
        refreshGrids();
    }

    /** Puts the look of the page "Folders" on the drawer's folders (DrawerFolderStyles), after their usual bind. */
    interface FolderStyle {
        void apply(PagedViewIcon folder);

        /** How much more room than the icons' names the folders' names need, px ({@code gap}: DrawerFolderLook.extraRoom). */
        int extraRoom(int gap);
    }

    /** What the rows are higher by for the folders' names, px. */
    private int mFolderRoom;

    /**
     * The folders have this look from now on, null for their usual one. Nobody calls it while the launcher starts. Only the
     * folders are bound again, so that the next opening of the drawer has no more to do than before, unless their names
     * need higher rows.
     */
    void setFolderStyle(FolderStyle style) {
        mBinder = style == null ? new PagerIcons() : new StyledIcons(style);
        int room = style == null ? 0 : style.extraRoom(mLabelGap);
        if (room != mFolderRoom) {
            mFolderRoom = room;
            mContentHeight = 0;
            refreshGrids();
            return;
        }
        bindFoldersAgain(mList);
        if (mNeighbour != null) bindFoldersAgain(mNeighbour);
    }

    private static void bindFoldersAgain(Grid grid) {
        for (int i = 0; i < grid.apps.size(); i++) {
            if (grid.apps.get(i) instanceof DrawerFolderItem) grid.icons.notifyItemChanged(i);
        }
    }

    /** The columns and the rows in view ("App drawer: Columns" and "Rows"). */
    void setGrid(int columns, int rows) {
        int c = Math.max(1, columns);
        int r = Math.max(1, rows);
        if (c != mColumns || r != mRows) {
            mColumns = c;
            mRows = r;
            mContentHeight = 0;
            mList.manager.setSpanCount(c);
            if (mNeighbour != null) mNeighbour.manager.setSpanCount(c);
            refreshGrids();
        }
    }

    /**
     * The padding of the list, as the pages of the pager have theirs, but its sides never narrower than the scroller's band
     * and the same on both (ScrollerSize.sidePadding): the scroller lay on the names of the last column (the owner,
     * 2026-12-03), and the grid stays in the middle under the search bar and the tabs.
     */
    void setContentPadding(int left, int top, int right, int bottom) {
        baseSide = ScrollerSize.sidePadding(left, right, mScroller.band());
        baseTop = top;
        baseBottom = bottom;
        applyContentPadding(getWidth(), getHeight());
        // The pager comes here after every change of the drawer's settings
        boolean wanted = HomePrefs.of(getContext()).getBoolean(
                com.android.launcher66.settings.Keys.DRAWER_SCROLLBAR, true);
        if (wanted != mScrollerWanted) {
            mScrollerWanted = wanted;
            followList();
        }
    }

    /**
     * "App drawer: Scroll bar" (the owner, 2026-12-22): off, the letters are never shown and take no touch. The list keeps
     * its sides, which the drawer's pages have as well, so the icons stay where they are.
     */
    private boolean mScrollerWanted = true;

    private int baseSide, baseTop, baseBottom;

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        applyContentPadding(w, h);
    }

    private void applyContentPadding(int width, int height) {
        android.content.SharedPreferences prefs = HomePrefs.of(getContext());
        GridMargins.Sides margins = GridMargins.sides(prefs, GridMargins.DRAWER);
        int left = baseSide + GridMargins.pixels(width - 2 * baseSide, margins.left());
        int top = baseTop + GridMargins.pixels(height - baseTop - baseBottom, margins.top());
        int right = baseSide + GridMargins.pixels(width - 2 * baseSide, margins.right());
        int bottom = baseBottom + GridMargins.pixels(height - baseTop - baseBottom, margins.bottom());
        mList.setPadding(left, top, right, bottom);
        if (mNeighbour != null) {
            mNeighbour.setPadding(left, top, right, bottom);
        }
    }

    void setLabelLayout(float textSizeSp, DrawerBadgeRoom room) {
        if (mLabelSizeSp != textSizeSp || mLabelGap != room.labelGap || mRowGap != room.rowGap) {
            mLabelSizeSp = textSizeSp;
            mLabelGap = room.labelGap;
            mRowGap = room.rowGap;
            mContentHeight = 0;
            refreshGrids();
        }
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int room = MeasureSpec.getSize(heightSpec) - mList.getPaddingTop() - mList.getPaddingBottom();
        if (room != mRoomHeight) {
            mRoomHeight = room;
            refreshGrids();
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    /**
     * What the list shows (SameItems): each app's info, icon and title, then the names' colour. Opening the drawer gave
     * the list its apps again each time, which built the alphabet and bound every icon in view again while the drawer
     * was to slide in (the owner on the A55, 2026-12-02: the drawer opens slowly); the same apps are not built again.
     */
    private List<Object> signature(List<AppInfo> apps) {
        List<Object> shown = new ArrayList<>(apps.size() * 3 + 5);
        for (AppInfo info : apps) {
            // Filtering builds a new wrapper for the same folder on each pass.
            if (info instanceof DrawerFolderItem folder) {
                shown.add(folder.folder);
                shown.add(folder.members.size());
                for (AppInfo member : folder.members) {
                    shown.add(member);
                    shown.add(member.iconBitmap);
                }
            } else {
                shown.add(info);
            }
            shown.add(info.iconBitmap);
            shown.add(info.title == null ? "" : info.title.toString());
        }
        // The names' colour is read when an icon is bound: a colour changed in the settings binds them again
        HomePrefs prefs = HomePrefs.of(getContext());
        shown.add(IconTextColor.drawer(prefs, 0xffffffff));
        shown.add(IconTarget.DRAWER.signature(prefs));
        shown.add(prefs.getString(com.android.launcher66.settings.Keys.ALL_APPS_TEXT_SIZE, "18"));
        shown.add(prefs.getInt("drawer_icon_scale", 100));
        shown.add(IconLabels.shown(prefs, true));
        shown.add(IconPlace.chosen(prefs, true));
        GridMargins.Sides margins = GridMargins.sides(prefs, GridMargins.DRAWER);
        shown.add(margins.left());
        shown.add(margins.right());
        return shown;
    }

    // A detached RecyclerView holder may return without another bind. Attached
    // icons are updated directly by ShortcutRestyle, keeping their position and size.
    void invalidateCachedIcons(android.content.ComponentName app) {
        invalidateCachedIcons(mList, app);
        if (mNeighbour != null) invalidateCachedIcons(mNeighbour, app);
    }

    private void invalidateCachedIcons(Grid grid, android.content.ComponentName app) {
        for (int i = 0; i < grid.apps.size(); i++) {
            if (ShortcutRestyle.showsApp(grid.apps.get(i), app)
                    && grid.findViewHolderForAdapterPosition(i) == null) {
                grid.icons.notifyItemChanged(i);
            }
        }
    }

    void setApps(List<AppInfo> apps) {
        List<Object> shown = signature(apps);
        if (SameItems.of(mList.shown, shown)) return;
        mList.shown = shown;
        mList.apps.clear();
        mList.apps.addAll(apps);
        updateTitles();
        mContentHeight = 0;
        mList.icons.notifyDataSetChanged();
    }

    private void updateTitles() {
        mTitles.clear();
        for (AppInfo info : mList.apps) {
            mTitles.add(info.title == null ? "" : info.title.toString());
        }
        mScroller.setAlphabet(LetterIndex.alphabet(mTitles));
    }

    int itemCount() {
        return mList.apps.size();
    }

    int columns() {
        return mColumns;
    }

    /** The list back at its top (the drawer was closed). */
    void scrollToTop() {
        mList.scrollToPosition(0);
        mScroller.setFraction(0f);
        mScroller.setBubbleLetter(LetterIndex.letterAt(mTitles, 0));
    }

    /**
     * The scroller follows the list (ScrollFraction): shown only while the list can scroll and "Scroll bar" is on,
     * the handle at the list's place,
     * the bubble with the letter of the first app in view.
     */
    private void followList() {
        int range = mList.computeVerticalScrollRange();
        int extent = mList.computeVerticalScrollExtent();
        boolean scrolls = mScrollerWanted && ScrollFraction.scrolls(range, extent) && !mList.apps.isEmpty();
        int visibility = scrolls ? VISIBLE : GONE;
        if (mScroller.getVisibility() != visibility && !mScroller.isTouching()) {
            mScroller.setVisibility(visibility);
        }
        mScroller.setFraction(ScrollFraction.of(mList.computeVerticalScrollOffset(), range, extent));
        int first = mList.manager.findFirstVisibleItemPosition();
        if (first >= 0) {
            mScroller.setBubbleLetter(LetterIndex.letterAt(mTitles, first));
        }
    }

    /** The finger on the scroller puts the list at this fraction of its way, by pixels, so it moves smoothly. */
    void scrollToFraction(float fraction) {
        int range = mList.computeVerticalScrollRange();
        int extent = mList.computeVerticalScrollExtent();
        int target = ScrollFraction.offsetFor(fraction, range, extent);
        int dy = target - mList.computeVerticalScrollOffset();
        if (dy != 0) {
            mList.scrollBy(0, dy);
        }
    }

    /** The list goes to the row of the first app of a letter. */
    void scrollToLetter(String letter) {
        int position = LetterIndex.positionOf(mTitles, letter);
        if (position >= 0) {
            mList.manager.scrollToPositionWithOffset(position, 0);
        }
    }

    /** The first position of the list that shows (a test asks). */
    int firstVisible() {
        return mList.manager.findFirstVisibleItemPosition();
    }

    RecyclerView list() {
        return mList;
    }

    LetterScroller scroller() {
        return mScroller;
    }

    private int itemHeight() {
        int room = mRoomHeight;
        int height = DrawerRows.height(room, mRows, mContentHeight, mRowGap);
        if (height <= 0) {
            return ViewGroup.LayoutParams.WRAP_CONTENT;
        }
        if (DrawerRows.raised(room, mRows, mContentHeight, mRowGap)) {
            String line = "Drawer rows: " + mRows + " rows of " + Math.max(1, room / mRows) + " px in " + room
                    + " px would put the icons on the names above; rows of " + height + " px (an icon with its name "
                    + mContentHeight + " px, a gap of " + mRowGap + " px), the list scrolls";
            if (!line.equals(mRowsLogged)) {
                mRowsLogged = line;
                android.util.Log.i("AppsVerticalView", line);
            }
        }
        return height;
    }

    private int columnWidth() {
        return (mList.getWidth() - mList.getPaddingLeft() - mList.getPaddingRight()) / Math.max(1, mColumns);
    }

    /** The height of a bound icon with its name, as it is drawn in a column of the list. */
    private int contentHeight(View icon) {
        int width = columnWidth();
        int widthSpec = width > 0 ? MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY)
                : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        icon.measure(widthSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return icon.getMeasuredHeight();
    }

    private final class Holder extends RecyclerView.ViewHolder {
        Holder(View view) {
            super(view);
        }
    }

    private final class GridAdapter extends RecyclerView.Adapter<Holder> {
        private final List<AppInfo> items;

        GridAdapter(List<AppInfo> items) {
            this.items = items;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View icon = mBinder.create(parent);
            icon.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, itemHeight()));
            return new Holder(icon);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            mBinder.bind(holder.itemView, items.get(position), mHost);
            if (mContentHeight <= 0) {
                // Every icon of the list has the same size and one line of name: the first one bound gives the height
                mContentHeight = contentHeight(holder.itemView);
            }
            ViewGroup.LayoutParams lp = holder.itemView.getLayoutParams();
            int height = itemHeight();
            IconPlace.Box box = holder.itemView instanceof PagedViewIcon
                    ? ((PagedViewIcon) holder.itemView).placeIn(columnWidth(), height) : null;
            if (box != null) height = place((ViewGroup.MarginLayoutParams) lp, box, height);
            else if (lp instanceof ViewGroup.MarginLayoutParams) ((ViewGroup.MarginLayoutParams) lp).setMargins(0, 0, 0, 0);
            if (lp != null && (lp.height != height || box != null)) {
                lp.height = height;
                holder.itemView.setLayoutParams(lp);
            }
        }

        /** "Icon position": the rest of the cell goes into the margins, so that the rows and the columns stay as they are. */
        private int place(ViewGroup.MarginLayoutParams lp, IconPlace.Box box, int rowHeight) {
            lp.setMargins(box.x(), box.y(), columnWidth() - box.x() - box.width(), rowHeight - box.y() - box.height());
            return box.height();
        }

        @Override
        public int getItemCount() {
            return items.size();
        }
    }

    /** The pager's own icons: the layout, the click, the long press and the touch of the pager. */
    private final class PagerIcons implements IconBinder {
        @Override
        public View create(ViewGroup parent) {
            return LayoutInflater.from(parent.getContext()).inflate(R.layout.apps_customize_application, parent, false);
        }

        @Override
        public void bind(View icon, AppInfo info, Host host) {
            PagedViewIcon view = (PagedViewIcon) icon;
            view.setLabelLayout(mLabelSizeSp, mLabelGap);
            view.applyFromApplicationInfo(info, true, host == null ? null : host.pressedCallback());
            if (host != null) {
                view.setOnClickListener(host::onIconClick);
                view.setOnLongClickListener(host::onIconLongClick);
                view.setOnTouchListener((v, e) -> {
                    host.onIconTouch(v, e);
                    return false;
                });
            }
        }
    }

    /** The pager's icons with a look for the folders among them ({@link #setFolderStyle}). */
    private final class StyledIcons implements IconBinder {
        private final IconBinder usual = new PagerIcons();
        private final FolderStyle style;

        StyledIcons(FolderStyle style) {
            this.style = style;
        }

        @Override
        public View create(ViewGroup parent) {
            return usual.create(parent);
        }

        @Override
        public void bind(View icon, AppInfo info, Host host) {
            usual.bind(icon, info, host);
            if (mContentHeight <= 0) {
                // The rows are as high as the usual icon needs, which GridAdapter measures, and the largest name with it
                mFolderRoom = style.extraRoom(mLabelGap);
                mContentHeight = contentHeight(icon) + mFolderRoom;
            }
            if (info instanceof DrawerFolderItem) style.apply((PagedViewIcon) icon);
        }
    }
}

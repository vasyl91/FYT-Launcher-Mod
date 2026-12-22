package com.android.launcher66;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.android.launcher66.settings.Keys;
import com.google.android.flexbox.FlexboxLayout;

import java.util.List;

/**
 * Sizes the children of a music widget (home screen or horizontal bar) from the size the widget has,
 * following the plan MusicWidgetPlan makes: the cover, the two text rows (one font for both), the
 * progress bar and the square buttons. It listens for the widget's layout, so a resize in the
 * layout wizard or a changed bar height is followed.
 *
 * Setting the children's sizes lays the widget out again, so the work is skipped when the inputs
 * are those of the last time (no layout loop), and the layout listener only schedules it.
 */
final class MusicWidgetSizer implements View.OnLayoutChangeListener {

    interface Callback {
        /** The widget went to (or left) the one-line mode. Called for the first plan as well. */
        void onCompactChanged(boolean bar, boolean compact);
    }

    private static final String TAG = "MusicWidgetSizer";

    /** The flexbox's "no share" (FlexItem.FLEX_BASIS_PERCENT_DEFAULT, which the library keeps package-private). */
    private static final float NO_FLEX_BASIS = -1f;

    /** As Workspace.BAR_TEXT_MIN_PARENT_FRACTION: a bar below this share of its height is mid-layout. */
    private static final float BAR_TRANSIENT_FRACTION = 0.25f;

    /** Share of the width left on each side of the home screen's progress bar. */
    private static final float PROGRESS_MARGIN = 0.1f;

    private final View mRoot;
    private final boolean mBar;
    private final Callback mCallback;
    private final Runnable mApply = this::applyScheduled;
    private boolean mScheduled;

    private int mLastW = -1;
    private int mLastH = -1;
    private int mLastBarH = -1;
    private int mLastMaxText = -1;
    private boolean mLastInsetCover;
    private Boolean mLastCompact;
    private String mLastPlan;
    /** Px per sp, as of the last plan: the floor of the one line's text size. */
    private float mDensity = 1f;

    private MusicWidgetSizer(View root, boolean bar, Callback callback) {
        mRoot = root;
        mBar = bar;
        mCallback = callback;
    }

    /**
     * Starts sizing {@code root}. A sizer the root already has is replaced, not added to, so a
     * rebind of the same view does not stack listeners.
     */
    static MusicWidgetSizer attach(View root, boolean bar, Callback cb) {
        if (root == null) {
            return null;
        }
        Object old = root.getTag(R.id.music_buttons);
        if (old instanceof MusicWidgetSizer previous) previous.detach();
        MusicWidgetSizer sizer = new MusicWidgetSizer(root, bar, cb);
        root.setTag(R.id.music_buttons, sizer);
        root.addOnLayoutChangeListener(sizer);
        sizer.schedule();
        return sizer;
    }

    void detach() {
        mRoot.removeOnLayoutChangeListener(this);
        mRoot.removeCallbacks(mApply);
        mScheduled = false;
        if (mRoot.getTag(R.id.music_buttons) == this) mRoot.setTag(R.id.music_buttons, null);
    }

    @Override
    public void onLayoutChange(View v, int left, int top, int right, int bottom,
            int oldLeft, int oldTop, int oldRight, int oldBottom) {
        if (right - left == oldRight - oldLeft && bottom - top == oldBottom - oldTop
                && (!mBar || left == oldLeft)) {
            return;
        }
        schedule();
    }

    private void schedule() {
        if (!mScheduled) {
            mScheduled = true;
            mRoot.post(mApply);
        }
    }

    private void applyScheduled() {
        mScheduled = false;
        apply(false);
    }

    /** Sizes again even when the inputs are the same as the last time (after a wake, say). */
    void refresh() {
        apply(true);
    }

    private void apply(boolean force) {
        if (mRoot.getTag(R.id.music_buttons) != this || !mRoot.isAttachedToWindow() || !mRoot.isLaidOut()) {
            return;
        }
        int w = mRoot.getWidth() - mRoot.getPaddingLeft() - mRoot.getPaddingRight();
        int h = mRoot.getHeight() - mRoot.getPaddingTop() - mRoot.getPaddingBottom();
        if (w <= 0 || h <= 0) {
            return;
        }
        Launcher launcher = launcherOf(mRoot.getContext());
        int barH = launcher != null ? launcher.getHorizontalBarHeight() : 0;
        if (mBar && barH > 0 && h < barH * BAR_TRANSIENT_FRACTION) {
            return; // mid-layout (a wake, a rotation), a real one follows
        }
        DisplayMetrics dm = mRoot.getResources().getDisplayMetrics();
        int maxText = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                Launcher.textSizeTitle, dm));
        SharedPreferences prefs = mBar ? HomePrefs.of(mRoot.getContext()) : null;
        boolean portraitBar = mRoot.getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;
        boolean insetCover = mBar && (atScreensLeftEdge(Math.round(w * MusicWidgetPlan.BAR_COLUMN_GAP))
                || followsDate(prefs, portraitBar));
        if (!force && w == mLastW && h == mLastH && barH == mLastBarH && maxText == mLastMaxText
                && insetCover == mLastInsetCover) {
            return;
        }
        mLastInsetCover = insetCover;
        mLastW = w;
        mLastH = h;
        mLastBarH = barH;
        mLastMaxText = maxText;

        float density = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 1f, dm);
        mDensity = density;
        MusicWidgetPlan.Plan plan;
        if (mBar) {
            View buttons = mRoot.findViewById(R.id.music_bar_buttons);
            boolean largeText = prefs.getBoolean(com.android.launcher66.settings.Keys.WIDGET_BAR_LARGE_TEXT, false);
            // The user's arrangement of the title and artist, in either layout (WidgetBarLines)
            boolean oneLine = WidgetBarLayout.lineText(prefs).oneLine();
            boolean coverHidden = prefs.getBoolean(Keys.WIDGET_BAR_NO_COVER, false);
            // The cover and the space behind it are sized from the width the user gave the widget, so they do not
            // move when the apps list is fitted to its icons and gives its room to it (WidgetBarLayout.barShares)
            int baseW = MusicWidgetPlan.usualWidth(w,
                    WidgetBarLayout.storedWidth(prefs, BarOrder.Element.MUSIC, portraitBar),
                    WidgetBarLayout.barShares(prefs, portraitBar).share(BarOrder.Element.MUSIC));
            if (buttons instanceof FlexboxLayout) {
                // The wide layout (WidgetBarLayout): the buttons are a block beside the text.
                plan = MusicWidgetPlan.planBarWide(w, h, baseW, density, largeText, oneLine,
                        WidgetBarLayout.buttonsInOneRow(prefs, portraitBar), portraitBar, coverHidden, insetCover);
                plan.withFont(fontShape(mRoot.findViewById(R.id.tv_musicName_two)), density);
                applyBarWide(plan, w);
            } else {
                plan = MusicWidgetPlan.planBar(w, h, baseW, density, largeText, oneLine, coverHidden, insetCover);
                plan.withFont(fontShape(mRoot.findViewById(R.id.tv_musicName_two)), density);
                applyBar(plan, w);
            }
        } else {
            // The position slider's higher row, on every unit (PositionSlider)
            plan = MusicWidgetPlan.planHome(w, h, density, maxText, true);
            applyHome(plan, w);
        }

        String planText = plan.toString();
        if (!planText.equals(mLastPlan)) {
            mLastPlan = planText;
            Log.d(TAG, (mBar ? "bar " : "home ") + w + "x" + h + " -> " + planText);
        }
        if (mLastCompact == null || mLastCompact != plan.compact) {
            if (mLastCompact != null || plan.compact) {
                Log.i(TAG, (mBar ? "bar" : "home") + " widget " + w + "x" + h
                        + (plan.compact ? " goes to one text row" : " back to two text rows"));
            }
            mLastCompact = plan.compact;
            if (mCallback != null) {
                mCallback.onCompactChanged(mBar, plan.compact);
            }
        }
    }

    private void applyHome(MusicWidgetPlan.Plan plan, int w) {
        View cover = mRoot.findViewById(R.id.iv_album_bg);
        TextView title = mRoot.findViewById(R.id.tv_musicName);
        TextView artist = mRoot.findViewById(R.id.tv_artist);
        View progress = mRoot.findViewById(R.id.music_progress);
        View position = mRoot.findViewById(R.id.music_position);
        View buttons = mRoot.findViewById(R.id.music_buttons);
        // The slider in place of the thin bar on every unit (PositionSlider); the bar stays for the skins
        boolean slider = position instanceof android.widget.SeekBar;

        if (cover != null) {
            setVisibility(cover, plan.cover ? View.VISIBLE : View.GONE);
            setBox(cover, plan.coverPx, plan.coverPx, plan.gapPx, 0);
        }
        applyText(title, plan);
        applyText(artist, plan);
        if (progress != null) {
            setVisibility(progress, slider ? View.GONE : View.VISIBLE);
            setBox(progress, ViewGroup.LayoutParams.MATCH_PARENT, plan.progressPx, plan.gapPx,
                    (int) (w * PROGRESS_MARGIN));
        }
        if (position instanceof android.widget.SeekBar) {
            setVisibility(position, slider ? View.VISIBLE : View.GONE);
            if (slider) {
                setBox(position, ViewGroup.LayoutParams.MATCH_PARENT, plan.progressPx, plan.gapPx,
                        (int) (w * PROGRESS_MARGIN));
                PositionSliderLook.size((android.widget.SeekBar) position, plan.progressPx);
            }
        }
        if (buttons != null) {
            setBox(buttons, ViewGroup.LayoutParams.MATCH_PARENT, plan.buttonRowPx, plan.gapPx, 0);
        }
        sizeButtons(plan.buttonSidePx, R.id.music_prev, R.id.music_playpause, R.id.music_next,
                R.id.music_favorite);
    }

    private static boolean followsDate(SharedPreferences prefs, boolean portrait) {
        List<BarOrder.Element> order = BarOrderLayout.seen(prefs, portrait);
        int music = order.indexOf(BarOrder.Element.MUSIC);
        return music > 0 && order.get(music - 1) == BarOrder.Element.DATE;
    }

    /**
     * Whether the widget's content starts within {@code gapPx} of the screen's left edge, where its cover touched it
     * (MusicWidgetPlan.placeCover): the music widget first on the bar, and the bar at the edge.
     */
    private boolean atScreensLeftEdge(int gapPx) {
        if (!mRoot.isAttachedToWindow()) {
            return false;
        }
        int[] at = new int[2];
        mRoot.getLocationOnScreen(at);
        return at[0] + mRoot.getPaddingLeft() < Math.max(1, gapPx);
    }

    private void applyBar(MusicWidgetPlan.Plan plan, int w) {
        View cover = mRoot.findViewById(R.id.iv_album_bg_two);
        View column = mRoot.findViewById(R.id.music_bar_column);
        TextView title = mRoot.findViewById(R.id.tv_musicName_two);
        TextView artist = mRoot.findViewById(R.id.tv_artist_two);
        View buttons = mRoot.findViewById(R.id.music_bar_buttons);

        if (cover != null) {
            setVisibility(cover, plan.cover ? View.VISIBLE : View.GONE);
            setBox(cover, plan.coverPx, plan.coverPx, 0, 0);
            setLeftMargin(cover, plan.coverLeftPx);
        }
        if (column != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) column.getLayoutParams();
            int gap = plan.coverGapPx;
            if (lp.leftMargin != gap) {
                lp.leftMargin = gap;
                column.setLayoutParams(lp);
            }
        }
        applyText(title, plan);
        applyText(artist, plan);
        if (buttons != null) {
            setBox(buttons, ViewGroup.LayoutParams.MATCH_PARENT, plan.buttonsHeightPx, plan.buttonsTopPx, 0,
                    plan.buttonsBottomPx);
        }
        sizeButtons(plan.buttonSidePx, R.id.music_prev_two, R.id.music_playpause_two,
                R.id.music_next_two, R.id.music_favorite_two);
    }

    /**
     * The bar with the buttons beside the text: the cover, the column of text between it and the
     * block of buttons, and the block, a FlexboxLayout of 2 x 2 cells, or one row of four (each cell a whole number of px wide).
     */
    private void applyBarWide(MusicWidgetPlan.Plan plan, int w) {
        View cover = mRoot.findViewById(R.id.iv_album_bg_two);
        View column = mRoot.findViewById(R.id.music_bar_column);
        TextView title = mRoot.findViewById(R.id.tv_musicName_two);
        TextView artist = mRoot.findViewById(R.id.tv_artist_two);
        View buttons = mRoot.findViewById(R.id.music_bar_buttons);

        if (cover != null) {
            setVisibility(cover, plan.cover ? View.VISIBLE : View.GONE);
            setBox(cover, plan.coverPx, plan.coverPx, 0, 0);
            setLeftMargin(cover, plan.coverLeftPx);
        }
        if (column != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) column.getLayoutParams();
            int gap = plan.coverGapPx;
            if (lp.leftMargin != gap) {
                lp.leftMargin = gap;
                column.setLayoutParams(lp);
            }
        }
        applyText(title, plan);
        applyText(artist, plan);
        if (buttons != null && buttons.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) buttons.getLayoutParams();
            if (lp.width != plan.buttonBlockPx || lp.weight != 0f) {
                lp.width = plan.buttonBlockPx;
                lp.weight = 0f;
                buttons.setLayoutParams(lp);
            }
        }
        // 2 x 2: prev and next above play/pause and favorite. One row: prev, play/pause, next, favorite.
        int[] cells = plan.buttonRows == 1
                ? new int[] {R.id.constraint_layout_prev_two, R.id.constraint_layout_playpause_two,
                        R.id.constraint_layout_next_two, R.id.constraint_layout_favorite_two}
                : new int[] {R.id.constraint_layout_prev_two, R.id.constraint_layout_next_two,
                        R.id.constraint_layout_playpause_two, R.id.constraint_layout_favorite_two};
        for (int i = 0; i < cells.length; i++) {
            View cell = mRoot.findViewById(cells[i]);
            if (cell == null || !(cell.getLayoutParams() instanceof FlexboxLayout.LayoutParams)) {
                continue;
            }
            FlexboxLayout.LayoutParams lp = (FlexboxLayout.LayoutParams) cell.getLayoutParams();
            // A width in px, not a share of the block: the two cells add up to the block exactly.
            if (lp.getFlexBasisPercent() != NO_FLEX_BASIS || lp.getOrder() != i
                    || lp.height != plan.buttonRowPx || lp.width != plan.cellWidthPx) {
                lp.setFlexBasisPercent(NO_FLEX_BASIS);
                lp.setOrder(i);
                lp.height = plan.buttonRowPx;
                lp.width = plan.cellWidthPx;
                cell.setLayoutParams(lp);
            }
        }
        sizeButtons(plan.buttonSidePx, R.id.music_prev_two, R.id.music_playpause_two,
                R.id.music_next_two, R.id.music_favorite_two);
    }

    /**
     * One font for both rows; the second row is hidden by the widget in the one-line mode. The
     * one line has no margin on top and the height of its whole room, and its capital letters
     * (not the box of the font, and not the padding) are centred in it: no font padding, the
     * letters at the top of the view and the padding that puts the baseline where
     * MusicWidgetPlan.oneLineTopPadding says. Two lines are centred as a whole.
     */
    private void applyText(TextView view, MusicWidgetPlan.Plan plan) {
        if (view == null) {
            return;
        }
        boolean line = plan.oneLine && mBar;
        setBox(view, ViewGroup.LayoutParams.MATCH_PARENT, plan.rowPx, plan.rowTopPx, 0);
        if (Math.abs(view.getTextSize() - plan.textPx) > 0.5f) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_PX, plan.textPx);
        }
        int gravity = line ? Gravity.CENTER_HORIZONTAL | Gravity.TOP : Gravity.CENTER;
        if (view.getGravity() != gravity) {
            view.setGravity(gravity);
        }
        if (view.getIncludeFontPadding() != !line) {
            view.setIncludeFontPadding(!line);
        }
        int top = line ? plan.textTopPaddingPx : 0;
        if (view.getPaddingTop() != top || view.getPaddingBottom() != 0) {
            view.setPadding(view.getPaddingLeft(), top, view.getPaddingRight(), 0);
        }
    }

    /** The shape of the font of a view, measured at a test size, once per plan. */
    private static MusicWidgetPlan.FontShape fontShape(TextView view) {
        if (view == null) {
            return MusicWidgetPlan.DEFAULT_FONT;
        }
        android.graphics.Paint paint = new android.graphics.Paint();
        paint.setTypeface(view.getTypeface());
        paint.setTextSize(100f);
        android.graphics.Paint.FontMetrics fm = paint.getFontMetrics();
        android.graphics.Rect cap = new android.graphics.Rect();
        paint.getTextBounds("H", 0, 1, cap);
        float box = (fm.descent - fm.ascent) / 100f;
        if (box <= 0f || cap.height() <= 0) {
            return MusicWidgetPlan.DEFAULT_FONT;
        }
        return new MusicWidgetPlan.FontShape(box, cap.height() / 100f, -fm.ascent / 100f);
    }

    private void sizeButtons(int side, int... ids) {
        for (int id : ids) {
            View button = mRoot.findViewById(id);
            if (button == null) {
                continue;
            }
            ViewGroup.LayoutParams lp = button.getLayoutParams();
            // Both the home widget and the bar centre a square in the full clickable cell.
            if (lp != null && (lp.width != side || lp.height != side)) {
                lp.width = side;
                lp.height = side;
                button.setLayoutParams(lp);
            }
        }
    }

    /** Size and top margin (and the same margin on both sides) of a child of a LinearLayout. */
    /** Sets the bar cover's left margin after setBox sets both sides. */
    private static void setLeftMargin(View view, int leftMargin) {
        if (view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
            if (lp.leftMargin != leftMargin) {
                lp.leftMargin = leftMargin;
                view.setLayoutParams(lp);
            }
        }
    }

    private static void setBox(View view, int width, int height, int topMargin, int sideMargin) {
        setBox(view, width, height, topMargin, sideMargin, 0);
    }

    private static void setBox(View view, int width, int height, int topMargin, int sideMargin,
            int bottomMargin) {
        ViewGroup.LayoutParams raw = view.getLayoutParams();
        if (!(raw instanceof LinearLayout.LayoutParams)) {
            return;
        }
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) raw;
        if (lp.width != width || lp.height != height || lp.topMargin != topMargin
                || lp.bottomMargin != bottomMargin
                || lp.leftMargin != sideMargin || lp.rightMargin != sideMargin) {
            lp.width = width;
            lp.height = height;
            lp.topMargin = topMargin;
            lp.bottomMargin = bottomMargin;
            lp.leftMargin = sideMargin;
            lp.rightMargin = sideMargin;
            view.setLayoutParams(lp);
        }
    }

    private static void setVisibility(View view, int visibility) {
        if (view.getVisibility() != visibility) {
            view.setVisibility(visibility);
        }
    }

    private static Launcher launcherOf(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Launcher) {
                return (Launcher) context;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }
}

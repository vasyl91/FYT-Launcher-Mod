package com.android.launcher66;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.flexbox.FlexWrap;
import com.google.android.flexbox.FlexboxLayout;
import com.google.android.flexbox.JustifyContent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The drawer's "Widgets" as a list of apps (G1 of round 28, built in round 29): a search field on top, then one row for
 * each app that has widgets or shortcuts, with its icon, its name and "1 widget, 3 shortcuts"; a tap opens the row
 * (one at a time: opening one closes the one open) and shows the app's widgets one under the other, centred, then its
 * shortcuts in rows. The letter scroller of the vertical drawer is at the right.
 *
 * <p>The look (the owner on the A55, 2026-11-27, and G1's brief): a widget is its preview alone, as large as it is drawn,
 * with no card of the old pager round it; under it, centred, each on its line, its name, its size in cells and its
 * description where it has one. A shortcut is its icon, its name and "Shortcut" in the accent colour. The rows are 90 %
 * as wide as the search field and centred under it ({@link #LIST_SHARE}).
 *
 * <p>The widgets and shortcuts are the pager's own cells ({@link Host#makeCell}): a PagedViewWidget with its
 * PendingAddWidgetInfo or PendingAddShortcutInfo, its press and long press as on a page of the pager, so they are dragged
 * to the home screen as from there; their previews are loaded off the main thread ({@link Host#loadPreview}). The
 * grouping, the order and the search are {@link WidgetGroups}'s. Main thread.
 *
 * <p><b>Rule: the rows are not animated</b> (the owner on the A55, 2026-12-03). An app opened or closed is there at once,
 * like the bars' lists. With the RecyclerView's default animator, opening an app below an open one moved every row above
 * it down by the height of the content that closed, from where they had been above the screen, while the tapped row was
 * held in its place: they were seen flying in from the top over the rows above it.
 */
public final class WidgetsListView extends FrameLayout {

    /** What the list needs of the drawer. */
    interface Host {
        /** A cell for one widget ({@code AppWidgetProviderInfo}) or shortcut ({@code ResolveInfo}), as the pager makes it. */
        View makeCell(Object rawInfo, ViewGroup parent, int width, int height);

        /**
         * Loads the cell's preview off the main thread, for a box of this size: given, not read from the cell, which
         * is not laid out yet when the open app is bound again after it was scrolled off (its previews stayed empty).
         */
        void loadPreview(View cell, Object rawInfo, int width, int height);

        /** The icon of an app, or null. */
        Drawable appIcon(String packageName);

        /** The name of an app. */
        String appLabel(String packageName);

        /** The name of a widget or a shortcut. */
        String entryLabel(Object rawInfo);

        /** The package a widget or a shortcut belongs to. */
        String packageOf(Object rawInfo);

        /** Whether it is a shortcut (not a widget). */
        boolean isShortcut(Object rawInfo);

        /** A widget's size in cells {columns, rows}, or null for a shortcut. */
        int[] entrySpan(Object rawInfo);

        /** A widget's description (Android 12 and later), or null. */
        CharSequence entryDescription(Object rawInfo);

        /**
         * The size {width, height} the cell took when its preview was last shown in a box of this size, or null when
         * it has not been shown yet: a cell made again starts at that size, so the content does not shrink under the
         * scroll handle when the preview arrives.
         */
        default int[] knownPreviewSize(Object rawInfo, int boxWidth, int boxHeight) {
            return null;
        }
    }

    private static final String TAG = "WidgetsListView";

    /** The rows' width against the search field's (the owner, 2026-11-27). */
    static final float LIST_SHARE = 0.9f;

    private static final int TYPE_APP = 0;
    private static final int TYPE_CONTENT = 1;

    private final AppSearchBar mSearch;
    private final RecyclerView mList;
    private final LetterScroller mScroller;
    private final LinearLayoutManager mManager;
    private final Adapter mAdapter = new Adapter();
    private final float mDensity;
    private Host mHost;
    private final List<Object> mRaw = new ArrayList<>();
    private List<WidgetGroups.Group> mGroups = Collections.emptyList();
    private String mQuery = "";
    private String mExpanded;
    /** The app the item menu's Widgets asked for before the list had it (round 35): opened when it comes. */
    private String mPendingOpen;

    public WidgetsListView(Context context) {
        this(context, null);
    }

    public WidgetsListView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mDensity = context.getResources().getDisplayMetrics().density;
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        mSearch = new AppSearchBar(context);
        mSearch.setHint(R.string.search_widgets_hint);
        mSearch.setListener(this::setQuery);
        column.addView(mSearch, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        FrameLayout listFrame = new FrameLayout(context);
        mList = new RecyclerView(context);
        mManager = new LinearLayoutManager(context);
        mList.setLayoutManager(mManager);
        mList.setAdapter(mAdapter);
        // No animation of the rows (the rule in the class's Javadoc)
        mList.setItemAnimator(null);
        mList.setClipToPadding(false);
        int pad = Math.round(8 * mDensity);
        // The sides are set from the search field's width once it is laid out (alignToSearch)
        mList.setPadding(pad * 2, pad, pad * 2, pad);
        mList.setOverScrollMode(OVER_SCROLL_NEVER);
        listFrame.addView(mList, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        mScroller = new LetterScroller(context);
        mScroller.setListener(this::scrollToFraction);
        listFrame.addView(mScroller, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.END));
        mList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                followList();
            }
        });
        mList.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> followList());
        column.addView(listFrame, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        addView(column, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        mSearch.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> alignToSearch());
    }

    /**
     * The rows {@link #LIST_SHARE} as wide as the search field's box and centred under it: the same padding on both sides
     * of the list (it was larger on the right, for the letter scroller, and the rows stood off the field's middle).
     */
    private void alignToSearch() {
        int box = mSearch.getWidth() - mSearch.getPaddingLeft() - mSearch.getPaddingRight();
        int width = mList.getWidth() > 0 ? mList.getWidth() : mSearch.getWidth();
        if (box <= 0 || width <= 0) {
            return;
        }
        int side = WidgetGroups.sidePadding(width, box, LIST_SHARE);
        if (mList.getPaddingLeft() != side || mList.getPaddingRight() != side) {
            mList.setPadding(side, mList.getPaddingTop(), side, mList.getPaddingBottom());
        }
    }

    void setHost(Host host) {
        mHost = host;
    }

    /** The drawer's widgets and shortcuts (AppsCustomizePagedView.mWidgets). */
    void setWidgets(List<Object> widgetsAndShortcuts) {
        mRaw.clear();
        mRaw.addAll(widgetsAndShortcuts);
        regroup();
    }

    void setQuery(String query) {
        mQuery = query == null ? "" : query;
        regroup();
    }

    /** The list as it was opened: no search, no row open, at its top (the drawer was closed). */
    void reset() {
        mSearch.clear();
        mQuery = "";
        mExpanded = null;
        mPendingOpen = null;
        regroup();
        mList.scrollToPosition(0);
    }

    private void regroup() {
        if (mHost == null) {
            mGroups = Collections.emptyList();
            mAdapter.notifyDataSetChanged();
            return;
        }
        List<WidgetGroups.Entry> entries = new ArrayList<>(mRaw.size());
        for (Object raw : mRaw) {
            String pkg = mHost.packageOf(raw);
            if (pkg == null) {
                continue;
            }
            entries.add(new WidgetGroups.Entry(pkg, mHost.appLabel(pkg), mHost.entryLabel(raw), mHost.isShortcut(raw),
                    raw));
        }
        mGroups = WidgetGroups.group(entries, Locale.getDefault(), mQuery);
        mScroller.setAlphabet(LetterIndex.alphabet(WidgetGroups.titles(mGroups)));
        if (mExpanded != null && indexOf(mExpanded) < 0) {
            mExpanded = null;
        }
        mAdapter.notifyDataSetChanged();
        if (mPendingOpen != null && indexOf(mPendingOpen) >= 0) {
            String pending = mPendingOpen;
            mPendingOpen = null;
            openAtTop(pending);
        }
    }

    /**
     * Opens an app's row at the top of the list with the search empty: the item menu's Widgets (round 35, the owner:
     * the whole list, the app's row open and at the top). While the list does not have the app yet (the widgets are
     * still being loaded) the row opens when they come, unless the list is reset first.
     */
    void openApp(String packageName) {
        if (packageName == null) {
            return;
        }
        if (!mQuery.isEmpty()) {
            mSearch.clear();
            mQuery = "";
            regroup();
        }
        if (indexOf(packageName) < 0) {
            mPendingOpen = packageName;
            return;
        }
        mPendingOpen = null;
        openAtTop(packageName);
    }

    private void openAtTop(String packageName) {
        int group = indexOf(packageName);
        if (group < 0) {
            return;
        }
        mExpanded = packageName;
        mAdapter.notifyDataSetChanged();
        mManager.scrollToPositionWithOffset(ListToggle.rowPosition(group, group), 0);
    }

    private int indexOf(String packageName) {
        for (int i = 0; i < mGroups.size(); i++) {
            if (mGroups.get(i).packageName.equals(packageName)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * A tap on an app's row: it opens, and the one open closes; a tap on the open one closes it. The tapped row keeps its
     * place on the screen and only what changes is told to the list (ListToggle).
     */
    void toggle(String packageName) {
        int tapped = indexOf(packageName);
        if (tapped < 0) {
            return;
        }
        int oldOpen = mExpanded == null ? -1 : indexOf(mExpanded);
        int newOpen = ListToggle.openAfter(tapped, oldOpen);
        // Where the tapped row's top is now, from the list's padding (scrollToPositionWithOffset counts from there)
        View row = mManager.findViewByPosition(ListToggle.rowPosition(tapped, oldOpen));
        Integer top = row == null ? null : mManager.getDecoratedTop(row) - mList.getPaddingTop();
        mExpanded = newOpen < 0 ? null : packageName;
        tell(ListToggle.changes(oldOpen, newOpen));
        if (top != null) {
            mManager.scrollToPositionWithOffset(ListToggle.rowPosition(tapped, newOpen), top);
        }
    }

    private void tell(List<ListToggle.Change> changes) {
        for (ListToggle.Change change : changes) {
            if (change.kind == ListToggle.Change.REMOVED) {
                mAdapter.notifyItemRemoved(change.position);
            } else if (change.kind == ListToggle.Change.INSERTED) {
                mAdapter.notifyItemInserted(change.position);
            } else {
                mAdapter.notifyItemChanged(change.position);
            }
        }
    }

    /**
     * Closes the open app, if one is: a widget or a shortcut dropped from it on a page has been placed, and the list
     * shown again after the drop starts closed (the owner, 2026-11-28).
     */
    void collapse() {
        if (mExpanded != null) {
            int oldOpen = indexOf(mExpanded);
            mExpanded = null;
            if (oldOpen >= 0) {
                tell(ListToggle.changes(oldOpen, -1));
            } else {
                mAdapter.notifyDataSetChanged();
            }
        }
    }

    /** The app whose row is open, or null (a test asks). */
    String expanded() {
        return mExpanded;
    }

    /** The groups shown now (a test asks). */
    List<WidgetGroups.Group> groups() {
        return mGroups;
    }

    RecyclerView list() {
        return mList;
    }

    /**
     * Each app's content height with its margin, as it was last measured (ListScroll); a row's until it is. Kept per
     * app, so that an app opened again counts with its own height from the start, not with the one opened before.
     */
    private final java.util.Map<String, Integer> mContentPitches = new java.util.HashMap<>();

    private int rowPitch() {
        return rowHeight() + dp(8);
    }

    private int openPosition() {
        int open = mExpanded == null ? -1 : indexOf(mExpanded);
        return open >= 0 ? open + 1 : -1;
    }

    /** {offset, range} of the list from its items' real heights (ListScroll), not RecyclerView's guess. */
    int[] scroll() {
        int open = openPosition();
        Integer measured = mExpanded == null ? null : mContentPitches.get(mExpanded);
        int contentPitch = measured != null && measured > 0 ? measured : rowPitch();
        int items = mAdapter.getItemCount();
        int range = ListScroll.range(items, open, rowPitch(), contentPitch, mList.getPaddingTop(),
                mList.getPaddingBottom());
        int first = mManager.findFirstVisibleItemPosition();
        View firstView = first >= 0 ? mManager.findViewByPosition(first) : null;
        int firstTop = firstView == null ? mList.getPaddingTop() : mManager.getDecoratedTop(firstView);
        int offset = ListScroll.offset(first, firstTop, open, rowPitch(), contentPitch, mList.getPaddingTop());
        return new int[] {offset, range};
    }

    private void followList() {
        int[] scroll = scroll();
        int range = scroll[1];
        int extent = mList.getHeight();
        mScroller.setVisibility(ScrollFraction.scrolls(range, extent) && !mGroups.isEmpty() ? VISIBLE : GONE);
        mScroller.setFraction(ScrollFraction.of(scroll[0], range, extent));
        int first = mManager.findFirstVisibleItemPosition();
        int group = mAdapter.groupAt(first);
        if (group >= 0 && group < mGroups.size()) {
            mScroller.setBubbleLetter(LetterIndex.letterOf(mGroups.get(group).appLabel));
        }
    }

    private void scrollToFraction(float fraction) {
        int[] scroll = scroll();
        int range = scroll[1];
        int extent = mList.getHeight();
        int dy = ScrollFraction.offsetFor(fraction, range, extent) - scroll[0];
        if (dy != 0) {
            mList.scrollBy(0, dy);
        }
    }

    /** A line of text centred under a preview. */
    private void addLine(LinearLayout parent, CharSequence text, int color, float sp, boolean bold) {
        if (text == null || text.length() == 0) {
            return;
        }
        TextView line = new TextView(getContext());
        line.setText(text);
        line.setTextColor(color);
        line.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        line.setGravity(Gravity.CENTER_HORIZONTAL);
        if (bold) {
            line.setTypeface(line.getTypeface(), Typeface.BOLD);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        parent.addView(line, lp);
    }

    private int dp(float value) {
        return Math.round(value * mDensity);
    }

    /** The height of an app's row: 17 % of the screen's shorter side. */
    private int rowHeight() {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        return Math.max(dp(56), Math.round(Math.min(dm.widthPixels, dm.heightPixels) * 0.17f));
    }

    private GradientDrawable card() {
        GradientDrawable card = new GradientDrawable();
        card.setColor((ContextCompat.getColor(getContext(), R.color.dark_surface) & 0x00ffffff) | 0xe0000000);
        card.setCornerRadius(dp(12));
        return card;
    }

    /** Each app's number in the list's ids, given once and kept (Adapter.getItemId). */
    private final java.util.Map<String, Long> mAppIds = new java.util.HashMap<>();

    /**
     * The items have stable ids (each app's row and its content: one id each), so that a change told as a whole (a
     * search, a new list of widgets) gives each item back to its own holder: the open content is bound again in the
     * holder that has its cells (contentKey) and keeps them and their previews.
     */
    private final class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

        Adapter() {
            setHasStableIds(true);
        }

        @Override
        public long getItemId(int position) {
            String pkg = mGroups.get(groupAt(position)).packageName;
            Long app = mAppIds.get(pkg);
            if (app == null) {
                app = (long) mAppIds.size();
                mAppIds.put(pkg, app);
            }
            return app * 2 + (getItemViewType(position) == TYPE_CONTENT ? 1 : 0);
        }

        @Override
        public int getItemCount() {
            return mGroups.size() + (mExpanded != null && indexOf(mExpanded) >= 0 ? 1 : 0);
        }

        /** The group of a position: the open group's content is right after its row. */
        int groupAt(int position) {
            int open = mExpanded == null ? -1 : indexOf(mExpanded);
            if (open >= 0 && position > open) {
                return position == open + 1 ? open : position - 1;
            }
            return position;
        }

        @Override
        public int getItemViewType(int position) {
            int open = mExpanded == null ? -1 : indexOf(mExpanded);
            return open >= 0 && position == open + 1 ? TYPE_CONTENT : TYPE_APP;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = viewType == TYPE_APP ? appRow(parent.getContext()) : new LinearLayout(parent.getContext());
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(LayoutParams.MATCH_PARENT,
                    viewType == TYPE_APP ? rowHeight() : LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            view.setLayoutParams(lp);
            return new Holder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            WidgetGroups.Group group = mGroups.get(groupAt(position));
            if (getItemViewType(position) == TYPE_APP) {
                bindApp((LinearLayout) holder.itemView, group);
            } else {
                bindContent((Holder) holder, group);
            }
        }
    }

    /** An item of the list; a content remembers what it was built for. */
    private static final class Holder extends RecyclerView.ViewHolder {
        /** What the content's cells were built for ({@link #contentKey}), or null. */
        Object built;

        Holder(View view) {
            super(view);
        }
    }

    /**
     * What an open app's content is built from: the app, its entries and the boxes of its cells. The same content bound
     * again (the list changed elsewhere) keeps its cells and their previews.
     */
    private Object contentKey(WidgetGroups.Group group, int room, int width, int height) {
        List<Object> key = new ArrayList<>();
        key.add(group.packageName);
        for (WidgetGroups.Entry entry : group.widgets) {
            key.add(entry.payload);
        }
        for (WidgetGroups.Entry entry : group.shortcuts) {
            key.add(entry.payload);
        }
        key.add(room);
        key.add(width);
        key.add(height);
        key.add(getResources().getConfiguration().orientation);
        return key;
    }

    private LinearLayout appRow(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), 0, dp(12), 0);
        row.setBackground(card());
        ImageView icon = new ImageView(context);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int iconSize = Math.round(rowHeight() * 0.6f);
        row.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));
        LinearLayout text = new LinearLayout(context);
        text.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(context);
        name.setTextColor(Color.WHITE);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        name.setTypeface(name.getTypeface(), Typeface.BOLD);
        name.setSingleLine(true);
        TextView counts = new TextView(context);
        counts.setTextColor(ContextCompat.getColor(context, R.color.gray_medium));
        counts.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        text.addView(name);
        text.addView(counts);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        textLp.setMarginStart(dp(12));
        row.addView(text, textLp);
        // One small picture of an arrow pointing down, turned up while the row is open (the owner, 2026-11-28)
        ImageView arrow = new ImageView(context);
        arrow.setImageResource(R.drawable.list_arrow);
        arrow.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int arrowSize = Math.round(rowHeight() * 0.3f);
        row.addView(arrow, new LinearLayout.LayoutParams(arrowSize, arrowSize));
        return row;
    }

    private void bindApp(LinearLayout row, WidgetGroups.Group group) {
        ImageView icon = (ImageView) row.getChildAt(0);
        LinearLayout text = (LinearLayout) row.getChildAt(1);
        ImageView arrow = (ImageView) row.getChildAt(2);
        icon.setImageDrawable(mHost == null ? null : mHost.appIcon(group.packageName));
        ((TextView) text.getChildAt(0)).setText(group.appLabel);
        // "1 widget, 3 shortcuts": the plural form of each count in the language, a count of none left out (G1)
        android.content.res.Resources res = getResources();
        ((TextView) text.getChildAt(1)).setText(WidgetGroups.counts(group.widgetCount(), group.shortcutCount(),
                res.getQuantityString(R.plurals.widget_count, group.widgetCount()),
                res.getQuantityString(R.plurals.shortcut_count, group.shortcutCount()),
                getContext().getString(R.string.list_separator)));
        boolean open = group.packageName.equals(mExpanded);
        arrow.setRotation(open ? 180f : 0f);
        row.setOnClickListener(v -> toggle(group.packageName));
    }

    /**
     * The open app's widgets one under the other, centred, then its shortcuts in rows, six at most in a row. Built only
     * when the content is bound for something else than it shows ({@link #contentKey}): building it again made new cells
     * whose previews were loaded anew, empty meanwhile and smaller once loaded, so the list's height moved under the
     * scroll handle.
     */
    private void bindContent(Holder holder, WidgetGroups.Group group) {
        LinearLayout content = (LinearLayout) holder.itemView;
        if (content.getTag(R.id.widget_preview) == null) {
            // Its height, measured whenever it is laid out, for the scroll's arithmetic (ListScroll)
            content.setTag(R.id.widget_preview, Boolean.TRUE);
            content.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                if (b - t <= 0) {
                    return;
                }
                RecyclerView.ViewHolder owner = v.getParent() == mList ? mList.getChildViewHolder(v) : null;
                Object built = owner instanceof Holder ? ((Holder) owner).built : null;
                if (!(built instanceof List) || ((List<?>) built).isEmpty()) {
                    return;
                }
                String pkg = String.valueOf(((List<?>) built).get(0));
                android.view.ViewGroup.LayoutParams lp = v.getLayoutParams();
                int margin = lp instanceof android.view.ViewGroup.MarginLayoutParams
                        ? ((android.view.ViewGroup.MarginLayoutParams) lp).topMargin
                        + ((android.view.ViewGroup.MarginLayoutParams) lp).bottomMargin : 0;
                int pitch = b - t + margin;
                Integer before = mContentPitches.put(pkg, pitch);
                if (before != null && before != pitch) {
                    // Expected while the previews of an app opened the first time arrive; later it moves the handle
                    android.util.Log.d(TAG, "Content of " + pkg + " from " + before + " to " + pitch + " px high");
                }
            });
        }
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int room = Math.max(1, mList.getWidth() - mList.getPaddingLeft() - mList.getPaddingRight() - dp(16));
        int width = Math.min(room, Math.round(dm.widthPixels * 0.7f));
        int height = Math.round(dm.heightPixels * 0.4f);
        Object key = mHost == null ? null : contentKey(group, room, width, height);
        if (key != null && key.equals(holder.built) && content.getChildCount() > 0) {
            return;
        }
        holder.built = key;
        content.removeAllViews();
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(8), dp(8), dp(8), dp(8));
        content.setBackground(card());
        if (mHost == null) {
            return;
        }
        for (WidgetGroups.Entry entry : group.widgets) {
            // The preview alone (at most the box; the cell takes the preview's own size once it is loaded), then its name,
            // its size in cells and its description, each centred on its line
            View cell = mHost.makeCell(entry.payload, content, width, height);
            // At the size it took when its preview was last shown, the box until then
            int[] known = mHost.knownPreviewSize(entry.payload, width, height);
            LinearLayout.LayoutParams lp = known != null ? new LinearLayout.LayoutParams(known[0], known[1])
                    : new LinearLayout.LayoutParams(width, height);
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            content.addView(cell, lp);
            mHost.loadPreview(cell, entry.payload, width, height);
            addLine(content, mHost.entryLabel(entry.payload), Color.WHITE, 16, true);
            int[] span = mHost.entrySpan(entry.payload);
            if (span != null) {
                addLine(content, getContext().getString(R.string.widget_dims_format, span[0], span[1]),
                        ContextCompat.getColor(getContext(), R.color.gray_medium), 14, false);
            }
            CharSequence description = mHost.entryDescription(entry.payload);
            if (description != null && description.length() > 0) {
                addLine(content, description, ContextCompat.getColor(getContext(), R.color.gray_medium), 14, false);
            }
            View gap = new View(getContext());
            content.addView(gap, new LinearLayout.LayoutParams(1, dp(16)));
        }
        if (!group.shortcuts.isEmpty()) {
            FlexboxLayout shortcuts = new FlexboxLayout(getContext());
            shortcuts.setFlexWrap(FlexWrap.WRAP);
            // Three or six in a row, a row that is not full centred, the icon no larger than an app icon (ShortcutRows)
            shortcuts.setJustifyContent(JustifyContent.CENTER);
            boolean landscape = getResources().getConfiguration().orientation
                    == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
            int cellWidth = ShortcutRows.cellWidth(room, landscape);
            int iconSize = ShortcutRows.iconSize(cellWidth, Launcher.workspaceIconAndFolderSize);
            for (WidgetGroups.Entry entry : group.shortcuts) {
                // Its icon, its name and "Shortcut" in the accent colour (G1)
                LinearLayout item = new LinearLayout(getContext());
                item.setOrientation(LinearLayout.VERTICAL);
                item.setGravity(Gravity.CENTER_HORIZONTAL);
                View cell = mHost.makeCell(entry.payload, item, iconSize, iconSize);
                int[] known = mHost.knownPreviewSize(entry.payload, iconSize, iconSize);
                LinearLayout.LayoutParams cellLp = known != null ? new LinearLayout.LayoutParams(known[0], known[1])
                        : new LinearLayout.LayoutParams(iconSize, iconSize);
                cellLp.gravity = Gravity.CENTER_HORIZONTAL;
                item.addView(cell, cellLp);
                addLine(item, mHost.entryLabel(entry.payload), Color.WHITE, 14, false);
                addLine(item, getContext().getString(R.string.widget_list_shortcut), ThemeAccent.color(getContext()), 12,
                        false);
                FlexboxLayout.LayoutParams itemLp = new FlexboxLayout.LayoutParams(cellWidth,
                        LayoutParams.WRAP_CONTENT);
                itemLp.bottomMargin = dp(12);
                shortcuts.addView(item, itemLp);
                mHost.loadPreview(cell, entry.payload, iconSize, iconSize);
            }
            content.addView(shortcuts, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,
                    LayoutParams.WRAP_CONTENT));
        }
    }
}

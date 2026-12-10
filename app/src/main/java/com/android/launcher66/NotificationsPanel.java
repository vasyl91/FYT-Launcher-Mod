package com.android.launcher66;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * The content of the dialog with all of an app's notifications ({@code NotificationsDialog}, round 35).
 *
 * <p>The rules (the owner, 2026-12-03):
 * <ul>
 *   <li>The app's name on top, the notifications under it, "Clear" at the bottom right. Only the list scrolls, with the
 *       menu's scroll bar ({@link MenuScrollbar}).</li>
 *   <li>The panel is the item menu's ({@link ItemMenuPanelDrawable}) without an arrow. Every text is bold: the name and
 *       "Clear" at 130 % of the grid icon's label, the notifications at 115 %, each times the font scale
 *       ({@link ItemMenuSize}). "Clear" is in the accent, as the buttons of the settings' dialogs.</li>
 *   <li>A notification: its title in white with its time on the right in {@code gray_medium}, its text under them in
 *       {@code gray_medium}, up to {@link #TEXT_LINES} lines (the whole text of a conversation, a long text or an
 *       inbox). The notifications are parted like the menu's actions.</li>
 *   <li>Without notifications the list says so ("No notifications") and "Clear" does nothing.</li>
 *   <li>A tap on a notification asks the dialog to open it ({@link Listener#onOpen}).</li>
 *   <li>A notification the user may clear goes with a swipe to the right, as in the system's panel; one that cannot be
 *       cleared (ongoing, "no clear") does not move ({@link #swipeDirs}) and stays.</li>
 * </ul>
 */
final class NotificationsPanel extends LinearLayout {

    /** What the panel asks of its dialog. */
    interface Listener {
        /** "Clear": every notification of the app that can be cleared. */
        void onClear();

        /** A tap on the notification with this key. */
        void onOpen(String key);

        /** The notification with this key was swiped away; the panel no longer shows it. */
        void onSwiped(String key);
    }

    static final int TEXT_LINES = 10;

    private final TextView mTitle;
    private final RecyclerView mList;
    private final TextView mEmpty;
    private final TextView mClear;
    private final View mTopLine;
    private final View mBottomLine;
    private final Adapter mAdapter = new Adapter();
    private final float mNotificationPx;
    private final int mStroke;
    private Listener mListener;

    NotificationsPanel(Context context) {
        super(context);
        setOrientation(VERTICAL);
        mStroke = Math.max(1, Math.round(context.getResources().getDisplayMetrics().density));
        int radius = AppSearchBar.topGeometry(context).px(ItemMenuSize.RADIUS);
        ItemMenuPanelDrawable panel = new ItemMenuPanelDrawable(ContextCompat.getColor(context, R.color.dark_surface),
                ContextCompat.getColor(context, R.color.gray_medium), mStroke, radius);
        setBackground(panel);
        setPadding(mStroke, mStroke, mStroke, mStroke);

        float label = ItemMenuContent.labelPx(context);
        float scale = ItemMenuContent.fontScale(context);
        float titlePx = ItemMenuSize.textPx(label, ItemMenuSize.ACTION_TEXT, scale);
        mNotificationPx = ItemMenuSize.textPx(label, ItemMenuSize.NOTIFICATION_TEXT, scale);
        int side = ItemMenuContent.dp(context, 16f);
        int vertical = ItemMenuContent.dp(context, 12f);
        int line = Math.max(1, ItemMenuContent.dp(context, 1f));
        int divider = ContextCompat.getColor(context, R.color.settings_divider);

        mTitle = ItemMenuContent.text(context, "", titlePx, Color.WHITE);
        mTitle.setSingleLine(true);
        mTitle.setEllipsize(TextUtils.TruncateAt.END);
        mTitle.setPadding(side, vertical, side, vertical);
        addView(mTitle, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        mTopLine = ItemMenuContent.divider(context, 1f, line, divider);
        addView(mTopLine);

        FrameLayout middle = new FrameLayout(context);
        mList = new RecyclerView(context) {
            private final MenuScrollbar mBar = new MenuScrollbar(context);

            @Override
            public void draw(Canvas canvas) {
                super.draw(canvas);
                mBar.draw(canvas, 0f, 0f, getWidth(), getHeight(), computeVerticalScrollOffset(),
                        computeVerticalScrollRange(), computeVerticalScrollExtent());
            }
        };
        mList.setLayoutManager(new LinearLayoutManager(context));
        mList.setAdapter(mAdapter);
        mList.setVerticalScrollBarEnabled(false);
        mList.setOverScrollMode(OVER_SCROLL_NEVER);
        mList.addItemDecoration(new Dividers(divider, line));
        new ItemTouchHelper(new Swipe()).attachToRecyclerView(mList);
        middle.addView(mList, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        mEmpty = ItemMenuContent.text(context, context.getString(R.string.notifications_none), mNotificationPx,
                ContextCompat.getColor(context, R.color.gray_medium));
        mEmpty.setGravity(Gravity.CENTER);
        mEmpty.setPadding(side, vertical, side, vertical);
        mEmpty.setVisibility(GONE);
        middle.addView(mEmpty, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        addView(middle, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        mBottomLine = ItemMenuContent.divider(context, 1f, line, divider);
        addView(mBottomLine);
        mClear = ItemMenuContent.text(context, context.getString(R.string.notifications_clear), titlePx,
                ThemeAccent.color(context));
        mClear.setPadding(side, vertical, side, vertical);
        mClear.setOnClickListener(v -> {
            if (mListener != null && !mAdapter.rows.isEmpty()) {
                mListener.onClear();
            }
        });
        LayoutParams clearParams = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        clearParams.gravity = Gravity.END;
        addView(mClear, clearParams);
    }

    void setListener(Listener listener) {
        mListener = listener;
    }

    void setTitle(CharSequence title) {
        mTitle.setText(title);
    }

    /** The notifications, newest first; none shows the empty state. */
    void setRows(List<AppNotifications.Row> rows) {
        mAdapter.rows = new ArrayList<>(rows);
        mAdapter.notifyDataSetChanged();
        showState();
    }

    private void showState() {
        boolean none = mAdapter.rows.isEmpty();
        mEmpty.setVisibility(none ? VISIBLE : GONE);
        mClear.setEnabled(!none);
        mClear.setAlpha(none ? 0.5f : 1f);
    }

    /** The directions the notification at this position can be swiped in: right when it can be cleared, else none. */
    int swipeDirs(int position) {
        if (position < 0 || position >= mAdapter.rows.size() || !mAdapter.rows.get(position).clearable) {
            return 0;
        }
        return ItemTouchHelper.RIGHT;
    }

    /** Takes the notification at this position away after a swipe; false (nothing changes) for one that stays. */
    boolean swipe(int position) {
        if (swipeDirs(position) == 0) {
            return false;
        }
        AppNotifications.Row row = mAdapter.rows.remove(position);
        mAdapter.notifyItemRemoved(position);
        showState();
        if (mListener != null) {
            mListener.onSwiped(row.key);
        }
        return true;
    }

    /** A tap on the notification at this position. */
    void open(int position) {
        if (position >= 0 && position < mAdapter.rows.size() && mListener != null) {
            mListener.onOpen(mAdapter.rows.get(position).key);
        }
    }

    List<AppNotifications.Row> rows() {
        return mAdapter.rows;
    }

    RecyclerView list() {
        return mList;
    }

    TextView title() {
        return mTitle;
    }

    TextView empty() {
        return mEmpty;
    }

    TextView clear() {
        return mClear;
    }

    /**
     * The height the panel wants at this width with every notification in view: the dialog keeps it between its least
     * and its most ({@link ItemMenuSize.Dialog#height}), and only the list scrolls.
     */
    int naturalHeight(int width) {
        int inner = Math.max(1, width - 2 * mStroke);
        int exactly = View.MeasureSpec.makeMeasureSpec(inner, View.MeasureSpec.EXACTLY);
        int unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        int height = 2 * mStroke;
        for (View view : new View[] {mTitle, mTopLine, mBottomLine, mClear}) {
            view.measure(exactly, unspecified);
            height += view.getMeasuredHeight();
        }
        if (mAdapter.rows.isEmpty()) {
            mEmpty.measure(exactly, unspecified);
            return height + mEmpty.getMeasuredHeight();
        }
        int line = Math.max(1, ItemMenuContent.dp(getContext(), 1f));
        for (int i = 0; i < mAdapter.rows.size(); i++) {
            Holder holder = mAdapter.onCreateViewHolder(mList, 0);
            mAdapter.onBindViewHolder(holder, i);
            holder.itemView.measure(exactly, unspecified);
            height += holder.itemView.getMeasuredHeight() + (i > 0 ? line : 0);
        }
        return height;
    }

    /** One notification: the title and the time on one line, the text under them. */
    static View notificationView(Context context, float textPx) {
        int side = ItemMenuContent.dp(context, 16f);
        int vertical = ItemMenuContent.dp(context, 12f);
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(VERTICAL);
        box.setPadding(side, vertical, side, vertical);
        box.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout top = new LinearLayout(context);
        top.setOrientation(HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = ItemMenuContent.text(context, "", textPx, Color.WHITE);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        top.addView(title, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView time = ItemMenuContent.text(context, "", textPx, ContextCompat.getColor(context, R.color.gray_medium));
        time.setSingleLine(true);
        LayoutParams timeParams = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        timeParams.setMarginStart(ItemMenuContent.dp(context, 12f));
        top.addView(time, timeParams);
        box.addView(top);
        TextView text = ItemMenuContent.text(context, "", textPx, ContextCompat.getColor(context, R.color.gray_medium));
        text.setMaxLines(TEXT_LINES);
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setPadding(0, ItemMenuContent.dp(context, 4f), 0, 0);
        box.addView(text);
        box.addView(ItemMenuContent.progressBar(context));
        return box;
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView time;
        final TextView text;
        final ProgressBar progress;

        Holder(View view) {
            super(view);
            LinearLayout box = (LinearLayout) view;
            LinearLayout top = (LinearLayout) box.getChildAt(0);
            title = (TextView) top.getChildAt(0);
            time = (TextView) top.getChildAt(1);
            text = (TextView) box.getChildAt(1);
            progress = (ProgressBar) box.getChildAt(2);
        }
    }

    private final class Adapter extends RecyclerView.Adapter<Holder> {
        List<AppNotifications.Row> rows = new ArrayList<>();

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            Holder holder = new Holder(notificationView(parent.getContext(), mNotificationPx));
            holder.itemView.setBackground(ItemMenuContent.pressed());
            holder.itemView.setOnClickListener(v -> open(holder.getBindingAdapterPosition()));
            return holder;
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            AppNotifications.Row row = rows.get(position);
            CharSequence title = row.text.title;
            CharSequence text = row.text.fullText.length() > 0 ? row.text.fullText : row.text.text;
            if (title.length() == 0) {
                title = mTitle.getText();
            }
            holder.title.setText(title);
            holder.time.setText(DateUtils.getRelativeTimeSpanString(row.postTime, System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE));
            holder.text.setText(text);
            holder.text.setVisibility(text.length() > 0 ? VISIBLE : GONE);
            ItemMenuContent.bindProgress(holder.progress, row.progress);
            holder.itemView.setTag(row.key);
        }

        @Override
        public int getItemCount() {
            return rows.size();
        }
    }

    /** Swipes to the right only, and only a notification that can be cleared ({@link #swipeDirs}). */
    private final class Swipe extends ItemTouchHelper.SimpleCallback {
        Swipe() {
            super(0, ItemTouchHelper.RIGHT);
        }

        @Override
        public int getSwipeDirs(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder holder) {
            return swipeDirs(holder.getBindingAdapterPosition());
        }

        @Override
        public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder holder,
                @NonNull RecyclerView.ViewHolder target) {
            return false;
        }

        @Override
        public void onSwiped(@NonNull RecyclerView.ViewHolder holder, int direction) {
            int position = holder.getBindingAdapterPosition();
            if (!swipe(position) && position != RecyclerView.NO_POSITION) {
                // The model changed under the finger: the row comes back
                mAdapter.notifyItemChanged(position);
            }
        }
    }

    /** A line of {@code settings_divider} across 90 % of the list between two notifications, as in the menu. */
    private static final class Dividers extends RecyclerView.ItemDecoration {
        private final Paint mPaint = new Paint();
        private final int mHeight;

        Dividers(int color, int height) {
            mPaint.setColor(color);
            mHeight = height;
        }

        @Override
        public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent,
                @NonNull RecyclerView.State state) {
            outRect.set(0, parent.getChildAdapterPosition(view) > 0 ? mHeight : 0, 0, 0);
        }

        @Override
        public void onDraw(@NonNull Canvas canvas, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
            float side = parent.getWidth() * (1f - ItemMenuContent.ACTION_DIVIDER_SHARE) / 2f;
            for (int i = 0; i < parent.getChildCount(); i++) {
                View child = parent.getChildAt(i);
                if (parent.getChildAdapterPosition(child) <= 0) {
                    continue;
                }
                float bottom = child.getTop() + child.getTranslationY();
                canvas.drawRect(side, bottom - mHeight, parent.getWidth() - side, bottom, mPaint);
            }
        }
    }
}

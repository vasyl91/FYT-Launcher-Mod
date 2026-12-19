package com.android.launcher66.settings;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.view.OneShotPreDrawListener;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.ThemeAccent;

/**
 * "Edit" in the menu of a home-screen folder opens the second settings screen with the folders' settings alone
 * (the owner, 2026-12-19). The rules:
 * <ul>
 *   <li>The rows from {@link Keys#FOLDERS_BACKGROUND} to {@link Keys#FOLDER_FOLLOW_GRID} are centred together, using
 *       their actual heights after text scaling, and pulse twice in the accent.</li>
 *   <li>They are the only rows that can be changed: the rest of the list lies under a dark scrim, takes no touch
 *       (a gesture that starts there is eaten to its end), no key focus and no accessibility
 *       ({@link DimmingPreferenceAdapter#onlyRows}).</li>
 *   <li>The list does not scroll once they are centred ({@link Layout}): no drag, fling, key or accessibility
 *       scroll.</li>
 *   <li>The mode holds after a turn of the screen (centred again, without the pulse). The toolbar and Back still close
 *       the settings.</li>
 * </ul>
 */
final class FolderSettingsFocus extends RecyclerView.ItemDecoration {
    private static final String TAG = "FolderSettingsFocus";
    /** The scrim over the rows that cannot be changed: black at about 60 %. */
    static final int SCRIM = 0x99000000;
    /** How often the centring is tried again when a restored scroll position put the rows out of sight. */
    private static final int RETRIES = 3;

    private final RecyclerView list;
    private final Paint tint = new Paint();
    private final Paint scrim = new Paint();
    private final ValueAnimator pulse = ValueAnimator.ofInt(0, 48, 0);
    private OneShotPreDrawListener pending;
    private int first = -1;
    private int last = -1;
    /** The folder's rows' top and bottom edge in the list's coordinates, as {@link #band} found them. */
    private final int[] band = new int[2];

    private final RecyclerView.OnItemTouchListener guard = new RecyclerView.SimpleOnItemTouchListener() {
        private boolean eating;

        @Override public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                eating = !inBand(e.getY());
            }
            boolean eaten = eating;
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                eating = false;
            }
            return eaten;
        }

        @Override public void onTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                eating = false;
            }
        }
    };

    /** The settings' list in the folder mode: it stops scrolling once the folder's rows are centred. */
    static final class Layout extends LinearLayoutManager {
        private boolean locked;

        Layout(Context context) {
            super(context);
        }

        void lock(boolean lock) {
            locked = lock;
        }

        @Override public boolean canScrollVertically() {
            return !locked && super.canScrollVertically();
        }
    }

    FolderSettingsFocus(RecyclerView list) {
        this.list = list;
    }

    /**
     * Turns the mode on: only the folder's rows can be changed, centred, with the list locked.
     *
     * @param highlight whether the rows pulse (the first opening, not a turn of the screen)
     */
    void show(boolean highlight) {
        if (!(list.getAdapter() instanceof DimmingPreferenceAdapter adapter)
                || !(list.getLayoutManager() instanceof LinearLayoutManager layout)) return;
        first = adapter.getPreferenceAdapterPosition(Keys.FOLDERS_BACKGROUND);
        last = adapter.getPreferenceAdapterPosition(Keys.FOLDER_FOLLOW_GRID);
        if (first < 0 || last < 0) {
            Log.w(TAG, "The folder's settings are not on this screen: the whole list stays usable");
            return;
        }
        adapter.onlyRows(Keys.FOLDERS_BACKGROUND, Keys.FOLDER_FOLLOW_GRID);
        scrim.setColor(SCRIM);
        tint.setColor(ThemeAccent.color(list.getContext()));
        tint.setAlpha(0);
        list.addItemDecoration(this);
        list.addOnItemTouchListener(guard);
        centre(layout, highlight, RETRIES);
    }

    private void centre(LinearLayoutManager layout, boolean highlight, int retries) {
        if (layout instanceof Layout lockable) lockable.lock(false);
        layout.scrollToPositionWithOffset(first, 0);
        pending = OneShotPreDrawListener.add(list, () -> {
            pending = null;
            View top = layout.findViewByPosition(first);
            View bottom = layout.findViewByPosition(last);
            if (top == null || bottom == null) {
                // A scroll position restored after a turn of the screen came after ours: once more
                if (retries > 0) centre(layout, highlight, retries - 1);
                else if (layout instanceof Layout lockable) lockable.lock(true);
                return;
            }
            int viewport = list.getHeight() - list.getPaddingTop() - list.getPaddingBottom();
            int offset = (viewport - (bottom.getBottom() - top.getTop())) / 2;
            // In keyboard mode RecyclerView would otherwise reveal its first focusable row
            // again on the next layout, moving the two highlighted preferences down.
            if (!list.isInTouchMode()) top.requestFocus();
            list.scrollBy(0, top.getTop() - list.getPaddingTop() - offset);
            if (layout instanceof Layout lockable) lockable.lock(true);
            if (highlight) highlight();
        });
    }

    private void highlight() {
        pulse.setDuration(600);
        pulse.setRepeatCount(1);
        pulse.addUpdateListener(animation -> {
            tint.setAlpha((int) animation.getAnimatedValue());
            list.invalidate();
        });
        pulse.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(@NonNull Animator animation) {
                tint.setAlpha(0);
                list.invalidate();
            }
        });
        pulse.start();
    }

    /** Whether a touch at this height is on the folder's rows, as they lie now. */
    private boolean inBand(float y) {
        return band(list) && y >= band[0] && y < band[1];
    }

    /** Finds the edges of the folder's rows that are on the screen; false when none is. */
    private boolean band(RecyclerView parent) {
        int top = Integer.MAX_VALUE;
        int bottom = Integer.MIN_VALUE;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View row = parent.getChildAt(i);
            int position = parent.getChildAdapterPosition(row);
            if (position < first || position > last) continue;
            top = Math.min(top, Math.round(row.getTop() + row.getTranslationY()));
            bottom = Math.max(bottom, Math.round(row.getBottom() + row.getTranslationY()));
        }
        band[0] = top;
        band[1] = bottom;
        return top < bottom;
    }

    // Drawing over the list leaves the original row backgrounds and recycled views untouched.
    @Override public void onDrawOver(@NonNull Canvas canvas, @NonNull RecyclerView parent,
            @NonNull RecyclerView.State state) {
        int width = parent.getWidth();
        int height = parent.getHeight();
        if (!band(parent)) {
            canvas.drawRect(0, 0, width, height, scrim);
            return;
        }
        if (tint.getAlpha() > 0) {
            canvas.drawRect(0, band[0], width, band[1], tint);
        }
        // Everything but the folder's rows, also the empty space above and below them
        if (band[0] > 0) canvas.drawRect(0, 0, width, band[0], scrim);
        if (band[1] < height) canvas.drawRect(0, band[1], width, height, scrim);
    }

    void cancel() {
        if (pending != null) pending.removeListener();
        pending = null;
        pulse.cancel();
        list.removeOnItemTouchListener(guard);
        list.removeItemDecoration(this);
    }
}

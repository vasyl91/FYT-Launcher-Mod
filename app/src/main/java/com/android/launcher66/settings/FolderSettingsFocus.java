package com.android.launcher66.settings;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.view.OneShotPreDrawListener;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.ThemeAccent;

/** Centre both home folder preferences together, using their actual heights after text scaling. */
final class FolderSettingsFocus extends RecyclerView.ItemDecoration {
    private final RecyclerView list;
    private final Paint tint = new Paint();
    private final ValueAnimator pulse = ValueAnimator.ofInt(0, 48, 0);
    private OneShotPreDrawListener pending;
    private int first;
    private int last;

    FolderSettingsFocus(RecyclerView list) {
        this.list = list;
    }

    void show() {
        if (!(list.getAdapter() instanceof DimmingPreferenceAdapter adapter)
                || !(list.getLayoutManager() instanceof LinearLayoutManager layout)) return;
        first = adapter.getPreferenceAdapterPosition(Keys.FOLDERS_BACKGROUND);
        last = adapter.getPreferenceAdapterPosition(Keys.FOLDER_FOLLOW_GRID);
        if (first < 0 || last < 0) return;
        layout.scrollToPositionWithOffset(first, 0);
        pending = OneShotPreDrawListener.add(list, () -> {
            pending = null;
            View top = layout.findViewByPosition(first);
            View bottom = layout.findViewByPosition(last);
            if (top == null || bottom == null) return;
            int viewport = list.getHeight() - list.getPaddingTop() - list.getPaddingBottom();
            int offset = (viewport - (bottom.getBottom() - top.getTop())) / 2;
            // In keyboard mode RecyclerView would otherwise reveal its first focusable row
            // again on the next layout, moving the two highlighted preferences down.
            if (!list.isInTouchMode()) top.requestFocus();
            list.scrollBy(0, top.getTop() - list.getPaddingTop() - offset);
            highlight();
        });
    }

    private void highlight() {
        tint.setColor(ThemeAccent.color(list.getContext()));
        tint.setAlpha(0);
        list.addItemDecoration(this);
        pulse.setDuration(600);
        pulse.setRepeatCount(1);
        pulse.addUpdateListener(animation -> {
            tint.setAlpha((int) animation.getAnimatedValue());
            list.invalidate();
        });
        pulse.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(@NonNull Animator animation) {
                list.removeItemDecoration(FolderSettingsFocus.this);
            }
        });
        pulse.start();
    }

    // Drawing over the list leaves the original row backgrounds and recycled views untouched.
    @Override public void onDrawOver(@NonNull Canvas canvas, @NonNull RecyclerView parent,
            @NonNull RecyclerView.State state) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View row = parent.getChildAt(i);
            int position = parent.getChildAdapterPosition(row);
            if (position == first || position == last) {
                canvas.drawRect(row.getLeft(), row.getTop(), row.getRight(), row.getBottom(), tint);
            }
        }
    }

    void cancel() {
        if (pending != null) pending.removeListener();
        pulse.cancel();
    }
}

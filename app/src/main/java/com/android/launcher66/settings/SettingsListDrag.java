package com.android.launcher66.settings;

import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;

import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.recyclerview.widget.RecyclerView;

/** Keep the first vertical drag pixel-for-pixel, including travel before RecyclerView
 * takes the gesture from a clickable row. RecyclerView still owns taps, velocity and flings. */
final class SettingsListDrag extends RecyclerView.SimpleOnItemTouchListener implements Runnable {
    static void install(FragmentManager manager) {
        manager.registerFragmentLifecycleCallbacks(new FragmentManager.FragmentLifecycleCallbacks() {
            @Override public void onFragmentViewCreated(FragmentManager fm, Fragment page, View root, Bundle state) {
                bind(root);
            }
        }, false);
    }

    private static void bind(View view) {
        if (view instanceof RecyclerView list) {
            list.addOnItemTouchListener(new SettingsListDrag(list));
        } else if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) bind(group.getChildAt(i));
        }
    }

    private final RecyclerView list;
    private final int slop;
    private boolean tracking, pending;
    private float start;
    private int remaining;
    private final RecyclerView.OnScrollListener consumed = new RecyclerView.OnScrollListener() {
        @Override public void onScrolled(RecyclerView view, int dx, int dy) {
            remaining -= dy;
        }
    };

    private SettingsListDrag(RecyclerView list) {
        this.list = list;
        slop = ViewConfiguration.get(list.getContext()).getScaledTouchSlop();
    }

    @Override public boolean onInterceptTouchEvent(RecyclerView view, MotionEvent event) {
        if (pending) {
            list.removeCallbacks(this);
            run();
        }
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            tracking = list.getScrollState() == RecyclerView.SCROLL_STATE_IDLE
                    && list.getLayoutManager() != null && list.getLayoutManager().canScrollVertically();
            start = event.getY();
        } else if (action != MotionEvent.ACTION_MOVE || event.getPointerCount() != 1) {
            tracking = false;
        } else if (tracking) {
            remaining = Math.round(start) - Math.round(event.getY());
            if (Math.abs(remaining) > slop) {
                tracking = false;
                pending = true;
                // When the list itself owns DOWN it already consumes part of this MOVE.
                list.addOnScrollListener(consumed);
                list.post(this);
            }
        }
        return false;
    }

    @Override public void run() {
        if (!pending) return;
        pending = false;
        list.removeOnScrollListener(consumed);
        if (remaining != 0 && list.getScrollState() == RecyclerView.SCROLL_STATE_DRAGGING
                && list.isAttachedToWindow()) list.scrollBy(0, remaining);
    }
}

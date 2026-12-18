package com.android.launcher66.settings;

import android.graphics.RectF;
import android.view.View;

import com.android.launcher66.R;

final class StatsArrows {
    private StatsArrows() {}

    static void show(View root, boolean stats) {
        if (root == null) return;
        // The invisible group still anchors the selection, the arrows and Confirm.
        root.findViewById(R.id.creator_buttons).setVisibility(stats ? View.INVISIBLE : View.VISIBLE);
        root.findViewById(R.id.stats_arrows).setVisibility(stats ? View.VISIBLE : View.GONE);
    }

    static RectF step(int id, RectF current, int left, int top, int right, int bottom) {
        RectF next = new RectF(current);
        // An oversized window pinned on one axis can still move on the other (StatsBarFit).
        if (id == R.id.stats_up && current.top - 1 >= top) next.offset(0, -1);
        else if (id == R.id.stats_down && current.bottom + 1 <= bottom) next.offset(0, 1);
        else if (id == R.id.stats_left && current.left - 1 >= left) next.offset(-1, 0);
        else if (id == R.id.stats_right && current.right + 1 <= right) next.offset(1, 0);
        else return null;
        return next;
    }
}

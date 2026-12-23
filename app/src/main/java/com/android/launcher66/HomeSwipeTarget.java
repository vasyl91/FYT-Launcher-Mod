package com.android.launcher66;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.android.launcher66.HomeSwipe.Step;

/**
 * Which directions the touched content can use at DOWN. A list keeps a swipe it can scroll,
 * even if it reaches its end during the gesture. An empty list, a non-scrolling widget or a
 * list at its limit leaves that direction to the launcher. Inspect only the touched branch
 * of the actual window, including the scale and translation of hosted widgets.
 */
final class HomeSwipeTarget {
    private final int[] origin = new int[2];
    private final Rect bounds = new Rect();

    /** @return a set of {@link Step#bit} */
    int scrollDirections(View root, float rawX, float rawY) {
        root.getRootView().getLocationOnScreen(origin);
        return directions(root, (int) (rawX - origin[0]), (int) (rawY - origin[1]));
    }

    private int directions(View view, int x, int y) {
        // A clipped weekday or music label can report vertical overflow in both directions.
        // Without a movement method the label cannot scroll under the finger.
        if (view instanceof TextView text && text.getMovementMethod() == null) return 0;
        int result = 0;
        if (view.canScrollVertically(1)) result |= Step.UP.bit;
        if (view.canScrollVertically(-1)) result |= Step.DOWN.bit;
        if (view.canScrollHorizontally(1)) result |= Step.LEFT.bit;
        if (view.canScrollHorizontally(-1)) result |= Step.RIGHT.bit;
        if (view instanceof ViewGroup group) {
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View child = group.getChildAt(i);
                if (child.getVisibility() == View.VISIBLE && child.getAlpha() > 0f
                        && child.getGlobalVisibleRect(bounds) && bounds.contains(x, y)) {
                    return result | directions(child, x, y);
                }
            }
        }
        return result;
    }
}

package com.android.launcher66;

import android.view.View;

/** A single, absolute slide position. Neither an animator nor a previous gesture owns these properties. */
final class DrawerPosition {
    private DrawerPosition() {}

    static void apply(View drawer, float open, int travel) {
        drawer.setTranslationX(0f);
        drawer.setTranslationY((1f - open) * travel);
        drawer.setScaleX(1f);
        drawer.setScaleY(1f);
        drawer.setAlpha(1f);
    }

    static void finish(View drawer, boolean open) {
        drawer.animate().cancel();
        drawer.clearAnimation();
        drawer.setLayerType(View.LAYER_TYPE_NONE, null);
        drawer.setVisibility(open ? View.VISIBLE : View.GONE);
        apply(drawer, 1f, 0);
        drawer.invalidate();
    }
}

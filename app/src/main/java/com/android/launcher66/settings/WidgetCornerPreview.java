package com.android.launcher66.settings;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.widget.FrameLayout;

import com.android.launcher66.HomeWidgetCorners;
import com.android.launcher66.R;
import com.android.launcher66.WidgetCorners;

/**
 * The sample of "App widgets": a clock widget, as Android's own, on the home screen's wallpaper, with the corners the
 * slider below gives. They are as large here as on the home screen.
 */
public final class WidgetCornerPreview extends FrameLayout {
    private final GradientDrawable card = new GradientDrawable();
    private boolean loadingStarted;

    public WidgetCornerPreview(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override protected void onFinishInflate() {
        super.onFinishInflate();
        card.setColor(0xFFECEFF1);
        // Seen on a white wallpaper as well
        card.setStroke(Math.max(1, Math.round(getResources().getDisplayMetrics().density)), 0x26000000);
        findViewById(R.id.widget_corner_sample).setBackground(card);
        show(WidgetCorners.START_DP);
    }

    void show(int radiusDp) {
        card.setCornerRadius(HomeWidgetCorners.px(getContext(), radiusDp));
    }

    @Override protected void onSizeChanged(int w, int h, int oldWidth, int oldHeight) {
        super.onSizeChanged(w, h, oldWidth, oldHeight);
        if (w <= 0 || h <= 0 || loadingStarted) return;
        loadingStarted = true;
        PopupPreviewView.wallpaper(findViewById(R.id.widget_corner_wallpaper), w, h);
    }
}

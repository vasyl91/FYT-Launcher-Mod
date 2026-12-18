package com.android.launcher66.settings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.MotionEvent;

import com.android.launcher66.BarBackground;
import com.android.launcher66.HomeRadioLayout.Part;
import com.android.launcher66.HomeRadioWidget;
import com.android.launcher66.HomeWidgetLayout;
import com.android.launcher66.R;
import com.android.launcher66.ViewTint;
import com.android.launcher66.WidgetStyler;

final class HomeRadioPreview extends HomeRadioWidget implements HomeWidgetGuides.Preview<Part> {
    private final HomeWidgetGuides<Part> guides = new HomeWidgetGuides<>(this, Part.values());

    HomeRadioPreview(Context context) {
        super(context, null);
        setBackground(BarBackground.widgets(context, prefs));
        setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
    }

    @Override public HomeWidgetGuides<Part> guides() { return guides; }
    @Override public void setSourceWidth(int pixels) { sourceWidth = pixels; }

    @Override public void display(HomeWidgetLayout<Part> draft) {
        guides.display(draft);
        edit(draft);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        guides.updateGaps();
        int tint = WidgetStyler.widgetsTint(prefs);
        guides.styleLine(findViewById(R.id.tv_band), Part.BAND, tint);
        guides.styleLine(findViewById(R.id.tv_freq), Part.FREQUENCY, tint);
        guides.styleLine(findViewById(R.id.tv_unit), Part.UNIT, tint);
        ViewTint.tintBackground(findViewById(R.id.radio_btn_prev), guides.collision(Part.PREVIOUS) ? Color.BLACK : tint);
        ViewTint.tintBackground(findViewById(R.id.radio_btn_next), guides.collision(Part.NEXT) ? Color.BLACK : tint);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        guides.drawCollisions(canvas);
        super.dispatchDraw(canvas);
        guides.draw(canvas);
    }

    // Dragging a preview control moves its rectangle and must never tune a station.
    @Override public boolean onInterceptTouchEvent(MotionEvent event) { return true; }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent event) { return guides.onTouchEvent(event); }
}

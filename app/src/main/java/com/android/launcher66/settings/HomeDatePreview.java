package com.android.launcher66.settings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.widget.TextView;

import com.android.launcher66.BarBackground;
import com.android.launcher66.BarDate.Part;
import com.android.launcher66.HomeWidgetLayout;
import com.android.launcher66.WidgetStyler;
import com.fyt.widget.HomeDateWidget;

/** The workspace view with the creator's hit testing, resize highlights and non-persistent guides. */
public final class HomeDatePreview extends HomeDateWidget implements HomeWidgetGuides.Preview<Part> {
    private final HomeWidgetGuides<Part> guides = new HomeWidgetGuides<>(this, Part.values());
    private int sourceWidth;

    @Override public HomeWidgetGuides<Part> guides() { return guides; }

    @Override public void setSourceWidth(int pixels) {
        sourceWidth = pixels;
    }

    @Override protected float textScale(int width) {
        return sourceWidth > 0 ? width / (float) sourceWidth : 1f;
    }

    public HomeDatePreview(Context context, AttributeSet attrs) {
        super(context, attrs, true);
        setBackground(BarBackground.widgets(context, prefs));
    }

    @Override public void display(HomeWidgetLayout<Part> draft) {
        guides.display(draft);
        edit(draft);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        guides.updateGaps();
        int tint = WidgetStyler.widgetsTint(prefs);
        for (int i = 0; i < getChildCount(); i++) {
            TextView line = (TextView) getChildAt(i);
            guides.styleLine(line, (Part) line.getTag(), tint);
        }
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        guides.draw(canvas);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent event) {
        return guides.onTouchEvent(event);
    }
}

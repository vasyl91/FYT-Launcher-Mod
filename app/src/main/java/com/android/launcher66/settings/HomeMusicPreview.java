package com.android.launcher66.settings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.widget.ImageView;
import android.view.MotionEvent;

import com.android.launcher66.BarBackground;
import com.android.launcher66.HomeMusicLayout.Part;
import com.android.launcher66.HomeMusicWidget;
import com.android.launcher66.HomeWidgetLayout;
import com.android.launcher66.R;
import com.android.launcher66.WidgetStyler;

final class HomeMusicPreview extends HomeMusicWidget implements HomeWidgetGuides.Preview<Part> {
    private final HomeWidgetGuides<Part> guides = new HomeWidgetGuides<>(this, Part.values());

    HomeMusicPreview(Context context) {
        super(context, null, true);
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
        guides.styleLine(findViewById(R.id.tv_musicName), Part.TRACK, tint);
        guides.styleLine(findViewById(R.id.tv_artist), Part.TRACK, tint);
        ImageView cover = findViewById(R.id.iv_album_bg);
        cover.setImageAlpha(guides.collision(Part.COVER) ? 80 : 255);
        tintControls(guides.collision(Part.POSITION) ? Color.BLACK : tint,
                guides.collision(Part.BUTTONS) ? Color.BLACK : tint);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        guides.drawCollisions(canvas);
        super.dispatchDraw(canvas);
        guides.draw(canvas);
    }

    // Dragging a preview control moves its rectangle and must never seek or start playback.
    @Override public boolean onInterceptTouchEvent(MotionEvent event) { return true; }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent event) { return guides.onTouchEvent(event); }
}

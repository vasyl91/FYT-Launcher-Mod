package com.android.launcher66.settings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Point;
import android.view.MotionEvent;
import android.widget.ImageView;
import android.widget.TextView;

import com.android.launcher66.BarBackground;
import com.android.launcher66.BarMusicBox;
import com.android.launcher66.BarMusicLayout;
import com.android.launcher66.BarMusicLayout.Part;
import com.android.launcher66.HomeWidgetLayout;
import com.android.launcher66.R;
import com.android.launcher66.ViewTint;
import com.android.launcher66.WidgetStyler;

/** The bar's music widget in its editor: the bar's own view in the shape it has there, with the areas to drag. */
@SuppressLint("ViewConstructor")
final class BarMusicPreview extends BarMusicBox implements HomeWidgetGuides.Preview<Part> {
    private static final int[] BUTTONS = {R.id.music_prev_two, R.id.music_playpause_two, R.id.music_next_two,
            R.id.music_favorite_two};

    private final HomeWidgetGuides<Part> guides = new HomeWidgetGuides<>(this, Part.values());
    private final Point onBar;
    private boolean oneRow;

    BarMusicPreview(Context context, SharedPreferences prefs, BarMusicLayout layout, boolean oneRow) {
        super(context, prefs, layout, oneRow);
        this.oneRow = oneRow;
        onBar = sizeOnBar(context, prefs);
        setBackground(BarBackground.horizontal(context, prefs, prefs.getBoolean(Keys.HORIZONTAL_BAR_TOP, false)));
        setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        // A text wider than its area scrolls here as it does on the bar
        findViewById(R.id.tv_musicName_two).setSelected(true);
        findViewById(R.id.tv_artist_two).setSelected(true);
        display(layout);
    }

    float aspect() {
        return (float) onBar.x / onBar.y;
    }

    void oneRow(boolean on) {
        oneRow = on;
    }

    @Override public HomeWidgetGuides<Part> guides() { return guides; }
    /** The texts follow the height of their area, so the widget's own width does not matter. */
    @Override public void setSourceWidth(int pixels) { }

    @Override public void display(HomeWidgetLayout<Part> draft) {
        guides.display(draft);
        arrange((BarMusicLayout) draft, oneRow);
        sampleTexts();
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        guides.updateGaps();
        int tint = WidgetStyler.barTint(prefs);
        guides.styleLine(findViewById(R.id.tv_musicName_two), Part.TRACK, tint);
        guides.styleLine(findViewById(R.id.tv_artist_two), Part.TRACK, tint);
        ((ImageView) findViewById(R.id.iv_album_bg_two)).setImageAlpha(guides.collision(Part.COVER) ? 80 : 255);
        for (int id : BUTTONS) {
            ViewTint.tintBackground(findViewById(id), guides.collision(Part.BUTTONS) ? Color.BLACK : tint);
        }
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        guides.drawCollisions(canvas);
        super.dispatchDraw(canvas);
        guides.draw(canvas);
    }

    // Dragging a preview control moves its rectangle and must never start playback.
    @Override public boolean onInterceptTouchEvent(MotionEvent event) { return true; }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent event) { return guides.onTouchEvent(event); }
}

package com.android.launcher66.settings;

import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import androidx.appcompat.widget.AppCompatSeekBar;

/** Dashes mark the portion that does not fit the cells. The native thumb retains keyboard and accessibility support. */
public final class GridValueBar extends AppCompatSeekBar {
    private final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float share=1;
    public GridValueBar(Context context,AttributeSet attrs) {
        super(context,attrs);

        line.setStrokeWidth(2*getResources().getDisplayMetrics().density);
        line.setStrokeCap(Paint.Cap.ROUND);
    }
    /** Preview every user change, writing only at release or after a keyboard step. */
    void track(android.content.SharedPreferences prefs, String key, int low, GridValueRow.Change change) {
        setOnSeekBarChangeListener(new OnSeekBarChangeListener() {
            boolean tracking;
            int value;
            @Override public void onStartTrackingTouch(android.widget.SeekBar bar) {
                tracking = true;
                value = low + bar.getProgress();
            }
            @Override public void onProgressChanged(android.widget.SeekBar bar, int progress, boolean user) {
                if (!user) return;
                value = low + progress;
                change.show(key, value);
                if (!tracking) save();
            }
            @Override public void onStopTrackingTouch(android.widget.SeekBar bar) {
                tracking = false;
                save();
            }
            private void save() { prefs.edit().putInt(key, value).apply(); }
        });
    }

    void limit(float share) {this.share=Math.max(0,Math.min(1,share));invalidate();}
    @Override protected synchronized void onDraw(Canvas c) {
        if (share >= 1) { super.onDraw(c); return; }
        float start=getPaddingLeft(), end=getWidth()-getPaddingRight();
        boolean rtl=getLayoutDirection()==LAYOUT_DIRECTION_RTL;
        float split=rtl ? end-(end-start)*share : start+(end-start)*share;
        // Keep the native track on the available part. Draw the native thumb once over both parts.
        int save=c.save();
        c.clipRect(rtl ? split : 0, 0, rtl ? getWidth() : split, getHeight());
        super.onDraw(c);
        c.restoreToCount(save);
        save=c.save();
        c.clipRect(rtl ? 0 : split, 0, rtl ? split : getWidth(), getHeight());
        float unit=getResources().getDisplayMetrics().density;
        line.setColor(0xffaaaaaa);
        line.setPathEffect(new DashPathEffect(new float[]{4*unit,4*unit},0));
        c.drawLine(rtl ? start : split,getHeight()/2f,rtl ? split : end,getHeight()/2f,line);
        c.translate(getPaddingLeft()-getThumbOffset(), getPaddingTop());
        if (getThumb() != null) getThumb().draw(c);
        c.restoreToCount(save);
    }
}

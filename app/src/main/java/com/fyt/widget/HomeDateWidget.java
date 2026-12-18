package com.fyt.widget;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

import com.android.launcher66.BarDate.Part;
import com.android.launcher66.HomeDateLayout;
import com.android.launcher66.HomeWidgetLayout;
import com.android.launcher66.HomeWidgetLayout.Box;
import com.android.launcher66.DateWidgetActions;
import com.android.launcher66.DateWidgetOptions;
import com.android.launcher66.HomePrefs;
import com.android.launcher66.R;
import com.android.launcher66.WidgetStyler;
import com.android.launcher66.settings.Keys;

import java.util.Date;
import java.util.TimeZone;

/** The preview edits a private layout but uses the same fitted lines and clock as the workspace. */
public class HomeDateWidget extends ViewGroup implements SharedPreferences.OnSharedPreferenceChangeListener {
    protected final SharedPreferences prefs;
    protected HomeWidgetLayout<Part> layout;
    private final boolean editing;
    private boolean visible;
    private boolean seconds;
    private final Runnable tick = this::refresh;

    public HomeDateWidget(Context context, AttributeSet attrs) {
        this(context, attrs, false);
    }

    protected HomeDateWidget(Context context, AttributeSet attrs, boolean editing) {
        super(context, attrs);
        this.editing = editing;
        prefs = HomePrefs.of(context);
    }

    protected final void edit(HomeWidgetLayout<Part> draft) {
        layout = draft;
        load();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!editing) DateWidgetActions.bind(this, prefs, DateWidgetOptions.HOME);
        prefs.registerOnSharedPreferenceChangeListener(this);
        load();
    }

    @Override protected void onDetachedFromWindow() {
        visible = false;
        removeCallbacks(tick);
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        super.onDetachedFromWindow();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences preferences, String key) {
        if (key == null || DateWidgetOptions.HOME.isFitKey(key)
                || (!editing && Keys.HOME_DATE_LAYOUT.equals(key)) || Keys.USER_LAYOUT.equals(key)
                || Keys.HOME_DATE_FORMAT.equals(key) || Keys.HOME_WEEKDAY_FORMAT.equals(key)
                || Keys.HOME_TIME_FORMAT.equals(key) || Keys.WIDGETS_TINT_COLOR.equals(key)) load();
    }

    @Override protected void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        if (isAttachedToWindow()) load();
    }

    private void load() {
        if (!editing || layout == null) layout = HomeDateLayout.decode(prefs.getString(Keys.HOME_DATE_LAYOUT, null));
        removeAllViews();
        int tint = WidgetStyler.widgetsTint(prefs);
        seconds = false;
        for (Part p : Part.values()) {
            if (!layout.shown(p)) continue;
            String pattern = HomeDateLayout.pattern(p, prefs.getString(HomeDateLayout.key(p), null));
            BarDateLine line = new BarDateLine(getContext(), p, pattern, false, tint,
                    prefs.getBoolean(DateWidgetOptions.HOME.fitKey(p), true));
            if (p == Part.TIME) {
                line.setId(R.id.digit_clock);
                seconds = pattern.contains("ss");
            }
            line.setTag(p);
            addView(line);
        }
        refresh();
    }

    @Override public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        visible = isVisible;
        if (visible) refresh();
        else removeCallbacks(tick);
    }

    // Settings can be opened directly, without a Launcher to receive the system minute broadcasts.
    private void refresh() {
        removeCallbacks(tick);
        Date now = new Date();
        TimeZone zone = TimeZone.getDefault();
        for (int i = 0; i < getChildCount(); i++) {
            ((BarDateLine) getChildAt(i)).update(now, zone);
        }
        long period = seconds ? 1000L : 60000L;
        if (visible) postDelayed(tick, period - System.currentTimeMillis() % period);
    }

    protected static int px(int coordinate, int size) {
        return Math.round(coordinate * (float) size / HomeDateLayout.SIZE);
    }

    protected float textScale(int width) { return 1f; }

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
        setMeasuredDimension(w, h);
        for (int i = 0; i < getChildCount(); i++) {
            View line = getChildAt(i);
            Box box = layout.box((Part) line.getTag());
            ((BarDateLine) line).scaleFixedText(textScale(w));
            line.measure(MeasureSpec.makeMeasureSpec(px(box.right(), w) - px(box.left(), w), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(px(box.bottom(), h) - px(box.top(), h), MeasureSpec.EXACTLY));
        }
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < getChildCount(); i++) {
            View line = getChildAt(i);
            Box box = layout.box((Part) line.getTag());
            int left = px(box.left(), r - l), top = px(box.top(), b - t);
            line.layout(left, top, left + line.getMeasuredWidth(), top + line.getMeasuredHeight());
        }
    }
}

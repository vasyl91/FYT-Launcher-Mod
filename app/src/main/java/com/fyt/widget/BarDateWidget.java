package com.fyt.widget;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.util.AttributeSet;
import android.widget.LinearLayout;

import com.android.launcher66.BarDate;
import com.android.launcher66.BarDate.Part;
import com.android.launcher66.DateWidgetActions;
import com.android.launcher66.DateWidgetOptions;
import com.android.launcher66.HomePrefs;
import com.android.launcher66.WidgetStyler;
import com.android.launcher66.settings.Keys;

import java.util.Collections;
import java.util.Date;
import java.util.Set;
import java.util.TimeZone;
import java.util.WeakHashMap;

/** The page and the auto-hide window can both have an attached date widget. Each gets the same time tick. */
public final class BarDateWidget extends LinearLayout implements SharedPreferences.OnSharedPreferenceChangeListener {
    private static final Set<BarDateWidget> attached = Collections.newSetFromMap(new WeakHashMap<>());
    private final SharedPreferences prefs;
    private BarDateLine seconds;
    private boolean visible;
    private final Runnable tick = this::tickSeconds;

    public BarDateWidget(Context context, AttributeSet attrs) {
        super(context, attrs);
        prefs = HomePrefs.of(context);
        setOrientation(VERTICAL);
        setBaselineAligned(false);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached.add(this);
        DateWidgetActions.bind(this, prefs, DateWidgetOptions.BAR);
        prefs.registerOnSharedPreferenceChangeListener(this);
        load();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        visible = false;
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        attached.remove(this);
        super.onDetachedFromWindow();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences preferences, String key) {
        if (key == null || DateWidgetOptions.BAR.isFitKey(key)
                || Keys.BAR_DATE_LINES.equals(key) || Keys.BAR_DATE_FORMAT.equals(key)
                || Keys.BAR_WEEKDAY_FORMAT.equals(key) || Keys.BAR_TIME_FORMAT.equals(key)
                || Keys.WIDGET_BAR_LARGE_TEXT.equals(key) || Keys.BAR_TINT_COLOR.equals(key)
                || Keys.USER_LAYOUT.equals(key)) {
            load();
        }
    }

    @Override
    protected void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        if (isAttachedToWindow()) load();
    }

    /** Only selected lines take up height. Each has its own full-width, equally weighted slot. */
    private void load() {
        removeCallbacks(tick);
        seconds = null;
        removeAllViews();
        BarDate lines = new BarDate(prefs.getString(Keys.BAR_DATE_LINES, null));
        boolean large = prefs.getBoolean(Keys.WIDGET_BAR_LARGE_TEXT, false);
        int tint = WidgetStyler.barTint(prefs);
        for (Part part : lines.order()) {
            if (!lines.shown(part)) continue;
            String pattern = part.pattern(prefs.getString(part.formatKey, null));
            BarDateLine line = new BarDateLine(getContext(), part, pattern, large, tint,
                    prefs.getBoolean(DateWidgetOptions.BAR.fitKey(part), true));
            addView(line, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
            if (part == Part.TIME && pattern.contains("ss")) seconds = line;
        }
        refresh();
    }

    /** Called on the UI thread by TimeUpdateReceiver for minute, clock, date and time zone changes. */
    public static void refreshAll() {
        for (BarDateWidget widget : attached) widget.refresh();
    }

    private void refresh() {
        Date now = new Date();
        TimeZone zone = TimeZone.getDefault();
        for (int i = 0; i < getChildCount(); i++) {
            ((BarDateLine) getChildAt(i)).update(now, zone);
        }
        scheduleSeconds();
    }

    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        visible = isVisible;
        if (visible) refresh();
        else removeCallbacks(tick);
    }

    /** Only a visible clock that actually displays seconds needs work between the system's minute ticks. */
    private void scheduleSeconds() {
        removeCallbacks(tick);
        if (visible && seconds != null) {
            postDelayed(tick, 1000L - System.currentTimeMillis() % 1000L);
        }
    }

    private void tickSeconds() {
        if (visible && seconds != null) {
            seconds.update(new Date(), TimeZone.getDefault());
            scheduleSeconds();
        }
    }
}

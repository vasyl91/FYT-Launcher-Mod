package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.android.launcher66.HomeRadioLayout.Part;
import com.android.launcher66.HomeWidgetLayout.Box;
import com.android.launcher66.settings.Keys;
import com.fyt.widget.TextSizeSearch;

import java.util.EnumMap;

import static com.android.launcher66.HomeWidgetLayout.px;

/** Shared renderer for the creator radio and its interactive preview. */
public class HomeRadioWidget extends ViewGroup implements SharedPreferences.OnSharedPreferenceChangeListener {
    protected final HomePrefs prefs;
    protected int sourceWidth;
    private final EnumMap<Part, View> views = new EnumMap<>(Part.class);
    private final float sp;
    private HomeWidgetLayout<Part> layout;
    private boolean editing;

    public HomeRadioWidget(Context context, AttributeSet attrs) {
        super(context, attrs);
        prefs = HomePrefs.of(context);
        sp = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 1,
                context.getApplicationContext().getResources().getDisplayMetrics());
        inflate(context, R.layout.home_radio_content, this);
        views.put(Part.BAND, findViewById(R.id.tv_band));
        views.put(Part.FREQUENCY, findViewById(R.id.tv_freq));
        views.put(Part.UNIT, findViewById(R.id.tv_unit));
        views.put(Part.PREVIOUS, findViewById(R.id.radio_btn_prev));
        views.put(Part.NEXT, findViewById(R.id.radio_btn_next));
        reload();
    }

    protected final void edit(HomeWidgetLayout<Part> draft) {
        editing = true;
        layout = draft;
        reload();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        prefs.registerOnSharedPreferenceChangeListener(this);
        reload();
    }

    @Override protected void onDetachedFromWindow() {
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        super.onDetachedFromWindow();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences preferences, String key) {
        if (key == null || Keys.USER_LAYOUT.equals(key) || (!editing && Keys.HOME_RADIO_LAYOUT.equals(key))
                || Keys.HOME_RADIO_FIT_BAND.equals(key) || Keys.HOME_RADIO_FIT_FREQUENCY.equals(key)
                || Keys.HOME_RADIO_FIT_UNIT.equals(key)) reload();
    }

    private void reload() {
        if (!editing) layout = new HomeRadioLayout(prefs.getString(Keys.HOME_RADIO_LAYOUT, null));
        for (Part part : Part.values()) views.get(part).setVisibility(layout.shown(part) ? VISIBLE : GONE);
        requestLayout();
        invalidate();
    }

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
        setMeasuredDimension(w, h);
        arrange(w, h, true);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        arrange(r - l, b - t, false);
    }

    private void arrange(int w, int h, boolean measure) {
        for (Part part : Part.values()) {
            if (!layout.shown(part)) continue;
            View child = views.get(part);
            Box box = layout.box(part);
            int x = px(box.left(), w), y = px(box.top(), h);
            int width = px(box.right(), w) - x, height = px(box.bottom(), h) - y;
            if (part == Part.PREVIOUS || part == Part.NEXT) {
                int side = Math.round(Math.min(width, height) * .9f);
                x += (width - side) / 2;
                y += (height - side) / 2;
                width = height = side;
            } else if (measure) {
                String key = switch (part) {
                    case BAND -> Keys.HOME_RADIO_FIT_BAND;
                    case UNIT -> Keys.HOME_RADIO_FIT_UNIT;
                    default -> Keys.HOME_RADIO_FIT_FREQUENCY;
                };
                TextView label = (TextView) child;
                float scale = sourceWidth > 0 ? (float) w / sourceWidth : 1f;
                float size = prefs.getBoolean(key, true) ? TextSizeSearch.fit(label, width, height, .9f)
                        : (part == Part.FREQUENCY ? 30 : 18) * sp * scale;
                if (label.getTextSize() != size) label.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
            }
            if (measure) child.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
            else child.layout(x, y, x + width, y + height);
        }
    }
}

package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

import androidx.constraintlayout.widget.ConstraintLayout;

import com.android.launcher66.BarWeather.Part;
import com.android.launcher66.settings.Keys;
import com.fyt.widget.TextSizeSearch;

import java.util.EnumSet;
import java.util.List;

/**
 * Three percentage rows in the weather tile. Once the outer bar gives us a fixed box,
 * measure the four children directly instead of solving a second set of constraints.
 * The XML still describes the layout for provisional measurements and previews.
 *
 * <p>With something stored on the settings page "Weather widget" the rows are the user's ({@link BarWeather}), and the
 * texts are sized here while the tile is measured. Without it the bar is built, measured and drawn as it was before that
 * page, with the texts sized by Workspace (claude/STARTUP_PROTECTION.md).
 */
public final class BarWeatherLayout extends ConstraintLayout {
    /** The usual size of a text: its line, with the room the font keeps above and below, is this share of a usual row. */
    private static final float USUAL = 0.65f / 3f / BarWeather.TEXT_WEIGHT;
    /** "Fit text": the letters are this share of the height of the row, as in the music widget (BarMusicBox). */
    private static final float FIT = 0.9f;

    private View icon, description, city, temperature;
    private boolean fixed;
    /** The user's rows, or null while the tile is the usual one. */
    private List<BarWeather.Row> rows;
    private EnumSet<Part> fitted;

    public BarWeatherLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override protected void onFinishInflate() {
        super.onFinishInflate();
        icon = findViewById(R.id.weather_imge1);
        description = findViewById(R.id.weather_weather1);
        city = findViewById(R.id.weather_city1);
        temperature = findViewById(R.id.weather_temp1);
    }

    /** The user's order, visibility and text fitting on a fresh tile; nothing where none of them was changed. */
    void arrange(SharedPreferences prefs) {
        fitted = EnumSet.noneOf(Part.class);
        if (prefs.getBoolean(Keys.BAR_WEATHER_FIT_CONDITIONS, false)) fitted.add(Part.CONDITIONS);
        if (prefs.getBoolean(Keys.BAR_WEATHER_FIT_CITY, false)) fitted.add(Part.CITY);
        if (prefs.getBoolean(Keys.BAR_WEATHER_FIT_TEMPERATURE, false)) fitted.add(Part.TEMPERATURE);
        String order = prefs.getString(Keys.BAR_WEATHER_ORDER, null);
        boolean together = prefs.getBoolean(Keys.BAR_WEATHER_ONE_LINE, true);
        if (order == null && together && fitted.isEmpty()) return;
        BarWeather weather = new BarWeather(order);
        rows = weather.rows(together, fitted);
        for (Part part : Part.values()) {
            View view = view(part);
            view.setVisibility(weather.shown(part) ? VISIBLE : GONE);
            if (!(view instanceof TextView text)) continue;
            text.setGravity(Gravity.CENTER);
            TextSizeSearch.tight(text, fitted.contains(part));
            // A text wider than its room scrolls
            text.setSelected(true);
        }
    }

    /** Whether the texts are sized here. */
    boolean arranged() {
        return rows != null;
    }

    private View view(Part part) {
        return switch (part) {
            case ICON -> icon;
            case CONDITIONS -> description;
            case CITY -> city;
            case TEMPERATURE -> temperature;
        };
    }

    /** The gestures are given to the tile by the first touch of a finger, so that nothing is added to the start. */
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN && !isLongClickable()) {
            DateWidgetActions.bindPlayer(this, HomePrefs.of(getContext()), WidgetGestures.WEATHER, v -> { });
        }
        return super.dispatchTouchEvent(event);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        boolean exact = MeasureSpec.getMode(widthSpec) == MeasureSpec.EXACTLY
                && MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY;
        fixed = exact && getChildCount() == 4
                && (rows != null || shown(icon) && shown(description) && shown(city) && shown(temperature));
        if (!fixed) {
            super.onMeasure(widthSpec, heightSpec);
            return;
        }
        int width = MeasureSpec.getSize(widthSpec);
        int height = MeasureSpec.getSize(heightSpec);
        if (rows != null) {
            arrange(width, height, true);
            setMeasuredDimension(width, height);
            return;
        }
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            LayoutParams params = (LayoutParams) child.getLayoutParams();
            child.measure(MeasureSpec.makeMeasureSpec(Math.round(width * params.matchConstraintPercentWidth),
                            MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Math.round(height * params.matchConstraintPercentHeight),
                            MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(width, height);
    }

    private void arrange(int width, int height, boolean measure) {
        for (BarWeather.Row row : rows) {
            int top = Math.round(row.top() * height), high = Math.round(row.height() * height), left = 0;
            for (Part part : row.parts()) {
                View view = view(part);
                int wide = Math.round(BarWeather.width(row, part) * width);
                if (measure) {
                    if (view instanceof TextView text) size(text, fitted.contains(part), high, height);
                    view.measure(MeasureSpec.makeMeasureSpec(wide, MeasureSpec.EXACTLY),
                            MeasureSpec.makeMeasureSpec(high, MeasureSpec.EXACTLY));
                } else {
                    place(view, left, top);
                }
                left += wide;
            }
        }
    }

    private static void size(TextView text, boolean fit, int row, int height) {
        float size = fit ? TextSizeSearch.byHeight(text.getPaint(), row * FIT)
                : TextSizeSearch.byLine(text.getPaint(), Math.min(row, height * BarWeather.TEXT_WEIGHT) * USUAL);
        if (text.getTextSize() != size) text.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
    }

    private static boolean shown(View view) {
        return view != null && view.getVisibility() != GONE;
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        if (!fixed) {
            super.onLayout(changed, left, top, right, bottom);
            return;
        }
        if (rows != null) {
            arrange(right - left, bottom - top, false);
            return;
        }
        // Spread the unused height across four equal gaps, as in the XML chain.
        int picture = icon.getMeasuredHeight();
        int text = description.getMeasuredHeight();
        int spare = bottom - top - picture - text - city.getMeasuredHeight();
        place(icon, 0, Math.round(spare * .25f));
        place(description, 0, picture + Math.round(spare * .5f));
        int last = picture + text + Math.round(spare * .75f);
        place(city, 0, last);
        place(temperature, right - left - temperature.getMeasuredWidth(), last);
    }

    private static void place(View child, int x, int y) {
        child.layout(x, y, x + child.getMeasuredWidth(), y + child.getMeasuredHeight());
    }
}

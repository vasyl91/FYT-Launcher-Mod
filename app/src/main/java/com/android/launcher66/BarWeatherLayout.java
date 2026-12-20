package com.android.launcher66;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

import androidx.constraintlayout.widget.ConstraintLayout;

/**
 * Three percentage rows in the weather tile. Once the outer bar gives us a fixed box,
 * measure the four children directly instead of solving a second set of constraints.
 * The XML still describes the layout for provisional measurements and previews.
 */
public final class BarWeatherLayout extends ConstraintLayout {
    private View icon, description, city, temperature;
    private boolean fixed;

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

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        fixed = MeasureSpec.getMode(widthSpec) == MeasureSpec.EXACTLY
                && MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                && getChildCount() == 4 && shown(icon) && shown(description) && shown(city) && shown(temperature);
        if (!fixed) {
            super.onMeasure(widthSpec, heightSpec);
            return;
        }
        int width = MeasureSpec.getSize(widthSpec);
        int height = MeasureSpec.getSize(heightSpec);
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            LayoutParams params = (LayoutParams) child.getLayoutParams();
            // The large text setting changes the height percentages on the existing views.
            child.measure(MeasureSpec.makeMeasureSpec(Math.round(width * params.matchConstraintPercentWidth),
                            MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Math.round(height * params.matchConstraintPercentHeight),
                            MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(width, height);
    }

    private static boolean shown(View view) {
        return view != null && view.getVisibility() != GONE;
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        if (!fixed) {
            super.onLayout(changed, left, top, right, bottom);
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

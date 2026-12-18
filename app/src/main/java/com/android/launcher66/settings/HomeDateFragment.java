package com.android.launcher66.settings;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.launcher66.BarDate.Part;
import com.android.launcher66.DateWidgetOptions;
import com.android.launcher66.HomeDateLayout;
import com.android.launcher66.R;
import com.android.launcher66.WidgetGestures;

public final class HomeDateFragment extends HomeWidgetFragment<Part> {
    @Override KeysForLayout layoutKeys() {
        return new KeysForLayout(Keys.HOME_DATE_LAYOUT, Keys.HOME_DATE_OUTER_X,
                Keys.HOME_DATE_OUTER_Y, Keys.HOME_DATE_INNER, Keys.HOME_DATE_SPLIT_MARGINS,
                Keys.HOME_DATE_OUTER_LEFT, Keys.HOME_DATE_OUTER_RIGHT,
                Keys.HOME_DATE_OUTER_TOP, Keys.HOME_DATE_OUTER_BOTTOM);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        getLayoutInflater().inflate(R.layout.bar_order_footer, (LinearLayout) view, true);
        super.onViewCreated(view, state);
    }

    @Override Part[] parts() { return Part.values(); }
    @Override int label(Part part) { return nameOf(part); }
    @Override HomeDateLayout decode(String value) { return HomeDateLayout.decode(value); }
    @Override HomeDatePreview newPreview(Context context) { return new HomeDatePreview(context, null); }
    @Override WidgetGestures gestures() { return WidgetGestures.date(DateWidgetOptions.HOME); }
    @Override int widgetName() { return R.string.date_widget; }
    @Override int title() { return R.string.home_date_title; }
    @Override void addDisplayPreferences(PreferenceScreen screen) { dateFormats(screen, DateWidgetOptions.HOME); }
    @Override void addFitPreferences(PreferenceCategory sizes) { dateFit(sizes, DateWidgetOptions.HOME); }
}

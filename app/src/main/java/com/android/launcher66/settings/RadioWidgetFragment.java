package com.android.launcher66.settings;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.launcher66.HomeRadioLayout.Part;
import com.android.launcher66.HomeRadioLayout;
import com.android.launcher66.R;
import com.android.launcher66.WidgetGestures;

public final class RadioWidgetFragment extends HomeWidgetFragment<Part> {
    @Override KeysForLayout layoutKeys() {
        return new KeysForLayout(Keys.HOME_RADIO_LAYOUT, Keys.HOME_RADIO_OUTER_X,
                Keys.HOME_RADIO_OUTER_Y, Keys.HOME_RADIO_INNER, Keys.HOME_RADIO_SPLIT_MARGINS,
                Keys.HOME_RADIO_OUTER_LEFT, Keys.HOME_RADIO_OUTER_RIGHT,
                Keys.HOME_RADIO_OUTER_TOP, Keys.HOME_RADIO_OUTER_BOTTOM);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        getLayoutInflater().inflate(R.layout.bar_order_footer, (LinearLayout) view, true);
        super.onViewCreated(view, state);
    }

    @Override Part[] parts() { return Part.values(); }
    @Override int label(Part part) {
        return switch (part) {
            case BAND -> R.string.home_radio_band;
            case FREQUENCY -> R.string.home_radio_frequency;
            case UNIT -> R.string.home_radio_unit;
            case PREVIOUS -> R.string.home_radio_previous;
            case NEXT -> R.string.home_radio_next;
        };
    }
    @Override HomeRadioLayout decode(String value) { return new HomeRadioLayout(value); }
    @Override HomeRadioPreview newPreview(Context context) { return new HomeRadioPreview(context); }
    @Override WidgetGestures gestures() { return WidgetGestures.RADIO; }
    @Override int widgetName() { return R.string.radio_widget; }
    @Override int title() { return R.string.radio_widget; }
    @Override void addDisplayPreferences(PreferenceScreen screen) {}
    @Override void addFitPreferences(PreferenceCategory sizes) {
        addFit(sizes, Keys.HOME_RADIO_FIT_BAND, R.string.home_radio_band);
        addFit(sizes, Keys.HOME_RADIO_FIT_FREQUENCY, R.string.home_radio_frequency);
        addFit(sizes, Keys.HOME_RADIO_FIT_UNIT, R.string.home_radio_unit);
    }

    @Override void leaveEditor() {
        if (getParentFragmentManager().getBackStackEntryCount() > 0) getParentFragmentManager().popBackStack();
        else requireActivity().finish();
    }
}

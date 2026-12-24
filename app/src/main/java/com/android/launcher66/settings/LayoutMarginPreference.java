package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.R;

/**
 * The slider "Margins" of the layout creator ({@link LayoutMargin}), of the same look as the sliders of "Popup menu": the
 * number stands at the slider's end (the owner, 2026-12-24, in place of a field in a dialog). Every step is stored at once.
 */
public class LayoutMarginPreference extends Preference {

    public LayoutMarginPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setPersistent(false);
        setSelectable(false);
        setLayoutResource(R.layout.popup_radius_slider);
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        SharedPreferences prefs = getSharedPreferences();
        SeekBar slider = (SeekBar) holder.findViewById(R.id.seekbar);
        TextView value = (TextView) holder.findViewById(R.id.seekbar_value);
        int margin = LayoutMargin.value(prefs.getString(Keys.LAYOUT_MARGIN, null));
        slider.setOnSeekBarChangeListener(null);
        slider.setContentDescription(getTitle());
        slider.setMax(LayoutMargin.MAX - LayoutMargin.MIN);
        slider.setProgress(margin - LayoutMargin.MIN);
        show(slider, value, margin);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                int chosen = LayoutMargin.MIN + progress;
                show(slider, value, chosen);
                prefs.edit().putString(Keys.LAYOUT_MARGIN, LayoutMargin.stored(chosen)).apply();
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
    }

    private static void show(SeekBar slider, TextView value, int margin) {
        String text = String.valueOf(margin);
        value.setText(text);
        // A screen reader says a slider's place in per cent; it is to say the margin
        ViewCompat.setStateDescription(slider, text);
    }
}

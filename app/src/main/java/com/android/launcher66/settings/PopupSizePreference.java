package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.PopupMenuSize;
import com.android.launcher66.R;

/**
 * The slider of the popup menu's size ({@link PopupMenuSize}), of the same look as "Corner radius" below it. It stores
 * every step at once, so that the preview above follows the finger (LayoutSettings).
 */
final class PopupSizePreference extends Preference {
    private final SharedPreferences prefs;

    PopupSizePreference(Context context, SharedPreferences prefs) {
        super(context);
        this.prefs = prefs;
        setKey(PopupMenuSize.KEY);
        setPersistent(false);
        setSelectable(false);
        setTitle(R.string.popup_size);
        setLayoutResource(R.layout.popup_radius_slider);
    }

    private int percent() {
        return PopupMenuSize.percent(prefs.getInt(PopupMenuSize.KEY, PopupMenuSize.DEFAULT));
    }

    /** The value was changed elsewhere ("Restore defaults"). */
    void refresh() {
        notifyChanged();
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        SeekBar slider = (SeekBar) holder.findViewById(R.id.seekbar);
        TextView value = (TextView) holder.findViewById(R.id.seekbar_value);
        slider.setOnSeekBarChangeListener(null);
        slider.setContentDescription(getTitle());
        slider.setMax(PopupMenuSize.maxProgress());
        slider.setProgress(PopupMenuSize.progress(percent()));
        show(slider, value, percent());
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                int percent = PopupMenuSize.fromProgress(progress);
                show(slider, value, percent);
                prefs.edit().putInt(PopupMenuSize.KEY, percent).apply();
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
    }

    private static void show(SeekBar slider, TextView value, int percent) {
        String text = percent + "%";
        value.setText(text);
        // The slider counts steps; a screen reader is to say the size
        ViewCompat.setStateDescription(slider, text);
    }
}

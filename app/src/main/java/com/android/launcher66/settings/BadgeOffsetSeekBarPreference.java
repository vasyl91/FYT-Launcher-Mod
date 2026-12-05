package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;
import android.widget.SeekBar;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.BadgeGeometry;
import com.android.launcher66.R;

/**
 * The slider for the translation of the notification badges, of the same look as the one under "Auto-hide horizontal bar":
 * 0 means translation of 5% of the badge's height, 100 means 50%, 25% by default. It keeps the value under {@link Keys#BADGES_OFFSET}. 
 * A disabled row (the badges are off) shows the slider and does not move.
 */
public class BadgeOffsetSeekBarPreference extends Preference {

    public BadgeOffsetSeekBarPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.seekbar_preference_autohide);
        setPersistent(false);
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getContext());
        SeekBar seekBar = (SeekBar) holder.findViewById(R.id.autohide_seekbar);
        seekBar.setOnSeekBarChangeListener(null);
        seekBar.setMin((int) (BadgeGeometry.MIN_OUTSIDE_SHARE * 100));
        seekBar.setMax((int) (BadgeGeometry.MAX_OUTSIDE_SHARE * 100));
        seekBar.setProgress((int) (prefs.getFloat(Keys.BADGES_OFFSET, BadgeGeometry.OUTSIDE_SHARE) * 100));
        seekBar.setEnabled(isEnabled());
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) {
                    prefs.edit().putFloat(Keys.BADGES_OFFSET, (float) progress / 100).apply();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
    }
}

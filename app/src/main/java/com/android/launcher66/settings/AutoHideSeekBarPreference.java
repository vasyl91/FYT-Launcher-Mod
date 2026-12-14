package com.android.launcher66.settings;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.SeekBar;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.R;

/**
 * A slider of seconds, 3 to 15: under "Auto-hide horizontal bar" (in the creator's XML, 5 s unless moved) and under "Show
 * notification bar" in "System bars" (made in code, with the default given to {@link #setDefaultValue}). SystemBarRules
 * keeps the same range for the status bar's time.
 */
public class AutoHideSeekBarPreference extends Preference {

    public static final int MIN_VALUE = 3;
    public static final int MAX_VALUE = 15;
    private static final int DEFAULT_VALUE = 5;

    private int currentValue;
    /** The value before the user moves the slider, and after "reset". */
    private int defaultValue = DEFAULT_VALUE;

    public interface OnSeekBarProgressChangeListener {
        void onProgressChanged(int progress);
    }

    private OnSeekBarProgressChangeListener progressChangeListener;

    public AutoHideSeekBarPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.seekbar_preference_autohide); // Custom layout for the SeekBar
    }

    /** A row made in code; its default comes from {@link #setDefaultValue}. */
    public AutoHideSeekBarPreference(Context context) {
        this(context, null);
    }

    /** An Integer default is the slider's value until the user moves it; the XML's row keeps its own 5 s. */
    @Override
    public void setDefaultValue(Object value) {
        super.setDefaultValue(value);
        if (value instanceof Integer) {
            defaultValue = (Integer) value;
        }
    }

    @Override
    protected void onSetInitialValue(Object defaultValue) {
        super.onSetInitialValue(defaultValue);
        currentValue = getPersistedInt(this.defaultValue);
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        
        SeekBar seekBar = (SeekBar) holder.findViewById(R.id.autohide_seekbar);
        seekBar.setMax(MAX_VALUE - MIN_VALUE); // Adjust range for SeekBar
        seekBar.setProgress(currentValue - MIN_VALUE); // Map value to SeekBar progress

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                currentValue = progress + MIN_VALUE; // Map progress back to actual value
                persistInt(currentValue); // Save the value
                callChangeListener(currentValue); // Notify listeners

                // Notify the external listener
                if (progressChangeListener != null) {
                    progressChangeListener.onProgressChanged(currentValue);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    public int getValue() {
        return currentValue;
    }

    // Method to set the external listener
    public void setOnSeekBarProgressChangeListener(OnSeekBarProgressChangeListener listener) {
        this.progressChangeListener = listener;
    }    

    public void resetPosition() {
        if (defaultValue != currentValue) {
            currentValue = defaultValue;
            persistInt(currentValue);
            notifyChanged(); 
            callChangeListener(currentValue); 
            if (progressChangeListener != null) {
                progressChangeListener.onProgressChanged(currentValue); 
            }
        }
    }
}
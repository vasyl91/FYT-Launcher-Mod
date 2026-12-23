package com.android.launcher66.settings;

import android.content.Context;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.SwitchCompat;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SwitchPreferenceCompat;

/**
 * "Page indicator" (the owner, 2026-12-23): a switch, and while it is on a row that opens the dialog of the indicator's
 * look.
 *
 * <p>The rule: off, a tap anywhere on the row turns it on, as on any switch. On, the row says "Tap to set up the
 * indicator" and opens the dialog, and only the switch itself turns it off, as Android's own rows with two targets do.
 */
public final class PageIndicatorPreference extends SwitchPreferenceCompat {

    private Runnable open;

    public PageIndicatorPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    /** What a tap on the row does while the switch is on. */
    void opens(Runnable dialog) {
        open = dialog;
    }

    @Override
    protected void onClick() {
        if (!isChecked()) {
            super.onClick();
        } else if (open != null) {
            open.run();
        }
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        SwitchCompat toggle = (SwitchCompat) holder.findViewById(androidx.preference.R.id.switchWidget);
        if (toggle == null) return;
        // A list shares its rows' views only within a class of preferences, so no other switch gets this one
        toggle.setClickable(true);
        toggle.setFocusable(true);
        toggle.setContentDescription(getTitle());
    }
}

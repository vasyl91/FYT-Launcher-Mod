package com.android.launcher66.settings;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SwitchPreferenceCompat;

import com.android.launcher66.DoubleTapWakePlan;
import com.android.launcher66.DoubleTapWakePlan.Row;
import com.android.launcher66.R;

/**
 * The "Double tap to wake" row of "Screen lock method", as {@link DoubleTapWakePlan#row} says: greyed where the
 * framework does not wake on a double tap; where the permission is missing, or Shizuku is installed and it is not
 * granted for good, a tap on the row opens the page that grants it instead of switching. In the second case a tap on
 * the switch itself still switches: the switch is made clickable on its own.
 *
 * <p>It stores nothing (LayoutSettings stores the choice): the switch shows off where the choice cannot take effect,
 * and that must not overwrite it.
 */
public class DoubleTapWakePreference extends SwitchPreferenceCompat {

    private Row row = Row.READY;
    private Runnable openGrant;

    public DoubleTapWakePreference(Context context) {
        super(context);
        setPersistent(false);
    }

    /** Shows the row's state; openGrant opens the page that grants the permission. */
    void show(Row row, boolean wanted, Runnable openGrant) {
        boolean changed = this.row != row;
        this.row = row;
        this.openGrant = openGrant;
        setEnabled(row != Row.UNSUPPORTED);
        setChecked(DoubleTapWakePlan.shownOn(row, wanted));
        switch (row) {
            case UNSUPPORTED: setSummary(R.string.double_tap_wake_unsupported); break;
            case NO_PERMISSION: setSummary(R.string.double_tap_wake_no_permission); break;
            case GRANT_FOR_GOOD: setSummary(R.string.double_tap_wake_shizuku); break;
            default: setSummary(R.string.double_tap_wake_summary); break;
        }
        // Bound again for the switch's own clickability
        if (changed) notifyChanged();
    }

    Row row() {
        return row;
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        View widget = holder.findViewById(R.id.switchWidget);
        if (widget != null) {
            boolean own = row == Row.GRANT_FOR_GOOD;
            widget.setClickable(own);
            widget.setFocusable(own);
        }
    }

    @Override
    protected void onClick() {
        if ((row == Row.NO_PERMISSION || row == Row.GRANT_FOR_GOOD) && openGrant != null) {
            openGrant.run();
            return;
        }
        super.onClick();
    }
}

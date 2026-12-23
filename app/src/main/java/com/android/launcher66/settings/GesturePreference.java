package com.android.launcher66.settings;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.GestureInput;
import com.android.launcher66.R;
import com.android.launcher66.ThemeAccent;

/**
 * One row of "Gestures and input": the icon of the gesture in the accent, its name, what it does and, for a choice with
 * settings of its own, a gear. The row opens the choice, the gear its settings.
 */
final class GesturePreference extends Preference {

    private Runnable options;

    GesturePreference(Context context, GestureInput input) {
        super(context);
        setKey(input.key);
        // The choice is stored by GestureSetup
        setPersistent(false);
        setLayoutResource(R.layout.gesture_row);
        setTitle(GestureLooks.name(input));
        setIcon(GestureLooks.icon(input));
    }

    /** What the row says, and what its gear opens; null for no gear. */
    void show(CharSequence choice, Runnable gear) {
        options = gear;
        setSummary(choice);
        notifyChanged();
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        ImageView icon = (ImageView) holder.findViewById(android.R.id.icon);
        icon.setImageTintList(ColorStateList.valueOf(ThemeAccent.color(getContext())));
        bindGear(holder.itemView, getTitle(), options);
    }

    /** The gear of a row of {@code gesture_row}. */
    static void bindGear(View row, CharSequence name, Runnable options) {
        View gear = row.findViewById(R.id.gesture_options);
        gear.setVisibility(options == null ? View.GONE : View.VISIBLE);
        gear.setContentDescription(row.getContext().getString(R.string.settings_button_text) + ": " + name);
        gear.setOnClickListener(options == null ? null : view -> options.run());
    }
}

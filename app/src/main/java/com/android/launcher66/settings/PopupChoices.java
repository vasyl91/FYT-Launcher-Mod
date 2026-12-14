package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.CheckBox;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;
import com.android.launcher66.PopupAction;
import com.android.launcher66.R;

final class PopupChoices extends Preference {
    interface Listener {
        void surfaceChanged(boolean drawer);
    }

    private final PopupAction action;
    private final SharedPreferences prefs;
    private final Listener listener;

    PopupChoices(Context context, PopupAction action, SharedPreferences prefs, Listener listener) {
        super(context);
        this.action = action;
        this.prefs = prefs;
        this.listener = listener;
        setTitle(action.label);
        setIcon(action.icon);
        setLayoutResource(R.layout.popup_action_checks);
        setSelectable(false);
    }

    @Override public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        bind(holder.findViewById(R.id.popup_home_cell), false);
        bind(holder.findViewById(R.id.popup_drawer_cell), true);
    }

    private void bind(View cell, boolean drawer) {
        CheckBox check = cell.findViewById(R.id.popup_check);
        String surface = getContext().getString(drawer ? R.string.popup_drawer : R.string.popup_home);
        check.setContentDescription(getTitle() + " · " + surface);
        check.setOnCheckedChangeListener(null);
        check.setChecked(action.enabled(prefs, drawer));
        check.setOnCheckedChangeListener((button, checked) -> {
            prefs.edit().putBoolean(action.key(drawer), checked).apply();
            listener.surfaceChanged(drawer);
        });
        cell.setOnClickListener(v -> check.performClick());
    }

    void refresh() {
        notifyChanged();
    }
}

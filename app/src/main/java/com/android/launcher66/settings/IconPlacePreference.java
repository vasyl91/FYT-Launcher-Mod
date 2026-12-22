package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.IconPlace;
import com.android.launcher66.R;

/**
 * The row of the category "Icon position", of the home screen or of the drawer ({@link IconPlace}): the control
 * ({@link IconPlaceView}) and below it the note that a cell needs room to spare for the place to be seen. The category has
 * the title. Nothing is stored until an arrow is tapped, so the icons of a user who only looks at the page stand as they did.
 */
final class IconPlacePreference extends Preference {

    private final SharedPreferences prefs;
    private final boolean drawer;

    IconPlacePreference(Context context, SharedPreferences prefs, boolean drawer) {
        super(context);
        this.prefs = prefs;
        this.drawer = drawer;
        setKey(drawer ? IconPlace.DRAWER : IconPlace.HOME);
        setPersistent(false);
        setSelectable(false);
        setSummary(R.string.icon_place_hint);
        setLayoutResource(R.layout.icon_place);
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        IconPlaceView view = (IconPlaceView) holder.findViewById(R.id.icon_place);
        view.show(IconPlace.shown(prefs, drawer), place -> prefs.edit().putInt(getKey(), place).apply());
    }
}

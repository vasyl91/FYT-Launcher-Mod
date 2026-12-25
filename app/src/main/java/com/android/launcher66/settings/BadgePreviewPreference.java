package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.BadgePlace;
import com.android.launcher66.BadgePreview;
import com.android.launcher66.R;

/**
 * The preview of the notification badges: the sample icon of the settings, a fifth smaller than the icons of the home
 * screen, once for every place that shows badges, with the place's name below it (the owner, 2026-12-25: each place has
 * its own colours). A bar is there while its icons show badges. Round an icon is room for the part of the badge past it, and
 * the badge of "4" is made from the settings below. Every change of a badge setting, of the accent or of the icon text
 * colours shows at once: the row listens to the preferences while it is on a screen.
 */
public class BadgePreviewPreference extends Preference {

    private final SharedPreferences.OnSharedPreferenceChangeListener mListener = (prefs, key) -> notifyChanged();

    public BadgePreviewPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.badge_preview);
        setSelectable(false);
        setPersistent(false);
    }

    @Override
    public void onAttached() {
        super.onAttached();
        PreferenceManager.getDefaultSharedPreferences(getContext()).registerOnSharedPreferenceChangeListener(mListener);
    }

    @Override
    public void onDetached() {
        PreferenceManager.getDefaultSharedPreferences(getContext()).unregisterOnSharedPreferenceChangeListener(mListener);
        super.onDetached();
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        // The row itself: Preference gives it an id of its own at every bind
        ViewGroup places = (ViewGroup) holder.itemView;
        if (places.getChildCount() == 0) {
            for (BadgePlace place : BadgePlace.values()) {
                View sample = LayoutInflater.from(places.getContext()).inflate(R.layout.badge_preview_place, places, false);
                ((TextView) sample.findViewById(R.id.badge_preview_name)).setText(name(place));
                places.addView(sample);
            }
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getContext());
        for (BadgePlace place : BadgePlace.values()) {
            View sample = places.getChildAt(place.ordinal());
            sample.setVisibility(shown(prefs, place) ? View.VISIBLE : View.GONE);
            show(sample.findViewById(R.id.badge_preview_icon), place);
        }
    }

    static int name(BadgePlace place) {
        return switch (place) {
            case HOME -> R.string.badges_place_home;
            case DRAWER -> R.string.all_apps_category;
            case HORIZONTAL_BAR -> R.string.badges_place_horizontal;
            case VERTICAL_BAR -> R.string.badges_place_vertical;
        };
    }

    /** Whether the icons there show badges: those of a bar follow its switch. */
    static boolean shown(SharedPreferences prefs, BadgePlace place) {
        return switch (place) {
            case HOME, DRAWER -> true;
            case HORIZONTAL_BAR -> prefs.getBoolean(Keys.DISPLAY_BADGES_HORIZONTAL, false);
            case VERTICAL_BAR -> prefs.getBoolean(Keys.DISPLAY_BADGES_VERTICAL, false);
        };
    }

    private void show(ImageView icon, BadgePlace place) {
        int size = BadgePreview.iconSizePx(getContext());
        // larger than the icon by the room a badge may stand past it, so that the badge is seen whole
        int margin = BadgePreview.marginPx(getContext(), size);
        ViewGroup.LayoutParams lp = icon.getLayoutParams();
        lp.width = size + 2 * margin;
        lp.height = size + 2 * margin;
        icon.setLayoutParams(lp);
        icon.setPadding(margin, margin, margin, margin);
        BadgePreview.show(icon, size, margin, place);
    }
}

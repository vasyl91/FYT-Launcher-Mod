package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Parcelable;
import android.util.AttributeSet;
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
 * screen, with a badge of "4" made from the settings below, the name of the place it stands for and a line that says what
 * a tap on the icon does (the owner, 2026-12-25). Each place has its own colours (BadgePlace).
 *
 * <p>The rules:
 * <ul>
 *   <li>one place is shown at a time, the home screen first; a tap on the icon goes to the next one, and after the last one
 *       to the first again;</li>
 *   <li>a bar takes part only while its icons show badges ({@link #shown}); a bar that is switched off while it is shown
 *       gives way to the home screen;</li>
 *   <li>every change of a badge setting, of the accent or of the icon text colours shows at once: the row listens to the
 *       preferences while it is on a screen, and a change of one place's colours, or its badges switched on, brings that
 *       place into the preview ({@link #changed}).</li>
 * </ul>
 */
public class BadgePreviewPreference extends Preference {

    private static final String PLACE = "place";

    private final SharedPreferences.OnSharedPreferenceChangeListener mListener = (prefs, key) -> {
        BadgePlace changed = changed(key);
        // A colour that was removed is "Default" or "Restore defaults", which stays where it is
        if (changed != null && prefs.contains(key) && shown(prefs, changed)) mPlace = changed;
        notifyChanged();
    };
    private BadgePlace mPlace = BadgePlace.HOME;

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

    /** The place outlives a turn of the screen. */
    @Override
    protected Parcelable onSaveInstanceState() {
        super.onSaveInstanceState();
        Bundle state = new Bundle();
        state.putString(PLACE, mPlace.name());
        return state;
    }

    @Override
    protected void onRestoreInstanceState(Parcelable state) {
        super.onRestoreInstanceState(null);
        if (state instanceof Bundle saved) mPlace = BadgePlace.valueOf(saved.getString(PLACE, mPlace.name()));
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getContext());
        if (!shown(prefs, mPlace)) mPlace = BadgePlace.HOME;
        String name = getContext().getString(name(mPlace));
        ((TextView) holder.findViewById(R.id.badge_preview_name)).setText(name);
        ImageView icon = (ImageView) holder.findViewById(R.id.badge_preview_icon);
        icon.setContentDescription(name);
        icon.setOnClickListener(v -> {
            mPlace = next(prefs, mPlace);
            notifyChanged();
        });
        show(icon, mPlace);
    }

    /** The place after this one whose icons show badges. */
    static BadgePlace next(SharedPreferences prefs, BadgePlace place) {
        BadgePlace[] all = BadgePlace.values();
        BadgePlace next = place;
        do {
            next = all[(next.ordinal() + 1) % all.length];
        } while (!shown(prefs, next));
        return next;
    }

    /** The place a setting belongs to alone, else null. */
    static BadgePlace changed(String key) {
        for (BadgePlace place : BadgePlace.values()) {
            if (place.fillKey.equals(key) || place.numberKey.equals(key)) return place;
        }
        return Keys.DISPLAY_BADGES_HORIZONTAL.equals(key) ? BadgePlace.HORIZONTAL_BAR
                : Keys.DISPLAY_BADGES_VERTICAL.equals(key) ? BadgePlace.VERTICAL_BAR : null;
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

package com.android.launcher66.settings;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;
import androidx.preference.TwoStatePreference;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.BadgePlace;
import com.android.launcher66.BadgePreview;
import com.android.launcher66.R;
import com.android.launcher66.colorpicker.ColorPicker;

/**
 * The screen "Notification badges" (H2): the number of notifications on the icons (BadgeModel, BadgeDrawable).
 *
 * <p>In this order: "Enable notification badges"; a preview, the settings' sample icon a fifth smaller than the icons of
 * the home screen, with a badge of "4" made from the settings below it (each change shows at once), for one place at a
 * time: a tap on the icon goes to the next one (BadgePreviewPreference); the corner; the size (a slider, 15 to 35 per cent of the seen icon); the corner radius (a slider, 0 a
 * square, 100 a circle); the offset; the outline; the notifications in the popup menu. Then a category for each place
 * (BadgePlace) with the colour of the badge and the common colour of its number and outline; in that of a bar they stand
 * below the switch of its badges, and are dimmed while it is off.
 * With the first switch off everything below it is dimmed (SettingsRowDim) and does not respond, and is still seen. The settings are
 * the launcher's own and not the creator's: they work with the stock layout too (CreatorKeys has none). Back goes to
 * "Launcher settings". "Restore defaults" under the list (RestoreDefaults) takes every row back, the first switch too.
 */
public class NotificationBadgesFragment extends PreferenceFragmentCompat {

    private static final String[] BELOW = {
            Keys.BADGES_PREVIEW, Keys.BADGES_POSITION, Keys.BADGES_SIZE_TITLE, Keys.BADGES_SIZE_PERCENT,
            Keys.BADGES_CORNER_TITLE, Keys.BADGES_CORNER, Keys.BADGES_OFFSET_TITLE, Keys.BADGES_OFFSET,
            Keys.BADGES_OUTLINE, Keys.BADGES_POPUP_NOTIFICATIONS, Keys.DISPLAY_BADGES_HORIZONTAL,
            Keys.DISPLAY_BADGES_VERTICAL
    };

    private SharedPreferences sharedPrefs;
    private AlertDialog resetDialog;

    /** The rows are drawn dimmed while they are off (SettingsRowDim). */
    @NonNull
    @Override
    protected RecyclerView.Adapter onCreateAdapter(@NonNull androidx.preference.PreferenceScreen preferenceScreen) {
        return new DimmingPreferenceAdapter(preferenceScreen);
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        sharedPrefs = PreferenceManager.getDefaultSharedPreferences(requireContext());
        BadgePlace.split(sharedPrefs);
        addPreferencesFromResource(R.xml.badge_preferences);
        for (String key : new String[] {Keys.BADGES_ENABLED, Keys.DISPLAY_BADGES_HORIZONTAL, Keys.DISPLAY_BADGES_VERTICAL}) {
            findPreference(key).setOnPreferenceChangeListener((preference, value) -> {
                enableRows(key, Boolean.TRUE.equals(value));
                return true;
            });
        }
        for (BadgePlace place : BadgePlace.values()) {
            opensPicker(place, false);
            opensPicker(place, true);
        }
        enableRows(null, false);
    }

    @Override
    public View onCreateView(@NonNull android.view.LayoutInflater inflater,
                             @Nullable android.view.ViewGroup container, @Nullable Bundle state) {
        android.widget.LinearLayout root = (android.widget.LinearLayout)
                inflater.inflate(R.layout.layout_settings_screen, container, false);
        ((android.widget.TextView) root.findViewById(R.id.layout_settings_title)).setText(R.string.notification_badges);
        root.addView(super.onCreateView(inflater, root, state), 1, new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        RestoreDefaults.show(root, () -> {
            if (resetDialog != null && resetDialog.isShowing()) return;
            resetDialog = RestoreDefaults.ask(requireContext(), R.string.badges_reset_message, this::restoreDefaults);
        });
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // The accent of the settings on every row as it is attached (ThemeAccent)
        AccentPainter.attach(getListView());
        setDivider(null);
        setDividerHeight(0);
        SettingsSystemBars.subpage(this, view);
        // A colour picker the screen brought back stores its colour as before
        view.post(() -> ColorPickerTargets.rebind(getParentFragmentManager(), sharedPrefs,
                requireContext().getApplicationContext()));
    }

    @Override
    public void onDestroyView() {
        if (resetDialog != null) resetDialog.dismiss();
        resetDialog = null;
        super.onDestroyView();
    }

    /** The defaults of badge_preferences.xml, BadgeStyle and BadgeGeometry; without a colour the badges have the accent. */
    private void restoreDefaults() {
        SharedPreferences.Editor edit = sharedPrefs.edit().remove(Keys.BADGES_SIZE_PERCENT).remove(Keys.BADGES_CORNER)
                .remove(Keys.BADGES_OFFSET);
        BadgePlace.remove(edit);
        edit.apply();
        ((ListPreference) findPreference(Keys.BADGES_POSITION)).setValue("top_right");
        setChecked(Keys.BADGES_OUTLINE, false);
        setChecked(Keys.BADGES_POPUP_NOTIFICATIONS, true);
        setChecked(Keys.DISPLAY_BADGES_HORIZONTAL, false);
        setChecked(Keys.DISPLAY_BADGES_VERTICAL, false);
        setChecked(Keys.BADGES_ENABLED, true);
        enableRows(null, false);
        // The sliders read their values as they are bound
        for (String key : new String[] {Keys.BADGES_SIZE_PERCENT, Keys.BADGES_CORNER, Keys.BADGES_OFFSET}) {
            bindAgain(findPreference(key));
        }
    }

    private void setChecked(String key, boolean on) {
        ((TwoStatePreference) findPreference(key)).setChecked(on);
    }

    private void bindAgain(Preference row) {
        if (getListView().getAdapter() instanceof androidx.preference.PreferenceGroupAdapter rows) {
            rows.notifyItemChanged(rows.getPreferenceAdapterPosition(row));
        }
    }

    /**
     * The rows follow the switches: all of them the first one, the colours of a bar that bar's own too.
     *
     * @param changed the switch being changed, which still says what it was; null when none is
     * @param value   what it is changed to
     */
    private void enableRows(String changed, boolean value) {
        boolean badges = isOn(Keys.BADGES_ENABLED, changed, value);
        for (String key : BELOW) findPreference(key).setEnabled(badges);
        for (BadgePlace place : BadgePlace.values()) {
            boolean shown = switch (place) {
                case HOME, DRAWER -> true;
                case HORIZONTAL_BAR -> isOn(Keys.DISPLAY_BADGES_HORIZONTAL, changed, value);
                case VERTICAL_BAR -> isOn(Keys.DISPLAY_BADGES_VERTICAL, changed, value);
            };
            findPreference(place.fillKey).setEnabled(badges && shown);
            findPreference(place.numberKey).setEnabled(badges && shown);
        }
    }

    private boolean isOn(String key, String changed, boolean value) {
        return key.equals(changed) ? value : ((TwoStatePreference) findPreference(key)).isChecked();
    }

    /**
     * A colour of the badges: the colour picker in its text mode. "Default" forgets the colour, and the badge has the accent,
     * the number its own colour again (BadgePlace).
     */
    private void opensPicker(BadgePlace place, boolean number) {
        String key = number ? place.numberKey : place.fillKey;
        findPreference(key).setOnPreferenceClickListener(preference -> {
            ColorPicker picker = ColorPicker.newTextInstance(BadgePreview.color(requireContext(), place, number), true);
            picker.enableAutoClose();
            ColorPickerTargets.bindTint(picker, sharedPrefs, key);
            picker.show(getParentFragmentManager(), ColorPickerTargets.TAG_BADGE);
            return true;
        });
    }
}

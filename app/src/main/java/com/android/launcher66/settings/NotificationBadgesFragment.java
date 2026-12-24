package com.android.launcher66.settings;

import android.content.SharedPreferences;
import android.graphics.Color;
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
import com.android.launcher66.R;
import com.android.launcher66.ThemeAccent;
import com.android.launcher66.colorpicker.ColorPicker;

/**
 * The screen "Notification badges" (H2): the number of notifications on the icons (BadgeModel, BadgeDrawable).
 *
 * <p>One category, in this order: "Enable notification badges"; a preview, the settings' sample icon a fifth smaller than the
 * icons of the home screen with a badge of "4" made from the settings below it (each change shows at once); the corner; the size
 * (a slider, 15 to 35 per cent of the seen icon); the corner radius (a slider, 0 a square, 100 a circle); the colour of
 * the badge (the accent while none was chosen); the outline.
 * With the first switch off everything below it is dimmed (SettingsRowDim) and does not respond, and is still seen. The settings are
 * the launcher's own and not the creator's: they work with the stock layout too (CreatorKeys has none). Back goes to
 * "Launcher settings". "Restore defaults" under the list (RestoreDefaults) takes every row back, the first switch too.
 */
public class NotificationBadgesFragment extends PreferenceFragmentCompat {

    private static final String[] BELOW = {
            Keys.BADGES_PREVIEW, Keys.BADGES_POSITION, Keys.BADGES_SIZE_TITLE, Keys.BADGES_SIZE_PERCENT,
            Keys.BADGES_CORNER_TITLE, Keys.BADGES_CORNER, Keys.BADGES_OFFSET_TITLE, Keys.BADGES_OFFSET,
            Keys.BADGES_COLOR, Keys.BADGES_OUTLINE, Keys.BADGES_POPUP_NOTIFICATIONS, Keys.DISPLAY_BADGES_HORIZONTAL,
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
        addPreferencesFromResource(R.xml.badge_preferences);
        Preference enabled = findPreference(Keys.BADGES_ENABLED);
        if (enabled != null) {
            enabled.setOnPreferenceChangeListener((preference, value) -> {
                setBelowEnabled(Boolean.TRUE.equals(value));
                return true;
            });
        }
        Preference color = findPreference(Keys.BADGES_COLOR);
        if (color != null) {
            color.setOnPreferenceClickListener(preference -> {
                showColorPicker();
                return true;
            });
        }
        setBelowEnabled(sharedPrefs.getBoolean(Keys.BADGES_ENABLED, true));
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
        sharedPrefs.edit().remove(Keys.BADGES_SIZE_PERCENT).remove(Keys.BADGES_CORNER).remove(Keys.BADGES_OFFSET)
                .remove(Keys.BADGES_COLOR).apply();
        ((ListPreference) findPreference(Keys.BADGES_POSITION)).setValue("top_right");
        setChecked(Keys.BADGES_OUTLINE, false);
        setChecked(Keys.BADGES_POPUP_NOTIFICATIONS, true);
        setChecked(Keys.DISPLAY_BADGES_HORIZONTAL, false);
        setChecked(Keys.DISPLAY_BADGES_VERTICAL, false);
        setChecked(Keys.BADGES_ENABLED, true);
        setBelowEnabled(true);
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

    private void setBelowEnabled(boolean enabled) {
        for (String key : BELOW) {
            Preference row = findPreference(key);
            if (row != null) {
                row.setEnabled(enabled);
            }
        }
    }

    /** "Badge color": the colour picker in its text mode; "Default" forgets the colour and the accent comes back. */
    private void showColorPicker() {
        int current = sharedPrefs.contains(Keys.BADGES_COLOR) ? sharedPrefs.getInt(Keys.BADGES_COLOR, Color.WHITE)
                : ThemeAccent.color(requireContext());
        ColorPicker picker = ColorPicker.newTextInstance(current, true);
        picker.enableAutoClose();
        ColorPickerTargets.bindTint(picker, sharedPrefs, Keys.BADGES_COLOR);
        picker.show(getParentFragmentManager(), ColorPickerTargets.TAG_BADGE);
    }
}

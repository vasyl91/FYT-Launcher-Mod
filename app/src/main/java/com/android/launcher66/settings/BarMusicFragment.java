package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.BarMusicActions;
import com.android.launcher66.BarMusicPreview;
import com.android.launcher66.R;
import com.android.launcher66.WidgetBarLines;
import com.android.launcher66.WidgetGestures;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * "Bars: Music widget" (the owner, 2026-12-23): the twin of the home screen's "Music widget" for the one on the bar.
 *
 * <p>The rules:
 * <ul>
 *   <li>The options are those that stood in "Bars" before, under their old keys: the cover, the buttons beside the title,
 *       the arrangement of the title and the artist.</li>
 *   <li>Only the cover can be left out. The title, the artist and the buttons are always on the bar, so their checks are
 *       locked; the width and the place of the widget belong to "Order and width" of the bar.</li>
 *   <li>Every choice is stored and shown in the preview at once, and the bar is built again when the settings are left
 *       (Helpers.setBarSettingsChanged), as for every option of the bars.</li>
 *   <li>The players and the integrations are the home widget's ("Music widget"), and are not repeated here.</li>
 * </ul>
 */
public final class BarMusicFragment extends WidgetSettingsFragment {
    /** What the bar's look depends on here. */
    private static final Set<String> LOOK = Set.of(Keys.WIDGET_BAR_NO_COVER, Keys.WIDGET_BAR_BUTTONS_BESIDE,
            Keys.WIDGET_BAR_BUTTONS_ONE_LINE, Keys.WIDGET_BAR_LINE_MODE);
    private static final int[] ELEMENTS = {R.string.home_music_cover, R.string.home_music_track,
            R.string.home_music_buttons};

    private final SharedPreferences.OnSharedPreferenceChangeListener changes = (stored, key) -> {
        if (key != null && LOOK.contains(key)) {
            new Helpers().setBarSettingsChanged(true);
            refresh();
        }
    };
    private SwitchPreferenceCompat beside, oneRow;
    private CheckBox cover;
    private BarMusicPreview preview;

    /** The elements the widget shows, for the row that opens this page. */
    static String summary(Context context, SharedPreferences prefs) {
        List<String> names = new ArrayList<>();
        for (int name : ELEMENTS) {
            if (name != R.string.home_music_cover || !prefs.getBoolean(Keys.WIDGET_BAR_NO_COVER, false)) {
                names.add(context.getString(name));
            }
        }
        return String.join(" · ", names);
    }

    @Override WidgetGestures gestures() { return BarMusicActions.GESTURES; }
    @Override int widgetName() { return R.string.music_widget; }
    @Override int pageLayout() { return R.layout.fragment_home_date; }
    @Override int title() { return R.string.bar_date_title; }
    @Override int hint() { return R.string.bar_music_hint; }
    @Override void prepare(PreferenceScreen screen, Bundle state) { }
    /** The bar sizes its texts itself ("Large text"), so there is nothing to fit here. */
    @Override boolean hasFitPreferences() { return false; }
    @Override void addFitPreferences(PreferenceCategory sizes) { }
    @Override void addFooter(PreferenceScreen screen) { addRestoreRow(screen); }

    @Override void addDisplayPreferences(PreferenceScreen screen) {
        Context context = screen.getContext();
        PreferenceCategory info = category(screen, R.string.home_music_info);
        info.addPreference(listRow(context, Keys.WIDGET_BAR_LINE_MODE, R.string.widget_bar_line_mode,
                getResources().getStringArray(R.array.widget_bar_line_mode_entries),
                getResources().getStringArray(R.array.widget_bar_line_mode_values),
                WidgetBarLines.parse(prefs.getString(Keys.WIDGET_BAR_LINE_MODE, null),
                        prefs.getBoolean(Keys.WIDGET_BAR_ONE_LINE, false)).value,
                WidgetBarLines.Text.TWO_LINES.value));
        PreferenceCategory buttons = category(screen, R.string.home_music_buttons);
        beside = option(buttons, Keys.WIDGET_BAR_BUTTONS_BESIDE, R.string.widget_bar_buttons_beside,
                R.string.widget_bar_buttons_beside_on, R.string.widget_bar_buttons_beside_off);
        oneRow = option(buttons, Keys.WIDGET_BAR_BUTTONS_ONE_LINE, R.string.widget_bar_buttons_one_line,
                R.string.widget_bar_buttons_one_line_on, R.string.widget_bar_buttons_one_line_off);
    }

    private static PreferenceCategory category(PreferenceScreen screen, int title) {
        PreferenceCategory group = new PreferenceCategory(screen.getContext());
        group.setIconSpaceReserved(false);
        group.setTitle(title);
        screen.addPreference(group);
        return group;
    }

    private SwitchPreferenceCompat option(PreferenceCategory group, String key, int title, int on, int off) {
        SwitchPreferenceCompat row = new SwitchPreferenceCompat(group.getContext());
        row.setIconSpaceReserved(false);
        row.setSingleLineTitle(false);
        row.setKey(key);
        row.setTitle(title);
        row.setSummaryOn(on);
        row.setSummaryOff(off);
        row.setPersistent(false);
        row.setOnPreferenceChangeListener((changed, value) -> {
            prefs.edit().putBoolean(key, (Boolean) value).apply();
            return true;
        });
        group.addPreference(row);
        return row;
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        preview = new BarMusicPreview(requireContext());
        HomeDateScroll scroll = view.findViewById(R.id.home_date_scroll);
        // Fewer options than in the home editors: they follow the preview instead of the end of the page
        scroll.setFillViewport(false);
        scroll.install(preview);
        LinearLayout checks = view.findViewById(R.id.home_date_checks);
        for (int name : ELEMENTS) {
            CheckBox check = (CheckBox) getLayoutInflater().inflate(R.layout.home_date_check, checks, false);
            check.setSaveEnabled(false);
            check.setText(name);
            check.setChecked(true);
            check.setTextColor(requireContext().getColor(R.color.white));
            AccentPainter.paint(check);
            DialogText.body(check);
            if (name == R.string.home_music_cover) cover = check;
            else check.setEnabled(false);
            checks.addView(check);
        }
        cover.setOnClickListener(box ->
                prefs.edit().putBoolean(Keys.WIDGET_BAR_NO_COVER, !cover.isChecked()).apply());
        prefs.registerOnSharedPreferenceChangeListener(changes);
        refresh();
    }

    private void refresh() {
        if (preview == null) return;
        boolean shown = !prefs.getBoolean(Keys.WIDGET_BAR_NO_COVER, false);
        int gray = requireContext().getColor(R.color.gray_medium);
        cover.setChecked(shown);
        cover.setTextColor(shown ? requireContext().getColor(R.color.white) : gray);
        if (shown) AccentPainter.paint(cover);
        else cover.setButtonTintList(ColorStateList.valueOf(gray));
        beside.setChecked(prefs.getBoolean(Keys.WIDGET_BAR_BUTTONS_BESIDE, false));
        oneRow.setChecked(prefs.getBoolean(Keys.WIDGET_BAR_BUTTONS_ONE_LINE, false));
        oneRow.setVisible(WidgetBarRows.oneLineRow(beside.isChecked()));
        preview.refresh();
    }

    /** Reset just this widget, leaving the bar's order and widths and whether the music is shown at all. */
    @Override void resetToDefaults() {
        SharedPreferences.Editor edit = prefs.edit().remove(Keys.WIDGET_BAR_NO_COVER)
                .remove(Keys.WIDGET_BAR_BUTTONS_BESIDE).remove(Keys.WIDGET_BAR_BUTTONS_ONE_LINE)
                .remove(Keys.WIDGET_BAR_ONE_LINE);
        resetOptions(edit);
        edit.apply();
    }

    @Override public void onDestroyView() {
        prefs.unregisterOnSharedPreferenceChangeListener(changes);
        preview = null;
        cover = null;
        super.onDestroyView();
    }
}

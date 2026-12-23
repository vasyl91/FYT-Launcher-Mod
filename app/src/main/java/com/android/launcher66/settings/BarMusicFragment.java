package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;

import com.android.launcher66.BarMusicActions;
import com.android.launcher66.BarMusicBox;
import com.android.launcher66.BarMusicLayout;
import com.android.launcher66.BarMusicLayout.Part;
import com.android.launcher66.HomeWidgetLayout;
import com.android.launcher66.R;
import com.android.launcher66.WidgetBarLines;
import com.android.launcher66.WidgetGestures;

import java.util.ArrayList;
import java.util.List;

/**
 * "Bars: Music widget" (the owner, 2026-12-23): the editor of the home screen's "Music widget" for the one on the bar.
 *
 * <p>The rules:
 * <ul>
 *   <li>The cover, the texts and the buttons are shown, moved, sized and kept apart by margins as in the home editor. The
 *       width and the place of the whole widget belong to "Order and width" of the bar.</li>
 *   <li>The editor starts from what the bar shows (BarMusicBox.usual). Nothing is stored until something differs from
 *       that, and the bar is built as it always was until then (claude/STARTUP_PROTECTION.md).</li>
 *   <li>One row of buttons or two is a switch, stored with the arrangement. While nothing was moved, an option that
 *       changes the usual arrangement (the switch, the lines of the texts, the cover) arranges the elements again; what
 *       the user moved stays where it is.</li>
 *   <li>The bar is built again when the settings are left (Helpers.setBarSettingsChanged), as for every option of the
 *       bars.</li>
 *   <li>The players and the integrations are the home widget's ("Music widget"), and are not repeated here.</li>
 * </ul>
 */
public final class BarMusicFragment extends HomeWidgetFragment<Part> {
    private final SharedPreferences.OnSharedPreferenceChangeListener changes = (stored, key) -> {
        if (key == null || !key.startsWith("bar_music_") && !key.startsWith("widget_bar_")) return;
        new Helpers().setBarSettingsChanged(true);
        if (Keys.WIDGET_BAR_LINE_MODE.equals(key)) arrangeAgain(untouched());
        refresh();
    };
    private SwitchPreferenceCompat oneRowSwitch;
    private boolean oneRow;
    /** The usual arrangement with the options as they are. */
    private String usual;
    private BarMusicPreview preview;

    private static int nameOf(Part part) {
        return switch (part) {
            case COVER -> R.string.home_music_cover;
            case TRACK -> R.string.home_music_track;
            case BUTTONS -> R.string.home_music_buttons;
        };
    }

    /** The elements the widget shows, for the row that opens this page. */
    static String summary(Context context, SharedPreferences prefs) {
        List<String> names = new ArrayList<>();
        for (Part part : Part.values()) {
            if (BarMusicBox.shown(prefs, part)) names.add(context.getString(nameOf(part)));
        }
        return String.join(" · ", names);
    }

    @Override KeysForLayout layoutKeys() {
        return new KeysForLayout(Keys.BAR_MUSIC_LAYOUT, Keys.BAR_MUSIC_OUTER_X, Keys.BAR_MUSIC_OUTER_Y,
                Keys.BAR_MUSIC_INNER, Keys.BAR_MUSIC_SPLIT_MARGINS, Keys.BAR_MUSIC_OUTER_LEFT,
                Keys.BAR_MUSIC_OUTER_RIGHT, Keys.BAR_MUSIC_OUTER_TOP, Keys.BAR_MUSIC_OUTER_BOTTOM);
    }

    @Override Part[] parts() { return Part.values(); }
    @Override int label(Part part) { return nameOf(part); }
    @Override BarMusicLayout decode(String value) {
        return value == null ? BarMusicBox.usual(requireContext(), prefs) : new BarMusicLayout(value);
    }
    @Override HomeWidgetGuides.Preview<Part> newPreview(Context context) {
        preview = new BarMusicPreview(context, prefs, (BarMusicLayout) draft(), oneRow);
        return preview;
    }
    @Override WidgetGestures gestures() { return BarMusicActions.GESTURES; }
    @Override int widgetName() { return R.string.music_widget; }
    @Override int title() { return R.string.bar_date_title; }
    @Override void addFooter(PreferenceScreen screen) { addRestoreRow(screen); }

    @Override void prepare(PreferenceScreen screen, Bundle state) {
        super.prepare(screen, state);
        Bundle source = state == null ? getArguments() : state;
        oneRow = source == null ? BarMusicBox.oneRow(prefs)
                : source.getBoolean(Keys.WIDGET_BAR_BUTTONS_ONE_LINE, BarMusicBox.oneRow(prefs));
        usual = arranged().encode();
    }

    @Override void addDisplayPreferences(PreferenceScreen screen) {
        Context context = screen.getContext();
        PreferenceCategory info = category(screen, R.string.home_music_info);
        info.addPreference(listRow(context, Keys.WIDGET_BAR_LINE_MODE, R.string.widget_bar_line_mode,
                getResources().getStringArray(R.array.widget_bar_line_mode_entries),
                getResources().getStringArray(R.array.widget_bar_line_mode_values),
                WidgetBarLines.parse(prefs.getString(Keys.WIDGET_BAR_LINE_MODE, null),
                        prefs.getBoolean(Keys.WIDGET_BAR_ONE_LINE, false)).value,
                WidgetBarLines.Text.TWO_LINES.value));
        oneRowSwitch = new SwitchPreferenceCompat(context);
        oneRowSwitch.setIconSpaceReserved(false);
        oneRowSwitch.setSingleLineTitle(false);
        oneRowSwitch.setPersistent(false);
        oneRowSwitch.setKey(Keys.WIDGET_BAR_BUTTONS_ONE_LINE);
        oneRowSwitch.setTitle(R.string.widget_bar_buttons_one_line);
        oneRowSwitch.setSummaryOn(R.string.widget_bar_buttons_one_row);
        oneRowSwitch.setSummaryOff(R.string.widget_bar_buttons_one_line_off);
        oneRowSwitch.setChecked(oneRow);
        oneRowSwitch.setOnPreferenceChangeListener((row, on) -> {
            boolean untouched = untouched();
            oneRow = (Boolean) on;
            arrangeAgain(untouched);
            refresh();
            return true;
        });
        category(screen, R.string.home_music_buttons).addPreference(oneRowSwitch);
    }

    private static PreferenceCategory category(PreferenceScreen screen, int title) {
        PreferenceCategory group = new PreferenceCategory(screen.getContext());
        group.setIconSpaceReserved(false);
        group.setTitle(title);
        screen.addPreference(group);
        return group;
    }

    @Override boolean fitDefault() { return false; }
    @Override void addFitPreferences(PreferenceCategory sizes) {
        addFit(sizes, Keys.BAR_MUSIC_FIT_TITLE, R.string.home_music_title);
        addFit(sizes, Keys.BAR_MUSIC_FIT_ARTIST, R.string.music_author);
    }

    /** The combined line uses the title's view. Keep the artist's setting for the next layout of two lines. */
    private void syncFitRows() {
        boolean combined = WidgetBarLines.parse(prefs.getString(Keys.WIDGET_BAR_LINE_MODE, null),
                prefs.getBoolean(Keys.WIDGET_BAR_ONE_LINE, false)).oneLine();
        findPreference(Keys.BAR_MUSIC_FIT_TITLE).setTitle(combined ? R.string.home_music_track : R.string.home_music_title);
        findPreference(Keys.BAR_MUSIC_FIT_ARTIST).setVisible(!combined);
    }

    @Override void refresh() {
        if (preview == null) return;
        preview.oneRow(oneRow);
        syncFitRows();
        super.refresh();
    }

    private BarMusicLayout arranged() {
        return BarMusicBox.usual(requireContext(), prefs, oneRow, !draft().shown(Part.COVER));
    }

    private boolean untouched() {
        return draft().encode().equals(usual);
    }

    /** An option was changed: elements nobody moved go where the bar has them with it. */
    private void arrangeAgain(boolean untouched) {
        BarMusicLayout now = arranged();
        usual = now.encode();
        if (untouched) draft(now);
    }

    @Override void toggle(Part part, boolean on) {
        boolean untouched = untouched();
        super.toggle(part, on);
        if (part == Part.COVER) arrangeAgain(untouched);
    }

    // ---------------------------------------------------------------- what is stored

    /** The bar without a stored arrangement knows neither of these. */
    @Override boolean storeUnmoved() {
        return oneRow != BarMusicBox.oneRow(prefs) || !prefs.contains(Keys.BAR_MUSIC_LAYOUT)
                && (prefs.getBoolean(Keys.BAR_MUSIC_FIT_TITLE, false) || prefs.getBoolean(Keys.BAR_MUSIC_FIT_ARTIST, false));
    }

    @Override void store(SharedPreferences.Editor edit, HomeWidgetLayout<Part> arrangement) {
        super.store(edit, arrangement);
        edit.putBoolean(Keys.WIDGET_BAR_BUTTONS_ONE_LINE, oneRow)
                .putBoolean(Keys.WIDGET_BAR_NO_COVER, !arrangement.shown(Part.COVER));
        new Helpers().setBarSettingsChanged(true);
    }

    @Override void collectOptionKeys(List<String> strings, List<String> switches) {
        super.collectOptionKeys(strings, switches);
        switches.add(Keys.WIDGET_BAR_BUTTONS_ONE_LINE);
        switches.add(Keys.WIDGET_BAR_NO_COVER);
    }

    @Override void saveDraft(Bundle out) {
        super.saveDraft(out);
        out.putBoolean(Keys.WIDGET_BAR_BUTTONS_ONE_LINE, oneRow);
    }

    /** Reset just this widget, leaving the bar's order and widths and whether the music is shown at all. */
    @Override void resetOptions(SharedPreferences.Editor edit) {
        super.resetOptions(edit);
        for (String key : new String[] {Keys.WIDGET_BAR_NO_COVER, Keys.WIDGET_BAR_BUTTONS_BESIDE,
                Keys.WIDGET_BAR_BUTTONS_ONE_LINE, Keys.WIDGET_BAR_ONE_LINE}) edit.remove(key);
        oneRow = true;
        oneRowSwitch.setChecked(true);
    }

    @Override void resetToDefaults() {
        super.resetToDefaults();
        usual = arranged().encode();
    }

    /** What decides whether the home screen is made anew is asked before this page is paused, where it is stored. */
    @Override boolean homePressed() {
        saveIfValid();
        return super.homePressed();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        prefs.registerOnSharedPreferenceChangeListener(changes);
        syncFitRows();
    }

    @Override public void onDestroyView() {
        prefs.unregisterOnSharedPreferenceChangeListener(changes);
        preview = null;
        super.onDestroyView();
    }
}

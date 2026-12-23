package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;

import com.android.launcher66.BarWeather;
import com.android.launcher66.BarWeather.Part;
import com.android.launcher66.R;
import com.android.launcher66.WidgetGestures;

import java.util.ArrayList;
import java.util.List;

/**
 * "Bars: Weather widget" (the owner, 2026-12-23): what the bar's weather widget shows and in which order, as the page of
 * the bar's date widget, with the user's own OpenWeather key at the end.
 *
 * <p>Nothing is stored until something is changed, and the bar is built as it always was until then (BarWeatherLayout). It
 * is built again when the settings are left (Helpers.setBarSettingsChanged). "Restore default" keeps the key: it is no
 * matter of the widget's look.
 */
public final class BarWeatherFragment extends BarElementsFragment<Part> {
    /** This page in SettingsDialogMemory. */
    private static final int TURN_SCREEN = 5;
    private static final String[] TURN_DIALOGS = {Keys.OPENWEATHER_API_KEY};

    private final SharedPreferences.OnSharedPreferenceChangeListener changes = (stored, key) -> {
        if (key != null && key.startsWith("bar_weather_")) new Helpers().setBarSettingsChanged(true);
    };
    private BarWeather elements;
    private SwitchPreferenceCompat together;
    private WeatherKeyRow keyRow;

    private static int nameOf(Part part) {
        return switch (part) {
            case ICON -> R.string.weather_icon;
            case CONDITIONS -> R.string.weather_conditions;
            case CITY -> R.string.weather_city;
            case TEMPERATURE -> R.string.weather_temperature;
        };
    }

    static String summary(Context context, SharedPreferences prefs) {
        List<String> names = new ArrayList<>();
        for (Part part : new BarWeather(prefs.getString(Keys.BAR_WEATHER_ORDER, null)).parts(true)) {
            names.add(context.getString(nameOf(part)));
        }
        return String.join(" · ", names);
    }

    @Override WidgetGestures gestures() { return WidgetGestures.WEATHER; }
    @Override int widgetName() { return R.string.weather_widget; }

    @Override void prepare(PreferenceScreen screen, Bundle state) {
        elements = new BarWeather(prefs.getString(Keys.BAR_WEATHER_ORDER, null));
    }

    @Override List<Part> parts(boolean shown) { return elements.parts(shown); }
    @Override int label(Part part) { return nameOf(part); }
    @Override boolean shown(Part part) { return elements.shown(part); }
    @Override boolean canToggle(Part part) { return elements.canToggle(part); }
    @Override boolean setShown(Part part, boolean show) { return elements.setShown(part, show); }
    @Override void moveShown(int from, int to) { elements.moveShown(from, to); }
    @Override void save() { prefs.edit().putString(Keys.BAR_WEATHER_ORDER, elements.encode()).apply(); }

    @Override void addDisplayPreferences(PreferenceScreen screen) {
        together = new SwitchPreferenceCompat(screen.getContext());
        together.setIconSpaceReserved(false);
        together.setSingleLineTitle(false);
        together.setKey(Keys.BAR_WEATHER_ONE_LINE);
        together.setDefaultValue(true);
        together.setTitle(R.string.weather_one_line);
        together.setSummary(R.string.weather_one_line_summary);
        screen.addPreference(together);
    }

    @Override boolean fitDefault() { return false; }
    @Override void addFitPreferences(PreferenceCategory sizes) {
        addFit(sizes, Keys.BAR_WEATHER_FIT_CONDITIONS, R.string.weather_conditions);
        addFit(sizes, Keys.BAR_WEATHER_FIT_CITY, R.string.weather_city);
        addFit(sizes, Keys.BAR_WEATHER_FIT_TEMPERATURE, R.string.weather_temperature);
    }

    @Override void addFooter(PreferenceScreen screen) {
        PreferenceCategory source = new PreferenceCategory(screen.getContext());
        source.setIconSpaceReserved(false);
        source.setTitle("OpenWeather");
        screen.addPreference(source);
        Preference row = new Preference(screen.getContext());
        row.setIconSpaceReserved(false);
        row.setSingleLineTitle(false);
        row.setPersistent(false);
        row.setKey(Keys.OPENWEATHER_API_KEY);
        row.setTitle(R.string.openweather_key_title);
        source.addPreference(row);
        super.addFooter(screen);
        keyRow = new WeatherKeyRow(this, prefs);
        keyRow.bind();
    }

    @Override void resetToDefaults() {
        SharedPreferences.Editor edit = prefs.edit().remove(Keys.BAR_WEATHER_ORDER).remove(Keys.BAR_WEATHER_ONE_LINE);
        resetOptions(edit);
        edit.apply();
        elements = new BarWeather(null);
        together.setChecked(true);
        refreshRows();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        prefs.registerOnSharedPreferenceChangeListener(changes);
        view.post(this::reopenAfterTurn);
    }

    /** The dialog of the key that was open when the screen turned, with what was typed (SettingsDialogMemory). */
    private void reopenAfterTurn() {
        if (!isAdded() || getView() == null) return;
        SettingsDialogMemory.Kept kept = SettingsDialogMemory.takeFor(TURN_SCREEN);
        if (kept == null) return;
        DialogTurn.tap(findPreference(kept.dialog));
        DialogTurn.fill(keyRow.openDialog(), kept.fields);
    }

    @Override public void onDestroyView() {
        DialogTurn.keep(this, TURN_SCREEN, TURN_DIALOGS, key -> keyRow.openDialog(), key -> null);
        keyRow.dismiss();
        prefs.unregisterOnSharedPreferenceChangeListener(changes);
        super.onDestroyView();
    }
}

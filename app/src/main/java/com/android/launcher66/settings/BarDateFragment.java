package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.launcher66.BarDate;
import com.android.launcher66.BarDate.Part;
import com.android.launcher66.DateWidgetOptions;
import com.android.launcher66.R;
import com.android.launcher66.WidgetGestures;

import java.util.ArrayList;
import java.util.List;

/** The lines of the bar's date widget, with their formats below. */
public class BarDateFragment extends BarElementsFragment<Part> {
    private BarDate lines;

    static String summary(Context context, SharedPreferences prefs) {
        BarDate lines = new BarDate(prefs.getString(Keys.BAR_DATE_LINES, null));
        List<String> names = new ArrayList<>();
        for (Part part : lines.parts(true)) {
            names.add(context.getString(nameOf(part)));
        }
        return String.join(" · ", names);
    }

    @Override WidgetGestures gestures() { return WidgetGestures.date(DateWidgetOptions.BAR); }
    @Override int widgetName() { return R.string.date_widget; }
    @Override void addDisplayPreferences(PreferenceScreen screen) { dateFormats(screen, DateWidgetOptions.BAR); }
    @Override void addFitPreferences(PreferenceCategory sizes) { dateFit(sizes, DateWidgetOptions.BAR); }

    @Override void prepare(PreferenceScreen screen, Bundle state) {
        lines = new BarDate(prefs.getString(Keys.BAR_DATE_LINES, null));
    }

    @Override List<Part> parts(boolean shown) { return lines.parts(shown); }
    @Override int label(Part part) { return nameOf(part); }
    @Override boolean shown(Part part) { return lines.shown(part); }
    @Override boolean canToggle(Part part) { return lines.canToggle(part); }
    @Override boolean setShown(Part part, boolean show) { return lines.setShown(part, show); }
    @Override void moveShown(int from, int to) { lines.moveShown(from, to); }
    @Override void save() { prefs.edit().putString(Keys.BAR_DATE_LINES, lines.encode()).apply(); }

    /** Reset just this widget in one edit, leaving the bar's order, widths and visibility untouched. */
    @Override void resetToDefaults() {
        SharedPreferences.Editor edit = prefs.edit().remove(Keys.BAR_DATE_LINES);
        resetOptions(edit);
        edit.apply();
        lines = new BarDate(null);
        refreshRows();
    }
}

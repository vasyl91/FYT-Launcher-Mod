package com.android.launcher66.settings;

import android.content.SharedPreferences;

import androidx.preference.PreferenceGroup;

import com.android.launcher66.GestureChoice;
import com.android.launcher66.GestureInput;
import com.android.launcher66.GestureSettings;
import com.android.launcher66.R;

import java.util.EnumMap;
import java.util.Map;

/**
 * The rows of "Gestures and input" (LayoutSettings): one for each gesture, and the Home button.
 *
 * <p>The rule: a row says what the launcher does ({@link GestureSettings#chosen}), not only what is stored. While "Swipe
 * up" is the only way to the app drawer it opens the drawer, so its row is off and says why.
 */
final class GestureRows {

    private final LayoutSettings page;
    private final SharedPreferences prefs;
    private final GestureSetup setup;
    private final Map<GestureInput, GesturePreference> rows = new EnumMap<>(GestureInput.class);

    GestureRows(LayoutSettings page, SharedPreferences prefs) {
        this.page = page;
        this.prefs = prefs;
        setup = new GestureSetup(page, prefs);
    }

    void add(PreferenceGroup group, GestureInput... inputs) {
        for (GestureInput input : inputs) {
            GesturePreference row = new GesturePreference(page.requireContext(), input);
            row.setOnPreferenceClickListener(clicked -> {
                GestureChoiceFragment.open(page.getParentFragmentManager(), input);
                return true;
            });
            group.addPreference(row);
            rows.put(input, row);
        }
        refresh();
    }

    /** Again at every return to the page and after every change: one choice can change what another row says. */
    void refresh() {
        boolean onlyWay = GestureSettings.swipeUpIsTheOnlyWay(prefs);
        rows.forEach((input, row) -> {
            GestureChoice choice = GestureSettings.chosen(prefs, input);
            String text = GestureLooks.summary(row.getContext(), prefs, choice);
            boolean locked = onlyWay && input == GestureInput.SWIPE_UP;
            row.setEnabled(!locked);
            row.show(locked ? text + "\n" + page.getString(R.string.gesture_drawer_only_way) : text,
                    setup.hasOptions(choice) ? () -> setup.options(input, this::refresh) : null);
        });
    }

    void dismiss() {
        setup.dismiss();
    }
}

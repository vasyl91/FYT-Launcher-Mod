package com.android.launcher66.settings;

import android.content.SharedPreferences;

import androidx.preference.Preference;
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
 * <p>The rule: a row says what the launcher does ({@link GestureSettings#chosen}), not only what is stored. A row that
 * changes nothing now is off and says why: "Swipe up" while it is the only way to the app drawer, and the swipes to the
 * side while the home screen has more pages than one, which they turn then. The switch under the Home button counts only
 * while the button has an action.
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
        rows.forEach((input, row) -> {
            GestureChoice choice = GestureSettings.chosen(prefs, input);
            String text = GestureLooks.summary(row.getContext(), prefs, choice);
            int off = whyOff(input);
            row.setEnabled(off == 0);
            row.show(off == 0 ? text : text + "\n" + page.getString(off),
                    off == 0 && setup.hasOptions(choice.action)
                            ? () -> setup.options(input, choice.action, this::refresh) : null);
        });
        Preference startPage = page.findPreference(Keys.HOME_START_PAGE_FIRST);
        if (startPage != null) startPage.setEnabled(!GestureSettings.chosen(prefs, GestureInput.HOME_BUTTON).none());
    }

    /** Why the choice of this input changes nothing now, 0 when it counts. */
    private int whyOff(GestureInput input) {
        return switch (input) {
            case SWIPE_UP -> GestureSettings.swipeUpIsTheOnlyWay(prefs) ? R.string.gesture_drawer_only_way : 0;
            case SWIPE_LEFT, SWIPE_RIGHT -> GestureSetup.pages() > 1 ? R.string.gesture_single_page_only : 0;
            default -> 0;
        };
    }

    void dismiss() {
        setup.dismiss();
    }
}

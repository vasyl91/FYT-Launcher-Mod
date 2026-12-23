package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SwitchPreferenceCompat;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.HomeWidgetLayout;
import com.android.launcher66.R;

import java.util.ArrayList;
import java.util.List;

/** The editors of the home widgets and of the bar's music widget share draft lifetime, validation, margins and the preview. */
abstract class HomeWidgetFragment<P extends Enum<P>> extends WidgetSettingsFragment {
    record KeysForLayout(String layout, String x, String y, String inner, String split,
                         String left, String right, String top, String bottom) {
        List<String> sliders() {
            return List.of(x, y, inner, left, right, top, bottom);
        }
    }

    int exitWarning() { return R.string.home_date_warning; }
    abstract KeysForLayout layoutKeys();
    abstract P[] parts();
    abstract int label(P part);
    abstract HomeWidgetLayout<P> decode(String value);
    abstract HomeWidgetGuides.Preview<P> newPreview(Context context);
    /** Stores an arrangement, with whatever else belongs to it. */
    void store(SharedPreferences.Editor edit, HomeWidgetLayout<P> arrangement) {
        edit.putString(keys.layout(), arrangement.encode());
    }
    /** Shows an element or leaves it out. */
    void toggle(P part, boolean on) { draft.show(part, on); }
    /** Whether the arrangement has to be stored although no element was moved. */
    boolean storeUnmoved() { return false; }
    /** The draft and what else a turn of the screen must not lose. */
    void saveDraft(Bundle out) {
        out.putString(keys.layout(), draft.encode());
        out.putBundle(ORIGINAL, initial);
    }

    private static final String ORIGINAL = "widget_initial_values";
    private final List<String> strings = new ArrayList<>();
    private final List<String> switches = new ArrayList<>();
    private Bundle initial;
    private KeysForLayout keys;
    private HomeWidgetLayout<P> draft;
    private HomeWidgetGuides.Preview<P> preview;
    private LinearLayout checks;
    private HomeDateMargin outerRow, innerRow;
    private SwitchPreferenceCompat split;
    private int left, top, right, bottom, inner;
    private boolean leaving;

    @Override int pageLayout() { return R.layout.fragment_home_date; }
    @Override int hint() { return R.string.home_date_hint; }

    @Override public void onCreatePreferences(@Nullable Bundle state, @Nullable String rootKey) {
        super.onCreatePreferences(state, rootKey);
        strings.add(keys.layout());
        switches.add(keys.split());
        collectOptionKeys(strings, switches);
        Bundle source = state == null ? getArguments() : state;
        initial = source == null ? null : source.getBundle(ORIGINAL);
        if (initial == null) initial = captureInitialValues();
    }

    // Preserve absent keys too. A default that was never set must remain implicit after discard.
    private Bundle captureInitialValues() {
        Bundle values = new Bundle();
        for (String key : strings) values.putString(key, prefs.getString(key, null));
        for (String key : switches) {
            if (prefs.contains(key)) values.putBoolean(key, prefs.getBoolean(key, false));
        }
        for (String key : keys.sliders()) {
            if (prefs.contains(key)) values.putInt(key, prefs.getInt(key, 0));
        }
        return values;
    }

    private void discard() {
        SharedPreferences.Editor edit = prefs.edit();
        // SharedPreferences removes a string when its original value was null.
        for (String key : strings) edit.putString(key, initial.getString(key));
        for (String key : switches) {
            if (initial.containsKey(key)) edit.putBoolean(key, initial.getBoolean(key));
            else edit.remove(key);
        }
        for (String key : keys.sliders()) {
            if (initial.containsKey(key)) edit.putInt(key, initial.getInt(key));
            else edit.remove(key);
        }
        edit.apply();
    }

    @Override void prepare(PreferenceScreen screen, Bundle state) {
        keys = layoutKeys();
        String stored = prefs.getString(keys.layout(), null);
        Bundle source = state == null ? getArguments() : state;
        draft = decode(source == null ? stored : source.getString(keys.layout(), stored));
        boolean separate = prefs.getBoolean(keys.split(), false);
        readMargins(separate);
        Context context = screen.getContext();
        PreferenceCategory margins = new PreferenceCategory(context);
        margins.setIconSpaceReserved(false);
        margins.setTitle(R.string.home_date_margins);
        screen.addPreference(margins);
        split = new SwitchPreferenceCompat(context);
        split.setIconSpaceReserved(false);
        split.setKey(keys.split());
        split.setTitle(R.string.home_split_margins);
        split.setSingleLineTitle(false);
        split.setPersistent(false);
        split.setChecked(separate);
        split.setOnPreferenceChangeListener((row, value) -> {
            boolean on = (Boolean) value;
            SharedPreferences.Editor edit = prefs.edit().putBoolean(keys.split(), on);
            // Seed each edge from the current axis only on first use. Switching back retains both sets.
            if (on && !prefs.contains(keys.left())) {
                edit.putInt(keys.left(), left).putInt(keys.right(), right)
                        .putInt(keys.top(), top).putInt(keys.bottom(), bottom);
            }
            edit.apply();
            readMargins(on);
            outerRow.refresh();
            preview.guides().margins(content(), inner);
            return true;
        });
        margins.addPreference(split);
        outerRow = new HomeDateMargin(context, keys, true, this::marginChanged);
        innerRow = new HomeDateMargin(context, keys, false, this::marginChanged);
        margins.addPreference(outerRow);
        margins.addPreference(innerRow);
        Preference fit = new Preference(context) {
            @Override public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
                super.onBindViewHolder(holder);
                holder.itemView.setClickable(false);
                holder.itemView.setFocusable(false);
                TextView button = (TextView) holder.findViewById(android.R.id.title);
                AccentPainter.paintText(button);
                button.setOnClickListener(v -> performClick());
            }
        };
        fit.setLayoutResource(R.layout.home_date_fit);
        fit.setTitle(R.string.home_date_fit);
        fit.setOnPreferenceClickListener(row -> {
            draft.fit(content(), inner);
            save();
            refresh();
            return true;
        });
        margins.addPreference(fit);
        separator(screen, R.layout.preference_separator_within);
    }

    private void readMargins(boolean separate) {
        left = prefs.getInt(separate ? keys.left() : keys.x(), 0);
        right = prefs.getInt(separate ? keys.right() : keys.x(), 0);
        top = prefs.getInt(separate ? keys.top() : keys.y(), 0);
        bottom = prefs.getInt(separate ? keys.bottom() : keys.y(), 0);
        inner = prefs.getInt(keys.inner(), 0);
    }

    private HomeWidgetLayout.Box content() {
        return HomeWidgetLayout.content(left, top, right, bottom);
    }

    private void marginChanged(String key, int value) {
        if (keys.x().equals(key)) left = right = value;
        else if (keys.y().equals(key)) top = bottom = value;
        else if (keys.left().equals(key)) left = value;
        else if (keys.right().equals(key)) right = value;
        else if (keys.top().equals(key)) top = value;
        else if (keys.bottom().equals(key)) bottom = value;
        else inner = value;
        preview.guides().margins(content(), inner);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        preview = newPreview(requireContext());
        HomeDateScroll scroll = view.findViewById(R.id.home_date_scroll);
        scroll.install((View) preview);
        checks = view.findViewById(R.id.home_date_checks);
        for (P part : parts()) {
            CheckBox check = (CheckBox) getLayoutInflater().inflate(R.layout.home_date_check, checks, false);
            check.setText(label(part));
            DialogText.body(check);
            checks.addView(check);
        }
        refresh();
        if (getArguments() != null && state == null) {
            int position = requireArguments().getInt(HomeDateExit.SCROLL);
            scroll.post(() -> scroll.scrollTo(0, position));
        }
    }

    /** Shows the draft and the options as they are now. */
    void refresh() {
        if (checks == null) return;
        int gray = requireContext().getColor(R.color.gray_medium);
        for (P part : parts()) {
            CheckBox check = (CheckBox) checks.getChildAt(part.ordinal());
            boolean selected = draft.shown(part);
            check.setOnCheckedChangeListener(null);
            check.setChecked(selected);
            check.setEnabled(!selected || draft.count() > 1);
            check.setTextColor(selected ? requireContext().getColor(R.color.white) : gray);
            if (selected) AccentPainter.paint(check);
            else check.setButtonTintList(ColorStateList.valueOf(gray));
            check.setOnCheckedChangeListener((button, on) -> {
                toggle(part, on);
                refresh();
            });
        }
        innerRow.setEnabled(draft.count() > 1);
        preview.display(draft);
        preview.guides().margins(content(), inner);
    }

    @Override void resetToDefaults() {
        SharedPreferences.Editor edit = prefs.edit().remove(keys.layout()).remove(keys.split());
        for (String key : keys.sliders()) edit.remove(key);
        resetOptions(edit);
        edit.apply();
        split.setChecked(false);
        readMargins(false);
        outerRow.refresh();
        innerRow.refresh();
        draft = decode(null);
        refresh();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        saveDraft(out);
    }

    private void save() {
        String value = draft.encode();
        String saved = prefs.getString(keys.layout(), null);
        if (storeUnmoved() || !value.equals(saved) && (saved != null || !value.equals(decode(null).encode()))) {
            SharedPreferences.Editor edit = prefs.edit();
            store(edit, draft);
            edit.apply();
        }
    }

    /** Stores the draft before the settings are left, if it can be. */
    final void saveIfValid() {
        if (draft.valid(content(), inner)) save();
    }

    final HomeWidgetLayout<P> draft() { return draft; }

    final void draft(HomeWidgetLayout<P> other) {
        draft = other;
        refresh();
    }

    private AlertDialog.Builder question(Runnable exit) {
        String snapshot = draft.encode();
        return SettingsDialogs.builder(requireContext())
                .setTitle(widgetName())
                .setMessage(exitWarning())
                .setNeutralButton(R.string.home_date_fit, (window, button) -> {
                    HomeWidgetLayout<P> fitted = decode(snapshot);
                    fitted.fit(content(), inner);
                    SharedPreferences.Editor edit = prefs.edit();
                    store(edit, fitted);
                    edit.apply();
                    exit.run();
                })
                .setPositiveButton(R.string.home_date_discard, (window, button) -> {
                    discard();
                    exit.run();
                });
    }

    @Override void back() {
        if (leaving || (dialog != null && dialog.isShowing())) return;
        if (draft.valid(content(), inner)) {
            save();
            exit();
        } else {
            dialog = question(this::exit).show();
        }
    }

    /** Some head units announce Home while the editor still owns the foreground window. */
    boolean homePressed() {
        if (leaving || draft.valid(content(), inner)) return false;
        if (!isResumed()) return true;
        if (dialog != null) dialog.dismiss();
        dialog = question(() -> {
            leaving = true;
            HomeDateExit.pending = null;
            SettingsActivity settings = (SettingsActivity) requireActivity();
            settings.prepareHomeExit();
            settings.finish();
        }).setCancelable(false).show();
        return true;
    }

    private void exit() {
        leaving = true;
        leaveEditor();
    }

    void leaveEditor() { super.back(); }

    @Override public void onPause() {
        if (!leaving && !openingSubpage && !requireActivity().isChangingConfigurations()) {
            if (draft.valid(content(), inner)) save();
            else {
                Bundle pending = new Bundle();
                saveDraft(pending);
                HomeDateExit.remember(pending, requireView().findViewById(R.id.home_date_scroll).getScrollY());
            }
        }
        super.onPause();
    }

    @Override public void onResume() {
        super.onResume();
        HomeDateExit.pending = null;
        if (getArguments() != null && getArguments().containsKey(keys.layout())) homePressed();
    }

    @Override public void onDestroyView() {
        checks = null;
        preview = null;
        super.onDestroyView();
    }
}

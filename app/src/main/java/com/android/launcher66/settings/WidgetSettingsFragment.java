package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SwitchPreferenceCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.AllAppsList;
import com.android.launcher66.AppInfo;
import com.android.launcher66.BarDate.Part;
import com.android.launcher66.BarMusicActions;
import com.android.launcher66.DateWidgetOptions;
import com.android.launcher66.HomeDateLayout;
import com.android.launcher66.R;
import com.android.launcher66.WidgetGestures;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Date;
import java.util.Locale;

/** Shared preference rows, gesture picker, reset confirmation and subpage navigation. */
abstract class WidgetSettingsFragment extends PreferenceFragmentCompat {
    SharedPreferences prefs;
    AlertDialog dialog;

    boolean openingSubpage;
    abstract WidgetGestures gestures();
    abstract int widgetName();
    abstract void addDisplayPreferences(PreferenceScreen screen);
    abstract void addFitPreferences(PreferenceCategory sizes);
    /** Whether a text is fitted until the user says otherwise. */
    boolean fitDefault() { return true; }
    void addFooter(PreferenceScreen screen) {
        separator(screen, R.layout.preference_separator);
    }

    private final List<SwitchPreferenceCompat> fitRows = new ArrayList<>();
    private final Map<ListPreference, String> defaults = new LinkedHashMap<>();

    abstract int pageLayout();
    abstract int title();
    abstract int hint();
    abstract void prepare(PreferenceScreen screen, Bundle state);
    abstract void resetToDefaults();

    void back() {
        android.content.Intent opened = requireActivity().getIntent();
        if (opened != null && (opened.hasExtra(SettingsActivity.DATE_WIDGET)
                || opened.hasExtra(SettingsActivity.BAR_MUSIC_WIDGET)
                || opened.hasExtra(SettingsActivity.BAR_WEATHER_WIDGET))) {
            requireActivity().finish();
            return;
        }
        getParentFragmentManager().beginTransaction()
                .replace(android.R.id.content, new SettingsFragmentSecond()).commit();
    }

    static int nameOf(Part part) {
        return switch (part) {
            case DATE -> R.string.bar_element_date;
            case WEEKDAY -> R.string.bar_weekday;
            case TIME -> R.string.bar_time;
        };
    }

    @Override
    public void onCreatePreferences(@Nullable Bundle state, @Nullable String rootKey) {
        prefs = getPreferenceManager().getSharedPreferences();
        Context context = getPreferenceManager().getContext();
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        prepare(screen, state);
        addDisplayPreferences(screen);
        addActions(screen);
        setPreferenceScreen(screen);
        addFooter(screen);
    }

    void dateFormats(PreferenceScreen screen, DateWidgetOptions options) {
        Context context = screen.getContext();
        PreferenceCategory formats = new PreferenceCategory(context);
        formats.setIconSpaceReserved(false);
        formats.setTitle(R.string.bar_date_formats);
        screen.addPreference(formats);
        // A day greater than twelve and a single-digit hour distinguish the orders and leading zeros.
        Calendar sample = Calendar.getInstance();
        sample.set(2026, Calendar.SEPTEMBER, 23, 9, 5, 8);
        for (Part part : Part.values()) {
            formats.addPreference(formatRow(context, part, sample.getTime(), options));
        }
    }

    static void separator(PreferenceScreen screen, int layout) {
        Preference separator = new Preference(screen.getContext());
        separator.setLayoutResource(layout);
        separator.setSelectable(false);
        screen.addPreference(separator);
    }

    /** "Restore default" as the last row of the options, where the page goes on below it or has no corner of its own. */
    void addRestoreRow(PreferenceScreen screen) {
        separator(screen, R.layout.preference_separator_within);
        Preference restore = new Preference(screen.getContext()) {
            @Override public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
                super.onBindViewHolder(holder);
                TextView button = (TextView) holder.findViewById(R.id.bar_order_default);
                button.setText(getString(R.string.bar_restore_default).toUpperCase(
                        getResources().getConfiguration().getLocales().get(0)));
                AccentPainter.paintText(button);
                button.setOnClickListener(v -> confirmDefaults());
            }
        };
        restore.setLayoutResource(R.layout.bar_order_footer);
        restore.setSelectable(false);
        screen.addPreference(restore);
    }

    private void addActions(PreferenceScreen screen) {
        Context context = screen.getContext();
        PreferenceCategory actions = new PreferenceCategory(context);
        actions.setTitle(R.string.menu_actions);
        actions.setIconSpaceReserved(false);
        screen.addPreference(actions);
        action(actions, gestures().click(), R.string.date_click);
        action(actions, gestures().longClick(), R.string.date_long_click);

        PreferenceCategory sizes = new PreferenceCategory(context);
        sizes.setTitle(R.string.date_fit_text);
        sizes.setIconSpaceReserved(false);
        screen.addPreference(sizes);
        addFitPreferences(sizes);
    }

    void dateFit(PreferenceCategory sizes, DateWidgetOptions options) {
        for (Part part : Part.values()) addFit(sizes, options.fitKey(part), nameOf(part));
    }

    void addFit(PreferenceCategory sizes, String key, int name) {
        SwitchPreferenceCompat fit = new SwitchPreferenceCompat(sizes.getContext());
        fit.setIconSpaceReserved(false);
        fit.setPersistent(false);
        fit.setKey(key);
        fit.setTitle(name);
        fit.setSingleLineTitle(false);
        fit.setChecked(prefs.getBoolean(key, fitDefault()));
        fit.setOnPreferenceChangeListener((row, value) -> {
            prefs.edit().putBoolean(key, (Boolean) value).apply();
            return true;
        });
        sizes.addPreference(fit);
        fitRows.add(fit);
    }

    private void action(PreferenceCategory group, String key, int title) {
        Preference row = new Preference(group.getContext());
        row.setIconSpaceReserved(false);
        row.setKey(key);
        row.setTitle(title);
        row.setPersistent(false);
        row.setOnPreferenceClickListener(pref -> {
            chooseAction(pref);
            return true;
        });
        group.addPreference(row);
        updateAction(row, prefs.getString(key, gestures().defaultAction(key)));
    }

    private String appLabel(String action) {
        if (!action.startsWith(DateWidgetOptions.APP)) {
            boolean player = gestures() == WidgetGestures.MUSIC || gestures() == WidgetGestures.RADIO
                    || gestures() == BarMusicActions.GESTURES;
            return getString(player ? R.string.home_music_choose : R.string.title_select_application);
        }
        String pkg = action.substring(DateWidgetOptions.APP.length());
        for (AppInfo app : AllAppsList.snapshot()) {
            if (app != null && app.title != null && pkg.equals(app.getPackageName())) return app.title.toString();
        }
        return pkg;
    }

    private String[] choices(String value) {
        String[] actions = gestures().choices();
        String[] names = new String[actions.length];
        for (int i = 0; i < actions.length; i++) {
            names[i] = switch (actions[i]) {
                case DateWidgetOptions.SETTINGS -> getString(R.string.date_system_settings);
                case DateWidgetOptions.ALARM -> getString(R.string.date_alarm);
                case DateWidgetOptions.EDIT -> getString(R.string.date_edit_widget);
                case DateWidgetOptions.APP -> appLabel(value);
                case WidgetGestures.OPEN_RADIO -> getString(R.string.home_radio_open);
                case WidgetGestures.LAST -> getString(R.string.home_music_last);
                default -> getString(R.string.double_tap_none);
            };
        }
        return names;
    }

    private void updateAction(Preference row, String value) {
        row.setSummary(choices(value)[gestures().selected(value)]);
    }

    private void saveAction(Preference row, String value) {
        prefs.edit().putString(row.getKey(), value).apply();
        updateAction(row, value);
    }

    private void chooseAction(Preference row) {
        if (dialog != null && dialog.isShowing()) return;
        String key = row.getKey();
        String value = prefs.getString(key, gestures().defaultAction(key));
        dialog = SettingsDialogs.builder(requireContext()).setTitle(row.getTitle())
                .setSingleChoiceItems(choices(value), gestures().selected(value), (window, index) -> {
                    window.dismiss();
                    String action = gestures().choices()[index];
                    if (DateWidgetOptions.APP.equals(action)) {
                        String pkg = value.startsWith(DateWidgetOptions.APP)
                                ? value.substring(DateWidgetOptions.APP.length()) : "";
                        openingSubpage = true;
                        getParentFragmentManager().beginTransaction()
                                .replace(android.R.id.content, DrawerAppsFragment.pick(key, pkg))
                                .addToBackStack(key).commit();
                    } else {
                        saveAction(row, action);
                    }
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private ListPreference formatRow(Context context, Part part, Date sample, DateWidgetOptions options) {
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        String[] choices = new String[part.patterns.size()];
        for (int i = 0; i < choices.length; i++) {
            String pattern = part.patterns.get(i);
            String example = new SimpleDateFormat(pattern, locale).format(sample);
            choices[i] = part == Part.WEEKDAY ? example : example + "   ·   " + pattern;
        }
        boolean home = options == DateWidgetOptions.HOME;
        String key = home ? HomeDateLayout.key(part) : part.formatKey;
        String stored = prefs.getString(key, null);
        return listRow(context, key, nameOf(part), choices, part.patterns.toArray(new String[0]),
                home ? HomeDateLayout.pattern(part, stored) : part.pattern(stored),
                home ? HomeDateLayout.pattern(part, null) : part.pattern(null));
    }

    ListPreference listRow(Context context, String key, int title, String[] choices, String[] values,
                           String current, String defaultValue) {
        ListPreference row = new ListPreference(context);
        row.setIconSpaceReserved(false);
        row.setSingleLineTitle(false);
        row.setKey(key);
        row.setTitle(title);
        row.setEntries(choices);
        row.setEntryValues(values);
        row.setValue(current);
        row.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
        defaults.put(row, defaultValue);
        return row;
    }

    @Override
    public void onDisplayPreferenceDialog(@NonNull Preference preference) {
        ListPreference row = (ListPreference) preference;
        if (dialog != null && dialog.isShowing()) return;
        dialog = SettingsDialogs.builder(requireContext())
                .setTitle(row.getTitle())
                .setSingleChoiceItems(row.getEntries(), row.findIndexOfValue(row.getValue()), (window, index) -> {
                    row.setValueIndex(index);
                    window.dismiss();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @NonNull
    @Override
    protected RecyclerView.Adapter<?> onCreateAdapter(@NonNull PreferenceScreen screen) {
        return new DimmingPreferenceAdapter(screen) {
            @Override
            public void onBindViewHolder(@NonNull PreferenceViewHolder holder, int position) {
                super.onBindViewHolder(holder, position);
                // Keep Android's title and summary together, without an empty icon column.
                // PhoneRows sets the theme's start padding to zero, so use the page inset here.
                Preference item = getItem(position);
                if (item instanceof HomeDateMargin || item.getLayoutResource() == R.layout.home_date_fit
                        || item.getLayoutResource() == R.layout.bar_order_footer
                        || item.getLayoutResource() == R.layout.preference_separator_within
                        || item.getLayoutResource() == R.layout.preference_separator) return;
                View row = holder.itemView;
                int inset = row.getResources().getDimensionPixelSize(R.dimen.bar_order_inset);
                row.setPaddingRelative(inset, row.getPaddingTop(), inset, row.getPaddingBottom());
            }
        };
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        View root = inflater.inflate(pageLayout(), container, false);
        LinearLayout content = root.findViewById(R.id.bar_date_content);
        View formats = super.onCreateView(inflater, content, state);
        content.addView(formats, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        getListView().setNestedScrollingEnabled(false);
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        openingSubpage = false;
        getParentFragmentManager().setFragmentResultListener(DrawerAppsFragment.PICK_APP,
                getViewLifecycleOwner(), (request, result) -> {
                    String key = result.getString(DrawerAppsFragment.SINGLE);
                    if (!gestures().click().equals(key) && !gestures().longClick().equals(key)) return;
                    Preference row = findPreference(key);
                    String pkg = result.getString(DrawerAppsFragment.PACKAGE);
                    if (pkg != null) saveAction(row, DateWidgetOptions.APP + pkg);
                    chooseAction(row);
                });
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        back();
                    }
                });
        setDivider(null);
        setDividerHeight(0);
        AccentPainter.attach(getListView());
        TextView title = view.findViewById(R.id.bar_order_title);
        title.setText(getString(title(), getString(widgetName()), getString(R.string.home)));
        TextView hint = view.findViewById(R.id.bar_order_hint);
        hint.setText(hint());
        DialogText.body(hint);
        TextView restore = view.findViewById(R.id.bar_order_default);
        if (restore != null) {
            AccentPainter.paintText(restore);
            restore.setOnClickListener(v -> confirmDefaults());
        }
        SettingsSystemBars.subpage(this, view);
    }

    void confirmDefaults() {
        if (dialog != null && dialog.isShowing()) return;
        dialog = SettingsDialogs.builder(requireContext())
                .setTitle(widgetName())
                .setMessage(R.string.bar_order_reset_title)
                .setPositiveButton(R.string.bar_order_reset_confirm, (window, which) -> resetToDefaults())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Only the widget editor owns these rows. Playback preferences added by the footer stay shared. */
    void collectOptionKeys(List<String> strings, List<String> switches) {
        strings.add(gestures().click());
        strings.add(gestures().longClick());
        for (ListPreference row : defaults.keySet()) strings.add(row.getKey());
        for (SwitchPreferenceCompat row : fitRows) switches.add(row.getKey());
    }

    void resetOptions(SharedPreferences.Editor edit) {
        for (String key : new String[]{gestures().click(), gestures().longClick()}) {
            edit.remove(key);
            updateAction(findPreference(key), gestures().defaultAction(key));
        }
        for (SwitchPreferenceCompat fit : fitRows) {
            edit.remove(fit.getKey());
            fit.setChecked(fitDefault());
        }
        for (ListPreference row : defaults.keySet()) {
            edit.remove(row.getKey());
            row.setPersistent(false);
            row.setValue(defaults.get(row));
            row.setPersistent(true);
        }
    }

    @Override public void onDestroyView() {
        if (dialog != null) {
            dialog.dismiss();
            dialog = null;
        }
        super.onDestroyView();
    }

}

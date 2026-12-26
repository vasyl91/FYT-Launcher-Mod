package com.android.launcher66.settings;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager.widget.PagerAdapter;
import androidx.viewpager.widget.ViewPager;

import com.android.launcher66.AppSearchBar;
import com.android.launcher66.GestureChoice;
import com.android.launcher66.GestureInput;
import com.android.launcher66.GestureSettings;
import com.android.launcher66.GestureShortcuts;
import com.android.launcher66.R;

/**
 * What one gesture or the Home button does: the screen a row of "Gestures and input" opens, under the name of the gesture.
 * Its pages are "Actions", "Apps" and "Shortcuts", with their names above them ({@link GestureTabs}).
 *
 * <p>The rules: the screen opens on the page of the current choice, scrolled to it. A tap on an entry stores it and goes
 * back, after what the entry asks for first ({@link GestureSetup}, or the app that makes a shortcut). So does the dialog of a
 * gear, once it is confirmed: its settings are those of the choice. Back leaves the choice as it is.
 */
public final class GestureChoiceFragment extends Fragment {

    private static final String INPUT = "input";
    private static final String APPS_QUERY = "apps_query";
    private static final String MAKER = "maker";
    private static final String MAKER_NAME = "maker_name";
    private static final int ACTIONS = 0;
    private static final int APPS = 1;
    private static final int SHORTCUTS = 2;

    private final ActivityResultLauncher<Intent> makers =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), this::made);
    private GestureSetup setup;
    private AppSearchBar appSearch;
    private GestureShortcutsPage shortcuts;
    /** The app asked to make a shortcut, and what it calls it. */
    private String maker;
    private String makerName;

    static void open(FragmentManager manager, GestureInput input) {
        GestureChoiceFragment screen = new GestureChoiceFragment();
        Bundle args = new Bundle();
        args.putString(INPUT, input.key);
        screen.setArguments(args);
        manager.beginTransaction().replace(android.R.id.content, screen).addToBackStack(input.key).commit();
    }

    private GestureInput input() {
        return GestureInput.of(requireArguments().getString(INPUT));
    }

    @Override
    public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (state == null) return;
        maker = state.getString(MAKER);
        makerName = state.getString(MAKER_NAME);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_gesture_choice, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(requireContext());
        GestureInput input = input();
        GestureChoice current = GestureSettings.chosen(prefs, input);
        setup = new GestureSetup(this, prefs);
        ((TextView) view.findViewById(R.id.layout_settings_title)).setText(GestureLooks.name(input));

        GestureActionList actions = new GestureActionList(prefs, current,
                action -> setup.choose(input, action, this::done), setup::hasOptions,
                action -> setup.options(input, action, this::done));
        show(view.findViewById(R.id.gesture_actions), actions, state == null ? actions.position() : -1);

        GestureAppList apps = new GestureAppList(current, choice -> setup.store(input, choice, this::done));
        appSearch = view.findViewById(R.id.gesture_apps_search);
        appSearch.applySettingsTheme();
        if (state != null) appSearch.type(state.getString(APPS_QUERY, ""));
        apps.search(appSearch.query());
        RecyclerView appRows = view.findViewById(R.id.gesture_apps);
        appSearch.setListener(query -> {
            apps.search(query);
            appRows.scrollToPosition(0);
        });
        show(appRows, apps, state == null ? apps.position() : -1);

        shortcuts = new GestureShortcutsPage(view.findViewById(R.id.gesture_shortcuts_page), current, state, this::choose);

        ViewPager pages = view.findViewById(R.id.gesture_pages);
        pages.setOffscreenPageLimit(pages.getChildCount());
        pages.setAdapter(new Pages(pages));
        pages.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            @Override
            public void onPageSelected(int position) {
                hideKeyboard();
                if (position == SHORTCUTS) shortcuts.shown();
            }
        });
        if (state == null) pages.setCurrentItem(page(current), false);
        ((GestureTabs) view.findViewById(R.id.gesture_tabs))
                .attach(pages, R.string.gesture_tab_actions, R.string.all_apps_button_label, R.string.gesture_tab_shortcuts);
        SettingsSystemBars.subpage(this, view);
    }

    private static int page(GestureChoice choice) {
        return choice.shortcut() ? SHORTCUTS : choice.kind == GestureChoice.Kind.APP ? APPS : ACTIONS;
    }

    /** {@code chosen}: the row to open on, -1 for the place the list has. */
    private void show(RecyclerView list, RecyclerView.Adapter<?> rows, int chosen) {
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(rows);
        if (chosen >= 0) list.scrollToPosition(chosen);
    }

    /** A shortcut was tapped: one the app publishes is the choice, for the others the app is asked to make it. */
    private void choose(ShortcutTree.App app, ShortcutTree.Shortcut shortcut) {
        if (shortcut.choice != null) {
            setup.store(input(), shortcut.choice, this::done);
            return;
        }
        maker = app.pkg;
        makerName = shortcut.name;
        try {
            makers.launch(new Intent(Intent.ACTION_CREATE_SHORTCUT).setComponent(ComponentName.unflattenFromString(shortcut.maker)));
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(requireContext().getApplicationContext(), R.string.activity_not_found, Toast.LENGTH_SHORT).show();
        }
    }

    private void made(ActivityResult result) {
        Intent answer = result.getData();
        String owner = maker, name = makerName;
        if (result.getResultCode() != Activity.RESULT_OK || answer == null || owner == null) return;
        Context app = requireContext().getApplicationContext();
        LayoutSettings.catalogs.execute(() -> {
            GestureChoice choice = GestureShortcuts.made(app, owner, name, answer);
            ContextCompat.getMainExecutor(app).execute(() -> {
                if (!isAdded()) return;
                if (choice.none()) Toast.makeText(app, R.string.action_unavailable, Toast.LENGTH_SHORT).show();
                else setup.store(input(), choice, this::done);
            });
        });
    }

    private void done() {
        if (isAdded() && !isStateSaved()) getParentFragmentManager().popBackStack();
    }

    private void hideKeyboard() {
        appSearch.hideKeyboard();
        shortcuts.search.hideKeyboard();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(MAKER, maker);
        state.putString(MAKER_NAME, makerName);
        if (appSearch == null) return;
        state.putString(APPS_QUERY, appSearch.query());
        shortcuts.save(state);
    }

    @Override
    public void onDestroyView() {
        hideKeyboard();
        appSearch = null;
        setup.dismiss();
        super.onDestroyView();
    }

    /** The pages are the pager's children in the layout, all of them kept. */
    private static final class Pages extends PagerAdapter {
        private final View[] pages;

        Pages(ViewPager pager) {
            pages = new View[pager.getChildCount()];
            for (int i = 0; i < pages.length; i++) pages[i] = pager.getChildAt(i);
        }

        @Override
        public int getCount() {
            return pages.length;
        }

        @NonNull
        @Override
        public Object instantiateItem(@NonNull ViewGroup pager, int position) {
            return pages[position];
        }

        @Override
        public void destroyItem(@NonNull ViewGroup pager, int position, @NonNull Object page) {
        }

        @Override
        public boolean isViewFromObject(@NonNull View view, @NonNull Object page) {
            return view == page;
        }
    }
}

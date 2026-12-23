package com.android.launcher66.settings;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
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
import com.android.launcher66.R;

/**
 * What one gesture or the Home button does: the screen a row of "Gestures and input" opens, under the name of the gesture.
 * Its pages are "Actions" and "Apps", with their names above them ({@link GestureTabs}).
 *
 * <p>The rules: the screen opens on the page of the current choice, scrolled to it. A tap on an entry stores it and goes
 * back, after what the entry asks for first ({@link GestureSetup}). Back leaves the choice as it is.
 */
public final class GestureChoiceFragment extends Fragment {

    private static final String INPUT = "input";
    private static final String APPS_QUERY = "apps_query";

    private GestureSetup setup;
    private AppSearchBar appSearch;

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
                action -> setup.choose(input, action, this::done), setup::openLockMethod);
        show(view.findViewById(R.id.gesture_actions), actions, state == null ? actions.position() : -1);

        GestureAppList apps = new GestureAppList(current, choice -> setup.store(input, choice, this::done));
        appSearch = search(view.findViewById(R.id.gesture_apps_search), state, APPS_QUERY);
        apps.search(appSearch.query());
        RecyclerView appRows = view.findViewById(R.id.gesture_apps);
        appSearch.setListener(query -> {
            apps.search(query);
            appRows.scrollToPosition(0);
        });
        show(appRows, apps, state == null ? apps.position() : -1);

        ViewPager pages = view.findViewById(R.id.gesture_pages);
        pages.setOffscreenPageLimit(pages.getChildCount());
        pages.setAdapter(new Pages(pages));
        if (state == null) pages.setCurrentItem(current.kind == GestureChoice.Kind.APP ? 1 : 0, false);
        pages.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            @Override
            public void onPageSelected(int position) {
                appSearch.hideKeyboard();
            }
        });
        ((GestureTabs) view.findViewById(R.id.gesture_tabs))
                .attach(pages, R.string.gesture_tab_actions, R.string.all_apps_button_label);
        SettingsSystemBars.subpage(this, view);
    }

    private static AppSearchBar search(AppSearchBar bar, Bundle state, String key) {
        bar.applySettingsTheme();
        if (state != null) bar.type(state.getString(key, ""));
        return bar;
    }

    /** {@code chosen}: the row to open on, -1 for the place the list has. */
    private void show(RecyclerView list, RecyclerView.Adapter<?> rows, int chosen) {
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(rows);
        if (chosen >= 0) list.scrollToPosition(chosen);
    }

    private void done() {
        if (isAdded()) getParentFragmentManager().popBackStack();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        if (appSearch != null) state.putString(APPS_QUERY, appSearch.query());
    }

    @Override
    public void onDestroyView() {
        appSearch.hideKeyboard();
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

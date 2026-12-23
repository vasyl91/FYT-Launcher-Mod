package com.android.launcher66.settings;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.PopupWindow;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.AllAppsList;
import com.android.launcher66.AppInfo;
import com.android.launcher66.AppSearchBar;
import com.android.launcher66.ThemeAccent;
import com.android.launcher66.DrawerAppList;
import com.android.launcher66.DrawerFolders;
import com.android.launcher66.DrawerTabs;
import com.android.launcher66.DrawerTabsStore;
import com.android.launcher66.LauncherModel;
import com.android.launcher66.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Searchable app selection for tabs, hidden apps and both kinds of folder. Tab and visibility changes are
 * saved immediately. Folder selections return to the editor or launcher on Back, including filtered-out checks.
 *
 * <p>Back goes to where the list was opened from: the tab creator ({@link DrawerTabsFragment}), or, when the settings
 * were opened by the drawer for this list alone ({@link #intent}), the drawer: the activity is closed.
 */
public class DrawerAppsFragment extends Fragment {

    private static final String ARG_TAB = "tab";
    private static final String ARG_FROM_DRAWER = "from_drawer";
    private static final String STATE_SHOW_HIDDEN = "show_hidden";
    /** The extra of the intent that opens the settings on this list alone (the tab's id, or {@link DrawerAppList#HIDDEN}). */
    public static final String EXTRA_TAB = "com.android.launcher66.DRAWER_APPS_TAB";

    public static final String FOLDER_ID = "com.android.launcher66.folder.id";
    public static final String HOME_FOLDER = "com.android.launcher66.folder.home";
    public static final String FOLDER_APPS = "com.android.launcher66.folder.apps";
    private static final String FOLDER_NAME = "folder_name";
    private static final String QUERY = "query";
    static final String SINGLE = "single";
    static final String PICK_APP = "pick_app";
    static final String PACKAGE = "package";

    static DrawerAppsFragment pick(String key, String selectedPackage) {
        DrawerAppsFragment fragment = newInstance(DrawerTabs.MAIN, false);
        fragment.requireArguments().putString(SINGLE, key);
        fragment.requireArguments().putString(PACKAGE, selectedPackage);
        return fragment;
    }

    private boolean single() {
        return requireArguments().containsKey(SINGLE);
    }

    private void returnChoice(String pkg) {
        Bundle result = new Bundle();
        result.putString(SINGLE, requireArguments().getString(SINGLE));
        result.putString(PACKAGE, pkg);
        getParentFragmentManager().setFragmentResult(PICK_APP, result);
        getParentFragmentManager().popBackStack();
    }

    private Set<String> selection;
    private AppSearchBar search;
    private SharedPreferences prefs;
    private DrawerTabs model;
    private DrawerAppList list;
    private RowsAdapter adapter;
    private PopupWindow menu;

    /** The list of one tab ({@code tab}), or of the hidden apps ({@link DrawerAppList#HIDDEN}). */
    public static DrawerAppsFragment newInstance(int tab, boolean fromDrawer) {
        DrawerAppsFragment fragment = new DrawerAppsFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_TAB, tab);
        args.putBoolean(ARG_FROM_DRAWER, fromDrawer);
        fragment.setArguments(args);
        return fragment;
    }

    /** The intent that opens the settings on this list alone, for the drawer (the dialog of a tab, F6). */
    public static Intent intent(Context context, int tab) {
        return new Intent(context, SettingsActivity.class).putExtra(EXTRA_TAB, tab);
    }

    static DrawerAppsFragment draft(String name, List<String> apps, int tab, int id) {
        DrawerAppsFragment fragment = newInstance(tab, false);
        fragment.requireArguments().putLong(FOLDER_ID, id);
        fragment.requireArguments().putString(FOLDER_NAME, name);
        fragment.requireArguments().putStringArrayList(FOLDER_APPS, new ArrayList<>(apps));
        return fragment;
    }

    public static Intent folderIntent(Context context, long id, boolean home, String name, Set<String> apps) {
        return new Intent(context, SettingsActivity.class)
                .putExtra(FOLDER_ID, id).putExtra(HOME_FOLDER, home).putExtra(FOLDER_NAME, name)
                .putStringArrayListExtra(FOLDER_APPS, new ArrayList<>(apps));
    }

    static DrawerAppsFragment fromIntent(Intent intent) {
        DrawerAppsFragment fragment = newInstance(intent.getIntExtra(EXTRA_TAB, DrawerAppList.HIDDEN), true);
        if (intent.hasExtra(FOLDER_ID)) {
            Bundle args = fragment.requireArguments();
            args.putLong(FOLDER_ID, intent.getLongExtra(FOLDER_ID, -1));
            args.putBoolean(HOME_FOLDER, intent.getBooleanExtra(HOME_FOLDER, false));
            args.putString(FOLDER_NAME, intent.getStringExtra(FOLDER_NAME));
            ArrayList<String> apps = intent.getStringArrayListExtra(FOLDER_APPS);
            args.putStringArrayList(FOLDER_APPS, apps != null ? apps : new ArrayList<>());
        }
        return fragment;
    }

    private int tab() {
        return requireArguments().getInt(ARG_TAB, DrawerAppList.HIDDEN);
    }

    private boolean fromDrawer() {
        return requireArguments().getBoolean(ARG_FROM_DRAWER, false);
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        OnBackPressedCallback callback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goBack();
            }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(this, callback);
    }

    private void goBack() {
        if (single()) {
            returnChoice(null);
            return;
        }
        if (selection != null) {
            Bundle result = new Bundle();
            result.putStringArrayList(FOLDER_APPS, new ArrayList<>(selection));
            if (fromDrawer()) {
                result.putLong(FOLDER_ID, requireArguments().getLong(FOLDER_ID));
                result.putBoolean(HOME_FOLDER, requireArguments().getBoolean(HOME_FOLDER));
                requireActivity().setResult(android.app.Activity.RESULT_OK, new Intent().putExtras(result));
                requireActivity().finish();
            } else {
                getParentFragmentManager().setFragmentResult(FOLDER_APPS, result);
                getParentFragmentManager().popBackStack();
            }
            return;
        }
        if (fromDrawer()) {
            requireActivity().finish();
            return;
        }
        requireActivity().getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new DrawerTabsFragment()).commit();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_drawer_apps, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Context context = requireContext();
        prefs = PreferenceManager.getDefaultSharedPreferences(context);
        List<DrawerAppList.App> apps = installedApps();
        List<String> packages = new ArrayList<>();
        for (DrawerAppList.App app : apps) {
            packages.add(app.pkg);
        }
        model = DrawerTabsStore.load(prefs, packages);
        ArrayList<String> initial = requireArguments().getStringArrayList(FOLDER_APPS);
        if (single()) {
            list = DrawerAppList.forFolder(model, apps, Collections.singleton(requireArguments().getString(PACKAGE)));
        } else if (initial != null) {
            selection = new java.util.LinkedHashSet<>(savedInstanceState == null || !savedInstanceState.containsKey(FOLDER_APPS)
                    ? initial : savedInstanceState.getStringArrayList(FOLDER_APPS));
            if (requireArguments().getBoolean(HOME_FOLDER)) {
                list = DrawerAppList.forFolder(model, apps, selection);
            } else {
                DrawerFolders folders = DrawerFolders.load(prefs, model);
                int id = (int) requireArguments().getLong(FOLDER_ID);
                DrawerFolders.Entry entry = folders.get(id);
                int target = fromDrawer() ? (entry == null ? DrawerTabs.MAIN : entry.tab) : tab();
                list = DrawerAppList.forDrawerFolder(model, apps, selection, folders, target, id);
            }
        } else {
            list = new DrawerAppList(model, tab(), apps);
        }
        if (savedInstanceState != null) {
            list.setShowHidden(savedInstanceState.getBoolean(STATE_SHOW_HIDDEN, false));
        }

        TextView title = view.findViewById(R.id.drawer_apps_title);
        String folderName = requireArguments().getString(FOLDER_NAME, "");
        title.setText(single() ? getString(R.string.title_select_application)
                : selection != null ? (DrawerTabs.isBlank(folderName) ? getString(R.string.drawer_folder_unnamed) : folderName)
                : list.isHiddenList() ? getString(R.string.hide_apps)
                : model.nameOf(tab(), getString(R.string.drawer_tab_main), getString(R.string.drawer_tab_default)));
        view.findViewById(R.id.drawer_apps_more).setOnClickListener(this::showMenu);

        RecyclerView rows = view.findViewById(R.id.drawer_apps_list);
        rows.setLayoutManager(new LinearLayoutManager(context));
        search = view.findViewById(R.id.drawer_apps_search);
        search.applySettingsTheme();
        if (savedInstanceState != null) search.type(savedInstanceState.getString(QUERY, ""));
        adapter = new RowsAdapter();
        search.setListener(query -> {
            adapter.refresh();
            rows.scrollToPosition(0);
        });
        rows.setAdapter(adapter);
        // the accent of the settings on every row as it is attached (AccentPainter)
        AccentPainter.attach(rows);
        rows.setClipToPadding(false);
        SettingsSystemBars.subpage(this, view);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (selection != null) outState.putStringArrayList(FOLDER_APPS, new ArrayList<>(selection));
        if (search != null) outState.putString(QUERY, search.query());
        if (list != null) {
            outState.putBoolean(STATE_SHOW_HIDDEN, list.showHidden());
        }
    }

    @Override
    public void onDestroyView() {
        if (menu != null) {
            menu.dismiss();
            menu = null;
        }
        if (search != null) search.setListener(null);
        search = null;
        adapter = null;
        super.onDestroyView();
    }

    /** The apps installed in the drawer's order: one entry per icon, so a package can have several. */
    static List<AppInfo> sortedApps() {
        List<AppInfo> sorted = new ArrayList<>();
        for (AppInfo info : AllAppsList.snapshot()) {
            if (info != null && info.title != null && info.getPackageName() != null && !info.getPackageName().isEmpty()) {
                sorted.add(info);
            }
        }
        Collections.sort(sorted, LauncherModel.getAppNameComparator());
        return sorted;
    }

    /** {@link #sortedApps}, one per package: the model keeps its apps by their packages. */
    private static List<DrawerAppList.App> installedApps() {
        List<DrawerAppList.App> apps = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (AppInfo info : sortedApps()) {
            if (seen.add(info.getPackageName())) {
                apps.add(new DrawerAppList.App(info.getPackageName(), info.title.toString()));
            }
        }
        return apps;
    }

    /** The window under the three dots: "Show hidden apps" on the settings' dark surface, in the top right corner. */
    private void showMenu(View anchor) {
        if (menu != null && menu.isShowing()) {
            menu.dismiss();
            return;
        }
        Context context = anchor.getContext();
        View content = LayoutInflater.from(context).inflate(R.layout.popup_drawer_apps_menu, null);
        CheckBox check = content.findViewById(R.id.drawer_menu_check);
        check.setChecked(list.showHidden());
        AccentPainter.paint(content);
        PopupWindow popup = new PopupWindow(content, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, true);
        // The dark surface of the settings' dialogs, with their frame in the dividers' grey
        popup.setBackgroundDrawable(androidx.core.content.ContextCompat.getDrawable(context,
                R.drawable.settings_dialog_background));
        popup.setElevation(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 8,
                context.getResources().getDisplayMetrics()));
        // a tap anywhere on the row is the tap of the checkbox; the window closes and the list changes
        content.setOnClickListener(v -> {
            list.setShowHidden(!list.showHidden());
            popup.dismiss();
            adapter.refresh();
        });
        menu = popup;
        popup.showAsDropDown(anchor, 0, 0, Gravity.END);
    }

    private final class RowsAdapter extends RecyclerView.Adapter<RowsAdapter.Holder> {
        private List<DrawerAppList.App> rows = list.search(search.query());

        @SuppressWarnings("NotifyDataSetChanged")
        void refresh() {
            rows = list.search(search.query());
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_drawer_app, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            DrawerAppList.App app = rows.get(position);
            // The text of a preference's title (item_drawer_app), not the smaller one of the dialogs
            String letter = app.letter();
            boolean first = position == 0 || !letter.equals(rows.get(position - 1).letter());
            holder.letter.setVisibility(first ? View.VISIBLE : View.GONE);
            holder.letter.setText(letter);
            holder.letter.setTextColor(ThemeAccent.color(holder.itemView.getContext()));
            holder.name.setText(app.label);
            holder.check.setChecked(list.isChecked(app.pkg));
            holder.itemView.setOnClickListener(v -> {
                if (single()) {
                    holder.check.setChecked(true);
                    returnChoice(app.pkg);
                    return;
                }
                list.toggle(app.pkg);
                if (selection == null) DrawerTabsStore.save(prefs, model);
                boolean checked = list.isChecked(app.pkg);
                holder.check.setChecked(checked);
                if (!checked && !list.canAdd(app.pkg)) refresh();
            });
        }

        @Override
        public int getItemCount() {
            return rows.size();
        }

        final class Holder extends RecyclerView.ViewHolder {
            final TextView name, letter;
            final CheckBox check;

            Holder(View item) {
                super(item);
                letter = item.findViewById(R.id.drawer_app_letter);
                name = item.findViewById(R.id.drawer_app_name);
                check = item.findViewById(R.id.drawer_app_check);
            }
        }
    }
}

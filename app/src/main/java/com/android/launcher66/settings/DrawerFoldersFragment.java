package com.android.launcher66.settings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.DrawerFolders;
import com.android.launcher66.DrawerFolders.Entry;
import com.android.launcher66.DrawerTabs;
import com.android.launcher66.DrawerTabsStore;
import com.android.launcher66.HomePrefs;
import com.android.launcher66.R;

import java.util.ArrayList;
import java.util.List;

/**
 * "Folders" of the app drawer: the creator of the folders on top and below it the page of the home screen's folders
 * ({@link LayoutSettings#HOME_FOLDERS}) for those of the drawer, with their order in the list as one row more (the owner,
 * 2026-12-24; before that a category "Miscellaneous" with three rows).
 *
 * <p>"Restore defaults" is for what stands below the preview only: it never touches a created folder.
 *
 * <p>The folder editor keeps its draft across the app picker. Only OK writes the draft.
 */
public final class DrawerFoldersFragment extends LayoutSettings {
    public static final String OPEN_FOLDERS = "com.android.launcher66.OPEN_FOLDERS";

    private static final String KEEP = "keep", EDIT = "edit", TAB = "tab", NAME = "name", APPS = "apps";
    private static final String DELETE = "delete", ORDER = "order", CHOOSING_TAB = "choosing_tab";
    /** The opacity of a folder that is switched off; its row works as before. */
    private static final float OFF = 0.45f;
    /** Gated: with "Stock layout" there are no folders. */
    private SharedPreferences home;
    private DrawerTabs tabs;
    private DrawerFolders folders;
    private PreferenceCategory creator;
    private Preference orderRow;
    private AlertDialog dialog, tabDialog;
    private Bundle draft;
    private EditText name;

    public DrawerFoldersFragment() {
        setArguments(arguments(Keys.DRAWER_FOLDERS));
    }

    @Override void addAboveFolders() {
        creator = new Creator(requireContext());
        getPreferenceScreen().addPreference(creator);
    }

    @Override void addBelowFolderGrid() {
        orderRow = new Preference(requireContext());
        orderRow.setKey("drawer_folder_order");
        orderRow.setPersistent(false);
        orderRow.setTitle(R.string.drawer_folder_order);
        orderRow.setOnPreferenceClickListener(row -> {
            chooseOrder();
            return true;
        });
        getPreferenceScreen().addPreference(orderRow);
    }

    @Override void resetDrawerFolders() {
        super.resetDrawerFolders();
        setOrder(DrawerFolders.Order.ALPHABETICAL);
    }

    @Override public void onCreatePreferences(Bundle state, String rootKey) {
        super.onCreatePreferences(state, rootKey);
        home = HomePrefs.of(requireContext());
        tabs = DrawerTabsStore.load(home, null);
        folders = DrawerFolders.load(home, tabs);
        // Here, so that the list is complete for the position it opens at. Not again for a new view of the page, after the
        // app picker: nothing has changed then, and the rows would tell the adapter of the view that is gone
        showFolders();
    }

    @Override public void onViewCreated(@NonNull View view, Bundle state) {
        super.onViewCreated(view, state);
        // The rows of the creator are made anew at every change: without this all of them would fade out and in
        getListView().setItemAnimator(null);
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() {
                        if (requireActivity().getIntent().getBooleanExtra(OPEN_FOLDERS, false)) {
                            requireActivity().finish();
                            return;
                        }
                        getParentFragmentManager().beginTransaction()
                                .replace(android.R.id.content, new SettingsFragmentSecond()).commit();
                    }
                });
        getParentFragmentManager().setFragmentResultListener(DrawerAppsFragment.FOLDER_APPS,
                getViewLifecycleOwner(), (key, result) -> {
                    if (draft != null) {
                        draft.putStringArrayList(APPS, result.getStringArrayList(key));
                        edit(draft);
                    }
                });
        if (state != null) {
            draft = state.getBundle(EDIT);
            if (draft != null && state.getBoolean("editing")) {
                edit(draft);
                if (state.getBoolean(CHOOSING_TAB)) selectTab();
            } else if (state.containsKey(DELETE)) {
                Entry entry = folders.get(state.getInt(DELETE));
                if (entry != null) confirmDelete(entry);
            } else if (state.getBoolean(ORDER)) chooseOrder();
        }
    }

    private int deleting;
    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        boolean open = dialog != null && dialog.isShowing();
        if (draft != null) {
            if (name != null) draft.putString(NAME, name.getText().toString());
            out.putBundle(EDIT, draft);
            out.putBoolean("editing", open);
            out.putBoolean(CHOOSING_TAB, tabDialog != null && tabDialog.isShowing());
        } else if (open) {
            if (deleting != 0) out.putInt(DELETE, deleting);
            else out.putBoolean(ORDER, true);
        }
    }

    @Override public void onDestroyView() {
        if (tabDialog != null) tabDialog.dismiss();
        if (dialog != null) dialog.dismiss();
        tabDialog = dialog = null;
        name = null;
        super.onDestroyView();
    }

    private void save() {
        folders.save(home);
        showFolders();
    }

    private void setOrder(DrawerFolders.Order order) {
        if (folders.order != order) {
            folders.order = order;
            save();
        }
    }

    private String tabName(int id) {
        return tabs.nameOf(id, getString(R.string.drawer_tab_main), getString(R.string.drawer_tab_default));
    }

    private String label(Entry entry) {
        return entry.name.isEmpty() ? getString(R.string.drawer_folder_unnamed) : entry.name;
    }

    private void confirmDelete(Entry entry) {
        deleting = entry.id;
        dialog = SettingsDialogs.builder(requireContext())
                .setTitle(getString(R.string.delete_drawer_folder, label(entry)))
                .setPositiveButton(R.string.delete_drawer_tab_button, (d, which) -> {
                    folders.remove(entry.id);
                    save();
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void chooseOrder() {
        deleting = 0;
        dialog = SettingsDialogs.builder(requireContext()).setTitle(R.string.drawer_folder_order)
                .setSingleChoiceItems(R.array.drawer_folder_positions, folders.order.ordinal(), (d, which) -> {
                    setOrder(DrawerFolders.Order.values()[which]);
                    d.dismiss();
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void selectTab() {
        List<Integer> ids = tabs.ids();
        String[] names = new String[ids.size()];
        for (int i = 0; i < ids.size(); i++) names[i] = tabName(ids.get(i));
        tabDialog = SettingsDialogs.builder(requireContext()).setTitle(R.string.select_tab)
                .setSingleChoiceItems(names, ids.indexOf(draft.getInt(TAB)), (d, index) -> {
                    draft.putInt(TAB, ids.get(index));
                    d.dismiss();
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void startEdit(Entry entry) {
        Bundle data = new Bundle();
        if (entry != null) {
            data.putInt(EDIT, entry.id);
            data.putString(NAME, entry.name);
            data.putInt(TAB, entry.tab);
            data.putBoolean(KEEP, entry.keepInTab);
            data.putStringArrayList(APPS, new ArrayList<>(entry.packages));
        } else {
            data.putStringArrayList(APPS, new ArrayList<>());
        }
        edit(data);
    }

    private void edit(Bundle data) {
        draft = data;
        boolean add = !data.containsKey(EDIT);
        AlertDialog.Builder builder = SettingsDialogs.builder(requireContext());
        LayoutInflater inflater = LayoutInflater.from(builder.getContext());
        LinearLayout form = (LinearLayout) inflater.inflate(R.layout.dialog_drawer_tab, null);
        TextView label = form.findViewById(R.id.drawer_tab_keep_text);
        label.setText(R.string.keep_folder_apps_in_tab);
        DialogText.body(label);
        CheckBox keep = form.findViewById(R.id.drawer_tab_keep_check);
        keep.setChecked(data.getBoolean(KEEP));
        keep.setOnCheckedChangeListener((button, checked) -> data.putBoolean(KEEP, checked));
        form.findViewById(R.id.drawer_tab_keep_row).setOnClickListener(v -> keep.toggle());
        name = form.findViewById(R.id.drawer_tab_name);
        SettingsDialogs.styleField(name);
        DialogText.body(name);
        name.setHint(R.string.rename_folder_label);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(DrawerTabs.MAX_NAME)});
        name.setText(data.getString(NAME, ""));
        LinearLayout buttons = (LinearLayout) inflater.inflate(R.layout.drawer_folder_buttons, form, false);
        form.addView(buttons);
        // Keep both pairs accessible on a narrow phone or with long translations.
        buttons.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int natural = buttons.getMeasuredWidth();
        form.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> buttons.setOrientation(
                r - l - v.getPaddingLeft() - v.getPaddingRight() < natural
                        ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL));
        dialog = builder.setTitle(add ? R.string.add_drawer_folder : R.string.edit_drawer_folder)
                .setView(form).create();
        dialog.setOnCancelListener(d -> draft = null);
        buttons.findViewById(R.id.folder_cancel).setOnClickListener(v -> dialog.cancel());
        buttons.findViewById(R.id.folder_ok).setOnClickListener(v -> {
            Entry entry = add ? folders.add() : folders.get(data.getInt(EDIT));
            if (entry != null) {
                entry.rename(name.getText().toString());
                entry.tab = data.getInt(TAB, DrawerTabs.MAIN);
                entry.keepInTab = data.getBoolean(KEEP);
                entry.select(data.getStringArrayList(APPS));
                save();
            }
            draft = null;
            dialog.dismiss();
        });
        buttons.findViewById(R.id.folder_select_tab).setOnClickListener(v -> selectTab());
        buttons.findViewById(R.id.folder_select_apps).setOnClickListener(v -> {
            data.putString(NAME, name.getText().toString());
            List<String> apps = data.getStringArrayList(APPS);
            dialog.dismiss();
            getParentFragmentManager().beginTransaction()
                    .replace(android.R.id.content, DrawerAppsFragment.draft(data.getString(NAME), apps,
                            data.getInt(TAB, DrawerTabs.MAIN), data.getInt(EDIT)))
                    .addToBackStack(null).commit();
        });
        if (dialog.getWindow() != null) dialog.getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();
        AccentPainter.paint(form);
        name.requestFocus();
        name.selectAll();
    }

    // ---- the rows of the creator

    /** The folders under the names of their tabs, and their order further down. */
    private void showFolders() {
        creator.removeAll();
        for (int tab : tabs.ids()) {
            List<Entry> group = folders.inTab(tab);
            if (!group.isEmpty() && tabs.hasStrip()) creator.addPreference(new TabName(requireContext(), tab));
            for (Entry entry : group) creator.addPreference(new FolderRow(requireContext(), entry));
        }
        if (creator.getPreferenceCount() == 0) creator.addPreference(new FolderRow(requireContext(), null));
        orderRow.setSummary(getResources().getStringArray(R.array.drawer_folder_positions)[folders.order.ordinal()]);
    }

    /** "Folders creator" with the button that adds one. */
    private final class Creator extends PreferenceCategory {
        Creator(Context context) {
            super(context);
            setLayoutResource(R.layout.item_drawer_tabs_header);
        }

        @Override public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            ((TextView) holder.findViewById(R.id.drawer_tabs_header_title)).setText(R.string.folders_creator);
            View add = holder.findViewById(R.id.drawer_tabs_add);
            // A category is never enabled for androidx.preference, and it switches its views off with it
            add.setEnabled(true);
            add.setContentDescription(getString(R.string.add_drawer_folder));
            add.setOnClickListener(button -> startEdit(null));
        }
    }

    /** The name of a tab over its folders. */
    private final class TabName extends Preference {
        private final int tab;

        TabName(Context context, int tab) {
            super(context);
            this.tab = tab;
            setSelectable(false);
            setLayoutResource(R.layout.item_drawer_tabs_header);
        }

        @Override public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            TextView title = (TextView) holder.findViewById(R.id.drawer_tabs_header_title);
            title.setTextColor(getContext().getColor(R.color.white));
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setText(getString(R.string.drawer_folder_tab, tabName(tab)));
            holder.findViewById(R.id.drawer_tabs_add).setVisibility(View.GONE);
        }
    }

    /** One folder, or a sample of one while there is none. */
    private final class FolderRow extends Preference {
        private final Entry entry;

        FolderRow(Context context, Entry entry) {
            super(context);
            this.entry = entry;
            setSelectable(false);
            setLayoutResource(R.layout.item_drawer_tab);
        }

        @Override public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            View v = holder.itemView;
            View area = v.findViewById(R.id.tab_handle);
            area.setBackground(null);
            v.findViewById(R.id.tab_handle_icon).setVisibility(View.GONE);
            CheckBox check = v.findViewById(R.id.folder_enabled);
            check.setVisibility(View.VISIBLE);
            TextView title = v.findViewById(R.id.tab_name);
            title.setText(entry == null ? getString(R.string.drawer_folder) : label(entry));
            title.setSelected(true);
            check.setContentDescription(title.getText());
            check.setChecked(entry != null && entry.enabled);
            View delete = v.findViewById(R.id.tab_delete), edit = v.findViewById(R.id.tab_edit);
            edit.setContentDescription(getString(R.string.edit_drawer_folder));
            for (View target : new View[]{v, area, check, delete, edit}) target.setEnabled(entry != null);
            check.setOnClickListener(entry == null ? null : button -> {
                entry.enabled = check.isChecked();
                dim(v);
                folders.save(home);
            });
            area.setOnClickListener(entry == null ? null : button -> check.performClick());
            delete.setOnClickListener(entry == null ? null : button -> confirmDelete(entry));
            edit.setOnClickListener(entry == null ? null : button -> startEdit(entry));
        }

        void dim(View row) {
            ViewGroup views = (ViewGroup) row;
            float alpha = entry != null && entry.enabled ? 1f : OFF;
            for (int i = 0; i < views.getChildCount(); i++) views.getChildAt(i).setAlpha(alpha);
        }
    }

    /** The settings' rows, and a folder that is off as the creator shows it: its buttons still work. */
    @SuppressLint("RestrictedApi")
    @Override protected RecyclerView.Adapter<?> onCreateAdapter(@NonNull PreferenceScreen screen) {
        return new DimmingPreferenceAdapter(screen) {
            @Override public void onBindViewHolder(@NonNull PreferenceViewHolder holder, int position) {
                super.onBindViewHolder(holder, position);
                if (getItem(position) instanceof FolderRow row) row.dim(holder.itemView);
            }
        };
    }
}

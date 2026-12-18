package com.android.launcher66.settings;

import android.content.SharedPreferences;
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
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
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

/** A folder editor keeps its draft across the app picker. Only OK writes the draft. */
public final class DrawerFoldersFragment extends Fragment {
    public static final String OPEN_FOLDERS = "com.android.launcher66.OPEN_FOLDERS";

    private static final String KEEP = "keep", EDIT = "edit", TAB = "tab", NAME = "name", APPS = "apps";
    private static final String DELETE = "delete", ORDER = "order", CHOOSING_TAB = "choosing_tab";
    private SharedPreferences prefs;
    private DrawerTabs tabs;
    private DrawerFolders folders;
    private Rows rows;
    private AlertDialog dialog, tabDialog;
    private Bundle draft;
    private EditText name;
    private final ActivityResultLauncher<String[]> permission = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), result -> showBackground());

    public DrawerFoldersFragment() {
        super(R.layout.fragment_drawer_tabs);
    }

    @Override public void onViewCreated(@NonNull View view, Bundle state) {
        ((TextView) view.findViewById(R.id.drawer_settings_title)).setText(R.string.drawer_folders);
        prefs = HomePrefs.of(requireContext());
        tabs = DrawerTabsStore.load(prefs, null);
        folders = DrawerFolders.load(prefs, tabs);
        RecyclerView list = view.findViewById(R.id.drawer_tabs_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        rows = new Rows();
        list.setAdapter(rows);
        SettingsScroll.restoreList(list, R.string.drawer_folders);
        AccentPainter.attach(list);
        list.setClipToPadding(false);
        SettingsSystemBars.subpage(this, view);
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
        view.post(() -> {
            if (getView() == view) ColorPickerTargets.rebind(getParentFragmentManager(), prefs,
                    requireContext().getApplicationContext());
        });
    }

    @Override public void onPause() {
        // The app picker replaces the list, while the background permission can resize it in place.
        if (draft != null || !isRemoving()) {
            SettingsScroll.keepList(requireView().findViewById(R.id.drawer_tabs_list), R.string.drawer_folders);
        }
        super.onPause();
    }

    @Override public void onResume() {
        super.onResume();
        SettingsScroll.restoreList(requireView().findViewById(R.id.drawer_tabs_list), R.string.drawer_folders);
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
        rows = null;
        name = null;
        super.onDestroyView();
    }

    private void save() {
        folders.save(prefs);
        rows.rebuild();
    }

    private void showBackground() {
        BackgroundSelectorDialog.showWithLoadedBackground(getParentFragmentManager(), requireContext(),
                Keys.DRAWER_FOLDERS, "bg_custom");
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
                    folders.order = DrawerFolders.Order.values()[which];
                    save();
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

    private static final int HEADER = 0, GROUP = 1, FOLDER = 2, MISC = 3, BACKGROUND = 4, GRID = 5, POSITION = 6;
    private static final class Row extends RecyclerView.ViewHolder {
        Row(View v) { super(v); }
    }

    private final class Rows extends RecyclerView.Adapter<Row> {
        private final List<Integer> types = new ArrayList<>();
        private final List<Integer> ids = new ArrayList<>();

        Rows() { rebuild(); }

        private void add(int type, int id) {
            types.add(type);
            ids.add(id);
        }

        @SuppressWarnings("NotifyDataSetChanged")
        void rebuild() {
            types.clear();
            ids.clear();
            add(HEADER, 0);
            for (int tab : tabs.ids()) {
                List<Entry> group = folders.inTab(tab);
                if (!group.isEmpty() && tabs.hasStrip()) add(GROUP, tab);
                for (Entry entry : group) add(FOLDER, entry.id);
            }
            if (types.size() == 1) add(FOLDER, 0);
            for (int type = MISC; type <= POSITION; type++) add(type, 0);
            notifyDataSetChanged();
        }

        @Override public int getItemCount() { return types.size(); }
        @Override public int getItemViewType(int pos) { return types.get(pos); }

        @NonNull @Override public Row onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            int layout = type <= GROUP || type == MISC ? R.layout.item_drawer_tabs_header
                    : type == FOLDER ? R.layout.item_drawer_tab : type == GRID
                    ? R.layout.item_drawer_tabs_switch : R.layout.item_drawer_tabs_setting;
            return new Row(LayoutInflater.from(parent.getContext()).inflate(layout, parent, false));
        }

        @Override public void onBindViewHolder(@NonNull Row holder, int pos) {
            View v = holder.itemView;
            int type = types.get(pos), id = ids.get(pos);
            if (type <= GROUP || type == MISC) {
                TextView title = v.findViewById(R.id.drawer_tabs_header_title);
                if (type == GROUP) {
                    title.setTextColor(v.getContext().getColor(R.color.white));
                    title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                }
                title.setText(type == GROUP ? getString(R.string.drawer_folder_tab, tabName(id))
                        : getString(type == HEADER ? R.string.folders_creator : R.string.misc_category));
                View add = v.findViewById(R.id.drawer_tabs_add);
                add.setVisibility(type == HEADER ? View.VISIBLE : View.GONE);
                add.setContentDescription(getString(R.string.add_drawer_folder));
                add.setOnClickListener(button -> startEdit(null));
            } else if (type == FOLDER) {
                bindFolder(v, folders.get(id));
            } else {
                TextView title = v.findViewById(R.id.setting_title);
                TextView summary = v.findViewById(R.id.setting_summary);
                if (type == BACKGROUND) {
                    title.setText(R.string.folders_background_preference);
                    summary.setVisibility(View.GONE);
                    v.setOnClickListener(button -> {
                        List<String> missing = SettingsFragmentSecond.getMissingReadWallpaperPermissions(requireContext());
                        if (missing.isEmpty()) showBackground();
                        else permission.launch(missing.toArray(new String[0]));
                    });
                } else if (type == GRID) {
                    boolean follow = prefs.getBoolean(Keys.DRAWER_FOLDER_GRID, false);
                    title.setText(R.string.drawer_folder_grid);
                    summary.setText(follow ? R.string.drawer_folder_grid_on : R.string.folder_follow_grid_off);
                    ((SwitchCompat) v.findViewById(R.id.setting_switch)).setChecked(follow);
                    v.setOnClickListener(button -> {
                        prefs.edit().putBoolean(Keys.DRAWER_FOLDER_GRID, !follow).apply();
                        rebuild();
                    });
                } else {
                    title.setText(R.string.drawer_folder_order);
                    summary.setText(getResources().getStringArray(R.array.drawer_folder_positions)[folders.order.ordinal()]);
                    v.setOnClickListener(button -> chooseOrder());
                }
            }
        }

        private void bindFolder(View v, Entry entry) {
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
            v.setAlpha(check.isChecked() ? 1f : 0.45f);
            View delete = v.findViewById(R.id.tab_delete), edit = v.findViewById(R.id.tab_edit);
            edit.setContentDescription(getString(R.string.edit_drawer_folder));
            for (View target : new View[]{v, area, check, delete, edit}) target.setEnabled(entry != null);
            check.setOnClickListener(entry == null ? null : button -> {
                entry.enabled = check.isChecked();
                v.setAlpha(entry.enabled ? 1f : 0.45f);
                folders.save(prefs);
            });
            area.setOnClickListener(entry == null ? null : button -> check.performClick());
            delete.setOnClickListener(entry == null ? null : button -> confirmDelete(entry));
            edit.setOnClickListener(entry == null ? null : button -> startEdit(entry));
        }
    }
}

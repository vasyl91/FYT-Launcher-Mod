package com.android.launcher66.settings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.BarOrder;
import com.android.launcher66.BarOrderLayout;
import com.android.launcher66.BarShares;
import com.android.launcher66.LauncherApplication;
import com.android.launcher66.R;
import com.android.launcher66.WidgetBarLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * "Order of the bar's elements" in "Bars", as a screen of its own (it was BarOrderDialog): the horizontal bar's
 * elements, each with a drag handle, its name and a check box on a tile; the top of the list is the left of the bar,
 * the bottom its right.
 *
 * <p>Two lists. The upper one holds the elements that are on (their check box is checked): they are dragged by the
 * handle at once, or by the row after a long press. The lower one, pinned above the buttons, holds the elements that
 * are off (the "hide ..." option of the element is true): they never leave the screen, they are grey (the handle and
 * the name), they cannot be dragged. The check box stores its option at once ({@link #toggle}) and the element goes to
 * the other list, back to the place it had in the upper one when it was on in this visit, else to the place of the
 * order stored.
 *
 * <p>Under the lists, above the buttons, the bar is drawn to scale ({@link BarWidthsView}): a rectangle for every element
 * that is on, in the order of the upper list, each in the colour of its row's marker; the bar follows the list at once.
 * The slider at the right edge of a rectangle (the last one has none) is the border between its element and the next
 * one: it changes both widths, neither below its minimum (85% of its default for the drawer, the date and the weather,
 * 70% for the apps and the music, {@link BarWidthsView#minOfDefault}); the change is stored when the finger is lifted,
 * under the element's width key of this orientation ({@link BarShares#widthKey}) and the widths are given back as they were stored. An element
 * turned off gives its width to its neighbours in the bar ({@link #giveWidthToNeighbours}), in this orientation and,
 * since its "hide ..." option is the same in both (the date's excepted), in the other one as well; one turned on again
 * comes back with the width it had, the last elements narrowed if the bar has no room for it (BarShares.fit, which the
 * bar itself keeps as well).
 *
 * <p>The rule (the owner, 2026-11-20): <b>one list, the one of the orientation the screen is in now.</b> A turn of
 * the screen shows the new orientation's lists. On a FYT unit the settings stay through the turn (configChanges) and
 * {@link #onConfigurationChanged} loads the lists again; on a phone or a tablet the activity is created again and
 * so is this screen.
 *
 * <p>There is no OK: the order of the upper list is stored whenever the screen is left, by Back, by Home, by a turn
 * of the screen ({@link #onPause}, {@link #onConfigurationChanged}), for the orientation the lists were loaded for
 * ({@link #saveOrder}; BarOrder.merge: an element that is off keeps its place). "Default" asks first
 * ({@link #confirmDefaults}); on a yes it puts the order, the widths and the "hide ..." options back to the defaults
 * ({@link #resetToDefaults}); an element it turns on again there is turned on in the other orientation too, whose widths
 * then go back to the defaults as well. Back goes to "Bars". The bar is built again when the settings are
 * left (Helpers.setBarSettingsChanged).
 */
public class BarOrderFragment extends Fragment {

    private SharedPreferences prefs;
    private final Helpers helpers = new Helpers();
    /** The elements that are on, in the order of the bar. */
    private Adapter active;
    /** The elements that are off, under the upper list. */
    private Adapter disabled;
    private View disabledList;
    private View divider;
    /** The bar to scale under the lists. */
    private BarWidthsView bar;
    /** The orientation the lists were loaded for: the one their order is stored for. */
    private boolean loadedPortrait;
    /** All the elements in the stored order of this orientation: the places elements come back to. */
    private List<BarOrder.Element> fullOrder = new ArrayList<>();
    /** The place an element had in the upper list when it was turned off in this visit. */
    private final Map<BarOrder.Element, Integer> memory = new HashMap<>();
    /** The "Default" question while it is on the screen. */
    private AlertDialog confirmDialog;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        OnBackPressedCallback callback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                close();
            }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(this, callback);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_bar_order, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Context context = requireContext();
        prefs = PreferenceManager.getDefaultSharedPreferences(context);

        DialogText.body(view.findViewById(R.id.bar_order_hint));

        RecyclerView list = view.findViewById(R.id.bar_order_list);
        list.setLayoutManager(new LinearLayoutManager(context));
        bar = view.findViewById(R.id.bar_order_widths);
        bar.setOnWidthChanged(this::widthChanged);
        active = new Adapter(true, this::toggle);
        // the bar follows every change of the upper list: a move, an element turned on or off, "Default"
        active.onChanged = this::refreshBar;
        list.setAdapter(active);
        ItemTouchHelper touch = new ItemTouchHelper(new Moves(active));
        touch.attachToRecyclerView(list);
        active.dragger = touch;
        // the accent of the settings on every row of the upper list as it is attached (AccentPainter); the grey
        // rows of the lower list keep their own colours
        AccentPainter.attach(list);

        RecyclerView off = view.findViewById(R.id.bar_order_disabled_list);
        off.setLayoutManager(new LinearLayoutManager(context));
        disabled = new Adapter(false, this::toggle);
        off.setAdapter(disabled);
        disabledList = off;
        divider = view.findViewById(R.id.bar_order_divider);

        loadLists();

        // "Default" asks first; on a yes everything of this orientation goes back to the defaults
        view.findViewById(R.id.bar_order_default)
                .setOnClickListener(v -> confirmDefaults());

        if (!LauncherApplication.isFytDevice()) {
            SettingsSystemBars.pad(view);
        }
    }

    @Override
    public void onDestroyView() {
        if (confirmDialog != null) {
            confirmDialog.dismiss();
            confirmDialog = null;
        }
        super.onDestroyView();
    }

    /** The screen turned (a FYT unit keeps the screen): the new orientation's lists, moves not confirmed dropped. */
    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (active != null && isAdded()) {
            saveOrder();   // for the orientation the lists were loaded for, before they are loaded for the new one
            loadLists();
        }
    }

    /** Back, Home, a turn of the screen that makes this screen again: the order is stored as OK did. */
    @Override
    public void onPause() {
        saveOrder();
        super.onPause();
    }

    /** Back to "Bars"; the screen keeps the place it was left at (SettingsScrollMemory). */
    private void close() {
        requireActivity().getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new SettingsFragmentSecond()).commit();
    }

    private boolean portrait() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;
    }

    // ------------------------------------------------------------------ used by SettingsFragmentSecond

    /** The row's summary: the names of the elements seen on the bar, in their order (not a hidden drawer button). */
    static String summary(Context context, SharedPreferences prefs) {
        boolean portrait = context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_PORTRAIT;
        List<String> names = new ArrayList<>();
        for (BarOrder.Element e : BarOrderLayout.seen(prefs, portrait)) {
            names.add(context.getString(nameOf(e)));
        }
        return String.join(" · ", names);
    }

    static int nameOf(BarOrder.Element element) {
        switch (element) {
            case DRAWER: return R.string.bar_element_drawer;
            case APPS: return R.string.bar_element_apps;
            case MUSIC: return R.string.bar_element_music;
            case DATE: return R.string.bar_element_date;
            default: return R.string.bar_element_weather;
        }
    }

    // ------------------------------------------------------------------ the elements and their options

    /** The colour of an element: its marker on the row and its rectangle in the bar. */
    static int colorOf(BarOrder.Element element) {
        switch (element) {
            case DRAWER: return 0xFF8E24AA;
            case APPS: return 0xFF00897B;
            case MUSIC: return 0xFFF4511E;
            case DATE: return 0xFF558B2F;
            default: return 0xFFB8860B;   // the weather
        }
    }

    /** The stored width of an element in this orientation; the default where nothing (usable) is stored. */
    private float storedWidth(BarOrder.Element element, boolean portrait) {
        return WidgetBarLayout.storedWidth(prefs, element, portrait);
    }

    private void storeWidth(BarOrder.Element element, float width) {
        storeWidth(element, width, portrait());
    }

    private void storeWidth(BarOrder.Element element, float width, boolean portrait) {
        prefs.edit().putFloat(BarShares.widthKey(element, portrait), width).apply();
        helpers.setBarSettingsChanged(true);
    }

    /** The stored widths of every element in one orientation, indexed by {@code Element.ordinal()}. */
    private float[] storedWidths(boolean portrait) {
        BarOrder.Element[] all = BarOrder.Element.values();
        float[] widths = new float[all.length];
        for (BarOrder.Element e : all) {
            widths[e.ordinal()] = storedWidth(e, portrait);
        }
        return widths;
    }

    /** Stores the widths of one orientation that differ from what is stored. */
    private void storeChangedWidths(float[] widths, boolean portrait) {
        float[] before = storedWidths(portrait);
        for (BarOrder.Element e : BarOrder.Element.values()) {
            if (widths[e.ordinal()] != before[e.ordinal()]) {
                storeWidth(e, widths[e.ordinal()], portrait);
            }
        }
    }

    /**
     * An element is turned off: its width goes to its neighbours in the bar, half to each (all to the only one there
     * is), so that the rest of the bar does not move and no empty stretch grows (BarShares.withoutElement). Their new
     * widths are stored. Its "hide ..." option is the same in both orientations (the date's excepted), so it leaves
     * the other orientation's bar as well, and its neighbours there get its width there; else that bar kept the room
     * of an element it no longer shows (round 32's review).
     */
    private void giveWidthToNeighbours(BarOrder.Element element) {
        if (active.indexOf(element) < 0) {
            return;
        }
        boolean portrait = portrait();
        storeChangedWidths(BarShares.withoutElement(active.items(), element, storedWidths(portrait)), portrait);
        if (BarOrderLayout.hideKey(element, portrait).equals(BarOrderLayout.hideKey(element, !portrait))) {
            // Before the option is stored: the element is still among those the other bar shows; a hidden drawer button
            // is no neighbour (BarOrder.seen)
            List<BarOrder.Element> other = BarOrderLayout.seen(prefs, !portrait);
            storeChangedWidths(BarShares.withoutElement(other, element, storedWidths(!portrait)), !portrait);
        }
    }

    /** A slider of the bar was let go: the width of each element it changed is stored. */
    private void widthChanged(BarOrder.Element element, float width) {
        storeWidth(element, width);
    }

    /**
     * The bar from the upper list, in its order, with the widths stored. Where the elements together are wider than
     * the bar (an element turned on again after the others had grown) the last ones are narrowed, none below its
     * minimum, and their new widths are stored.
     */
    private void refreshBar() {
        if (bar == null || active == null || !isAdded()) {
            return;
        }
        boolean portrait = portrait();
        List<BarOrder.Element> shown = active.items();
        float[] stored = storedWidths(portrait);
        boolean[] hidden = new boolean[stored.length];
        for (BarOrder.Element e : BarOrder.Element.values()) {
            hidden[e.ordinal()] = !shown.contains(e);
        }
        // The same narrowing as the bar's own (BarShares.fit), stored so that the sliders start from it
        float[] fitted = BarShares.fit(shown, stored, hidden, portrait);
        List<BarWidthsView.Segment> segments = new ArrayList<>();
        for (BarOrder.Element e : shown) {
            float width = fitted[e.ordinal()];
            if (width != stored[e.ordinal()]) {
                storeWidth(e, width, portrait);
            }
            segments.add(new BarWidthsView.Segment(e, colorOf(e), getString(nameOf(e)), width,
                    BarShares.minimum(e, portrait)));
        }
        bar.setSegments(segments);
    }

    /** Both lists from what is stored, for the orientation the screen is in. */
    private void loadLists() {
        boolean portrait = portrait();
        loadedPortrait = portrait;
        fullOrder = new ArrayList<>(BarOrderLayout.order(prefs, portrait));
        List<BarOrder.Element> shown = BarOrderLayout.shown(prefs, portrait);
        List<BarOrder.Element> off = new ArrayList<>();
        List<BarOrder.Element> on = new ArrayList<>();
        for (BarOrder.Element e : fullOrder) {
            if (isOff(e, portrait)) {
                off.add(e);
            } else if (shown.contains(e)) {
                on.add(e);
            }
        }
        memory.clear();
        active.reload(on);
        disabled.reload(off);
        updateDisabledVisibility();
    }

    private void updateDisabledVisibility() {
        int visibility = disabled.getItemCount() > 0 ? View.VISIBLE : View.GONE;
        disabledList.setVisibility(visibility);
        divider.setVisibility(visibility);
    }

    /** Whether an element is off: its "hide" option as stored, else as it is by default (the date in portrait). */
    private boolean isOff(BarOrder.Element element, boolean portrait) {
        return prefs.getBoolean(BarOrderLayout.hideKey(element, portrait),
                BarShares.hiddenByDefault(element, portrait));
    }

    /** The check box of an element was changed: its option is stored and it goes to the other list. */
    private void toggle(BarOrder.Element element, boolean on) {
        String hideKey = BarOrderLayout.hideKey(element, portrait());
        if (on) {
            prefs.edit().putBoolean(hideKey, false).apply();
            disabled.remove(element);
            active.insert(placeInActive(element), element);
        } else {
            int index = active.indexOf(element);
            if (index >= 0) {
                memory.put(element, index);
            }
            // before the option is stored: the neighbours' widths are worked out while the element is still on
            giveWidthToNeighbours(element);
            prefs.edit().putBoolean(hideKey, true).apply();
            active.remove(element);
            disabled.insert(placeInDisabled(element), element);
        }
        updateDisabledVisibility();
        helpers.setBarSettingsChanged(true);
        turnOffEmptyBar();
    }

    /** Where an element that was turned on goes: where it was in this visit, else by the order stored. */
    private int placeInActive(BarOrder.Element element) {
        int size = active.getItemCount();
        Integer before = memory.remove(element);
        if (before != null) {
            return Math.min(before, size);
        }
        int rank = fullOrder.indexOf(element);
        for (int i = 0; i < size; i++) {
            if (fullOrder.indexOf(active.at(i)) > rank) {
                return i;
            }
        }
        return size;
    }

    /** The lower list keeps the order stored. */
    private int placeInDisabled(BarOrder.Element element) {
        int size = disabled.getItemCount();
        int rank = fullOrder.indexOf(element);
        for (int i = 0; i < size; i++) {
            if (fullOrder.indexOf(disabled.at(i)) > rank) {
                return i;
            }
        }
        return size;
    }

    /**
     * A bar with every part hidden (its drawer button too) is no bar: "Display horizontal bar" is turned off and a
     * toast says so (BarShares.empty).
     */
    private void turnOffEmptyBar() {
        if (!prefs.getBoolean(Keys.DISPLAY_HORIZONTAL_BAR, true)) {
            return;
        }
        boolean portrait = portrait();
        boolean empty = BarShares.empty(
                isOff(BarOrder.Element.DRAWER, portrait),
                isOff(BarOrder.Element.APPS, portrait),
                isOff(BarOrder.Element.MUSIC, portrait),
                isOff(BarOrder.Element.DATE, portrait),
                isOff(BarOrder.Element.WEATHER, portrait));
        if (!empty) {
            return;
        }
        prefs.edit().putBoolean(Keys.DISPLAY_HORIZONTAL_BAR, false).apply();
        Toast.makeText(requireContext().getApplicationContext(), R.string.horizontal_bar_turned_off,
                Toast.LENGTH_LONG).show();
    }

    // ------------------------------------------------------------------ storing

    /** "Default" was pressed: nothing changes until the user says yes. */
    private void confirmDefaults() {
        if (confirmDialog != null && confirmDialog.isShowing()) {
            return;
        }
        // Through SettingsDialogs like every dialog of the settings (D-78): a plain builder gave the system's light
        // dialog, whose white text was not to be seen on the 7862 (the owner, 2026-12-03)
        confirmDialog = SettingsDialogs.builder(requireContext())
                .setTitle(R.string.bar_order_reset_title)
                .setMessage(R.string.bar_order_reset_message)
                .setPositiveButton(R.string.bar_order_reset_confirm, (dialog, which) -> resetToDefaults())
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        confirmDialog.show();
    }

    /**
     * The order, the widths and the "hide ..." options go back to the defaults: their keys are removed (nothing
     * stored is the default: the date is off in portrait, every element is on otherwise) and both lists and the bar
     * are loaded again from the preferences. The "hide ..." options are the same in both orientations, the date's
     * excepted: an element they turn on again comes back in the other orientation too, whose bar had given its width
     * to the neighbours, so the other orientation's widths go back to the defaults as well (else they added up to more
     * than the bar, round 32's review). The other orientation's order and widths stay where no element comes back.
     */
    private void resetToDefaults() {
        if (active == null || prefs == null || !isAdded()) {
            return;
        }
        boolean portrait = portrait();
        boolean sharedComesBack = false;
        for (BarOrder.Element e : BarOrder.Element.values()) {
            String key = BarOrderLayout.hideKey(e, portrait);
            if (key.equals(BarOrderLayout.hideKey(e, !portrait)) && prefs.getBoolean(key, false)) {
                sharedComesBack = true;
            }
        }
        SharedPreferences.Editor edit = prefs.edit();
        edit.remove(BarOrderLayout.key(portrait));
        for (BarOrder.Element e : BarOrder.Element.values()) {
            edit.remove(BarShares.widthKey(e, portrait));
            edit.remove(BarOrderLayout.hideKey(e, portrait));
            if (sharedComesBack) {
                edit.remove(BarShares.widthKey(e, !portrait));
            }
        }
        edit.apply();
        helpers.setBarSettingsChanged(true);
        loadLists();
    }

    /** The order of the upper list is stored for the orientation the lists were loaded for. */
    private void saveOrder() {
        if (active == null || prefs == null) {
            return;
        }
        save(loadedPortrait, active.items());
    }

    /**
     * Stores the order of this orientation; nothing stored where it is the default order, and nothing at all (the bar
     * is not built again) where it is the order stored already.
     */
    private void save(boolean portrait, List<BarOrder.Element> shown) {
        List<BarOrder.Element> order = BarOrder.merge(BarOrderLayout.order(prefs, portrait), shown);
        if (order.equals(BarOrderLayout.order(prefs, portrait))) {
            return;
        }
        SharedPreferences.Editor edit = prefs.edit();
        if (order.equals(BarOrder.DEFAULT)) {
            edit.remove(BarOrderLayout.key(portrait));
        } else {
            edit.putString(BarOrderLayout.key(portrait), BarOrder.format(order));
        }
        edit.apply();
        helpers.setBarSettingsChanged(true);
    }

    // ------------------------------------------------------------------ the lists

    /**
     * One of the two lists: the elements that are on (rows with the handle, dragged) or the ones that are off (grey
     * rows, not dragged). {@link #move} is what a drag does.
     */
    static final class Adapter extends RecyclerView.Adapter<Adapter.Holder> {

        /** The check box of an element was changed to {@code on}. */
        interface OnToggle {
            void toggled(BarOrder.Element element, boolean on);
        }

        private final List<BarOrder.Element> items = new ArrayList<>();
        private final boolean on;
        private final OnToggle onToggle;
        ItemTouchHelper dragger;
        /** Called after every change of the list (the bar under the lists follows the upper one). */
        Runnable onChanged;

        Adapter(boolean on, OnToggle onToggle) {
            this.on = on;
            this.onToggle = onToggle;
        }

        List<BarOrder.Element> items() {
            return new ArrayList<>(items);
        }

        BarOrder.Element at(int position) {
            return items.get(position);
        }

        int indexOf(BarOrder.Element element) {
            return items.indexOf(element);
        }

        @SuppressLint("NotifyDataSetChanged")
        void setItems(List<BarOrder.Element> order) {
            items.clear();
            items.addAll(order);
            notifyDataSetChanged();
            changed();
        }

        private void changed() {
            if (onChanged != null) {
                onChanged.run();
            }
        }

        /** A new list from what is stored (a turn of the screen, "Default"): no move is kept. */
        void reload(List<BarOrder.Element> order) {
            setItems(order);
        }

        void insert(int position, BarOrder.Element element) {
            items.add(position, element);
            notifyItemInserted(position);
            changed();
        }

        void remove(BarOrder.Element element) {
            int position = items.indexOf(element);
            if (position >= 0) {
                items.remove(position);
                notifyItemRemoved(position);
                changed();
            }
        }

        void move(int from, int to) {
            if (from < to) {
                for (int i = from; i < to; i++) {
                    Collections.swap(items, i, i + 1);
                }
            } else {
                for (int i = from; i > to; i--) {
                    Collections.swap(items, i, i - 1);
                }
            }
            notifyItemMoved(from, to);
            changed();
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_bar_order, parent, false));
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            BarOrder.Element element = items.get(position);
            holder.name.setText(nameOf(element));
            DialogText.body(holder.name);
            // the marker: the colour of the element's rectangle in the bar, grey while the element is off
            GradientDrawable marker = new GradientDrawable();
            marker.setCornerRadius(3 * holder.itemView.getResources().getDisplayMetrics().density);
            marker.setColor(on ? colorOf(element)
                    : ContextCompat.getColor(holder.itemView.getContext(), R.color.gray_medium));
            holder.color.setBackground(marker);
            holder.check.setOnCheckedChangeListener(null);
            holder.check.setChecked(on);
            holder.check.setContentDescription(holder.name.getText());
            holder.check.setOnCheckedChangeListener((button, checked) -> {
                int now = holder.getBindingAdapterPosition();
                if (now != RecyclerView.NO_POSITION) {
                    BarOrder.Element changed = items.get(now);
                    // after the check box has finished its own work
                    button.post(() -> onToggle.toggled(changed, checked));
                }
            });
            // The box alone was hard to hit (the owner, 2026-12-03): a tap around it clicks it
            holder.checkArea.setOnClickListener(v -> holder.check.performClick());
            if (on) {
                holder.handle.setOnTouchListener((v, event) -> {
                    if (event.getActionMasked() == MotionEvent.ACTION_DOWN && dragger != null) {
                        dragger.startDrag(holder);
                    }
                    return false;
                });
            } else {
                holder.handle.setOnTouchListener(null);
                int grey = ContextCompat.getColor(holder.itemView.getContext(), R.color.gray_medium);
                holder.name.setTextColor(grey);
                if (holder.handle instanceof ImageView) {
                    ((ImageView) holder.handle).setColorFilter(grey, PorterDuff.Mode.SRC_IN);
                } else {
                    holder.handle.setAlpha(0.38f);
                }
            }
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static final class Holder extends RecyclerView.ViewHolder {
            final View handle;
            final View color;
            final TextView name;
            final CheckBox check;
            /** The area of a finger's tap around the box. */
            final View checkArea;

            Holder(View item) {
                super(item);
                handle = item.findViewById(R.id.bar_order_handle);
                color = item.findViewById(R.id.bar_order_color);
                name = item.findViewById(R.id.bar_order_name);
                check = item.findViewById(R.id.bar_order_check);
                checkArea = item.findViewById(R.id.bar_order_check_area);
            }
        }
    }

    /**
     * Up and down only, by the handle at once or by the row after a long press; nothing is swiped away. Only the
     * upper list has it: the elements that are off are not moved.
     */
    private static final class Moves extends ItemTouchHelper.SimpleCallback {
        private final Adapter adapter;

        Moves(Adapter adapter) {
            super(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0);
            this.adapter = adapter;
        }

        @Override
        public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder from,
                              @NonNull RecyclerView.ViewHolder to) {
            adapter.move(from.getBindingAdapterPosition(), to.getBindingAdapterPosition());
            return true;
        }

        @Override
        public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
        }

        @Override
        public void onSelectedChanged(@Nullable RecyclerView.ViewHolder holder, int actionState) {
            super.onSelectedChanged(holder, actionState);
            if (holder != null && actionState == ItemTouchHelper.ACTION_STATE_DRAG) {
                holder.itemView.setAlpha(0.8f);
            }
        }

        @Override
        public void clearView(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder holder) {
            super.clearView(recyclerView, holder);
            holder.itemView.setAlpha(1f);
        }
    }
}

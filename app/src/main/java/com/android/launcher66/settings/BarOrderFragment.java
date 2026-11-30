package com.android.launcher66.settings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.PorterDuff;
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
import com.android.launcher66.WidgetBarPlan;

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
 * order stored. An element the settings or the orientation leave for other reasons (the widget bar is off, the date in
 * portrait) is in neither list.
 *
 * <p>The rule (the owner, 2026-11-20): <b>one list, the one of the orientation the screen is in now.</b> A turn of
 * the screen shows the new orientation's lists; moves not yet confirmed with OK are dropped (the check boxes were
 * stored when they were changed). On a FYT unit the settings stay through the turn (configChanges) and
 * {@link #onConfigurationChanged} loads the lists again; on a phone or a tablet the activity is created again and
 * so is this screen.
 *
 * <p>"OK" stores the order of the orientation the screen is shown in (BarOrder.merge: an element that is off keeps
 * its place) and goes back to "Bars"; "Default" puts the old order back in the upper list without leaving (it is
 * stored with OK); "Cancel" and Back go back to "Bars" and store no order. The bar is built again when the settings
 * are left (Helpers.setBarSettingsChanged).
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
    /** All the elements in the stored order of this orientation: the places elements come back to. */
    private List<BarOrder.Element> fullOrder = new ArrayList<>();
    /** The place an element had in the upper list when it was turned off in this visit. */
    private final Map<BarOrder.Element, Integer> memory = new HashMap<>();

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
        active = new Adapter(true, this::toggle);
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

        // "Default" sets the upper list back without leaving; OK stores it
        view.findViewById(R.id.bar_order_default)
                .setOnClickListener(v -> active.setItems(defaultShown(), true));
        view.findViewById(R.id.bar_order_cancel).setOnClickListener(v -> close());
        view.findViewById(R.id.bar_order_ok).setOnClickListener(v -> {
            save(portrait(), active.items(), active.reset);
            close();
        });

        if (!LauncherApplication.isFytDevice()) {
            SettingsSystemBars.pad(view);
        }
    }

    /** The screen turned (a FYT unit keeps the screen): the new orientation's lists, moves not confirmed dropped. */
    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (active != null && isAdded()) {
            loadLists();
        }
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

    /** The row's summary: the names of the elements shown, in their order. */
    static String summary(Context context, SharedPreferences prefs) {
        boolean portrait = context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_PORTRAIT;
        List<String> names = new ArrayList<>();
        for (BarOrder.Element e : BarOrderLayout.shown(prefs, portrait)) {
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

    /** The "hide ..." option of an element: true when the element is off (the rows of "Bars"). */
    private static String hideKey(BarOrder.Element element) {
        switch (element) {
            case DRAWER: return Keys.HORIZONTAL_BAR_NO_DRAWER;
            case APPS: return Keys.WIDGET_BAR_NO_APPS;
            case MUSIC: return Keys.WIDGET_BAR_NO_MUSIC;
            case DATE: return Keys.WIDGET_BAR_NO_DATE;
            default: return Keys.WIDGET_BAR_NO_WEATHER;
        }
    }

    /**
     * Whether the settings and the orientation let the element be on the bar at all, its own "hide" option apart: the
     * widgets need the widget bar, the date is not in portrait, the apps list has its rule (WidgetBarPlan). Such an
     * element is in neither list.
     */
    private boolean available(BarOrder.Element element, boolean portrait) {
        boolean widgetBar = prefs.getBoolean(Keys.WIDGET_BAR, false);
        switch (element) {
            case DRAWER: return true;
            case APPS: return !WidgetBarPlan.appsHidden(true, widgetBar, false);
            case DATE: return widgetBar && !WidgetBarPlan.dateHidden(false, portrait);
            default: return widgetBar;   // the music and the weather
        }
    }

    /** Both lists from what is stored, for the orientation the screen is in. */
    private void loadLists() {
        boolean portrait = portrait();
        fullOrder = new ArrayList<>(BarOrderLayout.order(prefs, portrait));
        List<BarOrder.Element> shown = BarOrderLayout.shown(prefs, portrait);
        List<BarOrder.Element> off = new ArrayList<>();
        for (BarOrder.Element e : fullOrder) {
            if (!shown.contains(e) && available(e, portrait) && prefs.getBoolean(hideKey(e), false)) {
                off.add(e);
            }
        }
        memory.clear();
        active.reload(shown);
        disabled.reload(off);
        updateDisabledVisibility();
    }

    private void updateDisabledVisibility() {
        int visibility = disabled.getItemCount() > 0 ? View.VISIBLE : View.GONE;
        disabledList.setVisibility(visibility);
        divider.setVisibility(visibility);
    }

    /** The check box of an element was changed: its option is stored and it goes to the other list. */
    private void toggle(BarOrder.Element element, boolean on) {
        prefs.edit().putBoolean(hideKey(element), !on).apply();
        if (on) {
            disabled.remove(element);
            active.insert(placeInActive(element), element);
        } else {
            int index = active.indexOf(element);
            if (index >= 0) {
                memory.put(element, index);
            }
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
     * toast says so, as in "Bars" (SettingsFragmentSecond.turnOffEmptyBar).
     */
    private void turnOffEmptyBar() {
        if (!prefs.getBoolean(Keys.DISPLAY_HORIZONTAL_BAR, true)
                || !prefs.getBoolean(Keys.HORIZONTAL_BAR_NO_DRAWER, false)
                || !prefs.getBoolean(Keys.WIDGET_BAR, false)) {
            return;   // the bar is off already, or its button or its apps list (without widgets) is there
        }
        boolean empty = BarShares.empty(portrait(), true,
                WidgetBarPlan.appsHidden(true, true, prefs.getBoolean(Keys.WIDGET_BAR_NO_APPS, false)),
                prefs.getBoolean(Keys.WIDGET_BAR_NO_MUSIC, false),
                WidgetBarPlan.dateHidden(prefs.getBoolean(Keys.WIDGET_BAR_NO_DATE, false), portrait()),
                prefs.getBoolean(Keys.WIDGET_BAR_NO_WEATHER, false));
        if (!empty) {
            return;
        }
        prefs.edit().putBoolean(Keys.DISPLAY_HORIZONTAL_BAR, false).apply();
        Toast.makeText(requireContext().getApplicationContext(), R.string.horizontal_bar_turned_off,
                Toast.LENGTH_LONG).show();
    }

    // ------------------------------------------------------------------ storing

    /** The default order of the elements that are on now. */
    private List<BarOrder.Element> defaultShown() {
        List<BarOrder.Element> now = active.items();
        List<BarOrder.Element> shown = new ArrayList<>();
        for (BarOrder.Element e : BarOrder.DEFAULT) {
            if (now.contains(e)) {
                shown.add(e);
            }
        }
        return shown;
    }

    /** Stores the order of this orientation; nothing stored where it is the default order. */
    private void save(boolean portrait, List<BarOrder.Element> shown, boolean fromDefault) {
        List<BarOrder.Element> base = fromDefault ? BarOrder.DEFAULT : BarOrderLayout.order(prefs, portrait);
        List<BarOrder.Element> order = BarOrder.merge(base, shown);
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
        /** "Default" was pressed: the order is the default one with this list's moves. */
        boolean reset;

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
        void setItems(List<BarOrder.Element> order, boolean fromDefault) {
            items.clear();
            items.addAll(order);
            reset = reset || fromDefault;
            notifyDataSetChanged();
        }

        /** A new list from what is stored (a turn of the screen): nothing of "Default" or of the moves is kept. */
        void reload(List<BarOrder.Element> order) {
            reset = false;
            setItems(order, false);
        }

        void insert(int position, BarOrder.Element element) {
            items.add(position, element);
            notifyItemInserted(position);
        }

        void remove(BarOrder.Element element) {
            int position = items.indexOf(element);
            if (position >= 0) {
                items.remove(position);
                notifyItemRemoved(position);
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
            final TextView name;
            final CheckBox check;

            Holder(View item) {
                super(item);
                handle = item.findViewById(R.id.bar_order_handle);
                name = item.findViewById(R.id.bar_order_name);
                check = item.findViewById(R.id.bar_order_check);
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
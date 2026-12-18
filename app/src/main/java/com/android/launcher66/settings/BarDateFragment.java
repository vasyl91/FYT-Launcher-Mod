package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceCategory;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.BarDate;
import com.android.launcher66.BarDate.Part;
import com.android.launcher66.DateWidgetOptions;
import com.android.launcher66.R;
import com.android.launcher66.WidgetGestures;

import java.util.ArrayList;
import java.util.List;

/** The format preferences sit above the reset button. On short displays they scroll with the three lines. */
public class BarDateFragment extends WidgetSettingsFragment {
    private BarDate lines;
    private final ItemTouchHelper drag = new ItemTouchHelper(new Moves());
    private final Rows active = new Rows(true);
    private final Rows disabled = new Rows(false);

    static String summary(Context context, SharedPreferences prefs) {
        BarDate lines = new BarDate(prefs.getString(Keys.BAR_DATE_LINES, null));
        List<String> names = new ArrayList<>();
        for (Part part : lines.parts(true)) {
            names.add(context.getString(nameOf(part)));
        }
        return String.join(" · ", names);
    }

    @Override WidgetGestures gestures() { return WidgetGestures.date(DateWidgetOptions.BAR); }
    @Override int widgetName() { return R.string.date_widget; }
    @Override int pageLayout() { return R.layout.fragment_bar_date; }
    @Override int title() { return R.string.bar_date_title; }
    @Override int hint() { return R.string.bar_date_hint; }
    @Override void addDisplayPreferences(PreferenceScreen screen) { dateFormats(screen, DateWidgetOptions.BAR); }
    @Override void addFitPreferences(PreferenceCategory sizes) { dateFit(sizes, DateWidgetOptions.BAR); }

    @Override void prepare(PreferenceScreen screen, Bundle state) {
        lines = new BarDate(prefs.getString(Keys.BAR_DATE_LINES, null));
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        RecyclerView order = view.findViewById(R.id.bar_order_list);
        order.setLayoutManager(new LinearLayoutManager(requireContext()));
        order.setAdapter(active);
        AccentPainter.attach(order);
        drag.attachToRecyclerView(order);
        RecyclerView off = view.findViewById(R.id.bar_order_disabled_list);
        off.setLayoutManager(new LinearLayoutManager(requireContext()));
        off.setAdapter(disabled);
        refreshRows();
    }

    /** Reset just this widget in one edit, leaving the bar's order, widths and visibility untouched. */
    @Override void resetToDefaults() {
        SharedPreferences.Editor edit = prefs.edit().remove(Keys.BAR_DATE_LINES);
        resetOptions(edit);
        edit.apply();
        lines = new BarDate(null);
        refreshRows();
    }

    private void refreshRows() {
        active.reload();
        disabled.reload();
        int visibility = disabled.getItemCount() == 0 ? View.GONE : View.VISIBLE;
        requireView().findViewById(R.id.bar_order_disabled_list).setVisibility(visibility);
        requireView().findViewById(R.id.bar_order_divider).setVisibility(visibility);
    }

    @Override
    public void onDestroyView() {
        drag.attachToRecyclerView(null);
        RecyclerView order = requireView().findViewById(R.id.bar_order_list);
        order.setAdapter(null);
        RecyclerView off = requireView().findViewById(R.id.bar_order_disabled_list);
        off.setAdapter(null);
        super.onDestroyView();
    }

    private void save() {
        prefs.edit().putString(Keys.BAR_DATE_LINES, lines.encode()).apply();
    }

    private final class Rows extends RecyclerView.Adapter<BarOrderRow> {
        private final boolean shown;
        private List<Part> items = new ArrayList<>();

        Rows(boolean shown) {
            this.shown = shown;
        }

        // A toggle also changes which checkbox is locked. The two lists have three rows in total.
        @android.annotation.SuppressLint("NotifyDataSetChanged")
        void reload() {
            items = lines.parts(shown);
            notifyDataSetChanged();
        }

        @Override public int getItemCount() { return items.size(); }

        @NonNull
        @Override
        public BarOrderRow onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            BarOrderRow holder = new BarOrderRow(parent);
            holder.color.setVisibility(View.GONE);
            if (!shown) {
                holder.check.setButtonTintList(ColorStateList.valueOf(parent.getContext().getColor(R.color.gray_medium)));
            }
            return holder;
        }

        @Override
        public void onBindViewHolder(@NonNull BarOrderRow holder, int position) {
            Part part = items.get(position);
            holder.bind(nameOf(part), shown, lines.canToggle(part), shown ? drag : null);
            holder.check.setOnCheckedChangeListener((button, checked) -> {
                if (lines.setShown(part, checked)) {
                    save();
                    refreshRows();
                } else {
                    button.setChecked(lines.shown(part));
                }
            });
        }
    }

    private final class Moves extends ItemTouchHelper.SimpleCallback {
        Moves() { super(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0); }

        // All active rows are laid out in full. Scrolling this inner list at a drag boundary
        // would keep requesting frames without ever moving the content.
        @Override
        public int interpolateOutOfBoundsScroll(@NonNull RecyclerView list, int viewSize, int outOfBounds,
                                                int totalSize, long elapsed) {
            return 0;
        }

        @Override
        public boolean onMove(@NonNull RecyclerView list, @NonNull RecyclerView.ViewHolder from,
                              @NonNull RecyclerView.ViewHolder to) {
            int start = from.getBindingAdapterPosition();
            int end = to.getBindingAdapterPosition();
            if (start < 0 || end < 0 || start == end) return false;
            lines.moveShown(start, end);
            active.items = lines.parts(true);
            active.notifyItemMoved(start, end);
            save();
            return true;
        }

        @Override public void onSwiped(@NonNull RecyclerView.ViewHolder item, int direction) {}
    }
}

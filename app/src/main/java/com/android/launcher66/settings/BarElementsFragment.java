package com.android.launcher66.settings;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.R;

import java.util.ArrayList;
import java.util.List;

/**
 * The page of a widget of the bar whose elements {@code P} stand one below the other: they are shown and hidden with their
 * check boxes and moved by their handles, the hidden ones in a list of their own below. On short displays the rows of
 * preferences scroll with them.
 */
abstract class BarElementsFragment<P> extends WidgetSettingsFragment {
    private final ItemTouchHelper drag = new ItemTouchHelper(new Moves());
    private final Rows active = new Rows(true);
    private final Rows disabled = new Rows(false);

    abstract List<P> parts(boolean shown);
    abstract int label(P part);
    abstract boolean shown(P part);
    abstract boolean canToggle(P part);
    abstract boolean setShown(P part, boolean show);
    abstract void moveShown(int from, int to);
    abstract void save();

    @Override int pageLayout() { return R.layout.fragment_bar_date; }
    @Override int title() { return R.string.bar_date_title; }
    @Override int hint() { return R.string.bar_date_hint; }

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

    final void refreshRows() {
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

    private final class Rows extends RecyclerView.Adapter<BarOrderRow> {
        private final boolean shown;
        private List<P> items = new ArrayList<>();

        Rows(boolean shown) {
            this.shown = shown;
        }

        // A toggle also changes which checkbox is locked. The two lists have a few rows in total.
        @android.annotation.SuppressLint("NotifyDataSetChanged")
        void reload() {
            items = parts(shown);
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
            P part = items.get(position);
            holder.bind(label(part), shown, canToggle(part), shown ? drag : null);
            holder.check.setOnCheckedChangeListener((button, checked) -> {
                if (setShown(part, checked)) {
                    save();
                    refreshRows();
                } else {
                    button.setChecked(shown(part));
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
            moveShown(start, end);
            active.items = parts(true);
            active.notifyItemMoved(start, end);
            save();
            return true;
        }

        @Override public void onSwiped(@NonNull RecyclerView.ViewHolder item, int direction) {}
    }
}

package com.android.launcher66.settings;

import android.content.Context;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.R;

/** Outer insets use either two axes or four edges. A single percentage governs all inner gaps. */
final class HomeDateMargin extends Preference {
    private final boolean outer;
    private final HomeWidgetFragment.KeysForLayout keys;
    private final GridValueRow.Change change;

    HomeDateMargin(Context context, HomeWidgetFragment.KeysForLayout keys, boolean outer, GridValueRow.Change change) {
        super(context);
        this.outer = outer;
        this.keys = keys;
        this.change = change;
        setKey(outer ? keys.x() : keys.inner());
        setTitle(outer ? R.string.home_date_outer : R.string.home_date_inner);
        setLayoutResource(R.layout.home_date_margin);
        setIconSpaceReserved(false);
        setSelectable(false);
        setPersistent(false);
    }

    void refresh() { notifyChanged(); }

    @Override public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        View row = holder.itemView;
        TextView x = row.findViewById(R.id.home_date_x_label);
        TextView y = row.findViewById(R.id.home_date_y_label);
        View first = row.findViewById(R.id.home_date_first_slider);
        View second = row.findViewById(R.id.home_date_second_slider);
        int visibility = outer ? View.VISIBLE : View.GONE;
        x.setVisibility(visibility);
        y.setVisibility(visibility);
        second.setVisibility(visibility);
        boolean split = outer && getSharedPreferences().getBoolean(keys.split(), false);
        View third = row.findViewById(R.id.home_date_third_slider);
        View fourth = row.findViewById(R.id.home_date_fourth_slider);
        TextView top = row.findViewById(R.id.home_date_top_label);
        TextView bottom = row.findViewById(R.id.home_date_bottom_label);
        int extra = split ? View.VISIBLE : View.GONE;
        third.setVisibility(extra);
        fourth.setVisibility(extra);
        top.setVisibility(extra);
        bottom.setVisibility(extra);
        if (split) {
            bind(first, x, keys.left(), R.string.home_margin_left);
            bind(second, y, keys.right(), R.string.home_margin_right);
            bind(third, top, keys.top(), R.string.home_margin_top);
            bind(fourth, bottom, keys.bottom(), R.string.home_margin_bottom);
        } else if (outer) {
            bind(first, x, keys.x(), R.string.home_margin_x);
            bind(second, y, keys.y(), R.string.home_margin_y);
        } else {
            bind(first, row.findViewById(android.R.id.title), keys.inner(), R.string.home_date_inner);
        }
    }

    private void bind(View container, TextView label, String key, int name) {
        // Each included slider has its own icon frame, while Preference binds only the first.
        View icon = container.findViewById(androidx.preference.R.id.icon_frame);
        if (icon == null) icon = container.findViewById(android.R.id.icon_frame);
        if (icon != null) icon.setVisibility(View.GONE);
        int inset = container.getResources().getDimensionPixelSize(R.dimen.bar_order_inset);
        container.setPaddingRelative(inset, container.getPaddingTop(), inset, container.getPaddingBottom());
        GridValueBar bar = container.findViewById(R.id.grid_value_bar);
        bar.setOnSeekBarChangeListener(null);
        bar.setMax(8);
        bar.setProgress(getSharedPreferences().getInt(key, 0));
        caption(label, bar, name, bar.getProgress());
        bar.track(getSharedPreferences(), key, 0, (changed, value) -> {
            caption(label, bar, name, value);
            change.show(changed, value);
        });
    }

    private void caption(TextView label, GridValueBar bar, int name, int value) {
        String text = getContext().getString(name) + ": " + value + "%";
        label.setText(text);
        bar.setContentDescription(text);
    }
}

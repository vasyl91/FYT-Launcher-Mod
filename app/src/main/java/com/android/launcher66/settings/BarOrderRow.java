package com.android.launcher66.settings;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.R;

/** Shared drag handle and checkbox hit area for the bar and its date widget. */
final class BarOrderRow extends RecyclerView.ViewHolder {
    final View handle;
    final View color;
    final TextView name;
    final CheckBox check;
    private final View checkArea;

    BarOrderRow(ViewGroup parent) {
        super(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_bar_order, parent, false));
        handle = itemView.findViewById(R.id.bar_order_handle);
        color = itemView.findViewById(R.id.bar_order_color);
        name = itemView.findViewById(R.id.bar_order_name);
        check = itemView.findViewById(R.id.bar_order_check);
        checkArea = itemView.findViewById(R.id.bar_order_check_area);
        checkArea.setOnClickListener(v -> {
            if (check.isEnabled()) check.performClick();
        });
        DialogText.body(name);
    }

    @SuppressLint("ClickableViewAccessibility")
    void bind(int title, boolean checked, boolean canToggle, ItemTouchHelper dragger) {
        name.setText(title);
        check.setContentDescription(name.getText());
        check.setOnCheckedChangeListener(null);
        check.setChecked(checked);
        check.setEnabled(canToggle);
        checkArea.setEnabled(canToggle);
        // The inactive list has its own holders. Paint just the handle to keep the other controls grey.
        if (!checked) {
            int grey = itemView.getContext().getColor(R.color.gray_medium);
            name.setTextColor(grey);
            AccentPainter.paint(handle);
            handle.setAlpha(0.38f);
        }
        handle.setOnTouchListener(dragger == null ? null : (v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) dragger.startDrag(this);
            return false;
        });
    }
}

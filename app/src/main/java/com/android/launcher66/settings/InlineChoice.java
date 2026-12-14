package com.android.launcher66.settings;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;
import com.android.launcher66.R;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;

/** The whole preference is the touch target. Only a confirmed choice changes its check mark. */
final class InlineChoice extends Preference {
    private final BooleanSupplier selected;
    private List<Drawable> pictures = Collections.emptyList();

    InlineChoice(Context context, CharSequence title, BooleanSupplier selected, Runnable click) {
        super(context);
        this.selected = selected;
        setTitle(title);
        setLayoutResource(R.layout.inline_choice);
        setOnPreferenceClickListener(p -> { click.run(); return true; });
    }

    void samples(List<Drawable> values) {
        pictures = values;
        notifyChanged();
    }

    void refresh() { notifyChanged(); }

    static void indent(View row) {
        row.setPaddingRelative(SettingsActivity.nestedPaddingStart, row.getPaddingTop(),
                row.getPaddingEnd(), row.getPaddingBottom());
    }

    @Override public void onInitializeAccessibilityNodeInfo(androidx.core.view.accessibility.AccessibilityNodeInfoCompat info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (selected != null) {
            info.setCheckable(true);
            info.setChecked(selected.getAsBoolean());
        }
    }

    @Override public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        if (getParent() instanceof androidx.preference.PreferenceCategory) indent(holder.itemView);
        CheckBox check = (CheckBox) holder.findViewById(R.id.choice_check);
        check.setVisibility(selected == null ? View.GONE : View.VISIBLE);
        if (selected != null) {
            check.setChecked(selected.getAsBoolean());

        }
        LinearLayout box = (LinearLayout) holder.findViewById(R.id.icon_pack_samples);
        box.removeAllViews();
        int side = Math.round(36.4f * getContext().getResources().getDisplayMetrics().density);
        for (Drawable image : pictures) {
            ImageView icon = new ImageView(getContext());
            icon.setImageDrawable(image);
            box.addView(icon,side,side);
        }
    }
}

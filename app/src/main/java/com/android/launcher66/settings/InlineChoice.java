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
    private boolean reserveSamples;

    void reserveSamples() {
        reserveSamples = true;
    }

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

    @Override public void onInitializeAccessibilityNodeInfo(androidx.core.view.accessibility.AccessibilityNodeInfoCompat info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (selected != null) {
            info.setCheckable(true);
            info.setChecked(selected.getAsBoolean());
        }
    }

    @Override public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        CheckBox check = holder.itemView.findViewById(R.id.choice_check);
        check.setVisibility(selected == null ? View.GONE : View.VISIBLE);
        if (selected != null) check.setChecked(selected.getAsBoolean());
        bindSamples(holder.itemView, pictures, false);
        // Keep the text column and row height stable until the three pictures arrive.
        LinearLayout box = holder.itemView.findViewById(R.id.icon_pack_samples);
        float density = box.getResources().getDisplayMetrics().density;
        int side = Math.round(36.4f * density);
        box.setMinimumWidth(reserveSamples ? 3 * side + 2 * Math.round(5 * density) : 0);
        box.setMinimumHeight(reserveSamples ? side : 0);
        android.widget.TextView summary = holder.itemView.findViewById(android.R.id.summary);
        if (reserveSamples && summary != null) {
            summary.setMaxLines(1);
            summary.setEllipsize(android.text.TextUtils.TruncateAt.END);
        }
    }

    /** The dialog uses the preference layout without AndroidX Preference's icon and summary binding. */
    static void bindPack(View row, List<Drawable> pictures, boolean heading, boolean selected) {
        float density = row.getResources().getDisplayMetrics().density;
        int inset = Math.round(16 * density);
        row.setPaddingRelative(heading ? inset : 2 * inset, row.getPaddingTop(), inset, row.getPaddingBottom());
        android.widget.TextView title = row.findViewById(android.R.id.title);
        title.setPaddingRelative(0, 0, Math.round(6 * density), 0);
        title.setTypeface(null, heading ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        androidx.core.view.ViewCompat.setAccessibilityHeading(row, heading);
        row.findViewById(android.R.id.summary).setVisibility(View.GONE);
        View frame = row.findViewById(androidx.preference.R.id.icon_frame);
        if (frame == null) frame = row.findViewById(android.R.id.icon_frame);
        if (frame != null) frame.setVisibility(View.GONE);
        CheckBox check = row.findViewById(R.id.choice_check);
        ((LinearLayout.LayoutParams) check.getLayoutParams()).setMarginStart(Math.round(8 * density));
        check.setVisibility(heading ? View.GONE : View.VISIBLE);
        row.findViewById(R.id.icon_pack_samples).setVisibility(heading ? View.GONE : View.VISIBLE);
        check.setChecked(selected);
        row.setAccessibilityDelegate(heading ? null : new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host,
                    android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setCheckable(true);
                info.setChecked(check.isChecked());
            }
        });
        if (!heading) com.android.launcher66.AccentPainter.paint(check);
        bindSamples(row, pictures, true);
    }

    private static void bindSamples(View row, List<Drawable> pictures, boolean dialog) {
        LinearLayout box = row.findViewById(R.id.icon_pack_samples);
        box.removeAllViews();
        float density = row.getResources().getDisplayMetrics().density;
        int side = Math.round((dialog ? 30f : 36.4f) * density);
        int gap = Math.round(5 * density);
        for (Drawable image : pictures) {
            ImageView icon = new ImageView(row.getContext());
            // The preference remains visible behind the dialog and owns its own bounds and callback.
            if (dialog && image.getConstantState() != null) {
                Drawable copy = image.getConstantState().newDrawable().mutate();
                if (image.getColorFilter() != null) copy.setColorFilter(image.getColorFilter());
                image = copy;
            }
            showSample(icon, image);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(side, side);
            if (box.getChildCount() != 0) params.setMarginStart(gap);
            box.addView(icon, params);
        }
    }

    static void showSample(ImageView icon, Drawable image) {
        // ImageView skips draw entirely at intrinsic size zero, which can occur when adaptive
        // layers have no preferred size. The square preview already provides the right bounds.
        if (image.getIntrinsicWidth() == 0 || image.getIntrinsicHeight() == 0) {
            image = new android.graphics.drawable.DrawableWrapper(image) {
                @Override public int getIntrinsicWidth() { return -1; }
                @Override public int getIntrinsicHeight() { return -1; }
            };
        }
        icon.setImageDrawable(image);
    }
}

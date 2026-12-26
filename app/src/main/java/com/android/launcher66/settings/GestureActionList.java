package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.GestureAction;
import com.android.launcher66.GestureChoice;
import com.android.launcher66.R;
import com.android.launcher66.ThemeAccent;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * "Actions": the launcher's own actions for a gesture or the Home button, in the order of {@link GestureAction}.
 *
 * <p>The rules: the current choice has a faint glow of the accent behind it and its name in the accent, as in the dialog of
 * the page indicator. An action that cannot work now is grey, says why and cannot be chosen. Every other action with settings
 * of its own has its gear here too ({@link GestureSetup#hasOptions}), the same one as the row of the gesture, whether it is
 * the current choice or not: "Screen lock method", with "Double tap to wake", can be reached while nothing locks the screen.
 */
final class GestureActionList extends RecyclerView.Adapter<GestureActionList.Row> {

    private static final GestureAction[] ACTIONS = GestureAction.values();

    private final SharedPreferences prefs;
    private final GestureChoice current;
    private final Consumer<GestureAction> chosen;
    private final Predicate<GestureAction> hasOptions;
    private final Consumer<GestureAction> options;

    GestureActionList(SharedPreferences prefs, GestureChoice current, Consumer<GestureAction> chosen,
                      Predicate<GestureAction> hasOptions, Consumer<GestureAction> options) {
        this.prefs = prefs;
        this.current = current;
        this.chosen = chosen;
        this.hasOptions = hasOptions;
        this.options = options;
    }

    /** Where the current choice stands, -1 when it is no action. */
    int position() {
        return current.kind == GestureChoice.Kind.ACTION ? current.action.ordinal() : -1;
    }

    @Override
    public int getItemCount() {
        return ACTIONS.length;
    }

    @NonNull
    @Override
    public Row onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Row(LayoutInflater.from(parent.getContext()).inflate(R.layout.gesture_row, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Row row, int position) {
        GestureAction action = ACTIONS[position];
        Context context = row.itemView.getContext();
        String reason = GestureLooks.unavailable(context, prefs, action);
        String note = reason != null ? reason : GestureLooks.note(context, action);
        row.title.setText(GestureLooks.name(action));
        row.note.setText(note);
        row.note.setVisibility(note == null ? View.GONE : View.VISIBLE);
        row.icon.setImageResource(GestureLooks.icon(action));
        row.icon.setImageTintList(GestureLooks.tinted(action)
                ? ColorStateList.valueOf(ContextCompat.getColor(context, R.color.white)) : null);
        mark(row.itemView, row.title, current.is(action));
        GesturePreference.bindGear(row.itemView, row.title.getText(),
                reason == null && hasOptions.test(action) ? () -> options.accept(action) : null);
        SettingsRowDim.apply(row.itemView, reason == null);
        row.itemView.setEnabled(reason == null);
        row.itemView.setOnClickListener(reason != null ? null : view -> chosen.accept(action));
    }

    /** The look of the current choice in the lists of this screen. */
    static void mark(View row, TextView title, boolean current) {
        int accent = ThemeAccent.color(row.getContext());
        row.setSelected(current);
        row.setBackground(current ? new ColorDrawable(ColorUtils.setAlphaComponent(accent, PageIndicatorDialog.GLOW)) : null);
        title.setTextColor(current ? accent : ContextCompat.getColor(row.getContext(), R.color.white));
    }

    static final class Row extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView title;
        final TextView note;

        Row(View item) {
            super(item);
            icon = item.findViewById(android.R.id.icon);
            title = item.findViewById(android.R.id.title);
            note = item.findViewById(android.R.id.summary);
        }
    }
}

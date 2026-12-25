package com.android.launcher66.settings;

import android.annotation.SuppressLint;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceViewHolder;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.AccentPainter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The adapter of the settings' lists: the rows of androidx.preference, each drawn dimmed while it is off
 * ({@link SettingsRowDim}). A row that goes off or on is rebound by androidx.preference ({@code notifyChanged}), so
 * the look follows every change. With "Settings text size" above 100 every title and summary wraps without a limit
 * (SettingsTextScale): a larger text is never cut. A row that sets a colour has the mark of it at the end of its title
 * ({@link ColorMark}); the adapter hears the preferences while a list shows it, and binds the row again when its colour
 * became another one.
 */
@SuppressLint("RestrictedApi")
public class DimmingPreferenceAdapter extends PreferenceGroupAdapter {

    /** Whether the rows' titles and summaries wrap without a limit ("Settings text size" above 100). */
    private final boolean mWrapAll;
    private final SharedPreferences mPrefs;
    /** The colours the bound rows show, by the rows' keys (ColorMark). */
    private final Map<String, List<Integer>> mMarks = new HashMap<>();
    private final SharedPreferences.OnSharedPreferenceChangeListener mColors = (prefs, key) -> followColors();

    public DimmingPreferenceAdapter(@NonNull PreferenceGroup group) {
        super(group);
        mPrefs = androidx.preference.PreferenceManager
                .getDefaultSharedPreferences(group.getContext().getApplicationContext());
        mWrapAll = SettingsTextScale.factor(mPrefs.getInt(SettingsTextScale.KEY, SettingsTextScale.DEFAULT)) > 1f;
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder, int position) {
        super.onBindViewHolder(holder, position);
        Preference preference = getItem(position);
        if (preference instanceof PreferenceCategory
                && holder.findViewById(android.R.id.title) instanceof android.widget.TextView title) {
            AccentPainter.paintText(title);
        } else if (holder.itemView.isAttachedToWindow()) {
            // A rebind of a visible row does not necessarily trigger another child attach.
            AccentPainter.paint(holder.itemView);
        }
        if (ColorMark.sets(preference.getKey())
                && holder.findViewById(android.R.id.title) instanceof android.widget.TextView title) {
            List<Integer> colors = ColorMark.all(title.getContext(), mPrefs, preference.getKey());
            mMarks.put(preference.getKey(), colors);
            for (Integer color : colors) ColorMark.show(title, color);
        }
        SettingsRowDim.apply(holder.itemView, SettingsRowDim.looksOn(preference));
        if (mWrapAll) {
            // With a larger text no title or summary is cut: it wraps (SettingsTextScale)
            wrap(holder.findViewById(android.R.id.title));
            wrap(holder.findViewById(android.R.id.summary));
        }
    }

    @Override
    public void onAttachedToRecyclerView(@NonNull RecyclerView list) {
        super.onAttachedToRecyclerView(list);
        mPrefs.registerOnSharedPreferenceChangeListener(mColors);
        // What changed while no list showed the rows
        followColors();
    }

    @Override
    public void onDetachedFromRecyclerView(@NonNull RecyclerView list) {
        mPrefs.unregisterOnSharedPreferenceChangeListener(mColors);
        super.onDetachedFromRecyclerView(list);
    }

    private void followColors() {
        for (Map.Entry<String, List<Integer>> mark : mMarks.entrySet()) {
            int row = getPreferenceAdapterPosition(mark.getKey());
            if (row != RecyclerView.NO_POSITION && !mark.getValue().equals(
                    ColorMark.all(getItem(row).getContext(), mPrefs, mark.getKey()))) {
                notifyItemChanged(row);
            }
        }
    }

    private static void wrap(android.view.View view) {
        if (view instanceof android.widget.TextView) {
            android.widget.TextView text = (android.widget.TextView) view;
            text.setSingleLine(false);
            text.setMaxLines(Integer.MAX_VALUE);
            text.setEllipsize(null);
        }
    }
}

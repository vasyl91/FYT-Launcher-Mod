package com.android.launcher66.settings;

import android.annotation.SuppressLint;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.AccentPainter;

/**
 * The adapter of the settings' lists: the rows of androidx.preference, each drawn dimmed while it is off
 * ({@link SettingsRowDim}). A row that goes off or on is rebound by androidx.preference ({@code notifyChanged}), so
 * the look follows every change. With "Settings text size" above 100 every title and summary wraps without a limit
 * (SettingsTextScale): a larger text is never cut. With {@link #onlyRows} set, only those rows take key focus and
 * accessibility (a folder's "Edit", FolderSettingsFocus).
 */
@SuppressLint("RestrictedApi")
public class DimmingPreferenceAdapter extends PreferenceGroupAdapter {

    /** Whether the rows' titles and summaries wrap without a limit ("Settings text size" above 100). */
    private final boolean mWrapAll;
    /** The first and last key of the only rows that can be changed (FolderSettingsFocus); null for all. */
    private String mOnlyFirst;
    private String mOnlyLast;
    /** The rows shut by {@link #onlyRows}, with what they had: {descendant focusability, importance for accessibility}. */
    private final java.util.Map<android.view.View, int[]> mShutRows = new java.util.WeakHashMap<>();

    public DimmingPreferenceAdapter(@NonNull PreferenceGroup group) {
        super(group);
        mWrapAll = SettingsTextScale.factor(androidx.preference.PreferenceManager
                .getDefaultSharedPreferences(group.getContext().getApplicationContext())
                .getInt(SettingsTextScale.KEY, SettingsTextScale.DEFAULT)) > 1f;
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
        SettingsRowDim.apply(holder.itemView, SettingsRowDim.looksOn(preference));
        if (mOnlyFirst != null) {
            shut(holder.itemView, !onlyRow(position));
        }
        if (mWrapAll) {
            // With a larger text no title or summary is cut: it wraps (SettingsTextScale)
            wrap(holder.findViewById(android.R.id.title));
            wrap(holder.findViewById(android.R.id.summary));
        }
    }

    /**
     * Only the rows from {@code firstKey} to {@code lastKey} can be changed: the others take no key focus and are hidden
     * from accessibility (FolderSettingsFocus eats their touches and draws the scrim over them). Set before the rows
     * are bound, so every bind of a row, a recycled one too, follows it.
     */
    void onlyRows(String firstKey, String lastKey) {
        mOnlyFirst = firstKey;
        mOnlyLast = lastKey;
    }

    private boolean onlyRow(int position) {
        int first = getPreferenceAdapterPosition(mOnlyFirst);
        int last = getPreferenceAdapterPosition(mOnlyLast);
        return first >= 0 && last >= first && position >= first && position <= last;
    }

    /**
     * A row outside the ones that can be changed. A recycled row inside them gets back what it had; its focus and click
     * are set again by every bind (Preference.onBindViewHolder).
     */
    private void shut(android.view.View row, boolean shut) {
        if (!shut) {
            int[] was = mShutRows.remove(row);
            if (was != null) {
                if (row instanceof android.view.ViewGroup group) group.setDescendantFocusability(was[0]);
                row.setImportantForAccessibility(was[1]);
            }
            return;
        }
        if (!mShutRows.containsKey(row)) {
            mShutRows.put(row, new int[] {row instanceof android.view.ViewGroup group
                    ? group.getDescendantFocusability() : 0, row.getImportantForAccessibility()});
        }
        row.setFocusable(false);
        row.setClickable(false);
        if (row instanceof android.view.ViewGroup group) {
            group.setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        }
        row.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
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

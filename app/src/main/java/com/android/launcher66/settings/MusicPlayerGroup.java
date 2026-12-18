package com.android.launcher66.settings;

import android.content.Context;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.AccentPainter;

/** AndroidX categories cannot contain other categories. Give only the outer group the
 * category style so the three player sections retain their original AndroidX rows. */
public final class MusicPlayerGroup extends PreferenceGroup {
    public MusicPlayerGroup(Context context, AttributeSet attrs) {
        super(context, attrs, androidx.preference.R.attr.preferenceCategoryStyle);
        setSelectable(false);
        setIconSpaceReserved(false);
    }

    @Override public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        ViewCompat.setAccessibilityHeading(holder.itemView, true);
        AccentPainter.paintText((android.widget.TextView) holder.findViewById(android.R.id.title));
    }
}

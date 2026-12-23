package com.android.launcher66.settings;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.LetterIndex;
import com.android.launcher66.R;
import com.android.launcher66.ThemeAccent;

/** An app in the lists of the choice screen ({@code gesture_app_row}). */
final class GestureAppRow extends RecyclerView.ViewHolder {

    private final TextView letter;
    /** What a tap is for: the row without the letter above it. */
    final View app;
    final ImageView icon;
    final TextView title;
    final TextView summary;

    GestureAppRow(ViewGroup parent) {
        super(LayoutInflater.from(parent.getContext()).inflate(R.layout.gesture_app_row, parent, false));
        letter = itemView.findViewById(R.id.drawer_app_letter);
        letter.setTextColor(ThemeAccent.color(parent.getContext()));
        app = itemView.findViewById(R.id.gesture_app);
        icon = itemView.findViewById(android.R.id.icon);
        title = itemView.findViewById(android.R.id.title);
        summary = itemView.findViewById(android.R.id.summary);
        // The settings draw their text larger to the density than the rest away from FYT units; the icon goes with it. A
        // size in sp would not: from Android 14 on a large one grows less than the text
        float text = parent.getResources().getConfiguration().fontScale;
        icon.getLayoutParams().width = Math.round(icon.getLayoutParams().width * text);
        icon.getLayoutParams().height = Math.round(icon.getLayoutParams().height * text);
    }

    /** The letter over the first app that has it, for the app before this one in the list ({@code null}: none). */
    void letter(String name, String before) {
        String own = LetterIndex.letterOf(name);
        letter.setText(own);
        letter.setVisibility(before != null && own.equals(LetterIndex.letterOf(before)) ? View.GONE : View.VISIBLE);
    }

    void summary(CharSequence text) {
        summary.setText(text);
        summary.setVisibility(text == null ? View.GONE : View.VISIBLE);
    }
}

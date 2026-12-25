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

/** An app in the lists of the choice screen, or one of its shortcuts under it ({@code gesture_app_row}). */
final class GestureAppRow extends RecyclerView.ViewHolder {

    private final TextView letter;
    /** What a tap is for: the row without the letter above it. */
    final View app;
    final ImageView icon;
    final TextView title;
    final TextView summary;
    private final ImageView arrow;
    /** On "Shortcuts": the package this row is of, and its shortcut in it, null for the app itself (GestureRowsAnimator). */
    String owner = "";
    ShortcutTree.Shortcut shortcut;

    /** @param shortcut under the name of its app, with a smaller icon */
    GestureAppRow(ViewGroup parent, boolean shortcut) {
        super(LayoutInflater.from(parent.getContext()).inflate(R.layout.gesture_app_row, parent, false));
        letter = itemView.findViewById(R.id.drawer_app_letter);
        letter.setTextColor(ThemeAccent.color(parent.getContext()));
        app = itemView.findViewById(R.id.gesture_app);
        icon = itemView.findViewById(android.R.id.icon);
        title = itemView.findViewById(android.R.id.title);
        summary = itemView.findViewById(android.R.id.summary);
        arrow = itemView.findViewById(R.id.gesture_app_arrow);
        // The settings draw their text larger to the density than the rest away from FYT units; the pictures go with it. A
        // size in sp would not: from Android 14 on a large one grows less than the text
        float text = parent.getResources().getConfiguration().fontScale;
        scale(icon, text);
        scale(arrow, text);
        if (shortcut) {
            letter.setVisibility(View.GONE);
            int names = icon.getLayoutParams().width
                    + ((ViewGroup.MarginLayoutParams) ((View) title.getParent()).getLayoutParams()).getMarginStart();
            app.setPaddingRelative(app.getPaddingStart() + names, app.getPaddingTop(), app.getPaddingEnd(), app.getPaddingBottom());
            scale(icon, 2f / 3f);
        }
    }

    private static void scale(View picture, float by) {
        ViewGroup.LayoutParams size = picture.getLayoutParams();
        size.width = Math.round(size.width * by);
        size.height = Math.round(size.height * by);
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

    /**
     * An app with a list under it: the arrow points down, and up while the list is open.
     *
     * @param turns the list opens or closes now, and the arrow goes with it
     */
    void arrow(boolean open, boolean turns) {
        letter.setVisibility(View.GONE);
        arrow.setVisibility(View.VISIBLE);
        arrow.animate().cancel();
        if (turns) arrow.animate().rotation(open ? 180f : 0f).setDuration(GestureRowsAnimator.MS);
        else arrow.setRotation(open ? 180f : 0f);
    }
}

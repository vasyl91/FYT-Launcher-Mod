package com.android.launcher66.settings;

import android.content.Context;
import android.util.AttributeSet;

import androidx.appcompat.widget.AppCompatTextView;

/** The left and right labels normally stack letters. A shallow bar has more room across. */
public final class CreatorSideLabel extends AppCompatTextView {
    private final String stacked;
    private final String word;
    private boolean horizontal;

    public CreatorSideLabel(Context context, AttributeSet attrs) {
        super(context, attrs);
        // The translations include spaces around individual letters. The cell now centres them.
        stacked = getText().toString().replace(" ", "");
        word = stacked.replace("\n", "");
        setText(stacked);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        // The weighted cells have fixed bounds independent of the text. A typical capital is
        // about two thirds as wide as a line is high. Leave a little room beside the arrows.
        boolean across = MeasureSpec.getSize(widthSpec) > 0.75f * MeasureSpec.getSize(heightSpec);
        if (across != horizontal) {
            horizontal = across;
            setMaxLines(across ? 1 : Integer.MAX_VALUE);
            setText(across ? word : stacked);
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}

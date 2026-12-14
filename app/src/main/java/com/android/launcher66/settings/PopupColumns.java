package com.android.launcher66.settings;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.LinearLayout;
import com.android.launcher66.R;

/** Both headings and controls use the same centres, even in a narrow window. */
public final class PopupColumns extends LinearLayout {
    public PopupColumns(Context context, AttributeSet attrs) { super(context, attrs); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int box = getResources().getDimensionPixelSize(R.dimen.settings_row_check);
        int target = box + 8 * getResources().getDimensionPixelSize(R.dimen.popup_gap);
        int width = Math.min(target, Math.round(MeasureSpec.getSize(widthSpec) * .32f));
        for (int i = getChildCount() - 2; i < getChildCount(); i++)
            getChildAt(i).getLayoutParams().width = width;
        super.onMeasure(widthSpec, heightSpec);
    }
}

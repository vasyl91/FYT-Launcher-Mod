package com.fyt.widget;

import android.content.Context;
import android.graphics.Color;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;

import androidx.appcompat.widget.AppCompatTextView;

import com.android.launcher66.BarDate.Part;
import com.android.launcher66.R;
import com.android.launcher66.ViewTint;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;

/** One unwrapped line fitted to its actual slot, independent of the widths of its siblings. */
final class BarDateLine extends AppCompatTextView {
    private final SimpleDateFormat format;
    private final float heightShare;
    private final boolean autoFit;
    private final float fixedSize;
    private int fittedWidth = -1;
    private int fittedHeight = -1;
    private int fits;

    BarDateLine(Context context, Part part, String pattern, boolean large, int tint, boolean autoFit) {
        super(context);
        setId(switch (part) {
            case DATE -> R.id.date;
            case WEEKDAY -> R.id.curWeek;
            case TIME -> R.id.bar_widget_time;
        });
        format = new SimpleDateFormat(pattern, getResources().getConfiguration().getLocales().get(0));
        heightShare = large ? 0.95f : 0.9f;
        setGravity(Gravity.CENTER);
        setSingleLine(true);
        this.autoFit = autoFit;
        setEllipsize(autoFit ? null : TextUtils.TruncateAt.END);
        // Settings has its own density. Scale a fixed workspace font with the preview, just like its box.
        fixedSize = autoFit ? 0f : TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                large ? 20 : 18, context.getApplicationContext().getResources().getDisplayMetrics());
        scaleFixedText(1f);
        setIncludeFontPadding(true);
        setTextColor(Color.WHITE);
        ViewTint.tintText(this, tint);
    }

    void scaleFixedText(float scale) {
        float size = fixedSize * scale;
        if (!autoFit && getTextSize() != size) setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
    }

    void update(Date now, TimeZone zone) {
        format.setTimeZone(zone);
        String text = format.format(now);
        if (TextUtils.equals(text, getText())) return;
        setText(text);
        // A fixed-size TextView may otherwise skip measurement after a text change.
        fittedWidth = -1;
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec) - getCompoundPaddingLeft() - getCompoundPaddingRight();
        int height = MeasureSpec.getSize(heightSpec) - getCompoundPaddingTop() - getCompoundPaddingBottom();
        if (autoFit && width > 0 && height > 0 && (width != fittedWidth || height != fittedHeight)) {
            fit(width, height);
            fittedWidth = width;
            fittedHeight = height;
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    /** A hard minimum in sp would clip long formats in narrow bars. Search in pixels, measuring the whole line. */
    private void fit(int width, int height) {
        fits++;
        float size = TextSizeSearch.fit(this, width, height, heightShare);
        if (getTextSize() != size) setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
    }

    int fitsDone() {
        return fits;
    }
}

package com.android.launcher66.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.viewpager.widget.ViewPager;

import com.android.launcher66.R;
import com.android.launcher66.ThemeAccent;

/**
 * The names of the pages of the choice screen ({@link GestureChoiceFragment}), side by side in equal parts and in the
 * accent, over a thin line.
 *
 * <p>The rule: a short bar on the line, as wide as the name above it, stands under the open page and follows the finger from
 * page to page. A tap on a name opens its page. The sizes are in sp, as the settings draw their text larger to the density
 * than the rest away from FYT units.
 */
public final class GestureTabs extends LinearLayout implements ViewPager.OnPageChangeListener {

    private static final float BAR_SP = 3f;

    private final Paint line = new Paint();
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ViewPager pages;
    /** The place of the bar in pages: the index of the page and the part of the way to the next. */
    private float place;

    public GestureTabs(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWillNotDraw(false);
        line.setColor(ContextCompat.getColor(context, R.color.settings_divider));
        bar.setColor(ThemeAccent.color(context));
    }

    /** The pager to follow, with the names of its pages in their order. */
    void attach(ViewPager pager, int... names) {
        pages = pager;
        for (int name : names) {
            TextView tab = new TextView(getContext(), null, 0, R.style.GestureTab);
            tab.setText(name);
            tab.setTextColor(bar.getColor());
            tab.setGravity(Gravity.CENTER);
            tab.setSingleLine(true);
            tab.setEllipsize(TextUtils.TruncateAt.END);
            int index = getChildCount();
            tab.setOnClickListener(view -> pages.setCurrentItem(index));
            addView(tab, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        pager.addOnPageChangeListener(this);
        onPageSelected(pager.getCurrentItem());
    }

    @Override
    public void onPageScrolled(int position, float offset, int pixels) {
        place = position + offset;
        invalidate();
    }

    @Override
    public void onPageSelected(int position) {
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).setSelected(i == position);
    }

    @Override
    public void onPageScrollStateChanged(int state) {
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float height = getHeight();
        float thin = Math.max(1f, getResources().getDisplayMetrics().density);
        canvas.drawRect(0, height - thin, getWidth(), height, line);
        if (getChildCount() == 0) return;
        int from = Math.min((int) place, getChildCount() - 1);
        int to = Math.min(from + 1, getChildCount() - 1);
        float part = place - from;
        float middle = middle(from) + (middle(to) - middle(from)) * part;
        float half = (width(from) + (width(to) - width(from)) * part) / 2f;
        float thick = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, BAR_SP, getResources().getDisplayMetrics());
        canvas.drawRoundRect(middle - half, height - thick, middle + half, height, thick / 2f, thick / 2f, bar);
    }

    private float middle(int tab) {
        return (getChildAt(tab).getLeft() + getChildAt(tab).getRight()) / 2f;
    }

    private float width(int tab) {
        Layout name = ((TextView) getChildAt(tab)).getLayout();
        return name == null ? 0f : name.getLineWidth(0);
    }
}

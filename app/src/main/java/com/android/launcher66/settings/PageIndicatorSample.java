package com.android.launcher66.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Point;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import com.android.launcher66.LauncherApplication;
import com.android.launcher66.PageIndicatorGeometry;
import com.android.launcher66.PageIndicatorGeometry.Align;
import com.android.launcher66.PageIndicatorLook;
import com.android.launcher66.PageIndicatorPainter;
import com.android.launcher66.R;

/**
 * One choice of the page indicator's dialog: three pages with the middle one in front, at the size and in the colour the
 * home screen has them.
 *
 * <p>The rule: it has room for the largest size the slider goes to and no more, so it stands beside its check, and the
 * rows, and the slider under them, stay where they are while the finger moves it.
 */
public final class PageIndicatorSample extends View {

    private static final int PAGES = 3;

    private final PageIndicatorPainter painter;
    private final Point screen;
    private PageIndicatorLook look;

    public PageIndicatorSample(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        painter = new PageIndicatorPainter(context);
        screen = LauncherApplication.getRealScreenSize();
    }

    void show(PageIndicatorLook look) {
        this.look = look;
        invalidate();
    }

    PageIndicatorLook look() {
        return look;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int bar = PageIndicatorLook.standardBar(screen);
        int height = Math.max(getResources().getDimensionPixelSize(R.dimen.settings_row_handle),
                (int) Math.ceil(PageIndicatorGeometry.larger(bar, PageIndicatorGeometry.MAX_SIZE)));
        int width = PageIndicatorGeometry.sampleWidth(bar, PAGES);
        setMeasuredDimension(resolveSize(width, widthSpec), height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (look == null) return;
        PageIndicatorGeometry geometry = PageIndicatorGeometry.sample(look.style, getWidth(),
                PageIndicatorLook.standardBar(screen), look.size, PAGES);
        painter.draw(canvas, look, geometry, 1f, false, getHeight(), Align.CENTER);
    }
}

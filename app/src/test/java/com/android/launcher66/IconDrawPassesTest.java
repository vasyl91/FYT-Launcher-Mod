package com.android.launcher66;

import static org.junit.Assert.assertEquals;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * An icon of the home screen and of the app drawer draws its picture and name once per pass of the name's shadow:
 * twice with a shadow (the large one, then the small one under the icon), once with a transparent name or without
 * shadows. Before round 36 {@code draw} called {@code super.draw} before {@code drawContent}, one pass more.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class IconDrawPassesTest {

    /** Counts how often the view draws its icon. */
    private static final class CountingDrawable extends ColorDrawable {
        int draws;

        CountingDrawable() {
            super(Color.RED);
        }

        @Override
        public void draw(Canvas canvas) {
            draws++;
        }
    }

    private static Context context() {
        return RuntimeEnvironment.getApplication();
    }

    private static int passes(TextView view, int textColor) {
        CountingDrawable icon = new CountingDrawable();
        icon.setBounds(0, 0, 48, 48);
        view.setCompoundDrawables(null, icon, null, null);
        view.setText("Maps");
        view.setTextColor(textColor);
        view.measure(View.MeasureSpec.makeMeasureSpec(120, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(160, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 120, 160);
        icon.draws = 0;
        view.draw(new Canvas(Bitmap.createBitmap(120, 160, Bitmap.Config.ARGB_8888)));
        return icon.draws;
    }

    @Test
    public void aHomeIconDrawsOncePerShadow() {
        assertEquals(2, passes(new BubbleTextView(context()), Color.WHITE));
        assertEquals(1, passes(new BubbleTextView(context()), Color.TRANSPARENT));
    }

    @Test
    public void aHomeIconWithoutShadowsDrawsOnce() {
        BubbleTextView view = new BubbleTextView(context());
        view.setShadowsEnabled(false);
        assertEquals(1, passes(view, Color.WHITE));
    }

    @Test
    public void aDrawerIconDrawsOncePerShadow() {
        assertEquals(2, passes(new PagedViewIcon(context()), Color.WHITE));
        assertEquals(1, passes(new PagedViewIcon(context()), Color.TRANSPARENT));
    }
}

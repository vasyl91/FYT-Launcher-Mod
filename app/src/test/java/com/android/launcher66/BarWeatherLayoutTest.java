package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;

import androidx.constraintlayout.widget.ConstraintLayout;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class BarWeatherLayoutTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Test @Config(qualifiers = "port")
    public void portraitMatchesXmlWithNormalAndLargeText() {
        checkBothLayouts(141, 158);
    }

    @Test @Config(qualifiers = "land")
    public void landscapeMatchesXmlWithNormalAndLargeText() {
        checkBothLayouts(240, 196);
    }

    private void checkBothLayouts(int width, int height) {
        Context context = RuntimeEnvironment.getApplication();
        LayoutInflater inflater = LayoutInflater.from(context);
        for (int id : new int[]{R.layout.custom_layout_two_user, R.layout.custom_layout_two_user_vertical}) {
            BarWeatherLayout tile = inflater.inflate(id, null).findViewById(R.id.bar_widget_weather);
            // Give the original XML children to a stock ConstraintLayout for a reference.
            BarWeatherLayout source = inflater.inflate(id, null).findViewById(R.id.bar_widget_weather);
            ConstraintLayout reference = new ConstraintLayout(context);
            while (source.getChildCount() > 0) {
                View view = source.getChildAt(0);
                source.removeView(view);
                reference.addView(view);
            }
            assertEquals(4, tile.getChildCount());
            for (boolean large : new boolean[]{false, true, false}) {
                int h = large ? height + 37 : height;
                layout(reference, width, h, large);
                layout(tile, width, h, large);
                for (int i = 0; i < tile.getChildCount(); i++) {
                    View actual = tile.getChildAt(i);
                    View expected = reference.findViewById(actual.getId());
                    String name = context.getResources().getResourceEntryName(actual.getId());
                    assertTrue(name, actual.getHeight() > 0 && actual.getWidth() > 0);
                    assertEquals(name + " left", expected.getLeft(), actual.getLeft(), 1);
                    assertEquals(name + " right", expected.getRight(), actual.getRight(), 1);
                    assertEquals(name + " top", expected.getTop(), actual.getTop(), 1);
                    assertEquals(name + " bottom", expected.getBottom(), actual.getBottom(), 1);
                }
            }
        }
    }

    private static void layout(ConstraintLayout tile, int width, int height, boolean large) {
        float[] shares = large ? WidgetBarPlan.largeWeatherShares(.25f, .4f) : new float[]{.25f, .4f};
        for (int i = 0; i < tile.getChildCount(); i++) {
            View view = tile.getChildAt(i);
            ConstraintLayout.LayoutParams lp = (ConstraintLayout.LayoutParams) view.getLayoutParams();
            lp.matchConstraintPercentHeight = shares[view.getId() == R.id.weather_imge1 ? 1 : 0];
            view.setLayoutParams(lp);
        }
        tile.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        tile.layout(0, 0, width, height);
    }
}

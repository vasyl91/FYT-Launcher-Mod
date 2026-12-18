package com.android.launcher66;

import static org.junit.Assert.assertEquals;

import android.app.Activity;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The actual drawer after an overlay handoff, including a stale off-screen start on the A55. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class DrawerPositionTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    @Test
    public void aSettledDrawerIsVisibleAtRestAndAcceptsTouches() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        android.widget.FrameLayout drawer = new android.widget.FrameLayout(activity);
        View icon = new View(activity);
        drawer.addView(icon);
        int[] clicks = {0};
        icon.setOnClickListener(v -> clicks[0]++);
        activity.setContentView(drawer);
        drawer.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY));
        drawer.layout(0, 0, 1080, 2340);
        DrawerPosition.apply(drawer, 0.5f, 2340);
        assertEquals(1170f, drawer.getTranslationY(), 0f);
        drawer.setTranslationY(2340f);
        drawer.setAlpha(0f);
        drawer.setScaleY(0.1f);
        drawer.setVisibility(View.GONE);
        DrawerPosition.finish(drawer, true);
        assertEquals(View.VISIBLE, drawer.getVisibility());
        assertEquals(0f, drawer.getTranslationY(), 0f);
        assertEquals(1f, drawer.getScaleY(), 0f);
        assertEquals(1f, drawer.getAlpha(), 0f);
        for (int action : new int[] {0, 1}) {
            android.view.MotionEvent ev = android.view.MotionEvent.obtain(0, 1, action, 10f, 12f, 0);
            drawer.dispatchTouchEvent(ev);
            ev.recycle();
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertEquals(1, clicks[0]);
        DrawerPosition.finish(drawer, false);
        assertEquals(View.GONE, drawer.getVisibility());
        assertEquals(0f, drawer.getTranslationY(), 0f);
    }
}

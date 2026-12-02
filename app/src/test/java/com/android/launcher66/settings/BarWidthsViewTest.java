package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import com.android.launcher66.BarOrder;
import com.android.launcher66.TestLauncherApplication;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The sliders of "Order of the bar's elements" report the widths once, when the finger is lifted (round 32's review):
 * a drag over many moves is one report per element it changed, none while it moves.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class BarWidthsViewTest {

    private static MotionEvent event(int action, float x) {
        long now = SystemClock.uptimeMillis();
        return MotionEvent.obtain(now, now, action, x, 50f, 0);
    }

    @Test
    public void aDragIsReportedOnceWhenTheFingerIsLifted() {
        BarWidthsView view = new BarWidthsView(RuntimeEnvironment.getApplication());
        List<BarWidthsView.Segment> segments = new ArrayList<>();
        segments.add(new BarWidthsView.Segment(BarOrder.Element.APPS, 0xFF00897B, "Apps", 0.5f, 0.3f));
        segments.add(new BarWidthsView.Segment(BarOrder.Element.MUSIC, 0xFFF4511E, "Music", 0.5f, 0.3f));
        view.setSegments(segments);
        view.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1000, 100);
        List<String> reports = new ArrayList<>();
        view.setOnWidthChanged((element, width) -> reports.add(element + "=" + width));

        assertTrue(view.onTouchEvent(event(MotionEvent.ACTION_DOWN, 500f)));
        for (float x = 510f; x <= 600f; x += 10f) {
            view.onTouchEvent(event(MotionEvent.ACTION_MOVE, x));
        }
        assertEquals("nothing while the slider moves", 0, reports.size());
        view.onTouchEvent(event(MotionEvent.ACTION_UP, 600f));
        assertEquals(Arrays.asList("APPS=0.6", "MUSIC=0.4"), reports);
    }

    @Test
    public void aDragThatEndsWhereItStartedReportsNothing() {
        BarWidthsView view = new BarWidthsView(RuntimeEnvironment.getApplication());
        List<BarWidthsView.Segment> segments = new ArrayList<>();
        segments.add(new BarWidthsView.Segment(BarOrder.Element.APPS, 0, "Apps", 0.5f, 0.3f));
        segments.add(new BarWidthsView.Segment(BarOrder.Element.MUSIC, 0, "Music", 0.5f, 0.3f));
        view.setSegments(segments);
        view.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1000, 100);
        List<String> reports = new ArrayList<>();
        view.setOnWidthChanged((element, width) -> reports.add(element + "=" + width));

        view.onTouchEvent(event(MotionEvent.ACTION_DOWN, 500f));
        view.onTouchEvent(event(MotionEvent.ACTION_MOVE, 560f));
        view.onTouchEvent(event(MotionEvent.ACTION_MOVE, 500f));
        view.onTouchEvent(event(MotionEvent.ACTION_CANCEL, 500f));
        assertEquals(0, reports.size());
    }

    @Test
    public void onlyTheWidthsThatDifferAreChanged() {
        assertEquals(Arrays.asList(1, 2),
                BarWidthsView.changedSince(new float[] {0.1f, 0.2f, 0.3f}, new float[] {0.1f, 0.25f, 0.25f}));
        assertEquals(0, BarWidthsView.changedSince(new float[] {0.1f}, new float[] {0.1f, 0.2f}).size());
        assertNotEquals(0, BarWidthsView.changedSince(new float[] {0.1f}, new float[] {0.2f}).size());
    }
}

package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;
import android.view.MotionEvent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/** What the monitor of the shown status bar hands to the pages, and that a tap leaves nothing behind. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = android.app.Application.class)
public class StatusBarPageMonitorTest {

    private final List<String> mSwipe = new ArrayList<>();
    private final StatusBarPageMonitor.Judge mJudge = new StatusBarPageMonitor.Judge(
            new StatusBarPageGate(0, 0, 1000, 40, 8, 500),
            event -> mSwipe.add(event.getActionMasked() + "@" + Math.round(event.getRawX())));

    private Runnable event(int action, float x, float y, long time) {
        MotionEvent event = MotionEvent.obtain(0, time, action, x, y, 0);
        try {
            return mJudge.onEvent(event);
        } finally {
            event.recycle();
        }
    }

    @Test public void thePagesGetTheWholeSwipeFromItsDownInOrder() {
        assertNull(event(MotionEvent.ACTION_DOWN, 500, 20, 0));
        Runnable take = event(MotionEvent.ACTION_MOVE, 460, 21, 20);
        assertNotNull(take);
        new android.os.Handler(Looper.getMainLooper()).post(take); // as EdgeSwipeMonitor does
        assertNull(event(MotionEvent.ACTION_MOVE, 300, 22, 40));
        assertNull(event(MotionEvent.ACTION_UP, 250, 22, 60));
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(List.of("0@500", "2@460", "2@300", "1@250"), mSwipe);
    }

    @Test public void aTapAndASwipeDownNeverReachThePages() {
        event(MotionEvent.ACTION_DOWN, 500, 20, 0);
        assertNull(event(MotionEvent.ACTION_UP, 500, 20, 50));
        event(MotionEvent.ACTION_DOWN, 500, 20, 100);
        assertNull(event(MotionEvent.ACTION_MOVE, 505, 90, 120));
        assertNull(event(MotionEvent.ACTION_UP, 505, 200, 160));
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(mSwipe.isEmpty());
    }
}

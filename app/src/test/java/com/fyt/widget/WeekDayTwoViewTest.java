package com.fyt.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.Looper;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.android.launcher66.TestLauncherApplication;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.time.Duration;

/**
 * The week day of the widget bar after hours of time ticks (round 32: the launcher slowed down after hours). Every
 * minute TimeUpdateReceiver calls setDateTwo(), also while the launcher draws nothing; once it is drawn again there
 * is one fit, and the frames after it start none, because the view leaves no listener behind.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class WeekDayTwoViewTest {

    private ActivityController<Activity> mController;

    /** Runs what is posted and the frames, as a launcher in front would. */
    private static void idle() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100));
    }

    private WeekDayTwo attach() {
        mController = Robolectric.buildActivity(Activity.class).setup();
        Activity activity = mController.get();
        LinearLayout parent = new LinearLayout(activity);
        parent.setOrientation(LinearLayout.VERTICAL);
        WeekDayTwo day = new WeekDayTwo(activity);
        parent.addView(day, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        activity.setContentView(parent, new ViewGroup.LayoutParams(300, 120));
        idle();
        assertEquals("the parent is laid out", 120, parent.getHeight());
        return day;
    }

    @After
    public void close() {
        if (mController != null) {
            mController.pause().stop().destroy();
        }
    }

    @Test
    public void twoHoursOfTicksWithoutAFrameGiveOneFitAndLeaveNoListener() {
        WeekDayTwo day = attach();
        assertEquals("the fit after the attach", 1, day.fitsDone());
        assertTrue("the fit gave the text a size", day.getTextSize() > 0f);

        day.setText(""); // the next call brings another text, as at midnight
        for (int i = 0; i < 120; i++) {
            day.setDateTwo(); // two hours of time ticks while another app is in front
        }
        idle();
        assertEquals("one fit for the new text", 2, day.fitsDone());

        for (int i = 0; i < 3; i++) {
            day.getViewTreeObserver().dispatchOnPreDraw();
            day.invalidate();
        }
        idle();
        assertEquals("the frames after it start no fit", 2, day.fitsDone());
    }

    @Test
    public void ticksWithTheSameDayStartNoFit() {
        WeekDayTwo day = attach();
        for (int i = 0; i < 60; i++) {
            day.setDateTwo();
        }
        idle();
        assertEquals(1, day.fitsDone());
    }

    @Test
    public void aDetachedWeekDayLeavesNothingWaiting() {
        WeekDayTwo day = attach();
        ViewGroup parent = (ViewGroup) day.getParent();
        day.setText("");
        day.setDateTwo(); // a fit waits in the queue
        parent.removeView(day);
        idle();
        assertEquals("the fit waiting at the detach never runs", 1, day.fitsDone());
        assertNull("no static reference to a detached view", WeekDayTwo.getWeekDayTwo());
    }
}

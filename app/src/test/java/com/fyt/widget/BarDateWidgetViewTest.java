package com.fyt.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;

import androidx.preference.PreferenceManager;

import com.android.launcher66.BarDate.Part;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.settings.Keys;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.time.Duration;
import java.util.Calendar;
import java.util.TimeZone;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "en-rUS")
public class BarDateWidgetViewTest {
    private ActivityController<Activity> controller;
    private BarDateWidget widget;
    private SharedPreferences prefs;

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100));
    }

    @Before
    public void attach() {
        controller = Robolectric.buildActivity(Activity.class).setup();
        Activity activity = controller.get();
        prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).commit();
        widget = new BarDateWidget(activity, null);
        activity.setContentView(widget, new ViewGroup.LayoutParams(300, 120));
        idle();
        assertEquals(120, widget.getHeight());
    }

    @After
    public void close() {
        controller.pause().stop().destroy();
    }

    @Test
    public void twoHoursOfTicksWithoutAFrameGiveOneFitAndLeaveNoListener() {
        BarDateLine day = widget.findViewById(R.id.curWeek);
        assertEquals(1, day.fitsDone());
        assertTrue(day.getTextSize() > 0f);
        day.setText("");
        for (int i = 0; i < 120; i++) BarDateWidget.refreshAll();
        idle();
        assertEquals(2, day.fitsDone());
        for (int i = 0; i < 3; i++) {
            day.getViewTreeObserver().dispatchOnPreDraw();
            day.invalidate();
        }
        idle();
        assertEquals(2, day.fitsDone());
    }

    @Test
    public void ticksWithTheSameDayStartNoFit() {
        BarDateLine day = widget.findViewById(R.id.curWeek);
        for (int i = 0; i < 60; i++) BarDateWidget.refreshAll();
        idle();
        assertEquals(1, day.fitsDone());
    }

    @Test
    public void aDetachedWidgetLeavesNothingWaiting() {
        BarDateLine day = widget.findViewById(R.id.curWeek);
        day.setText("");
        BarDateWidget.refreshAll();
        ((ViewGroup) widget.getParent()).removeView(widget);
        day.setText("");
        BarDateWidget.refreshAll();
        idle();
        assertEquals(1, day.fitsDone());
        assertEquals("", day.getText().toString());
    }

    @Test
    public void orderAndTimeFormatsFollowTheSettingsAndOnlySelectedLinesTakeSpace() {
        assertEquals(2, widget.getChildCount());
        assertEquals(R.id.date, widget.getChildAt(0).getId());
        assertEquals(R.id.curWeek, widget.getChildAt(1).getId());
        prefs.edit().putString(Keys.BAR_DATE_LINES, "time,-weekday,date").commit();
        idle();
        assertEquals(2, widget.getChildCount());
        assertEquals(R.id.bar_widget_time, widget.getChildAt(0).getId());
        assertEquals(R.id.date, widget.getChildAt(1).getId());
        BarDateLine clock = widget.findViewById(R.id.bar_widget_time);
        TimeZone utc = TimeZone.getTimeZone("UTC");
        Calendar now = Calendar.getInstance(utc);
        now.set(2026, Calendar.DECEMBER, 16, 15, 8, 24);
        clock.update(now.getTime(), utc);
        assertEquals("15:08", clock.getText().toString());
        prefs.edit().putString(Keys.BAR_DATE_LINES, "-weekday,-date,time")
                .putString(Keys.BAR_TIME_FORMAT, "hh:mm:ss a").commit();
        idle();
        assertEquals(1, widget.getChildCount());
        clock = widget.findViewById(R.id.bar_widget_time);
        assertEquals(120, clock.getHeight());
        clock.update(now.getTime(), utc);
        assertEquals("03:08:24 PM", clock.getText().toString());
        clock.update(now.getTime(), TimeZone.getTimeZone("GMT+02:00"));
        assertEquals("05:08:24 PM", clock.getText().toString());
    }

    @Test
    public void secondsTickOnlyWhileTheClockIsVisible() {
        prefs.edit().putString(Keys.BAR_DATE_LINES, "time,-date,-weekday")
                .putString(Keys.BAR_TIME_FORMAT, "HH:mm:ss").commit();
        // The test activity has no visible window. Deliver the framework's visibility callbacks explicitly.
        widget.onVisibilityAggregated(true);
        idle();
        BarDateLine clock = widget.findViewById(R.id.bar_widget_time);
        clock.setText("");
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1100));
        assertFalse(clock.getText().toString().isEmpty());
        widget.onVisibilityAggregated(false);
        clock.setText("");
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1100));
        assertEquals("", clock.getText().toString());
        widget.onVisibilityAggregated(true);
        idle();
        assertFalse(clock.getText().toString().isEmpty());
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "pl-rPL")
    public void everyFormatFitsWithPolishNamesAndLargeText() {
        prefs.edit().putString(Keys.BAR_DATE_LINES, "date,weekday,time")
                .putBoolean(Keys.WIDGET_BAR_LARGE_TEXT, true).commit();
        TimeZone utc = TimeZone.getTimeZone("UTC");
        Calendar sample = Calendar.getInstance(utc);
        sample.set(2026, Calendar.SEPTEMBER, 23, 23, 58, 50);
        for (Part part : Part.values()) {
            for (String pattern : part.patterns) {
                prefs.edit().putString(part.formatKey, pattern).commit();
                for (int i = 0; i < 3; i++) {
                    BarDateLine line = (BarDateLine) widget.getChildAt(i);
                    line.update(sample.getTime(), utc);
                }
                checkBounds(44, 49);
            }
        }
        BarDateLine weekday = widget.findViewById(R.id.curWeek);
        assertEquals("środa", weekday.getText().toString());
        BarDateLine date = widget.findViewById(R.id.date);
        assertEquals("23 września 2026", date.getText().toString());
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void threeLongLinesFitNarrowAndShortBarsAndGrowBack() {
        prefs.edit().putString(Keys.BAR_DATE_LINES, "weekday,time,date")
                .putString(Keys.BAR_DATE_FORMAT, "d MMMM yyyy")
                .putString(Keys.BAR_WEEKDAY_FORMAT, "EEEE")
                .putString(Keys.BAR_TIME_FORMAT, "hh:mm:ss a").commit();
        idle();
        assertEquals(3, widget.getChildCount());
        checkBounds(44, 49);
        BarDateLine date = widget.findViewById(R.id.date);
        float narrow = date.getTextSize();
        checkBounds(260, 120);
        assertTrue(date.getTextSize() > narrow);
        checkBounds(88, 30);
    }

    private void checkBounds(int width, int height) {
        widget.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        widget.layout(0, 0, width, height);
        int bottom = 0;
        for (int i = 0; i < widget.getChildCount(); i++) {
            BarDateLine line = (BarDateLine) widget.getChildAt(i);
            assertNotNull(line.getLayout());
            assertTrue(line.getTop() >= bottom);
            assertTrue(line.getHeight() > 0 && line.getBottom() <= height);
            assertEquals(1, line.getLineCount());
            assertEquals(0, line.getLayout().getEllipsisCount(0));
            assertTrue(line.getLayout().getLineWidth(0) <= line.getWidth());
            assertTrue(line.getLayout().getHeight() <= line.getHeight());
            bottom = line.getBottom();
        }
    }
}

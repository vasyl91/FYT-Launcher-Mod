package com.fyt.widget;

import static org.junit.Assert.*;

import android.app.Activity;
import android.os.Handler;
import android.view.View;
import android.widget.FrameLayout;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.TestLauncherApplication;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class WidgetLifetimeTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Test public void theTimeReceiverOnlySeesAttachedWidgets() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        activity.setContentView(root);
        View[] views = {new Clock(activity), new Date(activity), new WeekDay(activity),
                new Year(activity), new Month(activity), new Day(activity), new Modulation(activity)};
        for (View widget : registered()) assertNull(widget);
        for (View widget : views) root.addView(widget);
        assertArrayEquals(views, registered());
        Clock replacement = new Clock(activity);
        root.addView(replacement);
        root.removeView(views[0]);
        assertSame(replacement, Clock.getClock());
        root.removeAllViews();
        for (View widget : registered()) assertNull(widget);
    }

    private View[] registered() {
        return new View[]{Clock.getClock(), Date.getDate(), WeekDay.getWeekDay(),
                Year.getYear(), Month.getMonth(), Day.getDay(), Modulation.getModulation()};
    }

    @Test public void aClockInflatedButNeverAddedDoesNotKeepPostingTicks() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        activity.setContentView(root);
        DigitClock clock = new DigitClock(activity);
        Handler handler = ReflectionHelpers.getField(clock, "timeHandler");
        Runnable tick = ReflectionHelpers.getField(clock, "timeRunnable");
        assertFalse(handler.hasCallbacks(tick));
        for (int i = 0; i < 2; i++) {
            root.addView(clock);
            assertTrue(handler.hasCallbacks(tick));
            root.removeView(clock);
            assertFalse(handler.hasCallbacks(tick));
        }
    }

    @Test public void theFytListDoesNotShareItsAdapterOrAccumulateRowsAcrossActivities() {
        AppListView first = new AppListView(Robolectric.buildActivity(Activity.class).setup().get());
        AppListView second = new AppListView(Robolectric.buildActivity(Activity.class).setup().get());
        assertNotSame(first.getAdapter(), second.getAdapter());
        assertEquals(AppListView.StringId_Action.length, first.getCount());
        assertEquals(first.getCount(), second.getCount());
    }
}

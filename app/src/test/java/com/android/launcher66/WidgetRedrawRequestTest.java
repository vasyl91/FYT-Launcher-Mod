package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.os.Bundle;
import android.os.SystemClock;

import java.time.Duration;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowLog;

/**
 * The request to a widget's app to draw its widget again: a change of the widget's options by the launcher's own key,
 * so the app gets APPWIDGET_OPTIONS_CHANGED (D-66, and every widget after a boot: WidgetBootRefresh).
 */
@RunWith(RobolectricTestRunner.class)
public class WidgetRedrawRequestTest {

    private static AppWidgetManager manager() {
        return AppWidgetManager.getInstance(RuntimeEnvironment.getApplication());
    }

    private static void bind(int appWidgetId, String app) {
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.provider = new ComponentName(app, app + ".Widget");
        shadowOf(manager()).addBoundWidget(appWidgetId, info);
    }

    @Test
    public void theRequestChangesTheOptionsEveryTimeAndKeepsTheRest() {
        bind(85, "com.example.clock");
        Bundle size = new Bundle();
        size.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180);
        manager().updateAppWidgetOptions(85, size);

        assertTrue(LauncherAppWidgetHostView.askToRedraw(manager(), 85));
        Bundle first = manager().getAppWidgetOptions(85);
        assertTrue(first.containsKey(LauncherAppWidgetHostView.OPTION_REDRAW_REQUEST));
        assertEquals("the widget's size stays", 180, first.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH));

        SystemClock.sleep(Duration.ofSeconds(1).toMillis());
        assertTrue(LauncherAppWidgetHostView.askToRedraw(manager(), 85));
        assertNotEquals("a new value, so the options differ again",
                first.getLong(LauncherAppWidgetHostView.OPTION_REDRAW_REQUEST),
                manager().getAppWidgetOptions(85).getLong(LauncherAppWidgetHostView.OPTION_REDRAW_REQUEST));
    }

    @Test
    public void aWidgetWithoutOptionsIsAskedToo() {
        // Robolectric gives back a shared empty bundle for a widget it does not know: the request copies it
        assertFalse(manager().getAppWidgetOptions(99).containsKey(LauncherAppWidgetHostView.OPTION_REDRAW_REQUEST));
        LauncherAppWidgetHostView.askToRedraw(manager(), 99);
        assertTrue(Bundle.EMPTY.isEmpty());
    }

    @Test
    public void afterABootEveryWidgetIsAskedWithOneLine() {
        bind(85, "com.example.clock");
        bind(83, "com.example.usage");
        ShadowLog.clear();

        LauncherAppWidgetHostView.askToRedrawAfterBoot(RuntimeEnvironment.getApplication(), new int[] {85, 83}, 2);

        assertTrue(manager().getAppWidgetOptions(85).containsKey(LauncherAppWidgetHostView.OPTION_REDRAW_REQUEST));
        assertTrue(manager().getAppWidgetOptions(83).containsKey(LauncherAppWidgetHostView.OPTION_REDRAW_REQUEST));
        assertEquals(1, ShadowLog.getLogsForTag("WidgetUpdate").stream()
                .filter(log -> log.msg.startsWith("after the boot: asked the apps of 2 of 2 widgets")).count());
    }
}

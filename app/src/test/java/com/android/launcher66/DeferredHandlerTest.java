package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;
import android.view.Choreographer;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowChoreographer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class DeferredHandlerTest {
    @Test public void visiblePageGetsAFrameBeforeOtherPagesAndFinishRunsLast() {
        ShadowChoreographer.setPaused(true);
        DeferredHandler queue = new DeferredHandler();
        List<String> events = new ArrayList<>();
        queue.post(() -> {
            events.add("visible");
            queue.yieldToFrame();
            Choreographer.getInstance().postFrameCallback(time -> events.add("frame"));
        });
        queue.post(() -> {
            events.add("allow app list");
            queue.post(() -> events.add("bind app list"));
        });
        queue.post(() -> events.add("other"));
        queue.post(() -> events.add("finish"));
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(List.of("visible"), events);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(64));
        assertEquals(List.of("visible", "frame", "allow app list", "other", "finish", "bind app list"), events);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        assertEquals(6, events.size());
    }

    @Test public void aCancelledBindCannotResumeAfterItsReplacement() {
        ShadowChoreographer.setPaused(true);
        DeferredHandler queue = new DeferredHandler();
        List<String> events = new ArrayList<>();
        queue.post(queue::yieldToFrame, 1);
        queue.post(() -> events.add("cancelled"), 1);
        shadowOf(Looper.getMainLooper()).idle();
        queue.cancelAllRunnablesOfType(1);
        queue.post(() -> events.add("replacement"), 1);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
        assertEquals(List.of("replacement"), events);
    }
}

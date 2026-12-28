package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;
import android.os.SystemClock;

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
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Test public void gapIncludesOnlyTheTimeWaitingAtTheHeadOfTheQueue() {
        DeferredHandler queue = new DeferredHandler();
        Object load = new Object();
        var first = new DeferredHandler.BatchTiming();
        var second = new DeferredHandler.BatchTiming();
        long start = SystemClock.uptimeMillis();
        queue.post(new DeferredHandler.ShortcutBatch(load, true, () -> {}, first));
        queue.post(new DeferredHandler.ShortcutBatch(load, true, () -> {}, second));
        org.robolectric.shadows.ShadowSystemClock.advanceBy(Duration.ofMillis(12));
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(" beforeSchedule=2 dispatchWait=12 beforeBind=3", first.summary(start - 2, start + 15));
        assertEquals(" beforeSchedule=0 dispatchWait=0 beforeBind=0", second.summary(start + 12, start + 12));
    }

    @Test public void frameTimeoutResumesQueueWithoutSignallingARealFrame() {
        ShadowChoreographer.setPaused(true);
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(400));
        DeferredHandler queue = new DeferredHandler();
        List<String> events = new ArrayList<>();
        queue.post(() -> queue.yieldToFrame(() -> events.add("frame")));
        queue.post(() -> events.add("resumed"));
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
        assertEquals(List.of("resumed"), events);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
        assertEquals(List.of("resumed"), events);
    }

    @Test public void quickHiddenShortcutsCanShareOnlyOneTurnOfTheSameLoad() {
        for (String mode : List.of("quick", "slow", "folder", "reload", "cancel")) {
            DeferredHandler queue = new DeferredHandler();
            Object load = new Object();
            List<String> events = new ArrayList<>();
            queue.post(new DeferredHandler.ShortcutBatch(load, true, () -> {
                events.add("one");
                if ("slow".equals(mode)) android.os.SystemClock.sleep(4);
                if ("cancel".equals(mode)) queue.cancelAllRunnablesOfType(2);
                new android.os.Handler(Looper.getMainLooper()).post(() -> events.add("other work"));
            }), 2);
            queue.post(new DeferredHandler.ShortcutBatch("reload".equals(mode) ? new Object() : load,
                    !"folder".equals(mode), () -> events.add("two")), 2);
            queue.post(new DeferredHandler.ShortcutBatch(load, true, () -> events.add("three")), 2);
            queue.post(() -> events.add("widget"));
            shadowOf(Looper.getMainLooper()).idle();
            List<String> expected = switch (mode) {
                case "quick" -> List.of("one", "two", "other work", "three", "widget");
                case "cancel" -> List.of("one", "other work", "widget");
                default -> List.of("one", "other work", "two", "three", "widget");
            };
            assertEquals(mode, expected, events);
        }
    }

    @Test public void readyListCanBindBetweenWidgetsWhileTheBarRefreshStillWaits() throws Exception {
        DeferredHandler queue = new DeferredHandler();
        LauncherModel.DrawerDelivery drawer = new LauncherModel.DrawerDelivery();
        List<String> events = new ArrayList<>();
        queue.post(() -> events.add("shortcuts"));
        queue.post(() -> {
            drawer.deliverIfReady();
            events.add("widget");
        });
        queue.post(() -> {
            drawer.deliverIfReady();
            events.add("home");
        });
        Thread worker = new Thread(() -> drawer.publish(queue, () -> events.add("apps"), () -> events.add("bars")));
        worker.start();
        worker.join();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(List.of("shortcuts", "apps", "widget", "home", "bars"), events);
    }

    @Test public void onlyTheLastHiddenBatchGoesFirstAndNeverWaitsForWidgets() {
        for (boolean last : new boolean[]{true, false}) {
            for (boolean open : new boolean[]{true, false}) {
                DeferredHandler queue = new DeferredHandler();
                LauncherModel.DrawerDelivery drawer = new LauncherModel.DrawerDelivery();
                List<String> events = new ArrayList<>();
                queue.post(() -> {
                    drawer.deliverBeforeBatch(last, open);
                    events.add("shortcuts");
                    drawer.deliverIfReady();
                });
                queue.post(() -> events.add("widget"));
                drawer.publish(queue, () -> events.add("drawer"), () -> events.add("bars"));
                shadowOf(Looper.getMainLooper()).idle();
                assertEquals(last && !open ? List.of("shortcuts", "drawer", "widget", "bars")
                        : List.of("drawer", "shortcuts", "widget", "bars"), events);
            }
        }
    }

    @Test public void listPublishedInGapIsTakenBeforeExpensiveNextBatch() {
        DeferredHandler queue = new DeferredHandler();
        LauncherModel.DrawerDelivery drawer = new LauncherModel.DrawerDelivery();
        List<String> events = new ArrayList<>();
        queue.post(() -> {
            events.add("first");
            drawer.deliverIfReady();
        });
        queue.post(() -> drawer.publish(queue, () -> events.add("apps"), () -> events.add("bars")));
        queue.post(() -> {
            drawer.deliverIfReady();
            events.add("folders");
            drawer.deliverIfReady();
        });
        queue.post(() -> events.add("widgets"));
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(List.of("first", "apps", "folders", "widgets", "bars"), events);
    }

    @Test public void listPublishedDuringShortcutsDoesNotWaitForWidgetsOrRepeatAtFinish() {
        DeferredHandler queue = new DeferredHandler();
        LauncherModel.DrawerDelivery drawer = new LauncherModel.DrawerDelivery();
        List<String> events = new ArrayList<>();
        for (String batch : List.of("one", "two", "three", "four")) {
            queue.post(() -> {
                events.add(batch);
                if (batch.equals("two")) {
                    drawer.publish(queue, () -> events.add("apps"), () -> events.add("bars"));
                }
                drawer.deliverIfReady();
            });
        }
        queue.post(() -> {
            drawer.deliverIfReady();
            events.add("widget");
        });
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(List.of("one", "two", "apps", "three", "four", "widget", "bars"), events);
    }

    @Test public void aLateListUsesTheNormalQueueAndCannotLeakIntoAnotherLoad() {
        DeferredHandler queue = new DeferredHandler();
        List<String> events = new ArrayList<>();
        LauncherModel.DrawerDelivery drawer = new LauncherModel.DrawerDelivery();
        drawer.deliverIfReady();
        queue.post(() -> events.add("home"));
        drawer.publish(queue, () -> events.add("apps"), () -> events.add("bars"));
        new LauncherModel.DrawerDelivery().deliverIfReady();
        assertEquals(List.of(), events);
        shadowOf(Looper.getMainLooper()).idle();
        drawer.deliverIfReady();
        assertEquals(List.of("home", "apps", "bars"), events);
    }

    @Test public void firstBatchUsesItsOwnMessageAfterFrameRelease() {
        for (String mode : List.of("ready", "replacement", "widget", "cancel")) {
            DeferredHandler queue = new DeferredHandler();
            List<String> events = new ArrayList<>();
            Object load = new Object();
            queue.post(() -> {
                events.add("release");
                new android.os.Handler(Looper.getMainLooper()).post(() -> events.add("other work"));
                if (mode.equals("cancel")) queue.cancelAllRunnablesOfType(2);
            });
            if (mode.equals("widget")) queue.post(() -> events.add("widget"));
            queue.post(new DeferredHandler.ShortcutBatch(mode.equals("replacement") ? new Object() : load,
                    false, () -> events.add("first")), 2);
            queue.post(new DeferredHandler.ShortcutBatch(load, true, () -> events.add("second")), 2);
            queue.post(() -> events.add("finish"));
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals(mode, switch (mode) {
                case "ready" -> List.of("release", "other work", "first", "second", "finish");
                case "widget" -> List.of("release", "other work", "widget", "first", "second", "finish");
                case "cancel" -> List.of("release", "other work", "finish");
                default -> List.of("release", "other work", "first", "second", "finish");
            }, events);
        }
    }

    @Test public void visiblePageGetsAFrameBeforeOtherPagesAndFinishRunsLast() {
        ShadowChoreographer.setPaused(true);
        DeferredHandler queue = new DeferredHandler();
        List<String> events = new ArrayList<>();
        queue.post(() -> {
            events.add("visible");
            queue.yieldToFrame(() -> events.add("frame"));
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

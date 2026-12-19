package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.Looper;
import android.view.View;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.util.ReflectionHelpers;

/**
 * The wallpaper-only home's view knows whether its window is shown and has drawn since: the home hands off at the
 * unlock only then (DirectBootPlan.handOffNow), so the wallpaper stays on the screen until the next home draws.
 * The window is shown and hidden as the system does it (the app's visibility; the lock screen hides it); a frame is
 * the renderer's callback, which the test stands in for, as Robolectric's renderer commits none.
 */
@RunWith(RobolectricTestRunner.class)
public class LockedHomeViewTest {

    private static final Duration FRAME = Duration.ofMillis(100);

    /** As the system shows or hides an activity's window (ViewRootImpl.dispatchAppVisibility). */
    static void setAppVisible(View view, boolean visible) {
        Object root = ReflectionHelpers.callInstanceMethod(view, "getViewRootImpl");
        ReflectionHelpers.callInstanceMethod(root, "dispatchAppVisibility",
                ReflectionHelpers.ClassParameter.from(boolean.class, visible));
        shadowOf(Looper.getMainLooper()).idleFor(FRAME);
    }

    private static LockedHomeView viewIn(ActivityController<Activity> controller) {
        LockedHomeView view = new LockedHomeView(controller.get());
        controller.get().setContentView(view);
        shadowOf(Looper.getMainLooper()).idleFor(FRAME);
        return view;
    }

    @Test
    public void aShownWindowCountsItsFrameAndHidingItForgetsTheFrame() {
        ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup();
        LockedHomeView view = viewIn(controller);
        AtomicInteger frames = new AtomicInteger();
        view.setOnFrameShown(frames::incrementAndGet);

        setAppVisible(view, true);
        assertTrue("shown", view.isWindowShown());
        assertFalse("not drawn before a frame", view.drewSinceShown());
        int heard = frames.get();
        view.onFrameCommitted(view.shownGeneration());
        assertTrue("drawn", view.drewSinceShown());
        assertEquals("the listener heard of the frame", heard + 1, frames.get());

        // The lock screen hides it
        setAppVisible(view, false);
        assertFalse(view.isWindowShown());
        assertFalse(view.drewSinceShown());

        // Shown again: not drawn until its next frame, and a frame asked for before does not count
        int before = view.shownGeneration();
        setAppVisible(view, true);
        assertTrue(view.isWindowShown());
        view.onFrameCommitted(before);
        assertFalse("a frame asked for while hidden is not this one", view.drewSinceShown());
        view.onFrameCommitted(view.shownGeneration());
        assertTrue("drew after it was shown again", view.drewSinceShown());
        controller.pause().stop().destroy();
    }

    @Test
    public void theListenerHearsTheWindowShownAgain() {
        // The home starts its wait for a frame when its window is shown again after the lock screen
        ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup();
        LockedHomeView view = viewIn(controller);
        setAppVisible(view, false);
        AtomicInteger heard = new AtomicInteger();
        view.setOnFrameShown(heard::incrementAndGet);

        setAppVisible(view, true);
        assertEquals("heard once that it is shown", 1, heard.get());
        assertTrue(view.shownAt() >= 0);
        assertFalse(view.drewSinceShown());
        // Hidden again: it is not told of that
        setAppVisible(view, false);
        assertEquals(1, heard.get());
        controller.pause().stop().destroy();
    }

    @Test
    public void aViewWithoutAWindowIsNotShown() {
        ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup();
        LockedHomeView view = new LockedHomeView(controller.get());
        shadowOf(Looper.getMainLooper()).idleFor(FRAME);
        assertFalse(view.isWindowShown());
        view.onFrameCommitted(view.shownGeneration());
        assertFalse("no frame counts without a shown window", view.drewSinceShown());
        controller.pause().stop().destroy();
    }

    @Test
    public void noListenerAfterItWasRemoved() {
        ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup();
        LockedHomeView view = viewIn(controller);
        AtomicInteger frames = new AtomicInteger();
        view.setOnFrameShown(frames::incrementAndGet);
        view.setOnFrameShown(null);
        setAppVisible(view, true);
        view.onFrameCommitted(view.shownGeneration());
        assertEquals(0, frames.get());
        controller.pause().stop().destroy();
    }
}

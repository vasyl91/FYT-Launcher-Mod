package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.SeekBar;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * The position slider takes the touches that begin on its track or its knob at once and keeps them until the
 * finger is lifted; a touch beside it, or on a slider that cannot be moved, is not its own. The pager does not
 * start to scroll, nor intercept, while the slider has the touch, also when the pager is still settling.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class PositionSeekBarTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final int W = 800;
    private static final int H = 60;

    /** A parent that remembers that it was told not to intercept. */
    private static final class Parent extends FrameLayout {
        boolean disallowed;

        Parent(Context context) {
            super(context);
        }

        @Override
        public void requestDisallowInterceptTouchEvent(boolean disallow) {
            disallowed = disallow;
            super.requestDisallowInterceptTouchEvent(disallow);
        }
    }

    private int startedTracking;
    private int stoppedTracking;

    @After
    public void clean() throws Exception {
        TouchOwner.reset();
        setAppState(null, null);
    }

    /**
     * A PagedView asks LauncherAppState for the preferences it listens to when it is made. The tests never make a real
     * LauncherAppState (it opens the databases and registers receivers): this puts an empty one in place, and takes it
     * away again after the test.
     */
    private static void installBareAppState(Context app) throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        java.lang.reflect.Field theUnsafe = unsafeClass.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Object bare = unsafeClass.getMethod("allocateInstance", Class.class)
                .invoke(theUnsafe.get(null), LauncherAppState.class);
        setAppState(bare, app);
    }

    private static void setAppState(Object instance, Context app) throws Exception {
        java.lang.reflect.Field instanceField = LauncherAppState.class.getDeclaredField("INSTANCE");
        instanceField.setAccessible(true);
        instanceField.set(null, instance);
        java.lang.reflect.Field contextField = LauncherAppState.class.getDeclaredField("sContext");
        contextField.setAccessible(true);
        contextField.set(null, app);
    }

    private PositionSeekBar slider(Parent parent) {
        Context context = parent.getContext();
        PositionSeekBar slider = new PositionSeekBar(context);
        slider.setProgressDrawable(context.getDrawable(R.drawable.music_position_track));
        slider.setMax(PositionSlider.MAX);
        slider.setProgress(0);
        PositionSliderLook.size(slider, H);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                startedTracking++;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                stoppedTracking++;
            }
        });
        parent.addView(slider, new ViewGroup.LayoutParams(W, H));
        slider.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        slider.layout(0, 0, W, H);
        return slider;
    }

    private static MotionEvent event(int action, float x, float y) {
        long now = SystemClock.uptimeMillis();
        return MotionEvent.obtain(now, now, action, x, y, 0);
    }

    @Test
    public void aTouchOnTheTrackIsTakenAtOnceWithoutWaitingForTheSlop() {
        Parent parent = new Parent(RuntimeEnvironment.getApplication());
        PositionSeekBar slider = slider(parent);
        // the middle of the line, away from the knob (which is at the left end: progress 0)
        assertTrue(slider.dispatchTouchEvent(event(MotionEvent.ACTION_DOWN, 400f, H / 2f)));
        assertEquals("the slider tracks from the first pixel", 1, startedTracking);
        assertTrue(parent.disallowed);
        assertTrue(TouchOwner.claimed());
        assertEquals("the slider's value is where the finger is", PositionSlider.MAX / 2, slider.getProgress(), 40);
        assertTrue(slider.dispatchTouchEvent(event(MotionEvent.ACTION_UP, 400f, H / 2f)));
        assertEquals(1, stoppedTracking);
        assertFalse(TouchOwner.claimed());
    }

    @Test
    public void aTouchInTheRowBeyondTheTrackAndTheKnobIsNotTheSliders() {
        Parent parent = new Parent(RuntimeEnvironment.getApplication());
        PositionSeekBar slider = slider(parent);
        assertFalse(slider.dispatchTouchEvent(event(MotionEvent.ACTION_DOWN, 400f, 1f)));
        assertFalse(slider.dispatchTouchEvent(event(MotionEvent.ACTION_DOWN, 400f, H - 1f)));
        assertEquals(0, startedTracking);
        assertFalse(parent.disallowed);
        assertFalse(TouchOwner.claimed());
    }

    @Test
    public void aSliderThatOnlyShowsThePositionTakesNoTouch() {
        Parent parent = new Parent(RuntimeEnvironment.getApplication());
        PositionSeekBar slider = slider(parent);
        slider.setEnabled(false);
        assertFalse(slider.dispatchTouchEvent(event(MotionEvent.ACTION_DOWN, 400f, H / 2f)));
        assertFalse(TouchOwner.claimed());
        assertFalse(TouchOwner.wants(400f, H / 2f));
    }

    @Test
    public void theSliderOnAWindowIsWantedAtItsPlaceAndNotElsewhere() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Parent parent = new Parent(activity);
        activity.setContentView(parent, new ViewGroup.LayoutParams(W, H));
        PositionSeekBar slider = slider(parent);
        parent.layout(0, 0, W, H);
        int[] at = new int[2];
        slider.getLocationOnScreen(at);
        assertTrue("on the line", TouchOwner.wants(at[0] + 400f, at[1] + H / 2f));
        assertFalse("beside the line, in the row", TouchOwner.wants(at[0] + 400f, at[1] + 1f));
        assertFalse("below the slider", TouchOwner.wants(at[0] + 400f, at[1] + H + 200f));
    }

    @Test
    public void thePagerLeavesAnyTouchAloneWhileTheSliderHasIt() throws Exception {
        installBareAppState(RuntimeEnvironment.getApplication());
        PagerForTest pager = new PagerForTest(RuntimeEnvironment.getApplication());
        pager.addView(new View(pager.getContext()), new ViewGroup.LayoutParams(W, H));
        pager.setScrolling();
        TouchOwner.claim(new View(pager.getContext()));
        // a move that the pager would have intercepted as it is scrolling
        assertFalse(pager.onInterceptTouchEvent(event(MotionEvent.ACTION_MOVE, 100f, 100f)));
        TouchOwner.reset();
        assertTrue(pager.onInterceptTouchEvent(event(MotionEvent.ACTION_MOVE, 100f, 100f)));
    }

    @Test
    public void paneAndPageStayTogetherAcrossBothEndsOfTheLoop() throws Exception {
        installBareAppState(RuntimeEnvironment.getApplication());
        PagerForTest pager = new PagerForTest(RuntimeEnvironment.getApplication());
        pager.circular = true;
        pager.setDataIsReady();
        for (int i = 0; i < 3; i++) {
            pager.addView(new View(pager.getContext()), new PagedView.LayoutParams(W, H));
        }
        pager.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        pager.layout(0, 0, W, H);
        int last = pager.getScrollForPage(2);
        assertEquals(2 * W, last);
        for (int travelled = 1; travelled <= W; travelled++) {
            assertEquals(travelled, pager.pageOffsetForPane(0, -travelled, W));
            assertEquals(travelled - W, pager.pageOffsetForPane(2, -travelled, W));
            assertEquals(-travelled, pager.pageOffsetForPane(2, last + travelled, W));
            assertEquals(W - travelled, pager.pageOffsetForPane(0, last + travelled, W));
        }
        assertEquals(pager.pageOffsetForPane(2, -W, W), pager.pageOffsetForPane(2, last, W));
        assertEquals(pager.pageOffsetForPane(0, last + W, W), pager.pageOffsetForPane(0, 0, W));
        pager.circular = false;
        assertEquals(0, pager.pageOffsetForPane(0, -W / 2, W));
        assertEquals(0, pager.pageOffsetForPane(2, last + W / 2, W));
    }

    @Test
    public void overviewFreeScrollWrapsDragsAndMultiPageFlingsAndKeepsTheNearestRealPage() throws Exception {
        installBareAppState(RuntimeEnvironment.getApplication());
        PagerForTest pager = new PagerForTest(RuntimeEnvironment.getApplication());
        pager.setDataIsReady();
        for (int i = 0; i < 3; i++) {
            pager.addView(new View(pager.getContext()), new PagedView.LayoutParams(W, H));
        }
        pager.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        pager.layout(0, 0, W, H);
        pager.setScaleX(.58f);
        pager.enableFreeScroll();
        pager.scrollTo(-W, 0);
        assertEquals(0, pager.getScrollX());
        pager.circular = true;
        pager.scrollBy(-W / 4, 0);
        assertEquals(-W / 4, pager.getScrollX());
        pager.scrollBy(-W / 2, 0);
        assertEquals(2, pager.getPageNearestToCenterOfScreen());
        pager.scrollBy(W, 0);
        assertEquals(0, pager.getPageNearestToCenterOfScreen());
        pager.scrollTo(9 * W, 0);
        assertEquals(0, pager.getScrollX());
        pager.scrollTo(-7 * W, 0);
        assertEquals(2 * W, pager.getScrollX());
        pager.disableFreeScroll(-1);
        assertEquals(2, pager.getNextPage());
    }

    /** A pager with nothing of its own, for the touch handling of PagedView. */
    private static final class PagerForTest extends PagedView {
        boolean circular;

        @Override protected boolean circularEnabled() {
            return circular && getChildCount() > 1;
        }

        PagerForTest(Context context) {
            super(context);
        }

        void setScrolling() {
            mTouchState = TOUCH_STATE_SCROLLING;
        }

        @Override
        public void syncPages() {
        }

        @Override
        public void syncPageItems(int page, boolean immediate) {
        }
    }
}

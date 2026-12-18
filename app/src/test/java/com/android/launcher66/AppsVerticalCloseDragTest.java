package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * A swipe down on the drawer's list, at its top, moves the drawer with the finger (D-145): from the move past the slop
 * the rest of the touch is the drawer's, and the lift says whether the swipe went far enough to close it. Where the
 * drawer cannot follow, the swipe closes it at the lift, as before.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class AppsVerticalCloseDragTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final class Drag implements AppsVerticalView.CloseDrag {
        boolean can = true;
        int begins;
        final List<Integer> actions = new ArrayList<>();
        float lastY;

        @Override
        public boolean begin(float rawY, long time) {
            begins++;
            return can;
        }

        @Override
        public void follow(MotionEvent event) {
            actions.add(event.getActionMasked());
            lastY = event.getRawY();
        }
    }

    private int mDismissed;

    private AppsVerticalView view(Drag drag) {
        Context context = RuntimeEnvironment.getApplication();
        AppsVerticalView view = new AppsVerticalView(context);
        view.setBinder(new AppsVerticalView.IconBinder() {
            @Override
            public View create(ViewGroup parent) {
                return new TextView(parent.getContext());
            }

            @Override
            public void bind(View icon, AppInfo info, AppsVerticalView.Host host) {
                ((TextView) icon).setText(info.title);
            }
        });
        List<AppInfo> apps = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            AppInfo info = new AppInfo();
            info.title = "App" + i;
            apps.add(info);
        }
        view.setGrid(4, 7);
        view.setApps(apps);
        view.setDismissListener(() -> mDismissed++);
        view.setCloseDrag(drag);
        view.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1400, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1000, 1400);
        return view;
    }

    /** The finger goes through the points, {@code millis} apart, and is lifted at the last one. */
    private static void touch(View view, long millis, float x, float... ys) {
        long down = SystemClock.uptimeMillis();
        view.dispatchTouchEvent(MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, x, ys[0], 0));
        for (int i = 1; i < ys.length; i++) {
            view.dispatchTouchEvent(MotionEvent.obtain(down, down + millis * i, MotionEvent.ACTION_MOVE, x, ys[i], 0));
        }
        view.dispatchTouchEvent(MotionEvent.obtain(down, down + millis * ys.length, MotionEvent.ACTION_UP, x,
                ys[ys.length - 1], 0));
    }

    @Test
    public void aSwipeDownFromTheTopMovesTheDrawerAndClosesItAtTheLift() {
        Drag drag = new Drag();
        AppsVerticalView view = view(drag);
        touch(view, 20, 500f, 200f, 260f, 400f, 600f, 800f);
        assertEquals(1, drag.begins);
        assertEquals(MotionEvent.ACTION_UP, (int) drag.actions.get(drag.actions.size() - 1));
        assertEquals(800f, drag.lastY, 0f);
        assertEquals("the drawer's own drag closes it, not the old swipe", 0, mDismissed);
    }

    @Test
    public void theFingerBackUpLeavesTheDrawerOpen() {
        Drag drag = new Drag();
        AppsVerticalView view = view(drag);
        touch(view, 20, 500f, 200f, 260f, 500f, 300f, 200f);
        assertEquals(1, drag.begins);
        assertTrue(drag.actions.contains(MotionEvent.ACTION_MOVE));
        assertEquals(MotionEvent.ACTION_UP, (int) drag.actions.get(drag.actions.size() - 1));
        assertEquals(200f, drag.lastY, 0f);
        assertEquals(0, mDismissed);
    }

    @Test
    public void whereTheDrawerCannotFollowTheSwipeClosesItAtTheLift() {
        Drag drag = new Drag();
        drag.can = false;
        AppsVerticalView view = view(drag);
        touch(view, 20, 500f, 200f, 260f, 400f, 600f, 800f);
        assertEquals("asked once a touch", 1, drag.begins);
        assertTrue(drag.actions.isEmpty());
        assertEquals(1, mDismissed);
    }

    /** An event at {@code rawY} on the screen, on a drawer that has gone {@code drawerMoved} px down with the finger. */
    private static MotionEvent onMovingDrawer(long down, long time, int action, float x, float rawY, float drawerMoved) {
        MotionEvent ev = MotionEvent.obtain(down, time, action, x, rawY, 0);
        ev.offsetLocation(0f, -drawerMoved);
        assertEquals("the screen's place stays", rawY, ev.getRawY(), 0f);
        return ev;
    }

    /**
     * The drawer goes down with the finger, so the finger stays at one place of the list while it goes down the screen:
     * the lift judges the way on the screen. Judged on the list's own coordinates the swipe never closed the drawer (the
     * owner's A55, 2026-12-15).
     */
    @Test
    public void theLiftJudgesTheWayOnTheScreenNotOnTheMovingDrawer() {
        Drag drag = new Drag();
        AppsVerticalView view = view(drag);
        long down = SystemClock.uptimeMillis();
        float[] raw = {200f, 260f, 400f, 600f, 800f};
        view.dispatchTouchEvent(onMovingDrawer(down, down, MotionEvent.ACTION_DOWN, 500f, raw[0], 0f));
        view.dispatchTouchEvent(onMovingDrawer(down, down + 20, MotionEvent.ACTION_MOVE, 500f, raw[1], 0f));
        for (int i = 2; i < raw.length; i++) {
            view.dispatchTouchEvent(onMovingDrawer(down, down + 20L * i, MotionEvent.ACTION_MOVE, 500f, raw[i],
                    raw[i] - raw[1]));
        }
        view.dispatchTouchEvent(onMovingDrawer(down, down + 20L * raw.length, MotionEvent.ACTION_UP, 500f,
                raw[raw.length - 1], raw[raw.length - 1] - raw[1]));
        assertEquals(1, drag.begins);
        assertEquals(800f, drag.lastY, 0f);
        assertEquals(0, mDismissed);
    }

    @Test
    public void aShortFlickCanFirstCrossTheSlopAtLiftOff() {
        Drag drag = new Drag();
        AppsVerticalView view = view(drag);
        long down = SystemClock.uptimeMillis();
        view.dispatchTouchEvent(onMovingDrawer(down, down, MotionEvent.ACTION_DOWN, 500, 200, 0));
        view.dispatchTouchEvent(onMovingDrawer(down, down + 20, MotionEvent.ACTION_UP, 500, 240, 0));
        assertEquals(1, drag.begins);
        assertEquals(List.of(MotionEvent.ACTION_UP), drag.actions);
        assertEquals(0, mDismissed);
    }

    @Test
    public void fallbackUsesHalfOfTheRootHeightAndTheLastBurstOfMotion() {
        Drag drag = new Drag();
        drag.can = false;
        AppsVerticalView view = view(drag);
        touch(view, 500, 500f, 200f, 900f);
        assertEquals(0, mDismissed);
        touch(view, 500, 500f, 200f, 901f);
        assertEquals(1, mDismissed);
        long down = SystemClock.uptimeMillis();
        view.dispatchTouchEvent(onMovingDrawer(down, down, MotionEvent.ACTION_DOWN, 500, 200, 0));
        view.dispatchTouchEvent(onMovingDrawer(down, down + 300, MotionEvent.ACTION_MOVE, 500, 300, 0));
        MotionEvent batch = onMovingDrawer(down, down + 480, MotionEvent.ACTION_MOVE, 500, 310, 0);
        batch.addBatch(down + 500, 500, 360, 1, 1, 0);
        view.dispatchTouchEvent(batch);
        view.dispatchTouchEvent(onMovingDrawer(down, down + 510, MotionEvent.ACTION_UP, 500, 360, 0));
        assertEquals(2, mDismissed);
    }

    @Test
    public void aSwipeUpIsTheListsOwn() {
        Drag drag = new Drag();
        AppsVerticalView view = view(drag);
        touch(view, 20, 500f, 1000f, 900f, 700f, 500f);
        assertEquals(0, drag.begins);
        assertEquals(0, mDismissed);
    }
}

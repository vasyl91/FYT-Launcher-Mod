package com.android.launcher66;

import static android.view.MotionEvent.ACTION_CANCEL;
import static android.view.MotionEvent.ACTION_DOWN;
import static android.view.MotionEvent.ACTION_MOVE;
import static android.view.MotionEvent.ACTION_UP;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.util.ArrayList;
import java.util.List;

/**
 * A touch beside the item menu or a resize frame, on the home screen's DragLayer and on a bar's window: a single tap only
 * closes them (its views get a cancel for its finger up), a swipe or a long press reaches the views as it is, and a long
 * press on the item whose menu the touch closed is known to the launcher (the owner, 2026-12-19, evening; OutsideTap).
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class OutsideTapViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    /** A launcher whose item menu is open until a touch closes it. */
    public static class Home extends Launcher {
        boolean menuOpen;
        View menuItem;

        @Override
        boolean closeItemMenuForTouch(long downTime) {
            boolean was = menuOpen;
            menuOpen = false;
            return was;
        }

        @Override
        View itemMenuItemForTouch(long downTime) {
            return menuOpen ? menuItem : null;
        }

        @Override
        boolean touchDownOutsideHome(long downTime, float rawX, float rawY) {
            return closeItemMenuForTouch(downTime);
        }
    }

    private Home home;
    private DragLayer layer;
    private final List<Integer> seen = new ArrayList<>();
    private View under;

    @Before
    public void setup() {
        home = Robolectric.buildActivity(Home.class).get();
        LauncherAppState.setApplicationContext(home);
        LauncherAppState.getInstance().initDynamicGrid(home, 800, 1200, 800, 1200, 800, 1200);
        DragController controller = new DragController(home);
        ReflectionHelpers.setField(home, "mDragController", controller);
        layer = home.mDragLayer = new DragLayer(home, null);
        layer.setup(home, controller);
        Workspace workspace = home.mWorkspace = new Workspace(home, null);
        ReflectionHelpers.setField(workspace, "mDragController", controller);
        layer.addView(workspace);
        under = recorder();
        layer.addView(under);
        layout(layer, 800, 1200);
        ReflectionHelpers.setStaticField(Launcher.class, "mLauncher", home);
    }

    @After
    public void forget() {
        ReflectionHelpers.setStaticField(Launcher.class, "mLauncher", null);
    }

    private View recorder() {
        View view = new View(home);
        view.setOnTouchListener((v, event) -> {
            seen.add(event.getActionMasked());
            return true;
        });
        return view;
    }

    private static void layout(View view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, height);
    }

    private static void send(View window, int action, long dt, float x, float y) {
        MotionEvent event = MotionEvent.obtain(1000, 1000 + dt, action, x, y, 0);
        try {
            window.dispatchTouchEvent(event);
        } finally {
            event.recycle();
        }
    }

    private static long longPress() {
        return ViewConfiguration.getLongPressTimeout();
    }

    @Test
    public void aTapBesideTheMenuOnlyClosesIt() {
        home.menuOpen = true;
        send(layer, ACTION_DOWN, 0, 400, 600);
        assertFalse("closed at the finger down", home.menuOpen);
        send(layer, ACTION_UP, 80, 401, 600);
        assertEquals("the views saw no tap", List.of(ACTION_DOWN, ACTION_CANCEL), seen);
    }

    @Test
    public void aSwipeBesideTheMenuGoesOn() {
        home.menuOpen = true;
        send(layer, ACTION_DOWN, 0, 400, 600);
        send(layer, ACTION_MOVE, 30, 400, 450);
        send(layer, ACTION_UP, 60, 400, 300);
        assertEquals(List.of(ACTION_DOWN, ACTION_MOVE, ACTION_UP), seen);
    }

    @Test
    public void aLongPressBesideTheMenuGoesOn() {
        home.menuOpen = true;
        send(layer, ACTION_DOWN, 0, 400, 600);
        send(layer, ACTION_UP, longPress() + 50, 400, 600);
        assertEquals(List.of(ACTION_DOWN, ACTION_UP), seen);
    }

    @Test
    public void withNothingToCloseATapIsATap() {
        send(layer, ACTION_DOWN, 0, 400, 600);
        send(layer, ACTION_UP, 80, 400, 600);
        assertEquals(List.of(ACTION_DOWN, ACTION_UP), seen);
    }

    @Test
    public void theLauncherKnowsWhoseMenuTheFingerClosed() {
        // A long press on that item picks it up (Launcher.onLongClick) instead of opening its menu again
        View widget = new View(home);
        home.menuItem = widget;
        home.menuOpen = true;
        send(layer, ACTION_DOWN, 0, 400, 600);
        assertTrue(layer.touchClosedMenuOf(widget));
        assertFalse(layer.touchClosedMenuOf(under));
        send(layer, ACTION_UP, longPress() + 50, 400, 600);
        assertFalse("not after the finger is up", layer.touchClosedMenuOf(widget));
    }

    private BarSwipeFrame bar(List<Integer> paging) {
        return new BarSwipeFrame(home.mWorkspace, new BarSwipeFrame.Host() {
            @Override public boolean feed(MotionEvent e) {
                return false;
            }
            @Override public boolean isPaging() {
                return false;
            }
            @Override public void onTouchStarted() {
            }
            @Override public void onPagingStarted() {
            }
            @Override public void onTouchEnded() {
                paging.add(-1);
            }
        });
    }

    @Test
    public void aBarTapBesideTheMenuOnlyClosesItAndASwipeGoesOn() {
        List<Integer> ends = new ArrayList<>();
        BarSwipeFrame bar = bar(ends);
        bar.addView(recorder());
        layout(bar, 800, 120);

        home.menuOpen = true;
        send(bar, ACTION_DOWN, 0, 300, 60);
        assertFalse(home.menuOpen);
        send(bar, ACTION_UP, 80, 300, 60);
        assertEquals("the bar's button saw no tap", List.of(ACTION_DOWN, ACTION_CANCEL), seen);
        assertEquals("the gesture ended once", List.of(-1), ends);

        seen.clear();
        home.menuOpen = true;
        send(bar, ACTION_DOWN, 0, 300, 60);
        send(bar, ACTION_MOVE, 30, 450, 60);
        send(bar, ACTION_UP, 60, 600, 60);
        assertFalse(seen.contains(ACTION_CANCEL));
        assertEquals(ACTION_UP, (int) seen.get(seen.size() - 1));
    }
}

package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.MotionEvent;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.LauncherStrictMode;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * The first screen of the settings, scrolled down, left for the Spotify guide and come back to: it opens where
 * it was. Moved to the second screen and back instead, it opens at the top (SettingsScrollMemory).
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class, qualifiers = "w800dp-h600dp")
public class SettingsScrollViewTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static void touch(RecyclerView list, long down, int time, int action, int y) {
        MotionEvent event = MotionEvent.obtain(down, down + time, action, list.getWidth() / 2f, y, 0);
        list.dispatchTouchEvent(event);
        event.recycle();
        ShadowLooper.idleMainLooper();
    }

    @Test public void initialTravelAndReversalFollowTheFingerBeforeNativeFling() {
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        try {
            RecyclerView list = scrolledFirstScreen(controller.get().getSupportFragmentManager()).getListView();
            int[] travel = {0};
            list.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override public void onScrolled(RecyclerView v, int dx, int dy) { travel[0] += dy; }
            });
            long down = android.os.SystemClock.uptimeMillis();
            int y = list.getHeight() / 2;
            touch(list, down, 0, MotionEvent.ACTION_DOWN, y);
            touch(list, down, 8, MotionEvent.ACTION_MOVE, y - 2);
            assertEquals(0, travel[0]);
            touch(list, down, 32, MotionEvent.ACTION_MOVE, y - 90);
            assertEquals(90, travel[0]);
            touch(list, down, 48, MotionEvent.ACTION_MOVE, y - 35);
            assertEquals(35, travel[0]);
            touch(list, down, 64, MotionEvent.ACTION_MOVE, y + 20);
            assertEquals(-20, travel[0]);
            int[] velocity = {0};
            list.setOnFlingListener(new RecyclerView.OnFlingListener() {
                @Override public boolean onFling(int vx, int vy) {
                    velocity[0] = vy;
                    return false;
                }
            });
            for (int i = 1; i <= 6; i++) {
                touch(list, down, 64 + i * 16, MotionEvent.ACTION_MOVE, y + 20 + i * 25);
            }
            touch(list, down, 176, MotionEvent.ACTION_UP, y + 195);
            assertTrue(velocity[0] < -list.getMinFlingVelocity());
            list.stopScroll();
        } finally {
            controller.pause().stop().destroy();
        }
    }

    private static void show(FragmentManager manager, Fragment screen) {
        manager.beginTransaction().replace(android.R.id.content, screen).commitNow();
        ShadowLooper.idleMainLooper();
    }

    private static int firstSeen(SettingsFragmentFirst screen) {
        RecyclerView list = screen.getListView();
        return ((LinearLayoutManager) list.getLayoutManager()).findFirstVisibleItemPosition();
    }

    private static SettingsFragmentFirst scrolledFirstScreen(FragmentManager manager) {
        SettingsFragmentFirst first = new SettingsFragmentFirst();
        show(manager, first);
        ((LinearLayoutManager) first.getListView().getLayoutManager()).scrollToPositionWithOffset(12, 0);
        ShadowLooper.idleMainLooper();
        return first;
    }

    @Test
    public void backFromAGuideTheScreenIsWhereItWas() {
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        FragmentManager manager = controller.get().getSupportFragmentManager();
        SettingsFragmentFirst first = scrolledFirstScreen(manager);
        int before = firstSeen(first);
        assertTrue("scrolled: " + before, before > 0);

        show(manager, new SpotifyGuide());          // the first screen is left for the guide
        SettingsFragmentFirst back = new SettingsFragmentFirst();
        show(manager, back);                         // what the guide's Back does
        assertEquals(before, firstSeen(back));
        controller.pause().stop().destroy();
    }

    @Test
    public void externalActivityReturnsToTheSameItemAndOffsetEvenIfTheListWasResized() {
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentFirst first = scrolledFirstScreen(controller.get().getSupportFragmentManager());
        LinearLayoutManager layout = (LinearLayoutManager) first.getListView().getLayoutManager();
        int before = firstSeen(first);
        int top = layout.findViewByPosition(before).getTop();
        controller.pause();
        layout.scrollToPositionWithOffset(0, 0);
        ShadowLooper.idleMainLooper();
        controller.resume();
        ShadowLooper.idleMainLooper();
        assertEquals(before, firstSeen(first));
        assertEquals(top, layout.findViewByPosition(before).getTop());
        controller.pause().stop().destroy();
    }

    @Test
    public void throughTheSecondScreenItStartsAtTheTop() {
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        FragmentManager manager = controller.get().getSupportFragmentManager();
        scrolledFirstScreen(manager);

        SettingsScrollMemory.betweenScreens();      // what the row of the second screen does
        show(manager, new SettingsFragmentSecond());
        SettingsScrollMemory.betweenScreens();      // what the second screen's Back does
        SettingsFragmentFirst back = new SettingsFragmentFirst();
        show(manager, back);
        assertEquals(0, firstSeen(back));
        controller.pause().stop().destroy();
    }
}

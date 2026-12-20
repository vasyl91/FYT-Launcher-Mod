package com.android.launcher66;

import static org.junit.Assert.assertEquals;

import android.app.Activity;
import android.content.Context;

import androidx.recyclerview.widget.RecyclerView;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class, qualifiers = "port")
public class InitialBarCapacityTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Test public void theFirstListUsesTheMeasuredPageAndTheWindowCannotOverwriteIt() {
        var host = Robolectric.buildActivity(Activity.class).setup();
        try {
            Activity activity = host.get();
            activity.getSharedPreferences(Launcher.EvenVerticalLayoutManager.LM_PREFS, Context.MODE_PRIVATE)
                    .edit().putInt("left_bar_capacity_port_v2", 9).apply();
            RecyclerView bar = new RecyclerView(activity);
            Launcher.EvenVerticalLayoutManager manager = new Launcher.EvenVerticalLayoutManager(activity, 9);
            List<Integer> changed = new ArrayList<>();
            manager.setCapacityListener(changed::add);
            bar.setLayoutManager(manager);
            manager.checkBeforeFirstList();
            assertEquals(List.of(), changed);
            activity.setContentView(bar);
            bar.layout(0, 0, 142, 1958);
            manager.checkBeforeFirstList();
            manager.checkBeforeFirstList();
            assertEquals(List.of(8), changed);
            assertEquals(8, Launcher.EvenVerticalLayoutManager.loadCapacity(activity, true));

            manager.setFollowsCapacity(false);
            bar.layout(0, 0, 142, 1200);
            manager.checkBeforeFirstList();
            assertEquals(List.of(8), changed);
            assertEquals(8, Launcher.EvenVerticalLayoutManager.loadCapacity(activity, true));

            manager.setFollowsCapacity(true);
            manager.checkBeforeFirstList();
            assertEquals(List.of(8, 5), changed);
            assertEquals(5, Launcher.EvenVerticalLayoutManager.loadCapacity(activity, true));
        } finally {
            host.pause().stop().destroy();
        }
    }
}

package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import android.view.View;
import android.view.ViewGroup;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class, qualifiers = "port")
public class InitialBarCapacityTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static RecyclerView.Adapter<RecyclerView.ViewHolder> twoRows() {
        return new RecyclerView.Adapter<>() {
            @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
                View icon = new View(parent.getContext());
                icon.setLayoutParams(new RecyclerView.LayoutParams(80, 80));
                return new RecyclerView.ViewHolder(icon) {};
            }

            @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {}
            @Override public int getItemCount() { return 2; }
        };
    }

    @Test public void overlayUsesTheBoundWidthImmediatelyAndSharesOneFallbackForUnknownTiles() {
        Launcher home = Robolectric.buildActivity(Launcher.class).get();
        List<Runnable> posted = new ArrayList<>();
        RecyclerView bar = new RecyclerView(home) {
            @Override public boolean post(Runnable work) {
                posted.add(work);
                return true;
            }
        };
        bar.setAdapter(twoRows());
        bar.setPadding(10, 0, 10, 0);
        bar.layout(0, 0, 240, 80);
        posted.clear();
        var spacing = new LauncherAppBars.OverlaySpacing();
        var rect = new android.graphics.Rect();
        View tile = new View(home);
        tile.setLayoutParams(new RecyclerView.LayoutParams(80, 80));
        spacing.getItemOffsets(rect, tile, bar, null);
        assertEquals(10, rect.left);
        assertEquals(10, rect.right);
        tile.layout(0, 0, 80, 80);
        tile.getLayoutParams().width = 110;
        spacing.getItemOffsets(rect, tile, bar, null);
        assertEquals(0, rect.left);
        assertTrue(posted.isEmpty());
        for (int i = 0; i < 5; i++) spacing.getItemOffsets(rect, new View(home), bar, null);
        assertEquals(1, posted.size());
        posted.remove(0).run();
        spacing.getItemOffsets(rect, new View(home), bar, null);
        assertEquals(1, posted.size());
    }

    @Test public void exactMeasuredInsetsNeedNoSecondLayoutButResizedRowsStillDo() {
        Launcher home = Robolectric.buildActivity(Launcher.class).get();
        RecyclerView bar = new RecyclerView(home);
        bar.setLayoutManager(new LinearLayoutManager(home, RecyclerView.HORIZONTAL, false));
        bar.setAdapter(twoRows());
        assertFalse(LauncherAppBars.bottomOffsetsMatch(bar));
        bar.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override public void getItemOffsets(android.graphics.Rect rect, View item, RecyclerView parent,
                    RecyclerView.State state) {
                rect.left = rect.right = LauncherAppBars.bottomInset(220, 80, 2);
            }
        });
        for (int width : new int[]{220, 300}) {
            bar.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(80, View.MeasureSpec.EXACTLY));
            bar.layout(0, 0, width, 80);
            assertEquals(width == 220, LauncherAppBars.bottomOffsetsMatch(bar));
        }
    }

    @Test public void firstSpacingUsesTheMeasuredBarAndStillFollowsResizes() {
        var host = Robolectric.buildActivity(Activity.class).setup();
        try {
            Activity activity = host.get();
            int width = 142, height = 1958;
            int item = Math.round(BarCapacity.leftIconSize(width) * BarCapacity.leftItemRatio(true));
            BarLayoutPrefs.of(activity).put("left_bar_item_height_port", item);
            var manager = new Launcher.EvenVerticalLayoutManager(activity, 8);
            RecyclerView bar = new RecyclerView(activity);
            bar.setLayoutManager(manager);
            activity.setContentView(bar);
            bar.layout(0, 0, width, height);
            bar.setAdapter(twoRows());
            manager.prepareFirstSpacing();
            assertEquals((height - 2 * item) / 6, bar.getPaddingTop());
            for (int h : new int[]{height, 1200}) {
                bar.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
                bar.layout(0, 0, width, h);
                assertEquals((h - 2 * item) / 6, bar.getPaddingTop());
                assertEquals(bar.getPaddingTop(), bar.getPaddingBottom());
            }
        } finally {
            host.pause().stop().destroy();
        }
    }

    @Test public void onlyAnUnchangedMeasuredBarCanSkipTheNextLayoutDuringBinding() {
        Launcher home = Robolectric.buildActivity(Launcher.class).get();
        RecyclerView bar = new RecyclerView(home);
        bar.setLayoutManager(new LinearLayoutManager(home));
        var rows = twoRows();
        bar.setAdapter(rows);
        assertFalse(home.mAppBars.canKeepBarLayout(bar));
        bar.measure(View.MeasureSpec.makeMeasureSpec(142, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY));
        bar.layout(0, 0, 142, 400);
        assertTrue(home.mAppBars.canKeepBarLayout(bar));
        home.mWorkspaceLoading = false;
        assertFalse(home.mAppBars.canKeepBarLayout(bar));
        home.mWorkspaceLoading = true;
        rows.notifyItemChanged(0);
        assertFalse(home.mAppBars.canKeepBarLayout(bar));
    }

    @Test public void aPartialColdDrawerDoesNotChangeTheBarsBetweenShortcutBatches() {
        Launcher home = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(home);
        home.mPrefs = HomePrefs.of(home);
        home.mModel = LauncherAppState.getInstance().getModel();
        ArrayList<AppInfo> previous = AllAppsList.data;
        try {
            AllAppsList.data = new ArrayList<>();
            long bottom = home.mAppBars.calculateAppRowsSignature(null, true, true, 4);
            long left = home.mAppBars.calculateLeftAppRowsSignature(null, 8);
            AllAppsList.data.add(new AppInfo());
            assertEquals(bottom, home.mAppBars.calculateAppRowsSignature(null, true, true, 4));
            assertEquals(left, home.mAppBars.calculateLeftAppRowsSignature(null, 8));
            org.robolectric.util.ReflectionHelpers.setField(home.mModel, "mAllAppsLoaded", true);
            assertEquals(1, home.mAppBars.getAllAppsDataSize());
            org.robolectric.util.ReflectionHelpers.setField(home.mModel, "mAllAppsLoaded", false);
            org.robolectric.util.ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset",
                    FytPlatform.Chipset.FYT_7862);
            assertEquals(1, home.mAppBars.getAllAppsDataSize());
        } finally {
            AllAppsList.data = previous;
        }
    }

    @Test public void aMeasurementAndInvalidationBeforeTheFileIsReadyWinOverOldValues() throws Exception {
        BarLayoutPrefs sizes = new BarLayoutPrefs();
        String key = Launcher.EvenVerticalLayoutManager.KEY_CAPACITY_PORT;
        assertEquals(5, sizes.get(key, 5));
        sizes.put(key, 8);
        sizes.remove("height");
        assertEquals(8, sizes.get(key, 5));
        Context app = org.robolectric.RuntimeEnvironment.getApplication();
        FutureTask<SharedPreferences> read = new FutureTask<>(() -> {
            SharedPreferences prefs = app.getSharedPreferences("test-layout-sizes", Context.MODE_PRIVATE);
            prefs.edit().putInt(key, 9).putInt("height", 120).putInt("land", 6).apply();
            sizes.preload(prefs);
            return prefs;
        });
        new Thread(read, "LoadTestBarSizes").start();
        SharedPreferences stored = read.get(10, TimeUnit.SECONDS);
        assertEquals(8, sizes.get(key, 5));
        assertEquals(8, stored.getInt(key, 5));
        assertEquals(-1, stored.getInt("height", -1));
        assertEquals(6, sizes.get("land", 5));
        sizes.put(key, 7);
        assertEquals(7, stored.getInt(key, 5));
        sizes.remove(key, "land");
        assertEquals(5, sizes.get(key, 5));
        assertEquals(5, sizes.get("land", 5));
    }

    @Test public void aListCreatedBeforeTheSizeArrivedAlsoGetsTheMeasuredCapacity() {
        var host = Robolectric.buildActivity(Activity.class).setup();
        try {
            Activity activity = host.get();
            int firstList = BarCapacity.MIN_LEFT_SLOTS;
            BarLayoutPrefs.of(activity).put(Launcher.EvenVerticalLayoutManager.KEY_CAPACITY_PORT, 8);
            Launcher.EvenVerticalLayoutManager manager = new Launcher.EvenVerticalLayoutManager(activity, firstList);
            List<Integer> changed = new ArrayList<>();
            manager.setCapacityListener(changed::add);
            RecyclerView bar = new RecyclerView(activity);
            bar.setLayoutManager(manager);
            activity.setContentView(bar);
            bar.layout(0, 0, 142, 1958);
            manager.checkBeforeFirstList();
            manager.checkBeforeFirstList();
            assertEquals(List.of(8), changed);
        } finally {
            host.pause().stop().destroy();
        }
    }

    @Test public void theFirstListUsesTheMeasuredPageAndTheWindowCannotOverwriteIt() {
        var host = Robolectric.buildActivity(Activity.class).setup();
        try {
            Activity activity = host.get();
            BarLayoutPrefs.of(activity).put(Launcher.EvenVerticalLayoutManager.KEY_CAPACITY_PORT, 9);
            assertEquals(9, Launcher.EvenVerticalLayoutManager.loadCapacity(activity, true));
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

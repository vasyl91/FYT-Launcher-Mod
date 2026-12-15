package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Insets;
import android.view.View;
import android.view.WindowInsets;

import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * The Canbus guide and the Spotify guide lie below the status bar and the app bar, as the screens of the
 * settings do (PreferenceScaleHelper.applySystemBarInsets()); before 2026-11-18 their lists began under them.
 * The status bar's room is the top of the window's insets, which the app bar keeps above itself too
 * (SettingsStatusBar.contentTop, 2026-12-15).
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class GuideInsetsViewTest {

    /** The status bar's room the window is given. */
    private static final int STATUS_BAR = 63;

    /** The guide's list's top padding, and what it should be: the status bar's room and the app bar's height. */
    private static int[] topPaddingOf(Fragment guide) {
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity activity = controller.get();
        activity.getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, guide).commitNow();
        ShadowLooper.idleMainLooper();
        activity.getWindow().getDecorView().dispatchApplyWindowInsets(new WindowInsets.Builder()
                .setInsets(WindowInsets.Type.statusBars(), Insets.of(0, STATUS_BAR, 0, 0))
                .build());
        ShadowLooper.idleMainLooper();
        View list = guide.requireView().findViewById(R.id.pictures_recycler_view);
        int[] tops = {list.getPaddingTop(), STATUS_BAR + activity.getActionBarHeight()};
        controller.pause().stop().destroy();
        return tops;
    }

    @Test
    public void theCanbusGuideLiesBelowTheBars() {
        int[] tops = topPaddingOf(new CanbusGuide());
        assertTrue("top padding " + tops[0], tops[0] > STATUS_BAR);
        assertEquals(tops[1], tops[0]);
    }

    @Test
    public void theSpotifyGuideLiesBelowTheBars() {
        int[] tops = topPaddingOf(new SpotifyGuide());
        assertTrue("top padding " + tops[0], tops[0] > STATUS_BAR);
        assertEquals(tops[1], tops[0]);
    }
}

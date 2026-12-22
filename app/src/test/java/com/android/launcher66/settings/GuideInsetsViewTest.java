package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Insets;
import android.view.WindowInsets;

import androidx.fragment.app.Fragment;

import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.LauncherStrictMode;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** A guide keeps only the status inset above its own heading. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class GuideInsetsViewTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    /** The status bar's room the window is given. */
    private static final int STATUS_BAR = 63;

    @Test
    public void bothGuidesHaveTheirOwnHeadingBelowTheStatusBar() {
        checkGuide(new CanbusGuide(), R.string.codes_guide);
        checkGuide(new SpotifyGuide(), R.string.spotify_instruction);
    }

    private static void checkGuide(Fragment guide, int title) {
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity activity = controller.get();
        activity.getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, guide).commitNow();
        ShadowLooper.idleMainLooper();
        activity.getWindow().getDecorView().dispatchApplyWindowInsets(new WindowInsets.Builder()
                .setInsets(WindowInsets.Type.statusBars(), Insets.of(0, STATUS_BAR, 0, 0))
                .build());
        ShadowLooper.idleMainLooper();
        android.widget.TextView heading = guide.requireView().findViewById(R.id.layout_settings_title);
        assertEquals(activity.getString(title), heading.getText());
        assertEquals(android.graphics.Color.WHITE, heading.getCurrentTextColor());
        assertTrue(heading.getTextSize() > 0);
        assertFalse(activity.getSupportActionBar().isShowing());
        assertEquals(STATUS_BAR, guide.requireView().getPaddingTop());
        controller.pause().stop().destroy();
    }
}

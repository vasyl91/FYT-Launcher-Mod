package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.shadows.ShadowLooper.idleMainLooper;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.android.launcher66.HomeRadioLayout.Part;
import com.android.launcher66.settings.Keys;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "en-w1200dp-h800dp-land-mdpi")
public class HomeRadioWidgetViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void liveRadioFitsTheCurrentStationAndUsesTheCreatorLayoutOnly() {
        var host = Robolectric.buildActivity(Activity.class).setup();
        try {
            Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
            HomePrefs prefs = HomePrefs.of(launcher);
            prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).apply();
            launcher.mPrefs = prefs;
            LauncherRadioWidget radio = new LauncherRadioWidget(launcher);
            View root = host.get().getLayoutInflater().inflate(R.layout.home_radio, null);
            host.get().addContentView(root, new ViewGroup.LayoutParams(600, 240));
            radio.initRadioWidgetView(root);
            radio.bindRadioWidgetOnclickListener();
            radio.refreshRadioFreq.onRefresh(1, new int[] {10800}, null, null);
            idleMainLooper();
            assertEquals("108.00", radio.tvCurFreq.getText().toString());
            assertEquals("MHz", radio.tvUnit.getText().toString());
            assertTrue(radio.mRadioNextButton.hasOnClickListeners());
            assertTrue(radio.mRadioPrevButton.getWidth() > 0);
            float fm = radio.tvCurFreq.getTextSize();
            radio.refreshRadioFreq.onRefresh(1, new int[] {900}, null, null);
            idleMainLooper();
            assertEquals("AM", radio.tvBand.getText().toString());
            assertEquals("900", radio.tvCurFreq.getText().toString());
            assertTrue(radio.tvCurFreq.getTextSize() > fm);

            HomeRadioLayout draft = new HomeRadioLayout(null);
            draft.show(Part.PREVIOUS, false);
            prefs.edit().putString(Keys.HOME_RADIO_LAYOUT, draft.encode())
                    .putBoolean(Keys.HOME_RADIO_FIT_FREQUENCY, false).apply();
            idleMainLooper();
            assertEquals(View.GONE, radio.mRadioPrevButton.getVisibility());
            assertEquals(30f, radio.tvCurFreq.getTextSize(), .1f);
            View widget = root.findViewById(R.id.rl_radio);
            int[] taps = {0};
            DateWidgetActions.bindPlayer(widget, prefs, WidgetGestures.RADIO, v -> taps[0]++);
            widget.performClick();
            assertEquals(1, taps[0]);
            assertTrue(widget.performLongClick());
            assertTrue(org.robolectric.Shadows.shadowOf(host.get()).getNextStartedActivity()
                    .getBooleanExtra("com.android.launcher66.RADIO_WIDGET", false));
            prefs.edit().putString(Keys.HOME_RADIO_CLICK, "none").apply();
            widget.performClick();
            assertEquals(1, taps[0]);
            prefs.edit().putBoolean(Keys.USER_LAYOUT, false).apply();
            idleMainLooper();
            assertEquals(View.VISIBLE, radio.mRadioPrevButton.getVisibility());
            assertFalse(widget.performLongClick());
            widget.performClick();
            assertEquals(2, taps[0]);
        } finally {
            host.pause().stop().destroy();
        }
    }
}

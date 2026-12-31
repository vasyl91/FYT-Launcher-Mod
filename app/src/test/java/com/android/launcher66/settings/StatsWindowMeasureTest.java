package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import android.content.Context;
import android.content.ContextWrapper;
import android.text.TextPaint;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.widget.TextView;

import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class StatsWindowMeasureTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Test public void visibleValueMatchesAnXmlProbeWithoutInflatingAnotherWindow() {
        Context context = RuntimeEnvironment.getApplication();
        Context noInflation = new ContextWrapper(context) {
            @Override public Object getSystemService(String name) {
                if (LAYOUT_INFLATER_SERVICE.equals(name)) throw new AssertionError("extra stats layout");
                return super.getSystemService(name);
            }
        };
        TextView value = LayoutInflater.from(context).inflate(R.layout.absolute_stats, null)
                .findViewById(R.id.instantaneous_consumption_val);
        TextPaint probe = new TextPaint();
        probe.set(value.getPaint());
        probe.setTextSize(24f);
        value.setTextSize(TypedValue.COMPLEX_UNIT_PX, 24f);
        value.setText("0.0");
        var face = value.getTypeface();
        for (int selector = 0; selector <= 2; selector++) {
            for (int width : new int[]{48, 240, 1600}) {
                float expected = StatsWindowSize.fitScaleOfWindow(context, selector, probe, width, 80);
                assertEquals(expected, StatsWindowSize.fitScaleOfWindow(noInflation, selector,
                        value.getPaint(), width, 80), 0.00001f);
            }
        }
        assertEquals(24f, value.getTextSize(), 0f);
        assertSame(face, value.getTypeface());
    }
}

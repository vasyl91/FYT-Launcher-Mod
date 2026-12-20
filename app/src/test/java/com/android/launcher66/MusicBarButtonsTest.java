package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class MusicBarButtonsTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Test public void buttonsStaySquareAndCentredWhenThePageBarBecomesAWindow() {
        checkButtons(R.layout.music_bar_content, 219);
    }

    @Test public void wideButtonsKeepTheirFullClickableCellsAfterResizing() {
        checkButtons(R.layout.music_bar_content_wide, 480);
    }

    private void checkButtons(int layout, int width) {
        var host = Robolectric.buildActivity(Activity.class).setup();
        try {
            LinearLayout root = new LinearLayout(host.get());
            host.get().getLayoutInflater().inflate(layout, root, true);
            host.get().setContentView(root);
            Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
            new LauncherMusicWidget(launcher).bindMusicBarOnclickListener(root);
            MusicWidgetSizer sizer = MusicWidgetSizer.attach(root, true, null);
            for (int height : new int[]{102, 158}) {
                int w = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY);
                int h = View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY);
                root.measure(w, h);
                root.layout(0, 0, width, height);
                sizer.refresh();
                root.measure(w, h);
                root.layout(0, 0, width, height);
                for (int id : new int[]{R.id.music_prev_two, R.id.music_playpause_two,
                        R.id.music_next_two, R.id.music_favorite_two}) {
                    View button = root.findViewById(id);
                    ViewGroup cell = (ViewGroup) button.getParent();
                    assertTrue(cell.hasOnClickListeners());
                    assertTrue(cell.isFocusable());
                    assertTrue(button.getWidth() > 0);
                    assertEquals(button.getWidth(), button.getHeight());
                    assertTrue(Math.abs(cell.getWidth() - button.getLeft() - button.getRight()) <= 1);
                    assertTrue(Math.abs(cell.getHeight() - button.getTop() - button.getBottom()) <= 1);
                }
            }
        } finally {
            host.pause().stop().destroy();
        }
    }
}

package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.FragmentActivity;

import com.android.launcher66.HomePrefs;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowSettings;

/** The notice about an update over the home screen: only its buttons close it. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestLauncherApplication.class, qualifiers = "pl-w960dp-h540dp-land-hdpi")
public class UpdateNoticeTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private FragmentActivity home;
    private UpdateNotice notice;
    private int answers;

    @Before public void ask() {
        ShadowSettings.setCanDrawOverlays(false);
        home = activity();
        HomePrefs.of(home).edit().remove(Keys.UPDATE_NOTICE).apply();
        notice = new UpdateNotice(RuntimeEnvironment.getApplication(), () -> answers++);
        notice.attach(home);
        assertNull("nothing to show", notice.dialog());
        notice.ask("9.9.9");
        notice.attach(home);
        idle();
    }

    private static FragmentActivity activity() {
        return Robolectric.buildActivity(FragmentActivity.class).setup().get();
    }

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private View button(int id) {
        return notice.dialog().findViewById(id);
    }

    @Test public void aTouchBesideItAndBackDoNothing() {
        AlertDialog dialog = notice.dialog();
        assertTrue(dialog.isShowing());
        String said = ((TextView) dialog.findViewById(android.R.id.message)).getText().toString();
        assertTrue(said, said.contains("9.9.9"));
        MotionEvent outside = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, -500, -500, 0);
        dialog.onTouchEvent(outside);
        dialog.onBackPressed();
        idle();
        assertTrue(dialog.isShowing());
        assertEquals(0, answers);
    }

    @Test public void laterClosesItAndKeepsTheReminder() {
        AlertDialog dialog = notice.dialog();
        button(R.id.update_notice_later).performClick();
        assertFalse(dialog.isShowing());
        assertFalse(notice.busy());
        assertEquals(1, answers);
        assertTrue(HomePrefs.of(home).getBoolean(Keys.UPDATE_NOTICE, true));
    }

    @Test public void turnOffIsTheSwitchOfTheSettings() {
        button(R.id.update_notice_off).performClick();
        assertFalse(notice.busy());
        assertEquals(1, answers);
        assertFalse(HomePrefs.of(home).getBoolean(Keys.UPDATE_NOTICE, true));
    }

    @Test public void aNewActivityShowsItAgain() {
        AlertDialog first = notice.dialog();
        notice.paused(home);
        assertTrue("a dialog of the activity stays with it", first.isShowing());
        notice.detach(home);
        assertFalse(first.isShowing());
        assertTrue(notice.busy());
        assertEquals("not answered", 0, answers);
        notice.attach(activity());
        assertNotSame(first, notice.dialog());
        assertTrue(notice.dialog().isShowing());
    }

    @Test public void aWindowOverAllAppsGoesWithTheLauncherAndComesBack() {
        notice.detach(home);
        ShadowSettings.setCanDrawOverlays(true);
        notice.attach(home);
        AlertDialog over = notice.dialog();
        assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, over.getWindow().getAttributes().type);
        notice.paused(home);
        assertFalse("another app is in front", over.isShowing());
        assertTrue(notice.busy());
        notice.attach(home);
        assertTrue(notice.dialog().isShowing());
        assertEquals(0, answers);
    }

    @Test public void theButtonsStandInTheCornersAndBetweenThem() {
        View root = notice.dialog().getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(700, View.MeasureSpec.AT_MOST));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
        View off = button(R.id.update_notice_off), later = button(R.id.update_notice_later),
                update = button(R.id.update_notice_update);
        assertTrue(off.getRight() <= later.getLeft() && later.getRight() <= update.getLeft());
        assertEquals(off.getBottom(), update.getBottom());
        assertTrue(off.getHeight() > 0);
    }
}

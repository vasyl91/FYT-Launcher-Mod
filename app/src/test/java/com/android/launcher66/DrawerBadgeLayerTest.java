package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.widget.FrameLayout;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Collections;

/**
 * The drawer's icons leave their badges to the drawer's badge layer, which draws them above everything in the drawer
 * (DrawerBadgeLayer, D-135); an icon outside the drawer draws its own.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class DrawerBadgeLayerTest {

    private static final String PACKAGE = "com.example.maps";

    /** Counts the rounded rectangles drawn: a badge is one (two with its outline). */
    private static final class CountingCanvas extends Canvas {
        int roundRects;

        CountingCanvas() {
            super(Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888));
        }

        @Override
        public void drawRoundRect(RectF rect, float rx, float ry, Paint paint) {
            roundRects++;
        }
    }

    /** The badges are shown with the user's layout only (BadgeStyle.enabled(), the owner, 2026-12-14). */
    @org.junit.Before
    public void usersLayout() {
        androidx.preference.PreferenceManager.getDefaultSharedPreferences(
                org.robolectric.RuntimeEnvironment.getApplication()).edit()
                .putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true).commit();
        BadgeModel.get().forgetStyleForTest();
    }

    @After
    public void noBadges() {
        BadgeModel.get().forgetStyleForTest();
        BadgeModel.get().setCountsForTest(Collections.emptyMap());
    }

    private static PagedViewIcon icon(Context context) {
        PagedViewIcon icon = new PagedViewIcon(context);
        AppInfo info = new AppInfo();
        info.intent = new Intent().setComponent(new ComponentName(PACKAGE, PACKAGE + ".Main"));
        icon.setTag(info);
        ColorDrawable picture = new ColorDrawable(Color.RED);
        picture.setBounds(0, 0, 48, 48);
        icon.setCompoundDrawables(null, picture, null, null);
        icon.setText("Maps");
        return icon;
    }

    private static void layout(View root) {
        root.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 400, 800);
    }

    @Test
    public void theDrawersIconsLeaveTheirBadgesToTheLayer() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        BadgeModel.get().setCountsForTest(Collections.singletonMap(PACKAGE, 3));
        FrameLayout drawer = new FrameLayout(activity);
        FrameLayout content = new FrameLayout(activity);
        content.setId(android.R.id.tabcontent);
        FrameLayout.LayoutParams below = new FrameLayout.LayoutParams(400, 600);
        below.topMargin = 200;   // the search bar and the tabs above
        drawer.addView(content, below);
        PagedViewIcon icon = icon(activity);
        FrameLayout.LayoutParams cell = new FrameLayout.LayoutParams(120, 160);
        cell.leftMargin = 40;
        cell.topMargin = 10;
        content.addView(icon, cell);
        DrawerBadgeLayer layer = new DrawerBadgeLayer(activity);
        drawer.addView(layer, new FrameLayout.LayoutParams(400, 800));
        activity.setContentView(drawer);
        layout(drawer);

        assertSame(layer, DrawerBadgeLayer.above(icon));
        assertTrue(icon.badgeInLayer());
        assertEquals(3, icon.badgeCount());

        CountingCanvas own = new CountingCanvas();
        icon.draw(own);
        assertEquals("the icon draws no badge of its own", 0, own.roundRects);

        CountingCanvas above = new CountingCanvas();
        layer.draw(above);
        assertTrue("the layer draws the icon's badge", above.roundRects >= 1);
    }

    @Test
    public void aRowScrolledUnderTheTopLeavesNoBadge() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        BadgeModel.get().setCountsForTest(Collections.singletonMap(PACKAGE, 3));
        FrameLayout drawer = new FrameLayout(activity);
        FrameLayout content = new FrameLayout(activity);
        content.setId(android.R.id.tabcontent);
        FrameLayout.LayoutParams below = new FrameLayout.LayoutParams(400, 600);
        below.topMargin = 200;
        drawer.addView(content, below);
        PagedViewIcon icon = icon(activity);
        content.addView(icon, new FrameLayout.LayoutParams(120, 160));
        DrawerBadgeLayer layer = new DrawerBadgeLayer(activity);
        drawer.addView(layer, new FrameLayout.LayoutParams(400, 800));
        activity.setContentView(drawer);
        layout(drawer);
        icon.setTranslationY(-60f);   // scrolled up, under the tabs

        CountingCanvas above = new CountingCanvas();
        layer.draw(above);
        assertEquals(0, above.roundRects);
    }

    @Test
    public void anIconOutsideTheDrawerDrawsItsOwnBadge() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        BadgeModel.get().setCountsForTest(Collections.singletonMap(PACKAGE, 3));
        FrameLayout root = new FrameLayout(activity);
        PagedViewIcon icon = icon(activity);
        root.addView(icon, new FrameLayout.LayoutParams(120, 160));
        activity.setContentView(root);
        layout(root);

        assertFalse(icon.badgeInLayer());
        CountingCanvas own = new CountingCanvas();
        icon.draw(own);
        assertTrue(own.roundRects >= 1);
    }
}

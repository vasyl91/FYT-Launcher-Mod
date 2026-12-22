package com.android.launcher66;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.preference.PreferenceManager;

import com.android.launcher66.settings.Keys;
import com.android.recycler.AppListBean;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

import java.util.Collections;

/**
 * The badge of a bar's icon is sized and placed by the icon as it is drawn, not by its cell (the owner, 2026-12-22: too
 * large in the vertical bar). In portrait the cells are 1 : 1.7 in the vertical bar and 1.6 : 1 in the horizontal one.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class,
        shadows = {LauncherStrictMode.Screens.class, IconThemesTest.TestPack.class})
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class BarBadgeSizeTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final String PACKAGE = "example.other";

    private final Context context = RuntimeEnvironment.getApplication();
    private final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
    private final Bitmap base = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);

    @Before
    public void setUp() {
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true)
                .putBoolean(Keys.DISPLAY_BADGES_HORIZONTAL, true).putBoolean(Keys.DISPLAY_BADGES_VERTICAL, true)
                .putBoolean(Keys.ICON_SHAPE_HORIZONTAL_BAR, true).putBoolean(Keys.ICON_SHAPE_VERTICAL_BAR, true).apply();
        base.eraseColor(Color.GREEN);
        BadgeModel.get().forgetStyleForTest();
        BadgeModel.get().setCountsForTest(Collections.singletonMap(PACKAGE, 3));
    }

    @After
    public void tearDown() {
        BadgeModel.get().forgetStyleForTest();
        BadgeModel.get().setCountsForTest(Collections.emptyMap());
    }

    /** An icon in a cell of this size, bound as the bars' adapters bind it: the picture, the badge, then the layout. */
    private ImageView icon(boolean horizontal, int width, int height) {
        FrameLayout tile = new FrameLayout(context);
        tile.setClipChildren(false);
        ImageView view = new ImageView(context);
        tile.addView(view);
        AppListBean app = new AppListBean("Other", base, PACKAGE, "Main");
        ReflectionHelpers.callStaticMethod(classOf("com.android.recycler.BarIconImage"), "bind",
                ClassParameter.from(ImageView.class, view), ClassParameter.from(Bitmap.class, base),
                ClassParameter.from(SharedPreferences.class, prefs), ClassParameter.from(boolean.class, horizontal),
                ClassParameter.from(AppListBean.class, app));
        BadgeViews.bindBarIcon(view, PACKAGE, horizontal);
        tile.layout(0, 0, width + 40, height + 40);
        view.layout(20, 20, 20 + width, 20 + height);
        return view;
    }

    private static Class<?> classOf(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    private static BadgeDrawable badge(ImageView view) {
        return ReflectionHelpers.getField(view.getTag(R.id.badge_host), "drawable");
    }

    private void choosePack() throws Exception {
        IconThemesTest.installPack(context, "example.partial", () -> new ColorDrawable(Color.YELLOW));
        IconTarget.HOME.select(prefs, "example.partial", IconVariant.STANDARD);
    }

    @Test
    public void aPackIconsBadgeIsAsLargeAsThePlainIcons() throws Exception {
        for (boolean horizontal : new boolean[]{false, true}) {
            int width = horizontal ? 128 : 80, height = horizontal ? 80 : 136;
            IconTarget.HOME.select(prefs, "", IconVariant.STANDARD);
            float[] plain = badge(icon(horizontal, width, height)).badgeRect();

            choosePack();
            ImageView packed = icon(horizontal, width, height);
            assertEquals("the picture takes the whole cell", -1, packed.getDrawable().getIntrinsicWidth());
            Rect square = new Rect((width - 80) / 2, (height - 80) / 2, (width + 80) / 2, (height + 80) / 2);
            assertEquals(square, badge(packed).getBounds());
            assertArrayEquals(plain, badge(packed).badgeRect(), .01f);

            // Its picture from the pack has come, and a notification more
            IconThemesTest.drainIconLoader();
            BadgeModel.get().setCountsForTest(Collections.singletonMap(PACKAGE, 4));
            BadgeViews.refreshAll(null);
            assertEquals(square, badge(packed).getBounds());
            BadgeModel.get().setCountsForTest(Collections.singletonMap(PACKAGE, 3));
        }
    }

    @Test
    public void theBadgeFollowsANewSizeOfTheIcon() throws Exception {
        choosePack();
        ImageView view = icon(false, 80, 136);
        float before = badge(view).badgeRect()[3] - badge(view).badgeRect()[1];
        view.layout(0, 0, 40, 68);
        assertEquals(new Rect(0, 14, 40, 54), badge(view).getBounds());
        float after = badge(view).badgeRect()[3] - badge(view).badgeRect()[1];
        assertTrue(after < before);
    }

    @Test
    public void anIconWithNoNotificationsHasNoBadge() throws Exception {
        choosePack();
        BadgeModel.get().setCountsForTest(Collections.emptyMap());
        assertNull(badge(icon(false, 80, 136)).badgeRect());
    }
}

package com.android.recycler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.InsetDrawable;
import android.widget.ImageView;
import androidx.preference.PreferenceManager;
import com.android.launcher66.IconStyle;
import com.android.launcher66.IconTarget;
import com.android.launcher66.IconThemesTest;
import com.android.launcher66.IconVariant;
import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.settings.Keys;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** "Apply for horizontal/vertical bar" under Icon shape: each bar's icons take the shape only with its switch. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class BarIconShapeTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();


    private static SharedPreferences prefs() {
        return PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
    }

    @Test @Config(shadows = IconThemesTest.TestPack.class)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void unmatchedIconsStaySquareAcrossSleepResizeAndWarmRebind() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        SharedPreferences p = prefs();
        p.edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.ICON_SHAPE_HORIZONTAL_BAR, true)
                .putBoolean(Keys.ICON_SHAPE_VERTICAL_BAR, true).apply();
        IconThemesTest.installPack(c, "example.partial", () -> new ColorDrawable(Color.YELLOW));
        IconTarget.HOME.select(p, "example.partial", IconVariant.STANDARD);
        for (boolean bottom : new boolean[]{true, false}) {
            ImageView view = new ImageView(c);
            Bitmap base = Bitmap.createBitmap(bottom ? 40 : 192, bottom ? 40 : 192, Bitmap.Config.ARGB_8888);
            base.eraseColor(Color.GREEN);
            AppListBean app = new AppListBean("Other", base, "other.app", bottom ? "Bottom" : "Side");
            BarIconImage.bind(view, base, p, bottom, app);
            view.layout(0, 0, 30, 30);
            view.layout(0, 0, 0, 0);
            view.layout(0, 0, bottom ? 136 : 80, bottom ? 80 : 136);
            IconThemesTest.drainIconLoader();
            assertFitted(view);
            BarIconImage.bind(view, base, p, bottom, app);
            view.layout(0, 0, bottom ? 46 : 78, bottom ? 78 : 46);
            assertFitted(view);
        }
    }

    private static void assertFitted(ImageView view) {
        int width = view.getWidth(), height = view.getHeight();
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        view.draw(new android.graphics.Canvas(bitmap));
        int count = 0;
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            if (bitmap.getPixel(x, y) == Color.GREEN) count++;
        }
        int side = Math.min(width, height);
        assertEquals(side * side, count);
        assertEquals(Color.GREEN, bitmap.getPixel(width / 2, height / 2));
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(0, 0));
    }

    @Test @Config(shadows = IconThemesTest.TestPack.class, qualifiers = "night")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void bothBarsShareTheHomePackBeforeAndAfterTheBaseBitmapArrives() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        SharedPreferences p = prefs();
        p.edit().putBoolean(Keys.USER_LAYOUT, true).putString(IconTarget.HOME.shapeKey, "Round")
                .putBoolean(Keys.ICON_SHAPE_HORIZONTAL_BAR, true)
                .putBoolean(Keys.ICON_SHAPE_VERTICAL_BAR, true).apply();
        int[] loads = {0};
        IconThemesTest.installPack(c, "example.arc", () -> {
            loads[0]++;
            AdaptiveIconDrawable icon = new AdaptiveIconDrawable(new ColorDrawable(0xff2a3042),
                    new InsetDrawable(new ColorDrawable(0xffcedaff), .25f));
            icon.setChangingConfigurations(ActivityInfo.CONFIG_UI_MODE);
            return icon;
        });
        IconThemesTest.installPack(c, "example.lawn", () -> new ColorDrawable(Color.YELLOW));
        IconTarget.HOME.select(p, "example.arc", true);
        IconTarget.DRAWER.select(p, "example.lawn", true);
        AppListBean app = new AppListBean("Example", "example.app", "example.app.Main");
        ImageView horizontal = new ImageView(c), vertical = new ImageView(c);
        BarIconImage.bind(horizontal, null, p, true, app);
        BarIconImage.bind(vertical, null, p, false, app);
        IconThemesTest.drainIconLoader();
        assertEquals(1, loads[0]);
        assertNotSame(horizontal.getDrawable(), vertical.getDrawable());
        Bitmap first = IconThemesTest.drawIcon(horizontal.getDrawable());
        assertEquals(0xff2a3042, first.getPixel(4, 32));
        assertEquals(0xffcedaff, first.getPixel(32, 32));
        assertTrue(first.sameAs(IconThemesTest.drawIcon(vertical.getDrawable())));

        Bitmap base = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
        for (boolean bottom : new boolean[]{true, false}) {
            p.edit().putBoolean(Keys.ICON_SHAPE_HORIZONTAL_BAR, bottom)
                    .putBoolean(Keys.ICON_SHAPE_VERTICAL_BAR, !bottom).apply();
            BarIconImage.bind(horizontal, base, p, true, app);
            BarIconImage.bind(vertical, base, p, false, app);
            assertTrue(first.sameAs(IconThemesTest.drawIcon((bottom ? horizontal : vertical).getDrawable())));
            assertSame(base, ((BitmapDrawable) (bottom ? vertical : horizontal).getDrawable()).getBitmap());
        }
        assertEquals(1, loads[0]);
    }

    @Test public void onlyAnEnabledBarFollowsTheHomePackEvenWithTheDefaultShape() {
        SharedPreferences p = prefs();
        p.edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.ICON_SHAPE_VERTICAL_BAR, true).apply();
        String vertical = BarIconImage.signature(p, false);
        String horizontal = BarIconImage.signature(p, true);
        p.edit().putString("drawer_icon_pack", "drawer.pack").apply();
        assertEquals(vertical, BarIconImage.signature(p, false));
        p.edit().putString("home_icon_pack", "builtin:marshmallow").apply();
        assertNotEquals(vertical, BarIconImage.signature(p, false));
        assertEquals(horizontal, BarIconImage.signature(p, true));
        Bitmap bitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
        AppListBean app = new AppListBean("Settings", bitmap, "com.android.settings", "Main");
        ImageView view = new ImageView(RuntimeEnvironment.getApplication());
        BarIconImage.bind(view, bitmap, p, false, app);
        org.junit.Assert.assertNotNull(view.getDrawable());
        if (view.getDrawable() instanceof BitmapDrawable shown) assertNotSame(bitmap, shown.getBitmap());
        BarIconImage.bind(view, bitmap, p, true, app);
        assertSame(bitmap, ((BitmapDrawable) view.getDrawable()).getBitmap());
        IconTarget.HOME.select(p, "partial.pack", IconVariant.LIGHT);
        String light = BarIconImage.signature(p, false);
        IconTarget.HOME.select(p, "partial.pack", IconVariant.DARK);
        assertNotEquals(light, BarIconImage.signature(p, false));
        assertEquals(horizontal, BarIconImage.signature(p, true));
    }

    @Test public void eachBarFollowsItsOwnSwitch() {
        SharedPreferences p = prefs();
        p.edit().putString("icon_shape", "Teardrop").apply();
        assertNull(BarIconImage.shape(p, true));
        assertNull(BarIconImage.shape(p, false));

        p.edit().putBoolean(Keys.ICON_SHAPE_HORIZONTAL_BAR, true).apply();
        assertEquals("Teardrop", BarIconImage.shape(p, true));
        assertNull(BarIconImage.shape(p, false));

        p.edit().putBoolean(Keys.ICON_SHAPE_VERTICAL_BAR, true).apply();
        assertEquals("Teardrop", BarIconImage.shape(p, false));
    }

    @Test public void theDefaultShapeLeavesTheIconsAsTheyAre() {
        SharedPreferences p = prefs();
        p.edit().putBoolean(Keys.ICON_SHAPE_HORIZONTAL_BAR, true).putString("icon_shape", "Default").apply();
        assertNull(BarIconImage.shape(p, true));
    }

    /** An app the icon cache has not drawn counts as legacy: it keeps its picture with "Reshape legacy icons" off. */
    @Test public void aLegacyIconTakesTheBarsShapeOnlyWithReshapeLegacy() {
        SharedPreferences p = prefs();
        p.edit().clear().putString("icon_shape", "Teardrop").putBoolean(Keys.ICON_SHAPE_HORIZONTAL_BAR, true).apply();
        String bar = BarIconImage.shape(p, true);
        assertEquals("Teardrop", BarIconImage.shapeOf(p, bar, "com.example", "com.example.Main"));
        String before = BarIconImage.signature(p, true);

        p.edit().putBoolean(Keys.ICON_RESHAPE_LEGACY, false).apply();
        assertNull(BarIconImage.shapeOf(p, bar, "com.example", "com.example.Main"));
        assertNotEquals("the bar binds again", before, BarIconImage.signature(p, true));
        assertNull(BarIconImage.shapeOf(p, null, "com.example", "com.example.Main"));
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void aShapedIconIsANewPictureOfTheSameSizeAndKeptForTheNextBind() {
        Bitmap icon = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
        ImageView view = new ImageView(RuntimeEnvironment.getApplication());

        BarIconImage.show(view, icon, null);
        assertSame(icon, ((BitmapDrawable) view.getDrawable()).getBitmap());

        icon.eraseColor(Color.BLUE);
        view.layout(0, 0, 48, 48);
        Bitmap first = null;
        for (int bind = 0; bind < 2; bind++) {
            BarIconImage.show(view, icon, "Round");
            Bitmap drawn = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
            view.draw(new android.graphics.Canvas(drawn));
            Bitmap shaped = IconStyle.reshape(icon, "Round");
            assertNotSame(icon, shaped);
            assertEquals(48, shaped.getWidth());
            assertTrue(drawn.sameAs(shaped));
            assertEquals(Color.BLUE, drawn.getPixel(24, 24));
            assertEquals(Color.TRANSPARENT, drawn.getPixel(0, 0));
            if (first == null) first = shaped;
            else assertSame(first, shaped);
        }

        BarIconImage.show(view, null, "Round");
        assertNull(view.getDrawable());
    }
}

package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class IconThemesTest {
    @Test public void defaultAndFlowerPreviewsHaveVisibleSilhouettesAtTileSize() {
        Context context = RuntimeEnvironment.getApplication();
        for (String shape : new String[]{"Default", "Flower"}) {
            Drawable sample = IconStyle.sample(context, shape, Color.GREEN);
            Bitmap rendered = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
            sample.setBounds(0, 0, 128, 128);
            sample.draw(new Canvas(rendered));
            assertEquals(Color.GREEN, rendered.getPixel(64, 64));
            if ("Flower".equals(shape)) {
                assertEquals(Color.GREEN, rendered.getPixel(64, 2));
                assertEquals(Color.GREEN, rendered.getPixel(125, 64));
                assertEquals(0, Color.alpha(rendered.getPixel(22, 22)));
                assertEquals(Color.GREEN, rendered.getPixel(28, 28));
            }
        }
    }

    @Test public void switchingBetweenSystemAndMarshmallowKeepsMappedAndOrdinaryIconsVisible() {
        Context context = RuntimeEnvironment.getApplication();
        Bitmap original = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        original.eraseColor(Color.RED);
        Bitmap rendered = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        for (String shape : new String[]{"Default", "Round"}) {
            for (String pack : new String[]{"", MarshmallowIcons.PACK, ""}) {
                HomePrefs.of(context).edit().putString("icon_pack", pack).putString("icon_shape", shape).apply();
                for (String pkg : new String[]{"com.android.settings", "example.unmapped"}) {
                    Drawable source = Utilities.createIconDrawable(original);
                    source.setBounds(0, 0, 64, 64);
                    Drawable result = IconThemes.resolve(context, new ComponentName(pkg, "Main"), source);
                    assertEquals(new Rect(0, 0, 64, 64), result.getBounds());
                    rendered.eraseColor(Color.TRANSPARENT);
                    result.draw(new Canvas(rendered));
                    int[] pixels = new int[64 * 64];
                    rendered.getPixels(pixels, 0, 64, 0, 0, 64, 64);
                    int visible = 0;
                    for (int pixel : pixels) if (Color.alpha(pixel) != 0) visible++;
                    assertTrue(pack + " / " + shape + " / " + pkg, visible > 100);
                    if (pack.isEmpty() || pkg.equals("example.unmapped")) {
                        assertEquals(Color.RED, rendered.getPixel(32, 32));
                    }
                }
            }
        }
    }

    /** Draws {@code icon} at 64 px and gives the alpha of its corner pixel: 0 where a round shape cut it. */
    private static int cornerAlpha(Drawable icon) {
        Bitmap rendered = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        icon.setBounds(0, 0, 64, 64);
        icon.draw(new Canvas(rendered));
        return Color.alpha(rendered.getPixel(1, 1));
    }

    /** "Reshape legacy icons" (the owner, 2026-12-14): off, a legacy picture keeps its look; an adaptive one never. */
    @Test public void aLegacyPictureTakesTheShapeOnlyWithReshapeLegacy() {
        Context context = RuntimeEnvironment.getApplication();
        Bitmap square = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        square.eraseColor(Color.RED);
        ComponentName unknown = new ComponentName("example.legacy", "Main");
        for (boolean reshape : new boolean[]{true, false}) {
            HomePrefs.of(context).edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true)
                    .putString("icon_shape", "Round")
                    .putBoolean(com.android.launcher66.settings.Keys.ICON_RESHAPE_LEGACY, reshape).commit();
            Drawable source = Utilities.createIconDrawable(square);
            source.setBounds(0, 0, 64, 64);
            // An activity the icon cache did not draw counts as legacy
            assertEquals("legacy, reshape " + reshape, reshape ? 0 : 255,
                    cornerAlpha(IconThemes.resolve(context, unknown, source)));
            Drawable adaptive = new android.graphics.drawable.AdaptiveIconDrawable(
                    new android.graphics.drawable.ColorDrawable(Color.RED), null);
            adaptive.setBounds(0, 0, 64, 64);
            assertEquals("adaptive, reshape " + reshape, 0, cornerAlpha(IconThemes.shaped(context, adaptive, false)));
        }
    }

    /** The pictures of "Edit shortcut" take the icon shape too (the owner, 2026-12-14). */
    @Test public void anEditedPictureTakesTheIconShape() {
        Context context = RuntimeEnvironment.getApplication();
        AppInfo info = new AppInfo();
        info.componentName = new ComponentName("example.edited", "Main");
        info.iconBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        info.iconBitmap.eraseColor(Color.RED);
        HomePrefs.of(context).edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true)
                .putString("icon_shape", "Round")
                .putString(ShortcutEditor.key(info.componentName) + "mode", "original").commit();
        Drawable own = Utilities.createIconDrawable(info.iconBitmap);
        own.setBounds(0, 0, 64, 64);
        Drawable shown = ShortcutEditor.drawable(context, info, own);
        assertEquals(new Rect(0, 0, 64, 64), shown.getBounds());
        assertEquals("the corner is cut by the round shape", 0, cornerAlpha(shown));
    }
}

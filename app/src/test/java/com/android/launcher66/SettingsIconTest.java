package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.SettingsActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** The gear of the launcher's icon "Settings" is whole in every icon shape (the owner, 2026-12-25; SettingsIcon). */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SettingsIconTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final String[] SHAPES = {"Round", "Square", "Rounded square", "Teardrop", "Vessel", "Flower", "Pentagon",
            "Hexagon", "Hexagon (flat)", "Heptagon", "Octagon", "Crop", "Squircle"};
    private static final int SIDE = 192;
    /** The gear's upper right tooth, outside of a round icon. */
    private static final int TOOTH_X = 181, TOOTH_Y = 30;

    private final Context c = RuntimeEnvironment.getApplication();
    private final HomePrefs prefs = HomePrefs.of(c);
    private final ComponentName settings = new ComponentName(c, SettingsActivity.class);

    private static Bitmap draw(Drawable icon) {
        Bitmap picture = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
        icon.setBounds(0, 0, SIDE, SIDE);
        icon.draw(new Canvas(picture));
        return picture;
    }

    /** The app's own picture as the icon cache has it. */
    private Drawable own() {
        return new BitmapDrawable(c.getResources(), draw(c.getDrawable(R.mipmap.ic_settings)));
    }

    private static void assertGear(String what, Bitmap icon) {
        assertEquals(what + ": a tooth of the gear", 255, Color.alpha(icon.getPixel(TOOTH_X, TOOTH_Y)));
        assertEquals(what + ": the top of the gear", 255, Color.alpha(icon.getPixel(143, 8)));
    }

    @Test public void theNameIsThatOfTheActivity() {
        assertEquals(SettingsActivity.class.getName(), SettingsIcon.ACTIVITY);
        assertTrue(SettingsIcon.is(settings));
        assertFalse(SettingsIcon.is(new ComponentName("example.app", "example.app.Main")));
        assertFalse(SettingsIcon.is(null));
    }

    @Test public void theGearIsWholeInEveryShapeAndInTwoColors() {
        IconColors colors = new IconColors(Color.WHITE, Color.BLUE);
        for (String shape : SHAPES) {
            assertGear(shape, draw(new SettingsIcon(null).in(shape)));
            Bitmap themed = draw(new SettingsIcon(colors).in(shape));
            assertGear(shape + " in two colours", themed);
            assertEquals(Color.WHITE, themed.getPixel(TOOTH_X, TOOTH_Y));
            assertEquals("the ground", Color.BLUE, themed.getPixel(96, 110));
        }
        // The shape still is that of the ground
        assertEquals(255, Color.alpha(draw(new SettingsIcon(null).in("Square")).getPixel(6, 186)));
        assertEquals(0, Color.alpha(draw(new SettingsIcon(null).in("Round")).getPixel(6, 186)));
    }

    @Test public void bothPlacesShowItWholeAndWithoutAShapeAsItIs() throws Exception {
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).apply();
        Drawable own = own();
        for (IconTarget target : IconTarget.values()) {
            Drawable plain = IconThemes.forView(c, settings, own, target);
            assertSame("the app's own picture", own, plain);
            prefs.edit().putString(target.shapeKey, "Round").apply();
            assertGear(target + " shaped", draw(IconThemes.forView(c, settings, own, target)));
            // "Reshape legacy icons" off leaves the picture alone, as for every icon of its kind
            prefs.edit().putBoolean(target.reshapeKey, false).apply();
            assertSame(own, IconThemes.forView(c, settings, own, target));
        }
    }

    /** "Original icon" of "Edit shortcut" on both places, and the bars with a shape and no pack. */
    @Test public void theOriginalIconAndTheBarsShowItWholeToo() throws Exception {
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).putString(IconTarget.DRAWER.shapeKey, "Flower")
                .putString(IconTarget.HOME.shapeKey, "Pentagon")
                .putString(ShortcutEditor.key(settings) + "mode", "original")
                .putString("shortcut_style_5_mode", "original").apply();
        AppInfo app = new AppInfo();
        app.title = "Settings";
        app.componentName = settings;
        app.intent = new android.content.Intent().setComponent(settings);
        app.iconBitmap = ((BitmapDrawable) own()).getBitmap();
        assertGear("drawer", draw(ShortcutEditor.drawable(c, app, own())));
        ShortcutInfo item = app.makeShortcut();
        item.id = 5;
        Drawable home = ShortcutEditor.drawable(c, item, own());
        IconThemesTest.drainIconLoader();
        assertGear("home", draw(home));
        assertGear("bar", draw(IconThemes.ownSettings(settings.getPackageName(), settings.getClassName(), "Round")));
        assertEquals(null, IconThemes.ownSettings("example.app", "example.app.Main", "Round"));
    }
}

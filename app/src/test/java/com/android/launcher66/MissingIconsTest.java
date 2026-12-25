package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;

import com.android.launcher66.settings.Keys;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.Set;

/** The icons of the apps that an icon pack does not have (the owner, 2026-12-25; MissingIcons). */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class,
        shadows = {LauncherStrictMode.Screens.class, IconThemesTest.TestPack.class})
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MissingIconsTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final String PACK = "example.lines";
    /** The pack has the first and not the other two. */
    private static final ComponentName KNOWN = new ComponentName("example.app", "example.app.Main"),
            OTHER = new ComponentName("other.app", "other.app.Main"), THIRD = new ComponentName("third.app", "third.app.Main");
    private static final IconColors PAIR = new IconColors(0xff102030, 0xffe0d0c0);
    /** What the pack's own icons are drawn in. */
    private static final IconColors PACKS = new IconColors(Color.YELLOW, Color.RED);

    private final Context c = RuntimeEnvironment.getApplication();
    private final HomePrefs prefs = HomePrefs.of(c);
    private final Drawable source = new BitmapDrawable(c.getResources(),
            Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888));

    /** A sign on a ground of its own, the sign over the middle third. */
    private static Drawable icon(int ground, int sign) {
        return new AdaptiveIconDrawable(new ColorDrawable(ground), new InsetDrawable(new ColorDrawable(sign), .36f));
    }

    @Before public void install() {
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).apply();
        IconThemesTest.installPack(c, PACK, () -> icon(Color.RED, Color.YELLOW));
        shadowOf(c.getPackageManager()).addActivityIcon(OTHER, icon(0xff206040, Color.WHITE));
        shadowOf(c.getPackageManager()).addActivityIcon(THIRD, icon(Color.WHITE, 0xff802060));
        for (IconTarget target : IconTarget.values()) target.select(prefs, PACK, false);
    }

    private Drawable shown(ComponentName app, IconTarget target) throws Exception {
        Drawable icon = IconThemes.forView(c, app, source, target);
        IconThemesTest.drainIconLoader();
        return icon;
    }

    private static void assertColors(String what, IconColors colors, Drawable icon) {
        Bitmap drawn = IconThemesTest.drawIcon(icon);
        assertEquals(what + ": the sign", Integer.toHexString(colors.ink()), Integer.toHexString(drawn.getPixel(32, 32)));
        assertEquals(what + ": the ground", Integer.toHexString(colors.paper()),
                Integer.toHexString(drawn.getPixel(32, 12)));
    }

    private static Drawable unwrap(Drawable icon) {
        while (icon instanceof android.graphics.drawable.DrawableWrapper wrapper) icon = wrapper.getDrawable();
        return icon;
    }

    @Test public void offEveryIconIsWhatItWas() throws Exception {
        for (IconTarget target : IconTarget.values()) {
            assertNull(target.missing(c, prefs, OTHER));
            assertSame(source, unwrap(shown(OTHER, target)));
            // A choice of apps does nothing without the switch
            String before = target.signature(prefs);
            target.ownColors(prefs, OTHER, true);
            target.selectMissingColors(prefs, PAIR);
            assertEquals(before, target.signature(prefs));
            assertSame(source, unwrap(shown(OTHER, target)));
        }
    }

    @Test public void withoutAPackEveryIconIsMadeAndTheNextChoiceGivesTheSwitchBack() throws Exception {
        shadowOf(c.getPackageManager()).addActivityIcon(KNOWN, icon(0xff303030, Color.CYAN));
        for (IconTarget target : IconTarget.values()) {
            boolean before = target == IconTarget.HOME;
            prefs.edit().putBoolean(target.missingKey, before).apply();
            target.selectWithoutPack(prefs);
            assertTrue(target.withoutPack(prefs));
            assertEquals("", target.pack(prefs));
            assertColors("Material You", IconColors.defaults(c), shown(OTHER, target));
            assertColors("also an app of the pack chosen before", IconColors.defaults(c), shown(KNOWN, target));
            assertColors("synchronous", IconColors.defaults(c), IconThemes.resolve(c, THIRD, source, target));
            assertNotNull(IconThemes.missingSample(c, KNOWN, target));
            target.ownColors(prefs, THIRD, true);
            target.selectMissingColors(prefs, PAIR);
            assertColors("the user's own", PAIR, shown(THIRD, target));
            // Chosen once more it does not take its own switch for the user's
            target.selectWithoutPack(prefs);

            target.select(prefs, PACK, false);
            assertFalse(target.withoutPack(prefs));
            assertEquals(before, target.makesMissing(prefs));
            assertColors("the pack's", new IconColors(Color.YELLOW, Color.RED), shown(KNOWN, target));
            for (String key : prefs.getAll().keySet()) assertFalse(key, key.endsWith("_with_pack"));
        }
    }

    @Test public void theOldThemedIconsWithoutAPackAreNotIt() throws Exception {
        IconTarget home = IconTarget.HOME;
        home.select(prefs, "", true);
        assertFalse(home.withoutPack(prefs));
        assertNull(IconThemes.missingSample(c, OTHER, home));
        home.selectWithoutPack(prefs);
        home.restoreDefaults(prefs);
        assertFalse(home.withoutPack(prefs));
        assertFalse(home.makesMissing(prefs));
        for (String key : prefs.getAll().keySet()) assertFalse(key, key.startsWith(home.missingKey));
    }

    @Test public void onlyTheAppsThePackDoesNotHaveAreMadeAndTheChosenOnesInTheUsersColors() throws Exception {
        IconTarget home = IconTarget.HOME;
        prefs.edit().putBoolean(home.missingKey, true).apply();
        home.ownColors(prefs, THIRD, true);
        home.selectMissingColors(prefs, PAIR);
        assertColors("as the pack's", PACKS, shown(OTHER, home));
        assertColors("the user's own", PAIR, shown(THIRD, home));
        assertColors("the pack's", PACKS, shown(KNOWN, home));
        assertColors("synchronous", PAIR, IconThemes.resolve(c, THIRD, source, home));
        // The drawer has a switch of its own
        assertSame(source, unwrap(shown(OTHER, IconTarget.DRAWER)));

        home.ownColors(prefs, THIRD, false);
        assertColors("as the pack's again", PACKS, shown(THIRD, home));
        assertEquals(Set.of(), home.ownColorApps(prefs));
    }

    /** The owner, 2026-12-26: the colours go with the chosen style. */
    @Test public void everyStyleGivesTheMissingAppsItsOwnColors() throws Exception {
        IconColors light = new IconColors(0xff203040, 0xfff0f0e0), dark = new IconColors(0xffc0d0ff, 0xff181820),
                other = new IconColors(0xff004020, 0xffa0e0b0);
        Context c = packWith(light, dark, other);
        IconTarget home = IconTarget.HOME;
        prefs.edit().putBoolean(home.missingKey, true).apply();
        java.util.Map<IconVariant, IconColors> expected = new java.util.EnumMap<>(java.util.Map.of(
                IconVariant.STANDARD, light, IconVariant.LIGHT, light, IconVariant.DARK, dark, IconVariant.ALTERNATIVE, other,
                IconVariant.MATERIAL, light, IconVariant.CUSTOM, PAIR));
        java.util.Set<String> signatures = new java.util.HashSet<>();
        for (IconVariant style : expected.keySet()) {
            if (style == IconVariant.CUSTOM) home.selectColors(prefs, PACK, PAIR);
            else home.select(prefs, PACK, style);
            assertTrue(signatures.add(home.signature(prefs)));
            Drawable missing = IconThemes.forView(c, OTHER, source, home), known = IconThemes.forView(c, KNOWN, source, home);
            IconThemesTest.drainIconLoader();
            assertColors(style + ", the pack's", expected.get(style), known);
            assertColors(style + ", made", expected.get(style), missing);
            java.util.concurrent.FutureTask<IconColors> setting =
                    new java.util.concurrent.FutureTask<>(() -> IconThemes.missingStyle(c, home));
            ShortcutEditor.later(setting);
            assertEquals(style + " in the settings", expected.get(style), setting.get(10, java.util.concurrent.TimeUnit.SECONDS));
        }
    }

    /** A pack with night colours and alternatives, in these pairs. */
    private Context packWith(IconColors light, IconColors dark, IconColors other) {
        Context app = new android.content.ContextWrapper(c) {
            @Override public Context getApplicationContext() { return this; }
            @Override public Context createPackageContext(String pkg, int flags) { return this; }
            @Override public Context createConfigurationContext(android.content.res.Configuration override) {
                android.content.res.Resources selected = resources(override, light, dark, other);
                return new android.content.ContextWrapper(this) {
                    @Override public android.content.res.Resources getResources() { return selected; }
                };
            }
        };
        org.robolectric.shadows.ShadowPackageManager.resources.put(PACK,
                resources(c.getResources().getConfiguration(), light, dark, other));
        IconThemes.invalidate(PACK);
        return app;
    }

    private android.content.res.Resources resources(android.content.res.Configuration of, IconColors light, IconColors dark,
                                                    IconColors other) {
        android.content.res.Resources base = c.getResources();
        boolean night = (of.uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        android.content.res.Configuration config = new android.content.res.Configuration(base.getConfiguration());
        config.uiMode = of.uiMode;
        return new android.content.res.Resources(base.getAssets(), base.getDisplayMetrics(), config) {
            @Override public int getIdentifier(String name, String type, String pkg) {
                return name.equals("mm_settings") ? 1 : name.equals("mm_settings_alt") ? 2 : 0;
            }
            @Override public Drawable getDrawable(int id, Theme theme) {
                IconColors colors = id == 2 ? other : night ? dark : light;
                Drawable icon = icon(colors.paper(), colors.ink());
                icon.setChangingConfigurations(android.content.pm.ActivityInfo.CONFIG_UI_MODE);
                return icon;
            }
        };
    }

    /** Lines without a ground, and icons that have nothing in common. */
    @Test public void aPackWithoutAPairOfItsOwnGetsThatOfMaterialYou() throws Exception {
        IconTarget home = IconTarget.HOME;
        prefs.edit().putBoolean(home.missingKey, true).apply();
        IconThemesTest.installPack(c, PACK, () -> new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[] {Color.RED, Color.GREEN, Color.BLUE}));
        for (IconVariant style : new IconVariant[] {IconVariant.STANDARD, IconVariant.LIGHT, IconVariant.DARK}) {
            home.select(prefs, PACK, style);
            assertColors(style.name(), style == IconVariant.STANDARD ? IconColors.defaults(c)
                    : IconColors.defaults(c, style == IconVariant.DARK), shown(OTHER, home));
        }

        IconThemesTest.installPack(c, PACK, () -> icon(Color.TRANSPARENT, Color.WHITE));
        home.select(prefs, PACK, false);
        assertColors("white lines", new IconColors(Color.WHITE, IconThemes.shade(c, false)), shown(OTHER, home));
        IconThemesTest.installPack(c, PACK, () -> icon(Color.TRANSPARENT, Color.BLACK));
        assertColors("black lines", new IconColors(Color.BLACK, IconThemes.shade(c, true)), shown(OTHER, home));
    }

    @Test public void theChosenColorsOfThePackAreTheFirstOfferAndEveryChangeIsAnotherSignature() {
        IconTarget home = IconTarget.HOME;
        assertEquals(IconColors.defaults(c), home.missingColors(c, prefs));
        home.selectColors(prefs, PACK, PAIR);
        assertEquals(PAIR, home.missingColors(c, prefs));
        java.util.Set<String> signatures = new java.util.HashSet<>();
        assertTrue(signatures.add(home.signature(prefs)));
        prefs.edit().putBoolean(home.missingKey, true).apply();
        assertTrue(signatures.add(home.signature(prefs)));
        home.ownColors(prefs, OTHER, true);
        assertTrue(signatures.add(home.signature(prefs)));
        home.selectMissingColors(prefs, new IconColors(Color.BLACK, Color.WHITE));
        assertTrue(signatures.add(home.signature(prefs)));
        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith("home_icon")) assertTrue(key, CreatorKeys.contains(key));
        }

        home.restoreDefaults(prefs);
        assertNull(home.missing(c, prefs, OTHER));
        assertEquals(Set.of(), home.ownColorApps(prefs));
        assertEquals(IconColors.defaults(c), home.missingColors(c, prefs));
    }

    /** Without its pack the place shows the system's icons, so no app is "missing" from it. */
    @Test public void anUninstalledPackAndTheBuiltInIconsMakeNone() throws Exception {
        IconTarget home = IconTarget.HOME;
        prefs.edit().putBoolean(home.missingKey, true).apply();
        home.select(prefs, "removed.pack", false);
        assertSame(source, unwrap(shown(OTHER, home)));
        home.select(prefs, "", false);
        assertSame(source, unwrap(shown(OTHER, home)));
        home.select(prefs, MarshmallowIcons.PACK, false);
        assertSame(source, unwrap(shown(OTHER, home)));
    }

    /** "Custom colors" of "Edit shortcut": with the switch off, with a pack and without one, on both places. */
    @Test public void oneIconCanHaveAPairOfItsOwn() throws Exception {
        prefs.edit().putString(ShortcutEditor.key(OTHER) + "mode", PAIR.mode())
                .putString(ShortcutEditor.key(KNOWN) + "mode", PAIR.mode())
                .putString("shortcut_style_9_mode", PAIR.mode()).apply();
        for (String pack : new String[] {PACK, "", MarshmallowIcons.PACK, "removed.pack"}) {
            for (IconTarget target : IconTarget.values()) target.select(prefs, pack, false);
            AppInfo app = new AppInfo();
            app.title = "Other";
            app.componentName = OTHER;
            app.intent = new android.content.Intent().setComponent(OTHER);
            app.iconBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
            Drawable drawer = ShortcutEditor.drawable(c, app, source);
            ShortcutInfo item = app.makeShortcut();
            item.id = 9;
            Drawable home = ShortcutEditor.drawable(c, item, source);
            item.id = 10;
            Drawable untouched = ShortcutEditor.drawable(c, item, source);
            IconThemesTest.drainIconLoader();
            assertColors("drawer, pack \"" + pack + "\"", PAIR, drawer);
            assertColors("home, pack \"" + pack + "\"", PAIR, home);
            assertSame(source, unwrap(untouched));
        }
        // An app the pack has keeps the pack's sign
        IconTarget.DRAWER.select(prefs, PACK, false);
        AppInfo known = new AppInfo();
        known.title = "Known";
        known.componentName = KNOWN;
        Drawable icon = ShortcutEditor.drawable(c, known, source);
        IconThemesTest.drainIconLoader();
        assertColors("the pack's sign", PAIR, icon);
    }

    @Test public void aSavedPairComesBackAndADamagedOneIsNone() {
        assertEquals(PAIR, IconColors.ofMode(PAIR.mode()));
        assertEquals(new IconColors(0, 1), IconColors.ofMode(new IconColors(0, 1).mode()));
        for (String mode : new String[] {null, "", "original", "icon-1.png", "colors-", "colors-xyz"}) {
            assertNull(mode, IconColors.ofMode(mode));
        }
    }

    @Test public void aPictureOfOneColorKeepsItsOwnIconAndTheListLeavesItOut() throws Exception {
        prefs.edit().putBoolean(IconTarget.HOME.missingKey, true).apply();
        shadowOf(c.getPackageManager()).addActivityIcon(THIRD, new ColorDrawable(Color.GREEN));
        assertSame(source, unwrap(shown(THIRD, IconTarget.HOME)));
        java.util.List<Drawable> samples = new java.util.ArrayList<>();
        ShortcutEditor.later(() -> {
            for (ComponentName app : new ComponentName[] {THIRD, KNOWN, OTHER}) {
                samples.add(IconThemes.missingSample(c, app, IconTarget.HOME));
            }
        });
        IconThemesTest.drainIconLoader();
        assertNull("one colour", samples.get(0));
        assertNull("the pack has it", samples.get(1));
        assertNotNull(samples.get(2));
    }

    /** The launcher's own icon has its house and gear in the two colours, and the shape does not cut them. */
    @Test public void theLaunchersOwnSettingsIsDrawnInTheColors() throws Exception {
        prefs.edit().putBoolean(IconTarget.HOME.missingKey, true).putString(IconTarget.HOME.shapeKey, "Round").apply();
        ComponentName settings = new ComponentName(c, com.android.launcher66.settings.SettingsActivity.class);
        Bitmap drawn = IconThemesTest.drawIcon(shown(settings, IconTarget.HOME));
        assertEquals(PACKS.ink(), drawn.getPixel(60, 10));
        assertEquals(PACKS.paper(), drawn.getPixel(32, 37));
    }
}

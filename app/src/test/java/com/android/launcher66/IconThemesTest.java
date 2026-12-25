package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowPackageManager;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class IconThemesTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Test public void bothTargetsInheritExistingSettingsUntilEditedAndStockIgnoresBoth() {
        Context c = RuntimeEnvironment.getApplication();
        HomePrefs p = HomePrefs.of(c);
        p.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true)
                .putString("icon_pack", "old.pack").putString("icon_shape", "Flower")
                .putBoolean("themed_icons", true).putBoolean("icon_reshape_legacy", false).apply();
        IconTarget home = IconTarget.HOME, drawer = IconTarget.DRAWER;
        assertEquals(home.signature(p), drawer.signature(p));
        home.select(p, "new.pack", false);
        p.edit().putString(home.shapeKey, "Round").putBoolean(home.reshapeKey, true).apply();
        assertEquals("old.pack", drawer.pack(p));
        assertEquals("Flower", drawer.shape(p));
        assertTrue(drawer.themed(p));
        assertTrue(!drawer.reshape(p));
        drawer.select(p, "", false);
        assertEquals("", drawer.pack(p));
        assertEquals("new.pack", home.pack(p));
        assertEquals("Round", home.shape(p));
        p.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, false).apply();
        for (IconTarget target : IconTarget.values()) {
            assertEquals("", target.pack(p));
            assertEquals("Default", target.shape(p));
            assertTrue(target.reshape(p));
            assertTrue(!target.themed(p));
        }
    }

    @Test public void appFilterPrefersAnExactComponentThenAnAliasAndAcceptsResourceNames() throws Exception {
        org.xmlpull.v1.XmlPullParser xml = android.util.Xml.newPullParser();
        xml.setInput(new java.io.StringReader("""
                <resources>
                  <item component="ComponentInfo{example.app/example.app.First}" drawable="first" />
                  <item component="ComponentInfo{example.app/.Second}" drawable="@drawable/second" />
                  <item component="another.app/another.app.Main" drawable="third" />
                  <icon package="mono.app" drawable="@drawable/layers" />
                </resources>"""));
        java.util.Map<String, String> names = new java.util.HashMap<>();
        IconThemes.parseFilter(xml, names, RuntimeEnvironment.getApplication().getResources());
        assertEquals("second", IconThemes.lookup(names, new ComponentName("example.app", "example.app.Second")));
        assertEquals("first", IconThemes.lookup(names, new ComponentName("example.app", "example.app.Alias")));
        assertEquals("third", IconThemes.lookup(names, new ComponentName("another.app", "another.app.Main")));
        assertEquals("layers", IconThemes.lookup(names, new ComponentName("mono.app", "Main")));
        org.junit.Assert.assertNull(IconThemes.lookup(names, new ComponentName("missing.app", "Main")));
    }

    /** Use this module's real drawable resources as a pack, substituting only its appfilter file. */
    @org.robolectric.annotation.Implements(value = IconCatalogue.class, isInAndroidSdk = false)
    public static class TestPack {
        static volatile boolean onlyGrayscale;
        static int reads;
        @org.robolectric.annotation.Implementation
        protected static void read(android.content.res.Resources resources, String pkg, String file,
                                   IconCatalogue.Reader reader) throws Exception {
            // JVM XML fixtures do not touch Android's disk. Emit its disk signal on the actual loading thread.
            org.robolectric.util.ReflectionHelpers.callStaticMethod(android.os.StrictMode.class, "noteDiskRead");
            reads++;
            org.xmlpull.v1.XmlPullParser xml = android.util.Xml.newPullParser();
            if (onlyGrayscale) {
                if (!file.equals("grayscale_icon_map")) throw new java.io.FileNotFoundException(file);
                xml.setInput(new java.io.StringReader("""
                        <icons><icon package="example.app" drawable="@drawable/mm_settings" /></icons>"""));
                reader.read(xml);
                return;
            }
            xml.setInput(new java.io.StringReader("""
                    <resources>
                        <item component="ComponentInfo{example.app/.Main}" drawable="mm_settings" />
                        <calendar component="calendar.app/.Main" prefix="date_" />
                        <item component="clock.app/.Main" drawable="moving_clock" />
                        <dynamic-clock drawable="moving_clock" hourLayerIndex="0" minuteLayerIndex="1" />
                    </resources>"""));
            reader.read(xml);
        }
    }

    // Both packages map the same activity to the same resource name and numeric ID.
    public static void installPack(Context c, String pkg, java.util.function.Supplier<Drawable> icon) {
        installPack(c, pkg, 0, icon);
    }

    static void installPack(Context c, String pkg, long update, java.util.function.Supplier<Drawable> icon) {
        PackageInfo info = new PackageInfo();
        info.packageName = pkg;
        info.lastUpdateTime = update;
        org.robolectric.Shadows.shadowOf(c.getPackageManager()).installPackage(info);
        Resources base = c.getResources();
        ShadowPackageManager.resources.put(pkg, new Resources(base.getAssets(), base.getDisplayMetrics(),
                base.getConfiguration()) {
            @Override public int getIdentifier(String name, String type, String packageName) {
                if (!"drawable".equals(type) || !pkg.equals(packageName)) return 0;
                if ("moving_clock".equals(name)) return 2;
                return "mm_settings".equals(name) ? 1 : 0;
            }

            @Override public Drawable getDrawable(int id, Theme theme) {
                org.robolectric.util.ReflectionHelpers.callStaticMethod(android.os.StrictMode.class, "noteDiskRead");
                return icon.get();
            }
        });
        // Simulate the package change broadcast, also when a test replaces an installed pack.
        IconThemes.invalidate(pkg);
    }

    public static Bitmap drawIcon(Drawable icon) {
        Bitmap result = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        icon.setBounds(0, 0, 64, 64);
        icon.draw(new Canvas(result));
        return result;
    }

    @Test @Config(shadows = TestPack.class, qualifiers = "night")
    public void homeAndFolderKeepPackColorsWhileDrawerUsesItsMonochromeLayer() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        HomePrefs prefs = HomePrefs.of(c);
        prefs.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true)
                .putString(IconTarget.HOME.shapeKey, "Round").putString(IconTarget.DRAWER.shapeKey, "Vessel").apply();
        int background = 0xff2a3042, foreground = 0xffcedaff;
        installPack(c, "example.arc", () -> {
            Drawable icon = new AdaptiveIconDrawable(new ColorDrawable(background),
                    new InsetDrawable(new ColorDrawable(foreground), .25f));
            icon.setChangingConfigurations(ActivityInfo.CONFIG_UI_MODE);
            return icon;
        });
        installPack(c, "example.lawn", () -> {
            Drawable icon = new AdaptiveIconDrawable(new ColorDrawable(Color.RED),
                    new ColorDrawable(Color.YELLOW), new InsetDrawable(new ColorDrawable(Color.BLACK), .28f));
            icon.setChangingConfigurations(ActivityInfo.CONFIG_UI_MODE);
            return icon;
        });
        IconTarget.HOME.select(prefs, "example.arc", true);
        IconTarget.DRAWER.select(prefs, "example.lawn", true);
        AppInfo app = new AppInfo();
        app.title = "Example";
        app.componentName = new ComponentName("example.app", "example.app.Main");
        app.intent = new android.content.Intent().setComponent(app.componentName);
        app.iconBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        ShortcutInfo shortcut = app.makeShortcut();
        PagedViewIcon drawer = new PagedViewIcon(c);
        BubbleTextView home = new BubbleTextView(c);
        drawer.applyFromApplicationInfo(app, true, null);
        home.bindHomeIcon(shortcut, shortcut.cachedIcon(), null);
        drainIconLoader();
        Bitmap first = drawIcon(home.getCompoundDrawables()[1]);
        Bitmap drawerIcon = drawIcon(drawer.getCompoundDrawables()[1]);
        BubbleTextView folderItem = new BubbleTextView(c);
        folderItem.bindHomeIcon(shortcut, shortcut.cachedIcon(), null);
        assertTrue("cached folder icon differs from the first bind",
                first.sameAs(drawIcon(folderItem.getCompoundDrawables()[1])));
        assertEquals(background, first.getPixel(4, 32));
        assertEquals(foreground, first.getPixel(32, 32));
        assertEquals(c.getColor(android.R.color.system_accent1_100), drawerIcon.getPixel(32, 32));

        IconTarget.HOME.select(prefs, "example.lawn", true);
        home.bindHomeIcon(shortcut, shortcut.cachedIcon(), null);
        assertEquals(drawerIcon.getPixel(32, 32), drawIcon(home.getCompoundDrawables()[1]).getPixel(32, 32));
        IconTarget.HOME.select(prefs, "example.arc", true);
        home.bindHomeIcon(shortcut, shortcut.cachedIcon(), null);
        drawer.applyFromApplicationInfo(app, true, null);
        assertTrue(first.sameAs(drawIcon(home.getCompoundDrawables()[1])));
        assertTrue(drawerIcon.sameAs(drawIcon(drawer.getCompoundDrawables()[1])));
    }

    @Test @Config(shadows = TestPack.class)
    public void preloadReadsEachSelectedFilterOnceOnTheWorker() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        HomePrefs prefs = HomePrefs.of(c);
        prefs.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true).apply();
        installPack(c, "example.arc", () -> new ColorDrawable(Color.RED));
        IconTarget.HOME.select(prefs, "example.arc", true);
        installPack(c, "example.lawn", () -> new ColorDrawable(Color.BLUE));
        IconTarget.DRAWER.select(prefs, "example.lawn", true);
        int before = TestPack.reads;
        IconThemes.preload(c, IconTarget.HOME);
        IconThemes.preload(c, IconTarget.HOME);
        drainIconLoader();
        assertEquals(before + 1, TestPack.reads);
        for (String activity : new String[]{"example.app.Main", "example.app.Alias"}) {
            IconThemes.forView(c, new ComponentName("example.app", activity), null, IconTarget.HOME);
        }
        drainIconLoader();
        assertEquals(before + 1, TestPack.reads);
        IconThemes.preload(c, IconTarget.DRAWER);
        IconThemes.preload(c, IconTarget.DRAWER);
        drainIconLoader();
        assertEquals(before + 2, TestPack.reads);
        IconThemes.invalidate("example.arc");
        IconThemes.preload(c, IconTarget.HOME);
        drainIconLoader();
        assertEquals(before + 3, TestPack.reads);
    }

    @Test @Config(shadows = TestPack.class)
    public void packageUpdatesOnlyEvictAffectedPictures() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        HomePrefs prefs = HomePrefs.of(c);
        prefs.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true).apply();
        int[] loads = {0, 0};
        installPack(c, "example.arc", () -> { loads[0]++; return new ColorDrawable(Color.RED); });
        installPack(c, "example.lawn", () -> { loads[1]++; return new ColorDrawable(Color.BLUE); });
        IconTarget.HOME.select(prefs, "example.arc", false);
        IconTarget.DRAWER.select(prefs, "example.lawn", false);
        ComponentName app = new ComponentName("example.app", "example.app.Main");
        Runnable bind = () -> {
            for (IconTarget target : IconTarget.values()) IconThemes.forView(c, app, null, target);
        };
        bind.run();
        drainIconLoader();
        org.junit.Assert.assertArrayEquals(new int[]{1, 1}, loads);
        String home = IconTarget.HOME.signature(prefs), drawer = IconTarget.DRAWER.signature(prefs);
        IconThemes.invalidate("unrelated.package");
        bind.run();
        drainIconLoader();
        org.junit.Assert.assertArrayEquals(new int[]{1, 1}, loads);
        IconThemes.invalidate("example.lawn");
        assertEquals(home, IconTarget.HOME.signature(prefs));
        org.junit.Assert.assertNotEquals(drawer, IconTarget.DRAWER.signature(prefs));
        bind.run();
        drainIconLoader();
        org.junit.Assert.assertArrayEquals(new int[]{1, 2}, loads);
        IconThemes.invalidate("example.app");
        bind.run();
        drainIconLoader();
        org.junit.Assert.assertArrayEquals(new int[]{2, 3}, loads);
    }

    @Test @Config(shadows = TestPack.class)
    public void anUpdateDuringLoadingCannotPutTheOldIconBackInCache() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        HomePrefs prefs = HomePrefs.of(c);
        prefs.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true).apply();
        IconTarget.HOME.select(prefs, "example.arc", false);
        int[] loads = {0};
        installPack(c, "example.arc", () -> {
            if (++loads[0] == 1) {
                IconThemes.invalidate("example.arc");
                return new ColorDrawable(Color.RED);
            }
            return new ColorDrawable(Color.BLUE);
        });
        ComponentName app = new ComponentName("example.app", "example.app.Main");
        IconThemes.forView(c, app, null, IconTarget.HOME);
        drainIconLoader();
        Drawable updated = IconThemes.forView(c, app, null, IconTarget.HOME);
        drainIconLoader();
        assertEquals(Color.BLUE, drawIcon(updated).getPixel(32, 32));
        assertEquals(Color.BLUE, drawIcon(IconThemes.forView(c, app, null, IconTarget.HOME)).getPixel(32, 32));
        assertEquals(2, loads[0]);
    }

    @Test @Config(shadows = TestPack.class)
    public void missingPackEntryWithASolidOrEmptyMaskKeepsItsLogoAndTeardropOnCacheHits() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        HomePrefs prefs = HomePrefs.of(c);
        prefs.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true)
                .putString(IconTarget.DRAWER.shapeKey, "Teardrop").apply();
        installPack(c, "example.pack", () -> new ColorDrawable(Color.MAGENTA));
        IconTarget.DRAWER.select(prefs, "example.pack", true);
        for (int mask : new int[]{Color.BLUE, Color.TRANSPARENT}) {
            ComponentName name = new ComponentName("unmapped.app", "unmapped.app.Main" + mask);
            Drawable bad = new InsetDrawable(new ColorDrawable(mask), .12f);
            bad.setBounds(2, 4, 17, 18);
            AdaptiveIconDrawable own = new AdaptiveIconDrawable(new ColorDrawable(0xff001145),
                    new InsetDrawable(new ColorDrawable(Color.WHITE), .30f), bad);
            org.robolectric.Shadows.shadowOf(c.getPackageManager()).addActivityIcon(name, own);
            Drawable fallback = new ColorDrawable(Color.RED);
            Drawable first = IconThemes.forView(c, name, fallback, IconTarget.DRAWER);
            drainIconLoader();
            Bitmap shown = drawIcon(first);
            assertEquals(0, Color.alpha(shown.getPixel(1, 1)));
            assertEquals(255, Color.alpha(shown.getPixel(60, 60)));
            assertEquals(IconThemes.tone(c, false), shown.getPixel(32, 32));
            org.junit.Assert.assertNotEquals(shown.getPixel(5, 32), shown.getPixel(32, 32));
            assertTrue(shown.sameAs(drawIcon(IconThemes.forView(c, name, fallback, IconTarget.DRAWER))));
        }
    }

    private static Bitmap logo(int base, int mark, int accent) {
        Bitmap image = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);
        image.eraseColor(base);
        Canvas canvas = new Canvas(image);
        android.graphics.Paint paint = new android.graphics.Paint();
        paint.setColor(mark);
        canvas.drawRect(52, 80, 77, 112, paint);
        canvas.drawRect(116, 80, 140, 112, paint);
        paint.setColor(accent);
        canvas.drawRect(88, 88, 104, 104, paint);
        // A thin crossbar must remain distinct from the field after downscaling.
        canvas.drawRect(80, 94, 112, 98, paint);
        return image;
    }

    private static void verifyAccent(int base, int mark, int accent) throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        HomePrefs prefs = HomePrefs.of(c);
        prefs.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true)
                .putString(IconTarget.DRAWER.shapeKey, "Teardrop").apply();
        IconTarget.DRAWER.select(prefs, "", true);
        ComponentName name = new ComponentName("test.logo", "test.logo.Main" + accent);
        Drawable art = new android.graphics.drawable.BitmapDrawable(c.getResources(), logo(base, mark, accent));
        AdaptiveIconDrawable own = new AdaptiveIconDrawable(new ColorDrawable(base), art,
                new ColorDrawable(Color.BLACK));
        org.robolectric.Shadows.shadowOf(c.getPackageManager()).addActivityIcon(name, own);
        Drawable first = IconThemes.forView(c, name, null, IconTarget.DRAWER);
        drainIconLoader();
        for (Drawable icon : new Drawable[]{first, IconThemes.forView(c, name, null, IconTarget.DRAWER)}) {
            for (int size : new int[]{32, 64, 154}) {
                Bitmap result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                icon.setBounds(0, 0, size, size);
                icon.draw(new Canvas(result));
                int field = result.getPixel(size / 2, size / 5);
                int small = result.getPixel(size / 2, size / 2);
                int large = result.getPixel(size / 4, size / 2);
                assertEquals(255, Color.alpha(field));
                assertEquals(large, small);
                assertTrue("accent contrast at " + size,
                        androidx.core.graphics.ColorUtils.calculateContrast(small, field) >= 3);
                assertEquals(0, Color.alpha(result.getPixel(0, 0)));
                assertEquals(255, Color.alpha(result.getPixel(size - 2, size - 2)));
            }
        }
    }

    @Test public void aRedDetailOnNavySurvivesThemedDrawerAndFolderSizes() throws Exception {
        verifyAccent(0xff132c63, Color.WHITE, 0xffc51010);
    }

    @Test @Config(qualifiers = "night")
    public void aYellowDetailOnWhiteSurvivesNightColors() throws Exception {
        verifyAccent(Color.WHITE, Color.BLACK, 0xffffff00);
    }

    @Test public void aBusyBorderKeepsItsTonalRenderingAndOriginalBounds() {
        Context c = RuntimeEnvironment.getApplication();
        Bitmap image = logo(Color.RED, Color.WHITE, Color.BLACK);
        new Canvas(image).drawRect(0, 0, 96, 192, new android.graphics.Paint());
        Drawable art = new android.graphics.drawable.BitmapDrawable(c.getResources(), image);
        AdaptiveIconDrawable own = new AdaptiveIconDrawable(new ColorDrawable(Color.RED), art,
                new ColorDrawable(Color.BLACK));
        Rect before = new Rect(3, 5, 31, 32);
        art.setBounds(before);
        org.junit.Assert.assertNull(AdaptiveIconContrast.recover(c, own, Color.BLACK, Color.WHITE));
        assertEquals(before, art.getBounds());
        Bitmap drawn = drawIcon(IconStyle.mask(IconThemes.monochrome(c, own), "Teardrop"));
        org.junit.Assert.assertNotEquals(drawn.getPixel(10, 32), drawn.getPixel(54, 32));
    }

    @Test
    public void realAlphaDetailIsKeptAndProbingRestoresTheBounds() {
        Context c = RuntimeEnvironment.getApplication();
        Drawable mask = new InsetDrawable(new ColorDrawable(Color.BLACK), .28f);
        AdaptiveIconDrawable own = new AdaptiveIconDrawable(new ColorDrawable(Color.RED),
                new ColorDrawable(Color.YELLOW), mask);
        mask.setBounds(1, 3, 10, 12);
        Drawable result = IconThemes.monochrome(c, own);
        assertEquals(new Rect(1, 3, 10, 12), mask.getBounds());
        Bitmap shown = drawIcon(IconStyle.mask(result, "Teardrop"));
        assertEquals(IconThemes.tone(c, true), shown.getPixel(32, 32));
        assertEquals(IconThemes.tone(c, false), shown.getPixel(5, 32));
    }

    @Test @Config(shadows = TestPack.class)
    public void materialFilterOnAdaptiveLayersSurvivesCacheHits() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        HomePrefs prefs = HomePrefs.of(c);
        prefs.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true)
                .putString(IconTarget.HOME.shapeKey, "Round").apply();
        installPack(c, "example.plain", () -> new AdaptiveIconDrawable(new ColorDrawable(Color.BLACK),
                new InsetDrawable(new ColorDrawable(Color.WHITE), .25f)));
        IconTarget.HOME.select(prefs, "example.plain", true);
        ComponentName app = new ComponentName("example.app", "example.app.Main");
        Drawable first = IconThemes.forView(c, app, null, IconTarget.HOME);
        drainIconLoader();
        Bitmap shown = drawIcon(first);
        org.junit.Assert.assertNotEquals(Color.BLACK, shown.getPixel(4, 32));
        assertTrue(shown.sameAs(drawIcon(IconThemes.forView(c, app, null, IconTarget.HOME))));
    }

    /** The A55, 2026-12-19: Camera and Google Drive kept their own icons under Arcticons, and the log said nothing. */
    @Test @Config(shadows = TestPack.class)
    public void aPackThatGivesNoIconSaysWhyOncePerApp() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        String pack = "misses.pack";
        installPack(c, pack, () -> {
            throw new Resources.NotFoundException("a picture the launcher cannot read");
        });
        HomePrefs p = HomePrefs.of(c);
        // The stock layout uses no pack
        p.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true).apply();
        IconTarget.HOME.select(p, pack, false);
        // The classes that ran before in this process may have used up its lines (IconPackMisses.MAX_LINES)
        java.util.Set<String> said = org.robolectric.util.ReflectionHelpers.getField(
                org.robolectric.util.ReflectionHelpers.getStaticField(IconThemes.class, "misses"), "mSeen");
        said.clear();
        org.robolectric.shadows.ShadowLog.clear();
        Drawable own = Utilities.createIconDrawable(Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888));

        // A pack is read on a worker, as the icon loader does
        java.util.List<Drawable> shown = new java.util.ArrayList<>();
        Thread worker = new Thread(() -> {
            for (int bind = 0; bind < 2; bind++) {
                shown.add(IconThemes.resolve(c, new ComponentName("unmapped.app", "Main"), own, IconTarget.HOME));
                IconThemes.resolve(c, new ComponentName("calendar.app", "calendar.app.Main"), own, IconTarget.HOME);
                shown.add(IconThemes.resolve(c, new ComponentName("example.app", "example.app.Main"), own,
                        IconTarget.HOME));
            }
        });
        worker.start();
        worker.join();
        for (Drawable each : shown) {
            org.junit.Assert.assertSame("the app's own icon", own, each);
        }

        java.util.List<String> lines = new java.util.ArrayList<>();
        for (org.robolectric.shadows.ShadowLog.LogItem item : org.robolectric.shadows.ShadowLog.getLogsForTag("Icons")) {
            lines.add(item.msg);
        }
        assertEquals(String.join("\n", lines), 3, lines.size());
        assertTrue(lines.get(0), lines.get(0).startsWith("pack misses.pack gives no icon for unmapped.app/Main:"
                + " its appfilter does not name it"));
        assertTrue(lines.get(1), lines.get(1).contains("calendar.app/.Main: its appfilter names the drawable \"date_"));
        assertTrue(lines.get(2), lines.get(2).contains("example.app/.Main: reading or styling its picture failed:"
                + " \"mm_settings\": android.content.res.Resources$NotFoundException"));
    }

    @Test @Config(shadows = TestPack.class)
    public void downloadedPackReplacesOnlyTheMappedDrawerIconAndKeepsItsSize() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        HomePrefs p = HomePrefs.of(c);
        p.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true).apply();
        IconTarget.DRAWER.select(p, c.getPackageName(), true);
        ComponentName id = new ComponentName("example.app", "example.app.Main");
        Bitmap bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.RED);
        Drawable base = Utilities.createIconDrawable(bitmap);
        base.setBounds(0, 0, 64, 64);
        Drawable pending = IconThemes.forView(c, id, base, IconTarget.DRAWER);
        assertEquals(Color.TRANSPARENT, ((android.graphics.drawable.ColorDrawable)
                ((android.graphics.drawable.DrawableWrapper) pending).getDrawable()).getColor());
        pending.setBounds(0, 0, 56, 56);
        drainIconLoader();
        Drawable shown = ((android.graphics.drawable.DrawableWrapper) pending).getDrawable();
        org.junit.Assert.assertNotSame(base, shown);
        assertEquals(new Rect(0, 0, 56, 56), shown.getBounds());
        org.junit.Assert.assertNotNull(shown.getColorFilter());
        Drawable again = IconThemes.forView(c, id, Utilities.createIconDrawable(bitmap), IconTarget.DRAWER);
        org.junit.Assert.assertNotSame(shown, again);
        org.junit.Assert.assertNotNull(again.getColorFilter());
        again.setBounds(0, 0, 40, 40);
        assertEquals(56, shown.getBounds().width());
        Drawable own = Utilities.createIconDrawable(bitmap);
        org.junit.Assert.assertSame(own, IconThemes.resolve(c, id, own, IconTarget.HOME));
        org.junit.Assert.assertSame(own, IconThemes.resolve(c,
                new ComponentName("unmapped.app", "Main"), own, IconTarget.DRAWER));
        IconTarget.DRAWER.select(p, "removed.pack", false);
        org.junit.Assert.assertSame(own, IconThemes.resolve(c, id, own, IconTarget.DRAWER));
    }

    @Test @Config(shadows = TestPack.class)
    public void materialSourceWithOnlyGrayscaleMapLoadsOnWorker() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        HomePrefs p = HomePrefs.of(c);
        p.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true).apply();
        IconTarget.HOME.select(p, c.getPackageName(), true);
        IconThemes.invalidate(c.getPackageName());
        TestPack.onlyGrayscale = true;
        try {
            Drawable view = IconThemes.forView(c, new ComponentName("example.app", "Main"), null, IconTarget.HOME);
            drainIconLoader();
            Drawable loaded = ((android.graphics.drawable.DrawableWrapper) view).getDrawable();
            org.junit.Assert.assertNotNull(loaded.getColorFilter());
        } finally {
            TestPack.onlyGrayscale = false;
            IconThemes.invalidate(c.getPackageName());
        }
    }

    @Test @Config(shadows = TestPack.class)
    public void missingAndRecycledBitmapsStillLoadThePackOffTheMainThread() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        HomePrefs p = HomePrefs.of(c);
        p.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true).apply();
        IconTarget.HOME.select(p, c.getPackageName(), true);
        ComponentName id = new ComponentName("example.app", "example.app.Main");
        Bitmap recycled = Bitmap.createBitmap(52, 52, Bitmap.Config.ARGB_8888);
        Drawable stale = Utilities.createIconDrawable(recycled);
        recycled.recycle();
        for (Drawable source : new Drawable[]{null, Utilities.createIconDrawable(null), stale}) {
            IconThemes.invalidate(c.getPackageName());
            Drawable pending = IconThemes.forView(c, id, source, IconTarget.HOME);
            assertTrue(pending instanceof android.graphics.drawable.DrawableWrapper);
            assertTrue(pending.getBounds().width() > 1);
            pending.setBounds(0, 0, 72, 72);
            drainIconLoader();
            Drawable loaded = ((android.graphics.drawable.DrawableWrapper) pending).getDrawable();
            org.junit.Assert.assertNotNull(loaded.getColorFilter());
            assertEquals(new Rect(0, 0, 72, 72), loaded.getBounds());
        }
    }

    @Test public void originalShortcutAndMissingAppUseTheWorkerForPackageManager() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        HomePrefs p = HomePrefs.of(c);
        p.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true)
                .putString("shortcut_style_42_mode", "original").apply();
        ShortcutInfo home = new ShortcutInfo();
        home.id = 42;
        home.intent = new android.content.Intent(c, Launcher.class);
        Drawable base = Utilities.createIconDrawable(Bitmap.createBitmap(60, 60, Bitmap.Config.ARGB_8888));
        Drawable own = ShortcutEditor.drawable(c, home, base);
        assertTrue(own instanceof android.graphics.drawable.DrawableWrapper);
        Drawable missing = IconThemes.forView(c, new ComponentName("missing.app", "Main"), null, IconTarget.DRAWER);
        assertTrue(missing instanceof android.graphics.drawable.DrawableWrapper);
        drainIconLoader();
        org.junit.Assert.assertNotSame(base, ((android.graphics.drawable.DrawableWrapper) own).getDrawable());
        org.junit.Assert.assertNotNull(((android.graphics.drawable.DrawableWrapper) missing).getDrawable());
    }

    public static void drainIconLoader() throws InterruptedException {
        java.util.concurrent.CountDownLatch loaded = new java.util.concurrent.CountDownLatch(1);
        ShortcutEditor.later(loaded::countDown);
        assertTrue(loaded.await(10, java.util.concurrent.TimeUnit.SECONDS));
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    }

    @Test public void savedHomeAndDrawerIconsNeverShowTheSourceDuringAColdBind() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        AppInfo app = new AppInfo();
        app.componentName = new ComponentName(c, Launcher.class);
        ShortcutInfo home = new ShortcutInfo();
        home.id = 73;
        home.intent = new android.content.Intent().setComponent(app.componentName);
        for (boolean drawer : new boolean[]{true, false}) {
            String name = drawer ? "icon-drawer-test.png" : "icon-home-test.png";
            java.util.concurrent.FutureTask<Boolean> save = new java.util.concurrent.FutureTask<>(() -> {
                Bitmap picture = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
                picture.eraseColor(Color.BLUE);
                try (java.io.OutputStream stream = c.openFileOutput(name, Context.MODE_PRIVATE)) {
                    return picture.compress(Bitmap.CompressFormat.PNG, 100, stream);
                }
            });
            ShortcutEditor.later(save);
            assertTrue(save.get(5, java.util.concurrent.TimeUnit.SECONDS));
            String key = drawer ? ShortcutEditor.key(app.componentName) : "shortcut_style_73_";
            HomePrefs.of(c).edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true)
                    .putString(key + "mode", name).apply();
            assertEquals(name, HomePrefs.of(c).getString(key + "mode", ""));
            Drawable base = new android.graphics.drawable.ColorDrawable(Color.RED);
            base.setBounds(0, 0, 48, 48);
            Drawable bind = drawer ? ShortcutEditor.drawable(c, app, base) : ShortcutEditor.drawable(c, home, base);
            android.graphics.drawable.DrawableWrapper pending = (android.graphics.drawable.DrawableWrapper) bind;
            assertEquals(Color.TRANSPARENT, ((android.graphics.drawable.ColorDrawable) pending.getDrawable()).getColor());
            bind.setBounds(0, 0, 52, 52);
            drainIconLoader();
            org.junit.Assert.assertNotSame(base, pending.getDrawable());
            assertEquals(bind.getBounds(), pending.getDrawable().getBounds());
            Drawable warm = drawer ? ShortcutEditor.drawable(c, app, base) : ShortcutEditor.drawable(c, home, base);
            org.junit.Assert.assertNotSame(base, warm);
            while (warm instanceof android.graphics.drawable.DrawableWrapper wrapper) warm = wrapper.getDrawable();
            assertTrue(warm instanceof android.graphics.drawable.BitmapDrawable);
        }
    }

    @Test public void materialRetainsDetailOfOpaquePacksEvenWithAnIconShape() {
        Context c = RuntimeEnvironment.getApplication();
        Bitmap picture = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        picture.eraseColor(Color.BLACK);
        android.graphics.Paint white = new android.graphics.Paint();
        white.setColor(Color.WHITE);
        new Canvas(picture).drawRect(32, 0, 64, 64, white);
        Drawable source = new android.graphics.drawable.BitmapDrawable(c.getResources(), picture);
        Drawable styled = IconStyle.mask(IconThemes.material(c, source), "Round");
        Bitmap result = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        styled.setBounds(0, 0, 64, 64);
        styled.draw(new Canvas(result));
        assertEquals(0, Color.alpha(result.getPixel(1, 1)));
        org.junit.Assert.assertNotEquals(result.getPixel(16, 32), result.getPixel(48, 32));
        org.junit.Assert.assertNotEquals(Color.BLACK, result.getPixel(16, 32));
        assertEquals(Color.BLACK, picture.getPixel(16, 32));
    }

    @Test public void aDrawerOverrideAndAHomeShortcutUseDifferentShapesForTheSameApp() {
        Context c = RuntimeEnvironment.getApplication();
        HomePrefs p = HomePrefs.of(c);
        AppInfo app = new AppInfo();
        app.componentName = new ComponentName("example.app", "Main");
        ShortcutInfo home = new ShortcutInfo();
        home.intent = new android.content.Intent().setComponent(app.componentName);
        p.edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true)
                .putString(IconTarget.DRAWER.shapeKey, "Round")
                .putString(IconTarget.HOME.shapeKey, "Default")
                .putString(ShortcutEditor.key(app.componentName) + "mode", "original").apply();
        Bitmap picture = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        picture.eraseColor(Color.RED);
        assertEquals(0, cornerAlpha(ShortcutEditor.drawable(c, app, Utilities.createIconDrawable(picture))));
        assertEquals(255, cornerAlpha(ShortcutEditor.drawable(c, home, Utilities.createIconDrawable(picture))));
    }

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
                HomePrefs.of(context).edit().putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true)
                        .putString("icon_pack", pack).putString("icon_shape", shape).apply();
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
                    .putBoolean(com.android.launcher66.settings.Keys.ICON_RESHAPE_LEGACY, reshape).apply();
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
                .putString(ShortcutEditor.key(info.componentName) + "mode", "original").apply();
        Drawable own = Utilities.createIconDrawable(info.iconBitmap);
        own.setBounds(0, 0, 64, 64);
        Drawable shown = ShortcutEditor.drawable(context, info, own);
        assertEquals(new Rect(0, 0, 64, 64), shown.getBounds());
        assertEquals("the corner is cut by the round shape", 0, cornerAlpha(shown));
    }
}

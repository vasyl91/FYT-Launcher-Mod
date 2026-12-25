package com.android.launcher66;

import static com.android.launcher66.IconThemesTest.drainIconLoader;
import static com.android.launcher66.IconThemesTest.drawIcon;
import static org.junit.Assert.*;

import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.StrictMode;
import android.util.LruCache;

import com.android.launcher66.settings.Keys;
import com.bumptech.glide.load.engine.cache.DiskCache;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.util.ReflectionHelpers;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class,
        shadows = {LauncherStrictMode.Screens.class, IconThemesTest.TestPack.class})
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class IconPackDiskCacheTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private static final String PACK = "example.disk";
    private static final ComponentName APP = new ComponentName("example.app", "example.app.Main");
    private static final ComponentName OTHER = new ComponentName("missing.app", "Main");
    private Context context;
    private int draws;

    @Before public void setup() {
        context = new ContextWrapper(RuntimeEnvironment.getApplication()) {
            @Override public Context getApplicationContext() { return this; }
            @Override public File getCacheDir() {
                ReflectionHelpers.callStaticMethod(StrictMode.class, "noteDiskRead");
                return super.getCacheDir();
            }
        };
        HomePrefs prefs = HomePrefs.of(context);
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).putString(IconTarget.HOME.shapeKey, "Round").apply();
        IconTarget.HOME.select(prefs, PACK, false);
        install(123, Color.RED);
    }

    private void install(long update, int color) {
        IconThemesTest.installPack(context, PACK, update, () -> new AdaptiveIconDrawable(
                new ColorDrawable(Color.BLACK), new ColorDrawable(color) {
                    @Override public void draw(Canvas canvas) {
                        draws++;
                        super.draw(canvas);
                    }
                }));
    }

    private static void worker(Runnable task) throws Exception {
        FutureTask<Void> job = new FutureTask<>(task, null);
        ShortcutEditor.later(job);
        job.get(10, TimeUnit.SECONDS);
    }

    private void dropRam() throws Exception {
        drainIconLoader();
        IconThemes.invalidate(PACK);
        LruCache<?, ?> frames = ReflectionHelpers.getStaticField(IconPackDiskCache.Frame.class, "ready");
        frames.evictAll();
        IconSetTest.forget();
    }

    /** The owner, 2026-12-25: the start has every icon from the set that is restored the fastest, not from its PNG. */
    @Test public void afterARebootTheShapesOfTheStartAreThereWithoutTheirPngs() throws Exception {
        Bitmap first = drawIcon(bind());
        IconSetTest.write();
        dropRam();
        worker(() -> {
            for (File file : new File(context.getCacheDir(), "pack-images").listFiles()) {
                if (file.getName().endsWith(".0")) assertTrue(file.delete());
            }
        });
        assertTrue(first.sameAs(drawIcon(bind())));
        assertEquals("neither the PNG nor the pack was needed", 1, draws);
        // What is asked for once the start is over is the matter of the drawer's own set
        IconSet.startIsOver();
        IconSet.shaped("later", first);
        assertFalse(ReflectionHelpers.<java.util.Map<?, ?>>getField(IconSet.READY, "items").containsKey("later"));
        worker(() -> {
            for (File file : IconSetTest.files(context)) assertTrue(file.delete());
        });
    }

    @After public void closeCache() throws Exception {
        dropRam();
        worker(() -> {
            DiskCache images = ReflectionHelpers.getStaticField(IconPackDiskCache.class, "images");
            if (images != null) images.clear();
            ReflectionHelpers.setStaticField(IconPackDiskCache.class, "images", null);
        });
    }

    @Test public void fallbackBitmapSurvivesColdBindAndTracksActualPixelsShapeAndDensity() throws Exception {
        Bitmap source = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        source.setDensity(420);
        source.eraseColor(Color.rgb(45, 70, 135));
        new Canvas(source).drawRect(34, 30, 66, 68, whitePaint());
        int[] pixels = new int[96 * 96];
        source.getPixels(pixels, 0, 96, 0, 0, 96, 96);
        assertNull(IconPackDiskCache.bitmapFrame(context, pixels, 96, 420, "Teardrop"));
        worker(() -> {
            Drawable icon = IconStyle.mask(new android.graphics.drawable.BitmapDrawable(
                    context.getResources(), source), "Teardrop");
            IconStyle.prepare(icon, context);
        });
        Bitmap first = IconStyle.reshape(source, "Teardrop");
        dropRam();
        worker(() -> {
            Bitmap disk = IconPackDiskCache.bitmapFrame(context, pixels, 96, 420, "Teardrop").get("Teardrop", 96);
            assertNotNull(disk);
            assertTrue(first.sameAs(disk));
            assertEquals(420, disk.getDensity());
            Bitmap copy = source.copy(Bitmap.Config.ARGB_8888, true);
            assertSame(disk, IconStyle.reshape(copy, "Teardrop", context));
            assertNull(IconPackDiskCache.bitmapFrame(context, pixels, 96, 420, "Round").get("Round", 96));
            assertNull(IconPackDiskCache.bitmapFrame(context, pixels, 96, 320, "Teardrop").get("Teardrop", 96));
            copy.setPixel(48, 48, Color.RED);
            assertFalse(IconStyle.reshaped(copy, "Teardrop"));
            Bitmap changed = IconStyle.reshape(copy, "Teardrop", context);
            assertFalse(first.sameAs(changed));
        });
    }

    private static android.graphics.Paint whitePaint() {
        var paint = new android.graphics.Paint();
        paint.setColor(Color.WHITE);
        return paint;
    }

    private Drawable bind() throws Exception {
        IconThemes.preload(context, IconTarget.HOME);
        Drawable picture = IconThemes.forView(context, APP, null, IconTarget.HOME);
        Drawable fallback = new ColorDrawable(Color.GREEN);
        Drawable missing = IconThemes.forView(context, OTHER, fallback, IconTarget.HOME);
        drainIconLoader();
        assertEquals(Color.GREEN, drawIcon(missing).getPixel(32, 32));
        return picture;
    }

    @Test public void coldBindReusesPixelsAndBothPositiveAndNegativeMappings() throws Exception {
        Bitmap first = drawIcon(bind());
        int reads = IconThemesTest.TestPack.reads;
        assertEquals(Color.RED, first.getPixel(32, 32));
        assertEquals(1, draws);
        dropRam();
        Drawable restored = bind();
        assertTrue(first.sameAs(drawIcon(restored)));
        assertEquals(reads, IconThemesTest.TestPack.reads);
        assertEquals("the vector was drawn again", 1, draws);

        restored.setBounds(0, 0, 93, 93);
        restored.draw(new Canvas(Bitmap.createBitmap(93, 93, Bitmap.Config.ARGB_8888)));
        assertEquals("different size needs the original layers", 2, draws);
        dropRam();
        HomePrefs.of(context).edit().putString(IconTarget.HOME.shapeKey, "Square").apply();
        assertEquals(Color.RED, drawIcon(bind()).getPixel(1, 1));
        assertEquals(3, draws);
        assertEquals(reads, IconThemesTest.TestPack.reads);
    }

    @Test public void updatedPackWithTheSameDrawableIdReplacesTheOldPicture() throws Exception {
        assertEquals(Color.RED, drawIcon(bind()).getPixel(32, 32));
        dropRam();
        int reads = IconThemesTest.TestPack.reads;
        install(456, Color.BLUE);
        assertEquals(Color.BLUE, drawIcon(bind()).getPixel(32, 32));
        assertEquals(reads + 1, IconThemesTest.TestPack.reads);
        assertEquals(2, draws);
    }

    @Test public void forcedDayAndNightHaveSeparateFilesEvenWithTheSameResourceAndPalette() throws Exception {
        worker(() -> {
            IconPackDiskCache disk = IconPackDiskCache.open(context, PACK);
            for (IconVariant variant : new IconVariant[]{IconVariant.LIGHT, IconVariant.DARK}) {
                Bitmap image = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
                image.eraseColor(variant == IconVariant.LIGHT ? Color.WHITE : Color.BLACK);
                disk.frame(1, variant, 0, 0, "Round").remember("Round", image);
            }
        });
        dropRam();
        worker(() -> {
            IconPackDiskCache disk = IconPackDiskCache.open(context, PACK);
            assertEquals(Color.WHITE, disk.frame(1, IconVariant.LIGHT, 0, 0, "Round")
                    .get("Round", 64).getPixel(0, 0));
            assertEquals(Color.BLACK, disk.frame(1, IconVariant.DARK, 0, 0, "Round")
                    .get("Round", 64).getPixel(0, 0));
        });
    }

    @Test public void customPaletteSurvivesColdBindsAndChangingEitherColorInvalidatesIt() throws Exception {
        HomePrefs prefs = HomePrefs.of(context);
        IconThemesTest.installPack(context, PACK, 456, () -> new AdaptiveIconDrawable(
                new ColorDrawable(Color.WHITE),
                new android.graphics.drawable.InsetDrawable(new ColorDrawable(Color.BLACK), .30f)));
        IconColors first = new IconColors(Color.RED, Color.BLUE);
        IconColors second = new IconColors(Color.GREEN, Color.BLUE);
        IconColors third = new IconColors(Color.GREEN, Color.YELLOW);
        String old = IconTarget.HOME.signature(prefs);
        for (IconColors palette : new IconColors[]{first, second, third, first}) {
            IconTarget.HOME.selectColors(prefs, PACK, palette);
            assertNotEquals(old, IconTarget.HOME.signature(prefs));
            old = IconTarget.HOME.signature(prefs);
            Bitmap initial = drawIcon(bind());
            assertEquals(palette.ink(), initial.getPixel(32, 32));
            assertEquals(palette.paper(), initial.getPixel(9, 32));
            assertTrue(initial.sameAs(drawIcon(IconThemes.forView(context, APP, null, IconTarget.HOME))));
            dropRam();
            assertTrue(initial.sameAs(drawIcon(bind())));
        }
        IconTarget.HOME.selectColors(prefs, "example.elsewhere", second);
        assertEquals(first, IconTarget.HOME.colors(context, prefs, PACK));
        assertEquals(second, IconTarget.HOME.colors(context, prefs, "example.elsewhere"));
        prefs.edit().putBoolean(Keys.USER_LAYOUT, false).apply();
        assertEquals(IconVariant.STANDARD, IconTarget.HOME.variant(prefs));
        assertEquals(IconColors.defaults(context), IconTarget.HOME.colors(context, prefs, PACK));
    }

    @Test public void clockStaysLiveAndCalendarStoresOnlyItsPrefix() throws Exception {
        ComponentName clock = new ComponentName("clock.app", "clock.app.Main");
        ComponentName calendar = new ComponentName("calendar.app", "calendar.app.Main");
        IconThemesTest.installPack(context, PACK, 789, () -> new android.graphics.drawable.LayerDrawable(
                new Drawable[]{new ColorDrawable(Color.RED), new ColorDrawable(Color.BLUE)}));
        int reads = IconThemesTest.TestPack.reads;
        for (int pass = 0; pass < 2; pass++) {
            Drawable view = IconThemes.forView(context, clock, null, IconTarget.HOME);
            IconThemes.forView(context, calendar, null, IconTarget.HOME);
            drainIconLoader();
            while (view instanceof android.graphics.drawable.DrawableWrapper wrapper && !(view instanceof ClockIcon)) {
                view = wrapper.getDrawable();
            }
            assertTrue(view instanceof ClockIcon);
            dropRam();
            worker(() -> {
                IconPackDiskCache file = IconPackDiskCache.open(context, PACK);
                assertEquals("@day:date_", file.get(calendar.flattenToString()).name());
                assertEquals("0,1,-1,0,0,0", file.get(clock.flattenToString()).clock());
            });
            assertEquals(reads + 1, IconThemesTest.TestPack.reads);
        }
    }

    @Test public void truncatedIndexAndImageAreRebuiltFromThePack() throws Exception {
        Bitmap original = drawIcon(bind());
        dropRam();
        worker(() -> {
            File dir = context.getCacheDir();
            File[] indices = dir.listFiles(f -> f.isFile() && f.getName().startsWith("pack-"));
            File[] images = new File(dir, "pack-images").listFiles(f -> f.getName().endsWith(".0"));
            assertEquals(1, indices.length);
            assertEquals(1, images.length);
            for (File file : new File[]{indices[0], images[0]}) {
                try (FileOutputStream stream = new FileOutputStream(file)) { stream.write(0); }
                catch (java.io.IOException e) { throw new AssertionError(e); }
            }
        });
        int reads = IconThemesTest.TestPack.reads;
        assertTrue(original.sameAs(drawIcon(bind())));
        assertEquals(reads + 1, IconThemesTest.TestPack.reads);
        assertEquals(2, draws);
        dropRam();
        assertTrue(original.sameAs(drawIcon(bind())));
        assertEquals(reads + 1, IconThemesTest.TestPack.reads);
        assertEquals(2, draws);
    }
}

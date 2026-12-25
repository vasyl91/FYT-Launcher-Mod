package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Looper;

import com.android.launcher66.settings.Keys;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.util.ReflectionHelpers;

import java.io.File;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** The icons that were made for the apps a pack does not have come back after a reboot (IconSet, IconSetFile). */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class,
        shadows = {LauncherStrictMode.Screens.class, IconThemesTest.TestPack.class})
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class IconSetTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final String PACK = "example.lines";
    private static final ComponentName OTHER = new ComponentName("other.app", "other.app.Main");
    private static final int SIDE = 64;

    private final Context c = RuntimeEnvironment.getApplication();
    private final HomePrefs prefs = HomePrefs.of(c);
    private final IconTarget home = IconTarget.HOME;
    /** How often the app's own icon was drawn. */
    private int opened;

    /** The packages as they are after an update at this time. */
    static void installed(Context c, String pkg, long update) {
        if (!c.getPackageName().equals(pkg)) {
            PackageInfo info = new PackageInfo();
            info.packageName = pkg;
            shadowOf(c.getPackageManager()).installPackage(info);
        }
        shadowOf(c.getPackageManager()).getInternalMutablePackageInfo(pkg).lastUpdateTime = update;
        IconThemes.invalidate(pkg);
    }

    /** Lets both sets be written, as they are a while after the start. */
    static void write() throws Exception {
        IconThemesTest.drainIconLoader();
        IconSet.startIsOver();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(4));
        ExecutorService writer = ReflectionHelpers.getStaticField(
                Class.forName("com.android.launcher66.IconSet$Later"), "WRITER");
        writer.submit(() -> { }).get(10, TimeUnit.SECONDS);
        shadowOf(Looper.getMainLooper()).idle();
    }

    /** Nothing but the files is left, as in a new process. */
    static void restart() throws Exception {
        IconThemesTest.drainIconLoader();
        for (IconSet set : new IconSet[] {IconSet.HOME, IconSet.DRAWER}) {
            ((Map<?, ?>) ReflectionHelpers.getField(set, "items")).clear();
            ReflectionHelpers.setField(set, "loaded", false);
            ReflectionHelpers.setField(set, "dirty", false);
            ReflectionHelpers.setField(set, "file", null);
        }
        ReflectionHelpers.setStaticField(IconSet.class, "startIsOver", false);
        ((Map<?, ?>) ReflectionHelpers.getStaticField(IconSet.class, "installs")).clear();
        ((android.util.LruCache<?, ?>) ReflectionHelpers.getStaticField(IconThemes.class, "pictures")).evictAll();
        ((android.util.LruCache<?, ?>) ReflectionHelpers.getStaticField(IconThemes.class, "packCache")).evictAll();
    }

    static File[] files(Context c) {
        return c.getCacheDir().listFiles((dir, name) -> name.startsWith("icons-"));
    }

    private Drawable icon(int ground, int sign) {
        return new AdaptiveIconDrawable(new ColorDrawable(ground) {
            @Override public void draw(Canvas canvas) {
                opened++;
                super.draw(canvas);
            }
        }, new InsetDrawable(new ColorDrawable(sign), .36f));
    }

    @Before public void install() throws Exception {
        restart();
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).putString(home.shapeKey, "Round").apply();
        IconThemesTest.installPack(c, PACK, 5, () -> new AdaptiveIconDrawable(new ColorDrawable(Color.RED),
                new InsetDrawable(new ColorDrawable(Color.YELLOW), .36f)));
        home.select(prefs, PACK, false);
        prefs.edit().putBoolean(home.missingKey, true).apply();
        installed(c, c.getPackageName(), 7);
        installed(c, OTHER.getPackageName(), 9);
        shadowOf(c.getPackageManager()).addActivityIcon(OTHER, icon(0xff206040, Color.WHITE));
    }

    @After public void clear() throws Exception {
        restart();
        for (File file : files(c)) assertTrue(file.delete());
    }

    private Drawable bind() throws Exception {
        IconThemes.preload(c, home);
        Drawable icon = IconThemes.forView(c, OTHER, new ColorDrawable(Color.GREEN), home);
        IconThemesTest.drainIconLoader();
        return icon;
    }

    private static Bitmap draw(Drawable icon, int side) {
        Bitmap drawn = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        icon.setBounds(0, 0, side, side);
        icon.draw(new Canvas(drawn));
        return drawn;
    }

    private static void assertColors(IconColors colors, Bitmap drawn) {
        int middle = drawn.getWidth() / 2;
        assertEquals("the sign", Integer.toHexString(colors.ink()), Integer.toHexString(drawn.getPixel(middle, middle)));
        assertEquals("the ground", Integer.toHexString(colors.paper()),
                Integer.toHexString(drawn.getPixel(middle, drawn.getHeight() / 5)));
    }

    @Test public void anIconThatWasMadeIsThereAfterARebootWithoutItsAppBeingOpened() throws Exception {
        Bitmap first = draw(bind(), SIDE);
        assertColors(new IconColors(Color.YELLOW, Color.RED), first);
        assertTrue(opened > 0);
        IconThemesTest.drainIconLoader();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10));
        assertEquals("the start writes nothing", 0, files(c).length);
        write();
        assertEquals(1, files(c).length);

        restart();
        opened = 0;
        // Neither the app nor the pack is asked: another icon of theirs would be seen
        shadowOf(c.getPackageManager()).addActivityIcon(OTHER, icon(Color.BLUE, Color.CYAN));
        Drawable again = bind();
        assertTrue("the same to the last pixel", first.sameAs(draw(again, SIDE)));
        assertFalse(ReflectionHelpers.<Boolean>getField(IconSet.HOME, "dirty"));
        // The sign is there for any other size, shape and colour
        assertColors(new IconColors(Color.YELLOW, Color.RED), draw(again, 96));
        home.selectColors(prefs, PACK, new IconColors(0xff102030, 0xffe0d0c0));
        prefs.edit().putString(home.shapeKey, LegacyIcons.NONE).apply();
        assertColors(new IconColors(0xff102030, 0xffe0d0c0), draw(bind(), SIDE));
        assertEquals(0, opened);
    }

    /** The first drawing is complete: no layer is drawn and no shape is cut on the main thread. */
    @Test public void theFinishedPictureIsReadyBeforeTheIconIsDrawn() throws Exception {
        for (int side : new int[] {SIDE, 48}) draw(bind(), side);
        write();
        restart();
        bind();
        IconFrame frame = worker(() -> MissingIcons.frame(c, OTHER, new AdaptiveIconDrawable(null, null),
                new IconColors(Color.YELLOW, Color.RED), "Round"));
        assertNotNull(frame.get("Round", SIDE));
        assertNotNull("of a bar", frame.get("Round", 48));
        assertNull(frame.get("Round", 50));
        assertNull(frame.get("Square", SIDE));
    }

    private static <T> T worker(java.util.concurrent.Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        ShortcutEditor.later(task);
        return task.get(10, TimeUnit.SECONDS);
    }

    @Test public void anUpdateOfTheAppOrOfTheLauncherMakesItAgain() throws Exception {
        draw(bind(), SIDE);
        write();
        restart();
        // A sign of another form: a corner of it is over the ground of the first one
        shadowOf(c.getPackageManager()).addActivityIcon(OTHER, new AdaptiveIconDrawable(new ColorDrawable(Color.BLUE),
                new InsetDrawable(new ColorDrawable(Color.CYAN), .30f)));
        opened = 0;
        installed(c, OTHER.getPackageName(), 10);
        Bitmap updated = draw(bind(), SIDE);
        assertEquals("the new sign", Color.YELLOW, updated.getPixel(SIDE / 2, SIDE / 4 - 2));
        write();

        restart();
        installed(c, c.getPackageName(), 8);
        assertTrue(updated.sameAs(draw(bind(), SIDE)));
        assertTrue("nothing of another version of the launcher", ReflectionHelpers.<Boolean>getField(IconSet.HOME, "dirty"));
        write();

        // And an update while the launcher runs
        shadowOf(c.getPackageManager()).addActivityIcon(OTHER, icon(Color.BLUE, Color.CYAN));
        assertTrue(updated.sameAs(draw(bind(), SIDE)));
        installed(c, OTHER.getPackageName(), 11);
        assertFalse(updated.sameAs(draw(bind(), SIDE)));
    }

    /** What has no sign is known too: the app is not opened again to find that out. */
    @Test public void anAppWithoutASignKeepsItsIconWithoutBeingOpened() throws Exception {
        shadowOf(c.getPackageManager()).addActivityIcon(OTHER, new ColorDrawable(Color.MAGENTA));
        assertEquals(Color.GREEN, draw(bind(), SIDE).getPixel(SIDE / 2, SIDE / 2));
        write();
        restart();
        shadowOf(c.getPackageManager()).addActivityIcon(OTHER, icon(Color.BLUE, Color.CYAN));
        assertEquals(Color.GREEN, draw(bind(), SIDE).getPixel(SIDE / 2, SIDE / 2));
        assertEquals(0, opened);
    }

    @Test public void withTheIconsOffTheStartHasNoPartInIt() throws Exception {
        prefs.edit().putBoolean(home.missingKey, false).apply();
        bind();
        assertFalse(ReflectionHelpers.<Boolean>getField(IconSet.HOME, "loaded"));
        write();
        assertEquals(0, files(c).length);
    }

    @Test public void aDamagedFileCostsOnlyTheTimeToMakeThemAgain() throws Exception {
        Bitmap first = draw(bind(), SIDE);
        write();
        File file = files(c)[0];
        byte[] bytes = java.nio.file.Files.readAllBytes(file.toPath());
        java.util.Arrays.fill(bytes, bytes.length / 2, bytes.length, (byte) 0);
        java.nio.file.Files.write(file.toPath(), bytes);
        restart();
        assertTrue(first.sameAs(draw(bind(), SIDE)));
    }

    @Test public void aPixelThatIsNotOpaqueCountsByItsOpacityOnly() {
        Bitmap icon = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888);
        icon.eraseColor(0x80102030);
        String sum = IconSet.checksum(icon);
        icon.setPixel(3, 3, 0x80112233);
        assertEquals(sum, IconSet.checksum(icon));
        icon.setPixel(3, 3, 0x81112233);
        assertNotEquals(sum, IconSet.checksum(icon));
        icon.setPixel(3, 3, 0xff112233);
        String opaque = IconSet.checksum(icon);
        icon.setPixel(3, 3, 0xff112234);
        assertNotEquals(opaque, IconSet.checksum(icon));
    }
}

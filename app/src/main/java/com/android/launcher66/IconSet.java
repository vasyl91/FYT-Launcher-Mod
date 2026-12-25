package com.android.launcher66;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;

import com.android.launcher66.IconSetFile.Packed;

import java.io.File;
import java.io.IOException;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Icons that were made once and are restored after a reboot (the owner, 2026-12-25: "a set of icons, once made, is to be
 * saved in a cache in the form that is restored the fastest"). The files are {@link IconSetFile}'s.
 *
 * <p>There are two sets. {@link #HOME} has all that is made for the apps an icon pack does not have (MissingIcons): their
 * signs, which are the same in every colour, the finished pictures on the home screen, in its folders and on the bars, and
 * the colours a pack has in a style. {@link #DRAWER} has the finished pictures of all apps of the drawer (DrawerIcons).
 *
 * <p>The rules:
 * <ul>
 *   <li><b>A picture is used only when all it was made from is the same</b>: it is kept with a stamp of that, and one with
 *       another stamp is not there. An app and a pack are known by the time of their last update, a set by the installed
 *       launcher and the version of Android.</li>
 *   <li><b>Of the start of the launcher only the reading is a part</b> (claude/STARTUP_PROTECTION.md; the owner opened it
 *       for this), on the thread that makes the icons, and only while such icons are on. Nothing is written before the
 *       start is over ({@link #startIsOver}), nor while icons still change.</li>
 *   <li>No file is touched on the main thread: there a set only takes what was made.</li>
 *   <li>What does not fit into the set is what was used longest ago. A file that is missing or damaged costs only the time
 *       to make the icons again; both are in the cache of the app and in no backup.</li>
 * </ul>
 */
final class IconSet {
    static final IconSet HOME = new IconSet("icons-made", 16L * 1024 * 1024);
    static final IconSet DRAWER = new IconSet("icons-drawer", 32L * 1024 * 1024);

    private static final String TAG = "IconSet";
    /** The set is written when nothing was added for so long. */
    private static final long QUIET_MS = 3_000L;

    /** Of each package that was asked for: when it was installed. */
    private static final Map<String, String> installs = new ConcurrentHashMap<>();
    private static volatile int packageChanges;
    private static volatile boolean startIsOver;

    /** A picture that was made in this process: packed only when the set is written. */
    private record Fresh(String stamp, Bitmap bitmap) {}

    private static final class Later {
        static final Handler MAIN = new Handler(Looper.getMainLooper());
        static final Executor WRITER = writer();

        private static Executor writer() {
            ThreadPoolExecutor pool = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, new LinkedBlockingQueue<>(),
                    work -> new Thread(() -> {
                        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                        work.run();
                    }, TAG));
            pool.allowCoreThreadTimeOut(true);
            return pool;
        }
    }

    private final String name;
    private final long budget;
    private final Object reading = new Object();
    /** {@link Packed} or {@link Fresh} by the key, the one used longest ago first. Guarded by itself. */
    private final Map<String, Object> items = new LinkedHashMap<>(64, .75f, true);
    private final Runnable quiet = () -> Later.WRITER.execute(this::save);
    private volatile boolean loaded;
    private boolean dirty;
    /** Null while there can be no file: the installation of the launcher itself is not known. */
    private volatile File file;
    private volatile String stamp;
    private int restored, made;

    private IconSet(String name, long budget) {
        this.name = name;
        this.budget = budget;
    }

    // ---------------------------------------------------------------- what a picture depends on

    /** What stands for this installation of a package in this form of the device; null when nothing can be kept for it. */
    static String stamp(Context c, String pkg) {
        String install = install(c, pkg);
        if (install == null) return null;
        Configuration config = c.getApplicationContext().getResources().getConfiguration();
        return install + "|" + config.densityDpi + "|" + config.getLocales().toLanguageTags();
    }

    /** A part of the keys, not of the stamps: the pictures of the day are still there after the night. */
    static String night(Context c) {
        return (c.getApplicationContext().getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES ? "night:" : "day:";
    }

    private static String install(Context c, String pkg) {
        String known = installs.get(pkg);
        if (known != null) return known;
        if (Looper.myLooper() == Looper.getMainLooper()) return null;
        int changes = packageChanges;
        try {
            PackageInfo info = c.getPackageManager().getPackageInfo(pkg, 0);
            if (info.lastUpdateTime <= 0) return null;
            known = info.lastUpdateTime + ":" + (Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode);
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            return null;
        }
        if (changes == packageChanges) installs.put(pkg, known);
        return known;
    }

    /**
     * What stands for the pixels of an icon; null when they cannot be read. Of a pixel that is not opaque only the opacity
     * counts: its colour is another one, by a hair, once the icon was saved and read again. Not on the main thread.
     */
    static String checksum(Bitmap icon) {
        if (icon.isRecycled() || icon.getConfig() != Bitmap.Config.ARGB_8888 || icon.getRowBytes() != 4 * icon.getWidth()) return null;
        int[] pixels = new int[icon.getWidth() * icon.getHeight()];
        try {
            icon.copyPixelsToBuffer(IntBuffer.wrap(pixels));
        } catch (RuntimeException recycled) {
            return null;
        }
        long sum = icon.getWidth();
        for (int pixel : pixels) sum = sum * 0x100000001b3L + (pixel >>> 24 == 255 ? pixel : pixel >>> 24);
        return Long.toHexString(sum);
    }

    /** A package was updated or removed. */
    static void packageChanged(String pkg) {
        packageChanges++;
        installs.remove(pkg);
    }

    // ---------------------------------------------------------------- reading

    /** Opens the file, once. Not on the main thread. */
    boolean load(Context c) {
        if (loaded) return file != null;
        if (Looper.myLooper() == Looper.getMainLooper()) return false;
        synchronized (reading) {
            if (loaded) return file != null;
            long start = SystemClock.uptimeMillis();
            Context app = c.getApplicationContext();
            String install = install(app, app.getPackageName());
            File dir = install == null ? null : app.getCacheDir();
            if (dir != null) {
                stamp = install + "|" + Build.FINGERPRINT;
                file = new File(dir, name);
                Map<String, Packed> read = IconSetFile.read(file, stamp);
                synchronized (items) {
                    for (Map.Entry<String, Packed> entry : read.entrySet()) items.putIfAbsent(entry.getKey(), entry.getValue());
                }
                Log.d(TAG, name + ": " + read.size() + " pictures are there, known after "
                        + (SystemClock.uptimeMillis() - start) + " ms");
            }
            loaded = true;
            return file != null;
        }
    }

    private Object item(Context c, String key, String stamp) {
        if (stamp == null || !load(c)) return null;
        synchronized (items) {
            Object item = items.get(key);
            String from = item instanceof Packed packed ? packed.stamp() : item instanceof Fresh fresh ? fresh.stamp : null;
            boolean right = stamp.equals(from);
            if (right) restored++;
            else made++;
            return right ? item : null;
        }
    }

    /** Null when there is none made from this. Not on the main thread. */
    int[] get(Context c, String key, String stamp) {
        return item(c, key, stamp) instanceof Packed packed ? IconSetFile.unpack(packed) : null;
    }

    /** Null when there is none made from this. Not on the main thread. */
    Bitmap bitmap(Context c, String key, String stamp) {
        return bitmap(item(c, key, stamp));
    }

    private static Bitmap bitmap(Object item) {
        if (item instanceof Fresh fresh) return fresh.bitmap.isRecycled() ? null : fresh.bitmap;
        int[] pixels = item instanceof Packed packed ? IconSetFile.unpack(packed) : null;
        if (pixels == null) return null;
        int side = (int) Math.round(Math.sqrt(pixels.length));
        if (side == 0 || side * side != pixels.length) return null;
        Bitmap bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        bitmap.copyPixelsFromBuffer(IntBuffer.wrap(pixels));
        return bitmap;
    }

    // ---------------------------------------------------------------- what was made

    void put(String key, String stamp, int[] words) {
        if (stamp != null) add(key, IconSetFile.pack(stamp, words));
    }

    /** Any thread. The picture is not changed any more. */
    void put(String key, String stamp, Bitmap bitmap) {
        if (stamp != null && bitmap.getWidth() == bitmap.getHeight() && bitmap.getConfig() == Bitmap.Config.ARGB_8888) {
            add(key, new Fresh(stamp, bitmap));
        }
    }

    private void add(String key, Object item) {
        // Without a file it would only take memory
        if (loaded && file == null) return;
        synchronized (items) {
            items.put(key, item);
            dirty = true;
        }
        if (startIsOver) saveSoon();
    }

    /** The launcher has started and its icons are there (DrawerIcons): from now on what is new is written. */
    static void startIsOver() {
        startIsOver = true;
        HOME.saveSoon();
        DRAWER.saveSoon();
    }

    private void saveSoon() {
        Later.MAIN.removeCallbacks(quiet);
        Later.MAIN.postDelayed(quiet, QUIET_MS);
    }

    private void save() {
        Map<String, Object> all;
        synchronized (items) {
            if (file == null || !dirty) return;
            dirty = false;
            all = new LinkedHashMap<>(items);
        }
        long start = SystemClock.uptimeMillis(), room = budget;
        List<Map.Entry<String, Object>> newestLast = new ArrayList<>(all.entrySet());
        Packed[] packed = new Packed[newestLast.size()];
        for (int i = packed.length - 1; i >= 0 && room > 0; i--) {
            Packed picture = pack(newestLast.get(i).getValue());
            if (picture != null && (room -= picture.data().remaining()) >= 0) packed[i] = picture;
        }
        Map<String, Packed> set = new LinkedHashMap<>();
        for (int i = 0; i < packed.length; i++) if (packed[i] != null) set.put(newestLast.get(i).getKey(), packed[i]);
        try {
            IconSetFile.write(file, stamp, set);
        } catch (IOException | RuntimeException unavailable) {
            // The next change tries again; until then the old file is there
            Log.w(TAG, name + " was not written: " + unavailable);
            return;
        }
        // The pictures give their memory back: from here on they are in the file
        Map<String, Packed> written = IconSetFile.read(file, stamp);
        synchronized (items) {
            for (Map.Entry<String, Object> entry : newestLast) {
                if (items.get(entry.getKey()) != entry.getValue()) continue;
                Packed now = written.get(entry.getKey());
                if (now == null) items.remove(entry.getKey());
                else items.put(entry.getKey(), now);
            }
            Log.d(TAG, name + ": " + set.size() + " pictures, " + file.length() / 1024 + " KB written in "
                    + (SystemClock.uptimeMillis() - start) + " ms; until now " + restored + " were restored and " + made + " made");
        }
    }

    private static Packed pack(Object item) {
        if (!(item instanceof Fresh fresh)) return (Packed) item;
        try {
            int side = fresh.bitmap.getWidth();
            if (fresh.bitmap.getRowBytes() != 4 * side) return null;
            int[] pixels = new int[side * side];
            fresh.bitmap.copyPixelsToBuffer(IntBuffer.wrap(pixels));
            return IconSetFile.pack(fresh.stamp, pixels);
        } catch (RuntimeException recycled) {
            return null;
        }
    }

    // ---------------------------------------------------------------- one icon in one shape

    /**
     * The pictures that are kept of an icon in this shape, for the sizes it was shown at. It takes those in another shape
     * too, when the user chooses one while the icon is in use. Not on the main thread.
     */
    IconFrame frame(Context c, String icon, String shape, String stamp) {
        if (stamp == null || !load(c)) return null;
        String key = Frame.key(icon, shape);
        Frame frame = new Frame(icon, stamp);
        List<Object> kept = new ArrayList<>();
        synchronized (items) {
            for (Map.Entry<String, Object> entry : items.entrySet()) {
                String from = !entry.getKey().startsWith(key) ? null : entry.getValue() instanceof Packed packed
                        ? packed.stamp() : ((Fresh) entry.getValue()).stamp;
                if (stamp.equals(from)) kept.add(entry.getKey());
            }
            // Asked for by their keys, so that they count as used
            kept.replaceAll(items::get);
        }
        for (Object item : kept) {
            Bitmap bitmap = bitmap(item);
            if (bitmap != null) frame.ready.add(new Ready(shape, bitmap));
        }
        return frame;
    }

    private record Ready(String shape, Bitmap bitmap) {}

    private final class Frame implements IconFrame {
        /** The home screen, the two bars and a folder can each have a size of their own. */
        private static final int SIZES = 4;
        private final String icon, stamp;
        private final List<Ready> ready = new ArrayList<>(1);

        Frame(String icon, String stamp) {
            this.icon = icon;
            this.stamp = stamp;
        }

        static String key(String icon, String shape) {
            return "shape:" + shape + ":" + icon + ":";
        }

        @Override public synchronized Bitmap get(String shape, int size) {
            for (int i = 0; i < ready.size(); i++) {
                Bitmap bitmap = ready.get(i).bitmap;
                if (bitmap.getWidth() == size && ready.get(i).shape.equals(shape) && !bitmap.isRecycled()) return bitmap;
            }
            return null;
        }

        @Override public synchronized void remember(String shape, Bitmap bitmap) {
            if (get(shape, bitmap.getWidth()) != null) return;
            if (ready.size() == SIZES) ready.remove(0);
            ready.add(new Ready(shape, bitmap));
            put(key(icon, shape) + bitmap.getWidth(), stamp, bitmap);
        }
    }
}

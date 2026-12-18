package com.android.launcher66;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.Looper;
import android.util.LruCache;

import com.bumptech.glide.load.engine.cache.DiskCache;
import com.bumptech.glide.load.engine.cache.DiskLruCacheWrapper;
import com.bumptech.glide.signature.ObjectKey;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.zip.CRC32;

/**
 * Persist only the activities actually requested from an external pack. A complete appfilter can be
 * several megabytes. Its small index is independent of the optional, already shaped pixels.
 * All file access, package queries and PNG coding run on workers. A miss always uses the live pack.
 */
final class IconPackDiskCache {
    private static final int FORMAT = 1; // bump for changes to either mappings or rendering
    private static final int MAX_ACTIVITIES = 2048;
    private static final int MAX_INDEX_BYTES = 1024 * 1024;
    private static final int MAX_PNG_BYTES = 1024 * 1024;
    private static final long IMAGE_BUDGET = 16L * 1024 * 1024;
    private static DiskCache images;

    record Mapping(String name, String clock) {}

    private final File index;
    private final String stamp;
    private final Map<String, Mapping> entries = new LinkedHashMap<>();
    private boolean scheduled;

    static IconPackDiskCache open(Context app, String pkg) {
        if (Looper.myLooper() == Looper.getMainLooper()) return null;
        try {
            PackageInfo info = app.getPackageManager().getPackageInfo(pkg, 0);
            if (info.lastUpdateTime <= 0 || info.applicationInfo == null) return null;
            long version = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
            Configuration c = app.getResources().getConfiguration();
            String stamp = FORMAT + ":" + pkg + ":" + info.lastUpdateTime + ":" + version + ":"
                    + info.applicationInfo.sourceDir + ":" + Build.FINGERPRINT + ":"
                    + c.getLocales().toLanguageTags() + ":" + c.uiMode + ":" + c.densityDpi + ":"
                    + c.orientation + ":" + c.screenWidthDp + ":" + c.screenHeightDp + ":"
                    + c.smallestScreenWidthDp + ":" + c.screenLayout + ":" + c.colorMode;
            File dir = app.getCacheDir();
            if (dir == null) return null;
            String file = "pack-" + UUID.nameUUIDFromBytes(pkg.getBytes(StandardCharsets.UTF_8));
            synchronized (IconPackDiskCache.class) {
                if (images == null) images = DiskLruCacheWrapper.create(new File(dir, "pack-images"), IMAGE_BUDGET);
            }
            return new IconPackDiskCache(new File(dir, file), stamp);
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            return null;
        }
    }

    private IconPackDiskCache(File index, String stamp) {
        this.index = index;
        this.stamp = stamp;
        try (DataInputStream file = new DataInputStream(new BufferedInputStream(new FileInputStream(index)))) {
            int length = file.readInt();
            if (length <= 0 || length > MAX_INDEX_BYTES) return;
            byte[] data = new byte[length];
            file.readFully(data);
            CRC32 crc = new CRC32();
            crc.update(data);
            if (crc.getValue() != file.readLong()) return;
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
            if (!stamp.equals(in.readUTF())) return;
            int count = in.readInt();
            if (count < 1 || count > MAX_ACTIVITIES) return;
            for (int i = 0; i < count; i++) {
                String key = in.readUTF(), name = in.readUTF(), clock = in.readUTF();
                entries.put(key, new Mapping(name.isEmpty() ? null : name, clock.isEmpty() ? null : clock));
            }
        } catch (IOException | RuntimeException missing) {
            entries.clear();
        }
    }

    synchronized boolean isEmpty() { return entries.isEmpty(); }
    synchronized Mapping get(String activity) { return entries.get(activity); }

    synchronized void put(String activity, Mapping mapping) {
        if (entries.size() >= MAX_ACTIVITIES) entries.remove(entries.keySet().iterator().next());
        entries.put(activity, mapping);
        // One write for all the binds already queued on the icon worker.
        if (!scheduled) {
            scheduled = true;
            ShortcutEditor.later(this::save);
        }
    }

    private synchronized void save() {
        scheduled = false;
        File temp = new File(index.getPath() + ".tmp");
        try {
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(data);
            out.writeUTF(stamp);
            out.writeInt(entries.size());
            for (Map.Entry<String, Mapping> entry : entries.entrySet()) {
                out.writeUTF(entry.getKey());
                Mapping m = entry.getValue();
                out.writeUTF(m.name == null ? "" : m.name);
                out.writeUTF(m.clock == null ? "" : m.clock);
                if (data.size() > MAX_INDEX_BYTES) return;
            }
            byte[] bytes = data.toByteArray();
            CRC32 crc = new CRC32();
            crc.update(bytes);
            try (DataOutputStream file = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(temp)))) {
                file.writeInt(bytes.length);
                file.write(bytes);
                file.writeLong(crc.getValue());
            }
            Files.move(temp.toPath(), index.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException unavailable) {
            // Leave any previous index intact. The next save overwrites the temporary file.
        }
    }

    /** The first displayed size is only known at draw time. Never scale it for another grid or bar. */
    static final class Frame {
        private static final LruCache<ObjectKey, Bitmap> ready = new LruCache<>(4 * 1024 * 1024) {
            @Override protected int sizeOf(ObjectKey key, Bitmap value) { return value.getAllocationByteCount(); }
        };
        private final ObjectKey key;
        private final String shape;
        private boolean saved;

        private Frame(ObjectKey key, String shape) {
            this.key = key;
            this.shape = shape;
        }

        Bitmap get(String shape, int size) {
            if (!this.shape.equals(shape)) return null;
            Bitmap bitmap = ready.get(key);
            return bitmap != null && bitmap.getWidth() == size ? bitmap : null;
        }

        synchronized void remember(String shape, Bitmap bitmap) {
            if (saved || !this.shape.equals(shape)) return;
            saved = true;
            ready.put(key, bitmap);
            ShortcutEditor.later(() -> {
                try {
                    images.put(key, file -> {
                        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(file))) {
                            return bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                        } catch (IOException unavailable) { return false; }
                    });
                } catch (RuntimeException unavailable) { /* Cache storage is optional. */ }
            });
        }
    }

    Frame frame(int id, IconVariant variant, int ink, int paper, String shape) {
        ObjectKey key = new ObjectKey(stamp + ":" + id + ":" + variant + ":" + ink + ":" + paper + ":" + shape);
        Frame frame = new Frame(key, shape);
        try {
            if (Frame.ready.get(key) != null) {
                frame.saved = true;
                return frame;
            }
            File file = images.get(key);
            if (file == null) return frame;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            long length = file.length();
            if (length >= 33 && length <= MAX_PNG_BYTES) {
                byte[] png = Files.readAllBytes(file.toPath());
                BitmapFactory.decodeByteArray(png, 0, png.length, options);
                if (options.outWidth > 0 && options.outWidth <= IconStyle.MAX_RENDER_SIZE
                        && options.outHeight == options.outWidth) {
                    Bitmap bitmap = BitmapFactory.decodeByteArray(png, 0, png.length);
                    if (bitmap != null) {
                        Frame.ready.put(key, bitmap);
                        frame.saved = true;
                        return frame;
                    }
                }
            }
            images.delete(key);
        } catch (IOException | RuntimeException unavailable) { /* Render from the pack. */ }
        return frame;
    }
}

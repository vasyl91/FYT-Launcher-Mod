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
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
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
    private static volatile DiskCache images;

    private static synchronized void openImages(File dir) {
        if (images == null) images = DiskLruCacheWrapper.create(new File(dir, "pack-images"), IMAGE_BUDGET);
    }

    record Mapping(String name, String clock) {}

    private final Context app;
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
            openImages(dir);
            return new IconPackDiskCache(app, new File(dir, file), stamp);
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            return null;
        }
    }

    private IconPackDiskCache(Context app, File index, String stamp) {
        this.app = app;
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

    /** The pictures of the activities asked for until now, but those of calendars. */
    synchronized java.util.List<String> names() {
        java.util.List<String> names = new java.util.ArrayList<>();
        for (Mapping mapping : entries.values()) {
            if (mapping.name != null && !mapping.name.startsWith("@day:")) names.add(mapping.name);
        }
        return names;
    }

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
    static final class Frame implements IconFrame {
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

        @Override public Bitmap get(String shape, int size) {
            if (!this.shape.equals(shape)) return null;
            Bitmap bitmap = ready.get(key);
            return bitmap != null && !bitmap.isRecycled() && bitmap.getWidth() == size ? bitmap : null;
        }

        @Override public synchronized void remember(String shape, Bitmap bitmap) {
            if (saved || !this.shape.equals(shape)) return;
            saved = true;
            ready.put(key, bitmap);
            IconSet.shaped(key.toString(), bitmap);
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
        return restore(app, key, shape, 0, 0);
    }

    // Bitmap fallbacks (including icons absent from a pack) have no stable
    // drawable ID. Use the actual pixels after any palette or user edits.
    // Reuse the same bounded LRU and worker as pack vectors. Never touch files
    // from a view draw. Bump the shape revision for changes to IconShapeFit.
    static Frame bitmapFrame(Context app, int[] argb, int size, int density, String shape) {
        if (app == null || Looper.myLooper() == Looper.getMainLooper()
                || size <= 0 || size > IconStyle.MAX_RENDER_SIZE || argb.length != size * size) return null;
        try {
            if (images == null) {
                File dir = app.getCacheDir();
                if (dir == null) return null;
                openImages(dir);
            }
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            ByteBuffer block = ByteBuffer.allocate(Math.min(8192, argb.length * 4));
            var ints = block.asIntBuffer();
            for (int i = 0; i < argb.length; i += ints.capacity()) {
                int count = Math.min(ints.capacity(), argb.length - i);
                ints.clear();
                ints.put(argb, i, count);
                digest.update(block.array(), 0, count * 4);
            }
            String pixels = android.util.Base64.encodeToString(digest.digest(), android.util.Base64.NO_WRAP);
            ObjectKey key = new ObjectKey("shape:1:" + size + ":" + density + ":" + shape + ":" + pixels);
            return restore(app, key, shape, size, density);
        } catch (RuntimeException | NoSuchAlgorithmException unavailable) {
            return null;
        }
    }

    private static Frame restore(Context app, ObjectKey key, String shape, int expectedSize, int density) {
        Frame frame = new Frame(key, shape);
        try {
            Bitmap present = Frame.ready.get(key);
            if (present != null && !present.isRecycled()) {
                frame.saved = true;
                return frame;
            }
            // The same picture without a file of its own and without the decoding, from the last start
            present = IconSet.READY.bitmap(app, key.toString(), "");
            if (present != null && present.getWidth() <= IconStyle.MAX_RENDER_SIZE
                    && (expectedSize == 0 || present.getWidth() == expectedSize)) {
                if (expectedSize > 0) present.setDensity(density);
                Frame.ready.put(key, present);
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
                        && (expectedSize == 0 || options.outWidth == expectedSize)
                        && options.outHeight == options.outWidth) {
                    Bitmap bitmap = BitmapFactory.decodeByteArray(png, 0, png.length);
                    if (bitmap != null) {
                        if (expectedSize > 0) bitmap.setDensity(density);
                        Frame.ready.put(key, bitmap);
                        IconSet.shaped(key.toString(), bitmap);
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

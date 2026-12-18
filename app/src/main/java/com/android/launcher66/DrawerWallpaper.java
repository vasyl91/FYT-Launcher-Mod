package com.android.launcher66;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.android.launcher66.settings.CenterCrop;
import com.android.launcher66.settings.HomeWallpaperSource;

import java.util.concurrent.Executor;

/** Prepares one screen-sized backdrop outside input dispatch. A slide keeps the same crop until it ends. */
final class DrawerWallpaper {
    private static final int DEFAULT_COLOR = 0xff263238;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile int generation;
    private volatile Bitmap bitmap;
    private volatile int color = DEFAULT_COLOR;
    private volatile int wallpaperId = -1;
    private int width, height;

    void prepare(Context context, Executor worker, int w, int h, boolean changed, Runnable ready) {
        if (w <= 0 || h <= 0) return;
        if (changed || w != width || h != height) clear();
        width = w;
        height = h;
        int ticket = ++generation;
        Context app = context.getApplicationContext();
        worker.execute(() -> {
            if (ticket != generation) return;
            int id = -1;
            int background = DEFAULT_COLOR;
            Bitmap image = null;
            try {
                WallpaperManager manager = WallpaperManager.getInstance(app);
                id = manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM);
                if (id > 0 && id == wallpaperId && bitmap != null) return;
                background = HomeWallpaperSource.primaryColor(app) | 0xff000000;
                if (manager.getWallpaperInfo() == null && ticket == generation) {
                    image = HomeWallpaperSource.read(app, w, h);
                    if (image != null) image.prepareToDraw();
                }
            } catch (RuntimeException | OutOfMemoryError error) {
                Log.w("DrawerWallpaper", "Using the wallpaper colour", error);
                image = null;
            }
            final Bitmap result = image;
            final int resultColor = background;
            final int resultId = id;
            main.post(() -> {
                if (ticket != generation) return;
                wallpaperId = resultId;
                color = resultColor;
                bitmap = result;
                ready.run();
            });
        });
    }

    void clear() {
        generation++;
        bitmap = null;
        wallpaperId = -1;
    }

    /** Sample the two icon areas of the current crop without reading back a hardware bitmap. */
    int topColor(float offset, int barHeight) {
        Bitmap image = bitmap;
        if (image == null || image.isRecycled() || image.getConfig() == Bitmap.Config.HARDWARE
                || width <= 0 || height <= 0) return color;
        Rect source = crop(image.getWidth(), image.getHeight(), width, height, offset);
        int y = Math.min(source.bottom - 1, source.top + Math.round(source.height() * 0.5f * barHeight / height));
        int red = 0, green = 0, blue = 0;
        for (int i = 0; i < 12; i++) {
            int x = source.left + (2 * i + 1 + (i >= 6 ? 16 : 0)) * source.width() / 40;
            int pixel = image.getPixel(x, y);
            red += android.graphics.Color.red(pixel);
            green += android.graphics.Color.green(pixel);
            blue += android.graphics.Color.blue(pixel);
        }
        return android.graphics.Color.rgb(red / 12, green / 12, blue / 12);
    }

    /** The activity surface has holes where Android composites the wallpaper underneath. */
    void sampleStrip(float offset, Rect strip, int[] pixels) {
        Bitmap image = bitmap;
        if (image == null || image.isRecycled() || image.getConfig() == Bitmap.Config.HARDWARE
                || width <= 0 || height <= 0) return;
        Rect source = crop(image.getWidth(), image.getHeight(), width, height, offset);
        for (int i = 0; i < pixels.length; i++) {
            float u = (i % StatusBarSampler.COLS + .5f) / StatusBarSampler.COLS;
            float v = (i / StatusBarSampler.COLS + .5f) / StatusBarSampler.ROWS;
            int x = source.left + (int) (u * source.width());
            int y = source.top + (int) ((strip.top + v * strip.height()) * source.height() / height);
            pixels[i] = image.getPixel(x, Math.min(source.bottom - 1, y)) | android.graphics.Color.BLACK;
        }
    }

    Backdrop snapshot(float offset) {
        return new Backdrop(bitmap, color, offset);
    }

    static Rect crop(int w, int h, int screenWidth, int screenHeight, float offset) {
        int[] crop = CenterCrop.source(w, h, screenWidth, screenHeight);
        int width = crop[2] - crop[0];
        int x = Math.round((w - width) * Math.max(0f, Math.min(1f, offset)));
        return new Rect(x, crop[1], x + width, crop[3]);
    }

    static final class Backdrop {
        final Bitmap image;
        final int color;
        final float offset;
        final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Rect dest = new Rect();
        private Rect source;

        Backdrop(Bitmap image, int color, float offset) {
            this.image = image;
            this.color = color | 0xff000000;
            this.offset = offset;
        }

        void draw(Canvas canvas, int width, int height, float top) {
            draw(canvas, width, height, top, 255);
        }

        void draw(Canvas canvas, int width, int height, float top, int alpha) {
            if (top >= height || alpha <= 0) return;
            int save = canvas.save();
            canvas.clipRect(0, Math.max(0, (int) Math.floor(top)), width, height);
            if (image == null || alpha == 255) canvas.drawColor((color & 0x00ffffff) | (alpha << 24));
            if (image != null) {
                if (dest.width() != width || dest.height() != height) {
                    dest.set(0, 0, width, height);
                    source = crop(image.getWidth(), image.getHeight(), width, height, offset);
                }
                paint.setAlpha(alpha);
                canvas.drawBitmap(image, source, dest, paint);
            }
            canvas.restoreToCount(save);
        }
    }
}

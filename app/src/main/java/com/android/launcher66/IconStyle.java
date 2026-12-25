package com.android.launcher66;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Handler;
import android.os.Looper;
import java.util.Map;
import java.util.WeakHashMap;

public final class IconStyle {
    /** Largest raster of a pack vector, both when drawn and when restored from disk. */
    static final int MAX_RENDER_SIZE = 512;
    public static final String[] BASIC = {"Default","Round","Squircle","Rounded square","Flower"};
    public static final String[] MORE = {"Square","Crop","Pentagon","Hexagon (flat)","Hexagon (point)",
            "Heptagon","Octagon","Teardrop","Pebble","Vessel"};
    private IconStyle() {}

    public static Drawable sample(Context c,String shape) {
        return sample(c,shape,c.getColor(R.color.gray_medium));
    }

    public static Drawable sample(Context c, String shape, int color) {
        if ("Default".equals(shape)) {
            AdaptiveIconDrawable system = new AdaptiveIconDrawable(new ColorDrawable(color), null);
            system.setBounds(0, 0, 100, 100);
            Path outline = new Path(system.getIconMask());
            if (outline.isEmpty()) return sample(c, "Squircle", color);
            ShapeDrawable sample = new ShapeDrawable(new android.graphics.drawable.shapes.PathShape(outline, 100, 100));
            sample.setIntrinsicWidth(100);
            sample.setIntrinsicHeight(100);
            sample.getPaint().setColor(color);
            return sample;
        }
        return mask(new ColorDrawable(color),shape);
    }

    /**
     * The icon in the chosen shape. "Default" keeps the system's own outline. Pictures are reshaped (see
     * {@link #reshape}); a plain colour, the picker's samples, is the shape in that colour; a live clock of an icon
     * pack keeps ticking and is only cut by the shape.
     */
    public static Drawable mask(Drawable source,String shape) {
        return mask(source, shape, null);
    }

    static Drawable mask(Drawable source, String shape, IconPackDiskCache.Frame frame) {
        if (source == null || "Default".equals(shape)) return source;
        return new Shaped(source, shape, frame, ticking(source));
    }

    /** The colour picker updates both adaptive layers in place. Never freeze them into a bitmap. */
    public static Drawable liveSample(Drawable source, String shape) {
        if (source instanceof SettingsIcon settings) return settings.reshape(shape);
        return LegacyIcons.NONE.equals(shape) ? source : new Shaped(source, shape, null, true);
    }

    /** Adds the outline of {@code shape} around the centre, {@code radius} from it at its widest. */
    static void outline(Path path, String shape, float cx, float cy, float radius) {
        if ("Round".equals(shape)) path.addCircle(cx,cy,radius,Path.Direction.CW);
        else if ("Rounded square".equals(shape) || "Square".equals(shape) || "Teardrop".equals(shape)) {
            float r = "Square".equals(shape) ? 0 : radius * 0.44f;
            float[] corners = {r,r,r,r,r,r,r,r};
            if ("Teardrop".equals(shape)) corners = new float[]{radius,radius,radius,radius,0,0,radius,radius};
            path.addRoundRect(new RectF(cx-radius,cy-radius,cx+radius,cy+radius),corners,Path.Direction.CW);
        } else {
            int n = "Pentagon".equals(shape) ? 5 : shape.startsWith("Hexagon") ? 6 :
                    "Heptagon".equals(shape) ? 7 : "Octagon".equals(shape) || "Crop".equals(shape) ? 8 : 96;
            for (int i=0;i<n;i++) {
                double a = 2*Math.PI*i/n - ("Hexagon (flat)".equals(shape) ? 0 : Math.PI/2);
                if ("Crop".equals(shape)) a += Math.PI/8;
                double x = Math.cos(a), y = Math.sin(a);
                if ("Squircle".equals(shape) || "Crop".equals(shape)) {
                    x = Math.copySign(Math.sqrt(Math.abs(x)),x);
                    y = Math.copySign(Math.sqrt(Math.abs(y)),y);
                } else if ("Flower".equals(shape)) {
                    // Four broad lobes with shallow valleys, measured from the shape picker reference.
                    double radiusFactor = .943 + .067 * Math.cos(4 * a) - .010 * Math.cos(8 * a);
                    x *= radiusFactor;
                    y *= radiusFactor;
                } else if ("Pebble".equals(shape)) {
                    x *= 0.90 + 0.10*Math.sin(3*a); y *= 0.92 + 0.08*Math.cos(3*a);
                } else if ("Vessel".equals(shape)) x *= 0.83 + 0.17*y;
                float px = cx+(float)x*radius, py=cy+(float)y*radius;
                if(i==0) path.moveTo(px,py); else path.lineTo(px,py);
            }
            path.close();
        }
    }

    /** The newest reshaped picture of each source picture; the sources are the icon cache's, so they are weak. */
    private record Result(String shape, int generation, int density, Bitmap bitmap) {}
    private static final Map<Bitmap, Result> RESHAPED = new WeakHashMap<>();
    // View and pack work can run long after the base drawer bitmaps are ready.
    // Aggregate actual misses under the existing cache lock, separately from iconRender.
    private static long fitNs, lookupNs, allocationNs, maskNs, shapeCpuMs;
    private static int shapedCount, restoredCount;

    /**
     * The picture in the shape, the same size as the picture: the shape takes the picture's outline and is filled
     * with its background, so it looks like the app drew it in that shape (IconShapeFit decides how). The result is
     * kept for each source picture, so binding the same icon again costs nothing. Any thread: it only draws in
     * memory.
     */
    public static Bitmap reshape(Bitmap source, String shape) {
        return reshape(source, shape, null);
    }

    static Bitmap reshape(Bitmap source, String shape, Context workerContext) {
        if (source == null || source.isRecycled() || shape == null || "Default".equals(shape)) return source;
        Bitmap ready = cached(source, shape);
        if (ready != null) return ready;
        long start = BuildConfig.DEBUG ? System.nanoTime() : 0;
        long cpu = StartupTiming.cpuMillis();
        int generation = source.getGenerationId();
        int density = source.getDensity();
        Bitmap pixels = source;
        if (source.getConfig() == Bitmap.Config.HARDWARE) {
            // A hardware picture can be neither read nor drawn on a canvas in memory.
            pixels = source.copy(Bitmap.Config.ARGB_8888, false);
            if (pixels == null) return source;
        }
        int w = pixels.getWidth(), h = pixels.getHeight();
        if (w <= 0 || h <= 0) return source;
        int[] argb = new int[w * h];
        pixels.getPixels(argb, 0, w, 0, 0, w, h);
        IconPackDiskCache.Frame frame = null;
        long lookup = 0;
        if (workerContext != null && w == h && pixels.getConfig() == Bitmap.Config.ARGB_8888
                && pixels.getColorSpace() != null && pixels.getColorSpace().isSrgb()) {
            long lookupStart = BuildConfig.DEBUG ? System.nanoTime() : 0;
            frame = IconPackDiskCache.bitmapFrame(workerContext, argb, w, density, shape);
            Bitmap restored = frame == null ? null : frame.get(shape, w);
            if (BuildConfig.DEBUG) lookup = System.nanoTime() - lookupStart;
            if (restored != null) {
                int hits;
                synchronized (RESHAPED) {
                    RESHAPED.put(source, new Result(shape, generation, density, restored));
                    hits = BuildConfig.DEBUG ? ++restoredCount : 0;
                }
                if (BuildConfig.DEBUG && (hits == 1 || hits % 16 == 0)) android.util.Log.d(
                        "Launcher.Startup", "Reused shaped bitmap " + hits + " (last lookup "
                                + lookup / 1_000_000L + " ms)");
                return restored;
            }
        }
        IconShapeFit fit = IconShapeFit.of(argb, w, h);
        long fitted = BuildConfig.DEBUG ? System.nanoTime() : 0;
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        long allocated = BuildConfig.DEBUG ? System.nanoTime() : 0;
        out.setDensity(density);
        Canvas canvas = new Canvas(out);
        Path path = new Path();
        float radius = fit.side / 2f;
        outline(path, shape, fit.boxLeft + radius, fit.boxTop + radius, radius);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(fit.background);
        if (fit.filled) {
            Bitmap backdrop = Bitmap.createBitmap(fit.backdrop(argb, w, h), w, h, Bitmap.Config.ARGB_8888);
            fill.setShader(new BitmapShader(backdrop, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        }
        canvas.drawPath(path, fill);
        BitmapShader shader = new BitmapShader(pixels, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix matrix = new Matrix();
        matrix.setScale(fit.scale, fit.scale);
        matrix.postTranslate(fit.dx, fit.dy);
        shader.setLocalMatrix(matrix);
        Paint picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        picture.setShader(shader);
        if (!fit.filled) {
            // CLAMP repeats the edge of a scaled logo; its edge is clear, but a cut keeps the background clean.
            canvas.save();
            canvas.clipRect(fit.dx, fit.dy, fit.dx + w * fit.scale, fit.dy + h * fit.scale);
            canvas.drawPath(path, picture);
            canvas.restore();
        } else {
            canvas.drawPath(path, picture);
        }
        long drawn = BuildConfig.DEBUG ? System.nanoTime() : 0;
        long usedCpu = StartupTiming.cpuMillis() - cpu;
        if (frame != null && generation == source.getGenerationId()) frame.remember(shape, out);
        String report = null;
        synchronized (RESHAPED) {
            RESHAPED.put(source, new Result(shape, generation, density, out));
            if (BuildConfig.DEBUG) {
                shapeCpuMs += usedCpu;
                fitNs += fitted - start - lookup;
                lookupNs += lookup;
                allocationNs += allocated - fitted;
                maskNs += drawn - allocated;
                if (++shapedCount == 32 || drawn - start >= 32_000_000L) {
                    report = "Icon shapes (all views) " + shapedCount + " misses (readFit "
                            + fitNs / 1_000_000L + ", allocate " + allocationNs / 1_000_000L
                            + ", maskDraw " + maskNs / 1_000_000L + " ms) lookupMs="
                            + lookupNs / 1_000_000L + " cpuMs=" + shapeCpuMs;
                    shapedCount = 0;
                    fitNs = lookupNs = allocationNs = maskNs = shapeCpuMs = 0;
                }
            }
        }
        if (report != null) android.util.Log.d("Launcher.Startup", report);
        return out;
    }

    /**
     * Makes now, on the calling thread, the picture in its shape that the first draw of {@code d} would make, so the
     * main thread then only draws it. Made there, at the first draw of every shaped icon of a start, the fit
     * (IconShapeFit.of) was in most of the main thread's stalls of 1.5 to 2.4 s in the A55's restart logs of
     * 2026-12-19. Only for a picture that is a bitmap: its shape does not depend on the size it is drawn at, and the
     * bitmap is only read (reshape() keeps the result for it). A picture that is drawn into a bitmap at the size shown
     * (a pack's vector) is left to the draw: only the view knows that size, and a pack's frame keeps the result by
     * it. Anything but a shaped icon, and a live clock, is left as it is. Any thread.
     */
    static void prepare(Drawable d) {
        prepare(d, null);
    }

    static void prepare(Drawable d, Context workerContext) {
        if (d instanceof Shaped shaped) shaped.prepare(workerContext);
    }

    private static Bitmap cached(Bitmap source, String shape) {
        synchronized (RESHAPED) {
            Result done = RESHAPED.get(source);
            return done != null && shape.equals(done.shape) && done.generation == source.getGenerationId()
                    && done.density == source.getDensity() && !done.bitmap.isRecycled() ? done.bitmap : null;
        }
    }

    /** Whether reshape() keeps a result for this picture in this shape (for a test). */
    static boolean reshaped(Bitmap source, String shape) {
        return cached(source, shape) != null;
    }

    /** True for a live clock of an icon pack, which must be drawn as it ticks, not once into a picture. */
    static boolean ticking(Drawable d) {
        return d instanceof ClockIcon
                || d instanceof AdaptiveIconDrawable && ((AdaptiveIconDrawable) d).getForeground() instanceof ClockIcon;
    }

    /** Whether an icon that is ready to be shown is such a clock, in its shape or without one (DrawerIcons). */
    static boolean live(Drawable d) {
        return d instanceof Shaped shaped ? shaped.live : ticking(d);
    }

    private static final class Shaped extends DrawableWrapper {
        private final String shape;
        private final IconPackDiskCache.Frame frame;
        private final boolean live;
        private final Path path = new Path();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint color = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Bitmap rendered;
        private Bitmap pending;
        private Bitmap preparedSource;
        private Bitmap prepared;
        private int alpha = 255;

        Shaped(Drawable source, String shape, IconPackDiskCache.Frame frame, boolean live) {
            super(source);
            this.shape = shape;
            this.frame = frame;
            this.live = live;
        }

        @Override protected void onBoundsChange(Rect bounds) {
            super.onBoundsChange(bounds);
            path.reset();
            outline(path, shape, bounds.exactCenterX(), bounds.exactCenterY(),
                    Math.min(bounds.width(), bounds.height()) / 2f);
        }

        @Override public void draw(Canvas canvas) {
            Drawable d = getDrawable();
            Rect b = getBounds();
            if (d == null || b.isEmpty()) return;
            if (d instanceof ColorDrawable) {
                int c = ((ColorDrawable) d).getColor();
                color.setColor(c);
                color.setAlpha(Color.alpha(c) * alpha / 255);
                canvas.drawPath(path, color);
            } else if (live) {
                int save = canvas.save();
                canvas.clipPath(path);
                if (d instanceof AdaptiveIconDrawable) layers((AdaptiveIconDrawable) d, canvas, b);
                else super.draw(canvas);
                canvas.restoreToCount(save);
            } else {
                Bitmap shaped = shapedPicture(d, b, canvas);
                if (shaped != null && !shaped.isRecycled()) canvas.drawBitmap(shaped, null, b, paint);
            }
        }

        /** The picture in the shape at these bounds: the pack's frame keeps it, or reshape() for each picture. */
        private Bitmap shapedPicture(Drawable d, Rect b, Canvas canvas) {
            boolean cacheable = frame != null && alpha == 255 && paint.getColorFilter() == null
                    && !(d instanceof BitmapDrawable && d.getColorFilter() == null);
            Bitmap shaped = cacheable ? frame.get(shape, size(b)) : null;
            if (shaped != null) return shaped;
            Bitmap source = picture(d, b);
            if (source == null || source.isRecycled()) return null;
            shaped = source == preparedSource ? prepared : cached(source, shape);
            if (shaped == null) {
                // A view can redraw when the fit is ready. A snapshot or a folder preview drawn
                // into a bitmap has only this draw, so it must have the complete picture now.
                if (canvas.isHardwareAccelerated() && Looper.myLooper() == Looper.getMainLooper()
                        && hasViewCallback()) {
                    fitLater(source);
                    return null;
                }
                shaped = reshape(source, shape);
            }
            if (cacheable && shaped != null) frame.remember(shape, shaped);
            return shaped;
        }

        private boolean hasViewCallback() {
            Callback owner = getCallback();
            while (owner instanceof Drawable wrapper) owner = wrapper.getCallback();
            return owner instanceof android.view.View;
        }

        /**
         * Only pixels cross to the worker. Bounds, colours and drawable callbacks belong to the UI.
         * A resized vector may already have requested a different raster when this one is ready.
         * Keep the result here too, as the same bitmap can have another shape in the drawer.
         */
        private void fitLater(Bitmap source) {
            if (pending == source) return;
            pending = source;
            Handler main = new Handler(Looper.getMainLooper());
            ShortcutEditor.later(() -> {
                Bitmap result = reshape(source, shape, frame == null ? LauncherApplication.sApp : null);
                main.post(() -> {
                    if (pending != source) return;
                    pending = null;
                    preparedSource = source;
                    prepared = result;
                    invalidateSelf();
                });
            });
        }

        /** See {@link IconStyle#prepare}. */
        void prepare(Context workerContext) {
            Drawable d = getDrawable();
            if (live) return;
            // The same picture draw() takes for these (picture()): the bitmap itself, whatever the size drawn
            Bitmap bitmap = d instanceof FastBitmapDrawable ? ((FastBitmapDrawable) d).getBitmap()
                    : d instanceof BitmapDrawable && d.getColorFilter() == null ? ((BitmapDrawable) d).getBitmap()
                    : null;
            if (bitmap != null) reshape(bitmap, shape, workerContext);
        }

        private static int size(Rect b) {
            return Math.max(1, Math.min(MAX_RENDER_SIZE, Math.max(b.width(), b.height())));
        }

        /** The picture of the source: its own bitmap, or the source drawn once into one at the size shown. */
        private Bitmap picture(Drawable d, Rect b) {
            if (d instanceof FastBitmapDrawable) return ((FastBitmapDrawable) d).getBitmap();
            // A Material You pack may have a colour filter that the raw bitmap does not contain.
            if (d instanceof BitmapDrawable && d.getColorFilter() == null) return ((BitmapDrawable) d).getBitmap();
            int size = size(b);
            if (rendered != null && rendered.getWidth() == size) return rendered;
            Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(out);
            Rect kept = d.copyBounds();
            if (d instanceof AdaptiveIconDrawable) {
                // The layers of an adaptive icon reach past its outline; the shape takes the outline's place.
                layers((AdaptiveIconDrawable) d, canvas, new Rect(0, 0, size, size));
            } else {
                d.setBounds(0, 0, size, size);
                d.draw(canvas);
                d.setBounds(kept);
            }
            rendered = out;
            return out;
        }

        /** Draws the layers of an adaptive icon as the system does: a quarter of the size past each side. */
        private static void layers(AdaptiveIconDrawable icon, Canvas canvas, Rect b) {
            int extraX = b.width() / 4, extraY = b.height() / 4;
            Rect layer = new Rect(b.left - extraX, b.top - extraY, b.right + extraX, b.bottom + extraY);
            for (Drawable part : new Drawable[]{icon.getBackground(), icon.getForeground()}) {
                if (part == null) continue;
                part.setBounds(layer);
                part.draw(canvas);
            }
        }

        @Override public void setAlpha(int alpha) {
            // A temporary view effect must not become the persisted picture on the next draw.
            if (frame != null && this.alpha != alpha) rendered = null;
            super.setAlpha(alpha);
            this.alpha = alpha;
            paint.setAlpha(alpha);
        }

        @Override public void setColorFilter(ColorFilter filter) {
            if (frame != null && paint.getColorFilter() != filter) rendered = null;
            super.setColorFilter(filter);
            paint.setColorFilter(filter);
            color.setColorFilter(filter);
        }

        @Override public int getIntrinsicWidth() { return Math.max(24,super.getIntrinsicWidth()); }
        @Override public int getIntrinsicHeight() { return Math.max(24,super.getIntrinsicHeight()); }
    }
}

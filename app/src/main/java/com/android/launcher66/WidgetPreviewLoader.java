package com.android.launcher66;

import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.graphics.Bitmap;
import android.graphics.Bitmap.Config;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.Log;
import android.util.LruCache;

import androidx.core.content.ContextCompat;

import com.android.async.AsyncTask;

import java.io.ByteArrayOutputStream;
import java.lang.ref.SoftReference;
import java.util.HashSet;

abstract class SoftReferenceThreadLocal<T> {
    private ThreadLocal<SoftReference<T>> mThreadLocal;
    public SoftReferenceThreadLocal() {
        mThreadLocal = new ThreadLocal<SoftReference<T>>();
    }

    abstract T initialValue();

    public void set(T t) {
        mThreadLocal.set(new SoftReference<T>(t));
    }

    public T get() {
        SoftReference<T> reference = mThreadLocal.get();
        T obj;
        if (reference == null) {
            obj = initialValue();
            mThreadLocal.set(new SoftReference<T>(obj));
            return obj;
        } else {
            obj = reference.get();
            if (obj == null) {
                obj = initialValue();
                mThreadLocal.set(new SoftReference<T>(obj));
            }
            return obj;
        }
    }
}

class CanvasCache extends SoftReferenceThreadLocal<Canvas> {
    @Override
    protected Canvas initialValue() {
        return new Canvas();
    }
}

class PaintCache extends SoftReferenceThreadLocal<Paint> {
    @Override
    protected Paint initialValue() {
        return null;
    }
}

class BitmapCache extends SoftReferenceThreadLocal<Bitmap> {
    @Override
    protected Bitmap initialValue() {
        return null;
    }
}

class RectCache extends SoftReferenceThreadLocal<Rect> {
    @Override
    protected Rect initialValue() {
        return new Rect();
    }
}

class BitmapFactoryOptionsCache extends SoftReferenceThreadLocal<BitmapFactory.Options> {
    @Override
    protected BitmapFactory.Options initialValue() {
        return new BitmapFactory.Options();
    }
}

public class WidgetPreviewLoader {
    static final String TAG = "WidgetPreviewLoader";

    private int mPreviewBitmapWidth;
    private int mPreviewBitmapHeight;
    private String mSize;
    private Context mContext;
    private PackageManager mPackageManager;
    private PagedViewCellLayout mWidgetSpacingLayout;

    // Used for drawing shortcut previews
    private BitmapCache mCachedShortcutPreviewBitmap = new BitmapCache();
    private PaintCache mCachedShortcutPreviewPaint = new PaintCache();
    private CanvasCache mCachedShortcutPreviewCanvas = new CanvasCache();

    // Used for drawing widget previews
    private CanvasCache mCachedAppWidgetPreviewCanvas = new CanvasCache();
    private RectCache mCachedAppWidgetPreviewSrcRect = new RectCache();
    private RectCache mCachedAppWidgetPreviewDestRect = new RectCache();
    private PaintCache mCachedAppWidgetPreviewPaint = new PaintCache();
    private String mCachedSelectQuery;
    private BitmapFactoryOptionsCache mCachedBitmapFactoryOptions = new BitmapFactoryOptionsCache();

    private int mAppIconSize;
    private IconCache mIconCache;

    private final float sWidgetPreviewIconPaddingPercentage = 0.25f;
    private final float widgetScaleFactor = ScreenScale.widgetScale();

    private CacheDb mDb;

    /**
     * The previews made or read so far, counted in bytes and kept by PreviewCachePolicy's rules. A bitmap
     * here is never drawn over again: it may be on the screen in the list and on a page at once, so a new
     * preview always gets a bitmap of its own (the pool of reused bitmaps of old is gone).
     */
    private final LruCache<String, Bitmap> mLoadedPreviews;
    private static HashSet<String> sInvalidPackages;

    static {
        sInvalidPackages = new HashSet<String>();
    }

    public WidgetPreviewLoader(Context context) {
        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();

        mContext = context;
        mPackageManager = mContext.getPackageManager();
        // The workspace icon in pixels. grid.iconSizePx takes that number as dp, which on a
        // phone made the icon in a generated preview the density times too large.
        mAppIconSize = Launcher.workspaceIconAndFolderSize > 0
                ? Launcher.workspaceIconAndFolderSize : grid.iconSizePx;
        mIconCache = app.getIconCache();
        mDb = app.getWidgetPreviewCacheDb();
        mLoadedPreviews = new LruCache<String, Bitmap>(
                PreviewCachePolicy.budgetBytes(Runtime.getRuntime().maxMemory())) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getAllocationByteCount();
            }
        };
    }

    /** The bytes the previews in memory take now (for HealthLine). */
    public int cachedBytes() {
        return mLoadedPreviews.size();
    }

    /** Gives back memory as onTrimMemory() asks (PreviewCachePolicy.keepAfterTrim). */
    public void trimMemory(int level) {
        int before = mLoadedPreviews.size();
        int keep = PreviewCachePolicy.keepAfterTrim(level, before);
        if (keep >= before) {
            return;
        }
        if (keep == 0) {
            mLoadedPreviews.evictAll();
        } else {
            mLoadedPreviews.trimToSize(keep);
        }
        Log.i(TAG, "Widget previews trimmed for level " + level + ": " + before / 1024 + " KB -> "
                + mLoadedPreviews.size() / 1024 + " KB");
    }

    /**
     * The size the pager's pages ask for, and the layout that estimates the cells of a widget. A request in the
     * background never reads these fields: it takes its size along ({@link #getPreview(Object, int, int)}). The list of
     * widgets sets a size for each of its cells on the main thread while a preview of another size is made in the
     * background, and a size read twice there was the crash "Improperly sized bitmap" (the owner on the A55,
     * 2026-11-27).
     */
    public synchronized void setPreviewSize(int previewWidth, int previewHeight,
            PagedViewCellLayout widgetSpacingLayout) {
        mPreviewBitmapWidth = previewWidth;
        mPreviewBitmapHeight = previewHeight;
        mSize = PreviewCachePolicy.size(previewWidth, previewHeight);
        mWidgetSpacingLayout = widgetSpacingLayout;
    }

    /** The size set last, {width, height}, read once. */
    private synchronized int[] previewSize() {
        return new int[] {mPreviewBitmapWidth, mPreviewBitmapHeight};
    }

    /** The preview at the size set last (setPreviewSize), taken once at the start. */
    public Bitmap getPreview(final Object o) {
        int[] size = previewSize();
        return getPreview(o, size[0], size[1]);
    }

    /**
     * The preview of a widget or shortcut at this size: the size goes with the request to the cache, the database and
     * the drawing, so another size set meanwhile changes nothing of it.
     */
    public Bitmap getPreview(final Object o, final int width, final int height) {
        if (width <= 0 || height <= 0) {
            return null;
        }
        final String size = PreviewCachePolicy.size(width, height);
        final String name = getObjectName(o);
        final String packageName = getObjectPackage(o);
        // check if the package is valid
        boolean packageValid = true;
        synchronized(sInvalidPackages) {
            packageValid = !sInvalidPackages.contains(packageName);
        }
        if (!packageValid) {
            return null;
        }
        // The preview of this size, if it is still kept
        final String key = PreviewCachePolicy.key(size, name);
        Bitmap cached = mLoadedPreviews.get(key);
        if (cached != null) {
            return cached;
        }

        // Not kept: read from the db or made, into a bitmap of its own
        Bitmap unusedBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);

        Bitmap preview = null;

        if (packageValid) {
            preview = readFromDb(name, size, unusedBitmap);
        }

        if (preview != null) {
            mLoadedPreviews.put(key, preview);
            return preview;
        } else {
            // it's not in the db... we need to generate it
            final Bitmap generatedPreview = generatePreview(o, unusedBitmap, width, height);
            preview = generatedPreview;
            if (preview != unusedBitmap) {
                throw new RuntimeException("generatePreview is not recycling the bitmap " + o);
            }

            mLoadedPreviews.put(key, preview);

            // write to db on a thread pool... this can be done lazily and improves the performance
            // of the first time widget previews are loaded
            new AsyncTask<Void, Void, Void>(){
                public Void doInBackground(Void[] args) {
                    writeToDb(o, generatedPreview, size);
                    return null;
                }

                @Override
                protected void onProgress(Void[] progress) {
                    //
                }

                @Override
                protected void onBackgroundError(Exception e) {

                }
            }.executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR, (Void) null);

            return preview;
        }
    }

    /**
     * Called for the previews of a page whose loading was cancelled. They are good previews, so they stay
     * kept; the cache lets them go by its own rules, and a bitmap is no longer drawn over for another one.
     */
    public void recycleBitmap(Object o, Bitmap bitmapToRecycle) {
    }

    static class CacheDb extends SQLiteOpenHelper {
        final static int DB_VERSION = 3; // 3: previews made again with the right icon size
        final static String DB_NAME = "widgetpreviews.db";
        final static String TABLE_NAME = "shortcut_and_widget_previews";
        final static String COLUMN_NAME = "name";
        final static String COLUMN_SIZE = "size";
        final static String COLUMN_PREVIEW_BITMAP = "preview_bitmap";
        Context mContext;

        public CacheDb(Context context) {
            // super(context, new File(context.getCacheDir(), DB_NAME).getPath(), null, DB_VERSION);
            super(context, DB_NAME, null, DB_VERSION);
            // Store the context for later use
            mContext = context;
        }

        @Override
        public void onCreate(SQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_NAME + " (" +
                    COLUMN_NAME + " TEXT NOT NULL, " +
                    COLUMN_SIZE + " TEXT NOT NULL, " +
                    COLUMN_PREVIEW_BITMAP + " BLOB NOT NULL, " +
                    "PRIMARY KEY (" + COLUMN_NAME + ", " + COLUMN_SIZE + ") " +
                    ");");
        }

        @Override
        public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
            if (oldVersion != newVersion) {
                // Delete all the records; they'll be repopulated as this is a cache
                db.execSQL("DELETE FROM " + TABLE_NAME);
            }
        }
    }

    private static final String WIDGET_PREFIX = "Widget:";
    private static final String SHORTCUT_PREFIX = "Shortcut:";

    private static String getObjectName(Object o) {
        // should cache the string builder
        StringBuilder sb = new StringBuilder();
        String output;
        if (o instanceof AppWidgetProviderInfo) {
            sb.append(WIDGET_PREFIX);
            sb.append(((AppWidgetProviderInfo) o).provider.flattenToString());
            output = sb.toString();
            sb.setLength(0);
        } else {
            sb.append(SHORTCUT_PREFIX);

            ResolveInfo info = (ResolveInfo) o;
            sb.append(new ComponentName(info.activityInfo.packageName,
                    info.activityInfo.name).flattenToString());
            output = sb.toString();
            sb.setLength(0);
        }
        return output;
    }

    private String getObjectPackage(Object o) {
        if (o instanceof AppWidgetProviderInfo) {
            return ((AppWidgetProviderInfo) o).provider.getPackageName();
        } else {
            ResolveInfo info = (ResolveInfo) o;
            return info.activityInfo.packageName;
        }
    }

    private void writeToDb(Object o, Bitmap preview, String size) {
        String name = getObjectName(o);
        SQLiteDatabase db = mDb.getWritableDatabase();
        ContentValues values = new ContentValues();

        values.put(CacheDb.COLUMN_NAME, name);
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        preview.compress(Bitmap.CompressFormat.PNG, 100, stream);
        values.put(CacheDb.COLUMN_PREVIEW_BITMAP, stream.toByteArray());
        values.put(CacheDb.COLUMN_SIZE, size);
        db.insert(CacheDb.TABLE_NAME, null, values);
    }

    /**
     * Deletes the cached previews of one package. It opens the database, so it runs off the main
     * thread: {@link #removePackageFromDb} does that for the launcher's own instance, and
     * {@link PackageChangedReceiver} calls it on a worker thread of its own when the process was
     * started for the broadcast alone and there is no launcher state to ask for the database.
     */
    static void deletePackageRows(android.database.sqlite.SQLiteOpenHelper cacheDb, String packageName) {
        SQLiteDatabase db = cacheDb.getWritableDatabase();
        db.delete(CacheDb.TABLE_NAME,
                CacheDb.COLUMN_NAME + " LIKE ? OR " +
                CacheDb.COLUMN_NAME + " LIKE ?", // SELECT query
                new String[] {
                    WIDGET_PREFIX + packageName + "/%",
                    SHORTCUT_PREFIX + packageName + "/%"} // args to SELECT query
                    );
    }

    public static void removePackageFromDb(final CacheDb cacheDb, final String packageName) {
        synchronized(sInvalidPackages) {
            sInvalidPackages.add(packageName);
        }
        new AsyncTask<Void, Void, Void>() {
            public Void doInBackground(Void[] args) {
                deletePackageRows(cacheDb, packageName);
                synchronized(sInvalidPackages) {
                    sInvalidPackages.remove(packageName);
                }
                return null;
            }

            @Override
            protected void onProgress(Void[] progress) {
                //
            }

            @Override
            protected void onBackgroundError(Exception e) {

            }
        }.executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR, (Void) null);
    }

    public static void removeItemFromDb(final CacheDb cacheDb, final String objectName) {
        new AsyncTask<Void, Void, Void>() {
            public Void doInBackground(Void[] args) {
                SQLiteDatabase db = cacheDb.getWritableDatabase();
                db.delete(CacheDb.TABLE_NAME,
                        CacheDb.COLUMN_NAME + " = ? ", // SELECT query
                        new String[] { objectName }); // args to SELECT query
                return null;
            }

            @Override
            protected void onProgress(Void[] progress) {
                //
            }

            @Override
            protected void onBackgroundError(Exception e) {

            }
        }.executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR, (Void) null);
    }

    private Bitmap readFromDb(String name, String size, Bitmap b) {
        if (mCachedSelectQuery == null) {
            mCachedSelectQuery = CacheDb.COLUMN_NAME + " = ? AND " +
                    CacheDb.COLUMN_SIZE + " = ?";
        }
        SQLiteDatabase db = mDb.getReadableDatabase();
        Cursor result = db.query(CacheDb.TABLE_NAME,
                new String[] { CacheDb.COLUMN_PREVIEW_BITMAP }, // cols to return
                mCachedSelectQuery, // select query
                new String[] { name, size }, // args to select query
                null,
                null,
                null,
                null);
        if (result.getCount() > 0) {
            result.moveToFirst();
            byte[] blob = result.getBlob(0);
            result.close();
            final BitmapFactory.Options opts = mCachedBitmapFactoryOptions.get();
            opts.inBitmap = b;
            opts.inSampleSize = 1;
            try {
                return BitmapFactory.decodeByteArray(blob, 0, blob.length, opts);
            } catch (IllegalArgumentException e) {
                removeItemFromDb(mDb, name);
                return null;
            }
        } else {
            result.close();
            return null;
        }
    }

    /** The home screen's app icon in pixels, as a shortcut's preview draws it. */
    int appIconSize() {
        return mAppIconSize;
    }

    public Bitmap generatePreview(Object info, Bitmap preview) {
        int[] size = previewSize();
        return generatePreview(info, preview, size[0], size[1]);
    }

    /** A preview drawn into a bitmap of exactly this size (PreviewCachePolicy.fits). */
    private Bitmap generatePreview(Object info, Bitmap preview, int width, int height) {
        if (preview != null && !PreviewCachePolicy.fits(preview.getWidth(), preview.getHeight(), width, height)) {
            throw new RuntimeException("Improperly sized bitmap passed as argument");
        }
        if (info instanceof AppWidgetProviderInfo) {
            return generateWidgetPreview((AppWidgetProviderInfo) info, preview, width, height);
        } else {
            return generateShortcutPreview((ResolveInfo) info, width, height, preview);
        }
    }

    public Bitmap generateWidgetPreview(AppWidgetProviderInfo info, Bitmap preview) {
        int[] size = previewSize();
        return generateWidgetPreview(info, preview, size[0], size[1]);
    }

    private Bitmap generateWidgetPreview(AppWidgetProviderInfo info, Bitmap preview, int width, int height) {
        int[] cellSpans = Launcher.getSpanForWidget(mContext, info);
        int maxWidth = maxWidthForWidgetPreview(cellSpans[0], width);
        int maxHeight = maxHeightForWidgetPreview(cellSpans[1], height);
        return generateWidgetPreview(info.provider, info.previewImage, info.icon,
                cellSpans[0], cellSpans[1], maxWidth, maxHeight, preview, null);
    }

    public int maxWidthForWidgetPreview(int spanX) {
        return maxWidthForWidgetPreview(spanX, previewSize()[0]);
    }

    private int maxWidthForWidgetPreview(int spanX, int width) {
        return Math.min(width, mWidgetSpacingLayout.estimateCellWidth(spanX));
    }

    public int maxHeightForWidgetPreview(int spanY) {
        return maxHeightForWidgetPreview(spanY, previewSize()[1]);
    }

    private int maxHeightForWidgetPreview(int spanY, int height) {
        return Math.min(height, mWidgetSpacingLayout.estimateCellHeight(spanY));
    }

    /** The upscale used to make the previews in the widget tray look bigger. */
    private float trayUpscaleFactor() {
        // 1.5 on the FYT unit it was tuned on, and the same share of it elsewhere.
        return Math.max(0.1f, widgetScaleFactor * (1.5f / 1.75f));
    }

    /**
     * How big the drawn preview really is inside the tray bitmap, i.e. what the user sees
     * before starting the drag. The tray bitmap itself is much bigger than the content
     * (the preview is centred in it), so the bitmap size is not a usable reference.
     */
    public int[] previewSizeInTray(int spanX, int spanY) {
        int width = mPreviewBitmapWidth;
        int height = mPreviewBitmapHeight;
        if (mWidgetSpacingLayout != null) {
            int cellWidth = maxWidthForWidgetPreview(spanX);
            int cellHeight = maxHeightForWidgetPreview(spanY);
            if (cellWidth > 0) width = cellWidth;
            if (cellHeight > 0) height = cellHeight;
        }
        float factor = trayUpscaleFactor();
        width = (int) (width * factor);
        height = (int) (height * factor);
        if (mPreviewBitmapWidth > 0) width = Math.min(width, mPreviewBitmapWidth);
        if (mPreviewBitmapHeight > 0) height = Math.min(height, mPreviewBitmapHeight);
        return new int[] { Math.max(1, width), Math.max(1, height) };
    }

    /**
     * How wide the preview really is inside the (fixed size) tray bitmap, i.e. what the
     * user sees before starting the drag. Takes the tray upscale and the clipping to the
     * tray bitmap into account.
     */
    public int previewWidthInTray(int preScaledWidth, int spanX) {
        int width = Math.min(preScaledWidth, maxWidthForWidgetPreview(spanX));
        width = (int) (width * trayUpscaleFactor());
        if (mPreviewBitmapWidth > 0) {
            width = Math.min(width, mPreviewBitmapWidth);
        }
        return Math.max(1, width);
    }

    /** Multiplies a dimension by a factor without overflowing or dropping below 1. */
    private static int scaleDimension(int value, float factor) {
        if (value == Integer.MAX_VALUE) {
            return value;   // "no limit" stays "no limit"
        }
        long scaled = (long) (value * (double) factor);
        return (int) Math.max(1L, Math.min(scaled, (long) Integer.MAX_VALUE));
    }

    public Bitmap generateWidgetPreview(ComponentName provider, int previewImage,
            int iconId, int cellHSpan, int cellVSpan, int maxPreviewWidth, int maxPreviewHeight,
            Bitmap preview, int[] preScaledWidthOut) {
        // Previews in the widget tray keep the enlarged look by default.
        return generateWidgetPreview(provider, previewImage, iconId, cellHSpan, cellVSpan,
                maxPreviewWidth, maxPreviewHeight, preview, preScaledWidthOut, true);
    }

    /**
     * @param upscalePreview whether the tray upscale (widgetScaleFactor) should be applied.
     *        Pass false for the drag image - it has to match the space the widget will
     *        really occupy on the workspace.
     */
    public Bitmap generateWidgetPreview(ComponentName provider, int previewImage,
            int iconId, int cellHSpan, int cellVSpan, int maxPreviewWidth, int maxPreviewHeight,
            Bitmap preview, int[] preScaledWidthOut, boolean upscalePreview) {
        // Load the preview image if possible
        String packageName = provider.getPackageName();
        // A non-positive limit means "no limit". Only negative values used to be
        // handled here, so a 0 coming from the caller (e.g. an unmeasured workspace)
        // produced scale == 0 and, a few lines below, a 0x0 bitmap.
        if (maxPreviewWidth <= 0) maxPreviewWidth = Integer.MAX_VALUE;
        if (maxPreviewHeight <= 0) maxPreviewHeight = Integer.MAX_VALUE;

        Drawable drawable = null;
        if (previewImage != 0) {
            drawable = mPackageManager.getDrawable(packageName, previewImage, null);
            if (drawable == null) {
                Log.w(TAG, "Can't load widget preview drawable 0x" +
                        Integer.toHexString(previewImage) + " for provider: " + provider);
            }
        }

        // Some drawables (ColorDrawable, StateListDrawable without a fixed size, ...)
        // report an intrinsic size of -1. Such a preview is unusable here and used to
        // propagate negative dimensions all the way to Bitmap.createBitmap(), so fall
        // back to the generated preview instead.
        if (drawable != null
                && (drawable.getIntrinsicWidth() <= 0 || drawable.getIntrinsicHeight() <= 0)) {
            Log.w(TAG, "Widget preview drawable has no intrinsic size for provider: "
                    + provider + " - using the default preview instead");
            drawable = null;
        }

        int previewWidth;
        int previewHeight;
        Bitmap defaultPreview = null;
        boolean widgetPreviewExists = (drawable != null);

        if (widgetPreviewExists) {
            previewWidth = drawable.getIntrinsicWidth();
            previewHeight = drawable.getIntrinsicHeight();
        } else {
            // Generate a preview image if we couldn't load one
            if (cellHSpan < 1) cellHSpan = 1;
            if (cellVSpan < 1) cellVSpan = 1;

            BitmapDrawable previewDrawable = (BitmapDrawable) ContextCompat.getDrawable(
                    mContext, R.drawable.widget_tile);
            // The tile may be missing or report no intrinsic size - never let that
            // reach Bitmap.createBitmap() as a 0 or negative dimension.
            final int previewDrawableWidth =
                    (previewDrawable != null && previewDrawable.getIntrinsicWidth() > 0)
                            ? previewDrawable.getIntrinsicWidth() : Math.max(1, mAppIconSize);
            final int previewDrawableHeight =
                    (previewDrawable != null && previewDrawable.getIntrinsicHeight() > 0)
                            ? previewDrawable.getIntrinsicHeight() : Math.max(1, mAppIconSize);
            previewWidth = previewDrawableWidth * cellHSpan;
            previewHeight = previewDrawableHeight * cellVSpan;

            defaultPreview = Bitmap.createBitmap(previewWidth, previewHeight,
                    Config.ARGB_8888);
            final Canvas c = mCachedAppWidgetPreviewCanvas.get();
            c.setBitmap(defaultPreview);
            if (previewDrawable != null) {
                previewDrawable.setBounds(0, 0, previewWidth, previewHeight);
                previewDrawable.setTileModeXY(Shader.TileMode.REPEAT,
                        Shader.TileMode.REPEAT);
                previewDrawable.draw(c);
            }
            c.setBitmap(null);

            // Draw the icon in the top left corner
            int minOffset = (int) (mAppIconSize * sWidgetPreviewIconPaddingPercentage);
            int smallestSide = Math.min(previewWidth, previewHeight);
            float iconScale = Math.min((float) smallestSide
                    / (mAppIconSize + 2 * minOffset), 1f);

            try {
                Drawable icon = null;
                int hoffset =
                        (int) ((previewDrawableWidth - mAppIconSize * iconScale) / 2);
                int yoffset =
                        (int) ((previewDrawableHeight - mAppIconSize * iconScale) / 2);
                if (iconId > 0)
                    icon = mIconCache.getFullResIcon(packageName, iconId);
                if (icon != null) {
                    renderDrawableToBitmap(icon, defaultPreview, hoffset,
                            yoffset, (int) (mAppIconSize * iconScale),
                            (int) (mAppIconSize * iconScale));
                }
            } catch (Resources.NotFoundException e) {
                Log.w(TAG, "Icon not found", e);
            }
        }

        // Store original dimensions for preScaledWidthOut and debug
        int originalWidth = previewWidth;
        int originalHeight = previewHeight;
        
        if (preScaledWidthOut != null) {
            preScaledWidthOut[0] = previewWidth;
        }

        // The enlarged previews are a customisation of this launcher: in the tray the
        // preview is deliberately drawn bigger than the cell it lives in, so the limits
        // are grown by the same factor. That must NOT happen for the drag image - there
        // the limit is the widget's real footprint on the workspace, and upscaling it
        // made the dragged bitmap ~50% too big.
        final float upscaleFactor = upscalePreview ? trayUpscaleFactor() : 1f;
        if (upscaleFactor != 1f) {
            maxPreviewWidth = scaleDimension(maxPreviewWidth, upscaleFactor);
            maxPreviewHeight = scaleDimension(maxPreviewHeight, upscaleFactor);
            previewWidth = scaleDimension(previewWidth, upscaleFactor);
            previewHeight = scaleDimension(previewHeight, upscaleFactor);
        }

        // Scale down to fit within max dimensions if necessary
        float scale = 1f;
        if (previewWidth > maxPreviewWidth) {
            scale = Math.min(scale, maxPreviewWidth / (float) previewWidth);
        }
        if (previewHeight > maxPreviewHeight) {
            scale = Math.min(scale, maxPreviewHeight / (float) previewHeight);
        }

        if (scale != 1f) {
            previewWidth = (int) (scale * previewWidth);
            previewHeight = (int) (scale * previewHeight);
        }

        // Truncation of the float scale (and extreme aspect ratios) can turn a
        // dimension into 0. Bitmap.createBitmap() requires both to be > 0 - this is
        // the line that used to throw IllegalArgumentException.
        previewWidth = Math.max(1, previewWidth);
        previewHeight = Math.max(1, previewHeight);

        Log.d("WidgetDragDbg", "generateWidgetPreview " + provider
                + " upscale=" + upscalePreview
                + " src=" + originalWidth + "x" + originalHeight
                + " limit=" + (maxPreviewWidth == Integer.MAX_VALUE ? "none" : maxPreviewWidth)
                + "x" + (maxPreviewHeight == Integer.MAX_VALUE ? "none" : maxPreviewHeight)
                + " result=" + previewWidth + "x" + previewHeight
                + " passedInBitmap=" + (preview == null ? "null"
                        : preview.getWidth() + "x" + preview.getHeight())
                + " trayBitmap=" + mPreviewBitmapWidth + "x" + mPreviewBitmapHeight);

        // If a bitmap is passed in, we use it; otherwise, we create a bitmap of the right size
        if (preview == null) {
            preview = Bitmap.createBitmap(previewWidth, previewHeight, Config.ARGB_8888);
        }

        // Draw the scaled preview into the final bitmap
        int x = (preview.getWidth() - previewWidth) / 2;
        
        if (widgetPreviewExists) {
            renderDrawableToBitmap(drawable, preview, x, 0, previewWidth,
                    previewHeight);
        } else if (defaultPreview != null) {
            // Scale the defaultPreview to match the upscaled dimensions
            Bitmap scaledDefaultPreview = Bitmap.createScaledBitmap(defaultPreview, 
                    previewWidth, previewHeight, true);
            
            final Canvas c = mCachedAppWidgetPreviewCanvas.get();
            final Rect src = mCachedAppWidgetPreviewSrcRect.get();
            final Rect dest = mCachedAppWidgetPreviewDestRect.get();
            c.setBitmap(preview);
            src.set(0, 0, scaledDefaultPreview.getWidth(), scaledDefaultPreview.getHeight());
            dest.set(x, 0, x + previewWidth, previewHeight);

            Paint p = mCachedAppWidgetPreviewPaint.get();
            if (p == null) {
                p = new Paint();
                p.setFilterBitmap(true);
                mCachedAppWidgetPreviewPaint.set(p);
            }
            c.drawBitmap(scaledDefaultPreview, src, dest, p);
            c.setBitmap(null);
            
            // Clean up the scaled bitmap if it's different from the original
            if (scaledDefaultPreview != defaultPreview) {
                scaledDefaultPreview.recycle();
            }
        }
        return preview;
    }

    private Bitmap generateShortcutPreview(
            ResolveInfo info, int maxWidth, int maxHeight, Bitmap preview) {
        Bitmap tempBitmap = mCachedShortcutPreviewBitmap.get();
        final Canvas c = mCachedShortcutPreviewCanvas.get();
        if (tempBitmap == null ||
                tempBitmap.getWidth() != maxWidth ||
                tempBitmap.getHeight() != maxHeight) {
            tempBitmap = Bitmap.createBitmap(maxWidth, maxHeight, Config.ARGB_8888);
            mCachedShortcutPreviewBitmap.set(tempBitmap);
        } else {
            c.setBitmap(tempBitmap);
            c.drawColor(0, PorterDuff.Mode.CLEAR);
            c.setBitmap(null);
        }
        // Render the icon
        Drawable icon = mIconCache.getFullResIcon(info);

        int paddingTop = mContext.
                getResources().getDimensionPixelOffset(R.dimen.shortcut_preview_padding_top);
        int paddingLeft = mContext.
                getResources().getDimensionPixelOffset(R.dimen.shortcut_preview_padding_left);
        int paddingRight = mContext.
                getResources().getDimensionPixelOffset(R.dimen.shortcut_preview_padding_right);

        int scaledIconWidth = (maxWidth - paddingLeft - paddingRight);

        renderDrawableToBitmap(
                icon, tempBitmap, paddingLeft, paddingTop, scaledIconWidth, scaledIconWidth);

        if (preview != null &&
                (preview.getWidth() != maxWidth || preview.getHeight() != maxHeight)) {
            throw new RuntimeException("Improperly sized bitmap passed as argument");
        } else if (preview == null) {
            preview = Bitmap.createBitmap(maxWidth, maxHeight, Config.ARGB_8888);
        }

        c.setBitmap(preview);
        // Draw a desaturated/scaled version of the icon in the background as a watermark
        Paint p = mCachedShortcutPreviewPaint.get();
        if (p == null) {
            p = new Paint();
            ColorMatrix colorMatrix = new ColorMatrix();
            colorMatrix.setSaturation(0);
            p.setColorFilter(new ColorMatrixColorFilter(colorMatrix));
            p.setAlpha((int) (255 * 0.06f));
            mCachedShortcutPreviewPaint.set(p);
        }
        c.drawBitmap(tempBitmap, 0, 0, p);
        c.setBitmap(null);

        renderDrawableToBitmap(icon, preview, 0, 0, mAppIconSize, mAppIconSize);

        return preview;
    }


    public static void renderDrawableToBitmap(
            Drawable d, Bitmap bitmap, int x, int y, int w, int h) {
        renderDrawableToBitmap(d, bitmap, x, y, w, h, 1f);
    }

    private static void renderDrawableToBitmap(
            Drawable d, Bitmap bitmap, int x, int y, int w, int h,
            float scale) {
        if (bitmap != null) {
            Canvas c = new Canvas(bitmap);
            c.scale(scale, scale);
            Rect oldBounds = d.copyBounds();
            d.setBounds(x, y, x + w, y + h);
            d.draw(c);
            d.setBounds(oldBounds); // Restore the bounds
            c.setBitmap(null);
        }
    }

}

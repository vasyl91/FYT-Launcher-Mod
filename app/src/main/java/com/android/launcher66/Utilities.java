/*
 * Copyright (C) 2008 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.launcher66;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PaintFlagsDrawFilter;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.PaintDrawable;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.Pair;
import android.view.View;
import android.widget.Toast;

import com.fyt.skin.SkinUtils;
import com.syu.util.Utils;

import java.util.ArrayList;

/**
 * Various utilities shared amongst the Launcher's classes.
 */
public final class Utilities {
    private static final String TAG = "Launcher.Utilities";

    private static int sIconWidth = -1;
    private static int sIconHeight = -1;
    public static int sIconTextureWidth = -1;
    public static int sIconTextureHeight = -1;
    private static int sIconSize = -1;

    private static final Paint sBlurPaint = new Paint();
    private static final Paint sGlowColorPressedPaint = new Paint();
    private static final Paint sGlowColorFocusedPaint = new Paint();
    private static final Paint sDisabledPaint = new Paint();
    private static final Rect sOldBounds = new Rect();
    private static final Canvas sCanvas = new Canvas();

    static {
        sCanvas.setDrawFilter(new PaintFlagsDrawFilter(Paint.DITHER_FLAG,
                Paint.FILTER_BITMAP_FLAG));
    }
    static int sColors[] = { 0xffff0000, 0xff00ff00, 0xff0000ff };
    static int sColorIndex = 0;

    /**
     * Returns a FastBitmapDrawable with the icon, accurately sized.
     */
    static Drawable createIconDrawable(Bitmap icon) {
        FastBitmapDrawable d = new FastBitmapDrawable(icon);
        d.setFilterBitmap(true);
        resizeIconDrawable(d);
        return d;
    }

    /**
     * Resizes an icon drawable to the correct icon size.
     */
    static void resizeIconDrawable(Drawable icon) {
        icon.setBounds(0, 0, IconTextureSize.or(sIconTextureWidth, icon.getIntrinsicWidth()),
                IconTextureSize.or(sIconTextureHeight, icon.getIntrinsicHeight()));
    }

    static void resizeHotseatIconDrawable(Drawable icon) {
        icon.setBounds(0, 0, icon.getIntrinsicWidth(), icon.getIntrinsicWidth());
    }

    /**
     * Returns a bitmap suitable for the all apps view. Used to convert pre-ICS
     * icon bitmaps that are stored in the database (which were 74x74 pixels at hdpi size)
     * to the proper size (48dp)
     */
    static Bitmap createIconBitmap(Bitmap icon, Context context) {
        int textureWidth = sIconTextureWidth;
        int textureHeight = sIconTextureHeight;
        int sourceWidth = icon.getWidth();
        int sourceHeight = icon.getHeight();
        if (sourceWidth > textureWidth && sourceHeight > textureHeight) {
            // Icon is bigger than it should be; clip it (solves the GB->ICS migration case)
            return Bitmap.createBitmap(icon,
                    (sourceWidth - textureWidth) / 2,
                    (sourceHeight - textureHeight) / 2,
                    textureWidth, textureHeight);
        } else if (sourceWidth == textureWidth && sourceHeight == textureHeight) {
            // Icon is the right size, no need to change it
            return icon;
        } else {
            // Icon is too small, render to a larger bitmap
            final Resources resources = context.getResources();
            return createIconBitmap(new BitmapDrawable(resources, icon), context);
        }
    }

    public static Bitmap createIconBitmap_enlarge(Drawable icon) {
        synchronized (sCanvas) {
            if (sIconWidth == -1) {
                initStatics(Utils.getCtx());
            }
            int width = sIconWidth;
            int height = sIconHeight;
            if (width <= 0 || height <= 0) {
                return null; 
            }
            if (icon instanceof PaintDrawable) {
                PaintDrawable painter = (PaintDrawable) icon;
                painter.setIntrinsicWidth(width);
                painter.setIntrinsicHeight(height);
            } else if (icon instanceof BitmapDrawable) {
                BitmapDrawable bitmapDrawable = (BitmapDrawable) icon;
                if (bitmapDrawable.getBitmap().getDensity() == 0) {
                    bitmapDrawable.setTargetDensity(Utils.getCtx().getResources().getDisplayMetrics());
                }
            }
            int sourceWidth = icon.getIntrinsicWidth();
            icon.getIntrinsicHeight();
            if (sourceWidth > 0) {
            }
            int textureWidth = sIconTextureWidth;
            int textureHeight = sIconTextureHeight;
            final Bitmap bitmap = Bitmap.createBitmap(textureWidth, textureHeight, Bitmap.Config.ARGB_8888);
            Canvas canvas = sCanvas;
            canvas.setBitmap(bitmap);
            int left = (textureWidth - width) / 2;
            int top = (textureHeight - height) / 2;
            Drawable micon = SkinUtils.getDrawable(R.drawable.icon_bg);
            micon.getIntrinsicWidth();
            micon.getIntrinsicHeight();
            micon.draw(canvas);
            micon.setBounds(sOldBounds);
            sOldBounds.set(icon.getBounds());
            icon.setBounds(left + 0, top + 0, left + width, top + height);
            icon.draw(canvas);
            icon.setBounds(sOldBounds);

            return bitmap;
        }
    }

    static int minifyIconSize() {
        return sIconSize;
    }

    record IconOffsets(int gap, int top, int left) {
        static IconOffsets read(Resources res) {
            return new IconOffsets(res.getInteger(R.integer.utility_minfiy_gap),
                    res.getInteger(R.integer.utility_minfiy_top_offest),
                    res.getInteger(R.integer.utility_minfiy_left_offest));
        }
    }

    // The grid is not initialized at unlock. Only consume a speculative square
    // when the real grid and minification produce exactly these destination bounds.
    static boolean usesFullSquare(int edge) {
        return sIconSize > 0 && sIconWidth == edge && sIconHeight == edge
                && sIconTextureWidth == edge && sIconTextureHeight == edge
                && minifiedEdge(edge, sIconSize) == edge;
    }

    private static int minifiedEdge(int dimension, int size) {
        // Preserve the launcher's integer scale, including non-divisible sizes.
        double scale = dimension / size;
        return (int) (dimension / scale);
    }

    /** Decode worker only. No shared canvas, skin lookup or changes to grid statics. */
    static Canvas iconCanvas() {
        Canvas canvas = new Canvas();
        canvas.setDrawFilter(new PaintFlagsDrawFilter(Paint.DITHER_FLAG, Paint.FILTER_BITMAP_FLAG));
        return canvas;
    }

    static Bitmap prepareSquareIcon(Canvas canvas, Resources resources, Bitmap source, IconOffsets offsets) {
        return prepareSquareIcon(canvas, resources, source, offsets, null);
    }

    static Bitmap prepareSquareIcon(Canvas canvas, Resources resources, Bitmap source, IconOffsets offsets,
                                    IconLookupTimes trace) {
        int edge = source.getWidth();
        long start = trace == null ? 0 : System.nanoTime();
        Bitmap output = Bitmap.createBitmap(edge, edge, Bitmap.Config.ARGB_8888);
        if (trace != null) {
            long now = System.nanoTime();
            trace.allocate += now - start;
            trace.localDraws++;
            start = now;
        }
        canvas.setBitmap(output);
        try {
            drawMinified(canvas, new BitmapDrawable(resources, source), 0, -2, edge, edge, offsets);
        } finally {
            canvas.setBitmap(null);
            if (trace != null) trace.scaleDraw += System.nanoTime() - start;
        }
        return output;
    }

    private static void drawMinified(Canvas canvas, Drawable icon, int left, int top,
                                     int width, int height, IconOffsets offsets) {
        int gap;
        if (offsets != null) {
            gap = offsets.gap();
            left -= offsets.left();
            top -= offsets.top();
        } else {
            Resources res = LauncherApplication.sApp.getResources();
            gap = res.getInteger(R.integer.utility_minfiy_gap);
            left -= res.getInteger(R.integer.utility_minfiy_left_offest);
            top -= res.getInteger(R.integer.utility_minfiy_top_offest);
        }
        icon.setBounds(left + gap, top + gap, left + width - gap, top + height - gap);
        icon.draw(canvas);
    }

    public static Bitmap createIconBitmap_minify(Drawable icon) {
        return createIconBitmap_minify(icon, null);
    }

    static Bitmap createIconBitmap_minify(Drawable icon, IconOffsets offsets) {
        return createIconBitmap_minify(icon, offsets, null);
    }

    static Bitmap createIconBitmap_minify(Drawable icon, IconOffsets offsets, IconLookupTimes trace) {
        long start = trace == null ? 0 : System.nanoTime();
        synchronized (sCanvas) {
            if (trace != null) trace.canvasWait += System.nanoTime() - start;
            if (sIconWidth == -1) {
                initStatics(Utils.getCtx());
            }
            int width = sIconWidth;
            int height = sIconHeight;
            if (icon instanceof PaintDrawable) {
                PaintDrawable painter = (PaintDrawable) icon;
                painter.setIntrinsicWidth(width);
                painter.setIntrinsicHeight(height);
            } else if (icon instanceof BitmapDrawable) {
                BitmapDrawable bitmapDrawable = (BitmapDrawable) icon;
                if (bitmapDrawable.getBitmap().getDensity() == 0) {
                    // A decoded PNG can have no density before a skin supplies resources.
                    // Keep the BitmapDrawable's context density in that case.
                    Resources skin = SkinUtils.getResources();
                    if (skin != null) bitmapDrawable.setTargetDensity(skin.getDisplayMetrics());
                }
            }
            int sourceWidth = icon.getIntrinsicWidth();
            int sourceHeight = icon.getIntrinsicHeight();
            if (sourceWidth > 0 && sourceHeight > 0) {
                float ratio = sourceWidth / sourceHeight;
                if (sourceWidth > sourceHeight) {
                    height = (int) (width / ratio);
                } else if (sourceHeight > sourceWidth) {
                    width = (int) (height * ratio);
                }
            }
            int textureWidth = sIconTextureWidth;
            int textureHeight = sIconTextureHeight;
            if (trace != null) start = System.nanoTime();
            final Bitmap bitmap = Bitmap.createBitmap(textureWidth, textureHeight, Bitmap.Config.ARGB_8888);
            if (trace != null) {
                long now = System.nanoTime();
                trace.allocate += now - start;
                start = now;
            }
            Canvas canvas = sCanvas;
            canvas.setBitmap(bitmap);
            int width2 = minifiedEdge(width, sIconSize);
            int height2 = minifiedEdge(height, sIconSize);
            int left = (textureWidth - width2) / 2;
            int top = ((textureHeight - height2) / 2) - 2;
            // Every bundled icon_bg is fully transparent. Only a skin can supply a plate.
            if (!SkinUtils.getSkinResources().isDefaultRes()) {
                Drawable plate = SkinUtils.getDrawable(R.drawable.icon_bg);
                int w = plate.getIntrinsicWidth();
                int h = plate.getIntrinsicHeight();
                int x = (textureWidth - w) / 2;
                int y = (textureHeight - h) / 2;
                plate.setBounds(x, y, x + w, y + h);
                plate.draw(canvas);
            }
            sOldBounds.set(icon.getBounds());
            drawMinified(canvas, icon, left, top, width2, height2, offsets);
            icon.setBounds(sOldBounds);
            if (trace != null) trace.scaleDraw += System.nanoTime() - start;

            return bitmap;
        }
    }

    /**
     * Returns a bitmap suitable for the all apps view.
     */
    static Bitmap createIconBitmap(Drawable icon, Context context) {
        synchronized (sCanvas) { // we share the statics :-(
            if (sIconWidth == -1) {
                initStatics(context);
            }

            int width = sIconWidth;
            int height = sIconHeight;

            if (icon instanceof PaintDrawable) {
                PaintDrawable painter = (PaintDrawable) icon;
                painter.setIntrinsicWidth(width);
                painter.setIntrinsicHeight(height);
            } else if (icon instanceof BitmapDrawable) {
                // Ensure the bitmap has a density.
                BitmapDrawable bitmapDrawable = (BitmapDrawable) icon;
                Bitmap bitmap = bitmapDrawable.getBitmap();
                if (bitmap.getDensity() == Bitmap.DENSITY_NONE) {
                    bitmapDrawable.setTargetDensity(context.getResources().getDisplayMetrics());
                }
            }
            int sourceWidth = icon.getIntrinsicWidth();
            int sourceHeight = icon.getIntrinsicHeight();
            if (sourceWidth > 0 && sourceHeight > 0) {
                // Scale the icon proportionally to the icon dimensions
                final float ratio = (float) sourceWidth / sourceHeight;
                if (sourceWidth > sourceHeight) {
                    height = (int) (width / ratio);
                } else if (sourceHeight > sourceWidth) {
                    width = (int) (height * ratio);
                }
            }

            // no intrinsic size --> use default size
            int textureWidth = sIconTextureWidth;
            int textureHeight = sIconTextureHeight;

            final Bitmap bitmap = Bitmap.createBitmap(textureWidth, textureHeight,
                    Bitmap.Config.ARGB_8888);
            final Canvas canvas = sCanvas;
            canvas.setBitmap(bitmap);

            final int left = (textureWidth-width) / 2;
            final int top = (textureHeight-height) / 2;

            @SuppressWarnings("all") // suppress dead code warning
            final boolean debug = false;
            if (debug) {
                // draw a big box for the icon for debugging
                canvas.drawColor(sColors[sColorIndex]);
                if (++sColorIndex >= sColors.length) sColorIndex = 0;
                Paint debugPaint = new Paint();
                debugPaint.setColor(0xffcccc00);
                canvas.drawRect(left, top, left+width, top+height, debugPaint);
            }

            sOldBounds.set(icon.getBounds());
            icon.setBounds(left, top, left+width, top+height);
            icon.draw(canvas);
            icon.setBounds(sOldBounds);
            canvas.setBitmap(null);

            return bitmap;
        }
    }

    /**
     * Returns a Bitmap representing the thumbnail of the specified Bitmap.
     *
     * @param bitmap The bitmap to get a thumbnail of.
     * @param context The application's context.
     *
     * @return A thumbnail for the specified bitmap or the bitmap itself if the
     *         thumbnail could not be created.
     */
    static Bitmap resampleIconBitmap(Bitmap bitmap, Context context) {
        synchronized (sCanvas) { // we share the statics :-(
            if (sIconWidth == -1) {
                initStatics(context);
            }

            if (bitmap.getWidth() == sIconWidth && bitmap.getHeight() == sIconHeight) {
                return bitmap;
            } else {
                final Resources resources = context.getResources();
                return createIconBitmap(new BitmapDrawable(resources, bitmap), context);
            }
        }
    }

    /**
     * Given a coordinate relative to the descendant, find the coordinate in a parent view's
     * coordinates.
     *
     * @param descendant The descendant to which the passed coordinate is relative.
     * @param root The root view to make the coordinates relative to.
     * @param coord The coordinate that we want mapped.
     * @param includeRootScroll Whether or not to account for the scroll of the descendant:
     *          sometimes this is relevant as in a child's coordinates within the descendant.
     * @return The factor by which this descendant is scaled relative to this DragLayer. Caution
     *         this scale factor is assumed to be equal in X and Y, and so if at any point this
     *         assumption fails, we will need to return a pair of scale factors.
     */
    public static float getDescendantCoordRelativeToParent(View descendant, View root,
                                                           int[] coord, boolean includeRootScroll) {
        ArrayList<View> ancestorChain = new ArrayList<View>();

        float[] pt = {coord[0], coord[1]};

        View v = descendant;
        while(v != root && v != null) {
            ancestorChain.add(v);
            v = (View) v.getParent();
        }
        ancestorChain.add(root);

        float scale = 1.0f;
        int count = ancestorChain.size();
        for (int i = 0; i < count; i++) {
            View v0 = ancestorChain.get(i);
            // For TextViews, scroll has a meaning which relates to the text position
            // which is very strange... ignore the scroll.
            if (v0 != descendant || includeRootScroll) {
                pt[0] -= v0.getScrollX();
                pt[1] -= v0.getScrollY();
            }

            v0.getMatrix().mapPoints(pt);
            pt[0] += v0.getLeft();
            pt[1] += v0.getTop();
            scale *= v0.getScaleX();
        }

        coord[0] = (int) Math.round(pt[0]);
        coord[1] = (int) Math.round(pt[1]);
        return scale;
    }

    /**
     * Inverse of {@link #getDescendantCoordRelativeToSelf(View, int[])}.
     */
    public static float mapCoordInSelfToDescendent(View descendant, View root,
                                                   int[] coord) {
        ArrayList<View> ancestorChain = new ArrayList<View>();

        float[] pt = {coord[0], coord[1]};

        View v = descendant;
        while(v != root) {
            ancestorChain.add(v);
            v = (View) v.getParent();
        }
        ancestorChain.add(root);

        float scale = 1.0f;
        Matrix inverse = new Matrix();
        int count = ancestorChain.size();
        for (int i = count - 1; i >= 0; i--) {
            View ancestor = ancestorChain.get(i);
            View next = i > 0 ? ancestorChain.get(i-1) : null;

            pt[0] += ancestor.getScrollX();
            pt[1] += ancestor.getScrollY();

            if (next != null) {
                pt[0] -= next.getLeft();
                pt[1] -= next.getTop();
                next.getMatrix().invert(inverse);
                inverse.mapPoints(pt);
                scale *= next.getScaleX();
            }
        }

        coord[0] = (int) Math.round(pt[0]);
        coord[1] = (int) Math.round(pt[1]);
        return scale;
    }

    private static void initStatics(Context context) {
        final Resources resources = context.getResources();
        final DisplayMetrics metrics = resources.getDisplayMetrics();
        final float density = metrics.density;

        sIconSize = Launcher.icon_size;
        // Launcher.app_icon_size is set by the launcher activity: 0 in a process started for a broadcast.
        int appIconSize = IconTextureSize.or(Launcher.app_icon_size,
                IconTextureSize.fallbackPx(metrics.widthPixels, metrics.heightPixels));
        sIconWidth = sIconHeight = appIconSize;
        sIconTextureWidth = sIconTextureHeight = sIconWidth;

        sBlurPaint.setMaskFilter(new BlurMaskFilter(5 * density, BlurMaskFilter.Blur.NORMAL));
        sGlowColorPressedPaint.setColor(Color.parseColor("#003D00"));
        sGlowColorFocusedPaint.setColor(Color.parseColor("#007200"));

        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(0.2f);
        sDisabledPaint.setColorFilter(new ColorMatrixColorFilter(cm));
        sDisabledPaint.setAlpha(0x88);
    }

    public static void setIconSize(int widthPx) {
        if (widthPx <= 0) {
            return; // the activity has not calculated its size yet: keep the last good one
        }
        sIconWidth = sIconHeight = widthPx;
        sIconTextureWidth = sIconTextureHeight = widthPx;
    }

    public static void scaleRect(Rect r, float scale) {
        if (scale != 1.0f) {
            r.left = (int) (r.left * scale + 0.5f);
            r.top = (int) (r.top * scale + 0.5f);
            r.right = (int) (r.right * scale + 0.5f);
            r.bottom = (int) (r.bottom * scale + 0.5f);
        }
    }

    public static void scaleRectAboutCenter(Rect r, float scale) {
        int cx = r.centerX();
        int cy = r.centerY();
        r.offset(-cx, -cy);
        Utilities.scaleRect(r, scale);
        r.offset(cx, cy);
    }

    public static void startActivityForResultSafely(
            Activity activity, Intent intent, int requestCode) {
        try {
            activity.startActivityForResult(intent, requestCode);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(activity, R.string.activity_not_found, Toast.LENGTH_SHORT).show();
        } catch (SecurityException e) {
            Toast.makeText(activity, R.string.activity_not_found, Toast.LENGTH_SHORT).show();
            Log.e(TAG, "Launcher does not have the permission to launch " + intent +
                    ". Make sure to create a MAIN intent-filter for the corresponding activity " +
                    "or use the exported attribute for this activity.", e);
        }
    }
    
    /**
     * Judge file type base on file extension name.
     *
     * @param filePath
     * @return true if file name end with .jpeg/.jpg/.png, otherwise return false.
     */
    public static boolean isJpegOrPngFile(String filePath) {
        if(filePath != null && !filePath.isEmpty()) {
            // get file extension
            int dotPos = filePath.lastIndexOf('.');
            if (dotPos != -1 && dotPos != (filePath.length() - 1)) {
                String ext = filePath.substring(dotPos + 1).toUpperCase();
                if (ext.equals("JPG")
                        || ext.equals("JPEG")
                        || ext.equals("PNG")) {
                    return true;
                }
            }
        }
        return false;
    }    

    /*
     * Finds a system apk which had a broadcast receiver listening to a particular action.
     * @param action intent action used to find the apk
     * @return a pair of apk package name and the resources.
     */
    static Pair<String, Resources> findSystemApk(String action, PackageManager pm) {
        final Intent intent = new Intent(action);
        for (ResolveInfo info : pm.queryBroadcastReceivers(intent, 0)) {
            if (info.activityInfo != null &&
                    (info.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) {
                final String packageName = info.activityInfo.packageName;
                try {
                    final Resources res = pm.getResourcesForApplication(packageName);
                    return Pair.create(packageName, res);
                } catch (PackageManager.NameNotFoundException e) {
                    Log.w(TAG, "Failed to find resources for " + packageName);
                }
            }
        }
        return null;
    }
}

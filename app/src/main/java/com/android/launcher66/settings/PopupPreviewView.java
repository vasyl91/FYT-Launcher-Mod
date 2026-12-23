package com.android.launcher66.settings;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Point;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import androidx.appcompat.widget.AppCompatImageView;
import com.android.launcher66.PopupAppearance;
import com.android.launcher66.PopupMenuSize;
import com.android.launcher66.R;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Draw the real menu rows at one scale, including when a short landscape window limits the strip. The height is the largest
 * menu's ({@link PopupMenuSize}), so the sliders below stay under the finger while the menu grows and shrinks.
 */
public final class PopupPreviewView extends AppCompatImageView {
    private static final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final Point screen;
    private View rows;
    private int size = PopupMenuSize.DEFAULT;
    /** The height kept for the largest menu, and the width and the rows it was worked out for. */
    private int reserved, reservedWidth, reservedRows;
    private boolean loadingStarted;

    public PopupPreviewView(Context context, AttributeSet attrs) {
        super(context, attrs);
        screen = HomeWallpaperSource.screenSize(context);
        setScaleType(ScaleType.CENTER_CROP);
        setBackgroundColor(0xff263238);
    }

    void showMenu(boolean drawer) {
        Context context = getContext().getApplicationContext();
        rows = PopupAppearance.preview(context, drawer);
        size = PopupAppearance.size(context);
        setContentDescription(getResources().getString(R.string.popup_preview_label,
                getResources().getString(drawer ? R.string.popup_drawer : R.string.popup_home)));
        requestLayout();
        invalidate();
    }

    void updateRadius() {
        if (rows != null) PopupAppearance.updatePreviewRadius(rows);
        invalidate();
    }

    @Override protected void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        Point actual = HomeWallpaperSource.screenSize(getContext());
        screen.set(actual.x,actual.y);
        reservedWidth = 0;
        requestLayout();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int gap = getResources().getDimensionPixelSize(R.dimen.popup_gap);
        int desired = 0;
        if (rows != null) {
            int panelWidth = Math.max(1, PopupAppearance.previewWidth(
                    getContext().getApplicationContext(), screen.x, screen.y));
            rows.measure(MeasureSpec.makeMeasureSpec(panelWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            rows.layout(0, 0, panelWidth, rows.getMeasuredHeight());
            // Once for these rows: worked out again at every step, the rounding would shake the sliders by a pixel or two
            if (reservedWidth != width || reservedRows != ((ViewGroup) rows).getChildCount()) {
                reservedWidth = width;
                reservedRows = ((ViewGroup) rows).getChildCount();
                reserved = PopupMenuSize.previewHeight(sceneScale(width), rows.getHeight(), size);
            }
            desired = gap + reserved;
        }
        setMeasuredDimension(width, resolveSize(Math.min(desired, (int) (0.30f * screen.y)), heightSpec));
    }

    @Override protected void onSizeChanged(int w, int h, int oldWidth, int oldHeight) {
        super.onSizeChanged(w, h, oldWidth, oldHeight);
        if (w <= 0 || h <= 0 || loadingStarted) return;
        loadingStarted = true;
        wallpaper(this, w, h);
    }

    /** Puts the home screen's wallpaper into the view, read off the main thread, or its main colour. */
    static void wallpaper(ImageView view, int w, int h) {
        Context context = view.getContext().getApplicationContext();
        loader.execute(() -> {
            Bitmap bitmap = HomeWallpaperSource.read(context, w, h);
            int color = bitmap == null ? HomeWallpaperSource.primaryColor(context) : 0;
            view.post(() -> {
                if (bitmap == null) view.setBackgroundColor(color);
                else view.setImageBitmap(bitmap);
            });
        });
    }

    private float sceneScale(int width) { return .75f * width / screen.x; }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (rows == null || rows.getHeight() == 0) return;
        int gap = getResources().getDimensionPixelSize(R.dimen.popup_gap);
        float scale = PopupMenuSize.previewScale(sceneScale(getWidth()), rows.getHeight(), size, getHeight() - gap);
        int save = canvas.save();
        // A menu taller than the room on a low screen goes on below the edge
        canvas.clipRect(0, 0, getWidth(), getHeight());
        canvas.translate((getWidth() - rows.getWidth() * scale) / 2f,
                Math.max(gap, getHeight() - rows.getHeight() * scale));
        canvas.scale(scale, scale);
        canvas.clipRect(0,0,rows.getWidth(),rows.getHeight());
        rows.draw(canvas);
        canvas.restoreToCount(save);
    }
}

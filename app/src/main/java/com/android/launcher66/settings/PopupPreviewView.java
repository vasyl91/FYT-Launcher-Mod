package com.android.launcher66.settings;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Point;
import android.util.AttributeSet;
import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import com.android.launcher66.PopupAppearance;
import com.android.launcher66.R;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Draw the real menu rows at one scale, including when a short landscape window limits the strip. */
public final class PopupPreviewView extends AppCompatImageView {
    private static final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final Point screen;
    private View rows;
    private boolean loadingStarted;

    public PopupPreviewView(Context context, AttributeSet attrs) {
        super(context, attrs);
        screen = HomeWallpaperSource.screenSize(context);
        setScaleType(ScaleType.CENTER_CROP);
        setBackgroundColor(0xff263238);
    }

    void showMenu(boolean drawer) {
        rows = PopupAppearance.preview(getContext().getApplicationContext(), drawer);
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
        requestLayout();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int gap = getResources().getDimensionPixelSize(R.dimen.popup_gap);
        int desired = 0;
        if (rows != null) {
            int panelWidth = Math.max(1, PopupAppearance.previewWidth(screen.x, screen.y));
            rows.measure(MeasureSpec.makeMeasureSpec(panelWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            rows.layout(0, 0, panelWidth, rows.getMeasuredHeight());
            desired = gap + Math.round(rows.getHeight() * sceneScale(width));
        }
        setMeasuredDimension(width, resolveSize(Math.min(desired, (int) (0.30f * screen.y)), heightSpec));
    }

    @Override protected void onSizeChanged(int w, int h, int oldWidth, int oldHeight) {
        super.onSizeChanged(w, h, oldWidth, oldHeight);
        if (w <= 0 || h <= 0 || loadingStarted) return;
        loadingStarted = true;
        Context context = getContext().getApplicationContext();
        loader.execute(() -> {
            Bitmap bitmap = HomeWallpaperSource.read(context, w, h);
            int color = bitmap == null ? HomeWallpaperSource.primaryColor(context) : 0;
            post(() -> {
                if (bitmap == null) setBackgroundColor(color);
                else setImageBitmap(bitmap);
            });
        });
    }

    private float sceneScale(int width) { return .75f * width / screen.x; }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (rows == null || rows.getHeight() == 0) return;
        int gap = getResources().getDimensionPixelSize(R.dimen.popup_gap);
        float scale = Math.min(sceneScale(getWidth()), Math.max(1, getHeight() - gap) / (float) rows.getHeight());
        int save = canvas.save();
        canvas.translate((getWidth() - rows.getWidth() * scale) / 2f, getHeight() - rows.getHeight() * scale);
        canvas.scale(scale, scale);
        canvas.clipRect(0,0,rows.getWidth(),rows.getHeight());
        rows.draw(canvas);
        canvas.restoreToCount(save);
    }
}

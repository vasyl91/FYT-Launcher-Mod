package com.android.launcher66.settings;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;

import androidx.core.widget.NestedScrollView;

import com.android.launcher66.HomePrefs;
import com.android.launcher66.R;

/** Size the scrollable wallpaper strip from the latest creator rectangle and the inset viewport. */
public final class HomeDateScroll extends NestedScrollView {
    private View strip;
    private View preview;
    private String prefix;
    private int refWidth, refHeight;
    private boolean center;
    private boolean loading;

    public HomeDateScroll(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override protected void onFinishInflate() {
        super.onFinishInflate();
        strip = findViewById(R.id.home_date_strip);
    }

    void install(View preview) {
        this.preview = preview;
        FrameLayout slot = findViewById(R.id.home_preview_slot);
        if (preview instanceof HomeMusicPreview) {
            preview.setId(R.id.home_music_preview);
            prefix = "music";
            refWidth = WidgetMetrics.MUSIC_MIN_WIDTH_REF;
            refHeight = WidgetMetrics.MUSIC_MIN_HEIGHT_REF;
        } else if (preview instanceof HomeRadioPreview) {
            preview.setId(R.id.home_radio_preview);
            prefix = "radio";
            refWidth = WidgetMetrics.RADIO_MIN_WIDTH_REF;
            refHeight = WidgetMetrics.RADIO_MIN_HEIGHT_REF;
        } else {
            preview.setId(R.id.home_date_preview);
            prefix = "date";
            refWidth = WidgetMetrics.DATE_MIN_WIDTH_REF;
            refHeight = WidgetMetrics.DATE_MIN_HEIGHT_REF;
        }
        preview.setContentDescription(getContext().getString(R.string.screen_preview));
        slot.addView(preview, new FrameLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));
    }

    private float aspect() {
        // The attached workspace retains its previous dimensions until the launcher resumes.
        HomePrefs prefs = HomePrefs.of(getContext());
        int w = prefs.getInt(prefix + "TopRightX", 0) - prefs.getInt(prefix + "TopLeftX", 0);
        int h = prefs.getInt(prefix + "BottomLeftY", 0) - prefs.getInt(prefix + "TopLeftY", 0);
        int min = switch (prefix) {
            case "music" -> SettingsActivity.calculatedMusicMinWidth;
            case "radio" -> SettingsActivity.calculatedRadioMinWidth;
            default -> SettingsActivity.calculatedDateMinWidth;
        };
        ((HomeWidgetGuides.Preview<?>) preview).setSourceWidth(w > 0 && h > 0 ? w : min > 0 ? min : refWidth);
        return w > 0 && h > 0 ? (float) w / h : (float) refWidth / refHeight;
    }

    @Override protected void onMeasure(int ws, int hs) {
        int width = MeasureSpec.getSize(ws), height = MeasureSpec.getSize(hs);
        int gap = getResources().getDimensionPixelSize(R.dimen.popup_gap);
        int pad = Math.round(12 * getResources().getDisplayMetrics().density);
        float ratio = aspect();
        boolean portrait = getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;
        float w = portrait ? (ratio > 1f ? width - 4f * gap : width * .75f)
                : (ratio < 1f ? width * .5f : height * .75f * ratio);
        ViewGroup.LayoutParams lp = preview.getLayoutParams();
        int previewWidth = Math.max(1, Math.round(w));
        int previewHeight = Math.max(1, Math.round(w / ratio));
        if (lp.width != previewWidth || lp.height != previewHeight) {
            lp.width = previewWidth;
            lp.height = previewHeight;
            strip.getLayoutParams().height = lp.height + 2 * (gap + pad);
            // NestedScrollView measures its content with an unspecified height. A shorter window
            // can otherwise reuse the previous measurement all the way down to the strip.
            center = true;
            ((View) preview.getParent()).forceLayout();
            strip.findViewById(R.id.home_date_pan).forceLayout();
            strip.forceLayout();
            getChildAt(0).forceLayout();
        }
        super.onMeasure(ws, hs);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (center) {
            HorizontalScrollView pan = strip.findViewById(R.id.home_date_pan);
            pan.scrollTo(Math.max(0, (preview.getWidth() - pan.getWidth()) / 2), 0);
            center = false;
        }
        if (loading || strip.getWidth() == 0) return;
        loading = true;
        ImageView wall = findViewById(R.id.home_date_wallpaper);
        int width = wall.getWidth(), height = wall.getHeight();
        Context app = getContext().getApplicationContext();
        LayoutSettings.catalogs.execute(() -> {
            Bitmap picture = HomeWallpaperSource.read(app, width, height);
            int color = picture == null ? HomeWallpaperSource.primaryColor(app) : 0;
            wall.post(() -> {
                if (picture == null) wall.setBackgroundColor(color);
                else wall.setImageBitmap(picture);
            });
        });
    }
}

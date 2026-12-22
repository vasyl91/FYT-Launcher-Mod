package com.android.launcher66.settings;

/**
 * The size of the widget on the wallpaper strip of the "Music", "Radio" and "Date and time" editors
 * ({@link HomeDateScroll}).
 *
 * <p>The rules:
 * <ul>
 *   <li>The preview keeps the shape of the widget's rectangle in the creator.</li>
 *   <li>It has a preferred size: upright, the whole width between equal gaps, or three quarters of it for a tall
 *       widget; on its side, three quarters of the viewport's height, or half the width for a tall widget.</li>
 *   <li>It is always whole (the owner, 2026-12-22: on its side a wide widget went past the screen and had to be
 *       panned). Where the preferred size is wider than the strip less its gaps, or taller than the viewport less the
 *       strip's margins, it is scaled down until both hold.</li>
 * </ul>
 * Plain Java, so that it has a test.
 */
final class HomePreviewFit {

    private HomePreviewFit() {
    }

    /**
     * @param width    the viewport's width, px
     * @param height   the viewport's height, px
     * @param ratio    the widget's width by its height
     * @param portrait whether the screen is upright
     * @param gap      the gap beside the wallpaper, and again beside the widget on it, px
     * @param pad      the wallpaper's margin above and below, px
     * @return the preview's width, px, at least 1
     */
    static int width(int width, int height, float ratio, boolean portrait, int gap, int pad) {
        float wide = width - 4f * gap;
        float preferred = portrait ? (ratio > 1f ? wide : width * .75f)
                : (ratio < 1f ? width * .5f : height * .75f * ratio);
        float tall = height - 2f * (gap + pad);
        return Math.max(1, Math.round(Math.min(preferred, Math.min(wide, tall * ratio))));
    }

    /** The preview's height for its width, px, at least 1. */
    static int height(int previewWidth, float ratio) {
        return Math.max(1, Math.round(previewWidth / ratio));
    }
}

package com.android.launcher66;

import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.WindowInsetsController;

import androidx.core.graphics.ColorUtils;
import androidx.core.view.WindowCompat;

import com.android.launcher66.settings.Keys;

/** Status bar appearance shared by home and settings. The theme fill also covers pane windows. */
public final class StatusBarStyle {
    public static final String TRANSPARENT = "transparent", SYSTEM = "system", THEME = "theme";
    public static final String AUTO = "auto", LIGHT = "light", DARK = "dark";

    private final Window window;
    private final View decor;
    private final WindowManager manager;
    private final int originalFlags, originalColor;
    private final boolean originalContrast;
    private View fill;
    final StatusBarSampler sampler;
    private int accent, fillColor;
    private Boolean sampledInk;
    private boolean onScreen = true;
    private final View.OnAttachStateChangeListener attachment = new View.OnAttachStateChangeListener() {
        @Override public void onViewAttachedToWindow(View v) { refresh(); }
        @Override public void onViewDetachedFromWindow(View v) { suspend(); }
    };
    private String background = SYSTEM, icons = AUTO;
    private int backdrop;
    private int height;
    private float fraction;
    private boolean disposed;
    private final Runnable sync = this::syncFill;

    public StatusBarStyle(Window window, int backdrop) {
        this(window, backdrop, StatusBarSampler::copy);
    }

    StatusBarStyle(Window window, int backdrop, StatusBarSampler.Reader reader) {
        this.window = window;
        this.backdrop = backdrop;
        decor = window.getDecorView();
        manager = window.getWindowManager();
        originalFlags = window.getAttributes().flags;
        originalColor = window.getStatusBarColor();
        originalContrast = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && window.isStatusBarContrastEnforced();
        sampler = new StatusBarSampler(window, reader, this::measured);
        decor.addOnAttachStateChangeListener(attachment);
    }

    /** Existing installations keep their choice. A stock layout uses the window defaults. */
    public static String background(CreatorPrefs prefs) {
        String fallback = prefs.contains(Keys.STATUSBAR)
                ? (prefs.getBoolean(Keys.STATUSBAR, false) ? TRANSPARENT : THEME) : SYSTEM;
        return prefs.getString(Keys.STATUS_BAR_BACKGROUND, fallback);
    }

    public void apply(String mode, String ink) {
        if (disposed) return;
        if (!background.equals(mode) || !icons.equals(ink)) {
            sampler.stop();
            sampledInk = null;
            if (!background.equals(mode)) fillColor = 0;
        }
        background = mode;
        icons = ink;
        int translucent = WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS;
        int draws = WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS;
        if (SYSTEM.equals(mode)) {
            window.setFlags(originalFlags, translucent | draws);
            window.setStatusBarColor(originalColor);
        } else {
            window.setFlags(draws, translucent | draws);
            window.setStatusBarColor(Color.TRANSPARENT);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setStatusBarContrastEnforced(SYSTEM.equals(mode) && originalContrast);
        }
        if (THEME.equals(mode)) {
            accent = ThemeAccent.color(window.getContext());
            if (fillColor == 0) fillColor = StatusBarSampler.blend(new int[]{backdrop}, accent);
        }
        applyIcons();
        refresh();
    }

    void setBackdrop(int color) {
        if (backdrop == color) return;
        backdrop = color;
        if (AUTO.equals(icons) && (SYSTEM.equals(background)
                || (TRANSPARENT.equals(background) && sampledInk == null))) applyIcons();
        refresh();
    }

    private void measured(int[] pixels) {
        if (THEME.equals(background)) {
            int color = StatusBarSampler.blend(pixels, accent);
            if (color == fillColor) return;
            fillColor = color;
            if (fill != null) fill.setBackgroundColor(color);
            if (AUTO.equals(icons)) applyIcons();
        } else {
            boolean dark = StatusBarSampler.darkInk(pixels, sampledInk);
            if (sampledInk != null && sampledInk == dark) return;
            sampledInk = dark;
            applyIcons();
        }
    }

    static boolean darkInk(String choice, int color) {
        if (DARK.equals(choice)) return true;
        if (LIGHT.equals(choice)) return false;
        int opaque = color | Color.BLACK;
        return ColorUtils.calculateContrast(Color.BLACK, opaque) >= ColorUtils.calculateContrast(Color.WHITE, opaque);
    }

    void applyIcons() {
        if (disposed) return;
        int base = THEME.equals(background) ? fillColor : backdrop;
        if (SYSTEM.equals(background) && Build.VERSION.SDK_INT < 35
                && (originalFlags & WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS) == 0) {
            base = ColorUtils.compositeColors(originalColor, backdrop);
        }
        boolean dark = TRANSPARENT.equals(background) && AUTO.equals(icons) && sampledInk != null
                ? sampledInk : darkInk(icons, base);
        // Use the same attached controller as the drag. The window can still return a pending
        // controller while the decor is being replaced on a return from settings.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && decor.getWindowInsetsController() != null) {
            int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
            decor.getWindowInsetsController().setSystemBarsAppearance(dark ? mask : 0, mask);
        } else {
            WindowCompat.getInsetsController(window, decor).setAppearanceLightStatusBars(dark);
        }
    }

    void progress(float shown, int barHeight) {
        if (disposed) return;
        boolean changed = height != barHeight || (fraction > 0) != (shown > 0);
        height = barHeight;
        fraction = shown;
        if (fill != null) fill.setTranslationY((fraction - 1f) * height);
        if (changed) refresh();
    }

    public void setOnScreen(boolean shown) {
        if (disposed || onScreen == shown) return;
        onScreen = shown;
        if (shown) refresh();
        else suspend();
    }

    private void suspend() {
        decor.removeCallbacks(sync);
        sampler.stop();
        removeFill();
    }

    private boolean visible() {
        return !disposed && onScreen && decor.isAttachedToWindow() && fraction > 0 && height > 0;
    }

    private void refresh() {
        boolean theme = THEME.equals(background);
        boolean sample = theme || (TRANSPARENT.equals(background) && AUTO.equals(icons));
        if (visible() && sample) {
            sampler.watch(height, theme, backdrop);
            sampler.request(0);
        } else sampler.stop();
        decor.removeCallbacks(sync);
        if (fill != null || (visible() && theme)) decor.post(sync);
    }

    private void syncFill() {
        if (!visible() || !THEME.equals(background)) {
            removeFill();
            return;
        }
        if (decor.getWindowToken() == null || manager == null) return;
        View strip = fill;
        if (strip == null) {
            strip = new View(window.getContext());
            strip.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        strip.setBackgroundColor(fillColor);
        strip.setTranslationY((fraction - 1f) * height);
        if (fill != null && strip.getLayoutParams().height == height) return;
        // A statusBarColor alone is ineffective with enforced edge-to-edge. Anchor an opaque,
        // touch-through strip to this activity below SystemUI, even when a PiP pane is underneath.
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, height,
                WindowLayers.type(WindowLayers.Window.STATUS_BAR_SURFACE),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.token = decor.getWindowToken();
        lp.setTitle("LauncherStatusBarBackground");
        lp.windowAnimations = 0;
        if (Build.VERSION.SDK_INT >= 30) {
            lp.setFitInsetsTypes(0);
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        try {
            if (fill != null) manager.updateViewLayout(strip, lp);
            else manager.addView(strip, lp);
            fill = strip;
        } catch (RuntimeException e) {
            Log.w("StatusBarStyle", "Unable to place the theme fill over panes", e);
            removeFill();
            window.setStatusBarColor(fillColor);
        }
    }

    private void removeFill() {
        View retired = fill;
        fill = null;
        if (retired == null) return;
        try {
            manager.removeViewImmediate(retired);
        } catch (IllegalArgumentException alreadyRemoved) {
            Log.d("StatusBarStyle", "Window already detached");
        }
    }

    View fillForTest() { return fill; }

    public void release() {
        disposed = true;
        decor.removeOnAttachStateChangeListener(attachment);
        suspend();
    }
}

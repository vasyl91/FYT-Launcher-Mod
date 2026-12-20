package com.android.launcher66;

import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsAnimation;
import android.view.WindowManager;
import android.view.WindowInsetsController;

import androidx.core.graphics.ColorUtils;
import androidx.core.view.WindowCompat;

import com.android.launcher66.settings.Keys;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.WeakHashMap;

/** Status bar appearance shared by home and settings. The theme fill also covers pane windows. */
public final class StatusBarStyle {
    public static final String TRANSPARENT = "transparent", SYSTEM = "system", THEME = "theme";
    public static final String AUTO = "auto", LIGHT = "light", DARK = "dark";

    public static final String THEME_DARK = "theme_dark", THEME_LIGHT = "theme_light";
    private Integer wallpaperColor;

    private static boolean isTheme(String mode) {
        return THEME.equals(mode) || THEME_DARK.equals(mode) || THEME_LIGHT.equals(mode);
    }

    private int shade(int color) {
        if (THEME_DARK.equals(background)) return ColorUtils.blendARGB(color, Color.BLACK, .3f);
        if (THEME_LIGHT.equals(background)) return ColorUtils.blendARGB(color, Color.WHITE, .3f);
        return color;
    }

    void setWallpaperColor(Integer color) {
        if (java.util.Objects.equals(wallpaperColor, color)) return;
        wallpaperColor = color;
        if (!hiddenByUser && isTheme(background)) {
            useBackdrop();
            applyIcons();
            refresh();
        }
    }

    private final Window window;
    private final View decor;
    private final WindowManager manager;
    private final int originalFlags, originalColor;
    private final boolean originalContrast;
    // Activity-local window managers. A settings window and the launcher can both have a fill.
    // Main thread only. Neither the keys nor the values may keep a destroyed activity alive.
    private static final WeakHashMap<WindowManager, WeakReference<StatusBarStyle>> fills = new WeakHashMap<>();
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
    private boolean hiddenByUser, stale;
    private boolean deferredColor;
    private int animatedTop = -1;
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
        sampler = new StatusBarSampler(window, reader, this::onMeasured);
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && isTheme(mode) != isTheme(background)) {
            watchAnimation(isTheme(mode));
        }
        if (!background.equals(mode) || !icons.equals(ink)) {
            sampler.stop();
            deferredColor = false;
            sampledInk = null;
            if (!background.equals(mode)) fillColor = 0;
        }
        background = mode;
        icons = ink;
        if (!held) applyWindow();
        if (isTheme(mode)) {
            int previous = accent;
            accent = ThemeAccent.color(window.getContext());
            if (fillColor == 0 || previous != accent) useBackdrop();
        }
        applyIcons();
        refresh();
    }

    /** The window's own status bar for the chosen background: its colour and flags. */
    private void applyWindow() {
        int translucent = WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS;
        int draws = WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS;
        if (SYSTEM.equals(background)) {
            window.setFlags(originalFlags, translucent | draws);
            window.setStatusBarColor(originalColor);
        } else {
            window.setFlags(draws, translucent | draws);
            window.setStatusBarColor(Color.TRANSPARENT);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setStatusBarContrastEnforced(SYSTEM.equals(background) && originalContrast);
        }
    }

    /**
     * Held while the home loads (the owner, 2026-12-19): nothing of the style reaches the screen, not the window's
     * status bar colour and flags, not the fill, not the icons' tint; the bar is what the theme gives the window. With
     * every step of the load the bar changed its colour before (the wallpaper's colour came, the pages were bound, the
     * bars' windows came). Released ({@link #releaseHold}) when the home is stable, the style comes once: where its
     * colour is sampled from the screen, that is measured first ({@link #RELEASE_MEASURE_MAX_MS} at most). Only the
     * launcher holds it (SystemBars.holdStyleUntilStable); the settings never do.
     */
    private boolean held;
    private boolean releasing;
    private final Runnable finishRelease = this::finishRelease;
    /** How long a release waits for the first measurement of a sampled colour before it applies the style anyway. */
    static final long RELEASE_MEASURE_MAX_MS = 400;

    /** Holds the style back until {@link #releaseHold}: called before the first {@link #apply}. */
    void hold() {
        if (!disposed) held = true;
    }

    boolean held() {
        return held;
    }

    /** The home is stable: the style comes, once, measured first where it is sampled. */
    void releaseHold() {
        if (!held || releasing || disposed) return;
        if (ready() && sampled()) {
            releasing = true;
            refresh();
            decor.postDelayed(finishRelease, RELEASE_MEASURE_MAX_MS);
        } else {
            finishRelease();
        }
    }

    private void finishRelease() {
        if (!held || disposed) return;
        held = false;
        releasing = false;
        decor.removeCallbacks(finishRelease);
        applyWindow();
        applyIcons();
        refresh();
    }

    private void onMeasured(int[] pixels) {
        measured(pixels);
        if (releasing) finishRelease();
    }

    void setBackdrop(int color) {
        if (backdrop == color) return;
        backdrop = color;
        if (fraction == 0) stale = true;
        if (AUTO.equals(icons) && (SYSTEM.equals(background)
                || (TRANSPARENT.equals(background) && sampledInk == null))) applyIcons();
        refresh();
    }

    void contentChanged() {
        if (disposed) return;
        stale = hiddenByUser;
        sampler.contentChanged();
    }

    private StatusBarSampler.Band band() {
        if (TRANSPARENT.equals(background)) return StatusBarSampler.Band.ICONS;
        return hiddenByUser ? StatusBarSampler.Band.ADJACENT : StatusBarSampler.Band.UNDER_BAR;
    }

    // Keep an outgoing animation's colour until it ends. If a new reveal races
    // the first buffer of the incoming page, start with that page's cached backdrop.
    private void useBackdrop() {
        sampledInk = null;
        deferredColor = false;
        if (isTheme(background)) {
            fillColor = shade(!hiddenByUser && wallpaperColor != null ? wallpaperColor
                    : StatusBarSampler.blend(sampler.backdropPixels(height, band(), backdrop), accent));
            if (fill != null) fill.setBackgroundColor(fillColor);
        }
        stale = false;
    }

    private void measured(int[] pixels) {
        stale = false;
        if (isTheme(background)) {
            int color = shade(StatusBarSampler.blend(pixels, accent));
            if (color == fillColor) return;
            fillColor = color;
            deferredColor = fraction == 0 && animatedTop > 0;
            if (!deferredColor) paintFill();
        } else {
            boolean dark = StatusBarSampler.darkInk(pixels, sampledInk);
            if (sampledInk != null && sampledInk == dark) return;
            sampledInk = dark;
            applyIcons();
        }
    }

    private void paintFill() {
        deferredColor = false;
        if (fill != null) fill.setBackgroundColor(fillColor);
        if (AUTO.equals(icons)) applyIcons();
    }

    static boolean darkInk(String choice, int color) {
        if (DARK.equals(choice)) return true;
        if (LIGHT.equals(choice)) return false;
        int opaque = color | Color.BLACK;
        return ColorUtils.calculateContrast(Color.BLACK, opaque) >= ColorUtils.calculateContrast(Color.WHITE, opaque);
    }

    void applyIcons() {
        if (disposed || held) return;
        int base = isTheme(background) ? fillColor : backdrop;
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

    // The fill is a separate window above PiP. During a system reveal it must use the
    // current inset even if its first frame arrives partway through that animation.
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private void watchAnimation(boolean watch) {
        animatedTop = -1;
        decor.setWindowInsetsAnimationCallback(watch ? new WindowInsetsAnimation.Callback(
                WindowInsetsAnimation.Callback.DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
            private WindowInsetsAnimation current;
            private boolean progressed;

            @Override public void onPrepare(WindowInsetsAnimation animation) {
                if ((animation.getTypeMask() & WindowInsets.Type.statusBars()) == 0) return;
                current = animation;
                progressed = false;
                if (animatedTop < 0) animatedTop = Math.round(fraction * height);
                // Android 11 can cancel before onStart without sending onEnd. A
                // prepared animation alone must never pin the fill off screen.
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.R) {
                    decor.postOnAnimation(() -> decor.post(() -> {
                        if (!progressed && animation == current) onEnd(animation);
                    }));
                }
            }

            @Override public WindowInsets onProgress(WindowInsets insets, List<WindowInsetsAnimation> running) {
                if (current != null && running.contains(current)) {
                    progressed = true;
                    animatedTop = insets.getInsets(WindowInsets.Type.statusBars()).top;
                    if (fill != null) position(fill);
                }
                return insets;
            }

            @Override public void onEnd(WindowInsetsAnimation animation) {
                if (animation != current) return;
                current = null;
                animatedTop = -1;
                if (fill != null) position(fill);
                if (deferredColor) paintFill();
            }
        } : null);
    }

    private void position(View strip) {
        float top = animatedTop >= 0 && (fraction == 0f || fraction == 1f)
                ? Math.min(height, animatedTop) : fraction * height;
        strip.setTranslationY(top - height);
    }

    void progress(float shown, int barHeight, boolean hiddenByUser) {
        if (disposed) return;
        boolean layoutChanged = height != barHeight || this.hiddenByUser != hiddenByUser;
        boolean revealing = fraction == 0 && shown > 0;
        boolean changed = layoutChanged || (fraction > 0) != (shown > 0);
        this.hiddenByUser = hiddenByUser;
        height = barHeight;
        fraction = shown;
        if (layoutChanged || (revealing && stale)) {
            useBackdrop();
            if (AUTO.equals(icons)) applyIcons();
        } else if (revealing && deferredColor) {
            paintFill();
        }
        if (fill != null) position(fill);
        if (changed) refresh();
    }

    public void setOnScreen(boolean shown) {
        if (disposed || onScreen == shown) return;
        onScreen = shown;
        if (shown) refresh();
        else suspend();
    }

    private void suspend() {
        animatedTop = -1;
        deferredColor = false;
        stale = true;
        decor.removeCallbacks(sync);
        sampler.stop();
        removeFill();
    }

    private boolean ready() {
        return !disposed && onScreen && decor.isAttachedToWindow() && height > 0;
    }

    // Lay out the non-touchable window before SystemUI starts a reveal, also in
    // settings and on Android 8–10 where the fullscreen flag changes immediately.
    private boolean needsFill() {
        return !held && isTheme(background) && ready();
    }

    /** Whether the colour (theme) or the icons' tint (transparent, automatic) is measured from the screen. */
    private boolean sampled() {
        boolean theme = isTheme(background);
        return (theme && (hiddenByUser || wallpaperColor == null)) || (TRANSPARENT.equals(background) && AUTO.equals(icons));
    }

    private void refresh() {
        // Held, the screen is not measured either (the start's main thread has better to do), but for the release
        if (ready() && sampled() && (!held || releasing)) {
            if (fill == null && stale && fraction > 0) {
                useBackdrop();
                if (AUTO.equals(icons)) applyIcons();
            }
            sampler.watch(height, band(), backdrop, fraction > 0);
        } else sampler.stop();
        decor.removeCallbacks(sync);
        if (fill != null || needsFill()) decor.post(sync);
    }

    private void syncFill() {
        if (!needsFill()) {
            removeFill();
            return;
        }
        if (decor.getWindowToken() == null || manager == null) return;
        View strip = fill;
        if (strip == null) {
            strip = newStrip();
        }
        if (fill == null || !deferredColor) strip.setBackgroundColor(fillColor);
        position(strip);
        if (fill != null && strip.getLayoutParams().height == height) return;
        WindowManager.LayoutParams lp = stripParams(height);
        try {
            if (fill != null) {
                lp.type = ((WindowManager.LayoutParams) strip.getLayoutParams()).type;
                manager.updateViewLayout(strip, lp);
            } else {
                BarWindows.addAbovePanes(manager, strip, lp, "Status bar background");
                fills.put(manager, new WeakReference<>(this));
            }
            fill = strip;
        } catch (RuntimeException e) {
            Log.w("StatusBarStyle", "Unable to place the theme fill over panes", e);
            removeFill();
            window.setStatusBarColor(fillColor);
        }
    }

    private View newStrip() {
        View strip = new View(window.getContext()) {
            @Override protected void onDetachedFromWindow() {
                super.onDetachedFromWindow();
                if (fill == this) forgetFill();
            }
        };
        strip.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return strip;
    }

    // A statusBarColor alone is ineffective with enforced edge-to-edge. Anchor an opaque,
    // touch-through strip to this activity below SystemUI, even when a PiP pane is underneath.
    private WindowManager.LayoutParams stripParams(int stripHeight) {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, stripHeight,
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
        return lp;
    }

    /**
     * The drawer mirror leaves this part of the screen clear, so a fixed, opaque theme strip can stay in its
     * window even while the mirror is added above it. A moving or auto-hidden strip still needs to be raised.
     */
    static int fixedFillHeight(WindowManager manager) {
        WeakReference<StatusBarStyle> reference = fills.get(manager);
        StatusBarStyle style = reference == null ? null : reference.get();
        if (style == null || !style.needsFill() || style.hiddenByUser || style.fraction != 1f
                || style.fill == null || !style.fill.isAttachedToWindow() || style.fill.getTranslationY() != 0f) {
            return 0;
        }
        return style.height;
    }

    /** How long a strip that was raised over waits for its successor's first frame before it goes anyway. */
    static final long RAISED_OLD_STRIP_MAX_MS = 250;
    /** Strips a raise has replaced, kept until the new strip has drawn (raiseAbove). */
    private final List<View> retiring = new java.util.ArrayList<>();

    // Equal-layer sub-windows stack in add order. The strip stays attached even when parked
    // above the screen, so a later bar would cover it on the next reveal. Reattach only
    // after a new sibling, never per animation frame. Keep the current colour and translation.
    // Make before break: a new strip is added above the sibling, and the old one goes once
    // the new one has drawn. Removed first, the bar showed what is under it until the new
    // window's first frame (80 ms), a flicker at every swipe of the drawer, whose overlay
    // window is such a sibling (the A55, 2026-12-19 21:24).
    static void raiseAbove(WindowManager manager, WindowManager.LayoutParams sibling) {
        WeakReference<StatusBarStyle> reference = fills.get(manager);
        StatusBarStyle style = reference == null ? null : reference.get();
        if (style == null || style.fill == null || !style.needsFill()) return;
        View old = style.fill;
        WindowManager.LayoutParams lp = (WindowManager.LayoutParams) old.getLayoutParams();
        if (sibling.type < lp.type || (sibling.token != null && sibling.token != lp.token)) return;
        View strip = style.newStrip();
        strip.setBackgroundColor(old.getBackground() instanceof android.graphics.drawable.ColorDrawable
                ? ((android.graphics.drawable.ColorDrawable) old.getBackground()).getColor() : style.fillColor);
        strip.setTranslationY(old.getTranslationY());
        try {
            BarWindows.addAbovePanes(manager, strip, style.stripParams(lp.height), "Status bar background");
        } catch (RuntimeException e) {
            // The old strip stays where it was: under the sibling, but still the bar's colour elsewhere
            Log.w("StatusBarStyle", "Unable to raise status bar background", e);
            return;
        }
        style.fill = strip;
        style.retireAfterFirstFrame(old, strip);
    }

    private void retireAfterFirstFrame(View old, View raised) {
        retiring.add(old);
        final Runnable retire = () -> retire(old);
        raised.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                ViewTreeObserver observer = raised.getViewTreeObserver();
                if (observer.isAlive()) observer.removeOnPreDrawListener(this);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && raised.isHardwareAccelerated()) {
                    // The frame is on the screen by then; the callback can come on the render thread
                    observer.registerFrameCommitCallback(() -> raised.post(retire));
                } else {
                    raised.post(retire);
                }
                return true;
            }
        });
        // A window that does not draw (the launcher no longer on the screen) does not keep the old one
        decor.postDelayed(retire, RAISED_OLD_STRIP_MAX_MS);
    }

    private void retire(View old) {
        if (!retiring.remove(old)) return;
        try {
            manager.removeViewImmediate(old);
        } catch (IllegalArgumentException alreadyRemoved) {
            Log.d("StatusBarStyle", "Raised-over window already detached");
        }
    }

    private void retireAll() {
        for (View old : new java.util.ArrayList<>(retiring)) retire(old);
    }

    private void forgetFill() {
        fill = null;
        WeakReference<StatusBarStyle> reference = fills.get(manager);
        if (reference != null && reference.get() == this) fills.remove(manager);
    }

    private void removeFill() {
        retireAll();
        View retired = fill;
        if (retired == null) return;
        forgetFill();
        try {
            manager.removeViewImmediate(retired);
        } catch (IllegalArgumentException alreadyRemoved) {
            Log.d("StatusBarStyle", "Window already detached");
        }
    }

    View fillForTest() { return fill; }

    public void release() {
        disposed = true;
        decor.removeCallbacks(finishRelease);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && isTheme(background)) watchAnimation(false);
        decor.removeOnAttachStateChangeListener(attachment);
        suspend();
    }
}

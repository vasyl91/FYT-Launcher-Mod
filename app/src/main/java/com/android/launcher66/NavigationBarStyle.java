package com.android.launcher66;

import android.graphics.Color;
import android.os.Build;
import android.view.Window;
import android.view.WindowManager;

import androidx.core.view.WindowCompat;

/** The three-button bar has a divider and a contrast scrim independent of its background.
 * The launcher handles its own insets. Settings already arrange their content edge to edge on phones. */
public final class NavigationBarStyle {
    private final Window window;
    private final boolean manageInsets;
    private final int originalColor, originalDivider, originalFlags;
    private final boolean originalContrast;
    private boolean changed;

    public NavigationBarStyle(Window window, boolean manageInsets) {
        this.window = window;
        this.manageInsets = manageInsets;
        originalFlags = window.getAttributes().flags;
        originalColor = window.getNavigationBarColor();
        originalDivider = Build.VERSION.SDK_INT >= 28 ? window.getNavigationBarDividerColor() : 0;
        originalContrast = Build.VERSION.SDK_INT >= 29 && window.isNavigationBarContrastEnforced();
    }

    public void apply(boolean transparent) {
        if (!transparent && !changed) return;
        int translucent = WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION;
        int draws = WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS;
        // StatusBarStyle has already restored the drawing flag appropriate for the status bar.
        if (transparent) window.setFlags(draws, draws | translucent);
        else window.setFlags(originalFlags, translucent);
        if (manageInsets && changed != transparent) {
            WindowCompat.setDecorFitsSystemWindows(window, !transparent);
            window.getDecorView().requestApplyInsets();
        }
        changed = transparent;
        window.setNavigationBarColor(transparent ? Color.TRANSPARENT : originalColor);
        if (Build.VERSION.SDK_INT >= 28) {
            window.setNavigationBarDividerColor(transparent ? Color.TRANSPARENT : originalDivider);
        }
        if (Build.VERSION.SDK_INT >= 29) {
            window.setNavigationBarContrastEnforced(!transparent && originalContrast);
        }
    }
}

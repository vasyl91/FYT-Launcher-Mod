package com.android.launcher66.settings;

import android.view.View;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.android.launcher66.LauncherApplication;

/** Subpages have their own heading. Only the two main lists use the activity's action bar. */
final class SettingsSystemBars {

    private SettingsSystemBars() {
    }

    private static ActionBar actionBar(Fragment page) {
        if (!(page.requireActivity() instanceof AppCompatActivity host)) return null;
        ActionBar bar = host.getSupportActionBar();
        // Both lists need the final inset during layout, before any animation frame.
        if (bar != null) bar.setShowHideAnimationEnabled(false);
        return bar;
    }

    static void mainPage(Fragment page, int title) {
        ActionBar bar = actionBar(page);
        if (bar == null) return;
        bar.setTitle(title);
        bar.show();
    }

    static void subpage(Fragment page, View root) {
        ActionBar bar = actionBar(page);
        if (bar != null) bar.hide();
        if (LauncherApplication.isFytDevice() || !(page.requireActivity() instanceof SettingsActivity activity)) return;
        // No room for a status bar the user hides (SettingsStatusBar)
        int top = activity.statusBarRoom();
        int navigation = activity.getNavigationBarHeight();
        if (SettingsActivity.isPortrait) {
            root.setPadding(root.getPaddingLeft(), top, root.getPaddingRight(), navigation);
        } else {
            root.setPadding(root.getPaddingLeft(), top, root.getPaddingRight() + navigation, root.getPaddingBottom());
        }
        // Its top again when the status bar is hidden or shown while it is open (KI-71)
        activity.followTopRoom(root);
    }
}

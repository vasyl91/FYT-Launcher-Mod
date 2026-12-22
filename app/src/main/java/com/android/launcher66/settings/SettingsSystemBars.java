package com.android.launcher66.settings;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.android.launcher66.LauncherApplication;
import com.android.launcher66.R;

/**
 * The title bars of the settings and the room round them. Every screen has a title of its own in one style
 * ({@code SettingsHeading}), the two main lists as well, so the titles are of one size and stand in one place; the activity's
 * action bar is never shown.
 */
final class SettingsSystemBars {

    private SettingsSystemBars() {
    }

    private static void hideActionBar(Fragment page) {
        if (!(page.requireActivity() instanceof AppCompatActivity host)) return;
        ActionBar bar = host.getSupportActionBar();
        if (bar == null) return;
        // The page needs its final room during layout, before any animation frame
        bar.setShowHideAnimationEnabled(false);
        bar.hide();
    }

    /** The back button of the page's title bar, there while the status bar is hidden (SettingsBackButton). */
    private static void bindBack(Fragment page, View root) {
        SettingsBackButton back = root.findViewById(R.id.settings_back);
        if (back == null || !(page.requireActivity() instanceof SettingsActivity activity)) return;
        back.setOnClickListener(view -> SettingsBackButton.back(activity, view));
        SettingsStatusBar bar = activity.statusBar();
        if (bar != null) bar.follow(back);
    }

    /** One of the two main lists under its title. The list keeps its own room for the navigation bar (PreferenceScaleHelper). */
    static View mainPage(Fragment page, LayoutInflater inflater, View list, int title) {
        hideActionBar(page);
        LinearLayout screen = new LinearLayout(page.requireContext());
        screen.setOrientation(LinearLayout.VERTICAL);
        View heading = inflater.inflate(R.layout.settings_heading, screen, false);
        ((TextView) heading.findViewById(R.id.layout_settings_title)).setText(title);
        bindBack(page, heading);
        screen.addView(heading);
        screen.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        if (!LauncherApplication.isFytDevice() && page.requireActivity() instanceof SettingsActivity activity) {
            if (!SettingsActivity.isPortrait) {
                heading.setPadding(0, 0, activity.getNavigationBarHeight(), 0);
            }
            screen.setPadding(0, activity.statusBarRoom(), 0, 0);
            activity.followTopRoom(screen);
        }
        return screen;
    }

    static void subpage(Fragment page, View root) {
        hideActionBar(page);
        bindBack(page, root);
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

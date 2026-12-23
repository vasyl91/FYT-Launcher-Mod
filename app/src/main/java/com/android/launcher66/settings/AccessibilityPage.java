package com.android.launcher66.settings;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

/**
 * Opens the launcher's accessibility service in the settings of the system: its own page, or the list of the services where
 * Android has no such page for an app to open.
 */
final class AccessibilityPage {

    private AccessibilityPage() {
    }

    static void open(Context context) {
        Intent service = new Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
                .putExtra(Intent.EXTRA_COMPONENT_NAME,
                        new ComponentName(context, StateAccessibilityService.class).flattenToString());
        try {
            context.startActivity(service);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            context.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        }
    }
}

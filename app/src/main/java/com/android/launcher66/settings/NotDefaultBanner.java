package com.android.launcher66.settings;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import com.android.launcher66.R;

/**
 * "Not set as default" above "Layout" on the first settings screen.
 *
 * <p>The row is visible only while another app (or the system's chooser, when nobody was picked) answers the home
 * intent. A tap opens the same system screen as "Select default launcher". The check runs again in every
 * {@code onResume} of the screen, so the row is gone as soon as the user comes back from that screen with this
 * launcher chosen.
 *
 * <p>The check is one package manager lookup, the same one "Select default launcher" makes for its summary; it is
 * a binder call, not disk I/O, so it runs where the screen resumes and the row is right before the frame is drawn.
 * The launcher never changes the default itself (D-29): the user picks it in the system screen.
 */
final class NotDefaultBanner {
    static final String KEY = "not_default_launcher";

    private NotDefaultBanner() {}

    /** Wires the row of {@code screen}, if the screen has one. */
    static void bind(PreferenceFragmentCompat screen) {
        Preference row = screen.findPreference(KEY);
        if (row == null) return;
        row.setOnPreferenceClickListener(p -> {
            open(screen.requireContext());
            return true;
        });
        screen.getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override public void onResume(@NonNull LifecycleOwner owner) {
                Context context = screen.getContext();
                if (context != null) row.setVisible(!isDefault(context));
            }
        });
    }

    private static void open(Context context) {
        try {
            context.startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (RuntimeException e) {
            // Some head units ship without the system's home chooser screen.
            Toast.makeText(context, R.string.action_unavailable, Toast.LENGTH_LONG).show();
        }
    }

    /** True when the home intent resolves to this package, i.e. this launcher is the default home app. */
    static boolean isDefault(Context context) {
        try {
            ResolveInfo info = context.getPackageManager().resolveActivity(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                    PackageManager.MATCH_DEFAULT_ONLY);
            return info != null && info.activityInfo != null
                    && context.getPackageName().equals(info.activityInfo.packageName);
        } catch (RuntimeException e) {
            // Without an answer the row stays hidden: it must never nag on a unit where the lookup fails.
            return true;
        }
    }
}

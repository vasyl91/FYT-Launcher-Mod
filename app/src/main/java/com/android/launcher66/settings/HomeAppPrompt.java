package com.android.launcher66.settings;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import java.util.function.BooleanSupplier;

/**
 * Android's own question for the default home app, over the home screen (StartNoticePlan says when).
 *
 * <p>From Android 10 it is the system's dialog for the role of the home app. Older versions, and units whose system has no
 * such role, get the system's screen "Default home app", as "Select default launcher" opens. The launcher only asks:
 * the choice is the user's (D-29), and where the user told Android not to ask again, Android shows nothing.
 */
public final class HomeAppPrompt {

    private static final String TAG = "HomeAppPrompt";

    private HomeAppPrompt() {
    }

    /**
     * Asks unless this launcher is the default already. What the system knows is read off the main thread.
     *
     * @param still whether the home screen may still show it, asked when that is read
     * @param done  asked, or nothing to ask for
     */
    public static void ask(Activity launcher, int requestCode, BooleanSupplier still, Runnable done) {
        LayoutSettings.catalogs.execute(() -> {
            boolean isDefault = NotDefaultBanner.isDefault(launcher.getApplicationContext());
            Intent question = isDefault ? null : question(launcher);
            new Handler(Looper.getMainLooper()).post(() -> {
                if (isDefault) {
                    done.run();
                    return;
                }
                if (!still.getAsBoolean() || launcher.isFinishing() || launcher.isDestroyed()) return;
                done.run();
                try {
                    // For a result: the system's dialog closes at once when it cannot tell who asks
                    launcher.startActivityForResult(question, requestCode);
                    Log.i(TAG, "Android asks for the default home app: " + question.getAction());
                } catch (RuntimeException e) {
                    Log.w(TAG, "The system has no question for the default home app: " + e);
                }
            });
        });
    }

    private static Intent question(Activity launcher) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                RoleManager roles = launcher.getSystemService(RoleManager.class);
                if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    return roles.createRequestRoleIntent(RoleManager.ROLE_HOME);
                }
            } catch (RuntimeException e) {
                Log.w(TAG, "The role of the home app cannot be asked for: " + e);
            }
        }
        return new Intent(Settings.ACTION_HOME_SETTINGS);
    }
}

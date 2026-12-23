package com.android.launcher66;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.view.View;
import android.widget.Toast;

import com.android.launcher66.settings.SettingsActivity;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** Resolve the selected package again at the time of the gesture, off the UI thread.
 * An app can still disappear between resolution and startActivity. */
public final class DateWidgetActions {
    static final Executor LOOKUP = Executors.newSingleThreadExecutor();

    private DateWidgetActions() {}

    public static void bind(View widget, SharedPreferences prefs, DateWidgetOptions options) {
        widget.setOnClickListener(v -> run(v, prefs, options, options.click));
        widget.setOnLongClickListener(v -> {
            run(v, prefs, options, options.longClick);
            return true;
        });
    }

    private static void run(View view, SharedPreferences prefs, DateWidgetOptions options, String key) {
        String action = prefs.getString(key, options.defaultAction(key));
        if (DateWidgetOptions.EDIT.equals(action)) {
            launch(view, SettingsActivity.dateWidgetIntent(view.getContext(), options), R.string.activity_not_found);
        } else if (DateWidgetOptions.SETTINGS.equals(action)) {
            launch(view, new Intent(Settings.ACTION_DATE_SETTINGS), R.string.activity_not_found);
        } else if (DateWidgetOptions.ALARM.equals(action)) {
            launch(view, new Intent(AlarmClock.ACTION_SHOW_ALARMS), R.string.date_alarm_missing);
        } else {
            openApp(view, action);
        }
    }

    static void bindPlayer(View widget, HomePrefs prefs, WidgetGestures gestures, View.OnClickListener player) {
        widget.setOnClickListener(v -> playerAction(v, prefs, player, gestures, gestures.click()));
        widget.setOnLongClickListener(v -> {
            // The outgoing creator view can still be attached while Stock layout is being restored.
            if (!prefs.creatorOn()) return false;
            playerAction(v, prefs, player, gestures, gestures.longClick());
            return true;
        });
    }

    static void playerAction(View view, HomePrefs prefs, View.OnClickListener player,
                                     WidgetGestures gestures, String key) {
        String action = prefs.getString(key, gestures.defaultAction(key));
        String openPlayer = gestures == WidgetGestures.RADIO ? WidgetGestures.OPEN_RADIO : WidgetGestures.LAST;
        if (openPlayer.equals(action)) player.onClick(view);
        else if (DateWidgetOptions.EDIT.equals(action)) {
            Context context = view.getContext();
            launch(view, gestures == WidgetGestures.RADIO ? SettingsActivity.radioWidgetIntent(context)
                    : gestures == WidgetGestures.MUSIC ? SettingsActivity.musicWidgetIntent(context)
                    : gestures == WidgetGestures.WEATHER ? SettingsActivity.barWeatherWidgetIntent(context)
                    : SettingsActivity.barMusicWidgetIntent(context), R.string.activity_not_found);
        } else openApp(view, action);
    }

    private static void openApp(View view, String action) {
        if (action.startsWith(DateWidgetOptions.APP)) {
            String pkg = action.substring(DateWidgetOptions.APP.length());
            Context app = view.getContext().getApplicationContext();
            LOOKUP.execute(() -> {
                Intent intent = installed(app.getPackageManager(), pkg);
                androidx.core.content.ContextCompat.getMainExecutor(app).execute(() -> {
                    if (view.isAttachedToWindow() && view.isShown()) launch(view, intent, R.string.activity_not_found);
                });
            });
        }
    }

    private static Intent installed(PackageManager packages, String pkg) {
        if (pkg.isEmpty()) return null;
        try {
            if (!packages.getApplicationInfo(pkg, 0).enabled) return null;
            return packages.getLaunchIntentForPackage(pkg);
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            // The package can disappear while the package manager is resolving its activities.
            return null;
        }
    }

    private static void launch(View view, Intent intent, int missing) {
        Context context = view.getContext();
        if (intent != null) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (ActivityNotFoundException | SecurityException unavailable) {
                // Some system images have no alarm activity or restrict access to it.
            }
        }
        Toast.makeText(context, missing, Toast.LENGTH_SHORT).show();
    }
}

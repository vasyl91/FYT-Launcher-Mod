package com.android.launcher66;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.os.Process;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The shortcuts of other apps for a gesture or the Home button: those an app publishes (LauncherApps) and those it makes on
 * request (ACTION_CREATE_SHORTCUT).
 *
 * <p>The rules:
 * <ul>
 *   <li>The system shows and starts published shortcuts for the default launcher only. A chosen one is pinned, so that it
 *       stays when its app publishes others, and let go when no gesture has it any more ({@link #keepChosen}).</li>
 *   <li>A made shortcut is an intent of its app, but the launcher starts it, and the launcher can hold rights the app
 *       lacks: on a FYT unit it runs as the system. So the intent is used only where its app could start it itself
 *       ({@link #allowed}). This is checked when it is chosen and again at every start. It carries no grant of access to
 *       data: {@code Intent.parseUri} drops those.</li>
 *   <li>The system is asked off the UI thread.</li>
 * </ul>
 */
public final class GestureShortcuts {

    private static final String TAG = "GestureShortcuts";

    private GestureShortcuts() {
    }

    private static LauncherApps apps(Context context) {
        return context.getSystemService(LauncherApps.class);
    }

    /** Whether the system shows this launcher what the apps publish. Worker. */
    public static boolean seesPublished(Context context) {
        try {
            return apps(context).hasShortcutHostPermission();
        } catch (RuntimeException e) {
            Log.w(TAG, "Not known whether published shortcuts can be read: " + e);
            return false;
        }
    }

    /** The published shortcuts of an app, of every app for {@code null}, that can be started. Worker. */
    public static List<ShortcutInfo> published(Context context, String pkg) {
        List<ShortcutInfo> usable = new ArrayList<>();
        try {
            List<ShortcutInfo> found = apps(context).getShortcuts(new LauncherApps.ShortcutQuery().setPackage(pkg)
                    .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                            | LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC | LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED),
                    Process.myUserHandle());
            if (found != null) for (ShortcutInfo shortcut : found) if (shortcut.isEnabled()) usable.add(shortcut);
        } catch (RuntimeException e) {
            Log.i(TAG, "No published shortcuts: " + e);
        }
        return usable;
    }

    /** The name of a published shortcut: the long one where it has both. */
    public static String name(ShortcutInfo shortcut) {
        CharSequence name = TextUtils.isEmpty(shortcut.getLongLabel()) ? shortcut.getShortLabel() : shortcut.getLongLabel();
        return name == null ? "" : name.toString();
    }

    /**
     * What an app answered to ACTION_CREATE_SHORTCUT; {@link GestureChoice#NONE} for nothing that can be used. Worker.
     *
     * @param name what the shortcut is called when the answer gives it no name
     */
    public static GestureChoice made(Context context, String owner, String name, Intent answer) {
        try {
            LauncherApps.PinItemRequest pin = apps(context).getPinItemRequest(answer);
            ShortcutInfo published = pin == null ? null : pin.getShortcutInfo();
            if (published != null && pin.isValid() && pin.accept()) {
                return GestureChoice.shortcutId(published.getPackage(), name(published), published.getId());
            }
            Intent intent = answer.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT);
            if (intent == null || !allowed(context, intent, owner)) return GestureChoice.NONE;
            String own = answer.getStringExtra(Intent.EXTRA_SHORTCUT_NAME);
            return GestureChoice.shortcutIntent(owner, TextUtils.isEmpty(own) ? name : own,
                    intent.toUri(Intent.URI_INTENT_SCHEME));
        } catch (RuntimeException e) {
            // The answer is another app's: it can hold a class this process does not have
            Log.w(TAG, "The answer of " + owner + " cannot be read: " + e);
            return GestureChoice.NONE;
        }
    }

    /** Whether the app a shortcut belongs to could start this intent itself. */
    private static boolean allowed(Context context, Intent intent, String owner) {
        PackageManager packages = context.getPackageManager();
        ResolveInfo found = packages.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
        ActivityInfo activity = found == null ? null : found.activityInfo;
        if (activity == null) {
            Log.w(TAG, "Nothing answers a shortcut of " + owner);
            return false;
        }
        boolean allowed = activity.packageName.equals(owner) || activity.exported && (activity.permission == null
                || packages.checkPermission(activity.permission, owner) == PackageManager.PERMISSION_GRANTED);
        if (!allowed) {
            Log.w(TAG, "A shortcut of " + owner + " may not open " + activity.packageName + "/" + activity.name);
        }
        return allowed;
    }

    /** Pins the chosen shortcuts an app publishes, and lets go of its others. Worker. */
    public static void keepChosen(Context context, SharedPreferences prefs, String pkg) {
        Set<String> chosen = new LinkedHashSet<>();
        for (GestureInput input : GestureInput.values()) {
            GestureChoice choice = GestureSettings.stored(prefs, input);
            if (choice.kind == GestureChoice.Kind.SHORTCUT_ID && choice.owner.equals(pkg)) chosen.add(choice.target);
        }
        try {
            apps(context).pinShortcuts(pkg, new ArrayList<>(chosen), Process.myUserHandle());
        } catch (RuntimeException e) {
            Log.i(TAG, "The shortcuts of " + pkg + " are not pinned: " + e);
        }
    }

    /** Opens a chosen shortcut; one that is gone, or that this launcher may not open, says so. */
    static void open(Launcher launcher, GestureChoice choice) {
        Context app = launcher.getApplicationContext();
        DateWidgetActions.LOOKUP.execute(() -> {
            boolean published = choice.kind == GestureChoice.Kind.SHORTCUT_ID;
            if (published && startPublished(app, choice)) return;
            Intent intent = published ? null : intent(app, choice);
            String gone = published && !seesPublished(app) ? launcher.getString(R.string.gesture_shortcuts_default_only)
                    : launcher.getString(R.string.shortcut_uninstalled, choice.name);
            ContextCompat.getMainExecutor(app).execute(() -> {
                try {
                    if (intent != null) {
                        launcher.startActivitySafely(null, intent, "a gesture");
                        return;
                    }
                } catch (RuntimeException e) {
                    // Another app's intent can hold what Android lets no app send, such as the address of a file
                    Log.w(TAG, "The shortcut of " + choice.owner + " does not start: " + e);
                }
                Toast.makeText(app, gone, Toast.LENGTH_LONG).show();
            });
        });
    }

    private static boolean startPublished(Context context, GestureChoice choice) {
        try {
            apps(context).startShortcut(choice.owner, choice.target, null, null, Process.myUserHandle());
            return true;
        } catch (RuntimeException e) {
            Log.i(TAG, "The shortcut of " + choice.owner + " does not start: " + e);
            return false;
        }
    }

    /** The intent of a made shortcut, ready to start; null when it cannot be used any more. */
    private static Intent intent(Context context, GestureChoice choice) {
        try {
            Intent intent = Intent.parseUri(choice.target, Intent.URI_INTENT_SCHEME);
            return allowed(context, intent, choice.owner) ? intent : null;
        } catch (URISyntaxException | RuntimeException e) {
            Log.w(TAG, "The shortcut of " + choice.owner + " cannot be read: " + e);
            return null;
        }
    }
}

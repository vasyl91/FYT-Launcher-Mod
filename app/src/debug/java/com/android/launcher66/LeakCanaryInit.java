package com.android.launcher66;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.os.MessageQueue;
import android.os.StrictMode;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

import leakcanary.AppWatcher;
import leakcanary.LeakCanary;
import shark.AndroidReferenceMatchers;
import shark.ReferenceMatcher;

final class LeakCanaryInit {

    private static final String TAG = "LeakCanaryInit";

    /** The install may run once per process: AppWatcher throws on a second one. */
    private static boolean sDone;

    /**
     * Binder stub created by the framework in NotificationListenerService.onBind()
     * and passed to NotificationManagerService. It is held by a native global
     * reference on the system side, and its this$0 points back to our service
     * and survives Service#onDestroy(). It cannot be released from the app side.
     */
    private static final String NLS_WRAPPER =
            "android.service.notification.NotificationListenerService$NotificationListenerWrapper";

    /**
     * The binder stub the framework creates in AccessibilityService.onBind() and passes to
     * AccessibilityManagerService (StateAccessibilityService). system_server holds it by a
     * native global reference after the service is destroyed; its mContext is the service,
     * and its mCallback, an anonymous Callbacks of AccessibilityService, points back to it
     * as well. The app cannot release either.
     */
    private static final String ACCESSIBILITY_WRAPPER =
            "android.accessibilityservice.AccessibilityService$IAccessibilityServiceClientWrapper";

    /**
     * Installs LeakCanary and sets its configuration, on the main thread, once; the launcher's start posts it when
     * {@link LeakCanaryPlan} says. LeakCanary's own provider no longer does it (debug {@code res/values/bools.xml}).
     */
    static void init(Application app) {
        if (!LauncherApplication.startedAtBoot()) {
            install(app);
            return;
        }
        // AppWatcher requires the main thread. Let any pending widget updates and input run
        // first, but still start watching on a home that never goes idle.
        Handler main = new Handler(Looper.getMainLooper());
        MessageQueue queue = Looper.myQueue();
        class WhenIdle implements MessageQueue.IdleHandler, Runnable {
            @Override public boolean queueIdle() {
                main.removeCallbacks(this);
                install(app);
                return false;
            }

            @Override public void run() {
                queue.removeIdleHandler(this);
                install(app);
            }
        }
        WhenIdle pending = new WhenIdle();
        queue.addIdleHandler(pending);
        main.postDelayed(pending, 5_000L);
    }

    private static void install(Application app) {
        if (sDone) {
            return;
        }
        sDone = true;
        long began = android.os.SystemClock.uptimeMillis();
        // From its provider LeakCanary installed with StrictMode not yet on, inside ActivityThread's own allowance
        // for a provider's install. The same allowance here, for this call only: what LeakCanary reads and writes
        // is the tool's, not the launcher's.
        StrictMode.ThreadPolicy policy = StrictMode.allowThreadDiskWrites();
        try {
            if (!AppWatcher.INSTANCE.isInstalled()) {
                AppWatcher.INSTANCE.manualInstall(app);
            }
            configure();
            Log.i(TAG, "LeakCanary installed in " + (android.os.SystemClock.uptimeMillis() - began) + " ms");
        } catch (Throwable t) {
            // A debug tool must never take the launcher down.
            Log.w(TAG, "LeakCanary not installed", t);
        } finally {
            StrictMode.setThreadPolicy(policy);
        }
    }

    private static void configure() {
        List<ReferenceMatcher> matchers =
                new ArrayList<>(AndroidReferenceMatchers.Companion.getAppDefaults());

        // The pattern targets ONE edge: the this$0 field on the framework wrapper.
        // Every other path to NotificationListener (static instance, uncleared
        // callback, scheduled Runnable) is still reported as an APPLICATION LEAK.
        matchers.add(AndroidReferenceMatchers.Companion.instanceFieldLeak(
                NLS_WRAPPER,
                "this$0",
                "AOSP: NotificationListenerWrapper is held by a native global reference "
                        + "in NotificationManagerService. The framework, not the app.",
                buildMirror -> true
        ));

        // The same for the accessibility service: only the two edges from the framework's
        // wrapper. The static instance of StateAccessibilityService and anything else of
        // the app that keeps the service is still reported.
        for (String field : new String[] {"mContext", "mCallback"}) {
            matchers.add(AndroidReferenceMatchers.Companion.instanceFieldLeak(
                    ACCESSIBILITY_WRAPPER,
                    field,
                    "AOSP: IAccessibilityServiceClientWrapper is held by a native global reference "
                            + "in AccessibilityManagerService. The framework, not the app.",
                    buildMirror -> true
            ));
        }

        LeakCanary.setConfig(
                LeakCanary.getConfig().newBuilder()
                        .retainedVisibleThreshold(5)
                        .referenceMatchers(matchers)
                        .build()
        );
    }
}

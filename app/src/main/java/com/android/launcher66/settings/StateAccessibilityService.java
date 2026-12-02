package com.android.launcher66.settings;

import com.android.launcher66.SysCalls;
import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;

public class StateAccessibilityService extends AccessibilityService {

    private static final String TAG = "StateAccessibilityService";

    /**
     * The running service, for the launcher's own actions through it (the home screen's swipe down opens the shade,
     * the double tap locks the screen); null while it is off. Set when it connects, cleared when it unbinds or is
     * destroyed.
     */
    private static volatile StateAccessibilityService sInstance;

    /** Whether the service is on. */
    public static boolean isRunning() {
        return sInstance != null;
    }

    /**
     * Does a global action ({@code GLOBAL_ACTION_*}) through the running service; false when it is off or refuses.
     * Not called {@code performGlobalAction}: a static method cannot have the name and the parameters of the framework's
     * instance method of {@code AccessibilityService}, which the compiler refuses as an override.
     */
    public static boolean perform(int action) {
        StateAccessibilityService service = sInstance;
        return service != null && service.performGlobalActionNow(action);
    }

    private boolean performGlobalActionNow(int action) {
        try {
            return super.performGlobalAction(action);
        } catch (RuntimeException e) {
            Log.w(TAG, "Global action " + action + " failed", e);
            return false;
        }
    }

    /*
     * Only TYPE_WINDOW_STATE_CHANGED is used, and since accessibility_service_config.xml asks for
     * that type alone, it is the only one delivered. It used to be typeAllMask: every click,
     * scroll, text and content change of every app on screen -- the PiP panes' YouTube and maps
     * included -- was an IPC from system_server into the launcher's process, to be dropped here.
     */
    private String mLastPackage;
    private long mLastSentAt;
    /** Repeats are let through after this long, so a receiver started meanwhile still learns it. */
    private static final long REPEAT_SUPPRESS_MS = 5000L;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) { 
        int eventType = event.getEventType();
        String packageName = event.getPackageName() != null ? event.getPackageName().toString() : "null";
        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            // PinnedPipFocus: with the pinned PiP shown, the focus now moves between the PiP and
            // PinnedPipFocus's window with each touch, and a window that gets it back sends this
            // event: the PiP app's package and this launcher's then come in turn.
            // The task stack reports the foreground app already (system privileges); a second
            // source would only contradict it.
            if (ForegroundAppTracker.isActive()) {
                return;
            }
            // A dialog or a fragment of the app already in front: the foreground app is unchanged,
            // and every broadcast is a call into ActivityManager (112 of them in a cold boot capture).
            long now = SystemClock.uptimeMillis();
            if (packageName.equals(mLastPackage) && now - mLastSentAt < REPEAT_SUPPRESS_MS) {
                return;
            }
            mLastPackage = packageName;
            mLastSentAt = now;
            Intent intent = new Intent(Keys.ACCESIBILITY_SERVICE);
            Bundle extras = new Bundle();
            extras.putString("package_name", packageName);
            // The window's class, for the log: the launcher's settings and its home screen share a package
            CharSequence className = event.getClassName();
            if (className != null) {
                extras.putString("class_name", className.toString());
            }
            intent.putExtras(extras);
            SysCalls.sendBroadcast(this, intent);
        }
    }

    @Override
    public void onInterrupt() {
        Log.d(TAG, "Accessibility service interrupted");
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        sInstance = this;
        Log.d(TAG, "Accessibility service connected");
    }

    @Override
    public boolean onUnbind(Intent intent) {
        if (sInstance == this) {
            sInstance = null;
        }
        return super.onUnbind(intent);
    }

    /**
     * Cleared here too: a service the system destroys without an unbind first (its process kept, the service stopped)
     * would stay in the static field, and LeakCanary rightly reports that path.
     */
    @Override
    public void onDestroy() {
        if (sInstance == this) {
            sInstance = null;
        }
        super.onDestroy();
    }
}
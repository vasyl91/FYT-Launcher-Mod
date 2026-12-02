package com.android.launcher66;

import java.util.ArrayList;
import java.util.List;

import leakcanary.LeakCanary;
import shark.AndroidReferenceMatchers;
import shark.ReferenceMatcher;

final class LeakCanaryInit {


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

    static void init() {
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
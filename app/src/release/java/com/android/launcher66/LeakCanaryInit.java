package com.android.launcher66;

import android.app.Application;

final class LeakCanaryInit {
    static void init(Application app) {
        // no-op: release builds have no LeakCanary
    }
}

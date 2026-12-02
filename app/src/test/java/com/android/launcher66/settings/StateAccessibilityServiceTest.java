package com.android.launcher66.settings;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.android.launcher66.TestLauncherApplication;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

/**
 * The running accessibility service is kept in a static field while it is connected (round 32, LeakCanary): a service
 * the system destroys is no longer held there, also when no unbind came first.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class StateAccessibilityServiceTest {

    @Test
    public void aDestroyedServiceIsNotKept() {
        ServiceController<StateAccessibilityService> controller =
                Robolectric.buildService(StateAccessibilityService.class).create();
        controller.get().onServiceConnected();
        assertTrue(StateAccessibilityService.isRunning());
        controller.destroy();
        assertFalse(StateAccessibilityService.isRunning());
    }
}

package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/**
 * The widget host listening again (LauncherAppWidgetHost.listenAgain()): at every return to the home screen and once
 * after a boot, so that the updates the system kept back for the host are applied (KI-75).
 */
@RunWith(RobolectricTestRunner.class)
public class WidgetListenAgainTest {

    private static final int HOST_ID = 1024;

    @Test
    public void firstBindAndFirstFrameShareOneListenButAnExplicitRefreshStillRuns() {
        int[] calls = {0};
        LauncherAppWidgetHost host = new LauncherAppWidgetHost(RuntimeEnvironment.getApplication(), null, HOST_ID) {
            @Override
            public void startListening() {
                calls[0]++;
                super.startListening();
            }
        };
        host.startListeningIfNeeded();
        host.startListeningIfNeeded();
        assertEquals(1, calls[0]);
        host.listenAgain();
        host.startListeningIfNeeded();
        assertEquals(2, calls[0]);
    }

    @Test
    public void listeningAgainCountsTheContentsTheSystemHadKeptBack() {
        LauncherAppWidgetHost host = new LauncherAppWidgetHost(RuntimeEnvironment.getApplication(), null, HOST_ID) {
            @Override
            public void startListening() {
                super.startListening();
                // What the system kept back is applied at once, on this thread: two widgets' contents
                LauncherAppWidgetHostView.countContentGiven();
                LauncherAppWidgetHostView.countContentGiven();
            }
        };

        assertEquals(2, host.listenAgain());
        assertTrue(shadowOf(host).isListening());
    }

    @Test
    public void nothingKeptBackCountsNothing() {
        LauncherAppWidgetHost host = new LauncherAppWidgetHost(RuntimeEnvironment.getApplication(), null, HOST_ID);

        assertEquals(0, host.listenAgain());
        assertTrue("the host listens", shadowOf(host).isListening());
    }

    @Test
    public void contentsGivenBeforeTheCallAreNotCounted() {
        LauncherAppWidgetHost host = new LauncherAppWidgetHost(RuntimeEnvironment.getApplication(), null, HOST_ID);
        // Updates the system sent on its own, earlier
        LauncherAppWidgetHostView.countContentGiven();

        assertEquals(0, host.listenAgain());
    }
}

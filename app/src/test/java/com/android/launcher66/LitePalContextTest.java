package com.android.launcher66;

import static org.junit.Assert.assertSame;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.litepal.LitePalApplication;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * LitePal gets its context from the application itself (round 36). A content provider gave it until then, and the
 * system installs a process's providers at its start only once its own processes are ready: the 7862 started the
 * launcher earlier in a boot (2026-12-07), LitePal had no context for the whole life of the process, and the bars'
 * first read crashed it. Robolectric makes a new application for every test, so a context left by an earlier test
 * would be another object than this one.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class LitePalContextTest {

    @Test
    public void theApplicationGivesLitePalItsContext() {
        assertSame(RuntimeEnvironment.getApplication(), LitePalApplication.getContext());
    }
}

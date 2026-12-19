package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Locale;
import java.util.TimeZone;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BuildIdentityTest {

    private TimeZone savedZone;

    @BeforeEach
    void utc() {
        savedZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }

    @AfterEach
    void restore() {
        TimeZone.setDefault(savedZone);
    }

    @Test
    void theLineNamesVersionCommitVariantInstallTimeAndFolder() {
        String line = BuildIdentity.line("1.2.1", "72093718", "standard", "debug",
                1_766_164_805_000L,
                "/data/app/~~LzzhlXc60q5RFTsFcf70-g==/com.android.launcher66-ffOIIuTcX2vIRfeoOa57WQ==/base.apk",
                Locale.US);
        assertEquals("===== app=1.2.1, commit=72093718, standardDebug, installed 2025-12-19 17:20:05"
                + " in ~~LzzhlXc60q5RFTsFcf70-g==/com.android.launcher66-ffOIIuTcX2vIRfeoOa57WQ== =====", line);
    }

    @Test
    void whatIsNotKnownIsLeftOutOrCalledUnknown() {
        assertEquals("===== app=unknown, commit=unknown, release =====",
                BuildIdentity.line(null, "", "", "release", 0, null, Locale.US));
    }

    @Test
    void theVariantIsNamedAsGradleNamesIt() {
        assertEquals("systemRelease", BuildIdentity.variant("system", "release"));
        assertEquals("system", BuildIdentity.variant("system", null));
        assertEquals("unknown", BuildIdentity.variant(null, ""));
    }

    @Test
    void theFolderIsWhatChangesWithEveryInstall() {
        assertEquals("com.android.launcher66-1",
                BuildIdentity.installFolder("/data/app/com.android.launcher66-1/base.apk"));
        // A system app keeps its path: the folder is given whole.
        assertEquals("/system/priv-app/Launcher66",
                BuildIdentity.installFolder("/system/priv-app/Launcher66/Launcher66.apk"));
        assertNull(BuildIdentity.installFolder(""));
    }
}

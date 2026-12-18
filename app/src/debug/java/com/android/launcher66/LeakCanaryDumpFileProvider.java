package com.android.launcher66;

import androidx.core.content.FileProvider;

/**
 * Serves LeakCanary's heap dumps in debug builds, in place of LeakCanary's own {@code LeakCanaryFileProvider},
 * which the debug manifest removes. Rules:
 * <ul>
 *   <li><b>Nothing is read at the install.</b> androidx's {@link FileProvider} reads its paths only when a file is
 *       shared or opened. LeakCanary's provider read them when Android installed it, and resolved the Download
 *       folder on shared storage there; after the user's first unlock Android installs it on the main thread, and
 *       the A55's reboot log of 2026-12-18 caught the main thread in that resolve (KI-74).</li>
 *   <li><b>LeakCanary's authority and paths stay.</b> {@code com.squareup.leakcanary.fileprovider.<package>} and
 *       {@code @xml/leak_canary_file_paths}: LeakCanary builds the URI of a shared heap dump from that authority's
 *       meta-data, in the same form androidx reads it, so "Share heap dump" keeps working.</li>
 *   <li><b>Direct boot aware with the launcher (D-99).</b> Installed with the process before the unlock, not on
 *       the unlock's main thread; safe because the install reads nothing.</li>
 * </ul>
 */
public final class LeakCanaryDumpFileProvider extends FileProvider {
}

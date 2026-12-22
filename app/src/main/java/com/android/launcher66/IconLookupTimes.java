package com.android.launcher66;

/** Per loader pass. Accumulate nanoseconds to include short hits without logging per icon.
 * Disk time includes its lock, entry wait and PNG decode. These are breakdowns of the
 * existing timings, never additional steps in the startup total.
 */
final class IconLookupTimes {
    long memoryLock;
    long disk;
    long diskLock;
    long entryWait;
    long decode;
    long reuse;
    int decoded;
    long canvasWait;
    long allocate;
    long scaleDraw;
    long shortcutRenderCpu;
    long custom;
    int localDraws;

    void reportRender(LoadTimes times) {
        times.put("iconCanvasWait", canvasWait / 1_000_000L);
        times.put("iconAllocate", allocate / 1_000_000L);
        times.put("iconScaleDraw", scaleDraw / 1_000_000L);
        times.put("iconCustom", custom / 1_000_000L);
        times.put("iconLocalDraws", localDraws);
    }

    void report(LoadTimes times, String prefix) {
        if ("shortcut".equals(prefix)) times.put("shortcutRenderCpu", shortcutRenderCpu);
        times.put(prefix + "MemoryLock", memoryLock / 1_000_000L);
        times.put(prefix + "Disk", disk / 1_000_000L);
        times.put(prefix + "DiskLock", diskLock / 1_000_000L);
        times.put(prefix + "PngWait", entryWait / 1_000_000L);
        times.put(prefix + "PngDecode", decode / 1_000_000L);
        times.put(prefix + "PngCount", decoded);
        times.put(prefix + "Reuse", reuse / 1_000_000L);
    }
}

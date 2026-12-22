package com.syu.util;

import android.view.PixelCopy;

/** One cold cover, owned by main. No dependency on a particular display host. */
final class ColdPaneCover {
    enum Action { WAIT, CHECK_BUFFER, REVEAL, TIMEOUT }

    private final long notBefore, hostLimit, absoluteLimit, launchWindow;
    private long launchLimit, frameLimit, stableAt, nextProbe;
    private int display = -1, surface = -1, token, positives;
    private boolean checking, buffered, unsupported, timedOut;

    ColdPaneCover(long start, long minMs, long maxMs) {
        notBefore = start + minMs;
        launchWindow = maxMs;
        hostLimit = start + 15_000L;
        absoluteLimit = start + 20_000L;
    }

    boolean needsTaskCheck(int id, int generation) {
        return stableAt == 0 || id != display || generation != surface;
    }

    long pollDelay(long now) {
        if (display < 0) return 150L;
        if (!checking && !buffered && !unsupported && nextProbe > now) return nextProbe - now;
        return WindowHostSplash.POLL_MS;
    }

    int token() { return token; }

    void result(int request, int status) {
        if (!checking || token != request) return;
        checking = false;
        buffered = status == PixelCopy.SUCCESS;
        // A protected surface or a ROM without readback still has the
        // task-visibility fallback. Retry only a surface with no buffer yet.
        unsupported = !buffered && status != PixelCopy.ERROR_SOURCE_NO_DATA && status != PixelCopy.ERROR_TIMEOUT;
    }

    String reason() {
        return timedOut ? "timeout" : buffered ? "buffer ready" : "task ready";
    }

    Action next(long now, int id, int generation, boolean launched, Boolean visible) {
        if (id != display || generation != surface || !launched) {
            token++;
            if (id != display) {
                display = id;
                launchLimit = now + launchWindow;
                frameLimit = now + 12_000L;
            }
            surface = generation;
            positives = 0;
            checking = buffered = unsupported = false;
            nextProbe = stableAt = 0;
        }
        if (now >= absoluteLimit || (id < 0 ? now >= hostLimit
                : now >= frameLimit || (!launched && now >= launchLimit))) {
            timedOut = true;
            return Action.TIMEOUT;
        }
        if (id < 0 || !launched) return Action.WAIT;
        if (stableAt == 0) {
            if (Boolean.FALSE.equals(visible)) {
                positives = 0;
                return Action.WAIT;
            }
            if (visible != null && ++positives < WindowHostSplash.STABLE_POLLS) return Action.WAIT;
            stableAt = now + (visible == null ? 600L : WindowHostSplash.SETTLE_MS);
        }
        if (buffered || unsupported) {
            return now >= Math.max(notBefore, stableAt) ? Action.REVEAL : Action.WAIT;
        }
        if (checking || now < nextProbe) return Action.WAIT;
        checking = true;
        token++;
        nextProbe = now + 200L;
        return Action.CHECK_BUFFER;
    }
}

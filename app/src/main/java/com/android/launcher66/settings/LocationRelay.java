package com.android.launcher66.settings;

import android.location.Location;

/**
 * What the system holds of a request for location updates: the receiver, reached only through a field that the
 * request's removal clears. The rule: once {@link #detach()} has run, nothing reaches the receiver and nothing of it is
 * held here.
 *
 * <p>Why: on Android 10 the platform's binder stub for a listener (LocationManager$ListenerTransport) keeps its
 * listener after removeUpdates, and system_server holds a proxy to that stub until its own garbage collection runs,
 * which can take minutes. A listener that kept the receiver itself kept CanbusService alive after its onDestroy
 * (LeakCanary on the 7862's chipset, 2026-12-07: ListenerTransport.mListener, DeviceLocation$1, the receiver,
 * CanbusService). CanbusService's StatsCallback does the same for its stub. A fix still queued on the looper when the
 * request ends is dropped here too.
 */
final class LocationRelay implements DeviceLocation.Receiver {

    private volatile DeviceLocation.Receiver mReceiver;

    LocationRelay(DeviceLocation.Receiver receiver) {
        mReceiver = receiver;
    }

    @Override
    public void onLocation(Location location) {
        DeviceLocation.Receiver receiver = mReceiver;
        if (receiver != null) {
            receiver.onLocation(location);
        }
    }

    /** The request ended: the receiver is let go. */
    void detach() {
        mReceiver = null;
    }

    boolean attached() {
        return mReceiver != null;
    }
}

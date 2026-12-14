package com.syu.vdhost;

import android.content.Intent;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import android.util.Log;
import android.view.InputEvent;
import android.view.Surface;

/**
 * Server side of {@link VdHostProtocol}: unmarshals a call and hands it to {@link VdHostCore}.
 * Not final: the Shizuku UserService in the launcher extends it.
 */
public class VdHostStub extends Binder {
    private static final String TAG = "FytVdHost";

    /** Decides which uids may use the host at all. */
    public interface CallerPolicy {
        boolean isAllowed(int uid);
    }

    private final VdHostCore mCore;
    private final HostServices mServices = new HostServices();
    private final CallerPolicy mPolicy;

    public VdHostStub(VdHostCore core, CallerPolicy policy) {
        mCore = core;
        mPolicy = policy;
        attachInterface(null, VdHostProtocol.DESCRIPTOR);
    }

    @Override
    protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
        if (code < FIRST_CALL_TRANSACTION || code > LAST_CALL_TRANSACTION) {
            return super.onTransact(code, data, reply, flags);
        }
        data.enforceInterface(VdHostProtocol.DESCRIPTOR);
        final int uid = Binder.getCallingUid();

        if (!mPolicy.isAllowed(uid)) {
            Log.w(TAG, "rejected call " + code + " from uid " + uid);
            if (reply != null) reply.writeException(new SecurityException("uid " + uid + " may not use the VD host"));
            return true;
        }

        try {
            switch (code) {
                case VdHostProtocol.TX_GET_VERSION: {
                    reply.writeNoException();
                    reply.writeInt(VdHostProtocol.VERSION);
                    return true;
                }
                case VdHostProtocol.TX_CREATE_DISPLAY: {
                    IBinder token = data.readStrongBinder();
                    String name = data.readString();
                    int w = data.readInt();
                    int h = data.readInt();
                    int dpi = data.readInt();
                    int fl = data.readInt();
                    Surface surface = data.readTypedObject(Surface.CREATOR);
                    int id = clearIdentity(() -> mCore.createDisplay(uid, token, name, w, h, dpi, fl, surface));
                    reply.writeNoException();
                    reply.writeInt(id);
                    return true;
                }
                case VdHostProtocol.TX_RELEASE_DISPLAY: {
                    int id = data.readInt();
                    clearIdentity(() -> { mCore.releaseDisplay(uid, id); return 0; });
                    reply.writeNoException();
                    return true;
                }
                case VdHostProtocol.TX_SET_SURFACE: {
                    int id = data.readInt();
                    Surface surface = data.readTypedObject(Surface.CREATOR);
                    clearIdentity(() -> { mCore.setSurface(uid, id, surface); return 0; });
                    reply.writeNoException();
                    return true;
                }
                case VdHostProtocol.TX_RESIZE: {
                    int id = data.readInt();
                    int w = data.readInt();
                    int h = data.readInt();
                    int dpi = data.readInt();
                    clearIdentity(() -> { mCore.resize(uid, id, w, h, dpi); return 0; });
                    reply.writeNoException();
                    return true;
                }
                case VdHostProtocol.TX_SET_STATE: {
                    int id = data.readInt();
                    boolean on = data.readInt() != 0;
                    clearIdentity(() -> { mCore.setDisplayState(uid, id, on); return 0; });
                    reply.writeNoException();
                    return true;
                }
                case VdHostProtocol.TX_INJECT_INPUT: {
                    int id = data.readInt();
                    InputEvent event = data.readTypedObject(InputEvent.CREATOR);
                    clearIdentity(() -> { mCore.injectInput(uid, id, event); return 0; });
                    return true;
                }
                case VdHostProtocol.TX_START_ACTIVITY: {
                    int id = data.readInt();
                    Intent intent = data.readTypedObject(Intent.CREATOR);
                    Bundle options = data.readTypedObject(Bundle.CREATOR);
                    int res = clearIdentity(() -> mCore.startActivity(uid, id, intent, options));
                    reply.writeNoException();
                    reply.writeInt(res);
                    return true;
                }
                case VdHostProtocol.TX_GET_TASK_COUNT: {
                    int id = data.readInt();
                    int res = clearIdentity(() -> mCore.getTaskCount(uid, id));
                    reply.writeNoException();
                    reply.writeInt(res);
                    return true;
                }
                case VdHostProtocol.TX_COMPILE_PACKAGE:
                case VdHostProtocol.TX_CLEAR_PROFILES: {
                    String pkg = data.readString();
                    String res;
                    long ident = Binder.clearCallingIdentity();
                    try {
                        res = code == VdHostProtocol.TX_COMPILE_PACKAGE
                                ? mCore.compilePackage(uid, pkg)
                                : mCore.clearProfiles(uid, pkg);
                    } finally {
                        Binder.restoreCallingIdentity(ident);
                    }
                    reply.writeNoException();
                    reply.writeString(res);
                    return true;
                }
                case VdHostProtocol.TX_GET_HOST_UID: {
                    reply.writeNoException();
                    reply.writeInt(android.os.Process.myUid());
                    return true;
                }
                case VdHostProtocol.TX_EXEC: {
                    String[] argv = data.createStringArray();
                    ParcelFileDescriptor out = data.readTypedObject(ParcelFileDescriptor.CREATOR);
                    IBinder client = data.readStrongBinder();
                    IBinder handle = mServices.exec(argv, out, client);
                    reply.writeNoException();
                    reply.writeStrongBinder(handle);
                    return true;
                }
                case VdHostProtocol.TX_SEND_BOOT_COMPLETED:
                case VdHostProtocol.TX_ALLOW_WRITE_SETTINGS: {
                    String pkg = data.readString();
                    String res;
                    long ident = Binder.clearCallingIdentity();
                    try {
                        res = code == VdHostProtocol.TX_SEND_BOOT_COMPLETED
                                ? mServices.sendBootCompleted(pkg)
                                : mServices.allowWriteSettings(uid, pkg);
                    } finally {
                        Binder.restoreCallingIdentity(ident);
                    }
                    reply.writeNoException();
                    reply.writeString(res);
                    return true;
                }
                case VdHostProtocol.TX_READ_FILE: {
                    String path = data.readString();
                    ParcelFileDescriptor file;
                    long ident = Binder.clearCallingIdentity();
                    try {
                        file = mServices.readFile(uid, path);
                    } finally {
                        Binder.restoreCallingIdentity(ident);
                    }
                    reply.writeNoException();
                    reply.writeTypedObject(file, android.os.Parcelable.PARCELABLE_WRITE_RETURN_VALUE);
                    return true;
                }
                case VdHostProtocol.TX_SEND_WIDGET_UPDATE: {
                    String provider = data.readString();
                    int appWidgetId = data.readInt();
                    String res;
                    long ident = Binder.clearCallingIdentity();
                    try {
                        res = mServices.sendWidgetUpdate(provider, appWidgetId);
                    } finally {
                        Binder.restoreCallingIdentity(ident);
                    }
                    reply.writeNoException();
                    reply.writeString(res);
                    return true;
                }
                case VdHostProtocol.TX_READ_HOME_WALLPAPER: {
                    ParcelFileDescriptor file;
                    long ident = Binder.clearCallingIdentity();
                    try {
                        file = mServices.readHomeWallpaper(uid);
                    } finally {
                        Binder.restoreCallingIdentity(ident);
                    }
                    reply.writeNoException();
                    reply.writeTypedObject(file, android.os.Parcelable.PARCELABLE_WRITE_RETURN_VALUE);
                    return true;
                }
                case VdHostProtocol.TX_ALLOW_APP_OP: {
                    String pkg = data.readString();
                    String op = data.readString();
                    String res;
                    long ident = Binder.clearCallingIdentity();
                    try {
                        res = mServices.allowAppOp(uid, pkg, op);
                    } finally {
                        Binder.restoreCallingIdentity(ident);
                    }
                    reply.writeNoException();
                    reply.writeString(res);
                    return true;
                }
                case VdHostProtocol.TX_ALLOW_NOTIFICATION_LISTENER: {
                    String component = data.readString();
                    String res;
                    long ident = Binder.clearCallingIdentity();
                    try {
                        res = mServices.allowNotificationListener(uid, component);
                    } finally {
                        Binder.restoreCallingIdentity(ident);
                    }
                    reply.writeNoException();
                    reply.writeString(res);
                    return true;
                }
                case VdHostProtocol.TX_SET_OBSCURING_LIMIT: {
                    String pkg = data.readString();
                    String value = data.readString();
                    String res;
                    long ident = Binder.clearCallingIdentity();
                    try {
                        res = mServices.setObscuringOpacityLimit(uid, pkg, value);
                    } finally {
                        Binder.restoreCallingIdentity(ident);
                    }
                    reply.writeNoException();
                    reply.writeString(res);
                    return true;
                }
                case VdHostProtocol.TX_SET_DOUBLE_TAP_WAKE: {
                    String pkg = data.readString();
                    String value = data.readString();
                    String res;
                    long ident = Binder.clearCallingIdentity();
                    try {
                        res = mServices.setDoubleTapWake(uid, pkg, value);
                    } finally {
                        Binder.restoreCallingIdentity(ident);
                    }
                    reply.writeNoException();
                    reply.writeString(res);
                    return true;
                }
                case VdHostProtocol.TX_GRANT_SECURE_SETTINGS: {
                    String pkg = data.readString();
                    String res;
                    long ident = Binder.clearCallingIdentity();
                    try {
                        res = mServices.grantSecureSettings(uid, pkg);
                    } finally {
                        Binder.restoreCallingIdentity(ident);
                    }
                    reply.writeNoException();
                    reply.writeString(res);
                    return true;
                }
                case VdHostProtocol.TX_WATCH_FOREGROUND: {
                    IBinder callback = data.readStrongBinder();
                    long ident = Binder.clearCallingIdentity();
                    try {
                        mServices.watchForeground(callback);
                    } finally {
                        Binder.restoreCallingIdentity(ident);
                    }
                    reply.writeNoException();
                    return true;
                }
                default:
                    return super.onTransact(code, data, reply, flags);
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "call " + code + " failed", e);
            if (reply == null || (flags & FLAG_ONEWAY) != 0) return true;
            // Parcel.writeException() only knows a handful of types; keep the message, not the type.
            RuntimeException out = (e instanceof SecurityException
                    || e instanceof IllegalArgumentException
                    || e instanceof IllegalStateException) ? e : new IllegalStateException(String.valueOf(e));
            reply.writeException(out);
            return true;
        }
    }

    private interface IntCall {
        int run();
    }

    /**
     * Calls into the system as this process, not as the client. In the daemon that changes
     * nothing (the client is another process anyway); in-process it matters when the launcher
     * calls its own stub from a binder thread.
     */
    private static int clearIdentity(IntCall call) {
        long ident = Binder.clearCallingIdentity();
        try {
            return call.run();
        } finally {
            Binder.restoreCallingIdentity(ident);
        }
    }
}

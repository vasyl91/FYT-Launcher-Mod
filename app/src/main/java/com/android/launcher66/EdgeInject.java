package com.android.launcher66;

import android.content.Context;
import android.hardware.input.InputManager;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.MotionEvent;

import java.lang.reflect.Method;

/**
 * Injects a touch on a given display, for the edge handle (see EdgePassRoute), and a press of a key of the system, for
 * the recent apps (GestureActions). The calls are hidden: MotionEvent.setDisplayId (API 29) and
 * InputManager.injectInputEvent. The system uid, which this path is meant for, may call both; anything
 * else fails and the caller falls back, with one log line.
 */
final class EdgeInject {

    private static final String TAG = "EdgeInject";
    private static final int INJECT_INPUT_EVENT_MODE_ASYNC = 0;

    private static boolean sResolved;
    private static Method sSetDisplayId;
    private static Object sInputManager;
    private static Method sInject;
    private static boolean sFailureLogged;

    private EdgeInject() {
    }

    /** Presses and releases a key; false for an app that may not. */
    static boolean key(Context context, int code) {
        if (Process.myUid() != Process.SYSTEM_UID) {
            return false;
        }
        try {
            InputManager input = context.getSystemService(InputManager.class);
            Method inject = InputManager.class.getMethod("injectInputEvent", InputEvent.class, int.class);
            long now = SystemClock.uptimeMillis();
            for (int action : new int[] {KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP}) {
                KeyEvent event = new KeyEvent(now, now, action, code, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
                        KeyEvent.FLAG_FROM_SYSTEM, InputDevice.SOURCE_KEYBOARD);
                if (Boolean.FALSE.equals(inject.invoke(input, event, INJECT_INPUT_EVENT_MODE_ASYNC))) {
                    return false;
                }
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w(TAG, "Key " + KeyEvent.keyCodeToString(code) + " not injected", e);
            return false;
        }
    }

    /** @return whether the event was injected */
    static synchronized boolean inject(MotionEvent event, int displayId) {
        try {
            if (!sResolved) {
                sResolved = true;
                sSetDisplayId = MotionEvent.class.getMethod("setDisplayId", int.class);
                Class<?> im = Class.forName("android.hardware.input.InputManager");
                sInputManager = im.getMethod("getInstance").invoke(null);
                sInject = im.getMethod("injectInputEvent", android.view.InputEvent.class, int.class);
            }
            if (sSetDisplayId == null || sInputManager == null || sInject == null) {
                return false;
            }
            sSetDisplayId.invoke(event, displayId);
            Object ok = sInject.invoke(sInputManager, event, INJECT_INPUT_EVENT_MODE_ASYNC);
            return !(ok instanceof Boolean) || (Boolean) ok;
        } catch (Throwable t) {
            if (!sFailureLogged) {
                sFailureLogged = true;
                Log.w(TAG, "Touch injection on display " + displayId + " failed, the view tree is used", t);
            }
            sSetDisplayId = null;
            return false;
        }
    }
}

package com.android.launcher66;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.UserHandle;

import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowLauncherApps;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the apps publish, as Android gives it to the default launcher: Robolectric starts no shortcut and answers no pin. */
@Implements(LauncherApps.class)
public class ShadowPublishedShortcuts extends ShadowLauncherApps {

    /** The pinned shortcuts by their package. */
    public static final Map<String, List<String>> pinned = new HashMap<>();
    /** The started shortcuts, "package/id". */
    public static final List<String> started = new ArrayList<>();
    /** The shortcuts of the test, so that one can go away. */
    public static final List<ShortcutInfo> published = new ArrayList<>();
    /** The shortcut an app offers for pinning in the answer of ACTION_CREATE_SHORTCUT. */
    public static ShortcutInfo offered;
    public static boolean accepted;

    /** A shadow of the tests is not reset by itself: each one calls this first. */
    public static void reset() {
        pinned.clear();
        started.clear();
        published.clear();
        offered = null;
        accepted = false;
    }

    /** A shortcut an app publishes, there from now on. */
    public static ShortcutInfo publish(String pkg, String id, String name) {
        Context context = new ContextWrapper(RuntimeEnvironment.getApplication()) {
            @Override public String getPackageName() {
                return pkg;
            }
        };
        ShortcutInfo info = new ShortcutInfo.Builder(context, id).setShortLabel(name).setRank(published.size()).build();
        published.add(info);
        return info;
    }

    private void onlyForTheDefaultLauncher() {
        if (!hasShortcutHostPermission()) throw new SecurityException("Caller can't access shortcut information");
    }

    @Implementation
    @Override
    protected boolean hasShortcutHostPermission() {
        return super.hasShortcutHostPermission();
    }

    @Implementation
    @Override
    protected List<ShortcutInfo> getShortcuts(LauncherApps.ShortcutQuery query, UserHandle user) {
        onlyForTheDefaultLauncher();
        String pkg = org.robolectric.util.ReflectionHelpers.getField(query, "mPackage");
        List<ShortcutInfo> found = new ArrayList<>();
        for (ShortcutInfo info : published) if (pkg == null || pkg.equals(info.getPackage())) found.add(info);
        return found;
    }

    @Implementation
    @Override
    protected void pinShortcuts(String pkg, List<String> ids, UserHandle user) {
        onlyForTheDefaultLauncher();
        pinned.put(pkg, ids);
    }

    @Implementation
    @Override
    protected void startShortcut(String pkg, String id, Rect bounds, Bundle options, UserHandle user) {
        onlyForTheDefaultLauncher();
        for (ShortcutInfo info : published) {
            if (info.getPackage().equals(pkg) && info.getId().equals(id)) {
                started.add(pkg + "/" + id);
                return;
            }
        }
        throw new android.content.ActivityNotFoundException("Shortcut could not be started");
    }

    @Implementation
    protected Drawable getShortcutIconDrawable(ShortcutInfo shortcut, int density) {
        return new ColorDrawable(0xFF00FF00);
    }

    @Implementation
    protected LauncherApps.PinItemRequest getPinItemRequest(Intent answer) {
        if (offered == null) return null;
        try {
            Class<?> inner = Class.forName("android.content.pm.IPinItemRequest");
            Object request = Proxy.newProxyInstance(inner.getClassLoader(), new Class<?>[] {inner}, (proxy, method, args) ->
                    switch (method.getName()) {
                        case "getShortcutInfo" -> offered;
                        case "isValid" -> !accepted;
                        case "accept" -> accepted = true;
                        default -> null;
                    });
            return org.robolectric.util.ReflectionHelpers.callConstructor(LauncherApps.PinItemRequest.class,
                    org.robolectric.util.ReflectionHelpers.ClassParameter.from(inner, request),
                    org.robolectric.util.ReflectionHelpers.ClassParameter.from(int.class,
                            LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT));
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }
}

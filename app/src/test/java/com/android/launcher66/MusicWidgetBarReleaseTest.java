package com.android.launcher66;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * LauncherMusicWidget lets go of every view of the bar it bound (LeakCanary on the A55, 2026-11-28: the bar's window,
 * removed, was held through favoriteLayoutTwo). Every field of a View type whose name ends in "Two" (the bar's) is
 * null after releaseBarViews(), so a field added later cannot be forgotten there.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class MusicWidgetBarReleaseTest {

    private static Object bareWidget() throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field theUnsafe = unsafeClass.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        return unsafeClass.getMethod("allocateInstance", Class.class)
                .invoke(theUnsafe.get(null), LauncherMusicWidget.class);
    }

    @Test
    public void everyViewOfTheBarIsLetGo() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        LauncherMusicWidget widget = (LauncherMusicWidget) bareWidget();
        int barFields = 0;
        for (Field field : LauncherMusicWidget.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || !View.class.isAssignableFrom(field.getType())
                    || !field.getName().endsWith("Two")) {
                continue;
            }
            field.setAccessible(true);
            field.set(widget, field.getType().getConstructor(Context.class).newInstance(context));
            barFields++;
        }
        assertTrue("the bar's views are found", barFields >= 11);
        widget.releaseBarViews();
        for (Field field : LauncherMusicWidget.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) && View.class.isAssignableFrom(field.getType())
                    && field.getName().endsWith("Two")) {
                field.setAccessible(true);
                assertNull(field.getName() + " is let go", field.get(widget));
            }
        }
    }
}

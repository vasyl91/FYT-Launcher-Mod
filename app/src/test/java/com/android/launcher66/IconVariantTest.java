package com.android.launcher66;

import static com.android.launcher66.IconThemesTest.drawIcon;
import static com.android.launcher66.IconThemesTest.drainIconLoader;
import static org.junit.Assert.*;

import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.StrictMode;

import com.android.launcher66.settings.Keys;
import com.android.recycler.AppListAdapter;
import com.android.recycler.VerticalAppListAdapter;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowPackageManager;
import org.robolectric.util.ReflectionHelpers;

import java.util.Collections;
import java.util.EnumSet;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = {LauncherStrictMode.Screens.class, IconVariantTest.Filter.class},
        qualifiers = "notnight")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class IconVariantTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private static final String PACK = "example.palette";

    @Implements(value = IconCatalogue.class, isInAndroidSdk = false)
    public static class Filter {
        @Implementation protected static void read(Resources r, String pkg, String name,
                                                    IconCatalogue.Reader reader) throws Exception {
            ReflectionHelpers.callStaticMethod(StrictMode.class, "noteDiskRead");
            var xml = android.util.Xml.newPullParser();
            xml.setInput(new java.io.StringReader("""
                    <resources>
                        <item component="maps.app/.Main" drawable="maps"/>
                        <item drawable="maps_alt"/>
                        <item component="mail.app/.Main" drawable="mail"/>
                    </resources>"""));
            reader.read(xml);
        }
    }

    private static Resources palette(Context app, int mode) {
        Resources base = app.getResources();
        Configuration config = new Configuration(base.getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | mode;
        return new Resources(base.getAssets(), base.getDisplayMetrics(), config) {
            @Override public int getIdentifier(String name, String type, String pkg) {
                return switch (name) { case "maps" -> 1; case "maps_alt" -> 2; case "mail" -> 3; default -> 0; };
            }
            @Override public Drawable getDrawable(int id, Theme theme) {
                ReflectionHelpers.callStaticMethod(StrictMode.class, "noteDiskRead");
                int color = id == 2 ? Color.GREEN : mode == Configuration.UI_MODE_NIGHT_YES ? Color.BLUE : Color.RED;
                Drawable result = new AdaptiveIconDrawable(new ColorDrawable(color), new ColorDrawable(Color.TRANSPARENT));
                result.setChangingConfigurations(android.content.pm.ActivityInfo.CONFIG_UI_MODE);
                return result;
            }
        };
    }

    @Test public void previewsAgreeWithIndependentTargetsAndAlternativesFallBackPerActivity() throws Exception {
        Context context = new ContextWrapper(RuntimeEnvironment.getApplication()) {
            @Override public Context getApplicationContext() { return this; }
            @Override public Context createPackageContext(String pkg, int flags) {
                ReflectionHelpers.callStaticMethod(StrictMode.class, "noteDiskRead");
                assertEquals(PACK, pkg);
                assertEquals(0, flags);
                return this;
            }
            @Override public Context createConfigurationContext(Configuration override) {
                Resources selected = palette(this, override.uiMode & Configuration.UI_MODE_NIGHT_MASK);
                return new ContextWrapper(this) { @Override public Resources getResources() { return selected; } };
            }
        };
        IconThemesTest.installPack(context, PACK, () -> null);
        ShadowPackageManager.resources.put(PACK, palette(context, Configuration.UI_MODE_NIGHT_NO));
        HomePrefs prefs = HomePrefs.of(context);
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).apply();
        var previews = new FutureTask<>(() -> IconVariant.previews(context, PACK));
        ShortcutEditor.later(previews);
        var options = previews.get(10, TimeUnit.SECONDS);
        assertEquals(EnumSet.of(IconVariant.STANDARD, IconVariant.LIGHT, IconVariant.DARK,
                IconVariant.ALTERNATIVE), options.keySet());
        ComponentName maps = new ComponentName("maps.app", "maps.app.Main");
        IconTarget.DRAWER.select(prefs, PACK, IconVariant.LIGHT);
        for (IconVariant variant : new IconVariant[]{IconVariant.DARK, IconVariant.ALTERNATIVE, IconVariant.DARK}) {
            IconTarget.HOME.select(prefs, PACK, variant);
            Drawable home = IconThemes.forView(context, maps, null, IconTarget.HOME);
            Drawable drawer = IconThemes.forView(context, maps, null, IconTarget.DRAWER);
            drainIconLoader();
            assertTrue(drawIcon(options.get(variant).get(0)).sameAs(drawIcon(home)));
            assertEquals(variant == IconVariant.DARK ? Color.BLUE : Color.GREEN, drawIcon(home).getPixel(32, 32));
            assertEquals(Color.RED, drawIcon(drawer).getPixel(32, 32));
        }
        IconTarget.HOME.select(prefs, PACK, IconVariant.ALTERNATIVE);
        Drawable mail = IconThemes.forView(context, new ComponentName("mail.app", "mail.app.Main"), null, IconTarget.HOME);
        drainIconLoader();
        assertEquals(Color.RED, drawIcon(mail).getPixel(32, 32));
        prefs.edit().putBoolean(Keys.USER_LAYOUT, false).apply();
        assertEquals(IconVariant.STANDARD, IconTarget.HOME.variant(prefs));
    }

    @Test public void wakeRebindsBothBarsOnceEvenWhenAppRowsHaveNotChanged() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        ReflectionHelpers.setField(launcher, "mDragController", new DragController(launcher));
        launcher.mWorkspace = new Workspace(launcher, null);
        LauncherAppBars bars = launcher.mAppBars;
        bars.mAppListAdapter = new AppListAdapter(launcher, Collections.emptyList());
        bars.mVerticalAppListAdapter = new VerticalAppListAdapter(launcher, Collections.emptyList());
        int[] counts = new int[2];
        bars.mAppListAdapter.registerAdapterDataObserver(new androidx.recyclerview.widget.RecyclerView.AdapterDataObserver() {
            @Override public void onChanged() { counts[0]++; }
        });
        bars.mVerticalAppListAdapter.registerAdapterDataObserver(new androidx.recyclerview.widget.RecyclerView.AdapterDataObserver() {
            @Override public void onChanged() { counts[1]++; }
        });
        launcher.mPaused = true;
        launcher.mDeviceWake.scheduleWidgetBarWakeRefresh("wake");
        var main = Shadows.shadowOf(android.os.Looper.getMainLooper());
        main.idleFor(LauncherWake.WIDGET_BAR_WAKE_REFRESH_DELAY_MS, TimeUnit.MILLISECONDS);
        assertArrayEquals(new int[]{0, 0}, counts);
        launcher.mPaused = false;
        launcher.mDeviceWake.scheduleWidgetBarWakeRefresh("onResume");
        launcher.mDeviceWake.scheduleWidgetBarWakeRefresh("userPresent");
        main.idleFor(LauncherWake.WIDGET_BAR_WAKE_REFRESH_DELAY_MS, TimeUnit.MILLISECONDS);
        assertArrayEquals(new int[]{1, 1}, counts);
    }
}

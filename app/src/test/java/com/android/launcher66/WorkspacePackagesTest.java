package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.CursorWindow;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.FutureTask;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class WorkspacePackagesTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final String PKG = "example.workspace";
    private static final ComponentName MAIN = new ComponentName(PKG, PKG + ".Main");
    private static final ComponentName OTHER = new ComponentName(PKG, PKG + ".Other");

    private final PackageManager manager = RuntimeEnvironment.getApplication().getPackageManager();

    private void install(ComponentName name) {
        shadowOf(manager).addActivityIfNotPresent(name).exported = true;
        IntentFilter filter = new IntentFilter(Intent.ACTION_MAIN);
        filter.addCategory(Intent.CATEGORY_LAUNCHER);
        shadowOf(manager).addIntentFilterForActivity(name, filter);
    }

    private static WorkspaceScreensPreload.Screens screenRows(Long... pairs) {
        try (android.database.MatrixCursor c = new android.database.MatrixCursor(new String[]{"_id", "screenRank"})) {
            for (int i = 0; i < pairs.length; i += 2) c.addRow(new Object[]{pairs[i], pairs[i + 1]});
            return WorkspaceScreensPreload.readRows(c);
        }
    }

    @Test public void onlyCompleteScreenOrdersCanSkipTheRepairQuery() {
        WorkspaceScreensPreload.Screens valid = screenRows(6L, 0L, 1L, 1L, 8L, 2L);
        org.junit.Assert.assertTrue(valid.canonical());
        org.junit.Assert.assertArrayEquals(new long[] {6, 1, 8}, valid.ids());
        org.junit.Assert.assertFalse(screenRows(1L, 0L, 1L, 1L).canonical());
        org.junit.Assert.assertFalse(screenRows(1L, 0L, 2L, 0L).canonical());
        org.junit.Assert.assertFalse(screenRows(1L, 0L, 2L, 2L).canonical());
        org.junit.Assert.assertFalse(screenRows(-1L, 0L).canonical());
        org.junit.Assert.assertFalse(screenRows(null, 0L).canonical());
        org.junit.Assert.assertFalse(screenRows(1L, null).canonical());
    }

    @Test public void drawerDiscardsAnEarlyAnswerAfterAPackageBroadcast() throws Exception {
        install(MAIN);
        FutureTask<WorkspacePackages.DrawerInstalls> query =
                new FutureTask<>(() -> WorkspacePackages.DrawerInstalls.read(manager, 7));
        new Thread(query).start();
        WorkspacePackages.DrawerInstalls snapshot = query.get();
        assertNotNull(snapshot.current(7).get(PKG));
        // Even a replacement with an unchanged path needs another query.
        assertNull(snapshot.current(8));
    }

    @Test public void drawerCanUseTheOrderedHomeQueryOnlyWithUnchangedPackagesAndConfiguration() {
        WorkspacePackages load = new WorkspacePackages(manager);
        install(MAIN);
        load.preloadLaunchers();
        var config = new android.content.res.Configuration();
        assertNull(load.drawerActivities(7, 0, config));
        for (int i = 0; i < LauncherModel.BULK_INSTALL_MIN_ACTIVITIES; i++) {
            install(new ComponentName(PKG, PKG + ".Entry" + i));
        }
        load = new WorkspacePackages(manager);
        int count = load.preloadLaunchers();
        int sequence = WorkspacePackages.changeSequence(manager);
        assertNull(load.drawerActivities(7, -1, config));
        var snapshot = load.drawerActivities(7, sequence, config);
        assertNotNull(snapshot);
        List<ResolveInfo> list = snapshot.current(manager, 7, config);
        assertEquals(count, list.size());
        var intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> expected = manager.queryIntentActivities(intent, 0);
        for (int i = 0; i < count; i++) assertEquals(expected.get(i).activityInfo.name, list.get(i).activityInfo.name);
        assertNull(snapshot.current(manager, 8, config));
        assertEquals("broadcast", snapshot.miss(manager, 8, config));
        var changed = new android.content.res.Configuration(config);
        changed.mcc = 260;
        assertEquals("configuration", snapshot.miss(manager, 7, changed));
        assertNull(snapshot.current(manager, 7, changed));
        var env = LauncherModel.widgetConfiguration(RuntimeEnvironment.getApplication());
        var measured = load.drawerActivities(7, sequence, config, env);
        changed.mnc = 2;
        assertNull(measured.miss(manager, 7, changed, env));
        assertEquals(260, changed.mcc);
        assertNull(measured.miss(manager, 7, config, env));
        assertNotNull(measured.miss(manager, 8, changed, env));
        assertNotNull(measured.miss(manager, 7, changed, null));
        var night = new android.content.res.Configuration(changed);
        night.uiMode ^= android.content.res.Configuration.UI_MODE_NIGHT_YES;
        assertNotNull(measured.miss(manager, 7, night, env));
        night = new android.content.res.Configuration(changed);
        night.setLocale(java.util.Locale.JAPAN);
        assertNotNull(measured.miss(manager, 7, night, env));
        shadowOf(manager).addChangedPackage(sequence, PKG);
        assertEquals("system packages changed", measured.miss(manager, 7, changed, env));
        assertEquals("system packages changed", snapshot.miss(manager, 7, config));
        assertNull(snapshot.current(manager, 7, config));
    }

    @Test public void cachedCollationKeepsTheLocaleOrderAndStableTiesForOneSort() {
        HashMap<Object, CharSequence> labels = new HashMap<>();
        ArrayList<ResolveInfo> apps = new ArrayList<>();
        for (String title : List.of("Zebra", "a", "App", "App", "\u017baba", "A", "\u00c4", "A\u0308")) {
            ResolveInfo info = new ResolveInfo();
            info.activityInfo = new android.content.pm.ActivityInfo();
            info.activityInfo.packageName = PKG;
            info.activityInfo.name = "Activity" + apps.size();
            labels.put(LauncherModel.getComponentNameFromResolveInfo(info), title);
            apps.add(info);
        }
        Collator collator = Collator.getInstance();
        ArrayList<ResolveInfo> expected = new ArrayList<>(apps);
        expected.sort((a, b) -> collator.compare(labels.get(LauncherModel.getComponentNameFromResolveInfo(a)),
                labels.get(LauncherModel.getComponentNameFromResolveInfo(b))));
        apps.sort(new LauncherModel.ShortcutNameComparator(manager, labels));
        assertEquals(expected, apps);

        ResolveInfo changed = apps.get(apps.size() - 1);
        labels.put(LauncherModel.getComponentNameFromResolveInfo(changed), "");
        apps.sort(new LauncherModel.ShortcutNameComparator(manager, labels));
        assertSame(changed, apps.get(0));
    }

    @Test public void finalDrawerOrderReusesOnlyMatchingTitlesAndBreaksTiesByComponent() {
        DrawerLabelKeys keys = new DrawerLabelKeys();
        keys.key("Earlier title");
        List<AppInfo> apps = new ArrayList<>();
        for (String title : List.of("Zulu", " App ", "App", "Alfa", "Zebra")) {
            AppInfo app = new AppInfo();
            app.title = title;
            app.componentName = new ComponentName(PKG, "Activity" + (8 - apps.size()));
            apps.add(app);
        }
        ArrayList<AppInfo> expected = new ArrayList<>(apps);
        expected.sort(LauncherModel.getAppNameComparator());
        apps.sort(keys::compareApps);
        assertEquals(expected, apps);
        assertEquals(5, keys.size());
    }

    @Test public void barUsesOnlyCurrentPositivePackageAnswers() {
        install(MAIN);
        WorkspacePackages load = new WorkspacePackages(manager);
        load.preloadLaunchers();
        WorkspacePackages.Enabled startup = load.enabledPackages(3);
        org.junit.Assert.assertTrue(startup.contains(PKG, 3));
        org.junit.Assert.assertFalse(startup.contains(PKG, 4));
        org.junit.Assert.assertFalse(startup.contains("no.launcher", 3));
    }

    @Test public void widgetMetadataUsesTheManagerConfigurationAcrossWindowOverrides() {
        var app = RuntimeEnvironment.getApplication();
        var override = new android.content.res.Configuration();
        override.screenWidthDp = 501;
        override.screenHeightDp = 320;
        android.content.Context window = app.createConfigurationContext(override);
        org.junit.Assert.assertNotEquals(app.getResources().getConfiguration(), window.getResources().getConfiguration());
        assertEquals(LauncherModel.widgetConfiguration(app), LauncherModel.widgetConfiguration(window));
    }

    @Test public void metadataAndTheLauncherQueryAreSharedOnlyWithinOneLoad() {
        install(MAIN);
        install(OTHER);
        WorkspacePackages load = new WorkspacePackages(manager);
        WorkspacePackages.Activity first = load.lookup(MAIN);
        assertEquals(ItemValidity.Verdict.SHOW, first.verdict(true).verdict);
        assertNotNull(first.info);
        assertNotNull(first.launcher);
        assertSame(first, load.lookup(MAIN));
        assertSame(first.info, load.lookup(OTHER).info);
        assertNotSame(first.launcher, load.lookup(OTHER).launcher);
        // Add an activity while the first load is still reading the original launcher list.
        ComponentName added = new ComponentName(PKG, PKG + ".Added");
        install(added);
        assertSame(first.launcher, load.resolve(Intent.makeMainActivity(MAIN), first));
        assertNull(load.lookup(added).launcher);
        assertNotNull(new WorkspacePackages(manager).lookup(added).launcher);
    }

    @Test public void theWorkspaceUsesOneIndexAndChecksPackagesWhichAppearedLater() {
        install(MAIN);
        WorkspacePackages load = new WorkspacePackages(manager);
        load.preloadLaunchers();
        install(OTHER);
        assertNotNull(load.lookup(MAIN).launcher);
        assertNull(load.lookup(OTHER).launcher);
        ComponentName later = new ComponentName("example.later", "example.later.New");
        install(later);
        assertNotNull(load.lookup(later).launcher);
        assertNotNull(new WorkspacePackages(manager).lookup(OTHER).launcher);
    }

    private final ArrayList<ComponentName> preferred = new ArrayList<>();

    private Runnable prepareReadAhead(WorkspacePackages load) {
        ArrayList<Runnable> jobs = new ArrayList<>();
        try (CursorWindow window = new CursorWindow("favorites")) {
            window.setNumColumns(2);
            String intent = Intent.makeMainActivity(MAIN).toUri(0);
            String missing = Intent.makeMainActivity(OTHER).toUri(0);
            for (String value : new String[]{missing, "#Intent;bad", intent, intent}) {
                window.allocRow();
                int row = window.getNumRows() - 1;
                window.putLong(LauncherSettings.Favorites.ITEM_TYPE_APPLICATION, row, 0);
                window.putString(value, row, 1);
            }
            load.preloadInstalls(window, 0, 1, jobs::add, preferred::addAll);
        }
        assertEquals(1, jobs.size());
        return jobs.get(0);
    }

    @Test public void evenTheFirstRowIsPrioritizedBeforePackageReadAhead() {
        install(MAIN);
        install(OTHER);
        WorkspacePackages load = new WorkspacePackages(manager);
        load.preloadLaunchers();
        try (CursorWindow window = new CursorWindow("favorites")) {
            window.setNumColumns(2);
            for (ComponentName target : new ComponentName[]{OTHER, MAIN, MAIN, MAIN}) {
                window.allocRow();
                int row = window.getNumRows() - 1;
                window.putLong(LauncherSettings.Favorites.ITEM_TYPE_APPLICATION, row, 0);
                window.putString(Intent.makeMainActivity(target).toUri(0), row, 1);
            }
            load.preloadInstalls(window, 0, 1, Runnable::run, names -> {
                preferred.addAll(names);
                load.finishReadAhead();
            });
        }
        assertEquals(OTHER, preferred.get(preferred.size() - 1));
        shadowOf(manager).removePackage(PKG);
        assertNull(load.lookup(MAIN).info);
    }

    @Test public void widgetMetadataIgnoresOnlyTheNetworkCodesWithTheSameAssetsAndMetrics() {
        var resources = RuntimeEnvironment.getApplication().getResources();
        var config = new android.content.res.Configuration(resources.getConfiguration());
        var initial = new LauncherModel.WidgetConfig(config, resources.getAssets(), 420, 2.625f, 2.625f);
        config.mcc = 260;
        config.mnc = 6;
        assertEquals(initial, new LauncherModel.WidgetConfig(config, resources.getAssets(), 420, 2.625f, 2.625f));
        assertEquals(260, config.mcc);
        assertEquals(6, config.mnc);
        org.junit.Assert.assertNotEquals(initial, new LauncherModel.WidgetConfig(config, null, 420, 2.625f, 2.625f));
        org.junit.Assert.assertNotEquals(initial,
                new LauncherModel.WidgetConfig(config, resources.getAssets(), 480, 3f, 3f));
        config.uiMode ^= android.content.res.Configuration.UI_MODE_NIGHT_YES;
        org.junit.Assert.assertNotEquals(initial,
                new LauncherModel.WidgetConfig(config, resources.getAssets(), 420, 2.625f, 2.625f));
    }

    @Test public void widgetInfoIsOnlyForItsValidatedBindingAndEnvironment() {
        var provider = new android.appwidget.AppWidgetProviderInfo();
        provider.provider = MAIN;
        var config = LauncherModel.widgetConfiguration(RuntimeEnvironment.getApplication());
        var initial = new LauncherModel.InitialProvider(12, provider, 3, 4, config);
        var item = new LauncherAppWidgetInfo(12, MAIN);
        assertSame(provider, initial.current(item, 3, 4, config));
        assertNull(initial.current(new LauncherAppWidgetInfo(11, MAIN), 3, 4, config));
        assertNull(initial.current(new LauncherAppWidgetInfo(12, OTHER), 3, 4, config));
        assertNull(initial.current(item, 4, 4, config));
        assertNull(initial.current(item, 3, 5, config));
        var changed = new android.content.res.Configuration(config.qualifiers());
        changed.screenWidthDp++;
        assertNull(initial.current(item, 3, 4, new LauncherModel.WidgetConfig(changed, config.assets(),
                config.densityDpi(), config.density(), config.scaledDensity())));
        provider.provider = null;
        assertNull(initial.current(item, 3, 4, config));
    }

    @Test public void readAheadUsesOnlyCopiedRowsAndDoesNotOutliveTheLoad() throws Exception {
        install(MAIN);
        WorkspacePackages load = new WorkspacePackages(manager);
        load.preloadLaunchers();
        FutureTask<Void> job = new FutureTask<>(prepareReadAhead(load), null);
        new Thread(job).start();
        job.get();
        assertEquals(java.util.List.of(MAIN, MAIN), preferred);
        // The helper finished after the cursor closed, before the loader asked for the first icon.
        shadowOf(manager).removePackage(PKG);
        assertNotNull(load.lookup(MAIN).info);
        assertEquals(ItemValidity.Verdict.SHOW, load.lookup(MAIN).verdict(true).verdict);
        PackageInfo replacement = new PackageInfo();
        replacement.packageName = PKG;
        replacement.lastUpdateTime = load.lookup(MAIN).info.lastUpdateTime + 1;
        shadowOf(manager).installPackage(replacement);
        install(MAIN);
        assertEquals(replacement.lastUpdateTime, new WorkspacePackages(manager).lookup(MAIN).info.lastUpdateTime);
    }

    @Test public void onlyReadyExactRowsCanHandOffAnIntentAndDuplicatesRemainIndependent() throws Exception {
        install(MAIN);
        WorkspacePackages load = new WorkspacePackages(manager);
        load.preloadLaunchers();
        Runnable task = prepareReadAhead(load);
        String uri = Intent.makeMainActivity(MAIN).toUri(0);
        assertNull(load.takeIntent(2, uri)); // The loader cannot wait for the worker.
        FutureTask<Void> job = new FutureTask<>(task, null);
        new Thread(job).start();
        job.get();
        assertNull(load.takeIntent(0, Intent.makeMainActivity(OTHER).toUri(0)));
        assertNull(load.takeIntent(1, "#Intent;bad"));
        assertNull(load.takeIntent(2, Intent.makeMainActivity(MAIN).putExtra("id", 1).toUri(0)));
        assertNull(load.takeIntent(4, uri));
        Intent first = load.takeIntent(2, uri);
        assertNotNull(first);
        assertNull(load.takeIntent(2, uri));
        first.setComponent(OTHER);
        Intent second = load.takeIntent(3, uri);
        assertNotNull(second);
        assertNotSame(first, second);
        assertEquals(MAIN, second.getComponent());
    }

    @Test public void copiedRowsKeepCursorPositionsAndExtrasOnlyForTheCurrentLoad() {
        install(MAIN);
        WorkspacePackages load = new WorkspacePackages(manager);
        load.preloadLaunchers();
        String uri = Intent.makeMainActivity(MAIN).putExtra("page", 42).toUri(0);
        try (CursorWindow window = new CursorWindow("favorites")) {
            window.setNumColumns(2);
            for (int i = 0; i < 6; i++) {
                window.allocRow();
                window.putLong(i == 0 || i == 2 ? LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT
                        : LauncherSettings.Favorites.ITEM_TYPE_APPLICATION, i, 0);
                window.putString(" " + uri + " ", i, 1);
            }
            load.preloadInstalls(window, 0, 1, Runnable::run, preferred::addAll);
        }
        assertNull(load.takeIntent(0, uri));
        assertNull(load.takeIntent(2, uri));
        assertEquals(42, load.takeIntent(5, uri).getIntExtra("page", -1));
        load.finishReadAhead();
        assertNull(load.takeIntent(3, uri));
    }

    @Test public void aStoppedReadAheadDoesNotCachePackageAnswers() {
        install(MAIN);
        WorkspacePackages load = new WorkspacePackages(manager);
        load.preloadLaunchers();
        Runnable task = prepareReadAhead(load);
        load.finishReadAhead();
        task.run();
        assertEquals(0, preferred.size());
        shadowOf(manager).removePackage(PKG);
        assertNull(load.lookup(MAIN).info);
    }

    @Test public void aRenamedActivityOnlyRepairsAnAppIconAndTheNewTargetIsValidated() {
        install(MAIN);
        WorkspacePackages load = new WorkspacePackages(manager);
        WorkspacePackages.Activity missing = load.lookup(OTHER);
        assertEquals(ItemValidity.Verdict.HIDE, missing.verdict(false).verdict);
        assertEquals(ItemValidity.Verdict.MEND, missing.verdict(true).verdict);
        assertEquals(MAIN, missing.replacement);
        assertEquals(ItemValidity.Verdict.SHOW, load.lookup(missing.replacement).verdict(false).verdict);
    }

    @Test public void aHiddenPackageIsRetriedOnTheNextLoadAndAnExplicitActivityStillWorks() {
        WorkspacePackages load = new WorkspacePackages(manager);
        assertEquals(ItemValidity.Verdict.HIDE, load.lookup(MAIN).verdict(true).verdict);
        shadowOf(manager).addActivityIfNotPresent(MAIN).exported = true;
        WorkspacePackages.Activity explicit = new WorkspacePackages(manager).lookup(MAIN);
        assertNull(explicit.launcher);
        assertEquals(ItemValidity.Verdict.SHOW, explicit.verdict(false).verdict);
    }
}

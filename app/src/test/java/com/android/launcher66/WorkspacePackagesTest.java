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
import android.database.CursorWindow;

import java.util.ArrayList;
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
            load.preloadInstalls(window, 0, 1, jobs::add);
        }
        assertEquals(1, jobs.size());
        return jobs.get(0);
    }

    @Test public void readAheadUsesOnlyCopiedRowsAndDoesNotOutliveTheLoad() throws Exception {
        install(MAIN);
        WorkspacePackages load = new WorkspacePackages(manager);
        load.preloadLaunchers();
        FutureTask<Void> job = new FutureTask<>(prepareReadAhead(load), null);
        new Thread(job).start();
        job.get();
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

    @Test public void aStoppedReadAheadDoesNotCachePackageAnswers() {
        install(MAIN);
        WorkspacePackages load = new WorkspacePackages(manager);
        load.preloadLaunchers();
        Runnable task = prepareReadAhead(load);
        load.finishReadAhead();
        task.run();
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

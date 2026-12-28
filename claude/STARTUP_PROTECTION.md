# Launcher startup is read-only during other work

**Owner instruction · 2026-12-22 · applies to local and cloud sessions, all devices and build variants.**
Preserve the complete startup path while the owner tests it. Only a new, explicit owner request
to change a specific part of startup can open that part. A feature request, cleanup, older brief,
failing test, merge conflict or apparent performance win grants no such permission. Keep Shizuku
untouched. This rule also covers work delegated to another session.

## Before the first edit

1. Record the starting revision and existing changes with `git rev-parse HEAD` and
   `git status --short`. Read this file before planning. If a class mentioned here is absent,
   check the branch and revision. Preserve the boundary even in an older checkout. Never
   recreate a missing optimization from these notes or replace a newer file with an older one.
2. Trace the proposed change backwards to every caller. Include constructors, field and static
   initializers, manifest components, resource inflation, preference listeners, package broadcasts,
   delayed callbacks, workers and shared caches. A new file called from startup is in scope too.
3. If any path below could run differently, consume more resources or change order, **leave that
   part unmodified**. Name the file, caller and risk in the report. Continue only independent work.
   While the owner is away, leave the conflict outstanding. Do not prepare a workaround in another
   module, enable it behind a flag, weaken a test or silently pick a side in a merge.
4. An unrelated feature can use an existing interaction that runs exclusively after a deliberate
   user action. Verify that opening Home, restoring state, a boot or a broadcast cannot invoke
   that interaction. In a shared file, limit the diff to that isolated method. Avoid file-wide
   formatting, import sorting, moves and automated rewrites. When unsure, skip the edit.

## What counts as startup

The boundary runs from process and provider creation to a stable, populated Home, usable drawer
and ready panes. It includes first use of deferred views, retries, teardown and re-entry after
unlock, activity recreation or a cancelled load. Completion of `onCreate`, a first draw or
`finishBindingItems` alone does not end this boundary. A detached worker can delay the UI through
CPU contention, the package manager, asset locks, memory pressure or GC.

Paths below are relative to `app/src/main/java/com/android/launcher66/` unless noted.
`U/` means `app/src/main/java/com/syu/util/`. Names identify existing code to protect.
The times and thresholds below document current safeguards. Do not retune them.

### 1. Process, unlock and the first visible frame

- Protect the manifests, `launcherDirectBoot` in `app/build.gradle.kts`, launch themes, window
  backgrounds, wallpaper resources and initial layouts. Direct Boot for the Home activity stays
  debug-only. Do not add providers, automatic library initialization, launch receivers or eager
  singletons. Preserve the separate wallpaper picker process, crash guard and StrictMode.
- `LauncherApplication.onCreate`, `DirectBootPlan`, `Launcher.startHandOff/checkHandOff/handOff`
  and `LockedHomeView` keep wallpaper visible while locked. Before unlock, no credential-encrypted
  preferences, database, app files, widgets or full model initialization, even at class load.
  Keep the unlock receiver race checks, shown/drawn tracking, keyguard and user-present checks,
  replacement draw and timeout paths. Removing the old window early can expose a black screen.
  Do not force Home to the front over an app the user opened.
- Preserve exactly-once completion via `completeStartAfterUnlock` and `runFullStart`, including
  the case without a wallpaper-only activity and the already-unlocked FYT path. Preserve early
  preference, class, screen and icon reads on their workers. No waiting for warm-up on main.
- In `Launcher.onCreate` keep model startup, restore and `runAfterFirstFrame` ordering. The
  pre-draw callback posts work once, with a 1000 ms fallback when hidden. Preserve conditions
  for starting the widget host, registering clocks and receivers, and their lifecycle checks.
  `HomeReceivers` serializes registration and removal. Stopping silences old deliveries at once.
  Keep `LauncherAppState` model observers and package filters ordered before the first load.

### 2. Workspace data, binding and shortcut batches

- Protect `LauncherProvider`, `WorkspaceScreensPreload`, `WorkspaceScreenPlan`, `LauncherModel.LoaderTask`,
  `Launcher` binding callbacks, `WorkspaceLoadWatch` and reload recovery. Keep the one-use snapshot,
  write invalidation, ID and rank validation, database repair, row validation and package read-ahead.
  No new database reads, schema migrations, preference writes, scans or observer reloads on startup.
- The stored page maps to a screen ID, including user page `-302`. Keep fresh custom Home separate
  from warm or restored state. Clear, plan and build screen containers in one main-loop turn.
  Bind the selected page and hotseat first. Register folders once, including on an empty start
  page. Preserve the special case that requests its frame during setup. Do not preinflate pages
  that binding will discard or build the contents of every closed folder.
- `DeferredHandler.yieldToFrame` preserves queue order through a frame and resumes after traversal,
  with a 250 ms fallback. Keep the separate loader wait bound of 2500 ms, the idle path and
  warm synchronous bind. Neither the main thread nor the queue lock may wait for a worker.
  Keep the first off-screen shortcut batch on its own queue turn after the start page signal.
  The signal releases the drawer worker before informing Home about the page frame.
  Callbacks run outside the queue lock and must still belong to the current loader and activity.
- `ITEMS_CHUNK` stays at six. Cold non-FYT off-screen batches can take at most one extra queued
  batch, only if it is next, from the same load, plain desktop shortcuts only, no frame pending,
  and less than 3 ms elapsed. Preserve checks before and after each batch, cancellation, pause
  and resume. Do not drain the queue, reorder widgets or turn the batch loop into one callback.
- `Workspace`, `PagedView`, `CellLayout` and `ShortcutAndWidgetContainer` control measurement.
  Preserve the 64 ms fallback for grouped layout requests. During shortcut binding only an
  attached, laid-out, stationary workspace outside transitions can skip measuring a hidden,
  unchanged grid. Both exact specs and dimensions must match. A dirty grid or child container,
  current page, first layout, scroll or state change keeps normal measurement. No blanket layout
  suppression. Preserve grid geometry, bar insets, orientation and hotseat placement.
  Cancel the redundant 64 ms timer only after a measure and layout cover the pending batch
  and every page and shortcut container is clean. A new hidden batch resets this evidence.

### 3. App drawer, package state, icons and folders

- `WorkspacePackages`, `LauncherApplication` and `LauncherModel` may reuse the complete ordered
  launcher query once for a cold non-FYT list of at least 100 activities. Keep the unlock package
  sequence, `getChangedPackages` check, local package generation, configuration recheck and
  fresh-query fallback. A pending broadcast can arrive late. Invalidate on replacement even at
  the same APK path. Preserve per-package locks, exact activity and alias matching, install stamps,
  original ordering, locale-specific sort keys and the component tie-break. Only the loader may
  join the install metadata helper after the page wait and activity validation.
  A change limited to MCC/MNC permits reuse of activity descriptors only with matching assets,
  display metrics and remaining qualifiers. Check again after the package service returns.
  Retain the normal resource, title, install path, icon and locale validation.
- `LauncherModel.DrawerDelivery` belongs to one loader. A ready list can be consumed once without
  waiting, around off-screen batches, before off-screen widgets, around final binding or between
  custom pages. A hidden drawer may skip the pre-check on the last of multiple batches. A visible
  or opening drawer has priority. Keep the regular queue entry, deferred grid refresh and final
  `finishBindingApplications` work. Preserve both `AppsCustomizePagedView` and `AppsVerticalView`
  paths, including bound icons during tab swipes. Do not trigger another full bind on open.
- `AppIconDiskCache`, `IconCache`, `WorkspaceIcons`, `IconThemes`, `IconPackDiskCache` and `IconStyle`
  have different lifetimes. Keep bounded preload, one-load reuse, worker-only disk access,
  invalidation for install, component, locale, skin, edit, source generation, density, offsets and
  dimensions as applicable. Preserve live clock rendering, custom images, missing pack entries,
  `AdaptiveIconContrast` and `IconShapeFit`. Do not hard-code individual apps or cache a live clock.
- Keep Home first in the unlock decoder and retain the early group of up to 48 icons.
  `AppIconDiskCache.DrawerTail` runs on the existing worker after PNG decoding, only on eligible
  large lists after the page frame. The forward loader never waits for the tail. Preserve the
  16-entry separation, 48-render cap, remaining memory budget, validation and cancellation.
- For eligible square sRGB ARGB_8888 bitmaps up to 512 px, the worker keys shaped images by
  actual pixel content, size, density and shape. Preserve shared 16 MiB disk and 4 MiB memory
  budgets for shaped images, checks on decode and fallback rendering. No hashing or PNG I/O on UI.
- `FolderIcon`, `Folder` and `FolderInfo` keep closed previews separate from first opening and
  editing. Preserve `DrawerFolderCopy` independence, original order, names, per-item edits, Home
  styling, preview invalidation and rejection of stale async results after a view is rebound.

### 4. Widgets, bars and deferred work

- `WidgetHostId.ID` stays 0 across launches. Keep `LauncherAppWidgetHost` early-bind fallback,
  `WidgetBootRefresh`, once-per-boot refresh, widget reuse and provider lookup rules. Keep widget
  picker sorting deferred with its 30 s fallback and early user-open path. Preserve music widget
  sizing, page placement and the final binding callback after all widgets.
- `LauncherAppBars`, `BarLayoutPrefs`, `BarIconBatch`, `PersistentBarWindow` and `SystemBars` must
  preserve measured capacity, pending changes, cached geometry, stable signatures and reuse of
  unchanged views. Do not rebuild on partial app counts, replay the 500 ms fallback after success,
  flash icons, or publish redundant layout changes between batches. Keep the bounded 250 ms
  publication delay. `holdStyleUntilStable` keeps status bar colour and icon tint stable until
  Home has bound its widgets, with a 15 s fallback. Do not recolour at the first page frame.
- `StartupShortcuts` coordinates stats and the legacy pane path during off-screen binding. Preserve
  its bounded waits, end-of-batch release and cancellation on teardown. Neither the legacy timeout
  nor host availability can bypass the cold Home gates below. Preserve service, capture clock,
  receiver and worker lifetimes. Never add a startup job by posting it with an arbitrary delay.

### 5. Device selection, PiP and Shizuku

- Preserve `DeviceIdentity`, `FytPlatform` and `LauncherApplication.isFytDevice()`. Keep `com.syu.ms`
  connection, reconnect and module callbacks FYT-only. Do not remove them based on phone logs.
  Keep existing chipset rules, package-based media detection, compatibility checks, privileged
  host selection and fallback paths. Preserve the FYT 7862 and 7870 differences.
- Leave Shizuku binding, authorization, retries, service, protocol and callbacks untouched.
  Protect `LauncherPipStarter`, `DrawerPipGate`, `U/WindowUtil`, `U/WindowHost*`, `U/ColdPaneCover`
  and the host interfaces in `vdhost/`. Preserve pending, cancelled and delayed starts, drawer
  visibility and generation checks, pause and destruction checks, host arrival, latest geometry,
  watchdog and the distinction between ordinary, forced and pinned PiP.
- `PipStartupCoordinator` belongs to the first non-FYT Home with a custom layout and enabled PiP.
  Keep listening for host changes from CP0. Start intent preparation after the first frame (CP1),
  record the start page after traversal (CP2) and submit visible-first artwork after shortcuts
  (CP3). CP4 follows widget binding and another frame. Its 300 ms fallback rechecks the layout,
  activity and visibility. CP5 rechecks pending work after the drawer update. A slow drawer must
  never hold the first pane. CP7 can arrive at any time. A permission or a binding attempt alone
  cannot substitute for an attached provider or the launcher's own system privileges.
- Route automatic cold requests through the same gate before claiming a rebuild. Recheck before
  constructing windows, including after a boot wait. Keep Dual as one group and choose the
  current page again before each opening. At CP6 preserve the frame monitor, the 150 ms smooth
  interval and the 2 s safety limit. Pause the queue across provider loss and discard obsolete
  continuations on teardown. Keep the system, module and Shizuku priority and binding rules.
- Cold launch covers share one background icon and plate-colour read per package. A miss shows
  the configured background immediately. Only fill the original live child for the same package.
  Keep transparent covers free of icon queries and preserve package invalidation.
- For a cold hosted pane on non-FYT, `WindowHostSplash.dismissColdWhenReady` distinguishes surface
  creation, app launch, task visibility and a readable buffer. Keep the asynchronous 1×1 PixelCopy
  status check, stable task checks, protected-surface fallback, no-data retry, generation and
  request tokens. Black is a valid pixel. A late reply must never uncover a replacement pane.
  Keep the missing-host, launch and frame limits and the overall 20 s ceiling before fade.
  FYT, swaps and divider drags retain their separate paths.

## Before handing back unrelated work

- Review `git diff`, `git diff --cached`, new files and the complete task diff from the recorded
  starting revision, including moved files and generated resources. Check transitive callers again.
  Never stage unrelated local changes or overwrite the owner's work. Keep this rule and its imports.
- Preserve startup logs, trace sections, debug counters and tests. Existing coverage includes
  `StorageAtClassLoadTest`, `LockedHandOffTest`, `DirectBootPlanTest`, `WorkspaceStartupTest`,
  `WorkspacePackagesTest`, `DeferredHandlerTest`, `StartupShortcutsTest`, `LoadTimesTest`,
  `AppIconDiskCacheTest`, `IconPackDiskCacheTest`, `DrawerFolderCopyTest`, `WidgetBootRefreshTest`,
  `InitialBarCapacityTest`, `FytPlatformTest`, `ColdPaneCoverTest`, `DrawerSurfaceTest`,
  `PipStartupCoordinatorTest`, `HomeWindowSwipeTest`, `PaneLaunchSequenceTest` and `WindowHostSplashTest`.
  A green build cannot demonstrate unchanged physical reboot times.
- Report the isolated scope, checks performed and any excluded work. Keep the owner's measurements
  comparable. Use the same loader and uptime origin at wallpaper handoff. Distinguish first frame,
  start screen bound, page frame wait ended, workspace loaded, bind finished, batch gaps, drawer
  list ready, drawer wait, actual icon draw and PiP buffer readiness. Overlapping durations cannot
  be added. Preserve `reusedPages`, `activitiesReused`, `Reused shaped bitmap`, `shortcutRenderCpu`,
  `Home.bindWidget` with `cpuMs` and `Cold cover` reasons. The device checks in
  [PROJECT_STATE.md](PROJECT_STATE.md) are for the owner. They are not a change request.

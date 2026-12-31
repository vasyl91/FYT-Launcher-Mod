# Architecture

**Owner restriction, 2026-12-22.** [Protect launcher startup](STARTUP_PROTECTION.md) before
working on any feature. The paths below include shared code and deferred work.

State of `a654c0d60` (2026-11-16, after round 16), with what rounds 17 to 29 added (up to `77f440135`, 2026-11-27)
written in by each round where it changed something. Everything here was checked in the code [V] unless it is
tagged otherwise.
The reasons behind the design are in `DECISIONS.md`; this file says what exists and where.
Abbreviations used in paths below:

- `L/` = `app/src/main/java/com/android/launcher66/`
- `S/` = `L/settings/`
- `U/` = `app/src/main/java/com/syu/util/`
- `C/` = `app/src/main/java/com/fyt/car/`

The class Javadoc is the detailed reference; this file is the map.

## 1. Repository layout

| Path | What it is |
|---|---|
| `app/` | The launcher. Main code is under `app/src/main/java`: about 1,900 Java and 9 Kotlin files. |
| `app/src/system/AndroidManifest.xml` | The `system` flavor's manifest: `android:sharedUserId="android.uid.system"` and the launcher permissions it defines. |
| `app/src/{debug,release}/` | `LeakCanaryInit` (LeakCanary is debug only). In debug also `AndroidManifest.xml` with `LeakCanaryDumpFileProvider` (LeakCanary's file provider, reading nothing at its install) and `res/values/bools.xml`, which turns LeakCanary's own installer and its shortcut off. |
| `app/src/main/assets/` | `canbus_library.txt`, `canbus_library_7870.txt` (the CAN bus libraries), `firenze.apk` (the skin package `SkinManager` opens), `litepal.xml`, `Can_Back.ogg`. |
| `app/src/main/generated/baselineProfiles/` | The committed Baseline Profile (`baseline-prof.txt`, `startup-prof.txt`). |
| `app/libs/cn.jar` | Kuwo auto SDK (`cn.kuwo.autosdk`), a prebuilt jar. |
| `baselineProfile/` | `:baselineprofile`: Macrobenchmark generator and startup benchmark (see its README). |
| `hiddenapi-stubs/` | `:hiddenapi-stubs`: compile-only stubs of hidden framework classes (`TaskStackListener`, `InputEventReceiver`, `InputChannel`). |
| `vdhost/` | The FYT VDHost: `shared/` (protocol and core), `server/` (the uid-1000 daemon and the Magisk zip task), `magisk/` (module template), `tools/` (pane leak scripts). See `vdhost/README.md`. |
| `canbus_library/` | `build_canbus_library.py` (+ a `.bat`): builds the CAN bus library from a decompiled `com.syu.canbus`. With `--launcher .` it rebuilds the two built-in assets from `archive/decompiled/`. |
| `android_jar/android-36.jar` | The Android 36 class library. **`:hiddenapi-stubs` and `:vdhost-shared` compile against it** (`compileOnly`), so it must stay at this path. |
| `archive/decompiled/` | Decompiled FYT apps and frameworks as zip files since the owner's `22490c9e0` (2026-11-21): `carinfo.zip`, `com.syu.canbus.zip` (three versions inside: `classes.dex`, `classes.dex.new`, `classes.dex.7870`), `com.syu.media.zip`, `com.syu.radio.zip`, and the frameworks `7862/system.zip`, `7870/system.zip`, `7870/system_ext.zip`. **Reference only, not in the build.** Read a file with `unzip -p <zip> <path>`. The folders `decompiled_*` are gone, so `canbus_library/build_canbus_library.py --launcher .`, which reads `decompiled_carinfo` and `decompiled_com.syu.canbus`, needs them unpacked first (KI-49). |
| `archive/fuel_stats_example/` | Four decompiled example classes that `README.MD` links to. |
| `archive/android_jar/` | The two `.rar` archives of the modified-`android.jar` workflow, obsolete since 1.1.7 (README). |
| `images/` | README screenshots and videos. |
| `.github/workflows/` | `build.yml` (CI), `release-assets.yml` (legacy updater asset names). |
| `claude/` | Documentation for Claude sessions (this folder, lower case). |

The decompiled FYT framework (`decompiled_FYT_jars/`, three zips) was removed from the tree in `8bfc5a8d` and is
back since `22490c9e0` as `archive/decompiled/7862/system.zip`, `7870/system.zip` and `7870/system_ext.zip`. Several
briefs and chat reports cite files inside it under their older paths.

## 2. Build

- **Modules** (`settings.gradle.kts`): `:app`, `:baselineprofile` (folder `baselineProfile`), `:hiddenapi-stubs`,
  `:vdhost-shared` and `:vdhost-server` (folders under `vdhost/`).
- **Toolchain** (`gradle/libs.versions.toml`): AGP 9.3.2, Kotlin 2.4.10, KSP 2.3.11, Gradle 9.8.0, JDK 21
  (foojay toolchain), compileSdk 37, targetSdk 36, minSdk 26.
- **Flavors** (dimension `device`):
  - `system` is the default. It runs as uid 1000 and installs only where the firmware has the matching
    platform key (FYT units and some custom ROMs).
  - `standard` (called "phone" up to 1.2.1) installs anywhere.
  - Only the manifest differs between them; the code is the same.
  - The flavor is read at runtime only in `VersionChecker`, `CrashLogger` and the Shizuku download button [H].
- **Build types:**
  - `release`: R8 minify and shrink, `proguard-rules.pro`, `IS_DEBUG_FEATURES_ENABLED=false`.
  - `debug`: LeakCanary, no Baseline Profile; coverage of the unit tests only (since 2026-12-19 the APK has no
    JaCoCo probes: `enableAndroidTestCoverage = false`, there are no instrumented tests).
  - Every build carries `BuildConfig.GIT_COMMIT` (the short commit, "unknown" without git) for the logs' header.
  - The Baseline Profile plugin adds `nonMinifiedRelease` and `benchmarkRelease`; its other variants are
    disabled.
- **Version:** `versionName` is set by hand (now `1.2.1`). `versionCode = major*10000 + minor*100 + patch`.
- **Compile-only jar:** `:hiddenapi-stubs` and `:vdhost-shared` take the public Android classes from
  `android_jar/android-36.jar` (`compileOnly(files(...))`). Without the file at that path the build fails.
- **Signing:** both debug and release use `app/keystore.jks` with the public `android` alias and password
  (overridable through `keystore.properties`). This key is the AOSP test platform key that FYT firmware is
  signed with, which is what lets the `system` flavor be uid 1000 (README) [H].
- **CI** (`build.yml`), on every push: `:app:testSystemDebugUnitTest`, `assembleSystemDebug`,
  `assembleStandardDebug`, `:vdhost-server:magiskZip`; it uploads the APKs and the module.
  `release-assets.yml` copies `system_release_<v>.apk` to `update<v>.apk` and `fyt_release_<v>.apk` so that
  the updaters of ≤1.2.1 still find their file.

### Dependencies actually used

Glide, OkHttp, LitePal, Flexbox, Material, Ackpine (the updater's installer), coroutines, Play services
location (as a fallback only), Shizuku, profileinstaller and LeakCanary (debug). Room and Compose were declared but never
imported; they were removed on 2026-11-12 (`KNOWN_ISSUES.md` KI-03). KSP remains for Glide only.

## 3. Process and privileges

- `L/LauncherApplication` starts the process in this order:
  - `CrashLogger` first;
  - StrictMode (on in release);
  - `WakeDetection` (lives as long as the process);
  - the skin (`firenze.apk` is copied from the assets into the files directory);
  - LitePal.

  `isFytDevice()` lives here. The wallpaper picker runs in its own process, `:wallpaper_chooser`.
- **Platform identity:** `L/DeviceIdentity` and `L/FytPlatform` work out the chipset once from
  `ro.fyt.platform` (6318 = 7870, 6315 = 7862, 6316 = 8581, 6521 = 9853i) plus fallbacks, and remember it.
  `L/PinnedPip.supported(chipset)` gives pinned PiP to every FYT platform except the 7870. Music sources
  are chosen by **package**, not by chipset (`C/StockSources.isSyuMediaUnit()`). See `DECISIONS.md` D-03.
- **Privilege tiers:**

  | Tier | When | What it can do |
  |---|---|---|
  | System app | `system` flavor, uid 1000 | everything, inside the launcher process |
  | VD host daemon | `standard` flavor + FYT VDHost Magisk module, uid 1000 | virtual displays and input injection, compilation, full logcat, boot autostart, foreground app, permission grants, file reads |
  | Shizuku | `standard` flavor + Shizuku, uid 2000 | the same as the daemon minus what shell cannot do: secure video, protected broadcasts |
  | None | `standard` flavor alone | no multiple PiPs, no swipe area, no autostart, no full logcat; everything else works |

  - The host is chosen by `U/WindowHostVdClient`, and `U/HostAwait` waits for a host that is on its way.
  - The protocol is `vdhost/shared/.../VdHostProtocol` (`VERSION = 3`, `MIN_VERSION = 2`). The errands are
    in `HostServices`, and `HostFilePolicy` limits `readFile`. The table of what each host can do is in
    `vdhost/README.md`.
  - `readHomeWallpaper` (2026-11-13) is a new transaction added **without** a new protocol number or module
    version (`DECISIONS.md` D-53): a host that does not know it answers nothing and the launcher goes on to
    its next way of getting the wallpaper. Where the shell cannot open the file (Shizuku), the host asks the
    wallpaper service itself (`WallpaperServiceCall`, 2026-11-15); whether Android 16 allows it is [U].
  - `setDoubleTapWake` and `grantSecureSettings` (2026-12-14) are added the same way. `SecureSettingsPolicy`
    (plain Java) builds their commands: only the key `double_tap_to_wake` with "1", "0" or deleted, and only
    `WRITE_SECURE_SETTINGS` for the caller's own package.
- **FYT firmware code** (`com.syu.*`, decompiled) runs behind the fuse `S/FytCompat`: a
  `RuntimeException`/`LinkageError` is logged and written once to `compat_pid_<time>.txt` instead of crashing.
- **`S/CrashLoopGuard`:** three crashes within two minutes make the next start a safe one, without custom
  elements, panes or the stats window.

## 4. Home screen

- **Core** (AOSP Launcher3-era, heavily changed): `L/Launcher` (the activity, 9.5k lines), `L/Workspace` (8.6k),
  `L/PagedView`, `L/CellLayout`, `L/DragLayer`, `L/Folder`, `L/AppsCustomizePagedView` (all apps).
- **Model:** `L/LauncherModel` loads on a single worker thread (`LoaderTask`) and binds through callbacks.
  - `L/WorkspaceLoadWatch` is the watchdog: a load that stops binding is started again, and a skipped
    reload is kept (rule R1, 2026-11-08).
  - Every load is numbered and logged (`Loader <id> started (<reason>)`).
  - `L/WorkspacePackages` keeps package metadata and launcher activities for one workspace read.
    Validation and icon loading share those answers. The disk cache also reuses the install metadata
    when the package and APK path match. A new app list checks the install stamps afresh.
    On non-FYT launches the workspace first indexes the launcher activities together. A helper
    checks packages from the end of the first SQLite window while the loader reads from the
    beginning. It gets copies of application intent strings from up to 64 rows, runs only for
    four or more such entries and stops at the end of that load. Missing activities and failed
    lookups stay on the normal validation path. Each package has its own lock so a
    PackageManager call never holds a shared hash bucket. For a cold non-FYT list of at least 100
    activities the same helper reads bulk install metadata after checking the shortcuts.
    The loader joins it only after the start page wait and drawer activity validation.
    On a known non-FYT unlock the warm-up worker can record the package change sequence.
    For a complete list of at least 100 activities the loader can reuse the workspace query
    in its original order once, with matching configuration, system change sequence and
    local generation. A missing or invalid snapshot falls back to a fresh activity query.
    Without a helper the loader can still use the frame wait for the bulk query.
    A package broadcast invalidates the snapshot, including replacements at the same path.
    Only matching packages and APK paths supply stamps and fill missing first install times,
    including for aliases. Collation keys live for one sort.
  - On a fresh non-FYT start with a user layout and no saved activity state, Workspace
    leaves the initial pages to bindScreens. This avoids inflating empty pages just to discard
    them in startBinding. A restored or warm activity still builds its initial screen hierarchy.
    The model maps the chosen page to its screen id, including the user page (-302).
    The cold non-FYT loader reuses the preloaded screen order only with unique nonnegative ids
    and contiguous ranks. A write invalidates the snapshot. A miss or invalid table keeps
    the database query and repair path without waiting for the preloader.
    Clearing the old pages, applying the screen plan and building the containers share one main-loop
    turn. The model then binds the chosen page and hotseat first and supplies the folder registry.
    On a non-FYT cold start with items on other pages but no shortcuts or widgets on the
    selected page or hotseat, the registry and frame request share the setup turn. The
    "start screen bound" marker is a data milestone. Use "start page frame wait ended"
    for the resumption after traversal or timeout.
    `L/DeferredHandler` gives the UI a frame before the other pages' contents, with a 250 ms
    fallback if no frame arrives. `packagesAhead` counts work done on the loader before the
    remaining `startFrameWait` (2500 ms deadline). `packagesQuery` measures the full bulk query,
    which can overlap workspace loading. Only its remaining `packagesWait` is charged at the
    join. The bind summary separates time inside item callbacks from gaps between batches.
    On large non-FYT cold loads with a start page frame, the worker finishes the drawer
    order with the same component tie-break used by later inserts. Each load owns its
    `DrawerDelivery`. The main thread checks for a finished list around off-screen batches,
    before an off-screen widget and at the final callback without waiting for the worker.
    A hidden drawer can wait until just after the last of multiple shortcut batches.
    A visible or opening drawer retains the earlier check. Each custom page also checks for
    a late list before placing its elements. The regular queue entry still handles any
    remaining list. All paths check the activity and loader identity. The list is delivered once. A hidden drawer delays
    updating the grid until its regular queue entry or an earlier open. Widget sorting
    and the final bar refresh still follow the workspace. Other loads wait for idle for
    up to 2500 ms.
  - A large cold non-FYT drawer load uses a component set for the duration of
    the full rebuild and one set of drawing offsets. The unlock worker can
    prepare collation keys after at least 100 PNGs on a known non-FYT device.
    It yields to full startup. The loader takes any completed map once if the
    locale still matches. Every key is selected by the actual label and new
    labels use the same collator. After collation, the worker can draw square
    base icons into the remaining PNG memory budget on a private canvas.
    Home and the drawer take them once, only for the same install, source
    bitmap and generation, densities, offsets and unscaled square destination
    on the default skin. The drawer releases unused pictures at the end of its pass.
  - On non-FYT cold loads, `WorkspaceIcons` measures shortcut work and holds
    rendered base icons for one load. The drawer checks the component, install,
    package generation, skin, source and output bitmaps, dimensions, density and
    offsets before using a picture once. Custom resources keep their own path.
  - During non-FYT cold off-screen shortcut binding, `StartupShortcuts` delays
    a due stats start and only defers building panes while their host is missing.
    An intermediate shortcut batch on hidden pages can share a workspace
    layout with the next batch. A visible item, the hotseat, a page move, the
    final batch or another layout request keeps normal layout. A 64 ms fallback
    covers a cancelled or slow bind. After a batch taking less than 3 ms, `DeferredHandler`
    can take one adjacent batch of plain desktop shortcuts from the same load if no frame
    is pending. Batch size stays six. During binding a stationary, attached workspace can
    skip measuring an unchanged hidden grid with matching exact specs and dimensions when
    neither it nor its container requested layout. Debug `Home.measure` reports `reusedPages`.
    Host attachment releases panes immediately. The last batch releases both,
    with a 2500 ms fallback from the first blocked request. Activity teardown
    cancels pending work. PiP intent lookup stays early. Splash artwork can wait for
    shortcut completion or host availability with a separate 4000 ms fallback.
    The phone stats receiver registers on the home worker.
  - During non-FYT workspace loading the bars ignore partial app counts in their
    signatures. An unchanged, measured bar with no pending updates skips redundant
    layout requests. Clock registration on a fresh non-FYT cold start shares the
    first-frame callback and timeout. Shortcut glow canvases and long-press helpers
    are allocated on first use. A successful bar setup cancels the 500 ms fallback
    for a missing layout so it cannot repeat both adapters during shortcut binding.
    Bar icon decoding continues between shortcut batches. Publishing the result
    can wait until the last batch or a 250 ms timeout.
  - `L/LauncherAppState` queues the favorites observer and two model filters on
    the loader before the first load. Only the package filter has a data scheme.
    `S/LogcatWorker` owns its clock receiver for the duration of a capture.
    These registrations keep callback delivery on main.
  - `L/HomeReceivers` registers and releases the two started-activity receivers on
    a serial worker using the application context. Android delivers on main. Each
    start has its own receiver pair and stopping silences it immediately.
  - On non-FYT a successful Shizuku service request gives `L/LauncherPipStarter`
    another chance when a previous pane start came too early. It waits for the
    workspace, rechecks the activity and drawer after the usual delay, and uses
    the existing unforced start. Host attachment keeps its normal recovery path.
    A hosted view keeps the latest pane geometry request until display readiness.
    It then checks the current pane and size outside the surface callback.
    Framework ActivityView keeps the timed retries.
- **Pages:** `L/WorkspaceScreenPlan` (plain Java) decides which pages exist and where each custom element
  lives.
  - Page 1 is the *user page*, with the bars. It is not in the screens table.
  - Empty pages that nothing asks for are removed, and the page numbers saved in the preferences follow.
- **Grid** (2026-11-13, `DECISIONS.md` D-52):
  - `L/DynamicGrid` passes the six common profile values directly to
    `L/DeviceProfile`. Its constructor applies the first configuration once.
    Later configurations still update the dimensions and drawer counts.
  - `L/WorkspaceGrid` (plain Java) is the grid of a page: the rows and columns the user chose, stored as
    cells along the long and the short edge of the screen (default 10 × 6, each from two below to four
    above), one column fewer on a page with the vertical bar and one row fewer on a page with a horizontal
    bar that does not hide. The bars' strips are cut out of the page and the cells share the rest.
  - `S/WorkspaceGrids` builds it from the settings for the first page or for the others; the page
    (`CellLayout.useWorkspaceGrid`), the loader (`LauncherModel`) and the settings ask there. `L/GridMargins` (pure)
    has the margins of both grids: for each axis or, with "Split margins", for each edge, and beside each fixed bar (D-192).
  - `CellLayout` keeps its children at the whole page, from the page's corner. Only the cells start beside
    the bars and are centred in what the bars leave (`WorkspaceGrid.firstCellX`, an offset in
    `ShortcutAndWidgetContainer` set from the page's measure). The bars and the elements placed by pixels
    are not moved by it (until 2026-11-15 every child was moved by half the leftover pixels).
  - The creator's elements take their cells (`CellLayout.handleConflictingViews` moves what lies there), except
    the statistics window's placeholder, which only says where the window lies (`CustomElement.takesCells`,
    D-65). After a load, every drag and every resize each page moves an item that does not lie wholly in its
    grid or that shares a cell with another (`L/PageFit`, `L/CellOverlap`: icons stay, widgets move; KI-37, closed 2026-11-27;
    KI-39, closed 2026-11-16). The creator's elements are shown wholly in the page (`PageFit.intoBox`); the box measured last is
    kept per orientation for the time before the launcher has measured one (`S/HorizontalBarDimensions`).
    The home screen and the creator count the horizontal bar on the same box: none of the room of a status bar the
    user hides is taken off the screen (`S/HorizontalBarDimensions.pageStatusBarHeight`, `Launcher.getPageStatusBarHeight`;
    2026-12-15). Outside a reorder an item's temporary cell is its cell (`CellLayout.LayoutParams.setCell`). A drop asks at most for the size an item has and takes no area of size 0
    (`L/DropSpan`). The loader shows an icon whose activity can be started as the list of apps finds it, and
    mends one whose app renamed its first activity (`L/ItemValidity`).
  - `L/IconFit` (2026-11-15): an icon is made smaller where a denser grid leaves its cell too small for it
    with its label, never larger; one size for all pages of an orientation, the standard one at 10 × 6.
  - `L/GridOverflow` (plain Java) says where items go when the grid of their page changes; the loader runs
    it once per change, before it reads the items (`LoaderTask.arrangeItemsForGrid`). An item keeps its
    place on the screen, one without a cell gets the nearest free one, nothing is deleted, and a turn of
    the screen alone moves nothing (the grid the items were arranged for is stored per orientation).
  - The app drawer and the folders still take their grid from `L/DynamicGrid` / `L/DeviceProfile`.
  - `L/CellChildId` gives the views of a page ids outside the resource id range.
- **Start page:** `S/StartPageRule` (plain Java) accepts only a page that exists; the screen plan resets a
  stored number that names none.
- **Home from the app drawer (D-178):** `L/DrawerHomeRule` (plain Java) says whether a Home press stays on the page the
  drawer lies over (`drawer_home_return`, on by default). `Launcher.homeKeepsPage` asks it wherever a Home press can
  move the pages: the Home key's broadcast, the closing of the system dialogs, the HOME intent and the resume after it.
  Nothing is noted when the drawer opens, as the pages do not move under it.
- **The Home button's action (2026-12-23):** `L/HomeButtonRule` (plain Java) says which press of Home runs the action chosen in
  "Gestures and input" (`GestureInput.HOME_BUTTON`): one that finds the launcher in front with nothing open over its pages
  and, with "Start page comes first" (`home_start_page_first`), the start page. `L/HomeButton` looks at the screen for it and
  brings the action with the HOME intent, as a message of its own after the resume. `Launcher.homeKeepsPage` asks it before
  `DrawerHomeRule`, and `Launcher.homeActionDone` leaves out the signals that come after the action. Without an action, and
  while the pages load, neither class is touched. A press that may be a head unit's own has no action
  (`WakeDetection.ownHomePress`, and the first 45 s after a boot).
- **Taps on the widgets:** `L/WidgetLaunchRule` decides what a tap on the radio (and the other stock
  shortcuts) can start; the panes and the music are touched only when something starts.
- **Custom elements:** `L/CustomElement` lists the nine elements: the date, music and radio widgets, five
  PiP placeholders and the stats placeholder. Their on/off defaults live only there;
  `L/CustomElementPrefs` reads them.
- **Layout fitting:**
  - `S/Helpers` applies the layout when the settings are left.
  - `S/CustomLayoutResolver` turns the user's rectangles plus the bars into the layout actually used. An
    overlapping element is moved, then cut, then reset (rule R3: touching edges do not overlap,
    `S/RectOverlap`).
  - `S/PipEdgeTrim` and `S/StatsBarFit` handle the bars.
  - `L/CustomLayoutDb` and `S/WorkspaceOccupancy` know which grid cells hold icons and widgets.
- **Startup:** `L/StartupSteps` (since 2026-12-19 a step `hidden` from the first layout to the first real draw, the
  time the system does not show the window yet), `L/LoadTimes` (plain Java: the loader's steps and per-row sums on the
  "workspace loaded" and "app list loaded" lines, in every build), `L/IconCacheNotes` (plain Java: why
  `AppIconDiskCache` missed or was written, logged after the app list), `L/WorkspaceScreensPreload`, and
  `L/ColdStart` (the about 10 s boot stall,
  the launcher kept in front, the "Start on boot" apps; `ColdStart.startForWake` starts the "Start on wake" apps,
  see section 11). Since 2026-12-20 the model posts the `first_use` preference read to the loader thread.
  `L/FirstUse` gives each activity a nonblocking check for the initial grace period. A configuration change
  consumes the period for later activities in the same process, even if the worker has yet to reply.
  The screens' ids are read off the main thread at the start
  and kept in memory for every Workspace of the process, a launcher created again too; a write of their table
  (always through `L/LauncherProvider`) drops them and has them read again (`L/ScreenIdsMemory`, pure, tested).
  `L/StartupWatch` (2026-12-18) watches the main thread from `LauncherApplication.attachBaseContext()`, before the
  content providers, until 10 s after the home's first frame: it logs a stall's stack and places
  (`S/MainStallPlaces`), in its later reports and at its end the newest sample's frames above the main looper, a
  pause of the whole process and the moment of the first unlock, under the tag
  `StartupWatch`; its rules are `L/StartupWatchPlan` (pure, tested). `LauncherProvider.onCreate` logs its own time.
- **A whole home screen** (2026-11-20, KI-43): `L/HomeIntegrity` (pure, tested) judges a snapshot of the views
  (the window's, the pages' and the hotseat's sizes, the bars' lists, the buttons, the creator's elements) and gives
  each fault a ladder of repairs; a part not ready yet (the binding, the bars' apps on their way, the elements on
  their way, the pages changing state) is waited for, not repaired. `L/HomeLayoutRecovery` opens an episode on an
  event (home press, resume, new intent, focus, configuration, a phase of a wake, the end of the binding, the bars'
  apps given, a change of the window's size) and judges after every pass of the window's layout until the home
  screen is whole or every repair was tried; no delays or retry timers.
- **Keeping the home screen in front:** `L/HomeFrontGuard` sends back only the app the device itself
  reopens after a wake or a boot, never one the user opened (`DECISIONS.md` D-28).
  - `L/DefaultDisplayTask` reads what is in front from the task stack of the default display.
  - User input is noted in `Launcher.dispatchTouchEvent`/`dispatchKeyEvent` and by `U/UserTouches`.
  - `S/ForegroundAppTracker` reports the app in front through a task stack listener (system privileges) or
    through the VD host.
- **Bringing the last app back** (when a "home screen on top" option is off): `L/ColdStart` records the last
  app on the main display (`noteForegroundApp`) and reopens it after a cold boot; `S/WakeDetection` does the
  same after a wake. The two settings are `Keys.LAUNCHER_HOME_WAKE` and `Keys.LAUNCHER_HOME_COLD_START`
  (D-30).
- **Navigation:** `U/FytPackage.resolveNavigationPackage()` returns the package `com.syu.ms` reports
  (`com/syu/car/CarStates.mNaviPkg`). The launcher never writes the system's navigation app (D-29).

### Round 28 additions to the home screen (2026-11-26)

- **Gestures:** `L/HomeGestures` observes screen coordinates in `Launcher.dispatchTouchEvent`,
  `BarSwipeFrame` and `VerticalBarWindow.CornerPassLayout` after the status bar's edge. Each window
  has its own `HomeSwipe`. `HomeSwipeTarget` checks the scroll directions available under the finger
  at touch down. A gesture cancels the original target once, including a widget that disallows
  interception. The horizontal bar's paging copy only handles page movement. PiP, the music slider,
  editing and long presses stay with their owners. A swipe to the side turns the pages; it can have an action only while
  the home screen has a single page (`HomeSwipe.Step` has the four directions).
  **What a gesture does (2026-12-23):** `L/GestureInput` lists the gestures and the Home button with the key of each,
  `L/GestureChoice` (plain Java) is the stored value: an action of `L/GestureAction`, an app or a shortcut.
  `L/GestureSettings` reads it: without a choice of its own an input keeps the setting it replaced, "Screen lock" needs
  "Allow screen lock", and the drawer keeps a way in (`L/DrawerAccess`). `L/TouchSettings` keeps the answers for the
  touches, `L/GestureActions` does the actions. A swipe up that opens the drawer and a swipe down that opens the
  notifications move them with the finger; every other action comes once, when the swipe is long enough.
  `L/StatusBarPanel` opens the shade and the quick settings.
  `L/TwoFingerGesture` (plain Java) tells a swipe, a pinch and a turn of two fingers apart, on the pages only. While one of
  them has an action, a swipe of the first finger waits up to 80 ms for the second one. A swipe right after a tap on empty
  space (`L/DoubleTap.follows`) has a choice of its own, without one it is a plain swipe.
  **Its page "Gestures and input"** is a page of `S/LayoutSettings`: `S/GestureRows` keeps the rows (`GesturePreference`,
  layout `gesture_row`), a row opens `S/GestureChoiceFragment` with its pages side by side under `GestureTabs`: the
  actions (`GestureActionList`), the apps (`GestureAppList`, in the order of `DrawerAppsFragment.sortedApps`) and the
  shortcuts (`GestureShortcutsPage`: `ShortcutCatalog` reads them on a worker, `ShortcutTree`, plain Java, has the rows, and
  `GestureRowsAnimator` uncovers the shortcuts of an app as the rows below make room for them).
  `L/GestureShortcuts` pins and starts the shortcuts apps publish, which Android allows the default launcher only, and
  starts the intent of one an app made only where that app could start it itself: on FYT the launcher runs as the system.
  `S/GestureSetup` asks what an action needs first (the warning of "Screen lock", the page of "Jump to page", the
  accessibility service), stores the choice and opens the settings behind a gear, which the row of a gesture and the list of
  the actions show for the same actions (`hasOptions`); `S/GestureLooks` has the names, the
  icons (`ic_gesture_*`, `ic_action_*`) and why an action cannot work now.
  `L/DoubleTap` and `L/ScreenOffPlan` (plain Java) decide the double tap and what "Turn off screen" does on this unit; on the
  FYT 7862 the touch that ends its black screen is no tap (`HomeGestures.wakesScreen`, D-220);
  the accessibility service (`S/StateAccessibilityService.sInstance`) locks the screen, and `LauncherPermissionFlow`
  has a step `ACCESSIBILITY`.
- **"Screen lock method" (2026-12-14, D-142, D-143):** the page behind the gear of the action "Screen lock", with
  "Allow screen lock" (`DoubleTapActions.lockAllowed`) on top; off, no input locks (`GestureSettings.withoutLock`).
  `L/DoubleTapWakePlan` (plain Java) holds the rules of "Double tap to wake" (default, route, what a sync writes, the
  row's state); `L/DoubleTapWake` brings `Settings.Secure double_tap_to_wake` to the switch on its own thread (at the
  start from `StartupWarmUp`, on a host attached, from the settings) and grants `WRITE_SECURE_SETTINGS` through a
  host or `su`. `S/DoubleTapWakePreference` is the row; `S/LayoutSettings` builds the page (`lockMethod`) and the
  grant page (`double_tap_wake_grant`). On the FYT 7862 (D-220) a row that says what turns the screen on takes the place of
  "Double tap to wake", and `L/UnitLock` is a third way to lock, the first one: the lock screen and the black screen without a
  sleep, for the system's uid only (`DoubleTapActions.chosenLock`, `unitLockFirst`).
- **Settings on the touch path (round 29):** `L/TouchSettings` keeps the gestures' switches, the bars' sides and the
  auto-hide bar's corner cell (`L/KeptReading`, plain Java) until any default preference changes; `L/HomeGestures` and
  `CellLayout`'s search for a cell (`findNearestArea`, the reorder) ask it instead of the preferences.
- **Widgets:** `L/WidgetFrame` / `L/WidgetFrames` keep a freely placed widget as fractions of the page's content area
  (the file `widget_frames`); since round 29 ("Freeform widgets") `L/FreePlace` (plain Java) puts a dropped widget
  at the pixels it was let go, or at the nearest place over free cells, and `L/ResizeGeometry` (plain Java) keeps the
  resize frame round the widget (`L/ResizeFrameTouch`, plain Java, 2026-12-19: a finger down inside the frame keeps
  it, one outside it puts it away, in `DragLayer.handleTouchDown` and the bars' windows through
  `Launcher.touchDownOutsideHome`, and a single tap of it does nothing else, `L/OutsideTap`; a bar's window hands a
  finger down inside a frame to the launcher's window, `L/HomeWindowHandOn`; the frame also goes when an item is picked
  up, `Workspace.onDragStart`, and when a gesture from inside it moves the pages, `Workspace.determineScrollingStart`,
  or brings the drawer, `Launcher.clearWidgetFramesForDrawer`); with "Allow widgets
  to overlap" a widget is placed by pixels too, nothing is pushed
  while it is dragged, and `L/PipEdge` (plain Java) moves one let go over a PiP edge to edge with it;
  `CellLayout.isPixelPlaced()` and `ShortcutAndWidgetContainer` lay out by pixels the
  elements of the user's layout and those widgets; since round 30 a widget's frame is the rectangle it is seen in, and
  `L/FreeformLayout` (plain Java) lays the widget out at the frame ÷ its scale and draws it scaled back, as in cells; with "Allow widgets to overlap" `CellLayout.takesCells()` is false
  for an app widget, and since round 31 `L/LoadPlacement` (plain Java) gives the load (`LauncherModel.checkItemPlacement`),
  a creator element's area and the drag's outline the same rule; `PageFit.toMove(..., widgetsMayOverlap)` and
  `L/GridRefit` handle the rest. A dragged item is drawn by `DragController`'s overlay window (above the bars' windows)
  that follows the in-layer `DragView`; since round 32 only one of them draws at a time (`L/DragImages`: the in-layer
  view draws nothing once the overlay is placed, and draws the drop's animation). `Folder` has its own
  background (`BarBackground.folders()`) and may follow the home screen's grid (`L/FolderGrid`), its icons then drawn as there
  (`L/FolderItemLook`, round 29: the page's icon size, the icon text colour and shadow). A closed home folder
  creates at most three Home preview drawables in reading order. Opening or editing the contents
  binds the full panel once. New empty folders still bind immediately for their creation animation.
  `Folder.CellMeasurements` shares cell measurements in one activity by configuration, theme,
  density, grid margins, padding and icon size. An open folder is also drawn in
  an overlay window over every other window, the panes' included (`L/FolderOverlayWindow`, the owner's `863c616`,
  with the permission to draw over other apps). Since 2026-12-20 (D-171) the mirror uses the same
  `HomeGestures` observer as the workspace. With a home folder open, the `DragLayer` handles DOWN before
  the observer decides whether to allow vertical swipes. The non-focusable three-dot popup (`FolderFooter`)
  uses the mirror as its parent when present. Both kinds of folder match ACTION_OUTSIDE and DOWN by
  down time so a single tap only dismisses the menu or the menu and folder. Since 2026-12-19, late
  night (D-168), an open folder on the home screen or in the drawer (`DrawerFolder`) is the frame of a touch:
  `DragLayer.folderTouchDown` (`FolderDown`) lets one inside it be, ends the name's editing for one beside the text,
  and closes the folder for one beside it, which `L/OutsideTap` then treats as a touch beside a frame; `L/FolderOverlayState`
  (plain Java, round 36) decides when it is added and removed, and a hide still waiting when the launcher stops removes
  it then. Since round 37 a successful start of an app while a folder is open (`Launcher.startActivity`) takes the
  overlay off the screen at once (`FolderOverlayState.yieldToApp`): it hung over the app's opening until the launcher's
  stop; it comes back at the launcher's start (or resume). `DragController` keeps the keyboard of a folder's name that is being edited when a drag starts in that folder
  (`L/DragKeyboard`, plain Java, round 36).
- **Badges:** `NotificationListener` tells `L/BadgeModel`, which counts on a thread of its own (`L/BadgeCounts`, plain
  Java) and tells the views registered in `L/BadgeViews`; `L/BadgeDrawable` draws a badge in an icon's rectangle.
  A transfer in progress counts as one for the app that asked for it, as in the item menu (D-179,
  `NotificationExtras.counted`); with the menu's notifications off it is looked for only once the home is bound.
  Since round 29 its size is a slider of 15–35 % (`badges_size_percent`, `S/BadgeSizeSeekBarPreference`) of the icon
  as it is seen: `L/VisibleBounds` (plain Java) finds the opaque part of the picture, `L/IconBounds` keeps it per
  bitmap; `L/BadgeGeometry` has the rules (the number at 85 %, a wider badge grows towards the icon's middle; since
  round 31 it stands a tenth of its height past the corner's edges). Since round 32 every host gives the drawable the
  room it can draw in (`BadgeDrawable.setRoom`) and `BadgeGeometry.within` moves the badge inside it, so it is never
  cut off: icon views give their own bounds, a bar's tile (`item_app_list`, `item_left_app_list`, with
  `clipChildren="false"`) gives the tile (`BadgeViews.roomOf`), and the settings' preview is larger than its icon by
  `BadgePreview.marginPx`. Since 2026-12-25 the colours belong to a place (D-207): `L/BadgePlace` (home, drawer and the two
  bars) has the keys of the inside and of the number with the outline, and `BadgeStyle` a pair for each.
- **"Stock layout"** (D-85): `L/CreatorKeys` (every key of the creator's XML, checked by a test) and `L/CreatorPrefs`
  (the read-only wrapper through which the launcher reads them) give the defaults while the creator is off. Since round
  36 the home screen takes its preferences only from `L/HomePrefs` (a `SharedPreferences` that puts every read through
  `CreatorPrefs`, its listeners too; D-131); `HomePrefsSitesTest` lists the settings screens that may read the stored
  values. The gate covers the first screen's popup menu (`CreatorKeys.FIRST_SCREEN`); the OpenWeather key is a key of the
  creator's XML since 2026-12-22.
  The keys in `CreatorKeys.STORED_ELSEWHERE` include both icon editors and their old shared defaults.
  `BadgeStyle.enabled` turns the badges off with the stock layout, and `S/StockLayoutRows` hides those rows. The
  shortcut editor's names and pictures are held there too (`CreatorKeys.ITEM_STYLE_PREFIXES`), and `L/ItemMenu` offers
  no "Edit shortcut" with the stock layout.
- **Copying a drawer folder to Home.** A long press in the pager or vertical list starts
  a drag. A successful drop creates an independent `FolderInfo` with fresh shortcut ids
  for the visible installed members. `DrawerFolderCopy` queues a single transactional
  bulk insert on the model worker. The new folder follows the Home grid. Each child
  snapshots the drawer label and picture overrides under its own id. Immutable pictures
  are shared until edited. The last reference releases the PNG. The original drawer
  entry and its membership stay in place.
- **The item menu (round 35, D-128 … D-130):** a long press on an icon, a shortcut, a widget or a folder of a page
  (not in the overview, not in an open folder) no longer starts a drag. `Launcher.onLongClick` calls `openItemMenu`, which
  shows `L/ItemMenu` and arms `L/MenuDragGate` (plain Java) in `DragLayer` (`armMenuDrag`). The gate takes the rest of
  the touch: a move past the touch slop closes the menu and starts the old drag (`Launcher.dragFromItemMenu`, the event
  handed to `DragController`); a lift keeps the menu (`onItemMenuGestureKept`; a widget gets its resize frame as after
  a drop in place); a cancel closes it. The second `performLongClick` of `CheckLongPressHelper` is ignored
  (`menuDragArmedFor`). The menu is a non-focusable `Dialog` window of the activity (above the bars' sub-windows) that
  takes no touch while the finger that opened it is down; a touch outside it comes as `ACTION_OUTSIDE`, and
  `DragLayer.handleTouchDown` closes the menu for the same touch (`Launcher.closeItemMenuForTouch(downTime)`), as the
  bars' own windows do (`L/BarSwipeFrame`, `VerticalBarWindow.CornerPassLayout`, the edge handle's `StripView`, through
  `Launcher.touchDownOutsideHome`). Since 2026-12-19, evening, `L/OutsideTap` (plain Java) decides the rest for the
  menu and for a resize frame put away: a single tap reaches the views as a cancel, a swipe, a second finger or a long
  press goes on as it is; a long press on the item whose menu the touch closed picks it up
  (`DragLayer.touchClosedMenuOf`, `Launcher.onLongClick`, `Folder.onLongClick`, `DrawerFolder`). An open folder is
  the frame (D-168): a tap inside it closes only the menu, one beside it closes the folder and the menu. A bar's app menu (`ItemMenu.showForBar`) takes the actions of "Popup menu"
  checked under "Home" (`ItemMenuRows.takesPopupActions`, `PopupAction`), by package (`PopupOperations.perform`),
  with "Choose app" after "Remove from bar" and no "Edit shortcut". `Launcher.closeItemMenu`
  runs on Back, pause, stop, Home, a page move, the overview, a folder, the drawer, a new binding and a new size.
  `L/ItemMenuPlacement` (plain Java) puts it above, below, right or left of the item on the grid's lines
  (`CellLayout.cellToRect`) inside the safe area (system bars and cutout); `L/ItemMenuSize` (plain Java) has the sizes
  (half or a quarter of the screen's width, at most half the safe height, text at 130 % and 115 % of
  `BubbleTextView.labelTextPx` times the font scale, the dialog's box), which the user's size multiplies
  (`L/PopupMenuSize`, plain Java, 70 to 150 %, D-180: `ItemMenuContent.menuFactor`, `menuDp` and `menuTextPx`; also a
  folder's menu in `L/FolderFooter`, not the dialog); `L/ItemMenuRows` (plain Java) the rows;
  `L/ItemMenuContent` builds them, `L/ItemMenuPanelDrawable` draws the panel with its arrow and `L/MenuScrollbar` the
  scroll bar in `ScrollerSize` units. Remove is `Launcher.removeHomeItem` (also `DeleteDropTarget.completeDrop`'s) and
  `Workspace.removeHomeItemView` (also `onDropCompleted`'s); Widgets is `Launcher.showWidgetsFor` →
  `AppsCustomizePagedView.openWidgetsOf` → `WidgetsListView.openApp` (the row open at the top, kept until the list is
  filled); App info is `Launcher.startApplicationDetailsActivity(String)`.
- **The app's notifications (round 35, D-129):** `L/BadgeModel.compute` keeps, from the same reading as the counts and
  only with the badges and `Keys.BADGES_POPUP_NOTIFICATIONS` on, a snapshot `L/AppNotifications` (plain Java: the rows
  the badge counts, newest first, `previews`, `keysToCancel`) with each row's texts from `L/NotificationExtras` (the
  Bundle, on the model's thread) and `L/NotificationText` (plain Java); it lives in memory only and tells the listeners
  of `BadgeModel.addListener`. `NotificationListener.onListenerDisconnected` empties it. The menu's section
  (`ItemMenuContent.addNotifications`) follows the model; a preview opens `L/NotificationsDialog` with
  `L/NotificationsPanel` (the name from `AppsCustomizePagedView.appTitle`, a `RecyclerView` with an `ItemTouchHelper`
  swipe, "Clear"), placed by `ItemMenuSize.dialog`. `L/DismissedKeys` (plain Java) keeps what the user took away out of
  the list until the model drops it. Every call to the listener service runs on the model's thread
  (`BadgeModel.withService`, `L/NotificationActions`: cancel, and open by `L/NotificationClick`'s rules, plain Java).
- **The shortcut editor and icon styles (`dad0684`, 2026-12-14):** "Edit shortcut" of the item menu opens
  `L/ShortcutEditor` (its own activity, theme `ShortcutEditorTheme`, at the reference phone's density as a share of the
  screen away from FYT units and at the unit's own on them, `ScreenScale.shortcutConfiguration`, D-141; the item
  menu's sizes follow the same rule through `ScreenScale.referenceDensity`; the dialog's accent is the global theme colour,
  the Done button `shortcut_done_button.xml` is drawn in `ThemeAccent.color`). Its files and pictures are read and
  written on `ShortcutEditor.later()` (the io executor). A home shortcut's style is stored under its item id, a drawer
  app's under `drawer_style_<component>_` (`ShortcutEditor.key(ComponentName)`): the two are apart. Save changes only
  the edited item. `L/ShortcutRestyle.apply` and `applyToDrawer` find its views, build the picture off
  the main thread and set it with `BubbleTextView.applyShortcutStyle` or `PagedViewIcon.applyAppStyle`.
  Drawer edits also cover an open folder in the drag layer, the first four available pictures
  in each affected preview and detached rows in either vertical grid. An asynchronous result
  is ignored if the view was rebound or the preview members changed. `L/IconStyle` gives an icon its shape: `mask()` keeps
  a ticking clock clipped. `IconStyle.prepare` shapes bitmap icons on the icon worker when available.
  `L/IconPackDiskCache` also stores eligible square sRGB ARGB_8888 results up to 512 px,
  keyed by source pixels, size, density and shape. This includes fallback art when a pack
  has no matching entry. Shapes share the existing disk and memory budgets. Before a PNG is decoded, here and in
  `AppIconDiskCache`, `L/IconSet.READY` is asked for the finished pixels (D-217).
  On a cache miss, hardware-accelerated views (including the bars) send the bitmap to that worker and
  redraw when the result is ready. The UI rasterizes vectors at the actual view size. One-shot bitmap
  snapshots still render synchronously. `IconStyle.reshape` caches results per bitmap and uses the rules of
  `L/IconShapeFit` (plain Java: a filled picture takes the shape's box with its rim colours carried outward, a
  free-standing logo sits at 70 % of its side on a shape in a colour that matches it, `IconShapeFit.matching`: a pale
  tint of its main hue, a dark one for a light logo; never enlarged past 125 %). "Reshape legacy icons"
  (`IconTarget.reshapeKey`, D-139, `L/LegacyIcons`, plain Java) decides whether a legacy picture (not an
  `AdaptiveIconDrawable`) takes the shape: `IconCache` keeps which components have an adaptive icon (`isLegacy`), the
  disk cache stores it (`AppIconDiskCache`, format 3; only another language empties it at a start, not the SIM card's
  network, `L/LocaleCheck`, plain Java), `IconThemes.resolve`/`shaped` and `BarIconImage.shapeOf` ask
  them, and a picture the editor saves says it in its name (`icon-adaptive-<id>.png`). The editor's pictures take the
  shape too (`ShortcutEditor.drawable`). "Gallery app" lists each app that gives a picture once (`L/PictureSources`,
  plain Java: the first of each package and of each name).
- **System bars (2026-12-14, D-140):** `L/SystemBars` applies "System bars" to the launcher's window
  (`Launcher.applySystemBarSettings` at the start and when the settings are left, `attach` in `setupViews`,
  `onWindowFocusChanged`); `L/SystemBarRules` (plain Java) has the rules. Since 2026-12-19, late night (D-167),
  `L/StatusBarStyle` holds the status bar's colour, its fill and its icons' tint while the home loads
  (`SystemBars.holdStyleUntilStable` in `Launcher.systemBars`): `Launcher.releaseStatusBarStyle` releases it on the
  first frame after the first bind (`finishBindingItems`), or `STATUS_BAR_HOLD_MAX_MS` (15 s) after the start; a
  sampled colour is measured first (`RELEASE_MEASURE_MAX_MS`), then everything comes at once. The fill's window is
  raised over a new window above the panes (`raiseAbove`) make before break: a new strip of the same colour is added,
  and the old one goes after the new one's first frame (`RAISED_OLD_STRIP_MAX_MS`). One exception since
  2026-12-20 (D-172) is a fixed theme fill. `DrawerOverlay` leaves it attached and clips its shade,
  wallpaper and sheet below `StatusBarStyle.fixedFillHeight` from the first frame.
  A hidden status bar: from Android 11 the
  window's insets controller with transient bars, up to Android 10 `SYSTEM_UI_FLAG_FULLSCREEN` on the root view, hidden
  again 3 s after a swipe showed it; no FLAG_FULLSCREEN. `DragLayer.setStatusBarHidden` makes `fitSystemWindows` keep no
  room at the top, and the default cutout mode becomes SHORT_EDGES. A transparent bar loses the theme's translucent flag
  (and the navigation bar the contrast scrim). With "Transparent status bar" the transient bar of Android 11+ is turned
  into the window's own (`OnControllableInsetsChangedListener`: the window lost the status bar's control but keeps the
  focus, then `show(statusBars())`, hidden 3 s later). `L/TopEdgeSwipe` (plain Java) cancels for the window's views a
  swipe down from the top edge while the bar is hidden: one in `Launcher.dispatchTouchEvent`, `BarSwipeFrame` and the
  vertical bar's `CornerPassLayout`; the edge is `Launcher.topEdgeSwipeZone()`.
- **A hidden status bar shown for a while (2026-12-14, D-144):** `L/StatusBarPeek` (public; the rules in its Javadoc)
  hides and shows the status bar of one window, the home screen's (made by `SystemBars`, which keeps the colours, the
  navigation bar and the cutout) or the settings'. `peek`/`hidePeek`/`peeking`; the time is
  `Keys.STATUS_BAR_HIDE_TIMEOUT` (`SystemBarRules.hideDelayMs`, 3 to 15 s), which a resume within it does not cut
  (`setHidden`/`attach` keep the peek) and which waits only for a focus the window had while the bar was shown
  (`SystemBarRules.rehide`: a FYT unit's pinned PiP keeps it away); from Android 11 the window shows the bar
  itself the moment `TopEdgeSwipe` sees the swipe down from the top edge (`StatusBarPeek.onEdgeSwipe`, through
  `Launcher.onTopGesture` with `NONE` and `StatusBarPeek.filterTouch`): it cannot hear the system's transient bar,
  whose fake control it keeps. The home screen's swipe down to "Expand notifications" asks `SystemBarRules.downSwipe`
  (`HomeGestures.act`): the bar first, the shade with the next swipe. The surface under the shown bar (`TopEdgeSwipe.surface`: three bars'
  height from the top, the bar's real height in the window, `StatusBarPeek.barHeight`) is a second zone of `TopEdgeSwipe` (`firedAction`: `HIDE_BAR`, `OPEN_SHADE`), in the same three
  windows, acted on by `Launcher.onTopGesture`/`topGestureNow` (`StatusBarPeek.onTopGesture`: the start of the swipe
  and the rest of it); `HomeGestures.down` leaves a touch that begins there alone. With system privileges on Android 10+ an input monitor watches the bar and the surface instead while
  the bar is shown and the window has the focus, or, for the home screen, while the launcher is on the screen
  (`StatusBarPeek.setOnScreen`, `SystemBarRules.monitorWatches`; since 2026-12-15: a FYT unit's pinned PiP keeps the
  focus) (`EdgeSwipeMonitor.start(name, Judge)`, `L/StatusBarMonitorTracker`, plain Java), and the windows' zone is
  0 then (`watchedSurfaceBottom`). Without the monitor the home screen lays small windows over the parts of the PiP
  panes within the surface (2026-12-15: the panes are windows above the launcher's, so a swipe over one never reached
  it): `L/StatusBarSurfaceWindows` (the `StatusBarPeek.SurfaceWindows` it is given; `SystemBarRules.surfaceWindowsBottom`
  says when), one strip per pane part (`L/SurfaceStrips`, pure, from `WindowHost.paneRects`; added only once the
  launcher's window is there, `BarWindows.parentReady`), in the top layer
  (`WindowLayers` `STATUS_BAR_SURFACE`), only while the bar is shown; each strip asks the same `TopEdgeSwipe` and hands
  every other event on at once, live, to the window under the finger (`L/TouchHandOn`, shared with the edge handle;
  `Workspace.findHandOnTarget`), which gets a cancel when a swipe fires. `Workspace.updateEdgeHandle` asks
  `Launcher.refreshStatusBarSurface` when the panes change. The hidden bar's own strip at the top edge is a window that
  takes the touches and hands taps on; where an input monitor may run (`EdgeHandleInput.hiddenBarMonitor`) a monitor
  replaces it at the first finger lifted after the home is bound (`Launcher.onUserTouchEnded`, D-175), and from the start
  only with a pinned PiP set. The monitor watches only while the launcher is in front. Back on the screen from another app (`setOnScreen`, from
  `Launcher.onStart`/`onStop`; `SystemBarRules.hideOnReturn`: not after a stop under `BRIEF_STOP_MS`, a FYT unit's own
  at a wake) the home screen's bar goes at once: a peek ends, and from Android 11 the window asks for the hidden bar
  again (`show` and `hide` in one frame) at its first focus or control of the bar (2026-12-15). From Android 11 the
  bar follows the finger (2026-12-15, D-145): `L/StatusBarDrag` moves it through
  `WindowInsetsController.controlWindowInsetsAnimation` (its `InsetsMover`; a `Mover` fake in the tests), one to one
  with the finger and both ways, and lets it settle by `L/SwipeFollow` (pure: the position; at the lift a finger still
  moving at 150 dp/s or faster decides by its direction, else the half way, D-146; the rest of a 250 ms animation);
  the home screen's swipe down from its take (`HomeGestures.move`,
  `StatusBarPeek.followDown`/`followTouch`), the swipe from the top edge and the swipe up over the surface
  (`onTopGesture`), the FYT monitor's swipe up after its pilfer. Where the window has no control of the bar the bar
  comes or goes at once (`StatusBarDrag.Host.onLost`); the bar's time waits for the finger. The host hears of a drag's
  end on a later turn of the main thread, never inside the insets controller's callbacks, and `StatusBarPeek.setBarShown`
  asks once more on the next frame when the system is busy with the bar (the crash of a swipe from the top edge on the
  A55, 2026-12-15). The settings: `S/SettingsStatusBar` (read
  through `CreatorPrefs`, follows its keys) strips the status bar's inset and a camera cutout's top from the window's
  content root while the user hides it, and lays the window out into the short edges then; when the user hides or shows
  the bar there, `HorizontalBarDimensions.onStatusBarToggled` changes the known size of the pages at once, so the widgets
  and the panes are fitted to it as the settings are left (D-176);
  `SettingsActivity.dispatchTouchEvent` asks `StatusBarPeek.filterTouch`; the phones' pages pad by
  `SettingsActivity.statusBarRoom()`, the top of the content's insets
  (`SettingsStatusBar.contentTop`), and pad again when it changes (`SettingsActivity.followTopRoom`); a creator screen
  pads by `SettingsStatusBar.creatorRoom`. "System bars" in two categories (`LayoutSettings.systemBars`).
- **Direct boot:** in debug builds only (`launcherDirectBoot` in `app/build.gradle.kts`, since 2026-11-26: the first
  version hung the A55 at boot) the launcher shows the wallpaper before the first unlock (`DirectBootPlan`,
  `DirectBootState`). Nothing may read storage when a class loads or in the Launcher's field initializers
  (`StorageAtClassLoadTest`, `LockedStartViewTest`). The package receiver no longer builds the launcher's state.
  At `ACTION_USER_UNLOCKED`, `LauncherApplication` asks Android to load startup preferences,
  including the boot state. `ClassWarmUp` prepares ConstraintLayout, the loader looper,
  AppWidgetManager and the wallpaper service off the main thread. A successful kernel boot id read on this worker is valid
  for the process lifetime. The activity still controls when widget listening starts.
  While a wallpaper-only home waits, the icon cache's worker also preloads PNGs up to the smaller
  of 32 MiB and one eighth of the heap limit. The workspace helper moves its known
  shortcuts to the front of the queue. For large non-FYT launches the same worker can then
  decode from the end of the sorted app list while the loader processes the front. It keeps
  one memory budget across both stages and returns to save priority afterwards. Other loads
  stop preloading at the icon loop. A cache hit supplies the bitmap, legacy flag and title
  together after checking the install and icon size. The default transparent icon plate is
  skipped. External skins keep their own plate.
  `IconCacheNotes` totals the count and decode time of on-demand PNGs between app list reports.
  Reading preference values and starting the services still wait for the full start.
  Since 2026-12-18 the wallpaper-only home (`L/LockedHomeView`, which knows whether its window is shown and has drawn)
  waits up to 1.5 s for a frame after becoming visible. Since 2026-12-20 (D-170) a drawn window also
  waits for two clear keyguard checks at least 100 ms apart in the same visible window, up to 3 s
  from showing it (`DirectBootPlan.LockScreen`, `Launcher.checkHandOff`). A hidden window waits for the lock
  screen's end (`ACTION_USER_PRESENT`) and then 3 s more for the window (the user unlocked into another app), at most
  30 s after the unlock (the A55's lock screen stayed 7.6 s). Since 2026-12-19, late night (D-169), a shown
  wallpaper-only home whose user chose this launcher as the home does not `finish()` at the hand-off:
  `Launcher.replaceWithNextHome` starts the next home in a cleared task with no animation
  (`DirectBootPlan.replaceInPlace`), so the system keeps its window until the new one has drawn; it ends itself if
  that start comes to it (`onNewIntent`) or after `REPLACE_MAX_WAIT_MS` (5 s) with no new home. The start is completed after it: by the next home's
  `onCreate`, by the wallpaper-only home's `onDestroy` once it has handed off, or by the application 31.5 s after the
  unlock when neither comes (`LockedHandOffTest`). So the home never ends with StrictMode on. The providers whose install reads nothing are
  direct boot aware with the launcher (`ShizukuProvider`, androidx's and Ackpine's `FileProvider`, in debug
  LeakCanary's): Android installs them with the process, not one by one on the main thread after the unlock, where
  each waits on system_server (D-152). `LauncherProvider` (it opens its database), `WindowHostVdProvider` and
  androidx.startup's are not.

### The app drawer (round 28)

- `L/AppsCustomizePagedView` still holds the apps (`mAllApps` sorted, `mApps` what shows of them) and now also the
  widgets' pages. `applyFilter()` narrows `mAllApps` first by the tab (`DrawerTabs.appsOf`) and then by the search field
  (`L/AppSearch`, `L/AppSearchBar`); every change of the list goes through it. From Android 11 its field asks for no place on
  the screen, so the keyboard does not move the window (D-219).
  The pager can show apps before the widget picker has loaded. A later widget result updates the
  picker page count and leaves the current app pages in place.
- **Vertical by default:** `L/AppsVerticalView` (a `RecyclerView` in a `FrameLayout`, with the swipe that changes the
  tab) and `L/LetterScroller` (the handle and the bubble, `L/LetterIndex`; since round 29 the handle is the list's
  fraction of its way, `L/ScrollFraction`, and the scroller is hidden when the list does not scroll; since round 30 its dp
  are at least the A55's share of the shorter side, `L/ScrollerSize`; since round 34 the list keeps the scroller's band,
  `ScrollerSize.BAND`, free on both sides, so the names stay clear of the handle; a row is never lower than an icon with
  its name and the drawer's gap, `L/DrawerRows`, so where "Rows" leaves less the list scrolls further); the pager is the
  horizontal choice.
  A completed tab swipe keeps the incoming grid, its bound icons and its snapshot of the
  apps, folder members and icon settings. Only the active grid drives the letter scroller.
  Cancelling keeps the original grid and its scroll position. A new gesture finishes any
  pending tab change before hit testing. In horizontal mode the two pages slide at full
  opacity across a tab boundary. Pages within one tab retain the card animation.
  An icon of the list is dragged through `AppsCustomizePagedView.beginVerticalDrag` (round 29, `L/VerticalDrag`),
  not through the pager's long-press checks.
  The grid is `L/AppsGrid` (plain Java) through `DeviceProfile.updateAllAppsGrid` and the keys `all_apps_grid_*`.
  Since round 32 the list is not built again when it is given the same apps (`L/SameItems`: the same infos, icons,
  titles and names' colour), the pager's pages are loaded at the drawer's opening only when the pager is shown, and
  `AppsCustomizeTabHost` logs the opening's times ("Drawer opened: …").
- **Widgets (round 29, G1 of round 28):** `L/WidgetsListView` in `apps_customize_pane.xml` shows the widgets as a list
  of apps (search, rows that open one at a time, the letter scroller) instead of the pager's widget pages;
  `L/WidgetGroups` (plain Java) groups, orders and filters; the cells are the pager's own `PagedViewWidget`s made by
  `AppsCustomizePagedView.mWidgetsListHost` (dragged through `beginListDrag`, previews on a single background thread).
  Which of the pager, the vertical list and the widgets' list shows the content is one rule, `L/DrawerContent` (plain
  Java), applied by `AppsCustomizePagedView.syncVertical`; a pager covered by a list keeps its pages as empty frames
  (`syncPageItems` fills nothing) and fills them when it is shown (round 29).
  Since round 30 a cell of the list is its preview alone (`PagedViewWidget.useInList`, cropped by
  `VisibleBounds.pixels`), with its texts under it, the rows centred under the search field; each preview request
  carries its size (`WidgetPreviewLoader.getPreview(Object, w, h)`).
  Since round 31 the scroll handle follows `L/ListScroll` (plain Java: fixed rows and the open row's measured height),
  the host's `loadPreview(cell, info, w, h)` takes the box the list gives (not the cell's laid-out size), the arrow is
  `drawable-nodpi/list_arrow.webp` turned, the shortcuts are laid out by `L/ShortcutRows` (plain Java: three or six in a
  row, centred, the icon no larger than an app icon), and a drop from the list closes the open row
  (`WidgetsListView.collapse` from `onDropCompleted`).
  Since round 32 a tap keeps the tapped row where it is (`L/ListToggle`, plain Java: the row's top kept with
  `scrollToPositionWithOffset`, and only the rows and contents that change are told to the list), a cell of the list
  keeps its preview off the window (`PagedViewWidget.useInList`) and the open content bound again for the same app keeps
  its cells (`WidgetsListView.contentKey`). A cell made again starts at the size its preview had
  (`Host.knownPreviewSize`, remembered by `AppsCustomizePagedView` per widget and box), and the scroll handle counts each
  app with its own content's last measured height (`WidgetsListView.mContentPitches`). The adapter has stable ids (an
  app's number, twice, plus one for its content), so a change of the groups keeps each item in its own holder.
  Since round 33 the list has no item animator: an app opens and closes at once, and no row is moved in from above the
  screen.
  Since round 29 `L/WidgetPreviewLoader` keeps the previews of both in an `LruCache` counted in bytes by
  `L/PreviewCachePolicy` (plain Java: a sixteenth of the process's memory, keyed by size and name, given back from
  "running low" on by `Launcher.onTrimMemory`); the old pool of reused bitmaps is gone.
- **Tabs:** `L/DrawerTabs` (plain Java, tested: the rules of D-88), `L/DrawerTabsStore` (one string under `drawer_tabs`,
  read through `CreatorPrefs`), `L/DrawerTabGeometry` (plain Java: sizes and swipe decisions), `L/DrawerTabStrip` (the
  strip, in `apps_customize_pane.xml`, moved above or below the apps by `AppsCustomizePagedView.placeStrip`;
  `L/DrawerSpacing`, plain Java since round 29, gives one gap between the search bar, the strip and the apps). Since
  round 32 the search bar (`L/AppSearchBar`, also the widget list's), the strip's height and names, and the gap are one
  measure, `L/DrawerTopGeometry` (plain Java: units of the A55's dp scaled by the screen's longer side, never below the
  screen's dp; the A55 keeps its pixels; since round 34 a large screen such as the 7862 gets four fifths of the A55's
  shares, `SHARE`); `AppsCustomizePagedView` logs where the top lies ("Drawer top: inset …").
  `AppsCustomizePagedView.syncTabs()` reads the tabs when the drawer opens and when `Launcher`'s preference listener
  sees a key of the tabs. Since round 30 the horizontal drawer with two tabs or more (and no search typed) holds every
  tab's pages one after another (`L/TabPages`, plain Java): a swipe between tabs is a page's scroll, the strip follows
  it (`screenScrolled`), the tab is set where the pages stop (`onPageEndMoving`), and a tap on a tab slides to its
  first page. Since round 32 the main tab ("Apps") moves like any other: its place is a `main <index>` line of the
  stored string, written only when it is not first (a string without it: first, as before). Since round 33 the drawer
  opens, each time, on the first tab of the list, or on the main tab with "Always open the main tab"
  (`DrawerTabs.openingTab`, key `drawer_open_on_main`, a creator key; `syncTabs(true)` from
  `onLauncherTransitionPrepare`).
- **Settings:** "App drawer" is a category of the creator's second screen. "Tabs" opens `S/DrawerTabsFragment` (the tab
  creator, one `RecyclerView` with the categories "Tabs" and "Miscellaneous"; the dragging as `S/BarOrderDialog`'s);
  `S/DrawerTabDialogs` has the add / edit / delete dialogs and is used by the drawer too; `S/DrawerAppsFragment` is the
  list of a tab's apps or of the hidden ones (`L/DrawerAppList` is its model), opened from the dialogs, or by itself from
  the drawer through `SettingsActivity` and the extra `DrawerAppsFragment.EXTRA_TAB`.
- **Built in round 29** (left out of round 28, KI-52 closed): the widget list (above), `L/BarShares` used by the widget
  bar (section 5) and the horizontal bar's switch.
- **Opening and closing (round 36):** `Launcher.showAppsCustomizeHelper` applies the pages' change to the drawer's
  state without an animation, hides the hotseat at once and starts the drawer's own way in without a stagger, so the
  home screen is gone in the drawer's first frame (D-132). A swipe down (`Launcher.closeAllAppsBySwipe`, through Back)
  slides the drawer out in `SWIPE_CLOSE_MS`; `hideAppsCustomizeHelper` applies the workspace's state at once and
  `Launcher.revealHomeWithDrawer` gives the pages, the hotseat, the page indicator and, through
  `Workspace.drawerLeaving` / `drawerLeavingStep`, the bars' windows the drawer's progress
  (`PersistentBarWindow.drawerReveal`), without touch until the end (D-133). `L/DrawerTransition` (plain Java) holds
  the rule of one `LauncherViewPropertyAnimator` per view in a set and the deadline after which a close that did not
  end is cancelled. Where the drawer becomes wholly gone, `Launcher.onDrawerGone` opens the PiP gate (section 7).
- **The drawer under the finger (D-145 to D-149, updated 2026-12-16).** `DrawerDrag` and
  `Launcher.DrawerSlide` use one slide from the first vertical move to the last submitted frame.
  `SwipeFollow` tracks screen Y. A slow drag must pass halfway. A fling at 1000 dp/s or faster
  over the last 100 ms decides by direction. Cancellation restores the origin. Settling takes
  up to 250 ms in proportion to the remaining distance.
  While opening, the activity and both bars can catch a new downward swipe before the first
  frame, during settling or while waiting for the real drawer to draw. The window that got
  DOWN keeps following even across handoff. Taking over drops the old completion callback
  and starts from the current position. At rest `AppsVerticalView` and `AppsCustomizePagedView`
  handle dismissal, leaving list scrolling, the letter index and sideways paging intact.
- **The drawer above the panes.** `DrawerOverlay` is a non-touchable window above the panes,
  bars and statistics. It draws the fixed wallpaper and sliding drawer above a darkening shade.
  `DrawerOverlay.Fence` waits for submitted frames of the cover and then the real drawer.
  Only the temporary backdrop fades at handoff. The activity draws the drawer directly if
  the overlay is unavailable.
  Once covered, `WindowHost.prepareDrawerDismissal` drains hosted displays in parallel off
  the UI thread, keeping the surfaces attached until the host finishes. A reversed opening
  reconnects the displays. Only the current cover can complete the transition. A successful
  detach is reused at surface destruction. `DrawerPanes` pairs removal with restart, and
  `DrawerPipGate` blocks new starts until closing. Ordinary panes return under the closing
  overlay. Pinned FYT panes leave on opening and return when the drawer is gone.
- **Gestures and badges (round 37):** on the horizontal pages each touch goes one way, decided when the finger leaves the
  touch slop and kept to its end (`L/DrawerAxisLock`, plain Java, with `DrawerTabGeometry.sideways`): only a sideways
  one starts the pages (`AppsCustomizePagedView.determineScrollingStart`) and may change the tab past their end, only
  one up or down closes the drawer (`L/DrawerSwipeDismiss`); a pager that took the touch at its start gets a cancel
  (D-136). The badges of the drawer's icons are drawn by `L/DrawerBadgeLayer`, the last child of
  `apps_customize_pane.xml`, above the content, the search bar and the tabs: a `PagedViewIcon` under it leaves its
  badge to it (`DrawerBadgeLayer.above`, `drawBadgeInLayer`), the layer maps each icon's place, scale and alpha up to
  the drawer and draws again only when a signature of the badges changed (a pre-draw listener); which badges and where,
  `L/DrawerBadgeRules` (plain Java). The vertical list's top padding has the badges' room, `L/DrawerBadgeRoom` (plain
  Java), applied in `AppsCustomizePagedView.syncVertical` (D-135).

## 5. Bars

- **Geometry** (pure, tested): `L/BarLayout` (one page's bars: the horizontal bar at the top or bottom, the
  vertical bar left or right, the corner, the insets) and `S/BarLayouts.of()` (reads the preferences once).
  `L/BarConstraints.apply()` rearranges an inflated layout: the bar to the top, the vertical bar mirrored to
  the right, with no extra XML. It also gives the first page's vertical bar the width the launcher counts
  with in place of the layout's share (of the bar's height in portrait, D-61; of the layout's width in
  landscape, since 2026-11-18).
- **Width of the vertical bar** (2026-11-18): `S/VerticalBarDimensions` (pure, tested) works out
  `Launcher.calculatedVerticalBarWidth`, the one width the grid, the panes, the statistics, the creators and
  the bar itself count with. Without "Resizable vertical bar" (or at the slider's default) it is the old 7.1 %
  to the pixel; with it, a share of the longer edge (4–10 %, per orientation, `S/VerticalBarWidthSeekBarPreference`).
  `Launcher.refreshVerticalBarWidth()` reads it again when the launcher is laid out, before it rebuilds after
  the settings, and when the settings change it. The bar's icons follow its width (`BarCapacity.leftIconSize`).
- **Content:** `L/LauncherAppBars` holds the apps of both bars. The lists are stored with LitePal (its context is
  given in `LauncherApplication.attachBaseContext` since round 36, not by a provider, which an early boot may not
  install):
  `com/android/recycler/AppMultiple` for the horizontal bar, `LeftAppMultiple` for the vertical bar. `L/BarCapacity` and `L/BarRows` handle slots and
  preloading. `L/BarIconCount` (2026-11-18, pure): with or without a bar's "Resizable" switch (2026-11-21), the
  user may choose how many icons it shows (1 .. what `BarCapacity` gives it room for, per bar and orientation; nothing chosen = as
  many as fit; a number above a newly smaller room is lowered and stored lowered). The settings work the room
  out live (`S/BarIconLimits`, `BarCapacity.leftCapacityFor`); the launcher counts with the room it measures.
  `L/BarLayoutPrefs` publishes LauncherPrefs after the startup worker completes its first
  read. The vertical bar uses in-memory measurements until then. A measurement or reset
  made before the file was ready takes precedence over its saved value.
  `L/BarIconBatch` collects requests for missing app icons across both bars while a single worker
  loads them. Package changes requeue in-flight requests. The main thread publishes the results
  together and refreshes only the requesting bars.
  On non-FYT devices the bars also prepare the drawer and add buttons off the UI thread.
  The worker tries the drawer's validated disk icon before opening another app's resources.
- **Bar on every page:**
  - "Display horizontal bar" (round 29, `display_horizontal_bar`, a creator setting): off, `HorizontalBarPlacement`
    gives no bar and no reserved cell on any page, `Workspace.createUserPage` takes the layout without the widget bar
    and hides the bar's views, and `DrawerAccess` makes the swipe up the way to the drawer;
    `SettingsFragmentSecond.updateHorizontalBarRows` hides the bar's rows; with the bar, `updateWidgetBarRows` shows
    "Music widget" only with the music widget and "Fit the apps to their icons" only with the apps list
    (`S/WidgetBarRows`, pure, tested; round 33). "Music widget" opens `S/BarMusicFragment` (D-195), the home
    widgets' editor for the bar's. Its arrangement (`L/BarMusicLayout`, pure) is stored once it differs from the usual one;
    `WidgetBarLayout.apply` then puts `L/BarMusicBox` in the place of the usual inside, and without one the bar is built
    as ever. `S/BarMusicPreview` is that box with the areas to drag. `L/BarMusicActions` has the widget's tap and long touch, the
    latter armed by a touch that comes down (`LauncherMusicWidget.onBarTouchDown`). "Weather widget" opens
    `S/BarWeatherFragment` (D-198), which shares its lists with the date's page (`S/BarElementsFragment`); `L/BarWeather` (pure)
    has the order and the rows, `L/BarWeatherLayout` places them in its own measure once something is changed. Since 2026-12-01 (D-113) the widget bar is the
    user layout's bar (no `widget_bar` key) and every element has the width the user gave it with the sliders of
    `BarOrderFragment` (`L/BarShares`, `WidgetBarLayout.storedWidth`; nothing is shared out for a hidden element, a hidden
    drawer button stays at no width). Since round 32 the widths always fit the bar (`BarShares.fit`: the last elements
    of the order narrowed, none below its minimum), and an element turned off gives its width to its neighbours in both
    orientations when its "hide" option is shared (`BarShares.withoutElement`). `WidgetBarLayout.apply` builds the bar
    of the page and of the window from `WidgetBarLayout.barShares`; the window sets the same widths in pixels (`Workspace.forceOriginalSizes`, `L/BarWindowWidths`,
    plain Java), the hidden button gets no listener there, and `BarCapacity.bottomRecyclerWidth` counts the icons for the
    list's width. A bar with nothing left turns "Display horizontal bar" off (`BarShares.empty`).
  - `L/HorizontalBarPlacement` and `L/VerticalBarPlacement` decide where each bar is drawn. A bar on every
    page is its window on every page, the first one too, moving or at rest (2026-11-16): the pages move
    under it and nothing is swapped while they move (`PersistentBarWindow.action`; the vertical window waits for
    the drawer to be wholly in before it parks, `verticalAction`, since round 31; since round 36 it is at alpha 0
    without touch from the transition's start, `ALPHA_DRAWER_COMING` from `Workspace.onLauncherTransitionPrepare`,
    D-132; after a swipe or under the finger the workspace's transition starts only at the drawer's end, D-146). With the vertical bar on
    every page and the horizontal one on the first page only, `L/VerticalBarCorner` keeps the vertical window
    at the whole height and the bar inside it leaves the corner to the first page's horizontal bar while that
    lies across its strip (an animated inset, touches there handed to the launcher's window). With "Infinite scroll"
    it follows the first page where it is drawn beside the seam (`PagedView.seamShiftForPage`, 2026-12-14).
  - `L/PersistentBarWindow` is the logic of the window that stays put while the pages move (pre-built, so
    showing it costs nothing); `L/VerticalBarWindow` is the vertical bar's window. Both windows stay while an
    app is in front (2026-11-16): the system hides and shows them with the launcher's window, as it does the
    panes, so nothing is built or swapped on a return.
  - `L/BarWindows` (2026-11-16): the bars' windows, the auto-hide bar's and the edge handle's are sub-windows
    of the launcher's window (through the activity's window manager): under every floating button and
    overlay, no permission to draw over other apps needed (D-64). Layers from the bottom (2026-11-18): the
    panes of the PiPs (panels), the statistics window on the home screen (`BarWindows.HOME_STATS_TYPE`, a
    sub-panel added by `CanbusService.addHomeStatsWindow`), the bars on every page (`EVERY_PAGE_TYPE`, the
    layer above sub-panels, falling back to lower layers if refused). Since round 33 the auto-hide bar and the edge
    handle are in that top layer too (`L/WindowLayers`, plain Java: the types and the order): the handle is added again
    after the bars on every page (`HorizontalBarEdgeHandle.raise`), the bar at each reveal, so both lie above the
    vertical bar and the panes; before, as panels, they lay under them. The drawer's overlay while it slides after a
    swipe or under the finger (`WindowLayers` `DRAWER_OVERLAY`, `L/DrawerOverlay`, D-146) is added in that layer at
    the start of each move, so it lies above all of them. The page indicator (`PAGE_INDICATOR`, `L/HomePageIndicator`,
    D-188) is in that layer as well, under the drawer's overlay. The statistics over an app stay an overlay. On Android 10 and older `L/ImeAnchor` (round 29) is
    the top of those layers: a one-pixel window that may take the input method, added again after every bar and the
    statistics window, so the keyboard (drawn above its target window) is above all of them. From Android 12, while
    the keyboard is shown, a bar's window that shows nothing (alpha 0, parked or in standby) has its view INVISIBLE, so
    that the system does not block the keyboard's touches through it (round 32, `L/HiddenWindows`,
    `BarWindows.applyRootVisibility`; `DragLayer.onApplyWindowInsets` tells `Workspace.onImeShown`, which logs the
    windows over the keyboard).
  - `L/PageBarSwap` (2026-11-15): while a bar's window is shown, the first page's own bar is hidden; it is
    hidden from the moment the page is built (the windows are built in the page's first frame) and seen
    only while the window steps aside (overview, drag, folder, all apps) or could not be added. A swap
    happens only then, at rest: the page's bar is shown first, the window goes after the page has drawn
    it, and back the other way; at once both ways while the launcher is not in front, and (round 32) the vertical
    bar's window at once when it is parked under the wholly open drawer (`PersistentBarWindow.parkWaitsForPage`).
    The hidden horizontal bar has one collapsed bar (round 33, `HorizontalBarPlacement.pageCollapsedShown`; round 32's
    rule covered only the arrow and asked whether the corner was drawn): the first page's strip (`iv_list_bg`) and
    arrow (`show_bar`) are hidden while the vertical bar's window is shown and the first page's hidden bar is the button
    in its corner, whatever page is shown (`Workspace.syncPageCollapsedBar` after every change of the window).
  - `L/BarGhostRule` and `L/PageBarGhost`: while the bars' windows step aside and the pages are seen (the
    overview, a drag of any kind, an open folder, the list of apps of a bar; 2026-11-19 also at full size) every
    page after the first draws a recording of the bars' windows in their strips (`Canvas.drawPicture`, no bitmap on
    Android 9+). `L/BarSwipeFrame` feeds a swipe on a bar's window to the pages and logs when they take it.
    A bottom navigation inset changes the window height and padding. The child keeps its final
    height even during the first pass. `L/BarWeatherLayout` uses the XML percentages to measure
    the weather rows directly in a fixed box and falls back to ConstraintLayout otherwise.
  - `L/PageBox` and `L/TopBarFrame` keep the windows on the page's box, below the status bar and the
    cut-out. The box is taken from a page **at rest** (`PageBox.pageRestLeft`), never from the pager's own
    edge: the pager is measured much wider than the screen and centred, so its left edge is thousands of
    pixels off screen (the cause of the vertical bar's window on the wrong side, fixed 2026-11-13).
    `L/VerticalWindowFrame` trusts the measured bar only when it lies inside that box.
- **Backgrounds** (2026-11-13): `L/BackgroundChoice` (a picture by name, the user's own colour, or none),
  `L/BarBackground` (the one resolver for the first page's bars, both windows, the widgets, the stats window
  and the creators), `L/BackgroundAngle` + `L/RotatedDrawable` (the picture turned for the side the bar is
  on; the view is not turned), `L/RoundedColorDrawable`. The bar backgrounds are part of the live look
  (`WidgetStyler.isLookSetting`, `Workspace.applyBarBackgrounds`).
- **Home icons and Drawer icons** use separate `L/IconTarget` keys. Each reads the old shared values until the
  user makes a choice. `L/IconThemes.forView` loads external pictures off the UI thread. `L/IconCatalogue` reads
  appfilter, grayscale_icon_map and greyscale_icon_map from XML resources, raw resources or assets. When a pack is
  chosen and an app still shows its own picture, `L/IconPackMisses` (pure, tested; 2026-12-19) writes one `Icons` line
  per pack and app or item saying why: not in the appfilter (or the saved index says so), a drawable the pack lacks,
  a picture that failed to load, an item without an activity, or a picture chosen in Edit shortcut. The two switches in Home icons
  let `com/android/recycler/BarIconImage.bind` apply the home theme and shape independently to each bar.
- **Apps a pack does not have** (D-210): while `IconTarget.missingKey` is on, `IconThemes.replacement` asks `L/MissingIcons` for
  an icon in two colours, those of `IconTarget.missing`: the user's pair for the apps in `missingAppsKey`, else those of the
  chosen style (D-215), which `IconThemes.Pack.missingStyle` reads from the pack's own icons on the worker. They are a part of
  `PictureKey`, so the pictures are kept as those of a pack. `L/IconGlyph` (plain Java) finds the sign in the app's own picture
  and the two colours in one of the pack. `S/MissingIconsPage` is the list with the pair, on the pages `home_missing_icons` and
  `drawer_missing_icons` of `LayoutSettings`; `S/IconColorPicker` talks to its page over `IconColorPicker.Page`, which the
  editor of a shortcut implements too (its mode `colors-<hex>`, `IconColors.ofMode`). `L/SettingsIcon` draws the launcher's
  own "Settings" where it has a shape or two colours (D-211). "Material You without an icon pack" (D-213) is the same with an
  empty pack: `IconTarget.withoutPack` says so to the settings, and the code of the icons has no case for it.
- **Icons that outlive the process (D-216, D-217):** `L/IconSet.HOME` keeps what `MissingIcons` made (signs, pairs, finished pictures by an
  `L/IconFrame`, as `IconPackDiskCache.Frame` does for the pictures of a pack), `L/IconSet.DRAWER` the pictures of `DrawerIcons`,
  `L/IconSet.READY` what `AppIconDiskCache` and `IconPackDiskCache` have as PNGs, decoded: by the checksums or the key of the PNG, so
  that these two alone decide what is valid.
  `L/IconSetFile` (plain Java) is the file: a table and runs of pixels, mapped into memory. Every entry has a stamp of what it
  was made from. `IconThemes.preload` opens the first set, the first worker that needs a PNG the third, `DrawerIcons` the second.
  It also says when the start is over (`IconSet.startIsOver`): only from then on are they written. `IconThemes.invalidate` tells
  it of an updated package.
  `L/LauncherAppBars.refreshIconShapes` checks the adapters' signatures when the settings change.
- **Auto-hide and the edge handle:**
  - `L/HorizontalBarEdgeHandle` is the window, on the left or right edge.
  - `L/HorizontalBarEdgeGesture` recognises the inward swipe; `L/EdgeHandleGeometry`, `L/EdgeHandleInput`
    and `L/EdgeHandlePass` do the rest.
  - On Android 10 system units the handle window takes no touches. `L/EdgeSwipeMonitor` and
    `L/EdgeMonitorTracker` watch an input monitor and pilfer only the opening swipe.
  - Elsewhere the handle holds a touch and then hands it on to the window under the finger through
    `L/TouchHandOn` (a pane's view tree, or an injection on an ActivityView's display), which the status bar's
    surface windows share (`L/StatusBarSurfaceWindows`).
- **Widget bar** (the music widget on the horizontal bar): `L/WidgetBarLayout`, `L/WidgetBarPlan`,
  `L/WidgetBarLines` (four arrangements: two lines either way round, or one line either way round).
  `L/MarqueeRestart` keeps the title scrolling in whichever of the two bars is bound.
- **The order of the horizontal bar's elements** (2026-11-20): `L/BarOrder` (pure, tested) holds the order per
  orientation, what is shown and how each element is tied; `L/BarOrderLayout` ties the elements of the page's bar
  (`Workspace.createUserPage`, after `WidgetBarLayout`) and of the bar's window (`Workspace.forceOriginalSizes`,
  after the sizes) from that one source. `WidgetBarLayout` only widens the music widget.
- **The apps list fitted or hidden** (2026-11-21, D-80; Fit tight to the icons since round 33):
  `L/WidgetBarLayout.barShares` gives every element's width share: the user's (`BarShares.fit`), none for a hidden
  element (`appsHidden`: only in the user layout's widget bar), and with "Fit the apps to their icons" the list as wide
  as its tiles. The rules are pure in `L/WidgetBarPlan` (tested): a fitted tile is the tightest pitch,
  `BarCapacity.MIN_SLOT_PITCH` × the icon (`fittedTilePx`); the list is as wide as its tiles plus a pixel, never wider
  than the user's width (`fittedAppsShare`); the room it gives up goes to the music, else to the date and the weather in
  proportion (`giveUpAppsRoom`); with none of them shown the list is not fitted (`fitHasTaker`).
  `WidgetBarLayout.fittedTilePx` is the one place both sides ask: `AppListAdapter.applyTileMetrics` makes its tiles
  that wide, `barShares` the list. `barShares` feeds the page's bar, the window (`forceOriginalSizesLayoutTwo`) and the
  music cover (`MusicWidgetSizer`). The order screen's bar shows the user's widths, not the fitted ones (its sliders
  store what they show). The portrait list and weather keep the height of their usual width (`keptRatio`). A hidden
  list is GONE; every place that shows the list again asks `WidgetBarLayout.appsListVisibility`, and
  `HomeLayoutRecovery.snapshot` does not judge it.

## 6. Layout creator

- `S/CreatorScreen.newInstance(page)` + `S/DrawViewScreen` is one creator for every page (since 2026-11-08).
- `S/CreatorPage` is the pure description of a page; `L/CreatorBars` and `S/CreatorBarMarks` draw the
  bars as they look on the home screen.
- `S/CreatorAppStats` + `S/DrawViewAppStats` is the creator of the stats window **over other apps**. It
  shows the bare screen, without the launcher's bars, because no bar is there when the window is shown.
  (The stats window of the home screen is placed in the page creator above.)
- `S/RectangleTouchHelper` and `S/GridGeometry` handle touch and the grid.

## 7. PiP panes

On cold non-FYT hosted starts, `U/WindowHostSplash.dismissColdWhenReady` and `U/ColdPaneCover`
wait for launch, task readiness and a readable surface buffer where supported. The existing
worker submits a one-pixel status probe. Display, surface and cover changes invalidate stale
results. A protected surface can use the task fallback. The host, launch, frame and overall
timeouts bound the wait. FYT, swaps and divider drags retain their existing handling.

- **Owner:** `U/WindowHost` belongs to one `Launcher` instance and is never static. `U/WindowHostSinglePane`
  and `U/WindowHostDualPane` (`U/DualSplitBounds`) build on it, `U/WindowUtil` moves and removes panes, and
  `U/PaneWindows` handles the pane windows.
- **Backends:**
  - Android 8–10 as a system app: `U/WindowHostActivityView`, the framework's hidden ActivityView, unmodified
    by FYT. Helpers: `U/WindowHostReparenter`, `U/WindowHostAvReaper` (frees retired displays), and
    `U/WindowHostSplash`.
  - Everything else: `U/WindowHostVdView`. A VirtualDisplay renders into the pane's `SurfaceView`, touches
    are injected, and apps start with `setLaunchDisplayId`. Created through the VD host
    (`U/WindowHostVdDisplay`, `U/WindowHostVdProvider`, `U/WindowHostVdShizuku*`).
- **Lifecycle rules:**
  - On a configuration-change recreation, the panes are handed over to the new activity (`panes handed over`).
  - An app opened full screen comes back to its pane as it is. `U/PaneLaunchFlags` starts a pane's app with
    `NEW_TASK | RESET_TASK_IF_NEEDED` only, as the home screen does.
  - Panes start one after another: the next one when the previous one is drawing, the visible page first.
  - Panes wait for a VD host that is still attaching (`U/HostAwait`).
  - `U/PaneYieldWatcher` removes the panes when HiCar or the 360° camera comes to the front on a non-system
    launcher.
  - While the pages move, pane windows are moved with a budget on Android 14+ (`U/PaneWindows`), where
    window relayout is asynchronous.
- **The drawer's gate (round 36, D-134):** `L/DrawerPipGate` (plain Java) is shut by `Launcher.showAllApps` and opened
  by `Launcher.onDrawerGone`; every start of a pane asks it at its last moment (`LauncherPipStarter`'s check with
  `L/PipStartRule`, `WindowUtil.openPip` / `openMultiplePips` / `launchNextPane` / `openPinnedPip`, the single and dual
  panes' `startNow`, the watchdog), and `openPip` marks the panes as up through `markIfStillWanted`. The close to the
  home screen starts the panes once (`PipStartRule.startsAfterDrawer`), also while the pages are rebuilt (round 37). A
  close cut by an opening leaves the gate shut: `hideAppsCustomizeHelper` takes the count of openings at its start and
  `DrawerPipGate.closedSince` opens the gate only if none came since (round 37). An opening by a swipe or the finger
  shuts it at its start but leaves the panes up under the drawer until its end (`Launcher.leaveHomeForDrawer`), and
  the close starts them only where they went (`mPanesLeftForDrawer`), at its start under the drawer's overlay; with a
  pinned pane, at the opening's start and at the close's end, as before (D-146, section 4).
- **Pinned PiP:** `L/PinnedPip`, `U/PinnedPipLaunch`, `L/LauncherPipStarter`. `L/PinnedPipFocus` is a 1×1
  overlay that takes the input focus so the launcher gets the keyboard beside the pinned PiP (D-44; the
  owner confirmed it on 2026-11-12).
- **Extras:** floating app-switch buttons in `S/FabOverlayService` (since round 34 they lie in `S/FabBounds`: the real
  screen below the status bar, less the navigation bar where it is visible; the log line "Floating buttons' area: …");
  the status-bar swipe area in `S/StatusBarSwipeDetector` (system only; its window lies on one thread of its own for the
  whole process). From the first finger lifted after the home is bound an input monitor takes its place on Android 10+
  (`L/StatusBarPageMonitor`, the rules in `L/StatusBarPageGate`, plain Java): only a sideways swipe is taken (D-175).

- **App widgets:** `L/LauncherAppWidgetHostView` applies the content off the main thread; a widget whose
  content fails shows its preview and opens its app on a tap, and `L/WidgetRecovery` says how its app is asked
  to send it again (options change always; APPWIDGET_UPDATE as the system or through a root host, D-66).
  The host's id is a constant, `L/WidgetHostId.ID` = 0, in every start (`Launcher.APPWIDGET_HOST_ID`): the system sends
  a widget's updates only to the host whose id allocated it, and the users' widgets belong to host 0. Until 2026-12-19
  the id was read when the `Launcher` class loaded: 0 in a start with the user unlocked (`LauncherProvider` loads the
  class before the application set the FYT value), 1090 in the start before the first unlock (D-154, KI-75).
  `LauncherAppWidgetHost` keeps the ids of the widgets it shows (`L/ShownWidgetIds`), its own list beside the
  system's (`getAppWidgetIds()`, which names only the widgets the host owns).
  Package changes and `onProvidersChanged` share the picker's background query on `LauncherWidgetSort`.
  The first query covers changes during boot. Opening the picker or asking about an app's widgets
  can start it ahead of the timer. `L/OnePending` runs on the main thread and groups later changes
  over 500 ms. A change during a query schedules one more pass. This only affects the picker.
  At a fresh start the host first listens after the first draw, at the first widget bind or after
  the one-second fallback, whichever comes first. Restored activities listen immediately.
  The host listens again (`LauncherAppWidgetHost.listenAgain()`, which counts and logs the updates the system had
  kept back: the system stops sending updates to a host after one it could not deliver) at every return to the home
  screen (`Launcher.onStart`, D-153) and after a boot (`L/WidgetBootRefresh`, pure, tested; 2026-12-18), 20 s after
  the home's first frame, where the app of every
  widget shown that the host owns is asked to draw it again by the same options change
  (`LauncherAppWidgetHostView.askToRedraw`, off the main thread); a widget shown that the host does not own is
  logged ("does not own it": remove it and add it again). A widget whose first content came more than 1 s after its bind logs it once (`WidgetUpdate`).
  A widget's configuration screen is opened by the system for the launcher as the widget's host
  (`Launcher.startWidgetConfiguration`, `L/WidgetConfigure`, 2026-11-19), so a screen its app does not export
  opens too; if it cannot, a widget with optional configuration is added without it, any other is not added.

## 8. Media widgets

- **Views:** `L/LauncherMusicWidget`, `L/LauncherRadioWidget`. Both music bar layouts centre the
  four square buttons in clickable `FrameLayout` cells. Sizing and text: `L/MusicWidgetPlan`,
  `L/MusicWidgetSizer`, `L/MusicWidgetText`, `L/RadioWidgetPlan`, `L/RadioWidgetSizer`; the bar's music widget the
  user arranged sizes itself (`L/BarMusicBox`, D-195). Look:
  `L/WidgetStyle` + `L/WidgetStyler` + `L/ViewTint`. Colors are view tints, never color filters on shared
  drawables (rule R2, 2026-11-08). The one exception (round 33): a liked heart (`music_favorite_p`, a layer-list of
  `heart_fill` and `heart_outline`) has only its outline coloured, by a filter on that layer of a mutated copy
  (`ViewTint.tintBackgroundLayer`, `L/HeartTint`, `LauncherMusicWidget.tintHeart`); its red inside stays. Since 2026-11-13 the tint is any colour or none ("Default"), chosen in
  `L/colorpicker/ColorPicker` (a text mode, and a background mode with an alpha slider; `L/ColorAlpha`).
- **Any player:** `L/NotificationListener.kt` (media sessions) and `L/MediaTransportController`. With no
  cover the player's app icon is shown; with no session a widget button opens the last player.
  `L/TitleTag` (2026-11-15) says whether a title or an artist is a value or a placeholder ("Unknown",
  "<unknown>", "null", empty: whole values only). `L/PlayPauseRequest` (2026-11-15): a tap's symbol is shown
  at once on both play/pause buttons and kept until the player answers or 2 s pass; a second tap meanwhile
  is not taken.
- **Sound channel:** `com.syu.ms` switches the MCU's sound channel when a media app comes up (1 radio,
  3 Bluetooth, 8 FYT music, 10 third party; on the 7870 also 7 internet radio). `NotificationListener.kt`
  restores the channel that was playing after the panes start their apps, unless the user tapped something.
  Taps on panes are seen through `U/UserTouches`, a system-wide input monitor (D-31).
- **FYT stock sources:**
  - `C/StockSources` decides which source is shown: `com.syu.music` on 7862/8581; `com.syu.media` music,
    online radio and BT on 7870; the radio on both.
  - The other pieces are `C/MusicService`, `C/StockRadioSource`, `C/StockBtSource`, `C/SyuMediaClient` and
    `C/SyuMediaFiles` (covers read directly or through the host).
  - The radio's lines (round 31): `C/StockRadioSource` reads com.syu.ms module 1 (codes 1, 26 PS, 13 RT, 5 PTY);
    `C/RadioLines` (plain Java) makes the widget's two lines (PS above, RT below) and `C/RdsPty` names the programme
    type, put first on the second line with "Programme type of the radio".
    Since 2026-12-31 (D-222) `C/RdsText` cleans PS and RT, and with "Station name next to the track" `RadioLines.StationPlace`
    puts the text and the station on the first line. `C/RadioStationState` also gives the name typed in `com.syu.media`.
  - Which player is shown (D-223): `C/SyuMediaClient` reads each player of `com.syu.media` once a second while it plays; a
    failed read is no play state. `C/StockKindArbiter` lets a player take over when it starts, or when the one shown does not
    play. `C/StockBtSource` shows a change of song once, 300 ms after its first text.
  - The 7870's covers and position (2026-11-21): `C/StockBtCover` says when BT's cover file is this song's (the
    first song after a start takes any file, a cleared title is the same song, the change kept on the elapsed
    clock); `L/FileCover` reads a file's picture with `MediaMetadataRetriever` and `L/FileCoverRetry` reads once more
    a file that could not be opened; `L/PausedCover` keeps the cover drawn in a pause and on a widget built again.
    `L/PositionSlider` (D-81): the home widget's `music_position` slider, on every unit since 2026-11-22, in one
    of three modes: SEEK (a knob; com.syu.media's files move through `SyuMediaClient.seekTo`, IPlayer transaction
    12, and a session's own app through `MediaTransportController.seekToPosition` where its session has a length
    and `ACTION_SEEK_TO`, `canSeek`), SHOW (the position without a knob: BT, stations, a player that cannot seek)
    and GREY (empty: no length, or a live stream). `L/LauncherMusicWidget.canSeekNow` asks once per player, title
    and state, and logs `MusicWidget: slider <pkg> seek|show`; the thin `music_progress` stays in the layout,
    hidden.
- **Favorites (the heart):** `L/MediaFavoriteController`.
  - `com.syu.media` favorites are written to its library; FM favorites are read-only
    (`C/SyuMediaRadioFavorites`).
  - The like status comes from `S/SpotifyRating` (Spotify Web API, PKCE, a client ID the user enters, the
    refresh token in preferences) or `S/FytRating` (the separate *fYT Rating* app `vasyl.fytrating`; the
    launcher holds no Google credentials; `S/FytRatingBridgeStarter` starts it). `S/RatingReplyRule`
    handles a bridge that answers without a rating: its reason is logged and its wake activity is started
    once (`KNOWN_ISSUES.md` KI-32).
- **App widgets:** none of the launcher's own since round 28 (the four `com/syu/widget/Date*Provider` were removed);
  `com/syu/widget/` keeps `TimeUpdateReceiver` (it refreshes the clock and date views of the home screen) and
  `util/TimeUtil`. Widgets of other apps are hosted as always (`LauncherAppWidgetHost`).

## 9. CAN bus and fuel statistics

- **FYT IPC:** `com/syu/ipc` and `com/syu/module` (decompiled) connect to `com.syu.ms` over binder: modules,
  `DATA[]` codes, callbacks. The per-car callbacks are in `com/syu/module/canbus` (729 files), including the
  7870's own path (`com/syu/module/canbus/HandlerCanbus7870`).
  `DeviceIdentity.isFyt()` gates both paths to `com.syu.ms`, including on debug builds. An
  unknown FYT chipset qualifies. Having a package of the same name on a phone does not.
  `MsToolkitConnection` binds the service and dispatches to the CAN, main, sound and CAN update
  observers on its main handler. It also reconnects after service loss. `CarStates.getCar`
  returns null off FYT and otherwise owns the separate `RemoteTools` worker and module listeners.
  The statistics view is independent of the CAN subscriptions. On phones the fuel model
  already requests no GPS updates (`LocationNeed`).
- **Service:** `S/CanbusService`, a started (sticky) service; it does not call `startForeground`.
  - It reads the fuel, range, speed and RPM codes and draws the stats window over the home screen and
    chosen apps.
  - The current app comes from `S/StateAccessibilityService` or `S/ForegroundAppTracker` (through the host).
- **Library:**
  - `S/CanbusLibrary` reads the asset `canbus_library.txt`, or `canbus_library_7870.txt` on the 7870
    (format v4: each car's screen class, its requests, its fuel and range codes and its unit).
  - `S/CanbusLibraryImport` and `S/CanbusLibraryExport` import and export it.
  - `S/CanbusClasses` names a car's class without loading it.
  - The library is built by `canbus_library/build_canbus_library.py`.
- **Code reader:** `S/CanbusRecorder` records every code, then `S/CanbusCodeEstimator` and
  `S/ReaderGuesses` guess what the codes mean. `S/CanbusFrames` decodes raw CAN-box frames.
  `S/CanbusCodeInspector` is the passive inspector.
  - `S/CanbusAutoCheck` runs the reader once per car while driving.
  - Files go to `Download/Launcher66_Canbus`.
- **Estimate** (where the car gives no value): `S/FuelModel` (v3, power-based), `S/FuelSpeedThreshold`,
  `S/RoadGrade`, `S/FuelUnit`, `S/ConsumptionUnits`. Shown only with "Estimate below the car's threshold"
  (`fuel_estimate`, a creator setting, off by default since round 29: `FuelModel.setEstimateOn`, read by
  `CanbusService.showFuelEstimate`); the model learns either way.
- **GPS** (2026-11-20): `S/LocationNeed` (pure, tested) says how often the service asks for it: none on a unit without
  a canbus or when nothing needs it, every 5 s while only a drive has to be seen (the code check waiting, the pair of
  codes counting its driving time), every 0.5 s for the estimate's speed or altitude, the scale of the speed code and
  the code check's start and recording. `CanbusService.updateLocationNeed()` follows every change of those.
- **Stats window:** `S/StatsWindowSize`, `S/StatsOverlayAlpha` (full alpha through the host; the window is
  laid out again whenever the limit reaches 1 after it was laid out under less, `needsRelayout`),
  `S/StatsBarFit` (the bars move the window, never resize it).
  - `S/StatsWindowRule` (plain Java, 2026-11-13) says which window may be shown: the home screen's only
    while the launcher is in front, an app's only over that app. `CanbusService` removes a window that
    does not belong to what is in front (`onLauncherStopped`, `enforceWindowOwner`).
  - Its background is a `BackgroundChoice` like the widgets'; `S/StatsBackgroundMigration` turned the old
    six settings into it once.
  - Its place while the pages scroll (`CanbusService.updateStatsPositionForScroll`, `addStatsView`) is
    `PagedView.pageOffsetForPane` (the workspace's): with "Infinite scroll" the window follows its page across the seam between the
    last page and page 0 (2026-12-14).
- **Background** [H]: newer `com.syu.canbus` builds shift the `DATA[n]` indices (+11 for the PSA family).
  `claude/prompts/archive/analysis/canbus-app-comparison-2026-10-30.md` has the details.

## 10. Night mode, location and weather

- **Night mode:** `S/NightModeService` (`S/DayNightMode`); `S/SunTask` (sunrise and sunset from
  api.sunrise-sunset.org, with a fallback); `S/DayNightBrightness` (a minimum night brightness on the 7870);
  `S/HeadlightNightMode`. It changes the wallpaper and brightness, not the system dark mode. The launcher
  declares `uiMode` so that it is not recreated.
- **Reading the wallpaper** (2026-11-13): `S/HomeWallpaperSource` is the one place; `S/WallpaperAccess`
  (plain Java) lists the ways worth trying on a device, in order: the system's API where it gives the real
  picture, then the privileged host, then no picture (the colours, and the user picks an image). Used by
  the background selectors and by "Save the day / night wallpaper". Since 2026-11-15 a copy of every wallpaper
  the launcher sets itself (`S/OwnWallpaperCopy`, valid while the system's wallpaper id is unchanged) comes
  after the system's API; "Pick wallpaper" opens the settings' picker (`S/WallpaperPickerLauncher`), and a
  mode without a saved picture leaves the wallpaper (`S/NightWallpaperRule`). From 2026-11-16 the permission
  flow (`L/LauncherPermissionFlow`, step `ALL_FILES`) asks for access to all files on Android 13+, which the
  system API needs for the picture: through the host's `allowAppOp`, else on the screen of Settings.
  Since 2026-11-27 (round 29) the backdrop of the background selectors is decoded no bigger than it must be to
  cover the real screen (`S/SampleSize`, plain Java: the largest power of two that still covers it), and the
  night mode's decode keeps its half size but goes smaller for a picture far bigger than the screen turned
  either way. "Save the day / night wallpaper" still reads the picture whole.
- **Diagnostics added 2026-11-15:** `L/HiddenApiProbe` (one compat report when a hidden member the launcher
  looks up is missing; system flavour) and `L/PinnedPipHealth` (a log line when a pinned app keeps coming
  to the front).
- **Location:** `S/DeviceLocation`. The platform location comes first; Play services (`S/GmsLocation`) is
  used only as a way out (`S/LocationChoice`). Since round 36 both hand the system a static listener that reaches the
  receiver through `S/LocationRelay`, emptied when the request is removed: Android 10 keeps the listener after
  `removeUpdates`, and it held a destroyed `CanbusService`.
- **Weather:** `com/syu/weather/WeatherManager` (OpenWeather), `L/LauncherWeather`, `L/WeatherNeed`. It
  stops while no weather is shown. The API key and exact coordinates are redacted from the logs.

## 11. Wake, sleep and boot

- `S/WakeSignals` merges every signal into one state: ACC from `com.syu.ms` (`U_ACC_ON`), the display state,
  screen broadcasts, unlock, dream, a poll, CPU suspend and a process restart. FYT's black screen
  (`U_BLACK_SCREEN`) is neither a sleep nor a wake. It raises `onMcuOff()` when the MCU goes off.
- `S/WakeDetection` acts on that state for the whole process: logcat, home in front, panes, the last app.
  `S/WakeDetectionService` only keeps the process alive.
- "Start on wake" (2026-11-22, D-83): after a real wake (not a process start, `WakeSignals.RESTART`)
  `WakeDetection.onWake` plans `L/ColdStart.startForWake` 3 s later (`postForGeneration`, so a new sleep cancels
  it). Its thread starts the apps of `S/AppListAutostartDialogFragment`'s list `wake_autostart_packages` 3 s apart
  (Display Media Titles and JamesDSP by their broadcasts without BOOT_COMPLETED, the others by their launch
  activity), checking before each that the unit is still awake. `S/WakeAutostartPlan` (pure, tested) says what
  comes back to the front after the last one: the launcher (home on wake, or home in front before the sleep), the
  app from before the sleep, or nothing when the user did something or none of the started apps is in front. The
  same dialog edits both lists (its argument names the list); the Unisoc power sync releases the apps of both.
- On FYT the launcher comes to the top 300 ms after ACC off, so that `com.syu.ms` finds the launcher on top
  when it notes its "top app" at MCU off (D-28).
  The checks for an app restored by the MCU at boot or wake run only on FYT. Other devices
  continue to use Android display and sleep signals and the launcher's own last app setting.
- `L/LauncherWake` and `L/UnisocPowerWhitelist` are the other pieces. `L/SysCalls` keeps calls into
  `system_server` off the main thread, because this ROM stalls them for seconds at boot.
- `com/syu/car/CarStates` holds what `com.syu.ms` reports (ACC, MCU, the sound channel, the navigation
  package).

## 12. Diagnostics

- **Logcat:** `S/LogcatWorker` is the capture engine.
  - Captures fall back to private storage until shared storage is mounted.
  - File names come from `S/LogFileName`, e.g. `reboot_full_<time>.txt`.
  - The rest: `S/LogcatDefaults` (off in release, on in debug), `S/LogClockShift`, `S/MainStallPlaces`,
    `S/LogcatStopButton` (an overlay stop button).
  - The full log needs uid 1000 or a host (`S/HostProcess`).
  - A full part cut on time while logcat is behind (`DrainPlan`, D-84) is followed by the launcher's own lines from
    its last line to the end of the capture, read as the app (`S/OwnLogTail`, plain Java: `logcat -d --pid`, 5 s and
    20,000 lines at most; 2026-12-19).
  - Every capture's header names the build: version, git commit (`BuildConfig.GIT_COMMIT`, from `git rev-parse` at
    configuration), variant, install time and install folder (`S/BuildIdentity`, plain Java; 2026-12-19: three logs
    came from an older install than the owner believed). The crash report and the app's first line name the commit.
- **Reports** in `Download/Launcher66_Logs`: `crash_pid_<time>.txt` (`S/CrashLogger`) and
  `compat_pid_<time>.txt` (`S/FytCompat`).
- **Health line (round 32):** every 30 minutes the Launcher logs one line built by `L/HealthLine` (plain Java):
  process uptime, Java heap used/max, native heap, threads, the widget previews' cache
  (`WidgetPreviewLoader.cachedBytes`) and the bars' icon cache. Only counters in memory, so it runs on the main
  thread.
- **Debug only:** `L/MediaDebugDump.kt`, `L/MemoryTracker`/`L/MemoryDumpActivity`, LeakCanary. Since round 32
  `LeakCanaryInit` also marks the framework's `AccessibilityService$IAccessibilityServiceClientWrapper` references
  (`mContext`, `mCallback`) as not the app's, as it did for the notification listener's wrapper. Since 2026-12-18
  LeakCanary installs itself 3 s after a normal full start. At boot it waits 30 s, then for an idle
  main queue or 5 s more (`L/LeakCanaryPlan`, KI-79). Its old provider ran on the main thread
  after the first unlock (KI-74, D-152). Its
  "Leaks" shortcut is off, and its file provider is `LeakCanaryDumpFileProvider`, androidx's, which reads its paths
  only when a heap dump is shared.

## 13. Settings, updater, skins, performance

- **Settings:** `S/SettingsActivity` with `S/SettingsFragmentFirst` and `S/SettingsFragmentSecond` (2.1k and
  2.6k lines), the preferences in `res/xml/`, and many `S/Custom*Preference` classes. `S/Keys` holds the
  preference keys; their stored values are kept across renames (`DECISIONS.md` D-09).
  - `S/HomeSettingsSnapshot` compares the preferences after the main screen first resumes with
    those on Home or Back. An unchanged visit, log capture and automatic sun data leave the bar
    windows in place. Edits, explicit layout flags, safe mode, direct editors and restored activities
    keep the pending update. A previous pending update survives an unchanged visit.
  - The second screen (reachable while the user layout is on) starts with "Home screen layout": the rows
    and columns sliders (`S/GridSeekBarPreference`) and the start page. "Home icons" and "Drawer icons"
    (`S/LayoutSettings.appearance`) end with the category "Label": "Display label" (`L/IconLabels`), "Icon text size" (`S/IconTextSizePreference`, a
    slider in per cent of `L/IconTextSize.standardPx`) and "Icon text color". "Home grid" and "Drawer grid"
    (`S/LayoutSettings.grid`) end with "Icon position" (`S/IconPlacePreference`; the control is `S/IconPlaceView`, its
    geometry the pure `S/IconPlaceArrows`, which also decides what a touch means: an arrow's margin, else a field of the 3x3).
  - Since round 28: one accent colour for the settings (`L/ThemeAccent`, `L/AccentPainter`: every row as it is
    attached, every switch, the dialogs; the colour is the user's only with the creator on), and the screens that are
    not preference lists (`S/DrawerTabsFragment`, `S/DrawerAppsFragment`, `S/NotificationBadgesFragment`'s rows) use
    `AccentPainter.attach` too; the text of a filled button is `ThemeAccent.onButton`, black only on a really light
    colour (D-174), the badge and the letter bubble keep `onColor`; `S/SettingsSystemBars` gives a screen of
    that kind the room of the system bars.
  - Every screen has its own title bar in the style `SettingsHeading` (`settings_heading.xml`, `bar_order_heading.xml`, the
    two of the drawer); `SettingsSystemBars.mainPage` puts it over the two main lists, and the action bar is never
    shown (D-186). At its end is `S/SettingsBackButton`, bound by `SettingsSystemBars` and shown or hidden by
    `SettingsStatusBar.follow` while the user hides the status bar.
  - Since round 29: a row that is off is drawn at 38 % (`S/SettingsRowDim`), applied on every bind by
    `S/DimmingPreferenceAdapter`, the adapter of the three preference screens (`S/CustomPreferenceColorAdapter` of
    the first screen extends it). The theme's text colours have no disabled state, so nothing else dims a row.
    The same adapter puts the chosen colour at the end of the title of a colour's row (`S/ColorMark`, D-208).
  - Since round 29 "Settings text size" (`S/SettingsTextScale`, plain Java; the slider `S/SettingsTextScaleSeekBarPreference`,
    the first row of "Layout"): `SettingsActivity.attachBaseContext` multiplies the activity's font scale by it (on FYT
    units only the font scale is overridden), `SettingsActivity.withoutTextScale` gives the creator's screens their
    scale back, and above 100 % `S/DimmingPreferenceAdapter` lets every title and summary wrap without a limit.
  - Small pieces: `S/ButtonTextFit` (the text of the small buttons in a row), `S/CompatInfoText` (FYT-only
    lines of two info texts), `S/BackgroundSelectorDialog` with `S/ColorTileDrawable` and
    `S/SelectedFrameDrawable`, `L/FabButtons`.
  - The list's place (2026-11-18, D-73): `S/SettingsScrollMemory` (pure) and `S/SettingsScroll` keep it while a
    row's window is in front and give it back to the new screen before its first layout. The rows that size their
    own buttons do it when bound, before their first measure (`S/SettingsRowSizing`, 2026-11-19), so a row coming
    in at the top while the list is scrolled up does not push it.
  - The dialogs (2026-11-20, D-78): `S/SettingsDialogs` gives every one of them the theme `SettingsDialog`, the
    settings' dark colours, and the fields their colours. The order of the horizontal bar's elements is
    `S/BarOrderDialog` (a row in "Bars", a list dragged with `ItemTouchHelper`). Since round 30 the background selector,
    the colour picker and the lists of apps are sized by `S/SettingsDialogSize` (plain Java; `S/DialogFrames` for the
    lists' frames), and the dialogs' text by `S/DialogText` (a settings row's title size).
  - A turn of the screen (2026-11-21, D-82): on a phone `SettingsActivity` is created again for each orientation.
    `S/SettingsDialogMemory` (pure) and `S/DialogTurn` bring an open plain dialog back on the new screen with its
    fields' texts (each screen's `TURN_DIALOGS`); `S/HandedWork` (pure) hands a download, a wallpaper save or a
    canbus import to the new screen with its progress dialog; `S/ColorPickerTargets` binds a colour picker that came
    back; `S/CenterCrop` / `S/CenterCropDrawable` draw the background selector's wallpaper without stretching, and
    the selector is sized from the settings' window.
  - The rows (2026-11-20, D-79): a nested row keeps its 16dp under the text on the row itself, with or without a
    summary, so a divider below never sits under its title; "Bars" has three sections with a divider between.
  - The first screen (2026-12-14): `S/LayoutSettings` builds "Layout"; above it `S/NotDefaultBanner` shows a red
    framed row while another app is the home app (checked at every `onResume`, `resolveActivity` of the HOME intent)
    and opens `Settings.ACTION_HOME_SETTINGS`; `S/StockLayoutRows` hides "Popup menu" and
    "Notification badges" with the stock layout (D-137; "Own OpenWeather API key" is on the page "Weather widget"
    in the creator's "Bars" since 2026-12-23, which the stock layout does not show either). "Restart launcher" asks in a
    dialog, then `S/LauncherRestart` brings the launcher to the front, closes the settings and, from
    `SettingsActivity.onDestroy`, commits the preference files on a thread and ends the process (D-138).
  - **The backup (2026-12-25, D-214)**, also in "Launcher management": `S/BackupWork`, a fragment without a view, asks for the
    file, the user and the system (`ACTION_APPWIDGET_BIND`) and keeps the step over a turn of the screen. `L/LauncherBackup`
    collects and replaces: the tables through `LauncherProvider`, without a notification and in one `applyBatch` on the
    model's thread, then files, widgets' looks and preferences. It is handed to `LauncherRestart.request`, which runs it
    between the end of the settings and the end of the process. `L/BackupScope` (pure) says what belongs in a backup,
    `L/BackupFile` (pure) is the zip: a header with the format and the number of parts, typed values as `.properties`, files.
    `S/GridSampleView` (the grid preview) takes the drawer's apps (`AllAppsList.snapshot()`, by name, at most 64) and
    themes their icons on its loader thread. `S/LayoutSettings` draws in the settings' own context, so its pages are
    the size of the other screens: the scaled density away from FYT units, the unit's own on them (D-141; until
    `c58f592` it had a context at the reference phone's proportions on FYT units).
- **Icon position (D-184):** `L/IconPlace` (pure) gives the area of an icon's view in its cell for one of nine places. On
  the home screen `ShortcutAndWidgetContainer.placeIcon` applies it after every `LayoutParams.setup()`, and
  `iconBox()` gives `CellLayout` the same area for a folder's ring, the outline of a drop and the target of a new folder;
  in the drawer `PagedViewIcon.placeIn` does, for the pages (`PagedViewCellLayoutChildren`) and the list
  (`AppsVerticalView`, the rest of the cell as margins). Without a choice none of it runs.
- **Folders of the home screen (D-200):** the page "Folders" is `S/LayoutSettings.folders`, which "Edit" in the menu of a folder
  opens alone (`homeFolderIntent`). `L/FolderLook` reads the shape, the layout of the icons and the label, and says what of
  the label is the folders' own. `L/FolderPreviewLayout` (pure) has the places of the icons and makes them fit into the
  outline. `L/FolderIcon` uses both for the closed folder, its drag rings included; without a choice it keeps
  `computePreviewItemDrawingParams`. The preview is `S/FolderSample`, drawn by `S/GridSampleView`, the tiles are
  `S/FolderLayoutChoices` and `S/ShapeChoices`.
- **Folders of the drawer (D-205):** the same page. `S/DrawerFoldersFragment` extends `S/LayoutSettings`: its creator is a
  `PreferenceCategory` with a preference for each tab and folder, and "Folder order" is its row too, as the folders and
  their order are one value (`L/DrawerFolders`). `L/DrawerFolderLook` reads the look (keys `drawer_folder_...`) and makes the picture
  with `L/FolderLook` and `L/FolderPreviewLayout`; without a choice `DrawerFolderItem.preview` draws it as ever. The binds of the
  drawer do not know of it: `L/DrawerFolderStyles` puts it on after them, in the vertical list by a binder round the usual
  one (`AppsVerticalView.setFolderStyle`), on the horizontal pages by listeners of the views added. It is made in
  `LauncherApplication.runDeferredStartupWork` only when a look is stored, or by the settings, starts once the home is bound
  and idle or the user begins to open the drawer, and undoes everything when the look goes. `L/ShortcutRestyle` redraws an
  edited icon's folders in it.
- **The drawer's finished icons (D-209):** `PagedViewIcon`, `DrawerFolderItem` and `DrawerFolderLook` take an app's picture from
  `DrawerIcons.of`. Until `L/DrawerIcons` has begun, and for icons that are there at once, that is
  `ShortcutEditor.drawable` as before. Then it is a `DrawerIcons.Picture`, which draws the finished bitmap or, until that comes,
  the last one. It begins after the start (`AfterStart`, made in `LauncherApplication.runDeferredStartupWork`) or in
  `AppsCustomizePagedView.onLauncherTransitionPrepare`, and gives the views that are bound their pictures in place. The pictures
  are made by the same code as before, on its own threads and from a copy of the app's icon, so what the home screen
  keeps (`IconStyle`) stays; those of the last time come from `IconSet.DRAWER` (D-216). `DrawerOverlay.refresh` draws the sliding drawer again when some arrive.
- **"Restore defaults" (D-204):** the button is in `layout_settings_screen` and in the badges' page; `S/RestoreDefaults` shows it and
  asks, and `S/LayoutSettings.onCreateView` says for each page what is asked and reset.
- **Notices of the home screen (D-185):** `L/StartNoticePlan` (pure: cycles, openings, which of the two is due),
  `L/StartNotices` (made in `LauncherApplication.runDeferredStartupWork`, follows the activities' callbacks; the wakes come
  from `S/WakeDetection.onWake`), `S/UpdateNotice` (the dialog with the update), `S/HomeAppPrompt` (Android's question).
- **Page indicator (D-188):** `S/PageIndicatorPreference` is the row (off, a tap turns it on; on, it opens the dialog: `S/SwitchDialogPreference`),
  `S/PageIndicatorDialog` the looks and the size, in the list's child FragmentManager so that it is there again on the
  way back from `S/PageIndicatorEditor` with `S/PageIndicatorCanvas`, the screen of the place and the colour.
  `L/PageIndicatorGeometry` (pure) says where the elements are at any point of a swipe, `L/PageIndicatorLook` reads the
  settings, `L/PageIndicatorPainter` draws all of them. The strip of the place's screen follows "Resizable horizontal bar"
  (`HorizontalBarDimensions.boxBarHeight`, D-221). On the home screen `L/HomePageIndicator` has the window: made in
  `LauncherApplication.runDeferredStartupWork` only when the switch is on, or by the switch; it follows the activities'
  callbacks, adds a strip that takes no touch once the home is bound and the main thread idle, reads
  `PagedView.scrollXForThisFrame` in each frame while the pages move, and adds itself again above a bar that came later
  (`L/PageIndicatorWindowRule`, pure). The statistics' place is left out by a clip (`CanbusService.homeStatsUnderBars`).
  `L/PageIndicator` and `L/PageIndicatorMarker` are something else, the original launcher's: the drawer's pages show them
  (`apps_customize_pane.xml`), while the one in `launcher.xml` is `gone` and the workspace has no reference to it.
- **Corners of the widgets (D-194):** the page "App widgets" is `S/LayoutSettings.appWidgets` with the sample
  `S/WidgetCornerPreview`. `L/WidgetCorners` (pure) says what of a widget is rounded. `L/HomeWidgetCorners` is made in
  `LauncherApplication.runDeferredStartupWork` only when a radius is stored, or by the slider; once the home is bound it
  looks at the widgets after each layout of the launcher's window, and before a frame at those in sight that changed, cuts
  them by their outline, gives shapes the radius, and undoes all of it when the radius goes. Where the cards are is read
  from their pixels (`L/WidgetPaint`, `L/WidgetPixels`, pure), and a corner an app painted rounder is filled by
  `L/CornerFilling` in the widget's overlay (D-196). `L/SpilledBackground` takes the launcher's own widgets' pictures past
  the cut where their corners are rounder.
- **Home in the settings (D-190):** `L/SettingsHomeReturn`, with the rule in `L/HomeReturnRule` (pure).
- **Updater:** `S/VersionChecker` reads `github.com/vasyl91/FYT-Launcher-Mod/releases/latest`, downloads
  `system_release_<v>.apk` or `standard_release_<v>.apk`, and installs it with Ackpine. `S/ReleasesPage`
  copies the link when there is no browser. The download's thread also checks the file (`S/UpdateApkCheck`: not
  empty, a ZIP) and makes its `FileProvider` address; the main thread only starts the install, and the file is
  deleted on a thread of its own (StrictMode, 2026-12-14).
- **Skins:** `com/fyt/skin/` (`SkinManager`, `SkinFactory`), FYT only.
- **Performance:** `L/perf/BaselineProfileCompiler.kt` compiles the launcher with its profile:
  - 90 s after a new APK's first start;
  - then after 3, 14 and 30 days, once there have been enough sessions.

  It does this itself as uid 1000, or through the host.

## 14. Data storage

| Store | Where | Holds |
|---|---|---|
| SQLite `launcher66.db`, version 15 | `L/LauncherProvider` | favorites (icons, folders, widgets) and screens |
| LitePal `yl_ui66`, version 1 | `assets/litepal.xml`, `com/android/recycler/AppMultiple`, `LeftAppMultiple` | the apps of the horizontal and vertical bars |
| SharedPreferences | `S/Keys`, `res/xml/*preferences*.xml` | all settings, rectangles, CAN codes, Spotify tokens, session counters |
| Asset libraries | `assets/canbus_library*.txt` + a user import | per-car CAN data |
| Files | `Download/Launcher66_Logs`, `Download/Launcher66_Canbus`, app files dir | logs, reports, reader output, the skin APK, the icon disk cache (`L/AppIconDiskCache`) |

There is no server and there are no user accounts.

## 15. External services and apps

| Service | Used by | Notes |
|---|---|---|
| api.openweathermap.org | `WeatherManager` | the key is a constant in the source, by the owner's decision (D-26) |
| api.sunrise-sunset.org | `SunTask` | |
| accounts.spotify.com, api.spotify.com | `SpotifyRating` | OAuth PKCE, no client secret |
| github.com releases | `VersionChecker`, `FytRating` (the bridge's release page), Shizuku Next link | |
| fYT Rating app (`vasyl.fytrating`) | `FytRating` | intents; owns the Google account |
| Shizuku | VD host path | `rikka.shizuku` provider |
| FYT system apps: `com.syu.ms`, `com.syu.canbus`, `com.syu.media`, `com.syu.music`, `com.syu.radio` | IPC, widgets, fuel statistics | decompiled copies in the zips of `archive/decompiled/` |

## 16. Cross-cutting rules

- No main-thread I/O; StrictMode runs in release too.
- No arithmetic on `R.*` ids (`ResourceIdArithmeticTest`), and no resource ids in `switch`/`case`.
- `L/Launcher` keeps delegates for the ten helper classes split out of it (`LauncherWeather`,
  `HomeLayoutRecovery`, `LauncherWake`, `LauncherPipStarter`, `LauncherPermissionFlow`, `LauncherFab`,
  `LauncherAppBars`, `LauncherMusicWidget`, `LauncherRadioWidget`, `LauncherWallpaperPicker`; D-36).
- Logic in plain Java classes with JUnit 5 tests (110 test files under `app/src/test/java`, 1011 tests).
- Rules R1–R3 (2026-11-08) are written in the Javadoc of the classes that enforce them:
  - R1 in `WorkspaceLoadWatch` and `LauncherModel`;
  - R2 in `WidgetStyle`, `WidgetStyler` and `ViewTint`;
  - R3 in `RectOverlap` and `DrawViewScreen`.
- 59 string resource files (`res/values*/strings.xml`).

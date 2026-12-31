# Decisions

Important technical and product decisions. Last consolidated on 2026-11-12 from the code, git, the briefs
(`prompts/archive/`), the 15 chat reports (`chat_archive/CHAT_01.MD` … `CHAT_15.MD`) and the owner's answers
of that day. D-52 … D-57 were added on 2026-11-13 with round 13, D-58 … D-63 on 2026-11-15 with round 14,
D-64 and D-65 on 2026-11-16 with round 15, D-66 with round 16, D-67 with round 19, D-68 … D-74 with round 22
(2026-11-18/19), D-75 and D-76 with round 23 (2026-11-20), D-93 … D-100 with round 29 (2026-11-27), D-101 … D-105 with round 30 (2026-11-27, evening), D-106 … D-112 with round 31 (2026-11-28), D-114 … D-118 with round 32 (2026-12-02), D-119 … D-124 with round 33 (2026-12-03), D-125 … D-127 with round 34 and D-128 … D-130 with round 35 (both 2026-12-03), D-131 … D-134 with round 36 (2026-12-10) D-135, D-136 with round 37 (2026-12-10) D-137, D-138 with the owner's requests of 2026-12-14 and D-139 … D-141 with the owner's further requests of the same day, D-142 and D-143 with the owner's requests of the same late night, and D-144 with the owner's requests after the test of
`6dd6598` (notes added after the owner's A55 tests of 2026-12-15), D-145 with the owner's requests after the A55 test
of `ef56509` … `3233066` (2026-12-15) and D-146 with the owner's requests after the A55 test of `a5c889d` … `7a5215f`
(2026-12-15, later).

## How to read this file

**Status of a decision:**

- **ACTIVE**: in force, and the code follows it.
- **SUPERSEDED**: replaced by a later decision, which the entry names. Kept for the reasoning.
- **REJECTED**: proposed or tried, then turned down or reverted. Do not bring it back without asking.
- **UNDER_REVIEW**: implemented or proposed, but not confirmed by the owner or on a device.

**Who decided** matters as much as the status:

- *Owner* means the owner chose it, in a chat or through a brief. Do not undo it without asking.
- *Assistant* means a Claude session chose it while implementing and nobody objected. It can be revisited
  with a reason.

**Evidence tags:** [V] the code or a commit shows it · [H] a brief or a chat report states it · [U] unknown.
Where no reason was recorded the entry says so. Do not invent one.

Sources are written as `CHAT_nn` (a report in `chat_archive/`), a brief's date (a file in
`prompts/archive/`), a commit hash, or a file.

Add new entries at the end with the next number. Never delete an entry; change its status and name the
entry that replaces it.

## Index

| ID | Decision | Status | By |
|---|---|---|---|
| D-01 | Two flavors from one codebase | ACTIVE | Owner |
| D-02 | Public AOSP test key committed | ACTIVE | Owner |
| D-03 | Platform by chipset, media by package | ACTIVE | Owner |
| D-04 | Panes through own virtual displays and a VD host | ACTIVE | Owner / Assistant |
| D-05 | What the standard flavor does not get through the host | ACTIVE | Owner (brief) |
| D-06 | Logcat: build-type defaults, never forced | ACTIVE | Owner |
| D-07 | StrictMode in release builds | ACTIVE | Owner |
| D-08 | The launcher handles `uiMode`; panes survive a recreation | ACTIVE | Owner (brief) |
| D-09 | Preference keys keep their stored values | ACTIVE | Owner (brief) |
| D-10 | Strings in all 59 languages | ACTIVE | Owner |
| D-11 | FYT firmware code fails soft | ACTIVE | Owner (brief) |
| D-12 | CAN bus: one library, requests only where needed | ACTIVE | Owner (brief) |
| D-13 | The fuel estimate is a fallback | ACTIVE | Owner (brief) |
| D-14 | `com.syu.media` is never forced | ACTIVE | Owner (brief) |
| D-15 | Framework warnings that are not fixed | ACTIVE | Owner (brief) |
| D-16 | The stats window is only moved by the bars | ACTIVE | Owner |
| D-17 | Rules R1–R3 | ACTIVE | Assistant (brief), owner asked for lasting fixes |
| D-18 | Bars at either side; the handle catches only the swipe | ACTIVE | Owner |
| D-19 | Location: the platform first | ACTIVE | Owner |
| D-20 | Night brightness floor only on the 7870 | ACTIVE | Owner |
| D-21 | The launcher compiles itself with its Baseline Profile | ACTIVE | Owner |
| D-22 | The updater downloads its own flavor's asset | ACTIVE | Owner |
| D-23 | Google Maps' minimal UI is solved outside the launcher | ACTIVE | Owner |
| D-24 | Reverted changes (table) | REJECTED | Owner |
| D-25 | Development process | ACTIVE | Owner |
| D-26 | The OpenWeather key stays hardcoded | ACTIVE | Owner |
| D-27 | Wake and sleep from every signal, for the whole process | ACTIVE | Assistant, on the owner's request |
| D-28 | Home screen in front: only against what the device opens | ACTIVE | Owner |
| D-29 | The launcher never overwrites the system's navigation app | ACTIVE | Owner (requirement) |
| D-30 | Last app comes back when "home screen on top" is off | ACTIVE | Owner |
| D-31 | Sound channel: a tap is told from an app that came up by itself | ACTIVE | Owner (requirement) / Assistant |
| D-32 | Stock sources are overlays; the launcher never starts the stock player | ACTIVE | Owner (brief) |
| D-33 | Music favorites: each player's own way | ACTIVE | Owner / Assistant |
| D-34 | Pinned PiP on FYT: mode 6 up to Android 10, the waits stay | ACTIVE | Owner / Assistant |
| D-35 | Review scope and intentional behaviours | ACTIVE | Owner |
| D-36 | `Launcher.java` split into helpers, then stopped | ACTIVE | Owner |
| D-37 | The Magisk module version stays 1.0.0 | ACTIVE | Owner |
| D-38 | Never do arithmetic on `R.*` ids | ACTIVE | Assistant |
| D-39 | Exported components: validated, not closed | ACTIVE | Assistant |
| D-40 | Left bar capacity from the visible icon | ACTIVE | Owner (brief) |
| D-41 | Date widget fitted to its box | ACTIVE | Assistant |
| D-42 | Screen numbers, overlaps, Spotify sign-in (round 2026-11-04) | ACTIVE | Owner (brief) |
| D-43 | Repository layout: `claude/` and `archive/` | ACTIVE | Owner |
| D-44 | Focus overlay for the keyboard beside the pinned PiP | ACTIVE | Assistant; confirmed by the owner |
| D-45 | Pinned PiP only on units with `com.syu.music` | SUPERSEDED by D-03 | Owner (brief) |
| D-46 | New strings in English only | SUPERSEDED by D-10 | Owner (brief) |
| D-47 | Date widget with AppCompat autosize | SUPERSEDED by D-41 | Owner (brief) |
| D-48 | Fixed 45 s workspace-load watchdog | SUPERSEDED by D-17 (R1) | Assistant |
| D-49 | Rejected proposals (table) | REJECTED | Owner |
| D-50 | History before 1.2.1 is not reconstructed | ACTIVE | Owner |
| D-51 | Room and Compose are not planned | ACTIVE | Owner |
| D-52 | The grid of a page is the area the bars leave; rows and columns can be set | ACTIVE | Owner |
| D-53 | The wallpaper from one source with fallbacks; a host errand without a new module version | ACTIVE | Owner |
| D-54 | Text and button colour: any colour, or "Default" | ACTIVE | Owner |
| D-55 | One background choice for the fuel stats window | ACTIVE | Owner |
| D-56 | "Home screen layout" on the second settings screen | ACTIVE | Owner |
| D-57 | Choices the assistant made in round 13 (table) | UNDER_REVIEW | Assistant |
| D-58 | "Pick wallpaper" opens the wallpaper picker of the settings | ACTIVE | Owner |
| D-59 | Night mode without a saved picture leaves the wallpaper | ACTIVE | Owner |
| D-60 | Android 16: the host reads the wallpaper before any all-files access | ACTIVE | Owner |
| D-61 | The vertical bar is as wide as the launcher counts it | ACTIVE | Owner |
| D-62 | The scope of round 14 in `KNOWN_ISSUES.md` | ACTIVE | Owner |
| D-63 | Choices the assistant made in round 14 (table) | UNDER_REVIEW | Assistant |
| D-64 | The bars' windows are panels of the launcher's window, under every floating button | ACTIVE | Owner (requirement) / Assistant |
| D-65 | Icons and widgets may lie under the statistics window | ACTIVE | Owner |
| D-66 | A widget that cannot be shown shows its preview, and its app is told to update it | ACTIVE | Owner |
| D-67 | A bar on every page stands still: one window, no swap while the pages move | ACTIVE | Owner (requirement) / Assistant |
| D-68 | Robolectric for the tests of views | ACTIVE | Owner |
| D-69 | The statistics window on the home screen lies under the bars, over the panes | ACTIVE (D-119 put the auto-hide bar and the edge handle above the bars) | Owner (requirement) / Assistant |
| D-70 | The vertical bar's width may be set, 4–10 % of the longer edge | ACTIVE | Owner |
| D-71 | The number of app icons on each bar may be set | ACTIVE | Owner |
| D-72 | "Transparent status bar" in "Home screen layout" | ACTIVE | Owner |
| D-73 | The settings list keeps its place; the guides lie below the app bar | ACTIVE | Owner |
| D-74 | Choices the assistant made in round 22 (table) | UNDER_REVIEW | Assistant |
| D-75 | The home screen is checked when it changes, without timers | ACTIVE | Owner |
| D-76 | The fuel statistics ask for the GPS only while something needs it | ACTIVE | Owner (approved plan) |
| D-77 | The order of the horizontal bar's elements may be chosen, per orientation | ACTIVE | Owner |
| D-78 | The dialogs of the settings have the settings' colours | ACTIVE | Owner |
| D-79 | "Bars" has three sections; no blank summaries above dividers | ACTIVE | Owner |
| D-80 | The apps list may be fitted to its icons or hidden, its room to the widgets | ACTIVE (D-122 changed the fitting) | Owner |
| D-81 | A position slider on the 7870's home music widget | ACTIVE | Owner (tester's request) / Assistant |
| D-82 | An open dialog and work in progress come back after a turn of the screen | ACTIVE | Owner |
| D-83 | "Start on wake", a list of its own; "Start on boot" only at a cold start | ACTIVE | Owner |
| D-84 | A stop of the logcat ends within seconds | ACTIVE | Owner |
| D-85 | "Stock layout" turns off everything of the layout creator | ACTIVE | Owner |
| D-86 | One accent colour for the settings, chosen in "Set global theme color" | ACTIVE | Owner |
| D-87 | The room of the widget bar goes to the other elements by one rule | SUPERSEDED by D-113 | Owner / Assistant |
| D-88 | The app drawer: vertical by default, a search bar, a grid of its own, tabs | ACTIVE (D-94 changed the keep rule, D-114 the main tab's place, D-116 the strip's height) | Owner |
| D-89 | The widget list | ACTIVE (round 29) | Owner / Assistant |
| D-90 | Notification badges | ACTIVE (D-95 changed the size) | Owner |
| D-91 | Gestures on the home screen, and the double tap | ACTIVE for the touches; its settings SUPERSEDED by D-201 | Owner |
| D-92 | Free widgets and overlap | ACTIVE (D-96 changed the placement) | Owner |
| D-93 | CI in batches | ACTIVE | Owner |
| D-94 | "Keep apps in main app tab" only with the two stricter rules | ACTIVE | Owner |
| D-95 | The badges' size: a slider of the visible icon | ACTIVE | Owner |
| D-96 | Freeform and overlapping widgets land where they are let go | ACTIVE | Owner / Assistant |
| D-97 | The fuel estimate below the car's threshold only when switched on | ACTIVE | Owner |
| D-98 | The settings' text size, 70–150 % | ACTIVE | Owner |
| D-99 | Direct boot in debug builds only; at the unlock the locked launcher ends | ACTIVE | Owner / Assistant |
| D-100 | The 7862's keyboard of a PiP above the bars, by an anchor window | ACTIVE (the 7862, 2026-11-27) | Owner (the request) / Assistant |
| D-101 | The background selector, the colour picker and the lists of apps one size | ACTIVE | Owner |
| D-102 | The dialogs' text as large as the settings' rows | ACTIVE | Owner |
| D-103 | The horizontal drawer's tabs as one row of pages | ACTIVE | Owner / Assistant |
| D-104 | The list of widgets: the widgets themselves, the brief's texts, centred | ACTIVE | Owner |
| D-105 | A widget's frame is the rectangle it is seen in | ACTIVE | Assistant (after the owner's test) |
| D-106 | Widgets that may overlap hold no cells at the load, nor an outline in a drag | ACTIVE | Owner (the fault) / Assistant |
| D-107 | The drawer's tab: chosen when the finger is lifted, a tap shows its first page at once | ACTIVE | Owner |
| D-108 | The widget list's shortcuts, arrow and drop | ACTIVE | Owner |
| D-109 | The vertical bar's window parks only when the drawer is wholly in | ACTIVE (round 33: it fades out with the drawer; the A55 and the 7862, 2026-12-03) | Assistant (after the owner's report) |
| D-110 | A badge stands a tenth of its height past the icon's edges | ACTIVE | Owner |
| D-111 | The music widget: "Only the known title and artist" | ACTIVE | Owner |
| D-112 | The radio's RDS in the music widget: PS above, RT below, PTY with a switch | ACTIVE | Owner |
| D-113 | The user sets the widths of the bar's elements; the widget bar is the user layout's bar | ACTIVE (round 32: the widths always fit; the A55 confirmed, 2026-12-03; D-122: the fitted list's room) | Owner |
| D-114 | The drawer's main tab moves like any other | ACTIVE (the A55, 2026-12-03) | Owner |
| D-115 | Recents leaves the home screen on its page | ACTIVE (the A55, 2026-12-03; the 7862 not tried) | Owner |
| D-116 | The drawer's top in one unit: the search field, the tab strip and the gaps | ACTIVE (changed 2026-12-03: four fifths of the A55's share, the 7862 not tried since; the A55 as before) | Owner (the fault) / Assistant |
| D-117 | The bar's music cover keeps a gap from the screen's left edge | SUPERSEDED by D-195 (2026-12-23) | Owner (the fault) / Assistant |
| D-118 | The position slider's unplayed part in its own, greyer colour | ACTIVE (the A55, 2026-12-03) | Owner |
| D-119 | The auto-hide bar and its edge handle in the top layer of the launcher's windows | ACTIVE (the A55 and the 7862, 2026-12-03) | Owner (requirement) / Assistant |
| D-120 | The drawer opens on the first tab of the list; a switch opens it on the main tab | ACTIVE (the A55 and the 7862, 2026-12-03) | Owner |
| D-121 | A liked heart's outline in the buttons' colour, its inside red | ACTIVE (the A55 and the 7862, 2026-12-03) | Owner |
| D-122 | "Fit the apps to their icons": the tiles as close as icons may stand | ACTIVE (the A55 and the 7862, 2026-12-03) | Owner (the choice) / Assistant |
| D-123 | The widget list opens and closes an app without animation | ACTIVE (the A55 and the 7862, 2026-12-03) | Owner |
| D-124 | The widget bar's rows in "Bars" only for what the bar shows | ACTIVE (the A55 and the 7862, 2026-12-03) | Owner |
| D-125 | The floating buttons reach the screen's edges, or a visible navigation bar's | ACTIVE (not tried on a device) | Owner |
| D-126 | The drawer's vertical list keeps the letter scroller's band free on both sides | ACTIVE (not tried on a device) | Owner (the fault) / Assistant |
| D-127 | A row of the drawer's vertical list is never lower than an icon with its name and the gap | ACTIVE (not tried on a device) | Owner |
| D-128 | A long press on an item of the home screen opens a menu; a move hands over to the drag | ACTIVE (not tried on a device) | Owner / Assistant |
| D-129 | The app's notifications in the item menu and in a dialog, only with the badges | ACTIVE (not tried on a device) | Owner / Assistant |
| D-130 | The menu's Widgets opens the app's row at the top of the whole widget list | ACTIVE (not tried on a device) | Owner |
| D-131 | The home screen reads every setting of the creator through one gate (`HomePrefs`) | ACTIVE (not tried on a device) | Owner / Assistant |
| D-132 | The home screen goes at once when the drawer opens | ACTIVE (changed by D-146 for a swipe and the finger; not tried on a device) | Owner |
| D-133 | A swipe down reveals the home screen with the drawer's slide | ACTIVE (changed by D-146 for a swipe and the finger; not tried on a device) | Owner |
| D-134 | No PiP pane while any of the drawer is seen; one start once it is gone | ACTIVE (changed in round 37; the owner confirmed round 37, 2026-12-10; changed by D-146 for a swipe and the finger, not tried on a device) | Owner / Assistant |
| D-135 | The drawer's badges above everything in the drawer, from one layer; room above the vertical list | ACTIVE (the owner confirmed, 2026-12-10) | Owner / Assistant |
| D-136 | The horizontal drawer's pages move only with a sideways swipe | ACTIVE (the owner confirmed, 2026-12-10) | Owner |
| D-137 | "Stock layout" gets the basic look only | ACTIVE (not tried on a device) | Owner |
| D-138 | "Restart launcher" asks first and starts the process anew | ACTIVE (not tried on a device) | Owner |
| D-139 | "Reshape legacy icons", on by default; a free-standing logo on a colour that matches it | ACTIVE (not tried on a device) | Owner / Assistant |
| D-140 | "Show notification bar" off: a full-screen home, the bar with the first swipe; both bars may be transparent | ACTIVE (not tried on a device) | Owner |
| D-141 | On FYT units the new screens, the shortcut editor and the item menu are the size of the other settings | ACTIVE (changed the same night: the item menu's text no larger than a settings title; 2026-12-15: 30 % larger on a 2000x1200 screen; not tried on a device) | Owner |
| D-142 | "Lock screen" as the double tap's action only after "Allow screen lock" and its warning | ACTIVE for the switch (not tried on a device); "Double-tap action" SUPERSEDED by D-201 | Owner |
| D-143 | "Double tap to wake": Settings.Secure double_tap_to_wake, on by default on FYT units only | ACTIVE (not tried on a device) | Owner / Assistant |
| D-144 | A hidden status bar: the second swipe down for the notifications, the user's time, a surface under it, the settings too | ACTIVE (not tried on a device) | Owner / Assistant |
| D-145 | The status bar and the app drawer move with the finger; the finger may take them back in the same touch | ACTIVE (changed by D-146 the same day; not tried on a device) | Owner / Assistant |
| D-146 | The drawer slides over the home screen and the PiP panes, in an overlay; both go only at its end | ACTIVE (not tried on a device) | Owner / Assistant |

---

## Product and platform

### D-01 Two flavors from one codebase: `system` and `standard`
- **Status:** ACTIVE. **By:** owner.
- **Decision:** `system` declares `sharedUserId="android.uid.system"` (uid 1000); `standard` is a normal app.
  Only the manifests differ.
- **Naming history [V]:** the flavors were `fyt` and `phone` (Gradle flavors since 2026-09-01). `phone` became
  `standard` in `192fea4c` (2026-10-17) and `fyt` became `system` in `e2086527` (2026-11-05). Chat reports
  before those dates use the old names and tasks such as `installFytDebug`.
- **Context:** Android installs a uid-1000 app only where the firmware's platform key signed it. FYT firmware
  uses the public AOSP test key, and some units and custom ROMs do not.
- **Consequences:**
  - Both APKs are the same package, so switching between them needs an uninstall that wipes the data.
  - Every privileged feature must degrade without privileges. Nothing may crash when the launcher runs as a
    plain user app (owner rule, CHAT_05).
- **Source:** `app/build.gradle.kts`, `README.MD` [V][H].

### D-02 Signed with the public AOSP test key, committed to the repository
- **Status:** ACTIVE. **By:** owner.
- **Decision:** `app/keystore.jks` (alias and password `android`) and `keystore.properties` are committed
  (`7d1d9ee8`, "Public android keystore", 2026-08-27).
- **Reasoning:** the `system` flavor must carry the firmware's platform key, which is the public AOSP test
  key [H] (README). Making it public lets anyone build an installable APK.
- **Consequences:** anyone can sign an APK that installs over the launcher on such firmware. This is
  inherent to the platform key, not a leak. See `KNOWN_ISSUES.md` KI-02.

### D-03 Platform by chipset, media by package; pinned PiP everywhere on FYT except the 7870
- **Status:** ACTIVE. **By:** owner. **Replaces:** D-45.
- **Decision:**
  - The FYT platform comes from the chipset, once, and is remembered (`DeviceIdentity`, `FytPlatform`). The
    main source is `ro.fyt.platform` (6318 = 7870, 6315 = 7862, 6316 = 8581, 6521 = 9853i).
  - The following are decided **by chipset**: being FYT, pinned PiP, the 7870's minimum night brightness,
    and the device line in the settings.
  - Everything about music sources stays **by package** (`StockSources.isSyuMediaUnit()`, `com.syu.music`
    installed).
  - Pinned PiP is unavailable only on the 7870 and on non-FYT devices (`84d8a3ed`, `681b5c74`).
- **Alternatives rejected:** the owner's `CompleteFytDetector` draft. It checked the chipset before the FYT
  markers, so Teyes CC3 and T618 tablets would have been taken for a 7862. It also used `toLowerCase()`
  without `Locale.ROOT`, its own reflection, unconfirmed properties (`ro.fyt.version`, `ro.syu.version`) and
  Polish names in code.
- **Also:** the Android version comes from `SDK_INT`, never from `RELEASE`, because the 7862's UI and
  build.prop can be faked to show 13/14.
- **Source:** brief 2026-10-28 device-identity; CHAT_11 [H][V].

### D-04 PiP panes through own virtual displays and a VD host, not by patching the system
- **Status:** ACTIVE. **By:** owner (direction), assistant (design).
- **Decision:**
  - Android 8–10 as a system app: the framework's hidden ActivityView.
  - Otherwise: the launcher's own VirtualDisplays rendered into SurfaceViews, created by a VD host with
    signature permissions. The hosts, in order: the launcher itself as uid 1000, the FYT VDHost Magisk daemon
    (uid 1000), or Shizuku (uid 2000).
  - Panes wait up to 15 s for a host that has not attached yet, instead of starting their apps without a
    display (`fee2455`, CHAT_05; later `HostAwait`, `d366d3be`).
- **Context:** Android 12 removed `reparentDisplayContent` and ActivityView. Android 11's version lacks what
  the launcher uses.
- **Alternatives rejected:** patching `system_server` or using LSPosed ("No system_server patching and no
  LSPosed are involved"); embedding the pane host in the launcher's own window (D-49).
- **Consequences:**
  - Shizuku cannot show `FLAG_SECURE` content.
  - Panes need a host; a pane without one stays empty instead of crashing.
  - The host protocol is versioned (now 3, minimum 2).
- **Source:** `vdhost/README.md`, CHAT_05 [V][H].

### D-05 What the standard flavor does not get through the host, on purpose
- **Status:** ACTIVE. **By:** owner, through the brief.
- **Decision:** the host grants the overlay, notification access, unknown-apps install and WRITE_SETTINGS
  permissions. It does **not** do the following:
  - the status-bar swipe area (it needs a system window type in the launcher's own process);
  - the input monitor (it would need a monitor in the host and event forwarding);
  - FYT skins in the standard flavor (possible without permissions but risky for AppCompat inflation;
    **needs its own brief**);
  - the host-side Spotify and foreground-task checks (little to gain).
- **Also [H]:** `music.db` of `com.syu.music` is not reachable through Shizuku, because neither the shell
  uid nor its SELinux domain may read another app's private data (reasoned in CHAT_05, not tested).
- **Source:** brief 2026-11-05 media C9, `README.MD`.

### D-20 Night brightness floor only on the 7870
- **Status:** ACTIVE. **By:** owner.
- **Decision:** the 7862 may go to brightness 0. The 7870 can switch its backlight off at level 0, so it has
  a floor of 10, decided by chipset (`85f36a7d`, then `681b5c74`; `DayNightBrightness`).
- **Source:** briefs 2026-10-27 music-widget D3 and 2026-10-28 device-identity D2 [H][V].

### D-23 Google Maps' minimal UI in pinned PiP is solved outside the launcher
- **Status:** ACTIVE. **By:** owner.
- **Decision:** the only reliable fix the owner found needs root, LSPosed and a separate module
  (`Full-Interface-PiP`). The launcher's window panes avoid the problem.
- **Source:** `README.MD` [H].

### D-28 Home screen in front: only against what the device opens, never the user
- **Status:** ACTIVE. **By:** owner. The owner rejected three earlier designs (see below).
- **Decision (`HomeFrontGuard`):** with a "home screen on top" option on, the launcher sends an app back only
  when it can name it as the device's own:
  - the app `com.syu.ms` noted when the MCU went off (the launcher takes the same snapshot at the
    `U_MCU_ON` 0 callback);
  - a pane app the launcher itself just stopped, for 3 s.
- **Rules the owner set [H]:**
  - Never pull back an app the user opened, including `com.syu.*` apps, at a wake or at a cold start.
  - No app is special-cased: "Mogłem zostawić dosłownie każdą inną aplikację."
  - No time window in which "any app" goes back: "4s wystarczą żeby użytkownik uruchomił celowo inną apke".
  - Design for firmware where `com.syu.ms` really reopens its noted app, even though the owner's unit
    does not.
- **How it is done [V]:**
  - User input is noted in `dispatchTouchEvent`/`dispatchKeyEvent`, not `onUserInteraction` (Android calls
    that whenever an activity starts over the launcher).
  - What is in front is read from the task stack (`DefaultDisplayTask`), not from the lifecycle, because the
    main thread stalls about 2 s after a wake.
  - A cover goes back behind what was in front before it.
  - At sleep the launcher comes to the top 300 ms after ACC off, before `com.syu.ms` notes its "top app"
    0.8–1.0 s after it. That note is then empty and nothing is reopened at the wake.
  - Protected (never sent back): system screens, phone and call apps, `com.syu.ms`, `vasyl.fytrating`,
    cameras and the reversing view.
- **Rejected on the way:** a 4 s "anything goes back" window; a cold-boot "any app" window (it sent back an
  app the owner started with adb); a list of apps protected "unless expected" (carlink, canbus, bt …); a
  blind home press 500 ms after the wake (it covered the owner's canbus page).
- **Open:** the path where `com.syu.ms` actually reopens an app was never triggered on a device after the
  final version (`KNOWN_ISSUES.md` KI-25).
- **Source:** CHAT_04; commits `ffba656` … `10c9b3b` [H][V].

### D-29 The launcher never overwrites the system's navigation app
- **Status:** ACTIVE. **By:** owner (requirement), assistant (fix).
- **Decision:** the launcher writes no navigation package. On FYT it uses the package `com.syu.ms` reports
  (`FinalMain.U_NAVI_PACKAGE`), else it lets the system open its own (`C_JUMP_PAGE`). `setDefaultNavi()` and
  `FytPackage.setDefaultNavigationPackage()` are gone (`44833aa0`).
- **Context:** the navigation app was reset to Google Maps at every cold boot. The launcher guessed from a
  stale property and sent the guess to `com.syu.ms`.
- **Open:** not confirmed on a device in the conversation (KI-25).
- **Source:** CHAT_03 [H][V].
- **Exception (the owner, 2026-12-14):** on FYT units "Double tap to wake" turns the system's `double_tap_to_wake` on
  with no step of the user (D-143). Away from FYT units only the user's switch turns it on.

### D-30 The last app comes back when "home screen on top" is off
- **Status:** ACTIVE. **By:** owner.
- **Decision:**
  - Two independent settings: `launcher_home_wake` and `launcher_home_cold_start` (`36359b61`). The old
    `launcher_home` value is copied into both once, so nothing changes until the user chooses. This is a
    preference migration the owner asked for (an exception to D-09).
  - With an option off, the app that was in front before comes back: at a cold boot from the launcher's own
    record (`ColdStart.noteForegroundApp`), at a wake from what was in front at the sleep.
  - At a cold boot, `com.syu.*` and `com.fyt.*` apps always wait 5000 ms and are watched for 2000 ms; other
    apps the same only with `cold_start_last_app_delay`. At a wake there is no delay.
- **Reasoning:**
  - "tak jak wygląda to przy gołych ustawieniach systemowych" (owner).
  - The last app is recorded continuously, because the launcher receives nothing at power-off.
  - The 5 s wait exists because carlink crashes when its activity starts before `com.syu.ms` has started
    its service.
- **Rejected:** a 15 s watch ("15s to dużo, użytkownik w tym czasie sam mógłby ubić apkę"); a fixed 2500 ms
  delay for every app.
- **Source:** CHAT_03; commits `97633176`, `d40620bd`, `0329b002`, `fc343bfe`, `36359b61` [H][V].

### D-34 Pinned PiP on FYT: mode 6 up to Android 10, the waits stay
- **Status:** ACTIVE. **By:** owner (behaviour), assistant (mechanism).
- **Decision:**
  - Windowing mode 6 is FYT's pinned stack only up to Android 10; from Android 11 it is any multi-window
    task (`PinnedPipLaunch.WINDOWING_MODE_FYT_PINNED`).
  - The pages do not jump to the default screen when the pinned app dies because the launcher itself
    restarted it (owner: "Tak, wyłącz ten przeskok").
  - A swipe closes the pinned PiP at once; it opens as soon as the pages stop.
  - The 250 ms wait in `onPageEndMoving` and the 100 ms wait in `startPinnedPip` stay (owner: "to zostaw").
  - **It is hidden while the pages move, not moved with them (2026-11-21).** The owner asked whether it could
    follow a swipe like the windowed PiPs. FYT's framework pins the mode-6 stack to `sys.lsec.pip_rect`
    (`ActivityStack.setBounds` replaces every rectangle for mode 6), and no API of the stack moves it; checked in
    `archive/decompiled/7862/system.zip` (KI-15). Moving it would need a change of the framework, outside the launcher.
- **Source:** CHAT_10; briefs 2026-10-27 [H][V]; round 26 plan, 2026-11-21 [V].

## Panes, bars and layout

### D-16 The stats window is only moved by the bars
- **Status:** ACTIVE. **By:** owner.
- **Decision:** the stats window lies above every element of the page. It is not an obstacle for the layout and
  is never resized; the bars move it into the room beside them (`StatsBarFit`, `f791b67e`). Since 2026-11-18 it
  lies under the bars themselves and over the panes on the home screen (D-69).
- **Rejected first design:** the brief first made it a fixed obstacle in `CustomLayoutResolver`. The owner
  corrected that ("to okno nie koliduje nigdy z pozostałymi elementami"), and the brief was amended
  (`7b920b51`).
- **Also [V]:** the window takes no touches (`FLAG_NOT_TOUCHABLE`, `1039775`; owner: "widokowi dotyk nie jest
  potrzebny", CHAT_02).
- **Source:** brief 2026-11-08, CHAT_14 [H].

### D-17 Rules R1–R3 (round 12, 2026-11-08)
- **Status:** ACTIVE. **By:** written by the planning session at the owner's request ("opisz naprawę tak aby
  podobne bugi nie zdarzały się w przyszłości"). **Replaces:** D-48 (R1).
- **R1:** the model owns the "loading" state. A stuck load is started again, and a skipped reload is not
  lost (`e3136f45`).
- **R2:** widget colors and backgrounds are view tints applied to what is on screen, never color filters on
  shared drawables (`b1fe254c`).
- **R3:** one overlap rule, under which touching edges do not overlap; overlapping elements are moved, then
  cut, then reset (`3dd71894`). Touching a bar is still a collision.
- These rules are written in the Javadoc of the classes that enforce them.
- **Device result [H]:** the owner, 2026-11-12: "It works as intended."
- **Source:** brief 2026-11-08, CHAT_14, CHAT_15 [H][V].

### D-18 Bars at either side; the handle catches only the opening swipe
- **Status:** ACTIVE. **By:** owner.
- **Decision:**
  - "bottom bar"/"left bar" became horizontal/vertical bar (`d0e67aaf`). The horizontal bar goes at the top
    or bottom, the vertical bar left or right, either can be on every page, and the auto-hide handle goes on
    either edge (`9bc0faa5`, `5604d116`, `6080ce99`).
  - In the handle's area only the inward swipe is caught; a click and everything else pass to what is below
    ("przechodzi tylko click i cała reszta"). On system units with Android 10+ this is an input monitor
    (`4b63a077`). A first design let a tap on the strip open the bar; the owner rejected it.
  - The collapsed bar's button shows only where the vertical bar and the handle are on the same side;
    otherwise the vertical bar runs the full height.
  - The horizontal bar is always drawn above the vertical bar, and the creator shows the bars as the home
    screen does. There is one creator for every page (`76c1c110`).
- **Source:** briefs 2026-11-07/08, CHAT_14, CHAT_15 [H][V].

### D-40 Left (vertical) bar capacity from the visible icon
- **Status:** ACTIVE. **By:** owner, through the brief.
- **Decision:** the number of slots is counted from the visible icon, with one pitch for both orientations,
  so the bar looks in landscape as it does in portrait on a phone (`219c47eb`). The capacity is stored under
  new keys (`left_bar_capacity_port_v2`, `…_land_v2`), so the old value does not flash at the first start.
- **Kept on purpose:** the horizontal bar, `LEFT_MEMORY = 12`, `MIN_LEFT_SLOTS = 5`.
- **Source:** brief 2026-11-01, CHAT_09 [H][V].

### D-41 Date widget fitted to its box
- **Status:** ACTIVE. **By:** assistant, after the owner's bug report. **Replaces:** D-47.
- **Decision:** `BoxTextFit` sets the text size from the parent's real width and height; three equal spacers
  give equal gaps (`3eb7798`).
- **Open:** no device confirmation in the conversation (KI-25).
- **Source:** CHAT_13 [H][V].

### D-42 Screen numbers, overlaps and the Spotify sign-in (round 2026-11-04)
- **Status:** ACTIVE. **By:** owner, through the brief.
- **Decision:**
  - Typing a screen number past the last page always gives the number of existing screens + 1. A switched-off
    element does not create a screen (`ScreenNumberRule`, `a2a180c`).
  - Overlapping elements on any page are fitted as the bars fit them; widgets give way to PiPs (`1c32b4d`,
    refined by R3 in D-17).
  - Spotify sign-in: only a hardened browser start and a log line. "Żadnych nowych toastów, dialogów ani
    innych widocznych promptów." (`1ace149`)
- **Source:** brief 2026-11-04, CHAT_12 [H][V].

### D-44 A focus overlay gives the launcher the keyboard beside the pinned PiP
- **Status:** ACTIVE. **By:** assistant; confirmed by the owner on 2026-11-12 ("Works and it is
  acceptable"). It was UNDER_REVIEW until then, because the session that wrote it could not test it.
- **Decision:** while FYT's pinned PiP is shown, a touch on the launcher adds a 1×1 overlay window that takes
  the input focus and proxies the keyboard to the launcher's text field (`PinnedPipFocus`, `d9fc21d`).
- **Context:** the pinned stack is always the top, focusable stack, so the launcher could not get the
  keyboard (folder rename), and the PiP app's keyboard closed only by a tap in the PiP or Back.
- **Consequence, accepted by the owner:** after a touch on the launcher, Back goes to the launcher, not to
  the PiP app.
- **Alternatives considered (assistant only):** hiding the PiP while editing; an overlay text field;
  injecting Back.
- **Source:** CHAT_08 [H][V]; `KNOWN_ISSUES.md` KI-22.

## Media

### D-14 `com.syu.media` is never forced
- **Status:** ACTIVE. **By:** owner, through the brief.
- **Decision:**
  - No force-stop, kill or write to its private database.
  - Favorites go through its library.
  - FM favorites are read-only for other apps, so the widget's FM heart is greyed out (`608ff0a8`).
- **Source:** brief 2026-11-05 media §4 [H].

### D-31 Sound channel: a tapped app is told from one that came up by itself
- **Status:** ACTIVE. **By:** owner (requirement), assistant (mechanism).
- **Decision:**
  - `com.syu.ms` switches the MCU sound channel when a known media app comes to the top or starts audio
    (channels: 1 radio, 3 Bluetooth, 8 FYT music, 10 third party; on the 7870 also 7 internet radio). When
    panes start their apps, the launcher restores the channel that was playing, unless the user tapped
    something.
  - Taps are seen through a system-wide input monitor (`UserTouches`, hidden
    `InputManager.monitorGestureInput()`), because on Android 10 a tap on a pane goes straight to the
    virtual display and the launcher's views never see it (`a5d559e`).
  - Without the monitor the launcher falls back to the earlier behaviour.
  - BACK out of `com.syu.music` counts as the user's stop: its channel is not restored (`2e4e77f`).
- **Requirement [H]:** "Trzeba to rozróżnić czy apka wychodzi na wierzch sama czy użytkownic dotknął UI".
- **Rejected:** touch wrappers on the pane roots (they saw nothing on Android 10 and paused a Spotify the
  user had started).
- **Source:** CHAT_02, CHAT_05; commits `0a71296`, `a5d559e`, `ace0d32`, `2e4e77f` [H][V].

### D-32 Stock sources are overlays; the launcher never starts the stock player
- **Status:** ACTIVE. **By:** owner, through a brief that is not in the repository (see
  `prompts/README.md`, "Briefs outside the catalogue").
- **Decision:**
  - The radio (both unit families) and Bluetooth audio (7870) are overlays with their own state. They never
    write `MusicService` fields, because `com.syu.music` sends one last "stopped" update after losing the
    channel, which would overwrite the station.
  - The `com.syu.music` path on 7862/8581 behaves exactly as before; everything new is gated by
    `StockSources.isSyuMediaUnit()` or the overlay.
  - `com.syu.media`'s services are bound without `BIND_AUTO_CREATE`: the launcher must not start the player.
    Play, pause, next and previous go through its `IPlayer` binder (`c2a6245`), because its media session
    takes no media keys for music.
  - A stock player cannot take the widget from the radio or Bluetooth while the MCU is on their channel, and
    a takeover waits 1.5 s after a channel change (`StockKindArbiter`, `PLAYER_SETTLE_MS`; assistant's
    review fixes).
- **Source:** CHAT_05, CHAT_06; the session note
  `prompts/archive/analysis/memory-2026-10-26-stock-sources-7870.md`; commits `ded0e6ef`, `d5030a6e`,
  `4ad0bed2` [H][V].

### D-33 Music favorites: each player's own way
- **Status:** ACTIVE. **By:** owner (choice of option), assistant (mechanism).
- **Decision:**
  - YT Music: the like state is read and toggled through the session's own like action, and told by the
    icon's resource name (`yt_fill` / `yt_outline`), so it works in any language (`4a31ec4`, `6e75090`). The
    owner chose this over a patch that publishes the video id, which stays as the fallback.
  - `com.syu.music`: its `music.db` is opened directly with system privileges, else through root, else not at
    all (`SyuMusicLibrary`, `2e4e77f`).
  - YouTube: through the separate fYT Rating app; Spotify: through the Web API (`ARCHITECTURE.md` §8).
  - With no cover the player's app icon is shown; with no session any widget button opens the last player,
    except for `com.syu.music` (`5a6d4d4`).
- **Not done [H]:** resuming the last track in the background after a restart ("cannot be done universally").
- **Source:** CHAT_05 [H][V].

## CAN bus and fuel

### D-12 CAN bus: one library, requests only where needed, the user's code wins
- **Status:** ACTIVE. **By:** owner, through the briefs.
- **Decision:**
  - The canbus library is the only list of cars' classes (`75d41dff`). carinfo screens are out of the
    build and kept as reference (`1ff27146`).
  - A request is sent only for cars that need one (`34f764a6`). The command logger was dropped (`9a05cfce`).
  - The 7870 has a library and callbacks of its own (`4721980e`).
  - Code precedence: the code the user typed, then the library's working pair, then the automatic check's
    guess.
  - The reader never sends the car random commands.
- **Source:** CAN briefs 2026-10-28 to 2026-11-05, `README.MD` [H].

### D-13 The fuel estimate is a fallback, never a replacement
- **Status:** ACTIVE. **By:** owner, through the briefs.
- **Decision:** the estimate is shown (marked `≈`) only where the car gives no value. It is learned from the
  car's own values and never offered for a car without a fuel code. Model v3 is power-based (`8b51f33a`).
  Checked again on 2026-11-20 at the owner's question: so it is in the code (`loadFuelModel`, `carGivesNoValue`,
  `FuelSpeedThreshold`); the GPS it uses follows D-76.
  The car's mass and engine size are optional settings.
- **Source:** fuel briefs 2026-10-30/31, `README.MD` [H].

## Night mode, weather, location

### D-08 The launcher handles `uiMode` itself; panes survive a recreation
- **Status:** ACTIVE. **By:** owner, through the briefs.
- **Decision:**
  - The launcher declares `uiMode`, so a change of the lights or the night mode does not recreate it
    (`2148c52c`).
  - If it is recreated anyway (e.g. by the theme overlay Android 12+ builds after a new wallpaper), the
    panes' displays are handed over to the new activity (`502464e7`).
  - The wallpaper is set only when it really changed.
  - The launcher's night mode changes the wallpaper and brightness, **not** the system dark mode.
- **Deferred:** pinning day/night mode to the PiP displays (`ROADMAP.md` P-6).
- **Source:** briefs 2026-10-27 and 2026-11-05, `README.MD` [H].

### D-19 Location: the platform first, Play services only as a way out
- **Status:** ACTIVE. **By:** owner.
- **Decision:** location uses the platform providers; Google Play services is loaded only when the platform
  has no fix and Play services is installed (`620fd619`; `DeviceLocation`, `GmsLocation`, `LocationChoice`).
- **Reasoning [H]:** ART logged "failed lock verification" for Play services classes in the debug build.
  The owner first answered "load gms only where Google Play is installed", then chose "Platforma najpierw,
  gms tylko awaryjnie", because the 7862 has Play services and the first option would have changed nothing
  there.
- **Kept:** the `play-services-location` dependency, as the fallback.
- **Source:** CHAT_11 [H][V]. (The 2026-11-10 version of this entry said "reason not recorded".)

### D-26 The OpenWeather key stays hardcoded
- **Status:** ACTIVE. **By:** owner, stated twice.
- **Decision:** the key stays as a constant in `WeatherManager`. It is redacted from the logs together with
  exact coordinates (`771f9387`, test `8cc9e48f`).
- **Reasoning [H]:** "OpenWeatherMap to darmowe narzędzie, klucz może dostać każdy, więc cofnij tę zmianę."
- **Rejected alternative:** moving the key to `BuildConfig`/`local.properties`. It was implemented and then
  fully reverted at the owner's request (CHAT_01).
- **History of this entry:** the 2026-11-10 audit did not know the decision. It listed the key as a
  high-priority security issue and recommended rotating it. That recommendation is withdrawn
  (`KNOWN_ISSUES.md` KI-01, `ROADMAP.md` R-1).
- **Source:** CHAT_01, CHAT_02 [H]; the constant is in the code [V].
- **Since 2026-11-15 [V]:** a user may enter a key of their own (KI-01, opened again by the owner); the
  built-in key stays as decided (`8b76509c4`).

## Diagnostics and robustness

### D-06 Logcat captures: build-type defaults, never forced
- **Status:** ACTIVE. **By:** owner.
- **Decision:**
  - Logcat settings are off by default in release and on in debug, and changeable in both (`2b70e8f4`).
  - File names say what started the capture and what it holds (`reboot_full_…`, `d5d6cb73`).
- **Rejected:** forcing every capture on in debug builds (`66961f21`, reverted by `735e308b`; D-24).
- **Source:** brief 2026-10-27 pinned-logcat [H].

### D-07 StrictMode in release builds too
- **Status:** ACTIVE. **By:** owner.
- **Decision:** StrictMode runs in release, and its lines go into the launcher's own captures (`5bb6e2d7`).
  The main thread may do no I/O, database, `ContentResolver`, network, `su` or blocking host calls.
- **Source:** the pinned-logcat brief; every brief since; `CLAUDE.md` [H].

### D-11 FYT firmware code fails soft
- **Status:** ACTIVE. **By:** owner, through the briefs.
- **Decision:** code written against FYT firmware (the `com.syu.ms` callbacks, CAN modules, radio and music
  sources) runs behind `FytCompat`. A `RuntimeException`/`LinkageError` is logged and reported once
  (`compat_pid_…`), and the launcher goes on (`314897ef`).
- **Also:** three crashes within two minutes trigger a safe start (`CrashLoopGuard`, `66e2ce1a`).
- **Source:** briefs 2026-11-03 and 2026-11-05 [V][H].

### D-15 Framework warnings that are not fixed
- **Status:** ACTIVE. **By:** owner, through the brief.
- **Decision:** `Parcel: Expecting binder but got null!` and `SurfaceSyncer: Failed to find sync` are
  Android 13 framework warnings. Their code stays as it is. The same held for the wallpaper
  `SecurityException` on Android 16 (missing `READ_EXTERNAL_STORAGE`; the colors fall back): "to nie błąd"
  (brief 2026-11-08, CHAT_15).
- **Changed 2026-11-13:** the wallpaper part is superseded by D-53. The owner reported the same exception
  as an error toast from "Save the day wallpaper", a path with no fallback. The two framework warnings stay.
- **Source:** `vdhost/README.md`, brief 2026-11-05 media C3 [H].

### D-27 Wake and sleep from every signal, for the whole process
- **Status:** ACTIVE. **By:** assistant, on the owner's request for "every known method" and a reliable
  signal.
- **Decision:**
  - `WakeSignals` merges ACC from `com.syu.ms` (`U_ACC_ON`), the display state, screen broadcasts, unlock,
    dream, a poll, CPU suspend and a restart into one state. Whichever reports first switches it.
  - FYT's black screen (`U_BLACK_SCREEN`) is neither a sleep nor a wake (owner's requirement).
  - `WakeDetection` lives as long as the process; `WakeDetectionService` is only an anchor. Before, the
    service died with the activity and the next wakes went unhandled.
- **Context [H]:** `Intent.ACTION_SCREEN_ON` does not work on FYT. ACC off comes about 1.2 s before the
  display goes off, and ACC on about 0.1 s before it comes back.
- **Source:** CHAT_03 (`d40620bd`), CHAT_04 (`ffba656`) [H][V].

### D-39 Exported components: validated, not closed
- **Status:** ACTIVE. **By:** assistant; committed by the owner (`eed91b73`).
- **Decision:**
  - `FileReceiver` stays exported, because the system file manager sends its broadcast, but accepts a file
    only under `/storage/`, `/mnt/` or `/sdcard/`.
  - `ServiceRestarter` is not exported; `NightModeService`'s receiver is not exported on API 33+.
  - A Spotify redirect without the expected `state` does not clear a pending sign-in.
- **Source:** CHAT_01 [H][V].

## Build, release and process

### D-09 Preference keys keep their stored values across renames
- **Status:** ACTIVE. **By:** owner, through the briefs.
- **Decision:** when the bars were renamed (`d0e67aaf`), the constants changed but the stored values did not
  (e.g. `HORIZONTAL_BAR_EVERY_PAGE = "bottom_bar_every_page"`). Users' settings are not migrated unless a
  brief or the owner says so.
- **Exceptions made so far:** `launcher_home` → two keys (D-30); the `_v2` capacity keys (D-40); the user
  rectangles `…UserLeft/Top/Right/Bottom` (brief 2026-11-02); the text colours and the stats background
  (D-54, D-55, asked for by the owner on 2026-11-12).
- **Source:** commit `d0e67aaf`, `app/src/main/java/com/android/launcher66/settings/Keys.java` [V].

### D-10 Strings in all 59 languages
- **Status:** ACTIVE. **By:** owner. **Replaces:** D-46.
- **Decision:** every new or changed string goes into all 59 `values*/strings.xml` files, translated
  (brief 2026-11-07 onwards).
- **Note [V]:** the translations are written by the implementing session, not by native speakers
  (`KNOWN_ISSUES.md` KI-23). The six regional override files hold only what differs from their base language,
  so an older key can be missing there without being an error.
- **Source:** briefs [H]; `git log` 2026-10-26 [V]; CHAT_12.

### D-21 The launcher compiles itself with its Baseline Profile
- **Status:** ACTIVE. **By:** owner.
- **Decision:** Android compiles a profile only during idle maintenance, which a head unit rarely reaches.
  `BaselineProfileCompiler` therefore compiles 90 s after a new APK starts, and again after 3, 14 and 30 days
  once there have been enough sessions. Debug builds are not compiled.
- **Source:** `README.MD`, `baselineProfile/README.md`, CHAT_05 [H].

### D-22 The updater downloads its own flavor's asset
- **Status:** ACTIVE. **By:** owner.
- **Decision:** from 1.2.2 the updater downloads `system_release_<v>.apk` or `standard_release_<v>.apk`.
  `release-assets.yml` adds `update<v>.apk` and `fyt_release_<v>.apk` copies for older updaters. A standard
  ("phone") 1.2.1 must be updated by hand once.
- **Source:** `README.MD`, workflow header [V].

### D-25 Development process
- **Status:** ACTIVE. **By:** owner.
- **Decision:** Opus writes briefs, Sonnet implements them, and the owner tests on devices.
  - One commit per step, with fixed English subjects.
  - Every commit must build; no amend or force-push. Since 2026-11-27 every commit with code passes the tests and
    both builds locally, and CI runs once on the last commit of a batch of related commits (D-93).
  - No model names in repository content (the session's commit trailers are the exception).
  - Briefs and replies to the owner are in Polish; code, commits and these docs are in English.
  - Work happens on `testBranch` only.
- **History [V]:** the working branches were `main-6mxprj` (2026-10-05 → 10-09, merged through PRs #8–#26),
  `ccr-893cd285-tau8vs` (10-12), `ccr-087eed00-gbqsuz` (10-13 → 11-01, merged into `testBranch` on 11-01),
  and `testBranch` since. The owner's rule from the start: never undo the owner's own commits; update a
  stale branch by merging before pushing (CHAT_03).
- Since 2026-11-10 the briefs live in `claude/prompts/`, and the catalogue is updated together with each
  brief.
- **Source:** every brief §1; CHAT_03, CHAT_13, CHAT_14 [H].

### D-35 Review scope and intentional behaviours
- **Status:** ACTIVE. **By:** owner.
- **Decision:**
  - A code review skips `Callback_*.java` in `com/syu/module/canbus` and the folders `com/syu/canbus/warn`,
    `com/syu/carinfo` (now only under `archive/`) and `com/syu/ui`.
  - `VersionChecker.isNewerVersion` treats an equal version as newer in debug builds on purpose ("to
    celowe"): a debug build is offered the release of the same version.
- **Source:** CHAT_01, CHAT_02 [H]; `VersionChecker.java` [V].

### D-36 `Launcher.java` was split into helper classes, and the split stopped there
- **Status:** ACTIVE. **By:** owner.
- **Decision:** on 2026-10-06 ten helpers were moved out mechanically, members unchanged, with delegates
  left in `Launcher` (`LauncherWeather`, `HomeLayoutRecovery`, `LauncherWake`, `LauncherPipStarter`,
  `LauncherPermissionFlow`, `LauncherFab`, `LauncherAppBars`, `LauncherMusicWidget`, `LauncherRadioWidget`,
  `LauncherWallpaperPicker`). `Launcher.java` went from 13,236 to 9,080 lines. The owner then stopped:
  "zatrzymujemy się zatem na tym etapie".
- **Not done:** splitting the navigation receivers and the Launcher3 core.
- **Source:** CHAT_02; commits `e99f104` … `f65f856` [H][V].

### D-37 The Magisk module version stays 1.0.0
- **Status:** ACTIVE. **By:** owner.
- **Decision:** the FYT VDHost module keeps version 1.0.0; compatibility is expressed by the protocol number
  (`429ce279`).
- **Reason:** not recorded [U].
- **Source:** CHAT_05 (owner rule), commit `429ce279` [H][V].

### D-38 Never do arithmetic on `R.*` ids
- **Status:** ACTIVE. **By:** assistant, after a regression.
- **Decision:** `R.drawable.x + n` is forbidden; `ResourceIdArithmeticTest` scans the sources for it.
- **Context:** the resource clean-up removed `icon_bg1`, and `R.drawable.icon_bg + 1` then pointed at the
  next drawable by name, so every icon got a white plate with a cog (`ee9b303f`).
- **Source:** CHAT_11 [H][V].

### D-43 Repository layout: `claude/` for Claude's documents, `archive/` for reference material
- **Status:** ACTIVE. **By:** owner (2026-11-10 and 2026-11-12).
- **Decision:**
  - Everything for Claude lives in `claude/` (lower case); only a stub `CLAUDE.md` stays at the root.
  - Decompiled FYT apps, `fuel_stats_example/` and the old `android.jar` archives live under `archive/`
    (`8bfc5a8d`). `decompiled_FYT_jars/` was removed from the tree in the same commit; it remains in git
    history.
  - `android_jar/android-36.jar` stays at the root path, because two Gradle modules compile against it
    (`ee8e4f91`).
- **Source:** the owner's instructions and commits [V].

## Superseded decisions

### D-45 Pinned PiP only on units with `com.syu.music`
- **Status:** SUPERSEDED by D-03 (one day later). **By:** owner, through brief 2026-10-27 bar-pip E3.
- **Was:** pinned PiP offered only where `com.syu.music` is installed (`a2959497`).
- **Why replaced:** an installed package is a poor sign of the platform; the chipset is not.

### D-46 New strings in English only
- **Status:** SUPERSEDED by D-10. **By:** owner, through the briefs of 2026-10-28.
- **Was:** new keys only in `values/strings.xml`; translations untouched.

### D-47 Date widget text with AppCompat autosize
- **Status:** SUPERSEDED by D-41. **By:** owner, through brief 2026-11-02.
- **Was:** autosize in `absolute_time.xml` (`adf77fc`). On the device the last digit was cut and the lines
  sat against the edges, so it was replaced the same day.

### D-48 A fixed 45 s workspace-load watchdog
- **Status:** SUPERSEDED. **By:** assistant.
- **Was:** release the loading state after 45 s. The owner objected to guessing a duration, so it became an
  inactivity watchdog: 30 s without a bind step (`eed91b73`, CHAT_01). R1 in D-17 then made it restart a
  stuck load.

## Rejected and reverted

### D-24 Reverted changes
- **Status:** REJECTED (each was implemented, then reverted).

| Change | Revert | Reason |
|---|---|---|
| `66961f21` force every logcat capture on in debug builds | `735e308b` | owner decision (D-06) |
| `3a0217ea` "on the 7862 the stats' surface moves with the launcher's frame": direct surface moves through hidden Android 10 API | `b38f1286`, by the owner, 2026-10-28 | the owner, 2026-11-12: "It didn't work as it should. Reverted it to acceptable state." It was the third attempt to stop the stats window lagging behind the pages on the 7862, pushed untested (CHAT_10). The state after the revert is acceptable (KI-21) |
| `1586b84b` (external PR #5) "Harden Maps PiP window lifecycle" | `c94703fd` (2026-07-22) | "a defect in the application view resume lifecycle causes a new instance to be created instead of restoring the existing one" |
| OpenWeather key moved to `BuildConfig` (never committed) | reverted in the working tree | owner decision (D-26) |
| `5392230c2` a picture of the stats window moves with its page on Android ≤ 10 (KI-21, fourth attempt) | `fe72e5a6f`, 2026-11-15, at the owner's request | on the 7862 the stats window and every FAB vanished while the pages moved and came back only on page 0. The picture was made with `Bitmap.createBitmap(Picture)`; do not use that for the launcher's windows again |

### D-49 Rejected proposals
- **Status:** REJECTED. Do not implement these without asking the owner again.

| Proposal | Rejected by | Reason | Source |
|---|---|---|---|
| A night-mode choice for parking lights | owner ("Zostawiamy jak jest.") | the unit receives one light signal only (`U_LAMPLET` 0/1), the same for parking lights and low beam | CHAT_02 |
| Keep the last weather across restarts | owner | not given | CHAT_02 |
| Embed the pane host (ActivityView / virtual display) in the launcher's own window | owner ("Takiej zmiany nie wprowadzaj") | not preserved | CHAT_10 |
| Remove the 250 ms and 100 ms pinned-PiP waits | owner | deliberate waits | CHAT_10 |
| Further tuning of pane movement on the A55 and the 7862 | owner | acceptable as it is; only the 7862 stats window needed work | CHAT_10 |
| A tap on the handle's strip opens the bar (system units, Android 10+) | owner | only the swipe is caught | CHAT_14 |
| "Proceed and reset" in the creator's overlap dialog | owner | it threw the drawn layout away; replaced by "Proceed and fit" (D-17 R3) | CHAT_14 |
| New toasts or dialogs for the Spotify sign-in | owner | hardening and a log line only | CHAT_12 |
| Change `VersionChecker.isNewerVersion` | owner | intentional (D-35) | CHAT_01 |
| Resume the last track in the background after a restart | not implemented | cannot be done for every player | CHAT_05 |
| Detect headlights from the CAN protocol | discussed only | the option was dropped with the parking-light idea | CHAT_02 |
| Parse logcat, `IActivityController` or usage events to attribute app starts | assistant | too invasive | CHAT_04 |
| Shizuku Next start-up fixes | deferred by the owner ("temat na później") | another project's code | CHAT_05 |
| A "stopped" state for the "Display media Titles" app | deferred by the owner | "zajmiemy się kiedy indziej" | CHAT_05 |

## Added on 2026-11-12

### D-50 History before 1.2.1 is not reconstructed
- **Status:** ACTIVE. **By:** owner, 2026-11-12.
- **Decision:** what each release before 1.2.1 added is not dug out of the commits: "too much digging as
  there are plenty of commits. We work on what we currently have."
- **Consequence:** the documents start from the current code and from 2026-10-05. Do not list the missing
  early history as a gap to fill.

### D-51 Room and Compose are not planned
- **Status:** ACTIVE. **By:** owner, 2026-11-12.
- **Decision:** neither is planned; they may be removed if unused. They are unused (`KNOWN_ISSUES.md` KI-03).
- **Next:** `ROADMAP.md` P-12.

## Added on 2026-11-13 (round 13: the owner's 19 tasks)

The round had no brief: the owner's request and the audit written for it are in
`reports/audit_blueprint_2026-11-12.md`, the result in `reports/implementation_report_2026-11-13.md`.

### D-52 The grid of a page is the area the bars leave
- **Status:** ACTIVE. **By:** owner, 2026-11-12 (chosen from three models: "Usable-area grid").
- **Decision:** a bar that stays on a page takes its strip out of the page. A page with the vertical bar has
  one column fewer, a page with a horizontal bar that does not hide one row fewer, and the cells are spread
  evenly over what is left. The size of an icon does not change. An item whose row or column is gone is
  moved to a free cell, never deleted.
- **Also the owner's:** the rows and columns can be set from two below to four above the grid the launcher
  had (10 × 6), and an update changes nobody's grid.
- **Where:** `WorkspaceGrid`, `GridOverflow` (their Javadoc holds the rules), commits `405793b42`,
  `c96a8fd8a`, `ca27a7637`.

### D-53 The wallpaper is read from one source with fallbacks, and the host gets an errand for it
- **Status:** ACTIVE. **By:** owner, 2026-11-12. **Replaces:** the wallpaper sentence of D-15.
- **Decision:** the home screen's wallpaper (never the lock screen's) is read through the system's API where
  that gives the real picture, else through the privileged host, else not at all: the selectors then show
  the colours, and saving the day or night wallpaper offers to pick an image. `READ_EXTERNAL_STORAGE` is
  requested only below Android 13; access to all files is not requested.
- **The host:** "Add a host errand - but don't change the version of the Magisk module host (current one has
  never been officially published)". So `readHomeWallpaper` is a new transaction with the protocol number
  and the module version unchanged (D-37 holds); a host without it answers nothing.
- **Where:** `HomeWallpaperSource`, `WallpaperAccess`, `HostServices.readHomeWallpaper`; `b5b4ffb54`,
  `78f037578`.

### D-54 The text and button colour is any colour, or "Default"
- **Status:** ACTIVE. **By:** owner, 2026-11-12 ("Add a 'Default' action").
- **Decision:** "Widget text and button color" and the bar's are chosen in the colour picker. "Default"
  stores no colour: the views' own look, which is what "White" used to mean. The colour is still a tint of
  the view (D-17 R2).
- **Migration (asked for):** `black_widgets` / `black_bar` on become black under `widgets_tint_color` /
  `bar_tint_color`; off stores nothing. The old keys are removed. `7faf0d09b`.

### D-55 The fuel stats window has one background choice
- **Status:** ACTIVE. **By:** owner (task 4G of the request).
- **Decision:** seven rows became two: a background chooser like the widgets' (none, a picture, a colour of
  one's own with its transparency) and the text colour.
- **Migration (asked for):** from what the service really drew, so the window looks the same after the
  update; with nothing stored that is no background (`StatsBackgroundMigration`). `5deeff937`.

### D-56 Where the grid's settings and the icon text sizes are
- **Status:** ACTIVE (the text sizes are on "Home icons" and "Drawer icons" now, as sliders: D-181). **By:** owner (task 17D of the request).
- **Decision:** a category above "Widgets" on the second settings screen holds the rows and columns, "Set
  the start page" (from "Bars") and the two icon text sizes (from "Miscellaneous" on the first screen).
- **Consequence [V]:** the second screen opens only while the user layout is on, so the text sizes and the
  grid can be changed only then (`KNOWN_ISSUES.md` KI-33). The category's name, "Home screen layout", is
  the assistant's.

### D-57 Choices the assistant made in round 13
- **Status:** UNDER_REVIEW. **By:** assistant; the owner asked for the round to be implemented with
  autonomous decisions and has not reviewed these. None is an owner decision.

| Choice | Why |
|---|---|
| `hotseat_bg` is drawn for the left edge: 0° at the left, 180° at the right; the other pictures 0° bottom, 180° top, 90° left, 270° right (`BackgroundAngle`) | the pictures' own direction |
| In the creator of the in-app stats window a double tap on the rectangle still saves; elsewhere it toggles the strip | the owner's wording asked that the strip can always be hidden |
| The floating button starts when the panes of the enabled button are set, as its service already required (`FabButtons`) | the launcher asked for all four panes, the service only for the button's own |
| Items are re-arranged only when the grid of the orientation in use changed, never by a turn of the screen | the items have one cell for both orientations |
| The app drawer and the folders keep their grid; only the home screen's pages follow the new setting | the task names the workspace |
| An auto-hide bar keeps no corner cell where its handle lies in the vertical bar's strip | the strip is no cell any more |
| The vertical bar takes a column only in the user layout | the built-in first page is not made of cells |
| The stats window rule was added as a guard beside `CanbusService`'s existing conditions, not as a rewrite | the 7862's daily behaviour runs through that code |
| Shizuku answers nothing to `readHomeWallpaper` | shell cannot open the wallpaper file; not tested |
| The fYT Rating app was not changed; the launcher wakes the bridge once and logs its reason | its source is not in this repository |
| StrictMode reports seen in the owner's log of 2026-11-09 were not fixed | outside the 19 tasks (`KNOWN_ISSUES.md` KI-31) |

## Added on 2026-11-15 (round 14: the owner's test of round 13 and of the 7862)

The round had no brief; its result is in `reports/implementation_report_2026-11-15.md`.

### D-58 "Pick wallpaper" opens the wallpaper picker of the settings
- **Status:** ACTIVE. **By:** owner, 2026-11-15 ("To samo co wiersz w Miscellaneous").
- **Decision:** the button in the background selector and the offer to pick a picture when the wallpaper
  cannot be read open what the "Wallpaper picker" row opens, following "Wallpaper picker source". The
  launcher's own gallery choice in those dialogs is gone.
- **Where:** `WallpaperPickerLauncher`, `deaaffe08`.

### D-59 Night mode without a saved picture leaves the wallpaper
- **Status:** ACTIVE. **By:** owner, 2026-11-15 ("Zostaw bieżącą tapetę").
- **Decision:** with "Use the default wallpapers" off and no saved (or no readable) picture for the day or
  the night, the night mode sets no wallpaper at all, on every device. With the switch on the built-in
  wallpaper is set as before.
- **Consequence [V]:** on the 7862 too the night mode no longer falls back to the built-in wallpaper. Two
  summary strings were replaced by new keys (D-10).
- **Where:** `NightWallpaperRule`, `44ed8f4cb`.

### D-60 Android 16: the host reads the wallpaper before any all-files access
- **Status:** ACTIVE. **By:** owner, 2026-11-15.
- **Decision:** where the launcher cannot read the wallpaper, the host asks the wallpaper service itself
  (same transaction, same module version, D-37). Granting the launcher access to all files is a later step,
  only if the A55 shows that the service refuses the shell. A wallpaper the launcher set itself is kept as a
  copy, valid while the system's wallpaper id is unchanged.
- **Where:** `WallpaperServiceCall`, `OwnWallpaperCopy`, `dfe91dc85`, `ed61469d0`.
- **Second step, 2026-11-15 [H]:** the service gave shell nothing on the A55; with "access to all files"
  given by hand the selectors showed the wallpaper. The owner: the launcher asks for it with its other
  permissions where it is missing. Since `932d61d1c` the permission flow has the step (Android 13+, not for a
  system launcher), granted through the host where there is one (`d167945ad`), else on the screen of
  Settings.

### D-61 The vertical bar is as wide as the launcher counts it
- **Status:** ACTIVE. **By:** owner, 2026-11-15 (chosen over keeping the narrower bar).
- **Decision:** in portrait the first page's vertical bar takes `Launcher.calculatedVerticalBarWidth`
  instead of the layout's ratio of its own height (about 155 px instead of 139 px on an A55), so that the
  grid, the creator and the screen agree and an element lies at the margin the user set. Landscape is
  unchanged (both give the same width). The cells alone are centred in what the bars leave; the bars and
  the creator's elements keep the page's corner.
- **Where:** `BarConstraints.widthReplacesRatio`, `WorkspaceGrid.firstCellX`; `aade70cd1`, `4e983e0f5`.

### D-62 The scope of round 14 in `KNOWN_ISSUES.md`
- **Status:** ACTIVE. **By:** owner, 2026-11-15.
- **Decision:** every open item of `KNOWN_ISSUES.md` is part of the round, Part B (accepted limitations)
  opened again; KI-33 (the layout settings without the user layout) and KI-17 (lint in CI) are not. A new
  test dependency (Robolectric) was approved for KI-06; when the session's network refused one of its files
  the owner chose to leave KI-06 for a later round.
- **Consequence:** what each KI got is written in its entry.

### D-63 Choices the assistant made in round 14
- **Status:** UNDER_REVIEW. **By:** assistant. None is an owner decision.

| Choice | Why |
|---|---|
| With the default grid (10 × 6) an icon keeps its standard size whatever its cell (`IconFit`) | nothing changes where the grid was not touched |
| KI-15: a log line only, no notice and no stop after three failures | no log from a unit where pinned PiP fails to test the rule against; a false alarm on the 7862 must not happen |
| KI-31 and KI-26: only the places that are the launcher's own and safe to change were changed | the others are framework code, the 7862's panes or need the 7870's data |
| While a bar's window is shown, the first page's own bar is hidden; it is hidden only after the window has drawn and shown before the window goes (`PageBarSwap`) | one bar, standing still, and no frame without a bar |
| The overview pictures of the bars are recordings drawn by the page (`Canvas.drawPicture`), not bitmaps | `Bitmap.createBitmap(Picture)` went with vanishing windows on the 7862 (D-24) |
| A tap on play/pause is not taken while the one before waits for the player's answer, up to 2 s (`PlayPauseRequest`) | one tap, one change; the owner saw a tap toggle twice |
| "Unknown" is compared as a whole value, as `validTag` of Display-Media-Titles (`TitleTag`); "null" only in lower case | copied as the owner asked |
| The stats window is laid out again whenever the limit reaches 1 after it was laid out under less, with five late looks after a raise (`StatsOverlayAlpha.needsRelayout`) | the system takes a written limit up late after a long sleep |

## Added on 2026-11-16 (round 15: the owner's test of round 14 on the A55)

### D-64 The bars' windows are panels of the launcher's window, under every floating button
- **Status:** ACTIVE. **By:** owner (the requirement: "floating buttons must always be above the bars, also
  those of other apps", 2026-11-15); the assistant chose the means.
- **Decision:** the windows of the bars on every page, of the auto-hide bar and of the edge handle are
  sub-windows of the launcher's own window (`TYPE_APPLICATION_PANEL`, `BarWindows`), not overlays. Over the
  pages and the panes, under every overlay of any app. They need no permission to draw over other apps.
- **Rejected alternative:** adding the launcher's floating buttons again after the bars, which would leave
  the buttons of other apps under them.
- **Risk [A]:** a pinned PiP of FYT (a window of its own task) would be over a bar where it lay on one; the
  creator keeps the panes beside the bars.
- **Where:** `edce9c338`, `f79b380b6`, `27cdb331e`.

### D-65 Icons and widgets may lie under the statistics window
- **Status:** ACTIVE. **By:** owner, 2026-11-15 (reported as a fault: an item could not be put there).
- **Decision:** the statistics are a window over the page that lets every touch through; its placeholder
  takes no cells (`CustomElement.takesCells`). The panes and the creator's widgets take theirs as before.
- **Where:** `45673d58a`.

### D-66 A widget that cannot be shown shows its preview, and its app is told to update it
- **Status:** ACTIVE. **By:** owner, 2026-11-16 (chosen: "force the update + preview").
- **Decision:** a widget whose content fails in the launcher shows the preview its app gives (else the app's
  icon) and opens the app on a tap, for every app. Where the launcher may send the protected APPWIDGET_UPDATE
  (as the system, or through a host with root: `sendWidgetUpdate`, no new protocol or module version), it is
  sent, twice at most; the change of the widget's options stays for every launcher.
- **Context [V/H]:** Allegro shows an image from its own FileProvider; the launcher may read it only after
  Allegro grants it at an update, and every new install of the launcher drops the grant. Shell (Shizuku
  without root) may not send the broadcast.
- **Where:** `WidgetRecovery`, `LauncherAppWidgetHostView`, `02bdd7f0a`, `75e2377a4`, `a654c0d60`.

### D-67 A bar on every page stands still: one window, no swap while the pages move
- **Status:** ACTIVE. **By:** the owner's requirement, 2026-11-16 ("fix it at the root"; "no jump and no
  flicker is acceptable"); the way is the assistant's, in the plan the owner approved.
- **Decision:** a bar on every page (the horizontal one without auto-hide, the vertical one) is its window
  on every page, the first one too, moving or at rest; the pages move under it. The first page's own bar
  of that kind is hidden from the moment the page is built and seen only where the window steps aside (the
  overview, a drag, a folder, all apps, the list of apps), at rest, or when no window could be added. The
  windows are built in the first page's first frame, stay while an app is in front (the system hides and
  shows them with the launcher's window), and are sub-panels, over the PiP panes. Nothing is built, shown
  or swapped while the pages move.
- **Context [V]:** Android 10 cannot swap two windows in one frame; on the 7862 a frame of a swap during a
  move lasted 60 to 280 ms with one of the two bars already moved (log 2026-11-16 10:12), so the bars were
  seen doubled at the start of each swipe. The windows were also removed at every pause and built 250 and
  400 ms after the return, a time in which a swipe moved the first page's bar with its page.
- **What remains:** the swap where the window steps aside, at rest and in one place (at most one frame of
  a darker translucent background). With the vertical bar on every page and the horizontal one on the first
  page only, the vertical bar grows into the corner as soon as the first page's horizontal bar has moved off
  its strip, and gives it back as soon as that bar moves onto it, in a short animation (`VerticalBarCorner`,
  the owner's request of 2026-11-16 13:30); until then it changed only at the end of the swipe.
- **Where:** `HorizontalBarPlacement`, `VerticalBarPlacement`, `PersistentBarWindow`, `PageBarSwap`,
  `BarWindows`, `Workspace.hideEveryPageBarsOfNewPage()`, `dffdd806b`, `074c09350`, `33edcda65`.

### D-68 Robolectric for the tests of views
- **Status:** ACTIVE. **By:** owner, 2026-11-18 ("enable Robolectric in the repository and use it in the tests
  of the changes"; approved as a dependency on 2026-11-15, D-62).
- **Decision:** `testImplementation` Robolectric 4.18 with JUnit 4 and the vintage engine beside JUnit 5;
  `unitTests.isIncludeAndroidResources = true`; tests run on SDK 34 (`app/src/test/resources/robolectric.properties`).
  Tests of views live in `app/src/test/java/com/android/launcher66/views/` or beside the class they test. New changes to views and settings
  get a Robolectric test where one can show them.
- **Context:** Maven Central sends Robolectric's large files to `gcp.mirrors.maven.org`; the owner added that host
  to the cloud environment on 2026-11-18. CI has a full network.

## Added on 2026-11-18/19 (round 22: the owner's log of 2026-11-16 18:42 on the 7862 and eight guidelines)

### D-69 The statistics window on the home screen lies under the bars, over the panes
- **Status:** ACTIVE. **By:** the owner's requirement, 2026-11-16 ("it should move under the vertical bar like the
  PiPs and everything else"); the assistant chose the means.
- **Decision:** on the home screen the statistics window is a sub-window of the launcher's window
  (`TYPE_APPLICATION_SUB_PANEL`, `CanbusService.addHomeStatsWindow`), and the windows of the bars on every page
  lie one layer above it (`BarWindows.EVERY_PAGE_TYPE`, the hidden layer above sub-panels, falling back to lower
  ones with a log). Layers from the bottom: the PiP panes (panels), the statistics, the bars. Over another app
  the window stays an overlay, with the alpha limit handled as before (`StatsOverlayAlpha`).
- **Consequence:** the system's opacity limit for overlays does not apply to the window on the home screen.
- **Updates:** D-16 (it lies under the bars), D-64 (the bars on every page are no longer plain panels).
- **Risk [A]:** that Android 10 and 16 accept the hidden layer; the fallback keeps the old order.
- **Changed in round 33 (D-119):** the auto-hide bar and the edge handle are no longer panels; they lie in the bars'
  layer, above the bars' windows.
- **Where:** `cbd7c10cf`.

### D-70 The vertical bar's width may be set, 4–10 % of the longer edge
- **Status:** ACTIVE. **By:** owner, 2026-11-16 ("with all that follows, as for the horizontal bar"; the range
  4–10 %).
- **Decision:** "Resizable vertical bar" and its slider in "Bars", per orientation, as a share of the screen's
  longer edge. Off, or at the default, the width is the old one to the pixel. Everything counts with the one
  value (`Launcher.calculatedVerticalBarWidth`, `VerticalBarDimensions`): the bar and its window, its icons,
  the grid, the panes, the statistics, the creators. Counts in the user layout only. Extends D-61: the launcher's
  width now replaces the layout's share in landscape too.
- **Where:** `fa3e84d9e`.

### D-71 The number of app icons on each bar may be set
- **Status:** ACTIVE. **By:** owner, 2026-11-16 and 2026-11-18; **changed 2026-11-21** ("App icons" visible and
  changeable with "Resizable … bar" off too, for both bars).
- **Decision:** a slider (like the grid's), "App icons", chooses 1 … as many icons as the bar has room for, worked
  out as the launcher does and following every option that changes it; with or without the bar's "Resizable"
  switch (until 2026-11-21 only with it on; a number chosen then counts now with the switch off too). The horizontal
  one is shown unless its apps list is hidden (D-80), the vertical one with the vertical bar. Nothing chosen = as many
  as fit. A newly worked-out most lowers a chosen number only where the number is above it (the owner, 2026-11-18),
  and the lowered number is stored. The icons keep their size and are spread evenly, or, with the list fitted to its
  icons, keep the width of a tile at the maximum (D-80).
- **Where:** `BarIconCount`, `BarIconLimits`, `BarCapacity.chosen`, `5a6272396`, `ef8f97bc8`.

### D-72 "Transparent status bar" in "Home screen layout"
- **Status:** ACTIVE. **By:** owner, 2026-11-18.
- **Decision:** the switch is in "Home screen layout" on the second screen, directly above "Set the start
  page". With the built-in layout it cannot be reached (KI-33).
- **Where:** `a43efdf66`.

### D-73 The settings list keeps its place; the guides lie below the app bar
- **Status:** ACTIVE. **By:** owner, 2026-11-18.
- **Decision:** the position of the list is kept when a row opens a window the user comes back from (the
  creator through ADJUST, the guides, the Spotify sign-in, the wallpaper picker, the device settings …) and
  restored before the first frame. It is dropped between screens 1 and 2, on the way out to the home screen,
  and when the settings start afresh (`SettingsScrollMemory`). The Canbus guide and the Spotify instructions lie
  below the app bar like the other screens.
- **Where:** `6449c7b22`, `e703c9a55`.

### D-74 Choices the assistant made in round 22
- **Status:** UNDER_REVIEW. **By:** assistant.

| Choice | Why |
|---|---|
| The icon number counts only with the bar's "Resizable" switch on | its slider is shown only then (the owner's wish) |
| The settings count the vertical bar's room from the geometry; the launcher shows min(choice, measured room) | the room must follow options before the launcher has measured anything (D-71) |
| The vertical bar's width per orientation, like the horizontal bar's height | the same shape as the existing slider |
| In landscape the first page's vertical bar takes the launcher's width instead of the layout's 7.1 % | without it the setting would not show; equal to the pixel on the 7862 |
| The new strings follow the existing horizontal ones: the 51 full language files and the `pt-rPT` override | the regional files (`en-rGB`, `fr-rCA` …) fall back to their language |
| Tests of views also beside the class they test, not only in `views/` | D-68 asked for them where they show a change |

## Added on 2026-11-20 (round 23)

### D-75 The home screen is checked when it changes, without timers
- **Status:** ACTIVE. **By:** owner, 2026-11-19 ("a solution that repairs a real problem at once when it occurs,
  without fixed intervals; rebuild the logic at the root if need be, so that it works in any conditions").
- **Decision:** an event opens an episode (home press, resume, new intent, focus, configuration, a phase of a wake,
  the end of the binding, the bars' apps given, a change of the window's size); the home screen is judged after every
  pass of the window's layout and repaired in it, until it is whole or every repair was tried. A part not ready yet is
  waited for, not repaired. No delays, retry timers or time limits. The watchdog of the workspace's loading (30 s
  without a bind step) is a different mechanism and stays.
- **Where:** `HomeIntegrity`, `HomeLayoutRecovery`, `f080ffbd4`, `75af342ab`.

### D-76 The fuel statistics ask for the GPS only while something needs it
- **Status:** ACTIVE. **By:** owner, 2026-11-20 (the plan approved: "check whether the estimate runs only for a car
  that gives its consumption; propose how the code check could do better").
- **Decision:** `LocationNeed`: none without a canbus or need, every 5 s while only a drive has to be seen, every
  0.5 s as before for the estimate, the speed code's scale and the code check's start and recording; the code check
  sees a drive from the speed code too. The estimate itself is unchanged (D-13: only with a fuel code, shown only where
  the car gives no value, below the speed it learns).
- **Where:** `LocationNeed`, `CanbusService.updateLocationNeed`, `CanbusAutoCheck.onSpeed`, `71c8e0e03`, `7e955ba65`.

### D-77 The order of the horizontal bar's elements may be chosen, per orientation
- **Status:** ACTIVE. **By:** owner, 2026-11-20 (the request and the answer "one order for portrait and one for
  landscape", made precise the same day: "the launcher is mostly seen in one orientation, so one row, opening the
  list of the orientation the screen is in"). Confirmed on the 7862 (the owner, 2026-11-25).
- **Decision:** a row in "Bars" opens a dialog in which the app drawer button, the apps, the music, the date and the
  weather are dragged into an order (a tile with three lines on each); the top of the list is the left of the bar.
  It lists what the settings and the orientation leave; a hidden element keeps its place in the stored order.
  Nothing stored is the old order. The page's bar and its window are tied from the one order (`BarOrder`).
  One row for both orientations: it opens, and names, the list of the orientation the screen is in now; a turn with
  the dialog open shows it again with the new orientation's list.
- **Where:** `BarOrder`, `BarOrderLayout`, `BarOrderDialog`, `989601f65`, `8118d0af9`, `2098a8037`.

### D-78 The dialogs of the settings have the settings' colours
- **Status:** ACTIVE. **By:** owner, 2026-11-20 ("dark as the settings screen, and the same theme for the other
  dialogs"). Confirmed on the 7862 (the owner, 2026-11-25).
- **Decision:** every dialog of the settings is dark like the settings (`dark_surface`, white text, the settings'
  blue for the buttons and the active field, a frame in the dividers' grey): the text and field dialogs, the
  progress and loading dialogs, the colour picker, the background selector's frame. The background selectors keep
  the wallpaper behind their tiles, the lists of apps their transparency over it. They were light AppCompat dialogs.
- **Where:** `SettingsDialogs`, `R.style.SettingsDialog`, `fdf25b8e9`. Round 34: the bar order's "Default" question was
  built with the framework's own builder and showed white text on white on the 7862 (the owner, 2026-12-03); it goes
  through `SettingsDialogs` now, and `SettingsDialogsGuardTest` fails on any other dialog builder in the settings
  (`15e9061d9`).

### D-79 "Bars" has three sections; no blank summaries above dividers
- **Status:** ACTIVE. **By:** owner, 2026-11-20 (the request and the answer "three sections").
- **Decision:** dividers between the horizontal bar, the widget bar and the vertical bar in "Bars". The blank
  summaries (" ") that kept a divider from sitting under a row's title on a phone are gone; the nested rows keep
  their space under the text themselves, so it looks the same on any device.
- **Where:** `3dfae9e7d`, `129fc7fc3`, `SeparatorSpacingViewTest`.

### D-80 The apps list may be fitted to its icons or hidden, its room to the widgets
- **Status:** ACTIVE. **By:** owner, 2026-11-21 (the request; "date and weather 10% each, the rest to the music";
  "a switch that hides the RecyclerView entirely, with the same split"; "the hiding switch under 'Widget horizontal
  bar' and working only with the widget bar on: with it off the RecyclerView must always be visible").
- **Decision:** under the widget bar, "Hide the apps" and "Fit the apps to their icons" (shown with the widget bar
  only; "Fit" and the horizontal "App icons" not while the list is hidden). Fitted, the list is as wide as the tiles
  it shows, each as wide as with the most icons it has room for (the same margins as at the maximum). Hidden, it is
  not shown; the app drawer button stays. The room it gives up: 10% to the date, 10% to the weather, the rest to the
  music; a widget not shown gets nothing and its 10% goes to the music. The order of the elements is kept; a hidden
  list keeps its place in it. Without the widget bar the list is always shown at its usual width.
- **Where:** `WidgetBarPlan`, `WidgetBarLayout`, `BarCapacity.bottomTiles`, keys `widget_bar_fit_apps`,
  `widget_bar_no_apps`, `d1a5118b0`, `c97c6423d`, `08453d95d`.
- **Changed:** the split of the room went with D-113 (2026-12-01); the fitting itself with D-122 (round 33): the tiles
  stand as close as icons may, and the row is hidden while the list is (D-124).

### D-81 A position slider on the home music widget
- **Status:** ACTIVE. **By:** the 7870 tester's request through the owner, 2026-11-21 ("track position slider on big
  widget … for file and bt players"); extended by the owner, 2026-11-22, to the other players (the 7862, the apps
  with a media session); the mechanism by the assistant, in the approved plans.
- **Decision:** the home music widget shows a slider of the position in place of the thin bar, playing or paused, on
  every unit (since 2026-11-22; before that only the 7870). Where the player can move to a position it has a knob
  and moves the track (com.syu.media's own files through IPlayer.seekTo; an app whose own session has a length and
  allows ACTION_SEEK_TO), a second short of the end. Where it cannot (BT, internet radio, a player without seeking)
  it only shows the position, without a knob. Where there is no position (no length, a live stream) it is empty, in
  the colour of the part not played yet (the owner, 2026-11-22: "grey" means that colour). com.syu.music (7862)
  offers no way to set the position from another app (KI-50, checked in its decompiled code on 2026-11-25), so its
  slider only shows the position.
- **Where:** `PositionSlider` (`Mode` SEEK / SHOW / GREY), `SyuMediaClient.seekTo`,
  `MediaTransportController.canSeek` / `seekToPosition`, `MusicWidgetPlan.HOME_*_SLIDER`, `6c525ff3e`,
  `7ec71e8dc`, `8f2259db1`.
- **Changed in round 28 (2026-11-25, the owner's points 1 and 2; the mechanism by the assistant):** the slider is in
  the bar's text and button colour and lies on the line of the widget's other texts; a finger on it moves the knob and
  never turns the page, and it answers in an area larger than the line (the track along the whole width and the
  knob's circle grown by 30 % of its diameter; `PositionSeekBar`, `SliderHitArea`, `TouchOwner`). A touch outside
  that area, and any touch on a slider that only shows, is not taken. No `TouchDelegate`: the row is larger than the
  area, so the area stays inside the view. com.syu.music: no way to scroll it, and the README says so (the owner:
  "FYT's app offers no such possibility").

### D-82 An open dialog and work in progress come back after a turn of the screen
- **Status:** ACTIVE. **By:** owner, 2026-11-21 (the colour picker as the example: "the other dialogs disappear after
  a turn and have to be opened again").
- **Decision:** a dialog of the settings open at a turn is open again after it with what was typed into it; a
  download, a wallpaper save or a canbus import goes on with its progress dialog; a colour picker stores its colour;
  the background selector is sized for the orientation it is shown in, its wallpaper not stretched. The creators'
  dialogs are left out (they ask about the layout of the orientation it was drawn in).
- **Where:** `SettingsDialogMemory`, `DialogTurn`, `HandedWork`, `ColorPickerTargets`, `CenterCropDrawable`,
  `edcee91a9`, `5c109b2e7`, `6361e8b5e`, `362fa1375`.

### D-83 "Start on wake", a list of its own; "Start on boot" only at a cold start
- **Status:** ACTIVE. **By:** owner, 2026-11-22 ("'Start on wake' as a separate list that opens apps when the device
  wakes; 'Start on boot' stays for the cold start only").
- **Decision:** under "Start on boot" (and its BOOT_COMPLETED switch) a row "Start on wake" opens the same app grid
  for a second list. Its apps are opened one by one, the first 3 s after each real wake and then 3 s apart, never at
  a process or device start (that is "Start on boot"). BOOT_COMPLETED is not sent at a wake. After the last one the
  launcher comes back with "Launcher home on wake" or when the home screen was in front before the sleep, else the
  app from before the sleep; nothing comes back when the user did something meanwhile or none of the started apps
  is in front (D-28). A new sleep cancels what is left. "Start on boot" is unchanged.
- **Where:** `WakeAutostartPlan`, `ColdStart.startForWake`, `WakeDetection.onWake`,
  `AppListAutostartDialogFragment` (`KEY_WAKE_AUTOSTART_APPS`, `newInstance(listKey)`), key `wake_autostart_apps`,
  `65a43ebc4`, `58b5c3365`.
- **Changed in round 28 (the owner, 2026-11-25):** "Start on wake" uses the same ways as a boot: an app with a
  BOOT_COMPLETED receiver is woken by that broadcast while the switch "Try to use the BOOT_COMPLETED broadcast" is on
  and the launcher can send it (`WakeAutostartPlan.route`, tested); Display Media Titles and JamesDSP by their own
  broadcasts; the rest by their launch activity. The switch's note says it applies to both lists, and the note of the
  list is by the device (an FYT unit has an autostart of its own to turn off, others are told to turn it off
  wherever it is enabled). The broadcast is not sent at a wake for the apps' sake only: an app that gets no
  BOOT_COMPLETED is opened.

### D-84 A stop of the logcat ends within seconds
- **Status:** ACTIVE. **By:** the owner, 2026-11-25 (after a restart "Saving the log..." lasted long and the file was
  large).
- **Decision:** the capture reads logcat past the stop for 10 s at most, or until it has caught up or had no line for
  1.5 s; a line newer than the stop is never written. After the 10 s the process is killed, checked a second later
  and killed again if it still runs, and the file says how far behind logcat was. The earlier rule (up to 120 s) was
  what made the stop slow after a cold start, whose capture reads whole buffers through the host.
- **Where:** `DrainPlan` (tested), `LogcatWorker`, `9d23674f`.

### D-85 "Stock layout" turns off everything of the layout creator
- **Status:** ACTIVE. **By:** the owner, 2026-11-25 (an answer to the plan's question: also the new options of the
  round; the rows of those functions are greyed out).
- **Decision:** with the creator off ("Stock layout") the launcher reads the default of every setting of the creator's
  screen; what the user set is kept and comes back with the creator. The launcher's own settings (the notification
  badges, the accent colour's default) are not the creator's and work with both. A new row of the creator's screen
  must be in `CreatorKeys`; `CreatorKeysTest` parses the XML and fails when it is not, so that no setting slips past.
- **Where:** `CreatorKeys`, `CreatorPrefs` (every read of a creator setting goes through it), `CreatorKeysTest`,
  `StockLayoutReadSitesTest`, `09715126`. Since round 36 the home screen takes the preferences only through `HomePrefs`,
  which applies this gate to every read (D-131). The drawer's tabs, the hidden apps and the placement of the strip are
  creator keys too, so with the stock layout the drawer has no tabs and hides nothing.

### D-86 One accent colour for the settings, chosen in "Set global theme color"
- **Status:** ACTIVE. **By:** the owner, 2026-11-25.
- **Decision:** what the layouts and themes colour with the default accent (`R.color.colorAccent`) is coloured with
  the chosen colour: texts, backgrounds and drawables of that colour, progress and thumbs, the checkboxes and radio
  buttons when checked, every switch (thumb in the accent when on, a lighter tone of it half transparent for the
  track; off, a light grey thumb on a grey track), also in the dialogs. `AccentPainter` does it on every row as it is
  attached, `ThemeAccent` keeps the colour (the user's only with the creator on). The colour a view was painted with is
  kept in it, so that the next change finds what the last one painted.
- **Where:** `ThemeAccent`, `AccentPainter` (`attach`, `paint`, `watch`, `paintSwitch`), `AccentPainterTest`,
  `AccentSettingsViewTest`, `e2efbd02`, `6abbcbbb`.

### D-87 The room of the widget bar goes to the other elements by one rule
- **Status:** SUPERSEDED by D-113 (2026-12-01); ACTIVE from round 29 (2026-11-27, `a149a178c`; not tried on a device); before it only the model was
  built. **By:** the owner, 2026-11-25 (the table), the model and its use by the assistant.
- **Decision:** when an element of the widget bar is hidden, or the apps list is fitted, its room goes by this table: the
  date and the weather to the music widget; the apps list 10 % each to the date and the weather and the rest to the
  music widget; the drawer's button 10 %, 10 %, 40 % (apps), 40 % (music); the music widget 10 %, 10 % and 80 % to the
  apps; a part meant for an element that is not there goes to the "rest" of its rule, or equally to those that are; one
  element left gets the whole bar, centred.
- **Where:** `BarShares` (pure, `BarSharesTest`, `BarSharesUsualTest`). Round 29 built the switches "Display horizontal
  bar" (`fe456f31f`, key `display_horizontal_bar`), "Hide the app drawer button" and "Hide the music widget"
  (`a149a178c`, keys `horizontal_bar_no_drawer`, `widget_bar_no_music`) and the use of the rule by `WidgetBarLayout`
  (`applyShared`, `applyPlain`, for the page and the window alike) and `BarCapacity` (`appsWidthFactor`). The rule
  applies only while the button or the music widget is hidden; otherwise the bar is as before. The hidden button keeps
  no width and takes no tap but stays VISIBLE (the auto-hide bar and the bar's order depend on it); a bar with
  everything hidden turns "Display horizontal bar" off. The vertical switch is "Display vertical bar" (the key
  `left_bar` is unchanged).

### D-88 The app drawer: vertical by default, a search bar, a grid of its own, tabs
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-25 (points 6 to 8); the mechanisms by the assistant.
- **Decision:** the drawer scrolls vertically by default, with a bar of letters at the right edge and a bubble with
  the letter under the finger; the horizontal pages stay as a choice. "Rows" and "Columns" are its own (3 to 12 and 2 to 8
  cells along the long and the short edge). A search bar above the apps is optional; it searches the tab you are in,
  ignores capitals and accents, and is emptied when the drawer closes. The tabs: the main tab is always first, cannot be
  deleted, may be renamed; the others have an order, a name (blank: "Tab" and its place; at most 50 characters), a set
  of apps and the flag "keep apps in the main tab". A hidden app is in no tab. The main tab shows the apps that are not
  hidden and in no other tab; with the rule "allow in all tabs" the apps of tabs that keep them are in the main tab as
  well, with the other two rules the flag does nothing (its checkbox is dimmed). **Changed by D-94 (2026-11-27):** the
  flag now works the other way round. **Changed by D-114 (2026-12-02):** the main tab may stand anywhere in the order;
  **by D-116:** the strip's height is a part of the drawer's one unit, no longer 14 % of the shorter side. "Apps in several tabs": all tabs, all
  but the main tab, or one tab at most (then the list an app is picked from leaves out the other tabs' apps). With one
  tab the drawer has no strip. The strip is above or below the apps, 14 % of the shorter side high; two tabs show side by
  side in portrait and four in landscape; a swipe longer than 25 % of the width, or a fling, changes the tab. The model is
  one string under `drawer_tabs`, with the rule inside it (not a key of its own).
- **Where:** `DrawerTabs` (pure, tested), `DrawerTabsStore`, `DrawerAppList`, `DrawerTabGeometry`, `DrawerTabStrip`,
  `AppsVerticalView`, `LetterScroller`, `LetterIndex`, `AppSearch`, `AppSearchBar`, `AppsGrid`, `DrawerTabsFragment`,
  `DrawerTabDialogs`, `DrawerAppsFragment`, `AppsCustomizePagedView`.

### D-89 The widget list
- **Status:** ACTIVE since round 29 (2026-11-27, `5c3c8bc19`; not tried on a device); before it only the model was
  built. **By:** the owner, 2026-11-25 (point 9); the model and the list by the assistant.
- **Decision:** the widget picker is to be a list of apps, each with its widgets and shortcuts and a search field; one group
  per app in the alphabetical order of its name (the collator of the language), the counts for "1 widget, 3 shortcuts",
  the search keeping the groups whose app or entries match; at most one row unfolded; the entries are dragged as today.
- **Where:** `WidgetGroups` (pure, `WidgetGroupsTest`), `WidgetsListView` (the search, the rows that open one at a time,
  the letter scroller), `AppsCustomizePagedView.mWidgetsListHost` (the pager's own `PagedViewWidget` cells, previews on one
  background thread, dragged through `beginListDrag`). The counts read "Widgets: 1, Shortcuts: 3" without plural forms
  (a count of none left out). `DrawerContent` decides which of the pager and the two lists shows the content. Its look and
  texts are D-104's since round 30.

### D-90 Notification badges
- **Status:** ACTIVE (not tried on a device; transfers in progress: D-179). **By:** the owner, 2026-11-25 (point 15).
- **Decision:** an app's number is the sum of its notifications' numbers (one for a notification with none), without the
  summary of a group, ongoing and foreground-service notifications and those of a channel that shows no badge; it reads
  "99+" above 99. It is drawn in a corner of the icon on the home screen, in folders (the sum of the folder's apps), on
  the bars' icons and in the drawer. The badges are the launcher's own settings, not the creator's, so they work with "Stock
  layout" (position, size, corner radius, colour (the accent by default) and outline; a preview). The size is D-95's
  slider since round 29.
- **Where:** `BadgeCounts`, `BadgeModel`, `BadgeViews`, `BadgeDrawable`, `NotificationListener`,
  `NotificationBadgesFragment`, `fef9ab74`, `1e9f52db`.

### D-91 Gestures on the home screen, and the double tap
- **Status:** ACTIVE for the touches; its three settings are SUPERSEDED by D-201 (2026-12-23). **By:** the owner, 2026-11-25
  (points 4 and 3 of the answers).
- **Decision:** "Swipe up to open the app drawer" and "Swipe down for notifications" (the quick settings panel on an FYT unit),
  both off by default; a swipe is vertical when it is steeper than 60 degrees and at least 12 % of the shorter side, or at
  least 1000 dp/s. A touch that begins on a widget, an element of the user's layout, the music slider, in the overview, the
  drawer, an open folder or during a drag does not start one. "Double-tap action": none (the default), lock the screen
  (the accessibility service, and a step of the permission flow) or turn off the screen: on an FYT unit with the stock
  service the tile's own command `C_BLACKSCREEN`, which the system undoes by itself (**corrected 2026-12-28, D-220:** on the
  7862 with one touch, not a double tap); elsewhere a black window of the launcher, undone by a double tap on it.
- **Where:** `HomeGesture`, `HomeGestures`, `StatusBarPanel`, `DoubleTap`, `ScreenOffPlan`, `0f52026d`, `c23e3e01`.

### D-92 Free widgets and overlap
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-25 (point 4).
- **Decision:** "Free widget placement": an app widget keeps the pixels and the size the user gives it (kept as fractions of
  the page's content area, by appwidget id, in the file `widget_frames`), the cells nearest to it are what the database
  holds. "Allow widgets to overlap": a widget takes no cell, icons and folders may lie under it, a drop pushes nothing
  aside; the widgets are drawn over the icons and take the touch first. Turning overlap off asks first, and puts the widgets
  that overlap on the grid again (icons and folders stay; a widget with no room is removed).
- **Where:** `WidgetFrame`, `WidgetFrames`, `FreeformWidgets`, `GridRefit`, `PageFit.toMove(..., widgetsMayOverlap)`,
  `CellLayout`, `ShortcutAndWidgetContainer`, `7eb117b5`, `0bcd9442`. The drop by pixels and the frame of a resize are
  D-96's since round 29; the setting is called "Freeform widgets" there (the key `widget_freeform` is unchanged).

---

## Added on 2026-11-27 (round 29: the owner's test of round 28 on the A55)

### D-93 CI in batches
- **Status:** ACTIVE. **By:** the owner, 2026-11-27 (an answer to the plan's question: "Batches + speed-up").
- **Decision:** every commit with code passes the unit tests and both debug builds locally. Related commits are pushed
  together and CI runs once, on the last of them (`concurrency` cancels the runs of the ones before); the next batch
  goes only after the previous one is green. A red build is fixed with a new commit, a failure of the infrastructure is
  run again. A push of documentation only starts no run and may go at any time. CI itself is faster: one Gradle run for
  the tests, both builds and the Magisk module, a cache written on `testBranch`, and Robolectric's Android jar resolved
  by Gradle and read offline.
- **Where:** `claude/CLAUDE.md` ("Branch and commits"), `.github/workflows/build.yml`, `app/build.gradle.kts`
  (`robolectricRuntime`), `e13ee4080`, `50c7ddc0e`.

### D-94 "Keep apps in main app tab" only with the two stricter rules
- **Status:** ACTIVE. **By:** the owner, 2026-11-27. Replaces that part of D-88.
- **Decision:** with "Allow in all tabs" every app is also in the main tab, and the tab's "Keep apps in main app tab" is
  not offered (dimmed). With "Allow in all tabs except the main tab" and "Do not allow" the apps of another tab leave the
  main tab, unless that tab keeps them there. The summary of "Apps in several tabs" says it in a sentence and names those
  tabs ("Do not allow, except for “Tab2”, “Tab5” and “Tab8”."; with the second rule a line "… still keep their apps in the
  main tab."), the names joined by the language's own "and".
- **Where:** `DrawerTabs` (`keepApplies`, tested), `ListText`, `DrawerTabsFragment.repeatSummary`, `3524adeb1`.

### D-95 The badges' size: a slider of the visible icon
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-27.
- **Decision:** the badge's height is 15 to 35 % (25 % by default) of the part of the icon that can be seen (its pixels
  with an alpha of 24 or more, measured once per picture), not of the drawable's bounds; the number is 85 % of the
  badge's height; a wider number makes the badge grow from its corner towards the icon's middle. The choice of three
  sizes and its key `badges_size` are gone, and a size chosen there is not taken over.
- **Where:** `BadgeGeometry`, `VisibleBounds`, `IconBounds`, `BadgeDrawable`, `BadgeSizeSeekBarPreference`, key
  `badges_size_percent`, `a016cc7f7`. Since round 31 the badge stands past the icon's edges (D-110).

### D-96 Freeform and overlapping widgets land where they are let go
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-27 (the behaviour and the name "Freeform
  widgets"); the mechanisms by the assistant.
- **Decision:** with "Freeform widgets" or "Allow widgets to overlap" a dropped widget's top left corner is where the
  finger let it go, kept inside the page; without overlap a place that is taken gives the nearest free one in pixels
  (and the grid's search when there is none). The frame of a resize is worked out from the widget's rectangle and goes
  back round it when the widget cannot grow. With overlap a drag plans no reorder, shows no pushed icons and undoes any
  before the drop, and a widget let go over a PiP is moved edge to edge off it, the shortest way inside the page. A
  widget added from the list still lands on cells. The decisions are logged (`FreeformWidgets`).
- **Where:** `FreePlace`, `ResizeGeometry`, `PipEdge` (pure, tested), `FreeformWidgets.placeOnDrop`, `resizeTo`,
  `frameNew`, `AppWidgetResizeFrame.resizeFreeform`, `Workspace.onDragOver` and `onDrop`, `658a08b68`, `fe496ccba`. The
  geometry of the frame is D-105's since round 30.

### D-97 The fuel estimate below the car's threshold only when switched on
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-27 (the switch); off by default, as the approved
  plan said.
- **Decision:** where the car gives no consumption at low speed, the statistics showed one learned from the car's own
  values (marked ~). That estimate is now shown only with "Estimate below the car's threshold" on (`fuel_estimate`, a
  setting of the creator's "Fuel statistics", so off with "Stock layout"); otherwise the car's value or nothing.
- **Where:** `FuelModel.setEstimateOn` (tested), `CanbusService.showFuelEstimate`, `34d4be595`.

### D-98 The settings' text size, 70–150 %
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-27.
- **Decision:** a slider at the very top of "Layout" (`settings_text_scale`, 70 to 150 %, steps of 10, 100 by default)
  multiplies the settings' font scale when the finger is lifted, and the settings are made again at their place. It
  reaches the rows, the dialogs, the colour picker and the lists of apps, not the creator's screens with the rectangles,
  nor the toasts (made with the application's context). Above 100 % no title or summary is cut; the buttons of the PiP
  and widget rows grow with their row. At 100 % nothing in the context changes.
- **Where:** `SettingsTextScale` (pure, tested), `SettingsTextScaleSeekBarPreference`, `SettingsActivity`
  (`attachBaseContext`, `withoutTextScale`), `DimmingPreferenceAdapter`, `76a4a7fbc`.

### D-99 Direct boot in debug builds only; at the unlock the locked launcher ends
- **Status:** ACTIVE. **By:** the owner, 2026-11-27 (direct boot stays in debug builds until the owner's OK); the end at
  the unlock by the assistant (the approved plan).
- **Decision:** before the user's first unlock Android starts only a home that is direct boot aware, so a debug build of
  the launcher shows its wallpaper-only activity then. At the unlock that activity ends (`finish()`) instead of being
  made again: the system starts the home the user chose, a fresh instance of this launcher when it is that one. A
  relaunch with a kept window had attached the views before the workspace had its drag controller and crashed.
- **Where:** `DirectBootPlan.finishActivityOnUnlock`, `Launcher.onCreateLocked`, `Workspace.onAttachedToWindow`,
  `LockedStartViewTest`, the placeholder `launcherDirectBoot`, `35366adbf`. KI-54, closed 2026-11-27 evening: the owner's
  restart of the debug build works.

### D-100 The 7862's keyboard of a PiP above the bars, by an anchor window
- **Status:** ACTIVE: the owner confirmed it on the 7862, 2026-11-27 evening (the dialogs get their keyboard on the 7862
  and the A55 too); before that UNDER_REVIEW [A]. **By:** the owner, 2026-11-27 (the request: the keyboard opened from a PiP must always be
  above the bars); the mechanism by the assistant, from Android 10's window manager, with no log.
- **Decision:** on Android 10 and lower the keyboard is layered just above its target, the topmost window that may take
  it; the panes of the PiPs may, and the bars' windows lie above them. After each bar's window (and the stats window)
  is added, the launcher adds a 1×1 window of the bars' type that cannot be touched or focused but is a target for the
  keyboard (`NOT_FOCUSABLE | ALT_FOCUSABLE_IM`), so the keyboard goes above it and above the bars. Not on Android 11 and
  later.
- **Where:** `ImeAnchor` (`wanted(sdk)`, `raise`, `remove`), `BarWindows.addEveryPageBar`,
  `CanbusService.addHomeStatsWindow`, `ImeAnchorViewTest`, `f727fc0ed`. KI-56.

---

## Added on 2026-11-27, evening (round 30: the owner's test of round 29)

### D-101 The background selector, the colour picker and the lists of apps one size
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-27.
- **Decision:** in landscape the three are as large as each other: 0.7 of the window's width (the colour picker's) and
  0.9 of its height (the background selector made taller). In portrait all three are as wide as the background selector
  (0.8 of the width) and keep their heights: 0.8, 0.6 and 0.9364. The lists of apps are those of the PiPs, of "Start on
  boot" and "Start on wake", of the statistics and of the cache.
- **Where:** `SettingsDialogSize` (pure, tested), `BackgroundSelectorDialog.onStart`, `ColorPicker.onStart`,
  `DialogFrames.fitAppList`, `0c748c6a5`.

### D-102 The dialogs' text as large as the settings' rows
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-27 ("nie licuje z tym w ustawieniach").
- **Decision:** a dialog's text is the size of a settings row's title (the theme's list item text in the dialog's
  context, so with the settings' font scale and "Settings text size"); its title a quarter larger, as an AlertDialog's
  title to its text. The size from the screen's width (`SettingsActivity.dialogTextView`, `dialogTitle`) is gone.
- **Where:** `DialogText`, `SettingsFragmentSecond.setCalculatedSizes`, `BarOrderDialog`, `DrawerTabDialogs`, `ColorPicker`,
  `e42cbbd54`.

### D-103 The horizontal drawer's tabs as one row of pages
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-27 (the change of tab slides as the change of
  page does); the mechanism by the assistant.
- **Decision:** with horizontal pages and two tabs or more, the pager holds every tab's pages one after another, each
  tab at least one page, its apps from a page of their own. A swipe between tabs is a page's scroll; the strip follows the
  scroll between the last page of a tab and the next tab and stands still within a tab; where the pages come to rest
  decides the tab; a tap on a tab slides to its first page. A search looks in the tab shown, with its own pages, as
  before. The vertical drawer is unchanged.
- **Where:** `TabPages` (pure, tested), `AppsCustomizePagedView` (`mTabLists`, `syncAppsPageItems`, `screenScrolled`,
  `onPageEndMoving`, `showTab`), `1435c468b`. Since round 31 the tab is chosen when the finger is lifted and a tap shows
  the first page at once (D-107).

### D-104 The list of widgets: the widgets themselves, the brief's texts, centred
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-27, and G1's brief of round 28.
- **Decision:** a widget of the list is its preview alone, as large as it is drawn (at most 70 % of the width and 40 % of
  the height), with no card; under it, centred, each on its line: its name, its size in cells ("4 × 2") and its
  description where it has one (Android 12+). A shortcut is its icon, its name and "Shortcut" in the accent colour. An
  app's row says "1 widget, 3 shortcuts" with the language's plural forms, a count of none left out. The rows are 90 % as
  wide as the search field's box and centred under it.
- **Where:** `WidgetsListView`, `PagedViewWidget.useInList` / `applyListPreview`, `WidgetGroups.counts`, `fitIn`,
  `sidePadding`, `VisibleBounds.pixels`, the plurals `widget_count`, `shortcut_count`, `widget_list_shortcut`,
  `096a78edd`.

### D-105 A widget's frame is the rectangle it is seen in
- **Status:** ACTIVE (not tried on a device). **By:** the assistant, after the owner's test of 2026-11-27 (the frame ran
  away, the widget went past it).
- **Decision:** a freely placed widget's `WidgetFrame` is the rectangle the user sees it in. It is laid out at the frame's
  size divided by its scale (`ScreenScale.widgetScale`) and drawn scaled back about its centre with the centring
  translation, as a widget in its cells, so that it is drawn exactly in its frame. The drop counts with the size the
  widget is seen at; the provider is told the laid-out size; the resize frame lies round the frame by its own padding
  only, and a frame put away with no handle moved writes nothing; a resize is checked against the cells other items hold,
  never the widget's own. Frames kept before round 30 were in the laid-out size.
- **Where:** `FreeformLayout` (pure, tested), `ShortcutAndWidgetContainer.applyFreeform`, `FreeformWidgets.placeOnDrop`,
  `updateSize`, `resizeTo`, `CellLayout.cellsVacantFor`, `AppWidgetResizeFrame.snapToWidget`, `resizeFreeform`,
  `b9b3df2d7`, `824f1f167`.

### D-106 Widgets that may overlap hold no cells at the load, nor an outline in a drag
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-28, with a log (after the settings a widget was
  on the next page, icons under it gone; a picture of the widget on the grid when its drag began); the mechanism by the
  assistant.
- **Decision:** with "Allow widgets to overlap" an app widget holds no cells where they are counted, as on the page: at
  the load (`LauncherModel.checkItemPlacement` neither marks nor checks its cells, so it stays where it was left and icons
  under it load) and when a creator element takes its area (it is not moved away; only a drop keeps a widget off a PiP,
  D-96). Its drag outlines no cells from the first moment (no outline is made, any still seen is dropped at once), and the
  creator element's pass leaves the dragged item hidden. Without the setting nothing changes.
- **Where:** `LoadPlacement` (pure, tested), `LauncherModel.checkItemPlacement`, `CellLayout.handleConflictingViews`,
  `dropDragOutlinesNow`, `visualizeDropLocation`, `Workspace.startDrag`, `onDragOver`, `isDragSource`, `abc356b76`,
  `eeb59d484`.

### D-107 The drawer's tab: chosen when the finger is lifted, a tap shows its first page at once
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-28.
- **Decision:** with the tabs as one row of pages (D-103), the strip marks the tab of the page a swipe settles on as soon
  as the finger is lifted (when the snap begins), not when the pages come to rest. A tap on a tab shows its first page at
  once, without sliding through the pages between; the swipe still slides. This replaces D-103's "a tap slides".
- **Where:** `AppsCustomizePagedView.snapToPage` (override), `showTab`, `ab67788aa`.

### D-108 The widget list's shortcuts, arrow and drop
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-28.
- **Decision:** an open app's shortcuts stand at most three in a row in portrait and six in landscape, each the row's
  share, every row centred (also one not full); the icon is 0.6 of its place and never larger than the home screen's app
  icon, drawn whole (the preview is asked for at least an app icon's size and its seen part fitted into the place). A
  row's arrow is one small white picture (`list_arrow.webp`, pointing down) turned 180° while the row is open. A widget or
  shortcut dropped from the list on a page closes its app's row; a failed drop leaves it open. The list's scroll handle
  follows the measured height of the open row (`ListScroll`), and a preview is loaded for the box the list gives, so it is
  there again after the row was scrolled off and back.
- **Where:** `ShortcutRows`, `ListScroll` (pure, tested), `WidgetsListView`, `AppsCustomizePagedView` (the list's host,
  `onDropCompleted`), `WidgetPreviewLoader.appIconSize`, `8f8c718e9`, `9ef314349`, `0bf3c8a51`, `afa661459`.

### D-109 The vertical bar's window parks only when the drawer is wholly in
- **Status:** ACTIVE (not tried on a device). **By:** the assistant, after the owner's report of 2026-11-28 (the bar
  showed more icons for a moment while the drawer came up from a swipe).
- **Decision:** while the pages go to the drawer's state and its transition runs, the vertical bar's window is not parked;
  it is parked when the transition ends (or at once without an animation), under the drawer, so the first page's own bar
  never stands in its place where it can be seen. A removal never waits; the horizontal bar and every other reason to
  park (a drag, a folder, the overview) are unchanged.
- **Where:** `PersistentBarWindow.verticalAction` (pure, tested), `Workspace.drawerComing`, `updateVerticalBarWindow`,
  `5609ff4f3`.
- **Round 33 (the owner on the A55, 2026-12-03: the bar still went "a moment after" the drawer was open; the means by
  the assistant):** the window lies above the launcher's window, so the drawer cannot cover it, and the transition ends
  100 to 150 ms after the drawer looks complete. While the drawer comes in, the window's alpha follows the drawer's fade
  (`PersistentBarWindow.drawerFade`: 1 − the drawer's step) and it takes no touch; it still counts as shown, so the first
  page's own bar stays hidden, and it is parked at the end as before. A transition that ends without the drawer gives the
  window its alpha and touch back. `VerticalBarWindow.fadeForDrawer`, `endDrawerFade`,
  `Workspace.onLauncherTransitionStep`, `cbc225680`.
- **Round 36 (D-132):** the fade is gone: the window is at alpha 0 without touch from the transition's start, with the
  rest of the home screen (`PersistentBarWindow.ALPHA_DRAWER_COMING`, `Workspace.onLauncherTransitionPrepare`); it is
  still parked at the end. `drawerFade` is removed.

### D-110 A badge stands a tenth of its height past the icon's edges
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-28.
- **Decision:** the badge lies on the chosen corner of the seen icon (D-95) and stands 10 % of its own height past both
  of the corner's edges; a wider badge still grows towards the icon's middle. It is drawn within its view, so where a view
  has no room beside its icon the few pixels past the edge can be cut. **Changed in round 32 (2026-12-02, the owner saw
  it cut on the screen and in the preview; the rule is the assistant's):** the badge is always drawn whole. Every host
  gives the room it can draw in and the badge moves inside it as little as it takes, so it stands past the icon only
  where the view has room: a bar's tile (no clipping since round 32) and the settings' preview (a margin round its icon)
  have it; an icon that reaches the edge of its cell loses the few pixels past that edge. The cells' container also
  holds widgets, so its clipping stays, and padding would move every cell's icon and name.
- **Where:** `BadgeGeometry.place`, `OUTSIDE_SHARE`, `92ed2b1bb`; since round 32 `BadgeGeometry.within`, `maxOutside`,
  `BadgeDrawable.setRoom`, `BadgeViews.roomOf`, `BadgePreview.marginPx`, `a08d7a774`.
- **Round 37 (D-135):** in the app drawer the room is no longer the icon's own: the drawer's badge layer draws the badges
  above everything in the drawer, and the vertical list leaves room above its first row, so the drawer's top row has
  its badges whole.

### D-111 The music widget: "Only the known title and artist"
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-11-28.
- **Decision:** a switch at the bottom of "Music Widget" / "Other", off by default. On: what the player does not send is
  left out instead of the placeholders "Song" / "Artist"; a single text stands alone on one line, centred, with no second
  line (as in the one-line mode); with nothing known the title's placeholder alone. The one-line mode is unchanged.
- **Where:** `MusicWidgetText.knownLines` (pure, tested), `LauncherMusicWidget.renderPair`, key `music_only_known_text`,
  `76f9346af`.

### D-112 The radio's RDS in the music widget: PS above, RT below, PTY with a switch
- **Status:** ACTIVE (not tried on a device); a switch puts both on the first line since 2026-12-31 (D-222). **By:** the owner, 2026-11-28 ("Wybieram trzecią opcję, ale PYT dodaj jako
  opcję że switchem w "Music Widget"/"Other"").
- **Decision:** on the 7862 and the 7870 the first line is the station's name (its RDS PS, else the name the unit keeps,
  else the frequency), the second its RDS text (RT) whenever there is one, else the frequency with its unit for a named
  station and the band for one without a name. "Programme type of the radio" (off by default, hidden where the FYT
  options are) puts the RDS programme type first on the second line ("Rock M · …"), with the names com.syu.radio shows,
  untranslated; 0 and the app's own states are none. Both units read com.syu.ms module 1: codes 26 (PS), 13 (RT), 5 (PTY).
- **Where:** `RadioLines`, `RdsPty` (pure, tested), `StockRadioSource`, key `music_radio_pty`, `da2c16e73`, `5cc9bfa33`.

### D-113 The user sets the widths of the bar's elements; the widget bar is the user layout's bar
- **Status:** ACTIVE (2026-12-01; the A55, 2026-12-03). **By:** the owner (the keys and the order screen with its
  sliders, the figures, the request); the assistant (the code that follows).
- **Decision:** the widths are the user's, per orientation: the sliders under "Order of the bar's elements"
  (`BarOrderFragment`, `BarWidthsView`) store them under `drawer_land_width` ... `weather_port_width`
  (`BarShares.widthKey`); where nothing is stored an element has its usual share (`BarShares.usual`: land 0.09, 0.4395,
  0.3005, 0.05, 0.12; port 0.08, 0.438, 0.29, 0.062, 0.13, each orientation adding up to 1.0). Nothing is worked out for a
  hidden element: it has no width and the order screen gave its width to its neighbours when it was hidden. This
  replaces the table of D-87. The one room still given away is the apps list's under "Fit the apps to their icons": the
  music widget gets it (since round 33 the date and the weather when the music is hidden, D-122).
- **The widget bar** has no switch (`widget_bar` is gone): it is the bar of the user layout, the stock layout has none
  (`USER_LAYOUT`). Which elements are hidden is stored by the order screen's check boxes (`horizontal_bar_no_drawer`,
  `widget_bar_no_apps`, `_music`, `_date`, `_weather`), which are creator keys stored elsewhere (`CreatorKeys`). The
  date is in the portrait bar too (usual width 0.062).
- **Where:** `BarShares` (pure), `WidgetBarLayout.barShares/storedWidth/apply`, `BarWindowWidths`, `BarCapacity`
  (`bottomRecyclerWidth` counts the icons for the width the user gave the list), `BarOrder.shown`, tests `BarSharesTest`,
  `BarWindowWidthsTest`, `WidgetBarHideViewTest`, `WidgetBarFitViewTest`. Gone: `WidgetBarPlan.shares`, `applyShared`,
  `applyPlain`, `appsWidthFactor`, `BarWindowWidths.plain`.
- **Since `ae6de543a` (2026-12-02, the owner's commit):** the date is hidden by default in portrait only, its usual width
  given to its neighbours; "Restore defaults" asks first and works for the current orientation (the order, the widths,
  the hidden elements); a slider stops at a minimum, 85 % of the usual width for a narrow element and 70 % for a wide
  one.
- **Round 32 (the assistant, from the review of those commits):** the widths always fill the bar exactly, in both
  orientations. `BarShares.fit` narrows the last elements of the order, none below its minimum, wherever the widths are
  used (the page's bar, the bar's window, the order screen's preview); hiding an element whose hide key both
  orientations share gives its width to its neighbours in both (`BarShares.withoutElement`); "Restore defaults" also
  removes the other orientation's widths when an element comes back there. A slider's widths are stored once, when the
  finger is lifted (`BarWidthsView.changedSince`). `widget_bar_no_date_port` is a creator key, so "Stock layout" covers
  it (D-85). Commits `bc0ee3588`, `29f23adef`, `3d5a9a4e7`.

### D-114 The drawer's main tab moves like any other
- **Status:** ACTIVE (the A55, 2026-12-03). **By:** the owner, 2026-12-02 ("the Apps tab cannot be moved", reported as
  a fault); the stored form by the assistant.
- **Decision:** the main tab may be dragged by its handle to any place in the list of tabs and keeps it. It still cannot
  be deleted and keeps its role: it shows the apps of no other tab. Its place is stored as a line `main\t<place>` in the
  string of `drawer_tabs`, written only when it is not first; a string without that line, as every string before round
  32, has it first, so nothing stored is lost.
- **Where:** `DrawerTabs` (`mainAt`, `ids`, `move`, `reorder`, `serialize`, `parse`; pure, tested), `DrawerTabsFragment`
  (`Moves.movable`), `8b221192a`.

### D-115 Recents leaves the home screen on its page
- **Status:** ACTIVE (the A55, 2026-12-03; the 7862 not tried). **By:** the owner, 2026-12-02 (recents moved the pages to the first one,
  reported as a fault).
- **Decision:** `ACTION_CLOSE_SYSTEM_DIALOGS` with the reason `recentapps` does not move the pages to the default page.
  Every other reason, the home button and the launcher's own restart after a PiP closes do as before. A line in the log
  names the reason and the page.
- **Where:** `SystemDialogs.movesToDefaultPage` (pure, tested), `Launcher.CloseSystemDialogsIntentReceiver`,
  `96ab2d85e`. That FYT's SystemUI on the 7862 sends `recentapps` as AOSP does is assumed [A]; the log line tells.

### D-116 The drawer's top in one unit: the search field, the tab strip and the gaps
- **Status:** ACTIVE (changed 2026-12-03; the A55 as before, the 7862 not tried since). **By:** the owner, 2026-12-02 (the 7862's drawer top looked wrong: a tall
  strip and a small search field); the unit by the assistant, in the plan the owner approved. Changed by the owner,
  2026-12-03: on the 7862 the search field and the tabs were about 25 % too large.
- **Decision:** the search field, the tab strip, the gap between the parts and the search text are parts of one unit,
  `max(density, longer side / 832 dp)`. The longer side is the same in both orientations of a unit, and 832 dp is the
  A55's longer side, so a phone like it looks as before (field 135 px, strip 151 px, gap 23 px on the A55 in portrait).
  On the 7862 (2000 px) the field was about 115 px and the strip about 129 px. **Since round 34** the top takes four
  fifths of the A55's share ("25 % too large": the size was 125 % of the right one): the unit is
  `max(density, longer side / 1040 dp)` (`DrawerTopGeometry.SHARE` 0.8), so the A55 keeps its dp and the 7862 at an
  assumed density of 1.5 gets a 92 px field, a 103 px strip and a 15 px gap (`db60dc1fc`). The field and the text are the
  same in the widget list's search bar.
- **Where:** `DrawerTopGeometry` (pure, tested), `AppSearchBar.topGeometry`, `DrawerTabStrip`, `DrawerSpacing`,
  `AppsCustomizePagedView.applySpacing` (the log line "Drawer top: ..."), `a6efba771`. Gone: `DrawerTabGeometry.HEIGHT_SHARE`
  and `stripHeight`, `DrawerSpacing.GAP_DP`.

### D-117 The bar's music cover keeps a gap from the screen's left edge
- **Status:** SUPERSEDED by D-195 (the owner, 2026-12-23: no margin). Was active since the A55, 2026-12-03. **By:** the owner, 2026-12-02 (the cover touched the screen's edge); the
  rule by the assistant.
- **Decision:** on the horizontal bar, when the music widget's left edge is at the screen's left edge, its cover has a
  left margin of the column's gap (`coverGapPx`), taken from the room of the texts. Elsewhere, and in the other layouts,
  the cover is placed as before.
- **Where:** `MusicWidgetPlan` (`Plan.coverLeftPx`, `placeCover`, `planBar`, `planBarWide` with `atLeftEdge`; pure,
  tested), `MusicWidgetSizer` (the widget's place on the screen), `daeb6c0d5`.

### D-118 The position slider's unplayed part in its own, greyer colour
- **Status:** ACTIVE (the A55, 2026-12-03). **By:** the owner, 2026-12-02.
- **Decision:** the played part of the music widget's position slider is in the played colour up to the position only;
  the rest shows the track's unplayed colour (`music_track_unplayed`, 30 % white). The progress layer is a `<clip>`
  drawable: a ProgressBar clips only bitmaps by itself, so a plain shape had covered the whole track.
- **Where:** `res/drawable/music_position_track.xml`, `PositionSliderLookTest`, `b1cffc20f`.

## Added on 2026-12-03 (round 33: the owner's test of round 32 on the A55)

### D-119 The auto-hide bar and its edge handle in the top layer of the launcher's windows
- **Status:** ACTIVE (the A55 and the 7862, 2026-12-03). **By:** the owner, 2026-12-03 (the pulled-out bar lay under the vertical
  bar, and the handle under a PiP, where it could not be used: "the handle, the area that extends it and the pulled-out
  bar should always be above everything, whatever their position"); the means by the assistant.
- **Decision:** the auto-hide bar's window and the edge handle are added as the bars on every page are
  (`BarWindows.addEveryPageBar`: the hidden layer above sub-panels, lower ones as a fallback with a log, the keyboard's
  anchor raised after them, D-100), so they lie above the PiP panes (panels) and the statistics (a sub-panel). Within
  the layer the window added last is on top: the auto-hide bar is added at every pull, so it is always last; the handle
  is removed and added again (`HorizontalBarEdgeHandle.raise`) after the vertical bar's window and the bar on every page
  are added. From the bottom: the panes, the statistics, the vertical bar's and the bar on every page's windows, the
  handle, the auto-hide bar; the keyboard's anchor above them. A PiP that FYT's framework pins on the 7862 is a task of
  its own above the launcher and stays above (D-34).
- **Changes:** D-69 (the two windows were panels, under the panes added after them).
- **Risk [A]:** that the 7862's keyboard of a PiP's app stays above them (D-100).
- **Where:** `WindowLayers` (pure, tested), `BarWindows.addEveryPageBar`, `HorizontalBarEdgeHandle.raise`,
  `Workspace.raiseEdgeHandle`, `bd4f26066`.

### D-120 The drawer opens on the first tab of the list; a switch opens it on the main tab
- **Status:** ACTIVE (the A55 and the 7862, 2026-12-03). **By:** the owner, 2026-12-03 ("by default the drawer should open the first
  tab of the list"; a switch under "Tab bar placement", off by default, for the main tab).
- **Decision:** every opening of the drawer shows the first tab of the list (the main tab where it is first, D-114).
  "Always open the main tab" (`drawer_open_on_main`, a creator key stored elsewhere, D-85) opens it on the main tab.
  Until round 33 the drawer opened on the tab shown last, the main tab after a start. Within an opening the tabs change
  as before.
- **Where:** `DrawerTabs.openingTab` (pure, tested), `AppsCustomizePagedView.syncTabs(opening)`, `DrawerTabsFragment`
  (the row under "Tab bar placement"), `1469b1327`.

### D-121 A liked heart's outline in the buttons' colour, its inside red
- **Status:** ACTIVE (the A55 and the 7862, 2026-12-03). **By:** the owner, 2026-12-03 ("the colour of the outline changes, the
  inside keeps the colour it has now for a liked track").
- **Decision:** "Widget text and button color" and "Horizontal bar text and button color" colour a liked heart's outline;
  its inside stays red. Without a colour the outline is white, as before; a heart not liked is tinted whole, as before; a
  skin's own picture without the layers is left as it is. Replaces the rule of 2026-11-27 (round 29: a liked heart kept
  its own colours whole).
- **Where:** `music_favorite_p` (a layer-list of `heart_fill` and `heart_outline`), `music_favorite_fill`,
  `HeartTint.viewTint` and `outlineTint` (pure, tested), `ViewTint.tintBackgroundLayer` (a filter on one layer of a
  mutated copy: the one exception to R2, because the view's tint is handed to every layer), `LauncherMusicWidget.tintHeart`,
  `05a5c7694`.

### D-122 "Fit the apps to their icons": the tiles as close as icons may stand
- **Status:** ACTIVE (the A55 and the 7862, 2026-12-03). **By:** the owner, 2026-12-03 ("it does practically nothing; make it do
  its job"; of the choices offered, "tight to the icons"); the rules by the assistant.
- **Decision:** a fitted tile is `BarCapacity.MIN_SLOT_PITCH` (1.25) times the icon, rounded up, and never wider than the
  user's width of the list over its icons; the list is as wide as its tiles and a pixel, never wider than the user's
  width. It applies also when the list shows all it has room for (then it gains less than a tile, sometimes nothing).
  The room goes to the music widget when it is shown, else to the date and the weather in proportion to their widths;
  with none of them shown the list is not fitted. The stored widths and the sliders do not change; the order screen's
  bar shows the user's widths, since its sliders store what they show.
- **Changes:** D-80 (a tile kept its width at the maximum, so a list showing all it had room for did not change), D-113
  (the room always went to the music, also a hidden one).
- **Where:** `WidgetBarPlan.fittedTilePx`, `fittedAppsShare`, `giveUpAppsRoom`, `fitHasTaker` (pure, tested),
  `WidgetBarLayout.fittedTilePx` and `barShares`, `AppListAdapter.applyTileMetrics`, `36964fac9`. Gone:
  `WidgetBarPlan.appsShare`, `BarCapacity.bottomTiles`.

### D-123 The widget list opens and closes an app without animation
- **Status:** ACTIVE (the A55 and the 7862, 2026-12-03). **By:** the owner, 2026-12-03 (rows flew in from the top over the rows
  above; of the choices offered, "without animation").
- **Decision:** the widget list has no item animator: an app's row opens and closes at once, as the bars' lists do. The
  tapped row stays where it was tapped (round 32).
- **Where:** `WidgetsListView` (`setItemAnimator(null)`), `44d7c3850`.

### D-124 The widget bar's rows in "Bars" only for what the bar shows
- **Status:** ACTIVE (the A55 and the 7862, 2026-12-03). **By:** the owner, 2026-12-03 ("Hide the album cover", "Buttons beside the
  title", "Buttons in one line" and "Title and artist arrangement" only with the music widget on the bar; "Fit the apps
  to their icons" only with apps on it).
- **Decision:** the four music rows are shown while the bar shows the music widget ("Buttons in one line" with the
  buttons beside the title as well); "Fit the apps to their icons" while it shows the apps list. Without the bar all of
  the bar's rows are hidden as before, and they come back for what it shows.
- **Where:** `WidgetBarRows` (pure, tested), `SettingsFragmentSecond.updateWidgetBarRows`, `0bd558a31`.

### D-125 The floating buttons reach the screen's edges, or a visible navigation bar's
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-12-03 (on the 7862 the buttons could not be put at
  the bottom of the screen; on the A55 they went onto the bottom bar by as much): "the bottom edge of a button may lie on
  the bottom edge of the screen, unless a system bar is visible there; then on the bar's top edge".
- **Decision:** a floating button lies anywhere in the real screen below the status bar, less the navigation bar on each
  side where that bar is visible (the bottom, and the side a phone's bar takes in landscape). The service's display
  metrics are not used for it: on Android 10 they leave out the bar's strip even when no bar is shown, from Android 15 on
  they hold the bars. The visible bar comes from the window metrics' insets from Android 11 on, and from the launcher's
  window below (the buttons show only over its panes) [A: that a hidden bar gives that window no inset on the 7862]. The
  button's size, the saved positions and the top below the status bar are unchanged.
- **Where:** `FabBounds` (pure, tested), `FabOverlayService.refreshBounds` (the log line "Floating buttons' area: ..."),
  `c71a99875`.

### D-126 The drawer's vertical list keeps the letter scroller's band free on both sides
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-12-03 (the fault: the scroll bar lies on the names
  of the icons, A55 and 7862); both sides by the assistant, in the plan the owner approved.
- **Decision:** the vertical list keeps the scroller's band free (the handle's reach from the edge and a gap, 15 of the
  scroller's dp: 42 px on the A55, about 47 px on the 7862) on its right and the same on its left, so the grid stays in
  the middle under the search bar and the tabs; a wider side of its own stays. The scroller's look does not change. The
  widget list keeps its own padding.
- **Where:** `ScrollerSize.BAND` and `sidePadding` (pure, tested), `LetterScroller.band`,
  `AppsVerticalView.setContentPadding`, `dc9153431`.

### D-127 A row of the drawer's vertical list is never lower than an icon with its name and the gap
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-12-03 (on the 7862 the icons ran into the names of
  the row above; "make larger gaps between the rows"; asked, the owner chose higher rows and a list that scrolls further
  over smaller icons, and the vertical list as the place).
- **Decision:** a row is the list's height over the rows of "App drawer: Rows" where that fits, and otherwise an icon with
  its name and the drawer's gap below it (`DrawerTopGeometry.gap`, the gap between the search bar, the tabs and the
  apps). Then fewer rows are in view and the list scrolls further; the icons keep their size. Where the rows fit, as on
  the A55, nothing changes. The horizontal pages are not touched.
- **Where:** `DrawerRows` (pure, tested), `AppsVerticalView.itemHeight` and `contentHeight` (the log line "Drawer rows:
  ..."), `ac7982612`.

## Added on 2026-12-03 (round 35: the item menu and the app's notifications)

### D-128 A long press on an item of the home screen opens a menu; a move hands over to the drag
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-12-03 (the task of round 35, points 1 and 2; asked
  in the session, the owner chose a new X for Remove); the window, the gate and the order of the sides by the assistant,
  in the plan the owner approved.
- **Decision:** a long press on an icon, a shortcut, a widget or a folder of a page (not in the overview, not in an open
  folder; the launcher's own elements have no long press) opens a menu instead of starting a drag.
  - **The gesture:** a move past the system's touch slop closes the menu and starts the drag as before (`DragController`
    is unchanged, so its own haptic comes too); a lift without a move keeps the menu, and a widget also gets its resize
    frame as after a drop in place; a tap outside the menu, Back, Home, a page move, the drawer, a folder, the overview,
    a new size or a new binding close it. A tap outside is eaten; a tap on a widget's resize handle starts the resize.
    The menu takes no touch while the finger that opened it is down, so an action and a drag never happen together.
  - **The place:** above, below, right or left of the item, the first side it fits on whole, else the side with the most
    room (and it scrolls). Above or below, the arrow points at the item's middle and the menu's edge lies on a line of
    the grid where one fits; at the side, the edge near the arrow lies on the grid line beyond the item. It stays in the
    safe area (the system bars and the cutout) and the arrow never leaves the panel's straight edge.
  - **The size:** half the screen's width in portrait, a quarter in landscape; at most half the safe area's height,
    then it scrolls with a scroll bar like the drawer's in `gray_medium`.
  - **The look:** the drawer's search field (`dark_surface`, a 1 dp `gray_medium` outline) with squarer corners (8 of
    the drawer's units against 24), an arrow 10 long on a base of 20; all text bold, the actions at 130 % and the
    notifications at 115 % of the grid icon's label, times the system's font scale; an icon on the left; lines of 90 %
    between rows, a 3 dp line of the full width above the notifications.
  - **The rows:** Remove always (the item leaves the home screen only, nothing is uninstalled; the same code as a drop
    on Remove); Widgets (D-130) and App info for an app, a shortcut or a widget whose package is known and not the
    launcher's; a folder has Remove only.
- **Where:** `ItemMenu`, `ItemMenuPlacement`, `ItemMenuSize`, `ItemMenuRows`, `MenuDragGate` (pure, tested),
  `ItemMenuContent`, `ItemMenuPanelDrawable`, `MenuScrollbar`, `DragLayer.armMenuDrag` / `handleMenuGesture`,
  `Launcher.openItemMenu` / `closeItemMenu` / `removeHomeItem`, `Workspace.removeHomeItemView`, `7b3507e17`,
  `7429d937d`.

### D-129 The app's notifications in the item menu and in a dialog, only with the badges
- **Status:** ACTIVE (not tried on a device; transfers in progress: D-179). **By:** the owner, 2026-12-03 (points 3 to 6; asked in the session: with the
  badges off the menu shows no notifications, and the new switch is dimmed with the other badge rows); the cancel of a
  group's emptied summary, the dim of 0.6 and the snapshot in the badges' model by the assistant, in the plan the owner
  approved.
- **Decision:**
  - **The section** of the menu is shown for an app, a shortcut or a widget (never a folder) while the badges and
    "Notifications in popup menu" (`badges_popup_notifications`, on by default, the last row of the badge screen) are
    on and the app has notifications. "Notifications: N" has the badge's number; under it the two newest notifications
    (by their post time), the rows the badge counts (no group summary, nothing ongoing or of a channel without badges).
    The section follows the notifications while the menu is open. A tap on one opens the dialog.
  - **The dialog:** 90 % of the screen's width, its top the safe area's top plus 5 % of the shorter side, at least half
    and at most 70 % of the safe area tall; the app's name on top, every notification, "Clear" at the bottom right in
    the accent; only the list scrolls; a tap outside or Back closes it; it follows new and removed notifications, and
    what the user took away stays out until the system has dropped it.
  - **A tap** reads the notification again and sends its content intent with the launcher's permission to start an
    activity (as a widget's configuration); only when that worked does the dialog close, and then a notification with
    `FLAG_AUTO_CANCEL` is taken away. One that has gone leaves the list; one without an intent does nothing.
  - **A swipe to the right** takes away a notification that can be cleared; one that cannot does not move. **"Clear"**
    takes away every one that can be cleared and closes the dialog. Both also take a group's summary that none of its
    members would keep, as the system's panel does.
  - **Android:** the launcher's one listener service, every call to it on the badges' model's thread; no request for a
    permission; without the service (access revoked, not connected) there is no section, the dialog is empty and
    nothing fails; no notification's content is logged or written anywhere, it lives in memory only.
- **Where:** `AppNotifications`, `NotificationText`, `DismissedKeys`, `NotificationClick` (pure, tested),
  `NotificationExtras`, `BadgeModel` (snapshot, listeners, `withService`, `onListenerDisconnected`),
  `ItemMenuContent.addNotifications`, `NotificationsDialog`, `NotificationsPanel`, `NotificationActions`,
  `Keys.BADGES_POPUP_NOTIFICATIONS`, `NotificationBadgesFragment.BELOW`, `024a98bde`, `431098f4f`, `a9fad4002`,
  `d3260aa3f`, `d1261b23b`.

### D-130 The menu's Widgets opens the app's row at the top of the whole widget list
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-12-03 (asked in the session: the whole list with
  the app's row open at the top, not a picker of the app's widgets alone).
- **Decision:** Widgets opens the drawer on the widget list with the search empty and the app's row open, scrolled to
  the top. The row is offered only when the list has the app (widgets or shortcuts); until the list has been loaded
  after a start it is not offered and the load is started. When the list is still being filled, the app waits until it
  is there; leaving the drawer forgets it.
- **Where:** `WidgetsListView.openApp`, `AppsCustomizePagedView.offersWidgets` / `openWidgetsOf`,
  `Launcher.showWidgetsFor`, `21d1b5d6a`.

## Added on 2026-12-10 (round 36: the drawer, PiP and the stock layout)

### D-131 The home screen reads every setting of the creator through one gate (`HomePrefs`)
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-12-09 ("harden the logic so that no setting of the
  creator touches the standard screen": "Auto-hide horizontal bar" left on hid the bar's apps in "Stock layout"); the
  means by the assistant, in the plan the owner approved. Extends D-85.
- **Decision:** the code of the home screen (its bars, PiPs, widgets, wake and the services that draw on it) takes the
  preferences only from `HomePrefs.of(context)`, never from `PreferenceManager`. With "Stock layout" on, every key of
  `CreatorKeys` (the PiP rows stored as `app:key` too) reads as the default the caller passes; listeners get the gated
  view; `edit()` and `getAll()` are the stored preferences'. The screens that edit the settings read what is stored.
  Nothing stored changes and nothing is migrated; with the creator on, nothing differs. `HomePrefsSitesTest` fails on a
  raw read anywhere else, unless the file is on its list with a reason.
- **Where:** `HomePrefs`, `CreatorPrefs.ignores`, `CreatorKeys`, `HomePrefsTest`, `HomePrefsSitesTest`,
  `HorizontalBarPlacement` (auto-hide masked by the user layout), `d6674e7`, `41c2ded`.

### D-132 The home screen goes at once when the drawer opens
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-12-09 ("the opening runs an animation that hides
  the home screen, which looks ugly: remove it, by the button and by the swipe up"). Changes D-109 (round 33).
- **Decision:** the drawer's opening, by the button or the swipe up, hides the home screen in its first frame: the
  pages' change to the drawer's state without zoom or fade, the hotseat at once, the horizontal bar's window parked
  without waiting for the page's frame, the edge handle without its fade, the vertical bar's window at alpha 0 without
  touch from the transition's start (parked at its end as before, D-109). The drawer keeps its own way in (zoom and
  fade from the button, the slide from a swipe) and starts without the 100 ms stagger. "Without an animation" means at
  once: the drawer's background is transparent, so the home screen must not stay under it.
- **Where:** `Launcher.showAppsCustomizeHelper` / `showAllApps`, `Workspace.onLauncherTransitionPrepare` /
  `parkPersistentOverlay`, `PersistentBarWindow.ALPHA_DRAWER_COMING` / `parkWaitsForPage`, `63cd78b`.
- **Changed by D-146 (2026-12-15) for a swipe and the finger:** an opening by a swipe up or under the finger leaves
  the home screen, its hotseat and its bars where they are until the drawer is in (with the finger, until the lift);
  the drawer slides over them in an overlay window and darkens them. The drawer's button opens as above.

### D-133 A swipe down reveals the home screen with the drawer's slide
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-12-09 ("the horizontal bar is seen from the start
  of the close; it may load in the background, but must come into view with the animation's progress").
- **Decision:** while the drawer slides down (a swipe down, 260 ms, no stagger), the pages, the hotseat, the page
  indicator and the bars' windows (on every page, the vertical one) are seen as far as the drawer has gone
  (`PersistentBarWindow.drawerReveal`), and the windows take no touch; a window activated meanwhile takes that alpha.
  The end, a cut one too, gives everything its whole alpha and touch. The close's set has one property animator per
  view (`DrawerTransition`): two on the workspace never let it end, the drawer stayed VISIBLE and every PiP start was
  skipped ("allApps=true"). A deadline of the slide plus 500 ms ends a set that did not end. Back and the drawer's
  button close as before.
- **Where:** `Launcher.hideAppsCustomizeHelper` / `revealHomeWithDrawer`, `Workspace.drawerLeaving` /
  `drawerLeavingStep`, `DrawerTransition`, `af08fa2`, `4f23bcc`.
- **Changed by D-146 (2026-12-15) for a swipe and the finger:** a close by a swipe down brings the home screen and
  its bars back whole as soon as the overlay window carries the drawer (a frame or two after the start), under it,
  not with the drawer's way; the reveal above stays for those frames and for a close the overlay cannot carry. Back
  and the drawer's button close as above.

### D-134 No PiP pane while any of the drawer is seen; one start once it is gone
- **Status:** ACTIVE (not tried on a device). **By:** the owner, 2026-12-09 (a PiP over the drawer opened soon after the
  home screen came; the other way round, sometimes no PiP on the home screen; the A55's log); the rules by the
  assistant, in the plan the owner approved. Touches the 7862's pinned PiP: the task is about it.
- **Decision:** `DrawerPipGate` is shut on the main thread at the first moment of the drawer's opening and opened when
  the drawer is wholly gone. Every way a pane starts asks it at its last moment, on its own thread: the launcher's check
  after its delay (`PipStartRule`, forced starts included), `openPip`, `openMultiplePips`, each pane of a set, the single
  and dual panes right before `startActivity`, the pinned PiP, the watchdog. The panes are marked as up only by a start
  that no opening crossed, in one step with the opening (`markIfStillWanted`). A close to the home screen starts the
  panes once when the drawer is gone (`PipStartRule.startsAfterDrawer`; a home press from the drawer and a recreated
  launcher start them themselves). A drag out of the drawer keeps the gate shut until the drawer's close. The home
  screen shown without the drawer never keeps it shut (`settle`, in `onResume`).
- **Where:** `DrawerPipGate`, `PipStartRule`, `DrawerPipGateTest`, `LauncherPipStarter`, `Launcher.showAllApps` /
  `onDrawerGone`, `WindowUtil`, `WindowHostSinglePane` / `WindowHostDualPane.startNow`, `5a650d7`, `6b580d6`.
- **Changed in round 37 (2026-12-10, the owner's A55 log: a quick open and close of the drawer still kept the panes
  away):** the start after the close no longer waits for a rebuild of the pages. `isRecreateActive`, set by a return
  from the settings with a pending update, stays on until the next `onResume`, so every close skipped its start and the
  panes never came back (KI-66). A start that meets one of a real rebuild is coalesced by `LauncherPipStarter.initPip`
  or refused by `WindowUtil.openPip`'s lock. And a close cut by an opening (the opening cancels the close's animation,
  whose end came after the opening had shut the gate) no longer opens the gate: `hideAppsCustomizeHelper` takes the
  gate's count of openings at its start, `DrawerPipGate.closedSince` opens it only if none came since. `5912e2f`,
  `6f1911c`. The owner confirmed round 37, 2026-12-10 ("all the changes work").
- **Changed by D-146 (2026-12-15) for a swipe and the finger:** the gate still shuts at the opening's start, but
  the panes that are up stay under the drawer until the opening's end (with the finger, until the lift), and an
  opening taken back leaves them running: its close starts none. A close by a swipe starts the panes at its start,
  under the overlay window, not once the drawer is gone. With FYT's pinned PiP (the 7862), which nothing of the
  launcher can cover, all of the above stays as it was.

### D-135 The drawer's badges above everything in the drawer, from one layer; room above the vertical list
- **Status:** ACTIVE (the owner confirmed it, 2026-12-10: "all the changes work"). **By:** the owner, 2026-12-10 ("the
  badges are cut in the drawer's top row, in both scrolling directions; the vertical one needs a little more distance
  from the top, with or without the search bar or the tabs above it; draw the badges above the other elements"; asked
  what "above" meant, the owner chose "above everything"); the way (a layer) by the assistant, in the plan the owner
  approved.
- **Decision:** the badges of the drawer's icons are drawn by one view, `DrawerBadgeLayer`, the drawer's last child:
  above the icons, their names, the search bar and the tabs. Each icon keeps its badge's look and room; the layer
  draws it with the icon's own place, scale and fade. A badge shows while the top of its icon's picture is in the
  content, so a row scrolled under the search bar or the tabs leaves none above them; it may stand above the content and
  is cut at the content's sides and bottom (`DrawerBadgeRules`). The vertical list's top padding grows by the farthest
  a badge stands above its icon and 1 dp, none with the badges off, the same with and without the search bar or the
  tabs (`DrawerBadgeRoom`); the horizontal drawer's layout is unchanged ("for the horizontal one it looks good").
  Badges outside the drawer (home screen, folders, bars) are drawn as before.
- **Where:** `DrawerBadgeLayer`, `DrawerBadgeRules`, `DrawerBadgeRoom`, `PagedViewIcon.drawBadgeInLayer`,
  `AppsCustomizePagedView.syncVertical`, `apps_customize_pane.xml`, `f4b2e93`, `7a7d8ee`.

### D-136 The horizontal drawer's pages move only with a sideways swipe
- **Status:** ACTIVE (the owner confirmed it, 2026-12-10: "all the changes work"). **By:** the owner, 2026-12-10
  ("with the horizontal scrolling direction a swipe up or down also moves the apps sideways; separate them so that it
  works as in the vertical one").
- **Decision:** each touch on the pages goes one way, decided when the finger leaves the touch slop and kept to the
  touch's end (`DrawerAxisLock`): sideways when the way is clearly more sideways than up or down (more than twice, the
  vertical list's rule for its tabs, `DrawerTabGeometry.sideways`), otherwise up or down; a slant of 45 degrees is up
  or down. Only a sideways touch moves the pages and may change the tab past their end; only a touch up or down may
  close the drawer (`DrawerSwipeDismiss`). A pager that took the touch at its start, while its pages still settled,
  gets one cancel (its pages snap back) and nothing more of that touch.
- **Where:** `DrawerAxisLock`, `AppsCustomizePagedView.dispatchTouchEvent` / `determineScrollingStart`, `1ccce79`.

## Added on 2026-12-14 (the owner's requests after `dad0684`)

### D-137 "Stock layout" gets the basic look only
- **Status:** ACTIVE (not tried on a device, KI-69; the OpenWeather key's row is in the creator's "Bars" since D-177). **By:** the owner, 2026-12-14 ("Icon appearance, popup menu,
  Notification badges, Own OpenWeather API key should be invisible and their function unavailable for "Stock layout",
  so that "Stock layout" gets only the basic look").
- **Decision:** with "Stock layout" the first settings screen hides those four rows, and the launcher applies none of
  their stored values: the icons have no icon pack, no themed icons and no shape, also on the bars; the popup menu has
  its default colour, radius and actions; there are no badges, on any view and in the item menu; the weather uses the
  built-in key. The values stay stored and come back with "User layout". This widens D-85 (and D-131) from the creator's
  keys to these rows of the first screen; it does not change the badges' own screen, which the hidden row opens.
- **Where:** `CreatorKeys.FIRST_SCREEN` (read through `CreatorPrefs`/`HomePrefs`), `BadgeStyle.enabled`,
  `settings/StockLayoutRows`, `c351c6f`.
- **Widened later the same day** (the owner: "Own names and icons from Edit shortcut should also be off in Stock
  layout"): the names and pictures chosen in the shortcut editor (`shortcut_style_<id>_…`, `drawer_style_<component>_…`)
  are not applied with "Stock layout", and the item menu offers no "Edit shortcut" then (an edit there would not show).
  They stay stored and come back with "User layout". **Where:** `CreatorKeys.ITEM_STYLE_PREFIXES`,
  `ItemMenu.actionsFor`, `d3f1304`.

### D-138 "Restart launcher" asks first and starts the process anew
- **Status:** ACTIVE (not tried on a device, KI-69). **By:** the owner, 2026-12-14 ("Restart launcher does not turn PiP
  back on. The option should kill the launcher's process and restart it. Before that a dialog should ask the user to
  confirm").
- **Decision:** the row asks in a dialog; after OK the launcher is brought to the front, the settings close, every
  preference file is written (`commit()` on a thread of its own) and the process ends; the system starts it again as
  the activity in front. `recreate()` is no longer used for it, since it kept the process and what the process set up
  once (the PiP panes) did not come back.
- **Where:** `settings/LauncherRestart`, `SettingsActivity.onDestroy`, `LayoutSettings.confirmRestart`, `59e50fe`.

### D-139 "Reshape legacy icons", on by default; a free-standing logo on a colour that matches it
- **Status:** ACTIVE (not tried on a device, KI-70). **By:** the owner, 2026-12-14 (a screenshot of a row "Reshape
  legacy icons: Reshape or add a background to make all icons match", "so that legacy icons can get a background that
  matches them"; "the icon shape is not applied after editing them"); the default and the colours are the assistant's.
- **Decision:** a switch in "Icon appearance", below the bars' two switches. On: every icon takes the chosen shape, and
  a free-standing logo sits on a pale tint of its own main hue (a dark tint when the logo is too light for the pale
  one), not on white. Off: a legacy icon (an app's picture that is not adaptive) is drawn as it is; adaptive icons always
  take the shape. The pictures chosen in "Edit shortcut" take the shape too. **On by default** (the assistant's
  choice): the shape reached every icon before the switch existed, so nothing changes for a user who chose one. The
  row is a switch like every row of the app (it has no check boxes).
- **Where:** `LegacyIcons`, `Keys.ICON_RESHAPE_LEGACY` (in `CreatorKeys.FIRST_SCREEN`), `IconShapeFit.matching`,
  `IconCache.isLegacy`, `AppIconDiskCache` format 3, `BarIconImage.shapeOf`, `ShortcutEditor.drawable`, `1b9231c`,
  `4c13f70`.

### D-140 "Show notification bar" off: a full-screen home, the bar with the first swipe; both bars may be transparent
- **Status:** ACTIVE (not tried on a device, KI-70). **By:** the owner, 2026-12-14 ("with Show notification bar off the
  launcher's layout should be full screen, the first swipe down brings the system bar and only the second one the
  notifications"; "Transparent status bar should work with Show notification bar off too"; "Transparent navigation bar
  does nothing").
- **Decision:** the bar is no longer hidden with FLAG_FULLSCREEN (from Android 12 one swipe over it opened the
  notifications). From Android 11 the launcher hides it with transient bars: the system shows it over the page for a
  few seconds and draws it itself. Up to Android 10 the swipe shows a real bar in the window's colours, which the
  launcher hides again 3 s later while it has the focus. The page keeps no room at the top then, also where a camera
  cutout is, and does not move when the bar comes. "Transparent status bar" no longer depends on "Show notification
  bar"; "Transparent navigation bar" works without the theme's translucent flag and the system's contrast scrim. The
  defaults leave the window as it was.
- **Where:** `SystemBars`, `SystemBarRules`, `DragLayer.setStatusBarHidden`, `Launcher.applySystemBarSettings`,
  `LayoutSettings` ("system_bars"), `071ae68`.
- **Changed later the same night** (the owner: "Transparent status bar works only if the status bar is not hidden. It
  should work always when the option is checked"; "the swipe down that brings the status bar also works as a tap and
  opens the apps on its way"): with "Transparent status bar" on, the transient bar a swipe brings from Android 11 is
  turned into the window's own bar, transparent, hidden again 3 s later like the bar up to Android 10 (the window asks
  for the bar shown when a transient bar has taken the control of the status bar while the window keeps the focus).
  A swipe down from the top edge while the bar is hidden is no touch of the launcher's views: they get ACTION_CANCEL
  once it moves down past the slop before the long press timeout (`TopEdgeSwipe`). **Where:** `SystemBars`
  (`onStatusBarControl`, `checkTransient`), `SystemBarRules.ownBarForSwipe`, `TopEdgeSwipe`,
  `Launcher.dispatchTouchEvent`, `BarSwipeFrame`, `VerticalBarWindow`, `1c36394`, `85804c4`.
- **Changed after the test of `6dd6598` (D-144):** the bar a swipe brings stays the user's time (3 to 15 s, 3 s unless
  moved), and from Android 11 it is taken over as the window's own whatever "Transparent status bar" says; the second
  swipe down, the surface under the bar and the settings are in D-144.
- **Found 2026-12-15 (the A55, KI-71) [V in Android 16's framework code]:** the takeover above never happened from
  Android 11. While a transient bar is shown the focused window keeps a fake control of the status bar, so it never
  hears that it lost it; "Transparent status bar" with the bar hidden did not work on a phone either. Since `6a8d335` the
  window shows the bar itself the moment it sees the swipe down from the top edge (`StatusBarPeek.onEdgeSwipe`).

### D-141 On FYT units the new screens, the shortcut editor and the item menu are the size of the other settings
- **Status:** ACTIVE (not tried on a device, KI-70). **By:** the owner, 2026-12-14 ("Icon appearance, popup menu, grid,
  System bars, edit shortcut, the context menu and basically every other new screen are huge on the 2000x1200 screen.
  They should be the same size as the other settings windows").
- **Decision:** on FYT units these screens keep the unit's own density, as every other screen of the settings does
  (`ScreenScale`: "FYT units keep their own density"). `dad0684` had given them the reference phone's proportions on
  FYT units too, which made them 1.5 to 2 times as large there. Away from FYT units they keep the reference phone's
  proportions as before.
- **Where:** `LayoutSettings` (the settings' own context), `ScreenScale.shortcutConfiguration` (null on FYT units),
  `ScreenScale.referenceDensity` (the screen's own density on FYT units: `ItemMenuContent.dp`, `PopupAppearance`,
  `NotificationsPanel`), `ItemMenuSize.labelPx`, `c58f592`.
- **Changed the same night (the owner: "in the context menu on the 2000x1200 screen the text should not be larger than
  in the settings, it is too large now. It looks good on the A55; change nothing for such screens"):** on FYT units
  the item menu's actions are at most a settings row's title, 16 sp (`ItemMenuSize.fytLabelCap`: 24 px instead of
  36.4 px on the 7862), and its notifications 115/130 of that, about a row's summary. The same rule holds in the "Popup
  menu" preview and the notifications' dialog, which take `labelPx` too. Away from FYT units nothing changes
  (`ItemMenuContent.labelPx`, `9b451d7`).
- **Changed 2026-12-15** (the owner: "in the context menu on 2000x1200 screens make the text 30 % larger than it is set
  now after all"): on a screen of 2000 x 1200 real pixels, in either orientation and on any device, the label the
  menu's texts are shares of is 1.3 times as large (`ItemMenuSize.screenTextScale`): on the 7862 the actions 31.2 px
  instead of 24 px. The "Popup menu" preview and the notifications' dialog grow with it; other screen sizes, the A55's
  among them, do not change (`88404bc`).

### D-142 "Lock screen" as the double tap's action only after "Allow screen lock" and its warning
- **Status:** ACTIVE for the switch and its warning (not tried on a device, KI-70); "Double-tap action" is SUPERSEDED by D-201
  (2026-12-23): "Screen lock" is on the list of every gesture and asks with the same warning when it is chosen. **By:** the
  owner, 2026-12-14, late night ("Lock screen should be guarded by a boolean, false by default: some devices such as FYT may
  have no physical buttons").
- **Decision:**
  - "Double-tap action" offers "Lock screen" only while "Allow screen lock" is on (`Keys.DOUBLE_TAP_LOCK_ALLOWED`,
    `double_tap_lock_allowed`, off by default); off, it offers "None" and "Turn off screen".
  - The switch is the first row of "Screen lock method". Each time it is turned on, a warning comes first (on devices
    without physical buttons the screen may not come on again after a lock); "Cancel" leaves it off.
  - Turned off while "Lock screen" is the double tap's action, the action becomes "None".
  - The two ways to lock (accessibility, device administrator) are in their own category, "Lock permission", greyed
    while the switch is off.
  - An install that already locked with a double tap keeps doing so while the switch was never stored (nothing is
    written for it), so that an update does not undo the user's choice (D-28).
- **Where:** `DoubleTapActions.lockAllowed`, `GestureSettings.withoutLock`, `GestureSetup.lockWarning`,
  `LayoutSettings.lockMethod`, `8a4bc77`, `44e0f20e`.
- **Changed after the test of `6dd6598`** (the owner: "choosing Lock screen in Double-tap action takes me to Screen lock
  method; remove that"): choosing "Lock screen" opens no other page; a double tap with no working method still says so
  in a message (`SettingsFragmentSecond.bindDoubleTap`, `3ea4305`). With "Allow screen lock" off, the whole rows of the
  two methods are greyed, not only their summaries (`LayoutSettings` takes `DimmingPreferenceAdapter`, `3f26aea`).

### D-143 "Double tap to wake": Settings.Secure double_tap_to_wake, on by default on FYT units only
- **Status:** ACTIVE (not tried on a device, KI-70). **By:** the owner, 2026-12-14, late night (a switch in "Screen lock
  method" that wakes the switched-off screen with a double tap, through the system's permission, root and Shizuku in
  that order; "by unlocking I do not mean skipping the PIN or fingerprint, just turning on the locked, switched-off
  screen"). The owner's answers: "always on FYT devices; on the others the boolean is off by default and only the
  user can change it"; the manual grant on the launcher's own screen; on a device that cannot do it, the row greyed with
  a note.
- **What the frameworks allow** (`archive/decompiled/7862|7870`, read 2026-12-14): with the screen off the launcher
  gets no touch, so only the system can wake it.
  - **Used:** AOSP's `Settings.Secure double_tap_to_wake`. `PowerManagerService` watches it and tells the power HAL
    (7862: `nativeSetFeature(POWER_FEATURE_DOUBLE_TAP_TO_WAKE)`, 7870: `nativeSetPowerMode(Mode.DOUBLE_TAP_TO_WAKE)`),
    only where the framework's `config_supportDoubleTapWake` is set. Whether the units' HAL does it is [U].
  - **Not the launcher's to change:** a touch screen that wakes on every touch (`touch.wake` of its input device
    configuration, `interceptMotionBeforeQueueingNonInteractive`); the gestures the 7862 forwards to `com.syu.ms`
    while asleep (`sendToSyuServiceAudioInformation(7, …)`, handled in `com.syu.ms`, see D-220);
    `wake_gesture_enabled` (a sensor's wake gesture, not a double tap). The FYT black screen ("Turn off screen") ends
    with a touch anyway.
- **Decision:**
  - `Keys.DOUBLE_TAP_WAKE` (`double_tap_wake`), unset: on for a FYT unit and applied at the start with no step of the
    user. **This is the owner's exception to D-29, for FYT units only.** Anywhere else it is off and only the user
    turns it on.
  - The setting is written in the owner's order: the launcher's own `WRITE_SECURE_SETTINGS` (the system's uid on a FYT
    unit, or granted for good with `pm grant`), root (the VDHost daemon's `setDoubleTapWake`, or `su`), Shizuku (the
    same host call). At the start, when a host attaches, on the switch, on showing "Screen lock method" and after a
    grant; always on `DoubleTapWake`'s own thread.
  - Only "1" is written. Turned off, the value from before is put back, and only while the setting is still the
    launcher's "1" (`double_tap_wake_written`, `double_tap_wake_original`; D-28). A value someone else changed later is
    left alone and the switch goes off with it; on a FYT unit it is written again.
  - The row: greyed with a note without `config_supportDoubleTapWake`; without a way to write, off, and a tap opens
    "Double tap to wake permission" (Shizuku, root, or the ADB command, which a tap copies); with Shizuku installed and
    no grant for good, a note that Shizuku may stop and a tap that opens the same page, while the switch still switches.
  - `WRITE_SECURE_SETTINGS` is asked for in the standard flavor's manifest only: the system flavor runs as
    `android.uid.system`, which has it anyway, and a new privileged permission in the APK of `/oem/priv-app` could stop
    the unit from booting where the privapp allowlist is enforced (`PermissionManagerService.grantSignaturePermission`
    of the 7862; whether the 7862 enforces it is [U]).
- **Checked 2026-12-15** (the owner: the row says "not supported" on the A55 and the 7862; "check that this is right").
  It is, for this setting [V in the 7862's framework code; A for the A55]: the 7862's `PowerManagerService` acts on
  `double_tap_to_wake` only where `config_supportDoubleTapWake` is true, and on this unit it is not, so writing the
  setting would change nothing. A Samsung phone has the config off too and wakes on a double tap by its own switch
  ("Double tap to turn on screen", [A] Settings.System `double_tab_to_wake_up`), which the launcher does not write. The
  7862's own wake gestures go to `com.syu.ms` (its code came into the archive later: D-220). Nothing changed but the log, which
  now says whether the config is absent or false and what Samsung's switch holds (`DoubleTapWake`, `3233066`). Whether to
  open Samsung's own page from the greyed row, or write its switch through Shizuku, waits for the owner.
- **Where:** `DoubleTapWakePlan` (plain Java), `DoubleTapWake`, `settings/DoubleTapWakePreference`,
  `LayoutSettings` (`lockMethod`, `wakeGrant`), `SecureSettingsPolicy` and the host calls `setDoubleTapWake`,
  `grantSecureSettings` (no protocol version raised), `app/src/standard/AndroidManifest.xml`, `25c2f2f`, `6dd6598`.

### D-144 A hidden status bar: the second swipe down for the notifications, the user's time, a surface under it, the settings too
- **Status:** ACTIVE (not tried on a device, KI-71). **By:** the owner, 2026-12-14, after the test of `6dd6598` ("a single
  swipe down very often brings not only the status bar but the notifications too: the second swipe down should clearly
  show the notifications"; "hide the shown status bar after a time the user sets: a slider in System bars like the one
  under Auto-hide horizontal bar"; "under the shown status bar an invisible surface two status bars high that reacts
  only to a swipe up and lets the other gestures and taps through, as the one of the Auto-hide handle; a swipe up on
  the status bar and on that surface hides the status bar"; "the surface should also take a swipe down and open the
  notifications, still the second swipe down"; "Show notification bar off should work in the settings too, above all
  in the screen creator, where the bar takes the room"; "the System bars screen should look like the other settings
  screens"). The owner's answers: the settings as on the home screen; the slider 3 to 15 s, 3 s by default; two
  categories, "Status bar" and "Navigation bar".
- **Decision** (only with "Show notification bar" off; with the bar shown, the default, nothing changes on any device):
  - The first swipe down shows the bar only: from the top edge the system shows it, elsewhere on the home screen
    "Swipe down for notifications" does (`SystemBarRules.downSwipe`). The notifications come with the second swipe down,
    while the bar is shown. [A] the cause of the bar and the notifications in one swipe: a swipe that began just under
    the system's edge went to the home screen's gesture, which opened the notifications (and with them the bar).
  - A bar shown for a while ("peek") is the window's own: from Android 11 the system's transient bar is taken over
    whatever "Transparent status bar" says (D-140 changed), so that it stays the user's time, not the system's. Since
    `6a8d335` (2026-12-15) the window takes it the moment its own watcher (`TopEdgeSwipe`) sees the swipe down from the
    top edge (`StatusBarPeek.onEdgeSwipe`): waiting to hear the transient bar never worked, as the window keeps a fake
    control of the status bar while one is shown [V in Android 16's framework code], so there was no surface.
  - It goes after the seconds of the slider under "Show notification bar" (`Keys.STATUS_BAR_HIDE_TIMEOUT`,
    `status_bar_hide_timeout`, 3 to 15, 3 by default; a creator key, so "Stock layout" has 3 s), counted from when it
    came and from when the window got the focus back.
  - Under it, from the top of the screen to three bars' height (the bar and two bars under it), lies a surface: a swipe
    up hides the bar at once, a swipe down opens the notifications, whatever "Swipe down for notifications" says; a tap,
    a long press and a sideways swipe go on to what is under it at once (nothing is held back; the views get
    ACTION_CANCEL only once the swipe is recognised, as with `TopEdgeSwipe`).
  - A swipe up over the bar itself hides it only where the launcher may monitor input (system privileges, Android 10 and
    later: the FYT units, KI-71); a swipe down over the bar stays the system's (the notifications).
  - The settings do the same with their own window (read through `CreatorPrefs`, applied at once when "System bars"
    changes); their pages keep no room for the hidden bar, so the screen creator has the whole height.
  - "System bars" has two categories: "Status bar" ("Show notification bar", the slider while it is off, "Transparent
    status bar") and "Navigation bar" ("Transparent navigation bar").
  - **Added 2026-12-15, after the owner's A55 test (KI-71):** "as on the home screen" holds for a camera cutout too.
    While the bar is hidden the settings keep no room at the top for a cutout there either (the content's insets, the
    screen creator's padding), as the home screen's page (D-140), and their window is laid out into the short edges
    then. A phone's page keeps the room AppCompat's action bar keeps above itself, and an open page follows it. The
    surface's bar is the bar's real height in the window (`StatusBarPeek.barHeight`), not the status_bar_height
    dimension, which a bar that clears a cutout exceeds.
  - **Added 2026-12-15, after the owner's tests of `6a8d335` on the A55 and the 7862** (the time did not hold, the top
    of the page took no touch once the bar was gone, the creator's rectangles did not line up above a bar at the
    bottom):
    - the user's time is the bar's: a resume of the launcher or a new attach within it does not end the peek
      (`StatusBarPeek.setHidden`/`attach`), and the bar waits for the window's focus only where the window had it while
      the bar was shown (`SystemBarRules.rehide`: a FYT unit's pinned PiP keeps the focus away for good) (`ef56509`);
    - on FYT units the strip of "Swipe detection for status bar" (`StatusBarSwipeDetector`, a system window that takes
      every touch in it) does not run while the bar is hidden: it lay over the top of the page (`4dfde68`);
    - the home screen counts the horizontal bar on the box the creator measures: no room of the hidden bar is taken off
      the screen (`HorizontalBarDimensions.pageStatusBarHeight`, `2313edf`).
- **Where:** `StatusBarPeek` (the rules in its Javadoc), `SystemBars`, `SystemBarRules` (`hideDelayMs`, `downSwipe`,
  `ownBarForSwipe`), `TopEdgeSwipe` (the surface, `firedAction`), `StatusBarMonitorTracker`, `EdgeSwipeMonitor` (a
  `Judge`), `HomeGestures`, `Launcher` (`topSurfaceBottom`, `onTopGesture`; `onSurfaceSwipe` until `31ba16f`), `BarSwipeFrame`, `VerticalBarWindow`,
  `settings/SettingsStatusBar`, `SettingsActivity` (`dispatchTouchEvent`, `statusBarRoom`), `LayoutSettings.systemBars`,
  `AutoHideSeekBarPreference`, `ec69815`, `2bd0c13`, `bb2f960`, `7bc4305`; after the A55 test
  `SettingsStatusBar.contentTop`/`creatorRoom`, `SettingsActivity.followTopRoom`, `TopEdgeSwipe.barHeight`, `faea67f`,
  `82dbc99`; `StatusBarPeek.onEdgeSwipe`/`onTopSwipe`, `6a8d335`.
- **Added 2026-12-15, after the owner's A55 test of `ef56509` … `3233066`** (the time works, the creator's rectangles line
  up; "the transparent overlay of the Auto-hide handle lies above everything, the PiP screens included: the surface
  under the shown bar works beside a PiP pane, not over one"; "the bar must hide by itself on the return from apps that
  show it"; the owner's answer: at once):
  - **The surface above the panes.** While the bar is shown for a while and no input monitor watches it, the home
    screen lays a small window over each PiP pane's part within the surface (`StatusBarSurfaceWindows`, the layer
    `STATUS_BAR_SURFACE`, above the panes, as the Auto-hide handle's window): a swipe up or down there is the surface's,
    every other event goes on at once, live, to the window under the finger (`TouchHandOn`, shared with the handle).
    Only over the panes, not the whole width: the launcher's own windows watch the rest as before. On the FYT units the
    input monitor watches instead, now while the launcher is on the screen, focused or not (the pinned PiP keeps the
    focus away) (`a5c889d`).
  - **The return.** Back on the home screen after a stop of 600 ms or more, the bar shown before is no longer shown, and
    from Android 11 the window asks for the hidden bar again at its first focus or control (show and hide in one
    frame). A FYT unit's own stop and start at a wake (~80 ms) keeps a bar within its time. Up to Android 10 only the
    shown bar ends (`899c60c`). [A] why the A55 kept the bar: the log says what the window saw first.

### D-145 The status bar and the app drawer move with the finger; the finger may take them back in the same touch
- **Status:** ACTIVE (not tried on a device, KI-72). **By:** the owner, 2026-12-15, after the A55 test of `ef56509` …
  `3233066`: "smooth out the bar's animation for the gestures: without lifting the finger the user should bring the
  bar out and hide it by a swipe down and up as fast as the finger moves; the standard animation goes on once the
  finger is lifted. The same for the app drawer." The owner's answer for the drawer: it follows the finger as it opens
  and as a swipe down closes it, and "a finger not lifted that swipes up again brings the drawer back to its place
  (still open) with a nice animation".
- **Decision:**
  - **The status bar** the user hides (D-140), from Android 11: one to one with the finger, its height for its height,
    both ways in one gesture (`StatusBarDrag`, `controlWindowInsetsAnimation`). At the lift it settles shown or hidden
    by a fling, else from the half way (`SwipeFollow`), in its share of 250 ms. It follows the home screen's swipe down
    that brings it (from the move that makes it a swipe), the swipe down from the top edge and the swipe up over the
    surface under it in every window that watches them, and the FYT input monitor's swipe up on Android 11 and later.
    A swipe that a move back undid leaves the bar where it was and opens nothing: the notifications stay the second
    swipe down's (D-144). Where the window has no control of the bar or loses it (the system's transient bar, a
    dialog), the bar comes or goes at once, as before. Android 10 (the 7862) has no such controller: it keeps the
    system's animation.
  - **The app drawer:** from the move that makes the home screen's touch a swipe up ("Swipe up to open the app
    drawer"), and from the move past the slop of a swipe down with its list at the top, its top follows the finger one
    to one (`DrawerDrag`). The drawer's own opening and closing from a swipe do the work, their animations held and
    moved by the finger, so the state changes come as before: the home screen goes at once under the drawer coming up
    (D-132 kept: the plan had it fade with the progress; the drawer's background is transparent, so it would show the
    home screen through it) and comes back with the drawer's progress as it goes down (D-133). At the lift the
    gesture's own rule decides, as before the change (`HomeGesture.classify` up, `DrawerSwipeDismiss.isDownSwipe`
    down), unless the finger flung it back at the end (`SwipeFollow.completes`); else the drawer goes back to where it
    was, open or closed, decelerating. A drawer brought back keeps its tab and its search. Where the drawer cannot
    follow, the swipe does what it did before.
- **Where:** `SwipeFollow`, `StatusBarDrag`, `StatusBarPeek.onTopGesture`, `Launcher.onTopGesture`/`followStatusBar`,
  `HomeGestures` (`Moves`), `DrawerDrag`, `Launcher` (`beginAllAppsDrag`, `beginAllAppsCloseDrag`, `dragAllApps`,
  `holdDrawer`, `drawerKeepsItsPlace`), `AppsVerticalView.CloseDrag`, `AppsCustomizePagedView.dispatchTouchEvent`,
  `AppsCustomizeTabHost.onInterceptTouchEvent`, `DrawerSwipeDismiss.startsFollow`; `31ba16f`, `c3ae128`, `7a5215f`.
- **Changed by D-146 (2026-12-15, the owner's A55 test, KI-73: none of it worked, and a swipe from the top edge
  took the launcher down):** the system shows its own bar during a swipe from the top edge and cancels the window's
  control (KI-72's [A] was wrong); asking for the bar from inside that cancel threw, so the window now asks on the
  next turn, and once more on the next frame if the system is still busy. At the lift a finger still moving at
  150 dp/s or more decides by its direction, the bar and the drawer alike (the bar had stayed at 56 % with the finger
  going up at 420 dp/s); the drawer's ways are judged on the screen's coordinates. D-132 is no longer kept for a swipe:
  the home screen stays under the drawer, which slides over it in an overlay window, and goes at the opening's end.

### D-146 The drawer slides over the home screen and the PiP panes, in an overlay; both go only at its end

D-147 supersedes the animation, rendering and release rules below.
- **Status:** ACTIVE (not tried on a device, KI-73). **By:** the owner, 2026-12-15, after the A55 test of `a5c889d` …
  `7a5215f` ("neither works"; "the app drawer's opening turns the whole home screen off at once: it should slide over
  it smoothly, over the PiPs too (overlay?); the screen may go with the animation's end"). The owner's answers: a swipe
  up covers the home screen, "nothing turns off, but a light shadow appears on it; the PiP and the screen may be taken
  down only after the animation's end"; with the finger on the screen the same, "but the PiP and the screen cannot be
  turned off even if the user takes the drawer to the very top; only lifting the finger ends the animation and turns
  them off"; the other way "with the animation's start the screen and the PiP come back, still under the drawer, which
  does not go as long as the finger holds it, and goes with the animation's end, which only the lift can start"; the
  panes: "if overlay windows can be made, then the drawer above the PiP too: the only acceptable way"; the shadow: the
  whole home screen darkened; the drawer's button: unchanged. The ways (a picture in an overlay window, the steps'
  order) by the assistant, in the plan the owner approved; the pinned PiP's exception by the assistant during the
  work (the 7862 is not the task's). Changes D-132, D-133 and D-134 for a swipe and the finger.
- **Decision:**
  - **Where the drawer is drawn:** an opening or a close by a swipe or under the finger shows the drawer in an overlay
    window of its own, in the launcher's top layer (above the PiP panes, the bars, the statistics window and the edge
    handle), which takes no touch: a picture of the drawer recorded once, moved and faded with it frame by frame, over a
    black shade. The drawer in the launcher's window stops drawing once the overlay is on the screen and keeps its touch.
    Where the overlay cannot come (no window, no frame within 250 ms) the drawer moves in its own window, as before.
  - **The opening:** nothing of the home screen goes at its start; the home screen darkens to 40 % with the drawer's
    way. The home screen, its hotseat, its bars, the statistics window and the panes go at the opening's end, with the
    finger only after the lift once the drawer has settled open; then the drawer is drawn in its own window again over
    the wallpaper, and the shade goes with the home screen. No new pane starts from the opening's start (the gate of
    D-134); the panes up keep running under the drawer. An opening the finger takes back (or Back cuts) leaves all of
    it where it was, and its close starts no pane.
  - **The close:** as soon as the overlay carries the drawer (a frame or two after the close's start) the home screen
    and its bars come back whole under it and the panes start there, under the drawer; the shade lightens with the
    drawer's way; the drawer goes at the end, with the finger only after the lift. A close the finger takes back is an
    opening as above: the panes go again at its end. With a pane that is FYT's pinned PiP (the 7862), which is a task
    above the launcher that nothing of the launcher can cover, the panes go at the opening's start and start
    once the drawer is gone, as before.
  - **The lift** (the bar and the drawer): a finger still moving at 150 dp/s or more decides by its direction; one that
    stopped leaves it to the gesture's own rule, the bar's half way and the drawer's swipe rules, all on the screen's
    coordinates (the drawer's swipe down had judged its way in the coordinates of the drawer that moved with the finger,
    so it never closed).
  - **Unchanged:** the drawer's button, Back, Home and a drag out of the drawer (D-132, D-133, D-134); the surface
    windows under the status bar (the owner: "it is about the slide mechanism itself").
- **Where:** `DrawerOverlay`, `DrawerOverlayRule`, `WindowLayers.Window.DRAWER_OVERLAY`,
  `AppsCustomizeTabHost.setDrawnElsewhere`, `Launcher` (`carryDrawerAbovePanes`, `mirrorDrawer`, `leaveHomeForDrawer`,
  `homeUnderDrawer`, `removePanesForDrawer`, `heldByFinger`, `onDrawerGone`), `Workspace.homeInFront`,
  `SwipeFollow.completes` / `settlesAtOne`, `HomeGestures`, `AppsVerticalView`, `AppsCustomizePagedView`;
  `36be3ba`, `2698b27`, `5d2b838`, `bf43f6c`, `a90b0e5`, `5410af9`, `187fdb2`, `00a2f89`.

### D-147 Drawer gestures, frame handoff and the hidden status bar

**2026-12-15 · testBranch · baseline c9960f41f**

The A55 logs placed the search field at Y = 2340 on a 2340 px screen after a swipe.
The drawer host is transparent. Recording that view alone omitted the wallpaper and took
249–370 ms on first use. A slow release at 38% also completed an opening. The owner confirmed
that the status bar stayed hidden after returning from other apps. Keep the existing return logic.

#### Drawer

- One `Launcher.DrawerSlide` lasts through drag, reversal, settling and handoff. `DrawerDrag` uses
  raw screen Y from touch down. Up to and including half the screen, a slow drag returns to
  its origin. Beyond half it completes. At 1000 dp/s or faster, the direction over the last
  100 ms decides. Cancellation restores the origin. Settling takes up to 250 ms in proportion
  to the remaining distance. `StatusBarDrag` keeps its own velocity rule.
- The overlay draws black at 0.60 times the open fraction, then an opaque wallpaper clipped to
  the revealed area, then the moving contents on a hardware canvas. `DrawerWallpaper` reads
  `HomeWallpaperSource` off the UI thread, caches by wallpaper and size, and fixes the current
  page offset for the slide. A live or unreadable wallpaper uses the primary color if available
  and a neutral fallback otherwise. The overlay fades out over 90 ms after handoff.
- Opening waits for a fully covered frame before removing the workspace and ordinary panels.
  The launcher restores visibility, zero translation, unit scale and full opacity, then draws
  the real drawer. `DrawerOverlay.Fence` checks the drawer draw count and the submitted frame
  on hardware from API 29. Older devices use pre-draw, draw and the next animation frame.
  Generations discard stale callbacks. Deadlines recover from missing submissions.
- Closing covers the stationary drawer before showing the workspace and starting ordinary
  panels under the overlay. Reversing keeps the selected tab, search and list position.
  `DrawerPipGate` invalidates pending requests and `DrawerPanes` pairs dismissal with restart.
  Pinned FYT panes leave on opening and return after closing. The drawer button, Back, Home
  and icon drags keep their existing paths.

#### Status bar

- With auto-hide active, `StatusBarSurfaceWindows` supplies a transparent, non-focusable edge
  one bar high across the launcher. Height includes the cutout. While peeking, the launcher
  and pane strips cover the next two bar heights below the bar. Off screen, release all strips.
- `HiddenStatusEdge` selects a downward reveal or, with the system privilege and the existing
  swipe setting, horizontal paging. `TouchHandOn` relays other input to bars, panes or the
  launcher and sends a cancellation when the edge takes over. Retire a strip after the last
  event of its stream. Horizontal paging also hides the Auto-hide bar.
- For pinned FYT the input monitor can own the hidden edge. The window then passes touches
  through, and the monitor claims a recognized gesture once. If monitoring is unavailable,
  only windows within the launcher can be covered. The separate detector service runs only
  for an always visible bar. No new permission, preference or schema change is required.

Device acceptance remains open in KI-73.

### D-148 Independent pane positions, drawer appearance and status bar controls

**2026-12-15 · testBranch · baseline 35aff693e**

The A55 log at 22:41:44.251 shows the dual pane moving 1080 px onto the screen and
the third pane moving off it. At 22:41:44.278 both move back. The drawer's pager was
sending its own scroll offset to the workspace panes. Only Workspace now forwards
scroll positions to WindowUtil. A drawer notification cannot move another page's PiP.

The launcher took over 400 ms to show the first overlay at 22:41:39. A 250 ms timer
discarded it. A committed frame now starts the remaining fling animation, with separate
one-second failure guards for delayed layout and drawing. The occasional flash reported
after leaving settings was not isolated in the recordings. Verify it visually on a cold launch.

The wallpaper and icon list share one clipped view above the independent shade. Its
opacity is 0.1 plus 1.8 times open progress, capped at 1. The top radius eases from
24 dp to zero over the final 48 dp. Reversing uses the same geometry.

At 22:32:20.726 the system took the status bar during a swipe. StatusBarDrag keeps
the finger's position clamped at either end so reversal takes effect immediately.
If the controller cancels, defer show or hide outside its callback and retry control
once on reversal. On systems without fractional control the gesture still works in
both directions with the system animation. A page or view change ends a temporary
reveal and invalidates queued callbacks. Reaching the top of the drawer does the same.

System bars offers two separate lists. The background can be transparent, follow
the system or use an opaque strip in the launcher's theme accent. Android can also
make the system default transparent. The old boolean stays readable. True maps to
transparent, false to the theme, and an absent key to system default. Automatic icon
color compares black and white contrast against the estimated background. The wallpaper
sample follows the current crop and uses the primary color if an image is unavailable.
The launcher does not capture content from other apps in PiP.

### D-149 Status bar sampling and a second swipe on the rising drawer

**2026-12-16 · testBranch · baseline f98989dbe**

The owner's A55 report covers two detached status bar views and an opening drawer
that ignored a second swipe until the mirror was replaced. This revises the D-148
color rules. The two existing preferences and stored values are unchanged.

- Each activity measures its own window. Match theme uses a 12 dp band immediately
  below the bar. Its opaque fill is 92% mean sampled color and 8% theme accent.
  The sample includes visible hosted panes where they overlap that band, even with
  manual icon colors. The separate fill window stays out of the sample.
- Automatic icons use the resulting fill or the system background over the wallpaper.
  With a transparent bar they use a 48 by 3 grid behind the glyphs. Visible hosted
  surfaces are composited in screen order and scaled to their buffer bounds. Contrast
  gives the clock and indicator regions more weight. A small dead band avoids toggling
  near equal contrast. A protected or unavailable buffer falls back to the underlying
  window or cached wallpaper. A separate pinned FYT task has no launcher-owned surface.
- PixelCopy results stay in memory for one measurement. No images are stored or logged.
  Redraws trigger at most one sample per 200 ms during steady display. A pane overlapping
  the sampled band also refreshes after 650 ms without a decor redraw. Stopping or hiding
  cancels pending delivery. Manual ink with a transparent bar skips sampling entirely.
- Both LeakCanary paths ended at StatusBarStyle.fill. Removing the strip now drops
  that reference and the next reveal creates a new view. An activity stop retires its
  window even with a permanently visible bar.
- The live drawer follows the mirror in screen coordinates for hit testing. Hosted panes
  pass new touches through while covered. A down gesture can take the current position
  from the opening animator or its pending frame callback. The first live frame reuses
  the same wallpaper crop. Only that temporary background fades over 160 ms.
- The local Robolectric UI tests install the launcher's disk, network and VM checks
  with failure listeners. Control cases inject Android policy signals without real
  network traffic. The fixture supplies a page to the independent startup screen query
  to avoid provider finalization across sandboxes. Cold startup, the real database,
  system Binder calls, GPU buffers and on-device leak detection require separate checks.

## Added on 2026-12-18 (the A55's reboot log: the black screen at the unlock, StrictMode, the widgets)

### D-150 The wallpaper-only home hands off once it has drawn; the start is completed after it

**2026-12-18 · testBranch · `d6f6b29d`, `e0d35757`**

The owner's request: after a restart and the PIN the A55 stays black for many seconds before the first window,
where other launchers show the wallpaper at once; no change may risk a boot loop (the owner recently had to start
the phone in safe mode); fix the StrictMode reports of the log. Log `reboot_full_18-12-2026_18-33-45` (debug
standard build, direct boot of D-99) [V]:

- The process started locked at 24.70 s and the wallpaper-only home drew at 25.67 s; the lock screen hid it at 28.56 s.
- After the unlock the system installed the providers that are not direct boot aware on the main thread
  (`ShizukuProvider` at 30.82 s); then the process wrote nothing until 44.57 s ("Skipped 1395 frames").
- The full start ran at 44.59 s (586 ms) and turned StrictMode on; the home called `finish()` at 45.21 s, 35 ms
  before its window was shown again; the next home's first frame came at 46.24 s.
- All seven StrictMode reports were DiskRead "via Binder call" from system_server at 45.236–45.384 s, caused by
  that `finish()` and that pause (Samsung `PowerManagerUtil.readFromFile`, Knox in `resolveHomeActivity`,
  `LockSettingsStorage`).

Decided in this round:

- The wallpaper-only home ends at the unlock once its window is shown again and has drawn a frame
  (`LockedHomeView`), at the latest 1.5 s after the unlock (`DirectBootPlan.handOffNow`). A window that has drawn
  stays on the screen until the next one draws.
- The start is completed after the home has ended: by the next home's `onCreate`, or by the application 3 s after
  the unlock when no home of this launcher comes. So the home never ends with StrictMode on.
- Every new step falls back to the old behavior on a failure. Release builds and units unlocked from the start
  (the 7862) never take this path.
- The stall of about 14 s itself is not fixed here: `StartupWatch` (from `attachBaseContext`, before the
  providers) logs where the main thread stands, and the fix waits for the next reboot log (KI-74).

Device verification: [V] the owner, 2026-12-19: the black screen is gone (the A55's reboot logs of 01:12 and 01:14; KI-74 closed).
It came back at 15:53, when the lock screen left just as the 1.5 s deadline ran out: amended by D-162 (no deadline while
the window is not shown).

### D-151 After a boot the widget host listens again and every widget is asked to draw again, once

**2026-12-18 · testBranch · `92b7abe2`**

The owner's report: after a restart some widgets sometimes stay without content (no preview) or show "not signed
in" and similar. The log of D-150 [V] shows the widgets bound 49–54 s into the boot while their apps were still
starting; the Samsung clock (ids 85 and 86) had no content at its bind and showed its preview (D-66).

Decided in this round:

- Once per process that started at a boot (`ColdStart`), 20 s after the home's first frame, the host calls
  `startListening()` again: the system stops sending updates to a host after one it could not deliver
  (`AppWidgetServiceImpl` sets its callbacks to null) [V: AOSP], and this call also returns the updates missed.
- Every bound widget's app is then asked to draw it again by the options change of D-66 (`APPWIDGET_OPTIONS_CHANGED`,
  as at a resize), off the main thread (`WidgetBootRefresh`, `LauncherAppWidgetHostView.askToRedraw`).
- A widget whose first content comes more than 1 s after its bind logs it once; the preview, the label and the icon
  are read each on its own; the update through the VD host no longer waits on the `WidgetApply` thread.
- [A] that the apps that showed "not signed in" redraw on `APPWIDGET_OPTIONS_CHANGED`; most do (all of Jetpack
  Glance's), some ignore it (Allegro, D-66).

Device verification: [P] (KI-75).

### D-152 No provider work on the unlock's main thread that can wait: LeakCanary later, the lazy providers before

**2026-12-18 · testBranch · `3c38ccdb`, `5175922e`, `b3bcae6a`**

The owner's A55 reboot log of 23:38 the same day, from CI's debug standard build with D-150 [V]:

- The user's storage was unlocked at 45.58 s. `LauncherProvider` was made at 45.67 s and `ShizukuProvider` at 45.77 s.
- `StartupWatch` then saw the main thread stand for 13 711 ms. It was in Android's install of the remaining providers
  (`handleInstallProvider` → `publishContentProviders`), and was seen only at `UnixFileSystem.canonicalize0` and
  `BinderProxy.transactNative`.
- The stall ended at 59.19 s, right after LeakCanary's watchers were installed (its hidden-API lines at 58.54 s), as in
  the three earlier logs (11–14 s).
- The hand-off of D-150 worked: the home showed again 33 ms after the stall, drew 22 ms later, and stayed until the next
  home's first frame.

What LeakCanary 2.14 does there [V: its classes]:

- `LeakCanaryFileProvider` parses its paths when it is installed and resolves `Download/` on shared storage there (the
  `canonicalize0`).
- Its installer provider runs `AppWatcher.manualInstall` on the main thread. That registers a receiver, and its
  "Leaks" shortcut asks ShortcutService for the app's shortcuts. At the first unlock ShortcutService is loading every
  user's shortcuts under its lock. [A] that this is most of the stall.

Every provider that is not direct boot aware is installed on the main thread after the unlock, one by one, each
with a call into system_server [V: the merged manifest; AOSP].

Decided in this round:

- **LeakCanary (debug builds only):**
  - It installs itself from the full start, posted 3 s after it, or 20 s after a boot (`LeakCanaryPlan`). It never
    installs from its own provider (`leak_canary_watcher_auto_install` false) and never before the unlock.
  - Its shortcut is off (`leak_canary_add_dynamic_shortcut` false).
  - Its file provider is replaced by `LeakCanaryDumpFileProvider`: androidx's `FileProvider` with the same authority
    and paths, which reads them only when a heap dump is shared.
  - What is gone before the install is not watched.
- **The providers whose install reads nothing are direct boot aware with the launcher (`${launcherDirectBoot}`, D-99):**
  `ShizukuProvider`, androidx's and Ackpine's `FileProvider`, and LeakCanary's in debug. Android installs them with
  the process, before the unlock.
  - Not `LauncherProvider`, which opens its database in `onCreate`.
  - Not `WindowHostVdProvider`, nor androidx.startup's (EmojiCompat, ProfileInstaller …).
- Release builds have no LeakCanary and no direct boot, so nothing changes there. Neither does it on units unlocked
  from the start (the 7862).
- `StartupWatch`'s later reports of a stall, and the report of its end, carry the newest sample's frames above the
  main looper. This round could not tell which call the stall was in.

Device verification: [V] the owner, 2026-12-19: the black screen is gone (the A55's reboot logs of 01:12 and 01:14; KI-74 closed).
It came back at 15:53, when the lock screen left just as the 1.5 s deadline ran out: amended by D-162 (no deadline while
the window is not shown).

### D-153 The widget host listens again at every return to the home screen

**2026-12-18 · testBranch · `dd44374e`**

The owner, the same evening, after D-151: the widgets are still not loaded after a restart (Xiaomi, the clock, Claude
and others; the Xiaomi widget "Not signed in" all the time).

The log of 23:38 [V] ended 15 s after the home's first frame, before D-151's refresh at 20 s, so it shows nothing of
that refresh. It does show:

- the Samsung clock (85 and 86) with no content from its app 11 s after its bind, nor after D-66's request;
- the Xiaomi (67), Maps (68) and Claude (83) widgets bound at 09.2–09.7 s with no line about their content. Either it
  came with the bind, or it did not come in the 6 s the log had left.

The system stops sending a host its updates after one it could not deliver, and keeps them until the host listens
again [V: AOSP `AppWidgetServiceImpl`]. The launcher listened only when its activity was made and once after a boot,
so a widget could stay stale until the next start.

Decided in this round:

- At every return to the home screen (`Launcher.onStart`, but its first) the host listens again, posted, as Launcher3
  does (`LauncherAppWidgetHost.listenAgain()`).
- That call, and D-151's, counts the contents it brought (the updates the system had kept back) and logs the count:
  at the return only when it is not 0, after the boot always.
- [A] that a dropped host is why the widgets stayed stale; the count in the next log says. A widget whose app never
  sends new content stays as its app left it, as on any launcher.

Device verification: [P] (KI-75).

## Added on 2026-12-19 (the A55's reboot logs of 01:12 and 01:14: the widgets, the icon pack)

### D-154 The widget host has one id in every start: 0

**2026-12-19 · testBranch · `4889d09c`**

The owner, after D-150 to D-153: the black screen is gone, but the widgets still show what they had at the bind until
the launcher is started again (the Xiaomi widget "Not signed in", the clock's preview).

Both logs [V] show D-151's refresh at last: `the host listened again, 0 widget updates the system had kept back` and
`asked the apps of 0 of 0 widgets to draw them again`, while the launcher showed five widgets. The system's list of the
host's widgets was empty.

- The system keeps every widget with the host that allocated its id (package, uid and host id) and sends its updates
  only to that host's callbacks; any host of the package may read a widget's current views [V: AOSP
  `AppWidgetServiceImpl.scheduleNotifyUpdateAppWidgetLocked`, `getAppWidgetIdsForHost`, `canAccessAppWidget`, from
  `archive/decompiled/7862`].
- `Launcher.APPWIDGET_HOST_ID` was read from `LauncherApplication.appWidget_Host_Id` when the `Launcher` class loaded
  [V]. With the user unlocked, `LauncherProvider` (its `DatabaseHelper`) loads that class while Android installs the
  providers, before `LauncherApplication.onCreate()` set the FYT value 66 + 1024: the id was 0, and the users' widgets
  belong to host 0. The start before the first unlock (D-99, since `baa2432f`, 2026-11-26) set the value first: host
  1090, which owns none of them.

Decided:

- `WidgetHostId.ID` = 0 in every start, a constant (`Launcher.APPWIDGET_HOST_ID`); the old static and the resource
  `appwidget_host_id` are gone. Release builds and the FYT units never start locked, so nothing changes for them.
- The host keeps the ids of the widgets it shows (`ShownWidgetIds`). After a boot the refresh asks those the host owns
  and logs a widget shown that another host id owns ("does not own it"): such a widget, added during a start before
  the first unlock in a debug build, gets its updates only once it is removed and added again. [A] there are none on
  the A55: the list of host 1090 was empty.

Device verification: [P] (KI-75).

## Added on 2026-12-19, later (the A55's reboot log of 01:59: the icons, the bars' menus, a folder's Edit, the frame)

### D-155 "Default" in Edit shortcut takes back what was saved there

**2026-12-19 · testBranch · `7609ab98`**

The owner, after the A55's log of 01:59: Camera and Google Drive show their own icons under Arcticons because the
owner chose "Original app icon" for them in Edit shortcut (KI-77, closed). There was no way back short of choosing
again.

Decided (the owner's words: a button "Default" at the bottom-left, not next to "Done"; it removes the saved changes,
refreshes the icon on the screen and closes the editor, after a dialog that confirms the action and says what it does):

- "Default" stands at the start of the editor's last row, a text button in the accent; "Done" stays at the end.
- It is on only while the item has a name or a picture saved (`<prefix>label`, `<prefix>mode`).
- Confirmed, it removes both keys with `apply()`, deletes the saved picture's file on the editor's I/O thread, shows the
  change on that item's views only (`ShortcutRestyle`) and closes. Cancel changes nothing. The same for a home shortcut
  and a drawer app.

Device verification: [P] (KI-80).

### D-156 The bars' item menus take the home's actions, and a touch outside them only closes them

**2026-12-19 · testBranch · `0be578d5`**

The owner: the actions checked under "Popup menu" > "Actions" > "Home" must also be in the menus opened from the
horizontal and the vertical bar; a tap outside such a menu must only close it, as on the home screen and in the drawer.

Decided:

- "Popup menu" has two lists: the drawer's for the drawer's menu, the home's for every other app's menu, the bars'
  included (`ItemMenuRows.takesPopupActions`). A bar's app goes by its package; it has no "Edit shortcut".
- A touch that closes the item menu does nothing else on the bars' own windows (the horizontal bar, the vertical bar,
  the edge handle), from its finger down to its up (`OutsideTouchSwallow`). **Amended by D-163:** only a single tap
  does nothing else; a gesture and a long press go on (`OutsideTap`).

Device verification: [P] (KI-80).

### D-157 A folder's "Edit" opens the folder's settings alone

**2026-12-19 · testBranch · `e8b26320` · SUPERSEDED by D-200 (2026-12-23): "Edit" opens the page "Folders", without a scrim.**

The owner: "Edit" in the three-dots menu of a home-screen folder must leave the folder's settings as the only ones that
can be changed: a dark overlay that takes no touch over the rest, and no scrolling.

Decided: the rows from "Choose background for folders" to "Follow home screen grid inside folders" are centred and pulse as before; a scrim of about
60 % black covers the rest of the list, which takes no touch, key focus or accessibility; the list does not scroll.
After a turn of the screen the mode holds, without the pulse. Back and the toolbar close the settings as before. The
second screen opened from the first is unchanged (`FolderSettingsFocus`).

Device verification: [P] (KI-80).

### D-158 A widget's resize frame goes with any action outside it

**2026-12-19 · testBranch · `e61fa0af`**

The owner: the frame stays when the app drawer opens (by its button or a gesture) and when the pages are swiped; any
action outside it must hide it.

Decided: `Launcher.clearWidgetFrames` puts the frame away (the widget's size committed) when the drawer opens by its
button, follows the finger or opens by a swipe, when a page moves, at every touch on a bar's window and when the
launcher is paused, besides the touches on the launcher's window and the item menu's actions as before. A frame that is
being dragged by its handle stays until the finger is lifted.

Device verification: the owner, 2026-12-19 15:53: every touch put the frame away, one inside it too, so the widget
could not be dragged. **SUPERSEDED by D-160** (`25fd5ec1` undoes `e61fa0af`).

### D-159 The launcher's start: measured first, made faster after

**2026-12-19 · testBranch · `549cfa5c`, `a7871ba1`, `b049b2c4`**

The owner asked what could make the launcher's start faster, the PiPs' start too, and chose to measure first
("Najpierw pomiar").

Decided:

- The Shizuku VD host is bound with `debuggable(false)` in every build (debug builds used `BuildConfig.DEBUG`); the log
  says how long it took to connect. [A] that the debugger's options made its process slow (KI-78).
- The loader's steps, the app list's steps and why the icons' disk cache missed or was written are logged in every
  build (`LoadTimes`, `IconCacheNotes`); the first frame's line has a step `hidden` (KI-79).
- A capture whose full part is cut on time ends with the launcher's own lines to its end (`OwnLogTail`), so the PiP
  panes' start after the host's arrival can be seen.
- What to make faster follows from the next log. Proposed, not decided: one query of the apps per load instead of
  several binder calls per item, the icons not rendered again, the home bound from the saved items first.

Device verification: [P] (KI-78, KI-79).

## Added on 2026-12-19, evening (the A55's reboot log of 15:53: the frame, the black screen, the icon cache)

### D-160 A widget's resize frame goes only for a touch outside it, and that touch goes on

**2026-12-19 · testBranch · `25fd5ec1` · Owner · ACTIVE (replaces D-158; amended by D-163)**

The owner, on CI's build of `b049b2c4`: every touch put the frame away, even one inside it, so the widget could not be
dragged. Restore the old state; the change is only to put the frame away for a touch outside its area, and that touch
(a swipe of the pages, the drawer's gesture and the rest) must go on at once.

Decided (`ResizeFrameTouch`, its Javadoc holds the rules):

- A finger down inside a frame keeps it: a handle resizes, the widget takes the touch as always (a long press picks it
  up).
- A finger down outside every frame puts them away (sizes committed) and goes on as if none had been there, unless it
  closed the item menu (D-156).
- A bar's window does the same: outside the frame it puts the frame away; inside it (a handle can lie under a bar) the
  touch is handed to the launcher's window, where the frame is (`HomeWindowHandOn`).
- Nothing else puts the frame away but an item picked up and another frame: not the drawer's button, a page that moves
  or a pause (D-158's exits are gone).

The log says `Launcher.DragLayer: A widget's resize frame goes: <why>`. Device verification: [P] (KI-80).

### D-161 The SIM card's network no longer empties the icon cache

**2026-12-19 · testBranch · `494f7865` · Assistant · UNDER_REVIEW**

The 15:53 log [V]: the SIM was not ready at onCreate, so mcc/mnc were 0 and differed from the saved ones
(`onConfigurationChanged: changed=0x3 (mcc|mnc)` 2.5 s later). `checkForLocaleChange` took that for a change of the
language and called `IconCache.flush()`, which empties the icons' disk cache too: every icon and name was made again
(the app list 18.4 s, its icons 11.3 s; "other size 159" were entries made without an icon after the clear).

Decided: only a change of the language empties the icon cache (`LocaleCheck.flushesIcons`); a new network is saved as
before and logged (`Since the last start: …; the icons stay`). A clear before the disk cache is read drops what the read
brings instead of reading the file on the main thread. An entry kept without an icon is logged as `no icon`.

Device verification: [P] (KI-79).

### D-162 The wallpaper-only home waits for the lock screen to leave

**2026-12-19 · testBranch · `7f4c2ebf` · Assistant · UNDER_REVIEW (amends D-150; its limits amended by D-164)**

The 15:53 log [V]: the unlock broadcast came at 45.216; the lock screen left at 46.748, when the system showed the
wallpaper-only home again; 4 ms later D-150's 1.5 s deadline ended it "not shown", before it drew. Black until the next
home's first frame at 49.293 (2.5 s).

Decided (`DirectBootPlan.handOffNow`):

- No deadline ends the home while its window is not shown: the lock screen leaves on its own time.
- Shown, it waits at most 1.5 s for a frame, counted from when it was shown (the view tells it).
- Never shown (an unlock into another app), it ends 10 s after the unlock; the application completes the start
  11.5 s after the unlock when no home of this launcher comes.

The cost: with a lock screen that lingers (5 s at 01:59) the next home starts only after it has gone, so the
wallpaper shows for the home's own start (about 2.5 s on the A55) where the home could have been ready. Direct boot is
on in debug builds only; release builds and the FYT units take the old path. Device verification: [P] (KI-81).

## Added on 2026-12-19, night (the A55's reboot logs of 17:23 and 19:37: the touch outside, the hand-off, the start)

Both logs came from the install of 15:53 (CI's build of `b049b2c4`): the APK's folder under /data/app is the same in
the three logs, and their hand-off line reads "(not shown)", a text `7f4c2ebf` no longer has. So D-160 to D-162 were
not on the phone yet. Since `2c4363dc` every log's header names the build's commit and its install (`BuildIdentity`).

### D-163 A single tap beside the item menu or a widget's frame only closes them; gestures and a long press go on

**2026-12-19 · testBranch · `72093718` · Owner · ACTIVE (amends D-156 and D-160; its folder rule amended by D-168)**

The owner, on the 17:23 build: a tap inside the frame put it away, though only the item menu should close and the
frame stay; with the menu open, a long press on the widget should close the menu and pick the widget up. And for both
the menu and the frame: only a single tap outside them may have no effect; gestures and a long press work as usual,
also when a long press on a widget left both the frame and the menu.

Decided (`OutsideTap`, plain Java; its Javadoc and `ItemMenu`'s hold the rules):

- The finger down closes the menu and, beside a frame, puts the frame away, on the home screen (`DragLayer`) and on the
  bars' windows. The views get every event as it comes, so a swipe of the pages, the drawer's gesture, a second finger
  or a long press go on at once; only the up of a single tap reaches them as a cancel, so it opens nothing.
- With the menu open, a tap inside the frame closes only the menu; a long press on the menu's item picks it up
  (`DragLayer.touchClosedMenuOf`, `Launcher.onLongClick`).
- In an open folder the whole touch that closes the menu still only closes it, so that the folder stays.
- A gesture that began inside a frame puts it away once it moves the pages (`Workspace.determineScrollingStart`) or
  brings the drawer (`Launcher.clearWidgetFramesForDrawer`): the frame would stay over nothing. A page that snaps by
  itself or a pause still leaves it (D-160).

Device verification: [P] (KI-80).

### D-164 The wallpaper-only home waits for the lock screen's end, at most 30 s

**2026-12-19 · testBranch · `be906ad8` · Assistant · UNDER_REVIEW (amends D-162; its end amended by D-169)**

The 17:23 and 19:37 logs [V]: the lock screen left 7.6 s and 7.1 s after the unlock (5 s at 01:59). D-162's limit for a
window not shown, 10 s, was too close to that.

Decided (`DirectBootPlan.handOffNow`):

- Not shown, the home waits for the system's word that the user is present (`ACTION_USER_PRESENT`: the lock screen has
  gone), then 3 s more for its window; still not shown, the user unlocked into another app, and it ends.
- Without that word it ends 30 s after the unlock at the latest (a safety limit only).
- Its end after the hand-off completes the start too, where no home of this launcher follows; the application's own
  limit is 31.5 s after the unlock.

Device verification: [P] (KI-81).

### D-165 The debug APK has no coverage probes

**2026-12-19 · testBranch · `a1f0898a` · Assistant · UNDER_REVIEW**

`enableAndroidTestCoverage` put JaCoCo's probes into every class of the debug APK, the libraries' too; the 17:23 log
caught the main thread in `$jacocoInit` in two of its three stalls of 1.5 s. There are no instrumented tests, so it
measured nothing. Decided: off; the unit tests' coverage stays (it is not in the APK). The debug build is the one the
owner tests, so its start was slower than a release build's for no gain. To measure an instrumented test's coverage
again, turn it on for that run only.

## Added on 2026-12-19, late night (the A55's reboot logs of 21:18 and 21:20 and the drawer log of 21:24)

The three logs came from CI's build of `9d99aeec` (their headers name it: D-166). The owner: the black screen still
flashed after the SIM card's PIN and OK; with "auto-hide" off the status bar changed its colour several times while the
launcher loaded, and it flickered when the drawer was swiped up or down; the frame and the menu (D-163) work.

### D-166 Every log's header names the build, its commit and its install, for good

**2026-12-19 · testBranch · `2c4363dc` · Owner · ACTIVE**

The owner: the line `===== app=1.2.1, commit=9d99aeec, standardDebug, installed 2026-12-19 21:12:56 in … =====` stays
for good; it is very useful for the diagnosis. Decided: `LogcatWorker.buildLine` and `BuildIdentity` stay, and every
log the launcher saves starts with that line. A build from Android Studio names its commit as well:
`BuildConfig.GIT_COMMIT` comes from `git rev-parse --short=8 HEAD`, run by Gradle (`app/build.gradle.kts`). Where the
project is not a git clone or Gradle finds no `git`, the line says `commit=unknown`. Changes not yet committed are not
marked.

### D-167 The status bar's colours come once, when the home is stable

**2026-12-19 · testBranch · `b992c911` · Owner · ACTIVE (amends D-148 and D-149)**

The owner: with "auto-hide" off the bar changed its colour several times while the launcher loaded; the colour of the
bar and of its text and icons should come only when the main parts of the launcher have loaded and the screen is
stable, with auto-hide on and off. And the bar flickered when the drawer came or went with a swipe.

The 21:18 and 21:24 logs [V]: each new window of the bars or the drawer above the launcher (`addAbovePanes`) made
`StatusBarStyle.raiseAbove` remove the fill's window and add it again; the 21:24 log has 80 ms between the removal and
the new window's first frame, the flicker. The colour changed with each step of the load (the wallpaper's colour, the
pages' bind, the bars' windows), and each was sampled anew.

Decided (`StatusBarStyle`, `SystemBars`, `Launcher`):

- The launcher holds the style from its window's start (`SystemBars.holdStyleUntilStable`): the window keeps the
  theme's status bar, with no fill and no tint of the icons.
- It releases it on the first frame after the first bind (`finishBindingItems`) or 15 s after the start at the latest
  (`STATUS_BAR_HOLD_MAX_MS`). The log reads `Status bar: its colours come now (<why>)`.
- At the release a sampled colour is measured first, at most 400 ms (`RELEASE_MEASURE_MAX_MS`), and the window's
  colour, the fill and the tint come in one go.
- After that the colours follow the screen as D-149 says.
- The fill is raised over a new window "make before break": a new strip in the same colour is added above it, and the
  old one goes after the new one's first frame (at most 250 ms, `RAISED_OLD_STRIP_MAX_MS`).
- The settings' windows never hold the style.
- The windows of the hidden bar's surface (`StatusBarSurfaceWindows`) wait for the launcher's window
  (`BarWindows.parentReady`, `293c29b1`): at 21:20 twelve of them failed to be added before it was there.

Device verification: [P] (KI-82).

### D-168 An open folder is the frame of a touch beside it

**2026-12-19 · testBranch · `9ea626ae` · Owner · ACTIVE (amends D-163)**

The owner: the frame and the menu are fixed; do the same with an open folder, and with an open folder and a menu from
an icon or the three dots: the folder is now the frame. Both kinds of folder: on the home screen and in the drawer.

Decided (`DragLayer.folderTouchDown`; its Javadoc and `OutsideTap`'s hold the rule):

- A touch inside the open folder goes to it.
- A touch beside it closes the folder, and the menu too, if one was open. The same touch goes on to the home screen or
  the drawer at once: a swipe moves the pages or brings the drawer, a long press works. Only the up of a single tap
  reaches them as a cancel, so a single tap opens nothing.
- With a menu open, a tap inside the folder closes only the menu. A long press on the menu's icon closes the menu and
  picks the icon up (`DragLayer.touchClosedMenuOf` in `Folder.onLongClick` and `DrawerFolder`).
- While the folder's name is being edited, a touch beside the text only ends the editing.
- The whole touch that closed the menu no longer keeps the folder (D-163's folder rule).
- The folder's window (`FolderOverlayWindow`) gives every touch to the launcher's `DragLayer`.
- The 300 ms guard after such a touch (`ItemMenu.justClosedFromFolderByTouch`) is gone.

Device verification: [P] (KI-80).

### D-169 The next home replaces the wallpaper-only one, without a gap

**2026-12-19 · testBranch · `fccd6fea` · Assistant · UNDER_REVIEW (amends D-150 and D-164)**

The 21:18 log [V]: the wallpaper-only home handed off "(shown and drawn)" at 11.448 and ended with `finish()`. The
system closed its window at once, but the next home's first frame came only at 13.259. That home's start took 1.1 s:
`onCreate` 651 ms and a stall of 1131 ms adding its window. For 1.8 s no window showed the wallpaper: the black flash
after the PIN. 21:20 was the same, 1.5 s.

Decided (`DirectBootPlan.replaceInPlace`, `Launcher.replaceWithNextHome`):

- When the window is shown and the home the user chose (HOME, `MATCH_DEFAULT_ONLY`) is this launcher, the wallpaper-only
  home does not end itself. It starts the next home in a new task (`NEW_TASK | CLEAR_TASK`) with no animation. The
  system keeps the old window until the new home has drawn its first frame, and then ends it.
- If that start comes back to the old home itself (`onNewIntent`), the old home ends.
- If no home of this launcher has come 5 s later (`REPLACE_MAX_WAIT_MS`), the old home ends as before.
- With another home chosen by the user, or a window not shown, the old `finish()` stays. The launcher starts no other
  app's home (D-28, D-29).
- Nothing changes before the unlock.

Device verification: [P] (KI-81).

### D-170 Wait for the SIM lock screen to finish leaving

**2026-12-20 · testBranch · `70da900b7`, `3199f2e` · Assistant · UNDER_REVIEW (amends D-169)**

The A55 hid the tasks again while dismissing the SIM lock screen (KI-81). After the first wallpaper
frame, check `KeyguardManager.isKeyguardLocked()` every 100 ms. Confirm a clear result at least
100 ms later in the same visible window. Extra frames and broadcasts cannot shorten the interval.
A hidden window or a return of the lock screen restarts confirmation. The drawn window waits at most
3 s from being shown. Keep the existing frame, hidden-window and overall deadlines and home selection.
Direct boot remains debug-only.

### D-171 Vertical swipes and the three-dot menu in an open folder

**2026-12-20 · testBranch · `d60457be3`, `ecefb7e71` · Owner · ACTIVE (clarifies D-168)**

A swipe up beside a home folder opens the drawer. A swipe down follows the bar and notification
settings. This includes the folder mirror above PiP. A touch inside the folder or one that only ends
name editing stays with it. Both folders' three-dot menus use D-168's tap rule. Back closes the menu
first. See KI-80 for device checks.

### D-172 Keep a fixed status bar clear of the sliding drawer

**2026-12-20 · testBranch · `7d5aa3100` · Assistant · UNDER_REVIEW (amends D-167)**

The owner chose to retain D-167's colour release after widget binding, including the 15 s backstop.
The first page can be ready earlier, but a second colour change as widgets arrive is undesirable.
For an always visible theme fill, keep the same strip attached and clip the drawer mirror below it
from the first frame, even when the drawer starts fully open. Auto-hide keeps its normal raise.
A transparent or system background needs no clipping. Device verification is pending (KI-82).

### D-173 Preserve launcher startup throughout unrelated work

**2026-12-22 · testBranch · Owner · ACTIVE**

The owner requires independent tasks, including cloud sessions, to leave launcher startup
untouched. This covers indirect work through shared resources and callbacks from process
creation to stable Home, drawer and PiP. Preserve the FYT paths and leave Shizuku alone.
If an effect is uncertain, omit that part of the task and report the dependency. Pending
device tests, older briefs and maintenance requests do not lift this restriction.
The root instructions import [the startup rules](STARTUP_PROTECTION.md) for every session.

## Added on 2026-12-22 (the owner's eight requests, with the startup frozen)

None of these has been tried on a device yet (KI-84). D-173 held throughout: what could have changed the start was
left as it was, as each entry says.

### D-174 Black text only on a really light button
- **Status:** ACTIVE. **By:** the owner, 2026-12-22 ("ADJUST" and "PAGE" were black on the default accent and are to be
  white; dark text is for a really light button); the limit by the assistant.
- **Decision:** `ThemeAccent.onButton` is black from a relative luminance of 0.4 on, white below it. White has at least
  2.3 : 1 there, less than the 4.5 : 1 of the old rule. The default #4285F4 has 0.24.
- **Not changed:** the notification badge and the drawer's letter bubble (`onColor`): badges are drawn during the start.
- **Where:** `962a464`.

### D-175 The status bar's place takes only swipes on system devices
- **Status:** ACTIVE. **By:** the owner, 2026-12-22 (the area may take only the swipes between the screens and, with the
  bar hidden, those that show it; taps and long presses go to what lies there); the way by the assistant.
- **Decision:** with system privileges on Android 10+ an input monitor replaces the two windows there: the hidden bar's
  strip (`StatusBarSurfaceWindows`) and the one of "Status bar swipe detection" (`StatusBarSwipeDetector`). It takes the
  pointers only once a touch is such a swipe. Handing a tap on, as a window must, did not reach a pane on the 7862.
- **The start stays:** the windows are made as before and give way at the first finger lifted after the home is bound. So
  the very first tap after a start can still be the window's.
- **Elsewhere:** Android 8 and 9 have no such monitor and keep the windows; the standard version is unchanged.
- **Where:** `EdgeHandleInput.hiddenBarMonitor`, `StatusBarPageGate`, `StatusBarPageMonitor`, `Launcher.onUserTouchEnded`,
  `17e1ca2`.

### D-176 The status bar takes and gives room as the bars do
- **Status:** ACTIVE. **By:** the owner, 2026-12-22.
- **Decision:** turning "Show notification bar" on or off changes the known height of the pages at once, so the widgets
  and the PiP panes are fitted to it when the settings are left. Without a bar at the bottom the page's own edge is the
  limit for what the status bar pushed over it, by at most twice its height; beyond that the rectangle belongs to
  another screen shape and stays. The rectangles the user drew are kept and come back with the room.
- **Where:** `HorizontalBarDimensions.onStatusBarToggled`, `CustomLayoutResolver.pushedOffThePage`, `SettingsStatusBar`,
  `d4f11a8`.

### D-177 The own OpenWeather key is under "Large text" in "Bars", and the widget editors show the whole widget
- **Status:** ACTIVE for the previews; the key's place is SUPERSEDED by D-198 (2026-12-23). Amended the same day: the row
  was first the last one of "Bars". **By:** the owner, 2026-12-22.
- **Decision:** the key's row moves from the first settings screen to "Bars" in the creator, under "Large text", and is
  hidden with the other rows of the horizontal bar while that bar is off (`a865ec1`); the stored value
  and the rule for "Stock layout" (D-137) stay. The previews of "Music", "Radio" and "Date and time" are scaled down
  until the widget and its margins fit the screen both ways; there is no sideways pan any more.
- **Where:** `creator_preferences.xml`, `CreatorKeys.XML_KEYS`, `HomePreviewFit`, `5205178`, `03c205a`.

### D-178 Home from the app drawer returns to the screen it was opened from
- **Status:** ACTIVE. **By:** the owner, 2026-12-22 (a switch, the last row of "App drawer", on by default).
- **Decision:** with "Return to the previous screen" on, Home with the drawer open closes it and stays on the page
  below. An app started from the drawer leaves the drawer open, so Home from that app comes back to the same page. The
  next Home press goes to the start page. Off, or with the widget list open, Home goes to the start page as before.
- **Where:** `DrawerHomeRule`, `Launcher.homeKeepsPage`, `Keys.DRAWER_HOME_RETURN`, `ff40a25`.

### D-179 A download in progress counts in the badge
- **Status:** ACTIVE (amends D-90 and D-129). **By:** the owner, 2026-12-22 (the menu showed the download, the badge did
  not count it).
- **Decision:** a transfer in progress counts as one for the app that asked for it, although it is ongoing or of a
  channel without badges, and the menu's header and the badge have the same number. Summaries still count nothing.
- **The start stays:** with "Notifications in popup menu" off nothing read the notifications' extras, so then a transfer
  is counted only from the first reading after the home is bound.
- **Where:** `BadgeCounts`, `NotificationExtras.counted`, `BadgeModel.compute`, `03fd72e`.

### D-180 The size of the popup menu
- **Status:** ACTIVE. **By:** the owner, 2026-12-22 (a slider above "Corner radius", 100 % being the size until now, 70 to
  150 % in steps of 5, shown on the preview as it moves); what it covers by the assistant.
- **Decision:** `popup_menu_size` multiplies the menu's width, texts, icons, margins and arrow, on the home screen, in
  the drawer, on the bars and in a folder's own menu. The corner radius, the hairlines and the dialog with the
  notifications stay, and so do the limits: the safe area's width and half its height, then the menu scrolls. The
  preview keeps the height of the largest menu.
- **Where:** `PopupMenuSize`, `ItemMenuContent.menuFactor`, `PopupSizePreference`, `PopupPreviewView`, `a872ebf`.

## Added on 2026-12-22, the owner's second list (the startup still frozen)

None of these has been tried on a device yet (KI-85).

### D-181 "Icon text size" is a slider in per cent of the standard
- **Status:** ACTIVE (replaces the typed size). **By:** the owner, 2026-12-22 (70 to 150 % in steps of 5; 100 % is the
  standard of each place, which differ; the new names "Icon text size" and "Icon text color").
- **Decision:** the slider writes the size in pixels under the old keys and the per cent beside it, so nothing that reads
  the size changed. At 100 % the size follows the screen again. A size typed before stays as it is until the slider is
  moved; the slider shows the nearest step for it.
- **Where:** `IconTextSize`, `S/IconTextSizePreference`, `6b92694`.

### D-182 "Label" hides the names under the icons, with their room
- **Status:** ACTIVE. **By:** the owner, 2026-12-22 (a switch for each place, on by default; off, "Icon text size" and
  "Icon text color" are dimmed); the folders by the assistant.
- **Decision:** without names the room under the picture goes too: a grid's row can be lower, and the drawer's rows are.
  The folders of a place follow it. A screen reader still gets the name.
- **Where:** `IconLabels`, `BubbleTextView.setText`, `PagedViewIcon.setLabel`, `CellLayout.iconLabelHeight`, `3fdeb1f`.

### D-183 The drawer's scroll bar is optional
- **Status:** ACTIVE. **By:** the owner, 2026-12-22 (a switch in "App drawer", on by default).
- **Decision:** off, the bar with the letters is never shown and takes no touch. The list keeps its sides, which the
  drawer's pages have too, so the icons stay where they are.
- **Where:** `AppsVerticalView.setContentPadding`, `Keys.DRAWER_SCROLLBAR`, `df23c2a`.

### D-184 "Icon position": one of nine places in the cell
- **Status:** ACTIVE; the row is on the pages of the grids since D-199. **By:** the owner, 2026-12-22 (the control with the launcher's icon and arrows, its geometry, the
  note under it, the icon a fifth smaller here and in "Notification badges"); the rest by the assistant.
- **Decision:** until an arrow is tapped nothing is stored and an icon is measured as before, in the middle of the top edge;
  the control shows that place. A slanting arrow leaves the icon at 45 degrees wherever the icon is, and its head is
  where it meets the circle inscribed in the square (the owner, 2026-12-22, after the first version). The arrows are 10 dp
  thick in the settings' own density, so they keep their proportion to the text on every screen (the owner, the same day;
  5 dp before). A touch beside an arrow counts for it up to half of the way to the next one, so two margins never overlap;
  any other touch counts by the field of the 3x3 it lies in, as the direction from the icon's place, and the icon's own
  field does nothing. The title is a category like "Icon shape". With a place chosen the icon's view is as small as the icon with a name of about a
  dozen letters and is moved in its cell; without names it is the icon alone and reaches the corner. Folders on the
  home screen follow; the items in an open folder and the icons on the bars do not. The drawer's rows and columns stay.
- **The owner's example** says that after the upper left arrow the "lower left" one both disappears and grows. The one that is
  left on that diagonal is the lower right; it grows, and a tap on it brings the icon back to the middle.
- **Where:** `IconPlace`, `ShortcutAndWidgetContainer.placeIcon`, `PagedViewIcon.placeIn`, `S/IconPlaceArrows`,
  `S/IconPlaceView`, `47ad561`, `363ecd7`, `e570d1d`, `caa0369`.

### D-185 The home screen reminds of an update and lets Android ask for the default launcher
- **Status:** ACTIVE. **By:** the owner, 2026-12-22: every 5th cycle the reminder, 5 s after a wake or 15 s after a cold
  boot, over everything of the launcher, closed only by its three buttons; every 10th opening Android's question,
  never together with the reminder; a switch for each. A cycle is the device switched on, by either way; an opening is
  the home screen opened from another app (the owner's definitions). The rest by the assistant.
- **Decision:** the reminder comes only when there is a newer version. Without a network it is tried again six times, 10 s
  apart, then in the next cycle. Over another app nothing is shown: it waits for the home screen (D-28). The question is
  the system's own dialog for the role of the home app from Android 10, before that, or without that role, the system's
  screen; the launcher changes nothing itself (D-29). A return from the launcher's own screens (the settings, the
  shortcut editor, the launcher's wallpaper picker; the owner's rule), a stop shorter than a second and the first 5 s
  after a wake are no openings. The system's wallpaper picker is another app.
- **Over everything:** the pinned PiP of FYT units is a task of its own and an open folder an overlay window; both would
  cover a dialog of the launcher. So with the permission to draw over other apps the reminder is an overlay window too,
  which goes while the launcher is not in front. Without the permission it is a dialog, over the panes and the drawer.
- **The start stays (D-173):** `StartNotices.start` is the last line of `LauncherApplication.runDeferredStartupWork`,
  which waits for the end of the start and of the boot's stall (45 s of uptime). So after a cold boot the reminder can
  come later than 15 s, never earlier. From there it follows the activities by itself.
- **Where:** `StartNoticePlan`, `StartNotices`, `S/UpdateNotice`, `S/HomeAppPrompt`, `88e6edc`, `ce1bc30`.

### D-186 A title bar of its own on every screen of the settings, with a back button for a hidden status bar
- **Status:** ACTIVE. **By:** the owner, 2026-12-22 (titles of one size; the button at the right end, its colours, that it
  acts as the system's back and goes while the status bar is on the screen); the rest by the assistant.
- **Decision:** "Launcher settings" and "Layout creator" have the heading of the pages under them (the style
  `SettingsHeading`), and the action bar is never shown. With "Show notification bar" off every title bar has a back
  button: the global colour with a white arrow, black on a really light colour (D-174). It closes the keyboard first, then
  asks the activity's back dispatcher, so a page's own steps back and questions count. It goes while the hidden bar is shown
  for a while. It never makes the title bar higher, and the whole height of the bar takes its touches.
- **Not included:** the lists of apps ("Start on boot" and the like), which close with a tap beside them, and the screen
  creators, which have no title.
- **Where:** `S/SettingsBackButton`, `S/SettingsSystemBars`, `S/SettingsStatusBar.follow`, `eab5e31`, `169eee7`.

### D-187 A bar's badge is sized by the icon as it is drawn
- **Status:** ACTIVE. **By:** the owner, 2026-12-22 (too large in the vertical bar).
- **Decision:** a picture that fills its cell and fits the icon into it (`BarIconImage`) counts with the icon's own square
  and its seen part, not with the cell. An icon without notifications is bound exactly as before (D-173).
- **Where:** `BadgeViews`, `6bff2a0`.

### D-188 A page indicator over the home screen, whose window the start does not know
- **Status:** ACTIVE. **By:** the owner, 2026-12-23: off by default; dots, diamonds or squares with the current one larger or
  smaller, or a line; on an unseen strip over the whole width that lets touches through, above everything of the launcher
  but the drawer and the statistics; margins of the standard width of the vertical bar (not for the line), a fifth of it
  between the elements, as many as fit, then they move with the pages, with "Infinite scroll" too; a size slider; a
  screen of its place like that of the statistics in apps, with a container three larger elements high, a double tap for
  the middle, the top and the bottom of it, and the colour with its transparency. The rest by the assistant.
- **Decision:** the larger element is a fifth of the standard bar at 100 %, the smaller one 60 % of it; the slider goes from
  50 to 300 %. The line is as thick as the bar under the drawer's tabs and grows with the slider. One colour serves every
  look; until one is chosen the elements are white and the line has the accent. Until it is moved, the container stands
  right above the horizontal bar at the bottom, else at the bottom of the screen. The place is stored as a share of the
  way down, so it means the same after a turn. Every choice is stored at once; OK closes.
- **The row:** off, a tap turns it on; on, a tap opens the dialog and only the switch turns it off.
- **Above and below:** one more sub-window in the bars' layer. The statistics' window stays in its lower layer (D-69), and the
  indicator leaves out its place, which looks the same as lying under it. FYT's own pinned PiP of the 7862 is a task above
  the launcher and covers it, as it covers the bars.
- **Hidden** in the overview and on the small pages of a drag, with the drawer in, and while the keyboard is shown
  (Android 12+ keeps touches from it that pass through another window).
- **The start stays (D-173):** nothing is made with the switch off. With it on, `HomePageIndicator.start` is the last line of
  `LauncherApplication.runDeferredStartupWork`, as D-185's is, and the window comes when the home has been bound and its
  panes up for 2 s and the main thread is idle. So after a cold boot the indicator is not there at first. No view of the
  launcher is made, measured or bound for it.
- **Where:** `PageIndicatorGeometry`, `PageIndicatorWindowRule`, `HomePageIndicator`, `S/PageIndicatorDialog`,
  `S/PageIndicatorEditor`, `S/PageIndicatorCanvas`.

### D-189 The settings' own screens, the owner's points of 2026-12-23
- **Status:** ACTIVE. **By:** the owner, 2026-12-23.
- **Decision:** Back leaves the screen of the page indicator's place by one gesture. The text of a button of the screen
  creators gets smaller until it fits and breaks between words only, and "Indicator color" has the shadow of "Confirm". While
  the status bar is hidden, the screens with movable rectangles say that one at the top moves after a long touch. The
  chosen look of the page indicator has a very faint glow over the whole width of the dialog. In "Choose background for..." the
  chosen tile stands first and has a wider frame, and the "+" of the own colour is always seen. "Home icons" and "Drawer
  icons" have a category "Label" with "Display label".
- **Corrected by the owner the same day:** the "+" is a shade of the tile's colour and keeps its outline, instead of black or
  white. (How it is worked out since 2026-12-25: D-206.) The sample icon of "Icon position" and "Notification badges" is the launcher's own
  icon, drawn as shapes so that it is sharp, a little larger and with a rim; a filled house on a dark disc was another icon.
  "Default" in the picker of the indicator's colour forgets the own colour, and every look then has the global colour of
  the theme and follows it (dots, diamonds and squares were white).
- **Where:** `S/PageIndicatorEditor`, `S/CreatorWordButton`, `S/PageIndicatorDialog`, `S/BackgroundSelectorDialog`,
  `S/ColorTileDrawable`, `S/LayoutSettings.appearance`; `7e19986d`, `80a819e0`, `72854962`, `6c38c090`, `5c894a40`, `366716e4`, `21468745`.

### D-190 Home in the settings goes back to the screen they were opened from
- **Status:** ACTIVE. **By:** the owner, 2026-12-23: a switch in "Launcher management", the twin of the drawer's (D-178), on
  by default.
- **Decision:** a change in the settings builds the pages again on the way back, and a build ends on the start page.
  `L/SettingsHomeReturn` begins with the press of Home in the settings and moves each new build once, between its layout
  and its first draw. A touch, 1.5 s of quiet or 15 s end it. The start and the binding are as they were (D-173); a launcher
  the system ended behind the settings starts on its start page.
- **Where:** `L/SettingsHomeReturn`, `L/HomeReturnRule` (pure), `0de08626`.

### D-191 "Infinite scroll" in the app drawer
- **Status:** ACTIVE. **By:** the owner, 2026-12-23: under "Scrolling direction", seen and in force only with tabs, or without
  them with "Horizontal". Off by default.
- **Decision:** the horizontal pages go round across all tabs, the vertical list goes round its tabs. The option is read when a
  touch comes down and nowhere before it, so making, filling and opening the drawer are as they were (D-173); the pages past
  the ends are filled at that touch.
- **Where:** `L/PageWindow`, `L/DrawerTabGeometry`, `L/TabPages` (pure), `AppsCustomizePagedView.readInfiniteScroll`, `473e4204`.

### D-192 A grid's margins for each edge, and beside a fixed bar
- **Status:** ACTIVE. **By:** the owner, 2026-12-23: "Split margins" as in the widgets' editors; the note "A fixed bar at an edge
  replaces the grid margin on that side" is a switch for each bar, on by default, and off the margin lies between that bar
  and the grid. The vertical bar's is under the horizontal margin, the horizontal bar's under the vertical one (the owner,
  later the same day; one switch for both before).
- **Decision:** both sets of margins are kept, and the edges begin with the values of their axes. The switches are on the
  home grid only, as the drawer has no bar beside its grid. "home_margin_bars", the key of the single switch, is the
  vertical bar's.
- **The start (D-173):** the pages are measured during the start, and `GridMargins` is asked there. With the options at their
  defaults that is one stored boolean more, in memory, and the same numbers.
- **Where:** `L/GridMargins` (pure rules and the keys), `4c38ad67`, `1f6349bb`.

### D-193 The bar's music widget has a page of its own
- **Status:** ACTIVE for the place of the page, its keys and the gestures; what the page is, and "Not included", are
  SUPERSEDED by D-195. **By:** the owner, 2026-12-23: "Music widget" under "Date and time widget" in "Bars", a twin of the home
  widget's page without "Music players and integrations", with the elements as its summary; it takes over "Hide the album
  cover", "Buttons beside the title", "Buttons in one line" and "Title and artist arrangement" with their keys.
- **Decision:** the page has a preview made by the bar's own layouts and sizer, and the two gestures of the bar's date: a tap
  opens the last music app as before until another action is chosen, a long touch opens this page. The long touch is
  given to the widget by the first touch that comes down, not at the binding of the bar.
- **Not included:** hiding the title or the buttons, and "Fit text". `MusicWidgetSizer` and `WidgetBarLayout.apply` size the bar
  while the launcher starts, so both would change the start's path (D-173). "Large text" stays in "Bars": it is for the date
  and the weather too.
- **Where:** `S/BarMusicFragment`, `L/BarMusicPreview`, `L/BarMusicActions`, `9e09aeaf`.

### D-194 One corner radius for every widget of the grid
- **Status:** ACTIVE. **By:** the owner, 2026-12-23: a page "App widgets" in "Home screen layout" with "Freeform widgets", "Allow
  widgets to overlap", a slider "Corner radius" and a sample in the form of the popup menu's editor; the corners are forced on
  every widget of the grid, the date, music and radio included.
- **Decision (the assistant's):** 0 to 32 dp, as seen on the screen whatever scale a widget is drawn at. Until the slider is
  moved, and after "Restore defaults", the widgets keep their own corners. An app's widget is cut to its card, what its
  backgrounds and pictures fill, and a shape that is the card gets the radius too, because a cut cannot fill a corner. A
  widget without a card (a clock on the wallpaper) is left alone: a cut would only take pieces of its text. Where
  something lies beside the card, only the card is rounded. The panes and the statistics are not widgets.
- **The limit until D-196:** round corners painted into a picture stayed when they were rounder than the radius.
- **The start stays (D-173):** without a radius nothing is made. With one, `HomeWidgetCorners.start` is in
  `LauncherApplication.runDeferredStartupWork` next to D-188's, and the first look comes when the home has been bound for 2 s
  and the main thread is idle. So after a start of the launcher the widgets have their own corners at first. Nothing in the
  widgets' host, binding or measuring was changed. Later a look follows each layout of the launcher's window, in the same
  frame.
- **Where:** `L/WidgetCorners` (pure), `L/HomeWidgetCorners`, `L/SpilledBackground`, `S/LayoutSettings.appWidgets`,
  `S/WidgetCornerPreview`.

### D-195 The inside of the bar's music widget is arranged by hand
- **Status:** ACTIVE. **By:** the owner, 2026-12-23: every element of the bar's music widget can be moved as in the home
  widget's editor, with margins and a preview as large; one row of buttons or two stays a switch, the rest is set by hand on
  the preview; no margin in front of the cover, at the screen's edge or after the date.
- **Decision (the assistant's):** `S/BarMusicFragment` is the home widgets' editor (`S/HomeWidgetFragment`) with three
  elements: cover, title and artist, buttons. The bar has no position slider. The editor starts from what the bar shows, and
  nothing is stored until something differs. While no element was moved, the switch of the rows, the lines of the texts and
  the cover arrange the elements again as the bar would: one row below the texts, two rows beside them. "Buttons beside the
  title" is gone from the page; its stored value still decides the arrangement until one is stored. "Fit text" is off
  until chosen, so the texts keep their size and scroll (what it does: D-197).
- **The start (D-173), opened by the owner for this part:** the bar is built while the launcher starts. Without a stored
  arrangement that is one more read of the preferences in memory, and the same views, sizer and callbacks as before; only
  the cover's margin and the search for the screen's edge are gone. With one, `L/BarMusicBox` takes the place of the usual
  inside with the same ids and sizes its children in its own measure, without `MusicWidgetSizer` and a second layout.
- **Where:** `L/BarMusicLayout` (pure), `L/BarMusicBox`, `WidgetBarLayout.apply`, `S/BarMusicFragment`,
  `S/BarMusicPreview`, `music_bar_content_free.xml`, `514644fc`.

### D-196 The corner radius reaches the corners an app painted itself
- **Status:** ACTIVE. **By:** the owner, 2026-12-23: the radius was not forced on some widgets; system, root or Shizuku rights
  may be used, in that order, if they help.
- **Decision (the assistant's):** no rights are used, because they would add nothing. The views of an app's widget are made
  and drawn in the launcher's process, and what the app paints into a picture is painted before it gets there. The only
  value of the system, `system_app_widget_background_radius` (Android 12), would need an overlay for the whole system,
  restarts the activities of all apps and reaches only the apps that ask for it; the units with Android 10 have none.
- Instead the launcher reads the pixels. A background or picture with straight edges is a card, without its shadow, margin or
  invisible parts. A corner painted rounder than the radius is filled with the card's own colour a little inside the edge,
  as opaque as the card is. A widget in sight is looked at before it is drawn again, as new content of the same size
  comes without a layout. A round dial stays round, and a border painted into a picture keeps its own curve inside the
  filled corner.
- **The start stays (D-173):** all of it runs from the first look of D-194 on, and only with a radius chosen.
- **Where:** `L/WidgetPixels` (pure), `L/WidgetPaint`, `L/CornerFilling`, `L/HomeWidgetCorners`, `fdd732db`.

### D-197 "Fit text" in the bar's music widget follows the height
- **Status:** ACTIVE. **By:** the owner, 2026-12-23: 90 % of the free height, and the marquee stays for good.
- **Decision:** the letters, from the top of the ascent to the bottom of the descent, fill 90 % of the height of their area,
  whatever the length of the text. A text wider than its area scrolls, fitted or not. Before, a long title was made small
  enough for the width and no longer scrolled.
- **Where:** `BarMusicBox`, `TextSizeSearch.byHeight`, `ffe9dc4d`.

### D-198 The bar's weather widget has a page, and "Large text" is gone
- **Status:** ACTIVE. **By:** the owner, 2026-12-23: a page "Weather widget" modelled on "Date and time widget", with "Own
  OpenWeather API key (optional)" on it; "Large text" is then not needed.
- **Decision (the assistant's):** the elements are the icon, the conditions, the city and the temperature. A long press opens the
  page, a tap does nothing until chosen. "Restore default" leaves the key alone. The stored value of "Large text" is no
  longer read and not turned into "Fit text", so its users see the usual size until they choose.
- **The start (D-173), opened by the owner for this part:** the bar is built while the launcher starts. Until something is
  changed on the page that is one more look at the preferences in memory, with the same views, sizes and callbacks.
- **Where:** `L/BarWeather` (pure), `L/BarWeatherLayout`, `S/BarWeatherFragment`, `S/BarElementsFragment` (what it shares with
  the date's page), `277b786d`, `20e00bdc`.

### D-199 "Icon position" is on the grids' pages
- **Status:** ACTIVE. **By:** the owner, 2026-12-23. "Home grid" and "Drawer grid" end with it; the stored value and its effect
  are those of D-184. `8da776d0`.

### D-200 The folders of the home screen have a page of their own
- **Status:** ACTIVE. **By:** the owner, 2026-12-23: the row "Folders" in "Home screen layout"; "Choose background" and "Follow home
  screen grid" on its page, a preview of a folder, the shapes of the icons, the seven layouts of the owner's picture in
  another order than there, and a "Label" section; "Edit" of a folder opens the page and the scrim over the other settings goes.
- **Decision (the assistant's):**
  - Nothing is stored by opening the page. Without a choice a folder is built and drawn by the old code.
  - Each part of the label follows the names of the icons until it is set for the folders. The pages leave room for the
    larger of the two names; the pictures of icons and folders stay in line.
  - The order of the tiles: stack (the usual one), line, grids of 4 and 9; fan, rings of 5 and 9.
  - No icon of a layout crosses the outline of the folder; the whole group gets smaller instead.
  - A chosen shape has the colours of the usual picture, light on phones and dark on screens from 600 dp.
  - The drawer's folders keep their own settings and look. (Since 2026-12-24 they have the same page and the same
    choices under keys of their own: D-205.)
- **The start (D-173), opened by the owner for the closed folder:** folders are built while a page is bound. By default that is a
  few more reads of the preferences in memory and three pictures as before. A layout with more icons prepares up to nine.
- **Where:** `L/FolderLook`, `L/FolderPreviewLayout` (pure), `L/FolderIcon`, `S/LayoutSettings.folders`, `S/FolderSample`,
  `S/FolderLayoutChoices`, `f46d4e52`, `43b9bda5`.

### D-201 "Gestures and input": every gesture has the same choice
- **Status:** ACTIVE (not tried on a device, KI-88). **By:** the owner, 2026-12-23: the accepted plan of the page
  (`plan-2026-12-23-gestures-and-input.md` in `prompts/`) with the answers to its questions. The three settings of D-91 are
  replaced by it.
- **Decision (the owner's):**
  - One row of "Home screen layout" in place of four. Thirteen gestures and the Home button (D-202) open the same screen with
    "Actions", "Apps" and "Shortcuts".
  - A gesture that is new starts as "None".
  - "Swipe left" and "Swipe right" count only while the home screen has a single page. With more pages they turn them.
  - "Turn off screen" stays an action of its own.
  - The gear of "Screen lock" opens the page "Screen lock method", not a dialog.
- **Decision (the assistant's):**
  - Nothing is migrated. The swipes up and down and the double tap do what the former settings say until they have a
    choice of their own.
  - The app drawer keeps a way in: with no button and no other input that opens it, "Swipe up" does, and its row says so.
  - Only the drawer and the hidden status bar follow the finger. Every other action comes once, when the swipe is long
    enough.
  - Two fingers count on the pages only; a bar, a pane and the music slider keep them. A swipe of one finger waits 80 ms for
    a second one, but only while a gesture of two has an action.
  - A shortcut an app made is started only where that app could start it itself, as the launcher of a FYT unit runs as the
    system. The shortcuts apps publish are open to the default launcher only; Android sets that.
  - "Double tap to wake" stays on "Screen lock method". The gear in the list of the actions leads there with any choice.
  - (2026-12-26, after the owner's report) The list of the actions has the gear of every action with settings, not of "Screen lock"
    only: "Jump to page", "Expand notifications" and "Expand quick settings" too. The dialog of a gear, once confirmed, makes its
    action the choice.
  - (2026-12-26, after the owner's report that it does nothing) "Haptic feedback" stays touch feedback for Android. The system
    drops it without telling the app while touch feedback or all vibration is off, and in power saving (verified in the
    vibrator service of Android 14 [V]; other versions and Samsung's own service [A]). The launcher does not get around the
    user's setting (D-29): the box vibrates once when it is ticked, and its dialog says what it depends on and opens the
    system's sound settings.
- **The start stays (D-173):** the choices are read at the first touch, the lists when the settings show them.
- **Where:** `L/GestureInput`, `L/GestureChoice`, `L/GestureSettings` (pure), `L/GestureActions`, `L/TwoFingerGesture` (pure),
  `L/GestureShortcuts`, `S/GestureRows`, `S/GestureSetup`, `S/GestureChoiceFragment`, `36083cdb` to `9fe5c4a7`.

### D-202 The Home button has an action of its own
- **Status:** ACTIVE (not tried on a device, KI-88). **By:** the owner, 2026-12-23: Home can run an action, an app or a
  shortcut, with a switch that puts the start page first.
- **Decision (the owner's):** the switch "Start page comes first" is on by default. From another page Home goes to the start
  page, and pressed there it runs the action. Off, it runs the action from every page. "None" is the default and leaves
  Home as it was.
- **Decision (the assistant's):**
  - The button stays Android's. Home pressed in an app brings the launcher and nothing more, and so does Home that closes the
    drawer, a folder, a menu, the overview, a dialog or the notifications. "Return to the previous screen" is as it was.
  - One press can reach the launcher as four signals. What the first one finds counts for all, and the action comes once, with
    the home intent, in a message of its own after the resume.
  - Never after a start, an unlock or a new activity, and not in the first 45 s after a boot. A FYT unit presses Home by
    itself around its sleep, so there it has no action while the unit sleeps and for 20 s after a wake.
  - The notifications and the quick settings open 250 ms later, because the system closes its panels for the same press.
  - An action that shows or hides a bar does not bring back the bar that the press itself has just put away.
- **The start (D-173), opened by the owner for the way back to the home screen:** "with particular care that it does not block the
  threads that start the app". Without an action, and while the pages load, that way asks for one value in memory and
  loads no class of this feature. With one it reads fields and preferences in memory: no file, no call into the system, no
  wait, nothing on another thread.
- **Where:** `L/HomeButtonRule` (pure), `L/HomeButton`, `Launcher.homeButton`, `homeActionDone` and `homeKeepsPage`,
  `WakeDetection.ownHomePress`, `3bf4c7cd`.

### D-203 "Margins" of the layout creator is a slider
- **Status:** ACTIVE (not tried on a device, KI-89). **By:** the owner, 2026-12-24.
- **Decision (the owner's):** in place of the field "Margins (max. 25)" a slider "Margins" in steps of 1, with its value
  beside it as in "Popup menu". The default stays 5.
- **Decision (the assistant's):** the value is stored as before, as a text under the same key, so nothing is migrated and the
  code that reads it is unchanged. A stored text that is no number, or is out of range, shows what the launcher uses for it.
- **Correction:** the message of `0b3e7c40` says that nothing showed the value before the dialog was open. The summary of the
  old row did.
- **Where:** `S/LayoutMargin` (pure), `S/LayoutMarginPreference`, `0b3e7c40`.

### D-204 "Restore defaults" on every page with a look, in one form
- **Status:** ACTIVE (not tried on a device, KI-89). **By:** the owner, 2026-12-24.
- **Decision (the owner's):** "Home icons", "Drawer icons" and "Notification badges" get the button, and the one of "App
  widgets" looks as on the other pages: at the bottom, under the list, with a question first.
- **Decision (the assistant's):**
  - "Home icons" and "Drawer icons": every row of the page and nothing of the other one's. The size of the names is the one the
    launcher works out for the screen again.
  - "Notification badges": every row, "Enable notification badges" too, which is on by default. The question says so.
  - "App widgets": the corner radius alone, as the old button did, and the question says so. "Freeform widgets" and "Allow
    widgets to overlap" decide where widgets are, and turning the second off can remove some; it has its own question.
- **Where:** `S/RestoreDefaults`, `S/LayoutSettings.restorable`, `L/IconTarget.restoreDefaults`, `S/NotificationBadgesFragment`,
  `14001930`, `4fe97c14`.

### D-205 The folders of the drawer have the page of the home screen's folders
- **Status:** ACTIVE (not tried on a device, KI-89). **By:** the owner, 2026-12-24.
- **Decision (the owner's):** the settings of "Folders" from "Home screen layout" (D-200) again for the drawer, in place of the
  category "Miscellaneous". "Folder order" stays, under "Follow drawer grid". "Restore defaults" is for the settings under the
  preview only and never touches the creator of the folders; the question says so.
- **Decision (the assistant's):**
  - One page in the code: `S/DrawerFoldersFragment` is a `S/LayoutSettings`, with the creator's rows above the preview. The looks of
    the two pages are stored apart.
  - Without a choice, and with "Stock layout", a folder is the ring with four icons in a grid it always was, drawn by the old
    code. Each part of the label follows the drawer's icons until it is set for the folders.
  - The picture of a folder stays in line with the icons beside it. In the vertical list a larger name makes the rows
    higher; on the horizontal pages, whose rows are given, it can make the folder's picture smaller.
  - "Restore defaults" puts the order back to "Alphabetically with apps".
- **The start stays (D-173):** the drawer's icons are bound while the launcher starts, and none of that code was changed.
  `L/DrawerFolderStyles` is made only where something was chosen, by one line at the end of
  `LauncherApplication.runDeferredStartupWork` (as D-188 and D-194) or by the settings. It waits until the home has been bound
  for 2 s and the main thread is idle, and then binds the folders again. **What it costs:** after a start of the launcher
  the folders have their usual look until then. Giving them the chosen one at the first bind would open the start, which is
  the owner's to decide. (Since 2026-12-25 it also comes as soon as the user begins to open the drawer: D-209.)
- **Where:** `L/DrawerFolderLook`, `L/DrawerFolderStyles`, `AppsVerticalView.setFolderStyle`, `PagedViewIcon.applyFolderLook`,
  `S/DrawerFoldersFragment`, `S/LayoutSettings.folders`, `94975db4`, `08a7843e`.

### D-206 The owner's points of 2026-12-25 on screens that were there
- **Status:** ACTIVE (not tried on a device, KI-90). **By:** the owner, 2026-12-25.
- **Decision (the owner's):**
  - The "+" of the own colour in "Select background for..." has the chosen colour inside, a little darker or lighter, and keeps its
    outline. It was seen as black.
  - "Order of the bar's elements" stands above "Date and time widget".
  - The closed folder in the preview of both pages "Folders" has the body it has on the home screen and in the drawer. It was
    black.
  - The texts on a grey ground in the layout creator (`DrawView*`) have a gap between them.
- **Decision (the assistant's):** the "+" is 28 steps of the lightness L* darker than the colour, or lighter on a dark one, with
  a white outline on every colour, which is seen on a wallpaper too. The former contrast of 3:1 made it nearly black on every
  colour of a middle brightness. Before a colour is chosen it is a light grey.
- **Where:** `S/ColorTileDrawable`, `S/FolderSample`, `S/CreatorHint`; `f19bf3bd`, `6b4ba776`, `e184c421`, `a72ca14a`. The leak of
  the page indicator's dialog, from the owner's report of LeakCanary: `b7c5bc7c`.

### D-207 Every place has its own two badge colours
- **Status:** ACTIVE (not tried on a device, KI-90). **By:** the owner, 2026-12-25: the home screen, the drawer and each of the
  two bars have one colour for the inside of the badge and one for its number and outline together.
- **Decision (the assistant's):**
  - The keys are `badges_color_<place>` and `badges_number_color_<place>`. Without a choice both are what they were.
  - The colour that was chosen for all badges (`badges_color`) still counts in every place without one of its own. The page
    gives it to each place once, when it is opened, and then the common key is gone.
  - The two rows of a bar are dimmed while the badges of that bar are off.
  - The preview shows one place at a time with its name; a tap on the icon goes to the next place with badges, and a line under
    it says so (the owner, later that day; before, there was an icon for each place side by side). A colour that is chosen
    brings its place into the preview, else the change would not be seen.
- **The start (D-173):** `BadgeStyle.load` runs at the first look at a badge, which can be during the start. It reads a few
  more preferences that are in memory; when it runs and what follows it is unchanged.
- **Where:** `L/BadgePlace`, `L/BadgeStyle`, `S/NotificationBadgesFragment`, `S/BadgePreviewPreference`, `eb96210e`.

### D-208 The chosen colour at the end of the title
- **Status:** ACTIVE (not tried on a device, KI-90). **By:** the owner, 2026-12-25: every preference that sets a colour shows the
  chosen one at the end of its title.
- **Decision (the assistant's):**
  - A filled circle with a thin ring, joined to the last word so that it never stands alone on a line. It is the colour in
    use, so without a choice it is the default one, and it follows a change at once.
  - "Widget text and button color" and the horizontal bar's have a white mark until a colour is chosen, as those texts and
    buttons are white then (the owner, later that day, missed it on the bar's row).
  - No mark where there is no single colour: a picture as the background, no background.
  - Two rows have none: "PiP splash color" chooses a rule and not a colour, and the pair of colours of an icon pack is seen
    on its samples.
- **Where:** `S/ColorMark`, `S/DimmingPreferenceAdapter`, `S/PageIndicatorDialog` ("Position and color"), `3b565858`.

### D-209 The drawer's icons are ready before it is pulled out
- **Status:** ACTIVE (not tried on a device, KI-90). **By:** the owner, 2026-12-25: the icons and folders of the drawer load right
  after the start, or first of all when the user begins to pull the drawer out, even if the start is not over, which then
  has to end properly in the background. The start itself is not touched.
- **Why they were late [V]:** the icons in view are bound at the end of the start, but an icon of a pack or in a shape was
  finished only when it was first drawn, as the drawer opened, and all of them one after another on the one thread of
  `ShortcutEditor.later`. Those that came while the drawer slid in were not seen until it stood, as its picture above the panes
  (`L/DrawerOverlay`) was not drawn again.
- **Decision (the assistant's):**
  - `L/DrawerIcons` keeps the finished picture of every app at the size of the drawer, in at most 32 MiB or an eighth of the
    heap. Only icons of a pack, in a shape, in Material You or edited take part; the others are there at once anyway.
  - After the start (home bound, panes up, list bound, main thread idle) all are made on one thread of the lowest priority.
    An icon in view has up to three threads of its own.
  - A drawer opened before that: only the icons in view are made, and the chosen look of the folders (D-205) is put on at
    once. The work of the start keeps its order. A drawer that comes back with the launcher was opened by nobody and is
    a part of the start.
  - A picture is made again when the icon, "Edit shortcut", the pack, the colours, the shape, night mode, density, language or,
    for a pack, the day changes. The last one is shown until then. A live clock is never kept.
- **The start stays (D-173):** until `DrawerIcons` begins, a bind is the call it was, after one look at a field. It is started by one
  line at the end of `LauncherApplication.runDeferredStartupWork`. **What it costs:** in a drawer pulled out during the
  start, up to three threads work beside it, only then and only for the icons in view.
- **Where:** `L/DrawerIcons`, `L/DrawerFolderStyles.opening`, `AppsCustomizePagedView.onLauncherTransitionPrepare`,
  `DrawerOverlay.refresh`, `455ee62a`.

### D-210 Apps an icon pack does not have: Material You, or the user's own colours for chosen apps
- **Status:** ACTIVE (not tried on a device, KI-90). **By:** the owner, 2026-12-25: of the two ways offered, A (an icon in
  Material You style) with a switch to B (a pair of the user's own colours) for apps chosen from a list, and B for a single
  icon from "Edit shortcut" too.
- **The start was opened for this, by the owner's answer of the same day** to the question when these icons get their look:
  "already during the start". The answer is for `L/IconThemes` and for this only: off by default, off means one more look at a
  preference in memory for an icon of a place with a pack; on, the thread of the icons has one more picture to make for every
  app the pack does not have. Everything else of the start stays frozen (D-173).
- **Decision (the assistant's, within that):**
  - "Home icons" and "Drawer icons" have the switch "Icons for apps missing from the pack" and the page "Custom colors for
    selected apps", each place for itself, only with an installed icon pack. "Restore defaults" covers both.
  - The sign is the app's own monochrome layer (Android 13) where it has one with detail, else it is found in the picture
    (`L/IconGlyph`): what differs from the colour at the rim, or the logo itself where it stands free. So it works on every
    version, also on the 7862. The ground always has the second colour. A picture of one plain colour and a ticking clock
    keep their own icon.
  - The apps that are not on the list are in the colours of the chosen style (since D-215; before that always Material You).
  - The pair of the list begins as the pair chosen for the pack, else as Material You.
  - "Custom colors" of "Edit shortcut" stores the pair (`colors-<hex>`) and no picture, so the icon still follows the shape
    and the pack: an app the pack has keeps the pack's sign. It works with the switch off and without a pack.
  - Without its pack (uninstalled) a place shows the system's icons, as before, and makes none.
- **Where:** `L/MissingIcons`, `L/IconGlyph`, `L/IconThemes.replacement`, `L/IconTarget`, `S/MissingIconsPage`,
  `L/ShortcutEditor.Page.ownColors`.

### D-211 "Icon shape" does not cut the gear of the launcher's "Settings"
- **Status:** ACTIVE (not tried on a device, KI-90). **By:** the owner, 2026-12-25, for the usual icon and for the one in Material
  You (D-210).
- **Decision:** in a shape or in two colours the icon draws itself (`L/SettingsIcon`): the shape is that of the ground under the
  house, and the gear stands over its edge. Without either, and with "Reshape legacy icons" off, it is the picture of the app
  as before. This is the one app the icon code knows by name, as it is the launcher itself.
- **Where:** `L/SettingsIcon`, `L/IconThemes.styleReplacement`, `L/ShortcutEditor.drawable`, `com/android/recycler/BarIconImage`,
  `560edcf3`.

### D-212 No switches for bold text
- **Status:** REJECTED. **By:** the owner, 2026-12-25: asked for a switch under every "Text color", then took it back when
  asked whether the names under the icons and the texts of the widgets and the bar, which the start makes, could have it
  during the start.

### D-213 Material You without an icon pack
- **Status:** ACTIVE (not tried on a device, KI-91). **By:** the owner, 2026-12-25, chosen from the features offered.
- **Decision (the assistant's):**
  - A fourth choice under "Icon theme" of "Home icons" and "Drawer icons". Every icon is made from the app's own one, as those of
    the apps a pack does not have (D-210), and "Custom colors for selected apps" lists all apps.
  - It is stored as what the code of the icons knew already: no pack, themed, `missingKey` on (`IconTarget.withoutPack`). So
    nothing that finds or draws an icon was changed, also not for the start (D-173). The user's own value of the switch
    waits in `<missingKey>_with_pack` and comes back with any other choice.
  - Themed icons without a pack from the shared settings before 2026-12-16 are not this: the switch is off there, and they
    stay as they are.
- **What it costs [V in the JVM]:** off, nothing. On, the thread of the icons makes one picture for every icon, about 5 ms each,
  also during the start, which is what the owner allowed for these icons (D-210). Since D-216 only once: the next start has them
  from the disk.
- **Where:** `L/IconTarget`, `L/IconThemes.missingSample` and `samplesWithoutPack` (both only for the settings),
  `S/LayoutSettings.appearance`, `62e483c`.

### D-214 A backup of the settings and the layout in one file
- **Status:** ACTIVE (not tried on a device, KI-91). **By:** the owner, 2026-12-25, chosen from the features offered: today a new
  installation loses everything.
- **Decision (the assistant's):**
  - Two rows in "Launcher management". The file is a zip that the user puts where they like; without an app for files it goes to
    `Download/Launcher66_Backup`, and the restore offers what lies there.
  - **In it:** the default preferences but for the list below, the four other files the user fills (`BackupScope.LISTS`), the
    tables `favorites` and `workspaceScreens`, the fit and the free frame of every widget, the pictures of "Edit shortcut", the
    day and night wallpapers and the imported CAN bus library.
  - **Not in it, and kept on the device by a restore:** the sign-in of Spotify, the OpenWeather key and any key named like a secret,
    also one added later; where the user is; what is true of one device (chipset, system settings the launcher changed); the
    state of now; the capture of logs. The file may lie where other apps read it. The client id of Spotify is in it: it is
    no secret. `BackupScope` is the one place that says this; a new key is in the backup unless it is named there.
  - **A restore ends the process** the way "Restart launcher" does (D-138), so the start reads a layout as it always does and was
    not changed (D-173). What is replaced is replaced after the settings have closed, on the thread of the model, the tables
    first and in one transaction: if that fails, nothing has changed.
  - **Widgets:** one the launcher still owns keeps its id. For any other the system is asked before anything is replaced; one the
    user refuses, or whose app is missing, is left out. The launcher cannot carry over what a widget's own app stores.
  - A file of a newer format is refused, a damaged one too. A backup of an older launcher goes through the same migrations as an
    update. Another screen gets a line in the question, no conversion.
- **Rejected:** Android's own backup (`allowBackup`): a change of the manifest, no file for the user, and not there on the units.
- **Where:** `L/BackupFile`, `L/BackupScope`, `L/LauncherBackup`, `S/BackupWork`, `S/LauncherRestart`.

### D-215 The icons for apps missing from a pack are in the colours of the chosen style
- **Status:** ACTIVE (not tried on a device, KI-92). **By:** the owner, 2026-12-25: their colours are to go with the style by
  themselves (Standard, Light, Dark, Custom colors). Changes D-210.
- **Decision (the assistant's):**
  - "Custom colors" gives the pair that was chosen for the pack. In every other style, "Alternative" and "Material You" too, the
    pair is read from up to 12 icons of the pack as they are shown in it, first of all those of the user's own apps: the colour
    of the ground and the strongest one of the sign (`IconGlyph.pair`).
  - A pack has a pair when more than half of these icons have the same two colours. One whose icons are of all colours has none
    and gets Material You: by day for "Light", by night for "Dark", else as the system is now. Under lines without a ground
    comes the shade of Material You they are seen on.
  - The user's own colours (the list, "Edit shortcut") come before the style, and Material You without a pack stays as it is.
- **The start:** nothing new with the switch off. With it on, the thread of the icons reads the pair once for a style of a pack; it is
  kept with the icons (D-216).
- **Where:** `L/IconGlyph`, `L/MissingIcons.pairOf`, `L/IconTarget.missingStyle`, `L/IconThemes` (`Pack.missingStyle`), `ca914b36`.

### D-216 Icons that were made once are restored after a reboot
- **Status:** ACTIVE (not tried on a device, KI-92). **By:** the owner, 2026-12-25: a set of icons, once made, is to be saved in a
  cache in the form that is restored the fastest at a reboot.
- **The start was opened for this, by that request,** for reading the icons that `MissingIcons` makes, and for nothing else: with
  "Icons for apps missing from the pack" and "Material You without an icon pack" off it is one more look at a preference in memory.
  On, the thread of the icons opens one file behind the pack and has the icons from it, where it opened every app before.
  Nothing is written until the start is over and no icon was added for 3 seconds. The rest stays frozen (D-173).
- **Decision (the assistant's):**
  - Two sets (`L/IconSet`), each one file in the cache of the app. `icons-made`: the signs of the apps, which are the same in every
    colour and shape, the finished pictures on the home screen, in folders and on the bars, and the pairs of D-215.
    `icons-drawer`: the finished pictures of all apps of the drawer (D-209), not only the made ones. They are
    read after the start, or when the drawer is opened. Each is up to 32 MB (since D-217). A third set is D-217.
  - The form (`L/IconSetFile`): the file is mapped into memory, only its table is read at once, and it has the pixels as a bitmap has
    them, runs of the same pixel written once. **Corrected by D-217:** the "0.1 ms, 0.4 ms from a PNG" that stood here was measured
    on drawn icons in two colours with code the JVM had compiled. With real icons and code that runs for the first time, as at a
    start, the form of `f4afb2fc` was no faster than a PNG. To make the icons anew still costs far more than to read them.
  - An icon is used only while everything it was made from is the same: the app and the pack by the time of their last update, the
    launcher's own build, Android's build, languages, density, look; in the drawer the pixels of the app's icon too. Day and
    night are kept beside each other. A calendar of a pack is made anew, a clock is never kept.
  - A damaged file is noticed by its checksums, and the icons are made again. The files are in no backup (D-214).
- **Rejected:** the PNG cache of the packs (`IconPackDiskCache`): slower, a file for each picture, and its limits are protected.
- **Where:** `L/IconSet`, `L/IconSetFile`, `L/IconFrame`, `L/MissingIcons.of` and `frame`, `L/IconThemes.preload`, `L/DrawerIcons`,
  `f4afb2fc`.

### D-217 Every icon of the start is restored in the fast form, the standard ones too
- **Status:** ACTIVE (not tried on a device, KI-93). **By:** the owner, 2026-12-25: the same saving for all icons, also the standard
  ones, so that every start and reboot is quicker.
- **The start was opened for this, by that request,** at two places and for nothing else: where a worker decodes an icon's PNG
  (`AppIconDiskCache`) or a shaped picture's (`IconPackDiskCache`), it asks the set `icons-ready` first. Which icons are read, when,
  by which thread and in which order, what is still valid, the budgets in memory and the frames in between are as they were. A
  picture that is not in the set costs one look into a table more than before. The main thread decodes its PNG as ever and
  touches no file. The rest stays frozen (D-173).
- **Decision (the assistant's):**
  - **The PNGs stay** and stay in charge. A picture in `icons-ready` is known by the length and two checksums of its PNG, or by the key
    of the shaped picture, so an updated app, another language or shape can never bring an old icon back.
  - An icon that was drawn in a start is put into the set with its PNG: the next start has it. Shaped pictures are taken only until the
    start is over, as those of the drawer are in `icons-drawer`.
  - **The form was made faster,** for all three sets: a run is written once from 16 equal pixels on instead of 3, one array serves
    all icons, and an icon without a clear pixel is marked. [V in the JVM, 154 px as on the A55, half of them real icons, the files not
    in memory, code not compiled | compiled] 195 standard icons in 33 | 23 ms, 54 | 51 ms from their PNGs; 40 shaped pictures in
    11 | 8 ms, 29 | 24 ms from theirs. A device is slower and busier; what it gains is unknown until KI-93 is done.
  - **The price is space:** about 40 KB for an icon instead of 8, so some 8 MB for the 195 of the A55. Each set is at most 32 MB and
    drops what was used longest ago.
  - **Fewer writings:** a file is written as a whole, so less than an eighth of new pictures waits for 60 quiet seconds, not 3.
- **Rejected:** the pixels as they are, without runs: as fast in memory, but 2.6 times the bytes to read from a slow disk at a boot.
  To replace the PNGs: a damaged or cleared file would then cost the opening of every app.
- **Where:** `L/IconSet.READY`, `decode`, `encoded`, `shaped`; `L/IconSetFile.show`; one line each in `L/AppIconDiskCache` (its decoder and
  `saveNow`); `L/IconPackDiskCache.restore` and `Frame.remember`; `da9114c9`.

### D-218 `README.MD` is edited only with the owner's explicit consent
- **Status:** ACTIVE. **By:** the owner, 2026-12-27.
- **Decision:** no session changes `README.MD` on its own. A new feature, an older brief or an outdated sentence is no consent; the
  session names it in its report. It holds no descriptions of rounds and no lists of changes by date.
- **Reasoning:** the owner never asked for the long descriptions from "App drawer, badges, gestures and widgets (round 28)" to
  "2026-12-26" and had them removed, and the section of the music widget cut to what a user cannot see for themselves.
- **Where:** `claude/CLAUDE.md`. The removed text is in git, before this decision's commit.

### D-219 The search field never makes its window move
- **Status:** ACTIVE (not tried on a device, KI-94). **By:** the owner, 2026-12-27 (the fault: with the keyboard a narrow strip came at
  the top and the page went down a little) / Assistant (the fix).
- **The cause [V in AOSP's code, and in a test on the framework's own `ViewRootImpl`]:** when the keyboard opens,
  `ViewRootImpl.scrollToRectOrFocus` moves the window until the focused field is between its visible insets. From Android 15 QPR2
  `InsetsState.calculateVisibleInsets` counts the camera cutout too, also while the status bar is hidden. The page then lies
  under the cutout, so a field near the top counted as covered.
- **Decision:** the field of `L/AppSearchBar` reports an empty focused rectangle and asks for no place on the screen, so there is
  nothing to move for. It is always in view above the keyboard. One class serves the drawer, the widgets and the lists of apps
  and shortcuts.
- **Not on Android 10 and older:** there the system brings the status bar itself with the keyboard, over the field, and the move
  is what keeps the field in view (KI-94).
- **The start:** the drawer's field is made there as before, only as a subclass of the same `EditText`; no step was added.
- **Rejected:** `adjustNothing` for the window: the cutout counts with it too.

### D-220 "Screen lock" on the FYT 7862: what turns its screen on, and a lock without a sleep
- **Status:** ACTIVE (not tried on a device, KI-95). **By:** the owner, 2026-12-28 (work out from the decompiled `com.syu.ms` how the
  7862 unlocks its screen and turns it on with gestures, and bring "Screen lock" up to date for it; the plan with the lock screen
  was accepted) / Assistant (the way).
- **What the unit does [V in `archive/decompiled/7862`, not seen on a unit]:**
  - **The black screen is no sleep.** `C_BLACKSCREEN` (0 on, 1 off, 2 the other one) makes `com.syu.ms` tell the MCU; Android stays
    awake. The power button does the same while Android is awake (`PhoneWindowManager.interceptPowerKeyDown`, key 321).
  - **The first touch anywhere ends it.** The framework's `MGesture` watches all touches and tells `com.syu.ms` of each that comes
    down, which tells the MCU to turn the screen on. There is no gesture for it. The watcher takes nothing away: the same touch
    reaches the launcher.
  - **Both ways to lock put the device to sleep** (the accessibility service's action and `DevicePolicyManager.lockNow`), and
    `LsecPower.sleep` turns GPS and Bluetooth off and switches USB over. The power button wakes it. A touch does only if the touch
    screen's driver says so [U]; `com.syu.ms` has no call that wakes the device for a gesture.
- **Decision, on the FYT 7862 only:**
  - The toast of "Turn off screen" promises a touch while `com.syu.ms` is connected. In place of the greyed "Double tap to wake" the
    page says what turns the screen on. The warning of the two older ways says what their sleep does.
  - A touch that comes down on a black screen is not the first of two taps: with "Turn off screen" on the double tap, two taps
    turned the screen on and off again. Only the taps are left out, a swipe still counts.
  - **"Lock without sleep"** (`UnitLock`, stored as `without_sleep` in `screen_lock_method`): the lock screen through
    `IWindowManager.lockNow`, then the black screen. It needs the system's uid, so the system flavor alone has it. It is the first
    choice when locking gets allowed and no method was ever chosen; a stored choice and an install that already locks stay as
    they are.
- **The start was opened for one condition,** by the owner's word (2026-12-28): `DoubleTapActions.needsAccessibility`, which the
  permission flow asks soon after a start, says no for a gesture that locks without a sleep. The rest is as it was; the setting
  `double_tap_to_wake` is still written at the start (D-143), though it does nothing there.
- **Not done:** the gestures of two to five fingers that `com.syu.ms` binds itself (its module 18). A map from the factory can
  have one that turns the screen black or on; which one a unit has is [U], and it is the user's setting (D-29).
- **Other units:** the archive has no `com.syu.ms` of the 7870, so nothing changed there [U].
- **Where:** `L/UnitLock`, `L/DoubleTapActions`, `L/ScreenOffPlan.endsWithATouch`, `L/HomeGestures.wakesScreen`, `S/GestureSetup`,
  `S/LayoutSettings.lockMethod`, `5e921809`, `35a69b8c`, `270e3d17`.

### D-221 The page indicator: the strip of its screen, and a line that shows its size
- **Status:** ACTIVE (not tried on a device, KI-95). **By:** the owner, 2026-12-28 / Assistant (the numbers, in the accepted plan).
- **Decision:** the strip of the controls in the screen of the indicator's place is as high as the horizontal bar while "Resizable
  horizontal bar" is on, as in the screen creator; off, the layout's height stays. It is at the bottom also for a bar at the top.
  "Size" makes the line thicker than its share above 100 %: 1 dp at 50 %, 2 dp at 100 % as before, 7 dp at 200 % and 12 dp at 300 %
  (it was 4 and 6). The container goes by the elements, as before.
- **The start:** only the number the line is drawn with changed.
- **Where:** `S/PageIndicatorEditor`, `L/PageIndicatorGeometry.lineDp`, `L/PageIndicatorPainter`, `421aef06`, `e85e47af`.

### D-222 The radio's station beside its track, and what the FYT 7862 can say about a station
- **Status:** ACTIVE (not tried on a device, KI-96). **By:** the owner, 2026-12-31 (the switch, the dialog with the three orders, on
  both units) / Assistant (off by default, what the second line holds then, its place under "Programme type of the radio").
- **Decision:** "Station name next to the track" in "Music Widget", under "Programme type of the radio" and hidden where that one is. Off
  by default: the two lines stay those of D-112. On, a tap on the row opens the order: "track - station", "station - track"
  or "track (station)". While the station sends a text (RT), the first line holds the text and the station, by its name or else by
  its frequency; the second has the programme type (with its switch) and the frequency of a named station, or the band. Without a
  text nothing changes, and a text that only repeats the name is not joined to it.
- **What `com.syu.ms` passes on (read in the decompiled code):** PS is code 26 and RT code 13 of module 1 on both units. On the 7862
  they come only from a tuner that `com.syu.ms` runs itself: `sys.fyt.radio_type` 1, or 4 with its NativeRadio, with RDS in the
  tuner (bit 4 of `persist.fyt.fm.surport`) and switched on in the radio app (`persist.fyt.fm.rdsstate`). With type 3, or 4
  without NativeRadio, `com.syu.radio` drives the tuner and passes on the frequency alone: the name is then the one in
  `/sdcard/radio_logo` or `/sdcard/fmbd/fmbd.txt`, and there is no text. `StockRadioSource.dump` prints the three properties.
- **The texts are cleaned (`RdsText`):** "PS:" in front of a name goes, a text ends at its first null character, and a text of dashes, a
  programme type or a state of the app ("Searching") is none.
- **On the 7870** the name typed for a station in `com.syu.media` comes before the name of its logo, from a row without a city or
  from a favorite: another city's row has another station on the same frequency.
- **Where:** `RadioLines.StationPlace`, `RdsText`, `RdsPty.isLabel`, `RadioStationState` (pure, tested), `StockRadioSource`,
  `S/SwitchDialogPreference` (the row of D-188, shared now), `S/MusicWidgetFragment`, keys `music_radio_station` and
  `music_radio_station_place`.

### D-223 Reading com.syu.media: no answer is no pause, and one player does not push the other out
- **Status:** ACTIVE (not tried on a device, KI-96). **By:** the owner, 2026-12-31 (the seven corrections, from the assistant's list).
- **Decision:**
  - A play state that could not be read is unknown, not "paused": the widget keeps what it shows, the next second reads
    again, and neither play/pause nor the resume after a restored channel is sent from it.
  - Music and online radio of `com.syu.media` can both say that they play. A player takes the widget over when it starts (its
    last read said "not playing") or when the one shown does not play; a player that merely goes on playing does not.
  - BT sends title, artist, album and length one after another: a change is shown once, 300 ms after the first of them.
  - The tag "unknown" is no title: the file's name is shown.
  - The connection to a player whose service went is made again after 500 ms (it was 5 s), and then every 5 s for a minute while
    the package cannot be bound.
- **The start:** nothing new is made, registered or awaited there. The first binding of the players, its order and its time are
  as they were; the first song of BT and the first read of a player are shown without a wait.
- **Where:** `SyuMediaClient`, `StockKindArbiter` (pure, tested), `StockBtSource`, `StockTitles.titleOrFileName`.

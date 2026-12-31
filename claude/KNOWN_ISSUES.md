# Known issues

As of 2026-12-20, the latest A55 reboot log is from 20:22 (installed at 20:08).
See KI-79 for the comparison with 20:09 and 15:40 and PROJECT_STATE.md for the pending FYT device check.

Previously, 2026-12-19, late night (`testBranch` after `b992c911`: the owner's A55 logs of 21:18, 21:20 and 21:24; the frame and the menu work (D-163); the next home replaces the wallpaper-only one once drawn, D-169, KI-81; an open folder is the frame, D-168, KI-80; the status bar's colours once the home is stable and no gap at a raise, D-167, KI-82; not tried on a device). Before it, 2026-12-19, evening (`testBranch` after `7f4c2ebf`: the owner's A55 reboot log of 15:53; the bars' menus, a folder's Edit and "Default" work; the resize frame goes only for a touch outside it, D-160 replaces D-158; the SIM's network no longer empties the icon cache, D-161, KI-79; the black screen came back for 2.5 s and the wallpaper-only home now waits for the lock screen to leave, D-162, KI-81; not tried on a device). Before it, the same day, later (`testBranch` after `b049b2c4`: the owner's A55 reboot log of 01:59; the widgets work, so KI-75 is closed; Camera's and Drive's icons were the owner's choice in Edit shortcut, so KI-77 is closed, and "Default" takes such a choice back, D-155; the bars' menus, a folder's Edit and the resize frame, D-156 to D-158, KI-80; the start measured, D-159, KI-78 and KI-79; not tried on a device). Before it, the same day (`testBranch` after `34e6d661`: the owner's A55 reboot logs of 01:12 and 01:14; the black screen is gone, so KI-74 is closed; the widget host's id the same in every start, D-154, not tried on a device, KI-75; a pack that gives no icon says why, KI-77). Before it, 2026-12-18, late (`testBranch` after `dd44374e`: the owner's A55 log of 23:38; LeakCanary's install off the unlock's main thread and the lazy providers made before the unlock, D-152; the widget host listening again at every return to the home screen, D-153; not tried on a device, KI-74 and KI-75). Before it, the same day (`testBranch` after `92b7abe2`: the A55's reboot log; the start watched from the process start, the wallpaper-only home handing off once drawn and before StrictMode, the widgets refreshed after a boot; not tried on a device, KI-74 and KI-75). Before it, 2026-12-15, late night (`testBranch` after `119853e`: the owner's A55 test of `7a5215f`; the drawer over the home screen and the PiP panes in an overlay window, both going only at its end; the lift's rules; no crash when the system shows the bar during a drag; the bar's state logged after a return; not tried on a device, KI-73). Before it, the same night (`testBranch` after `7a5215f`: the surface under the shown bar over the PiP panes, the bar hidden at once on the return, the status bar and the app drawer under the finger; not tried on a device, KI-72). Before it, the same evening (`testBranch` after `3233066`: the user's time held by the shown bar, no swipe strip over the top of the page, the home screen's horizontal bar counted on the creator's box, the item menu's text on a 2000x1200 screen, the double tap to wake log; not tried on a device, KI-71). Before it, the same day, later (`testBranch` after `6a8d335`: the bar a swipe from the top brings taken as the window's own at once, so that the surface under it works; not tried on a device, KI-71). Before it, the same day (`testBranch` after `82dbc99`: the owner's A55 test of KI-71 and its two fixes, the settings and the screen creator with no room for a hidden bar's camera cutout, the pages that follow the action bar, the surface under the bar from the bar's real height; not tried on a device, KI-71). Before it, 2026-12-14, late night (`testBranch` after `7bc4305`: a hidden status bar's second swipe down, its time, the surface under it and the settings without it, "System bars" in two categories, the layout pages' greyed rows, "Lock screen" chosen without a jump; not tried on a device, KI-71). Before it (`testBranch` after `6dd6598`: the item menu's text on FYT units, "Allow screen lock" and "Double tap to wake"; not tried on a device, KI-70). Before it (`testBranch` after `c58f592`: on FYT units the new screens of the settings, the shortcut editor and the item menu at the unit's own density; not tried on a device, KI-70). Before it, the same night (`testBranch` after the owner's last requests of the day, `02383fa` … `951817b`, CI run 688; none of it was tried on a device, KI-70). Before it, the same evening (`testBranch` after the owner's further requests of the same day, `d3f1304` … `071ae68`, CI run 687; none of it was tried on a device, KI-70). Before it, the same day, later (`testBranch` after the owner's requests of the same day, `c8ec0bf` … `c351c6f`, CI run 686; none of it was tried on a device, KI-69). Before it, the same day (`testBranch` after the owner's commit `dad0684` and four fixes; what they ask of the devices, and what the review of `dad0684` left, is in KI-68. Before it, 2026-12-10: `testBranch` after round 37 and its folder fix; the owner confirmed round 37 the same day, KI-66 closed; the folder fix waits, KI-67. Before it, after round 37: the panes after a quick open and close of the drawer, the drawer's badges above everything in it and the horizontal pages moving only sideways, none of which was tried on a device; what it asks of the devices is in KI-66. Before it, the same day: after round 36; what it asks of the devices is in KI-65, and the owner's A55 log of round 36 is in KI-66. Before it, 2026-12-03: after round 35, the item menu and the app's notifications, none of which was tried on a device; what it asks of the devices is in KI-64. Before it, the same day: after round 34; what it asks of the devices is in KI-63. The owner confirmed round 33 on the A55 and the 7862 the same day, so KI-62 is closed (the round 34 report). Before it, 2026-12-03: after round 33; the owner's A55 result for round 32 is in KI-61. Before that, 2026-12-02: after round 32; the owner's A55 result for round 31 is in KI-60. Before that, 2026-11-27, evening: after round 30; the owner's results for round 29 are in KI-55, for rounds 27 and 28 in KI-51; the 7870 tester's results are awaited, see `checks/7870.md`). KI-46 closed 2026-11-25 by the 7862's log; KI-22, KI-28, KI-37, KI-50 and KI-52 closed 2026-11-27 (the round 29 report); KI-54 and KI-56 closed the same evening by the owner's test (the round 30 report). One list of what is open today,
rewritten on 2026-11-18 at the owner's request. What was fixed or closed has been taken out; it stays in git
and in the reports (`reports/`, `chat_archive/`). Sources: the code, git, CI, the briefs, the chat reports and
the owner's results.

**Kind:** *problem* (the code, git or CI shows it) · *limit* (known, and decided or inherent: do not "fix" it
without asking) · *unverified* (a report or a code reading suggests it, or a change was never confirmed on a
device: check before acting on it).
**Status:** open · partial · watching (a fix is in, the owner's result is awaited) · accepted.

Add a new issue at the end with the next number. Numbers are never reused; a closed issue is removed from this
file and named in the round's report.

| ID | Issue | Kind | Status | What is awaited |
|---|---|---|---|---|
| KI-01 | OpenWeather API key hardcoded in public source | limit | accepted (D-26) | — |
| KI-02 | Public platform signing key committed | limit | accepted (D-02) | — |
| KI-04 | Baseline Profile probably stale | problem | open | the owner regenerates it on a device |
| KI-05 | Android 8–10 through the VD host never run on a device | unverified | open | one device each: 8.0, 8.1/9, 10 |
| KI-06 | Few tests of views | problem | partial (Robolectric since 2026-11-18, D-68) | more view tests with each change |
| KI-07 | Repository footprint | problem | open | the owner's call (R-5) |
| KI-08 | Very large classes and legacy AOSP TODOs | limit | accepted (policy) | — |
| KI-10 | Unreleased work: version still 1.2.1 | problem | open | the owner's release |
| KI-11 | Heavy cold start after a reboot | problem | partial | profiling on a device |
| KI-12 | Reliance on hidden APIs and reflection | limit | accepted | — |
| KI-13 | Shizuku host limits | limit | accepted | — |
| KI-14 | `com.syu.media` favorites limits (7870) | limit | accepted (D-14) | — |
| KI-15 | Pinned PiP limits | limit | accepted | a log from a unit where it fails |
| KI-16 | A standard ("phone") 1.2.1 cannot update itself | limit | accepted | — |
| KI-17 | Lint is weak in this project | problem | open | — |
| KI-18 | Framework warnings in logs | limit | accepted (D-15) | — |
| KI-21 | The stats window on the 7862 while pages scroll | limit | accepted | — |
| KI-23 | Translations are machine-written and unreviewed | problem | partial (a machine check) | native speakers |
| KI-25 | Older changes with no device confirmation on record | unverified | open | the owner's result for each |
| KI-26 | Code observations from reviews | unverified | partial | a re-check of the four left |
| KI-27 | Limits of the home-screen guard | limit | accepted (D-28) | — |
| KI-29 | "Changes do not work on the 7870" | unverified | open | the tester's reply |
| KI-31 | StrictMode reports inside the framework (A55 log of 2026-11-09) | problem | partial | — |
| KI-33 | Some settings of the home screen only with the user layout on | limit | accepted (D-85) | — |
| KI-44 | The GPS of the fuel statistics only while something needs it | unverified | partial | a unit whose code check waits for a drive |
| KI-48 | The 7870's covers and the position slider | unverified | watching | the tester's result and log (round 26) |
| KI-49 | The canbus script's `--launcher .` needs the decompiled folders, now zips | limit | accepted (the owner, 2026-11-22) | — |
| KI-51 | Round 28 on a device: what the A55 has not shown yet | unverified | watching | the owner's results for A3, A6, D1 to D3, I1, I2 (the A55) and the 7862 |
| KI-53 | The release build of the settings' preferences (A3) cannot be tried in a session | unverified | watching | a release build by the owner |
| KI-55 | Round 29 on a device: what the owner has not shown yet | unverified | watching | the owner's results for the points below that round 30 did not take up |
| KI-57 | The drawer's changes of rounds 29 and 30 have no view test | unverified | watching | the owner's test of the drawer on the A55 and the 7862 |
| KI-58 | R8 keeps every CAN bus callback in a release | limit | open (the owner's call) | — |
| KI-59 | Round 30 on a device | unverified | partial (the A55 confirmed, 2026-11-28) | the owner's test on the 7862 |
| KI-60 | Round 31 on a device | unverified | partial (the A55 confirmed, 2026-12-02, but for three points taken up by round 32) | the owner's test on the 7862, the tester's RDS on the 7870 |
| KI-61 | Round 32 on a device, with four causes assumed [A] | unverified | watching (the A55, 2026-12-03, and the 7862 with round 33, 2026-12-03, confirmed; the leak and the slowness after hours under watch) | the owner's longer watch on the A55 and the 7862, with the log lines named below |
| KI-63 | Round 34 on a device, with two inputs assumed [A] | unverified | watching | the owner's test on the A55 and the 7862, with the log lines named below |
| KI-64 | Round 35 on a device: the item menu and the app's notifications, with four points assumed [A] | unverified | watching | the owner's test on the A55 and the 7862, with the log lines named below |
| KI-65 | Round 36 on a device: the drawer's opening and close, the PiP gate, the stock screen's gate, the 7862's boot | unverified | watching | the owner's test on the A55 and the 7862; the A55's PiP after the drawer failed (KI-66) |
| KI-67 | The folder's window gone at once when an app starts, on a device; the rebuild flag that outlives the rebuild | unverified | watching | the owner's test on the A55 and the 7862 |
| KI-68 | The owner's commit `dad0684` and its fixes (the shortcut editor's crash, StrictMode, CI); the icon theming on the main thread, 57 locales without the new strings | unverified | watching | the owner's test on the A55 |
| KI-69 | The owner's requests of 2026-12-14: the restart, "Not set as default", the icon shapes, the shortcut editor in place and in the drawer, the stats window at the seam, the stock layout's basic look | unverified | watching | the owner's test on the A55 and the 7862 |
| KI-70 | The owner's further requests of 2026-12-14: the editor's names and pictures with "Stock layout", the shape on edited pictures, "Reshape legacy icons", the system bars, the vertical bar's corner at the seam, "Gallery app", the new screens' size on FYT units, the item menu's text on FYT units, "Allow screen lock", "Double tap to wake" | unverified | watching | the owner's test on the A55, the 7862 for the system bars, the new screens' size, the item menu's text and "Double tap to wake" |
| KI-71 | A hidden status bar: the second swipe down, the user's time, the surface under it (a swipe up over the bar itself only on FYT units), the settings without it; the layout pages' greyed rows; "Lock screen" without a jump. The A55, 2026-12-15: the swipes down work; three faults fixed by `faea67f`, `82dbc99`; then nothing under the bar reacted, the bar was never the window's own, fixed by `6a8d335`. Both devices, the same day: the time, the top of the page and the creator's rectangles fixed by `ef56509`, `4dfde68`, `2313edf`; the surface on the A55 not found. The A55, later: the time and the rectangles work; the surface works beside a PiP pane but not over one, and the bar stayed on the return from an app: both in KI-72 | unverified | watching | the owner's test of `ef56509` … `2313edf` on the 7862, with the log lines named below |
| KI-72 | The surface under the shown bar over the PiP panes, the bar hidden at once on the return, the status bar and the app drawer under the finger (D-144 note, D-145). The A55, 2026-12-15, later: none of it worked, and a swipe from the top edge took the launcher down; the causes and their fixes in KI-73 | unverified | watching | the owner's test of KI-73 on the A55 and the 7862 (the surface over a pane comes with it) |
| KI-73 | The drawer over the home screen and the PiP panes in an overlay window, both going at its end (D-146); the lift's rules; no crash when the system shows the bar during a drag; the bar's state after a return | unverified | watching | the owner's test on the A55 and the 7862, with the log lines named below |
| KI-76 | `SettingsStatusBarViewTest` fails locally in the full suite: a StrictMode disk read in `SettingsTextScaleSeekBarPreference.getValue` | problem | open | a look at why the default preference file is not loaded there |
| KI-78 | The Shizuku VD host connects 10-18 s after its bind on the A55, and the PiP panes wait for it; bound without the debugger's options since `549cfa5c` (D-159), 10.8 s at 15:53, 1.9–4.1 s on 2026-12-20 | problem | watching (the cause is [A]) | the owner's next reboot log: `Shizuku VD host connected N ms after the bind` |
| KI-79 | The loader after an unlock on the A55: the workspace 2.5-7.2 s, the app list 14-18 s; at 15:53 the SIM's network emptied the icon cache (fixed, D-161) | problem | open (measured since `a7871ba1`, D-159) | the owner's next reboot log: `Since the last start: …`, `workspace loaded … (…)`, `app list loaded …`, `icon disk cache …` |
| KI-80 | The owner's requests of 2026-12-19: "Default" in Edit shortcut, the home's actions and the outside touch in the bars' menus, a folder's settings alone (confirmed at 15:53); the frame and the menu (D-163, confirmed at 21:18); an open folder as the frame (D-168) | unverified | watching (the folders) | the owner's retest of vertical swipes and the three-dot menu (D-171) |
| KI-81 | A black flash after the SIM PIN in two of three boots with D-169 | fixed | D-170 confirmed at 03:26 | Watch for a recurrence |
| KI-82 | Stable startup colours with D-167, flicker when closing the drawer with auto-hide off | problem | D-172 awaiting device test | Repeat the close with a fixed theme fill, then with auto-hide |
| KI-83 | Editing a drawer app icon leaves its folder preview stale | problem | fixed locally, awaiting device check | Save and reset in both drawer layouts |
| KI-84 | The owner's eight requests of 2026-12-22 on a device (D-174 to D-180); a first tap after a start can still be the old window's | unverified | watching | the owner's test, above all on the 7862 (Android 10): taps in the status bar's place |
| KI-85 | The owner's second list of 2026-12-22 on a device (D-177 as amended, D-181 to D-185) | unverified | watching | the owner's test: the reminder over the panes and the pinned PiP of the 7862, Android's question, the nine places of an icon |
| KI-86 | The owner's third list of 2026-12-22 on a device (D-184 as amended, D-186, D-187) | unverified | watching | the owner's test: the badges of the vertical bar, the arrows on the 7862, the back button while the status bar is hidden |
| KI-87 | The page indicator of 2026-12-23 on a device (D-188) | unverified | watching | the owner's test: over the panes and both bars, a swipe with "Infinite scroll", the drawer, a reboot with the switch on and off |
| KI-88 | The owner's lists of 2026-12-23 on a device (D-189 to D-202) | unverified | watching | the owner's test: the gestures of two fingers and the Home button's action on the units, Back from the indicator's place, the widgets' corners, Home in the settings, the drawer's "Infinite scroll", the grids' margins, a reboot with the defaults |
| KI-89 | The owner's list of 2026-12-24 on a device (D-203 to D-205) | unverified | watching | the owner's test: the drawer's folders with a look in both scrolling directions, after a reboot and after a restart of the launcher; a reboot with the defaults |

## Problems

### KI-04 Baseline Profile probably stale
`app/src/main/generated/baselineProfiles/` has only lost lines for removed classes since `97c59837`
(2026-10-15) [V]. New code is not compiled ahead of time, so the start is slower. Regenerate it on a device
before 1.2.2 (P-3, `baselineProfile/README.md` §10).

### KI-06 Few tests of views
- JVM tests cover the plain-Java logic. Since 2026-11-18 Robolectric runs tests of views beside them (D-68):
  the settings screens, the guides' insets, the bar's sizes and the vertical bar's width, the scroll memory and
  the icon sliders of the settings.
- **Not covered:** the windows (bars, panes, statistics), the IPC with FYT apps, the VD host. Those are seen
  only on the owner's and the tester's devices. `:baselineprofile` holds journeys, not tests, and CI does not
  run it.

### KI-07 Repository footprint
`.git` is about 560 MB; `archive/` (about 300 MB of decompiled reference code) and `images/` (176 MB) are in
the tree [V]. `archive/` is reference material: do not delete it. R-5 is the owner's call.

### KI-10 Unreleased work
`versionName = "1.2.1"` [V]; `testBranch` is hundreds of commits past `v1.2.1` and far ahead of `main`. Users of
the built-in updater get none of it until a release (P-2).

### KI-11 Heavy cold start after a reboot
Measured [H]: plan → `finishBindingItems` 3.2 s (Samsung), 9.3 s (Xiaomi); on the 7862 about 6.6 s after a
force-stop; panes ready 6–7 s after a cold start. This ROM blocks calls into `system_server` for about ten
seconds at boot (`ColdStart`). `69aac3b1` moved the widget list and class verification off the critical path.
Next: profiling on a device (P-8). Since `d6f6b29d` (2026-12-18) `StartupWatch` logs from `attachBaseContext` where the
main thread stalls in the start, on every unit (the 7862's cold start too), and `LauncherProvider` how long opening
its database took (KI-74, closed 2026-12-19).

### KI-17 Lint is weak in this project
`lint.checkReleaseBuilds = false`; `lintConfig` is commented out, so `app/lint.xml` is not used; the
dependency-analysis plugin only warns; CI runs no lint task. Not in scope since round 14 (D-62).

### KI-23 Translations are machine-written and unreviewed
Every string of the 58 translations was written by a session (D-10). `StringResourcesTest` checks them
against the English file (well-formed, no key twice or missing in English, the same format arguments, nothing
empty) [V]; the quality of the language it cannot tell (`rm`, `lo-rLA`, `km-rKH`, `am`, `zu`, `sw` most at
risk). No review is planned.

### KI-31 StrictMode reports inside the framework
From the A55 log of 2026-11-09 [H]: `WindowHostVdShizuku.maybeBind` is fixed (`0905bff8f`). Left as described
[V]: `VdHostProtocol$Proxy.startActivity` (the start of a pane; it would need the way panes start rebuilt), and
the reads under `LauncherAppWidgetHostView.onLayout` and in a toast, both inside Samsung's framework code. The A55's
`start_full` log of 2026-11-27 [V] shows the toast's again: Samsung's `Toast.show` of the toast about a crash. Its
restart log of the same evening [V] has a read inside Samsung Knox in the system's `resolveIntent`, reported back
through the binder to `CanbusService.isApp` (answered once per package and kept); the launcher's own
`LauncherApplication.isRooted` reports there were fixed (`63e556151`). The A55's reboot log of 2026-12-18 [V] had
seven DiskRead reports "via Binder call" from system_server (Samsung `PowerManagerUtil`, Knox in `resolveHomeActivity`,
`LockSettingsStorage`), all caused by the wallpaper-only home's `finish()` and pause after the full start had turned
StrictMode on; since `e0d35757` the home ends before that (D-150) [V: none of the seven in the A55's logs of 2026-12-19]. Its log of
23:38 [V] had two left: DiskRead "via Binder call" in system_server's `LockSettingsStorage` (Samsung's
`isRemoteLock`, read for `isKeyguardSecure`) during the launcher's own `activityPaused`. The framework's
`PauseActivityItem` made that call when the user opened the first app after the boot: not the launcher's code, and
left as the others are. The logs of 01:12 and 01:14 on 2026-12-19 [V] have one report each, the same one, at the
launcher's first pause after the boot: nothing else. So has the log of 01:59 the same day [V]: one report, the same,
and none from the launcher's own code. The logs of 21:18 and 21:20 [V] have only reports "via Binder call" from
system_server: `LockSettingsStorage` (`isRemoteLock`, at the new home's first relayout and at later visibility
changes) and, once at 21:18, Samsung's `ASKSManagerService` reading its package list for a pane's
`VdHostProtocol$Proxy.startActivity` (the pane start named above). None from the launcher's own code.

**2026-12-20 [V]** At 01:46:37.263 two local reads came from `Launcher.onCreate` → `initVariable` →
`LauncherAppState` → `LauncherModel` lines 226–227 in `b992c911`. The first checked the preference directory,
the second waited for `first_use`. The two 762 ms reports share a main-loop turn and cannot be summed or
used to estimate savings. In `a5f9aeaf7` the loader thread does both and an unused second open is gone.
The other reports in these three captures, including 01:46:43.505, came over Binder from
`LockSettingsStorage` or Samsung's `ASKSManagerService` and its XML parser. StrictMode remains enabled.
Check the next cold boot for a stack in the model constructor.

### KI-33 Some settings of the home screen only with the user layout on
The second settings screen opens only with "User layout" on [V]. Its "Home screen layout" holds the grid, the
icon text sizes (D-56) and, since 2026-11-18, "Transparent status bar" (D-72): with the built-in layout they
cannot be changed. **Accepted 2026-11-25 (D-85):** that is the rule now; "Stock layout" turns off everything of the
creator, and since round 28 their stored values no longer apply to it either (`CreatorPrefs`). **Since 2026-12-14
(D-137):** the first screen's "Icon appearance", "Popup menu", "Notification badges" and "Own OpenWeather API key" are
hidden with "Stock layout" (`StockLayoutRows`), and their stored values do not apply (`CreatorKeys.FIRST_SCREEN`,
`BadgeStyle.enabled`): the stock layout gets the basic look only.

### KI-51 Round 28 on a device
The owner's test of round 28 on the A55, 2026-11-27 [H]:
- **Works:** A4 (the vertical bar at a swipe), A5 (the statistics window after a restart), B1 and B2 (the slider); and
  of the rounds before: round 27's slider, "Start on wake" and "Start on boot" (KI-50 closed), KI-22, KI-28 and KI-37
  (closed), P-11.
- **Partly:** C1 to C3 (the accent, the switches, "Stock layout"), D4 to D7 (folders, free widgets, overlap) and F (the
  drawer): what was wrong is fixed in round 29 (KI-55).
- **Not built in round 28:** E1's horizontal half, E2, E3 and G1 (KI-52): built in round 29.
- **No result yet:** A3 (a release build's settings, KI-53), A6 (the logcat stop after a restart); A7 (the start before
  and after the unlock) works since round 29 (the owner, 2026-11-27 evening, KI-54 closed); D1 to D3 (the colour of the icons' names, the two swipes, the double tap: lock,
  turn off, turn on), I1 (BOOT_COMPLETED at a wake), I2 (the welcome texts); and KI-44, P-3, P-5.
- On the 7862 nothing of round 28 has been reported: the double tap "Turn off screen" is the tile's command and the same
  double tap brings the screen back; the swipe down is the quick settings panel; the slider of com.syu.music has no knob.

### KI-53 The release build of the settings' preferences (A3)
The second settings screen crashed in the A55's release build (standard release 1.2.1, Android 17, the owner's crash log of 2026-11-25): R8 removed the `(Context, AttributeSet)` constructor of a preference, which the inflater calls by reflection.
A3 keeps them (`proguard-rules.pro`), but a release cannot be built in a session, so the fix is [V] only by reading the
rules. The owner opens the settings of a release build to see.

## Limits

### KI-01 OpenWeather API key hardcoded in public source
`WeatherManager.OPEN_WEATHER_APPID`, kept by the owner (D-26). The key and exact coordinates never reach the
logs. Since 2026-11-15 a key of one's own can be entered in the settings and is used instead (`WeatherKey`).

### KI-02 Public platform signing key committed
`app/keystore.jks` and `keystore.properties` hold the public `android` defaults. The `system` flavor needs the
AOSP test platform key FYT firmware uses; anyone can sign an APK that updates the launcher there.

### KI-08 Very large classes and legacy AOSP TODOs
`Launcher.java`, `Workspace.java`, `CellLayout.java`, `LauncherModel.java`, `MediaFavoriteController.java` and
`SettingsFragmentSecond.java` are thousands of lines each; the `TODO`/`XXX` markers are AOSP leftovers.
Targeted edits only; new logic in small tested classes (D-36).

### KI-12 Reliance on hidden APIs and reflection
ActivityView members, `IActivityManager`/`IActivityTaskManager`, the hidden input monitor, `TaskStackListener`,
the decompiled FYT IPC, and since 2026-11-18 the hidden window type of the bars on every page (the layer above
sub-panels, with fallbacks: `BarWindows`). A new Android version or ROM can break a feature silently. The
`FytCompat` fuse, the compat reports and `HiddenApiProbe` (one report when a member is missing) soften it.

### KI-13 Shizuku host limits
Apps with `FLAG_SECURE` show black in a pane; the panes come up only once Shizuku runs; Shizuku without root must
be started again after each reboot, and with root it fails before Android 14; Shizuku Next may disconnect and
reconnect at boot (its own code, CHAT_05). Source: `README.MD`, `vdhost/README.md`.

### KI-14 `com.syu.media` favorites limits (7870)
A heart pressed in the widget shows in `com.syu.media` only after it reloads its library (it has no call to
make it reload, checked 2026-11-15); FM favorites are read-only; the Bluetooth heart stays grey.

### KI-15 Pinned PiP limits
Google Maps switches to its minimal UI in FYT's pinned PiP unless the LSPosed module is used (D-23). Where pinned
PiP does not work, Maps pops up on the home page; since 2026-11-15 the log says so after three times in a row
(`PinnedPipHealth`), and nothing is stopped.

**The pinned PiP cannot move with the pages (checked 2026-11-21 in the 7862's framework,
`archive/decompiled/7862/system.zip`) [V].** The owner asked whether it could follow a swipe like the windowed PiPs.
FYT's mode-6 stack (`ActivityStack`) takes its rectangle from `sys.lsec.pip_rect` when it is created, and its
`setBounds()` replaces any rectangle with that one for mode 6; `resizeStack` ends in `setBounds()`, `resizeTask`
throws for anything but freeform (`canResizeTask()`), and `setPinnedStackVisible` → `TaskStack.lsecSetVisble` only
shows or hides the surface. A new rectangle is taken only by a new stack, so moving it with the pages would need a
change of the framework (an LSPosed hook on `ActivityStack.setBounds`, say), outside the launcher. Hiding it while
the pages move stays (D-34).

### KI-16 A standard ("phone") 1.2.1 cannot update itself
Its updater downloads the system build. One update by hand; documented in `README.MD`.

### KI-18 Framework warnings
`W Parcel: Expecting binder but got null!` and `E SurfaceSyncer: Failed to find sync for id=0` (Android 13)
have no effect (D-15). Looked at on 2026-11-19 in the A55's log of a start [V]:
- `RippleDrawable: Thread doesn't have a looper. Skipping animation.` — the widgets' layouts are inflated on the
  launcher's `WidgetApply` thread (off the main thread, for StrictMode); a ripple made there cannot start its
  press animation, and nothing is pressed during inflation. Harmless.
- `LocaleConfig: The resource file pointed to by the given resource ID isn't found.` — from the contexts made for
  other apps' resources (the widgets, their previews); the launcher declares no locale config of its own.
- `AppWidgetHostView: Error inflating RemoteViews … Permission Denial: opening provider
  androidx.core.content.FileProvider` — Allegro's widget, written by Android before the launcher's preview
  replaces the error (D-66). It stays until Allegro sends its widget again with the image granted; the launcher
  may not make it do so through Shizuku. Its widget has no preview picture, so its icon is shown.
- `WallpaperResourcesInfo`, `ashmem: Pinning is deprecated`, `InputDispatcher` (system_server), `BitmapFactory: Null
  Options` — Samsung's framework or other processes.
- `AppsCustomizePagedView E … can not fit on this device` — a Samsung test widget larger than the screen,
  left out of the list of widgets; only the level of the line is too high.
- `BitmapDrawable created with null Bitmap` (14 at a start) was the launcher's: fixed in `0e2ac7833`.

### KI-21 The stats window on the 7862 while pages scroll
Three fixes in 2026-11 did not help; direct surface moves (`3a0217ea`) were reverted as worse (`b38f1286`, D-24),
and a picture of the window (`5392230c2`) made the window and the floating buttons vanish (reverted,
`fe72e5a6f`). Not to be retried that way. Since round 22 the window on the home screen is a sub-window of the
launcher's window under the bars (D-69); the owner, 2026-11-19 on the 7862: it moves under the vertical bar
during a swipe as it should [H].

### KI-27 Limits of the home-screen guard
An app `com.syu.ms` noted and the user opens within 3 s of the wake is sent back once; apps on FYT SystemUI's
autostart list stay in front after a cold start; nothing is guarded on a phone without privileges; steering-wheel
buttons and `adb shell am start` produce no input the launcher can see.

### KI-58 R8 keeps every CAN bus callback in a release
Measured on 2026-11-27 [V] with `:app:minifyStandardReleaseWithR8` (`usage.txt`, `mapping.txt`, `seeds.txt`): of the 726
`com.syu.module.canbus.Callback_*` classes 724 stay, 721 of them as seeds of the rule
`-keep class * implements android.os.IInterface { *; }` (they extend `IModuleCallback.Stub`); without the rule they would
stay too, since `HandlerCanbus` (795) and `HandlerCanbus7870` (873) make each with `new` behind the car's id, which R8
cannot know. The rule only keeps all their members. Of `com.syu.ui` 12 classes stay and 522 go. The dex files are 2.8 MB
and 3.7 MB. Nothing was changed: narrowing the rule would risk the `IllegalAccessError` it guards against (an inlined
`Stub.asInterface()`, see `proguard-rules.pro`), and dropping the callbacks would need a lookup by name. `largeHeap` is already `false`.

## Unverified

### KI-05 Android 8–10 through the VD host never run on a device
Written from the AOSP sources only. Checklist in `vdhost/README.md` ("Still to test on a device").

### KI-25 Older changes with no device confirmation on record
The commits exist [V]; no result was reported [U]: the navigation app no longer overwritten (`44833aa0`), the
`launcher_home` split (`36359b61`), the guard where `com.syu.ms` really reopens its app (`10c9b3b`), the stats
overlay at cold start (`05747c7`), splash readiness on Android 11+ and the empty pinned package (`eed91b73`),
the weather re-check without network (`91ef98b`), the empty dual pane with a late Shizuku host (`fee2455`), the
regrab of moving pages, the icon plate and disk writes (`ee9b303f`, `4ab8ddb3`, `620fd619`), screen numbers,
overlap fitting and the Spotify start (`a2a180c`, `1c32b4d`, `1ace149`), the date widget (`3eb7798`), the left
bar capacity (`219c47eb`), the Cling removal (`de25567`, `8bddb4c`, `4f6ee7d`).

### KI-26 Code observations from reviews
Left after the re-check of 2026-11-15 [V]: `WindowHostAvReaper` abandons views when the stack query is
unavailable, and `swapActivityViewSurfaces` blocks the main thread up to 1000 ms per swap (the 7862's panes: not
changed blind); `Launcher.refreshBtInfo` takes the 7870's Bluetooth milliseconds for seconds (waits for KI-29);
a YouTube ReVanced crash during a fast pane rebuild, taken for the app's own bug.

### KI-29 "Changes do not work on the 7870"
The tester did not say which (2026-11-12) [H]. Open questions for the 7870's logs: does `com.syu.ms` push the
current values when the launcher registers; does `com.syu.media` give up its channel when it pauses for a pane
app; Bluetooth times in milliseconds (KI-26).

### KI-44 The GPS of the fuel statistics only while something needs it
The owner's A55 asked for the GPS every 500 ms whenever the statistics' service ran (2026-11-19) [V], also with no
canbus. `71c8e0e03`: `LocationNeed` — none without a canbus or need, every 5 s while only a drive has to be seen,
every 0.5 s for the estimate, the speed code's scale and the code check's recording. `7e955ba65`: the code check sees
a drive from the speed code too, so with a known speed code it waits without the GPS. **The owner's logs of
2026-11-20 [V]:** the A55 makes no location request any more (no `RequestManager_FLP` line for the launcher). It has
no `GPS:` line either: the service logs a change of the rate, and "none" from the start is no change. The 7862 asks
every 500 ms as before, for the estimate's altitude (it has no barometer; its speed comes from the code). Not seen yet
on a device: a unit whose code check waits for a drive (every 5 s without a speed code, nothing with one).

### KI-48 The 7870's covers and the position slider
The tester [H]: "sometimes media widget shows default picture until cover or track changes", and a position slider on
the big widget for files and BT. No log of it yet; three causes were found in the code and fixed in round 26 [V]:
- BT's cover file was refused as old after a start in the middle of a song, after a title cleared for a moment, and
  after the clock jumped back (`StockBtCover`, `8ac8400a7`);
- a file's cover was read by the launcher's ID3 reader (mp3 with a JPEG only) and a failed read was kept; it is now
  read with `MediaMetadataRetriever` as com.syu.media reads it, once more if the file could not be opened
  (`FileCover`, `1026d6b69`);
- the cover was drawn only while playing; in a pause and on a widget built again it is drawn too (`PausedCover`,
  `18cc6e3f6`).
The slider (`PositionSlider`, `6c525ff3e`) moves com.syu.media's files through IPlayer transaction 12 and only shows
the position for BT and stations. To look at in the tester's log: `StockSources: bt cover … song changed before the
start -> fresh`, `MusicCover: file cover …`, `SyuMediaClient: seek MEDIA_MUSIC to …`. Not tested on a device.

### KI-49 The canbus script's `--launcher .` needs the decompiled folders, now zips
The owner's `22490c9e0` (2026-11-21) replaced `archive/decompiled/decompiled_*` by zip files whose top folders have no
`decompiled_` prefix (`carinfo/`, `com.syu.canbus/`, …) [V]. `canbus_library/build_canbus_library.py --launcher .`
reads `archive/decompiled/decompiled_com.syu.canbus/{classes.dex.new,classes.dex,classes.dex.7870}/sources` and
`archive/decompiled/decompiled_carinfo` (`LAUNCHER_SOURCE_ROOT`), names that also go into the library's header.
**Accepted (the owner, 2026-11-22):** the zips stay and the script is not changed; `canbus_library/README.md` (the
owner's `2d222c6ac`, and section 5 since round 27) tells how to unpack them under those names and not to commit them.
Checked on 2026-11-22 [V]: unpacked that way, `--launcher .` and `--launcher . --platform 7870` give both assets byte
for byte. The built-in assets are not affected: nothing rebuilds them by itself.

### KI-55 Round 29 on a device
The owner's test of round 29 on the A55 and the 7862, 2026-11-27 evening [H]:
- **Works:** the keyboard of a PiP above the bars on the 7862, and the launcher's dialogs get theirs on both (KI-56
  closed); the restart of the debug build, the log with `direct boot, waiting for the user's unlock` and
  `unlocked, starting` (KI-54 closed).
- **Not right, taken up by round 30 (KI-59):** "Hide the app drawer button" with the bar on every page, and the row's
  look; the titles of the categories dimmed; "Display horizontal bar" off left the apps list and the vertical bar's
  corner; freeform and overlapping widgets (the frame ran away, the widget went past it); the list of widgets (a card,
  the texts, off centre) and its crash; the dialogs' sizes and text; the change of tab in the horizontal drawer; the
  letter bar on the 7862; no gap above the apps.
- **No result yet:** the heart, the PiP and widget rows' buttons in the theme colour, the dimmed rows that are off, the
  swipes, folders with "Follow home screen grid", the drag from the vertical list, the tab creator, the badges' slider,
  "Estimate below the car's threshold", the settings' text size, "Hide the music widget".

### KI-57 The drawer's changes of rounds 29 and 30 have no view test
The drawer's pane (`AppsCustomizeTabHost`) does not inflate in Robolectric, so the view tests stop at its parts
(`AppsVerticalView`, `LetterScroller`, `WidgetsListView`, `DrawerTabsFragment`) [V]. Not tried as a whole: the drag from
the vertical list (`27f51efc0`), the letter scroller following the list (`f921f41d6`), the spacing (`2d48449f4`), the
apps of a new tab after a swipe (`25c25f633`), the widgets' list with its drag (`5c3c8bc19`), and the pager's pages left
empty while a list covers it and filled when it is shown, with the fix of the pager showing under the widgets' list
when the drawer opened on them (`77f440135`). Round 30 adds: the list's cells cropped to their previews and their texts
(`096a78edd`), the gap above the apps (`cbf38e50a`), the letter bar's size (`dc77d55e3`) and every tab's pages in one
pager (`1435c468b`). Round 31 adds: the tab chosen when the finger is lifted and the tap at once (`ab67788aa`), the list's
scroll and previews (`8f8c718e9`), its arrow (`9ef314349`), its shortcuts (`0bf3c8a51`) and the drop that closes a row
(`afa661459`). To look at: a switch of "Scrolling" between vertical and horizontal while the launcher runs, the
widgets' tab, the drag of an app and of a widget to the home screen, and the swipe and the tap between tabs with
horizontal pages.

### KI-59 Round 30 on a device
Round 30 (2026-11-27, evening) is built, its tests are green and CI ran on every batch. **The owner, 2026-11-28 [H]: "all
the changes made work on the A55"; the 7862 is not tested yet.** Round 31 took up what the owner found next (KI-60). What
to look at on the 7862:
- the list of widgets: no crash while previews load (`ebe752b53`), the widgets without a card, their name, size and
  description, the shortcuts' "Shortcut", "1 widget, 3 shortcuts" in the language, the rows centred under the search
  field;
- "Freeform widgets" and "Allow widgets to overlap": the widget drawn in its frame, dropped where it is let go, the resize
  frame on it while it is dragged, a tap beside it changing nothing (`b9b3df2d7`, `824f1f167`; the `FreeformWidgets`
  lines). A widget placed before may look larger or smaller once: its frame was kept in the laid-out size;
- "Hide the app drawer button" with the bar on every page and with the auto-hide bar (`bc63f2c50`);
- "Display horizontal bar" off with the vertical bar on every page: no apps list, the vertical bar at the whole height on
  every page (`91c8828a3`);
- the titles of the categories (`7e4191d34`), the row of "Hide the app drawer button" (`12194c5ca`);
- the drawer: the gap at the top, the letter bar on the 7862, the swipe and the tap between tabs with horizontal pages
  (KI-57);
- the dialogs: the background selector, the colour picker and the lists of apps one size in landscape, as wide in
  portrait (`0c748c6a5`); their text as the settings' (`e42cbbd54`), also at 150 %.

### KI-60 Round 31 on a device
Round 31 (2026-11-28) is built, its tests are green and CI ran on every batch, but none of it was tried on a device
[V: every commit says so]. **The owner, 2026-12-02, on the A55 [H]: round 31 works but for three points, which round 32
took up (KI-61):** the vertical bar keeps its icons but goes only 1–2 s after the drawer is in, and the drawer still
opens slowly; nothing changed in the widget list (the handle jumps, the previews go after an app comes back, and an
app opened moves to the top of the screen); the part of a badge past the icon is cut, in the preview and on the
screen. The 7862 and the 7870's RDS are still to be tried. What to look at:
- LeakCanary on the A55: no leak of the bar's window through `LauncherMusicWidget` (`54e3aa938`);
- "Allow widgets to overlap": back from the settings the widgets where they were left, the icons under them there
  (`abc356b76`); no picture of the widget on the grid when a drag begins (`eeb59d484`: the log says which case it was,
  `startDrag(): overlapping widget`, `onDragOver(): an outline was seen`, `the dragged ... stays hidden`). The cause of the
  picture is not certain from the code: if it still shows, those lines decide the next step;
- the drawer's tabs: marked when the finger is lifted, a tap shows the first page at once (`ab67788aa`);
- the widget list: the scroll handle smooth past an open app, its previews there after it comes back, the arrow picture,
  shortcuts three or six in a row, centred and whole, the row closed after a drop (`8f8c718e9` … `afa661459`);
- the vertical bar keeping its icons while the drawer comes up from a swipe (`5609ff4f3`, the line `stays until the drawer
  is in`); the cause is taken from the code and the log's frames, not seen;
- the badges past the icon's edges, also on the bars, where the view may cut them (`92ed2b1bb`);
- "Only the known title and artist" (`76f9346af`);
- the radio on the 7862 and the 7870: PS above, RT below, "Programme type of the radio" (`da2c16e73`, `5cc9bfa33`). That
  the 7870's com.syu.media sends codes 26, 13 and 5 through module 1 as the 7862 does is assumed [A] (`checks/7870.md`).

### KI-61 Round 32 on a device
Round 32 (2026-12-02) is built and CI ran on every batch of code, but none of it was tried on a device [V: every commit
says so]. Four causes were taken from the code and the rules of Android, not seen [A]; the log lines below decide them.
**The owner, 2026-12-03, on the A55 [H]: what was not named works; round 33 took up the rest (KI-62, closed 2026-12-03).** Taken up: the
vertical bar still goes "a moment after" the drawer is open (the drawer itself opens quickly now); the widget list's rows
fly in from the top when the next app is opened; the Apps tab moves, but the drawer still opens on it; two arrows with
the auto-hide bar and the vertical bar are still there (on a swipe only the page's arrow under the window's goes, the
rest stays, and the arrow is back on the first page). The leak (LeakCanary) and the slowness after hours need a longer
watch. **The owner, 2026-12-03, after round 33 [H]: all the fixes work on both devices**, the 7862 included; there the
drawer's top was then about 25 % too large (round 34, D-116).
- **The keyboard's keys blocked, with Samsung's toast that the app "isn't optimized ... touches may be delayed"** (A55):
  assumed to be Android 12's untrusted touch occlusion. A hidden bar is still a visible window of another uid over the
  keyboard (alpha 0 on the view only, `FLAG_NOT_FOCUSABLE`). Round 32 makes such a window's root INVISIBLE while the
  keyboard is shown, on API 31+ only (`HiddenWindows`, `51866f9b7`). The line `Keyboard shown: ...` names the
  launcher's windows and their frames. If the toast stays: `adb shell dumpsys window windows`, `dumpsys input` and a
  logcat with "Untrusted touch" after the keyboard comes up.
- **The launcher slower after hours** (the 7862): `WeekDayTwo` piled up one draw listener a minute while nothing was
  drawn, and each one ran a size search on every frame afterwards (`b800bc0dc`). That this was the only cause is
  assumed. A `Health: ...` line every 30 minutes (`7d911a1a9`) shows what grows; before a restart, also
  `dumpsys meminfo com.android.launcher66`.
- **The vertical bar's 1–2 s** was assumed to be the park waiting for a frame of the page under the drawer
  (`f17438b92`); the line `Persistent vertical bar: gone at once (under the drawer)` should follow the drawer's
  transition.
- **What is left of the drawer's slowness:** two costs are gone (`3baf6af5f`); the line `Drawer opened: prepared in ...`
  gives the times of the rest.
What else to look at:
- the bar's widths after hiding an element, or "Restore defaults", in the other orientation; a slider's width kept
  after the finger is lifted; "Stock layout" with the portrait date hidden (`bc0ee3588` … `3d5a9a4e7`);
- the widget list (A55): an app opens where it was tapped, its previews are there after it scrolls back, the handle
  does not jump (`a8646cf72` … `36463ae0f`; the line `Content of <package> from ... to ... px high` when a height changed
  after the layout);
- the Apps tab dragged to another place and kept after a restart (`8b221192a`);
- the drawer's top on the 7862: the search field, the strip and the gaps; whether the drawer lies under the status bar
  (`a6efba771`, the line `Drawer top: inset ..., search ..., strip ..., apps from ...`). A phone in portrait should look
  as before;
- recents from a page other than the first: the pages stay (`96ab2d85e`, the line `System dialogs closed for ...:
  staying on page ...`). That FYT's SystemUI sends the reason `recentapps` is assumed [A];
- the auto-hide bar with the vertical bar: one arrow (`8e1839f2b`);
- a fast drag of an icon or a widget: one picture (`891b864c1`). The picture is now only the overlay window, which may
  lag a little behind the finger [A];
- the bar's music cover at the screen's left edge, and the slider's unplayed part (`daeb6c0d5`, `b1cffc20f`);
- the week day's size on the 7862 (`41f10fade`);
- the badges: whole on the pages, in the drawer, in folders, on the bars and in the preview (`a08d7a774`);
- LeakCanary on the A55: no leak of `StateAccessibilityService` (`c3b8a6420`).

### KI-63 Round 34 on a device
Round 34 (2026-12-03) is built and CI ran on every batch of code (runs 658 to 660), but none of it was tried on a device [V: every
commit says so]. Two inputs are assumed, not seen [A]; the log lines below decide them:
- **The floating buttons on the 7862** (`c71a99875`, D-125): below Android 11 the visible navigation bar is read from the
  launcher's window. It is assumed that a hidden bar gives that window no bottom inset. If a button still stops above
  the bottom: the line `Floating buttons' area: screen ..., app area ..., visible navigation bar .../.../... (... when
  shown, from the launcher's window) -> ...`. On the A55 the same line says `from the window metrics`; the button should
  stop on the bar's top edge, in portrait and in landscape.
- **The drawer's top on the 7862** (`db60dc1fc`, D-116): four fifths of the A55's share at a density of 1.5 [A]. At a
  density of 1.92 or more the top shrinks less, since a unit is never smaller than a dp. The line `Drawer top: ...
  (screen unit ... px)` gives the unit; about 1.92 is the new share.
What else to look at:
- the bar order's "Default" question dark with white text on the 7862 (`15e9061d9`);
- a tap in the area round a check box of the order screen ticks it (`902d64684`);
- the drawer's names clear of the letter bar, the grid in the middle (`dc9153431`);
- the drawer's rows on the 7862: no icon on the name above, the list scrolls further; the line `Drawer rows: ...` gives the
  setting's share, the icon with its name and the gap (`ac7982612`, D-127).

### KI-64 Round 35 on a device
Round 35 (2026-12-03) is built and CI ran on every batch of code (runs 661 to 664), but none of it was tried on a device
[V: every commit says so]. It is a new feature on every unit, the 7862 included, since the task is about it (D-128 …
D-130). Four points were taken from the code and the rules of Android, not seen [A]:
- **The menu's window** is a non-focusable `Dialog` of the activity, so it lies above the bars' sub-windows. That this
  holds on One UI and on FYT's framework is assumed; on the 7862 a pinned PiP (a window of its own) may still cover it.
  The line `Menu of a ... at x,y wxh` gives the place asked for; `The menu's window was off by ...: moved` says the
  system put it elsewhere.
- **A notification opened from the dialog** on Android 14 and later: its intent is sent with the launcher's permission to
  start an activity (`WidgetConfigure.backgroundStartMode`, as a widget's configuration). The line `Open: OPENED, ...`
  only says the intent was sent; if nothing comes up, the system's log has a line about a blocked background activity
  start for the launcher's uid. `Open: FAILED` comes with the reason.
- **The summary of a group** is taken away with its last member (Clear, a swipe, an auto-cancel), as the system's panel
  does; that apps expect this is assumed. The line `Cancelled n of m notifications` gives the counts.
- **A widget's resize frame with the menu:** a lift without a move shows both; a tap on a handle resizes and closes the
  menu, any other tap outside closes both.
What else to look at:
- an icon, a shortcut, a widget and a folder in the middle and at each edge of a page, in portrait and in landscape: the
  arrow on the item, the menu on a grid line, clear of the status bar, the navigation bar and a cutout;
- a hold and a move: the menu goes and the item moves as before (two haptics: one for the menu, one for the drag); a
  hold and a lift: the menu stays; a tap beside it: it closes and nothing else happens;
- Remove (the item goes, the app stays), Widgets (the drawer's widget list with the app's row open at the top; in the
  first seconds after a start the row may be missing), App info (none for a folder);
- the section: "Notifications: N" equal to the badge, the two newest; gone with "Notifications in popup menu" off and
  with the badges off (the row dimmed then);
- the dialog: its width, top and height, the list scrolling alone, a tap outside closing it, a swipe to the right taking
  a notification out of the system's panel too, an ongoing one staying, a tap opening the app, "Clear", a new
  notification appearing while it is open, the access revoked in the system's settings with the dialog or menu open
  (no crash, the list empty);
- regressions: the badges, the drag of every kind of item, the drop on Remove, the widget list, the folders.

### KI-65 Round 36 on a device
Round 36 (2026-12-10) is built and CI ran on every batch of code, but none of it was tried on a device [V: every commit
says so]. The PiP gate (D-134) touches the 7862's panes and pinned PiP; the task is about it. Points taken from the code
and the logs, not seen [A]:
- **The 7862's start at an early boot** (`ec21314`): LitePal gets its context in `LauncherApplication.attachBaseContext`,
  so the bars read the database also when the system installed no provider at the process's bind. Expected: no
  "Database not ready" in a row and no `GlobalException: Application context is null`. Should a read still fail, the line
  `initializeLeftAppData: the vertical bar's rows cannot be read: ...` comes instead of the crash.
- **The leak of `CanbusService`** (`4557dcf`): LeakCanary on the 7862 should show no `CanbusService` held by
  `LocationManager$ListenerTransport`; after "Service destroyed" no `GPS: every ...` line, at most `GPS: not asked for
  after the service's end (...)`.
- **The PiP and the drawer** (D-134), on the A55 and the 7862:
  - the drawer opened 0 to 2 s after the home screen came: no pane over it; the lines `... not started, the app drawer is
    shown`, `openPip(): the app drawer is shown, the panes start when it is gone` or `the app drawer opened meanwhile,
    the panes are not marked as up` say a start was stopped;
  - after every close (Back, the drawer's button, a swipe down) the panes come back about 0.5 s after the drawer is gone:
    `drawer closed: startMapPip`; no `startMapPip SKIPPED ... allApps=true` after it, and no forced start by
    `pipWatchdog`;
  - `PiP: the drawer's gate was still shut on the home screen, opened` should never come: it would name a way out of the
    drawer that does not pass its close;
  - `Drawer: the swipe close did not end in time, ended now` or `... never started ...` name a close that did not end by
    itself.
What else to look at:
- the drawer opened by the button and by a swipe up: the home screen (pages, bars, hotseat, vertical bar) gone at once,
  no shrinking (D-132);
- a swipe down: the pages, the hotseat, the page indicator and the bars come into view with the drawer's slide, not whole
  at its start (D-133); a tap on a bar during the slide does nothing;
- "Stock layout" with "Auto-hide horizontal bar" left on in the creator: the bar shows its apps; the creator with
  auto-hide works as before (D-131); the rest of the stock screen as before;
- a folder's name edited, then an icon dragged inside the folder: the keyboard stays; dragged out of the folder: the
  folder and the keyboard close (`4dd35cc`);
- the badges: an offset over 25 % on home icons and folders, the bars' badges following "Display badges" for each bar,
  no badge left on a recycled bar icon (`96b7bab`, `9dd5db8`); an open folder after the launcher stopped and came back
  (`bb1c4b5`);
- regressions: the drawer's close by Back, the widget list, a drag out of the drawer (a failed drop: no pane under the
  drawer that comes back), the home press from the drawer.

### KI-67 The folder's window at an app's start, on a device
Round 37 was confirmed by the owner on 2026-12-10 ("all the changes work"), so KI-66 is closed (the round 37 report).
The same day the owner reported that an app opened from a folder opened under the folder, which hung over it [H]. The
cause [V: the code]: the open folder is also drawn in an overlay window above every window (`FolderOverlayWindow`),
which left the screen only at the launcher's `onStop`, after the app's opening animation. `b3dc480` takes it off the
screen right after a successful start (`Launcher.startActivity`); it comes back at the launcher's start. Not tried on a
device. What to look at, on the A55 and the 7862:
- an app opened from a folder (and "App info" from an icon's menu in a folder): no folder over the opening app;
- back on the home screen: the folder as it was (open), over the panes again;
- an app that cannot start (a toast): the folder stays, over the panes again within a second (the log line `the
  launcher was not paused after the app's start, the folder's window is back` names that case).
Left from KI-66 [U]: `Launcher.isRecreateActive` stays on after the rebuild until the next `onResume`; round 37 made
the start after the drawer stop asking it, and other code (`onWorkspaceShown`, the widget drop's start) still asks it.

### KI-68 The owner's commit `dad0684` and its fixes, on a device
The owner's A55 log of 2026-12-14 (`crash_pid_14-12-2026_08-29-52`, the standard flavor) [V: the log]: Save in the
shortcut editor (`ShortcutEditor`, new in `dad0684`) called `Launcher.recreate()`; the relaunch kept the window, the
views were attached inside `setContentView()`, and `Workspace.onWindowVisibilityChanged` → `clearTypedText()` met a
null `mDefaultKeySsb`, made only later in `onCreate()`. The same log has StrictMode reports from the editor: the
preference read in `onCreate`, `ResolveInfo.loadIcon` in its rows (Samsung's `LiveIconUtils` opens a class loader)
and `commit()` in Save. CI had been red since `dad0684`: the settings' grid preview (`GridSampleView`) read the
wallpaper on its thread, `Environment.isExternalStorageManager()` threw under Robolectric, and `CrashLogger` ended the
test JVM (`System.exit(10)`). The fixes [V: the code; not tried on a device]: `6ff7ea4` (the preview takes a failed question as no
access and draws the plain background; CI), `85e04b0` (the typed-text builder is a field, made with the activity),
`389bb78` (the editor's files, pictures and icons on its own thread, `apply()`, the pictures read on the model's
loader thread before the workspace binds, Save reloads the model instead of `recreate()`; since `0c3592a` Save changes
only the shortcut it edited, KI-69), `28e58a7` (the update's
check, address and deletes off the main thread, `UpdateApkCheck`). What to look at, on the A55
(and the 7862 only where the editor or the update is used there):
- Save in the shortcut editor (a name; a picture from the gallery, an app's icon, an icon pack, the themed icon;
  "Original icon"): no crash, the home screen shows the new name and picture without being rebuilt, and no
  StrictMode line names `ShortcutEditor`;
- "Restart launcher" in the layout settings: no crash (since `59e50fe` it asks first and ends the process, KI-69);
- an update from the settings: no StrictMode line names `VersionChecker`.
Left [V: the code], not fixed:
- `IconThemes.resolve()` runs on the main thread for every icon that is bound (`BubbleTextView`, `PagedViewIcon`,
  `Folder`; `GridSampleView.refresh` resolves on the loader's thread since `83ae693`). With themed icons on it calls `getActivityIcon()`, which on Samsung reads the
  disk the same way as `loadIcon()` in the log; with an icon pack it asks the PackageManager per icon. The shortcut
  editor's "Original icon" bound on the home screen (`ShortcutEditor.drawable`) does the same. A fix moves the
  theming into `IconCache` and the loader's thread: the owner's call.
- The 83 new strings of `dad0684` (`layout_editors.xml`, `installing_launcher_update`) are only in `values/` and
  `values-pl/`; the other 57 locales show English (the rule: all 59).
- Before the user sets the icons' text size, `ItemMenuContent.labelPx` (new in `dad0684`) takes "34" and the home
  screen `Launcher.textSizeWorkspace` (from the screen, `CellLayout`): the menu's text can differ from the icons'
  names until then. (The settings' row, which showed "28", is a slider in per cent since D-181.)

### KI-69 The owner's requests of 2026-12-14, on a device
Built in one session, 11 code commits `c8ec0bf` … `c351c6f` (CI run 686) [V: the code, the unit tests, renders under
Robolectric; not tried on a device]. What to look at, on the A55 (and the 7862 only where it says so):
- **"Restart launcher"** (`59e50fe`, D-138): a dialog asks first; after OK the settings close, the launcher's
  process ends (log `LauncherRestart: The launcher's process ends now`) and the system starts it again; the PiP panes
  come back as after a boot. [A] that the system starts the launcher again at once on every unit: check the A55 with
  the launcher as the default home app and as not the default, and the 7862.
- **"Not set as default"** (`e724127`): the red framed row above "Layout" only while another app is home; a tap opens
  the system's home app choice; back in the settings the row is gone once the launcher was chosen. Never on the 7862
  while the launcher is its home app.
- **The grid preview** (`83ae693`): the icons of the drawer's apps, up to 64, by name.
- **Icon shapes** (`c617fbf`, `1ef9d3d`): an icon fills its shape (teardrop, squircle …) with no cut-off logo and no
  plain stock icon in a frame; check full-bleed icons, small logos on transparent ground and adaptive icons; the two
  switches "Apply for horizontal/vertical bar" change the bars' icons at once. [A] the thresholds of `IconShapeFit`
  (a picture counts as a filled background when its opaque pixels cover 70 % of their box; the rim colour is taken at
  88 % of the way to the edge) suit most apps and icon packs.
- **The shortcut editor** (`f75e747`, `0c3592a`): "Notification badges" in line with the rows above, the heading in the
  global theme colour; Done a round button at the right in that colour; Save of a name or a picture changes only that
  shortcut, with no flash of the other icons, also inside a folder.
- **The drawer's "Edit shortcut"** (`38abd5b`): in the item menu of a drawer app; the name and picture change in the
  drawer only, the home screen's shortcut of the same app keeps its own style (they are stored apart,
  `drawer_style_<component>_`).
- **The stats window with "Infinite scroll"** (`c38a475`, the 7862 too): from page 0 to the last page and back, the
  window follows its page across the seam the way it does between other pages. [U] the 7862's window moved through the
  host while pages scroll (KI-21).
- **"Stock layout"** (`c351c6f`, D-137): the four rows are gone from the first screen; the home screen shows plain icons
  (no icon pack, theme or shape), the popup menu's default look and actions, no badges, and the weather uses the
  built-in key; "User layout" brings all of it back as it was set.
Left [V: the code], not changed: the shortcut editor's own names and pictures still apply with "Stock layout" (it was
not in the owner's list; the owner's call). **Changed later the same day (the owner, KI-70):** they are off with "Stock layout" too.

### KI-70 The owner's further requests of 2026-12-14, on a device
Built in the same session, 5 code commits `d3f1304` … `071ae68` (CI run 687) [V: the code, the unit tests, renders
under Robolectric; not tried on a device]. `d3f1304` alone fails two tests of `ShortcutRestyleTest`, which assumed the
drawer's edited names with the stock layout; `552381c` gives those tests the user layout. What to look at:
- **"Stock layout" and "Edit shortcut"** (`d3f1304`, D-137): with "Stock layout" the home screen's shortcuts and the
  drawer's apps show their own names and pictures, not the ones chosen in the editor, and the item menu has no "Edit
  shortcut"; "User layout" brings the edited ones back.
- **The shape on edited pictures** (`4c13f70`): a picture chosen in "Edit shortcut" (an app's icon, an icon pack's, a
  picture from the gallery, "Original") takes the chosen icon shape, on the page, in the drawer and in the editor's own
  preview. Pictures saved before this commit count as legacy ones (their file name does not say), so with "Reshape
  legacy icons" off they keep their own outline.
- **"Reshape legacy icons"** (`1b9231c`, D-139), on by default: with a shape chosen every icon takes it; a free-standing
  logo sits on a pale tint of its own main colour, a light logo on a dark tint (`IconShapeFit.matching`). Off: an app's
  legacy icon (not adaptive) is drawn as it is, on the pages, in the drawer and on the bars; adaptive icons still take the
  shape. [A] that the tints suit most logos (probes: blue → #CDD7F4, white → #474747, black → #E0E0E0, red → #F6CFCB).
  The icon disk cache is written anew once (format 3).
- **System bars** (`071ae68`, D-140), on the A55 and, for Android 10, the 7862: with "Show notification bar" off the home
  screen takes the whole screen and does not move when the bar comes; the first swipe down brings the bar, the second
  the notifications. On Android 11 and later the system shows the bar for a few seconds and draws it itself, so
  "Transparent status bar" does not change that bar [A: the system draws it with a light shade]; on Android 10 the bar
  stays 3 s in the window's colours and goes again (not while the notifications are open). "Transparent navigation bar"
  clears a bar of buttons; a gesture bar is clear anyway. [A] on a phone with a camera cutout the page reaches under the
  camera while the bar is hidden. Nothing changes with the defaults (bar shown, neither bar transparent).
- **Later the same night, 4 code commits `02383fa` … `951817b` (CI run 688)** after the owner's test of the above:
  - **"Transparent status bar" with the bar hidden** (`1c36394`, D-140): it worked only with the bar shown, as said
    above. From Android 11 the transient bar a swipe brings is now turned into the window's own, transparent bar (log
    `SystemBars: The status bar came with a swipe: shown as the window's own, transparent, for 3000 ms`), which goes
    3 s later; a swipe over it opens the notifications. [A] that asking for the bar shown ends the transient one at
    once on the A55 (Android's InsetsPolicy aborts it for the window that hid the bar); the system's shade may show for
    a moment before the bar clears. Without the switch the system's transient bar stays.
  - **The swipe that brings the bar opens no app** (`85804c4`, D-140): with the bar hidden, a swipe down from the top
    edge (log `A swipe down from the top edge brings the status bar: the home screen's views do not get it`) cancels
    the touch for the icons, the bars and the home screen's gestures. Check that a tap on an icon of the first row, a
    sideways swipe from the top and a long press there with its drag still work. [A] the edge is 24 dp below a camera
    cutout and at least the status bar's height, as the system's own threshold.
  - **The vertical bar's corner past the seam** (`02383fa`): with "Infinite scroll", the vertical bar on every page
    and the horizontal bar on the first page only, the vertical bar gives the corner back in its short animation also
    from the last page to the first, as from page 1 to page 0.
  - **"Gallery app"** (`951817b`): one tile for each app; Files is no longer shown twice.
- **Then, at the 7862's own density** (`c58f592`, D-141), after the owner's report that the new screens were "huge" on
  the 7862: "Icon appearance", "Popup menu", the two grids, "System bars", "Screen lock method", "Launcher
  management", "Edit shortcut", the item menu and the app's notifications' dialog. They used the reference phone's
  proportions on FYT units too: `LayoutSettings` 366 dpi in landscape, `ShortcutEditor` 500 dpi and the item menu
  3.125 px per dp, against the 7862's 240 dpi (1.5). Now they are drawn at the unit's density like the rest of the
  settings; their rows start where the other screens' rows do (the phone's row padding, `SettingsTheme.PhoneRows`, is
  gone from them on FYT units); the colour picker opened from them is the settings' one. The item menu's texts are
  130 % of the grid's label as drawn (28 px on the 7862 by default) instead of 37.5 px. Away from FYT units nothing
  changes (the arithmetic is the same, ScreenScaleTest and ItemMenuSizeTest). [A] that the grid previews, the shape
  tiles and the editor's tiles still read well at the smaller size; to look at on the 7862.
- **Late night, 4 code commits `9b451d7` … `6dd6598`** after the owner's test of `c58f592` (all but the item menu
  looked right):
  - **The item menu's text on FYT units** (`9b451d7`, D-141 changed): the actions at most 16 sp, a settings row's title
    (24 px on the 7862 instead of 36.4 px), the notifications about a row's summary; also in the "Popup menu" preview and
    the notifications' dialog. The A55 is unchanged (ItemMenuSizeTest).
  - **"Allow screen lock"** (`8a4bc77`, D-142): first row of "Screen lock method", off by default. Check: "Double-tap
    action" offers only "None" and "Turn off screen" while it is off; turning it on shows the warning every time and
    "Cancel" leaves it off; "Accessibility" and "Device administrator" are greyed under "Lock permission" while it is
    off; turning it off with "Lock screen" chosen makes the action "None". An install that already locked keeps locking
    until the switch is touched.
  - **"Double tap to wake"** (`25c2f2f`, `6dd6598`, D-143), second row of "Screen lock method". [U] whether the 7862
    and 7870 frameworks have `config_supportDoubleTapWake` set and whether their power HAL then wakes on a double tap;
    without the config the row is greyed with "This device does not support…". On the 7862 (system flavor, uid
    1000) it should be on with no step of the user; log `DoubleTapWake: start: ENABLE by SYSTEM, null -> 1, …` once,
    then nothing at later starts; the test: screen off with the black screen or a lock, then a double tap. On the A55
    (Shizuku): off until the switch is turned on; the row's note says Shizuku may stop; "Grant with Shizuku" on its
    page grants `WRITE_SECURE_SETTINGS` for good (log `DoubleTapWake: grant with Shizuku … granted true`), after which
    the note goes. Turning the switch off puts the value from before back (log `RESTORE by …`). The two host calls need
    the Magisk module built from this version; an older daemon is passed over to `su`.

### KI-71 The hidden status bar's second swipe, its time and its surface, on a device
Built in the same session, 6 code commits `3f26aea` … `7bc4305` (CI runs 691 and 692) [V: the code, the unit tests,
Robolectric; not tried on a device]. What to look at, on the A55 and the 7862 (Android 10):
- **The rows of the layout pages** (`3f26aea`): with "Allow screen lock" off the whole rows "Accessibility" and "Device
  administrator" are grey (title, summary, icon), as on the other pages; the same on the other pages of `LayoutSettings`.
- **"Lock screen" chosen** under "Double-tap action" (`3ea4305`, D-142 changed): the list stays; no jump to "Screen lock
  method".
- **"System bars"** (`ec69815`, D-144): two categories; the slider only while "Show notification bar" is off; the
  switch's summary says "Timeout: Ns" and follows the slider.
- **The home screen with "Show notification bar" off** (`2bd0c13`, `bb2f960`, D-144):
  - the first swipe down, from the top edge or with "Swipe down for notifications" lower down, shows the bar only; the
    second, while it is shown, opens the notifications. Logs `HomeGestures: Home swipe down: the hidden status bar …`
    and `StatusBarPeek: home: the status bar is shown for N ms …`. [A] the cause of the bar and the notifications in one
    swipe (a swipe that began just under the system's edge went to the home screen's gesture); if it still happens,
    the log around it says which path opened the notifications;
  - the bar goes after the slider's seconds, also without "Transparent status bar" on Android 11+ (it is now taken over
    as the window's own in every case; [A] that the system's shaded bar shows for a moment first, as in KI-70);
  - a swipe up under the bar (to three bars' height) hides it at once, a swipe down there opens the notifications
    (`TopEdgeSwipe`: `A swipe under the shown status bar (HIDE_BAR|OPEN_SHADE)`); a tap on an icon or a widget there
    still works, as do a long press and the pages' sideways swipe;
  - on the 7862 an input monitor watches the bar and the surface (`StatusBarPeek: home: an input monitor watches the
    shown status bar`, `EdgeSwipeMonitor`): a swipe up over the bar itself hides it too. **Not on phones:** there the
    launcher may not monitor input, so a swipe up over the bar itself is the system's (on the A55 nothing happens) and
    only the surface under it hides the bar. A swipe down over the bar stays the system's everywhere.
- **The settings with "Show notification bar" off** (`7bc4305`, D-144): no bar there either; the pages and the screen
  creator take the whole height and do not move when the bar comes; the same swipes as on the home screen; with "Stock
  layout" the bar is shown. [A] which view of the settings' window pads the bar's room (the content root, the direct
  child of the decor): if a page still keeps room at the top or jumps when the bar comes, the log `SettingsStatusBar`
  and a screenshot say where. On a phone the page that turned the switch keeps its room until it is opened again.
- **Not changed:** with the bar shown (the default) nothing of this does anything; the colours and the transparency of
  the bars; the Auto-hide handle.
- **Left as found:** `status_visible` and `navigation_transparent` ("Show notification bar", "Transparent navigation
  bar") are in `values/layout_editors.xml` with two translations only.

**The owner's A55 test, 2026-12-15** [H]: the swipes down work as they should (the first the bar, the second the
notifications); the 7862 is not tested yet. Three faults, fixed by `faea67f` and `82dbc99` (CI run 693, green) [V: the code, the
unit tests, Robolectric; not tried on a device]:
1. **The settings with the bar hidden: the layout under the action bar**, which hid part of the settings. [V in
   Robolectric, also run once on Android 16's framework] AppCompat's action bar keeps the top of the content's insets
   above itself, while a phone's page padded its top once, when made, by the status_bar_height dimension; so a page
   left open while the bar was hidden or shown again kept its old room (a gap, or the list under the action bar). A page
   made with the bar hidden lay right there. [A] that this is what the owner saw; the log says the room
   (`SettingsStatusBar: The settings' content keeps N px at the top (status bar S px, cutout C px …)`). `faea67f`: the
   room is that very number (`SettingsStatusBar.contentTop`), the open pages pad their top again when it changes
   (`SettingsActivity.followTopRoom`), and the content's insets lose a camera cutout's top while the bar is hidden.
2. **The screen creator: a fixed grey band where the bar was.** [V in the code; A that it is the owner's band]
   `padForSystemBars` dropped the status bar's inset but kept the display cutout's top, about the bar's height on a
   punch-hole phone, over the window's grey background. `faea67f`: no room at
   the top for either while the bar is hidden (`SettingsStatusBar.creatorRoom`); the settings' window is laid out into
   the short edges then, as the home screen's (D-140), so that Android 9 to 14 do not keep the cutout's band free.
3. **A swipe up under the shown bar did not hide it.** [A] the surface reached three times the status_bar_height
   dimension, and a bar that clears a camera cutout is taller than that, so the strip under it was short; or the bar was
   not taken over, and there was no surface at all. `82dbc99`: the bar's real height in the window
   (`StatusBarPeek.barHeight`, from Android 11; the 7862 keeps the dimension). The log says which: `StatusBarPeek: home:
   the status bar is shown for a while; the surface under it reaches N px (the bar M px)`, `… a touch at y=… px while
   the status bar is shown, on the surface under it | below the surface under it …`, `… the window lost the control of
   the status bar …`, `… the status bar stays the system's (…)`.

What to look at next on the A55: the settings' pages right under the action bar with the bar hidden and shown, also the
page that turned the switch; the creator with no band at the top (the camera hole lies over the screen); a swipe up a
finger's width under the shown bar hides it. On the 7862: all of the above KI-71 list.

**The owner's A55 test of `82dbc99`, the same day** [H]: nothing under the shown bar reacts, neither a swipe up nor a swipe
down. **Cause [V in Android 16's framework code, not on the device]:** the bar was never the window's own, so
`peeking()` stayed false and there was no surface at all. From Android 11 the window waited to hear that a transient bar
had taken the control of the status bar (`onStatusBarControl`, `checkTransient`), but while the system shows one the
focused window is its fake control target (`InsetsPolicy.getStatusControlTargetInner`) and gets a control without a
leash (`InsetsSourceProvider.getControl`), which still counts as controllable
(`InsetsController.calculateControllableTypes`). The same left "Transparent status bar" with the bar hidden (D-140) and
the user's time without effect on a phone. The Robolectric tests called the callback by hand. `6a8d335` (CI run 694, green):
the window shows the bar itself the moment its `TopEdgeSwipe` sees the swipe down from the top edge
(`StatusBarPeek.onEdgeSwipe`; home screen, bar windows, settings); asking for the bar ends a transient one
(`InsetsPolicy.checkAbortTransient`). Up to Android 10 (the 7862) nothing changes. Log:
`Launcher: A swipe down from the top edge brings the status bar …`, then
`StatusBarPeek: home: the status bar is shown for N ms (swipe down from the top edge)`. Without the first of them the
launcher did not see the swipe from the edge at all (a touch outside its zone, or one the system kept), and the bar
stays the system's.

**The owner's test of `6a8d335` on the A55 and the 7862, 2026-12-15** [H], every fault on both devices: the surface
under the bar does nothing (neither swipe); the bar hides, if at all, on its own schedule whatever the slider says; the
room where the hidden bar was blocks the touches meant for the page under it; the creator's rectangles do not line up
with the home screen while the bar is hidden, most above a horizontal bar at the bottom. Fixed in the same session,
3 code commits (CI run 695) [V: the code, the unit tests, Robolectric; not tried on a device]:
1. **The time** (`ef56509`). [V in the code] Three ways ended or stopped the peek before its time: every resume of the
   launcher applied the bars again (`SystemBars.apply` → `StatusBarPeek.setHidden`) and every `recreateView` attached
   them again, and both hid the shown bar at once; the end waited for the window's focus, which a FYT unit's pinned PiP
   keeps away for good, so the bar stayed until the system took it; a window attached without the focus started with
   a stale focus state. Now a resume and an attach within the time keep the peek (`StatusBarPeek: … stays for the rest
   of its time (N ms)`), and the end waits for the focus only if the window had it while the bar was shown
   (`SystemBarRules.rehide`; `… time is over …`, `… another window has the focus this one had …`).
2. **The top of the page took no touch on the 7862** (`4dfde68`). [V in the code; A that it is all the owner saw] The
   strip of "Swipe detection for status bar" (`StatusBarSwipeDetector`, a TYPE_SYSTEM_ERROR window half the screen
   wide, two thirds of the bar high, which takes every touch in it) stayed while the bar was hidden, and then lay over
   the top of the page. It no longer runs while the bar is hidden (`Launcher: The status bar swipe strip does not run
   while the status bar is hidden …`). **On the A55 the cause is not found** [U]: the launcher's own windows pass a tap
   there (`TopEdgeSwipe`, `HomeGestures`; the overlays are not focusable). [A] that Samsung keeps the hidden bar's window
   touchable; the next log says it.
3. **The creator's rectangles** (`2313edf`). [V in the code] The creator counts the horizontal bar on the page's measured
   box, the whole height while the bar is hidden; the home screen still took the status bar's height off the screen in
   landscape, so its bar was that height times the bar's share shorter. Both now take the status bar's room as the page
   has it (`HorizontalBarDimensions.pageStatusBarHeight`, `Launcher.getPageStatusBarHeight`).
4. **The surface does nothing** [U, not fixed]. On the 7862 (Android 10) the edge swipe is the legacy path and the
   window's fixes above apply. On the A55 the window must see the swipe from the top edge itself (`6a8d335`); a new log
   says whether a touch there reaches the launcher at all: `StatusBarPeek: home: a touch at y=N px in the top edge (Z
   px), the status bar hidden: a swipe down from here brings it`. Without it, Samsung keeps the touches of the top edge
   and no window of an app can see that swipe [A].

Also in the same session (D-141, D-143): the item menu's text 30 % larger on a 2000x1200 screen (`88404bc`); "Double tap
to wake" says "not supported" rightly on both devices (D-143, checked), and its log says why (`3233066`).

What to look at next, on both devices, with the log filtered on `Launcher|StatusBarPeek|TopEdgeSwipe|HomeGestures|
SettingsStatusBar|CreatorScreen|DoubleTapWake`: the bar shown by a swipe goes after the slider's time, also with a
pinned PiP on the 7862; a tap at the very top of the page, where the bar was, reaches the icon or widget there; the
creator's rectangles above a bottom bar line up with the home screen; on the A55 whether the `a touch at y=… in the
top edge` line comes at all when a swipe down starts at the top edge; the item menu's text on the 7862.

**The owner's A55 test of `ef56509` … `3233066`, 2026-12-15** [H]: the bar goes after the slider's time, and the
creator's rectangles line up with the home screen. The surface under the shown bar works beside a PiP pane but not over
one: the owner found the cause, the panes are windows above the launcher's, while the Auto-hide handle's window lies
above them. And back on the home screen from an app that shows the bar, the bar stayed. Both in KI-72. The 7862 was not
tested.

### KI-72 The surface over the panes, the bar on the return, the bar and the drawer under the finger, on a device
Built in the same session, 5 code commits `a5c889d` … `7a5215f` (CI runs 697, 698 and 699) [V: the code, the unit tests,
Robolectric; not tried on a device]. What to look at, on the A55 and the 7862, with the log filtered on
`Launcher|StatusBarPeek|StatusBarSurface|StatusBarDrag|DrawerDrag|TopEdgeSwipe|HomeGestures|EdgeSwipeMonitor`:
- **The surface over a PiP pane** (`a5c889d`, D-144 note): with the bar shown for a while, a swipe up over a pane's
  top hides it, a swipe down there opens the notifications; a tap and a long press in the pane under it work at once.
  Logs: `StatusBarSurface: N window(s) of the surface over the panes …`, `… a swipe under the shown status bar over a
  pane (HIDE_BAR|OPEN_SHADE): the pane does not get it`. On the 7862 the input monitor watches instead, also with a
  pinned PiP: `StatusBarPeek: home: an input monitor watches the shown status bar`; no `StatusBarSurface` window
  there. [A] that a pane's ActivityView takes the injected events as the handle's do (`TouchHandOn` is the handle's
  code, moved).
- **The return** (`899c60c`): from an app that shows the bar, back on the home screen, the bar goes at once. Logs:
  `StatusBarPeek: home: back after N ms away …` (a bar shown before), `… back from another app (focus|control): the
  hidden status bar is asked for again; the window saw it shown|hidden, control …, focus …`. [A] why the A55 kept the
  bar before: that line says what the window saw first. A wake of a FYT unit (its own stop and start within 600 ms)
  keeps a bar within its time.
- **The bar under the finger** (`31ba16f`, D-145; Android 11 and later, so the A55, not the 7862): a swipe down on the
  home screen brings the bar with the finger, back up takes it back, in one touch; at the lift it settles. The same
  for the swipe up over the surface. Logs: `StatusBarPeek: home: the status bar follows the finger (…, N px)`,
  `StatusBarDrag: The finger let the status bar go at N %: it settles …`. [A] that the system's transient bar on a
  swipe from the top edge does not take the control from the window; if it does, the bar comes as before and the log
  says `StatusBarDrag: The window lost the control of the status bar while the finger moved it …` or `… may not move
  the status bar …`. On the 7862 nothing changes: the system's animation.
- **The drawer under the finger** (`c3ae128`, `7a5215f`, D-145; every device): a swipe up on the home screen brings the
  drawer with the finger, back down takes it back; a swipe down on the drawer with its list at the top takes it down
  with the finger, back up brings it back, still open, on the same tab and with the same search. At the lift it
  settles as the gesture's rule says (far or fast enough). Logs: `DrawerDrag: The drawer follows the finger: up|down`,
  `… The finger let the drawer go at N % (far enough …): it settles open|closed`, `Launcher: Drawer: the finger let it
  open|close`. [A] that the PiP panes come back after an opening the finger took back, as after a quick open and
  close (round 37); the bars and the panes step aside at the start of a swipe up, as at a drawer's opening.
- **Not changed:** with the bar shown (the default) nothing of the bar's part does anything; the Auto-hide handle (its
  hand-on code moved into `TouchHandOn`, unchanged); a quick flick opens and closes the drawer as before.

**The owner's A55 test of `a5c889d` … `7a5215f`, 2026-12-15, later** [H]: "neither works", and a swipe from the top
edge took the launcher down; the drawer's opening "turns the whole home screen off at once" where it should slide over
it, and over the PiPs. The logs' causes and their fixes are in KI-73; the surface over a pane did see its swipe there,
only the bar's lift rule failed. The return's cause is not known: `119853e` logs what the window sees of the bar (KI-73).
The 7862 was not tested.

### KI-73 The drawer over the home screen and the panes, the lift, the bar's crash, on a device

**D-149, 2026-12-16.** On the A55, reverse a fast opening with a fresh swipe down before
the drawer stops, including over a pane. Check the first and later pages, a scrolled list,
and an unavailable or live wallpaper. Watch for position changes, doubled labels and flashes.
Compare the theme fill across home and settings with light and dark panels. Transparent
automatic icons should react to a readable panel under the clock or indicators. Check for
retained status bar views after repeated show, hide and activity switches with LeakCanary.
The owner will run device checks. Repeat with hosted and pinned panes on the 7862.

**D-148, 2026-12-15.** The owner reports good behavior on the first page with D-147.
The A55 logs at 22:32 and 22:41 show lost status bar control, a delayed first frame and
a PiP jump on another page. After D-148, check the drawer on each page with a fast upward
swipe immediately after leaving settings. Check the fade at halfway, square corners at
full travel, and PiP alignment on reversal. Verify one continuous down-up gesture over
PiP, early hiding on page changes, and all background and icon choices. A transient flash
after returning from settings has no confirmed reproduction in the logs.

**D-147, 2026-12-15.** The A55 recordings at 21:06 and 21:13 and the owner's report on D-146
document a blank drawer after a swipe, missing wallpaper, flicker, a slow opening accepted at 38%
and inconsistent status bar gestures over panes. Returning from another app hid the bar as expected.
D-147 changes the drawer slide and top edge. Device verification is still pending.

- On the A55, check the first slide after launch, a stationary background, icons during and after
  handoff, dimming, touch response, no flash and no pane showing through the revealed drawer.
  Check 49%, 50%, 51%, fast reversals, a hold at full travel and cancellation in both directions.
  A scrolled list must return to the top before a downward drag closes the drawer.
- Check the hidden edge over the workspace and panes, taps and long presses, hiding the shown
  bar, notifications, returning from apps, rotation, Back, Home, the drawer button and icon drags.
- On the 7862, repeat with ordinary and pinned panes. Check the full hidden strip with horizontal
  detection enabled and disabled. A pinned pane must leave at the start of opening and return
  only after closing. Check for duplicate starts and a duplicate page turn.

#### Earlier reports through D-146

The owner's A55 test of `a5c889d` … `7a5215f` (2026-12-15, later; logs `crash_pid_15-12-2026_17-15-28.txt`,
`start_pid_15-12-2026_17-15-30.txt`): "neither works", and a swipe from the top edge took the launcher down. What the
logs showed [V: the logs and the code]:
- **The crash:** the system showed its own bar during the drag (`InsetsController.show`) and cancelled the window's
  control; the window's `onCancelled` asked for the bar at once from inside it, and `controller.show` threw
  `IllegalStateException: Cannot start a new insets animation of statusBars while an existing statusBars is being
  cancelled`. KI-72's [A] that the system's bar would not take the window's control during the drag was wrong.
- **The bar did not hide:** let go at 56 % at −1180 px/s (−420 dp/s), under the 500 dp/s fling, so the half way decided.
- **The drawer did not open:** "far enough false, 5318 px/s up: settles closed"; the gesture's way was taken in the
  workspace's coordinates, which change as the pages go small, and a fling toward the aim could not make up for it.
- **The drawer did not close:** the swipe down judged its way from the touch's own coordinates on the drawer, which
  moved one to one with the finger: about 0 px.
- **The cause found here, not in the logs** (`HeldDrawerSetTest`): from Android 14 a set the finger holds tells its
  listeners of an end as soon as it is put at its end, while the finger still holds the drawer, and when the next
  change cancels it. Android 13 and older (the 7862) tell of nothing.

Built in the same session, 8 code commits `36be3ba`, `2698b27`, `5d2b838`, `bf43f6c`, `a90b0e5`, `5410af9`,
`187fdb2` and `00a2f89` (CI runs 700 and 701), and `119853e` (CI run 702) [V: the code, the unit tests, Robolectric;
not tried on a device]. What to look at, on the A55 and the 7862, with the log filtered on
`Launcher|DrawerDrag|DrawerOverlay|HomeGestures|StatusBarPeek|StatusBarDrag|TopEdgeSwipe|LauncherPipStarter|WindowUtil`:
- **The swipe from the top edge** (`36be3ba`): no crash; the bar comes. Logs: `StatusBarDrag: The window lost the
  control of the status bar while the finger moved it … on the next turn`, and, if the system is still busy,
  `StatusBarPeek: home: the system is busy with the status bar (…): it is asked shown|hidden again on the next
  frame`.
- **The lift** (`2698b27`, `5d2b838`): a short, slow swipe up under the shown bar hides it if the finger still moves
  up at 150 dp/s or more; a quick short swipe up on the home screen opens the drawer, a swipe down on the drawer with
  its list at the top closes it. Logs: `StatusBarDrag: The finger let the status bar go at N % (…)`, `DrawerDrag: The
  finger let the drawer go at N % (far enough …, N px/s up): it settles open|closed`.
- **The opening** (`bf43f6c`, `a90b0e5`, `5410af9`, D-146): a swipe up: the drawer slides over the home screen and over
  the PiP panes, the home screen darkens, nothing goes until the drawer is in; then the home screen, its bars, the
  statistics window and the panes go. With the finger: at the top, the finger still down, the panes still run; they go
  at the lift. Back down with the finger: everything stays, and the panes are not started again. Logs: `DrawerOverlay:
  The overlay is added above the panes`, `… The drawer's picture is recorded in N ms (…)`, `Launcher: Drawer: it moves
  above the panes (opening)`, `showAllApps: Applications: the panes stay until the drawer is in`, `Launcher: Drawer:
  the home screen and the panes go now (the drawer is in)`; after an opening taken back, `Drawer: the panes never went
  for it, they keep running`. A failure: `DrawerOverlay: The overlay was not on the screen within 250 ms …` or `… could
  not be added …`, and the drawer moves as before, under the panes.
- **The close** (`187fdb2`): a swipe down: the home screen and the panes come back at once under the drawer, which
  slides away; with the finger it stays until the lift. Logs: `Launcher: Drawer: it moves above the panes (closing)`,
  `Drawer: the home screen is back under it`, `Drawer: the panes start under it, as it slides away`.
- **The 7862** (`00a2f89`): the overlay as everywhere [A: a sub-window of the top layer lies over the ActivityView
  panes there as on the A55]; with FYT's pinned PiP the panes go at the opening's start and come back once the drawer
  is gone, as before, and `Drawer: the home screen is back under it, a pinned pane waits`. The held drawer's listeners
  change nothing on Android 10 (no notifications there). [A] that the extra window adds no visible lag on the 7862's GPU.
- **The return from another app** (`119853e`, KI-72): the cause the owner could not name is not known, so only logs
  are added, nothing changes. Back on the home screen with the bar hidden: `StatusBarPeek: home: back from another
  app, at the focus: …` and `… back from another app, 500 ms after the focus: …`, each with the bar as the insets see
  it, the system's behavior, the control and whether the controller hides it (from Android 11; the window's flags
  before it), the focus, whether the bar is shown for a while, and the ms since the return. Send them when the bar
  stays after a return.
- **Not changed:** the drawer's button, Back, Home, a drag out of the drawer, the surface windows under the bar.

### KI-76 `SettingsStatusBarViewTest` fails locally in the full suite

In a cloud session (4 CPUs, 2 test forks) the full `testSystemDebugUnitTest` fails 1 to 4 tests of
`SettingsStatusBarViewTest`, at `4aa3ff5f` too (before D-150), with a StrictMode DiskRead in
`SettingsTextScaleSeekBarPreference.getValue` (`SharedPreferencesImpl.awaitLoadedLocked`) during
`ActivityController.setup()` [V: three runs, 2026-12-18]. The class alone and the whole `settings` package pass, and
CI was green on the same commit. Why the default preference file is not loaded there is [U]. Again at `b992c911`
(2026-12-19, late night): one test of the class in the full suite; the class alone passed.
On 2026-12-22 again, with the same trace: one test at `4019495`, two at `4aeff93` (of 2765, no other failure); the
class alone passed. The same day the suite was found at the limit of its memory (a fork ended at 501 of 512 MB), which
showed as an `OutOfMemoryError` in whatever test of views came last; a fork has 1 GB since `4aeff93`.

### KI-78 The Shizuku VD host's start

In all seven A55 starts logged in December 2026 [V] the Shizuku VD host connected 10-18 s after the launcher bound it
(the 22:54 log of 2026-12-18: 15.6 s; 01:59 on 2026-12-19: bound at 02:00:03.36, attached at about 18.4). Shizuku's own
server came 13 s after the PIN. Until the host is there `openPip()` does nothing (`canHostPips()` false); the panes
open at its arrival (`WindowHostVdClient.attach()`). The launcher's own part of the capture ended at the switch to the
host, and the `-b all` part was 44-52 s behind and cut, so the panes' start was never in a log.

- **Changed (`549cfa5c`, D-159):** the host is bound with `debuggable(false)` in every build; debug builds had
  `BuildConfig.DEBUG`, and Shizuku then starts the process with the debugger's options. [A] that those made it slow.
- **Logged:** `WindowHostVdShizuku: Shizuku VD host connected N ms after the bind`; after a cut full part the launcher's
  own lines to the end of the capture (`OwnLogTail`, `b049b2c4`).
- **For the next log:** the connect time, and the `===== the launcher's own log (--pid) …` section at the end.
- **15:53 on 2026-12-19 [V]:** `connected 10794 ms after the bind`, the first start with `debuggable(false)`: within the
  range of before, so the debugger's options were not the cause, or not the only one.
- **2026-12-20 [V]** The three starts connected 3410, 4053 and 1933 ms after binding. The traces show
  variation and do not establish why. At 01:46:43.440 the main thread was in a synchronous VD host
  `startActivity` call during a stall also sampled in `IconShapeFit.rays` (KI-31).

### KI-79 The loader after an unlock

**2026-12-22.** [Startup is protected](STARTUP_PROTECTION.md). Earlier ideas below are
historical. The latest comparison and outstanding device checks are in
[PROJECT_STATE.md](PROJECT_STATE.md). Leave this path untouched during other work.

The A55's logs of December 2026 [V]: the workspace loaded 22 items in 7154 ms at 01:59 on 2026-12-19 (2.5-7.2 s over
seven logs), so the icons and the bars came 5-7 s after the home was shown; `bindAllApplications` came at 02:00:15.6,
about 14 s after the PIN. About 20 entries of the icons' disk cache were saved again at every start, and nothing said
why. `AppIconDiskCache.apkStamp` asks the package manager once per package, and `componentVerdict` makes several
package manager calls per item.

- **Measured since `a7871ba1` (D-159), in every build:** the "workspace loaded" line ends with its steps (`defaults`,
  `themes`, `arrange`, `pictures`, `query`, `rows`, `screens`) and the per-row sums (`verdict`, `info`, `widgets`); a
  line `app list loaded: K apps in X ms (idleWait, themes, query, labels, sort, icons)`; a line `icon disk cache since
  the last list: …` with the reasons (no entry, other install, other size, unreadable; new title, icon, legacy flag,
  install time) and up to five apps each; the first frame's line has `hidden` for the time the keyguard still hid it.
- **Next:** make faster what those lines show to be slow (D-159 names the proposals).
- The widgets' first content came 10.5-11 s after their bind, all at 02:00:12: the apps' own start after a boot.
  Samsung's clock (widgets 85, 86) had sent none by the end of the stream (02:00:16.7).
- **15:53 on 2026-12-19 [V], the first log with the timings:** `workspace loaded: 22 items, 5 widgets in 7232 ms`
  (`info 6319`, `rows 7150`; `verdict 577`, `query 40`) and `app list loaded: 195 apps in 18428 ms` (`idleWait 3034`,
  `sort 6905`, `icons 11293`). The icon cache had 195 of 195 entries, but none served: `no entry 36` (the workspace's
  items), `other size 159`, and every title, icon and install time new. The cause: the SIM was not ready at onCreate,
  mcc/mnc 0 differed from the saved ones, and `checkForLocaleChange` flushed the icon cache, its disk cache too.
  **Fixed in `494f7865` (D-161):** only a language change flushes it; the log says `Since the last start: …`. The
  next log shows the loader with the cache intact; what else is slow is decided then.
- **17:23 and 19:37 on 2026-12-19 [V]** (still the 15:53 install, the cache intact): `workspace loaded: 22 items, 5
  widgets in 2314 / 1747 ms` (`info 1512 / 1167`); `app list loaded: 194 apps in 4805 / 8021 ms` (`labels 458 / 691`,
  `icons 4058 / 6828`); the disk cache missed only Tasker's two activities (`new install time`), yet was saved whole
  again (1.4 / 2.6 s, on its own thread). The `icons` step, 21-35 ms per app from the cache, decodes each picture and
  draws it again on the plate (`IconCache.setIcon`, under the drawing lock of `Utilities`); not changed yet. The main
  thread's stalls of 1.5-2.4 s had in them: `IconShapeFit.of` at the first draw of shaped icons (**changed in
  `a3901b19`:** made on IconThemes' worker, `IconStyle.prepare`), `getInstalledProviders()` from the widget host's
  `onProvidersChanged` (2.4 s; **changed in `2e05866d`:** on the loader's thread, `OnePending`), and JaCoCo's
  `$jacocoInit` (**changed in `a1f0898a`:** the debug APK has no coverage probes, D-165).
- **The widgets of Clock and Xiaomi (the owner, 2026-12-19 evening: slow after a restart) [V]:** Samsung's digital
  clock has no initial layout, so the launcher shows its preview until the app sends its view; the launcher asked it to
  draw again 2 s after the bind (`failed to show: asked its app to draw it again`). Xiaomi's widget was bound 8 s after
  the unlock, its content is not logged. Both wait for their apps' own start after the boot (10-11 s at 01:59), which
  the launcher cannot make sooner; it asks them at the bind and again 20 s after the first frame (D-151).
- **21:18 and 21:20 on 2026-12-19 [V]** (CI's build of `9d99aeec`, the cache intact): `workspace loaded: 22 items, 5
  widgets in 5720 / 4394 ms` (`verdict 1320 / 1113`, `info 3998 / 2809`); `app list loaded: 195 apps in 3744 / 3707 ms`
  (`idleWait 3017 / 3010`, `labels 637 / 382`, `icons 2977 / 2886`); the disk cache missed only Tasker's two activities
  again. The app list is faster than at 17:23 (4.8 s); the workspace's `info` step took 2-3 times as long as then
  (1.2-1.5 s). Not looked into in this round.

**2026-12-20 [V]** Three A55 reboots of `b992c911` (`standardDebug`). Times in ms, using the
launcher's elapsed timers. The workspace holds 22 items and five widgets. Binding and app loading
can overlap, so the columns are not additive.

| Start | Process to first frame | Workspace | Of which item info | Bind | Idle wait | App list | First frame to colour release |
|---|---:|---:|---:|---:|---:|---:|---:|
| 01:41 | 12946 | 5354 | 3945 | 4942 | 3013 | 3012 | 9950 |
| 01:45 | 13210 | 3961 | 2461 | 3621 | 3011 | 3048 | 6886 |
| 01:46 | 13508 | 2863 | 1412 | 4513 | 3190 | 3840 | 6404 |

The app cache missed only 2, 3 and 2 entries with changed installation times. The three loaders
reached their idle timeout. No consistent slowdown in workspace or app-list load compared with 21:18
and 21:20. The first page preceded colour release by 4496, 2982 and 4296 ms. The owner retained
release after binding (D-172). At 01:46:53.803 Choreographer reported 380 skipped frames after the
startup watch had ended. The trace does not identify a cause for that later stall.

**2026-12-20 at 03:26 [V]** A55, `7704410e`, before the local optimizations. The first home frame
followed the wallpaper handoff by 851 ms. The workspace took 4212 ms (verdict 1483, info 2292,
query 18). Binding took 4247 ms. The first page was laid out 4547 ms after the first frame and
the status bar colours were released at +8146 ms. The UI was busy for 2160 ms during binding.
Samples included folder inflation, bar layout and `IconShapeFit.backdrop`. The app list took
3348 ms after a 3007 ms idle wait. The Shizuku binder arrived at +16.04 s and its host at +21.70 s.

**03:58 [V]** The header still names the 03:22:09 installation, with no new start-screen marker.
From process start to first home frame was 12651 ms, including the lock screen. From the first frame
to page layout was 4491 ms, to the end of binding 8613 ms and to the app list 9422 ms. Workspace
loading took 4555 ms (verdict 1448, info 2958, query 7). Binding took 4373 ms, the app list 2165 ms
after a 3007 ms idle wait. The cut capture cannot time all the PiP and widget frames.

Android Studio built `standardDebug` at 03:55. Its local APK contains `WorkspacePackages` and the
start-screen log message. The IDE used `overlayinstall` at 03:56. Both reboot logs report the same
base install and commit. Neither field identifies local edits applied through an overlay. For
reboot comparisons enable **Always install with package manager** in the app run configuration.

A log after a full install can compare these stages and the new `start screen … bound in` line. That line
marks the visible page's binding callbacks before the other pages. It does not time the arrival
of content from widget providers or the PiP host.

**Changes in the 05:03 install.** The app requests the startup preferences at
unlock. The 262 ms device step included a saved result. The host now defers its first listen and
the first-frame log separates `variables` from `widgetHost`. Compare `startFrameWait` against the
old `idleWait` on a multi-page start, and `Bar icons ready together` against the previous three
batches of 3, 9 and 3. Check both bars after an app update and widgets after returning home.

**2026-12-20, A55 [V].** The 05:08 process log and the 05:10 full log show different boots of
the same `standardDebug` install. Both contain the new frame, widget and icon markers. The
03:58 base APK carried the same commit id. Timings in milliseconds, using each event once.

| Stage | 03:58 | 05:08 | 05:10 |
|---|---:|---:|---:|
| Process start to first home frame (includes lock screen) | 12651 | 12743 | 13707 |
| Wallpaper handoff to first home frame | 1296 | 1503 | 1203 |
| Workspace data load | 4555 | 2558 | 2583 |
| First home frame to first page layout | 4491 | 2884 | 2768 |
| First home frame to start page bound | unavailable | 3665 | 3491 |
| First home frame to end of workspace binding | 8613 | 7111 | 6749 |
| Wallpaper handoff to end of workspace binding | 9909 | 8614 | 7952 |
| App list wait (idle / start frame) | 3007 | 1807 | 1444 |
| App list labels / icons | 470 / 1584 | 2762 / 5115 | 1815 / 4482 |
| First home frame to app list loaded | 9422 | 12258 | 10278 |

The start page was -302. The remaining pages still took time. The 05:08 and 05:10 binds lasted
4822 and 4523 ms in total. Status bar colours were released after binding. The deferred widget
listen took 1 ms in both logs. Eleven bar icons took 3656 and 2052 ms. Only three drawer activities
showed changed install stamps in each log. The 05:08 main-thread samples include the CAN service's
location permission check and pane creation. The 05:10 samples include the bottom bar's app button
and view measurement. A sample does not time the individual method.

At 05:10:53 the debug install of LeakCanary was waiting for a handler thread while the widget
refresh was due. The install took 3006 ms and the UI missed 360 frames. At 05:08 it took 56 ms.
This was after the app list. No stack establishes the cause of the 227 frames missed at 05:11:12.

**2026-12-20, A55 at 13:03.** All three logs report standard debug at `7704410e`. The 12:56 install
has the new preload and package timing markers. Each run loaded 22 workspace items and five widgets.
Times in ms. The handoff starts when the wallpaper-only activity yields to the real home after the
lock screen clears. A page being bound says nothing about when each remote widget sends its content.

| Stage | 05:08 | 05:10 | 13:03 |
|---|---:|---:|---:|
| Process start to first home frame (includes lock screen) | 12743 | 13707 | 13582 |
| Handoff to first home frame | 1503 | 1203 | 1186 |
| Workspace data load | 2558 | 2583 | 1444 |
| First home frame to first page layout | 2884 | 2768 | 1808 |
| First home frame to start page bound | 3665 | 3491 | 1963 |
| Workspace bind duration, all pages | 4822 | 4523 | 5059 |
| First home frame to end of workspace binding | 7111 | 6749 | 6212 |
| Handoff to end of workspace binding | 8614 | 7952 | 7398 |
| App list wait for start frame | 1807 | 1444 | 1913 |
| App list work | 8129 | 6499 | 1749 |
| First home frame to app list loaded on worker | 12258 | 10278 | 4890 |
| First home frame to bindAllApplications on main | 12260 | 10297 | 6458 |
| Last worker pass for 11 bar icons | 3656 | 2052 | 71 |

Preloading 195 icons took 6682 ms and finished 837 ms before the first home frame. The workspace
launcher query and verdict took 72 and 421 ms. The drawer's package and label steps took 954 and
49 ms, icons 580 ms. Background work overlaps binding. LeakCanary installed in 569 ms, 29767 ms
after the first frame. The first page finished binding earlier, but the full bind took longer.

Main-thread samples include waiting for the unused connection thread and solving constraints during
measurement. They do not measure those methods in isolation. The first picker update ran during
binding. The same 177 widgets and shortcuts were reported another 17 times after binding.

**2026-12-20, A55 at 13:52.** The owner reports a visibly quicker start. Both standard debug
installations logged 22 items and five widgets. The first frame came sooner after the handoff,
but the full bind took 539 ms longer. Times in ms, using the same clock for each comparison.

| Stage | 13:03 | 13:52 |
|---|---:|---:|
| Process start to first home frame (includes lock screen) | 13582 | 14039 |
| Wallpaper handoff to first home frame | 1186 | 1107 |
| Workspace data load | 1444 | 1518 |
| Handoff to first page layout | 2994 | 3296 |
| Handoff to start page bound callback | 3149 | 4903 |
| Bind duration up to that callback | 811 | 2388 |
| Bind duration after that callback | 4249 | 3210 |
| First bindItems to bind finished | 2775 | 2319 |
| First bindAppWidget to bind finished | 986 | 486 |
| Full workspace bind duration reported by the model | 5059 | 5598 |
| Handoff to end of workspace binding | 7398 | 8113 |
| App list wait for the first page frame | 1913 | 2501 |
| App list work | 1749 | 1866 |
| Handoff to bindAllApplications on main | 7644 | 8347 |

The start page callback came before the persistent bar covered the inline one at 13:03 and
after it at 13:52. This shifts work across the callback. These are elapsed intervals including
other main thread work. The longest startup pause observed by StartupWatch fell from 1867 to
1412 ms. Repeated identical picker updates fell from 17 to one. The new preload finished 1869 ms
after the first frame (190 icons in 9491 ms), the old one 837 ms before it. The new run hit the
2500 ms app list wait limit. Two restarts cannot establish a typical startup time.

The gap between bind started and bindAddScreens grew from 9 to 429 ms. Two samples during
the 1412 ms pause show nested constraint measurement and the bar's chain. Both runs sized
the music tile at 219×102 then 219×158. A sample does not time the individual method.
The first content from some remote widgets arrived much later than the host views.

**2026-12-20, A55 at 14:54.** Both standard debug runs loaded 22 items and five widgets.
The drawer had 195 activities at 13:52 and 194 at 14:54. Handoff is the log entry where
the wallpaper-only home hands over to the full home. All times are milliseconds.

| Stage | 13:52 | 14:54 |
|---|---:|---:|
| Process start to first home frame (includes lock screen) | 14039 | 13049 |
| Handoff to first home frame | 1107 | 725 |
| Workspace data load | 1518 | 2326 |
| Of which, package validation | 368 | 938 |
| Bind started to bindAddScreens | 429 | 9 |
| Handoff to first page layout | 3296 | 3112 |
| Bind duration up to start page bound callback | 2388 | 774 |
| Handoff to start page bound callback | 4903 | 3684 |
| First bindItems to bind finished | 2319 | 1534 |
| Full workspace bind duration reported by the model | 5598 | 2591 |
| Handoff to end of workspace binding | 8113 | 5501 |
| App list wait for the first page frame | 2501 | 960 |
| App list work | 1866 | 4088 |
| Of which, icons | 461 | 3123 |
| Handoff to bindAllApplications on main | 8347 | 8006 |

Between handoff and the end of binding, the main thread logged eight Choreographer warnings
totalling 509 skipped frames at 13:52 and three totalling 105 at 14:54. These are the logged
bursts only. StartupWatch reported pauses of 1072 and 1412 ms in the older run and none in
the newer one. The phone was classified as NOT_FYT, without a toolkit start in its log.

Class warm-up took 28 ms before handoff. Clearing, planning and building the pages took
1, 8 and 89 ms. The bar window covered the page's bar after 427 ms, down from 1387 ms.
Each bar binds its own music views. The two size reports remain, 219x102 and 219x158.
The status bar received its colours 5 ms after binding finished. The widget picker queried
again much later on its own thread (26394 ms). That interval lies outside home startup.

The unlock worker decoded 168 icons, down from 190. The icon step also renders and
filters entries, so its duration alone cannot identify PNG decode time. The 14:54 run
used the old stop point, before 965 ms of queries, labels and sorting. The app list ran
alongside workspace binding. The elapsed gains in this pair need more reboots to confirm.

**2026-12-20, A55 at 15:40.** The same standard debug build identity, 22 items, five
widgets and 194 drawer activities. The newer installation logged the new package and PNG
counters. Times in milliseconds, using the wallpaper handoff as above.

| Stage | 14:54 | 15:40 |
|---|---:|---:|
| Handoff to first home frame | 725 | 764 |
| Workspace data load | 2326 | 1637 |
| Of which, package validation | 938 | 250 |
| Of which, shortcut info | 595 | 528 |
| Handoff to first page layout | 3112 | 2791 |
| Handoff to start page bound callback | 3684 | 3202 |
| Building screen containers | 89 | 238 |
| First bindItems to bind finished | 1534 | 1636 |
| First bindAppWidget to bind finished | 758 | 908 |
| Sum of five widget bind calls | 312 | 239 |
| Full workspace bind duration reported by the model | 2591 | 2983 |
| Handoff to end of workspace binding | 5501 | 5282 |
| Handoff to bar icons ready | 4733 | 5020 |
| App list wait for the first page frame | 960 | 1072 |
| App list package metadata | 646 | 1124 |
| App list icon step | 3123 | 1046 |
| Total app list work | 4088 | 2333 |
| Handoff to bindAllApplications on main | 8006 | 5874 |

The read-ahead worker supplied 25 packages. The unlock worker prepared 189 icons in
8617 ms, up from 168 in 10991 ms. It finished before the drawer query began this time.
Six on-demand PNGs took 142 ms across all cache callers. The older log lacks that counter.
From handoff through workspace binding, Choreographer reported 5 bursts totalling 196
skipped frames, up from 3 totalling 105. StartupWatch reported no pause over a second.
The status bar received its colours after the full bind in both runs.

**Next reboot.** Compare `packagesAhead` plus `packages` with the old package time.
`startFrameWait` now counts only idle time left after the early query. Compare handoff to
the first page, full bind and app list, checking for overlap at the expense of UI fluency.
Check the first vertical bar count (previously 9 then 8), coldStart and capture startup.
On FYT verify AUX and front camera settings, MCU, CAN, audio and wake after a reboot and
a service restart.

**2026-12-20, A55 at 17:25.** The new standard debug installation reported commit
`87c35ad7`. Both runs have 22 workspace items, five widgets and four stored screens.
The app count rose from 194 to 195. Durations are in ms. Handoff rows use logcat time.

| Stage | 15:40 | 17:25 |
|---|---:|---:|
| Unlock to wallpaper handoff (launcher timer) | 6107 | 1616 |
| First home frame from process start | 13021 | 9799 |
| Handoff to first home frame | 764 | 1292 |
| Layout inflation | 267 | 507 |
| Handoff to model start | 660 | 1032 |
| Workspace data load | 1637 | 1836 |
| Package validation / shortcut info | 250 / 528 | 85 / 799 |
| Building screen containers | 238 | 91 |
| Handoff to first page layout | 2791 | 3015 |
| Start page bind duration | 903 | 662 |
| Handoff to start page bound callback | 3202 | 3530 |
| First bindItems to bind finished | 1636 | 1456 |
| Sum of five widget bind calls | 239 | 439 |
| Full bind duration (model uptime) | 2983 | 2416 |
| Handoff to bind finished | 5282 | 5496 |
| Handoff to bar icons ready | 5020 | 4114 |
| App list package metadata including early work | 1124 | 492 + 91 |
| Remaining wait for start page frame | 1072 | 402 |
| App list icon step | 1046 | 2718 |
| Handoff to bindAllApplications | 5874 | 7048 |

The 17:25 interval from workspace loaded to bind finished spans 2628 ms on logcat
and 2416 ms on the model clock. Using the model start, data load and bind durations
gives about 5.28 s from handoff in both runs. Avoid attributing the 212 ms difference
to layout work. Future logs include uptime at handoff, first frame, page bind, full
bind and app list delivery. The status bar still receives its colours after binding.

StartupWatch sampled Workspace construction at WallpaperManager, layout inflation
and the window manager during a 1157 ms busy period. Choreographer reported 148
skipped frames through binding (196 previously). The vertical bar still logged a
capacity change from 9 to 8. The cache loaded 195 entries in 226 ms, but its worker
decoded 35 icons by the start of the icon loop, down from 189. On-demand PNGs across
all callers rose from 6 in 142 ms to 160 in 2532 ms. The time available before
handoff was much shorter.

**2026-12-20, A55 at 19:33.** Both recent installations report `87c35ad7`.
The deferred screen, wallpaper warm-up and uptime markers confirm the new code ran.
Both loaded 22 items, five widgets and 195 drawer activities. All values below are ms.
Frame, page, home and drawer columns start at the wallpaper handoff on logcat. Data,
bind and icons are durations measured by the loader. Drawer is the delivery of the
list to the activity. The log does not time the last themed picture reaching the display.

| Reboot | Frame | Data | Page bound | Bind | Home | Icons | Drawer |
|---|---:|---:|---:|---:|---:|---:|---:|
| 01:41 | 2432 | 5354 | - | 4942 | 12381 | 2409 | 13602 |
| 01:45 | 2246 | 3961 | - | 3621 | 9131 | 1881 | 11618 |
| 01:46 | 1502 | 2863 | - | 4513 | 7905 | 3173 | 10487 |
| 03:26 | 851 | 4212 | - | 4247 | 8996 | 3008 | 11118 |
| 03:58 | 1296 | 4555 | - | 4373 | 9909 | 1584 | 10722 |
| 05:08 (PID) | 1503 | 2558 | 5168 | 4822 | 8614 | 5115 | 13763 |
| 05:10 | 1203 | 2583 | 4694 | 4523 | 7952 | 4482 | 11500 |
| 13:03 | 1186 | 1444 | 3149 | 5059 | 7398 | 580 | 7644 |
| 13:52 | 1107 | 1518 | 4903 | 5598 | 8113 | 461 | 8347 |
| 14:54 | 725 | 2326 | 3684 | 2591 | 5501 | 3123 | 8006 |
| 15:40 | 764 | 1637 | 3202 | 2983 | 5282 | 1046 | 5874 |
| 17:25 | 1292 | 1836 | 3530 | 2416 | 5496 | 2718 | 7048 |
| 19:33 | 1107 | 2117 | 3744 | 4304 | 7303 | 2167 | 7908 |
| 20:09 | 1245 | 1330 | 2817 | 2800 | 5205 | 545 | 5205 |
| 20:22 | 467 | 2037 | 3694 | 1774 | 5022 | 473 | 5607 |
| 20:51 | 652 | 1091 | 2013 | 3308 | 4852 | 776 | 3781 |
| 20:53 | 972 | 2310 | 3857 | 3183 | 6248 | 330 | 5576 |
| 22:22 | 3256 | 1530 | 4900 | 3144 | 7679 | 1639 | 7686 |
| 22:24 | 892 | 1182 | 2278 | 2394 | 3993 | 1568 | 4996 |
| 00:16 (Dec 21) | 793 | 1254 | 2603 | 3887 | 5759 | 497 | 5118 |
| 00:18 (Dec 21) | 777 | 2782 | 4081 | 3720 | 7078 | 560 | 6212 |
| 20:19 (Dec 21) | 1261 | 757 | 2170 | 2137 | 3997 | 509 | 2937 |
| 20:24 (Dec 21) | 757 | 1854 | 2914 | 4144 | 6618 | 307 | 5342 |

At 19:33 the handoff uptime marker precedes its log line by about 30 ms. Uptime
deltas were 1138 to first frame, 3774 to start page, 7333 to full home and 7938 to
the drawer. The unlock-to-handoff timer rose from 1616 to 8222. This gave the cache
more time to work. All 195 icons were decoded in 2941 ms before handoff, up from
35 at 17:25. The drawer no longer reported on-demand PNG decoding. Inflation fell
from 507 to 304 ms. The workspace launcher activity query rose from 142 to 664 ms.

The interval between first bindItems and first bindAppWidget grew from 578 to 2369 ms.
It includes other work between the four callbacks. Skipped frames through binding
rose from 148 to 389. The five widget calls together took 413 ms, down from 439.
The bar icons arrived at 5885 ms, up from 4114. Status colours followed binding.
For the drawer, packagesAhead rose from 492 to 1722, the activity query from 57 to
401 and sorting from 119 to 410. Total list work rose from 3501 to 4827 ms despite
the shorter icon pass. One reboot cannot isolate the effect of competing boot work.

**2026-12-20, A55 at 20:09.** The 20:08:14 standard debug installation reports
`87c35ad7`. The item and package timings confirm that it includes local changes.
All three runs had 22 items and five widgets. App counts were 194, 195 and 195.

| Stage (ms) | 15:40 | 19:33 | 20:09 |
|---|---:|---:|---:|
| First frame to full home | 4518 | 6196 | 3960 |
| First bindItems to first bindAppWidget | 728 | 2369 | 1174 |
| Inside the four bindItems callbacks | - | - | 526 |
| Gaps between callbacks | - | - | 647 |
| Five widget callbacks combined | 239 | 413 | 314 |
| Icon step | 1046 | 2167 | 545 |
| Handoff to app list loaded on worker | 5779 | 7832 | 4121 |
| Worker completion to bindAllApplications | 95 | 76 | 1084 |
| Handoff to last startup HomeCheck including bars | 6413 | 8292 | 5714 |

The latest uptime markers give 889 ms to the first frame, 2461 to the start page,
and 4849 to both full home and app list delivery. The 356 ms difference from logcat
is already present at the first frame. The 15:40 log has no handoff uptime marker.
Use the same logcat events for the three-way comparison. The first frame to full
home interval also confirms the improvement independently of the handoff offset.

The shortcut interval improved by 1195 ms over 19:33 but took 446 ms longer than
at 15:40. Earlier traces lack separate callback and gap counters, so the change
in callback cost alone is unknown. Two skipped-frame reports and a bar refresh
occurred in this interval. All 195 icons were preloaded. The 835 ms bulk package
query overlapped other work and left 0 ms to wait. The list was ready 1084 ms
before the UI received it behind finishBindingItems in the main queue.

Keep 15:40 as a comparison point. Both home and drawer delivery beat it, so the
20:09 code stays in place. The 77 ms difference in full home time alone is small
for one boot. Compare callback and gap timings again before changing scheduling.

**2026-12-20, A55 at 20:22.** Both runs used the installation from 20:08:14
with 22 items, five widgets and 195 apps. Use uptime for the two recent boots.
The logcat delta minus the uptime delta at 20:22 changed from -28 ms at first
frame to +841 ms at the start page. The 15:40 trace lacks uptime markers.
The table above retains raw logcat milestones for continuity.

| Stage (ms) | 20:09 | 20:22 |
|---|---:|---:|
| Handoff to first frame, uptime | 889 | 495 |
| Handoff to start page bound, uptime | 2461 | 2853 |
| Handoff to full workspace, uptime | 4849 | 4180 |
| Handoff to app list callback, uptime | 4849 | 4766 |
| First bindItems to first bindAppWidget | 1174 | 431 |
| In item callbacks | 526 | 362 |
| Between item callbacks | 647 | 57 |
| Drawer icon pass | 545 | 473 |
| App list ready to workspace finished | 1084 | 495 |
| Workspace finished to bindAllApplications | 0 | 585 |
| App list ready to bindAllApplications | 1084 | 1080 |

The 15:40 shortcut interval was 728 ms. The two newer starts straddle it.
At 20:09 both bars rebuilt between shortcut batches. At 20:22 page-specific
custom elements were placed between workspace completion and drawer delivery.
These overlaps do not establish the cost of each operation. The 20:22 workspace
data load took 707 ms longer, mainly in shortcut info (318 to 1278 ms), while
widget data took 5 ms after 367 ms. Seven on-demand PNGs cost 17 ms. The bulk
install query overlapped other work with no remaining wait in either run.

**2026-12-20, A55 at 20:51 and 20:53.** Both runs used the 20:50:03
standard debug installation, 22 items, five widgets and 194 drawer apps.
The history table uses logcat. The milestones here use uptime from handoff.

| Stage (ms) | 20:51 | 20:53 |
|---|---:|---:|
| First home frame | 693 | 1008 |
| Start page bound | 2054 | 3893 |
| Package validation | 265 | 923 |
| Screen planning including database work | 47 | 519 |
| Inside shortcut callbacks | 922 | 382 |
| Between shortcut callbacks | 496 | 1133 |
| App list ready to delivery | 364 | 1129 |
| Delivery cost | 45 | 3 |
| App list delivered | 3823 | 5612 |
| Full home bound | 4894 | 6284 |
| Drawer views updated | 4898 | 6641 |

The main thread logged the start of receiver registration, then skipped
124 and 125 frames respectively. The gaps to these reports were 1031 ms
after binding and 812 ms between batches two and three. The traces have
no end marker for registration. At 20:53 Android also reported 165 ms of
contention in ConcurrentHashMap.computeIfAbsent on the loader, with the
workspace package helper holding the lock.

At 20:51 both pane requests preceded the Shizuku binder (9862 ms from
handoff on logcat). The service request followed at 10811 ms. Capture
switched to the VD host after 20 s of capture time. The app stream ends
before the first pane and the subsequent system dump ends before launcher
startup. At 20:53 the binder arrived at 5986 ms, the second pane request at
7287 ms and the service request at 7463 ms. The host attached at 14579 ms.
The four SurfaceViews received first buffers at 17862 to 17887 ms.

**Next device check.** Compare first frame, page, home and drawer uptime
over several boots. Check the two `Dynamic receivers on worker` times,
`verdict`, `screenMemory` or `screenQuery`, the longest gap and its batch,
and the drawer wait. Verify one bar setup when already laid out, normal
clock and wallpaper updates, and opening the drawer during loading. For
late Shizuku check `VD host starting`, host attachment, the first pane
buffers, and absence of duplicate launches after attachment.

**2026-12-20, A55 at 22:22 and 22:24.** Both runs used the 22:19
installation. Uptime milestones below start at wallpaper handoff. The
history table above uses logcat for milestones.

| Stage (ms) | 22:22 | 22:24 |
|---|---:|---:|
| First home frame | 3278 | 932 |
| Start page bound | 4921 | 2318 |
| Inside shortcut callbacks | 964 | 442 |
| Between shortcut callbacks | 539 | 450 |
| Longest gap, after batch one | 386 | 195 |
| Sort | 421 | 341 |
| Icons | 1639 | 1568 |
| Ready list waiting for delivery | 16 | 119 |
| List delivered | 7707 | 5036 |
| Full home bound | 7700 | 4034 |

The first run spent 1638 ms in grid setup. Both runs decoded 195 icons
before handoff, leaving 2.5 and 2.8 seconds to handoff. The VD host attached
17692 and 8684 ms after handoff on logcat. At 22:22 the geometry retries
expired before the host was ready. The fourth pane requested its app at
18861 and 9825 ms. App requests do not measure the first visible frame.

**Next device check.** Compare several boots with the same workspace and
app count. Check the first frame, registration times on the loader, workspace
data and full bind, shortcut gaps and bar visibility. Look for preloaded
sort keys. The new appMetadata, iconLookup, iconRender, iconInsert and
iconRetain counters are parts of icons. Check the sort, complete list and
delivery together. Verify all pane sizes and first buffers with a late host,
and use the host attachment time to separate service delay from layout work.

At 00:16 and 00:18 on Dec 21, the same A55 install reached the first page
at 2638 and 4116 ms on uptime. Shortcut info took 237 and 1284 ms. Gaps
totalled 700 and 799 ms. The longest gap after the third batch (495 and
549 ms) overlapped pane and stats startup. The logs do not establish how
much time each used. The drawer list took 615 and 784 ms to prepare, then
waited 1453 and 610 ms. The views updated at 6074 and 7118 ms.

For the next pair, compare the shortcut counters within info, reused icon
count, drawer delivery and actual view updates. Check shortcut gaps against
the startup windows log, full home, host attachment and first pane buffers.

On Dec 21 at 20:19 and 20:24, uptime from handoff to first frame was
1038 and 814 ms, to first page 1947 and 2972 ms, to full home 3774 and
6675 ms, and to drawer delivery 2714 and 5400 ms. Shortcut gaps totalled
259 and 697 ms. The two main PiP buffers first arrived at 6380/6387 and
26570/27873 ms on logcat. The VD host attached at 5435 and 19611 ms.
The next run should check first folder opening, edited icons after another
restart, the first visible drawer icon and the whole workspace together.

**2026-12-21, A55 at 21:39 and 21:42.** With 23 items, five widgets and
194 apps, the six folder previews took 4 and 7 ms without binding contents.
Compared with 20:19 and 20:24, mean time inside shortcut batches fell from
870 to 220 ms. Gaps fell from 478 to 340 ms. Drawer wait fell from 423
to 288 ms while icon rendering rose from 210 to 716 ms. At 21:39 the
list was ready 65 ms after workspace binding, during custom placement.

**Next device check.** Compare first frame, page frame wait, complete home,
gaps, widget costs, PiP and actual drawer delivery across several restarts.
Check pre-rendered hits on Home and in the drawer alongside icon lookup and
render time. For a late list check for delivery between custom pages.
The earlier empty-page binding marker alone cannot establish a faster draw.

### KI-80 The owner's requests of 2026-12-19 on a device

The Robolectric tests cover these cases (`ShortcutEditorTest`, `ItemMenuRowsTest`,
`OutsideTapTest`, `OutsideTapViewTest`, `DrawerFoldersViewTest`, `ResizeFrameRulesTest` and `ResizeFrameTouchTest`).

**The owner, 2026-12-19 15:53 [H]:** the bars' menus, a folder's Edit and "Default" work as they should. The frame
did not: every touch put it away, one inside it too, so the widget could not be dragged. D-160 replaces D-158 (below).

- **"Default" in Edit shortcut (D-155):** on Camera and Drive, "Default" at the bottom-left, the dialog, confirm: the
  editor closes and the Arcticons icon is there at once; Cancel keeps the original icon. With nothing saved the button
  is grey.
- **The bars' menus (D-156):** with "Popup menu" > "Actions" > "Home" checked, the same actions in the menus of both
  bars; with a bar's menu open, a tap on another icon of a bar only closes the menu, and so does a tap on the edge
  handle.
- **A folder's Edit (D-157):** the list dark but for the two folder rows, nothing else reacts, no scrolling; also after
  a turn of the screen.
- **The resize frame (D-160, replaces D-158):** a touch inside the frame keeps it, and the widget can be dragged and
  resized; the first touch outside it puts it away and does what it does anyway at once (the pages move, the drawer
  comes, an icon opens), on the home screen and on both bars. A handle under a bar still resizes. In the log:
  `Launcher.DragLayer: A widget's resize frame goes: <why>`.
- On the 7862 the bars, the menus and the frame behave as on the A55 (the same code).

**The owner, 2026-12-19 17:23 and 19:37 [H]:** a tap inside the frame put it away (the menu should close, the frame
stay); a long press on the widget with the menu open should close the menu and pick the widget up. Both logs came from
the 15:53 install (`b049b2c4`), so D-160 was not on the phone. D-163 (`72093718`) sets the rule for both: only a single
tap beside the menu or the frame does nothing else.

- **To try (D-163):** with a widget's menu and frame shown, a tap inside the frame closes only the menu; a long press on
  the widget closes the menu and the widget follows the finger; a tap beside both closes them and opens nothing; a swipe
  beside them moves the pages at once (or brings the drawer), and so does one begun inside the frame, which then puts the
  frame away; the same on both bars. In a folder a touch beside the menu still only closes it.
- **First check the log's header:** `===== app=…, commit=…, installed … in …` must name the commit installed and a new
  install folder (`2c4363dc`).

**The owner, 2026-12-19 21:18 [H]:** the frame and the menu work as D-163 says. Asked: the same for an open folder,
alone and with a menu from an icon or the three dots, the folder being the frame; on the home screen and in the drawer.
**2026-12-20 [H]** With D-168 the drawer folder worked alone or with an icon menu. On home the
vertical swipes failed in both cases. Both three-dot menus still swallowed the outside touch.
D-171 fixes the order of DOWN in the home and mirror windows and makes the popup non-modal.
`OutsideTapViewTest` and `DrawerFoldersViewTest` cover the changes. Check both vertical directions
beside each menu, with and without the overlay permission, and Back with the three-dot menu open.

- **To try (D-168)**, in a folder on the home screen and in one in the drawer:
  - a tap inside the folder keeps it;
  - a tap beside it closes it and opens nothing;
  - a swipe beside it closes it and moves the pages or brings the drawer (or takes it away) at once;
  - a long press beside it closes it and works as usual;
  - with an icon's menu or the three dots' menu open, a tap inside the folder closes only the menu;
  - a long press on the menu's icon closes the menu and picks the icon up;
  - a tap beside both closes both and opens nothing;
  - while the folder's name is edited, a tap beside the text only ends the editing.

### KI-81 The black screen after the unlock, again

The A55's reboot log of 2026-12-19 15:53 [V], from CI's build of `b049b2c4` (debug, direct boot of D-99): the lock
screen hid the wallpaper-only home at 42.553; the storage was unlocked at 44.968 and the unlock broadcast came at
45.216. At 46.748 the lock screen left and the system showed the home again (`handleAppVisibility … newVisibility=true`);
at 46.752 D-150's deadline ended it, `hands off 1500 ms after the unlock (not shown)`, before its window had seen the
change. The next home's first frame came at 49.293: the screen was black for about 2.5 s. That home took the time for
the application's start (698 ms), a stall of about 1 s in `setContentView`, `Fragment dispatchResume` (828 ms) and its
first draw (`untilDraw 1110`). At 01:59 the lock screen stayed 5 s after the unlock, and the race went the other way.

- **Fixed in `7f4c2ebf` (D-162):** no deadline while the window is not shown; shown, at most 1.5 s for a frame; never
  shown, 10 s.
- **For the next log:** `the wallpaper-only home is shown`, `drew N ms after it was shown` and `hands off N ms after the
  unlock (shown and drawn)`, then the next home's `first frame`. The wallpaper should show from the lock screen's exit
  to that frame.
- **Left:** the next home's own start (about 2.5 s on the A55 in a debug build) is not made shorter here.
- **17:23 and 19:37 on 2026-12-19 [V]:** still the 15:53 install (`hands off 1500 / 1501 ms after the unlock (not
  shown)`, a text `7f4c2ebf` no longer has; the same install folder). The lock screen left 7.6 / 7.1 s after the unlock;
  the next home, made behind it, ran its deferred binds in `onResume` when shown (1.1 s) and the screen was black for 2
  / 2.4 s. `7f4c2ebf` waits for the window; **`be906ad8` (D-164)** makes the wait for one not shown end at the lock
  screen's end (`ACTION_USER_PRESENT`) plus 3 s, or 30 s after the unlock, so a lock screen of 7.6 s is waited for. The
  next log names the reason: `shown and drawn`, `shown, not drawn`, `never shown, the lock screen has gone` or `never
  shown, the lock screen stayed`.
- **21:18 and 21:20 on 2026-12-19 [V]** (CI's build of `9d99aeec`; the owner: the black screen still flashes after
  the SIM card's PIN and OK). At 21:18:
  - the wallpaper-only home was shown at 11.372 and drew at 11.398;
  - it handed off at 11.448 `(shown and drawn)` and ended with `finish()`;
  - the system closed its window at once;
  - the next home's start took until 13.259: `onCreate` 651 ms, a stall of 1131 ms adding its window
    (`addToDisplayAsUser`), and its first draw.

  No window showed the wallpaper for 1.8 s. At 21:20 the gap was 1.46 s (00.450 to 01.914). **Changed in `fccd6fea`
  (D-169):** when the home the user chose is this launcher, the wallpaper-only home starts the next home in its place,
  with the task cleared and no animation, and the system keeps its window until the new home has drawn. The log reads
  `… hands off N ms after the unlock (shown and drawn); the next home replaces it once it has drawn`. After it there
  should be no black between the PIN and the home; device verification [P].

**2026-12-20 [H/V]** The owner saw black at 01:41 and 01:46, but not at 01:45. In all three traces
the SIM lock screen started leaving, then reset while hiding and hid the tasks again. D-169 had already
requested the next home before final exit. This sequence alone cannot prove what was visible.
From `Dismiss SIM PIN View` to the launcher's first frame the intervals were approximately 2.20, 2.10
and 1.82 s. The first two intervals include wall-clock adjustments of +438 ms and −544/+935 ms
respectively, subtracted here. The last clock adjustment at 01:46 preceded PIN dismissal.

D-170 (`3199f2e`) confirms the lock screen is gone in the same visible, drawn window after 100 ms.
A late hide or a return of the keyguard cancels confirmation. Look for `shown and drawn, the lock screen gone`
or `lock screen wait limit` and check the visible result after the SIM PIN. Only debug uses direct boot.

**03:26 [H/V]** The owner reports no black screen. The wallpaper handed off with
`shown and drawn, the lock screen gone` at 03:26:20.710 and the next home drew at 03:26:21.561.

### KI-82 The status bar's colours while the launcher loads, and at the drawer's swipe

The owner, 2026-12-19 21:18 and 21:24 [H]: with "auto-hide" off the bar changed its colour several times while the
launcher loaded; it flickered when the drawer was swiped up or down. The logs [V]:
- each new window above the launcher (the bars, the drawer's `DrawerOverlay$Frame`) made `StatusBarStyle.raiseAbove`
  remove the fill's window (`LauncherStatusBarBackground`) and add it again. At 21:24 the drawer's frame came at 42.799,
  the fill went at 42.812, came back at 42.820 and drew at 42.895: about 80 ms without it;
- at 21:20 the hidden bar's surface tried twelve times to add its windows before the launcher's window was there
  (`Adding a window of the surface failed`).

**Changed in `293c29b1` and `b992c911` (D-167):**
- the colours wait for the stable home: the first frame after the first bind, at the latest 15 s. The log reads
  `Status bar: its colours come now (the home is bound)` or `(its time limit)`;
- the fill is raised make before break;
- the surface's windows wait for the launcher's.

`SystemBarsTest` and `StatusBarSamplerTest` cover it.

- **To try**, on the A55 with "auto-hide" off and on:
  - from the restart until the home is there, the bar keeps one look (the theme's), then changes once;
  - the drawer swiped up and down many times: the bar's fill does not blink;
  - the log has the line above once per start and no `Adding a window of the surface failed`.

**2026-12-20 [H/V]** The owner saw no flicker at boot, but still saw it when closing the drawer
with auto-hide off. All three logs release the colours once after binding, without surface-add failures.
None records the closing swipe. The mirror could cover the old fill before its successor drew [A].
D-172 (`7d5aa3100`) keeps the fixed theme strip and clips the whole mirror below it. `DrawerOverlayTest`
checks both sides of the boundary. On device, look for `Fixed status bar height is N px` with a
positive value for a fixed theme strip and zero with auto-hide. Check slow, fast and reversed swipes.

### KI-83 A drawer folder still shows the old icon after editing a member

**2026-12-21, A55 [H].** The owner confirmed that dragging a folder from the drawer to
Home creates the expected independent copy. In the drawer, edit the icon of an app
visible in a folder preview, save and close the folder. The preview keeps the old
picture. A Home folder updates correctly. The first affected build is unknown.

**Local fix [A].** `ShortcutRestyle` now matches the visible members of a
`DrawerFolderItem` even when the app has no separate icon on that tab.
It also updates the open grid in the drag layer. The vertical adapter
invalidates affected cached rows. `DrawerFolderCopyTest` checks save and
reset in both layouts, skipped members, recycled views and the independent
Home copy. Retest on the A55 with an exclusive folder and after a tab swipe.

### KI-84 The owner's requests of 2026-12-22 on a device

D-174 to D-180 are covered by JVM and Robolectric tests [V]. No device has run them. To check:

- **The status bar's place on the 7862.** After the first touch of the home screen the log says "An input monitor watches
  the status bar for page swipes" (swipe detection on); with the bar hidden it says
  "Hidden edge 1x ... monitor=true ... (first touch)". A tap and a long press there
  reach a widget, an icon and the app in a pane; a sideways swipe still moves the pages; with the bar hidden a swipe
  down still brings it. Another app in front gets every touch.
- **Known limits, kept for D-173:** a tap in that place can still be the old window's when it is the very first touch
  after a start, or while the bar's style is held (until the widgets are bound, at most 15 s). Android 8 and 9 system
  devices keep the windows. With the monitor a swipe down in the middle of a shown bar also reaches the system's shade.
- **The status bar on and off** with a widget and a pane drawn down to the lower edge, without a horizontal bar and with
  one at the top and at the bottom: they are fitted to the room and come back as drawn.
- **Home from the drawer** by the key, by the gesture and on the FYT unit's own button, from a page that is not the start
  page, also after an app started from the drawer. The log line is "Home from the app drawer (...): staying on page N".
- **A download** in Chrome and one of the system's download manager: the badge appears, has the menu's number and goes at
  the end.
- **The popup menu** at 70 and 150 % beside the screen's edges, in both orientations, and a folder's menu.

### KI-85 The owner's second list of 2026-12-22 on a device

D-181 to D-185 are covered by JVM and Robolectric tests [V]. No device has run them. To check:

- **The reminder of an update.** It needs a release newer than the installed version; a debug build is not reminded of the
  release of its own version. The log says "StartNotices: An update is looked for in ... ms (wake)" at the 5th cycle, then
  "UpdateNotice: Version ... can be installed". Over the panes, the open drawer, an open folder, and on the 7862 the
  pinned PiP; with the permission to draw over other apps it goes when another app is opened and is back a second after
  the return. After a cold
  boot it comes when 45 s of uptime are over, if that is later than 15 s after the start.
- **"Update" in the reminder**: the progress, "Cancel", the installation; on the standard version also without leave to
  install apps.
- **Android's question** at the 10th opening from another app while another launcher is the default. Android itself may
  stop showing it after the user refused it more than once. Whether the FYT units' systems have the dialog is not
  known [U]; without it the system's screen "Default home app" opens.
- **"Icon position"** with few rows and columns, on the home screen and in both layouts of the drawer: badges, folders and
  their ring while an icon is held over them, the outline of a drop, the item menu, half cells, a turn of the screen.
  A chosen place gives a name about a dozen letters of room; a longer one is cut or runs.
- **"Label" off** on a grid with many rows, in a folder, and with "Follow home screen grid inside folders".

### KI-86 The owner's third list of 2026-12-22 on a device

D-184 as amended, D-186 and D-187 are covered by JVM and Robolectric tests [V], with pictures drawn at the A55's and the
7862's sizes (240 dpi is assumed for the 7862 [A]). The back button's tests also passed once on Robolectric's Android 10,
which the build does not carry. No device has run any of it. To check:

- **The badges of the vertical bar** in both orientations, with few and with many icons, and those of the horizontal bar,
  which must look as before.
- **"Icon position"**: the arrows on the 7862 and the A55, a touch beside an arrow and one in an empty field.
- **The names under the icon shapes** and "Get more icon packs" on the 7862: they were black because the system is in day
  mode there. The heads "Home" and "Drawer" in the popup menu's actions had the same cause.
- **The back button** with "Show notification bar" off: on the first list (it closes the settings), on a page, in the lists of
  apps beside the menu button, with the keyboard open, on a page that asks before it closes. It goes when a swipe
  brings the status bar and is back when the bar leaves. On Android 10 whether the keyboard is open is read from the
  window's insets; if they do not tell, the button goes back at once.
- **The titles** of the two main lists with "Settings text size" at 70 and 150 %, and the room above them with the status bar
  shown, on the phone also after a turn of the screen.

### KI-87 The page indicator of 2026-12-23 on a device

D-188 is covered by JVM and Robolectric tests [V], with pictures of the dialog and of the screen of the place drawn at the
7862's and the A55's sizes. No device has run it. To check:

- **A reboot** with the switch off and with it on. Off, the start has one more look into the preferences that are already
  in memory, in the work put off until after it. On, the log says "HomePageIndicator: The indicator is added" once, after
  "bind finished" and after the panes; after a cold boot that is when 45 s of uptime are over.
- **A swipe**: the elements move in the same frame as the pages, also from the last page to the first with "Infinite scroll",
  and with more pages than elements that fit (size 300 %).
- **What it lies above**: icons, widgets, the panes, the bars on every page, and the auto-hide bar after it is revealed, by
  the button and by the edge handle. "Above it came ...: it is added again" should come once for each reveal and not
  again and again. Below Android 10 it is added again after each return to the home screen, without a look at the others.
- **What lies above it**: the drawer from the first frame of a swipe up to the last of the closing, and the statistics.
- **Touches** through it, on icons and in the panes, and on the screen's lower edge.
- **The pinned PiP of the 7862** covers it.
- **The colour with transparency**: while it is added again both windows are there for a frame or two.

### KI-88 The owner's list of 2026-12-23 on a device

D-189 to D-202 are covered by JVM and Robolectric tests [V]; pictures of the changed screens were looked at, and the cut of
the widgets' corners was drawn once by the hardware renderer. No device has run them. To check:

- **Back** from "Position and color" of the page indicator on the A55 (Android 17), by the gesture and by the button: one
  gesture, and the dialog is there. The log of 03:14 showed why it failed.
- **A rectangle under the hidden status bar**, by a long touch, and the hint for it on the three screens.
- **"Corner radius"** at 0, 8 and 32 with widgets of several apps: Google's and Samsung's, one with a list, a clock without a
  background, a widget made to fit its cells. Above all those that kept their own corners before D-196: name the app and the
  widget if one still does. A widget with a border painted into a picture shows the border's own curve in a filled
  corner. Scrolling the pages with a widget that changes all the time (a player, a progress bar) has to stay smooth. After a restart of the launcher the widgets are first seen with their own
  corners; "HomeWidgetCorners: The widgets' corners are followed" comes once, after "bind finished". A dragged widget is
  a picture without the cut while it is held.
- **The date, music and radio** with a picture and with the own colour as their background, at 0 and at 32.
- **Home in the settings** from another page than the start page, with and without a change that builds the pages again.
- **"Infinite scroll" in the drawer**: horizontal without tabs, horizontal and vertical with tabs, the badges at the seam.
- **The margins** of both grids with "Split margins", and with "Vertical bar replaces margin" off beside the
  vertical bar on either side, and "Horizontal bar replaces margin" off above and below the horizontal one. With all of it at the defaults the pages have to lie where they lay.
- **The bar's music widget**: a tap, a long touch, on the first page and in the bar's window on the others. Before anything is
  changed on its page it has to look as before, without the gap in front of the cover. Then each element moved, resized
  and left out, the buttons in one row and in two, in both orientations, with another bar height, with a long title
  that scrolls, and after "Restore defaults".
- **"Fit text" in the bar's music widget** (D-197): the height of the letters with several heights of the bar, and a short and
  a long title, which has to scroll.
- **The bar's weather widget** (D-198): as before until something is changed on its page, then each element moved and hidden,
  the city and the temperature on one line and on two, fitted texts, in the first page's bar and in the bar's window. A
  long press opens the page. A user of "Large text" gets the usual size.
- **Folders** (D-200): unchanged until something is chosen. Then every shape and layout with 1, 2, 4 and 9 apps, on the 7862 (dark
  picture) and the A55 (light one), a drag of an icon over a folder and into it, opening and closing, a label larger than the
  icons' and one without the icons', "Icon position" with it, "Edit" from the menu. How long the pages take to
  bind with a layout of nine icons and many folders.
- **The page indicator's colour** after "Default", and after another global colour.
- **"Gestures and input"** (D-201). After the update the swipes and the double tap do what they were set to. Then:
  - Whether the touch screens of the 7862 and the 7870 report two fingers at all [U]; a map in a pane still zooms with two
    fingers; the drawer still follows one finger at once.
  - The swipes to the side with one page left. Android's own gesture navigation takes those that begin at the edge.
  - "Haptic feedback" (the owner, 2026-12-26: it did nothing). The launcher asks for the vibration [V]; which setting of the
    phone drops it is not known [U]. Tick the box behind the gear: it vibrates at once, or Android blocks it. With touch
    feedback on and power saving off it has to vibrate, there and with the gesture. If it does not, the end of
    `adb shell dumpsys vibrator_manager` names the reason right after the try (`IGNORED_FOR_SETTINGS`, `IGNORED_FOR_POWER`).
  - "Recent apps", "Assistant" and "Expand quick settings" on the units [U] (the FYT system has a panel of its own); "Toggle dock"
    and "Toggle notification bar"; "Screen lock" and its gear.
  - An app, a shortcut an app publishes (only while the launcher is the default one) and one it makes, and each again after
    the app was updated and removed.
- **The Home button's action** (D-202). The log says "HomeButton: HOME_KEY finds START_PAGE" (or AWAY, COVERED, OTHER_PAGE,
  UNIT) for each press and "HomeButton: Home button: ..." for the action.
  - From the start page and from another page, with the switch on and off, one press and two quick ones. No action for Home in
    an app, and for Home that closes the drawer, a folder, a menu, the overview, a dialog or the notifications.
  - With gesture navigation [U]: Android may pause the launcher before it sends the home intent. Then there is no action.
  - On the units the button on the screen and the one on the case or the wheel, also after a touch in a pane. On the 7862 a
    pane keeps the focus and does not say what else has it: Home that closes the notifications while a pane is on the screen
    runs the action too [A].
  - Ignition off and on, a reboot and an unlock with an action chosen: none of them may run it, and the times have to be
    those without it.
- **A reboot** with everything at the defaults has to give the times it gave before.

### KI-89 The owner's list of 2026-12-24 on a device

D-203 to D-205 are covered by JVM and Robolectric tests [V], and pictures of the two pages "Folders" were compared. No device
has run them. To check:

- **Folders in the drawer**: unchanged until something is chosen. Then every shape and layout with 1, 2, 4 and 9 apps, in the
  vertical and in the horizontal direction, with tabs and a swipe between them; a label larger and smaller than the icons', a
  label without the icons' and the other way round; a folder opened, renamed, dragged to the home screen (it takes the
  look of the home screen's folders); an icon in it changed in "Edit shortcut".
- **After a start** with a look chosen: the folders are the usual ones at first. "DrawerFolderStyles: The drawer's folders have
  the chosen look" comes once, after "bind finished": about 3 s after a restart of the launcher, later after a boot, as the
  work put off waits for up to 45 s of uptime. With the drawer open at that moment the folders change in sight.
- **Two limits, known from the code [V]:** with "Icon position" chosen for the drawer, a folder whose label is larger than the names of
  the icons does not stand exactly in line with them, because the place is worked out in the frozen code from the view's own
  text size. On the horizontal pages a much larger label makes the folder's picture smaller.
- **"Restore defaults"** on the four pages, above all that the created folders stay, and the size of the icons' names after it.
- **"Margins"** in the layout creator: the slider, and the layout after it.
- **A reboot** with everything at the defaults has to give the times it gave before: one look at the preferences in memory more
  in the work after the start.

### KI-90 The owner's list of 2026-12-25 on a device

D-206 to D-211 are covered by JVM and Robolectric tests [V]. No device has run them. To check:

- **The drawer's icons** (D-209), with a pack, with a shape and with both, on the 7862, the 7870 and the A55:
  - Opened for the first time well after the start: "DrawerIcons: The drawer opens with N icons, 0 pictures are still to come".
  - Opened as early as possible after a restart: the same line with a number, then "The pictures in view are there X ms after the
    opening". The start has to end as always: "bind finished", the widgets, the panes.
  - "The pictures of N apps are made ahead" comes once after "bind finished". A quick scroll, the tabs, the search, a folder.
  - After a change of the pack, the shape, a colour, "Edit shortcut", night mode, an update of an app and past midnight (a pack's
    calendar) the drawer has the new icon; the clock of a pack still ticks.
  - The memory in the "Health:" line, with several hundred apps [U].
- **A reboot** has to give the times it gave before, with the drawer left closed.
- **The badges** (D-207): the old common colour in all four places after the update, then each colour alone; the number on a light
  inside; "Restore defaults". The one preview: a tap on its icon goes through the places with badges, and a colour that is
  chosen shows its place.
- **The marks** (D-208) with a large "Settings text size", with titles of two lines, and in a language written from the right.
- **The "+"** on a black, a white and a grey tile, and the previews of both pages "Folders" by day and by night (D-206).
- **Apps an icon pack does not have** (D-210), with Lawnicons on the A55 and on Android 10:
  - Off, everything is as before: such an app shows its usual icon, and its own monochrome layer only with the variant
    "Material You" from Android 13. "Icons" in the log names the apps that were not found.
  - On: which icons come out badly (a photo, a pattern, a sign close to its ground) [U]. The list and "Edit shortcut" with
    the same app, on both places, in a folder, on a bar with "Apply for horizontal bar", by day and by night.
  - A reboot with the switch off has to give the times it gave before; with it on, "bind finished" and the first icons
    beside those times.
- **"Settings"** (D-211) in several shapes on the home screen, in the drawer, in a folder and on both bars; its gear also with
  Lawnicons and the switch on. A pack that has an icon of its own for it, and one edited by hand, are cut as any icon.

### KI-91 The backup and Material You without a pack on a device

D-213 and D-214 are covered by JVM and Robolectric tests [V]. No device has run them. To check:

- **The backup, first on a device where a loss does not matter:**
  - Save and restore on the same launcher: "Restored the tables", "Restored N files and the settings: true", then the restart. The
    layout, the folders, the edited icons, the bars and the panes as they were; the widgets go on without a question.
  - After an uninstall and a new installation: the system's question for each widget, also "always allow"; refuse one of them.
    Which widgets have to be set up again [U].
  - The app for files on the 7862 (Android 10) and the 7870. Without one: `Download/Launcher66_Backup` and the list of the
    backups there.
  - A turn of the A55 while the question is open. Cancel, Back and a photo in place of a backup change nothing.
  - A backup of the 7862 on the A55 and back: what of a layout in pixels needs correcting [U].
  - The time from the confirmation to the restarted home screen [U].
- **Material You without a pack:** the home screen, the drawer, both bars with their switches, folders, "Settings" in a shape; day and
  night. A reboot with it on and off: off it has to give the times it gave before.

### KI-92 The colours of the style, the kept icons and the shortcuts' list on a device

D-215 and D-216 are covered by JVM and Robolectric tests [V]. No device has run them. To check:

- **The colours** (D-215), with Lawnicons and a second pack, on both places: Standard, Light, Dark, Custom colors, Alternative and
  Material You, each beside the pack's own icons; after a new wallpaper (Android 12 and later) and a change of day and night. A
  pack with icons of all colours gets Material You. Whether a pair is read wrongly from some pack [U].
- **The kept icons** (D-216), first with "Icons for apps missing from the pack" on:
  - Wait about ten seconds after the start or the last change. The log has "IconSet: icons-made: N pictures, X KB written in Y ms"
    and the same for icons-drawer. Then reboot.
  - After the reboot: "icons-made: N pictures are there, known after X ms", and "DrawerIcons: The pictures of all apps are there after
    X ms, N of them from the last time". Compare "bind finished" and the first icons with a reboot after "Clear cache" in the
    system's app settings.
  - With the switch off a reboot has no icons-made in the log; icons-drawer and icons-ready (KI-93) are there.
  - After an update of an app or of the pack, another shape, colour, size of the icons, language, and on the next day (a pack's
    calendar) no icon is an old one.
  - The power cut a moment after a change, as in a car: the icons are whole at the next start.
- **"Shortcuts"** of "Gestures and input": open and close an app at the top, in the middle and at the end of the list, two after each
  other, quickly, and one with more shortcuts than the screen has room for; also with the animations of the system off.

### KI-93 The kept standard icons at a reboot of a device

D-217 is covered by JVM and Robolectric tests [V]. No device has run it, and what a reboot gains is [U]. To check, on the A55 and
the FYT 7862:

- Install, start, wait two minutes (the log has "IconSet: icons-ready: N pictures, X KB written in Y ms"), reboot twice. The first
  start after the installation is no faster: it fills the file. It also holds the decoded icons until the file is written.
- From the second reboot on: "icons-ready: N pictures are there, known after X ms". Compare "start screen bound", "workspace loaded",
  "bind finished" and "drawer list ready" with the captures of KI-79, and the time to decode the icons with its 2.9 to 9.5 s. Compare a
  reboot after "Clear cache" in the system's app settings, which removes the file and leaves the PNGs of the standard icons.
- If a reboot is slower on one of them, the reading of the larger file is the first suspect (8 MB instead of 1.5 on the A55): the
  file is read while the system still starts.
- No icon is an old one or in a wrong colour after an update of an app, another language, shape, size of the icons and skin, and an
  icon with clear parts has clean edges.
- Space: up to 32 MB in the app's cache for each of icons-made, icons-drawer and icons-ready.

### KI-94 The search field and the keyboard on a device

D-219 is covered by a test on Android 14's `ViewRootImpl` with the insets of Android 16 [V]. No device has run it. To check:

- **The A55**, "Show notification bar" off: a tap on the search field of the drawer, the widgets, the lists of apps and of the
  shortcuts, in both orientations. No strip at the top, and the page stays; also while typing and after the keyboard closes. Then
  the same with the bar shown.
- **Android 8 to 10 (the 7862) is not changed, and may have a strip of another kind [A, read in AOSP 10]:** while the keyboard is
  there the system takes away the flag that hides the status bar (`DisplayPolicy.mForcingShowNavBar`), so the bar itself
  comes, and the window goes down by what it covers of the field. A fix would go through `StatusBarPeek`, which the start
  uses too, so it waits for the owner's word.

### KI-95 The lock of the FYT 7862 and the page indicator's size on a device

D-220 and D-221 are covered by JVM and Robolectric tests [V]. How the 7862 behaves was read in its decompiled code; no device has run
the change. To check on the FYT 7862:

- **"Turn off screen":** one touch turns the screen on. With it on "Double tap", two taps on the black screen leave it on, and two
  more make it black. The rule counts on the unit reporting "on" only after the launcher got the touch [A]: if the screen goes
  black again, look in the log for "Black screen off (not a sleep)" (`WakeSignals`) before "Home double tap".
- **"Allow screen lock"** on an installation without a chosen method: no question, "Lock without sleep" is checked. The log of a lock:
  "UnitLock: Lock without sleep: lock screen asked for, black screen asked for". After a touch the lock screen is there (with
  a lock set in Android), GPS and Bluetooth go on, and the unit does not fall asleep behind the lock screen after a minute [A].
- After a restart with this lock on a gesture the launcher does not ask for the accessibility service.
- **"Accessibility"** or "Device administrator" chosen there: the question names the sleep. What the sleep does to GPS and Bluetooth, and
  whether a touch ends it, is worth a look once [U].
- **"Page indicator":** the strip in the screen of the place is as high as the bar with "Resizable horizontal bar" at its least and its
  most, and its buttons are usable at the least. The line at 100, 200 and 300 %, on the home screen and in the dialog.

### KI-96 The radio's station beside the track, and the players of com.syu.media, on a device

D-222 and D-223 are covered by JVM and Robolectric tests [V]; what the units send was read in their decompiled apps, and no unit has run
the change. To check:

- **FYT 7862, only the frequency in the widget:** switch RDS on in the radio app, tune in a station whose name the app itself shows, and
  look at the line "RADIO: freq=…" of the log's dump: "tuner type" 1 or 4 with a name in `ps` is a unit that can say it. Type 3, or 4 with
  an empty `ps`, is one where `com.syu.radio` keeps the texts to itself [A]; a file `/sdcard/radio_logo/Name_98.8.png` gives the name there.
- **Both units, "Station name next to the track":** the three orders with a station that sends a text (often the song); the frequency in
  place of the name for a station without one; the change of the setting reaches the widget without another station being tuned in.
- **FYT 7870:** the name typed for a station in the app; an online station and music started one after the other, both ways: the widget
  shows the one started last and does not go back; the BT title and artist change together; a page of online radio closed and opened
  again shows its station within about a second.

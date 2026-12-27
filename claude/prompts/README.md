# Prompt catalogue

The implementation briefs (Opus → Sonnet) and the analyses written for them. The briefs are in Polish; this
catalogue is in English.

## Folders

| Folder | Holds |
|---|---|
| `active/` | The brief being implemented or waiting for its device review, and the analyses it uses. Now: the plan of "Gestures and input" (2026-12-23), implemented, which waits for the owner's device review; the plan of the release (2026-12-27), which waits for the owner's answers. |
| `archive/` | Finished briefs. **Read-only history: never edit them.** |
| `archive/analysis/` | Log analyses and comparisons written as input for a brief. |

Workflow (details in `../CLAUDE.md`):

1. Add a row to this catalogue **in the same commit** as the new brief, which goes to `active/`.
2. After the owner's device review, `git mv` the brief (and its analyses) to `archive/` and update its status
   here.

File names: `sonnet-prompt-YYYY-MM-DD-<topic>.md` for briefs; `opus-logs-…`, `opus-analysis-…` or a
descriptive name for analyses.

## Paths inside the briefs

The briefs are unchanged since they were written, so some paths in them are old. Read them as follows:

| A brief says | Today |
|---|---|
| `docs/<name>.md` | `archive/<name>.md` here, or `archive/analysis/<name>.md` for the four analyses that came from there (moved 2026-11-10 from `docs/`, then 2026-11-12 from `Claude/` to `claude/`; `git log --follow` shows the history) |
| `decompiled_carinfo/`, `decompiled_com.syu.*/` | the zip files `archive/decompiled/carinfo.zip`, `com.syu.canbus.zip`, `com.syu.media.zip`, `com.syu.radio.zip` (since `22490c9e0`, 2026-11-21; inside them the folders have no `decompiled_` prefix). Before that the folders `archive/decompiled/decompiled_*` (moved there in `8bfc5a8d`) |
| `fuel_stats_example/` | `archive/fuel_stats_example/` |
| `decompiled_FYT_jars/` | removed from the tree in `8bfc5a8d`; back since `22490c9e0` as `archive/decompiled/7862/system.zip`, `7870/system.zip` and `7870/system_ext.zip` |
| flavor `fyt`, tasks `testFytDebugUnitTest`, `assembleFytDebug` | flavor `system`, `testSystemDebugUnitTest`, `assembleSystemDebug` |
| branch `ccr-087eed00-gbqsuz` | `testBranch` |
| "bottom bar", "left bar" | horizontal bar, vertical bar |

## How the status was established

The commit subjects that each brief prescribes were matched verbatim against `git log`. Every prescribed
subject exists, in the brief's order. Four briefs prescribe no subjects; for those (marked ≈) the commits were
matched by topic and time. "Follow-ups" are commits on the same topic made right after the round without a
brief of their own.

**Statuses:**

- ✅ implemented: all prescribed commits are in `testBranch`, and later rounds build on them. This says the
  work was done, not that it works on a device.
- ↩ partly reverted or superseded later (see the note).

A brief existing proves nothing by itself. The status comes from git; what is known about devices is in the
section "Device results on record" below.

## Briefs

| # | Date | File (`archive/`) | Topic | Commits | Status / notes |
|---|---|---|---|---|---|
| 1 | 10-27 | `sonnet-prompt-2026-10-27.md` | C1–C12: 7870 on Shizuku: waiting for the VD host, logcat, uiMode, parking assets, key redaction, night mode, hygiene. Based on `archive/analysis/log-analysis-2026-10-26.md`, and overrides it where they differ | `66961f21` `d366d3be` `cf7b175c` `05efb292` `5791c694` `2148c52c` `43d89b4d` `771f9387` `0c3cc191` `bb669baa` `02a13c5e` `22bb4f98` | ✅ ↩ C1 reverted in #3 (`735e308b`) |
| 2 | 10-27 | `sonnet-prompt-2026-10-27-music-widget.md` | D1–D5: music widget lines and "Live", sizing, night brightness floor, canbus guard, OpenWeather key test | ≈ `34c05384` `9c889643` `85f36a7d` `8cc9f9a9` `8cc9e48f` | ✅ D3 refined by #6 (by chipset) |
| 3 | 10-27 | `sonnet-prompt-2026-10-27-bar-pip.md` | E1 swipe on the auto-hide bar; E2a/E2b pane moves in the page frame; E3 pinned PiP only on 7862/8581 | ≈ `053c7995` `bf47df57` `50714e55` `a2959497`; follow-up `4f94b198` | ✅ ↩ E3 superseded by #6 (D-03) |
| 4 | 10-27 | `sonnet-prompt-2026-10-27-pinned-logcat.md` | R revert of `66961f2`; D logcat defaults by build; S StrictMode in release; P1–P3 pinned PiP; L log file names; I legend; T translations | `735e308b` `2b70e8f4` `5bb6e2d7` `ea0ecfa3` `6451e395` `7c7b158c` `d5d6cb73` `ff3dcc0a` `a843af1e`; follow-ups `f1ae1f56`…`06fb5b5d` | ✅ |
| 5 | 10-28 | `sonnet-prompt-2026-10-28-cling.md` | C1–C3: remove the Cling leftovers (dead code, no visible change) | `de25567b` `8bddb4c9` `4f6ee7de` | ✅ |
| 6 | 10-28 | `sonnet-prompt-2026-10-28-device-identity.md` | Platform by chipset (with the **verified platform map**), device line, clipboard link, Shizuku Next, carinfo out of the build, res clean-up | `84d8a3ed` … `0c1895b0` (13 prescribed); follow-ups `ee9b303f` `4ab8ddb3` `620fd619` | ✅ |
| 7 | 10-28 | `sonnet-prompt-2026-10-28-canbus-requests-logcat-stop.md` | C1–C8: canbus library v1 and its script, import, code reader guesses, logcat stop button, README | `9a05cfce` `1e3d934a` `34f764a6` `99493ca3` `0be3b0e6` `7f07582f` `9d5bc0b7` `ee0e7a0e` | ✅ |
| 8 | 10-29 | `sonnet-prompt-2026-10-29-canbus-library-classes-reader.md` | D1–D5: library-only classes, fuel and range codes (format v2), reader without zeros, estimator, CAN-box frames | `75d41dff` `f2e178bc` `5fd0aec8` `dd6871f2` `5c785b93`; follow-ups `e393ca5d`…`4d043ffa` | ✅ |
| 9 | 10-30 | `sonnet-prompt-2026-10-30-canbus-library-update.md` | Library from the newer `com.syu.canbus`, several code pairs, export, diff and merge. With `archive/analysis/canbus-app-comparison-2026-10-30.md` | `2894aadc` `438e2e21` `98bf89fa` `ca201326` `6e6a2a51` | ✅ |
| 10 | 10-30 | `sonnet-prompt-2026-10-30-reader-labels-fixes.md` | Readable reader categories, small fixes after a test drive | `83d8ac10`; follow-up `8153720b` | ✅ |
| 11 | 10-30 | `sonnet-prompt-2026-10-30-fuel-estimate-handover.md` | Smooth handover between the car's value and the estimate | `bd86cfbd`; follow-up `43ea9093` | ✅ |
| 12 | 10-31 | `sonnet-prompt-2026-10-31-fuel-model-v3.md` | Fuel model v3: physics, car data, road grade, RPM, codes, units, stats window | `8b51f33a` `e421cdb0` `aa9fcbae` `b3e50f33` `fd29a66d` `f97c20c4` `943163f9`; follow-up `495fb7f1` | ✅ |
| 13 | 10-31 | `sonnet-prompt-2026-10-31-fuel-handover-and-window.md` | Stats window width; handovers in steps and over time | `71b4dea8` `36838e55` `5fe28bad` | ✅ |
| 14 | 10-31 | `sonnet-prompt-2026-10-31-stats-window-font.md` | Stats window font and widths | `af257c3a` `cb897ac0` | ✅ |
| 15 | 10-31 | `sonnet-prompt-2026-10-31-stats-window-alpha.md` | Full alpha of the stats window through root or Shizuku, touches pass through | `c9e4650c` | ✅ |
| 16 | 11-01 | `sonnet-prompt-2026-11-01-left-bar-spacing.md` | Left (now vertical) bar spacing in both orientations | ≈ `219c47eb` | ✅ |
| 17 | 11-02 | `sonnet-prompt-2026-11-02-widgets-bars-layout.md` | Tasks 1–4: trim widgets at the bars like PiPs, text fit, move → cut → reset, dual PiP minimum | ≈ `d74b5a3b` `adf77fca` `53655786` `d2b4e83a` `a2b0516e` `5a867334` `ad48b72e` | ✅ |
| 18 | 11-02 | `sonnet-prompt-2026-11-02-screens-from-model.md` | Pages and custom elements planned by the model (DB) | `a0378f06` `debe430a` `8d178056` `660bad7d` `4d313903` `56418db5` | ✅ |
| 19 | 11-03 | `sonnet-prompt-2026-11-03-crash-loop-and-log-fixes.md` | FYT crash loop, crash reports, loop guard, log fixes. Cold-start profiling left out of scope | `5d9b6889` `66e2ce1a` `b446402d` `b51ae4cd` `56878940` `2da730f3` `7b9a8ad3`; follow-up `e3edfb3b` | ✅ |
| 20 | 11-03 | `sonnet-prompt-2026-11-03-bar-icons-pane-bounds-cold-start.md` | Bar icons off the main thread, the pane bounds pump, a lighter cold start. Answers `archive/analysis/opus-analysis-2026-11-03-remaining-log-findings.md` | `09d94e43` `efa70192` `69aac3b1`; fixes `93c9bd76` `e6cf49bb` | ✅ |
| 21 | 11-04 | `sonnet-prompt-2026-11-04-screens-overlaps-spotify-log-legend.md` | Screen number past the last page, overlaps on every page, Spotify sign-in on the main display, log legend | `d55390a8` `a2a180c7` `1c32b4d0` `1ace1496` | ✅ |
| 22 | 11-05 | `sonnet-prompt-2026-11-05-media-system-canbus7870.md` | `com.syu.media` covers and hearts; flavor `fyt` → `system`; FYT code fuse; the 7870 CAN library; automatic code check; VD host protocol 3; standard flavor permissions through the host; panes survive a recreation. §7 = deferred idea | `e2086527` `314897ef` `fbf4632c` `4721980e` `916beeaf` `1ca66135` `b574e758` `608ff0a8` `da02b9f7` `502464e7`; follow-ups `9849b1cd` `429ce279` | ✅ C11 (conditional) not needed |
| 23 | 11-05 | `sonnet-prompt-2026-11-05-review-bottom-bar.md` | Round 1 review fixes, 7870 log fixes, bottom bar: handle, widget bar, every page | `06d62c4e` … `8c1ca9d6` (12) | ✅ |
| 24 | 11-05 | `sonnet-prompt-2026-11-05-widget-bar-layout.md` | Round 2 fixes, the music layout in the widget bar | `0c13dddc` … `e717b75f` (8); follow-ups `13ca7186` `d72fe14c` `48b4ac3f` | ✅ |
| 25 | 11-05 | `sonnet-prompt-2026-11-05-widget-bar-round4.md` | Round 3 fixes, widget bar sizes, the weather manager stops when no weather is shown | `0767fd7a` … `11e49736` (7) | ✅ |
| 26 | 11-05 | `sonnet-prompt-2026-11-05-every-page-bar-fixes.md` | Edge handle crash; icons and jank of the bar on every page | `347f06be` `656decb4` `11e70c29` | ✅ |
| 27 | 11-06 | `sonnet-prompt-2026-11-06-creator-hint-canbus-leak.md` | Creator arrows, the double-tap hint, canbus callback leak | `ea203541` `cced3912` `5e3fb395` | ✅ |
| 28 | 11-06 | `sonnet-prompt-2026-11-06-edge-handle-width.md` | Edge handle as wide as the left bar | `4677b990` | ✅ |
| 29 | 11-07 | `sonnet-prompt-2026-11-07-dab-bt-bars-settings.md` | C1–C10: DABdream back to its pane, BT widget, handle tap on Android 10, fuel speed threshold, Spotify and fYT Rating state, bars renamed, the Bars category, bar sides, handle on either edge. Uses `archive/analysis/opus-logs-2026-11-07-dabdream-home-and-bt-widget.md` | `a64a2e90` `24ea895b` `9a61126a` `70f04048` `b0d2729e` `0ea8f2eb` `d0e67aaf` `663800c2` `9bc0faa5` `6080ce99` | ✅ ↩ the owner confirmed C1, C2 and C6; C3 did not work and was replaced by D4 of brief 30 (see below) |
| 30 | 11-08 | `sonnet-prompt-2026-11-08-top-bar-button-vertical-every-page.md` | Top bar below the status bar, button or handle, the vertical bar on every page, touches under the handle | `a4f522bf` `1843f8a6` `5604d116` `4b63a077` | ✅ confirmed by the owner on a device (see below) |
| 31 | 11-08 | `sonnet-prompt-2026-11-08-top-bar-box-vertical-corner-creators.md` | Top bar on the page's box, the vertical bar in the empty corner, creators as the home screen | `752222ec` `6961a9ca` `8a0229d5` | ✅ confirmed by the owner on a device (see below) |
| 32 | 11-08 | `sonnet-prompt-2026-11-08-vertical-window-side-one-creator-stats.md` | Vertical bar window on the right, one creator for every page, stats window moved by the bars | `fc5cac17` `76c1c110` `f791b67e` | ✅ confirmed by the owner on a device (see below) |
| 33 | 11-08 | `sonnet-prompt-2026-11-08-workspace-load-widget-style-creator-overlap.md` | G1–G3 with rules R1–R3: workspace load watchdog, widget colors as view tints, one overlap rule | `e3136f45` `b1fe254c` `3dd71894` | ✅ confirmed by the owner on a device, 2026-11-12 (see below) |
| – | 12-23 | `active/plan-2026-12-23-gestures-and-input.md` | Plan of the page "Gestures and input": gestures, the Home button, the choice of an action, an app or a shortcut | `36083cdb` `44e0f20e` `2ffab352` `8b98beff` `f94b588d` `9fe5c4a7` `3bf4c7cd` | accepted by the owner the same day, with answers to its five questions (D-201, D-202); implemented, waits for the owner's device review (KI-88) |
| – | 12-27 | `active/plan-2026-12-27-release.md` | Plan of the release: its files and names, and what the repository needs so that CI makes `installer.zip`, `installer-debug.zip` and `uninstaller.zip` | – | proposal, waits for the owner's answers to its four questions; nothing is built |

Note: commit `0ea8f2eb` (fYT Rating, C6 of #29) carries a lower-case subject (`fYT Rating: …`), which the
verbatim match missed; it was matched by hand.

## Analyses (`archive/analysis/`)

| Date | File | Language | What it is | Used by |
|---|---|---|---|---|
| 10-26 | `log-analysis-2026-10-26.md` | PL | Four 7870 logcats read with grep only; findings P1–P11, marked [OBS]/[HIP] | #1, which confirms or refutes each item. P10 (move and rotate the API key) was decided against by the owner: D-26 |
| 10-30 | `canbus-app-comparison-2026-10-30.md` | PL | Old vs new `com.syu.canbus`: IPC identical, the `DATA[n]` shift (+11 for PSA), what changed for car 1507667, recommendations | #9; lasting reference for `DATA[]` indices |
| 11-03 | `opus-analysis-2026-11-03-remaining-log-findings.md` | EN | Three findings left after #19 (StrictMode on bar icons, pane bounds, cold start) | #20 |
| 11-07 | `opus-logs-2026-11-07-dabdream-home-and-bt-widget.md` | PL | The tester's report and log excerpts (170 KB): DABdream crash after Home, BT widget state | #29 |
| 10-26 | `memory-2026-10-26-stock-sources-7870.md` | EN | A session's own memory note on the stock-sources work: what was built, the owner's 7862 result, the open questions for the 7870. Supplied by the owner on 2026-11-12 and stored as it was | stands in for the brief that never reached the repository (see "Briefs outside the catalogue") |

## Device results on record

From the review sections of later briefs and from the chat reports (`../chat_archive/`). "None on record"
means no source read says how it went on a device; the owner may know more.

| Briefs | What is on record | Source |
|---|---|---|
| 1 | The owner checked the round on the 7862: "działa bez zmian, tak jak miało być" | brief 2 |
| 3–4 | Pinned PiP after the fixes: "Działa niemal idealnie". Pane and stats movement on the A55: "niemal idealnie". The last fix for the 7862 stats window "didn't work as it should" and the owner reverted it "to acceptable state" | CHAT_10; the owner 2026-11-12; `../KNOWN_ISSUES.md` KI-21 |
| 5 | Three CI runs green. No device test | CHAT_07 |
| 6 | CI green. The resource clean-up (U1) caused a white plate under every icon, fixed by `ee9b303f`. Not checked on a device in the conversation | CHAT_11 |
| 16 | CI green. Look on the devices not reported | CHAT_09 |
| 17 | The owner reported the date cut off after the first version; follow-up `3eb7798`. No result after it. The implementation differs from the brief in four points (stats overlaps, effective minimum, grid-line candidates, when `Helpers` runs) | CHAT_13 |
| 19 | The next analysis says its fixes "were verified in these logs" (A55) | `archive/analysis/opus-analysis-2026-11-03-remaining-log-findings.md` |
| 21 | CI runs 366–369 green. None of the device scenarios was run | CHAT_12 |
| 22 | A tester's report from the 7870: FM covers working, BT cover and play symbol wrong, DABdream stops after Home | `archive/analysis/opus-logs-2026-11-07-dabdream-home-and-bt-widget.md` |
| 29 | Owner: C1, C2 and C6 correct. C3 (touch through the handle on Android 10) did not work and was replaced by D4 of brief 30 | CHAT_14, CHAT_15 |
| 30 | Owner: D2, D3 and D4 work ("Dotyk przechodzi, swipe również działa prawidłowo") | CHAT_14, CHAT_15 |
| 31 | Owner: "Wprowadzone zmiany działają." | CHAT_14 |
| 32 | Owner: "Wprowadzone zmiany działają." | CHAT_14 |
| 33 | Owner, 2026-11-12: "It works as intended." | the owner's answer in the consolidation session |
| 2, 7–15, 18, 20, 23–28 | None on record in the sources read. Later briefs build on them and open with a review of the round before | the briefs themselves |

## Instructions that later briefs replaced

An archived brief is right for its date. Where two disagree, the later one holds.

| Earlier instruction | Replaced by | Decision |
|---|---|---|
| Brief 1, C1: force every logcat capture on in debug builds | Brief 4, R: reverted | D-06, D-24 |
| Brief 3, E3: pinned PiP only where `com.syu.music` is installed | Brief 6, D2: by chipset | D-03, D-45 |
| Briefs of 2026-10-28 (7 and its neighbours): new keys in English only | all 59 files, stated in every brief from 29 on | D-10, D-46 |
| Brief 17: date and week day with AppCompat autosize | the same round's follow-up: `BoxTextFit` | D-41, D-47 |
| Brief 17: stats window as an obstacle others avoid; brief 32 first draft: fixed element in the resolver | Brief 32 as amended (`7b920b51`): only the bars move it | D-16 |
| Brief 21: overlapping elements are cut, then moved, then reset | Brief 33, G3: moved, then cut, then reset; touching is no overlap | D-17 |
| Brief 29, C3: touches injected under the edge handle on Android 10 | Brief 30, D4: an input monitor | D-18 |
| Brief 31, E3: two creators made to look alike | Brief 32, F2: one creator for every page | D-18 |
| Briefs 1–16: branch `ccr-087eed00-gbqsuz`; briefs 1–21: flavor `fyt` | from brief 17 `testBranch`; from brief 22 flavor `system` | D-01, D-25 |

## Briefs outside the catalogue

Work that was done from a written brief which is not in this folder.

| Date | What | Where the brief is | Implemented as | Source |
|---|---|---|---|---|
| 2026-10-23 → 10-26 | FYT stock sources behind the music widget (work packages WP1–WP12; P3 optional) | **Not in the repository.** A session note about it is: `archive/analysis/memory-2026-10-26-stock-sources-7870.md`. The brief itself was `docs/prompts/sonnet_stock_media_sources.md`, with a tester's guide `docs/7870-stock-sources-test.md`, in a local commit `0b722649` that was never pushed | `ded0e6ef`, `d5030a6e`, `4ad0bed2`, `f1773cc1` [V]. P3 (online radio logos, BT cover) came later with brief 22 (`b574e758`) | CHAT_06 |
| 2026-11-12 → 11-13 | **Round 13:** the owner's 19 tasks (settings texts, bar windows, backgrounds and colours, the stats window, the wallpaper, fYT Rating, the grid of the home screen) | The owner's request was given in the conversation and is not stored. The audit written for it, which stood in for a brief: `../reports/audit_blueprint_2026-11-12.md` | `4e73d1178` … `ca27a7637` (25 commits, the subjects the audit lists where it lists them), `52d75131c` and the documentation commit after it. One session audited, decided and implemented; there was no separate review | `../reports/implementation_report_2026-11-13.md`. No device result yet (`KNOWN_ISSUES.md` KI-30) |
| 2026-11-15 → 11-20 | **Rounds 14–23:** the owner's tests on the 7862 and the A55 and the fixes that followed (bars on every page, the statistics window, widgets and icons, the grid, the settings, the home screen's check, the GPS) | The owner's requests were given in the conversation. The session's plans, in Polish, newest round first: `archive/plan-2026-11-15-rounds-14-23.md` (kept 2026-11-20) | The commits each round's section lists. One session planned and implemented; there was no separate review | `../reports/implementation_report_2026-11-15.md`, sections "Round 14" … "Round 23"; the owner's results in `../PROJECT_STATE.md` |
| 2026-11-20 | **Round 24:** KI-45 (the screens kept in memory, one window thread for the status bar strip, the home check waiting for the binding) and CI only after a change of the code | The owner's request was given in the conversation. The session's plan, in Polish: `archive/plan-2026-11-20-round-24.md` | `46b59b2a7` … `f49e05101`. One session planned and implemented | `../reports/implementation_report_2026-11-15.md`, section "Round 24"; confirmed by the owner's log of 2026-11-20 18:21 |
| 2026-11-20 | **Round 25:** two older StrictMode reports (KI-46), the order of the horizontal bar's elements (D-77), the settings' dark dialogs (D-78), three sections in "Bars" (D-79) | The owner's request was given in the conversation. The session's plan, in Polish: `archive/plan-2026-11-20-round-25.md` (archived 2026-11-22) | `6670ecf8b` … `8118d0af9`, `2098a8037`. One session planned and implemented | `../reports/implementation_report_2026-11-15.md`, section "Round 25"; the A55 works but for the dialogs after a turn (round 26); the 7862's log awaited |
| 2026-11-21 → 11-22 | **Round 26:** the settings' dialogs and work after a turn (D-82, KI-47), "App icons" without "Resizable" (D-71), the apps list fitted or hidden (D-80), the 7870's covers and position slider (D-81, KI-48); the pinned PiP checked in the 7862's framework (D-34, KI-15) | The owner's request was given in the conversation. The session's plan, in Polish: `archive/plan-2026-11-21-round-26.md` (archived 2026-11-22) | `edcee91a9` … `6c525ff3e`, then the documentation commits. One session planned and implemented | `../reports/implementation_report_2026-11-15.md`, section "Round 26"; the A55 works (2026-11-22), the 7870 tester's result awaited |
| 2026-11-22 | **Round 27:** the position slider for every player (D-81, KI-50), "Start on wake" (D-83, KI-50), the canbus script's zips described (KI-49) | The owner's request was given in the conversation. The session's plan, in Polish: `archive/plan-2026-11-22-round-27.md` (archived 2026-11-25) | `7ec71e8dc` … `58b5c3365`, then the documentation commits. One session planned and implemented | `../reports/implementation_report_2026-11-15.md`, section "Round 27" |
| 2026-11-25 | **Round 28:** crashes, the vertical bar's window, the stats window, the logcat stop, direct boot, the four app widgets removed; the music slider; the theme colour, switches and the stock layout gate; home gestures, double tap, folders, free and overlapping widgets; bars without elements; the app drawer (vertical, search, tabs); the widget list; notification badges | `archive/sonnet-prompt-2026-11-25-round-28.md` (Polish; planned in one session, implemented in another; archived 2026-11-27) | **Done, partly:** implemented 2026-11-26 (`0dc2cb603` … `0751ebbb6`) except E1's horizontal half, E2, E3 and G1, which round 29 built. The owner's A55 result of 2026-11-27 is in `../KNOWN_ISSUES.md` KI-51 | `../reports/implementation_report_2026-11-15.md`, section "Round 28" |
| 2026-11-27 | **Round 29:** CI in batches and faster (D-93); the start at the unlock (D-99, KI-54); the heart, the theme colour of the PiP rows, dimmed rows, the swipes; folders following the home screen; freeform and overlapping widgets by pixels (D-96); the drawer (drag from the list, letters, spacing, tabs, the keep rule D-94, the tab creator); the badges' slider (D-95); the fuel estimate's switch (D-97); the 7862's keyboard above the bars (D-100); the settings' text size (D-98); round 28's E1 horizontal, E2, E3, G1; memory and touch-path work | The owner's request was given in the conversation. The session's plan, in Polish: `archive/plan-2026-11-27-round-29.md` | `e13ee4080` … `77f440135`, then the documentation commits. One session planned and implemented | `../reports/implementation_report_2026-11-15.md`, section "Round 29" |
| 2026-11-27 | **Round 30:** the owner's test of round 29: the preview crash of the list of widgets, the category titles, "Hide the app drawer button" with the bar's window and its row, "Display horizontal bar" off (D-87), freeform widgets drawn in their frame (D-105), the list of widgets' look (D-104), the drawer's gap, letter bar and smooth tabs (D-103), the dialogs' size and text (D-101, D-102) | The owner's request was given in the conversation. The session's plan, in Polish: `archive/plan-2026-11-27-round-30.md` | `ebe752b53` … `e42cbbd54`, then the documentation commits. One session planned and implemented | `../reports/implementation_report_2026-11-15.md`, section "Round 30" |
| 2026-11-28 | **Round 31:** the owner's A55 test of round 30 (all works): the bar window's leak, overlapping widgets after the settings and at a drag (D-106), the drawer's tab at the lift and the tap (D-107), the widget list's scroll, previews, arrow, shortcuts and drop (D-108), the vertical bar while the drawer comes in (D-109), badges past the icon (D-110), "Only the known title and artist" (D-111), the radio's RDS with PTY on a switch (D-112) | The owner's request was given in the conversation. The session's plan, in Polish: `archive/plan-2026-11-28-round-31.md` | `54e3aa938` … `5cc9bfa33`, then the documentation commits. One session planned and implemented | `../reports/implementation_report_2026-11-15.md`, section "Round 31" |
| 2026-12-02 | **Round 32:** the owner's A55 test of round 31 (all works but three points) and eleven new faults: the bar's widths in both orientations (D-113), the widget list opening in place with its previews and a steady handle, the vertical bar gone as the drawer is in, less work before the drawer opens, the movable Apps tab (D-114), the drawer's top in one unit (D-116), recents keeping the page (D-115), one arrow, one dragged picture, hidden bar windows and the keyboard, the bar's cover off the edge (D-117), the slider's unplayed part (D-118), the week day's listeners and size, whole badges (D-110), LeakCanary's accessibility wrapper, a health line | The owner's request was given in the conversation. The session's plan, in Polish: `archive/plan-2026-12-02-round-32.md` | `bc0ee3588` … `7d911a1a9`, then the documentation commits. One session planned and implemented | `../reports/implementation_report_2026-11-15.md`, section "Round 32" |
| 2026-12-03 | **Round 33:** the owner's A55 test of round 32 (all works but four points) and seven new faults: the vertical bar fading with the drawer (D-109), the widget list without animation (D-123), the drawer on the first tab with a switch for the main one (D-120), one collapsed bar and arrow with auto-hide, the date hidden with it in portrait, the auto-hide bar and its handle above every window (D-119), the order screen's summary and check boxes, the Tabs rows' sizes, the liked heart's outline (D-121), Fit packed to the icons (D-122), the music and Fit rows for what the bar shows (D-124) | The owner's request was given in the conversation. The session's plan, in Polish: `archive/plan-2026-12-03-round-33.md` | `cbc225680` … `0bd558a31`, then the documentation commits. One session planned and implemented | `../reports/implementation_report_2026-11-15.md`, section "Round 33" |
| 2026-12-03 | **Round 34:** the owner's test of round 33 on the A55 and the 7862 (all works) and five new faults: the bar order's "Default" question in the settings' colours (D-78), the check boxes' finger area, the floating buttons down to the screen's edge or a visible bar's (D-125), the drawer's top a fifth smaller on large screens (D-116), the names clear of the letter bar (D-126), and during the round the drawer's rows never lower than an icon with its name (D-127) | The owner's request was given in the conversation. The session's plan, in Polish: `archive/plan-2026-12-03-round-34.md` | `15e9061d9` … `c71a99875`, then the documentation commits. One session planned and implemented | `../reports/implementation_report_2026-11-15.md`, section "Round 34" |
| 2026-12-03 | **Round 35:** the owner's task "the context menu of the grid's items and the notifications' preview": a menu at a long press on an icon, a shortcut, a widget or a folder, with an arrow on the item, on the grid's lines, a move handing over to the drag (D-128); Remove, Widgets with the app's row open at the top of the widget list (D-130), App info; the app's notifications in the menu and in a dialog, to open, swipe away or clear, only with the badges and the switch "Notifications in popup menu" (D-129). Point 7 (the folders' badges) left out: they work | The owner's request was given in the conversation. The session's plan, in Polish: `archive/plan-2026-12-03-round-35.md` | `024a98bde` … `d1261b23b`, then the documentation commits. One session planned and implemented | `../reports/implementation_report_2026-11-15.md`, section "Round 35" |
| 2026-12-09 | **Round 36:** a review of the owner's commits `ff34ff7` … `868a48b` and its fixes (icons drawn once, the bars' recycled badges, the badge offset on home icons and folders, the folder overlay after a stop); the app drawer: the home screen gone at once when it opens, back with the swipe close's progress, no PiP over the drawer and one start after its close; no creator setting on the stock layout (auto-hide hid the bar's apps); the 7862's LitePal crash at an early boot, the location listener's leak of `CanbusService`, the keyboard of a folder's name during a drag | The owner's request was given in the conversation. The session's plan, in Polish: `archive/plan-2026-12-09-round-36.md` | `ec21314` … `6b580d6` (16 code commits, CI runs 671 to 675, every batch green), then the documentation commit. One session planned and implemented | `../reports/implementation_report_2026-11-15.md`, section "Round 36" |
| 2026-12-10 | **Round 37:** the owner's A55 test of round 36 and three new faults: the picture-in-picture panes still blocked by a quick open and close of the drawer (a return from the settings left the rebuild flag on, and an opening that cut the drawer's close opened the gate), the notification badges clipped in the drawer's top row in both scrolling directions (drawn above everything in the drawer, with more room above the vertical list), and in the horizontal mode a swipe up or down also moving the pages | The owner's request was given in the conversation. The session's plan, in Polish: `archive/plan-2026-12-10-round-37.md` | `5912e2f` … `7a7d8ee` (5 code commits, CI runs 676 to 678, every batch green), then the documentation commit; the owner confirmed it on 2026-12-10. Then the folder's window at an app's start, `b3dc480` (run 679), without a plan. One session planned and implemented | `../reports/implementation_report_2026-11-15.md`, section "Round 37" |

Before 2026-10-27 the work was directed in conversation, without brief files. Those conversations are
covered by the reports CHAT_01 … CHAT_06.

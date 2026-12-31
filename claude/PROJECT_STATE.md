# Project state

**2026-12-22 · Owner restriction in force.** [Launcher startup is frozen](STARTUP_PROTECTION.md).
Read the protection rules before planning any task. Earlier proposals and pending measurements
are historical context. Leave startup, its indirect dependencies and Shizuku untouched.

**2026-12-22 · The owner's eight requests are in the code (D-174 to D-180), not yet on a device.** White text on the
buttons unless their colour is really light; the widget editors show the whole widget; taps in the status bar's place
reach what lies there on system devices with Android 10+; the status bar on and off fits the widgets and the panes as
the bars do; the own OpenWeather key in "Bars"; downloads in progress in the badge; Home from the app drawer
returns to the page it was opened from; a size slider for the popup menu. The start was left as it was (D-173); what
that costs and what to test is in KI-84.

**2026-12-22 · The owner's second list is in the code too (D-177 as amended, D-181 to D-185), not yet on a device.** The
OpenWeather key under "Large text"; sliders for the text size of the icons; "Label", "Icon position" and an optional scroll
bar in the drawer; a reminder of an update every 5th time the device is switched on, and Android's question for the
default launcher every 10th opening from another app. The start was left as it was. What to test is in KI-85.

**2026-12-22 · The owner's third list is in the code (D-184 as amended, D-186, D-187), not yet on a device.** The badges of
the vertical bar sized by the icon; arrows of 10 dp in "Icon position" with margins and touch zones; readable names under
the icon shapes by day; one title size in the settings; a back button there while the status bar is hidden. On the
start's path only a bar icon that already has a notification is bound differently. What to test is in KI-86.

**2026-12-23 · The page indicator (D-188) and the grey summaries of the panes' rows are in the code, not yet on a device.**
"Home screen layout": "Page indicator", off by default. The start was left as it was: with the switch off nothing is made,
with it on the window comes after the start. What to test is in KI-87.

**2026-12-23 · The owner's list of eleven points is in the code (D-189 to D-194), not yet on a device.** Back from the page
indicator's place; "App widgets" with one corner radius for every widget; Home in the settings goes back to the screen
they were opened from; "Infinite scroll" in the drawer; "Split margins" and a margin beside a fixed bar in the grids; a
page for the bar's music widget; "Label", the sample icon and the background dialogs. The start was left as it was. The
grids' margins are read where the pages are measured, in memory and with the same numbers at the defaults; the corners
come after the start and only where a radius was chosen. What to test is in KI-88.

**2026-12-23 · The owner's corrections to that list are in the code (D-195, D-196, and D-189 and D-192 as changed), not yet on
a device.** The bar's music widget has the home widget's editor, and its cover no margin in front of it; the corner radius
reaches corners an app painted itself, without system, root or Shizuku rights, which would not help; a switch for each bar
that replaces a grid margin; "Default" for the indicator's colour; the "+" in a shade of its tile (changed on 2026-12-25); the launcher's own icon
as the sample. The owner opened the start for the inside of the bar's music widget only: without a stored arrangement it is
built as before. What to test is in KI-88 too.

**2026-12-23 · The owner's third list of the day is in the code (D-197 to D-200), not yet on a device.** "Fit text" of the bar's
music widget follows the height and the text scrolls; a page for the bar's weather widget, with the OpenWeather key; "Large
text" is gone; "Icon position" on the grids' pages; a page "Folders" with a shape, an icon layout and a label. The owner
opened the start for the weather widget and the closed folder: with nothing chosen both are built as before. What to
test is in KI-88.

**2026-12-23 · "Gestures and input" is in the code (D-201, D-202), not yet on a device.** One page for thirteen gestures of the
home screen and for the Home button, each with an action, an app or a shortcut
([the accepted plan](prompts/active/plan-2026-12-23-gestures-and-input.md)). The former settings of the swipes and the double tap
still count until a gesture has a choice of its own; the new gestures start as "None". The owner opened the way back to the
home screen for the Home button's action, on the condition that it does not block the threads that start the app: without
an action that way asks for one value in memory more, and nothing of it runs while the pages load. What to test is in KI-88.

**2026-12-24 · The owner's list of four points is in the code (D-203 to D-205), not yet on a device.** "Restore defaults" on
"Home icons", "Drawer icons" and "Notification badges", and in the usual form on "App widgets"; the page of the home screen's
folders for those of the drawer, in place of "Miscellaneous"; a slider for the margins of the layout creator. The start was
left as it was: the chosen look of the drawer's folders comes after it, so for a moment they are the usual ones. What to test
is in KI-89.

**2026-12-25 · The owner's second list is in the code (D-206 to D-211), not yet on a device.** The drawer's icons and folders
are finished right after the start, or first of all when the drawer is pulled out; two badge colours for each of the four
places; the chosen colour at the end of the title of every colour preference; the "+", the folders' preview, the gaps in the
layout creator, a leak. An app an icon pack does not have can get an icon in Material You, or in
the user's own colours (D-210, off by default), and "Icon shape" leaves the gear of "Settings" whole. The start was left as it
was but for these icons, which the owner allowed there. What to test is in KI-90.

**2026-12-25 · The two features the owner chose are in the code (D-213, D-214), not yet on a device.** "Material You without an
icon pack" in "Home icons" and "Drawer icons"; "Back up settings and layout" and "Restore from a backup" in "Launcher
management", without sign-ins, keys and the user's place. The start was left as it was: the icons use what D-210 made, and a
restore ends the process like "Restart launcher". What to test is in KI-91.

**2026-12-25 · The owner's third list is in the code (D-215, D-216), not yet on a device.** The icons for apps missing from a pack
are in the colours of the chosen style; the icons that were made, and the finished pictures of the drawer, are kept on disk and
restored after a reboot; the shortcuts on "Shortcuts" of "Gestures and input" open as one movement. The owner's request opened
the start for reading the made icons, with those switches on; the rest of it is as it was. What to test is in KI-92.

**2026-12-25 · All icons are kept in the fast form (D-217), not yet on a device.** The start has the standard icons and the shaped
ones as finished pixels and decodes their PNGs only when they are not there; the owner's request opened the start for that and
nothing else. The first start after the installation fills the file, the second one shows the gain. What to test is in KI-93.

**2026-12-27 · The search field no longer moves the page when the keyboard opens (D-219), not yet on a device.** What to test, and
what Android 10 may still do, is in KI-94. `README.MD` lost its descriptions of the rounds and is edited only with the owner's
explicit consent (D-218). The release with `installer.zip`, `installer-debug.zip` and `uninstaller.zip` made by CI is a plan
([in Polish](prompts/active/plan-2026-12-27-release.md)); nothing of it is built.

**2026-12-28 · "Screen lock" of the FYT 7862 and the page indicator (D-220, D-221) are in the code, not yet on a device.** On the 7862 one
touch ends the black screen, and the settings say so; a lock without a sleep, which keeps GPS and Bluetooth on; the touch
that turns the screen on is no tap. The strip in the indicator's screen follows "Resizable horizontal bar", and "Size" shows on the
line. The owner opened the start for one condition of the accessibility question. What to test is in KI-95.

**2026-12-31 · The radio's station beside its track, and the reading of `com.syu.media` (D-222, D-223) are in the code, not yet on a
device.** "Station name next to the track" is off by default and opens the dialog of the order when tapped. Whether an FYT 7862 can say
more than the frequency depends on its tuner and on RDS being on in the radio app. What to test is in KI-96.

The last A55 reboot captures before the latest changes were standard debug, 23 workspace items
and five widgets. Both reported Git base `87c35ad7` with local edits. Times below are in ms.

| Milestone or interval | 08:13 | 08:15 |
|---|---:|---:|
| First Home frame from wallpaper handoff | 486 | 787 |
| Start page frame wait ended from handoff | 1955 | 3181 |
| Full workspace bind finished from handoff | 4096 | 4713 |
| Workspace data load | 1233 | 1955 |
| Time inside item callbacks | 332 | 179 |
| Gaps between item batches | 335 | 547 |
| App list activity query | 577 | 57 |
| Ready drawer list waiting for its callback | 130 | 45 |

Use uptime for the first three rows. The remaining rows are individual durations that can
overlap. The app lists had 194 and 195 entries. These are comparison runs, not pass thresholds.
New hidden-page measurement reuse, validated launcher query reuse, shaped bitmap persistence,
debug CPU counters and cold pane buffer checks still await the owner's device measurements.
Do not infer their effect from these earlier captures or from green JVM tests.

**2026-12-21 · A55 at 20:19 and 20:24.** The 02:37 standard debug install reached
the full workspace in 3774 and 6675 ms from handoff. Drawer waits were 2 and
843 ms. Both runs reused 37 shortcuts. At 20:24 the list was available 109 ms
before the second batch, and the startup watch sampled folder inflation.

Local changes check for drawer delivery before a batch as well as after it.
Closed folder previews defer panel creation until opening or editing. A long
press in either drawer can copy a folder to Home. Debug timing includes
`Home.folderPreview`, `Home.folderContent`, `Home.persistentBar`, batch durations,
cell measure/layout trace sections and a first icon draw after opening.
Baseline Profile comparisons remain for a non-debuggable build. Device timings
and gesture checks for these changes are pending.

**2026-12-21 · A55 at 00:16 and 00:18.** The first frame took 827 and
812 ms on uptime. Full home took 5794 and 7113 ms. The drawer list waited
1453 and 610 ms for delivery. See KI-79 for the measurements.

Local non-FYT cold starts check for a completed drawer list between shortcut
batches. Stats startup and panes awaiting their host can yield to shortcuts.
The loader logs shortcut costs and reuses eligible rendered icons for the
drawer. Timings for these changes still need a device run.

**2026-12-20 · A55 at 22:22 and 22:24.** Full home reached 7700 and 4034 ms
from handoff on uptime. Drawer delivery waited 16 and 119 ms, but preparing
icons took 1639 and 1568 ms even with 195 PNGs decoded before home. Grid setup
alone took 1638 ms at 22:22. See KI-79 for the comparison and next checks.

Local changes simplify the grid, queue model registrations before loading, and
register the capture clock on its worker. Large non-FYT cold loads can reuse
sort keys prepared before home and read icon offsets once. Bar updates can
yield to shortcut batches for up to 250 ms. Hosted panes apply pending size
requests when their display appears. Device measurements are pending.

**2026-12-20 · A55 at 20:51 and 20:53.** The drawer list reached the
activity 1071 and 672 ms before the full home. Shortcut gaps varied between
496 and 1133 ms. See KI-79 for the workspace contention and the later PiP
start at 20:51. Local changes move receiver registration off main, avoid
repeat bar setup, separate package locks, reuse verified screen order and
allow one earlier pane request during VD service startup. Device timings
for these changes are pending.

**2026-12-20 · A55 at 20:22.** A second boot of the same installation reached
first frame in 495 ms and full home in 4180 ms on uptime. Gaps between shortcut
batches fell from 647 to 57 ms. Drawer delivery still waited 1080 ms, including
585 ms after workspace binding. See KI-79 for both clocks and the 15:40 reference.

Local changes allow early drawer data delivery after the shortcuts. A hidden
grid waits until opened or its normal queue entry. The bars ignore partial
app counts during non-FYT startup and avoid repeating layouts. Clock registration
waits for the first frame on a fresh non-FYT launch. The next device traces
should check the new timings and early drawer opening.

**2026-12-20 · A55 at 20:09.** Full home and drawer delivery both reached
5205 ms from the logcat handoff, ahead of 5282 and 5874 ms at 15:40. Keep the
current code and the 15:40 reference. The icon pass took 545 ms. The interval
from shortcuts to the first widget still exceeded 15:40 by 446 ms. KI-79
separates the 526 ms in callbacks from 647 ms between batches and records the
difference between logcat and uptime. No further startup changes in this round.

**2026-12-20 · A55 at 19:33.** The first home frame arrived 185 ms earlier and
the drawer icon pass took 551 ms less than at 17:25. The full home took 1807 ms
longer from handoff. The list reached the activity 860 ms later. KI-79 includes
all 13 logs and distinguishes logcat milestones from model durations.

The workspace helper now starts the large non-FYT install query after reading the
shortcuts. The loader checks for package changes after a fresh drawer query.
The sort reuses collation keys. Disk icon hits supply metadata in one lookup and
the renderer skips the bundled transparent plate. Shortcut views initialize and
set their labels once. Binding no longer captures a diagnostic stack per icon.
An empty music notification before either button is bound skips a session query
on non-FYT devices. The next device run should compare the new item callback,
gap and package timings in KI-79.

**2026-12-20 · A55 at 17:25.** The model measured 2416 ms for binding, down
from 2983 ms. A later model start and slower data loading used up the gain. Only
35 icons had been preloaded at the drawer loop. KI-79 records the timing difference
between logcat and uptime and the two reboot traces.

Local changes defer the temporary workspace pages on fresh non-FYT user layouts,
warm the wallpaper service and prioritize workspace icons before processing the
drawer from both ends. The vertical bar can measure its capacity without waiting
for the preferences file. New uptime markers allow comparisons across wall clock
changes. The 19:33 run confirmed the deferred screen path and the uptime markers.

**2026-12-20 · App drawer.** Vertical tab swipes now keep the preview grid and
its icons when the gesture ends. The horizontal pager keeps both sides of a tab boundary
opaque during the swipe. Check rapid reversals, tabs with folders and scrolling after
a swipe on hardware. The test application waits for the workspace reader to finish
before looking up and closing the provider at teardown.

**2026-12-20 · A55 at 15:40.** Data loading fell from 2326 to 1637 ms and the drawer icon
pass from 3123 to 1046 ms. From wallpaper handoff the start page was bound at 3.20 s,
the full home at 5.28 s and the app list at 5.87 s. Binding itself took 392 ms longer
and more frames were skipped. KI-79 has the comparison and measurement notes.

Local changes after that run use the initial frame wait for the large non-FYT install
query, read the boot id during warm-up, let the log worker prepare its own looper and
skip FYT camera package changes on phones. A measured vertical bar can use the current
capacity for its first list. A new reboot log and hardware verification are still pending.

**2026-12-20 · A55 at 14:54.** From wallpaper handoff the first frame arrived at 0.73 s,
the start page was bound at 3.68 s and all pages at 5.50 s. At 13:52 these took 1.11,
4.90 and 8.11 s. Workspace binding fell from 5598 to 2591 ms. The workspace data load
and the drawer icon pass both took longer. KI-79 records the individual measurements.

Local changes after that run overlap install checks for the workspace on non-FYT starts,
reuse the drawer package query for missing first install times and keep decoding cached
icons in the background through the title sort. On-demand PNG decodes have their own
count and timing. The effect on a device still needs a reboot log. The FYT service check
on a head unit remains open.

**2026-12-20 · A55 at 13:52.** The owner reports a visually quicker start. The model measured
5598 ms for the full bind (5059 ms at 13:03). The interval from the first bindItems to the end
fell to 2319 ms. Setup before it took longer. See KI-79 for the timings and the order of callbacks.

The next local changes prepare boot preferences and the loader and widget threads after unlock,
build screen containers in one main-loop turn, keep bar content at its final height through
navigation inset changes and measure the weather tile directly when its size is known.
The status bar still waits for the full bind. Shizuku is unchanged.

Only devices classified as FYT use `com.syu.ms`, including `UNKNOWN_FYT`. The app keeps both
toolkit clients and the hardware observers on these units. The phone path skips the MCU, hardware
CAN subscriptions and the checks for apps restored by FYT firmware. Robolectric tests cover a
phone with the same package installed, a simulated 7862 service disconnect and reconnect and car
module startup on an unknown FYT chipset. Device timings and a real head unit check are pending.

**2026-12-20 · A55 at 13:03.** The 12:56 installation confirms the new icon preload and package
queries. From wallpaper handoff the start page finished binding in 3.15 s and all pages in 7.40 s.
The app list reached the main thread at 7.64 s. See KI-79 for the comparison with 05:08 and 05:10.

The next local changes combine picker queries, let the app grid appear before picker data arrives,
defer closed folder measurements and skip saving unchanged folder positions. The music bar has
simpler button containers. The FYT toolkit no longer starts an unused thread. These changes still
need device timings. Shizuku and status bar colour timing are unchanged.

**2026-12-20 · A55 at 05:08 and 05:10.** Both logs confirm the 05:03 installation and the new
startup markers. From wallpaper handoff to the end of workspace binding took 8.61 and 7.95 s,
down from 9.91 s at 03:58. The drawer finished later in both runs. See KI-79 for all timings.

The working tree now prepares cached icons after unlock, groups package queries, reuses cached
icons for the bars, and skips repeated CAN location checks on non-FYT devices. The debug leak
watcher starts later at boot to leave time for the widget refresh. These changes still need
device timings. Shizuku and the release of status bar colours after binding are unchanged.

**2026-12-20 · A55 at 03:58 and 03:59.** Both logs still name the 03:22:09 installation of
`7704410e`. See KI-79 for the comparison with 03:26. The new startup timings remain unverified.

Twice after Home from the main settings screen, a full reload removed the horizontal bar window
and added a replacement 363 and 342 ms later. The local change skips this request for unchanged
visits, including log capture. On the device look for `Home settings unchanged, keeping the pages
and bar windows` and check that actual edits still refresh the home.

**2026-12-20 · A55 at 03:26, before the local startup changes.** The owner reports the black screen
is gone and the other changes work. The log from `7704410e` shows 4212 ms to load the workspace and
4247 ms to bind it. The first page was laid out 4547 ms after the first home frame (KI-79).

The working tree reuses package lookups, prioritizes the selected start page and moves pending icon
fits off the UI thread. Shizuku and the timing of the status bar colours stay unchanged. Device timings
for these optimizations are still open. Compare `workspace loaded`, `start screen … bound in`,
`bind finished` and the main-thread samples on the next reboot.

**2026-12-20 · D-170 to D-172 on testBranch** follow the A55 reboots at 01:41, 01:45 and 01:46,
all from `b992c911` (`standardDebug`, CI run 712).

- **After the SIM PIN** the owner saw a black flash on the first and third starts. Android reset the
  lock screen while dismissing it in all three. The debug wallpaper home now checks for an unlocked,
  drawn window twice at least 100 ms apart (`3199f2e`, D-170, KI-81).
- **Startup** took 12.95–13.51 s from process creation to the first home frame, including time locked.
  The workspace took 2.86–5.35 s and the app list took 3.01–3.84 s after its idle wait. The Shizuku
  host connected in 1.93–4.05 s. See KI-78 and KI-79 for the three runs and a later frame stall.
- **StrictMode** caught two local preference reads at 01:46:37.263. The model now reads `first_use`
  on its worker (`a5f9aeaf7`). The other reports came over Binder (KI-31).
- **Folders** now let the same vertical swipe beside a home folder reach the drawer or status bar,
  including over PiP. The three-dot popup passes outside touches through in both folders
  (`d60457be3`, `ecefb7e71`, D-171, KI-80).
- **Status bar** colours were stable at startup. The owner wants to keep the release after widget binding.
  To address flicker when closing the drawer with auto-hide off, the mirror leaves the fixed theme
  fill visible from its first frame (`7d5aa3100`, D-172, KI-82).

All 2588 local tests passed with no skips. Both standard variants compiled without assembling an APK.
`833c9189f` fixes the widget worker source check on Windows checkouts with CRLF.
[CI run 713](https://github.com/vasyl91/FYT-Launcher-Mod/actions/runs/50569400414) builds this batch.

The owner subsequently confirmed this batch at 03:26 (above).

**2026-12-19, late night · D-166 to D-169 on testBranch (`fccd6fea` … `b992c911`)** follow the owner's A55 logs of
21:18 and 21:20 (reboots, "auto-hide" of the status bar off and on) and 21:24 (the drawer's swipe), all from CI's build of
`9d99aeec`.

- **Confirmed by the owner:** the item menu and the widget's frame (D-163). The build line in every log's header stays
  for good (D-166); a build from Android Studio names its commit too, where Gradle finds `git`.
- **The black flash after the SIM's PIN (KI-81, D-169):** the wallpaper-only home drew and handed off, then ended with
  `finish()`, and the system took its window away at once, 1.5-1.8 s before the next home's first frame. Now, when the
  user's home is this launcher, it starts the next home in its place, and the system keeps it until the new one draws.
- **An open folder is the frame (D-168, the owner):** on the home screen and in the drawer, with or without an item
  menu: a single tap beside it closes it and does nothing else; swipes and a long press go on at once; with a menu, a
  tap inside the folder closes only the menu. The 300 ms guard after a folder's touch is gone.
- **The status bar (KI-82, D-167, the owner):** its colour and its icons' tint come once, when the home is bound (at
  the latest 15 s); the fill is raised over a new window make before break, so the drawer's swipe no longer leaves it
  out for 80 ms; the hidden bar's surface waits for the launcher's window.
- **The start (KI-79):** the workspace 5.7 / 4.4 s (`info` 4.0 / 2.8 s), the app list 3.7 s. Not changed in this
  round. **StrictMode:** only reports "via Binder call" from system_server (KI-31).

Not tried on a device (KI-80 to KI-82). The local suite at `b992c911`: 2572 of 2573 tests passed; the one left
was KI-76's `SettingsStatusBarViewTest`, which passed alone (10 of 10). The standard flavor compiled in release.

**2026-12-19, night · D-163 to D-165 on testBranch (`72093718` … `9d99aeec`)** follow the owner's A55 reboot logs of
17:23 and 19:37 and the owner's requests of the evening.

- **Both logs came from the 15:53 install** (CI's build of `b049b2c4`): the same install folder under /data/app in all
  three, and a hand-off line "(not shown)" that `7f4c2ebf` no longer writes. D-160 to D-162 were not on the phone. Every
  log's header now names the build's commit, install time and folder (`BuildIdentity`).
- **The touch beside the menu or the frame (D-163, the owner):** only a single tap beside the item menu or a widget's
  frame closes them and does nothing else; swipes, the drawer's gesture and a long press go on at once. With the menu
  open, a tap inside the frame closes only the menu and a long press on the widget picks it up (`OutsideTap`).
- **The black screen (KI-81):** the lock screen stayed 7.6 / 7.1 s after the unlock. The wallpaper-only home now waits
  for the lock screen's end (`ACTION_USER_PRESENT`) plus 3 s, at most 30 s (D-164).
- **The start (KI-79):** the main thread's stalls of 1.5-2.4 s were the shape fit of every icon at its first draw
  (now made on IconThemes' worker for bitmap pictures), the widget list after a providers change (2.4 s in a binder
  call, now on the loader's thread) and JaCoCo's probes in the debug APK (removed, D-165). The app list's `icons` step
  (4-6.8 s from a warm cache) and the clock's and Xiaomi's widgets (they wait for their apps' start) are not changed.

Not tried on a device (KI-79 to KI-81). The local suite passed whole at `9d99aeec` (2561 tests), and the standard
flavor compiled in release.

**2026-12-19, evening · D-160 to D-162 on testBranch (`25fd5ec1`, `494f7865`, `7f4c2ebf`)** follow the owner's A55
reboot log of 15:53, from CI's build of `b049b2c4`.

- **Confirmed by the owner:** the bars' menus (D-156), a folder's Edit (D-157) and "Default" in Edit shortcut (D-155).
- **The resize frame (D-160, replaces D-158):** D-158 put it away at every touch, one inside it too, so a widget could
  not be dragged. Now a touch inside keeps it, and the first touch outside puts it away and goes on at once (pages,
  drawer, icons, both bars).
- **The black screen came back for 2.5 s (KI-81):** the lock screen left 1.5 s after the unlock, just as D-150's
  deadline ended the wallpaper-only home, 4 ms before its window saw it was shown. The home now waits for the lock
  screen to leave and for its frame (D-162); with a lingering lock screen the wallpaper shows while the next home starts.
- **The slow start (KI-79):** the SIM was not ready at onCreate, so the saved mcc/mnc differed, and the launcher took it
  for a new language and emptied the icon cache: the app list took 18.4 s, its icons 11.3 s. Only a language change
  empties it now (D-161).
- **Shizuku (KI-78):** 10.8 s with `debuggable(false)`, within the old range. **StrictMode:** the KI-31 report only.

Not tried on a device (KI-79 to KI-81). The local suite passed whole at `7f4c2ebf` (2537 tests), and the standard flavor compiled in debug and
release.

**2026-12-19, later · D-155 to D-159 on testBranch (`7609ab98` … `b049b2c4`)** follow the owner's A55 reboot log of
01:59, from CI's build of `34e6d661`, and the owner's requests of the same day.

- **The widgets (KI-75): work,** the owner confirmed, so D-154 is verified and KI-75 is closed. The boot refresh asked 5
  of 5; the apps sent their content 10.5-11 s after the bind, all at 02:00:12 (their own start).
- **The icons (KI-77): the owner's choice.** Camera and Drive had "Original app icon" saved in Edit shortcut; KI-77 is
  closed. "Default" (bottom-left in Edit shortcut) takes such a choice back after a dialog (D-155).
- **Three faults fixed:** the bars' menus take the home's "Popup menu" actions and a touch outside them only closes them
  (D-156); a folder's "Edit" leaves its settings the only ones that can be changed, under a scrim, with no scrolling
  (D-157); a widget's resize frame goes with the drawer, a page move, a bar's touch and a pause (D-158).
- **The start (D-159, the owner: measure first):**
  - The Shizuku VD host connected 10-18 s after its bind in all seven A55 logs, and the PiP panes wait for it. It is now
    bound without the debugger's options; the log says how long it takes (KI-78).
  - The loader took up to 7.2 s for the workspace and about 14 s for the app list after the unlock. Its steps, the app
    list's steps and the icon cache's misses are now logged in every build (KI-79).
  - A cut full log ends with the launcher's own lines.
- **StrictMode:** the one framework report again (KI-31), none from the launcher's code.

Not tried on a device (KI-78 to KI-80). The local suite passed whole at `b049b2c4` (2521 tests), and the standard
flavor compiled in debug and release.

**2026-12-19 · D-154 and the icon pack's log on testBranch (`4889d09c`, `34e6d661`)** follow the owner's A55 reboot
logs of 01:12 and 01:14, from CI's build of `dd44374e`.

- **The black screen (KI-74): gone,** the owner confirmed, so D-150 and D-152 are verified and KI-74 is closed. The
  wallpaper stays until the home's first frame. Two 1.7 s stalls are left before that frame, while the home inflates its
  views (`Launcher.initVariable`, `getQsbBar`) [V]; not changed.
- **The widgets (KI-75):** the cause found and fixed in code (D-154). A start before the first unlock (debug builds)
  gave the widget host the id 1090; every other start used 0, the host that owns the widgets. The system sends a
  widget's updates only to that host, so after a boot none arrived ("asked the apps of 0 of 0 widgets"). The id is now
  0 in every start.
- **The icon pack (KI-77):** Camera and Google Drive keep their own icons under Arcticons. Why is [U]: the pack's
  public appfilter maps both. A pack that gives no icon now logs why, once per app (`Icons:` lines).
- **StrictMode:** one report in each log, from system_server's `LockSettingsStorage` at the launcher's first pause
  after the boot (KI-31): framework code, left.

Not tried on a device. The local suite passed whole at `34e6d661` (2492 tests), and the standard flavor compiled in
debug and release.

**2026-12-18, late · D-152 and D-153 on testBranch (`3c38ccdb` … `dd44374e`)** follow the owner's A55 log of
23:38, from CI's build.

- **The black screen (KI-74):**
  - The 13.7 s stall after the first unlock was in Android's install of the providers, and ended at LeakCanary's install
    (debug builds only).
  - LeakCanary now installs from the full start, later. Its shortcut is off, and its file provider reads nothing at its
    install.
  - The providers whose install reads nothing are made before the unlock.
- **The widgets (KI-75):** still stale, but that log ended before D-151's refresh. The widget host now also listens
  again at every return to the home screen, and logs what the system had kept back.

None of it was tried on a device. The local suite passed whole at `3c38ccdb`, `b3bcae6a` and `dd44374e`. At
`5175922e` only KI-76's flaky test failed, and that class passed when run alone.

**2026-12-18 · D-150 and D-151 on testBranch (`d6f6b29d` … `92b7abe2`)** follow the A55's reboot log of the same
day. `StartupWatch` logs where the main thread stalls from the process start; after the first unlock it stood still
for about 14 s while the system installed the providers, and that stall is not fixed yet (KI-74, P-20). The
wallpaper-only home now ends once it has drawn again and before StrictMode is on, which removes a second of black and
the seven StrictMode reports of that log. After a boot the widget host listens again and every widget's app is asked
to draw its widget again (KI-75). None of it was tried on a device; the local suite's only failures are KI-76's, which
`4aa3ff5f` has too.

**2026-12-16 · D-149 on testBranch** adjusts the status bar to each activity and lets a
downward swipe take over an opening drawer. The theme blend excludes panels. Automatic
contrast on transparent bars includes readable hosted surfaces. Both activities release the
detached strip reported by LeakCanary. Local Robolectric coverage includes StrictMode checks
during the UI tests. Device verification remains with the owner in KI-73.

**2026-12-15 · D-148 on testBranch** follows the A55 reports on D-147. Only the workspace
moves PiP panels. The drawer fades and rounds its leading edge during a slide. A temporary
bar follows gesture reversals and hides on navigation. Two lists control the background
and icon colors in System bars. Visual acceptance on the A55 and 7862 remains open.

**2026-12-15 · D-147 on testBranch** supersedes the drawer and status bar details in the
D-146 snapshot below. The drawer uses a reversible slide, a fixed wallpaper crop and a
frame-based handoff above ordinary PiP panes. Slow drags must pass halfway in either direction.
The hidden status bar owns a full-width edge one bar high. The owner confirmed normal hiding
on return from another app. Device acceptance remains open in KI-73.

## Earlier snapshots

**Snapshot: 2026-12-15, late night, `testBranch` after `119853e`, 9 code commits `36be3ba` … `119853e` (CI runs 700, 701
and 702), after the owner's A55 test of `7a5215f` (none of it worked; a swipe from the top edge took the
launcher down; the drawer's opening turned the home screen off at once): the drawer opened or closed by a swipe or
the finger slides over the home screen and the PiP panes in an overlay window, darkening them to 40 %; the home
screen and the panes go only at the opening's end, with the finger only at the lift, and a close brings them back
at its start, under the drawer (D-146; a pinned PiP on the 7862 as before). The system's own bar during a drag no
longer takes the launcher down; at the lift a finger still moving decides by its direction, and the drawer's ways
are judged on the screen. The bar's state after a return is logged; its cause is not known. None of it was tried
on a device (KI-73). Before it, the same night, `testBranch` after `7a5215f`, 5 code commits `a5c889d` … `7a5215f`
(CI runs 697, 698 and 699), after the owner's A55 test of `3233066` (the time and the creator's rectangles work; the
surface did nothing over a PiP pane; the bar stayed on the return from an app): the surface under the shown bar has small windows above the
PiP panes, as the Auto-hide handle has (a note in D-144); the bar the user hides goes at once on the return from another
app; from Android 11 the status bar follows the finger both ways in one touch, and on every device the app drawer does,
opening and closing, a finger brought back restoring it (D-145). None of it was tried on a device (KI-72). Before it,
the same evening, `testBranch` after `3233066`, 5 code commits `ef56509` … `3233066` (CI runs 695 and
696), after the owner's test of `6a8d335` on the A55 and the 7862 (the surface, the time, the top of the page and the
creator's rectangles failed on both): the shown bar keeps the user's time through a resume and a pinned PiP; on FYT units
the status bar swipe strip rests while the bar is hidden (it lay over the top of the page); the home screen counts the
horizontal bar on the creator's box; the item menu's text 30 % larger on a 2000x1200 screen (D-141 changed); "Double
tap to wake" is rightly unsupported on both devices, now with a log that says why (D-143 checked). The surface on the
A55 and its blocked top are not explained yet; a log line says whether the launcher sees the edge swipe at all (KI-71).
None of it was tried on a device. Before it, the same day, later, `testBranch` after `6a8d335` (CI run 694): the A55's test of `82dbc99` found nothing under
the shown bar reacting; the bar was never the window's own on Android 11+, as the window keeps a fake control of a
transient bar, and it is now taken at the swipe from the top edge (KI-71, D-144, D-140). Not tried on a device. Before
it, the same day, `testBranch` after `82dbc99`, 2 code commits `faea67f`, `82dbc99` (CI run 693), after the owner's
A55 test of `7bc4305` (the swipes down work; three faults): with "Show notification bar" off the settings' pages and
the screen creator keep no room at the top for a camera cutout either, an open page follows the room the action bar
keeps, and the surface under the shown bar is measured from the bar's real height (KI-71, a note in D-144). None of it
was tried on a device. Before it, 2026-12-14, late night, `testBranch` after `7bc4305`, 6 code commits `3f26aea` …
`7bc4305` (CI runs 691 and 692), after the owner's test of `6dd6598`: with "Show notification bar" off the first swipe down shows the bar only and
the second the notifications; the bar goes after the user's 3 to 15 s; a surface under it hides it with a swipe up and
opens the notifications with a swipe down (on FYT units also a swipe up over the bar itself); the settings hide the bar
too and take the whole height; "System bars" in two categories; the layout pages' rows greyed whole; "Lock screen"
chosen without a jump (D-144, D-142 changed). None of it was tried on a device (KI-71). Before it, the same night,
`testBranch` after `6dd6598`, 4 code commits `9b451d7` … `6dd6598`: on FYT units
the item menu's text no larger than a settings title (D-141 changed); "Lock screen" as the double tap's action only
after "Allow screen lock" and its warning (D-142); "Double tap to wake", AOSP's `double_tap_to_wake` written through the
launcher's own permission, root or Shizuku, on by default on FYT units only (D-143, the owner's exception to D-29). None
of it was tried on a device (KI-70). Before it, the same night, `testBranch` after `c58f592`: on FYT units the new screens of the settings
("Icon appearance", "Popup menu", the grids, "System bars", the screen lock, "Launcher management"), "Edit shortcut"
and the item menu are the size of the other settings again, at the unit's own density (D-141); not tried on a device
(KI-70). Before it, the same night, `testBranch` after the owner's last requests of the day, 4 code commits `02383fa` …
`951817b` (CI run 688): "Transparent status bar" also for the bar a swipe brings with the bar hidden, and that swipe no
longer opens the app it starts on (D-140 changed); the vertical bar's corner smooth from the last page to the first with
"Infinite scroll"; each app once in "Gallery app". None of it was tried on a device (KI-70). Before it, the same
evening, `testBranch` after the owner's further requests of the same day, 5 code commits
`d3f1304` … `071ae68` (CI run 687), built in the same session without a brief: the shortcut editor's names and pictures
off with "Stock layout", and no "Edit shortcut" in the item menu then (D-137 widened); the icon shape also on the
editor's pictures; "Reshape legacy icons", on by default, with a free-standing logo on a colour that matches it
(D-139); "Show notification bar" off gives a full-screen home whose first swipe down brings the bar and the second the
notifications, and "Transparent status bar" / "Transparent navigation bar" work (D-140). None of it was tried on a
device (KI-70). Before it, the same day, later, `testBranch` after the owner's requests of the same day, 11 code commits `c8ec0bf` …
`c351c6f` (CI run 686), built in one session without a brief: "Restart launcher" asks first and ends the process, so
the PiP panes come back (D-138); a red framed "Not set as default" row above "Layout" while another app is home; the
grid preview with the drawer's apps; an icon shape reshapes the icon instead of cutting it out (`IconShapeFit`), with
"Apply for horizontal/vertical bar"; the shortcut editor's rows in line, Done as a button in the global theme colour,
Save changing only that shortcut, and the editor for the drawer's apps; the stats window across the seam of
"Infinite scroll"; "Stock layout" with the basic look only (D-137). None of it was tried on a device (KI-69).
Before it, the same day, `testBranch` after the owner's commit `dad0684` (editors in the settings for the grid,
the icons' themes and shapes, the item menu's actions, the system bars and the screen lock; the shortcut editor; the
APK export; endless pages; the update's install progress) and four fixes `6ff7ea4` … `28e58a7` (CI run 685): the
A55's crash at Save in the shortcut editor, StrictMode in the shortcut editor and the updater, and CI red since
`dad0684` (the settings' grid preview ended the test JVM). None of it was tried on a device (KI-68). Before it,
2026-12-10, `testBranch` after round 37 and its folder fix `b3dc480` (CI run 679): the owner confirmed
round 37 the same day ("all the changes work", KI-66 closed) and reported an app opened from a folder opening under
the folder; the folder's overlay window now goes at once when an app starts (KI-67, not tried on a device).
Round 37 (planned and implemented in one session from the plan
`prompts/archive/plan-2026-12-10-round-37.md`; 5 code commits `5912e2f` … `7a7d8ee` in three batches, CI runs 676 to 678, every batch green).
After the owner's A55 log of round 36 (KI-66: a quick open and close of the drawer still kept the panes away, after a
return from the settings for good) and two new faults: the PiP panes start after every close of the drawer, also while
the pages are rebuilt, and a close cut by an opening keeps the gate shut (D-134 changed); the drawer's badges are drawn
above everything in it, with room above the vertical list's first row (D-135); the horizontal pages move only with a
sideways swipe (D-136). None of it was tried on a device (KI-66). Before it, round 36 (planned and implemented in one
session from the plan
`prompts/archive/plan-2026-12-09-round-36.md`; 16 code commits `ec21314` … `6b580d6` in four batches, CI runs 671 to
675, every batch green; run 673 red, fixed by `b46d0fc`). The owner's task of 2026-12-09: a review of the owner's own commits `ff34ff7` …
`868a48b` (folder previews of notifications, follow grids, badge offset, item menus in the drawer and folders, the folder
overlay, drawer gestures and the bars' badge switches), which fixed icons drawn two or three times a frame, the bars'
recycled badges, the offset cut on home icons and folders and the folder overlay back after a stop; the drawer: the home
screen gone at once when it opens (D-132), back with the swipe close's progress (D-133), no PiP pane while any of the
drawer is seen and one start once it is gone (D-134); no setting of the creator on the stock screen, through one gate
(`HomePrefs`, D-131; auto-hide had hidden the stock bar's apps); the 7862's LitePal crash at an early boot, the location
listener's leak of `CanbusService` and the keyboard of a folder's name during a drag. None of it was tried on a device
(KI-65). Before it, round 35 (planned and implemented in one session from the plan
`prompts/archive/plan-2026-12-03-round-35.md`; 8 code commits `024a98bde` … `d1261b23b` in three batches, CI runs 661 to 664, every batch green).
A new feature from the owner's task: a long press on an icon, a shortcut, a widget or a folder of the home screen opens
a menu with an arrow on the item, lined up with the grid, a move hands over to the drag (D-128); Remove, Widgets (the
app's row open at the top of the widget list, D-130) and App info; the app's newest notifications in the menu and all
of them in a dialog, to open, swipe away or clear, only with the badges and the new switch "Notifications in popup
menu" (D-129). None of it was tried on a device; four points are assumed (KI-64). Before it, round 34 (planned and
implemented in one session from the plan `prompts/archive/plan-2026-12-03-round-34.md`; 6 code commits `15e9061d9` …
`c71a99875` in three batches, CI runs 658 to 660, every batch green). After the owner's test of round 33 on the A55 and the 7862 (all of it works; KI-62 closed) and five new faults: the bar
order's "Default" question in the settings' colours, with a test that guards the rule (D-78); a finger-sized area round
the order screen's check boxes; the floating buttons down to the screen's edge, or to a visible navigation bar's
(D-125); the drawer's top four fifths of the A55's share on large car screens (D-116); the drawer's names clear of the
letter bar (D-126); the drawer's rows never lower than an icon with its name (D-127, a sixth fault the owner sent
during the round). None of it was tried on a device; two inputs are assumed (KI-63). Before it, round 33 (planned and
implemented in one session from the plan `prompts/archive/plan-2026-12-03-round-33.md`; 12 code commits `cbc225680` … `0bd558a31` in three batches, CI runs 655
to 657, every batch green). After the owner's A55 test of round 32 (all works but four points; the leak and the slowness
after hours under a longer watch, KI-61): the vertical bar fades out with the drawer (D-109); the widget list without
animation (D-123); the drawer opens on the first tab, a switch for the main one (D-120); one collapsed bar and one arrow
with auto-hide and the vertical bar; the date hidden with the auto-hide bar in portrait; the auto-hide bar and its
handle above every window of the launcher (D-119); the order screen's summary without hidden elements and larger check
boxes; the Tabs rows' sizes; the liked heart's outline in the buttons' colour (D-121); "Fit the apps to their icons"
packed to the icons (D-122); the music and Fit rows only for what the bar shows (D-124). The owner confirmed it on the
A55 and the 7862, 2026-12-03. Before it, round 32 (2026-12-02, planned and implemented in one session from the plan
`prompts/archive/plan-2026-12-02-round-32.md`; 22 code commits `bc0ee3588` … `7d911a1a9` in five batches, CI runs 649
to 654, the last of each batch green; run 650 red, fixed by the commit after it). After the owner's A55 test of round 31 (all works but three
points) and the owner's commits on the bar's order and widths (D-113): the bar's widths fill it in both orientations;
the widget list opens an app in place, keeps its previews and a steady handle; the vertical bar gone as the drawer is
in, less work before the drawer opens, the Apps tab movable (D-114), the drawer's top in one unit (D-116); recents
keeps the page (D-115); one arrow for the hidden bar; one picture in a drag; hidden bar windows let the keyboard's
touches through; the bar's cover off the screen's edge (D-117) and the slider's unplayed part greyer (D-118); the week
day without piling listeners and as large as its line; badges drawn whole (D-110); LeakCanary's accessibility wrapper;
a health line every 30 minutes. The A55 confirmed it, 2026-12-03, but for the four points round 33 took up (KI-61). Round 31
(2026-11-28) and the commits after it are in the table below. Before them, round 30 (2026-11-27, evening; planned
and implemented in one session from the plan `prompts/archive/plan-2026-11-27-round-30.md`; 14 code commits `ebe752b53` … `e42cbbd54` in five batches, CI runs 633 to
637). After the owner's test of round 29: the crash of the widget list's previews (each request carries its size); the
category titles in their colour; "Hide the app drawer button" in the bar's window too (`BarWindowWidths`) and styled as
the bar's switches; "Display horizontal bar" off leaves no list and no corner for the vertical bar; a freely placed
widget drawn exactly in its frame, with a resize frame that stays on it (D-105); the list of widgets as the widgets
themselves with the brief's texts, centred (D-104); a gap above the drawer's apps; the letter bar as thick on every
screen; the horizontal drawer's tabs as one row of pages (D-103); the dialogs one size and their text as the settings'
(D-101, D-102); the root check off the main thread. The keyboard anchor (KI-56) and the restart (KI-54) work. None of
round 30 was tried on a device (KI-59).
Before it, round 29 (2026-11-27, `testBranch` after round 29 (planned and implemented in one session from the plan
`prompts/archive/plan-2026-11-27-round-29.md`; 27 code commits `e13ee4080` … `77f440135` in nine batches, CI runs 624 to
632, CI in batches since this round, D-93). Built: a faster CI; the start at the unlock without a relaunch (D-99, KI-54);
the liked heart's red, the theme colour of the PiP and widget rows' buttons, dimmed rows, swipes only from a clear move
and the drawer at once; folders that follow the home screen; freeform and overlapping widgets that land where they are
let go, with the frame round the widget (D-96); the drawer's drag from the vertical list, smooth letters, even spacing,
a new tab's apps at once, the keep rule (D-94) and the tab creator's sizes and dialogs; the badges' slider (D-95); the
fuel estimate's switch (D-97); the 7862's keyboard of a PiP above the bars (D-100, [A], KI-56); the settings' text size
(D-98); round 28's left-out E1 horizontal, E2, E3 and G1 (KI-52 closed, D-87, D-89); wallpapers decoded at the screen's
size, widget previews in a byte-counted cache, the touch path's settings kept, the drawer's hidden pages left empty. None
of it was tried on a device (KI-55, KI-57). The owner's A55 results of 2026-11-27 for rounds 27 and 28: KI-50, KI-22,
KI-28, KI-37 and P-11 closed; the rest in KI-51. R8 keeps every CAN bus callback, measured (KI-58).
Round 28 (2026-11-26, the brief `prompts/archive/sonnet-prompt-2026-11-25-round-28.md`; 39
code commits, CI runs 582 to 620). Built: the crash and start fixes (A1–A8), the slider's look and touch (B1, B2), one
accent colour and "Stock layout" turning off the whole creator (C1–C3, D-85, D-86), the home screen's colour of names,
swipes, double tap, folders, free and overlapping widgets (D1–D7, D-91, D-92), the app drawer (vertical, letters,
search, grid, tabs and their creator, F1–F6, D-88), the notification badges (H1, H2, D-90), BOOT_COMPLETED at a wake
(I1) and the new welcome texts (I2), and "Display vertical bar". Not built then, built in round 29: the horizontal bar's
switch, hiding the drawer button and the music widget with the sharing rule (D-87), and the widget list (D-89). The
owner's A55 results are in KI-51; the CI of the last code commit,
`0751ebbb6`, is green (run 620; the four red runs, 591, 597, 609 and 610, were fixed by the commits after them). Before
it, on 2026-11-25 the 7862's log of round 25 closed KI-46 (no StrictMode report, no leaked `ActivityView` surface); the
owner confirmed the panes, the order of the bar's elements (D-77) and the dark dialogs (D-78) on the 7862, and the A55
runs the launcher as before on Android 17. com.syu.music cannot be moved to a position from another app (KI-50, D-81).
Round 27: the home music widget's position slider on every unit, moving the track where the player's session allows
it, showing the position where it does not, empty without one (D-81, KI-50); "Start on wake", a list of its own
under "Start on boot", which stays for the cold start (D-83, KI-50); the canbus script's zips accepted and described
(KI-49). The A55 confirms round 26 (KI-47 closed). Round 26: the settings' dialogs, their work in progress and the colour picker after a turn of a phone's screen, the
background selector sized for its orientation (D-82, KI-47); "App icons" with or without "Resizable" (D-71); the apps
list fitted to its icons or hidden under the widget bar, its room 10/10/80 to the date, the weather and the music
(D-80); on the 7870 the covers of BT and files, in a pause and on a rebuilt widget, and a position slider (D-81,
KI-48); the pinned PiP cannot follow the pages (FYT's framework pins its rectangle, D-34, KI-15); the canbus script's
`--launcher .` needs the decompiled folders that are now zips (KI-49). Round 25: two older StrictMode reports fixed (KI-46), the order of the horizontal bar's elements chosen in "Bars",
per orientation (D-77), the settings' dialogs in the settings' dark colours (D-78), three sections in "Bars" and no
blank summaries above dividers (D-79). The owner's log of 2026-11-20 18:21 confirms round 24 (KI-45 closed; the
status bar swipe works). Round 23 (the home screen's check without timers, the GPS only while needed) was confirmed
the same day. `KNOWN_ISSUES.md` is one current list since 2026-11-18.** This file is the authoritative entry point for a new
session. Update it at the end of every round (see `CLAUDE.md`).

Status tags: [V] verified in code, git or CI · [H] historical, from the owner, a brief or a chat report ·
[P] planned · [A] assumed · [U] unknown.

## Purpose

A reverse-engineered, heavily extended version of the stock FYT launcher (`com.android.launcher66`) for
Android car head units [V]. The original target was FYT 7862/8581 units on Android 10, where the launcher
runs as a system app. Since 2026-10 it also runs on the FYT 7870 (Android 13) and on ordinary phones
(Android 8–16), where it gets its privileges from root (the FYT VDHost Magisk module) or from Shizuku [V].
It is distributed through GitHub releases and the XDA thread linked in `README.MD` [V].

What the owner wants from it, as the briefs and chat reports show [H]:

- It behaves like the stock launcher where the user expects that (the last app comes back, the system's
  navigation app is respected) and adds what the stock one lacks (panes, a layout creator, bars, widgets,
  fuel statistics).
- It never undoes what the user did, and it treats every app alike.
- Nothing changes on the owner's 7862 unless a task is about it.

## Where it stands

| | |
|---|---|
| Last release | **v1.2.1**, 2026-10-06 [V]. `versionName` in `app/build.gradle.kts` is still 1.2.1 [V]. |
| Unreleased work | At `ee8e4f91`: 536 commits since `v1.2.1`, and `testBranch` 141 commits ahead of `main` (last merge: PR #33, 2026-11-01) [V]. Round 13 added 26 more, round 14 31 (29 of code). |
| Next version | 1.2.2. README, the updater and `release-assets.yml` already describe `system_release_1.2.2.apk` [V]. **No release date is recorded** [U]. |
| Development phase | Short feature and fix rounds on `testBranch`, driven by device logs (Opus brief → Sonnet commits → owner test). 33 briefs since 2026-10-27, all implemented [V]; since round 29 most rounds are a plan of one session. |
| Active brief | **None.** Round 28's brief is archived (`prompts/archive/sonnet-prompt-2026-11-25-round-28.md`); round 29 had a plan of the session, not a brief [V]. |
| Last code change | **Round 22, 2026-11-18/19:** Robolectric for tests of views (D-68); the bar's music buttons, title and artist bound while its window stays (KI-35); the bar's title and artist sized the same with "Resizable horizontal bar" off; the guides below the app bar and the settings list keeping its place (D-73); "Transparent status bar" moved (D-72); the statistics window in landscape where the creator puts it, and on the home screen under the bars and over the panes (D-69); the vertical bar's width (D-70) and the number of icons on each bar (D-71) may be set; 10 code commits `62fc51126` … `5a6272396` [V]. **The owner, 2026-11-19 on the 7862 [H]: all work**, except a jump of the second settings screen scrolled up after a return; `16f256ee8` sizes the settings rows when they are bound. **The owner confirmed that fix too (2026-11-19).** Then `660b032e6`: a widget's configuration opened by the system (KI-41), waiting for the owner's test. Report: `reports/implementation_report_2026-11-15.md`, section "Round 22". |
| Round 27 | **2026-11-22:** after the owner's A55 test of round 26 ("everything works"). The position slider on every unit (`PositionSlider.Mode` SEEK / SHOW / GREY), a session's own app moved where its session allows it (`MediaTransportController.canSeek`, `seekToPosition`); "Start on wake" (`WakeAutostartPlan`, `ColdStart.startForWake`, the dialog's list argument); `canbus_library/README.md` on unpacking the zips for `--launcher`. 4 code commits `7ec71e8dc` … `58b5c3365` [V]. **Waiting for the owner's test (A55, 7862).** Report: `reports/implementation_report_2026-11-15.md`, section "Round 27". |
| Round 32 | **2026-12-02:** after the owner's A55 test of round 31 (all works but the vertical bar's late going and the slow drawer, the widget list, the badges' cut part), eleven new faults (recents, the Apps tab, the drawer's top on the 7862, the bar's cover, two arrows, a doubled drag picture, the keyboard's keys and Samsung's toast, a LeakCanary trace, the 7862's small week day, a launcher slower after hours, the slider's colour) and a review of the owner's commits `ba47462ef` … `a12c1d89d`. 22 code commits in five batches (runs 649 to 654, every batch green; run 650 red, fixed by `36463ae0f`); see `reports/implementation_report_2026-11-15.md`, section "Round 32". Decisions D-114 … D-118 new, D-88, D-110 and D-113 changed; KI-61 new; KI-60 partly confirmed. **Waiting for the owner's test (A55, 7862).** |
| Round 33 | **2026-12-03:** after the owner's A55 test of round 32 (all works but four points: the vertical bar still going late, rows flying in the widget list, the drawer still opening on Apps, two arrows; the leak and the slowness after hours under watch) and seven new faults (the order's summary and check boxes, the liked heart's outline, the date with auto-hide, the layers of the auto-hide bar and its handle, Fit doing nothing, the music rows, the Tabs rows' sizes). 12 code commits in three batches (runs 655 to 657, every batch green); see `reports/implementation_report_2026-11-15.md`, section "Round 33". Decisions D-119 … D-124 new, D-69, D-80, D-109 and D-113 changed; KI-62 new; KI-61 partly confirmed. **The owner confirmed it on the A55 and the 7862 (2026-12-03); KI-62 closed.** |
| Round 37 | **2026-12-10:** after the owner's A55 log of round 36 (the panes still kept away by a quick open and close of the drawer, for good after a return from the settings: `isRecreateActive` stayed on, KI-66) and two new faults (the drawer's top row losing its badges, the horizontal pages moving with a swipe up or down). 5 code commits in three batches (runs 676 to 678, every batch green); see `reports/implementation_report_2026-11-15.md`, section "Round 37". D-134 changed, D-135 and D-136 new, a note in D-110; KI-66 new, closed. **The owner confirmed it, 2026-12-10.** Then the folder's window at an app's start, `b3dc480` (run 679), waiting for the owner's test (KI-67). |
| Round 36 | **2026-12-09/10:** the owner's task in four parts: a review of the owner's commits `ff34ff7` … `868a48b`, the app drawer (no hiding animation at the opening, the home screen revealed with the swipe close, the PiP race of the A55's log), no creator setting on the stock screen, and the 7862's LitePal crash, the leak of `CanbusService` and the keyboard of a folder's name. 16 code commits in four batches (runs 671 to 675, every batch green; run 673 red, fixed by `b46d0fc`); see `reports/implementation_report_2026-11-15.md`, section "Round 36". Decisions D-131 … D-134 new, D-85 and D-109 changed; KI-65 new. **Waiting for the owner's test (A55, 7862).** |
| Round 35 | **2026-12-03:** the owner's task "the context menu of the grid's items and the notifications' preview" (its point 7, the folders' badges, left out: they work since round 28). 8 code commits in three batches (runs 661 to 664, every batch green); see `reports/implementation_report_2026-11-15.md`, section "Round 35". Decisions D-128 … D-130 new; KI-64 new. **Waiting for the owner's test (A55, 7862).** |
| Round 34 | **2026-12-03:** after the owner's test of round 33 on the A55 and the 7862 (all works) and five new faults (the "Default" question white on white on the 7862, the floating buttons kept off the 7862's bottom edge and over the A55's bar, the drawer's top too large on the 7862, the order screen's check boxes hard to hit, the letter bar over the names; during the round the 7862's icons running into the names above). 6 code commits in three batches (runs 658 to 660); see `reports/implementation_report_2026-11-15.md`, section "Round 34". Decisions D-125 … D-127 new, D-116 and D-78 changed; KI-63 new; KI-62 closed. **Waiting for the owner's test (A55, 7862).** |
| Round 31 | **2026-11-28:** after the owner's A55 test of round 30 ("all the changes work on the A55"; the 7862 not tested yet), a LeakCanary trace and a log of a widget moved to another page. 13 code commits in four batches (runs 638 to 641); see `reports/implementation_report_2026-11-15.md`, section "Round 31". Decisions D-106 … D-112, D-95 and D-103 changed; KI-60 new; KI-59 partly confirmed. **Waiting for the owner's test (A55, 7862) and the tester's RDS check (7870).** |
| Round 30 | **2026-11-27, evening:** after the owner's test of round 29 on the A55 and the 7862 (logs of freeform and overlap widgets, of a restart, a crash). 14 code commits in five batches, every batch green (runs 633 to 637); see `reports/implementation_report_2026-11-15.md`, section "Round 30". Decisions D-101 … D-105, D-89, D-96, D-99, D-100 changed; KI-59 new; KI-54, KI-56 closed. **Waiting for the owner's test (A55, 7862).** |
| Round 29 | **2026-11-27:** after the owner's A55 test of rounds 27 and 28, a crash log of the debug build after a restart, the owner's fixes and requests, the 7862's keyboard under the bars. 27 code commits in nine batches, every batch green (runs 624 to 632); see `reports/implementation_report_2026-11-15.md`, section "Round 29", for the list, the deviations and what was not tested. Decisions D-93 … D-100, D-25, D-87 … D-92 changed; KI-55 … KI-58 new; KI-22, KI-28, KI-37, KI-50, KI-52 closed. **Waiting for the owner's test (A55, 7862).** |
| Round 28 | **2026-11-26:** after the owner's 25 points, logs and 20 crash logs of 2026-11-25. 39 code commits, the last run green (four red runs on the way, each fixed): see `reports/implementation_report_2026-11-15.md`, section "Round 28", for the list, the deviations and what is not built. Decisions D-84 … D-92, D-81 and D-83 changed; KI-51 … KI-53, KI-33 accepted. **Waiting for the owner's test (A55, 7862).** |
| Round 26 | **2026-11-21/22:** after the owner's A55 test of round 25 ("everything works but the dialogs after a turn") and the 7870 tester's report. A turn on a phone: the plain dialogs come back with their texts (`SettingsDialogMemory`, `DialogTurn`), a download, a wallpaper save and a canbus import go on with their dialogs (`HandedWork`), the colour picker stores its colour and the app lists come back (`ColorPickerTargets`), the background selector is sized from its window and draws the wallpaper center-crop (`CenterCropDrawable`); "App icons" without "Resizable" (D-71 changed); "Fit the apps to their icons" and "Hide the apps" under the widget bar (`WidgetBarPlan.shares`, D-80); the 7870's BT cover after a start or a title that comes back (`StockBtCover`), file covers read as com.syu.media reads them (`FileCover`), the cover in a pause and on a rebuilt widget (`PausedCover`), the position slider (`PositionSlider`, D-81). 12 code commits `edcee91a9` … `6c525ff3e` [V]. **Waiting for the owner's test (A55, 7862) and the tester's (7870).** Report: `reports/implementation_report_2026-11-15.md`, section "Round 26". |
| Round 25 | **2026-11-20:** the widget previews of the page shown first read off the main thread, and a released `ActivityView` giving back its root surface (KI-46); a nested settings row keeps its space under the title, blank summaries gone, three sections with dividers in "Bars" (D-79); every settings dialog dark like the settings (`SettingsDialogs`, D-78); the order of the horizontal bar's elements, per orientation, in a dialog of "Bars" (`BarOrder`, `BarOrderDialog`, D-77); 7 code commits `6670ecf8b` … `8118d0af9` [V]. **The owner, A55 (2026-11-21) [H]: everything works as it should, except the dialogs after a turn of the screen (round 26).** The 7862's log (KI-46) is awaited. Report: `reports/implementation_report_2026-11-15.md`, section "Round 25". |
| Round 24 | **2026-11-20:** CI only for pushes that change more than the documentation (`46b59b2a7`, the rule in `CLAUDE.md`); the screens' ids kept in memory for a launcher created again in the process (`ScreenIdsMemory`); one window thread for the status bar strip; the home check waits for the binding before it judges the bars (KI-45); 3 code commits `85f35583d` … `32adc8b50` [V]. **The owner's log of 2026-11-20 18:21 [V]: the three fixes work (KI-45 closed); the status bar swipe works [H].** Report: `reports/implementation_report_2026-11-15.md`, section "Round 24". |
| Round 23 | **2026-11-20:** the home screen checked when it changes, in episodes judged after every pass of the window's layout, without delays or retry timers (`HomeIntegrity`, D-75, KI-43); the GPS of the fuel statistics at the rate something needs, none on a phone (`LocationNeed`, D-76, KI-44); the code check sees a drive from the speed code; 4 code commits `f080ffbd4` … `7e955ba65` [V]. **The owner, 2026-11-20 [H], with logs of the 7862 and the A55 [V]: everything loads correctly, no repair in any log, one `initAppData()` per start; the A55 makes no location request.** Report: `reports/implementation_report_2026-11-15.md`, section "Round 23". |
| Round 21 | **2026-11-16:** the statistics window laid out again a few times after the alpha limit reaches 1 (`ef3d1c746`). **The owner confirmed it on 2026-11-19 [H].** |
| Round 16 | **2026-11-16:** a widget that cannot be dropped stays where it was, icons dropped from the list of apps survive a reload (and are mended where an app renamed its activity), a widget that cannot be shown shows its preview and is told to update where the launcher may (D-66); 5 code commits `e6349acf0` … `a654c0d60` [V]. **The owner confirmed it on 2026-11-19 [H]**. Report: `reports/implementation_report_2026-11-15.md`, section "Round 16". |
| Round 20 | **2026-11-16:** no item of a page outside its visible part - stale temporary cells, the padding of the first rows, the drop's page, the size of an added widget, the creator's elements kept in the page, the check of every page after each drag and resize (`PageFit`); 5 code commits `91db3326a` … `36cf3e7c3` [V]. **The owner, 2026-11-16 17:26 [H]: "it looks like it works".** Report: section "Round 20". |
| Round 19 | **2026-11-16:** the bars on every page stand still - one window on every page, the first one too, built with the page, kept while an app is in front, over the PiP panes, nothing swapped while the pages move (D-67, after `88bacd560` did not help); 3 code commits `dffdd806b` … `33edcda65` [V], then 19b and 19c (`d939d294a`, `5199b1798`, `69353b5ca`). **The owner confirmed it on the A55 and the 7862 (2026-11-19) [H].** Report: `reports/implementation_report_2026-11-15.md`, section "Round 19". |
| Round 15 | **2026-11-15/16:** after the owner's test of round 14 on the A55 - icons and widgets under the statistics window (D-65), an overlap guard after loads (KI-37), the bars' windows as panels of the launcher's window under every floating button (D-64), access to all files asked for the wallpaper (D-60); 8 code commits `45673d58a` … `932d61d1c` [V]. **The owner confirmed it on 2026-11-19 [H].** Report: `reports/implementation_report_2026-11-15.md`, section "Round 15". |
| Round 14 | **2026-11-15:** the fixes from the owner's test of round 13, the open items of `KNOWN_ISSUES.md` (D-62), and six items from a second test on the 7862; 29 code commits `6fbd5605b` … `c7ed19880`, one of them a revert, done in one session from a plan agreed with the owner [V]. **Tested by the owner on 2026-11-15; what was left, confirmed on 2026-11-19 [H].** Report: `reports/implementation_report_2026-11-15.md`. |
| Before that | Round 13 (the owner's 19 tasks), 2026-11-12/13: `4e73d1178` … `ca27a7637` [V]. The owner tested it on 2026-11-15: 12 of 19 work, the rest went into round 14 [H]. Round 12 was confirmed on 2026-11-12 [H]. |
| Since then | Documentation and repository layout only: `claude/` created (`a30c9a72`), reference material moved to `archive/` (`8bfc5a8d`), 15 chat reports added (`754c8258`), `android-36.jar` moved back (`ee8e4f91`), the folder unified as `claude/` (`e3ba694e`) [V]. |
| Open GitHub issues | 0 [V] (2026-11-10). |

## Devices

| Device | Android | Flavor | Privileges from | Whose | Role |
|---|---|---|---|---|---|
| FYT 7862 (`ums512_1h10_Natv`, 2000×1200) | 10 | system | system uid 1000 | owner | daily unit, **must not regress** |
| Xiaomi Redmi Note 8T | 14 | standard | root, VDHost module | owner | test phone |
| Samsung Galaxy A55 (SM-A556B) | 16 | standard | Shizuku | owner | test phone |
| FYT 7870 (`uis7870sc_2h10_nosec`) | 13 | standard | Shizuku | a tester | uses `com.syu.media`, no pinned PiP; results arrive later and second-hand; the tester is not technical, so logs come from the launcher's own Logcat tool |
| FYT 8581 | 10 | system | system uid | nobody on record [U] | supported by design, pinned PiP |

Ownership was confirmed by the owner on 2026-11-12. The models and Android versions come from log headers
quoted in the briefs and chat reports [H].

## Features

All features below are implemented [V]. Details are in `ARCHITECTURE.md`; user-facing descriptions are in
`README.MD`. "Device" says what is on record about a real device, which is a different question from
"implemented".

| Feature | Device | Notes |
|---|---|---|
| Up to four PiP panes on the home pages | owner's 7862 and both phones [H] | Android's ActivityView (system, 8–10) or the launcher's own virtual displays through a VD host (11+, standard). Android 8–10 through a host is **untested** (KI-05). |
| Pinned PiP (FYT's pinned stack) | 7862 [H] | FYT units except the 7870, decided by chipset. The keyboard fix beside it is confirmed by the owner (D-44). |
| Layout creator | rounds 10–11 confirmed [H] | One creator for every page since 2026-11-08. |
| Horizontal bar | rounds 8–11 confirmed [H] | Top or bottom, auto-hide with an edge handle, on every page, resizable, the widget bar with 7 options. |
| Vertical bar | rounds 9–11 confirmed [H] | Left or right, on every page. |
| Music and radio widgets | 7862 and phones confirmed; 7870 partly [H] | Any player through the notification listener; FYT stock sources; favorites for YouTube, YT Music, Spotify and the stock players. |
| Sound-channel handling between stock sources and other players | 7862 confirmed [H] | D-31. |
| Home screen kept in front, or the last app restored, after a wake and a cold boot | 7862 confirmed in the owner's scenarios [H] | D-28, D-30. One path never triggered (KI-25). |
| Fuel statistics | 7862 [H] | CAN bus library (built-in and importable), code reader, automatic code check, estimate model v3, stats window over apps. |
| Night mode, weather | 7862 [H] | Sunrise/sunset from the location, day/night wallpaper and brightness; OpenWeather. |
| Logcat tool, crash and compat reports | in daily use [H] | `Download/Launcher66_Logs`. |
| Built-in updater | released in 1.2.1 [V] | Downloads the release asset for its own flavor. |
| Baseline Profile with on-device compilation | — | The profile in the repo is probably stale (KI-04). |
| Standard flavor on root or Shizuku (VD host protocol 3) | both phones [H] | Overlay, notification access and install permissions granted through the host. |
| Round 12: load restart, live widget colors, overlap rule | owner confirmed 2026-11-12 [H] | D-17. |
| Round 13: rows and columns of the home screen, bars cut out of the grid | owner tested 2026-11-15 [H] | D-52. Icons smaller in a dense grid since round 14 (`IconFit`). |
| Round 13: a colour of one's own for backgrounds, any text colour, backgrounds turned with the bar, the stats window's background | owner tested 2026-11-15; the colour tile and the frame redone in round 14 [H] | D-54, D-55. |
| Round 13: the wallpaper read from one source with fallbacks | needed fixes (2026-11-15); redone in round 14, **no device result** | D-53, D-58 … D-60. |
| Round 13: fixes (bar windows' side, title scrolling, the leak of the bar window, radio tap without a radio, cell view ids, start page, stats over another launcher, settings texts) | owner tested 2026-11-15 [H] | KI-30 closed. |
| Round 14: one bar while the pages move, the bars in the overview, the vertical bar at the edge and as wide as counted, play/pause, "Unknown" titles, the listener after a reconnect, the stats window's alpha, a weather key of one's own, the hidden-API report | owner tested 2026-11-15 on the A55 [H]; the rest went into rounds 15–22, confirmed 2026-11-19 | D-61, D-63. |
| Round 22: the vertical bar's width, the number of icons on each bar, the settings list's place, the statistics under the bars | owner confirmed 2026-11-19 [H], the settings jump fixed after it confirmed too | D-69 … D-74. |
| Round 35: a menu at a long press on an item of the home screen (Remove, Widgets, App info), the app's notifications in it and in a dialog | built, CI green (runs 661 to 664); not tried on a device | D-128 … D-130, KI-64. |

Not implemented:

| Item | Status |
|---|---|
| A build for custom ROMs with their own platform key | ❌ "No such build exists yet" (README) [V] |
| Day/night mode pinned to the PiP displays | [P] idea, needs a brief (`ROADMAP.md` P-6) |
| FYT skins in the standard flavor | [P] idea, needs a brief (P-7) |
| Everything in `DECISIONS.md` D-49 | rejected; do not build without asking |

## Architecture in one paragraph

One Android app module (`:app`) built in two flavors, plus a small uid-1000 daemon packaged as a Magisk
module (`vdhost/`). The app is an AOSP Launcher3-era core (`Launcher`, `Workspace`, `CellLayout`,
`LauncherModel`) with decompiled FYT code beside it (`com.syu.*`, the IPC to `com.syu.ms`) and the owner's
features on top. New logic lives in small plain-Java classes with JUnit tests; the big classes only call
them. Privileged work is done as the system uid, or through a VD host (the daemon or Shizuku) on a normal
install. See `ARCHITECTURE.md`.

## Technology

Java with some Kotlin; AGP 9.3.2, Kotlin 2.4.10, Gradle 9.8.0, JDK 21; compileSdk 37, targetSdk 36, minSdk 26.
The modules are `:app`, `:baselineprofile`, `:hiddenapi-stubs`, `:vdhost-shared` and `:vdhost-server`.
JUnit 5 JVM tests: 110 files, 1011 tests, no instrumented tests. CI runs on GitHub Actions [V].

## Constraints that shape every change

- Two flavors, one codebase: the `system` flavor runs as uid 1000 and the `standard` flavor gets its
  privileges from a VD host. A feature must degrade cleanly where its privileges are missing [V].
- FYT firmware code (`com.syu.*`) is decompiled and fits one firmware. Calls into it go through the
  `FytCompat` fuse, so a mismatch is reported, not a crash [V].
- StrictMode is on in release builds; no I/O on the main thread [V].
- No new dependencies; logic goes in plain Java classes with tests; strings go in all 59 languages
  (`CLAUDE.md`) [H].
- Nothing can be tested on a device from a Claude session. A change is "implemented" when CI is green and
  "working" only when the owner or the tester says so [H].
- `android_jar/android-36.jar` must stay where it is; `archive/` is read-only reference material [V].

## Active tasks

**The owner's A55 test of `7a5215f` (2026-12-15), `36be3ba` … `119853e`, waiting for the owner's test
(KI-73 has the log lines):**
- [ ] a swipe from the top edge brings the bar and the launcher stays
- [ ] a short, slow swipe up under the shown bar hides it; a quick short swipe up opens the drawer; a swipe down on the
  drawer with its list at the top closes it
- [ ] a swipe up: the drawer slides over the home screen and the PiP panes, which darken and go only when it is in;
  with the finger, only at the lift
- [ ] a swipe down: the home screen and the panes come back at once under the drawer, which goes at the end; with the
  finger, only at the lift
- [ ] the drawer's button and Back as before; the 7862 with a pinned PiP as before
- [ ] the return from an app that shows the bar: the two `back from another app` lines

**The owner's requests after the A55 test of `3233066` (2026-12-15), `a5c889d` … `7a5215f`; the A55 found none of
it working, asked again above (KI-72, KI-73):**
- [x] the bar goes after the slider's time, the creator's rectangles line up (the A55) [H]
- [ ] a swipe up or down under the shown bar over a PiP pane (the A55; the 7862 with a pinned PiP); a tap in the pane
  there works at once
- [ ] the bar goes at once on the return from an app that shows it
- [ ] the status bar follows the finger both ways in one touch, then settles (the A55; the 7862 keeps the system's
  animation)
- [ ] the drawer follows the finger as it opens and as a swipe down closes it; a finger brought back restores it

**The owner's A55 test of `7bc4305` (2026-12-15), `faea67f`, `82dbc99`, waiting for the owner's test (KI-71):**
- [x] the swipes down on the A55: the first the bar, the second the notifications [H]
- [ ] the settings' pages right under the action bar with the bar hidden and shown, also the page that turned the switch
- [ ] the screen creator without a band at the top
- [ ] a swipe up under the shown bar hides it on the A55; the log line of the surface's reach. The A55's test of
  `82dbc99` [H]: nothing under the bar reacted; the bar was never the window's own (KI-71), `6a8d335` takes it at the swipe
  from the top edge
- [ ] with the bar hidden: "Transparent status bar" and the slider's seconds on the A55 (they depended on the same
  takeover)

**The owner's requests after the test of `6dd6598`, `3f26aea` … `7bc4305`, waiting for the owner's test (KI-71 has the
details and the log lines):**
- [ ] "Allow screen lock" off: the whole rows "Accessibility" and "Device administrator" grey
- [ ] "Lock screen" chosen under "Double-tap action": the list stays (since 2026-12-23 "Screen lock" in "Gestures and input")
- [ ] "System bars": two categories; the slider only with "Show notification bar" off; "Timeout: Ns" in the summary
- [ ] "Show notification bar" off, the home screen: the first swipe down the bar only, the second the notifications;
  the bar goes after the slider's seconds; a swipe up under it hides it, a swipe down there opens the notifications;
  taps, long presses and the pages' swipe under it still work; on the 7862 a swipe up over the bar itself hides it
- [ ] the same in the settings, without the bar; the screen creator with the whole height; no jump when the bar comes

**The owner's further requests of 2026-12-14, `d3f1304` … `071ae68`, waiting for the owner's test (KI-70 has the details):**
- [ ] "Stock layout": the editor's names and pictures not shown, no "Edit shortcut" in the item menu
- [ ] the icon shape on the pictures chosen in "Edit shortcut"
- [ ] "Reshape legacy icons": on, every icon takes the shape and a logo sits on a matching colour; off, legacy icons as
  they are
- [ ] "Show notification bar" off: the home screen full screen, the first swipe down the bar, the second the
  notifications; "Transparent status bar" with the bar hidden; "Transparent navigation bar" on a bar of buttons
- [ ] the swipe that brings the hidden bar opens no app; a tap, a sideways swipe and a long press at the top still work
- [ ] the vertical bar's corner smooth from the last page to the first ("Infinite scroll")
- [ ] "Gallery app": each app once
- [ ] on the 7862 (`c58f592`, D-141): "Icon appearance", "Popup menu", the grids, "System bars", "Edit shortcut" and the
  item menu the size of the other settings; the previews and tiles still readable
- [ ] on the 7862 (`9b451d7`, D-141): the item menu's text no larger than the settings' text; on the A55 unchanged
- [ ] "Allow screen lock" (`8a4bc77`, D-142): "Lock screen" offered only with it on, the warning every time, the
  permissions greyed without it, "None" after turning it off
- [ ] "Double tap to wake" (`25c2f2f`, `6dd6598`, D-143): greyed or not on the 7862 (`config_supportDoubleTapWake`
  [U]); if not, the screen comes on with a double tap after the black screen or a lock; on the A55 the switch, the note
  about Shizuku and "Grant with Shizuku"; the `DoubleTapWake` lines of the log

**The owner's requests of 2026-12-14, `c8ec0bf` … `c351c6f`, waiting for the owner's test (KI-69 has the details):**
- [ ] "Restart launcher": a dialog first; after OK the process ends, the launcher comes back with its PiP panes
- [ ] "Not set as default" above "Layout" only while another app is home; gone after the launcher was chosen
- [ ] the grid preview shows the drawer's apps
- [ ] an icon shape fills the icon (no cut-off logo); the bars follow their two switches
- [ ] the shortcut editor: the badges' rows in line, Done a round button at the right, the global theme colour; Save
  changes only that shortcut, with no flash; "Edit shortcut" in the drawer's item menu
- [ ] "Infinite scroll": the stats window follows its page from page 0 to the last and back (the 7862 too)
- [ ] "Stock layout": the four rows hidden, plain icons, the default popup menu, no badges, the built-in weather key

**The owner's commit `dad0684` and its fixes (2026-12-14), waiting for the owner's test (KI-68):**
- [ ] Save in the shortcut editor (a name, a picture, an app's icon, a pack's icon, the themed icon): no crash, the
  home screen shows it without a rebuild, no StrictMode line names `ShortcutEditor`
- [ ] "Restart launcher" in the layout settings: no crash (it ends the process since `59e50fe`, KI-69)
- [ ] an update from the settings: no StrictMode line names `VersionChecker`

**The folder's window at an app's start (2026-12-10, `b3dc480`), waiting for the owner's test (KI-67):**
- [ ] an app opened from a folder: no folder over the opening app; back home, the folder open and over the panes again

**Round 37 (2026-12-10): the owner confirmed it the same day** ("all the changes work"; KI-66 closed).

**Round 36 (2026-12-10), the owner's A55 log of 2026-12-10 (KI-66):** a quick open and close of the drawer kept the
panes away, after a return from the settings for good; fixed in round 37. The rest of the list below was not reported
on and still waits. Nothing of it was tried on a device otherwise; the PiP gate is on
every unit, the 7862's panes and pinned PiP included. The log lines are named in KI-65. The list, on the A55 and the
7862:
- [ ] the drawer by the button and by a swipe up: the home screen gone at once, no shrinking
- [ ] a swipe down: the pages, the hotseat and the bars come into view with the drawer's slide
- [ ] the drawer opened 0 to 2 s after the home screen came: no pane over it; after every close (Back, the button, a
  swipe) the panes back in about half a second (`drawer closed: startMapPip`)
- [ ] "Stock layout" with auto-hide left on in the creator: the bar shows its apps; the creator as before
- [ ] the 7862 started at a boot: no crash, no row of "Database not ready"; LeakCanary without `CanbusService`
- [ ] a folder's name edited and an icon dragged in the folder: the keyboard stays; out of it: both close
- [ ] the badges: an offset over 25 % on icons and folders, the bars' switches, no badge on a recycled bar icon; an
  open folder after the launcher stopped

**Round 35 (2026-12-03), waiting for the owner's test (KI-64):** nothing of it was tried on a device; it is new on
every unit, the 7862 included. The log lines are named in KI-64. The list, on the A55 and the 7862:
- [ ] a long press on an icon, a shortcut, a widget and a folder, in the middle and at each edge, in portrait and in
  landscape: the arrow on the item, the menu on a grid line, clear of the system bars; half the width in portrait, a
  quarter in landscape; scrolling when it is higher than half the screen
- [ ] a move after the long press: the menu goes and the item moves as before; a lift: the menu stays (a widget with its
  resize frame); a tap beside it closes it and does nothing else
- [ ] Remove (the app stays installed), Widgets (the widget list with the app's row open at the top), App info (none for
  a folder)
- [ ] "Notifications: N" equal to the badge, the two newest; no section with "Notifications in popup menu" off or the
  badges off
- [ ] the dialog: 90 % wide, under the status bar, between half and 70 % of the screen high, only the list scrolling; a
  tap opens the app, a swipe to the right clears one (an ongoing one stays), "Clear", a new notification while it is
  open, the access revoked (no crash)

**Round 34 (2026-12-03), waiting for the owner's test (KI-63):** nothing of it was tried on a device. The log lines are
named in KI-63. The list:

On the 7862:
- [ ] the order screen's "Default": a dark question with white text
- [ ] a floating button dragged down: its bottom edge on the screen's (the line `Floating buttons' area: ...`)
- [ ] the drawer's search bar and tabs smaller (the line `Drawer top: ... (screen unit ... px)`)
- [ ] the order screen's check boxes ticked by a tap beside the box
- [ ] the drawer's names clear of the letter bar
- [ ] the drawer's rows: no icon on the name above, the list scrolls further (the line `Drawer rows: ...`)

On the A55:
- [ ] a floating button stops on the navigation bar's top edge, in portrait and in landscape
- [ ] the check boxes; the names clear of the letter bar; the drawer's top as before

**Round 33 (2026-12-03), KI-62 closed:** the owner, 2026-12-03 [H]: all of it works on the A55 and the 7862.

**Round 32 (2026-12-02), KI-61:** the owner, 2026-12-03 [H]: all of it works on the A55 but the four points round 33
took up; the leak and the slowness after hours need a longer watch. With round 33 the 7862 works too (the owner,
2026-12-03), but for the drawer's top, which round 34 made smaller. The log lines that
decide the assumed causes are named in KI-61. The list:

On the A55 ([x] = works, the owner, 2026-12-03; "round 33" = taken up there):
- [x] the keyboard in both search fields (the drawer's, the widget list's): every key answers, no toast
- [x] the widget list: an app opens where it was tapped, previews there after scrolling back, a steady handle (round 33:
  rows flying in when the next app opens)
- [x] the drawer opens quickly; the Apps tab dragged and kept; the top as before in portrait (round 33: the vertical bar
  still goes a moment late; the drawer still opens on Apps)
- [x] recents from another page than the first; a fast drag with one picture (round 33: two arrows with auto-hide and
  the vertical bar)
- [x] the bar's widths after hiding an element or "Restore defaults" in the other orientation
- [x] badges whole on the pages, the drawer, folders, the bars and the preview; the music cover at the left edge, the
  slider's unplayed part
- [ ] LeakCanary without the accessibility service, and the launcher after hours: a longer watch

On the 7862: the drawer's top (the line `Drawer top: ...`), the week day's size, recents, and after some hours with
another app in front: smooth, with the `Health: ...` lines; that nothing else changed.

**Round 31 (2026-11-28), KI-60:** the owner, 2026-12-02 [H]: all of it works on the A55 but the three points round 32
took up; the 7862 and the 7870 are not tried yet. The list:

On the A55 ([x] = works, the owner, 2026-12-02; "round 32" = taken up there):
- [x] LeakCanary: no leak of the bar's window through the music widget
- [x] "Allow widgets to overlap": back from the settings the widgets where they were left and the icons under them; no
  picture of the widget on the grid when a drag begins (if it shows, the log lines of `eeb59d484` say which case)
- [x] the drawer: the tab marked when the finger is lifted, a tap on a tab shows its first page at once; the vertical
  bar keeps its icons while the drawer comes up from a swipe (but it goes 1–2 s late: round 32)
- round 32: the widget list: a smooth handle past an open app, the previews there after scrolling back (no change seen;
  the arrow, the shortcuts and the drop not reported apart)
- round 32: badges a tenth of their height past the icon's edges (the part past the icon cut)
- [x] "Only the known title and artist" (settings, "Music Widget" / "Other")

On the 7862: the radio's PS and RT, "Programme type of the radio"; the vertical bar while the drawer comes up; that
nothing else changed. On the 7870 (the tester): `checks/7870.md`, "Round 31".

**Round 30 (2026-11-27, evening), KI-59:** the owner, 2026-11-28 [H]: all of it works on the A55; the 7862 is not
tested yet. The list:

On the A55 ([x] = the owner confirmed it on 2026-11-27, evening, after round 29, or on 2026-11-28):
- [x] the restart of the debug build (KI-54 closed); the launcher's dialogs get their keyboard
- [x] the list of widgets: no crash; the widgets without a card, name, size and description under each, "Shortcut" in the
  accent, "1 widget, 3 shortcuts"; the rows centred under the search field
- [x] "Freeform widgets" and "Allow widgets to overlap": drawn in the frame, dropped where let go, the resize frame on the
  widget, a tap beside it changes nothing (a widget placed before may need one resize)
- [x] "Hide the app drawer button" with the bar on every page and with auto-hide; the row looks like the bar's switches
- [x] "Display horizontal bar" off with the vertical bar on every page: no list, the vertical bar at the whole height
- [x] the titles of the categories in their colour
- [x] the drawer: the gap at the top; with horizontal pages, a swipe and a tap between tabs slide
- [x] the background selector, the colour picker and the lists of apps one size in landscape, as wide in portrait; the
  dialogs' text as the settings', also at 150 %
- [ ] still without a result from round 29 (KI-55): the heart, the PiP rows' buttons in the theme colour, the dimmed
  rows, the swipes, folders with "Follow home screen grid", the drag from the vertical list, the tab creator, the
  badges' slider, "Estimate below the car's threshold", the settings' text size, "Hide the music widget"

On the 7862 (Android 10, system flavor):
- [x] the keyboard of a PiP's app above the vertical and the horizontal bars; the launcher's own dialogs still get a
  keyboard (KI-56 closed)
- [ ] the letter bar in the drawer and the list of widgets, thicker; the gap above the apps; the dialogs
- [ ] the bars' three switches on the home screen (the page and the bar's window alike), the widgets' list, the swipes,
  the theme colour; that nothing else changed
- [ ] round 28's points for the 7862 (KI-51): "Turn off screen" and its double tap back, the swipe down's quick settings,
  the slider of com.syu.music without a knob

The 7870's own checks are in `checks/7870.md`. KI-44 waits for a unit whose code check waits for a drive. CI runs only
for a change of the code, in batches (`CLAUDE.md`, D-93). The large logcat buffers are set only with the boot log
(`LogcatWorker.syncLogdBufferSize`, `vdhost/magisk/post-fs-data.sh` only acts when `persist.logd.size` is set) [V]: nothing
to change there.

## Blocked or waiting

- **Android 8–10 through the VD host:** needs one device each of 8.0, 8.1/9 and 10 (`vdhost/README.md`) [H].
- **A build for a ROM signed with its own platform key:** only the ROM's maintainer has the key [V].
- **Results from the 7870:** the owner is waiting for the tester's reply on which changes did not work
  there (KI-29) [H].

## Known critical issues

Nothing is rated High at the moment. The build break of 2026-11-10/12 is fixed (KI-19). The items to keep
in mind before a release, from `KNOWN_ISSUES.md`:

1. The Baseline Profile is probably stale (KI-04).
2. Something does not work on the tester's 7870, and it is not yet known what (KI-29).
3. Several earlier changes have no device confirmation on record (KI-25).
4. **Rounds 15–22 are confirmed by the owner (2026-11-19).** Waiting: the widget configuration fix (KI-41).
   KI-37 (a widget over icons) closed 2026-11-27.

The hardcoded OpenWeather key is **not** an open issue: the owner decided to keep it (D-26).

## Next priorities

**Confirmed by the owner or the briefs:**
- The owner's test of the requests of 2026-12-15 (KI-73, KI-72, KI-71), of the requests of 2026-12-14 (KI-70, KI-69), of `dad0684` and its fixes (KI-68), of the folder fix (KI-67), of round 36 (KI-65), of round 35 (KI-64) and of round 34 (KI-63), the longer watch of the leak and the slowness after hours (KI-61), rounds 31
  and 30 on the 7862 (KI-60, KI-59), and what they find.
- Release 1.2.2 at some point; before it, a fresh Baseline Profile (`ROADMAP.md` P-2, P-3).
- Deferred ideas, each needing its own brief: day/night mode pinned to the PiP displays; FYT skins in the
  standard flavor.

**Recommendations (not decided):** see `ROADMAP.md`, "Recommendations".

## Documentation map

| File | What it holds |
|---|---|
| [`CLAUDE.md`](CLAUDE.md) | Rules, commands, Opus/Sonnet workflow |
| [`ARCHITECTURE.md`](ARCHITECTURE.md) | What exists and where: modules, subsystems, data, services, privileges |
| [`DECISIONS.md`](DECISIONS.md) | Why: 118 decisions with status, who decided and the source |
| [`ROADMAP.md`](ROADMAP.md) | History in milestones, confirmed plans, recommendations |
| [`KNOWN_ISSUES.md`](KNOWN_ISSUES.md) | One current list: problems, accepted limits, unverified reports |
| [`prompts/README.md`](prompts/README.md) | Catalogue of all briefs → commits → status |
| [`chat_archive/README.md`](chat_archive/README.md) | Index of the 15 conversation reports and what was taken from each |
| [`reports/`](reports/) | The audits of 2026-11-10, the consolidation report of 2026-11-12, round 13's audit and implementation report, and round 14's implementation report |

# Handoff: the round of the 2026-12-20 01:41 / 01:45 / 01:46 logs (work in progress)

Written 2026-12-20 for the next chat. Branch: `testBranch`. The commit that adds this file holds **unfinished,
partly untested code** and was pushed with `[skip ci]` at the owner's request. Read `claude/CLAUDE.md` and
`claude/PROJECT_STATE.md` first, as always. Talk to the owner in Polish; code, comments, commits and docs in English.

## The owner's request (Polish, in full)

> Restart wypadł znacznie wolniej jak poprzednio, na 3 starty ekran 2x nadal miga na czarno po wpisaniu pin
> (najstarszy log i najnowszy log).
>
> Sam folder otworzony na ekranie głównym - działa jak powinno za wyjątkiem swipe up i down, które nic nie robią.
> Swipe up powinien otwierać app drawer, a swipe down wysuwać status bar lub powiadomienia.
> Folder otworzony na ekranie głównym z menu kontekstowym ze skrótu w folderze - tak samo jak wyżej.
> Folder otworzony na ekranie głównym z menu kontekstowym z przycisku "3 kropki" - tu się nic nie zmieniło, a
> powinno być tak jak wyżej z poprawkami.
>
> Sam folder otworzony z app drawer - działa tak jak powinno.
> Folder otworzony z app drawer z menu kontekstowym ze skrótu w folderze - działa tak jak powinno.
> Folder otworzony z app drawer z menu kontekstowym z przycisku "3 kropki" - tu również nic się nie zmieniło, a
> powinno być tak jak wyżej.
>
> Miganie paska statusu z wyłączonym autoukrywaniem nadal się pojawia przy chowaniu app drawer. Nie zaobserwowałem
> problemu po reboocie.

Standing rules from the owner: work on `testBranch` only, no new branches, no PR, no local APK (`assemble*`), check
every change for StrictMode, run the Robolectric and other tests before every code push.

The logs (`reboot_full_20-12-2026_01-41-06.txt`, `..._01-45-07.txt`, `..._01-46-36.txt`, all `commit=b992c911`,
standardDebug) came in a zip upload of the previous chat; they are not in the repository. Ask the owner again if you
need them.

## Where things stand

| # | Task | State |
|---|---|---|
| A | Black flash after the SIM PIN | Code written (uncommitted until this commit), 1 new test fails |
| B | Home folder: swipe up/down beside it do nothing | Cause found, fix designed, **no code yet** |
| C | 3-dot folder menu (home and drawer) ignores the folder-as-frame rule (D-168) | Not started |
| D | Status bar flicker when the drawer closes, auto-hide off | Not started |
| E | "Slower restart" analysis | Done, see below; nothing to code unless the owner picks the option |
| F | Full suite, `standardRelease` compile, push, CI, docs, Polish report | Not done |

### E. The "slower restart" (analysis done)

The launcher's own phases were not slower than in the 21:18/21:20 logs (first frame 12.9–13.5 s after the process
start; workspace 2.9–5.4 s; bind 3.6–4.9 s; app list 3.0–3.8 s; the Shizuku host now 1.9–4.1 s instead of 9–10 s).
What feels slower: (1) the status bar colours (D-167) are released only from `finishBindingItems`, 6–10 s after the
first frame, because it waits for every page's widgets. Releasing at "Bars on every page: the first page is laid
out" would be ~4 s earlier, at the risk of a later colour change. **Not decided: offer it to the owner.** (2) From the
SIM PIN OK to the first frame: 1.8–2.6 s now vs 1.5–1.9 s before, because of the keyguard's bounce (below).
Our USER_PRESENT receiver never fired: the system sent USER_PRESENT before the SIM PIN keyguard.
A StrictMode stack at 01:46:37.263 names `Launcher.onCreate(Launcher.java:2076)` and lines at 43.505 say "via Binder
call": **not analysed yet**; the earlier pattern is KI-31 (system_server's `LockSettingsStorage`). Check before the
report.

### A. Black flash after the SIM PIN: cause and the change in this commit

Cause (Samsung's keyguard, not ours): when the SIM becomes READY, `KeyguardViewMediator` does `keyguardGoingAway`,
then "handleReset while mHiding == true" shows the keyguard again (`wm_set_keyguard_shown [0,1,0,1,0,setKeyguardShown]`,
every activity paused with reason "sleep", the task area hidden), and 0.2–0.3 s later `onKeyguardExitFinished` sets
`[0,0,0,0,0]`. Re-show came 0.08 s (01:46) and 0.88 s (01:41) after `keyguardGoingAway`; the keyguard was gone for good
0.4 s and 1.1 s after it. Our wallpaper-only home had already handed off (D-169 `replaceInPlace`) at its first frame,
so the *next* home was the top activity during the bounce, and the screen stayed black until it drew (1.2–1.5 s).
In 01:45 the same bounce came, but the user saw no flash.

Fix (in this commit): the wallpaper-only home hands off only when its window is shown, has drawn **and the lock screen
is gone** (`KeyguardManager.isKeyguardLocked() == false`), seen at two checks in a row (the second posted with 0 delay,
so a hide the system already queued is handled first). While shown and drawn it checks every
`LOCK_SCREEN_CHECK_MS = 100`; a lock screen that stays `HAND_OFF_LOCK_SCREEN_MAX_WAIT_MS = 3000` after the window was
shown never holds it up. No SIM-state reading was needed. Files:
- `DirectBootPlan.java`: new rule in the class Javadoc, `enum LockScreen {THERE, GONE_JUST_NOW, GONE}`,
  `lockScreen(goneNow, goneAtTheCheckBefore)`, new constants, `handOffNow(...)` and `nextDeadlineInMs(...)` now take
  `drawnSinceShown` and `LockScreen`.
- `Launcher.java` (`checkHandOff`, new `lockScreenGone()`, fields `mLockScreenGoneAtLastCheck`,
  `mLockScreenWaitLogged`, import `android.app.KeyguardManager`, Javadoc of `onCreateLocked`/`startHandOff`). New log
  lines: "the wallpaper-only home has drawn; it waits for the lock screen to go" and hand-off reasons
  "shown and drawn, the lock screen gone" / "... still there N ms after". The locked path runs before StrictMode is on.
- Tests: `DirectBootPlanTest` (new signature + 3 new tests), `LockedStartViewTest` (`idle()` after
  `onFrameCommitted` where a hand-off is asserted, `lockScreen(boolean)` helper via `ShadowKeyguardManager`, 3 new
  tests).

Test run of `DirectBootPlanTest`, `LockedStartViewTest`, `LockedHandOffTest`, `LockedHomeViewTest`: **33 of 34 pass**.
Failing: `LockedStartViewTest.aWindowHiddenBeforeTheLockScreenIsSeenGoneTwiceIsNotHandedOff` (line ~342, "hidden at
the second check: it waits for the window"). The view is hidden afterwards, but the hand-off already happened: in
Robolectric the posted second check ran before the traversal that dispatches `onWindowVisibilityChanged(GONE)`
(`ViewRootImpl.handleAppVisibility` only schedules a traversal; on a device the traversal's sync barrier holds our
plain message back). Options: rewrite the test to model the order the device gives (e.g. hide through
`LockedHomeViewTest.setAppVisible(view, false)` *before* `onFrameCommitted` cannot work either, since the frame is
then ignored) — or make the production code safer by not relying on the barrier: e.g. confirm the lock screen's end
with a short delay (`LOCK_SCREEN_CHECK_MS`) instead of 0, then adjust the test with `idleFor`. The second option is
the more robust; it costs ≤ 100 ms. Decide, fix, rerun the four classes.

### B. Home folder: swipe up/down beside it (designed, not coded)

Cause: `Launcher.dispatchTouchEvent` → `dispatchBelowEdge` → `Workspace.homeGestures().dispatch(ev, super::...)`.
On ACTION_DOWN `HomeGestures.down()` runs **before** the DragLayer sees the touch. It refuses when
`mWorkspace.getOpenFolder() != null` (`HomeGesture.mayStart(..., folderOpen, ...)`) and when
`launcher.isItemMenuShowing()` (`busy()`). The DragLayer then closes the folder/menu in `handleTouchDown`
(`folderTouchDown` → CLOSED), so sideways paging works but the vertical swipe was never armed. The drawer folder is
not `getOpenFolder()`, which is why the drawer works.

Planned fix (only for the launcher's own window, `mRoot == mWorkspace`; bar windows do not close the folder):
- `DragLayer.downClosesHomeFolder(float rawX, float rawY)`: false when `drawerFolder != null`, no open folder, or
  `folder.isEditingName()`; otherwise convert raw → layer coordinates (`getLocationOnScreen`) and return
  `!getDescendantRectRelativeToSelf(folder, rect).contains(...)` (mirrors `isEventOverFolder`).
- `HomeGestures.down()`: `folderKept = getOpenFolder() != null && !(homeWindow && layer.downClosesHomeFolder(x, y))`
  passed to `mayStart`; at DOWN on the home window an open item menu does not make it busy (this down closes it).
  `busy()` at MOVE stays as is. Update the Javadoc of `HomeGesture`/`HomeGestures` with the rule.
- Tests: extend `OutsideTapViewTest` (it already has `openFolder()` at 200..600) or `HomeWindowSwipeTest`: swipe up
  beside an open folder → `beginAllAppsDrag`; swipe down → status bar/notifications; on the folder → nothing;
  with an icon's menu open → same; while the name is edited → nothing.

### C. 3-dot folder menu (not started)

Find how the folder's 3-dot button shows its menu (probably not `ItemMenu` with `menuItem`; maybe a separate popup or
window) and make it follow D-168: a tap inside the folder closes only the menu; a tap beside both closes both and does
nothing else; gestures and long presses pass on — for the home folder (`Folder`) and the drawer folder
(`DrawerFolder`, `FolderOverlayWindow`).

### D. Status bar flicker when the drawer closes (not started)

Auto-hide off; the colours after a reboot are fixed. Look at the drawer overlay window's removal
(`DrawerOverlay`'s frame removeView) and `StatusBarStyle` (raise/retire on a window's removal, refresh/sampling,
`StatusBarSurfaceWindows`). No new log: reason from the code and the 2026-12-19 21:24 "miganie" log if the owner
re-sends it.

## Then (F)

1. Full suite in the background (≈ 8 min, never two Gradle runs at once):
   `export ANDROID_HOME=/root/android-sdk; ./gradlew --offline :app:testSystemDebugUnitTest :app:compileStandardReleaseJavaWithJavac`.
   Known flake: `SettingsStatusBarViewTest.aSwipeFromTheEdgeBringsTheBarAndOneUpUnderItHidesIt` (KI-76).
2. Split into proper commits (`Startup: …`, `Gestures: …`, `Folders: …`, `Status bar: …`), push together, one CI run;
   read it with `gh api "repos/vasyl91/FYT-Launcher-Mod/actions/runs?branch=testBranch&per_page=3"`.
3. Docs commit: DECISIONS (wait for the lock screen's end; swipes beside a home folder; 3-dot menu; drawer flicker),
   KNOWN_ISSUES (KI-80, KI-81, KI-82, KI-31), ARCHITECTURE, PROJECT_STATE, README. **Delete this `handoff.md` in that
   commit.**
4. Polish report to the owner: what changed, what was not tested on a device, the status-bar release option (E).

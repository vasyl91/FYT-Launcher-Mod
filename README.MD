# Enhanced Car Launcher (for FYT 7870/7862/8581 and other Android devices)

It should work with all resolutions on Android 8 through 17 (see [Supported devices](#supported-devices)), as the system version (a system app) on a device whose firmware has its platform key (FYT 7862/8581 units and some custom ROMs), or as the standard version (a user app) on any device.

The system version declares `android:sharedUserId="android.uid.system"`, so it runs as the system itself (uid 1000). Android accepts that only from an APK signed with the same platform key as the firmware, and this one is signed with the public AOSP test key, which FYT firmware is built with. A firmware signed with its own platform key refuses it (`INSTALL_FAILED_SHARED_USER_INCOMPATIBLE`), whatever its Android version and whether it is rooted or not: the check is the signature, not a permission root could grant. On such a unit, and on any other device, use the standard version (see [Versions and updates](#versions-and-updates)): it gets the privileges it needs from root through the [FYT VDHost](vdhost/README.md) Magisk module, or from Shizuku without root. The PiPs work in it as windows, and pinned PiP works on the FYT units except the 7870 (recognised by the chipset) as in the system version. It is not offered on the 7870.

The check is the key, not the brand: some custom ROMs (unofficial builds in particular) are made with the same public AOSP test key, and the system version installs there as a system app too. It then works as on an FYT unit wherever the system is all it needs (the PiPs, the Baseline Profile, the status bar swipe area, the boot autostart, the full logcat), while what only an FYT unit has (pinned PiP, radio, CAN bus, FYT's music and navigation sources, skins) stays off: the launcher sees it is not on one. A ROM signed with its own platform key would need the launcher built and signed with that key, which only the ROM's maintainer has. **No such build exists yet**: on these ROMs use the standard version.

Both versions are the same app (`com.android.launcher66`), but Android does not let an update change the shared user id: the system version has to be uninstalled before installing the standard one, and the other way round (this wipes the launcher's data).

IMPORTANT: Note that some FYT devices do not support pinned PiP on the main screen. On the 7870 (recognised by the chipset) the launcher does not offer it at all: every PiP is a window there. You can still use the launcher, but you'll have to turn off PiP in the launcher's settings (otherwise Google Maps will pop up every time you try to open the home page - if this happens, wipe the launcher's data or reinstall it).

[XDA Forums thread](https://xdaforums.com/t/reverse-engineered-launcher-for-fyt-7862-8581.4702542/)

Features:
- Up to four PiPs on a single screen or across multiple screens, depending on user preference.
- ConstraintLayout that adapts the launcher to any given resolution and orientation.
- Universal music widget with a favorite button (requires Notification Listener permission) that works with most music players (including the stock one).
- Launcher creator allowing the launcher's layout to be adjusted to user preferences. All layout elements except the horizontal bar (optional auto-hide) can be turned off. Users can also specify which screen should be the main screen.
- Enabled widgets, shortcuts and folders on the home screen, with customizable grid and extra pages.
- Horizontal bar with optional music, album cover, date, weather and app list.
- Optional auto-hide horizontal bar, opened by swipe or handle tap.
- Horizontal and vertical bars can be positioned on any screen edge and displayed on every page.
- Adjustable bar size and number of app icons.
- Customizable order of horizontal bar elements, separately for portrait and landscape mode.
- Skins for widgets, the bars and the fuel stats window: a picture or a color of your own with its transparency, and a text and button color from a color picker.
- Optional floating buttons for quickly switching apps between PiPs.
- **Swipe detection for status bar** (system app only) switches home pages with a sideways swipe. Use the bottom center of an always visible bar or the full width of the top edge when the bar is hidden.
- Live fuel stats (requires Accessibility Service permission), with the option to display them on the main screen and in chosen apps, at a screen position specified by the user.
- Night Mode that determines sunrise and sunset based on location (also allows the user to manually adjust sunrise/sunset times, and set the wallpaper and brightness for day/night mode). 
- App drawer that scrolls vertically by default, with a letter bar and bubble, an optional search bar, a grid of your own (rows and columns), its own text size and color, and tabs you make yourself (the apps of a tab, apps hidden everywhere, tabs above or below the apps, a swipe between tabs).
- Notification badges with the number of notifications on the icons of the home screen and the drawer (requires Notification Listener permission): corner, size (15-35 % of the icon), corner radius, outline and colors of your own, separate for the home screen, the drawer and the bars.
- A menu at a long press on an icon, a shortcut, a widget or a folder of the home screen: remove it, open the app's widgets or its app info, and see the app's newest notifications; a tap on one shows all of them, to open or swipe away.
- Gestures on the home screen: swipe up opens the app drawer, swipe down opens the notifications (quick settings on an FYT unit), and a double tap on an empty place does nothing, locks the screen or turns it off.
- Widgets that you place and size freely, independent of the grid, and may let lie over icons and other widgets; the drawer's widgets as a list of apps with a search; folders with a background of their own and, if you choose, the home screen's grid, icons and names inside.
- One accent color for the whole of the settings (the thumbs of the switches, the checkboxes, the sliders, the headings), a color for the names under the icons, and "Stock layout", which turns off everything the layout creator sets.
- Settings fragment with useful tweaks, with a text size of its own (70-150 %).
- Improved cold start (on some devices this [Magisk module](https://github.com/vasyl91/FYT-improved-cold-start/releases/latest) might make it even faster).
- Baseline profile implementation.
- Versatile logcat (best performance with system apps, root access or Shizuku).
- New icon for the launcher and its settings, with a settings icon in the app drawer.
- "Update" feature allowing users to easily update the launcher from its settings.

---

**Installation:**

For the first installation, download `installer.zip`, unpack it onto a FAT32-formatted USB flash drive, then connect the drive to your unit's USB port and wait - installation should start after a few seconds. Once installed, you can dirty-install updates (also via the built-in updater) or debug versions without using the USB drive again.

If installation doesn't start automatically, please try other USB ports. If it still doesn't start regardless of the USB port, it means either your device is not an FYT device, or it is an FYT device but runs Android 12 or higher (some brands don't allow installing apps via scripts from a USB drive).

This method installs the system version as a privileged system app, in place of the stock launcher: install it this way the first time. Where the script cannot run, or the firmware refuses the system version (see above), install the standard version like any other APK and give it root with the [FYT VDHost](vdhost/README.md) Magisk module or start Shizuku.

<a id="supported-devices"></a>**Supported devices:**

| Android | Installed as | Privileges from | Multiple PiPs | Tested |
|---|---|---|---|---|
| 8–9 | system version | the system (uid 1000) | ✅ Android's ActivityView | ➖ |
| 10 | system version | the system (uid 1000) | ✅ Android's ActivityView | ✅ FYT unit 7862, 2000x1200 |
| 11–17 | system version | the system (uid 1000) | ✅ the launcher's own virtual displays | ➖ |
| 8–10 | standard version | root ([FYT VDHost](vdhost/README.md) module) or Shizuku | ✅ virtual displays through the module or Shizuku | ➖ |
| 11–17 | standard version | root ([FYT VDHost](vdhost/README.md) module) | ✅ virtual displays through the module | ✅ Android 14, Xiaomi Redmi Note 8T |
| 11–17 | standard version | Shizuku | ✅ virtual displays through Shizuku ¹ | ✅ Android 13, FYT unit 7870<br>✅ Android 16 and Android 17, Samsung Galaxy A55 |
| 8–17 | standard version | none | ❌ | ➖ |
| 8–17 | system version on a non-FYT ROM made with the AOSP test key | the system (uid 1000) | ✅ as the system version on the same Android | ➖ |

Pinned PiP works only on FYT units, with the 7870 being the only known exception.

¹ Apps that protect their content (`FLAG_SECURE`: video streaming, banking) may show black in a PiP. The PiPs are available once Shizuku has started. If you need Shizuku, [Shizuku Next](https://github.com/rushiranpise/Shizuku-Next/releases/latest) is recommended: on most devices its server starts right after a boot when its "Start without Wi-Fi" option is available and enabled.

**What the standard version gets from root or Shizuku.** Besides the PiPs, the Baseline Profile compilation, the full logcat, the boot autostart and the foreground app (see [FYT VDHost](vdhost/README.md)), a host that speaks protocol 3 (the module built from this version; Shizuku has it built in) also grants the launcher four permissions without the trip to Settings: drawing over other apps, notification access, installing unknown apps (for the built-in update) and, on Android 13 and later, access to all files (the system gives the picture of the wallpaper, for the background selectors and the night mode, only with it), next to WRITE_SETTINGS. Without a host the launcher opens the screen of each in Settings. It is tried first; the Settings screen is still what you get where no host is there or the module is older. Not done on purpose: the swipe area on the status bar (it needs a system window type in the launcher's own process), the input monitor of the touches (it would need a monitor in the host and a way to pass the events on), FYT's skins in the standard version (possible without a permission by installing the factory before AppCompat, but with a risk for the inflation of AppCompat views: a brief of its own) and the checks of the foreground tasks of Spotify through the host (little to gain).

Without system privileges, root or Shizuku the launcher itself works everywhere; what needs them (the multiple PiPs, the status bar swipe area, the boot autostart, the full logcat) is hidden or does nothing.

---

**Google Maps bug**

Most FYT ROMs offer two ways of displaying apps on the launcher's screen. The most common one is "pinned Picture-in-Picture mode," with all its consequences for the app's UI behavior - in Google Maps' case, this switches the layout to minimal. This method doesn't provide the entry points needed to maintain a "full screen UI" for apps that support PiP mode.
The only reliable way I've found to prevent Google Maps from switching to its minimal UI requires root, LSPosed, and this [LSPosed module](https://github.com/vasyl91/Full-Interface-PiP/releases/latest). It successfully forces the app to keep its full UI inside FYT's Picture-in-Picture mode (remember to select Google Maps in the LSPosed "Enable module" section).
Check out this [XDA thread](https://xdaforums.com/t/kernel-fyt-7862-s-8581-optimized-root-prepared-magisk-edition.4610985/) if you want to root your device. Always make a full backup (AllAppUpdate.bin, config.txt, etc.) before flashing anything!

The second method displays apps in windowed mode as they normally appear: through Android's hidden ActivityView class (system version on Android 8–10), otherwise through the launcher's own virtual displays (requires root access or Shizuku). This doesn't affect the layout and needs no root in the system version. The multiple-PiP feature uses this method.


![](https://github.com/vasyl91/FYT-Launcher-Mod/blob/main/images/example_creator.gif)

![](https://github.com/vasyl91/FYT-Launcher-Mod/blob/main/images/switch_buttons.gif)

---

**Gallery:**

<details>

[<img src="./images/1.png" width="50%">](./images/1.png) [<img src="./images/2.png" width="50%">](./images/2.png)
[<img src="./images/4.png" width="50%">](./images/4.png) [<img src="./images/5.png" width="50%">](./images/5.png)
[<img src="./images/6.png" width="50%">](./images/6.png) [<img src="./images/7.png" width="50%">](./images/7.png)
[<img src="./images/8.png" width="50%">](./images/8.png) [<img src="./images/9.png" width="50%">](./images/9.png)
[<img src="./images/s1.png" width="50%">](./images/s1.png) [<img src="./images/s2.png" width="50%">](./images/s2.png)
[<img src="./images/s3.png" width="50%">](./images/s3.png) [<img src="./images/s4.png" width="50%">](./images/s4.png)
[<img src="./images/s5.png" width="50%">](./images/s5.png) [<img src="./images/s6.png" width="50%">](./images/s6.png)
[<img src="./images/s7.png" width="50%">](./images/s7.png) [<img src="./images/s8.png" width="50%">](./images/s8.png)
[<img src="./images/v1.png" width="50%">](./images/v1.png) [<img src="./images/v2.png" width="50%">](./images/v2.png)
[<img src="./images/v3.png" width="50%">](./images/v3.png) [<img src="./images/v4.png" width="50%">](./images/v4.png)
[<img src="./images/v5.png" width="50%">](./images/v5.png) [<img src="./images/v6.png" width="50%">](./images/v6.png)
[<img src="./images/v7.png" width="50%">](./images/v7.png) [<img src="./images/v8.png" width="50%">](./images/v8.png)

</details>

**Music widget:**

**Position slider.** The large music widget has a position slider on every unit. Where the player lets the launcher move in the track (an app with a media session that allows it, such as most streaming apps, or USB and local music on the 7870), the slider has a knob and you can drag it. Where it does not, the slider only shows where the track is, playing or paused. Where there is no position at all (a live stream on YouTube, a source that gives no length), the slider stays empty. FYT's own music app on the 7862 (`com.syu.music`) has no way of being moved in the track, so its slider only shows the position. The slider is in the text and button color of the bar, lies on the line of the widget's other texts, and has its own touches: a finger on it moves the knob and never turns the page, and the area it answers to is larger than the line you see.

On the 7870, where the radio, USB music, Bluetooth audio and the online radio are all `com.syu.media`, the widget shows the cover of each: the online radio's station icon (read from the icon pack `/odm/app/cabinet.data`), the FM station's logo from the folder `radio_logo` (the list `content://com.syu.radio/local_assert`, the same one `com.syu.media` shows; a station without a logo gets the picture the app shows for it, the same one every time) and the cover of the song the phone plays over Bluetooth (the file the Bluetooth app writes, taken 1.5-6 s after the song changes). The files are read directly (that works in both versions on the 7870), otherwise through root or Shizuku (see the [FYT VDHost](vdhost/README.md) module, protocol 3). The cover of a USB or local file is read as `com.syu.media` reads it, so FLAC, M4A and PNG covers show too, and the cover stays while the music is paused and when the widget is built again. On the 7870 you can drag the position slider (see below) for USB and local music; for Bluetooth audio and online radio it only shows the position. Cover files of the radio follow the rules of `com.syu.media`: `<Name>_<frequency>.png`, the name without `_`, `.png` in lower case, the frequency without the dot (`90.40` is 9040).

**Hearts of `com.syu.media` (7870).** The heart you press in the widget for USB music or an online radio station is written to the library of `com.syu.media`, and the heart is right in the widget at once. `com.syu.media` has no way of being told, so its own screen shows the change only after it reloads its library (for example after a restart, or after you press any heart in it); the first time you press a heart the launcher says so. The other way works: a heart pressed in `com.syu.media` reaches the widget within 5 seconds. The heart of an **FM** station shows what `com.syu.media` has for it, but the app's list of stations is read-only for other apps, so the heart in the widget is greyed out and a press changes nothing (tapping the widget itself still opens the radio page). The heart of Bluetooth audio stays grey. `com.syu.music` (7862/8581) works as it always did.

<details>

![](https://github.com/vasyl91/FYT-Launcher-Mod/blob/main/images/example_music.gif)

</details>

---

**App drawer, badges, gestures and widgets (round 28):**

Everything here that belongs to the layout creator is off with "Stock layout" (and comes back with the creator). Since 2026-12-14 the notification badges are off with "Stock layout" too, and their row is hidden (see below).

- **App drawer** (settings: "App drawer", under "Bars"). Rows and columns (the grid of the drawer, separate for portrait and landscape), the size and the color of the names under the icons, a search bar above the apps (it searches the tab you are in, ignores capitals and accents, and is emptied when the drawer closes), and the scrolling direction: vertical (the default, with a bar of letters at the right edge that shows the letter under your finger) or horizontal pages as before.
- **Tabs** ("App drawer": "Tabs"). The list has the main tab, which cannot be deleted, and the tabs you add with the plus button; drag a tab by its handle to put it elsewhere (the main tab too, since round 32), use the bin to delete it (its apps return to the main tab unless they are in another tab) and the gear to rename it, to keep its apps in the main tab as well, and to choose its apps ("Select apps"). For the main tab the gear offers "Hide apps": an app that is hidden is in no tab of the drawer ("Show hidden apps" in the menu of the list shows them again, on the lists only). "Apps in several tabs" says whether an app may be in all the tabs, in all but the main tab, or in one. "Tab bar placement" puts the strip above or below the apps. The drawer opens on the first tab of the list; "Always open the main tab", under "Tab bar placement", opens it on the main tab instead (round 33). With two tabs or more the drawer shows the strip: two tabs fit side by side in portrait and four in landscape, more scroll; a tap selects a tab, a tap on the selected one opens its gear's dialog, and a swipe sideways on the list changes the tab (with horizontal pages, a drag past the last page does).
- **Notification badges** (the "Notification badges" screen of the launcher's settings). A number on the icons of the home screen and of the drawer; where it sits, its size, the radius of its corners (from a square to a circle), its color (the accent until you choose one) and a thin outline; a preview shows each change. The launcher must have the Notification Listener permission.
- **Gestures** (creator, "Home screen layout": "Gestures and input"; the page and its other gestures are described under 2026-12-23 below). Swipes up and down work across the home screen, including widgets and both bars. A scrollable list keeps gestures in directions it can still scroll. PiP and the music position slider keep their own touches. A double tap counts on empty space only. Locking the screen needs "Allow screen lock" in "Screen lock method" and the launcher's accessibility service or device administrator. On an FYT unit "Turn off screen" uses the stock black screen tile. The system turns the screen back on with its own double tap. "Double tap to wake" on the page "Screen lock method" lets a double tap turn a switched-off screen on where the device supports it.
- **Widgets and folders** (creator: "Home screen layout"). "Freeform widgets" (called "Free widget placement" in round 28) keeps a widget where you put it and the size you give it; "Allow widgets to overlap" lets widgets lie over icons and other widgets (turning it off asks, and puts the widgets that overlap on the grid again). "Folders" is a page of its own: see 2026-12-23 below. Round 29 changed how these behave: see below.
- **Colors** ("Set global theme color", "Icon text color"). The accent is used by the switches, the checkboxes, the sliders and the headings of the settings and its dialogs; the names under the icons of the home screen, the folders and the bars can have a color of their own (white by default).

**Round 29 (2026-11-27):**

- **Settings text size** (the very top of "Layout"). A slider from 70 to 150 %, in steps of 10, taken when you lift your finger; the settings are drawn again at the place you were. It is for the settings and their dialogs, the color picker and the lists of apps; the layout creator's screens with the rectangles and the toasts keep the system's size. Every title and summary wraps and stays whole, and the buttons of the PiP and widget rows grow when their text no longer fits.
- **Notification badges: "Size"** is now a slider of 15-35 % of the icon (25 % by default), measured on the part of the icon you see, not on its transparent border; the number takes 85 % of the badge, and a wider number makes the badge grow from its corner towards the middle of the icon. The old choice of three sizes is gone, so a size chosen there is not taken over.
- **"Display horizontal bar"** (creator: "Bars"). Off, the horizontal bar is gone from every page and from its window, and the home screen's grid gets its room; the rows of the bar are hidden. Without the bar (or with its button hidden, below) a swipe up is the way to the app drawer, so that switch is locked on.
- **"Hide the app drawer button"** (under "Display horizontal bar") and **"Hide the music widget"** (in "Widget horizontal bar"): the other elements share the room. A bar with nothing left on it turns "Display horizontal bar" off, and the launcher says so.
- **Freeform widgets.** A widget lands exactly where you let it go, not on the nearest cells; without "Allow widgets to overlap" it goes to the nearest free place instead. The frame of a resize stays round the widget: where the widget cannot grow, the frame does not either. A widget you add gets its frame at once.
- **"Allow widgets to overlap".** Dragging a widget no longer pushes icons or other widgets aside, and nothing moves back and forth while you drag; the widget lands where you let it go. A widget let go over a PiP is moved just off it, the shortest way, inside the page. A widget added from the list still lands on cells.
- **Widgets in the drawer** are a list of the apps that have widgets or shortcuts, with a search field ("Search widgets") and the letter bar: a tap opens an app's row (and closes the one open), its widgets lie one under another and its shortcuts in rows of six; a long press drags one to the home screen as before (round 30 changed its look: see below).
- **App drawer.** Icons drag from the vertical list to the home screen every time, not only the first; the letter bar moves smoothly with the list and is hidden when there is nothing to scroll; the search bar, the tabs and the apps are evenly spaced (8 dp), with the tabs above or below; after a swipe to another tab its apps show at once.
- **Tabs: "Keep apps in main app tab"** is offered only where it matters. With "Allow in all tabs" every app is also in the main tab. With "Allow in all tabs except the main tab" or "Do not allow", the apps of a tab leave the main tab unless that tab keeps them there; the summary of "Apps in several tabs" names the tabs that do. The tab creator's handles and buttons are larger, and its dialogs come back after the screen turns.
- **Folders with "Follow home screen grid inside folders"** show the icons at the size of the home screen's, with its text size, text color and shadow.
- **Fuel statistics: "Estimate below the car's threshold"** (off by default). Where the car gives no consumption at low speed, the launcher used to show one learned from the car's own values (marked ~); now it does so only with this switch on, otherwise it shows the car's value or nothing.
- **Gestures.** A swipe starts only from a clear move before the long press, so a long press and then a move is no swipe; the drawer opens while the finger is still moving, as soon as the swipe is long enough.
- **Theme color** reaches the "Page", "Adjust" and "Reset" buttons of the PiP and widget rows too, and rows that are off look dimmed like the others. A liked song's heart keeps its own red.
- **Start after a restart** (debug builds, with the screen still locked): when you unlock, the launcher closes and the system starts the home screen you chose, instead of recreating itself.
- **On the 7862,** the keyboard opened from an app in a PiP comes up above the vertical and the horizontal bars.
- **Memory.** The background selector decodes the wallpaper no bigger than the screen, the widget previews are kept in a cache counted in bytes that is emptied when the system asks for memory, and the horizontal pages of the drawer get their icons only when they are shown.

**Round 30 (2026-11-27):**

- **Widgets in the drawer's list** are shown as themselves, without the old card round them: each preview as large as it is drawn, with its name, its size in cells and its description (Android 12 and later) under it, centred; a shortcut with its icon, its name and "Shortcut" in the accent colour. An app's row says "1 widget, 3 shortcuts", in the forms of your language. The rows are a little narrower than the search field (90 %) and centred under it. A crash of the list while previews were loading is fixed.
- **Freeform widgets and "Allow widgets to overlap":** a widget is drawn exactly in its frame, lands where you let it go and keeps its size; the resize frame stays on the widget, and a tap beside it no longer moves the widget. A widget placed freely before this round may look a little larger or smaller once, until you resize it.
- **"Hide the app drawer button"** works with the bar on every page and with the auto-hide bar too, and looks like the bar's other switches.
- **"Display horizontal bar" off** leaves nothing of the bar: no apps list, and the vertical bar has the whole height on every page.
- **App drawer:** with horizontal pages and tabs, a swipe from one tab to the next slides like a swipe between pages, and a tap on a tab slides to it; the apps have a gap at the top of the screen; the letter bar is as thick on every screen (wider on the 7862).
- **Settings:** the titles of the categories are in their own colour again; in landscape the background selector, the color picker and the lists of apps are one size (0.7 of the width, 0.9 of the height), in portrait all as wide as the background selector; the text of the dialogs is as large as the settings' own.

**Round 31 (2026-11-28):**

- **Music widget: "Only the known title and artist"** (settings, "Music Widget" / "Other", off by default): a title or artist the player does not send is left out instead of "Song" / "Artist"; a single text stands on one centred line.
- **Radio (7862 and 7870):** the first line of the widget is the station's RDS name (PS), the second its RDS text (RT); without a text, the frequency or the band as before. **"Programme type of the radio"** (same place, off by default) puts the station's RDS programme type before it: "Rock M · …". The names are those of the unit's radio app.
- **Widgets in the drawer's list:** the list scrolls smoothly past an open app and its previews stay when you scroll back; the arrow of a row is a small picture turned when the row opens; shortcuts stand three in a row in portrait and six in landscape, centred, their icons whole; a widget or shortcut dropped on the home screen closes its app's row.
- **App drawer tabs:** the tab is marked as soon as you lift the finger after a swipe, and a tap on a tab shows its first page at once.
- **"Allow widgets to overlap":** after a return from the settings the widgets are where you left them and the icons under them stay; no picture of the widget is left on the grid when its drag begins.
- **Vertical bar:** it keeps its icons while the drawer comes up from a swipe.
- **Notification badges** stand a tenth of their height past the icon's edges.

**Round 32 (2026-12-02):**

- **Widths of the horizontal bar's elements:** hiding or showing an element, or "Restore defaults", in one orientation leaves the other orientation's widths filling the bar exactly, so the last element no longer runs past its end; a width is stored when you lift your finger. "Stock layout" also covers the switch that hides the date in portrait.
- **Widgets in the drawer's list:** an app's row opens where you tapped it instead of jumping to the top, its previews stay when you scroll away and back, and the scroll thumb no longer jumps while an app is open.
- **App drawer:** the vertical bar is gone as soon as the drawer is in; the drawer does less work before it slides in; the **Apps tab** can be dragged to any place in the list of tabs like the others (it still cannot be deleted). The search field, the tab strip and the gaps between them are measured from one unit, the longer side of the screen: a phone in portrait looks as before, and on a unit like the 7862 the search field is larger and the tab strip lower.
- **Recent apps** opens from the page you are on: the home screen no longer moves to its first page.
- **Auto-hide bar** with the vertical bar: one arrow shows the hidden horizontal bar, not two.
- **Dragging** an icon or a widget shows one picture of it, also when you move fast.
- **Keyboard (Android 12 and later):** the hidden bars no longer cover the keys, so the keys under them answer and the system's warning about delayed touches should not appear.
- **Music widget on the bar:** the unplayed part of the position slider is greyer than the played part.
- **Week day on the bar** is as large as its line allows (it stayed small on the 7862), and it no longer slows the launcher down after hours with other apps in front.
- **Notification badges** are drawn whole on every view: where the icon reaches the edge of its view, the badge moves just inside; the preview in the settings has room round its icon for the whole badge.
- **Log:** every 30 minutes one "Health:" line with the launcher's memory, threads and caches, to find what grows when it gets slower.

**Round 33 (2026-12-03):**

- **App drawer:** it opens on the first tab of the list; "Always open the main tab" ("Tabs", under "Tab bar placement", off by default) opens it on the main tab, as before. The vertical bar fades out as the drawer comes in, instead of staying over it for a moment.
- **Widgets in the drawer's list:** an app's row opens and closes without rows flying in from the top.
- **Auto-hide bar** with the vertical bar: one collapsed bar and one arrow on the first page, also while you swipe between pages and after you come back; the date is hidden with the rest of the bar in portrait too. The bar you pull out, its handle and the area round the handle lie above everything of the launcher, the vertical bar and the PiPs included (a PiP the FYT system pins stays above).
- **"Order of the bar's elements":** the summary names only the elements you see (no hidden app drawer button); the check boxes are larger, 55 % of the handle.
- **Tabs:** the handles are as large as the order screen's, and the bin and the gear as high as the handle.
- **Music widget:** a liked song's heart has its outline in the colour of "Widget text and button color" or "Horizontal bar text and button color"; its inside stays red.
- **"Fit the apps to their icons"** packs the icons of the bar's list as close as icons may stand and makes the list as wide as they are, also when it shows all it has room for; the room goes to the music widget, or, without it, to the date and the weather. The row is shown only while the bar shows apps.
- **Music options of the bar** ("Hide the album cover", "Buttons beside the title", "Buttons in one line", "Title and artist arrangement") are shown only while the bar shows the music widget.

**Round 34 (2026-12-03):**

- **"Order of the bar's elements":** the "Default" question is dark with white text like the other dialogs of the settings (it was white on white on the 7862); a tap anywhere in a finger-sized area round a check box ticks it.
- **Floating buttons** can be moved down to the screen's bottom edge, or, where a navigation bar is visible, to its top edge (they stopped above the bottom on the 7862 and went onto the bar on the A55). The same holds for a navigation bar at the side.
- **App drawer:** on large car screens such as the 7862 the search bar and the tabs are a fifth smaller (a phone like the A55 keeps its sizes); the names of the icons stay clear of the letter bar, with the same room on both sides of the grid; a row is never lower than an icon with its name and a gap below it, so where "Rows" leaves too little room (as on the 7862) fewer rows are in view and the list scrolls further.

**Round 35 (2026-12-03):**

- **A menu at a long press** on an icon, a shortcut, a widget or a folder of the home screen. Its arrow points at what you hold; it opens above, below, right or left of it, wherever it fits first, lined up with the grid and clear of the system bars. It is half the screen wide in portrait and a quarter in landscape; when it is higher than half the screen, it scrolls.
  - Move the finger and the menu closes: you drag the item as before. Lift the finger without moving and the menu stays (a widget also shows its resize frame, as before). A tap outside the menu or Back closes it.
  - **Remove** takes the item off the home screen; it does not uninstall the app.
  - **Widgets** opens the drawer's widget list with the app's row open at the top. It is shown when the app has widgets or shortcuts in that list (in the first seconds after a start it may not be shown yet).
  - **App info** opens the system's page of the app. There is none for a folder or for the launcher itself.
- **The app's notifications in the menu:** below the actions, "Notifications: N" (the badge's number) and the two newest notifications. A tap on one opens a dialog with all of the app's notifications: its name on top, "Clear" at the bottom.
  - A tap on a notification opens it as in the system's panel, and the dialog closes.
  - A swipe to the right takes one away; one that cannot be cleared (an ongoing one) does not move.
  - "Clear" takes away all that can be cleared.
  - The list follows new and removed notifications while the dialog is open.
  - Nothing is asked for: without the Notification Listener permission there is no section.
- **"Notifications in popup menu"** (the "Notification badges" screen, the last row, on by default) shows or hides that section. With the badges off there is no section, and the row is dimmed with the other badge rows. A folder's menu has no section.

**Round 36 (2026-12-10):**

- **App drawer:** opening it, by the button or a swipe up, no longer shrinks and fades the home screen first: the home screen is gone at once and the drawer comes in. Closing it with a swipe down brings the home screen back as the drawer slides away (the pages and the bars come into view with the slide, not all at its start).
- **PiPs and the drawer:** a PiP no longer comes up over the drawer when the drawer is opened soon after the home screen appears, and the PiPs come back right after the drawer is closed, also after a swipe down (before, they sometimes did not come back).
- **"Stock layout"** uses none of the creator's settings: with "Auto-hide horizontal bar" left on in the creator, the stock bar shows its apps again.
- **Folders:** while you edit a folder's name, dragging an icon inside the folder keeps the keyboard; an open folder no longer comes back over the screen after you opened an app from it during a gesture.
- **Notification badges:** an offset above 25 % works on the home screen's icons and folders too; the bars' "Show notification badges" switches act at once, and a bar's icon no longer keeps another app's badge.
- **Fixes:** the icons of the home screen and the drawer are drawn once per frame (they were drawn two or three times); a crash of the 7862 when the launcher started very early in the boot; a memory leak of the CAN bus service.

**Round 37 (2026-12-10):**

- **PiPs and the drawer:** the PiPs come back after every close of the drawer also after you returned from the settings, and opening the drawer again while it still slides away no longer lets a PiP come up over it.
- **App drawer, horizontal scrolling:** a swipe up or down no longer moves the pages sideways. A swipe down closes the drawer, a swipe to the side changes the page (and the tab after the last page), as in the vertical direction.
- **Folders:** an app opened from a folder no longer opens under the folder: the folder goes at once.
- **App drawer, notification badges:** the badges of the top row are no longer cut, in both scrolling directions. They are drawn above everything in the drawer, so a badge may stand over the name above it, the tabs or the search bar. In the vertical direction the list starts a little lower, to give the top row's badges room (not with the badges off).

**2026-12-14:**

- **"Restart launcher"** asks first. After OK the launcher's process ends and starts again, as after a reboot, so the PiPs come back too.
- **"Not set as default":** while another app is the home app, a row with a red frame above "Layout" says so; a tap opens the system's choice of the home app, and the row is gone when you come back with the launcher chosen.
- **Grid preview:** the icons of the apps in your drawer, instead of a few repeated ones.
- **Icon shape:** the icon takes the shape you choose, instead of being cut out of the round or square icon it had; a small logo sits on a shape in a color that matches it. Two new switches, "Apply for horizontal bar" and "Apply for vertical bar", give the bars' icons the shape as well. The pictures you choose in "Edit shortcut" take the shape too.
- **Reshape legacy icons** (in "Icon appearance", on by default): with it on, every icon takes the shape; with it off, an app's old-style (non-adaptive) icon is drawn as it is, and only adaptive icons take the shape.
- **Edit shortcut:** the "Notification badges" rows are in line with the rows above and its heading follows "Set global theme color"; "Done" is a button at the right in that color. Saving a new name or picture changes only that shortcut, without the other icons flashing. The app drawer's long-press menu has "Edit shortcut" too; a drawer app keeps its own name and picture, apart from its shortcuts on the home screen.
- **Statistics window with "Infinite scroll":** it follows its page from the last page to the first and back, as between the other pages.
- **"Stock layout"** gets the basic look only: "Icon appearance", "Popup menu", "Notification badges" and "Own OpenWeather API key" are hidden and not used (plain icons, the default popup menu, no badges, the built-in weather key), and neither are the names and pictures chosen in "Edit shortcut" (the item menu has no "Edit shortcut" then). Your choices are kept and come back with "User layout".
- **System bars:** with "Show notification bar" off the home screen takes the whole screen; the first swipe down from the top brings the status bar, the second one the notifications. The bar goes again after the time set with the slider under the switch (3 to 15 seconds, 3 by default), and the swipe that brings it no longer opens the app it starts on. "Transparent navigation bar" now works on a navigation bar with buttons (a gesture bar is transparent anyway).
- **Vertical bar on every page** with the horizontal bar on the first page only and "Infinite scroll": from the last page to the first the vertical bar gives the corner back smoothly, as from the second page to the first.
- **Edit shortcut, "Gallery app":** each app is shown once (Files was there twice).
- **Settings:** "Icon theme" and the popup menu's "Corner radius" start in line with the rows around them.
- **FYT units:** "Icon appearance", "Popup menu", the grids, "System bars", "Edit shortcut" and the popup menu of a long press are the size of the other settings again (they were much larger on a 2000x1200 screen). The popup menu's text is no larger than the text of the settings; on a 2000x1200 screen (on any device) it is a third larger than that.
- **The hidden status bar** (with "Show notification bar" off): a swipe down set to "Expand notifications" brings the bar first and the notifications with the next swipe. Under the shown bar, about two bars high, a swipe up hides it at once and a swipe down opens the notifications; taps and other gestures there work as before. On supported FYT units a swipe up over the bar itself hides it too. The settings hide the bar as well, so their pages and the screen creator have the whole height, and the home screen's horizontal bar is then as high as in the creator, so that the creator's rectangles line up with the home screen. The bar a swipe brings stays for the time set, also when the launcher comes back in the meantime or a pinned picture-in-picture window holds the focus. "System bars" has two parts, "Status bar" and "Navigation bar".
- **"Screen lock"** (an action of the gestures) comes with a warning before it is allowed, because on a device without physical buttons the screen may not come on again after a lock. "Allow screen lock" at the top of "Screen lock method" turns it off again: "Accessibility" and "Device administrator" are greyed then, and no gesture locks the screen.
- **"Double tap to wake"** (in "Screen lock method", which the gear beside "Screen lock" opens in the list of actions): a double tap turns the screen on while it is off; a PIN or fingerprint is still asked for. It uses Android's own setting, so it works only where the device supports it (otherwise the row is greyed). The FYT 7862 and Samsung phones do not: their Android does not wake on this setting. A Samsung phone has its own switch, "Double tap to turn on screen" in its settings (Advanced features, Motions and gestures). The launcher changes the setting with its own permission, root or Shizuku; without them, a tap on the row opens a page to grant the permission for good (with Shizuku, root, or an ADB command from a computer). On FYT units it is on by default; elsewhere only you turn it on, and turning it off puts back the value from before.

**2026-12-15:**

- **The hidden status bar over a picture-in-picture window:** the swipes under the shown bar (up hides it, down opens the notifications) work over a picture-in-picture window too, as the Auto-hide handle does; a tap in that window works as before.
- **Back from an app that shows the status bar,** the bar you hide goes at once.
- **The status bar follows your finger** (Android 11 and later, with "Show notification bar" off): it comes down and goes up as fast as your finger moves, back and forth in one touch, and finishes the move when you lift the finger. On Android 10 the system's animation stays.
- **The app drawer follows your finger:** a swipe up brings it up under your finger, and a swipe down with the list at the top takes it down; move the finger back without lifting it and the drawer goes back to where it was, still open on the same tab. When you lift the finger it finishes the move smoothly. A quick flick works as before.

**2026-12-15, later:**

- **Status bar appearance.** In **System bars**, choose **Transparent**, **System default** or **Match theme**. The system default may also be transparent. **Match theme** blends a small amount of the theme accent with the background beneath an always visible bar. A bar revealed by a swipe matches the 12 dp strip just below it. Home and settings each use their own content. Visible PiP panels contribute in proportion to the area they cover in the sampled region when the launcher can read their pixels.
- **Icon and text color** can be light, dark or automatic. Automatic uses the system background or wallpaper for the system default and the opaque blend for **Match theme**. With **Transparent**, it checks the area behind the clock and indicators, including readable PiP panels hosted by the launcher. Protected content and separate system tasks can be unavailable. The launcher processes the small color samples in memory and discards them.
- **Temporary status bar.** Pull down to reveal it and reverse the same gesture to hide it. The timer ends early when you change pages or launcher views, or when the drawer reaches the top.
- **App drawer gestures.** Drag up on the home screen, a widget or either bar to open the drawer. Swipe down to reverse the opening immediately, even while the drawer is still sliding into place. Once open, drag down with the list at the top to close it. Drag past half the screen and release to complete either move. At halfway or less it returns to where it started. A quick flick finishes in its final direction, even over a short distance. Back, Home and the drawer button retain their usual behavior.
- **Wallpaper and PiP.** The app list slides over a stationary wallpaper. Both fade from 10% opacity at the start to full opacity halfway up. The top corners become square at the top of the screen. A solid color blends into the real background when the wallpaper is live or unavailable. The home screen and ordinary PiP panels dim together, reaching 40% brightness at full travel. They stay active while you hold the drawer and return under it as it starts to close. A pinned FYT PiP leaves at the start of opening and returns after closing.
- **Hidden status bar.** Swipe down anywhere along the top edge, including over a PiP panel. When the bar appears, swipe up within two bar heights below it to hide it or down to open notifications. Taps and long presses still reach the window underneath. With the system app’s swipe detector enabled, a horizontal swipe anywhere in the hidden bar’s full-width strip changes pages.

**2026-12-16**

- **Home icons** is the last option in **Home screen layout**. **Drawer icons** is the last option in **App drawer**. Each has its own icon pack, shape, legacy icon setting, label size and label color. Both start with your previous settings.
- In **Icon theme**, choose **System icons**, **Marshmallow**, **Themed icons / Material You** or **Material You without an icon pack** (2026-12-25). **Themed icons / Material You** lets you preview and choose an installed pack. If you have none installed, it opens Google Play. Apps without a matching icon use their own monochrome layer when available, or their usual icon, unless you turn on **Icons for apps missing from the pack** (2026-12-25).
- In **Home icons**, enable **Apply for horizontal bar** or **Apply for vertical bar** to use the home theme and shape on that bar.

**2026-12-19**

- **Edit shortcut, "Default"** (bottom left, away from "Done"): after a dialog that says what it does, it removes the name and picture you set there; the shortcut shows the app's own name and the icon theme again, and the editor closes. It is grey while nothing is set.
- **The bars' long-press menu** has the actions you check under **Popup menu** > **Actions** > **Home** (Uninstall, Store, Close, Relaunch, Save), on the horizontal and the vertical bar. A tap outside a bar's menu only closes it: it no longer opens what is under your finger. A swipe or a long press outside it closes it and works as usual.
- **A folder's "Edit"** (the three dots of a folder on the home screen) opens the folder's settings alone: the rest of the list is dark and cannot be changed, and the list does not scroll. Back closes the settings.
- **A widget's resize frame** stays while you touch inside it, so you can still drag or resize the widget. A tap outside it only hides the frame; a swipe or a long press outside it hides the frame and works as usual (the pages move, the app drawer opens). A swipe that starts inside the frame and moves the pages or opens the drawer also hides it, and so does picking up an item.
- **The menu and the frame together** (after a long press on a widget): a tap inside the frame closes only the menu, a long press on the widget closes the menu and picks the widget up, and a tap beside both closes both and opens nothing. On the home screen, in the drawer and on both bars, only a single tap beside a menu does nothing else.
- **An open folder** (on the home screen or in the app drawer) works like the frame: a touch inside it stays in the folder; a tap beside it closes the folder and opens nothing; a swipe or a long press beside it closes the folder and works as usual (the pages move, the app drawer opens or closes). With an icon's menu or the three dots' menu open, a tap inside the folder closes only the menu, a long press on the icon closes the menu and picks the icon up, and a tap beside both closes both. While you edit the folder's name, a tap beside the text only ends the editing.
- **The status bar's colour** and the colour of its text and icons come once, when the home screen has loaded (at the latest after 15 s), with **Show notification bar** on and off; until then the bar keeps the system's look.

**2026-12-20**

- **After the SIM PIN** the debug launcher keeps the wallpaper visible while Android finishes dismissing the lock screen. This addresses a black flash seen on a Galaxy A55.
- **Swiping beside a home folder** closes it and uses the same gesture to open the app drawer or show the status bar or notifications, according to your settings. With the three-dot menu open on the home screen or in the drawer, tap inside the folder to dismiss just the menu or beside both to close both. Back closes the menu first.
- **With an always visible status bar** and a theme background, the drawer slides below the bar. Its colour still waits for the home screen to finish loading.

**2026-12-22**

- **Popup menu, "Size"** (above "Corner radius"): the menu of a long press from 70 to 150 % in steps of 5; 100 % is the size it had. The preview changes as you move the slider. It applies on the home screen, in the app drawer, on the bars and in a folder's own menu.
- **App drawer, "Return to the previous screen"** (the last row, on by default): Home closes the drawer and stays on the screen you opened it from, also after an app you started from the drawer. Press Home again for the start page. Off, Home always goes to the start page.
- **The status bar's place** (system version, Android 10 and later): a tap or a long press there reaches the icon, widget or PiP app that lies under it. Only the swipes that change the screens, and those that show a hidden bar, are taken. The first tap after the launcher starts may still be missed.
- **"Show notification bar"** on or off fits your widgets and PiPs to the room, as turning the bars on or off does. What you drew comes back when the room does.
- **Notification badges** count a download in progress, as the popup menu does.
- **"Own OpenWeather API key (optional)"** is now in **Bars** in the layout creator, on the page "Weather widget", and is hidden while the horizontal bar is off.
- **Icon text size** (creator: "Home icons" and "Drawer icons") is a slider from 70 to 150 % in steps of 5; 100 % is the standard size of that place. A size you typed before stays until you move the slider.
- **"Label"** (above it, one for each place) hides the names under the icons together with their room; the text size and color are dimmed then.
- **"Icon position"** (creator: "Home grid" and "Drawer grid"): tap an arrow beside the launcher's icon, or the empty place you want the icon to go towards, to move the icons to one of nine places in their cells. You see it when the cells are larger than the icons, for example with fewer rows and columns. Until you tap an arrow the icons stay where they were.
- **App drawer, "Scroll bar"**: the bar with the letters beside the vertical list can be turned off.
- **Update reminder**: every 5th time the device is switched on (a restart or a wake), the home screen tells you if there is a newer version of the launcher, with buttons to turn the reminder off, to be reminded later (another 5 times) or to update. The switch is also at the bottom of the first settings screen.
- **"Suggest as default launcher"** ("Launcher management"): while another launcher is the default, Android asks which one to use every 10th time you open the home screen from another app. Turn it off there if you do not want it.
- **The editors of the Music, Radio and Date and time widgets** show the whole widget on every screen.
- **Settings without the status bar**: while "Show notification bar" is off, every title bar in the settings has a back button on the right. It does what the system's back does and disappears while the status bar is on the screen.
- **Buttons** such as "ADJUST" and "PAGE" have white text; black text is only for a really light accent color.

**2026-12-23**

- **Page indicator** ("Home screen layout"). It shows how many pages the home screen has and which one you are on: dots, diamonds or squares, with the current one larger or smaller, or a line along the screen. It moves with the pages while you swipe, also with "Infinite scroll". Turn it on, then tap its row: choose the look and the size, and "Position and color" opens a screen where you drag it up or down, double-tap it to put it at the top, at the bottom or in the middle of its container, and choose its color with transparency. Touches go through it. It lies above everything on the home screen except the app drawer and the statistics (and the pinned PiP of FYT units). It is off by default, and after a restart of the device it appears a moment after the home screen.
- **App widgets** ("Home screen layout"): a new page with "Freeform widgets", "Allow widgets to overlap" and **Corner radius**. The slider rounds every widget on the home screen the same, including the launcher's date, music and radio, and a sample above it shows the result. Until you move it, and after "Restore defaults", widgets keep their own corners. It also reaches widgets whose app painted its own round corners or a shadow into a picture: such corners are filled with the color of the widget. A widget without a background and a round clock are left as they are. After a restart the corners appear a moment after the home screen.
- **Home in the settings returns to the screen you came from** ("Launcher management": "Return to the previous screen", on by default). Turn it off to go to the start page.
- **Infinite scroll in the app drawer** ("App drawer", under "Scrolling direction"): from the last page to the first and back. The switch is there when the drawer has tabs, or without tabs when the apps scroll horizontally.
- **Margins of the grids** ("Home grid", "Drawer grid"): "Split margins" gives each edge its own slider. In "Home grid" turn off "Vertical bar replaces margin" or "Horizontal bar replaces margin" to keep the margin beside that bar.
- **Music widget of the horizontal bar** ("Bars", under "Date and time widget"): its own page, like the one of the home screen's music widget. Drag the album cover, the title and artist and the buttons on the large preview, resize them, leave them out, set the margins, choose one row of buttons or two, and what a tap and a long press do. Until you change something, the bar looks as before, except that the album cover no longer has a gap in front of it. The options that were in the list of "Bars" moved there and keep their values; "Buttons beside the title" is gone, because you place the buttons yourself.
  "Fit text to available space" makes the letters fill 90 % of the height of their area; a text that is too long for it scrolls, as always.
- **Weather widget of the horizontal bar** ("Bars"): a page like the one of "Date and time widget". Show, hide and order the icon, the conditions, the city and the temperature, put the city and the temperature on one line or on two, fit each text to its row, and choose what a tap and a long press do. "Own OpenWeather API key (optional)" is there too. Until you change something the bar looks as before.
- **"Large text" is gone from "Bars"**: each widget of the bar has "Fit text to available space" on its own page. If you had it on, the texts are back to the usual size until you turn that on.
- **Folders** ("Home screen layout"): a page for the folders of the home screen, with a closed and an open folder at the top. "Choose background" and "Follow home screen grid" moved there. New are the shape of a closed folder, the layout of the icons in it (stack, line, grids of 4 and 9, fan, rings of 5 and 9) and its label: shown or not, size and color. Until you set them, the label follows the names of the icons. "Edit" in the menu of a folder opens this page. The folders of the app drawer have a page of their own (see 2026-12-24).
- **"Icon position"** moved from "Home icons" and "Drawer icons" to "Home grid" and "Drawer grid".
- **Gestures and input** ("Home screen layout", in place of "Swipe up to open the app drawer", "Swipe down for notifications", "Double-tap action" and "Screen lock method"). Thirteen gestures of the home screen: swipes up, down, left and right, a double tap, a double tap whose second touch swipes up or down, and two fingers that swipe up or down, pinch in or out, or turn. Tap one to choose what it does:
  - **Actions:** the app drawer, the default page, a page you name, the previews of the pages, the recent apps, the notifications, the quick settings, the status bar or the auto-hide bar shown or hidden for now, the screen locked or turned off, the assistant, the launcher's settings.
  - **Apps** and **Shortcuts:** any app, or a shortcut of an app such as "New message", both with a search. Shortcuts that apps publish are on the list only while this launcher is the default one.

  A gear beside a row opens what its action can be set to, such as haptic feedback. Where "Recent apps" or the quick settings need the launcher's accessibility service, it says so when you choose them. "Swipe left" and "Swipe right" count only while the home screen has a single page. What you had set before still works; the new gestures start as "None". While nothing else opens the app drawer, "Swipe up" does.
- **Home button** (on the same page, under "Input"): the same choice for Home pressed on the home screen. With "Start page comes first" (on by default) Home takes you to the start page first, and pressed there it does what you chose; with it off it does so on every page. Home pressed in an app, or with the app drawer, a folder, a menu or the notifications open, works as before. For the first 45 seconds after a restart, and on a head unit for 20 seconds after it wakes up, Home only goes to the start page: a head unit presses it by itself then.
- **Small changes in the settings:** the chosen background comes first in "Choose background for..." and has a wider frame, and the "+" of your own color is always visible; "Default" in the picker of the page indicator's color gives it the global color; "Home icons" and "Drawer icons" have a "Label" category; the sample icon is easier to see; Back works at once in "Position and color"; while the status bar hides by itself, the screens with movable rectangles tell you to touch and hold one at the top to move it.

**2026-12-24**

- **Folders of the app drawer** ("App drawer", "Folders"): below the folder creator there is now the same page as for the folders of the home screen, in place of "Miscellaneous". A preview with a closed and an open folder, "Choose background", "Follow drawer grid", "Folder order", and new: the shape of a closed folder, the layout of the icons in it and its label (shown or not, size and color). Until you set them, a folder looks as before and its label follows the names of the drawer's icons. The two pages do not change each other. After a restart of the launcher the folders in the drawer have their usual look for a moment, until the home screen has settled.
  "Restore defaults" there changes only the settings below the preview. The folders you created stay as they are, and the question says so.
- **"Restore defaults"** is also on "Home icons", "Drawer icons" and "Notification badges" (there it turns the badges on, which is the default). On "App widgets" it is a button at the bottom like on the other pages; it still resets only the corner radius.
- **Margins between the elements of the layout creator**: a slider "Margins" from 0 to 25 in steps of 1 with its value beside it, in place of the field "Margins (max. 25)". The default is still 5.

**2026-12-25**

- **App drawer:** its icons and folders are prepared right after the launcher has started, so they are there when you pull the drawer out. If you open it earlier, the icons you see are loaded first, while the start goes on in the background. A folder with a look of your own has it from the first moment.
- **Notification badges:** separate colors for the home screen, the app drawer, the horizontal and the vertical bar, for each place one for the inside of the badge and one for its number and outline. The color you had chosen before is kept in all four. The preview shows one place at a time: tap the icon to see the next one.
- **Colors in the settings:** every setting of a color shows the current one as a dot at the end of its title.
- **Icons for apps missing from the pack** (**Home icons** and **Drawer icons**, off by default): apps your icon pack does not have get an icon in the style of the pack, made from their own icon, on every Android version. The colors follow the chosen style: Standard, Light, Dark, Alternative and Material You as the pack's own icons have them, Custom colors as you set them. A pack without two colors of its own gets those of Material You. Under it, **Custom colors for selected apps** gives the apps you check a pair of colors of your own; every row shows the icon as it will look.
- **Material You without an icon pack** (**Home icons** and **Drawer icons**): every icon is made from the app's own one in the colors of Material You, on every Android version, with no pack installed. **Custom colors for selected apps** works with it too and lists all apps.
- **Faster icons after a reboot:** the icons made for apps missing from a pack, for Material You without a pack and for the app drawer are saved once they are made and only read back at the next start. They are made again when the app, the icon pack or your settings for icons change. All other icons, the standard ones too, are kept ready in the same way, from the second start after the installation. This takes some space in the app's cache (tens of MB with many apps).
- **Gestures and input > Shortcuts:** the shortcuts of an app open and close in one smooth movement.
- **Back up settings and layout** and **Restore from a backup** (**Launcher management**): one zip file with your settings, home screen, folders, widgets' places, edited icons, app lists, day and night wallpapers and imported CAN bus library, in a place you choose. A unit without an app for files saves it to `Download/Launcher66_Backup`.
  - **Not in the file**, because other apps may be able to read it: the Spotify sign-in, your OpenWeather key and your location. Also not: Android permissions, the wallpaper set in the system, log capture and the double-tap wake of the system. Restoring leaves these as they are on the device.
  - **Restoring** first shows when, on which device and with which version the backup was made. After you confirm, the current settings and layout are replaced and the launcher restarts. Install your apps first: an icon or a widget whose app is missing is removed.
  - **Widgets:** after a new installation Android may ask for permission to add them, and a widget with settings of its own has to be set up again. On a screen of another size parts of the layout may need adjusting.
- **Edit shortcut > Select theme > Custom colors:** one icon in a pair of colors of your own, with or without an icon pack.
- **Icon shape** no longer cuts the gear of the launcher's "Settings" icon.
- **Small changes in the settings:** the "+" of your own color in "Select background for..." is a slightly darker or lighter shade of that color with a light outline; "Order of the bar's elements" is above "Date and time widget"; the preview of a closed folder on both "Folders" pages has the background it has on the screen instead of a black one; the texts of the layout creator no longer touch each other.

**2026-12-26**

- **Gestures and input:** new, slimmer icons of the gestures.
- **Gestures and input > Actions:** "Jump to page", "Expand notifications" and "Expand quick settings" have their gear in the list of the actions too, not only beside the gesture. What you confirm there also makes the action the choice.
- **Haptic feedback** of a gesture: the box vibrates once when you tick it, so you know at once whether it works. Android blocks this vibration while touch feedback is off in its settings, and may do so in power saving; the dialog says so and opens those settings.

---

**Night mode:**

The launcher's night mode changes the wallpaper and the brightness; it does not switch the system's dark mode. On a unit whose ROM switches the dark mode with the car's lights (the 7870's does), the system tells every app, and an app that does not handle the change itself is drawn again or started anew by Android: that is what happens to the apps in the PiPs, exactly as it would on the home screen, and it is decided by that option of the ROM, not by the launcher. The launcher itself stays (it declares `uiMode`). If it is recreated anyway, because of a change that cannot be declared (the theme overlay Android 12+ makes after a new wallpaper), the apps in the panes keep running: their displays are handed over to the new launcher (the log says `panes handed over`), and the wallpaper is set only when it really changed (`wallpaper unchanged, not set`).

<details>

![](https://github.com/vasyl91/FYT-Launcher-Mod/blob/main/images/example_night_mode.gif)

</details>

---

**Settings:**

<details>

![](https://github.com/vasyl91/FYT-Launcher-Mod/blob/main/images/example_settings.gif)

</details>

---

**In-app stats:**

<details>

![](https://github.com/vasyl91/FYT-Launcher-Mod/blob/main/images/example_inapp_stat.gif)

</details>

---

## Baseline Profiles

A Baseline Profile lists the code the launcher runs when it starts and in everyday use (pages, widgets, bars, PiPs), so that Android compiles it ahead of time instead of interpreting it at every start. It is generated with the [`:baselineprofile`](baselineProfile/README.md) module and ships inside every release APK. It is one file for both versions, which run the same code.

Android compiles it by itself only during idle maintenance (screen off, charging, long inactivity), which a head unit in a car practically never reaches. The launcher therefore does it itself, in the background and without restarting:

1. **After installing:** 90 s after the first start of a new APK, the profile is applied and the launcher compiled with it (`speed-profile`). The compiled code is used from the next launcher start.
2. **Usage refreshes:** meanwhile Android records the code your own setup uses in the same profile. The launcher is compiled again with it after 3, 14 and 30 days, each time once it has had at least 5, 10 and 10 sessions (a device restart, a wake-up from sleep, or a launcher restart at least 3 minutes after the previous session).

Its state and two resets (the refresh schedule only, or everything back to the profile in the APK) are in the launcher's settings.

| Installed as | Android | After installing | Usage refreshes | Reset | Compiled by |
|---|---|---|---|---|---|
| system version (system app) | 8–17 | ✅ | ✅ | ✅ | Android's package manager, asked by the launcher itself (uid 1000) |
| Standard version + [FYT VDHost](vdhost/README.md) module (root) | 8–17 | ✅ | ✅ | ✅ | the module's daemon (uid 1000) |
| Standard version + Shizuku | 8–17 | ✅ | ✅ | ✅ ¹ | Shizuku's service, as `adb shell cmd package compile -m speed-profile -f` would |
| Standard version, no root, no Shizuku | 8–17 | ❌ ² | ❌ ² | ❌ | – |
| Debug build (any version) | 8–17 | ❌ ³ | ❌ ³ | ❌ | – |

¹ On Android 8–13 Shizuku may not clear the recorded data: the profile from the APK is applied again on top of it.<br>
² Android's own idle maintenance applies the profile one day.<br>
³ Debug builds carry no Baseline Profile.

**Generating a new profile** (for developers, after larger code changes; see [baselineProfile/README.md](baselineProfile/README.md)) takes one test device, an FYT unit (system version) or any other device (standard version), connected over ADB:

| Android on the test device | Generating a profile |
|---|---|
| 8 | ❌ Macrobenchmark needs Android 9+ |
| 9–12 | ✅ with root (Magisk, root allowed for Shell) |
| 13–17 | ✅ without root |

---

## Versions and updates

Every release comes in two versions:

| File | Version | Where |
|---|---|---|
| `system_release_<version>.apk` | System version | The same app on every device whose firmware has its platform key: FYT units and some custom ROMs, FYT or not. A system app (signed with the platform key, `android:sharedUserId="android.uid.system"`), installed with `installer.zip`. |
| `standard_release_<version>.apk` | Standard version (called "phone" up to 1.2.1) | Every other Android 8+ device, including FYT units whose firmware has another key: phones, tablets, other head units. A user app; the privileged features come from the [FYT VDHost](vdhost/README.md) Magisk module (root) or Shizuku. |

The launcher's settings show which one is installed, under its version (a line with how the launcher runs, and a line with "Release build" or "Debug build"); the update button names the file it downloads (e.g. "Tap to download and update the app (system_release_1.2.2.apk)").

**Built-in update.** The updater downloads its own version's file (`system_release_` or `standard_release_` + the version) from the [latest release](https://github.com/vasyl91/FYT-Launcher-Mod/releases/latest). A debug build is offered the release of the same or a newer version, to install over it ("Tap to download and install release version … (system_release_….apk)").

Versions up to 1.2.1 download `update<version>.apk` instead, whichever version they are. So that they still find their update, every release also carries the system version under that name (and as `fyt_release_<version>.apk`, the name test builds made before the flavor was renamed look for): the [Release assets](.github/workflows/release-assets.yml) workflow adds it by itself when a release is published. It waits up to 10 minutes for `system_release_<version>.apk`, if the files are uploaded after publishing; otherwise run it by hand (Actions → Release assets → Run workflow, with the tag). A standard ("phone") 1.2.1 would download the system version and fail to install it: it has to be updated to the standard version by hand once.

The updated launcher chooses the filename from the target release. When a debug build installs release 1.2.1, it downloads `phone_release_1.2.1.apk` for standard or `fyt_release_1.2.1.apk` for system. From release 1.2.2 onward it uses the new names above.

Releases are tagged `v<version>` (e.g. `v1.2.2`): the updater reads the version from the tag.

---

## Fuel statistics

To get it working, you have to find the CAN bus codes. Without them, the enabled widget will show 0 by default. The easiest way is the Canbus reader (Settings > Layout creator > Canbus reader, check the guide there): it records every code your unit sends for a few minutes while you drive and, at the beginning of the file, **guesses** which codes are the fuel consumption, the range, the RPM and the speed. The guesses may be wrong, but they tell you where to look. Codes that only ever sent 0 are left out of the file (a switch in the reader settings; the header says how many), the add-on codes 500-559 of the RZC CAN boxes are named, and if a code carries the raw frames of the CAN box (recognised by what it holds, not by its number), they are decoded in a section of their own, with the fields that equal an ordinary code marked. The reader sends your car no random commands. The other way is to look for the codes manually in the source code, as described below.

Most CAN boxes send the fuel consumption and the range on their own. Only some wait for a request, the one the original fuel screen of the CAN bus app sends when it opens (`cmdInt` and `cmdArr`, see step 8). The launcher knows such cars from its **canbus library**: for them (and only for them) the *Canbus codes* window shows the cmdInt / cmdArr fields, and leaving them empty sends the requests of the car's first fuel screen. A car that is not in the library gets no request at all. The library also knows the **fuel and range codes** of many cars: while the *Fuel* and *Range* fields of the *Canbus codes* window are empty (or 0), the code of the library is used and shown as the hint. A code you type always wins. Which code is right depends on your canbus app, so a library built from your own `com.syu.canbus` can differ from the built-in one. If your car is missing or is newer than the library, build a library from your own decompiled `com.syu.canbus` (steps 10-12 below) with [`canbus_library/build_canbus_library.bat`](canbus_library/README.md) and import it in the launcher.

**Automatic code check (FYT units).** With *Fuel statistics* on, the launcher does the reader's work by itself once per car: 2 minutes after it first sees the car moving (GPS above 5 km/h; it asks for the location permission only once, at the start, and does nothing without it) it records the canbus codes for the reader's recording time (300 s by default). It stops without a result when the unit goes to sleep or ACC goes off, the car changes or you start the reader, and starts again at the next drive; a check that recorded at least 2 minutes of driving (and 60 GPS fixes) is done and does not run again for that car. The guesses go where the reader's go, so the *Canbus codes* window shows them, and the service uses them **without a restart**: the codes you typed always win, then the library's code (the pair that delivers data), and the check's own fuel and range codes where the library has none for the car or its code stayed silent in the recording. Nothing is written to a file and nothing is shown: the log has one `CanbusAutoCheck: done ...` line. The reader's own results and the codes saved in the *Canbus codes* window are picked up by the running service the same way, and a fix of the GPS alone now teaches the consumption model about as fast as a speed code does.

![](https://github.com/vasyl91/FYT-Launcher-Mod/blob/main/images/example_stats.gif)

<details>

1. Go to Settings > Layout creator and check what the summary says under Fuel statistics:

[<img src="./images/s4.png" width="50%">](./images/s4.png)

2. It should contain the name of the class that the CAN bus runs by default - in my case, it's [`com.syu.carinfo.rzc.biaozhi408.RZC_BZ408IndexActi.java`](archive/fuel_stats_example/RZC_BZ408IndexActi.java). Start with that class and inspect its subclasses if needed.

3. Keep in mind that the following instructions are just an example based on my case, meant as a hint of how to do it. Also, some units or CAN buses don't provide this functionality - if your CAN bus app doesn't display current fuel consumption and/or cruising range, then you can't use this widget.

4. In general, the codes you're looking for should be in the Java file located in the same folder as the class from step 1 (in my case, biaozhi408). Open that folder in, for example, Sublime, and search for `L/100KM`. If you find it, proceed to step 7. If not, follow the next steps.

5. Open the class from step 2 and look for the method that opens the next activity, which eventually contains what you need - there might be a few to check. `com.syu.carinfo.rzc.biaozhi408.RZC_BZ408IndexActi.java` contains an `onClickListener` with an intent:

```
                    Intent intent = new Intent();
                    intent.setClass(RZC_BZ408IndexActi.this, RZC_BZ408OilMileIndexActi.class);
```
That leads to the class `com.syu.carinfo.rzc.biaozhi408.RZC_BZ408OilMileIndexActi.java`; keep looking there.

6. In [`RZC_BZ408OilMileIndexActi.java`](archive/fuel_stats_example/RZC_BZ408OilMileIndexActi.java) you will find three tabs:

```
        this.mTabHost.addTab(this.mTabHost.newTabSpec("tabPage1").setIndicator("tabPage1").setContent(new Intent(this, (Class<?>) RZC_BZ408OilMilePage1Acti.class)));
        this.mTabHost.addTab(this.mTabHost.newTabSpec("tabPage2").setIndicator("tabPage2").setContent(new Intent(this, (Class<?>) RZC_BZ408OilMilePage2Acti.class)));
        this.mTabHost.addTab(this.mTabHost.newTabSpec("tabPage3").setIndicator("tabPage3").setContent(new Intent(this, (Class<?>) RZC_BZ408OilMilePage3Acti.class)));
```
`RZC_BZ408OilMilePage1Acti.class` represents the window in the FYT CAN bus app that contains the fuel statistics.

7. Finally, proceed to [`com.syu.carinfo.rzc.biaozhi408.RZC_BZ408OilMilePage1Acti.java`](archive/fuel_stats_example/RZC_BZ408OilMilePage1Acti.java), where you'll find functions similar to these (I left only the crucial parts):

```
    private IUiNotify mNotifyCanbus = new IUiNotify() { 
        @Override 
        public void onNotify(int updateCode, int[] ints, float[] flts, String[] strs) {
            switch (updateCode) {
                ....
                case 102:
                    RZC_BZ408OilMilePage1Acti.this.mUpdaterOilExpend();
                    break;
                case 103:
                    RZC_BZ408OilMilePage1Acti.this.mUpdaterDrivingMileage();
                    break;
                ....
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ....
        DataCanbus.PROXY.cmd(70, new int[]{51}, null, null);
    }

    @Override 
    public void addNotify() {
        DataCanbus.NOTIFY_EVENTS[102].addNotify(this.mNotifyCanbus, 1);
        DataCanbus.NOTIFY_EVENTS[103].addNotify(this.mNotifyCanbus, 1);
        ....
    }

    @Override 
    public void removeNotify() {
        DataCanbus.NOTIFY_EVENTS[102].removeNotify(this.mNotifyCanbus);
        DataCanbus.NOTIFY_EVENTS[103].removeNotify(this.mNotifyCanbus);
        ....
    }

    public void mUpdaterOilExpend() {
        int value = DataCanbus.DATA[102];
        ....
    }

    public void mUpdaterDrivingMileage() {
        int value = DataCanbus.DATA[103];
        ....
    }
```

8. The codes you're looking for are inside `DataCanbus.DATA[102]`, `DataCanbus.DATA[103]`, and `DataCanbus.PROXY.cmd(70, new int[]{51}, null, null);`. The launcher setting should be updated as follows:

    `Fuel: 102, Range: 103, cmdInt: 70, cmdArr: 51`

    The cmdInt / cmdArr fields are shown only for the cars that need a request (the library knows them), and this car is one of them; the example is here to show what they mean. For such a car you can leave them empty. A car whose request has two numbers is written with a comma, e.g. `74,3`.

 If you have trouble identifying these codes, look in the containing folder for a file that holds the general code list for that particular car (it might NOT be available for every car! In my case, it's [`com.syu.carinfo.rzc.biaozhi408.Const_RZC4_PSA_ALL_DATA.java`](archive/fuel_stats_example/Const_RZC4_PSA_ALL_DATA.java)).

9. If the widget still shows `0.0 L/100Km` and `0 Km`, or the readings are bizarre and inaccurate, your device probably uses different codes than the ones provided in this library. To get these codes, you'll have to unpack the CAN bus app installed on your head unit. 

10. To extract the APK file, install [Apk Analyzer](https://play.google.com/store/apps/details?id=sk.styk.martin.apkanalyzer&hl=en&pli=1) on your device. Open it and type `com.syu.canbus` in the search bar. Open the result, and in the next window press the three dots in the bottom-right corner, then press `Export APK`. Move the exported `com.syu.canbus.apk` to your PC.

11. To unpack the extracted APK, use the [APKRepatcher](https://github.com/vasyl91/APKRepatcher/releases/tag/Update2024) tool. Download it, then inside the APKRepatcher folder hold Shift, right-click an empty area, and open Command Prompt from the context menu. In Command Prompt, paste `java -jar APKRepatcher.jar` and press Enter. (Install Java on your PC if needed - just google it.)

12. In APKRepatcher, go to File > Open APK, select your `com.syu.canbus.apk`, and wait until it finishes. Then go to the directory `APKRepatcher\Projects\com.syu.canbus.apk\javaCode\classes.dex\sources\com\syu` and repeat step 2.

    The same `sources` folder can be given to the canbus library script ([`canbus_library`](canbus_library/README.md)), which builds a file with the screen class and the requests of every car of your version of the app; import it in the launcher (*Import a canbus library*) and the class named under Fuel statistics follows it. There are two built-in libraries and the launcher chooses by itself: the 7870 has one made from its own `com.syu.canbus` (`canbus_library_7870.txt`, with the callbacks of that version for its cars), the other FYT units share the default one. An import is added to the library of the unit it is made on; *Reset* removes it again. To build the 7870's library from a repository: `py canbus_library/build_canbus_library.py --launcher . --platform 7870`.


Many cars report the fuel consumption only above some speed (mine below ~30 km/h gives "no value"). Where the car gives none, the widget shows an estimate, marked `≈` (`≈4.2 L/100km`, and `≈0.9 L/h` at a stop). It is a fallback only: it is learned from the car's own values (the speed, how hard the car speeds up or slows down, and the RPM if the car reports it) and shown only after a few minutes of driving with values from the car; a car without a fuel code never gets one. It is better with the speed of the CAN bus than with the GPS: set the *Speed code* in the *Canbus codes* window, or leave it empty to use the speed code the Canbus reader found (shown as the hint). The *RPM code* there is optional.

</details>

---

## Debugging

1. Use the built-in logcat tool (see the launcher's settings) or get the logs using other software, e.g. [Logcat Reader](https://play.google.com/store/apps/details?id=com.dp.logcatapp&hl=en&pli=1). If you want to include LeakCanary and typical debug logs specific to BuildConfig.DEBUG download and install the latest debug version. For anything else the built-in logcat in the release version should be sufficient.
2. Open a new issue, provide your Android version and describe the error (with step-by-step instructions for reproducing it). Attach the logs.
3. The reports are in `Download/Launcher66_Logs`: `crash_pid_<time>.txt` is written when the launcher crashes. `compat_pid_<time>.txt` is written when code made for FYT units (the data from `com.syu.ms`, the CAN bus modules, the radio and music sources) fails on your unit or Android version and is caught, so that the launcher goes on without a crash. It holds the error and the last log lines. The same failure is written once per run of the launcher (at most 10 files per run, the newest 20 are kept). Attach it to the issue as well: it shows what does not fit your unit.

I cannot guarantee that I'll fix every error.

---

## Generating app in Android Studio

1. Clone the repository. 

<details>

Skip this part for builds 1.1.8 and above.

Tampering with `android.jar` has been deprecated since build 1.1.7.

for builds up to 1.1.6 - replace `android.jar` in `C:\Users\<UserName>\AppData\Local\Android\Sdk\platforms\android-36` with the file from this [release](https://github.com/vasyl91/FYT-Launcher-Mod/releases/download/Android-36-modded-jar/android.jar).

for build 1.1.7 - use `android.jar` from this [repository](https://github.com/Reginer/aosp-android-jar); check `targetSdk` inside `app/build.gradle.kts` and choose the Android version you want to work with.

</details>

2. Open the project and choose the build you want to use: `systemRelease` (the system version, the default) or `standardRelease` (the standard version), or their debug variants.
3. To generate the app, use `keystore.jks` located in `FYT-Launcher-Mod\app`. Choose the existing `android` key alias with password `android`. 

To debug the app on an FYT device, connect it to your PC. As USB connection can be problematic, for Android 11 and above use ADB over Wi-Fi. On Android 10 with root access, use this guide - [ADB over Wi-Fi on Android 10 using Magisk](https://github.com/vasyl91/FYT-Launcher-Mod/blob/main/MagiskWiFiADB.MD).

USB configuration:

<details>

If you don't have much choice, try a 4-pin USB cable - in my case, this one works fine. 
If you need drivers, use [this one](https://github.com/vasyl91/FYT-Launcher-Mod/releases/download/android-34-modded-jar/Unisoc+SPD+Driver.rar). 
Go to Developer options, click the three dots in the top-right corner, and select the second option from the popup (both are in Chinese).
Remember to enable USB debugging.

[<img src="./images/3.png" width="50%">](./images/3.png)[<img src="./images/3.1.png" width="50%">](./images/3.1.png)

If you keep getting `unauthorized` while running `adb devices`, and your device doesn't show the popup to confirm the connection, you'll have to add the adb keys manually.
That's tricky and unfortunately requires root on both your FYT device and your phone. If you haven't given up, follow the steps below:
1. Connect your phone to your PC and confirm the connection. 
2. Go to `/data/misc/adb/` on your phone and copy its contents (should contain `adb_keys`).
3. Paste that file into the same directory on your FYT unit.
4. Install the Termux terminal on your FYT unit, open it, and run the following commands: `chmod 0640 /data/misc/adb/`, `chown system:shell /data/misc/adb/`, `chcon u:object_r:adb_keys_file:s0 /data/misc/adb/` (don't worry if you get errors with the last one).

</details>

---

## Modifying android.jar (Deprecated since 1.1.7)

<details>

1. Download the already-modified [android.jar](https://github.com/Reginer/aosp-android-jar) for the Android version you want to work on.
2. Download and run [Recaf](https://github.com/Col-E/Recaf).
3. Open `android.jar` in Recaf.
4. Open and decompile `IActivityManager.class`, located in `android/app`, using, e.g., the FernFlower decompiler.

[<img src="./images/IActivityManagerRecaf.png" width="50%">](./images/IActivityManagerRecaf.png)

5. Copy the contents of this file (omitting the first two lines: `// Decompiled with: DecompilerName` and `// Class Version: X`) and use it to create a Java file. Add `void setPinnedStackVisible(boolean bool);` to this file.

[<img src="./images/IActivityManagerJava.png" width="50%">](./images/IActivityManagerJava.png)

6. Download and run [Eclipse](https://eclipseide.org/).
7. In Eclipse, create a new Java project: `File` > `New` > `Java Project`.

[<img src="./images/IActivityManagerEclipse1.png" width="50%">](./images/IActivityManagerEclipse1.png)

8. Remove the project's content and paste in the already predefined [project files](https://github.com/vasyl91/FYT-Launcher-Mod/releases/download/Android-36-modded-jar/android_jar_eclipse.rar).

[<img src="./images/IActivityManagerEclipse2.png" width="50%">](./images/IActivityManagerEclipse2.png)

9. In Eclipse, refresh your project using `F5`, or right-click your project and select `Refresh`.
10. Then go to `Project` > `Properties` > `Java Build Path` > `Libraries` > `Add External JARs...`, choose `android.jar` from step 1, and press `Apply and Close`. Check that `Build automatically` is checked under the `Project` menu (it should be checked by default). Refresh your project again (ignore the errors shown at the bottom of the window).
11. Go to `C:\Users\<your_user-name>\eclipse-workspace\androidJar\target\classes\android\app` and copy `IActivityManager.class`.
12. Download [android_jar_mod.rar](https://github.com/vasyl91/FYT-Launcher-Mod/releases/download/Android-36-modded-jar/android_jar_mod.rar) and paste `IActivityManager.class` into `android_jar_mod\android\app`. Also paste `android.jar` from step 1 into `android_jar_mod\`.

[<img src="./images/IActivityManagerJar.png" width="50%">](./images/IActivityManagerJar.png)

13. Shift + right-click in the `android_jar_mod\` directory and open `PowerShell` from the context menu. Then run the commands provided in the `commands.txt` file in PowerShell (run each command one after another).
14. Finally, you can use the prepared `android.jar` from the `android_jar_mod\` directory to run your project, as described in the `Generating app in Android Studio` section.

</details>

---

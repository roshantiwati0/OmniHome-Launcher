# iOS style: feature list

What an iPhone-style launcher offers, and what the iOS style of OmniHome does today.
"Premium" means the feature is normally paid in such launchers. Here everything is free.
Compiled and JVM unit-tested via Gradle (`LauncherCoreTest`). Needs live device/emulator UI verification.

Status: Done = written and wired. Partly = works with a limit (see note). Missing = not there.

## Home screen

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Pages of apps, swipe left and right | No | Done | Shared grid engine |
| Dock with frosted background | No | Done | 3 to 7 icons |
| Page dots | No | Done | |
| Hide page dots | Yes | Done | Customize sheet or Settings |
| Search button above the dock | No | Done | Can be turned off |
| Icon size: small, standard, large | Yes | Done | Large hides names, like an iPhone |
| Hide app names | Yes | Done | |
| Grid size (columns, rows) | Yes | Done | Settings, Home |
| Notification badges (number or dot) | No | Done | Needs notification access |
| Icon packs | Yes | Done | Settings, Look |
| Tinted or dark icons | Yes | Done | Shared Settings > Look > Icon look (Original, Monochrome, Tinted, Clear Glass). |
| Rename app, change its icon | Yes | Done | Hold app, Edit |
| Hide apps, lock apps with PIN or fingerprint | Yes | Done | |
| Wallpaper moves with pages | No | Done | |
| Double tap to lock, pinch and two-finger gestures | Yes | Done | Settings, Gestures |
| Status bar in iPhone look | Yes | Done | Optional `Custom status bar` in iOS settings with live time, real network/battery, hidden during edit mode |
| Landscape home screen | No | Partly | Shared Settings > Extras > Landscape home screen unlocks rotation. |

## Edit (jiggle) mode

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Long press empty space to start, icons jiggle | No | Done | |
| Minus badge to remove, with "Delete App" choice | No | Done | |
| Drag to move, drag to a screen edge to change page | No | Done | |
| Drag onto an app to make a folder | No | Done | |
| Edit menu: Add Widget, Customize, Edit Pages, Wallpaper | No | Done | New |
| Customize sheet (icon size, appearance, names, dots) | Yes | Done | New |
| Edit Pages: see all pages, jump, reorder, delete, add | Yes | Done | New. Tap the dots in edit mode too |
| Hide a page without deleting it | Yes | Done | Toggle `Visible`/`Hidden` per page inside Edit Pages plus Settings > Extras > Hidden Home Pages |
| Back closes one thing at a time | No | Done | Menu, sheet, pages, then edit mode |

## Folders

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Folder icon with 3 x 3 preview | No | Done | |
| Open folder with blurred backdrop | No | Done | Blur needs Android 12 or newer |
| Rename, remove apps, ungroup | No | Done | |
| Paged folder grid | No | Done | Folders with >9 apps paginate horizontally inside the shared `FolderOverlay`. |
| Badge total on folder | No | Done | |

## Widgets

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Built-in widgets (clock, weather, calendar, battery, music...) | Some | Done | 20 kinds |
| Widgets of other apps | No | Done | |
| Small, medium, large and custom size | No | Done | |
| Edit widget look | Yes | Done | |
| Own widget designs (studio) | Yes | Done | |
| Widget stacks | Yes | Partly | New. Hold a widget, "Make a stack". Swipe up to turn. No swipe down, no dots, only built-in widgets and own designs can be added |
| Smart Rotate for stacks | Yes | Done | New. Turns every 25 seconds, can be switched off |

## Today view

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Page left of the first home page | No | Done | Can be turned off |
| Search field and date | No | Done | |
| Column of widgets with Edit button | No | Done | |
| Suggested apps box | No | Done | New. From real use counts |
| Move, restyle and remove widgets | No | Done | Hold a widget |

## App Library

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Page right of the last home page | No | Done | Can be turned off |
| Automatic categories | No | Done | |
| Suggestions and Recently Added boxes | No | Done | |
| Open a category full screen | No | Done | |
| Tap search to see all apps A to Z | No | Done | New. With letter headers |
| Letter strip to jump | No | Done | New |
| Type to filter | No | Done | |
| Hold an app for its menu, add to Home Screen | No | Done | |
| Change an app's category | Yes | Done | Hold app, Edit |

## Spotlight search

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Swipe down on a home page to search | No | Done | |
| App results, suggested apps, recent searches | No | Done | Shared search screen |
| Contacts, calculator, settings pages, web search | Some | Done | Contacts need the permission |

## Control Center

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Swipe down from the top right | No | Done | Also from the island and the floating button |
| Wi-Fi, Bluetooth, mobile data, airplane buttons | No | Partly | Show the real state. A tap opens the phone's panel, Android does not let apps switch them |
| Music card with cover, progress and buttons | No | Done | Cover and progress are new. Tap opens the player |
| Brightness slider | No | Done | Needs "Change system settings". Tap or drag |
| Volume slider | No | Done | |
| Flashlight | No | Done | |
| Focus (Do Not Disturb) | No | Done | Asks for access the first time |
| Rotation lock | No | Done | New. Needs "Change system settings" |
| Timer with quick lengths | Yes | Done | New. Starts a real timer in the clock app |
| Calculator, Camera, Alarm shortcuts | No | Done | New |
| Silent mode | No | Done | New. Ring or vibrate |
| Dark mode for panels | No | Done | New. Switches light and dark panels |
| Low Power, Screen mirroring, Hotspot, Location, NFC | No | Partly | New. Open the phone's page; state shown where Android gives it |
| Screenshot and Lock screen | No | Done | Need the Accessibility service |
| Choose and order the controls | Yes | Done | New. Settings, Extras |
| Light and dark look | Yes | Done | New |
| Close with Back, tap outside or swipe up | No | Done | |
| Screen recording | Yes | Missing | |
| Long press a control for more options | No | Missing | |
| Blurred wallpaper behind | No | Done | Android 12 or newer |

## Notification Center

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Swipe down from the top left or middle | No | Done | New. Can be switched back to the phone's panel |
| Lock screen look: big clock and date | No | Done | New |
| List of notifications, newest first | No | Done | New. Needs notification access |
| Group by app, "more" and "show less" | Yes | Done | New |
| Swipe sideways to clear, clear a group, clear all | No | Done | New |
| Tap to open, reply inside | Yes | Done | New |
| Hide message text | Yes | Done | New |
| Music card | No | Done | New |
| Flashlight and camera buttons | No | Done | New |
| Real lock screen (shows when the phone locks, passcode) | Yes | Missing | Needs its own lock screen service |
| Notification banners on top of other apps | Yes | Missing | |

## Dynamic Island

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Pill at the top, grows on tap | No | Done | |
| Music: cover, title, moving bars, buttons | No | Done | Cover is new |
| Charging | No | Done | Flashes when plugged in, then stays while charging |
| Timer countdown | Yes | Done | New. Follows the Control Center timer |
| New notification for a few seconds | Yes | Done | New |
| Flashlight and Focus states | Yes | Done | New |
| Long press opens the app behind it | No | Done | New |
| Closes by itself and with Back | No | Done | New |
| Move it down to fit the camera hole | Yes | Done | New. Settings, Extras |
| Show in every launcher style | Yes | Done | |
| Show over other apps | Yes | Missing | Only on the launcher |
| Calls, navigation, recording states | Yes | Missing | |

## AssistiveTouch

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Floating button, drag anywhere | No | Done | |
| Snaps to the side and remembers its place | No | Done | New |
| Fades when not used, size choice | Yes | Done | New |
| Menu with your own buttons and order | Yes | Done | New. Up to nine |
| Device page: volume, mute, lock, screenshot, flashlight | No | Done | New |
| Own action for single tap, double tap, long press | Yes | Done | New |
| Home, Back, App switcher, Notifications, Control Center | No | Done | Home, Back and App switcher need Accessibility |
| Button over other apps | Yes | Partly | Old service: a tap only opens Control Center there |
| Custom gestures, record a gesture | Yes | Missing | |

## Look

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Wallpaper picker | Some | Done | New. 12 colour wallpapers drawn in code, own photo, or phone's picker; Home, Lock or both |
| Light, dark or automatic panels | Yes | Done | Shared Settings > Look > Appearance (`Light`, `Dark`, `Auto`) + Liquid Glass across sheets and panels. |
| Darken wallpaper, blur strength | Yes | Done | Settings, Look |
| Backup and restore | Yes | Done | New options are saved in the same file |

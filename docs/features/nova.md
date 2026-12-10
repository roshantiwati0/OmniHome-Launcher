# Nova style: feature list against Nova Launcher + Prime

The Nova style of OmniHome (home mode GRID) copies the features and behaviour of Nova Launcher, with the Prime features free.
Only behaviour is copied. No name, logo, icon, wallpaper or text of that app is used.

Status: **Done** = works. **Partly** = works with limits (see note). **Missing** = not built.
"Shared" in a note means the feature comes from a part of OmniHome that all styles use.

Compiled and JVM unit-tested via Gradle (`LauncherCoreTest`). Live device/emulator UI testing is pending.
Settings: Settings > Home > Nova > Nova settings (sub pages; Back goes up one level).

## Desktop

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Free grid, columns and rows | No | Done | 3 to 8 columns, 4 to 10 rows. |
| Subgrid (half-step) placing | No | Done | Icons and widgets can sit between two cells. |
| Several pages, add, delete empty, reorder | No | Done | Up / Down in the Pages list. |
| Default page, home button goes there | No | Done | |
| Scroll effects | No | Done | Simple, cube, in the box, card stack, tablet, zoom, wheel, flip. |
| Infinite (endless) scroll | No | Done | Shared setting, used by the desktop engine. |
| Page indicator styles | No | Done | Dots, line, numbers, off. |
| Side padding | No | Done | |
| Lock desktop | No | Done | Also as a gesture action. |
| Widget / icon overlap | No | Done | Optional. |
| Widgets on the desktop, resize | No | Done | Shared widgets, resize bar with steppers. |
| Persistent search bar on top | No | Done | Pill / rounded / square, glass / light / dark / highlight colour, mic button. |
| Search bar below the dock or on its own page | No | Partly | Top or bottom of desktop pages (`Place search bar at the bottom` in Nova > Home screen). |
| Wallpaper moves with pages | No | Done | Shared. |

## Dock

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Dock on / off | No | Done | Also as a gesture action. |
| Dock icons per page | No | Done | |
| Several dock pages (scrollable dock) | No | Done | 1 to 3 pages. |
| Dock background: glass, colour, strength, corner radius | No | Done | |
| Dock icon size | No | Done | |
| Labels in the dock | No | Done | Shared. |
| Dock as an overlay over the pages | No | Done | Nova settings > Dock > Dock overlays desktop. |

## Icons, labels, badges

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Icon size | No | Done | Shared, plus own size for drawer and dock. |
| Icon shape and icon packs | No | Done | Shared. |
| Per-icon editing (name, icon, swipe action) | Partly Prime | Done | Hold an icon > Edit. Shared editor. |
| Icon swipe up action | Yes | Done | Opens a chosen app; set in Edit. |
| Icon swipe down action | Yes | Done | Hold an icon > "Swipe down opens". |
| Label colour, shadow, lines, font | No | Done | |
| Hide labels on desktop / dock | No | Done | Shared. |
| Notification badges | Yes | Done | Dot / number style shared; colour and corner are Nova's. |
| App shortcuts in the long-press menu | No | Done | |

## App drawer

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Vertical, horizontal (pages), list and category layouts | No | Done | Horizontal pages use the desktop scroll effect. |
| Drawer columns and icon size | No | Done | |
| Sort: A to Z, most used, newest, colour | No | Done | Also from the three-dot menu. |
| Search bar top / bottom / hidden | No | Done | |
| Keyboard opens with the drawer | No | Done | |
| Fast scroller with letters | No | Done | Vertical and list layouts, A to Z sort. |
| Most used apps row | No | Done | |
| Drawer tabs (groups) | Yes | Done | Add, rename, reorder, choose apps or categories; swipe between tabs. |
| Drawer folders | Yes | Done | New folder from the three-dot menu; hold to change or delete. |
| Hide apps | Yes | Done | Hidden apps stay out of drawer and search; PIN-protected list. |
| Opening animation | No | Done | Slide up, fade, zoom, none. |
| Card look, background strength | No | Done | |
| Background colour | No | Done | New: night-mode colour or any swatch; text turns dark or light. |
| Mark newly installed apps | No | Done | New: dot on apps installed in the last 3 days and not opened yet. |
| Pull down to close | No | Done | |
| Drawer button in the dock | No | Done | Nova settings > Dock > Drawer button in dock adds a drawer button item. |

## Folders

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Folder preview styles | No | Done | Shared folder look setting. |
| Folder window: card or full screen | No | Done | |
| Folder background colour and strength | No | Done | |
| Folder columns, sort inside | No | Done | |
| Swipe to open folder (tap opens first app) | Yes | Done | Per folder. |
| Rename, add or remove apps | No | Done | |
| Custom folder icon | No | Done | Supported via per-folder custom icon selection (`folderCustomIcons`). |

## Gestures

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Swipe up / down, double tap | Yes | Done | |
| Pinch in / out | Yes | Done | |
| Two-finger swipe up / down | Yes | Done | |
| Two-finger rotate (both ways) | Yes | Done | |
| Double tap then swipe up / down | Yes | Done | |
| Home button on the default page | Yes | Done | |
| Actions: app, drawer, search, notifications, default page, dock, lock desktop, hidden apps, voice, assistant | Yes | Done | General actions are shared. |
| Swipe down in the top right corner | No | Done | Shared corner action. |
| App shortcut as a gesture target | Yes | Done | Nova settings > Gestures > Open a shortcut…. |

## Night mode and look

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Night mode: always, follow phone, evening to morning, off | No | Done | |
| Night mode for drawer, folders, search bar | No | Done | Each can be turned off. |
| Animation speed | No | Done | Shared Settings > Home > Motion & Workbench (`0.5x..2.0x` speed, reduce motion, haptics). |

## Other

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Backup and restore | No | Done | Shared. |
| Unread counts from notifications | Yes | Done | Shared notification listener. |
| Labs / debug options | No | Missing | Not planned. |

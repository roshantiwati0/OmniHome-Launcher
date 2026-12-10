# Smart style: feature list

What the well-known "smart" launcher (version 6, with its paid Pro part) can do, and where
OmniHome's Smart style stands. Everything is free here. Only features and behaviour are
matched, no names, pictures or text are taken over.

Status: **Done** = works. **Partly** = works, but less than the original. **Missing** = not built.

Compiled and JVM unit-tested via Gradle (`LauncherCoreTest`). Still awaits live device/emulator UI testing.

## Home page

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Clean home page with clock | No | Done | Tap the clock to open the clock app |
| Clock looks | No | Done | Light, Bold, Stacked, Small |
| Date line | No | Done | Tap opens the calendar |
| Weather on home | No | Done | Needs location permission |
| Weather forecast on tap | Yes | Done | Panel with hourly and daily forecast, refresh button |
| Next calendar event | No | Done | Needs calendar permission |
| Next alarm | No | Done | Can be turned off |
| Battery on home | No | Done | Off by default |
| Music controls on home | No | Done | Shows only while something plays |
| Turn each info line on or off | No | Done | Settings, Home tab |
| Favourite apps: grid | No | Done | 3 to 6 in a row, names on or off |
| Favourite apps: flower | No | Done | One in the middle, the rest around it. Up to 12 apps |
| Favourite apps: arc | Yes | Done | Quarter circles in the bottom corner, right or left hand |
| Favourite apps: one row | No | Done | Scrolls sideways when it is long |
| Honeycomb and other extra layouts | Yes | Partly | Honeycomb layout added alongside grid, flower, arc, and row. |
| Add and remove home apps | No | Done | From the app menu or Settings, Home apps |
| Reorder home apps | No | Done | Touch drag-to-reorder on home icons (when home unlocked), plus Reorder mode & Settings list |
| Free placing of icons anywhere | Yes | Missing | Layouts place the icons |
| Folders on the home page | No | Done | `SmartConfig.homeFolders` across Grid, Flower, Arc, Row, and Honeycomb home layouts |
| Double tap an icon for a second app | Yes | Done | Hold the icon, "Double tap opens" |
| Swipe up on an icon for a second app | Yes | Done | Set under Edit in the app menu |
| Popup widget on an icon | Yes | Done | Hold the icon, "Popup widget". Swipe up on the icon to open it |
| Popup widget from another app's widget | Yes | Partly | Add it to the widget page first, then "Move one from the widget page" |
| Notification badges on icons | No | Done | Number, dot or off. Needs notification access |
| Search bar on home | No | Done | Can be hidden |
| Lock the home page | No | Done | Holding an icon no longer opens its menu |
| Long press empty space for the home menu | No | Done | Wallpaper, widgets, studio, settings, style |
| Icon size and label size | No | Done | Shared setting for all styles |

## App page

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Apps sorted into categories by themselves | No | Done | Guessed from the app's own category and name, on the phone |
| Category bar at the bottom | No | Done | |
| Category bar on the left or right side | No | Done | |
| Category names in the bar | No | Done | Bottom bar only |
| "All apps" tab | No | Done | |
| Add your own categories | Yes | Done | "+" in the bar or Settings, Categories |
| Rename a category | No | Done | Hold the tab or tap the pencil |
| Change a category's picture | No | Done | 30 pictures to choose from |
| Reorder categories | No | Done | Up / down in the list. No drag and drop |
| Delete a category | No | Done | Apps go back to their automatic category |
| Move apps between categories | No | Done | "Choose the apps" in the category editor, or Edit in the app menu |
| Drag an app onto a category tab | No | Done | Long-press drag app onto a category tab to move it, or edit via category checklist |
| Back to automatic categories | No | Done | Settings, Categories |
| Sort by name | No | Done | |
| Sort by most used | No | Done | Counts launches made from OmniHome |
| Sort by recently used | No | Done | |
| Sort by install date | No | Done | Newest first |
| Sort by icon colour | Yes | Done | |
| Own order by hand | Yes | Done | Manual sort mode (`MANUAL`) on the app page |
| Different sorting for each category | Yes | Done | Sort button on the app page or in the category editor |
| Grid or list view | No | Done | |
| Columns of the grid | No | Done | "Drawer columns" in Settings |
| Hide app names | No | Done | |
| Hide apps | No | Done | Hidden apps open only after the PIN |
| Rename an app, change its icon | No | Done | Edit in the app menu |
| App shortcuts in the long-press menu | No | Done | When OmniHome is the default launcher |
| Notifications in the long-press menu | No | Done | |
| Uninstall, app info | No | Done | |
| Folders inside the app page | Yes | Done | `SmartConfig.drawerFolders` in Smart app page (list & grid) and Settings > Home |
| New-app marker | No | Done | 3-day new-app indicator dot on recently installed apps |

## Search

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Search apps | No | Done | Shared search of OmniHome |
| Search contacts | No | Done | Needs contacts permission. Tap dials the number |
| Web search | No | Done | Opens the browser |
| Play Store search | No | Done | |
| Calculator and unit conversion | No | Done | |
| Phone settings shortcuts | No | Done | |
| Suggested apps and recent searches | No | Done | |
| Search as its own page | No | Done | Optional `Search` page in Page manager with inline calc/unit converter and web search. |
| Choose the web search engine | No | Done | Shared setting under Settings > Extras (Google, DuckDuckGo, Bing, Brave, Startpage, Ecosia). |

## Pages and widgets

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Widget page | No | Done | Widgets one under another |
| Widgets of other apps | No | Done | |
| Built-in clock, weather, calendar widgets | No | Done | Plus the widget studio |
| Several widget pages | Yes | Done | 1 to 4 swipeable Smart widget pages configured under Settings > Home |
| Free placing and resizing of widgets | Yes | Missing | Widgets are full width, order can be changed |
| Page manager | No | Partly | Turn pages on/off and reorder them left to right. No pages above or below home |
| News page | No | Partly | Reads RSS / Atom feeds you add yourself, straight from those sites. No ready-made news, off by default |
| Home button returns to the home page | No | Done | |
| Back returns to the home page | No | Done | Closes one thing at a time first |

## Look

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Ambient theme (colours from the wallpaper) | No | Partly | Panels and highlights follow the wallpaper. Text stays white |
| Adaptive icons | No | Done | |
| Icon shape | No | Done | 5 shapes |
| Icon packs | No | Done | |
| Custom icon for one app | No | Done | |
| Wallpaper dimming and blur | No | Done | |
| Ready themes | No | Done | 4 built in |
| Fonts for the whole launcher | Yes | Done | Shared Look > Launcher & label font applies across labels and widgets. |
| Online theme and wallpaper store | No | Missing | Needs a server |
| Ultra immersive mode | Yes | Done | Hides status and navigation bars |

## Gestures and security

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Double tap on the home page | No | Done | Default locks the screen (needs Accessibility) |
| Swipe up / down | No | Done | |
| Two-finger swipes, pinch | Yes | Done | |
| Home button action (hotkey) | Yes | Done | |
| Other hardware-key hotkeys | Yes | Done | Shared Settings > Gestures: Shake phone & Volume Up / Volume Down hold hotkeys |
| Gesture opens a chosen app | Yes | Done | Shared Settings > Gestures > `Open app` with per-gesture app picker |
| Lock apps with a PIN | Yes | Done | Fingerprint or face too |
| Hidden apps behind the PIN | Yes | Done | |
| Backup and restore | No | Done | One file with everything |
| Smart lock screen | Yes | Missing | Not possible for a launcher on current Android |
| Screen-off by double tap | Yes | Done | Through the Accessibility service |

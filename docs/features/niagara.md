# Wave style: feature list against Niagara Launcher + Pro

The Wave style of OmniHome copies the features and behaviour of Niagara Launcher, with the Pro features free.
Only behaviour is copied. No name, logo, icon, wallpaper or text of that app is used.

Status: **Done** = works. **Partly** = works with limits (see note). **Missing** = not built.
"Shared" in a note means the feature comes from a part of OmniHome that all four styles use.

Compiled and JVM unit-tested via Gradle (`LauncherCoreTest`). Live device/emulator UI testing is pending.

## Home screen and favourites

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Favourites list on the home screen | No | Done | One list, reachable with one thumb. |
| Tap a favourite to open it | No | Done | |
| Add / remove a favourite | No | Done | Hold an app > Add to / Remove from favourites. Also in Edit favourites. |
| Change the order of favourites | No | Partly | Edit favourites page with up / down arrows. No drag and drop. |
| Unlimited favourites | No | Done | The list scrolls when it is longer than the screen. |
| Starter favourites on first run | No | Done | 8 common apps are picked. |
| Left / right alignment of names | No | Done | Settings > Home > Names on the. |
| Alphabet on left or right edge (one-hand use) | No | Done | Settings > Home > Alphabet on the left edge. |
| Centre alignment of names | No | Done | Settings > Home > Names on the > Centre. |
| Show or hide app icons | No | Done | |
| Text size | No | Done | 80% to 130%. |
| Space between names | No | Done | |
| Font choice | Yes | Partly | 6 built-in font families. No custom font file. |
| Hide the status bar | No | Done | Shared: Settings > Extras > Hide status and navigation bars. |
| Long press on empty space opens the home menu | No | Done | Shared home menu. |
| Home button returns to favourites | No | Done | Closes list, pop-up and menu. |
| Back closes one thing at a time | No | Done | Pop-up, menu, list, editor each close with Back. |
| Reset the home screen | No | Done | Shared: Settings > Home. Pop-up folders are kept. |

## Alphabet and app list

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Wave alphabet on the screen edge | No | Done | Letters bulge towards the finger. |
| Slide over letters to jump in the app list | No | Done | |
| Letter pop-out bubble | No | Done | Can be turned off. |
| Vibration on each letter | No | Done | Can be turned off. |
| Full app list, A to Z | No | Done | Swipe up, slide the alphabet, or use the round button. |
| Only letters that have apps are shown | No | Done | |
| "#" group for names that start with a digit or symbol | No | Done | |
| Open an app straight from the alphabet (lift on a name) | No | Done | Settings > Home > Tap edge letter to open first app (`directAlphabetLaunch`). |
| Recently installed apps marked | No | Done | 3-day new-app indicator dot on recently installed apps |
| Work profile apps | No | Done | Multi-profile work apps loaded via Android `LauncherApps.profiles` with work badge. |

## Search

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Search apps by typing | No | Done | Search field on top of the app list. |
| Enter opens the first result | No | Done | With no app found it searches the web. |
| Search contacts | Yes | Partly | Shows people with a phone number, tap opens the dialer. Needs Contacts permission. No direct message or e-mail. |
| Search the web | No | Done | Row at the end of the results. |
| Search the app store | No | Done | Row at the end of the results. |
| Calculator in search | Yes | Done | Inline math and unit conversion works directly in Wave search (`SmartMathEvaluator`). |
| Search app shortcuts | Yes | Done | Wave search queries app shortcuts across matched & top apps with tap-to-launch |
| Search hidden apps | No | Partly | `showSearchHiddenPrompt` offers one-tap PIN vault unlock when typing a hidden app's name. |

## Notifications

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Notification text next to the app name | No | Done | Needs Notification access. |
| Notification dot | No | Done | With a count when there is more than one. |
| "Only a dot" mode | No | Done | Hides the text. |
| Tap the notification text to open it | No | Done | Runs the notification's own action. |
| Read all notifications of an app in its pop-up | No | Done | Up to 5 at once. |
| Reply from the launcher | No | Done | In the pop-up, for apps that allow direct reply. |
| Dismiss one notification | No | Done | In the pop-up. Also as a swipe action. |
| Clear all notifications of an app | No | Done | In the pop-up, or as a swipe action. |
| Notification summary line | Yes | Partly | "3 new: name, name, name". It is a plain count and sender list, not a written summary. |
| Hide the notifications of chosen apps | No | Done | In the pop-up. Undo for all in Settings. |
| Other notification action buttons (Mark as read, Archive) | No | Done | Action buttons from notifications render and trigger directly inside the pop-up card. |
| Notification pictures and chat avatars | No | Done | Conversation/large notification avatars extracted and shown in pop-ups. |
| Media notification as a player | No | Done | See media player below. |

## Swipe actions and pop-ups

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Swipe on an app to open its pop-up | No | Done | The row follows the finger. |
| App shortcuts in the pop-up | No | Done | Up to 5. Needs OmniHome as the default home app. |
| Pop-up shows notifications | No | Done | |
| Folder inside a pop-up (app folders) | Yes | Done | Pop-up > Add a folder or widget here. Name it and choose the apps. |
| Widget inside a pop-up (pop-up widget) | Yes | Partly | Works. You first add the widget to the home, then move it into the pop-up. One widget per pop-up. |
| Custom swipe action per direction | Yes | Partly | Right and left each: pop-up, second app, clear notifications, nothing. The same choice for all apps. |
| Swipe opens another app | Yes | Done | "Second app", set per app under Hold > Edit. |
| Swipe runs a chosen shortcut | Yes | Done | `WaveSwipeAction.SHORTCUT` with app shortcut picker in the pop-up |
| Mark on names that have a folder or widget | No | Done | Small folder / widget mark. |
| Hold an app for the full menu | No | Done | Shared menu: edit, hide, lock, app info, uninstall. |

## Top widget (date, weather and more)

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Date | No | Done | Tap opens the calendar app. |
| Clock | No | Done | Tap opens the clock app. Can be hidden. |
| Weather | Yes | Done | Temperature and condition. Needs Location. Tap refreshes. |
| Weather forecast pop-up | Yes | Missing | Add the "Weather week" widget instead. |
| Battery level | No | Done | Turns red at 15% or less. |
| Next alarm | No | Done | Tap opens the clock app. |
| Next calendar event | Yes | Partly | One event, one line. No agenda list, no tap on the event itself. |
| Turn each line on or off | No | Done | |
| Charging state | No | Done | |
| Earbuds battery | Yes | Done | Shows connected Bluetooth device name & battery % in Wave header & media strip when reported |

## Media player

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Player strip on the home while music plays | No | Done | Title, artist, cover. |
| Play / pause, next, previous | No | Done | |
| Tap opens the music app | No | Done | |
| Can be turned off | No | Done | |
| Seek bar | No | Done | Interactive media progress scrubber wired to `MediaController.transportControls.seekTo`. |

## Widgets

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Widget above the favourites | No | Done | Built-in widgets, designed widgets and widgets of other apps. |
| Widget stack (several widgets in one place) | Yes | Done | Swipe sideways, dots show the position. |
| Unstacked widgets | No | Done | Shows all assigned Wave widgets cleanly inside scrollable container when stack is off |
| Move, restyle, remove a widget | No | Done | Long press on the widget. |
| Resize a widget | No | Done | Per-widget height presets & `-20/+20 dp` steppers in Wave widget menu & Settings |
| Widget in a pop-up | Yes | Partly | See pop-ups. |

## Apps: hide, rename, icons

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Hide apps | No | Done | Shared. Hidden apps sit behind the PIN. |
| Rename apps | No | Done | Shared: Hold > Edit. |
| Custom icon per app | Yes | Partly | Shared: any picture from the phone. No choosing a single icon out of an icon pack. |
| Icon packs | No | Done | Shared: Settings > Look. |
| Icon shape | No | Done | Shared: Settings > Look. |
| One-colour icons | Yes | Partly | Grey, or painted in the highlight colour. The icons are recoloured, not redrawn as line icons. |
| Android themed (monochrome) icons | No | Done | `WaveIconLook.THEMED` renders monochrome/tinted icons with wallpaper accent theme colors |
| Icon size | No | Done | Shared: Settings > Home > Icon size. |
| Lock an app with PIN or fingerprint | No | Done | Shared. Extra to the original. |

## Colours and look

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Highlight colour from the wallpaper | No | Done | Dots, active letter, bubble, round button. Shared theme colour. |
| Pick your own highlight colour | Yes | Done | Shared: Settings > Look. |
| Text stays readable on any wallpaper | No | Partly | Text shadow plus "Darken wallpaper". No automatic dark / light text. |
| Light theme (dark text) | No | Done | Shared Settings > Look > Appearance (`Light`, `Dark`, `Auto`). |
| Blur behind pop-ups | Yes | Done | Shared Liquid Glass styling (`omniLiquidGlass`) + window blur support. |
| Built-in wallpapers | Yes | Done | Shared Wallpaper Sets and Day/Night wallpapers work on Wave home too. |

## Round button and gestures

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Round button on the home screen | No | Done | Can be hidden. |
| Tap action of the button | No | Done | Quick actions, search or all apps. |
| Quick actions menu | Yes | Done | Customizable action selection and order via Wave Settings > Quick actions menu |
| Swipe up / swipe down on the home | No | Partly | Shared gesture settings. Off while a long favourites list scrolls. |
| Double tap to lock | No | Done | Shared. Needs Accessibility. |
| Pinch and two-finger gestures | Yes | Done | Shared. |
| Gesture opens a chosen app | Yes | Done | Shared Settings > Gestures > `Open app` with per-gesture app picker |

## Other

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Backup and restore | No | Done | Shared. Wave settings and pop-ups are in the file. |
| Settings page for this style | No | Done | Settings > Home, while the Wave style is active. |
| Screen-time / app usage hints | Yes | Done | `Screen time under favourites` in Settings > Home (needs App usage access). |
| Landscape and tablet layout | No | Partly | Shared `Allow landscape home screen` unlocks sensor orientation rotation. |
| Sync between devices | Yes | Missing | |

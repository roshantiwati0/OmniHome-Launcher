# Built-in widgets: feature list

This list compares OmniHome's built-in widgets with what two well-known widget apps offer,
including their paid features. Everything here is free in OmniHome.

Status words: **Done** = works now. **Partly** = works with a limit, see the note. **Missing** = not built.

Compiled and JVM unit-tested via Gradle (`LauncherCoreTest`). Live device/emulator UI testing is still pending.

Where the code is: `app/src/main/java/com/omnihome/launcher/ui/widgets/`
(`ReadyMadeWidgets.kt`, `MoreWidgets.kt`, `WidgetData.kt`, `WidgetPicker.kt`, `WidgetEditorParts.kt`).

## Widget types

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Digital clock | No | Done | 6 designs: classic, stacked, bold, with seconds, time only, dot matrix. |
| Analog clock, several faces | Some faces paid | Done | 6 faces: classic, minimal, numbers, roman, dots, bold. Second hand on/off |
| Flip clock | Paid | Done | 3D split-flap `rotationX` flip animation on hour/minute changes; respects Reduce Motion |
| Word clock | Paid | Done | Time written in words |
| World clock | Paid | Done | List or dial design. Search every time zone, up to 8 cities |
| Date | No | Done | 4 designs: day card, long date, week strip, day of year |
| Month calendar | No | Done | Monday or Sunday first. Dots on days with events |
| Calendar events list (agenda) | No | Done | Reads the phone calendar. Look ahead 1 to 30 days |
| Next event | No | Done | One line with the next event |
| Countdown / day counter | No | Done | 3 designs: days, days-hours-minutes, progress ring. Counts up after the day |
| Yearly countdown (birthday) | Paid | Done | "Every year" switch |
| Day, week, month, year progress | Paid | Done | Bars or rings |
| Battery | No | Done | 4 designs: phone and earbuds, phone ring, bar, big number |
| Earbuds battery | Paid | Partly | Only for Bluetooth devices that report their battery to Android |
| Weather now | Paid | Done | Free online weather service, needs location |
| Weather hourly | Paid | Done | Next hours with icons and rain chance |
| Weather daily (week) | Paid | Done | 7 days with low and high bars |
| Weather details | Paid | Done | Feels like, humidity, wind, rain chance, UV, pressure |
| Air quality | Paid | Done | US AQI. Hidden where the service has no reading |
| Celsius / Fahrenheit | No | Done | Per widget |
| Choose a fixed city for weather | Paid | Done | Optional `Fixed city` field on Today weather widget via Open-Meteo geocoding. |
| Weather radar / maps | Paid | Missing | |
| Tides | Paid | Missing | No free data source |
| Sunrise and sunset | Paid | Done | Worked out on the phone. Arc design or list with twilight and golden hour |
| Moon phase | Paid | Done | Worked out on the phone. Name, percent lit, days to full and new moon |
| Moonrise and moonset times | Paid | Done | Offline lunar ephemeris computes local Rise & Set beside phase and illumination |
| Stars / planets | Paid | Missing | |
| Photo | No | Done | Fill or show whole photo |
| Photo album slideshow | Paid | Done | Up to 30 photos, speed 4 s to 1 hour, shuffle, tap for next |
| Photo with time or date on top | Paid | Done | Caption, time, date, or both |
| Pick a whole gallery album | Paid | Missing | You pick the photos one by one in the file picker |
| Photo filters and crop position | Paid | Partly | Darken, blur and colour tint for background photos. No crop tool |
| Step counter | No | Done | 3 designs. Own goal. Shows a clear message if no sensor or no permission |
| Distance and energy | Paid | Partly | Estimated from steps, and labelled as estimates |
| Activity rings | Paid | Partly | 3 rings: steps, distance, energy. Distance and energy are estimates |
| Heart rate, sleep, workouts | Paid | Missing | Needs Health Connect, not added |
| Step history chart (week) | Paid | Done | `Weekly` variant on Step counter widget using daily stored step totals. |
| Reminders / to-do | No | Done | Tick, add, delete, hide finished, own heading |
| Reminder due dates | No | Done | Set in the editor. Overdue shows in red |
| Reminder alerts (notifications) | No | Done | Tasks with scheduled reminders fire local notifications (`TodoReminderReceiver`). |
| Several separate lists | No | Done | Optional `listId` tag scopes each to-do widget and `+` additions. |
| Note | No | Done | Tap to edit |
| Quotes | No | Done | 23 built-in, or your own list. New one each day or hour |
| Custom text | No | Done | Heading, text, alignment, size |
| Blank space widget | No | Done | Empty spacer |
| Music / now playing | Paid | Done | Row or cover design. Play, pause, next, previous. Needs notification access |
| System (RAM, storage) | Paid | Done | |
| Search bar | No | Done | |

## Sizes and placing

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Small, medium, large sizes | No | Done | On the grid: 2×2, full width × 2, full width × 4. Resize from the widget menu |
| Widgets adapt to their size | No | Done | Text and rings scale, rows are dropped when there is no room |
| Extra large size | Paid | Partly | Any size can be set by resizing on the grid, there is no fourth button |
| Add to Today view / widget page / list | No | Done | Depends on the launcher style |
| Duplicate a widget | No | Done | Menu > Duplicate in desktop grid (Grid/iOS) and list styles |
| Change the widget type later | No | Done | Editor > Design > Widget type |
| Lock screen widgets | Paid | Missing | A launcher cannot draw on the Android lock screen |

## Style of one widget

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Background: colour | No | Done | |
| Background: gradient | Some paid | Done | Two colours and a direction slider |
| Background: photo | Paid | Done | With darken and blur (blur needs Android 12+) |
| Background: glass / clear | No | Done | |
| See-through level | No | Done | |
| Colour tint over the background | Paid | Done | Colour and strength |
| Full colour picker | Paid | Done | Colour, strength, brightness sliders and hex code |
| Text colour and highlight colour | No | Done | |
| Font choice | Some paid | Partly | 12 fonts that are on every Android phone. No extra font files, no font import |
| Text size | No | Done | 70% to 140% |
| Border width and colour | Paid | Done | |
| Corner radius | No | Done | 0 to 48 |
| Shadow / glow on text | Paid | Done | `WidgetStyle.textShadow` toggle in Look editor and rendered across widgets |
| Text alignment | No | Done | `WidgetStyle.textAlign` (Left / Centre / Right) in Look editor and built-in widgets |
| Live preview while editing | No | Done | |

## Themes and gallery

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Ready looks gallery | Many paid | Done | 29 looks in 5 groups: Basic, Gradient, Pastel, Neon, Minimal |
| Save your own look | Paid | Done | "Save this look", shown under Mine (up to 24) |
| Use one look on all widgets | Paid | Done | "Use this look on all widgets" |
| Pick the look before adding | No | Done | Gallery at the top of the widget list |
| Pick the design before adding | No | Done | Design pills under each preview |
| Filter the list by kind | No | Done | Clock, Calendar, Weather, Health and so on |
| Online gallery of community widgets | Paid | Missing | No server |
| Share / import a widget design | Paid | Done | Single-widget `OMNIB1:` copy/share code and Paste-to-import dialog |
| Full home-screen themes (wallpaper + icons + widgets in one tap) | Paid | Missing | Launcher theme packs exist elsewhere in settings, they do not restyle these widgets |
| Icon themes (custom app icons) | Paid | Missing | Not part of this area. The launcher supports icon packs and custom icons per app in its own settings |

## Timed widgets

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Widget switches to another design on a schedule | Paid | Done | Editor > Timed. Any number of timed designs |
| Start and end time, over midnight | Paid | Done | Time picker. "The next day" is shown when it runs over midnight |
| Days of the week | Paid | Done | Tap the day circles |
| Timed design can be a different widget type | Paid | Done | Full editor for each timed design (type, design, look, tap) |
| Turn a timed design on or off | Paid | Done | |
| Switch by weather or location | Paid | Partly | Timed rules can trigger on weather (`Rain`, `Clear`, `Cloudy`, `Cold <=10°C`, `Hot >=30°C`). No geofence |

## Tap action

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Tap opens an app | Paid | Done | Editor > Tap > Open an app, with app search |
| Tap runs a launcher action | Paid | Done | Search, drawer, Control Center, flashlight, lock, and others |
| Tap opens a web link or shortcut | Paid | Done | Editor > Tap > Open web URL and Open app shortcut picker |
| Widget's own taps | No | Done | Tick a task, next photo, refresh weather, music buttons, open calendar |

## Rules kept

- No made-up data. A widget without real data shows why and what to tap (location, calendar, steps, notification access).
- No other app's name, logo, art, fonts or text is used.
- Back closes one level at a time in the editor: sub page, then timed design, then the editor.

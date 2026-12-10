# Widget studio (layer-based widget designer)

What a full layer-based widget designer offers, and where OmniHome's widget studio stands.
"Premium?" = normally a paid feature in such apps. Everything is free here.
Status is honest: Done = works, Partly = works with limits, Missing = not built.
Compiled and JVM unit-tested via Gradle (`LauncherCoreTest`); still needs live device/emulator UI verification.

## Layer types

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Text layer | No | Done | Any text, mixed with live values |
| Live values in text | No | Done | About 50 tags: time, date, battery, weather, calendar, steps, music, device, storage |
| Your own date format | Yes | Done | `{df:EEE d MMM}` style tag |
| Seconds in text / clock | No | Done | Ticks every second only when a layer needs it |
| Maths / if-else formulas in text | Yes | Done | `{calc: ...}`, `{if: ...?a:b}`, and `{countdown:YYYY-MM-DD}` with nested tag support |
| Rectangle, ellipse, line | No | Done | |
| Triangle, polygon, star | No | Done | 3 to 12 sides or points, star depth |
| Free-drawn / custom path shape | Yes | Missing | |
| Photo layer | No | Done | From phone storage, fill or fit |
| Photo cut to a shape | Yes | Done | Round corners, ellipse, triangle, polygon, star |
| Album art layer | Yes | Done | Cover of the playing song, needs notification access |
| Icon layer | No | Done | 70 material icons |
| Live icons | Yes | Done | Weather now, play/pause, battery state |
| Ring progress | No | Done | Follows battery, steps, RAM, storage, day, hour, week, month, year, song, brightness, volume, Bluetooth battery |
| Arc progress | No | Done | Start angle and length |
| Bar progress | No | Done | Flat or tall (fills upward) |
| Chart layer | Yes | Done | Bars, line, filled line across hourly/daily weather and 7-day steps history |
| Charts for steps / battery history | Yes | Partly | 7-day steps chart (`STEPS_WEEK`) from real step history; no battery history chart |
| Analog clock | No | Done | Face, hour marks, seconds hand, outline |
| Tap area (invisible button) | No | Done | Dashed outline shows only in the editor |
| Groups | No | Partly | Grouped layers move together; no group resize / rotate, no nesting |
| Calendar event list / month grid layer | Yes | Missing | Only the next event as text |
| Health data beyond steps | Yes | Missing | Only steps exist on the phone side |
| Map / location layer | Yes | Missing | |
| Countdown to a date | Yes | Done | `{countdown:YYYY-MM-DD}` live day counter tag alongside days left this year |

## Per-layer options

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Position | No | Done | Drag, sliders, tiny-step buttons |
| Size | No | Done | Drag handle or sliders; text scales its font |
| Rotation | No | Done | Drag handle or slider, snaps to 45° |
| Opacity | No | Done | |
| Colour | No | Done | Swatches, wallpaper colours, custom hex + red/green/blue/solid sliders |
| Gradient fill | Yes | Done | Text, shapes, rings, arcs, bars, charts; any direction |
| Outline (stroke) | No | Done | Shapes, photos, clock |
| Shadow | Yes | Done | Text and shapes: blur, colour, offset |
| Corner radius | No | Done | Rectangles, photos, flat bars |
| Font | No | Done | 6 system font families |
| Import your own font file | Yes | Missing | |
| Font weight, italic, underline | No | Done | Thin to Black (as far as the font has them) |
| Text size, alignment, letter spacing | No | Done | |
| Upper / lower case | No | Done | |
| More than one line, line height | No | Done | Up to 6 lines |
| Auto-shrink text to fit | Yes | Done | `WidgyLayer.autoShrink` fits text font size within layer bounds |
| Blend modes | Yes | Done | Multiply, screen, overlay, add, darken, lighten, difference. Needs a look on a real phone |
| Show only when… (conditions) | Yes | Partly | 11 fixed rules (charging, battery low, music, day/night, Wi-Fi, event, weather). No free formulas |
| Tap: launcher action / open app | No | Done | |
| Tap: open a link | No | Done | Web, tel:, mailto: and other links |
| Tap: play/pause, next, previous | Yes | Done | Sent to the playing music app |
| Blur / image filters on a layer | Yes | Partly | Per-layer `blurDp` (`RenderEffect` on Android 12+, dim/scrim fallback on API 29-30) and photo `imageFilter` presets |

## Editor

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Live canvas | No | Done | Real data while you edit |
| Tap to select, drag to move | No | Done | Picks the layer under the finger, front first |
| Resize and rotate handles | No | Done | |
| Snapping and guide lines | No | Done | To widget edges/centre and other layers; can be turned off |
| Line up with widget (left, centre, right, top, middle, bottom) | No | Done | |
| Line up / spread several layers | No | Done | Same left-right, same up-down, spread across / down |
| Layer list | No | Done | Front layer on top |
| Reorder | No | Done | Forward, back, to front, to back (buttons, not drag) |
| Lock, hide, duplicate, delete, rename | No | Done | |
| Select several layers | No | Done | Group, ungroup, hide, lock, duplicate, delete, move together |
| Undo / redo | No | Done | 80 steps; one slider drag = one step |
| Ask before leaving unsaved work | No | Done | Save / keep editing / discard |
| Zoom the canvas / pixel grid | No | Done | `1x` / `1.5x` / `2x` canvas zoom, Pan mode / two-finger pan, and toggleable grid overlay |
| Copy style from one layer to another | Yes | Done | Copy / Paste style on layer row, Look tab, and multi-selection |
| Rulers / exact pixel number entry | No | Partly | Exact numeric `%` X/Y/W/H inputs alongside sliders and step buttons (% units, not px) |

## Widget

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Sizes small / medium / large | No | Done | Presets 2×2, 4×2, 4×4, plus strip, tall and any cell count |
| Background: glass, solid, gradient | No | Done | Gradient direction |
| Background: transparent | Yes | Done | Wallpaper shows through (real transparency, not a screenshot crop) |
| Background: photo | No | Done | With darken slider |
| Real blur behind the widget | Yes | Missing | "Glass" is a see-through tint, not a blur |
| Border and corner radius | No | Done | |
| Light and dark looks | Yes | Done | A second look used in dark mode; edit each one on its own |
| Tap on the whole widget | No | Done | |

## Designs and sharing

| Feature | Premium? | Status | Note |
|---|---|---|---|
| Save designs | No | Done | No limit on how many |
| Starter gallery | No | Done | 10 own designs, all with live data |
| Online gallery of other people's designs | Yes | Missing | No server; share codes instead |
| Share as text code | Yes | Done | One line starting `OMNIW1:`; photos are not included |
| Send with any app | Yes | Done | Android share sheet |
| Save to / open from a file | Yes | Done | |
| Paste a code to import | Yes | Done | Also reads the older plain-text format |
| QR code sharing | Yes | Missing | Not wanted |
| Duplicate a design | No | Done | |
| Slots: see designs placed on home | No | Done | "On your home screen" list |
| Slots: show another design in a placed widget | Yes | Done | Keeps place and size |
| Slots: remove from home, add to home | No | Done | |
| Edits update every placed copy | No | Done | |
| Delete a design | No | Done | Asks first; removes it from home too |
| Lock screen / system home-screen widgets | Yes | Missing | Designs live inside OmniHome only |
| Backup of all designs in one file | Yes | Done | Export all designs / Import designs JSON bundle (`.json` or clipboard) in Studio |

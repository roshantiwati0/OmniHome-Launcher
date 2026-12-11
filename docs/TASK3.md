# OmniHome — round 3 (owner tested v1.7 on the phone and sent reference videos)

Project: `C:\Users\rosha\Downloads\All Project\Loaucher`. Read `docs/TASK.md` (rules) first; all rules still apply.
**Do not commit and do not push** (last two rounds you committed anyway — this time leave everything uncommitted).
Owner's phone: iQOO Neo 10R, Android 15, 6.78" screen, 1260 x 2800 px, ~ 411 dp wide.

Reference pictures (frames taken from the owner's videos) are in `docs/ref/` — look at them before you start:
- `docs/ref/workbench-1.jpg`, `docs/ref/workbench-2.jpg` — vivo's official Origin Workbench demo, frame by frame.
- `docs/ref/open-close-animation.jpg` — the app open / close animation the owner wants (top row: open, bottom row: close).

Order of importance: 1, 2, 3, then 4.

---

## 1. App open / close animation exactly like `docs/ref/open-close-animation.jpg`

What the reference shows (it is a third-party launcher, so this is possible for us):
- **Open:** finger taps the icon → a **rounded card grows out of the icon** to full screen in about 300 ms
  (spring, slight overshoot-free), the card has the app's background colour with the app icon in its centre,
  the icon fades out as the card grows; when the card is full screen the real app appears (no second system
  animation on top).
- **Close (Home / back gesture to the launcher):** the screen starts as a full-screen card (app colour + icon)
  and **shrinks back into the same icon's position** in about 350 ms, corners getting rounder, while the home
  screen behind it scales from 0.94 → 1.0 and fades in. The icon in the grid is hidden until the card lands, then
  shown (small 1.0 → 1.06 → 1.0 pulse).

How to build it (new file `ui/components/AppLaunchAnimator.kt`, plus small hooks):
- Overlay composable drawn above everything in `MainActivity` (a full-size `Box` at the top of the z-order).
- Animate a `Rect` (from icon bounds → full screen `Rect(0,0,w,h)`) and a corner radius (icon corner → screen
  corner ~ 40 dp) with `Animatable` + spring (`Motion.kt` presets, respect speed scale and Reduce motion).
- Card colour: dominant colour of the icon (`androidx.palette` is already a dependency — check `build.gradle.kts`),
  or white / near-black by theme if no colour is found. Icon drawn in the middle at 64 dp, alpha 1 → 0 during open.
- **Open order:** start the card animation, and at ~75 % progress call the real launch with
  `ActivityOptions.makeCustomAnimation(context, R.anim.omni_fade_enter_fast /*80 ms alpha 0→1*/, R.anim.omni_hold)`
  so the app simply appears over the finished card. Keep the old system animations as other choices.
- **Close:** remember `lastLaunchedKey` + its bounds when launching. In `onResume` / `onWindowFocusChanged(true)`
  of `MainActivity` (only if the launcher came back from that app and less than ~10 min passed), start the shrink
  animation from full screen to the icon's **current** bounds (re-read from the bounds map; if the icon is not
  on the visible page, shrink to the screen centre and fade).
- Every launch path must go through the same function, so every place (home, dock, folders, drawer, search,
  Smart pages, Wave list, iOS pages, App Library, edge panel, Workbench) gets the animation. Paths without bounds
  must still look good (card grows from the screen centre).
- Settings > Animations: make this effect the **default** ("Icon zoom — like the reference"), keep the others,
  and make the preview box play exactly this.
- It must be smooth at 120 Hz: draw with `graphicsLayer` / `drawBehind`, no recomposition per frame of big trees.

## 2. Origin Workbench — work like `docs/ref/workbench-1.jpg` / `workbench-2.jpg`

What the reference shows (please study the frames):
- The current app is shown as a **large card**, almost full screen, with rounded corners.
- Along the **left screen edge** there is a **vertical stack of the other workbench apps** as thin cards peeking
  in (only ~16–24 dp of each visible, stacked from top to bottom, slight 3D tilt).
- Swiping the current card sideways flips / slides it away in 3D and the next app comes forward; tapping a peeking
  card brings that app forward.
- Content (a photo) is dragged from one app into another.
- It is used **while inside the apps**, not only from a separate launcher screen. The owner's complaint:
  "what you made has to be opened separately".

What we can do as a launcher (be honest, but get as close as possible):
- **Workbench strip that works inside every app:** an always-available edge strip on the left edge drawn by the
  accessibility service as `TYPE_ACCESSIBILITY_OVERLAY` (no extra permission — accessibility is already needed for
  split screen). New file `services/WorkbenchOverlay.kt`, started/stopped from `OmniAccessibilityService`.
  - Collapsed: a thin handle (4 dp x 64 dp, adjustable position) on the left edge.
  - Swipe right from the handle (or tap it) → the strip slides in: the apps of the current workbench as a vertical
    stack of rounded cards with app icon + name + app colour (looks like the peeking stack in the reference), plus
    "+" to add the app that is currently open (`rootInActiveWindow?.packageName` / window events), and a small
    "Split" button (opens the top two in split screen using the existing split flow).
  - Tap a card → switch to that app (launch with the existing intent, `FLAG_ACTIVITY_NEW_TASK`, with a custom
    slide/3D-like `res/anim` so it feels like the card comes forward). Swipe a card out → remove it.
  - Swipe the strip away / tap outside → collapse.
  - The currently open app is highlighted. Up to 5 apps (OriginOS limit).
  - Setting: Workbench > "Show Workbench handle in all apps" (on by default when accessibility is on), side, height.
- **Opening Workbench from anywhere:** the handle above; a gesture in Settings > Gestures; and long-press an app
  icon → "Add to Workbench" (adds to the strip, does not open a separate screen).
- Keep the existing `WorkbenchScreen` only as the place to **edit / save sets**; it must not be the only way.
  Opening a saved set fills the strip with its apps and opens the first one.
- Drag-and-drop of content between apps is a system feature — **do not fake it**, just mention it in the doc as
  not possible.

## 3. Sizes must fit the phone's width — iOS style first

The owner: "apps look too big and different; it must look like a real iPhone home screen, matched to my phone's
width". Today the sizes are fixed `dp` values (e.g. `iconSize = 52.dp`, paddings 18 dp) that were not measured.

Make **all sizes in the iOS style derived from the screen width** (`BoxWithConstraints` → `val w = maxWidth`,
see rule about copying `maxWidth` into a `val`). Real iPhone home screen proportions (iPhone 15/16, 393 pt wide)
— use these ratios of the width `w`:

| Thing | Ratio of width | at 393 → | at 411 dp (owner) |
| --- | --- | --- | --- |
| Columns | 4 | | |
| App icon size | 0.153 w | 60 | ~63 dp |
| Icon corner (squircle) | 0.225 × icon | 13.5 | ~14 dp |
| Left / right page margin | 0.069 w | 27 | ~28 dp |
| Horizontal gap between icons | (w − 2 margin − 4 icon) / 3 | 33 | ~34 dp |
| Row height (icon + label + gap) | 0.24 w | ~94 | ~99 dp |
| Rows on a page | 6 (+ widgets take rows) | | |
| Top of first row below status bar | 0.065 w | ~26 | ~27 dp |
| Label text | 12 sp, white, 1 line, ellipsis, soft shadow, ~5 dp below icon | | |
| Dock height | 0.245 w | 96 | ~100 dp |
| Dock side margin / bottom margin | 0.03 w | 12 | ~12 dp |
| Dock corner radius | 0.087 w | 34 | ~36 dp |
| Dock icons | 4, same icon size, no labels | | |
| Search pill above dock (instead of page dots) | height 0.076 w, width ~ 0.22 w, "Search" with icon | 30 | ~31 dp |
| Widgets small / medium / large | 2x2 / 4x2 / 4x4 cells, corner 0.056 w (22) | | |
| Folder icon | same size as an app icon, 3x3 mini icons inside, blurred glass | | |

Apply the same thinking to the **App Library**, **folders open view**, **Today view widgets**, jiggle mode,
and the settings "icon size" slider (slider changes the ratio, default = the iPhone ratio above).

Then do the same for **Nova, Smart and Wave**: no hard-coded icon sizes; derive from the width and the column
count, so the grid always fills the width nicely on any phone. Test the maths for widths 360, 393, 411, 480 dp.

## 4. Nova style: look like OriginOS 7 / ColorOS 16 by default

The owner wants the Nova style (it is the "Android" style) to look like a modern vivo OriginOS 7 / OPPO ColorOS
home by default, while keeping every Nova option:
- 4 or 5 columns (default 4 on this phone), large rounded-square icons with soft shadow, labels 11–12 sp.
- Floating glass dock (rounded, blurred, slightly lighter than the wallpaper), no labels in the dock.
- Small pill page indicator above the dock; swipe down anywhere → search / notifications (setting).
- Large rounded widgets (corner ~24 dp) with glassy background; atomic/big cards already exist — use them in the
  default layout example.
- Folder: rounded large card with blur, app grid 3x3, title on top, opens with spring from the folder icon.
- Smooth spring scrolling between pages, slight parallax of the wallpaper.
Copy only the look and behaviour, no vivo/OPPO names, logos, icons or wallpapers.

## 5. Finish

- Back closes one level everywhere you touched; nothing overlaps status / navigation bars.
- Update `docs/features/originos-and-more.md` (status column) and add a section "Round 3" listing what changed
  and anything not possible.
- Do not run a Gradle build. Do not commit. Do not push.

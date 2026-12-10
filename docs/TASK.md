# OmniHome — full task brief (everything the owner has asked for, from the start)

This file is the single source of truth for what OmniHome must become. Read it fully before writing code.
Then read `README.md` and every file in `docs/features/` to see what already exists.

---

## 1. The idea

One Android launcher that replaces several paid apps. Everything is **free**, no account, no ads, no tracking.

The launcher must contain, and let the user switch between at any time **inside the app**:

| Style in OmniHome | Must behave like | Includes their paid features |
| --- | --- | --- |
| Nova (`HomeMode.GRID`) | Nova Launcher + Prime | yes |
| Smart (`HomeMode.SMART`) | Smart Launcher 6 + Pro | yes |
| Wave (`HomeMode.WAVE`) | Niagara Launcher + Pro | yes |
| iOS (`HomeMode.IOS`) | "Launcher iOS" type launchers | yes |

Plus widgets and a widget designer that work like:

| Part | Must behave like |
| --- | --- |
| Built-in widgets | Color Widgets + Widgetsmith (incl. premium) |
| Widget studio | Widgy (layer-based designer, incl. premium) |

The owner's words: "I want it exactly the same way" — same features, same behaviour, same feel.
Copy **features and behaviour only**. Never copy another app's name, logo, icons, artwork, wallpapers or text into the UI.

Target phone of the owner: **iQOO Neo 10R** (Android 15, Snapdragon 8s Gen 3, 120 Hz AMOLED). minSdk of the app is 29.

---

## 2. History (what was asked, in order)

1. The first version (made earlier) was broken: Smart mode crashed, data was fake, 70–80% of features were missing.
   → Rebuilt: data layer, view model, all four styles, drawer/search, widgets, studio, settings, onboarding.
2. **Self-update system**: when the owner changes code and pushes to GitHub, installed apps must update themselves.
   → Done and published. Every push to `main` builds a signed APK and a release with `update.json`.
   The app reads it in Settings > Update & backup. **Do not touch this system** (see rules).
3. **Back button bug**: pressing Back left the whole screen at once.
   → Fixed in v1.4: Back closes one thing at a time. Keep it that way in everything new.
4. **Feature parity with each app including premium**: make a full feature list per app (small and big), build what is
   missing, then check if it is the same or different.
   → First round done in v1.5. Lists with Done / Partly / Missing are in `docs/features/*.md`.
   **All items still marked Missing or Partly there are still wanted.**
5. **Flagship phone customization**: everything that flagship phones offer for customization and that a launcher can do.
6. **vivo OriginOS 7** features, especially **Origin Workbench**, opened exactly like on OriginOS 7.
7. Features from **other phones** too (Samsung, Xiaomi, iPhone, Pixel, OPPO/OnePlus, Nothing).
8. **Not wanted**: anything new in the Dynamic Island / Origin Island, and anything new in the Control Center.
   (The owner's phone already has these.)

---

## 3. What to build now

### 3.1 Workbench (like vivo OriginOS 7 "Origin Workbench") — highest priority

New package `ui/workbench/` (for example `WorkbenchScreen.kt`, `WorkbenchModels.kt`, `WorkbenchLauncher.kt`).

**Opening must feel like OriginOS 7:**
- Long-press an app icon → "Open in Workbench". Also a gesture (settable) and a home-menu entry.
- The home screen shrinks back with a spring animation and a **task space** opens:
  a strip of apps at the top, empty space below (OriginOS 7 top-down layout).

**Inside the task space:**
- Drag apps from the top strip or from the full app list into the space. Up to **5 apps**.
- Layouts: left-right split, top-bottom split, 1 big + 2 small, grid of 4, floating small window.
- Draggable dividers to change sizes. Swap two apps by dragging one onto the other. Remove an app by dragging it out.
- **Save as a set** with a name (for example "Work", "Music + Maps"). A saved set can be placed on the home screen as an
  icon; one tap opens all its apps in their places. Sets can be edited, renamed, deleted.
- Recent sets list.

**Opening the real apps (`WorkbenchLauncher.kt`):**
- Launch each app in its own window at its own place:
  `ActivityOptions.makeBasic().setLaunchBounds(rect)` with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_MULTIPLE_TASK`.
- This needs freeform windows on the phone. Detect whether they are available.
  If not, show a one-time guide: Developer options → "Enable freeform windows"
  (and "Force activities to be resizable"), with a button that opens Developer options.
- If freeform is not available at all: try two apps with `FLAG_ACTIVITY_LAUNCH_ADJACENT`; if that also fails,
  open the first app and show a clear message. **Never fake a result.**
- Do not require 12 GB RAM (OriginOS does; we do not).

### 3.2 Physics animation and smoothness (like OriginOS 7 / iPhone)

New `ui/components/Motion.kt` with shared spring specs (stiffness / damping presets) used everywhere.
- **App open from its icon, close back into its icon**: pass the icon's on-screen bounds from the icon click
  (`ui/components/AppIcon.kt`) to the launch call in `MainViewModel` and use
  `ActivityOptions.makeClipRevealAnimation` / `makeScaleUpAnimation`.
- Spring motion for: folders (open from the folder icon, close into it), page changes, app drawer, menus,
  sheets, widget picker, jiggle mode.
- Icon shrinks a little on press and bounces back on release.
- Animations can be interrupted by touching again (no waiting for an animation to end).
- Tuned for 120 Hz; no dropped frames on long lists (use keys, avoid recomposition storms).
- Page transition effects to choose from: slide, cube, zoom, fade, carousel, stack.
- Settings: animation speed 0.5x–2x, "Reduce motion" switch, haptics level (off / light / strong).

### 3.3 Origin-style home cards

- Large "atomic" cards: an app and its widget in one block (for example clock app + clock widget).
- Long-press an icon → "Make big card" (sizes 2x1, 2x2, 4x2). The card shows the app's widget if it has one,
  otherwise a large icon with name and badge.
- Available in Nova and iOS styles as an option.

### 3.4 Edge panel (like Samsung)

- Swipe from the left or right screen edge (while on the launcher) → a panel slides in.
- Panel pages: chosen apps, chosen contacts (call / message), app shortcuts, a small to-do.
- Settings: side, handle position and size, colour, transparency, on/off.

### 3.5 Look

- **Glass / blur look** (iOS 26 "Liquid Glass" style): translucent blurred dock, folders, widgets, menus.
- **Colours from the wallpaper** across the whole launcher (Material You style), with light / dark / auto.
- **Themed (monochrome) icons** and **tinted icons** in the wallpaper colour; clear (glass) icons.
- **Group icons by colour** (Xiaomi style) as a drawer sort option.
- **Wallpaper sets**: one choice sets wallpaper + folder style + widget style together.
- Day / night wallpaper (switch by time or sunrise/sunset).
- Different wallpaper per home page (optional).
- Dot-matrix clock and widget style (Nothing style) as a widget look.

### 3.6 Extra

- **Lock-screen-like page** inside the launcher: big clock styles over the photo, date, next alarm, music.
  It is a launcher page, not a real lock screen.
- **Routines** (Samsung style): change home layout / wallpaper / style by time of day, by day of week,
  or when earphones connect.
- **Several saved home layouts**: save the current home as a named layout, switch between them.
- **Focus-style home pages** (iOS style): each routine can show its own home page.
- **Search inside launcher settings.**
- **One-hand mode**: everything reachable in the lower part of the screen.
- **Landscape home screen.**
- **Big folders** (OPPO style): a 2x2 folder that opens apps directly from its tiles.
- **Live wallpaper** support (separate wallpaper service) — optional, last.

### 3.7 Everything still Missing or Partly in `docs/features/*.md`

After 3.1–3.6, continue with the Missing / Partly items in:
`nova.md`, `smart-launcher.md`, `niagara.md`, `ios-launcher.md`, `color-widgets-widgetsmith.md`, `widgy.md`
— most visible and most used first. Skip anything that needs our own server.

### 3.8 NOT wanted

- Nothing new in the Dynamic Island / Origin Island.
- Nothing new in the Control Center.
- No online accounts, no ads, no tracking, no AI services.

---

## 4. Rules (must follow)

1. **Do not run Gradle or any build.** This PC has very little free memory and the build gets killed.
   Write code that compiles first time: check every import and every function signature you call by searching the code.
   Versions: Kotlin 2.1.20, Compose BOM 2025.04.01, Material3, material-icons-extended 1.7.8, compileSdk 36, minSdk 29.
   Inside `BoxWithConstraints`, copy `maxWidth` / `maxHeight` into a `val` before using them in nested layouts.
2. **Settings must keep loading for existing users**: every new field in a `@Serializable` class needs a default value.
   Never rename or remove existing fields, enum values or public functions.
3. Prefer **new files**. In big shared files (`MainViewModel.kt`, `data/model/LauncherModels.kt`, `MainActivity.kt`,
   `ui/settings/SuperSettingsScreen.kt`) only make small, targeted additions.
4. **Back button**: anything you open must close one level at a time (`androidx.activity.compose.BackHandler`).
5. **Real behaviour only**: no fake data, no buttons that do nothing. If data is not available, show a clear empty state.
6. **Do not touch**: `.github/workflows/`, the signing part of `app/build.gradle.kts`, `data/update/` (self-update),
   any keystore or password file.
7. **Do not commit or push.** The owner's reviewer will check, compile, fix and publish.
8. Do not write any AI or assistant name anywhere (code, comments, docs, commit messages).
9. Do not copy other apps' names, logos, icons or wallpapers in the UI; only behaviour.
10. Permissions: ask only when a feature needs it, and add the item to `ui/settings/Permissions.kt`.

---

## 5. When you finish

Write `docs/features/originos-and-more.md` with a table:

| Feature | Status (Done / Partly / Missing) | Files | Note |

Be honest: anything not finished is Partly or Missing. Also update the Status column in the other `docs/features/*.md`
files for every item you completed.

---

## 6. Review after building (done by the owner's reviewer)

1. Check every changed file and every feature in the code itself, not only the list.
2. Check the rules above (signing, workflow, update system untouched; no fake data; Back works; no AI names;
   nothing new in Island / Control Center).
3. Compile the whole app and fix all errors.
4. Fix or honestly mark anything unfinished.
5. Commit, push to `main`; GitHub Actions publishes the new version.
6. The owner taps Settings > Update & backup > Check now on the phone and tests it.

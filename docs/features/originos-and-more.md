# OmniHome OriginOS-style & Cross-Launcher Extras

Comparison of cross-launcher capabilities implemented across OmniHome (motion physics, multi-window Workbench, Liquid Glass, monochrome/tinted icons, wallpaper engines, Edge Panel, routines, lock-style page, one-hand mode, landscape, style navigation, 15-category settings, and app open/close animations).
Only behaviour is implemented using OmniHome's own branding and clean labels. No third-party app names, logos, icons, or wallpapers are copied.

Status: **Done** = written and wired. **Partly** = written with documented limits (see note). **Missing** = not built.

Round 1 compiled debug APK and passed `LauncherCoreTest` JVM unit tests. Round 2 changes were reviewed and statically audited across source/resources without running a local Gradle build (per workspace low-memory build rule); live device/emulator verification is still pending.

## Motion, Haptics & Multi-Window Workbench

| Feature | Status | Where in UI | Note |
|---|---|---|---|
| Spring physics & speed scaler (`0.5x..2.0x`) | Done | Settings > Animations | Controls folder launch/close, overlays, icons, return transitions, and Workbench reveal |
| App opening & closing animations (`Spring Zoom`, `iOS Zoom`, `Clip Reveal`, `Scale Up`, `Zoom`, `Slide Up`, `Fade`, `Zoom in`, `Slide down`) | Done | Settings > Animations (with interactive preview box) | Passes real icon `Rect` bounds across styles, uses custom `res/anim` XML transitions, fixes return-home pause/resume close transition, and pulses the returned icon |
| Floating frosted Dock (`Floating capsule`, `Full width bar`, `Icons only`) | Done | Settings > Home screen > Dock | Capsule/bar spacing, rim sheen, and optional drawer button slot |
| Live Customization Preview | Done | Settings > Home screen / Icons | Live preview cards reflecting icon size, shape, labels, and dock look |
| Reduce motion toggle | Done | Settings > Animations | Collapses springs/fades across launcher & launch transitions |
| Graded haptic feedback (`Off`, `Light`, `Strong`) | Done | Settings > Animations | Triggered on icon taps/long-presses, Workbench drags, folder/edge gestures |
| Home screen spring scale-back & blur on Workbench open | Done | Home screen (`MainActivity`) | Home scales to `0.92f`, dims, and blurs backdrop while Workbench opens |
| Workbench multi-window workspace | Done | Home Menu / App Menu ("Open in Workbench") / Gesture | Top suggested strip + `+ All apps`, centre `Palette`-tinted cards, thin draggable split dividers, layout chips below centre, saved sets row, `Open` & `Save as set` |
| 2-app split launch without Developer options + freeform 3-5 app launch | Done | Workbench screen | 2-app path starts App A, waits ~400ms, calls `OmniAccessibilityService.toggleSplitScreen()`, waits ~600ms, starts App B with `FLAG_ACTIVITY_LAUNCH_ADJACENT` (with clear Accessibility prompt & resume auto-continue); 3-5 / Floating uses `setLaunchBounds` when freeform is enabled and offers Developer options guide + "Open the first two in split screen" |
| Save, rename, delete, pin Workbench sets to Home | Done | Workbench screen & Nova/iOS grid | Pinned `WORKBENCH_SET` items launch directly from home |

## Liquid Glass, Themes, Icons & Typography

| Feature | Status | Where in UI | Note |
|---|---|---|---|
| Launcher appearance (`Light`, `Dark`, `Auto`) | Done | Settings > Theme & glass | Adjusts surface and ink tokens across cards, sheets, dock, folders, Smart cards, and Home Menu |
| Liquid Glass surfaces | Done | Settings > Theme & glass | Highlights + frosted tint border on home panels, dock, folders, overlays |
| Global icon look (`Original`, `Monochrome`, `Tinted`, `Clear Glass`) | Done | Settings > Icons / Theme & glass | Uses Android 13+ monochrome layers where exposed, with luminance/hue tint fallback |
| Launcher & label font selector | Done | Settings > Icons / Theme & glass | Applies system font family (including Dot Matrix / Mono) across icons & widgets |
| Dot-matrix clock widget design | Done | Widgets > Digital clock > `Dot matrix` | Custom 5x7 LED dot-matrix glyph canvas with accent separator |

## Wallpapers & Live Wallpaper Service

| Feature | Status | Where in UI | Note |
|---|---|---|---|
| Wallpaper Sets gallery | Done | Settings > Wallpapers | Applies curated wallpaper + theme + Liquid Glass + folder style presets |
| Day / Night wallpaper switcher (`Sunrise/Sunset` or schedule) | Done | Settings > Wallpapers | Switches between Day and Night presets or user photos |
| Per-page wallpapers | Done | Settings > Wallpapers | Separate wallpaper URI or preset per home page in Nova & iOS grids |
| Live wallpaper service (`OmniLiveWallpaperService`) | Done | Settings > Wallpapers | Animated aurora waves & glowing orbs responding to launcher page parallax (`onOffsetsChanged`) |
| Wallpaper slideshow (`15m..24h` or on unlock) | Done | Settings > Wallpapers | Cycles chosen photos/presets automatically or on unlock with Next button |
| Parallax wallpaper shift | Done | Settings > Home screen | Smooth zoomed horizontal shift across desktop pages |

## Edge Panel, Routines, Lock Page & Ergonomics

| Feature | Status | Where in UI | Note |
|---|---|---|---|
| Edge side panel with configurable handle (`Left`/`Right`, width/height/position/opacity) | Done | Settings > Gestures & Edge + screen edge handle | Swipe edge handle on home screen to slide out overlay |
| Edge panel tabs (`Apps`, `Shortcuts`, `Contacts`, `Tasks`) | Done | Edge overlay | Pin apps, pin app shortcuts, search & call/SMS contacts (permission-gated), add/toggle/delete tasks |
| Launcher Routines (`Time of day`, `Days of week`, `Earphones / BT`) | Done | Settings > Routines & layouts | Auto-switches saved layout, launcher mode, theme, wallpaper set, or focus pages |
| Saved Home Layouts (Snapshots) | Done | Settings > Routines & layouts | Save current home layout/mode/look and switch cleanly |
| Focus / Hidden Home Pages | Done | Settings > Routines & layouts | Hides selected page numbers from active rotation |
| Lock-style Launcher Page | Done | Settings > Routines & layouts + Home Menu / Gesture | Full-screen glance clock styles, custom photo, media controls, alarm, notifications, swipe-up dismiss |
| One-hand reachability mode | Done | Home Menu / Settings > Routines & layouts / Gesture | Pulls desktop container into comfortable bottom reach; tap top bar to restore |
| Gesture opens a chosen app | Done | Settings > Gestures & Edge | `Open app` picks per-gesture app across home, unlock, shake & volume hotkeys |
| Shake & Volume Up/Down hold hotkeys | Done | Settings > Gestures & Edge | Resumed-only accelerometer shake & volume long-press (preserves short volume presses) |
| Hide notification message text | Done | Settings > Privacy & lock | Global `hideNotificationPreviews` redacts preview text across Lock Page, Wave & menus |
| Landscape home screen toggle | Done | Settings > Routines & layouts | Dynamically switches `MainActivity` orientation between locked portrait and sensor-based rotation |
| Categorized Settings & Search (15 categories) | Done | Top of Settings screen | 15-category card list with coloured icon badges, back-arrow sub-pages, 1-level Back, and live search jumping directly to owning category |
| Web search engine selector | Done | Settings > Routines & layouts | Choose `Google`, `DuckDuckGo`, `Bing`, `Brave`, `Startpage`, or `Ecosia` |

## Round 2

- **Section 1 — Navigation across Nova, Smart, Wave & iOS**:
  - Long-pressing empty home space now always opens `HomeMenuSheet` across all four styles (including iOS). `HomeMenuSheet` provides Wallpaper, Widgets, Home settings, Change style, Workbench, Edit home (entering edit/jiggle/reorder mode in Nova, Smart, Wave, or iOS), Studio, All settings, quick utility pills (`New page`, `Lock page`, `One-hand`), and adaptive ink contrast for both light and dark themes.
  - Added `Settings` and `Change style` buttons in iOS jiggle `IosEditBar` and its Edit menu, plus top-right Settings gear buttons across Nova app drawer, Smart app page, Wave full app list, and iOS App Library.
  - Added virtual `"OmniHome Settings"` app entry in `AppCatalogRepository` / `LauncherModels`, visual 4-card `StylePickerOverlay`, one-time 3-step `StyleHintCardOverlay` per style persisted via `shownStyleHints`, and direct launcher page search hits (`"settings"`, `"style"`, `"theme"`, `"workbench"`, `"studio"`).
- **Section 2 — 15-Category Settings Reorganization**:
  - Replaced the 8-tab strip in `SuperSettingsScreen` with 15 colour-badged category rows (`SettingsCategories.kt`), sub-pages (`SettingsSubPagesA.kt`, `SettingsSubPagesB.kt`), back-arrow navigation via `FullSheet(onBack = ...)`, 1-level `BackHandler`, and updated `SettingsSearchIndex` preserving legacy `tabIndex` test invariants while routing straight to the matching category.
- **Section 3 — Workbench Split-Screen & OriginOS 7 UI**:
  - Added `OmniAccessibilityService.toggleSplitScreen()`, Accessibility explanation dialog with resume auto-continue, honest logging (`Log`) + specific messages, and 2-app `400ms` -> `toggleSplitScreen` -> `600ms` -> `FLAG_ACTIVITY_LAUNCH_ADJACENT` launch flow without Developer options; 3-5 apps / Floating keep freeform `setLaunchBounds` with Developer options guide + `"Open the first two in split screen"`.
  - Upgraded `WorkbenchScreen` with blurred shrunk home backdrop, top recent/suggested strip + `"+ All apps"`, `Palette` icon-tinted rounded cards, thin full-edge draggable split dividers, long-press card menu (`Replace` / `Swap` / `Remove`), layout chips below centre, saved sets strip, and bottom `Open` & `Save as set` actions.
- **Section 4 — App Open/Close Animations & Preview**:
  - Added custom `res/anim/omni_*.xml` transitions (`IOS_ZOOM`, `ZOOM`, `SLIDE_UP`, `FADE`), wired `Rect` icon bounds across all launch taps (grids, docks, drawers, search, Smart icons/rows, Wave rows/popups, Edge panel, folders, iOS pods/lists), fixed close transition tracking across `onActivityPaused()`/`onActivityResumed()` (`AppCloseAnimStyle`: `ZOOM_IN`, `FADE`, `SLIDE_DOWN`, `NONE`), added `LocalOmniPulsingAppKey` return pulse, and added an interactive Open & Close preview card in `Settings > Animations`.
- **Section 5 — Contrast & Overlay Audit**:
  - Fixed `tokens.textPrimary` / `tokens.textSecondary` contrast on frosted/glass cards in `HomeMenu.kt`, `SmartHome.kt`, `SmartFeedPage.kt`, `SmartSearchPage`, and `FolderAndLockOverlays.kt` across Light and Dark theme presets, and removed an erroneous block inside `SmartAppPage.AppGrid`.

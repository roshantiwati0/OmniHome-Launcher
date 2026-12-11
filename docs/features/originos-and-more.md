# OmniHome OriginOS-style & Cross-Launcher Extras

Comparison of cross-launcher capabilities implemented across OmniHome (motion physics, multi-window Workbench, Liquid Glass, monochrome/tinted icons, wallpaper engines, Edge Panel, routines, lock-style page, one-hand mode, landscape, style navigation, 15-category settings, and app open/close animations).
Only behaviour is implemented using OmniHome's own branding and clean labels. No third-party app names, logos, icons, or wallpapers are copied.

Status: **Done** = written and wired. **Partly** = written with documented limits (see note). **Missing** = not built.

Round 1 compiled debug APK and passed `LauncherCoreTest` JVM unit tests. Round 2 and Round 3 changes were reviewed and statically audited across source, XML resources, and unit tests without running a local Gradle build (per workspace low-memory rule); live device/emulator verification and running the updated `LauncherCoreTest` cases are still pending.

## Motion, Haptics & Multi-Window Workbench

| Feature | Status | Where in UI | Note |
|---|---|---|---|
| Spring physics & speed scaler (`0.5x..2.0x`) | Done | Settings > Animations | Controls folder launch/close, overlays, icons, return transitions, and Workbench reveal |
| App opening & closing animations (`Icon zoom`, `Spring Zoom`, `iOS Zoom`, `Clip Reveal`, `Scale Up`, `Zoom`, `Slide Up`, `Fade`, `Zoom in`, `Slide down`) | Done | Settings > Animations (with interactive preview box) | Default `Icon zoom` grows/shrinks an app-`Palette`-tinted rounded card + 64 dp icon across all launch paths (`AppLaunchAnimator.kt`) while home scales `1.0 <-> 0.94`, hiding the launching icon until landing (`1.0 -> 1.06 -> 1.0` pulse) and fading offscreen targets to screen center (`10` min return limit) |
| Floating frosted Dock (`Floating capsule`, `Full width bar`, `Icons only`) | Done | Settings > Home screen > Dock | Capsule/bar spacing, rim sheen, and optional drawer button slot |
| Live Customization Preview | Done | Settings > Home screen / Icons | Live preview cards reflecting icon size, shape, labels, and dock look |
| Reduce motion toggle | Done | Settings > Animations | Collapses springs/fades across launcher & launch transitions |
| Graded haptic feedback (`Off`, `Light`, `Strong`) | Done | Settings > Animations | Triggered on icon taps/long-presses, Workbench drags, folder/edge gestures |
| Home screen spring scale-back & blur on Workbench open | Done | Home screen (`MainActivity`) | Home scales to `0.92f`, dims, and blurs backdrop while Workbench opens |
| Workbench multi-window workspace & in-app edge strip | Partly | Edge handle in all apps / App Menu ("Add to Workbench") / Gesture / Settings > Workbench | Always-available `TYPE_ACCESSIBILITY_OVERLAY` edge handle + tilted `Palette`-tinted card stack (`WorkbenchOverlay.kt`), `+ Current` app capture (up to 5), card tap switching with custom card-switch transition, swipe-out removal, and `Split` launch; `WorkbenchScreen` remains for editing/saving sets (opening a saved set fills the strip and launches app 1). Cross-app content drag-and-drop (e.g. dragging photos directly between apps) is a system framework feature and not possible in a launcher |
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

## Round 3

- **Part 1 — App Open & Close Card-Zoom Animation (`AppLaunchAnimator.kt`, `MainViewModel.kt`, `MainActivity.kt`)**:
  - Added `AppLaunchAnimStyle.ICON_ZOOM` and `AppCloseAnimStyle.ICON_ZOOM` (`MotionConfig` defaults) with custom fast-fade (`omni_fade_enter_fast.xml`) and hold (`omni_hold.xml`) XML window transitions.
  - Added `IconBoundsTracker`, `Modifier.trackIconBounds`, `AppIconColorCache` (`Palette.from(bmp).clearFilters().maximumColorCount(16)` with light/dark theme fallback), and `HomeMotionDriver` reading snapshot floats only inside `graphicsLayer` / `drawBehind`.
  - Expanding launch grows an app-colored rounded card from the tapped icon (`0.25`/`0.5`/`0.225` corner ratio -> `40.dp`) while the 64 dp centered icon fades out, scales home `1.0 -> 0.94`, triggers the activity launch at 75% progress, and keeps the launching grid icon invisible during the reveal.
  - Returning via Home, swipe-up, or Back (`onStop` / `onWindowFocusChanged` / `onActivityResumed`, within 10 minutes) re-reads live `IconBoundsTracker` bounds, shrinks the card back into the icon (or to screen center + fade when offscreen on another page/drawer), reveals the icon, and plays a `1.0 -> 1.06 -> 1.0` scale pulse. Wired icon bounds across desktop grids, docks, iOS Today/Library pods & lists, Nova drawer/search, Smart grid/rows, Wave favourites/all-apps/popups, Edge panel, and folder/big-card views, plus updated `AnimationPreviewBox`.

- **Part 2 — Always-Available Workbench Edge Strip (`WorkbenchOverlay.kt`, `OmniAccessibilityService.kt`)**:
  - Built an Accessibility `TYPE_ACCESSIBILITY_OVERLAY` edge handle (`4.dp x 64.dp`, configurable Left/Right side, height, and vertical drag position saved via `WorkbenchStripConfig`) and expanded vertical peeking stack of 3D-tilted (`rotationY`) `Palette`-tinted app cards that stays reachable inside every app.
  - Supports active foreground highlighting (`rootInActiveWindow?.packageName` / `TYPE_WINDOW_STATE_CHANGED`), tap card to switch (`FLAG_ACTIVITY_NEW_TASK` + `omni_card_switch_enter` / `omni_card_switch_exit`), swipe card out to remove, `+ Current` (up to 5 apps), `Split` (launches top 2 via `WorkbenchLauncher.launchFirstTwoInSplitScreen`), `Sets` button to open the full `WorkbenchScreen` editor, and swipe-edge / tap-outside collapse.
  - Updated long-press app menus across Desktop, Drawer, Smart, and Wave from `"Open in Workbench"` to `"Add to Workbench"` (adds straight to the strip without opening a separate screen), updated `GestureAction.OPEN_WORKBENCH` to expand the in-app strip when Accessibility is connected, updated saved-set launch to populate the strip and open the first app, and added `Settings > Workbench` strip controls.
  - **Not possible (honest limit)**: Dragging content (such as a photo) directly from one app's window into another app's window is a system-level multi-window capability outside a third-party launcher's permissions and is not faked.

- **Part 3 — Width-Proportional Layout Sizing (`HomeLayoutMetrics.kt`)**:
  - Derived all iOS dimensions proportionally from screen width `w` (`BoxWithConstraints` copied to `val w = maxWidth`): 4 columns, `0.153 w` icon size (~60 dp at 393, ~63 dp at 411), `0.225 × icon` squircle corners, `0.069 w` horizontal edge margins aligned symmetrically across home icons, 2x2/4x2 widgets (`0.056 w` corners via `LocalWidgetDefaultCornerDp`), and 4-slot dock (`0.245 w` height, `0.03 w` side/bottom margin respecting nav-bar insets, `0.087 w` corner), `0.24 w` row height, `0.065 w` top reserve below status bar, and proportional Search pill (`0.076 w × 0.22 w`).
  - Applied width-proportional sizing to iOS Today View widgets & suggestions, iOS App Library pods/lists/full-screen category grids, open folders & jiggle badges (`FolderAndLockOverlays.kt`, `DesktopEngine.kt`), icon size slider scaling, and extended width-derived grid/list sizing (`computeGridIconSizeDp`, `computeWaveLayoutMetrics`) across Nova, Smart (`SmartIcons`, `SmartAppPage`, `SmartSearchPage`, `SmartFolderPopup`), Wave (`NiagaraHome`, `WavePopups`), App Drawer / Search (`AppDrawerAndSearch.kt`), and `LiveHomeCustomizePreview`. Verified math across `360`, `393`, `411`, and `480 dp` widths in `LauncherCoreTest`.

- **Part 4 — Nova Default Look & Layout**:
  - Updated defaults (`LauncherModels.kt`, `NovaModels.kt`, `LayoutSeeder.kt`): 4 columns (`dockColumns = 4`), `MEDIUM` side padding, rounded-square icons with `12 sp` labels & soft shadow, lighter translucent floating glass dock (`Color(0x3DFFFFFF)` on dark theme, `dockBgRadius = 30`) with no dock labels, new `NovaPageIndicator.PILL` active capsule indicator (`NovaHome.kt`), swipe-down defaulting to Search (still switchable to Notifications in Settings), 2-page default Nova seed pairing `24 dp` glassy widgets (`WEATHER_HOURLY`, `WEATHER_WEEK`, `DUAL_BATTERY`, `NEXT_EVENT`), a `2x2` Atomic app card, a `2x2` Big Folder (`Everyday`), and a `3x3` `IOS_BLUR` folder (`Tools`) alongside grid icons.
  - Updated open Nova folders (`folderColumns = 3`, translucent `folderBgAlpha = 0.62f`) with top editable title & spring opening from folder icon, enabled spring fling physics on `HorizontalPager` (`PagerDefaults.flingBehavior` with `OmniMotion.PAGE_STIFFNESS` / `PAGE_DAMPING`), and enabled subtle parallax shifting for both photo wallpapers and preset gradient wallpapers (`LauncherWallpaperLayer`).

- **Verification Status**: Static code, XML resource, signature, and unit-test review completed across all modified/added files; Gradle build and on-device runtime testing were not executed (`TASK.md` / user instruction).

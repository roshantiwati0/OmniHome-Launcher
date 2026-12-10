# OmniHome OriginOS-style & Cross-Launcher Extras

Comparison of cross-launcher capabilities implemented across OmniHome (motion physics, multi-window Workbench, Liquid Glass, monochrome/tinted icons, wallpaper engines, Edge Panel, routines, lock-style page, one-hand mode, landscape, and settings search).
Only behaviour is implemented using OmniHome's own branding and clean labels. No third-party app names, logos, icons, or wallpapers are copied.

Status: **Done** = written and wired. **Partly** = written with documented limits (see note). **Missing** = not built.

Compiled debug APK and passed `LauncherCoreTest` JVM unit tests. Live device/emulator UI testing is still pending.

## Motion, Haptics & Multi-Window Workbench

| Feature | Status | Where in UI | Note |
|---|---|---|---|
| Spring physics & speed scaler (`0.5x..2.0x`) | Done | Settings > Customize > Transitions & app animations | Controls folder launch/close, overlays, icons, and Workbench reveal |
| App opening & closing animations (`Spring Zoom`, `Clip Reveal`, `Scale Up`, `Slide Up`) | Done | Settings > Customize > Transitions & app animations | Launches from icon bounds and springs home desktop back on resume |
| Floating frosted Dock (`Floating capsule`, `Full width bar`, `Icons only`) | Done | Settings > Customize > Dock | Matched to flagship iOS/OriginOS capsule spacing, rim sheen, and optional drawer button slot |
| Dedicated Customization Hub with Live Preview | Done | Home Menu > Customize / Settings > Customize | Unified sections for Icons, Hide names, Grid Cols/Rows, Dock, Page Transitions, App Animations, and Folders |
| Reduce motion toggle | Done | Settings > Customize | Collapses springs/fades across overlays |
| Graded haptic feedback (`Off`, `Light`, `Strong`) | Done | Settings > Home > Motion & Workbench | Triggered on icon taps/long-presses, Workbench drags, folder/edge gestures |
| Home screen spring scale-back on Workbench open | Done | Home screen (`MainActivity`) | Home scales to `0.92f` and dims while Workbench opens |
| Workbench multi-window workspace | Done | Home Menu / App Menu ("Open in Workbench") / Gesture | Split Left/Right, Top/Bottom, Grid 2x2, 3-App, and Floating Freeform layouts |
| App slot drag/swap/pick + Launch | Done | Workbench screen | Launches Android multi-window (`launchBounds` / adjacent fallback) with clear guide on single-window phones |
| Save, rename, delete, pin Workbench sets to Home | Done | Workbench screen & Nova/iOS grid | Pinned `WORKBENCH_SET` items launch directly from home |

## Liquid Glass, Themes, Icons & Typography

| Feature | Status | Where in UI | Note |
|---|---|---|---|
| Launcher appearance (`Light`, `Dark`, `Auto`) | Done | Settings > Look > Appearance & Glass | Adjusts surface tokens across cards, sheets, dock, and panels |
| Liquid Glass surfaces | Done | Settings > Look > Appearance & Glass | Highlights + frosted tint border on home panels, dock, folders, overlays |
| Global icon look (`Original`, `Monochrome`, `Tinted`, `Clear Glass`) | Done | Settings > Look > Appearance & Glass | Uses Android 13+ monochrome layers where exposed, with luminance/hue tint fallback |
| Launcher & label font selector | Done | Settings > Look > Appearance & Glass | Applies system font family (including Dot Matrix / Mono) across icons & widgets |
| Dot-matrix clock widget design | Done | Widgets > Digital clock > `Dot matrix` | Custom 5x7 LED dot-matrix glyph canvas with accent separator |

## Wallpapers & Live Wallpaper Service

| Feature | Status | Where in UI | Note |
|---|---|---|---|
| Wallpaper Sets gallery | Done | Settings > Look > Wallpaper Sets | Applies curated wallpaper + theme + Liquid Glass + folder style presets |
| Day / Night wallpaper switcher (`Sunrise/Sunset` or schedule) | Done | Settings > Look > Day & Night wallpaper | Switches between Day and Night presets or user photos |
| Per-page wallpapers | Done | Settings > Look > Per-page wallpapers | Separate wallpaper URI or preset per home page in Nova & iOS grids |
| Live wallpaper service (`OmniLiveWallpaperService`) | Done | Settings > Look > Live wallpaper | Animated aurora waves & glowing orbs responding to launcher page parallax (`onOffsetsChanged`) |
| Wallpaper slideshow (`15m..24h` or on unlock) | Done | Settings > Look > Wallpaper Slideshow | Cycles chosen photos/presets automatically or on unlock with Next button |
| Parallax wallpaper shift | Done | Settings > Extras > Scroll wallpaper with pages | Smooth zoomed horizontal shift across desktop pages |

## Edge Panel, Routines, Lock Page & Ergonomics

| Feature | Status | Where in UI | Note |
|---|---|---|---|
| Edge side panel with configurable handle (`Left`/`Right`, width/height/position/opacity) | Done | Settings > Gestures > Edge panel + screen edge handle | Swipe edge handle on home screen to slide out overlay |
| Edge panel tabs (`Apps`, `Shortcuts`, `Contacts`, `Tasks`) | Done | Edge overlay | Pin apps, pin app shortcuts, search & call/SMS contacts (permission-gated), add/toggle/delete tasks |
| Launcher Routines (`Time of day`, `Days of week`, `Earphones / BT`) | Done | Settings > Extras > Routines & Layouts | Auto-switches saved layout, launcher mode, theme, wallpaper set, or focus pages |
| Saved Home Layouts (Snapshots) | Done | Settings > Extras > Routines & Layouts | Save current home layout/mode/look and switch cleanly |
| Focus / Hidden Home Pages | Done | Settings > Extras > Hidden Home Pages | Hides selected page numbers from active rotation |
| Lock-style Launcher Page | Done | Settings > Extras > Lock-style page + Home Menu / Gesture | Full-screen glance clock styles, custom photo, media controls, alarm, notifications, swipe-up dismiss |
| One-hand reachability mode | Done | Home Menu / Settings > Extras / Gesture | Pulls desktop container into comfortable bottom reach; tap top bar to restore |
| Gesture opens a chosen app | Done | Settings > Gestures | `Open app` picks per-gesture app across home, unlock, shake & volume hotkeys |
| Shake & Volume Up/Down hold hotkeys | Done | Settings > Gestures > Shake & volume buttons | Resumed-only accelerometer shake & volume long-press (preserves short volume presses) |
| Hide notification message text | Done | Settings > Privacy | Global `hideNotificationPreviews` redacts preview text across Lock Page, Wave & menus |
| Landscape home screen toggle | Done | Settings > Extras > Landscape home screen | Dynamically switches `MainActivity` orientation between locked portrait and sensor-based rotation |
| Settings full-text search | Done | Top of Settings screen | Live filter across all 8 tabs with one-tap jump to the owning tab |
| Web search engine selector | Done | Settings > Extras > Web search | Choose `Google`, `DuckDuckGo`, `Bing`, `Brave`, `Startpage`, or `Ecosia` |

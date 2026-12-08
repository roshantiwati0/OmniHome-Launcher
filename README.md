# OmniHome

One Android launcher with four home screen styles you can switch between at any time, plus a built-in widget studio. Free, no account, no ads, no tracking. Android 10 and newer (built for Android 16).

## The four styles

Each style keeps its own home screen. Switch from **Settings > Style**, from a long press on empty home space, or from Control Center.

| Style | What you get |
| --- | --- |
| **Nova** | Free desktop grid with pages, dock, folders (drop one icon on another), drag and drop with a Remove / App info / Uninstall bar, widgets you can resize, app drawer with tabs and four layouts, half-step icon placing, per-icon swipe-up action, home gestures |
| **Smart Launcher** | Clean home with clock, weather, next event and a row of favourite apps; app page sorted into categories (bar at the bottom or on the side); a widget page; smart search |
| **Niagara** | One-hand list of favourites with notifications shown inline (reply or dismiss right there), full A-Z list with a wave scroller on the right edge |
| **iOS** | iPhone-style pages and dock, jiggle mode on long press, Today view on the left, App Library on the right, Spotlight on swipe down, Control Center from the top right, optional Dynamic Island and AssistiveTouch |

## Everywhere

- **Search**: apps, contacts, calculator, phone settings shortcuts, web and Play Store.
- **Long press an app**: its shortcuts and notifications, add to home or dock, edit (name, picture, category, swipe-up app), hide, lock, app info, uninstall.
- **Widgets**: 20 built-in widgets (clocks, date, calendar, countdown, next event, weather, batteries, steps, now playing, photos, RAM and storage, to-do, note, quote) with ready colour looks and your own colours, fonts and photo backgrounds. Widgets of other apps work too.
- **Widget studio**: design a widget layer by layer (text with live values, rings, bars, clock, shapes, photos), drag layers on the preview, copy a design to share it.
- **Look**: icon shape, icon packs, icon and label size, theme, highlight colour, wallpaper dim and blur.
- **Privacy**: hide apps behind a PIN, lock single apps with PIN or fingerprint.
- **Backup**: save everything to one file and restore it.

OmniHome goes online only for the weather (Open-Meteo), its own updates from this project's release page, and news feeds you add yourself on the Smart Launcher news page. None of these sends anything about you or your phone.

What each style does compared with the launcher it follows, and what is still missing, is listed in `docs/features/`.

## Updates

OmniHome updates itself. A few times a day it reads a small file on the release page; when a newer version is there it downloads it on Wi-Fi and shows **Install**. **Settings > Update & backup** has *Check now*, what is new, and two switches: *Update by itself* and *Install without asking*.

How a change reaches phones:

1. Push to `main`. The commit message becomes the "What is new" text.
2. GitHub Actions builds the APK, gives it the next version number (`1.<run number>`), signs it with the project's key and publishes it as the latest release together with `update.json`.
3. Installed apps find it at their next check.

Every APK must be signed with the same key, or Android refuses it as an update. The key is not in this repository. The build reads it from four repository secrets: `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`. Keep a copy of the keystore file somewhere safe: if it is lost, installed apps can never be updated again and everyone has to reinstall.

## Permissions

Everything is optional and asked for only when a feature needs it. **Settings > Permissions** shows each one, what it is for, and whether it is allowed: default home app, notification access (badges, inline notifications, music controls), location (weather), calendar, contacts, physical activity (steps), nearby devices (earbud battery), accessibility (double tap to lock, screenshot, recent apps), change system settings (brightness slider), show over other apps (floating button), install unknown apps (so OmniHome can update itself).

The starter PIN for hidden and locked apps is `1234`. Change it in **Settings > Privacy**.

## Install

- **APK**: [OmniHome-Launcher.apk](https://github.com/roshantiwati0/OmniHome-Launcher/releases/latest/download/OmniHome-Launcher.apk) from [Releases](https://github.com/roshantiwati0/OmniHome-Launcher/releases). Open it on the phone and allow installing from this source.
- Open OmniHome, pick a style, then make it the default home app when asked.

## Build

Kotlin 2.1, Jetpack Compose, minSdk 29, target and compile SDK 36, JDK 17.

```
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. To sign it with the project's key, set `OMNI_KEYSTORE_FILE`, `OMNI_KEYSTORE_PASSWORD`, `OMNI_KEY_ALIAS` and `OMNI_KEY_PASSWORD` before building. Pushing to `main` builds and publishes a release with GitHub Actions (`.github/workflows/build-apk.yml`).

## Code map

`app/src/main/java/com/omnihome/launcher/`

- `MainActivity.kt`, `MainViewModel.kt`: window setup, permissions, widget binding, all state and actions.
- `data/`: settings model, desktop grid operations, first-run layout, installed apps, saved settings, self-update (`data/update/`).
- `ui/home/`: the four styles. `DesktopEngine.kt` is the shared grid with drag and drop used by Nova and iOS.
- `ui/drawer/`: app drawer, search, hidden apps.
- `ui/widgets/`, `ui/studio/`: built-in widgets, widget picker and editor, the layer designer.
- `ui/components/`: icons, menus, folders, PIN pad, Control Center, Dynamic Island.
- `ui/settings/`, `ui/onboarding/`: settings, permissions, first-run screens.
- `services/`: notification listener, accessibility actions, floating button.

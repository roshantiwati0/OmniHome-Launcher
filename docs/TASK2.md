# OmniHome — round 2 fixes (owner tested v1.6 on the phone)

Project: `C:\Users\rosha\Downloads\All Project\Loaucher`. Read `docs/TASK.md` (rules) first. All rules there still apply,
plus: **do not commit and do not push** — the reviewer does that after checking.
Owner's phone: iQOO Neo 10R, Android 15, vivo system (OriginOS / Funtouch).

The owner's complaints, in order of importance:

---

## 1. "I can't understand how to reach things. Once I switch to the iOS style I cannot switch back."

Root cause found: the iOS style (`ui/home/IosHome.kt`, `ui/home/ios/`) has **no path at all** to Settings, the home menu
or the style switcher. Long-press goes to jiggle mode and stops there.

Fix — the same simple rules in **every** style (Nova, Smart, Wave, iOS), like a normal phone:
- **Long-press on empty home space** always shows the home menu (`HomeMenuSheet`): Wallpaper, Widgets, **Home settings**,
  **Change style**, Workbench, Edit home. In iOS style the jiggle-mode Edit bar must contain the same "Settings" and
  "Change style" buttons.
- **Settings gear** visible in every app drawer / app list / App Library (top right).
- **OmniHome Settings appears as an app** in the app list and search ("OmniHome Settings"), opening Settings directly.
- **Change style** opens a simple picker with 4 big preview cards + one line explaining each style. After switching,
  show a one-time 3-step hint card for that style ("Swipe up = all apps", "Long-press empty space = menu", ...).
- Search for "settings", "style", "theme", "workbench" in launcher search returns those launcher pages.

## 2. Settings must be organised by category, like the phone's own Settings app

Replace the current tabs in `ui/settings/SuperSettingsScreen.kt` with a **category list** (big rows with a coloured
round icon, title and one-line description), each opening its own sub-page with a back arrow; Back goes one level up.
Search bar at the top (reuse `ui/settings/SettingsSearch.kt`).

Categories (move every existing option into the right one — do not lose any option):
1. **Style** — the 4 styles with previews, switch here
2. **Home screen** — grid, pages, dock, labels, lock layout, one-hand mode, landscape, big cards, hidden pages
3. **App drawer & search** — layout, tabs, sorting, hidden apps, web search engine
4. **Icons** — shape, size, packs, monochrome / tinted / glass, badges
5. **Widgets** — built-in widgets, widget studio entry, widget look defaults
6. **Wallpaper & look** — wallpaper, sets, day/night, per page, slideshow, live wallpaper, theme, colours, glass, fonts
7. **Animations** — app open/close effect, page effect, speed, reduce motion, haptics (see section 4)
8. **Gestures & buttons** — all gestures, edge panel, shake / volume
9. **Workbench** — sets, layouts, the setup guide (see section 3)
10. **Routines & layouts**
11. Style-specific page — only shows the current style's extra options (Nova / Smart / Wave / iOS sections)
12. **Privacy & security** — PIN, hidden apps, app lock, hide notification text
13. **Permissions**
14. **Update & backup** (keep `UpdateSection` exactly as is)
15. **About**

Each sub-page: options grouped in cards with small headings; every option has a one-line plain description.

## 3. Workbench "is not like OriginOS 7" and "it fails to open"

Why it fails: `ui/workbench/WorkbenchLauncher.kt` uses `setLaunchBounds` only when freeform is enabled (it is off on
the owner's phone), and the `FLAG_ACTIVITY_LAUNCH_ADJACENT` fallback does nothing unless the screen is already in
split-screen. So nothing opens side by side.

Fix the opening:
- **2 apps (main path, must work without developer options):**
  1. start app A normally;
  2. wait ~400 ms, then call the accessibility service's
     `performGlobalAction(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)` (see `services/OmniAccessibilityService.kt`)
     — this puts A into split screen on almost every phone;
  3. after ~600 ms start app B with `FLAG_ACTIVITY_LAUNCH_ADJACENT | FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_MULTIPLE_TASK`
     — B fills the other half.
  If the accessibility service is off, Workbench first shows a clear one-screen explanation with an "Allow" button
  (`vm.requestPermission("accessibility")`), then continues.
- **3–5 apps / floating window:** only with freeform windows (`setLaunchBounds`). Keep the guide, but make it a clear
  step-by-step card with a button to Developer options. If freeform is not available, offer "Open the first two in
  split screen" instead of failing.
- Show what really happened after launching (a short toast), never just "failed". Log the reason for a failure.

Make the Workbench screen look and feel like OriginOS 7's:
- Opens with the home screen shrinking back (spring) and a **dark blurred task space**.
- **Top:** a row of recent / suggested app icons and a "+ All apps" button.
- **Centre:** the chosen apps shown as **large rounded window cards** in the chosen layout (each card shows the app's
  icon big, its name, and its colour from the icon), with a thin draggable divider between cards.
- Layout chips below (split left/right, split top/bottom, 1+2, 2x2, floating).
- **Bottom:** big "Open" button, "Save as set" button. Saved sets as rounded cards in a row.
- Long-press a card → remove / replace. Drag a card onto another → swap.

## 4. App open / close animations (transitions) — the owner wants them visible and choosable

What a normal launcher **can** do (do these, and make them clearly visible):
- **Open:** the app grows out of the tapped icon. `ActivityOptions.makeScaleUpAnimation(view, x, y, w, h)` with the
  icon's real on-screen bounds (from `AppIcon.kt`), or `makeClipRevealAnimation`. Make sure **every** tap path in every
  style (home, dock, drawer, folders, search, Wave list, Smart page, iOS pages, App Library, edge panel) passes the icon
  bounds — today some paths launch without bounds, so no animation shows.
  Also offer `makeCustomAnimation` with our own `res/anim` files: "Zoom", "Slide up", "Fade", "iOS-like zoom"
  (scale 0.85→1 + fade, decelerate, ~300 ms).
- **Close (coming back home):** Android does not let a normal launcher animate the app shrinking into its icon.
  So animate **the home screen** when the launcher comes back to the front (`onResume` / window focus):
  home zooms from 1.08 → 1.0 with a spring and fades in, and the icon that was opened does a small pulse.
  Styles to choose: "Zoom in", "Fade", "Slide down", "None".
- In Settings > Animations: a **preview** box that plays the chosen open and close effect when tapped.

## 5. Check everything else

Go through each style and each overlay and make sure: every button does something real, Back closes one level,
nothing overlaps the status/navigation bars, text is readable on light and dark wallpapers.

## When finished

Update `docs/features/originos-and-more.md` (status column) and add a short section "Round 2" listing what changed.
Do not commit, do not push. Do not run a long Gradle build if memory is low.

# AYAHome Launcher

A custom Android Home Screen Launcher built in **Kotlin** and **Jetpack Compose**, modeled after AYANEO's AYAHome interface and engineered for both **single-screen** and **dual-screen** Android gaming handhelds (tested on AYN Odin2 and Retroid Pocket Duo Lite Plus).

## Features

- **Unlimited Scrollable AYAHome Dock:** Tall rounded-rectangle frosted cards (`112×136 dp`, smoothly expanding to `136×164 dp` on focus) with uniform rounded-square app icons, floating app titles above the focused card, empty initial state, and a scrollable end-cap `+` add card.
- **Move & Remove Dock Controls:** Hold `A` (or touch long-press) on any dock card to open the two-option **Move** / **Remove** menu with live D-pad, arrow, and drag reordering.
- **Bounded Android Widget Canvas:** Full `AppWidgetHost` + `AppWidgetManager` support above the dock—add, move, resize, and remove standard Android widgets strictly clamped above the dock.
- **Adaptive Single-Screen & Dual-Screen Support:**
  - Automatically distinguishes single-screen handhelds from dual-screen handhelds (filtering phantom internal display stubs while detecting real dual-touchscreen and external displays), plus a manual **Auto / Single / Dual** override in Settings.
  - **Single-Screen Mode:** Swipe up or press `Y` / `L1` / `R1` to open the frameless wallpaper-backed App Drawer.
  - **Dual-Screen Mode:** Automatically hosts the frameless wallpaper-backed App Drawer on the bottom display (`SecondaryDrawerActivity` with `Presentation` fallback), launches top-dock apps on the top display and bottom-drawer apps on the bottom display (`ActivityOptions.setLaunchDisplayId`), and supports holding any bottom-drawer app to **Add to Dock**.
- **Pre-Bundled Wallpaper & Settings:** Ships with `res/drawable-nodpi/default_launcher_wallpaper.jpg`, supports user overrides via Android Photo Picker / SAF, and lets you reset to default anytime.
- **GitHub Releases OTA Updates:** Built-in **Check for OTA Update** button in Settings that checks `Messy-Mess90/AYAHome` releases, downloads the APK with live progress, and hands off cleanly to Android's Package Installer.

## Controller Shortcuts

| Input | Action |
|---|---|
| `D-Pad / Left Stick` | Navigate & auto-center dock / grid items |
| `A` | Launch app / confirm selection |
| `Hold A` | Open Dock (`Move` / `Remove`) or Drawer (`Add to Dock`) menu |
| `B` | Back / Cancel reorder / Close overlay |
| `Y` / `L1` / `R1` | Toggle App Drawer (Single-Screen mode) |
| `Start` | Open AYAHome Settings |

## Building

```bash
./gradlew testDebugUnitTest assembleDebug
```

Push a `v*` tag (e.g. `v1.0.0`) to automatically build and publish `AYAHome.apk` via GitHub Actions.

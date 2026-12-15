# Aperture

A small native Android gallery built with Kotlin, Jetpack Compose, Material 3 and liquid glass.
It reads photos and videos directly from `MediaStore`. It does not use a database, a navigation library, an image-loading network stack or an icon library.

## Features

- **Photos**: 4-column square grid (1dp gaps), newest at bottom, opens at the bottom, sticky date headers, video duration badges, pinch to change 2–6 columns, fast-scroll date bubble, layout menu (Select, View → Immersive / By date) and single-select filter menu.
- **Viewer**: full-screen pager with a small gap between photos, pinch and double-tap zoom (2.5x at the tap point), tap to show or hide controls (200ms fade), swipe down to dismiss, filmstrip, share, favourite, edit, trash, info sheet and overflow menu.
- **Video viewer**: play/pause, time, seek bar, speed menu (2.0x to 0.25x), mute, captions-free muted autoplay, capture-frame camera button, and a white playhead on the filmstrip thumbnail.
- **Viewer menus**: Move to album, Copy to album, Rename, Convert to PDF, Set as wallpaper, Set as contact avatar, Set as private, and Convert to compatible format for HEIC/AVIF/HDR photos. Offline extras above the filmstrip: a ProXDR chip on HDR photos and a Google Lens chip.
- **Albums**: Pin grid (Recent, Camera, Videos, Screenshots, Favourites and app-named or hand-pinned albums) with an Adjust sheet, More albums row, Media types card (Motion Photo, GIF, Panorama, Screen recordings, Dolby Vision/HDR when present), and a More card (Private, Cleanup suggestions, Recently deleted). Bottom bar: settings sliders, tab pill, new-album plus.
- **Settings**: Backup to Google Photos, Sort dropdown, Photo display mode (Dark / Light / System), Autoplay videos without sound, Erase personal information on share, Compatibility JPEG sharing, Edited-file saving behaviour, Show Private album, Permissions, About Photos, Help and feedback.
- **Create**: Popular 3×2 tile grid. Collage works offline (2–9 photos, export PNG to `Pictures/Aperture`); Video Editor opens the system editor; other tiles show "Coming soon". No machine-learning models are in the APK.
- **Animations**: one spring (`dampingRatio = 0.82`, `stiffness = 300`); the thumbnail grows into the viewer and shrinks back on close, the grid dims behind it, buttons press to 0.94, menus pop from 0.85, the tab pill slides, and content crossfades. All motion is skipped when the system animation scale is off (Remove animations).
- **Liquid glass**: bars, buttons, menus, sheets and dialogs sample and blur the content behind them through [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass).

Hiding an item is an app-level operation. It removes the item from the main feed and moves it into the optional Private album. It does not encrypt the file or remove it from other apps.

## Build

The project uses the same current toolchain as Backdrop:

- JDK 21
- Gradle 9.9.3 (wrapper included)
- Android Gradle Plugin 9.5.3, Kotlin 2.5.0
- `compileSdk` / `targetSdk` 37.2, `minSdk` 26
- Android SDK Platform 37.2 and Build-Tools 37.0.0

```bash
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:assembleRelease
./gradlew :app:assembleDebug
```

`assembleRelease` produces a signed, minified APK at `app/build/outputs/apk/release/app-release.apk`. A built copy is kept in the repo at [`dist/app-release.apk`](dist/app-release.apk). To install it, open the file on the device or run `adb install dist/app-release.apk`.

The release build signs with the keystore in `signing/aperture-release.jks` (alias `aperture`; store and key password `aperture123`; certificate SHA-256 `EF:FD:54:DA:FD:94:13:F5:2A:E2:95:F2:CE:AB:09:27:2F:5F:CB:A9:F4:90:24:D6:FE:7F:AD:99:D8:E2:B7:CE`). Keep this keystore for future updates, because Android only installs an update when it is signed with the same key. This is a self-signed app key for personal use, not a Play Store key.

Measured output of this revision: **1,373,182 bytes (~1.31 MiB)**, 60 entries, SHA-256 `ed10da4d83a2e87e7a71f196476735ef6c3e7ce9f4d625bccb60559544a55283`. Native libraries are the four small `libandroidx.graphics.path.so` files (arm64-v8a, armeabi-v7a, x86 and x86_64).

## Permissions

- `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` (Android 13+), `READ_EXTERNAL_STORAGE` (Android 12 and lower)
- `WRITE_EXTERNAL_STORAGE` only on Android 9 and lower, for saving collages, frames and JPG/PNG copies
- `SET_WALLPAPER` for "Set as wallpaper"

## APK size settings

- `isMinifyEnabled = true` and `isShrinkResources = true` in the release build type
- R8 full mode: `android.enableR8.fullMode=true`
- No ABI filter: all four `libandroidx.graphics.path.so` variants are kept, so the APK installs on ARM and x86 devices, including 32-bit ones
- `androidResources.localeFilters += arrayOf("en")` (the AGP 9 form of `resConfigs "en"`)
- No unused fonts, assets, mipmaps or XML menus; the launcher icon is a vector adaptive icon
- Icons are small vector drawables, not an icon library
- Small Coil memory cache (14 MB), 240 px thumbnail requests
- Packaging excludes Kotlin metadata, license files and debug probes; dependencies info is excluded from the APK

## Dependencies

- Compose BOM `2026.12.00`: `ui`, `foundation`, `material3`
- `androidx.activity:activity-compose:1.13.0`
- Coil `3.7.0`: `coil-compose`, `coil-video`
- Backdrop `io.github.kyant0:backdrop:2.0.2` from Maven Central

Backdrop uses `RenderEffect` for blur on Android 12+ and lens refraction on Android 13+. On older versions the controls fall back to dark translucent surfaces.

## Notes and limits

- "Export as motion photo" for short video clips is not included.
- "Edited-file saving behaviour" is stored as a preference; the external editor app still controls how it saves.
- Erasing personal information strips GPS tags from shared JPEG files. Compatibility mode re-encodes shared images as JPEG. Shared videos are sent unchanged.
- With "Remove animations" on, transitions, springs and menu scale/fade are skipped.
- Media type detection (Motion Photo, GIF, Panorama, Screen recordings, Dolby Vision/HDR) uses MediaStore fields, MIME types and file or folder names, and may miss unusual files.

## Icons

The first 20 icons are Android vector drawables converted from the Regular-weight SF Symbol templates in [OrchardKit/open-symbols](https://github.com/OrchardKit/open-symbols):

- Lucide icons (ISC License): `images`, `gallery-vertical-end`, `circle-plus`, `layout-grid`, `sliders-horizontal`, `search`, `ellipsis-vertical`, `chevron-left`, `x`, `check`, `plus`, `heart`, `pencil`, `trash`, `info`, `share`, `play`, `video`, `folder`
- Font Awesome `heart` (CC BY 4.0) for the filled favourite icon

The remaining small UI icons (lock, broom, chevrons, camera, pause, mute, volume, sliders, Google Photos mark, collage, stickers, video editor film, sparkles, eraser, portrait, GIF, panorama, screen record, HDR, motion photo, copy, move, PDF, wallpaper, contact, help) and the launcher mark are drawn in this project as simple 24dp vectors.

Backdrop is licensed under Apache 2.0.

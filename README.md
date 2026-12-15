# Aperture

A small native Android gallery built with Kotlin, Jetpack Compose, Material 3 and liquid glass.
It reads photos and videos directly from `MediaStore`. It does not use a database, a navigation library, an image-loading network stack or an icon library.

## Features

- **Photos**: 4-column square grid (1dp gaps), newest at bottom, opens at the bottom, sticky date headers, video duration badges, pinch to change 2–6 columns, fast-scroll date bubble, layout menu (Select, Immersive / By date) and single-select filter menu.
- **Viewer**: full-screen pager, pinch and double-tap zoom, tap to show or hide controls, `VideoView` playback with muted autoplay, filmstrip, share, favourite, edit, trash, info sheet and overflow menu (Set as, Rename, Add to album, Hide, Details).
- **Albums**: Pin section with Recent, Camera, Videos, Screenshots, Favourites and pinned albums; Adjust sheet; More albums row built from `BUCKET_DISPLAY_NAME`; optional Private album.
- **Settings**: Newest at bottom / top, autoplay without sound, Show Private album, About. Stored in `SharedPreferences`.
- **Liquid glass**: bars, buttons, menus, sheets and dialogs sample and blur the content behind them through [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass).

The **Create** tab is a placeholder in this minimal build. Collage and movie tools are not included.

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

`assembleRelease` produces an unsigned, minified APK at `app/build/outputs/apk/release/app-release-unsigned.apk`. A built copy is kept in the repo at [`dist/app-release-unsigned.apk`](dist/app-release-unsigned.apk). Add your own signing config to install it on a device.

Measured output of this revision: **1,284,513 bytes (~1.22 MiB)**, 37 entries, with `classes.dex` at 2,393,044 bytes and `resources.arsc` at 10,672 bytes. The only native library is `lib/arm64-v8a/libandroidx.graphics.path.so` (9,952 bytes).

## APK size settings

- `isMinifyEnabled = true` and `isShrinkResources = true` in the release build type
- R8 full mode: `android.enableR8.fullMode=true`
- `abiFilters += "arm64-v8a"` (the only native library kept is androidx's 9.5 KB path helper)
- `androidResources.localeFilters += arrayOf("en")` (the AGP 9 form of `resConfigs "en"`)
- No unused fonts, assets, mipmaps or XML menus; the launcher icon is a vector adaptive icon
- Icons are 20 small vector drawables, not an icon library
- Small Coil memory cache (14 MB), 240 px thumbnail requests
- Packaging excludes Kotlin metadata, license files and debug probes; dependencies info is excluded from the APK

## Dependencies

- Compose BOM `2026.12.00`: `ui`, `foundation`, `material3`
- `androidx.activity:activity-compose:1.13.0`
- Coil `3.7.0`: `coil-compose`, `coil-video`
- Backdrop `io.github.kyant0:backdrop:2.0.2` from Maven Central

Backdrop uses `RenderEffect` for blur on Android 12+ and lens refraction on Android 13+. On older versions the controls fall back to dark translucent surfaces. Hiding an item is an app-level operation: it removes the item from the main feed and moves it into the optional Private album. It does not encrypt the file or remove it from other apps.

## Icons

The icons are Android vector drawables converted from the Regular-weight SF Symbol templates in [OrchardKit/open-symbols](https://github.com/OrchardKit/open-symbols):

- Lucide icons (ISC License): `images`, `gallery-vertical-end`, `circle-plus`, `layout-grid`, `sliders-horizontal`, `search`, `ellipsis-vertical`, `chevron-left`, `x`, `check`, `plus`, `heart`, `pencil`, `trash`, `info`, `share`, `play`, `video`, `folder`
- Font Awesome `heart` (CC BY 4.0) for the filled favourite icon
- Launcher mark and the "empty album" gradient are drawn in the project

Backdrop is licensed under Apache 2.0.

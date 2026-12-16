# Changelog and Technical Notes

This file contains Aperture's release history, implementation details, build instructions, signing information and other technical notes. For the user-facing overview, see [`README.md`](README.md).

## Current release

- **Version/date:** 2026-12-16
- **APK:** `dist/app-release.apk`
- **Size:** 1,505,658 bytes (~1.44 MiB)
- **SHA-256:** `48aa95858d508b943939a3d2c69425d81edaf86d5aa220f3bfe23c9bf4ca8b12`
- **Native libraries:** all four small `libandroidx.graphics.path.so` variants are included (arm64-v8a, armeabi-v7a, x86 and x86_64).
- **Signing certificate SHA-256:** `EF:FD:54:DA:FD:94:13:F5:2A:E2:95:F2:CE:AB:09:27:2F:5F:CB:A9:F4:90:24:D6:FE:7F:AD:99:D8:E2:B7:CE`

## Build and toolchain

Aperture uses the same current Android toolchain as Backdrop:

- JDK 21
- Gradle 9.9.3 (wrapper included)
- Android Gradle Plugin 9.5.3
- Kotlin 2.5.0
- `compileSdk` / `targetSdk` 37.2
- `minSdk` 26 (Android 8.0)
- Android SDK Platform 37.2 and Build-Tools 37.0.0

```bash
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:assembleRelease
./gradlew :app:assembleDebug
```

`assembleRelease` produces a signed, minified APK at `app/build/outputs/apk/release/app-release.apk`. A built copy is kept in the repo at `dist/app-release.apk`. Install it by opening the file on the device or running:

```bash
adb install dist/app-release.apk
```

### Signing

The release build signs with the keystore in `signing/aperture-release.jks`:

- Alias: `aperture`
- Store and key password: `aperture123`
- Certificate SHA-256: `EF:FD:54:DA:FD:94:13:F5:2A:E2:95:F2:CE:AB:09:27:2F:5F:CB:A9:F4:90:24:D6:FE:7F:AD:99:D8:E2:B7:CE`

Keep this keystore for future updates: Android only installs an update signed with the same key. This is a self-signed app key for personal distribution, not a Play Store key.

### APK size settings

- `isMinifyEnabled = true` and `isShrinkResources = true` in the release build type.
- R8 full mode: `android.enableR8.fullMode=true`.
- No ABI filter: all four `libandroidx.graphics.path.so` variants are kept so the APK installs on ARM and x86 devices, including 32-bit devices.
- `androidResources.localeFilters += arrayOf("en")` (the AGP 9 form of `resConfigs "en"`).
- No unused fonts, assets, mipmaps or XML menus; the launcher icon is a vector adaptive icon.
- Icons are small vector drawables, not an icon library.
- Small Coil memory cache (14 MB), 240 px thumbnail requests.
- Packaging excludes Kotlin metadata, license files and debug probes; dependencies info is excluded from the APK.

## Dependencies

- Compose BOM `2026.12.00`: `ui`, `foundation`, `material3`
- `androidx.activity:activity-compose:1.13.0`
- Coil `3.7.0`: `coil-compose`, `coil-video`
- Backdrop `io.github.kyant0:backdrop:2.0.2` from Maven Central

The app does not use a database, navigation library, image-loading network stack or icon library. Backdrop uses `RenderEffect` for blur on Android 12+ and lens refraction on Android 13+; older versions fall back to dark translucent surfaces.

## Permissions

- `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` (Android 13+), `READ_EXTERNAL_STORAGE` (Android 12 and lower)
- `READ_MEDIA_VISUAL_USER_SELECTED` (Android 14+ partial media access)
- `WRITE_EXTERNAL_STORAGE` only on Android 9 and lower, for saving frames and JPG copies
- `SET_WALLPAPER` for "Set as wallpaper"
- `MANAGE_EXTERNAL_STORAGE` (All files access) for direct MediaStore edits and moving items to Recently deleted without the system dialog
- `ACCESS_MEDIA_LOCATION` for location metadata in the info panel and sharing options

`<queries>` declares `com.google.android.apps.photos` so Android 11+ package visibility allows the Back up to Google Photos button to launch Google Photos when installed.

The app has no `INTERNET` permission. "Back up to Google Photos" only opens the Google Photos app (or its Play Store page if missing); Android has no public API for a third-party app to toggle Google Photos Backup or upload to a user's Google Photos library without OAuth/account integration.

## Architecture and implementation notes

See [`architecture.md`](architecture.md) and [`agent.md`](agent.md) for the detailed component map and collaboration notes.

- **Media source:** reads photos and videos directly from `MediaStore` (`GalleryState` in `Media.kt`) with no database.
- **Viewer transitions:** `ViewerTransitionState` in `ViewerTransition.kt` holds translation, scale, clip progress, drag progress, thumbnail bounds and release velocity. Open/close use a container transform that morphs a clip rectangle between the grid tile and the image bounds with a single image layer changing smoothly from center-crop to fit.
- **Viewer paging:** `HorizontalPager` with adjacent-page composition; the filmstrip is a `LazyRow` that stays synced to the current page and clamps indices when the list shrinks.
- **Photo delete animation:** grid removal is immediate with frozen `DeletingPhoto` ghost tiles that shrink/fade while `animateItem` springs remaining tiles into place.
- **Animations:** shared spring `dampingRatio = 0.82f`, `stiffness = 300f` via `appSpringSpec` / `appSpringDp`; all motion respects `LocalAnimationsEnabled` ("Remove animations").
- **Glass and blur:** liquid glass is limited to the bottom nav bar, round top buttons and small popup menus. The progressive blur header uses AGSL on Android 13+ with a 16-layer fallback. Viewer transitions skip the underlying glass blur to avoid flicker.
- **Themes:** dark-only palette; settings and hidden-item lists are stored in `SharedPreferences`.
- **Hidden items:** app-level filtering only; files are not encrypted or removed from other apps.

## Icon sources

The first 20 icons are Android vector drawables converted from Regular-weight SF Symbol templates in [OrchardKit/open-symbols](https://github.com/OrchardKit/open-symbols):

- Lucide icons (ISC License): `images`, `gallery-vertical-end`, `circle-plus`, `layout-grid`, `sliders-horizontal`, `search`, `ellipsis-vertical`, `chevron-left`, `x`, `check`, `plus`, `heart`, `pencil`, `trash`, `info`, `share`, `play`, `video`, `folder`
- Font Awesome `heart` (CC BY 4.0) for the filled favourite icon

The remaining small UI icons (lock, broom, chevrons, camera, pause, mute, volume, sliders, Google Photos mark, collage, stickers, video editor film, sparkles, eraser, portrait, GIF, panorama, screen record, HDR, motion photo, copy, move, PDF, wallpaper, contact, help) and the launcher mark are drawn in this project as simple 24dp vectors. Backdrop is licensed under Apache 2.0.

## Notes and known limits

- "Export as motion photo" for short video clips is not included.
- "Edited-file saving behaviour" is stored as a preference; the external editor app still controls how it saves.
- Erasing personal information strips GPS tags from shared JPEG files. Compatibility mode re-encodes shared images as JPEG. Shared videos are sent unchanged.
- With "Remove animations" on, transitions, springs and menu scale/fade are skipped.
- Media type detection (Motion Photo, GIF, Panorama, Screen recordings, Dolby Vision/HDR) uses MediaStore fields, MIME types and file or folder names, and may miss unusual files.

## Release history

### 2026-12-16

- `05d9f3e` — Open Google Photos Backup correctly on Android 11+ (`<queries>` package visibility), with Play Store fallback if Google Photos is not installed.
- `648b3e9` — Smooth closing/open transition for cropped non-square thumbnails using a single cover-mapped image layer; instant filmstrip jumps for videos/distant items; cached thumbnail poster behind videos while preparing; About page launcher icon note, "made with love 💗" and shortened legal pages.
- `93b5ca6` — Scrollable `LazyRow` filmstrip (tap to switch, drag to scroll); crash fix for stale pager indices after list shrink; pause cancels in-flight MediaStore refresh while viewer is open.
- `469272b` — Swipe-up opens Info without moving the photo; info-sheet swipe-down dismisses without dragging the photo.
- `287b1b6` — About page shows actual launcher aperture icon and short local-first notes.
- `199c1fb` — Viewer delete closes back to the grid tile before removal; Settings and Albums root system back return to Photos; album popup/search back handling.
- `89d9d1d` — Animated photo deletion in Photos and album grids with shrinking ghost tiles and spring placement.
- `efbd0b7` — Recently deleted grid, bulk/selective delete and restore, and Trash viewer restore/permanent delete.
- `9e7a73c` — Viewer scales photo/video for the info sheet, robust info-sheet dismiss gesture, real progressive blur.
- `27c2ce9` — Decoded EXIF-oriented media aspect and uniform video scaling.
- `5159433` — Stable glass rendering during viewer transitions.
- `9e6a88a` — Viewer band layout without scrims; preloaded album covers and container transitions.
- `fa11c9f` — Drop `MANAGE_MEDIA` (covered by All files access).
- `715f359` — Updated APK measurements and added `architecture.md` / `agent.md`.
- `a22dcbd` — Viewer two-phase composition, no per-frame recomposition, skip glass blur in transitions.
- `5640a45` — Grid/viewer performance: O(1) tile index, item content types, pause refresh while viewer open.
- `9055c24` — Settings blur header fix and crash logger.
- `e70d243` — Blur edges and filmstrip swipe fixes.
- `1c35dae` — Blur, backgrounds, viewer transitions and predictive back polish.
- `863cbca` — Dark-only UI, navigation, viewer rework and album tools.

### 2026-12-15

- `4502df0` — Animations, Albums/Settings/Create tabs and video tools.
- `94c29e2` — Signed release APK and all ABIs.
- `5fc9701` — Initial gallery app source and release APK.
- `01cff9e` — Initial commit.

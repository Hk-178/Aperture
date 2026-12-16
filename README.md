# Aperture

A small native Android gallery built with Kotlin, Jetpack Compose, Material 3 and liquid glass.
It reads photos and videos directly from `MediaStore`. It does not use a database, a navigation library, an image-loading network stack or an icon library.

## Features

- **Dark only**: one dark palette. No light or system theme.
- **Navigation**: round glass back button top-left on every non-root page with the title beside it. Photos is the root; Settings and the Albums tab go back to Photos, Settings sub-pages to Settings, About sub-pages to About; album page, More albums, Cleanup suggestions and Recently deleted go back to Albums. System back follows the same rules.
- **Photos**: 4-column square grid (1dp gaps), newest at bottom, sticky date headers, video duration badges, pinch to change 2–6 columns, fast-scroll date bubble, compact layout/sort popup (Select, View → Immersive / By date), compact filter popup, search button that expands into a full-width field (MediaStore name/album LIKE plus year and month DATE_TAKEN ranges, 250ms debounce), long-press to select.
- **Bottom bar**: icon-only tabs with a sliding pill, a side button that morphs and pops (layout/sort on Photos, Customize on Albums), filter on Photos and "+" (new album) on Albums. Pages slide horizontally between tabs with a light crossfade. In selection mode the nav bar slides down and a dark icon-only selection bar slides up (Share, Delete, Move to album).
- **Viewer**: no scrim or gradient over the photo; while chrome is visible the photo is clipped to the solid-black band between the header and the filmstrip, and one chrome progress animates the photo bounds to full screen and back when chrome hides. Container-transform open and close (clip rectangle morphs between the grid thumbnail and the image bounds; one image layer smoothly center-crop-to-fit morphs instead of crossfading, avoiding flicker on cropped non-square thumbnails; fit bounds use the decoded, EXIF-oriented aspect from the thumbnail bitmap rather than raw MediaStore dimensions), swipe down to close (1:1 x/y drag, scale 1.0 to 0.85, shared progress fades background, overlays and filmstrip, fling or 25% threshold, spring back with release velocity), predictive back drives the same values, pinch and double-tap zoom (2.5x at tap point), 200ms overlay fade, dark filmstrip with only the active thumbnail outlined; scroll the filmstrip freely and tap a thumbnail to switch items (adjacent photos animate, videos and distant thumbnails jump instantly).
- **Video viewer**: TextureView + MediaPlayer, sized at the video's own aspect ratio with uniform scaling only (no stretch or skew), cached grid thumbnail behind the video while it prepares, one player for the current page, released on page change, speed via PlaybackParams (2.0x to 0.25x), draggable seek bar, 200ms position polling, capture-frame button, no filmstrip and no centre play button.
- **Info panel**: tap (i) or swipe up (the photo stays still on an upward swipe) for the date line, file name, location/camera EXIF details, resolution/size/type line, path row and album row. The sheet stays 55% of the screen; only the photo/video scales into the top 45%, and a downward swipe on the sheet or the viewer dismisses it without dragging the photo.
- **Compact glass popups**: about 200dp wide, wrap content height, 44dp rows, 15sp text, 20dp radius, scaling from the button.
- **Albums**: every album cover bitmap is preloaded and cached before the Albums tab appears; counts show only the thousands-separated number (no "items"). Pinned section with default pins (Recent, Videos, Favourites, then the top 3 albums by item count), drag to reorder with animated placement, z-order lift and glide into the slot on drop, Adjust popup for pin/unpin (max 55% screen height, scrollable), Custom sheet (animated reorder and hide More albums, Media type, More), New album dialog (creates an empty album), empty album pages with a picker, More albums page, Cleanup suggestions page (>10 MB, largest first, total size, multi-select), Recently deleted page (media grid with Delete all / Restore all bottom actions, long-press multi-select for selective Delete / Restore, and viewer Delete / Restore actions), and a continuous progressive blur header (AGSL on Android 13+, 16-layer fallback) that stays hidden at rest and fades in on scroll. Only the album cover is clipped; the name and count sit below it. An album opens with the same single-progress container transform as the viewer (composed sharp grid revealed from the tapped cover); closing shrinks back into the cover on one 300ms `CubicBezierEasing(0.2, 0, 0, 1)` curve with no main-thread layout or composition during the transition.
- **Create**: pure black page with the Create title, a three-dot menu and three flat dark tiles (Photo Editor, Video Editor, Collage Maker) that open a "Coming soon" page. The old collage maker was removed. The viewer edit button still uses the system `ACTION_EDIT`.
- **Settings**: Backup to Google Photos, Sort, Autoplay videos without sound, Sharing toggles, Edited-file saving behaviour, Show Private album, Permissions, About Aperture (launcher app icon, name, version from PackageInfo, short local-only notes, "made with love 💗", and three short sub-pages: Aperture User Agreement, Aperture Privacy Notice, Open source licences) and Help and feedback (opens the GitHub issues page). "Back up to Google Photos" opens Google Photos (or its Play Store page if missing); Android has no public API to toggle Google Photos Backup from another app. Every page and sub-page has an opaque black background, and every scrolling page has the progressive blur header.
- **Delete and wallpaper**: a confirm dialog that scales from 0.85 with the shared spring from the tapped delete button (150ms scrim fade, reversed on dismiss), then the selected grid photos shrink from their last bounds and fade while the remaining Photos and album grid tiles spring into place. Confirming a delete in the viewer closes the viewer back to the grid tile before the item disappears, and then runs a direct MediaStore trash with All files access; falls back to the system trash request. Photo wallpaper uses a Home / Lock / Both dialog and `setStream`; video wallpaper is handed to the system with `ACTION_ATTACH_DATA`.
- **Icons**: every icon is referenced through `Icons.kt`, so the set can be swapped in one place.
- **Animations**: one spring (`dampingRatio = 0.82`, `stiffness = 300`) everywhere; all motion is skipped when the system animation scale is off (Remove animations).
- **Liquid glass**: only on the bottom nav bar, round top buttons and small popup menus. Sheets and dialogs are solid `#1C1C1E` or semi-transparent dark.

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

Measured output of this revision: **1,505,658 bytes (~1.44 MiB)**, SHA-256 `48aa95858d508b943939a3d2c69425d81edaf86d5aa220f3bfe23c9bf4ca8b12`. Native libraries are the four small `libandroidx.graphics.path.so` files (arm64-v8a, armeabi-v7a, x86 and x86_64).

## Permissions

- `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` (Android 13+), `READ_EXTERNAL_STORAGE` (Android 12 and lower)
- `WRITE_EXTERNAL_STORAGE` only on Android 9 and lower, for saving frames and JPG copies
- `SET_WALLPAPER` for "Set as wallpaper"
- `MANAGE_EXTERNAL_STORAGE` (All files access) for direct MediaStore edits and moving items to Recently deleted without the system dialog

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

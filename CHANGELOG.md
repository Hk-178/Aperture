# Changelog and Technical Notes

This file contains Aperture's release history, implementation details, build instructions, signing information and other technical notes. For the user-facing overview, see [`README.md`](README.md).

## Current release

- **Version/date:** 1.0.3 / 2026-12-17
- **Main APK (Android 11+):** `dist/aperture.apk` (release asset `aperture.apk`)
  - **Size:** 1,494,106 bytes (~1.42 MiB)
  - **SHA-256:** `6729d78ace154f482071e74c53fc4ee9ad73a63104dd73ec865394871a3a466e`
  - **Package:** `com.aperture.gallery`, minSdk 30, targetSdk 37
- **Legacy APK (Android 8–10):** `dist/aperture-legacy.apk` (release asset `aperture-legacy.apk`)
  - **Size:** 1,523,654 bytes (~1.45 MiB)
  - **SHA-256:** `45d3c6d82e5a19e5a2dff3a504c681ebb4736d8ca46a6c3d1f873695428fbcf4`
  - **Package:** `com.aperture.gallery.legacy`, label "Aperture Legacy", minSdk 26, maxSdk/targetSdk 29
- **Native libraries:** all four small `libandroidx.graphics.path.so` variants are included in both APKs (arm64-v8a, armeabi-v7a, x86 and x86_64).
- **What's new:** Android 15 delete, trash and restore fixes — MediaStore request dialogs now receive media-collection item URIs instead of generic file URIs, direct trash no longer writes the derived `DATE_EXPIRES` column and only failed items fall back to the system dialog. Settings no longer shows a floating scroll pill and its root layout fits without scrolling, keeping scroll only as a fallback. The main APK now requires Android 11 (API 30). A separate **Aperture Legacy** APK covers Android 8–10 with solid non-glass surfaces, a faded-inner-circle launcher icon and an app-managed Recently deleted folder (move to app trash on delete, restore, permanent delete, 30-day auto-expiry) because Android 8–10 have no system-wide trash.
- **Signing:** release builds are signed with a local keystore configured via untracked `keystore.properties` (keystore/password are not stored in Git). The previous public test key was rotated; installs signed with the old key must be uninstalled before installing builds signed with the new key.

## Build and toolchain

Aperture uses the same current Android toolchain as Backdrop:

- JDK 21
- Gradle 9.9.3 (wrapper included)
- Android Gradle Plugin 9.5.3
- Kotlin 2.5.0
- `compileSdk` 37.2
- Product flavors `modern` (`minSdk` 30 / Android 11+, `targetSdk` 37) and `legacy` (`minSdk` 26 / Android 8, `maxSdk`/`targetSdk` 29)
- Android SDK Platform 37.2 and Build-Tools 37.0.0

```bash
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:assembleRelease
./gradlew :app:assembleDebug
```

`assembleRelease` produces two signed, minified APKs:

- `app/build/outputs/apk/modern/release/app-modern-release.apk` → copied to `dist/aperture.apk`
- `app/build/outputs/apk/legacy/release/app-legacy-release.apk` → copied to `dist/aperture-legacy.apk`

Install them by opening the files on the device or running:

```bash
adb install dist/aperture.apk          # Android 11+
adb install dist/aperture-legacy.apk   # Android 8-10 (separate app id)
```

### Signing

Release builds sign with a local keystore configured by `keystore.properties` (gitignored). Keep the keystore and passwords out of Git and back them up privately.

- `keystore.properties` keys: `storeFile`, `storePassword`, `keyAlias`, `keyPassword`
- The previously committed test keystore/password were public and have been rotated. Builds signed with the new key are **not** an update over the old-key APK; uninstall the old install first.

This is a self-signed app key for personal distribution, not a Play Store key.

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

- `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` (Android 13+), `READ_EXTERNAL_STORAGE` (Android 8-12)
- `READ_MEDIA_VISUAL_USER_SELECTED` (Android 14+ partial media access)
- `SET_WALLPAPER` for "Set as wallpaper"
- `MANAGE_EXTERNAL_STORAGE` (All files access) for direct MediaStore edits and moving items to Recently deleted without the system dialog (Android 11+)
- Legacy APK only: `WRITE_EXTERNAL_STORAGE` (maxSdkVersion 29) and `requestLegacyExternalStorage="true"` for direct file moves, renames, saves and the app-managed trash on Android 8-10
- `ACCESS_MEDIA_LOCATION` for location metadata in the info panel and sharing options

`<queries>` declares `com.google.android.apps.photos` so Android 11+ package visibility allows the Back up to Google Photos button to launch Google Photos when installed.

The app has no `INTERNET` permission. "Back up to Google Photos" only opens the Google Photos app (or its Play Store page if missing); Android has no public API for a third-party app to toggle Google Photos Backup or upload to a user's Google Photos library without OAuth/account integration.

## Architecture and implementation notes

See [`architecture.md`](architecture.md) and [`agent.md`](agent.md) for the detailed component map and collaboration notes.

- **Editions:** the `modern` flavor (`com.aperture.gallery`, Android 11+) uses MediaStore's system trash and All files access. The `legacy` flavor (`com.aperture.gallery.legacy`, Android 8-10, targetSdk 29) uses solid fallback surfaces, legacy storage paths, `LegacyTrash.kt` (app trash folder under `filesDir/trash` plus a JSON index) and direct file moves/rescans. Both share the same Compose UI and source set.
- **Media source:** reads photos and videos directly from `MediaStore` (`GalleryState` in `Media.kt`) with no database. Optional metadata columns (`SPECIAL_FORMAT` API 37+, `HAS_GAIN_MAP` API 37.1/U Ext 23+, `COLOR_TRANSFER` and `XMP` API 30+) are version-gated and queried with a progressive fallback if a provider rejects one; Apple Live Photos are paired by same-folder/same-basename still + `.MOV`.
- **Viewer transitions:** `ViewerTransitionState` in `ViewerTransition.kt` holds translation, scale, clip progress, drag progress, thumbnail bounds and release velocity. Open/close use a container transform that morphs a clip rectangle between the grid tile and the image bounds with a single image layer changing smoothly from center-crop to fit. The overlay stays up until the pager has painted its image/poster (mounted near the end of open), and grid tiles remain composed while hidden with alpha so returning to the holder never shows a blank frame. Closing waits for the overlay bitmap from the shared cache before animating.
- **Viewer paging:** `HorizontalPager` with adjacent-page composition; videos on the settled page's neighbouring pages are preloaded and the outgoing player is paused instead of released until it leaves the preload window, so swiping between videos hands off to a prepared decoder. The filmstrip is a `LazyRow` that stays synced to the current page and clamps indices when the list shrinks.
- **Photo delete animation:** grid removal is immediate with frozen `DeletingPhoto` ghost tiles that shrink/fade while `animateItem` springs remaining tiles into place.
- **Animations:** shared spring `dampingRatio = 0.82f`, `stiffness = 300f` via `appSpringSpec` / `appSpringDp`; pop-ups and pop-in controls use the bouncier underdamped spring `POP_DAMPING = 0.55f`, `POP_STIFFNESS = 420f` via `appPopSpringSpec`. Every new transition checks `LocalAnimationsEnabled` ("Remove animations") and snaps when motion is disabled.
  - **Pop-ups:** `GlassMenu`, `SolidDialog`, `ConfirmDeleteDialog`, `NewAlbumDialog`, `AlbumChooserDialog` and `AlbumsCustomSheet` animate in with a pop spring from their trigger bounds (`anchor` / `origin`) and play a scale/fade exit before `onDismiss` clears them. Callers keep menus composed with `visible` and pass button bounds; viewer More/Speed menus, Photos/Albums/Create/Settings menus, selection-bar dialogs and the delete confirmations all anchor to their trigger. The viewer favourite heart pops on toggle and the fast-scroll date bubble scales out of the scroll thumb.
  - **Slide-in / slide-off:** Settings main/About/sub-pages slide horizontally in the direction of navigation; overlay pages (More albums, Cleanup suggestions, Recently deleted, Settings) and the album picker slide in from the right and back off, with a full-size transparent placeholder keeping the outgoing overlay visible during exit. Closing Settings returns to the root tab it was opened from (Photos, Albums or Create). Album sub-pages without a shared-element cover (Private and media-type categories) slide in from the right and back out; shared-element album pages keep their existing expand/shrink motion. Photos selection/picker top bars slide from the top and back off, the search field slides in/out, and Cleanup/Trash bottom action bars slide up/down. Create's tool page and top bar slide both ways. Existing tab sliding, bottom-nav/selection-bar sliding and folder open/close animation are preserved.
  - **Rearrangements:** Photos grid tiles use `animateItem` placement plus a short fade when columns, filter, edited state, search or sort changes; the empty/loading state fades/scales. Album pinned grids keep `animateBounds`, the More albums row uses `animateItem`, and album search results fade; Cleanup and Trash grids use `animateItem` placement and fade. The album Custom layout sheet still slides down to close, and the existing album open/close and viewer open/close container transforms were not modified.
  - **Remove animations:** with system animation scale at zero, all menus, dialogs, page slides, grid fades and scrim animations snap directly to their end state.
- **Album rows and cards:** Media type / More card rows use plain clickable without press-scale so starting a scroll over the card no longer wiggles it. Create uses large strictly black-and-white gradient cards with white monochrome icons and descriptions that route to the existing Coming soon page. All UI icons are monochrome white/black; the viewer favourite heart stays white in both outline and filled states. The viewer bottom toolbar has share, favourite, info and delete (no edit action); the Settings UI only exposes implemented options (sharing toggles and Private album toggle are hidden while their internal preferences remain readable).
- **Glass and blur:** liquid glass is used for the bottom nav bar, round top buttons, small popup menus and the floating scroll pill in the right-edge scroll lane (Photos, Albums, More albums, Cleanup, Recently deleted, Settings and About). Backdrop uses `RenderEffect` blur on Android 12+ and lens refraction on Android 13+; on Android 11 surfaces fall back to dark translucent/solid tints without blur, and the app still runs normally. The progressive blur header uses AGSL on Android 13+ with a 16-layer fallback on Android 12 and older. Viewer transitions skip the underlying glass blur to avoid flicker.
- **Themes:** dark-only palette; settings and hidden-item lists are stored in `SharedPreferences`.
- **Hidden items:** app-level filtering only; files are not encrypted or removed from other apps.

## Icon sources

All 49 UI glyphs are 24dp Android vector drawables generated from [Phosphor Icons](https://github.com/phosphor-icons/core) (MIT License):

- Bold weight for standard icons; Fill weight for play, pause and the filled favourite heart.
- `Icons.kt` remains the single semantic mapping from app names to drawable resources.
- Custom vectors are retained only for the Aperture launcher mark and the Google Photos brand mark.
- Backdrop is licensed under Apache 2.0.

## Notes and yet-to-implement features

- "Export as motion photo" for short video clips is not included.
- "Edited-file saving behaviour" is stored as a preference; the external editor app still controls how it saves.
- Erasing personal information strips GPS tags from shared JPEG files. Compatibility mode re-encodes shared images as JPEG. Shared videos are sent unchanged.
- With "Remove animations" on, transitions, springs and menu scale/fade are skipped.
- Media type detection uses MediaStore fields (special format, gain map, HDR color transfer), XMP packets, MIME types and file/folder name fallbacks; files with no metadata or unusual recorder names may be missed, and some columns are only available on newer Android releases.
- The full user-facing list of unfinished features lives in the README under "Yet to implement".

## Release history

### 2026-12-17

- 1.0.3 — Android 15 delete/trash/restore fix (media-collection URIs for MediaStore requests, no read-only `DATE_EXPIRES` write, per-item fallback to the system dialog); Settings scroll pill removed and root layout fits; main APK now Android 11+ (minSdk 30), plus a separate Android 8–10 **Aperture Legacy** APK (`com.aperture.gallery.legacy`, label "Aperture Legacy", faded-inner-circle launcher icon, no glass fallback surfaces, app-managed trash with restore, permanent delete and 30-day auto-expiry, legacy `WRITE_EXTERNAL_STORAGE`/`requestLegacyExternalStorage`); versionCode 4, versionName 1.0.3.
- `1373a6d` — Motion and playback follow-up (v1.0.2): full-size overlay placeholder restores slide-back exits for Settings, More albums, Cleanup suggestions and Recently deleted; Settings closes back to its originating tab; album sub-pages without a shared-element cover slide in/back out; adjacent viewer videos preload and the outgoing player is kept prepared for smooth swipes; floating glass scroll pill in the right-edge scroll lane across Photos, albums, cleanup and settings screens; versionCode 3, versionName 1.0.2.
- `5f309a1` — Motion polish (v1.0.1): bouncy origin-aware pop-ups with exit transitions, slide-in/slide-off page and bar transitions, animated grid/section rearrangements after filter/search/sort/pin changes; preserved album and viewer open/close transforms; bumped version to 1.0.1 (versionCode 2).

### 2026-12-16

- `e9a143c` — Repository page app icon and Android/Kotlin/Compose/Material badges; added `CONTRIBUTORS.md`; renamed release APK to `dist/aperture.apk` (GitHub release asset `aperture.apk`).
- `b7defd3` — Strictly black-and-white Create page cards and icons; white favourite heart.
- `b7b2b32` — Remove viewer edit action, expand Create page cards with descriptions, remove unimplemented Sharing and Private album settings, stop media-type card press-scale wiggle during scroll.
- `818a3ee` — Dedicated Media Type sub-pages backed by platform metadata/XMP classification (Live & motion photos, GIFs, Panoramas, Screen recordings, HDR photos & videos); intrinsic-height pinned album grid so last-row counts never clip; seamless viewer open/close handoff without blank frames; Custom layout sheet slides down on close; New album dialog animated like delete confirmation.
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

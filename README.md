<p align="center">
  <img src="docs/icon.svg" width="112" height="112" alt="Aperture app icon">
</p>

<h1 align="center">Aperture</h1>

<p align="center">
  <a href="https://developer.android.com"><img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&amp;logo=android&amp;logoColor=white" alt="Android 8.0+"></a>
  <a href="https://kotlinlang.org"><img src="https://img.shields.io/badge/Kotlin-2.5-7F52FF?style=for-the-badge&amp;logo=kotlin&amp;logoColor=white" alt="Kotlin"></a>
  <a href="https://developer.android.com/jetpack/compose"><img src="https://img.shields.io/badge/Jetpack%20Compose-2026.12-4285F4?style=for-the-badge&amp;logo=jetpackcompose&amp;logoColor=white" alt="Jetpack Compose"></a>
  <a href="https://m3.material.io"><img src="https://img.shields.io/badge/Material%203-dark-000000?style=for-the-badge&amp;logo=materialdesign&amp;logoColor=white" alt="Material 3"></a>
</p>

<p align="center">
  <a href="https://github.com/Hk-178/Aperture/releases/latest"><img src="https://img.shields.io/github/v/release/Hk-178/Aperture?style=for-the-badge&amp;logo=github&amp;label=Release" alt="Latest release"></a>
  <a href="https://github.com/Hk-178/Aperture/releases"><img src="https://img.shields.io/github/downloads/Hk-178/Aperture/total?style=for-the-badge&amp;logo=github&amp;label=Downloads" alt="Total downloads"></a>
  <a href="https://github.com/Hk-178/Aperture/stargazers"><img src="https://img.shields.io/github/stars/Hk-178/Aperture?style=for-the-badge&amp;logo=github&amp;label=Stars" alt="GitHub stars"></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/Hk-178/Aperture?style=for-the-badge&amp;label=License" alt="License"></a>
</p>

<p align="center">A local Android gallery for your photos and videos. Made with Kotlin and Jetpack Compose, with a liquid-glass interface.</p>

No account. No cloud uploads. No ads.

## Download

- **Latest APK (Android 11+):** [`dist/aperture.apk`](dist/aperture.apk) — [direct download](https://github.com/Hk-178/Aperture/raw/main/dist/aperture.apk)
- **Legacy APK (Android 8–10):** [`dist/aperture-legacy.apk`](dist/aperture-legacy.apk) — [direct download](https://github.com/Hk-178/Aperture/raw/main/dist/aperture-legacy.apk)
- **GitHub release:** [Aperture releases](https://github.com/Hk-178/Aperture/releases/latest) — [download `aperture.apk`](https://github.com/Hk-178/Aperture/releases/latest/download/aperture.apk) or [`aperture-legacy.apk`](https://github.com/Hk-178/Aperture/releases/latest/download/aperture-legacy.apk)
- **Requires:** Android 11.0 or newer for the main APK; Android 8.0–10 (API 26–29) for **Aperture Legacy**
- Both signed release builds include all four common CPU architectures.
- **Aperture Legacy** is a separate app (`com.aperture.gallery.legacy`, label "Aperture Legacy") with a faded-inner-circle icon and the same features using solid dark surfaces instead of glass. Android 8–10 have no system-wide trash, so its Recently deleted is an app-managed trash folder with restore, permanent delete and 30-day auto-expiry.

## Screenshots

<p align="center">
  <img src="screenshots/01-photos.png" width="240" alt="Photos grid">
  <img src="screenshots/02-albums.png" width="240" alt="Albums">
  <img src="screenshots/03-photo-viewer.png" width="240" alt="Photo viewer">
</p>
<p align="center">
  <img src="screenshots/04-video-player.png" width="240" alt="Video player">
  <img src="screenshots/05-create.png" width="240" alt="Create">
  <img src="screenshots/06-photo-info.png" width="240" alt="Photo info">
</p>

Store-ready 1080 × 1920 PNGs are in [`screenshots/`](screenshots/).

## Features

- **Photos:** dark 4-column grid, newest at the bottom, sticky date headers, video duration badges, pinch to change between 2–6 columns, fast-scroll date bubble, search by name, album, year or month, filters, and long-press multi-selection for share, delete or move.
- **Albums:** pinned albums with drag-to-reorder and an Adjust menu, an animated Custom layout sheet that slides down on close, album covers, new and empty albums with an item picker, More albums, Cleanup suggestions for large files, and Recently deleted. Menus and dialogs pop out of their buttons and shrink back on dismiss; overlay and album sub-pages slide in from the right and slide back off, and a floating glass scroll pill marks your position in the right-edge scroll lane.
- **Media types:** dedicated pages for Live & motion photos, GIFs, Panoramas, Screen recordings, and HDR photos & videos. Classification uses Android's media metadata where available (motion/GIF/special-format flags, gain maps, HDR color transfer, XMP) with filename and folder fallbacks for older or unindexed files.
- **Fullscreen viewer:** edge-to-edge photo and video viewing with a seamless grid-to-viewer transition, tap to show or hide controls, swipe down to close, swipe left/right to change items, swipe up for info, pinch or double-tap to zoom, and a scrollable thumbnail filmstrip. Tap a thumbnail to open that item; adjacent photos animate, while videos and distant items open immediately. Toolbar actions are share, favourite, info and delete.
- **Videos:** play with optional muted autoplay, change speed from 0.25x to 2x, drag to seek, capture a frame, and save as wallpaper. Adjacent videos preload in the viewer so swiping between clips hands off smoothly.
- **Info panel:** shows date, file name, camera/location details, resolution, size, type, path and album. Swipe down on the photo or the sheet to close it.
- **Delete and recover:** animated delete, Recently deleted with restore or permanent delete, bulk actions and selective restore. On Android 11+, deletion and restore go directly through media storage with All files access, otherwise Android's confirmation dialog is used. On Android 8–10 (Aperture Legacy), deleted items move to an app-managed trash folder for 30 days.
- **Settings:** Back up to Google Photos, sort order, muted autoplay, edited-file saving behaviour, permissions, About, and Help & feedback.
- **Create:** large black-and-white Photo Editor, Video Editor and Collage Maker cards with monochrome white icons and short descriptions; each opens a Coming soon page for now.
- **Glass on older Android:** liquid glass blur and lens effects work where Android supports them (blur on Android 12+, lens refraction on Android 13+). On Android 11 and in the Android 8–10 Aperture Legacy build, glass surfaces fall back to dark translucent or solid surfaces; the rest of the app works normally.
- **Motion:** Aperture respects Android's "Remove animations" setting and snaps transitions when it is enabled. Menu, dialog and sheet pop-ups use a bouncy spring from their trigger and animate closed; search, selection bars, picker/overlay pages, album sub-pages and Settings sub-pages slide in and out; closing Settings returns to the tab it was opened from; photo, album, Cleanup and Recently deleted grids animate rearrangements after filtering, searching, sorting or pinning. A glass scroll pill floats in the right-edge scroll lane on scrollable pages, and the existing album and viewer open/close transforms are preserved.

## Back up to Google Photos

Aperture does not sign in to Google or upload files itself. The **Back up to Google Photos** button opens the Google Photos app, where you can turn on Backup using the Google account already on your phone. If Google Photos is not installed, Aperture opens its Play Store page.

## Privacy and permissions

Aperture works directly with the photos and videos on your device. It has no account system, analytics, ads, or network permission for uploading your files. Links and external apps (such as Google Lens, Google Photos or the issues page) open outside Aperture and follow their own privacy policies.

Permissions used:

- **Photos and videos** — read your media library.
- **All files access** — edit, move and delete media directly without repeated system prompts (Android 11+ main APK).
- **Storage access** — on Android 8–10, Aperture Legacy requests read and write access to manage photos, albums and its app trash.
- **Set wallpaper** — apply a photo or video as wallpaper.

## Yet to implement

Aperture is still growing. These features are not available yet:

- **Photo editor** — crop, rotate, straighten, filters, brightness/colour adjustments and markup.
- **Video editor** — trim, crop, filters, speed changes and audio controls.
- **Collage maker** — layouts, frames, spacing and templates.
- **Private folder** — a real hidden vault with its own lock, not just an app-level album filter.
- **App lock** — PIN or biometric lock for the whole app.
- **Shred metadata on share** — remove EXIF, GPS, camera details and other hidden data from shared photos and videos.
- **Compatibility sharing** — convert HEIC/AVIF/HDR photos to JPEG for apps that cannot open them.
- **Motion photo export** — turn a short video into a motion photo.
- **Metadata editing** — change date, location, caption or other details from the Info panel.
- **Built-in Google Photos backup** — Google Photos has no public API for third-party apps to toggle Backup, so Aperture only opens Google Photos.
- **Better media type detection** — classify Live/motion photos, screen recordings and HDR files even when the Android version does not expose the needed metadata.
- **Album management** — rename and delete custom albums, hide albums, and batch copy between albums.
- **Smart search** — search by people, places, objects or text in photos; current search covers name, album, year and month.
- **Cleanup tools** — find duplicates, blurry shots, screenshots and other low-value files, not only large files.
- **Slideshow, casting and picture-in-picture** — play a slideshow, cast to a TV or keep a video playing in PiP.
- **Widgets and shortcuts** — home-screen widgets and quick actions for common tasks.
- **Backup and restore** — export and import Aperture settings, albums and favourites.

## License

Aperture is released under the [Apache License 2.0](LICENSE).
Copyright © 2026 Hk-178.

You may use, modify and distribute the project, including for commercial purposes, as long as you keep the required notices and follow the license terms. Third-party libraries, icons and assets remain under their own licenses — see [Credits](#credits) below.

## Credits

- UI: Jetpack Compose and Material 3.
- Image loading: Coil.
- Liquid glass: Backdrop / AndroidLiquidGlass by Kyant0 (Apache 2.0).
- UI icons: [Phosphor Icons](https://phosphoricons.com) (MIT License). The launcher and Google Photos marks are custom vectors.

Made with love 💗

## Contributors

See [`CONTRIBUTORS.md`](CONTRIBUTORS.md) for the people and AI coding agents who helped build Aperture.

## Changelog and technical details

See [`CHANGELOG.md`](CHANGELOG.md) for release history, build instructions, signing details, technical notes and dependency versions.

# Aperture

A dark-only, local Android gallery for your photos and videos. Made with Kotlin and Jetpack Compose, with a liquid-glass interface.

No account. No cloud uploads. No ads.

## Download

- **Latest APK:** [`dist/app-release.apk`](dist/app-release.apk) — [direct download](https://github.com/Hk-178/Aperture/raw/main/dist/app-release.apk)
- **Requires:** Android 8.0 or newer
- Signed release build with all four common CPU architectures.

## Features

- **Photos:** dark 4-column grid, newest at the bottom, sticky date headers, video duration badges, pinch to change between 2–6 columns, fast-scroll date bubble, search by name, album, year or month, filters, and long-press multi-selection for share, delete or move.
- **Albums:** pinned albums with drag-to-reorder and an Adjust menu, an animated Custom layout sheet that slides down on close, album covers, new and empty albums with an item picker, More albums, Cleanup suggestions for large files, and Recently deleted.
- **Media types:** dedicated pages for Live & motion photos, GIFs, Panoramas, Screen recordings, and HDR photos & videos. Classification uses Android's media metadata where available (motion/GIF/special-format flags, gain maps, HDR color transfer, XMP) with filename and folder fallbacks for older or unindexed files.
- **Fullscreen viewer:** edge-to-edge photo and video viewing with a seamless grid-to-viewer transition, tap to show or hide controls, swipe down to close, swipe left/right to change items, swipe up for info, pinch or double-tap to zoom, and a scrollable thumbnail filmstrip. Tap a thumbnail to open that item; adjacent photos animate, while videos and distant items open immediately.
- **Videos:** play with optional muted autoplay, change speed from 0.25x to 2x, drag to seek, capture a frame, and save as wallpaper.
- **Info panel:** shows date, file name, camera/location details, resolution, size, type, path and album. Swipe down on the photo or the sheet to close it.
- **Delete and recover:** animated delete, Recently deleted with restore or permanent delete, bulk actions and selective restore. With All files access, deletion and restore go directly through media storage; otherwise Android's confirmation dialog is used.
- **Private album:** optional hidden section on the Photos screen. Items are hidden inside Aperture, not encrypted or removed from other apps.
- **Settings:** Back up to Google Photos, sort order, muted autoplay, sharing options, private album, permissions, About, and Help & feedback.
- **Create:** Photo Editor, Video Editor and Collage Maker entries are placeholders for now.
- **Motion:** Aperture respects Android's "Remove animations" setting and skips transitions when it is enabled.

## Back up to Google Photos

Aperture does not sign in to Google or upload files itself. The **Back up to Google Photos** button opens the Google Photos app, where you can turn on Backup using the Google account already on your phone. If Google Photos is not installed, Aperture opens its Play Store page.

## Privacy and permissions

Aperture works directly with the photos and videos on your device. It has no account system, analytics, ads, or network permission for uploading your files. Links and external apps (such as Google Lens, Google Photos or the issues page) open outside Aperture and follow their own privacy policies.

Permissions used:

- **Photos and videos** — read your media library.
- **All files access** — edit, move and delete media directly without repeated system prompts.
- **Storage write** — only on Android 9 and lower, for saved frames and JPG copies.
- **Set wallpaper** — apply a photo or video as wallpaper.

## Known limits

- "Export as motion photo" is not included.
- The external editor app decides how an edited file is saved; Aperture's edited-file preference is only a hint.
- Compatibility sharing re-encodes shared images as JPEG and strips GPS from shared JPEGs. Shared videos are sent unchanged.
- Media type detection uses the metadata Android exposes plus file and folder names for fallbacks; files with missing metadata, unusual recorder names or older Android versions may not be classified.

## Credits

- UI: Jetpack Compose and Material 3.
- Image loading: Coil.
- Liquid glass: Backdrop / AndroidLiquidGlass by Kyant0 (Apache 2.0).
- UI icons: [Phosphor Icons](https://phosphoricons.com) (MIT License). The launcher and Google Photos marks are custom vectors.

Made with love 💗

## Changelog and technical details

See [`CHANGELOG.md`](CHANGELOG.md) for release history, build instructions, signing details, technical notes and dependency versions.

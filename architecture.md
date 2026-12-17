# Aperture Architecture Documentation

## Overview
Aperture is a native Android gallery application built with **Jetpack Compose**, **Material 3**, and **liquid glass effects** using the Backdrop library. The app reads photos and videos directly from `MediaStore` without using a database, navigation library, image-loading network stack, or icon library.

## Project Structure

```
app/src/main/java/com/aperture/gallery/
├── MainActivity.kt          # Main entry point, Compose setup, permission handling
├── Media.kt                 # GalleryState, MediaItem, Album data classes, queries
├── LegacyTrash.kt           # Android 8-10 app-managed trash, restore, file moves/renames
├── Ui.kt                    # All UI composables (palette, animations, buttons, menus)
├── SettingsScreen.kt        # Settings UI and preferences management
├── Icons.kt                 # Central icon object used throughout the app
├── CrashLogger.kt           # Crash reporting with screen context
└── ViewerTransition.kt      # Viewer transition state management
```

```
app/src/main/res/
├── values/                  # Colors, strings, themes
├── xml/                     # Share paths configuration
├── drawable/                # App icons and icons
└── mipmap-anydpi-v26/     # Launcher adaptive icon
```

## Key Components

### 1. MainActivity (`MainActivity.kt`)
- **Entry point** for the Android app
- Sets up Edge-to-Edge, background color, and content observers
- Creates `GalleryState` and `ImageLoader` instances
- Registers `ContentObserver` for MediaStore changes to refresh the gallery
- Composes `ApertureApp` with `LocalPalette` and `LocalAnimationsEnabled`

### 2. GalleryState (`Media.kt`)
**State management class** that holds all app preferences and media data:
- **Media items**: `items`, `searchResults`, `filtered` items
- **Preferences**: `sortAtBottom`, `autoplayMuted`, `showPrivateAlbum`, `immersive`, `columns`, `hiddenIds`, `localFavourites`, `localEdited`, `eraseExifOnShare`, `compatShare`, `editSaving`, `emptyAlbums`, `pinnedOrder`, `moreOrder`, `sectionOrder`, `sectionHidden`, `manageMediaAsked`
- **Search/filter state**: `query`, `searchOpen`, `selecting`, `selectedIds`, `filter`, `quickType`
- **Methods**: `refresh()`, `updateSortAtBottom()`, `updateEraseExifOnShare()`, `toggleFavourite()`, `hide/unhide()`, `toggleSelected()`, `clearSelection()`, album management (`addEmptyAlbum`, `removeEmptyAlbum`, `savePinnedOrder`, `saveMoreOrder`, `saveSectionOrder`)

**Persistence**: All preferences stored in `SharedPreferences` (`aperture_prefs`) with keys defined as constants.

### 3. UI Layer (`Ui.kt`)
Contains all composable functions organized by concern:

**Color palette** (`AppPalette`, `DarkPalette`):
- Dark-only theme with specific colors for bg, text, muted, card, divider, field, glass, panel, pill
- `AppPalette` is provided via `LocalPalette` composition local

**Animations** (`SPRING_DAMPING`, `SPRING_STIFFNESS`, `POP_DAMPING`, `POP_STIFFNESS`):
- Standard motion uses one spring (`dampingRatio = 0.82`, `stiffness = 300`) via `appSpringSpec` / `appSpringFor`
- Pop-ups and pop-in controls use the bouncier `appPopSpringSpec` (`dampingRatio = 0.55`, `stiffness = 420`)
- `GlassMenu` takes `visible` so it stays composed during exit; menus/dialogs accept trigger bounds (`anchor`) and scale from that point with a fade
- `LocalAnimationsEnabled` composition local disables all animation when system scale is off (every animation helper returns `snap()`)

**Core UI components**:
- `AppTheme()` - Material3 themed with DarkPalette
- `GlassCircleButton()` - Rounded glass button with optional glass effect
- `PageHeader()` - Glass back button + title layout
- `MainTopBar()` - Search field or title + search + menu button
- `SearchField()` - Animated search bar with progress indicator
- `AppBottomBar()` - Bottom navigation with pill tabs and side buttons
- `NavPill()` - Animated tab pill with sliding effect
- `GlassMenu()` - Small glass popup menus anchored to their trigger, with spring entrance and exit
- `GlassScrollPill()` - Floating glass scrollbar pill in the right-edge scroll lane, driven in the layout phase with `gridScrollProgress` / `gridViewportFraction` for lazy grids and scroll-state ratios for columns; respects `LocalAnimationsEnabled` and the glass fallback
- `SolidBottomSheet()` / `SolidDialog()` - Dark overlay sheets/dialogs; `SolidDialog` pops from `anchor` and exposes `close` for animated dismissal
- `PillButton()`, `ToggleSwitch()`, `DarkInputField()` - Common UI controls
- `ConfirmDeleteDialog()` - Origin-aware delete confirmation with pop spring entrance and animated exit
- `AlbumChooserDialog()` - Album selection dialog for move/copy operations
- `ProgressiveBlurHeader()` - Liquid glass blur header (AGSL shader on Android 13+, 16-layer fallback on older)

**Main layout** (`MainActivity.kt` `AppContent` composable):
- Uses `AnimatedContent` for tab transitions (horizontal slide with spring/fade)
- Three main tabs: `MainTab.PHOTOS`, `MainTab.ALBUMS`, `MainTab.CREATE`; Create shows large strictly black-and-white Photo Editor / Video Editor / Collage Maker cards with white monochrome icons and descriptions, each opening a Coming soon page.
- Bottom bar slides down in selection mode
- Selection bar slides up when selection mode is active
- Overlay pages: `Settings`, `MoreAlbums`, `Cleanup`, `Trash` — slide in from the right and slide back off via `AnimatedContent`
- Picker page slides in/out; album page host stays above overlays and below the picker so album open/close is never hidden
- Settings sub-pages slide horizontally in the navigation direction; Photos selection/picker top bars and search field slide in/out
- Album page with shared element expand/shrink transitions; sub-pages without a cover (Private, media-type categories) slide in from the right and back out
- Overlay pages (Settings, More albums, Cleanup suggestions, Recently deleted) slide in from the right and back off over a full-size transparent placeholder; closing Settings returns to its originating root tab
- Viewer screen on top with phase-based visibility

### 4. Settings System (`SettingsScreen.kt`)
**Settings main screen** with sections:
- **Backup**: "Back up to Google Photos"
- **Browsing**: "Sort" (newest at bottom/top), "Autoplay videos without sound"
- **More**: "Edited-file saving behaviour" (ASK/COPY/REPLACE), "Permissions", "About Aperture", "Help and feedback"

**About screen** with sub-pages:
- "Aperture User Agreement"
- "Aperture Privacy Notice"
- "Open source licences" (Jetpack Compose, Coil, Backdrop, Icons)

**Settings state** managed by `GalleryState` methods:
- `updateSortAtBottom()`, `updateAutoplayMuted()`, `updateEraseExifOnShare()`, `updateCompatShare()`, `updateEditSaving()`, `updateShowPrivateAlbum()`, `updateImmersive()`

### 5. Navigation System
- **Bottom pill navigation** with 3 tabs: Photos, Albums, Create
- **Side buttons** in bottom bar: Layout/sort (Photos), Customize (Albums)
- **Filter button** (Photos only)
- **Top bar** with back button, title, and search/menu
- **Overlay pages** stacked on top of main content:
  - `Settings` - settings main screen and sub-pages
  - `MoreAlbums` - browse additional albums
  - `Cleanup` - cleanup suggestions (>10 MB)
  - `Trash` - Recently deleted with restore/permanent delete
- **Back handling**: Different behavior based on current state (dialog open, overlay open, tab content)
- **Viewer transition**: Shared element animations between grid thumbnail and full-screen viewer

### 6. Liquid Glass Effects
- Uses `com.kyant.backdrop` library for:
  - `layerBackdrop()` - Layer-backed backdrop
  - `rememberLayerBackdrop()` - Remember instance
  - `drawBackdrop()` - Draw backdrop with effects
  - `vibrancy()` - Vibrancy effect
  - `blur()` - Gaussian blur
  - `lens()` - Lens refraction effect
  - `progressiveBlurAgsL()` - Custom AGSL shader for continuous progressive blur (Android 13+)
  - `progressiveBlurLayer()` - 16-layer fallback for Android 12 and older

### 7. Image Loading
- **Coil** (`coil3`): Image loading library with video support (`coil-video`)
- Shared memory cache key: `aperture-media-${item.id}` used by both grid thumbnail and viewer
- Memory cache: 14 MB max size
- Video frame decoding: `VideoFrameDecoder.Factory()`
- Viewer video paging: settled page and neighbours stay preloaded; outgoing players pause in place and are only released outside the preload window so swipes reveal a decoded frame

### 8. Permissions Handling
- Runtime permissions for MediaStore access:
  - Android 13+: `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`
  - Android 14+: `READ_MEDIA_VISUAL_USER_SELECTED` for partial media access
  - Android 11-12 (modern): `READ_EXTERNAL_STORAGE`
  - Android 8-10 (legacy): `READ_EXTERNAL_STORAGE` + `WRITE_EXTERNAL_STORAGE` (manifest `maxSdkVersion=29`, `requestLegacyExternalStorage=true`, `uses-sdk maxSdkVersion=29`)
- `allFilesAccess` permission via `ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION` (Android 11+ modern APK only; the legacy permission screen hides this step)
- Permission state tracked in `GalleryState` and UI

### 9. Data Model
- **MediaItem**: Represents a photo/video with id, uri, name, mime, isVideo, date, dimensions, size, bucket, path, favorite status, motion photo status
- **Album**: Key/name/items grouping
- **AlbumsResult**: Pinned albums, more albums, all albums, default pinned keys
- **PhotoInfo**: EXIF data (GPS, camera details, resolution, size, duration)

### 10. Trash and Deletion
- **Editions**: product flavors `modern` (`com.aperture.gallery`, minSdk 30, targetSdk 37) and `legacy` (`com.aperture.gallery.legacy`, minSdk 26, maxSdk/targetSdk 29, label "Aperture Legacy", faded inner-circle launcher icon, res `bool/legacy_trash=true`).
- **Android 8-10 legacy app-managed trash (`LegacyTrash.kt`)**: deleting moves the file into `<filesDir>/trash` and records original path, name, MIME, dimensions, size, date and deletion time in `index.json`; Recently deleted maps those entries to `MediaItem`s backed by `file://` URIs; restore moves the file back, deletes the index entry and rescans/reindexes it (preserving `DATE_ADDED`); permanent delete removes the file; entries older than 30 days are purged automatically on refresh. Move/rename use direct file moves + MediaStore delete + rescan, and saves/copies use pre-Android-10 public-directory paths + MediaStore `DATA` inserts. No system request dialogs exist on these versions.
- **Android 11+ system trash (`Media.kt`/`MainActivity.kt`)**:
- **All files access**: `IS_TRASHED=1` is written directly through MediaStore (MediaProvider derives `DATE_EXPIRES` itself); restore writes `IS_TRASHED=0` the same way.
- **Fallback (system dialogs)**: `MediaStore.createTrashRequest`, `createDeleteRequest` and `createWriteRequest` only accept media-collection item URIs (`images/media/#`, `video/media/#`), not the generic `file/#` rows used by the gallery queries. `MediaItem.mediaStoreRequestUri()` translates each item to its images/video collection URI before requesting or retrying an operation.
- Permanent delete first calls `ContentResolver.delete` on the media URI; anything MediaProvider refuses (for example non-owned pending/trashed items) is sent to the system delete dialog.
- MediaProvider on Android 15 gates direct mutation and file access of pending/trashed items on ownership, requiring All files access for direct operations on items created by other apps.
- Crash reports include: SDK version, device info, screen context, error message, stack trace

## Data Flow

1. **App start**: `MainActivity` creates `GalleryState`, registers content observer, composes UI
2. **Media refresh**: Content observer triggers `galleryState.refresh()` which queries MediaStore
3. **User interaction**: UI events -> `GalleryState` methods -> preference updates -> UI recomposition
4. **Settings changes**: `SettingsScreen` UI -> `GalleryState.updateX()` -> prefs saved -> UI reflects new state
5. **Media operations** (delete, move, copy, share): Launched on IO dispatchers, updates `GalleryState`, shows toast
6. **Crash reporting**: Uncaught exception handler writes to `last_crash.txt`, includes screen context from `ScreenTracker`

## Key Constants

| Constant | Value | Meaning |
|---|---|---|
| `PREFS` | `"aperture_prefs"` | SharedPreferences file name |
| `KEY_SORT_BOTTOM` | `"sort_at_bottom"` | Sort preference |
| `KEY_AUTOPLAY` | `"autoplay_muted"` | Autoplay muted preference |
| `KEY_PRIVATE_ALBUM` | `"show_private_album"` | Show private album |
| `KEY_IMMERSIVE` | `"view_immersive"` | Immersive mode |
| `KEY_COLUMNS` | `"grid_columns"` | Number of columns (2-6) |
| `KEY_HIDDEN` | `"hidden_items"` | Hidden item IDs |
| `KEY_FAVOURITES` | `"local_favourites"` | Favorite item IDs |
| `KEY_EDITED` | `"local_edited"` | Edited item IDs |
| `KEY_ERASE_EXIF` | `"erase_exif_on_share"` | EXIF erase preference |
| `KEY_COMPAT_SHARE` | `"compat_share"` | Compatibility share preference |
| `KEY_EDIT_SAVING` | `"edit_saving"` | Edit saving behavior |
| `KEY_EMPTY_ALBUMS` | `"empty_albums"` | Custom album names |
| `KEY_PINNED_ORDER` | `"pinned_order"` | Pinned album order |
| `KEY_MORE_ORDER` | `"more_order"` | More albums order |
| `KEY_SECTION_ORDER` | `"section_order"` | Section order |
| `KEY_SECTION_HIDDEN` | `"section_hidden"` | Hidden sections |
| `KEY_MANAGE_ASKED` | `"manage_media_asked"` | Manage media asked flag |

## Dependencies

- **Compose BOM 2026.12.00**: `ui`, `foundation`, `material3`
- **androidx.activity:activity-compose:1.13.0**
- **Coil 3.7.0**: `coil-compose`, `coil-video`
- **Backdrop 2.0.2**: `io.github.kyant0:backdrop` from Maven Central (liquid glass effects)
- **Android SDK**: 37.2, compileSdk 37.2; `modern` flavor minSdk 30 (Android 11), targetSdk 37; `legacy` flavor minSdk 26 (Android 8.0), maxSdk/targetSdk 29 (Android 10)
- **Kotlin**: 2.5.0
- **Gradle**: 9.9.3

## Build Configuration
- `assembleModernDebug` / `assembleLegacyDebug`: Debug builds for testing
- `assembleRelease`: Builds both signed, minified release APKs with R8 full mode (`app-modern-release.apk` and `app-legacy-release.apk`)
- Release signing: local keystore configured via gitignored `keystore.properties` (keystore/password kept out of Git)
- APKs kept in repo at `dist/aperture.apk` (modern, Android 11+) and `dist/aperture-legacy.apk` (legacy, Android 8–10)
- All ABI variants included (arm64-v8a, armeabi-v7a, x86, x86_64)
- Locales filtered to English only
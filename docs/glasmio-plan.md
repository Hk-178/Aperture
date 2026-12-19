# Glasmio Redesign Plan

Target: Glasmio `0.1.7` (group `io.github.neoruaa.glasmio`), Apache-2.0.
Branch: `glasmio-redesign` (main untouched). Local trial only; nothing is pushed.

## What changes at the platform level

- `minSdk` 30 -> **31**. Aperture stops installing on Android 11. On Android 12/12L
  Glasmio falls back to standard blur and simpler materials; the AGSL refraction path
  needs Android 13+. Existing Android 11-only branches become dead code and are removed
  when touched.
- `glasmio-ui` and `glasmio-scaffold` (which expose core, glass, icons and preference
  transitively) are added from Maven Central, pinned to `0.1.7`.

## Architecture

1. **Theme**: wrap the app in `GlasmioTheme(isDark = ...)` and replace Aperture's
   hand-rolled palette values with `GlasmioTheme.colors`, typography with
   `GlasmioTheme.typography` / `GlasmioTextStyles`, spacing with `GlasmioSpacing`, shapes
   with `GlasmioShapes`. Aperture's `LocalPalette` becomes a thin adapter that reads
   Glasmio colors (so screens never hard-code colors).
2. **Backdrop**: replace the Kyant `rememberLayerBackdrop`/`layerBackdrop` host with
   `GlasmioBackdropHost(sampledContent, overlayContent)` and pass the page source through
   `GlasmioBackdropProvider` where a nested surface needs it. Modals use
   `rememberCrossWindowBackdrop` (alerts/sheets) or `LocalBlurBackdrop`.
3. **Glass engine**: only one engine in the final tree. Kyant Backdrop is removed once
   every glass surface is a Glasmio `GlassSurface` / `GlassSurfaceStyle` (or a small
   Aperture wrapper that delegates to it). The `Modifier.glass()` call sites are migrated
   to a single Aperture `GlassContainer` composable backed by Glasmio materials:
   `RegularSmall/Medium/Large` for bars and buttons, `Clear` over media, `Medium` for
   menus/alerts, `Large` for sheets.
4. **Icons**: one `AppIcon` composable (in `Icons.kt`) is the only icon entry point.
   It renders `SfIcon` from `glasmio-icons` by symbol name; Aperture's semantic names
   (`Icons.play`, `Icons.pause`, ...) map to SF Symbol names in that one file. Swapping
   the icon source later touches only `AppIcon`/the map.
5. **Fonts**: no SF Pro bundled. Use the system font, or Inter as a bundled fallback for
   the iOS-like text styles. (Decision in the typography commit.)
6. **Motion**: screens read springs from `GlasmioMotion` and Aperture's
   `LocalAnimationsEnabled` gate; no literal spring values inside screens.

## Screen mapping

| Aperture screen | Glasmio components / patterns |
| --- | --- |
| `MainActivity` shell | `GlasmioTheme`, `GlasmioBackdropHost`, `GlasmioScaffold`; `AnimatedContent` tab switch kept but timed with `GlasmioMotion` |
| Bottom tab bar (`Ui.NavPill`) | `GlasmioNavigationBar` + `GlasmioTabItem` (content-sized, draggable liquid indicator, `BottomNavigationContact`), or `GlasmioTabBar` for the compact variant |
| Top bar (`Ui.MainTopBar`, `PickerTopBar`, `SelectionTopBar`) | `GlasmioTopBar` + `GlasmioToolbarActionGroup`; collapsing title via `GlasmioPageTitle`/`GlasmioPinnedListPage` where lists scroll |
| Search (`Ui.SearchField`) | `GlasmioSearchBar` (active/onActiveChange/onClose, tokens) or `GlasmioFloatingSearch` for the full-screen search route |
| Menus (`Ui.GlassMenu`) | `GlasmioMenu` / `GlasmioContextMenu` with `GlasmioMenuItem`, native source-preview morph |
| Dialogs (`Ui.SolidDialog`, `ConfirmDeleteDialog`, `AlbumChooserDialog`, `UpdateResultDialog`) | `GlasmioAlertDialog` + `GlasmioAlertButtonSpec`; text input via `GlasmioAlertTextField` |
| Sheets (`Ui.SolidBottomSheet`, `AlbumsCustomSheet`, picker sheet, info panel) | `GlasmioBottomSheet` / `GlasmioActionSheet` with detents, grabber, drag-to-dismiss |
| Toasts / messages | Glasmio message bubble + a small host for transient notices (replacing Android `Toast`) |
| Toggle / switch (`Ui.ToggleSwitch`) | `GlasmioSwitch` |
| Segmented controls (lock mode picker, filters) | `GlasmioSegmentedControl` |
| Sliders (viewer zoom/exposure controls, PDF quality) | `GlasmioSlider` / `GlasmioAdaptiveSlider` |
| Photos grid | `GlasmioPinnedListPage`/`GlasmioPageBody` with `LazyVerticalGrid`; `GlasmioContentUnavailableView` for empty states; `GlasmioProgressIndicator` for loading |
| Albums list/grid + reorder | `GlasmioGroupedList`, `GlasmioListRow`, `GlasmioReorderableGroup` (grabber-owned drag), `GlasmioCard` |
| Settings (`SettingsScreen`) | `GlasmioPinnedListPage` + `GlasmioSwitchPreference` / `GlasmioListPreference` / `GlasmioEditTextPreference`, `GlasmioCardTitle`, `GlasmioGroupedTableFooter` |
| Private lock (`PrivateLockUi`) | `GlasmioAlertDialog` or `GlasmioBottomSheet` host, `GlasmioTextField` for PIN/password, Glasmio buttons; biometric path unchanged |
| Viewer (`ViewerScreen`) | full-screen `GlasmioModalOverlay`/`GlasmioBottomSheet` info panel, `GlasmioTopBar` chrome, `GlasmioSlider` for video seek, Glasmio buttons; zoom/pager gestures kept |
| Create screen | `GlasmioCard` tiles, `GlasmioButton`, Glasmio top bar |
| Permission / crash screens | `GlasmioContentUnavailableView`, Glasmio buttons and text fields |
| Selection bars | `GlasmioToolbarActionGroup` inside a capsule `GlassSurface` |

## Migration order (one component group per commit)

1. Dependencies + `minSdk 31` + repositories + NOTICE (no behavior change).
2. Theme + backdrop host adapter (Glasmio theme installed; old glass still used).
3. `AppIcon` wrapper over `glasmio-icons` (all screens switch to it).
4. Typography (system font / Inter) + spacing/shape tokens.
5. Bottom tab bar -> `GlasmioNavigationBar`.
6. Top bars + search -> `GlasmioTopBar` / `GlasmioSearchBar`.
7. Menus -> `GlasmioMenu`.
8. Dialogs/alerts -> `GlasmioAlertDialog`.
9. Sheets -> `GlasmioBottomSheet`/`GlasmioActionSheet`.
10. Toggle/segmented/slider -> `GlasmioSwitch`/`GlasmioSegmentedControl`/`GlasmioSlider`.
11. Lists/settings -> `GlasmioGroupedList`/preferences.
12. Photos/Albums grids -> `GlasmioPageBody`/`GlasmioPinnedListPage`.
13. Viewer chrome -> Glasmio toolbars/overlay.
14. Remove Kyant Backdrop and Aperture's old glass layer; single engine remains.
15. Audit.

Each step must compile and keep: private vault, motion-photo and HDR detection, video
viewer, album reorder, update checks, Effects Auto/Full/Lite, animations-off, English UI,
app name and logo.

## Feature preservation checklist

- Private vault: lock modes, biometric, move/restore/delete, hidden from normal views.
- Motion photo + HDR detection badges.
- Video viewer: play/pause, seek, speed, filmstrip.
- Album reorder and drag/drop.
- Update checks (manual + automatic).
- Effects quality Auto/Full/Lite; animations-off respected.
- No signing keys or passwords committed.

## Known risks

- Glasmio is API 33-optimized for full refraction; API 31/32 get blur-only glass.
- Two glass engines during migration; removal is the last step.
- Compose version alignment between Glasmio 0.1.7 and Aperture's Compose BOM.
- APK size grows (Glasmio AARs + symbol catalog); budget is ~10 MB.

## Audit (after implementation)

Report: dependencies and their sizes, dropped frames while scrolling the photo grid and
opening the viewer, cold start time, and everything left unconverted. Device-only
measurements are marked as such; this environment has no Android device.

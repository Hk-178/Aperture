# Agent Communication Documentation for Aperture

## Purpose
This file provides a standardized framework for multiple AI agents to collaborate on the Aperture codebase. Since this app was developed with multiple agents, clear communication protocols are essential for consistent progress.

## Agent Collaboration Guidelines

### 1. File Reference Convention
When referencing code, always use **absolute paths** relative to the project root:
- `/data/user/0/ai.antigem/files/home/projects/Aperture/`
- Or relative: `Aperture/app/src/main/java/com/aperture/gallery/Filename.kt`

### 2. Communication Pattern
**Always follow this sequence when working on issues:**

1. **Read the relevant file(s)** completely before making changes
2. **Identify the problem area** and note the exact lines/sections
3. **Propose a solution** in your response
4. **Wait for confirmation** from the user or other agents before implementing
5. **Implement the change** using the `edit` tool
6. **Verify the change** by reading the modified file

### 3. Issue Tracking
When discovering issues or making improvements, log them in this format:

```
## Issue: [Short description]
- File: path/to/file.kt
- Lines: XX-YY
- Problem: [description]
- Suggestion: [description]
- Status: [open/in_progress/fixed]
```

### 4. Code Change Pattern
For any code modification, follow this pattern:

```
### Change: [description]
**File**: `path/to/file.kt`
**Lines changed**: X-Y
**What changed**: [brief description]
**Why**: [reason/context]
**Tested**: [yes/no, how verified]
```

### 5. Shared State Awareness
- **GalleryState** (`Media.kt`) is the single source of truth for app preferences
- **UI state** is managed through Compose `remember` and `mutableStateOf`
- **Preferences** are persisted in `SharedPreferences` - changes must update both state AND prefs
- **Image loading** uses Coil with shared memory cache - be aware of cache keys
- **Permission state** is tracked across `MainActivity`, `GalleryState`, and UI

### 6. Common Areas Agents Modify

#### Settings-related changes
- `SettingsScreen.kt` - UI layout, new settings options
- `GalleryState` in `Media.kt` - new preference fields, update methods
- `Ui.kt` - new toggle switches, input fields, menu entries

#### New features
- Add new `MainTab` in `Ui.kt` and `MainActivity.kt`
- Add new overlay page pattern following existing `when (overlay)` in `AppContent`
- Add new settings section following `SettingsMain` pattern

#### Bug fixes
- Search/filter: `GalleryState.scheduleSearch()` in `Media.kt`
- Permissions: `MainActivity` permission launching in `Ui.kt`
- Trash/deletion: `AppContent.trash()` method and `GalleryState` methods
- Viewer transitions: `ViewerTransition.kt` and `AppContent` viewer state

### 7. Code Conventions to Maintain

**Kotlin style**:
- `when` expressions instead of if-else chains
- `kotlinx.coroutines` for async operations
- `coerceIn` for value clamping
- `runCatching` for error-prone operations
- `withContext(Dispatchers.IO)` for database/storage ops
- `spring(dampingRatio = 0.82f, stiffness = 300f)` for animations
- Dark-only color palette (no light/theme toggle)

**Compose patterns**:
- `LocalCompositionLocalProvider` for palette/animations
- `rememberSaveable` for persistent UI state
- `derivedStateOf` for computed derived states
- `Animatable` + `LaunchedEffect` for animated transitions
- `BackHandler` for back button handling

**UI patterns**:
- Dark `#1C1C1E` / black backgrounds
- Liquid glass on bottom nav bar, round top buttons, small popups
- Progressive blur header (AGSL on API 33+, 16-layer fallback)
- Glass tint `0x5C000000`, panel tint `0xCC111113`
- Pill-shaped bottom navigation with sliding indicator
- 44dp rows in lists/menus, 20dp radius on popups

### 8. Working with the Other Agent
When hand-offs occur between agents:

1. **Update this file** with current progress/status
2. **Commit meaningful changes** with descriptive messages
3. **Leave notes** in the code for the next agent (e.g., `// TODO: Agent2 - implement X`)
4. **Test on device/emulator** after each change
5. **Verify git status** before and after changes

### 9. Quick Reference Commands

```bash
# View git status
cd /data/user/0/ai.antigem/files/home/projects/Aperture && git status

# View recent commits
git log --oneline -10

# View diff of changes
git diff

# Search for text in code
grep -r "search_term" --include="*.kt" --include="*.kts" .

# Run specific Gradle task
./gradlew :app:assembleDebug

# Check for compilation errors
./gradlew :app:compileDebugKotlin
```

### 10. Current Known Areas for Improvement

Based on the code review, potential areas that may need attention:

1. **Settings completeness**: All settings from the README are implemented, but verify consistency
2. **Permission handling**: Ensure all permission flows work across Android versions
3. **Trash behavior**: Verify Android R+ vs pre-R fallback works correctly
4. **Search performance**: 250ms debounce is implemented, monitor on large photo libraries
5. **Memory management**: Coil cache size (14 MB) - monitor on low-end devices
6. **Backup functionality**: Google Photos integration point
7. **Private album**: Ensure hidden items move correctly and are distinguishable

## Last Updated
[Timestamp of when this file was created/modified]

## Collaborating Agents
- Agent 1: Initial development, core gallery functionality
- Agent 2: Settings UI, preference management
- Current agent: [To be filled by each agent]
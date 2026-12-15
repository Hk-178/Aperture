package com.aperture.gallery

import android.Manifest
import android.app.Activity
import android.app.WallpaperManager
import android.content.ClipData
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.ColorDrawable
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import coil3.ImageLoader
import coil3.memory.MemoryCache
import coil3.video.VideoFrameDecoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

private const val PHOTOS_PACKAGE = "com.google.android.apps.photos"
private const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"

class MainActivity : ComponentActivity() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var galleryState: GalleryState
    private lateinit var imageLoader: ImageLoader
    private var observer: ContentObserver? = null
    private var resumeTick by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        window.setBackgroundDrawable(ColorDrawable(AndroidColor.BLACK))

        galleryState = GalleryState(applicationContext, appScope)

        imageLoader = ImageLoader.Builder(applicationContext)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(14L * 1024L * 1024L)
                    .build()
            }
            .build()

        val mediaObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                galleryState.refresh()
            }
        }
        contentResolver.registerContentObserver(
            MediaStore.Files.getContentUri("external"),
            true,
            mediaObserver
        )
        observer = mediaObserver

        setContent {
            ApertureApp(
                state = galleryState,
                imageLoader = imageLoader,
                permissionTick = resumeTick,
                onPermissionTick = { resumeTick++ }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
        if (::galleryState.isInitialized && hasMediaPermission(this)) {
            galleryState.refresh()
        }
    }

    override fun onDestroy() {
        observer?.let { contentResolver.unregisterContentObserver(it) }
        appScope.cancel()
        super.onDestroy()
    }
}

@Composable
private fun ApertureApp(
    state: GalleryState,
    imageLoader: ImageLoader,
    permissionTick: Int,
    onPermissionTick: () -> Unit
) {
    val context = LocalContext.current
    val animations = remember(permissionTick) { systemAnimationsEnabled(context) }
    val systemDark = isSystemInDarkTheme()
    val dark = when (state.displayMode) {
        DisplayMode.DARK -> true
        DisplayMode.LIGHT -> false
        DisplayMode.SYSTEM -> systemDark
    }
    val palette = if (dark) DarkPalette else LightPalette
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalAnimationsEnabled provides animations
    ) {
        ApertureTheme(palette) {
            AppContent(
                state = state,
                imageLoader = imageLoader,
                permissionTick = permissionTick,
                onPermissionTick = onPermissionTick,
                animations = animations
            )
        }
    }
}

@Composable
private fun AppContent(
    state: GalleryState,
    imageLoader: ImageLoader,
    permissionTick: Int,
    onPermissionTick: () -> Unit,
    animations: Boolean
) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    val hasPermission = remember(permissionTick) { hasMediaPermission(context) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        onPermissionTick()
        if (hasMediaPermission(context)) state.refresh()
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            runCatching { permissionLauncher.launch(requiredMediaPermissions()) }
        }
    }
    LaunchedEffect(hasPermission) {
        if (hasPermission) state.refresh()
    }

    if (!hasPermission) {
        PermissionScreen(
            onAllow = { runCatching { permissionLauncher.launch(requiredMediaPermissions()) } },
            onOpenSettings = {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
            }
        )
        return
    }

    var tab by remember { mutableStateOf(MainTab.PHOTOS) }
    var settingsOpen by remember { mutableStateOf(false) }
    var activeAlbumKey by remember { mutableStateOf<String?>(null) }
    var viewerIds by remember { mutableStateOf<List<Long>?>(null) }
    var viewerStartId by remember { mutableStateOf(-1L) }
    var viewerOrigin by remember { mutableStateOf<ComposeRect?>(null) }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(state.showPrivateAlbum, activeAlbumKey) {
        if (activeAlbumKey == ALBUM_PRIVATE && !state.showPrivateAlbum) {
            activeAlbumKey = null
        }
    }

    val basePhotoItems = remember(state.items, state.hiddenIds, state.showPrivateAlbum, activeAlbumKey) {
        val albumKey = activeAlbumKey
        if (albumKey == null) {
            state.items.filter { it.id !in state.hiddenIds }
        } else {
            resolveAlbumItems(state.items, albumKey, state.hiddenIds, state.showPrivateAlbum)
        }
    }
    val albumNames = remember(state.items, state.hiddenIds, state.showPrivateAlbum) {
        customAlbumNames(state.items, state.hiddenIds, state.showPrivateAlbum)
    }
    val viewerItems = remember(viewerIds, state.items) {
        val ids = viewerIds ?: return@remember emptyList()
        val byId = state.items.associateBy { it.id }
        ids.mapNotNull { byId[it] }
    }

    var pendingWrite by remember { mutableStateOf<(() -> Boolean)?>(null) }
    var pendingStorageAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val writePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingStorageAction
        pendingStorageAction = null
        if (granted && action != null) action() else toast("Storage permission is needed to save on this Android version")
    }

    fun withStorageWrite(action: () -> Unit) {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingStorageAction = action
            runCatching { writePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) }
        } else {
            action()
        }
    }

    val writeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val action = pendingWrite
        pendingWrite = null
        if (result.resultCode == Activity.RESULT_OK && action != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching { action() }.getOrDefault(false)
                }
                state.refresh()
                toast(if (ok) "Saved" else "Could not change this item")
            }
        }
    }

    val trashLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            state.clearSelection()
            scope.launch {
                delay(120)
                state.refresh()
            }
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            toast("Album folder added")
            scope.launch {
                delay(500)
                state.refresh()
            }
        }
    }

    fun performWrite(uri: Uri, values: ContentValues, successMessage: String) {
        scope.launch {
            val changed = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.update(uri, values, null, null) > 0 }
                    .getOrDefault(false)
            }
            if (changed) {
                state.refresh()
                toast(successMessage)
                return@launch
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val sender = runCatching {
                    MediaStore.createWriteRequest(context.contentResolver, listOf(uri)).intentSender
                }.getOrNull()
                if (sender != null) {
                    pendingWrite = {
                        runCatching {
                            context.contentResolver.update(uri, values, null, null) > 0
                        }.getOrDefault(false)
                    }
                    runCatching {
                        writeLauncher.launch(IntentSenderRequest.Builder(sender).build())
                    }.onFailure { toast("Could not change this item") }
                } else {
                    toast("Could not change this item")
                }
            } else {
                toast("This change needs Android 11 or newer")
            }
        }
    }

    fun trash(targets: List<MediaItem>) {
        if (targets.isEmpty()) return
        val uris = targets.map { it.uri }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sender = runCatching {
                MediaStore.createTrashRequest(context.contentResolver, uris, true).intentSender
            }.getOrNull()
            if (sender != null) {
                runCatching {
                    trashLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }.onFailure { toast("Could not delete these items") }
            } else {
                toast("Could not delete these items")
            }
        } else {
            withStorageWrite {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        uris.forEach { uri ->
                            runCatching { context.contentResolver.delete(uri, null, null) }
                        }
                    }
                    state.clearSelection()
                    state.refresh()
                }
            }
        }
    }

    fun shareItems(targets: List<MediaItem>) {
        if (targets.isEmpty()) return
        val strip = state.eraseExifOnShare
        val compat = state.compatShare
        scope.launch {
            val prepared = withContext(Dispatchers.IO) {
                prepareShare(context, targets, strip, compat)
            }
            if (prepared.isEmpty()) {
                toast("Could not prepare these items")
                return@launch
            }
            val single = prepared.size == 1
            val mime = if (single) targets.first().mime else "*/*"
            val intent = if (single) {
                Intent(Intent.ACTION_SEND)
                    .setType(mime)
                    .putExtra(Intent.EXTRA_STREAM, prepared.first())
                    .apply { clipData = ClipData.newRawUri("", prepared.first()) }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE)
                    .setType("*/*")
                    .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(prepared))
                    .apply {
                        val clip = ClipData.newRawUri("", prepared.first())
                        prepared.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
                        clipData = clip
                    }
            }
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            runCatching { context.startActivity(Intent.createChooser(intent, "Share via")) }
                .onFailure { toast("No app can share this item") }
        }
    }

    fun copyToAlbum(item: MediaItem, rawAlbum: String) {
        val album = cleanAlbumName(rawAlbum)
        if (album.isEmpty()) {
            toast("Enter an album name")
            return
        }
        withStorageWrite {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    copyItemToAlbum(context, item, album)
                }
                if (ok) {
                    state.refresh()
                    toast("Copied to $album")
                } else {
                    toast("Could not copy this item")
                }
            }
        }
    }

    fun saveCollage(uris: List<Uri>, cols: Int) {
        withStorageWrite {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    val bitmap = renderCollage(context, uris, cols, 1080) ?: return@withContext false
                    val saved = saveBitmapToGallery(
                        context, bitmap, "Collage_${fileStamp()}.png", "image/png"
                    )
                    bitmap.recycle()
                    saved
                }
                if (ok) {
                    state.refresh()
                    toast("Collage saved to Pictures/Aperture")
                } else {
                    toast("Could not save the collage")
                }
            }
        }
    }

    fun captureFrame(item: MediaItem, positionMs: Long) {
        withStorageWrite {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val retriever = MediaMetadataRetriever()
                        retriever.setDataSource(context, item.uri)
                        val frame = retriever.getFrameAtTime(
                            positionMs * 1000L,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                        ) ?: retriever.getFrameAtTime()
                        retriever.release()
                        if (frame == null) false else {
                            val saved = saveBitmapToGallery(
                                context, frame, "Frame_${fileStamp()}.jpg", "image/jpeg"
                            )
                            frame.recycle()
                            saved
                        }
                    }.getOrDefault(false)
                }
                if (ok) {
                    state.refresh()
                    toast("Frame saved to Pictures/Aperture")
                } else {
                    toast("Could not save this frame")
                }
            }
        }
    }

    fun convertPdf(item: MediaItem) {
        withStorageWrite {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { saveItemAsPdf(context, item) }
                if (ok) {
                    state.refresh()
                    toast("PDF saved to Downloads/Aperture")
                } else {
                    toast("Could not make a PDF")
                }
            }
        }
    }

    fun setWallpaper(item: MediaItem) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val manager = WallpaperManager.getInstance(context)
                    val flags = WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                    if (item.isVideo) {
                        val retriever = MediaMetadataRetriever()
                        retriever.setDataSource(context, item.uri)
                        val frame = retriever.getFrameAtTime() ?: return@runCatching false
                        retriever.release()
                        val result = manager.setBitmap(frame, null, true, flags)
                        frame.recycle()
                        result != 0
                    } else {
                        val input = context.contentResolver.openInputStream(item.uri)
                            ?: return@runCatching false
                        input.use { manager.setStream(it, null, true, flags) != 0 }
                    }
                }.getOrDefault(false)
            }
            toast(if (ok) "Wallpaper set" else "Could not set wallpaper")
        }
    }

    fun convertCompatible(item: MediaItem) {
        withStorageWrite {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    val bitmap = decodeSampledBitmap(context.contentResolver, item.uri, 4096)
                        ?: return@withContext false
                    val name = item.name.substringBeforeLast('.') + ".jpg"
                    val saved = saveBitmapToGallery(context, bitmap, name, "image/jpeg")
                    bitmap.recycle()
                    saved
                }
                if (ok) {
                    state.refresh()
                    toast("Saved as JPG in Pictures/Aperture")
                } else {
                    toast("Could not convert this item")
                }
            }
        }
    }

    fun openLens(item: MediaItem) {
        val send = Intent(Intent.ACTION_SEND)
            .setType(item.mime)
            .putExtra(Intent.EXTRA_STREAM, item.uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .setPackage(GOOGLE_APP_PACKAGE)
            .apply { clipData = ClipData.newRawUri("", item.uri) }
        runCatching { context.startActivity(send) }.onFailure {
            toast("Google Lens is not available")
        }
    }

    fun selectTab(next: MainTab) {
        state.clearSelection()
        state.closeSearch()
        state.quickType = null
        activeAlbumKey = null
        tab = next
    }

    fun openSettings() {
        state.clearSelection()
        state.closeSearch()
        settingsOpen = true
    }

    if (settingsOpen) {
        SettingsScreen(
            state = state,
            onBack = { settingsOpen = false },
            onOpenGooglePhotos = {
                val intent = context.packageManager.getLaunchIntentForPackage(PHOTOS_PACKAGE)
                if (intent != null) {
                    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { toast("Could not open Google Photos") }
                } else {
                    toast("Google Photos is not installed")
                }
            },
            onOpenPermissions = {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
            }
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize().background(palette.bg)) {
        Crossfade(
            targetState = tab,
            animationSpec = if (animations) tween(200) else snap(),
            label = "tab-content"
        ) { currentTab ->
            when (currentTab) {
                MainTab.PHOTOS -> PhotosScreen(
                    state = state,
                    imageLoader = imageLoader,
                    baseItems = basePhotoItems,
                    title = albumTitle(activeAlbumKey),
                    activeAlbumKey = activeAlbumKey,
                    viewerOpen = viewerIds != null,
                    onBackFromAlbum = {
                        activeAlbumKey = null
                        tab = MainTab.ALBUMS
                    },
                    onOpenViewer = { list, index, origin ->
                        val item = list.getOrNull(index) ?: return@PhotosScreen
                        viewerIds = list.map { it.id }
                        viewerStartId = item.id
                        viewerOrigin = origin
                    },
                    onOpenSettings = { openSettings() },
                    onSelectTab = { selectTab(it) },
                    onShareSelected = { shareItems(it) },
                    onTrashSelected = { trash(it) }
                )

                MainTab.ALBUMS -> AlbumsScreen(
                    state = state,
                    imageLoader = imageLoader,
                    onOpenAlbum = { album ->
                        state.clearSelection()
                        state.closeSearch()
                        state.filter = MediaFilter.ALL
                        state.quickType = null
                        activeAlbumKey = album.key
                        tab = MainTab.PHOTOS
                    },
                    onOpenPrivate = {
                        state.clearSelection()
                        state.closeSearch()
                        state.filter = MediaFilter.ALL
                        state.quickType = null
                        activeAlbumKey = ALBUM_PRIVATE
                        tab = MainTab.PHOTOS
                    },
                    onOpenQuickType = { type ->
                        state.clearSelection()
                        state.closeSearch()
                        state.filter = MediaFilter.ALL
                        state.quickType = type
                        activeAlbumKey = null
                        tab = MainTab.PHOTOS
                    },
                    onRestoreTrashed = { item ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            performWrite(
                                uri = item.uri,
                                values = ContentValues().apply {
                                    put(MediaStore.MediaColumns.IS_TRASHED, 0)
                                },
                                successMessage = "Restored"
                            )
                        } else {
                            toast("Restore needs Android 11 or newer")
                        }
                    },
                    onTrashItems = { trash(it) },
                    onOpenSettings = { openSettings() },
                    onNewAlbum = {
                        runCatching { folderLauncher.launch(null) }
                            .onFailure { toast("No file manager found") }
                    },
                    onOpenCreate = {
                        state.clearSelection()
                        state.closeSearch()
                        activeAlbumKey = null
                        tab = MainTab.CREATE
                    },
                    onSelectTab = { selectTab(it) }
                )

                MainTab.CREATE -> CreateScreen(
                    state = state,
                    imageLoader = imageLoader,
                    onOpenSettings = { openSettings() },
                    onSelectTab = { selectTab(it) },
                    onLaunchVideoEditor = { item ->
                        val intent = Intent(Intent.ACTION_EDIT)
                            .setDataAndType(item.uri, if (item.mime.startsWith("video/")) item.mime else "video/*")
                            .addFlags(
                                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            )
                        runCatching { context.startActivity(Intent.createChooser(intent, "Trim video")) }
                            .onFailure { toast("No video editor app found") }
                    },
                    onSaveCollage = { uris, cols -> saveCollage(uris, cols) }
                )
            }
        }

        if (viewerIds != null) {
            ViewerScreen(
                items = viewerItems,
                startId = viewerStartId,
                origin = viewerOrigin,
                state = state,
                imageLoader = imageLoader,
                albumNames = albumNames,
                onClose = {
                    viewerIds = null
                    viewerOrigin = null
                },
                onMoveToAlbum = { item, rawAlbum ->
                    val album = cleanAlbumName(rawAlbum)
                    if (album.isEmpty()) {
                        toast("Enter an album name")
                    } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        toast("Moving to albums needs Android 10 or newer")
                    } else {
                        val directory =
                            (if (item.isVideo) Environment.DIRECTORY_MOVIES
                            else Environment.DIRECTORY_PICTURES) + "/" + album + "/"
                        performWrite(
                            uri = item.uri,
                            values = ContentValues().apply {
                                put(MediaStore.MediaColumns.RELATIVE_PATH, directory)
                            },
                            successMessage = "Moved to $album"
                        )
                    }
                },
                onCopyToAlbum = { item, rawAlbum -> copyToAlbum(item, rawAlbum) },
                onRename = { item, rawName ->
                    val newName = withPreservedExtension(rawName, item.name)
                    if (newName != item.name) {
                        performWrite(
                            uri = item.uri,
                            values = ContentValues().apply {
                                put(MediaStore.MediaColumns.DISPLAY_NAME, newName)
                            },
                            successMessage = "Renamed"
                        )
                    }
                },
                onSetAs = { item ->
                    val intent = Intent(Intent.ACTION_ATTACH_DATA)
                        .setDataAndType(item.uri, item.mime)
                        .putExtra("mimeType", item.mime)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    runCatching {
                        context.startActivity(Intent.createChooser(intent, "Set as"))
                    }.onFailure { toast("No app can set this item") }
                },
                onSetContactAvatar = { item ->
                    val intent = Intent(Intent.ACTION_ATTACH_DATA)
                        .setDataAndType(item.uri, item.mime)
                        .putExtra("mimeType", item.mime)
                        .putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    runCatching {
                        context.startActivity(Intent.createChooser(intent, "Set as contact avatar"))
                    }.onFailure { toast("No app can set this as a contact avatar") }
                },
                onConvertPdf = { item -> convertPdf(item) },
                onSetWallpaper = { item -> setWallpaper(item) },
                onConvertCompatible = { item -> convertCompatible(item) },
                onCaptureFrame = { item, positionMs -> captureFrame(item, positionMs) },
                onLens = { item -> openLens(item) },
                onEdit = { item ->
                    val intent = Intent(Intent.ACTION_EDIT)
                        .setDataAndType(item.uri, item.mime)
                        .addFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                    runCatching {
                        context.startActivity(intent)
                        state.markEdited(item.id)
                    }.onFailure { toast("No editor app found") }
                },
                onShare = { shareItems(listOf(it)) },
                onTrash = { trash(it) }
            )
        }
    }
}

@Composable
private fun PermissionScreen(
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(CardColor)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Glyph(
                    id = R.drawable.ic_photos,
                    modifier = Modifier.size(34.dp),
                    tint = Color.White
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Your photos, on your device",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeight = 32.sp
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Aperture needs access to the photos and videos on this device so it can show them. Nothing is uploaded.",
                color = MutedText,
                fontSize = 14.5.sp,
                textAlign = TextAlign.Center,
                lineHeight = 21.sp
            )
            Spacer(Modifier.height(28.dp))
            Box(
                modifier = Modifier
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .pressTap(role = Role.Button, onClick = onAllow)
                    .padding(horizontal = 30.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Allow access",
                    color = Color.Black,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .pressTap(role = Role.Button, onClick = onOpenSettings)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Open settings",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

private fun fileStamp(): String =
    SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

private fun uniqueFile(dir: File, name: String): File {
    var file = File(dir, name)
    if (!file.exists()) return file
    val dot = name.lastIndexOf('.')
    val base = if (dot > 0) name.substring(0, dot) else name
    val ext = if (dot > 0) name.substring(dot) else ""
    var index = 1
    while (file.exists()) {
        file = File(dir, "${base}_$index$ext")
        index++
    }
    return file
}

private fun decodeSampledBitmap(resolver: ContentResolver, uri: Uri, maxDim: Int): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }.getOrNull()
}

private fun prepareShare(
    context: Context,
    targets: List<MediaItem>,
    stripLocation: Boolean,
    compatibility: Boolean
): List<Uri> {
    if (!stripLocation && !compatibility) return targets.map { it.uri }
    val resolver = context.contentResolver
    val dir = File(context.cacheDir, "share").apply { mkdirs() }
    return targets.map { item ->
        if (item.isVideo) {
            item.uri
        } else {
            runCatching {
                val out: File
                if (compatibility) {
                    val bitmap = decodeSampledBitmap(resolver, item.uri, 2048) ?: return@runCatching item.uri
                    out = File(dir, "share_${item.id}.jpg")
                    FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                    bitmap.recycle()
                } else {
                    out = File(dir, "share_${item.id}_${item.name}")
                    resolver.openInputStream(item.uri)?.use { input ->
                        FileOutputStream(out).use { output -> input.copyTo(output) }
                    }
                    val isJpeg = item.mime.contains("jpeg", true) || item.mime.contains("jpg", true) ||
                        item.name.endsWith(".jpg", true) || item.name.endsWith(".jpeg", true)
                    if (isJpeg) {
                        runCatching {
                            val exif = ExifInterface(out.absolutePath)
                            listOf(
                                ExifInterface.TAG_GPS_LATITUDE,
                                ExifInterface.TAG_GPS_LATITUDE_REF,
                                ExifInterface.TAG_GPS_LONGITUDE,
                                ExifInterface.TAG_GPS_LONGITUDE_REF,
                                ExifInterface.TAG_GPS_ALTITUDE,
                                ExifInterface.TAG_GPS_ALTITUDE_REF,
                                ExifInterface.TAG_GPS_TIMESTAMP,
                                ExifInterface.TAG_GPS_DATESTAMP,
                                ExifInterface.TAG_GPS_PROCESSING_METHOD,
                                ExifInterface.TAG_GPS_AREA_INFORMATION
                            ).forEach { tag -> exif.setAttribute(tag, null) }
                            exif.saveAttributes()
                        }
                    }
                }
                FileProvider.getUriForFile(context, context.packageName + ".fileprovider", out)
            }.getOrDefault(item.uri)
        }
    }
}

private fun copyItemToAlbum(context: Context, item: MediaItem, album: String): Boolean {
    val resolver = context.contentResolver
    val input = resolver.openInputStream(item.uri) ?: return false
    return input.use { source ->
        runCatching {
            val baseDir = if (item.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
            val collection = if (item.isVideo) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, item.name)
                    put(MediaStore.MediaColumns.MIME_TYPE, item.mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "$baseDir/$album/")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(collection, values) ?: return@runCatching false
                resolver.openOutputStream(uri)?.use { output -> source.copyTo(output) } ?: return@runCatching false
                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
                true
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(baseDir), album).apply { mkdirs() }
                val file = uniqueFile(dir, item.name)
                FileOutputStream(file).use { output -> source.copyTo(output) }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                    put(MediaStore.MediaColumns.MIME_TYPE, item.mime)
                    @Suppress("DEPRECATION")
                    put(MediaStore.MediaColumns.DATA, file.absolutePath)
                }
                resolver.insert(collection, values) != null
            }
        }.getOrDefault(false)
    }
}

private fun saveBitmapToGallery(
    context: Context,
    bitmap: Bitmap,
    displayName: String,
    mime: String
): Boolean {
    val resolver = context.contentResolver
    val format = if (mime == "image/png") Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Aperture/")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching false
            val written = resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(format, 92, out)
            } ?: return@runCatching false
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            written
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "Aperture"
            ).apply { mkdirs() }
            val file = uniqueFile(dir, displayName)
            val written = FileOutputStream(file).use { out -> bitmap.compress(format, 92, out) }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                @Suppress("DEPRECATION")
                put(MediaStore.MediaColumns.DATA, file.absolutePath)
            }
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            written
        }
    }.getOrDefault(false)
}

private fun renderCollage(
    context: Context,
    uris: List<Uri>,
    cols: Int,
    size: Int
): Bitmap? {
    if (uris.isEmpty()) return null
    val safeCols = cols.coerceIn(1, 4)
    val rows = ceil(uris.size.toDouble() / safeCols).toInt().coerceAtLeast(1)
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(AndroidColor.BLACK)
    val gap = 4
    val cellW = (size - gap * (safeCols + 1)) / safeCols
    val cellH = (size - gap * (rows + 1)) / rows
    val resolver = context.contentResolver
    uris.forEachIndexed { index, uri ->
        val col = index % safeCols
        val row = index / safeCols
        val left = gap + col * (cellW + gap)
        val top = gap + row * (cellH + gap)
        val bitmap = decodeSampledBitmap(resolver, uri, max(cellW, cellH) * 2) ?: return@forEachIndexed
        val bw = bitmap.width
        val bh = bitmap.height
        val targetRatio = cellW.toFloat() / cellH
        val srcW: Int
        val srcH: Int
        if (bw.toFloat() / bh > targetRatio) {
            srcH = bh
            srcW = (bh * targetRatio).toInt().coerceAtLeast(1)
        } else {
            srcW = bw
            srcH = (bw / targetRatio).toInt().coerceAtLeast(1)
        }
        val srcLeft = (bw - srcW) / 2
        val srcTop = (bh - srcH) / 2
        val src = Rect(srcLeft, srcTop, srcLeft + srcW, srcTop + srcH)
        val dst = RectF(
            left.toFloat(), top.toFloat(),
            (left + cellW).toFloat(), (top + cellH).toFloat()
        )
        canvas.drawBitmap(bitmap, src, dst, null)
        bitmap.recycle()
    }
    return out
}

private fun saveItemAsPdf(context: Context, item: MediaItem): Boolean {
    val resolver = context.contentResolver
    val bitmap = decodeSampledBitmap(resolver, item.uri, 2400) ?: return false
    val document = PdfDocument()
    return try {
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val margin = 24f
        val availableW = 595f - margin * 2
        val availableH = 842f - margin * 2
        val scale = min(availableW / bitmap.width, availableH / bitmap.height)
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale
        val left = (595f - drawW) / 2f
        val top = (842f - drawH) / 2f
        page.canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), null)
        document.finishPage(page)
        val name = item.name.substringBeforeLast('.') + ".pdf"
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/Aperture/"
                    )
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching false
                val written = resolver.openOutputStream(uri)?.use { out ->
                    document.writeTo(out)
                    true
                } ?: return@runCatching false
                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
                written
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "Aperture"
                ).apply { mkdirs() }
                val file = uniqueFile(dir, name)
                FileOutputStream(file).use { out -> document.writeTo(out) }
                true
            }
        }.getOrDefault(false)
    } finally {
        document.close()
        bitmap.recycle()
    }
}

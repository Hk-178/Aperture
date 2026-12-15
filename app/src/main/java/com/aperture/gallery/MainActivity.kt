package com.aperture.gallery

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
            ApertureTheme {
                val tick = resumeTick
                ApertureApp(
                    state = galleryState,
                    imageLoader = imageLoader,
                    permissionTick = tick,
                    onPermissionTick = { resumeTick++ }
                )
            }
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

    fun shareItems(targets: List<MediaItem>) {
        if (targets.isEmpty()) return
        val intent = if (targets.size == 1) {
            val item = targets.first()
            Intent(Intent.ACTION_SEND)
                .setType(item.mime)
                .putExtra(Intent.EXTRA_STREAM, item.uri)
                .apply {
                    clipData = ClipData.newRawUri("", item.uri)
                }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE)
                .setType("*/*")
                .putParcelableArrayListExtra(
                    Intent.EXTRA_STREAM,
                    ArrayList(targets.map { it.uri })
                )
                .apply {
                    val clip = ClipData.newRawUri("", targets.first().uri)
                    targets.drop(1).forEach { clip.addItem(ClipData.Item(it.uri)) }
                    clipData = clip
                }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { context.startActivity(Intent.createChooser(intent, "Share via")) }
            .onFailure { toast("No app can share this item") }
    }

    fun selectTab(next: MainTab) {
        state.clearSelection()
        state.closeSearch()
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
            onBack = { settingsOpen = false }
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize().background(PureBlack)) {
        when (tab) {
            MainTab.PHOTOS -> PhotosScreen(
                state = state,
                imageLoader = imageLoader,
                baseItems = basePhotoItems,
                title = albumTitle(activeAlbumKey),
                activeAlbumKey = activeAlbumKey,
                onBackFromAlbum = {
                    activeAlbumKey = null
                    tab = MainTab.ALBUMS
                },
                onOpenViewer = { list, index ->
                    val item = list.getOrNull(index) ?: return@PhotosScreen
                    viewerIds = list.map { it.id }
                    viewerStartId = item.id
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
                    activeAlbumKey = album.key
                    tab = MainTab.PHOTOS
                },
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
                onOpenSettings = { openSettings() },
                onSelectTab = { selectTab(it) },
                onSearch = {
                    selectTab(MainTab.PHOTOS)
                    state.openSearch()
                }
            )
        }

        if (viewerIds != null) {
            ViewerScreen(
                items = viewerItems,
                startId = viewerStartId,
                state = state,
                imageLoader = imageLoader,
                albumNames = albumNames,
                onClose = { viewerIds = null },
                onSetAs = { item ->
                    val intent = Intent(Intent.ACTION_ATTACH_DATA)
                        .setDataAndType(item.uri, item.mime)
                        .putExtra("mimeType", item.mime)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    runCatching {
                        context.startActivity(Intent.createChooser(intent, "Set as"))
                    }.onFailure { toast("No app can set this item") }
                },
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
                onAddToAlbum = { item, rawAlbum ->
                    val album = cleanAlbumName(rawAlbum)
                    if (album.isEmpty()) {
                        toast("Enter an album name")
                    } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        toast("Adding to albums needs Android 10 or newer")
                    } else {
                        val directory =
                            (if (item.isVideo) Environment.DIRECTORY_MOVIES
                            else Environment.DIRECTORY_PICTURES) + "/" + album + "/"
                        performWrite(
                            uri = item.uri,
                            values = ContentValues().apply {
                                put(MediaStore.MediaColumns.RELATIVE_PATH, directory)
                            },
                            successMessage = "Added to $album"
                        )
                    }
                },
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
                    .tap(role = Role.Button, onClick = onAllow)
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
                    .tap(role = Role.Button, onClick = onOpenSettings)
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

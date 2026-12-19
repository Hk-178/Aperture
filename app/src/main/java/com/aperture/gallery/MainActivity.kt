package com.aperture.gallery

import android.app.Activity
import android.app.WallpaperManager
import android.content.ClipData
import android.content.ComponentName
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import android.graphics.drawable.ColorDrawable
import android.graphics.pdf.PdfDocument
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.util.Log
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.core.content.FileProvider
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.toBitmap
import com.kyant.backdrop.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioActionSheetContent
import io.github.neoruaa.glasmio.glass.glassBackdropSource
import io.github.neoruaa.glasmio.glass.trackBackdropPosition
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import coil3.memory.MemoryCache
import coil3.video.VideoFrameDecoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val PHOTOS_PACKAGE = "com.google.android.apps.photos"
private const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"

class MainActivity : ComponentActivity() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var galleryState: GalleryState
    private lateinit var imageLoader: ImageLoader
    private var observers: List<ContentObserver> = emptyList()
    private var resumeTick by mutableStateOf(0)
    private var appUnlocked by mutableStateOf(true)
    private var showingSystemAuth = false
    private var pendingUnlockPrompt = false
    private val appLockLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        showingSystemAuth = false
        pendingUnlockPrompt = false
        if (result.resultCode == Activity.RESULT_OK) {
            appUnlocked = true
        }
    }
    private var pendingPrivateUnlockAction: (() -> Unit)? = null
    private var privatePinPromptVisible by mutableStateOf(false)
    private val privateUnlockLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val action = pendingPrivateUnlockAction
        pendingPrivateUnlockAction = null
        if (result.resultCode == Activity.RESULT_OK) action?.invoke()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.BLACK))

        galleryState = GalleryState(applicationContext, appScope)
        val locked = galleryState.appLockEnabled && canUseAppLock(this)
        appUnlocked = !locked
        pendingUnlockPrompt = locked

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
        observers = externalVolumes(this).map { volume ->
            contentResolver.registerContentObserver(
                MediaStore.Files.getContentUri(volume),
                true,
                mediaObserver
            )
            mediaObserver
        }
        if (observers.isEmpty()) {
            contentResolver.registerContentObserver(
                MediaStore.Files.getContentUri("external"),
                true,
                mediaObserver
            )
            observers = listOf(mediaObserver)
        }

        setContent {
            ApertureApp(
                state = galleryState,
                imageLoader = imageLoader,
                permissionTick = resumeTick,
                onPermissionTick = { resumeTick++ },
                appUnlocked = appUnlocked,
                onRequestUnlock = { requestAppUnlock() },
                onAuthenticatePrivate = { action -> authenticateForPrivate(galleryState, action) }
            )
            if (privatePinPromptVisible) {
                PrivateLockAuthScreen(
                    state = galleryState,
                    onDismiss = {
                        privatePinPromptVisible = false
                        pendingPrivateUnlockAction = null
                    },
                    onUnlocked = {
                        privatePinPromptVisible = false
                        val action = pendingPrivateUnlockAction
                        pendingPrivateUnlockAction = null
                        action?.invoke()
                    },
                    onBiometric = { onSuccess, onFail -> tryBiometricUnlock(onSuccess, onFail) }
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
        if (::galleryState.isInitialized && galleryState.appLockEnabled && !appUnlocked && !showingSystemAuth && pendingUnlockPrompt) {
            pendingUnlockPrompt = false
            requestAppUnlock()
        }
    }

    override fun onStop() {
        super.onStop()
        if (::galleryState.isInitialized && galleryState.appLockEnabled && !showingSystemAuth && !isChangingConfigurations) {
            appUnlocked = false
            pendingUnlockPrompt = true
        }
    }

    private fun canUseAppLock(context: Context = this): Boolean {
        val km = context.getSystemService(KeyguardManager::class.java) ?: return false
        return km.isDeviceSecure
    }

    private fun requestAppUnlock() {
        if (showingSystemAuth || appUnlocked) return
        val km = getSystemService(KeyguardManager::class.java)
        if (km == null || !km.isDeviceSecure) {
            appUnlocked = true
            return
        }
        val intent = km.createConfirmDeviceCredentialIntent("Unlock Aperture", "Use your device screen lock")
        if (intent == null) {
            appUnlocked = true
            return
        }
        showingSystemAuth = true
        try {
            appLockLauncher.launch(intent)
        } catch (_: Throwable) {
            showingSystemAuth = false
            appUnlocked = true
        }
    }

    fun tryBiometricUnlock(onSuccess: () -> Unit, onFail: () -> Unit) {
        try {
            val bm = getSystemService(BiometricManager::class.java)
            val can = bm?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
            if (!can) { onFail(); return }
            val executor = mainExecutor
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { onSuccess() }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) { onFail() }
                override fun onAuthenticationFailed() { /* system prompt retries */ }
            }
            val prompt = BiometricPrompt.Builder(this)
                .setTitle("Unlock private folder")
                .setSubtitle("Use biometrics")
                .setNegativeButton("Cancel", executor) { _, _ -> onFail() }
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .build()
            prompt.authenticate(CancellationSignal(), executor, callback)
        } catch (t: Throwable) {
            CrashLogger.log(this, "biometric_unlock_failed", t)
            onFail()
        }
    }

    private fun authenticateForPrivate(state: GalleryState, onUnlocked: () -> Unit) {
        when (state.privateLockMode) {
            "pin" -> {
                // handled by UI dialog; store pending action
                pendingPrivateUnlockAction = onUnlocked
                privatePinPromptVisible = true
            }
            "device" -> {
                val km = getSystemService(KeyguardManager::class.java)
                if (km == null || !km.isDeviceSecure) {
                    onUnlocked()
                    return
                }
                val intent = km.createConfirmDeviceCredentialIntent("Private folder", "Unlock to view private items")
                if (intent == null) {
                    onUnlocked()
                    return
                }
                pendingPrivateUnlockAction = onUnlocked
                try {
                    privateUnlockLauncher.launch(intent)
                } catch (_: Throwable) {
                    pendingPrivateUnlockAction = null
                    onUnlocked()
                }
            }
            else -> onUnlocked()
        }
    }

    override fun onDestroy() {
        observers.distinct().forEach { contentResolver.unregisterContentObserver(it) }
        appScope.cancel()
        super.onDestroy()
    }
}

@Composable
private fun AppLockScreen(onUnlock: () -> Unit) {
    val pal = LocalPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.bg),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Aperture is locked",
                color = pal.text,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.title2
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Use your device screen lock to continue",
                color = pal.muted,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline
            )
            Spacer(Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .clickable(onClick = onUnlock)
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Unlock",
                    color = pal.text,
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
                        io.github.neoruaa.glasmio.core.IosTextStyle.Subheadline,
                        io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
                    ]
                )
            }
        }
    }
}

@Composable
private fun ApertureApp(
    state: GalleryState,
    imageLoader: ImageLoader,
    permissionTick: Int,
    onPermissionTick: () -> Unit,
    appUnlocked: Boolean,
    onRequestUnlock: () -> Unit,
    onAuthenticatePrivate: (() -> Unit) -> Unit
) {
    val context = LocalContext.current
    val animations = remember(permissionTick) { systemAnimationsEnabled(context) }
    var crashText by remember { mutableStateOf(ApertureApplication.readAndDeleteCrash(context)) }
    val crash = crashText
    if (crash != null) {
        // The crash screen draws AppIcon/SfIcon, which needs Glasmio's theme
        // locals; without them a crash would crash the report screen too.
        ApertureTheme(DarkPalette) {
            CrashReportScreen(text = crash, onDismiss = { crashText = null })
        }
        return
    }
    CompositionLocalProvider(
        LocalPalette provides DarkPalette,
        LocalAnimationsEnabled provides animations
    ) {
        ApertureTheme(DarkPalette) {
            AppContent(
                state = state,
                imageLoader = imageLoader,
                permissionTick = permissionTick,
                onPermissionTick = onPermissionTick,
                animations = animations,
                appUnlocked = appUnlocked,
                onRequestUnlock = onRequestUnlock,
                onAuthenticatePrivate = onAuthenticatePrivate
            )
        }
    }
}

private sealed interface OverlayPage {
    data object None : OverlayPage
    data object Settings : OverlayPage
    data object MoreAlbums : OverlayPage
    data object Cleanup : OverlayPage
    data object Trash : OverlayPage
}

private data class AlbumPageState(
    val key: String,
    val origin: ComposeRect?,
    val coverId: Long? = null
)

private enum class PhotosMenu { LAYOUT, FILTER }

@Composable
private fun AppContent(
    state: GalleryState,
    imageLoader: ImageLoader,
    permissionTick: Int,
    onPermissionTick: () -> Unit,
    animations: Boolean,
    appUnlocked: Boolean,
    onRequestUnlock: () -> Unit,
    onAuthenticatePrivate: (() -> Unit) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    val navBottom = navBottomPadding()
    val hasPermission = remember(permissionTick) { hasMediaPermission(context) }
    val hasAllFiles = remember(permissionTick) { hasAllFilesAccess() }
    val needsAllFilesSetup = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    if (state.appLockEnabled && !appUnlocked) {
        AppLockScreen(onUnlock = onRequestUnlock)
        return
    }

    LaunchedEffect(state.autoUpdateCheckEnabled) {
        if (!state.autoUpdateCheckEnabled) return@LaunchedEffect
        val dayMs = 24L * 60L * 60L * 1000L
        if (System.currentTimeMillis() - state.lastUpdateCheckAt < dayMs) return@LaunchedEffect
        val result = checkForUpdates(context)
        state.markUpdateChecked()
        if (result is UpdateCheckResult.UpdateAvailable) {
            Toast.makeText(context, "Aperture ${result.info.latestVersion} is available", Toast.LENGTH_LONG).show()
        }
    }
    val needsSetup = hasPermission && !hasAllFiles && needsAllFilesSetup
    var permissionsSkipped by rememberSaveable { mutableStateOf(false) }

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
    LaunchedEffect(hasPermission, permissionTick) {
        if (hasPermission) state.refresh()
    }

    fun openAllFilesSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    if (!hasPermission || (needsSetup && !permissionsSkipped)) {
        PermissionScreen(
            hasMedia = hasPermission,
            hasAllFiles = hasAllFiles,
            showAllFiles = needsAllFilesSetup,
            onAllowMedia = { runCatching { permissionLauncher.launch(requiredMediaPermissions()) } },
            onOpenAllFiles = { openAllFilesSettings() },
            onContinue = { permissionsSkipped = true }
        )
        return
    }

    var tab by remember { mutableStateOf(MainTab.PHOTOS) }
    var overlay by remember { mutableStateOf<OverlayPage>(OverlayPage.None) }
    var albumPage by remember { mutableStateOf<AlbumPageState?>(null) }
    var pickerAlbum by remember { mutableStateOf<String?>(null) }
    var customizeOpen by remember { mutableStateOf(false) }
    var newAlbumOpen by remember { mutableStateOf(false) }
    var moveDialogOpen by remember { mutableStateOf(false) }
    var pendingDeleteConfirm by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var photosMenu by remember { mutableStateOf<PhotosMenu?>(null) }
    var leftNavBounds by remember { mutableStateOf(ComposeRect.Zero) }
    var rightNavBounds by remember { mutableStateOf(ComposeRect.Zero) }
    var moveDialogAnchor by remember { mutableStateOf<ComposeRect?>(null) }
    var viewerIds by remember { mutableStateOf<List<Long>?>(null) }
    var viewerTrashItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    var viewerStartId by remember { mutableStateOf(-1L) }
    var viewerOrigin by remember { mutableStateOf<ComposeRect?>(null) }
    var viewerScrollId by remember { mutableStateOf<Long?>(null) }
    var viewerScrollNonce by remember { mutableIntStateOf(0) }
    val tileBounds = remember { HashMap<Long, ComposeRect>() }
    var deletingPhotos by remember { mutableStateOf<List<DeletingPhoto>>(emptyList()) }
    var deletingPhotosToken by remember { mutableStateOf(0) }
    // Viewer transition state lives here, in the host, so pager pages never reset it.
    val viewerTransition = remember { ViewerTransitionState() }
    var hiddenThumbId by remember { mutableStateOf<Long?>(null) }
    // Only the open item id survives rotation / process death; gesture values are never saved.
    var savedViewerId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingDeleteOrigin by remember { mutableStateOf<Offset?>(null) }
    ScreenTracker.current = when {
        viewerIds != null || viewerTransition.phase != ViewerPhase.Closed -> "Viewer"
        overlay == OverlayPage.Settings -> "Settings"
        overlay == OverlayPage.MoreAlbums -> "More albums"
        overlay == OverlayPage.Cleanup -> "Cleanup suggestions"
        overlay == OverlayPage.Trash -> "Recently deleted"
        pickerAlbum != null -> "Album picker"
        albumPage != null -> "Album page"
        else -> "Tab: ${tab.name}"
    }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    // ---- write / trash plumbing ----

    var pendingWrite by remember { mutableStateOf<(() -> Boolean)?>(null) }
    var pendingWriteMessage by remember { mutableStateOf("Saved") }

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
                toast(if (ok) pendingWriteMessage else "Could not change this item")
            }
        }
    }

    val trashLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        state.clearSelection()
        scope.launch {
            if (result.resultCode == Activity.RESULT_OK) delay(120)
            state.refresh()
        }
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            scope.launch {
                delay(120)
                state.refresh()
            }
        }
    }

    /**
     * Directly flags items as trashed, relying on All files access. MediaProvider derives
     * DATE_EXPIRES from IS_TRASHED itself, so writing that column is unnecessary. Returns the
     * items that need the system request dialog (not owned / access revoked).
     */
    fun directTrash(targets: List<MediaItem>): List<MediaItem> =
        targets.filter { item ->
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_TRASHED, 1)
                }
                context.contentResolver.update(item.mediaStoreRequestUri(), values, null, null) > 0
            }.getOrDefault(false).not()
        }

    fun systemTrash(targets: List<MediaItem>) {
        if (targets.isEmpty()) return
        // Request APIs reject the generic "file" collection URI used for gallery rows.
        val uris = targets.map { it.mediaStoreRequestUri() }
        val sender = runCatching {
            MediaStore.createTrashRequest(context.contentResolver, uris, true).intentSender
        }.getOrNull()
        if (sender != null) {
            runCatching {
                trashLauncher.launch(IntentSenderRequest.Builder(sender).build())
            }.onFailure {
                state.clearSelection()
                state.refresh()
                toast("Could not delete these items")
            }
        } else {
            state.clearSelection()
            state.refresh()
            toast("Could not delete these items")
        }
    }

    fun trash(targets: List<MediaItem>) {
        if (targets.isEmpty()) return
        // All files access is enough to trash through MediaStore without the system dialog.
        if (hasAllFilesAccess()) {
            scope.launch {
                val failed = withContext(Dispatchers.IO) { directTrash(targets) }
                if (failed.isEmpty()) {
                    state.clearSelection()
                    delay(120)
                    state.refresh()
                } else {
                    systemTrash(failed)
                }
            }
            return
        }
        systemTrash(targets)
    }

    fun deleteFromGrid(targets: List<MediaItem>) {
        if (targets.isEmpty()) return
        val vaultTargets = targets.filter { it.vaultEntry != null }
        if (vaultTargets.isNotEmpty()) {
            val ids = vaultTargets.map { it.id }.toSet()
            state.removeItemsLocally(ids)
            state.clearSelection()
            scope.launch {
                withContext(Dispatchers.IO) { deleteFromPrivateVault(context, vaultTargets) }
                state.refresh()
            }
            return
        }
        val gridVisible = overlay == OverlayPage.None &&
            pickerAlbum == null &&
            viewerIds == null &&
            (tab == MainTab.PHOTOS || albumPage != null)
        if (!gridVisible) {
            trash(targets)
            return
        }
        val ids = targets.map { it.id }.toSet()
        val ghosts = targets.mapNotNull { item ->
            val bounds = tileBounds[item.id] ?: return@mapNotNull null
            if (bounds.width <= 0f || bounds.height <= 0f) null
            else DeletingPhoto(item, bounds)
        }
        state.removeItemsLocally(ids)
        state.clearSelection()
        if (animations && ghosts.isNotEmpty()) {
            deletingPhotos = ghosts
            val token = ++deletingPhotosToken
            scope.launch {
                delay(320)
                if (deletingPhotosToken == token) deletingPhotos = emptyList()
            }
        }
        trash(targets)
    }

    fun performWrite(item: MediaItem, values: ContentValues, successMessage: String) {
        val uri = item.mediaStoreRequestUri()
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
            val sender = runCatching {
                MediaStore.createWriteRequest(context.contentResolver, listOf(uri)).intentSender
            }.getOrNull()
            if (sender != null) {
                pendingWrite = {
                    runCatching {
                        context.contentResolver.update(uri, values, null, null) > 0
                    }.getOrDefault(false)
                }
                pendingWriteMessage = successMessage
                runCatching {
                    writeLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }.onFailure { toast("Could not change this item") }
            } else {
                toast("Could not change this item")
            }
        }
    }

    fun moveToAlbum(
        targets: List<MediaItem>,
        rawAlbum: String,
        forcePictures: Boolean = false,
        onDone: (() -> Unit)? = null
    ) {
        val album = cleanAlbumName(rawAlbum)
        if (album.isEmpty()) {
            toast("Enter an album name")
            return
        }
        if (targets.isEmpty()) return
        fun valuesFor(item: MediaItem): ContentValues {
            val dirBase = if (item.isVideo && !forcePictures) Environment.DIRECTORY_MOVIES
            else Environment.DIRECTORY_PICTURES
            val directory = dirBase + "/" + album + "/"
            return ContentValues().apply {
                put(MediaStore.MediaColumns.RELATIVE_PATH, directory)
            }
        }
        scope.launch {
            val failed = withContext(Dispatchers.IO) {
                targets.filter { item ->
                    runCatching {
                        context.contentResolver.update(
                            item.mediaStoreRequestUri(), valuesFor(item), null, null
                        ) > 0
                    }.getOrDefault(false).not()
                }
            }
            if (failed.isEmpty()) {
                state.removeEmptyAlbum(album)
                state.clearSelection()
                state.refresh()
                toast("Moved to $album")
                onDone?.invoke()
                return@launch
            }
            val sender = runCatching {
                MediaStore.createWriteRequest(
                    context.contentResolver, failed.map { it.mediaStoreRequestUri() }
                ).intentSender
            }.getOrNull()
            if (sender != null) {
                pendingWrite = {
                    failed.all { item ->
                        runCatching {
                            context.contentResolver.update(
                                item.mediaStoreRequestUri(), valuesFor(item), null, null
                            ) > 0
                        }.getOrDefault(false)
                    }
                }
                runCatching {
                    writeLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }.onFailure { toast("Could not move these items") }
            } else {
                toast("Could not move these items")
            }
        }
    }

    fun copyToAlbum(item: MediaItem, rawAlbum: String) {
        val album = cleanAlbumName(rawAlbum)
        if (album.isEmpty()) {
            toast("Enter an album name")
            return
        }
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

    fun permanentDelete(targets: List<MediaItem>) {
        if (targets.isEmpty()) return
        scope.launch {
            val failed = withContext(Dispatchers.IO) {
                targets.filter { item ->
                    runCatching {
                        context.contentResolver.delete(item.mediaStoreRequestUri(), null, null) > 0
                    }.getOrDefault(false).not()
                }
            }
            val deleted = targets.size - failed.size
            if (failed.isEmpty()) {
                delay(120)
                state.refresh()
                toast(if (targets.size == 1) "Deleted" else "Deleted ${targets.size} items")
                return@launch
            }
            if (deleted > 0) {
                delay(120)
                state.refresh()
            }
            // The request dialog only accepts media-collection URIs.
            val sender = runCatching {
                MediaStore.createDeleteRequest(
                    context.contentResolver, failed.map { it.mediaStoreRequestUri() }
                ).intentSender
            }.getOrNull()
            if (sender != null) {
                runCatching {
                    deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }.onFailure { toast("Could not delete these items") }
            } else {
                toast("Could not delete these items")
            }
        }
    }

    fun permanentDelete(item: MediaItem) = permanentDelete(listOf(item))

    fun restoreItems(targets: List<MediaItem>) {
        if (targets.isEmpty()) return
        fun restoreValues() = ContentValues().apply {
            put(MediaStore.MediaColumns.IS_TRASHED, 0)
        }
        scope.launch {
            val failed = withContext(Dispatchers.IO) {
                targets.filter { item ->
                    runCatching {
                        context.contentResolver.update(
                            item.mediaStoreRequestUri(),
                            restoreValues(),
                            null,
                            null
                        ) > 0
                    }.getOrDefault(false).not()
                }
            }
            if (failed.isEmpty()) {
                state.refresh()
                toast(if (targets.size == 1) "Restored" else "Restored ${targets.size} items")
                return@launch
            }
            if (failed.size < targets.size) state.refresh()
            val sender = runCatching {
                MediaStore.createWriteRequest(
                    context.contentResolver, failed.map { it.mediaStoreRequestUri() }
                ).intentSender
            }.getOrNull()
            if (sender != null) {
                pendingWrite = {
                    failed.all { item ->
                        runCatching {
                            context.contentResolver.update(
                                item.mediaStoreRequestUri(),
                                restoreValues(),
                                null,
                                null
                            ) > 0
                        }.getOrDefault(false)
                    }
                }
                pendingWriteMessage = "Restored"
                runCatching {
                    writeLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }.onFailure { toast("Could not restore these items") }
            } else {
                toast("Could not restore these items")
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

    fun captureFrame(item: MediaItem, positionMs: Long) {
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

    fun convertPdf(item: MediaItem) {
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

    fun setWallpaper(item: MediaItem, flags: Int) {
        if (item.isVideo) {
            val intent = Intent(Intent.ACTION_ATTACH_DATA)
                .setDataAndType(item.uri, "video/*")
                .putExtra("mimeType", "video/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val resolved = runCatching { intent.resolveActivity(context.packageManager) }.getOrNull()
            if (resolved == null) {
                toast("This device doesn't support video wallpapers")
            } else {
                runCatching { context.startActivity(Intent.createChooser(intent, "Set as wallpaper")) }
                    .onFailure { toast("This device doesn't support video wallpapers") }
            }
            return
        }
        val applyFlags = if (flags == 0) WallpaperManager.FLAG_SYSTEM else flags
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val manager = WallpaperManager.getInstance(context)
                    context.contentResolver.openInputStream(item.uri)?.use { input ->
                        manager.setStream(input, null, true, applyFlags) != 0
                    } ?: false
                }.getOrDefault(false)
            }
            toast(if (ok) "Wallpaper set" else "Could not set wallpaper")
        }
    }

    fun convertCompatible(item: MediaItem) {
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

    fun openLens(item: MediaItem) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/*")
            .putExtra(Intent.EXTRA_STREAM, item.uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .setPackage(GOOGLE_APP_PACKAGE)
            .apply { clipData = ClipData.newRawUri("", item.uri) }
        runCatching { context.startActivity(send) }.onFailure {
            toast("Google Lens is not available")
        }
    }

    // Preload every album cover bitmap (and warm the shared Coil memory cache) ahead of the
    // Albums tab, so covers are drawn synchronously and never pop in one by one.
    var albumCoverBitmaps by remember { mutableStateOf<Map<Long, ImageBitmap>>(emptyMap()) }
    var albumCoverSettled by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var pendingAlbums by remember { mutableStateOf(false) }
    val albumCoverItems = remember(
        state.items, state.hiddenIds, state.showPrivateAlbum, state.emptyAlbums
    ) {
        albumCoverMediaItems(
            state.items, state.hiddenIds, state.showPrivateAlbum, state.emptyAlbums
        )
    }
    LaunchedEffect(albumCoverItems) {
        val wanted = albumCoverItems.map { it.id }.toSet()
        val missing = albumCoverItems.filter { it.id !in albumCoverBitmaps }
        if (missing.isEmpty()) {
            if (albumCoverBitmaps.keys.any { it !in wanted }) {
                albumCoverBitmaps = albumCoverBitmaps.filterKeys { it in wanted }
            }
            if (albumCoverSettled.any { it !in wanted }) {
                albumCoverSettled = albumCoverSettled.filterTo(HashSet()) { it in wanted }
            }
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            coroutineScope {
                missing.map { item ->
                    async {
                        val request = ImageRequest.Builder(context)
                            .data(if (item.uri.scheme == "file") java.io.File(item.uri.path ?: "") else item.uri)
                            .size(ALBUM_COVER_PX)
                            .memoryCacheKey(mediaMemoryKey(item))
                            .build()
                        val bitmap = runCatching {
                            imageLoader.execute(request).image?.toBitmap()
                        }.getOrNull()
                        bitmap?.let { item.id to it.asImageBitmap() }
                    }
                }.awaitAll().filterNotNull()
            }
        }
        albumCoverBitmaps = (albumCoverBitmaps + loaded).filterKeys { it in wanted }
        albumCoverSettled = (albumCoverSettled + missing.map { it.id })
            .filterTo(HashSet()) { it in wanted }
    }
    val albumCoversReady = albumCoverItems.all { it.id in albumCoverSettled }

    fun applyTab(next: MainTab) {
        pendingAlbums = false
        state.clearSelection()
        state.closeSearch()
        photosMenu = null
        overlay = OverlayPage.None
        albumPage = null
        pickerAlbum = null
        tab = next
    }

    LaunchedEffect(pendingAlbums, albumCoversReady) {
        if (pendingAlbums && albumCoversReady && tab != MainTab.ALBUMS) {
            applyTab(MainTab.ALBUMS)
        }
    }

    fun selectTab(next: MainTab) {
        if (next != MainTab.ALBUMS) pendingAlbums = false
        if (next == tab) return
        if (next == MainTab.ALBUMS && !albumCoversReady) {
            pendingAlbums = true
            return
        }
        applyTab(next)
    }

    fun openSettings() {
        pendingAlbums = false
        state.clearSelection()
        state.closeSearch()
        photosMenu = null
        // Keep the current root tab so closing Settings slides back to the page it was opened from.
        albumPage = null
        overlay = OverlayPage.Settings
    }

    val hiddenIds = state.hiddenIds
    val showPrivate = state.showPrivateAlbum
    val rootItems = remember(state.items, hiddenIds, showPrivate) {
        state.items.filter { it.id !in hiddenIds }
    }
    val albumNamesForChooser = remember(state.items, hiddenIds, showPrivate, state.emptyAlbums) {
        (customAlbumNames(state.items, hiddenIds, showPrivate) + state.emptyAlbums)
            .distinct()
            .sortedBy { it.lowercase(Locale.ROOT) }
    }
    val viewerItems = remember(viewerIds, state.items, viewerTrashItems, state.vaultItems) {
        val ids = viewerIds ?: return@remember emptyList()
        val byId = (viewerTrashItems ?: (state.items + state.vaultItems)).associateBy { it.id }
        ids.mapNotNull { byId[it] }
    }
    val selectedItems = remember(state.items, state.vaultItems, state.selectedIds) {
        val ids = state.selectedIds
        (state.items + state.vaultItems).filter { it.id in ids }
    }

    fun openViewer(list: List<MediaItem>, index: Int, origin: ComposeRect?) {
        val item = list.getOrNull(index) ?: return
        viewerIds = list.map { it.id }
        viewerStartId = item.id
        viewerOrigin = origin
        savedViewerId = item.id
        viewerTransition.open(scope, animations, item.id, origin, viewerTransition.screenHeight)
    }

    fun openTrashViewer(list: List<MediaItem>, index: Int, origin: ComposeRect?) {
        if (list.getOrNull(index) == null) return
        viewerTrashItems = list
        openViewer(list, index, origin)
    }

    // After rotation / process death: restore only the open item id at phase Open, identity values.
    LaunchedEffect(savedViewerId, state.items) {
        val id = savedViewerId ?: return@LaunchedEffect
        if (viewerIds != null || viewerTransition.phase != ViewerPhase.Closed) return@LaunchedEffect
        val item = state.items.firstOrNull { it.id == id }
        if (item != null) {
            viewerIds = listOf(id)
            viewerStartId = id
            viewerOrigin = null
            viewerTransition.open(scope, animations = false, id = id, origin = null, heightPx = 0f)
        } else if (state.loadedOnce) {
            savedViewerId = null
        }
    }

    val overlayBlocking = overlay != OverlayPage.None || albumPage != null || pickerAlbum != null
    val showBottomBar = !overlayBlocking && !state.selecting
    val showSelectionBar = !overlayBlocking && state.selecting

    val dialogOpen = customizeOpen || newAlbumOpen || moveDialogOpen || pendingDeleteConfirm.isNotEmpty()
    val topPageOpen = pickerAlbum != null || overlay != OverlayPage.None
    BackHandler(enabled = dialogOpen) {
        when {
            customizeOpen -> customizeOpen = false
            newAlbumOpen -> newAlbumOpen = false
            moveDialogOpen -> moveDialogOpen = false
            pendingDeleteConfirm.isNotEmpty() -> { pendingDeleteConfirm = emptyList(); pendingDeleteOrigin = null }
        }
    }

    // Simple back action for More albums, Cleanup, Recently deleted and the picker. Album pages
    // register their own back handler so closing always runs the shrink animation.
    BackHandler(enabled = topPageOpen && !dialogOpen && overlay != OverlayPage.Settings) {
        when {
            pickerAlbum != null -> {
                pickerAlbum = null
                state.clearSelection()
            }
            overlay != OverlayPage.None -> overlay = OverlayPage.None
        }
    }

    // Albums tab is rooted on Photos; album detail pages keep returning to Albums.
    BackHandler(
        enabled = tab == MainTab.ALBUMS &&
            overlay == OverlayPage.None &&
            albumPage == null &&
            pickerAlbum == null &&
            viewerIds == null &&
            !dialogOpen &&
            !state.selecting &&
            !state.searchOpen
    ) {
        applyTab(MainTab.PHOTOS)
    }

    // Skip the underlying glass blur only while the viewer completely covers the screen. During
    // the open/close transitions the pages are visible around the morphing clip, so their glass
    // must keep the exact same rendering instead of flipping to the flat fallback.
    val viewerActive = viewerIds != null || viewerTransition.phase != ViewerPhase.Closed
    val backgroundCovered by remember {
        derivedStateOf {
            viewerIds != null &&
                viewerTransition.phase == ViewerPhase.Open &&
                viewerTransition.dragProgress <= 0f &&
                viewerTransition.clipProgress.value >= 0.999f
        }
    }
    val supportsGlass = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    CompositionLocalProvider(LocalGlassEnabled provides (!backgroundCovered && supportsGlass)) {
    // Glasmio's own backdrop records the same content while the migration
    // replaces the old glass engine.
    val glasmioBackdrop = io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop()
    GlasmioBackdropProvider(glasmioBackdrop) {
    Box(modifier = Modifier.fillMaxSize().background(palette.bg)) {
        val backdrop = rememberLayerBackdrop {
            drawRect(Color.Black)
            drawContent()
        }
        // Tab content recorded separately for the bottom-bar action glass, so the
        // sort/filter/custom/new-album buttons never sample themselves.
        val barBackdrop = io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .glassBackdropSource(glasmioBackdrop)
                .trackBackdropPosition(glasmioBackdrop)
        ) {
            AnimatedContent(
                targetState = tab,
                modifier = Modifier
                    .glassBackdropSource(barBackdrop)
                    .trackBackdropPosition(barBackdrop),
                transitionSpec = {
                    val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                    if (animations) {
                        (slideInHorizontally(spring<IntOffset>(0.82f, 300f)) { it * dir } + fadeIn(tween(160))) togetherWith
                            (slideOutHorizontally(spring<IntOffset>(0.82f, 300f)) { -it * dir } + fadeOut(tween(120)))
                    } else {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    }
                },
                label = "tab-content"
            ) { currentTab ->
                when (currentTab) {
                    MainTab.PHOTOS -> PhotosScreen(
                        state = state,
                        imageLoader = imageLoader,
                        baseItems = rootItems,
                        title = "Photos",
                        viewerOpen = viewerIds != null,
                        tileBounds = tileBounds,
                        hiddenThumbId = hiddenThumbId,
                        scrollToId = viewerScrollId,
                        scrollNonce = viewerScrollNonce,
                        transition = viewerTransition,
                        onOpenViewer = { list, index, origin -> openViewer(list, index, origin) },
                        onOpenSettings = { openSettings() },
                        deletingPhotos = deletingPhotos
                    )

                    MainTab.ALBUMS -> AlbumsScreen(
                        state = state,
                        imageLoader = imageLoader,
                        coverBitmaps = albumCoverBitmaps,
                        onOpenAlbum = { album, origin ->
                            state.clearSelection()
                            state.closeSearch()
                            state.filter = MediaFilter.ALL
                            albumPage = AlbumPageState(album.key, origin, album.cover?.id)
                        },
                        onOpenMoreAlbums = { overlay = OverlayPage.MoreAlbums },
                        onOpenCleanup = { overlay = OverlayPage.Cleanup },
                        onOpenTrash = {
                            state.clearSelection()
                            overlay = OverlayPage.Trash
                        },
                        onOpenPrivate = {
                            onAuthenticatePrivate {
                                state.clearSelection()
                                state.closeSearch()
                                state.filter = MediaFilter.ALL
                                albumPage = AlbumPageState(ALBUM_PRIVATE, null)
                            }
                        },
                        onOpenQuickType = { type ->
                            state.clearSelection()
                            state.closeSearch()
                            state.filter = MediaFilter.ALL
                            albumPage = AlbumPageState(mediaTypeKey(type), null)
                        },
                        onOpenSettings = { openSettings() }
                    )

                    MainTab.CREATE -> CreateScreen(
                        onOpenSettings = { openSettings() }
                    )
                }
            }
        }

        // Bottom popups for the Photos tab. Kept composed while closing so they can shrink
        // back into their trigger buttons; each pops out of the button bounds it belongs to.
        // Photos bottom popups as iOS action sheets.
        if (showBottomBar && tab == MainTab.PHOTOS && photosMenu == PhotosMenu.LAYOUT) {
            GlasmioBottomSheet(onDismissRequest = { photosMenu = null }, fitContent = true,) {
                GlasmioActionSheetContent("View & select") {
                  SolidActionGroup {
                    Column(
                      Modifier
                        .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.6f).dp)
                        .verticalScroll(rememberScrollState())
                    ) {
                    GlasmioListRow(
                        title = "Select",
                        systemName = Icons.symbolFor[Icons.check],
                        showTopSeparator = false,
                        onClick = {
                            photosMenu = null
                            state.startSelecting()
                        }
                    )
                    GlasmioListRow(
                        title = "Immersive",
                        systemName = Icons.symbolFor[Icons.layout],
                        onClick = { state.updateImmersive(true) },
                        trailing = {
                            if (state.immersive) AppIcon(Icons.check, Modifier.size(16.dp))
                        }
                    )
                    GlasmioListRow(
                        title = "By date",
                        systemName = Icons.symbolFor[Icons.photos],
                        onClick = { state.updateImmersive(false) },
                        trailing = {
                            if (!state.immersive) AppIcon(Icons.check, Modifier.size(16.dp))
                        }
                    )
                    }
                    GlasmioListRow("Cancel", onClick = { photosMenu = null })
                    }
                  }
                }
        }
        if (showBottomBar && tab == MainTab.PHOTOS && photosMenu == PhotosMenu.FILTER) {
            GlasmioBottomSheet(onDismissRequest = { photosMenu = null }, fitContent = true) {
                GlasmioActionSheetContent("Filter") {
                    SolidActionGroup {
                        Column(
                            Modifier
                                .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.6f).dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            MediaFilter.entries.forEachIndexed { index, filter ->
                                GlasmioListRow(
                                    title = filter.label,
                                    leading = {
                                        AppIcon(
                                            id = filterIcon(filter),
                                            modifier = Modifier.size(20.dp),
                                            tint = Color.White
                                        )
                                    },
                                    showTopSeparator = index != 0,
                                    onClick = {
                                        state.filter = filter
                                        state.clearSelection()
                                        photosMenu = null
                                    },
                                    trailing = {
                                        if (state.filter == filter) {
                                            AppIcon(Icons.check, Modifier.size(16.dp))
                                        }
                                    }
                                )
                            }
                        }
                        GlasmioListRow("Cancel", onClick = { photosMenu = null })
                    }
                }
            }
        }

        // Bottom nav bar: slides down when selection mode starts.
        AnimatedVisibility(
            visible = showBottomBar,
            enter = if (animations) slideInVertically(spring<IntOffset>(0.82f, 300f)) { it } + fadeIn(tween(120)) else fadeIn(snap()),
            exit = if (animations) slideOutVertically(spring<IntOffset>(0.82f, 300f)) { it } + fadeOut(tween(120)) else fadeOut(snap()),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            AppBottomBar(
                backdrop = barBackdrop,
                selected = tab,
                onSelect = { selectTab(it) },
                onLeftBounds = { leftNavBounds = it },
                onRightBounds = { rightNavBounds = it },
                left = when (tab) {
                    MainTab.PHOTOS -> NavSideButton(Icons.layout, "Layout and sort") {
                        photosMenu = if (photosMenu == PhotosMenu.LAYOUT) null else PhotosMenu.LAYOUT
                    }
                    MainTab.ALBUMS -> NavSideButton(Icons.sliders, "Customize") {
                        customizeOpen = true
                    }
                    MainTab.CREATE -> null
                },
                right = when (tab) {
                    MainTab.PHOTOS -> NavSideButton(Icons.filter, "Filter") {
                        photosMenu = if (photosMenu == PhotosMenu.FILTER) null else PhotosMenu.FILTER
                    }
                    MainTab.ALBUMS -> NavSideButton(Icons.plus, "New album") {
                        newAlbumOpen = true
                    }
                    MainTab.CREATE -> null
                }
            )
        }

        // Selection bar: slides up while the nav bar slides down. Icons only.
        AnimatedVisibility(
            visible = showSelectionBar,
            enter = if (animations) slideInVertically(spring<IntOffset>(0.82f, 300f)) { it } + fadeIn(tween(120)) else fadeIn(snap()),
            exit = if (animations) slideOutVertically(spring<IntOffset>(0.82f, 300f)) { it } + fadeOut(tween(120)) else fadeOut(snap()),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val inPrivateAlbum = albumPage?.key == ALBUM_PRIVATE
            if (inPrivateAlbum) {
                PrivateSelectionBar(
                    enabled = selectedItems.isNotEmpty(),
                    onRestore = {
                        val toRestore = selectedItems.filter { it.vaultEntry != null }
                        scope.launch {
                            withContext(Dispatchers.IO) { restoreFromPrivateVault(context, toRestore) }
                            state.clearSelection()
                            state.refresh()
                        }
                    },
                    onDelete = { rect ->
                        pendingDeleteOrigin = rect.center
                        pendingDeleteConfirm = selectedItems
                    }
                )
            } else {
                SelectionBar(
                    enabled = selectedItems.isNotEmpty(),
                    onShare = { shareItems(selectedItems) },
                    onDelete = { rect ->
                        pendingDeleteOrigin = rect.center
                        pendingDeleteConfirm = selectedItems
                    },
                    onMove = { rect ->
                        moveDialogAnchor = rect
                        moveDialogOpen = true
                    },
                    onPrivate = {
                        val toMove = selectedItems.filter { it.vaultEntry == null }
                        if (toMove.isNotEmpty()) {
                            scope.launch {
                                withContext(Dispatchers.IO) { moveToPrivateVault(context, toMove) }
                                state.clearSelection()
                                state.refresh()
                                toast("Moved to Private")
                            }
                        }
                    }
                )
            }
        }

        // Overlay pages slide in from the right and slide back off on back.
        AnimatedContent(
            targetState = overlay,
            transitionSpec = {
                if (animations) {
                    if (targetState != OverlayPage.None) {
                        (slideInHorizontally(tween(260)) { it } + fadeIn(tween(140))) togetherWith
                            fadeOut(tween(100))
                    } else {
                        fadeIn(tween(100)) togetherWith
                            (slideOutHorizontally(tween(220)) { it } + fadeOut(tween(140)))
                    }
                } else {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                }
            },
            label = "overlay-page",
            modifier = Modifier.fillMaxSize()
        ) { page ->
            when (page) {
                OverlayPage.Settings -> SettingsScreen(
                    state = state,
                    onBack = {
                        overlay = OverlayPage.None
                        albumPage = null
                    },
                    onOpenGooglePhotos = {
                        val launch = context.packageManager.getLaunchIntentForPackage(PHOTOS_PACKAGE)
                            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        val opened = if (launch != null) {
                            runCatching { context.startActivity(launch) }.isSuccess
                        } else {
                            // Google Photos is not installed: open its Play Store page instead.
                            val market = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("market://details?id=$PHOTOS_PACKAGE")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            val web = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://play.google.com/store/apps/details?id=$PHOTOS_PACKAGE")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(market) }.isSuccess ||
                                runCatching { context.startActivity(web) }.isSuccess
                        }
                        if (!opened) toast("Could not open Google Photos")
                    },
                    onOpenPermissions = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    },
                    onOpenUrl = { url ->
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        runCatching { context.startActivity(intent) }
                            .onFailure { toast("No browser found") }
                    }
                )

                OverlayPage.MoreAlbums -> MoreAlbumsScreen(
                    state = state,
                    imageLoader = imageLoader,
                    coverBitmaps = albumCoverBitmaps,
                    onBack = { overlay = OverlayPage.None },
                    onOpenAlbum = { album, origin ->
                        state.clearSelection()
                        state.closeSearch()
                        state.filter = MediaFilter.ALL
                        overlay = OverlayPage.None
                        albumPage = AlbumPageState(album.key, origin, album.cover?.id)
                    }
                )

                OverlayPage.Cleanup -> CleanupScreen(
                    state = state,
                    imageLoader = imageLoader,
                    onBack = { overlay = OverlayPage.None },
                    onDelete = { items, origin ->
                        pendingDeleteOrigin = origin
                        pendingDeleteConfirm = items
                    }
                )

                OverlayPage.Trash -> TrashScreen(
                    state = state,
                    imageLoader = imageLoader,
                    tileBounds = tileBounds,
                    onBack = {
                        state.clearSelection()
                        overlay = OverlayPage.None
                    },
                    onRestore = { items -> restoreItems(items) },
                    onDeletePermanently = { items -> permanentDelete(items) },
                    onOpenViewer = { list, index, origin -> openTrashViewer(list, index, origin) }
                )

                // Keep a full-size target while the closing overlay slides back out.
                OverlayPage.None -> Box(modifier = Modifier.fillMaxSize())
            }
        }

        // Album page (shared element expand/shrink).
        val page = albumPage
        if (page != null) {
            AlbumPageHost(
                    state = state,
                    imageLoader = imageLoader,
                    page = page,
                    coverBitmaps = albumCoverBitmaps,
                    tileBounds = tileBounds,
                    viewerOpen = viewerIds != null,
                    hiddenThumbId = hiddenThumbId,
                    scrollToId = viewerScrollId,
                    scrollNonce = viewerScrollNonce,
                    deletingPhotos = deletingPhotos,
                    transition = viewerTransition,
                    onClose = {
                        albumPage = null
                        tab = MainTab.ALBUMS
                    },
                    onAddItems = { name ->
                        state.selectedIds = emptySet()
                        pickerAlbum = name
                    },
                    onOpenViewer = { list, index, origin -> openViewer(list, index, origin) },
                    onOpenSettings = { openSettings() }
                )
        }

        // Picker mode: pick photos to add to an empty album. Slides in from the right and
        // slides back off when cancelled or confirmed.
        AnimatedContent(
            targetState = pickerAlbum,
            transitionSpec = {
                if (animations) {
                    if (targetState != null) {
                        (slideInHorizontally(tween(260)) { it } + fadeIn(tween(140))) togetherWith
                            fadeOut(tween(100))
                    } else {
                        fadeIn(tween(100)) togetherWith
                            (slideOutHorizontally(tween(220)) { it } + fadeOut(tween(140)))
                    }
                } else {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                }
            },
            label = "picker-page",
            modifier = Modifier.fillMaxSize()
        ) { picking ->
            if (picking != null) {
                PhotosScreen(
                    state = state,
                    imageLoader = imageLoader,
                    baseItems = state.items.filter { it.id !in hiddenIds },
                    title = picking,
                    viewerOpen = false,
                    tileBounds = tileBounds,
                    pickerMode = true,
                    pickerCount = state.selectedIds.size,
                    onBack = {
                        pickerAlbum = null
                        state.selectedIds = emptySet()
                    },
                    onConfirmPick = {
                        val chosen = state.items.filter { it.id in state.selectedIds }
                        pickerAlbum = null
                        albumPage = AlbumPageState(BUCKET_PREFIX + picking, null)
                        moveToAlbum(chosen, picking, forcePictures = true)
                    },
                    onOpenViewer = { _, _, _ -> },
                    onOpenSettings = {}
                )
            }
        }

        // Viewer sits on top of everything. Phase decides visibility so the exit animation can finish.
        // Do not rebuild the grid / viewer list from MediaStore changes while the viewer is on screen.
        LaunchedEffect(viewerActive) { state.setRefreshPaused(viewerActive) }
        if (viewerActive) {
            ViewerScreen(
                items = viewerItems,
                startId = viewerStartId,
                origin = viewerOrigin,
                originFor = { id -> tileBounds[id] },
                transition = viewerTransition,
                state = state,
                imageLoader = imageLoader,
                albumNames = albumNamesForChooser,
                onBeforeClose = { id ->
                    viewerScrollId = id
                    viewerScrollNonce++
                },
                onThumbHidden = { id -> hiddenThumbId = id },
                onClose = {
                    viewerIds = null
                    viewerOrigin = null
                    savedViewerId = null
                    hiddenThumbId = null
                    viewerTrashItems = null
                },
                onMoveToAlbum = { item, rawAlbum ->
                    moveToAlbum(listOf(item), rawAlbum)
                },
                onCopyToAlbum = { item, rawAlbum -> copyToAlbum(item, rawAlbum) },
                onRename = { item, rawName ->
                    val newName = withPreservedExtension(rawName, item.name)
                    if (newName != item.name) {
                        performWrite(
                            item = item,
                            values = ContentValues().apply {
                                put(MediaStore.MediaColumns.DISPLAY_NAME, newName)
                            },
                            successMessage = "Renamed"
                        )
                    }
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
                onSetWallpaper = { item, flags -> setWallpaper(item, flags) },
                onConvertCompatible = { item -> convertCompatible(item) },
                onCaptureFrame = { item, positionMs -> captureFrame(item, positionMs) },
                onLens = { item -> openLens(item) },
                onShare = { shareItems(listOf(it)) },
                onTrash = { trash(it) },
                onRestore = if (viewerTrashItems != null) {
                    { item -> restoreItems(listOf(item)) }
                } else null,
                onDeletePermanently = if (viewerTrashItems != null) {
                    { item -> permanentDelete(item) }
                } else null,
                onMoveToPrivate = { item ->
                    scope.launch {
                        withContext(Dispatchers.IO) { moveToPrivateVault(context, listOf(item)) }
                        state.refresh()
                        toast("Moved to Private")
                    }
                },
                onRestoreFromPrivate = { item ->
                    scope.launch {
                        withContext(Dispatchers.IO) { restoreFromPrivateVault(context, listOf(item)) }
                        state.refresh()
                        toast("Removed from Private")
                    }
                },
                onOpenAlbum = { bucket ->
                    viewerIds = null
                    viewerOrigin = null
                    savedViewerId = null
                    hiddenThumbId = null
                    viewerTrashItems = null
                    albumPage = AlbumPageState(BUCKET_PREFIX + bucket, null)
                    tab = MainTab.ALBUMS
                    viewerTransition.phase = ViewerPhase.Closed
                    scope.launch { viewerTransition.mutex.withLock { viewerTransition.resetHidden() } }
                }
            )
        }

        // Dialogs and sheets on top
        if (customizeOpen) {
            AlbumsCustomSheet(state = state, onDismiss = { customizeOpen = false })
        }

        if (newAlbumOpen) {
            NewAlbumDialog(
                state = state,
                anchor = rightNavBounds,
                onDismiss = { newAlbumOpen = false },
                onCreated = { name ->
                    newAlbumOpen = false
                    albumPage = AlbumPageState(BUCKET_PREFIX + name, null)
                }
            )
        }

        if (moveDialogOpen) {
            AlbumChooserDialog(
                title = "Move to album",
                albums = albumNamesForChooser,
                confirmLabel = "Move",
                anchor = moveDialogAnchor,
                onChoose = { album -> moveToAlbum(selectedItems, album) },
                onDismiss = {
                    moveDialogOpen = false
                    moveDialogAnchor = null
                }
            )
        }

        if (pendingDeleteConfirm.isNotEmpty()) {
            val targets = pendingDeleteConfirm
            val isPrivateDelete = targets.any { it.vaultEntry != null }
            ConfirmDeleteDialog(
                title = when {
                    isPrivateDelete && targets.size == 1 -> "Delete this private item permanently?"
                    isPrivateDelete -> "Delete ${targets.size} private items permanently?"
                    targets.size == 1 -> "Delete this item?"
                    else -> "Delete ${targets.size} items?"
                },
                origin = pendingDeleteOrigin,
                onConfirm = {
                    pendingDeleteConfirm = emptyList()
                    pendingDeleteOrigin = null
                    deleteFromGrid(targets)
                },
                onDismiss = {
                    pendingDeleteConfirm = emptyList()
                    pendingDeleteOrigin = null
                }
            )
        }
    }
    }
    }
}

private fun filterIcon(filter: MediaFilter): Int = when (filter) {
    MediaFilter.ALL -> Icons.photos
    MediaFilter.PHOTO -> Icons.photos
    MediaFilter.VIDEOS -> Icons.video
    MediaFilter.MOTION -> Icons.motionPhoto
    MediaFilter.SCREENSHOTS -> Icons.screenRecord
    MediaFilter.FAVOURITES -> Icons.heart
    MediaFilter.EDITED -> Icons.edit
    MediaFilter.HIDE_CUSTOM_ALBUMS -> Icons.folder
}

@Composable
private fun PrivateSelectionBar(
    enabled: Boolean,
    onRestore: () -> Unit,
    onDelete: (ComposeRect) -> Unit
) {
    val shape = RoundedCornerShape(50)
    val fg = Color.White.copy(alpha = if (enabled) 1f else 0.35f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp)
            .padding(horizontal = 16.dp)
            .widthIn(max = 260.dp)
            .height(56.dp)
            .background(Color(0xE60C0C0E), shape)
            .clip(shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SelectionAction(Icons.restore, "Restore", enabled, fg, Modifier.weight(1f)) { onRestore() }
        Box(
            modifier = Modifier
                .size(width = 1.dp, height = 24.dp)
                .background(Color.White.copy(alpha = 0.08f))
        )
        SelectionAction(Icons.delete, "Delete permanently", enabled, fg, Modifier.weight(1f)) { rect -> onDelete(rect) }
    }
}

@Composable
private fun SelectionBar(
    enabled: Boolean,
    onShare: () -> Unit,
    onDelete: (ComposeRect) -> Unit,
    onMove: (ComposeRect) -> Unit,
    onPrivate: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    val fg = Color.White.copy(alpha = if (enabled) 1f else 0.35f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp)
            .padding(horizontal = 16.dp)
            .widthIn(max = 400.dp)
            .height(56.dp)
            .background(Color(0xE60C0C0E), shape)
            .clip(shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SelectionAction(Icons.share, "Share", enabled, fg, Modifier.weight(1f)) { onShare() }
        Box(Modifier.size(width = 1.dp, height = 24.dp).background(Color.White.copy(alpha = 0.08f)))
        SelectionAction(Icons.delete, "Delete", enabled, fg, Modifier.weight(1f)) { rect -> onDelete(rect) }
        Box(Modifier.size(width = 1.dp, height = 24.dp).background(Color.White.copy(alpha = 0.08f)))
        SelectionAction(Icons.folderArrow, "Move to album", enabled, fg, Modifier.weight(1f)) { rect -> onMove(rect) }
        Box(Modifier.size(width = 1.dp, height = 24.dp).background(Color.White.copy(alpha = 0.08f)))
        SelectionAction(Icons.lock, "Move to private", enabled, fg, Modifier.weight(1f)) { onPrivate() }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.SelectionAction(
    icon: Int,
    description: String,
    enabled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: (ComposeRect) -> Unit
) {
    var bounds by remember { mutableStateOf(ComposeRect.Zero) }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .pressTap(enabled = enabled, role = Role.Button) { onClick(bounds) },
        contentAlignment = Alignment.Center
    ) {
        AppIcon(
            id = icon,
            modifier = Modifier.size(21.dp),
            tint = tint,
            contentDescription = description
        )
    }
}

@Composable
private fun AlbumPageHost(
    state: GalleryState,
    imageLoader: ImageLoader,
    page: AlbumPageState,
    coverBitmaps: Map<Long, ImageBitmap>,
    tileBounds: HashMap<Long, ComposeRect>,
    viewerOpen: Boolean,
    hiddenThumbId: Long?,
    scrollToId: Long?,
    scrollNonce: Int,
    deletingPhotos: List<DeletingPhoto>,
    transition: ViewerTransitionState,
    onClose: () -> Unit,
    onAddItems: (String) -> Unit,
    onOpenViewer: (List<MediaItem>, Int, ComposeRect?) -> Unit,
    onOpenSettings: () -> Unit
) {
    val animations = LocalAnimationsEnabled.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val cornerRadiusPx = with(density) { 20.dp.toPx() }
    val origin = page.origin
    val coverBitmap = page.coverId?.let { coverBitmaps[it] }
    val animated = animations && origin != null && coverBitmap != null
    // Media-category / private album pages have no shared-element cover, so they slide in and
    // back out like the other sub-pages instead of appearing and vanishing abruptly.
    val slideAnimated = animations && origin == null
    val slide = remember(page.key) {
        Animatable(if (slideAnimated) 0f else 1f)
    }
    val progress = remember(page.key) {
        Animatable(if (animated) 0f else 1f)
    }
    // Plain holders keep open/close bookkeeping off composition state, so starting a transition
    // never triggers a recomposition.
    val closing = remember(page.key) { booleanArrayOf(false) }
    val clipPath = remember { Path() }

    LaunchedEffect(page.key) {
        if (animated && !closing[0]) {
            // Let the album grid compose, scroll and lay out first. The transition itself then
            // only updates draw state: no recomposition or layout during its frames.
            withFrameNanos { }
            withFrameNanos { }
            if (!closing[0]) {
                progress.animateTo(1f, appSpringSpec(true))
            }
        } else if (slideAnimated && !closing[0]) {
            withFrameNanos { }
            if (!closing[0]) {
                slide.animateTo(1f, tween(durationMillis = 260))
            }
        }
    }

    fun close() {
        if (closing[0]) return
        closing[0] = true
        scope.launch {
            when {
                animated -> {
                    if (progress.value > 1f) progress.snapTo(1f)
                    progress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = 300,
                            easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
                        )
                    )
                }
                slideAnimated -> slide.animateTo(0f, tween(durationMillis = 220))
                else -> progress.snapTo(0f)
            }
            onClose()
        }
    }

    BackHandler(enabled = true) { close() }

    val items = remember(state.items, state.hiddenIds, state.showPrivateAlbum, page.key) {
        resolveAlbumItems(state.items, page.key, state.hiddenIds, state.showPrivateAlbum, state.vaultItems)
    }
    val title = albumTitle(page.key)
    val isEmptyAlbum = page.key.startsWith(BUCKET_PREFIX) &&
        items.isEmpty() &&
        page.key.removePrefix(BUCKET_PREFIX) in state.emptyAlbums

    val slideModifier = if (slideAnimated) {
        Modifier.graphicsLayer {
            val p = slide.value.coerceIn(0f, 1f)
            translationX = (1f - p) * size.width
            alpha = p
        }
    } else {
        Modifier
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(slideModifier)
            .drawBehind {
                val p = progress.value.coerceIn(0f, 1f)
                if (p > 0f) drawRect(Color.Black.copy(alpha = p))
            }
            .drawWithContent {
                val o = origin
                val p = progress.value.coerceIn(0f, 1f)
                if (o != null && p < 0.999f) {
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val radius = cornerRadiusPx * (1f - p)
                    clipPath.reset()
                    clipPath.addRoundRect(
                        RoundRect(
                            left = o.left + (0f - o.left) * p,
                            top = o.top + (0f - o.top) * p,
                            right = o.right + (w - o.right) * p,
                            bottom = o.bottom + (h - o.bottom) * p,
                            cornerRadius = CornerRadius(radius, radius)
                        )
                    )
                    clipPath(clipPath) {
                        this@drawWithContent.drawContent()
                    }
                } else {
                    this@drawWithContent.drawContent()
                }
            }
    ) {
        if (isEmptyAlbum) {
            EmptyAlbumPage(
                title = title,
                onBack = { close() },
                onAdd = { onAddItems(title) }
            )
        } else {
            PhotosScreen(
                state = state,
                imageLoader = imageLoader,
                baseItems = items,
                title = title,
                viewerOpen = viewerOpen,
                tileBounds = tileBounds,
                hiddenThumbId = hiddenThumbId,
                backLabel = "Albums",
                onBack = { close() },
                scrollToId = scrollToId,
                scrollNonce = scrollNonce,
                quickTypePage = quickTypeForKey(page.key) != null,
                deletingPhotos = deletingPhotos,
                transition = transition,
                onOpenViewer = onOpenViewer,
                onOpenSettings = onOpenSettings
            )
        }
        if (origin != null && coverBitmap != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val p = progress.value.coerceIn(0f, 1f)
                        if (p < 0.999f) {
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val left = origin.left + (0f - origin.left) * p
                            val top = origin.top + (0f - origin.top) * p
                            val right = origin.right + (w - origin.right) * p
                            val bottom = origin.bottom + (h - origin.bottom) * p
                            val rectW = (right - left).coerceAtLeast(1f)
                            val rectH = (bottom - top).coerceAtLeast(1f)
                            val bw = coverBitmap.width.toFloat()
                            val bh = coverBitmap.height.toFloat()
                            if (bw > 0f && bh > 0f) {
                                val scale = max(rectW / bw, rectH / bh)
                                val dw = (bw * scale).roundToInt().coerceAtLeast(1)
                                val dh = (bh * scale).roundToInt().coerceAtLeast(1)
                                val dx = ((left + right) / 2f - dw / 2f).roundToInt()
                                val dy = ((top + bottom) / 2f - dh / 2f).roundToInt()
                                val radius = cornerRadiusPx * (1f - p)
                                clipPath(clipPath) {
                                    clipPath.reset()
                                    clipPath.addRoundRect(
                                        RoundRect(
                                            left = left,
                                            top = top,
                                            right = right,
                                            bottom = bottom,
                                            cornerRadius = CornerRadius(radius, radius)
                                        )
                                    )
                                    drawImage(
                                        image = coverBitmap,
                                        dstOffset = IntOffset(dx, dy),
                                        dstSize = IntSize(dw, dh),
                                        alpha = (1f - p).coerceIn(0f, 1f)
                                    )
                                }
                            }
                        }
                    }
            )
        }
    }
}

@Composable
private fun EmptyAlbumPage(
    title: String,
    onBack: () -> Unit,
    onAdd: () -> Unit
) {
    val pal = LocalPalette.current
    val statusTop = statusTopPadding()
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val backdrop = rememberLayerBackdrop {
            drawRect(pal.bg)
            drawContent()
        }
        // Page content recorded for the Glasmio header glass; the header draws outside it.
        val pageBackdrop = io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .glassBackdropSource(pageBackdrop)
                .trackBackdropPosition(pageBackdrop),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AppIcon(
                    id = Icons.folder,
                    modifier = Modifier.size(44.dp),
                    tint = Color.White.copy(alpha = 0.35f)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Empty album",
                    color = Color.White,
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.title2
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Add photos to this album.",
                    color = MutedText,
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(pal.card)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape)
                        .pressTap(role = Role.Button, onClick = onAdd),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(
                        id = Icons.plus,
                        modifier = Modifier.size(24.dp),
                        tint = Color.White,
                        contentDescription = "Add photos"
                    )
                }
            }
        }
        PageHeader(
            backdrop = pageBackdrop,
            title = title,
            statusTop = statusTop,
            onBack = onBack
        )
    }
}

@Composable
private fun PermissionScreen(
    hasMedia: Boolean,
    hasAllFiles: Boolean,
    showAllFiles: Boolean,
    onAllowMedia: () -> Unit,
    onOpenAllFiles: () -> Unit,
    onContinue: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Aperture needs access",
                color = Color.White,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.title1,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (showAllFiles) {
                    "Grant these steps so delete, trash and albums work without system dialogs. Nothing is uploaded."
                } else {
                    "Allow access to your photos and videos so albums, edits and Recently deleted work. Nothing is uploaded."
                },
                color = MutedText,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            PermissionStep("1. Photos and videos", hasMedia, if (hasMedia) "Granted" else "Allow", onAllowMedia)
            if (showAllFiles) {
                Spacer(Modifier.height(10.dp))
                PermissionStep("2. All files access", hasAllFiles, if (hasAllFiles) "Granted" else "Open", onOpenAllFiles)
            }
            Spacer(Modifier.height(24.dp))
            if (hasMedia) {
                PillButton(text = "Continue", onClick = onContinue)
            }
        }
    }
}

@Composable
private fun PermissionStep(
    title: String,
    granted: Boolean,
    action: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DialogColor)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
                    io.github.neoruaa.glasmio.core.IosTextStyle.Subheadline,
                    io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
                ]
            )
            Text(
                text = if (granted) "Granted" else "Not granted",
                color = if (granted) Color(0xFF30D158) else MutedText,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.caption1
            )
        }
        if (!granted) {
            Text(
                text = action,
                color = Blue,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
                    io.github.neoruaa.glasmio.core.IosTextStyle.Subheadline,
                    io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
                ],
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .pressTap(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun CrashReportScreen(text: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scroll = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "Last crash report",
                color = Color.White,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.title2
            )
            Spacer(Modifier.height(10.dp))
            SelectionContainer(modifier = Modifier.weight(1f)) {
                Text(
                    text = text,
                    color = Color(0xFFE5E5E5),
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.caption2,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scroll)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(text = "Copy", onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Aperture crash", text))
                    Toast.makeText(context, "Crash report copied", Toast.LENGTH_SHORT).show()
                })
                PillButton(
                    text = "Close",
                    background = Color(0xFF3A3A3C),
                    textColor = Color.White,
                    onClick = onDismiss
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

private fun saveItemAsPdf(context: Context, item: MediaItem): Boolean {
    val resolver = context.contentResolver
    val bitmap = decodeSampledBitmap(resolver, item.uri, 4096) ?: return false
    val document = PdfDocument()
    return try {
        // Use image-sized page to preserve quality (no A4 downscale/compression).
        val maxDim = 4096
        val scale = minOf(1f, maxDim.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat())
        val pageW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val pageH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
        val page = document.startPage(pageInfo)
        page.canvas.drawBitmap(bitmap, null, RectF(0f, 0f, pageW.toFloat(), pageH.toFloat()), null)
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


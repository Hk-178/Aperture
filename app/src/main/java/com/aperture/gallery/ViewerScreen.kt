package com.aperture.gallery

import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.GlassSurfaceStyle
import io.github.neoruaa.glasmio.glass.glassBackdropSource
import io.github.neoruaa.glasmio.glass.trackBackdropPosition

import io.github.neoruaa.glasmio.ui.GlasmioTextField
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioAlertTextField
import io.github.neoruaa.glasmio.ui.GlasmioAlertFieldGroup
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioActionSheetContent
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import android.app.WallpaperManager
import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.os.Build
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private const val VIDEO_TAG = "ApertureVideo"

/** Info sheet height as a fraction of the screen. Shared by the sheet and the viewer fit area. */
private const val INFO_PANEL_HEIGHT_FRACTION = 0.55f

private enum class AlbumAction { MOVE, COPY }

private class VideoHandle(initialMuted: Boolean, initialAspect: Float = 16f / 9f) {
    var textureView by mutableStateOf<TextureView?>(null)
    var player by mutableStateOf<MediaPlayer?>(null)
    var prepared by mutableStateOf(false)
    var playing by mutableStateOf(false)
    var positionMs by mutableIntStateOf(0)
    var durationMs by mutableIntStateOf(0)
    var speed by mutableFloatStateOf(1f)
    var muted by mutableStateOf(initialMuted)
    var autoStarted by mutableStateOf(false)
    var aspect by mutableFloatStateOf(initialAspect)
    var surfaceTexture: SurfaceTexture? = null
    private var pendingPlay = false

    suspend fun prepare(context: Context, item: MediaItem, autoPlay: Boolean, motion: MotionPhotoInfo? = null) {
        val st = surfaceTexture ?: return
        if (player != null) return
        val mp = MediaPlayer()
        player = mp
        runCatching {
            mp.setSurface(Surface(st))
            withContext(Dispatchers.IO) {
                if (motion != null) {
                    context.contentResolver.openFileDescriptor(item.uri, "r")?.use { pfd ->
                        val fis = java.io.FileInputStream(pfd.fileDescriptor)
                        try {
                            mp.setDataSource(fis.fd, motion.videoOffset, motion.videoLength)
                        } finally {
                            runCatching { fis.close() }
                        }
                    } ?: throw IllegalStateException("No file descriptor for motion photo")
                } else {
                    mp.setDataSource(context, item.uri)
                }
            }
            if (player !== mp) {
                runCatching { mp.release() }
                return
            }
            mp.isLooping = true
            mp.setOnPreparedListener { p ->
                if (player !== p) return@setOnPreparedListener
                durationMs = p.duration.coerceAtLeast(0)
                val vw = p.videoWidth
                val vh = p.videoHeight
                if (vw > 0 && vh > 0) aspect = vw.toFloat() / vh.toFloat()
                applyMuted()
                applySpeed()
                prepared = true
                if (pendingPlay || (autoPlay && !autoStarted)) {
                    pendingPlay = false
                    play()
                }
            }
            mp.setOnCompletionListener { playing = false }
            mp.setOnErrorListener { _, what, extra ->
                Log.e(VIDEO_TAG, "MediaPlayer error what=$what extra=$extra")
                playing = false
                prepared = false
                true
            }
            mp.prepareAsync()
        }.onFailure {
            Log.e(VIDEO_TAG, "MediaPlayer prepare failed", it)
            prepared = false
            if (player === mp) player = null
            runCatching { mp.release() }
        }
    }

    fun release() {
        val mp = player
        player = null
        prepared = false
        playing = false
        autoStarted = false
        pendingPlay = false
        if (mp != null) {
            runCatching { mp.setSurface(null) }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }

    fun play() {
        val mp = player
        if (mp == null || !prepared) {
            pendingPlay = true
            return
        }
        runCatching { mp.start() }
        playing = true
        autoStarted = true
    }

    fun pause(resetAutoStart: Boolean = false) {
        pendingPlay = false
        // Only pause a player that actually started: pausing a preloaded-but-unstarted
        // MediaPlayer in Prepared state is invalid.
        if (playing) runCatching { player?.pause() }
        playing = false
        if (resetAutoStart) autoStarted = false
    }

    fun toggle() {
        if (playing) pause() else play()
    }

    fun seekTo(ms: Int) {
        val target = ms.coerceIn(0, durationMs.coerceAtLeast(1))
        runCatching { player?.seekTo(target) }
        positionMs = target
    }

    private fun applySpeed() {
        val mp = player ?: return
        runCatching {
            val params = mp.playbackParams
            params.speed = speed
            mp.playbackParams = params
            if (!playing) runCatching { mp.pause() }
        }
    }

    fun changeSpeed(value: Float) {
        speed = value
        applySpeed()
    }

    private fun applyMuted() {
        val vol = if (muted) 0f else 1f
        runCatching { player?.setVolume(vol, vol) }
    }

    fun changeMuted(value: Boolean) {
        muted = value
        applyMuted()
    }
}

@Composable
fun ViewerScreen(
    items: List<MediaItem>,
    startId: Long,
    origin: Rect?,
    originFor: (Long) -> Rect?,
    transition: ViewerTransitionState,
    state: GalleryState,
    imageLoader: ImageLoader,
    albumNames: List<String>,
    onBeforeClose: (Long) -> Unit,
    onThumbHidden: (Long?) -> Unit,
    onClose: () -> Unit,
    onMoveToAlbum: (MediaItem, String) -> Unit,
    onCopyToAlbum: (MediaItem, String) -> Unit,
    onRename: (MediaItem, String) -> Unit,
    onSetContactAvatar: (MediaItem) -> Unit,
    onConvertPdf: (MediaItem) -> Unit,
    onSetWallpaper: (MediaItem, Int) -> Unit,
    onConvertCompatible: (MediaItem) -> Unit,
    onCaptureFrame: (MediaItem, Long) -> Unit,
    onLens: (MediaItem) -> Unit,
    onShare: (MediaItem) -> Unit,
    onTrash: (List<MediaItem>) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onRestore: ((MediaItem) -> Unit)? = null,
    onDeletePermanently: ((MediaItem) -> Unit)? = null,
    onMoveToPrivate: ((MediaItem) -> Unit)? = null,
    onRestoreFromPrivate: ((MediaItem) -> Unit)? = null
) {
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        Box(modifier = Modifier.fillMaxSize().background(PureBlack))
        return
    }

    val animations = LocalAnimationsEnabled.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val today = remember(state.refreshTick) { LocalDate.now() }
    val startIndex = remember {
        items.indexOfFirst { it.id == startId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = startIndex,
        pageCount = { items.size }
    )
    LaunchedEffect(items.size) {
        val last = items.lastIndex
        if (last >= 0 && pagerState.currentPage > last) pagerState.scrollToPage(last)
    }
    val currentItem = items.getOrNull(pagerState.currentPage) ?: items.first()
    val trashMode = onRestore != null && onDeletePermanently != null
    val privateMode = currentItem.vaultEntry != null

    var uiVisible by remember { mutableStateOf(true) }
    var isZoomed by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var menuAnchor by remember { mutableStateOf(Rect.Zero) }
    var speedAnchor by remember { mutableStateOf(Rect.Zero) }
    var infoOpen by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var pdfConfirmOpen by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }
    var wallpaperOpen by remember { mutableStateOf(false) }
    var albumDialog by remember { mutableStateOf<AlbumAction?>(null) }
    var speedOpen by remember { mutableStateOf(false) }
    var deleteOrigin by remember { mutableStateOf<Offset?>(null) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val videoHandles = remember { mutableStateMapOf<Long, VideoHandle>() }
    val motionInfos = remember { mutableStateMapOf<Long, MotionPhotoInfo?>() }

    LaunchedEffect(items, pagerState.settledPage) {
        val center = pagerState.settledPage
        val candidates = ((center - 1)..(center + 1)).mapNotNull { items.getOrNull(it) }
            .filter { !it.isVideo && it.isMotionPhoto && it.id !in motionInfos }
        for (candidate in candidates) {
            val info = withContext(Dispatchers.IO) { resolveMotionPhotoInfo(context, candidate) }
            motionInfos[candidate.id] = info
        }
    }
    val currentVideoHandle = if (currentItem.isVideo) videoHandles[currentItem.id] else null
    val originForState = rememberUpdatedState(originFor)
    val beforeCloseState = rememberUpdatedState(onBeforeClose)
    val thumbHiddenState = rememberUpdatedState(onThumbHidden)
    val closeCallbackState = rememberUpdatedState(onClose)
    val transitionState = transition
    val density = LocalDensity.current
    val bandTopPx = with(density) { (statusTop + 58.dp).toPx() }
    val bottomChromeDp = navBottom + if (currentItem.isVideo) 120.dp else 130.dp
    val bottomChromePx = with(density) { bottomChromeDp.toPx() }

    // Handoff flags: keep the single cover-mapped overlay until the pager has actually painted
    // its content, and keep the grid tile composed (hidden via alpha) so returning to the
    // holder never shows a blank frame.
    var pagerReady by remember { mutableStateOf(false) }
    var overlayReadyId by remember { mutableStateOf<Long?>(null) }
    val overlayReadyState = rememberUpdatedState(overlayReadyId == currentItem.id)

    // Single progress for chrome visibility and photo bounds: 1 = chrome visible (photo in the
    // band between header and filmstrip), 0 = chrome hidden (photo full screen). Read only inside
    // draw / graphicsLayer lambdas so animating it never recomposes the viewer.
    val chromeProgress = remember { Animatable(1f) }
    var closingFitProgress by remember { mutableFloatStateOf(1f) }
    val chromeMounted by remember {
        derivedStateOf { uiVisible || chromeProgress.value > 0.001f }
    }
    LaunchedEffect(uiVisible) {
        val target = if (uiVisible) 1f else 0f
        if (animations) chromeProgress.animateTo(target, appSpringSpec(true))
        else chromeProgress.snapTo(target)
    }

    val infoProgress = animateFloatAsState(
        targetValue = if (infoOpen) 1f else 0f,
        animationSpec = appSpringSpec(animations),
        label = "info-progress"
    )
    // Keep the sheet composed until its close animation has fully finished.
    val infoMounted by remember {
        derivedStateOf { infoOpen || infoProgress.value > 0.001f }
    }

    var edgeBouncePx by remember { mutableFloatStateOf(0f) }
    val edgeBounceAnim = remember { Animatable(0f) }
    fun releaseEdgeBounce() {
        if (edgeBouncePx == 0f) return
        if (!animations) {
            edgeBouncePx = 0f
            return
        }
        val start = edgeBouncePx
        scope.launch {
            edgeBounceAnim.snapTo(start)
            edgeBounceAnim.animateTo(0f, appSpringSpec(true)) {
                edgeBouncePx = edgeBounceAnim.value
            }
            edgeBouncePx = 0f
        }
    }

    /** Spring the current drag/predictive values back to the open state. Must run inside transition.mutex. */
    suspend fun settleBack(velocity: Offset) {
        if (transitionState.phase != ViewerPhase.Dragging && transitionState.phase != ViewerPhase.Settling) return
        transitionState.phase = ViewerPhase.Settling
        val h = containerSize.height.toFloat().coerceAtLeast(1f)
        if (!animations) {
            transitionState.translation.snapTo(Offset.Zero)
            transitionState.scale.snapTo(1f)
            transitionState.dragProgress = 0f
            transitionState.phase = ViewerPhase.Open
            return
        }
        val v = if (velocity.y > 0f) velocity else Offset.Zero
        coroutineScope {
            launch {
                transitionState.translation.animateTo(
                    targetValue = Offset.Zero,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 300f),
                    initialVelocity = v
                ) {
                    transitionState.dragProgress = transitionState.progressFor(transitionState.translation.value.y, h)
                }
            }
            launch {
                transitionState.scale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 300f)
                )
            }
        }
        transitionState.translation.snapTo(Offset.Zero)
        transitionState.scale.snapTo(1f)
        transitionState.dragProgress = 0f
        transitionState.phase = ViewerPhase.Open
    }

    /**
     * Runs the container transform from the CURRENT translation/scale to the grid thumbnail.
     * Must run inside transition.mutex. The viewer is removed first in the finish callback,
     * then the values reset while it is no longer visible.
     */
    suspend fun runClosing(velocity: Offset) {
        val id = currentItem.id
        transitionState.phase = ViewerPhase.Closing
        transitionState.releaseVelocity = velocity
        uiVisible = false
        infoOpen = false
        menuOpen = false
        speedOpen = false

        // Read the thumbnail bounds at release time. Scroll the grid and wait if it is offscreen.
        var thumb = originForState.value(id)
        if (thumb == null) {
            beforeCloseState.value(id)
            val deadline = android.os.SystemClock.uptimeMillis() + 700L
            while (thumb == null && android.os.SystemClock.uptimeMillis() < deadline) {
                delay(16L)
                thumb = originForState.value(id)
            }
        }
        if (thumb != null) transitionState.thumbRect = thumb
        val targetThumb = thumb ?: transitionState.thumbRect
        val h = containerSize.height.toFloat().coerceAtLeast(1f)
        Log.d(
            "ApertureViewerTransition",
            "close start phase=${transitionState.phase} offset=${transitionState.translation.value} " +
                "scale=${transitionState.scale.value} progress=${transitionState.dragProgress} thumb=$targetThumb"
        )
        if (targetThumb == null) {
            // No thumbnail target: close immediately.
            thumbHiddenState.value(null)
            closeCallbackState.value()
            transitionState.phase = ViewerPhase.Closed
            withContext(NonCancellable) {
                transitionState.translation.snapTo(Offset.Zero)
                transitionState.scale.snapTo(1f)
                transitionState.clipProgress.snapTo(0f)
                transitionState.dragProgress = 0f
                transitionState.itemId = null
            }
            return
        }
        val clipVelocity = (-velocity.y * 2f / h).coerceIn(-8f, 8f)
        if (transitionState.clipProgress.value > 0.999f) transitionState.clipProgress.snapTo(1f)
        if (animations) {
            // Let the overlay bitmap resolve from the shared memory cache first so the first
            // closing frame is never an empty layer.
            val readyDeadline = android.os.SystemClock.uptimeMillis() + 300L
            while (!overlayReadyState.value &&
                android.os.SystemClock.uptimeMillis() < readyDeadline
            ) {
                delay(16L)
            }
            transitionState.clipProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 300f),
                initialVelocity = clipVelocity
            ) {
                Log.d(
                    "ApertureViewerTransition",
                    "close frame phase=${transitionState.phase} offset=${transitionState.translation.value} " +
                        "scale=${transitionState.scale.value} clip=${transitionState.clipProgress.value}"
                )
            }
        } else {
            transitionState.clipProgress.snapTo(0f)
        }
        // Finish callback: remove the viewer FIRST, then reset while it is no longer visible.
        // NonCancellable keeps the reset running after this composable's scope is cancelled.
        thumbHiddenState.value(null)
        closeCallbackState.value()
        transitionState.phase = ViewerPhase.Closed
        withContext(NonCancellable) {
            transitionState.translation.snapTo(Offset.Zero)
            transitionState.scale.snapTo(1f)
            transitionState.clipProgress.snapTo(0f)
            transitionState.dragProgress = 0f
            transitionState.releaseVelocity = Offset.Zero
            transitionState.thumbRect = null
            transitionState.itemId = null
        }
    }

    fun requestClose(velocity: Offset = Offset.Zero) {
        if (transitionState.phase == ViewerPhase.Closing) return
        closingFitProgress = chromeProgress.value.coerceIn(0f, 1f)
        transitionState.phase = ViewerPhase.Closing
        uiVisible = false
        infoOpen = false
        scope.launch {
            transitionState.mutex.withLock { runClosing(velocity) }
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        isZoomed = false
        speedOpen = false
        menuOpen = false
        infoOpen = false
    }

    BackHandler(enabled = true) {
        when {
            deleteOpen -> deleteOpen = false
            wallpaperOpen -> wallpaperOpen = false
            renameOpen -> renameOpen = false
            albumDialog != null -> albumDialog = null
            menuOpen -> menuOpen = false
            speedOpen -> speedOpen = false
            infoOpen -> infoOpen = false
            else -> requestClose()
        }
    }

    // Read the animated transition values in derived / draw scope so the viewer does not
    // recompose on every frame of the open/close clip animation or drag. On open the overlay
    // stays until the pager has painted its content; on close it waits for its own bitmap.
    val currentId = currentItem.id
    val overlayActive by remember(currentId) {
        derivedStateOf {
            val ts = transitionState
            val phase = ts.phase
            ts.thumbRect != null && phase != ViewerPhase.Closed && when (phase) {
                ViewerPhase.Closing -> overlayReadyId == currentId
                ViewerPhase.Open -> ts.clipProgress.value < 0.999f || !pagerReady
                else -> false
            }
        }
    }
    val pagerMounted by remember(currentId) {
        derivedStateOf {
            !overlayActive || (
                transitionState.phase == ViewerPhase.Open &&
                    transitionState.clipProgress.value >= 0.8f
                )
        }
    }
    val hideThumb = overlayActive && overlayReadyId == currentId
    LaunchedEffect(hideThumb, currentId) {
        if (hideThumb) thumbHiddenState.value(currentId) else thumbHiddenState.value(null)
    }
    LaunchedEffect(pagerMounted) {
        if (pagerMounted && transitionState.phase == ViewerPhase.Open && !pagerReady) {
            // Fallback if a decoder never reports success/error.
            delay(1500L)
            if (!pagerReady) pagerReady = true
        }
    }

    CompositionLocalProvider(
        LocalPalette provides DarkPalette,
        LocalGlassEnabled provides (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val clip = transitionState.clipProgress.value.coerceIn(0f, 1f)
                    val drag = transitionState.dragProgress.coerceIn(0f, 1f)
                    drawRect(Color.Black.copy(alpha = (clip * (1f - drag)).coerceIn(0f, 1f)))
                }
        ) {
            val backdrop = rememberLayerBackdrop {
                drawRect(Color.Black)
                drawContent()
            }
            // The media area records into Glasmio's backdrop; chrome and
            // menus draw outside it.
            val pageBackdrop = io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .glassBackdropSource(pageBackdrop)
                        .trackBackdropPosition(pageBackdrop)
                        .onGloballyPositioned {
                            containerSize = it.size
                            if (it.size.height > 0) transitionState.screenHeight = it.size.height.toFloat()
                        }
                        .graphicsLayer {
                            // Only the viewer open/close drag transforms this layer. The info
                            // sheet scales the photo/video fit rect itself, not the whole screen.
                            scaleX = transitionState.scale.value
                            scaleY = transitionState.scale.value
                            translationX = transitionState.translation.value.x + edgeBouncePx
                            translationY = transitionState.translation.value.y
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            alpha = if (overlayActive) 0f else 1f
                        }
                        .pointerInput(Unit) {
                            if (infoOpen) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                                val maxBounce = 96.dp.toPx()
                                var bounce = 0f
                                var active = true
                                while (active) {
                                    val event = awaitPointerEvent(PointerEventPass.Final)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    val dx = change.position.x - change.previousPosition.x
                                    if (dx != 0f) {
                                        val atFirst = pagerState.currentPage == 0
                                        val atLast = pagerState.currentPage == items.lastIndex
                                        val outward = (atFirst && dx > 0f) || (atLast && dx < 0f)
                                        if (outward) {
                                            bounce = (bounce + dx * 0.35f).coerceIn(-maxBounce, maxBounce)
                                            edgeBouncePx = if (animations) bounce else 0f
                                            change.consume()
                                        } else if (bounce != 0f) {
                                            bounce = 0f
                                            releaseEdgeBounce()
                                        }
                                    }
                                }
                                if (bounce != 0f) releaseEdgeBounce()
                            }
                        }
                ) {
                    // Phase 1 (container transform): only the morphing layer is visible. The
                    // pager mounts near the end of the open animation so it can paint behind the
                    // overlay before the handoff, without competing with the first frames.
                    if (pagerMounted) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithContent {
                                    val w = size.width
                                    val h = size.height
                                    if (w > 0f && h > 0f) {
                                        val p = chromeProgress.value.coerceIn(0f, 1f)
                                        val drag = transitionState.dragProgress.coerceIn(0f, 1f)
                                        val clipP = (p * (1f - drag)).coerceIn(0f, 1f)
                                        val infoP = infoProgress.value.coerceIn(0f, 1f)
                                        val r = photoContainerRect(w, h, bandTopPx, bottomChromePx, clipP, infoP)
                                        clipRect(r.left, r.top, r.right, r.bottom) {
                                            this@drawWithContent.drawContent()
                                        }
                                    } else {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize(),
                                beyondViewportPageCount = 1,
                                pageSpacing = 12.dp,
                                userScrollEnabled = !isZoomed && !infoOpen && !overlayActive &&
                                    transitionState.phase != ViewerPhase.Dragging &&
                                    transitionState.phase != ViewerPhase.Settling &&
                                    transitionState.phase != ViewerPhase.Closing,
                                overscrollEffect = null
                            ) { page ->
                                val item = items.getOrNull(page) ?: return@HorizontalPager
                                val isCurrent = page == pagerState.currentPage
                                key(item.id) {
                                    val motionInfo = if (!item.isVideo && item.isMotionPhoto) motionInfos[item.id] else null
                                    if (item.isVideo || motionInfo != null) {
                                        VideoPage(
                                            item = item,
                                            imageLoader = imageLoader,
                                            autoplay = state.autoplayMuted,
                                            isCurrent = isCurrent,
                                            // Keep the settled page and its neighbours prepared so a
                                            // swipe reveals a decoded frame instead of stalling, while
                                            // deferring new-neighbour preparation until the swipe settles.
                                            preload = page == pagerState.currentPage ||
                                                abs(page - pagerState.settledPage) <= 1,
                                            overlaysVisible = uiVisible && !infoOpen,
                                            infoOpen = infoOpen,
                                            animations = animations,
                                            transition = transitionState,
                                            handles = videoHandles,
                                            bandTopPx = bandTopPx,
                                            bottomChromePx = bottomChromePx,
                                            fitProgress = { chromeProgress.value },
                                            infoProgress = { infoProgress.value },
                                            onToggleUi = { uiVisible = !uiVisible },
                                            onDismissInfo = { infoOpen = false },
                                            onSwipeUp = {
                                                if (isCurrent && !infoOpen) {
                                                    infoOpen = true
                                                    uiVisible = true
                                                }
                                            },
                                            onSwipeClose = { velocity ->
                                                if (isCurrent) requestClose(velocity)
                                            },
                                            onContentReady = {
                                                if (isCurrent) pagerReady = true
                                            },
                                            motionInfo = motionInfo
                                        )
                                    } else {
                                        ZoomableImagePage(
                                            item = item,
                                            imageLoader = imageLoader,
                                            isCurrent = isCurrent,
                                            animations = animations,
                                            infoOpen = infoOpen,
                                            transition = transitionState,
                                            bandTopPx = bandTopPx,
                                            bottomChromePx = bottomChromePx,
                                            fitProgress = { chromeProgress.value },
                                            infoProgress = { infoProgress.value },
                                            onZoomChanged = { zoomed -> if (isCurrent) isZoomed = zoomed },
                                            onTap = {
                                                if (infoOpen) infoOpen = false else uiVisible = !uiVisible
                                            },
                                            onDismissInfo = { infoOpen = false },
                                            onSwipeClose = { velocity ->
                                                if (isCurrent) requestClose(velocity)
                                            },
                                            onSwipeUp = {
                                                if (isCurrent && !infoOpen) {
                                                    infoOpen = true
                                                    uiVisible = true
                                                }
                                            },
                                            onContentReady = {
                                                if (isCurrent) pagerReady = true
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Solid black behind the header and bottom chrome. These panels are part of the
                // backdrop layer, so glass buttons on the chrome see black, never the photo.
                if (chromeMounted) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(statusTop + 58.dp)
                            .graphicsLayer {
                                alpha = (
                                    chromeProgress.value.coerceIn(0f, 1f) *
                                        (1f - transitionState.dragProgress.coerceIn(0f, 1f)) *
                                        transitionState.clipProgress.value.coerceIn(0f, 1f)
                                    ).coerceIn(0f, 1f)
                            }
                            .background(Color.Black)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(bottomChromeDp)
                            .graphicsLayer {
                                alpha = (
                                    chromeProgress.value.coerceIn(0f, 1f) *
                                        (1f - transitionState.dragProgress.coerceIn(0f, 1f)) *
                                        transitionState.clipProgress.value.coerceIn(0f, 1f)
                                    ).coerceIn(0f, 1f)
                            }
                            .background(Color.Black)
                    )
                }
            }

            // Container transform overlay: the clip rectangle morphs between the thumbnail bounds
            // and the image's current bounds inside its chrome-aware photo area while one image
            // layer smoothly changes from center-crop (thumbnail) to fit (fullscreen).
            val liveThumb = transitionState.thumbRect
            if (liveThumb != null && containerSize.width > 0 && containerSize.height > 0) {
                val overlayRequest = remember(currentItem.id, currentItem.uri) {
                    ImageRequest.Builder(context)
                        .data(if (currentItem.uri.scheme == "file") java.io.File(currentItem.uri.path ?: "") else currentItem.uri)
                        .size(THUMB_PX)
                        .memoryCacheKey(mediaMemoryKey(currentItem))
                        .build()
                }
                // Resolve the actual decoded (EXIF-oriented) aspect from the same thumbnail bitmap
                // the grid already loaded. MediaStore WIDTH/HEIGHT can be rotated/swapped for large
                // portrait photos, which otherwise makes the clip target disagree with the bitmap.
                var overlayAspect by remember(currentItem.id) {
                    mutableFloatStateOf(
                        cachedMediaAspect(imageLoader, currentItem) ?: aspectOf(currentItem)
                    )
                }
                val onOverlayImageLoaded: (Int, Int) -> Unit = { imageW, imageH ->
                    if (imageW > 0 && imageH > 0) {
                        val actual = imageW.toFloat() / imageH.toFloat()
                        if (abs(actual - overlayAspect) > 0.0001f) overlayAspect = actual
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = if (overlayActive && overlayReadyId == currentId) 1f else 0f
                        }
                        .drawWithContent {
                            if (!overlayActive) return@drawWithContent
                            val w = size.width
                            val h = size.height
                            val aspect = overlayAspect
                            val fitP = if (transitionState.phase == ViewerPhase.Closing) {
                                closingFitProgress
                            } else {
                                chromeProgress.value
                            }.coerceIn(0f, 1f)
                            val targetFit = photoFitRect(w, h, aspect, bandTopPx, bottomChromePx, fitP)
                                ?: return@drawWithContent
                            val movedFit = transformRectAboutPivot(
                                targetFit,
                                Offset(w / 2f, h / 2f),
                                transitionState.scale.value,
                                transitionState.translation.value
                            )
                            val t = transitionState.clipProgress.value.coerceIn(0f, 1f)
                            val r = lerpRect(liveThumb, movedFit, t)
                            clipRect(
                                left = r.left,
                                top = r.top,
                                right = r.right,
                                bottom = r.bottom,
                                clipOp = ClipOp.Intersect
                            ) {
                                this@drawWithContent.drawContent()
                            }
                        }
                ) {
                    val baseFit = remember(containerSize, overlayAspect) {
                        fitRectFor(containerSize, overlayAspect)
                    } ?: Rect.Zero
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black))
                    // A single cover-mapped layer matches the grid's center crop at the thumbnail
                    // and the full fitted image once the clip rect reaches the image's aspect.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val w = size.width
                                val h = size.height
                                val aspect = overlayAspect
                                val fitP = if (transitionState.phase == ViewerPhase.Closing) {
                                    closingFitProgress
                                } else {
                                    chromeProgress.value
                                }.coerceIn(0f, 1f)
                                val targetFit = photoFitRect(w, h, aspect, bandTopPx, bottomChromePx, fitP)
                                    ?: return@graphicsLayer
                                val movedFit = transformRectAboutPivot(
                                    targetFit,
                                    Offset(w / 2f, h / 2f),
                                    transitionState.scale.value,
                                    transitionState.translation.value
                                )
                                val t = transitionState.clipProgress.value.coerceIn(0f, 1f)
                                val clipRectValue = lerpRect(liveThumb, movedFit, t)
                                val s = if (baseFit.width > 0f && baseFit.height > 0f) {
                                    max(
                                        clipRectValue.width / baseFit.width,
                                        clipRectValue.height / baseFit.height
                                    ).coerceAtLeast(0.0001f)
                                } else {
                                    1f
                                }
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = s
                                scaleY = s
                                translationX = clipRectValue.center.x - baseFit.center.x * s
                                translationY = clipRectValue.center.y - baseFit.center.y * s
                            }
                    ) {
                        AsyncImage(
                            model = overlayRequest,
                            contentDescription = currentItem.name,
                            imageLoader = imageLoader,
                            contentScale = ContentScale.Fit,
                            onSuccess = { success ->
                                onOverlayImageLoaded(
                                    success.result.image.width,
                                    success.result.image.height
                                )
                                overlayReadyId = currentId
                            },
                            onError = { overlayReadyId = currentId },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            if (infoMounted) {
                InfoPanel(
                    item = currentItem,
                    open = infoOpen,
                    onDismiss = { infoOpen = false },
                    onOpenAlbum = { bucket ->
                        infoOpen = false
                        onOpenAlbum(bucket)
                        onClose()
                        transitionState.phase = ViewerPhase.Closed
                        scope.launch { withContext(NonCancellable) { transitionState.mutex.withLock { transitionState.resetHidden() } } }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(INFO_PANEL_HEIGHT_FRACTION)
                        .graphicsLayer {
                            // Slide the whole 55% sheet in/out from the bottom edge. Its own
                            // drag offset is applied inside InfoPanel.
                            translationY = (1f - infoProgress.value.coerceIn(0f, 1f)) * size.height
                        }
                )
            }

            if (chromeMounted) {
                val chromeAlpha: () -> Float = {
                    (
                        chromeProgress.value.coerceIn(0f, 1f) *
                            (1f - transitionState.dragProgress.coerceIn(0f, 1f)) *
                            transitionState.clipProgress.value.coerceIn(0f, 1f)
                        ).coerceIn(0f, 1f)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = chromeAlpha() }
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(statusTop + 58.dp)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(bottomChromeDp)
                    )

                    ViewerTopBar(
                        backdrop = backdrop,
                        statusTop = statusTop,
                        item = currentItem,
                        today = today,
                        onBack = { requestClose() },
                        onMenu = { menuOpen = true },
                        onMenuBounds = { menuAnchor = it },
                        showMenu = !trashMode,
                        onCapture = if (currentItem.isVideo && !trashMode && !privateMode) {
                            { onCaptureFrame(currentItem, (currentVideoHandle?.positionMs ?: 0).toLong()) }
                        } else null,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    ) {
                        if (!infoOpen) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (currentItem.isHdr) {
                                        OverlayChip(text = "ProXDR", onClick = null)
                                    }
                                    Spacer(Modifier.weight(1f))
                                    if (!privateMode) {
                                        OverlayChip(text = "Google Lens", onClick = { onLens(currentItem) })
                                    }
                                }
                            }
                            if (!currentItem.isVideo) {
                                Filmstrip(
                                    items = items,
                                    imageLoader = imageLoader,
                                    pagerState = pagerState,
                                    overlaysVisible = uiVisible,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else if (currentVideoHandle != null) {
                                VideoControls(
                                    handle = currentVideoHandle,
                                    onSpeedClick = { speedOpen = true },
                                    onSpeedBounds = { speedAnchor = it },
                                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        ViewerBottomBar(
                            item = currentItem,
                            infoOpen = infoOpen,
                            onShare = { onShare(currentItem) },
                            onFavourite = { state.toggleFavourite(currentItem) },
                            onDelete = { deleteOpen = true },
                            onDeleteBounds = { deleteOrigin = it.center },
                            onRestore = when {
                                trashMode -> {
                                    {
                                        requestClose()
                                        onRestore?.invoke(currentItem)
                                    }
                                }
                                privateMode -> {
                                    {
                                        requestClose()
                                        onRestoreFromPrivate?.invoke(currentItem)
                                    }
                                }
                                else -> null
                            },
                            onInfo = {
                                infoOpen = !infoOpen
                                if (infoOpen) uiVisible = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
                        )
                    }
                }
            }

            val isPrivateItem = currentItem.vaultEntry != null || currentItem.id in state.hiddenIds
            val privateEntry = MenuEntry(
                label = if (isPrivateItem) "Remove from private" else "Set as private",
                icon = Icons.lock,
                onClick = {
                    if (isPrivateItem) {
                        onRestoreFromPrivate?.invoke(currentItem) ?: state.unhide(currentItem.id)
                        requestClose()
                    } else {
                        onMoveToPrivate?.invoke(currentItem) ?: state.hide(currentItem.id)
                        requestClose()
                    }
                }
            )
            val entries = buildList {
                if (isPrivateItem) {
                    add(privateEntry)
                } else if (!currentItem.isVideo) {
                    add(MenuEntry(label = "Move to album", icon = Icons.move) { albumDialog = AlbumAction.MOVE })
                    add(MenuEntry(label = "Copy to album", icon = Icons.copy) { albumDialog = AlbumAction.COPY })
                    add(MenuEntry(label = "Rename", icon = Icons.edit) { renameOpen = true })
                    add(MenuEntry(label = "Convert to PDF", icon = Icons.pdf) { pdfConfirmOpen = true })
                    add(MenuEntry(label = "Set as wallpaper", icon = Icons.wallpaper) { wallpaperOpen = true })
                    add(MenuEntry(label = "Set as contact avatar", icon = Icons.contact) { onSetContactAvatar(currentItem) })
                    add(privateEntry)
                    if (currentItem.isCompatibleCandidate) {
                        add(MenuEntry(label = "Convert to compatible format", icon = Icons.sliders) { onConvertCompatible(currentItem) })
                    }
                } else {
                    add(MenuEntry(label = "Move to album", icon = Icons.move) { albumDialog = AlbumAction.MOVE })
                    add(MenuEntry(label = "Copy to album", icon = Icons.copy) { albumDialog = AlbumAction.COPY })
                    add(MenuEntry(label = "Rename", icon = Icons.edit) { renameOpen = true })
                    add(MenuEntry(label = "Set as wallpaper", icon = Icons.wallpaper) { onSetWallpaper(currentItem, 0) })
                    add(privateEntry)
                }
            }
            // iOS action sheet: solid grouped rows on the sheet surface,
            // readable over any photo, with the icon per action.
            if (menuOpen) {
                GlasmioBottomSheet(
                    onDismissRequest = { menuOpen = false },
                    fitContent = true,
                ) {
                    GlasmioActionSheetContent("Actions") {
                      SolidActionGroup {
                        entries.forEachIndexed { index, entry ->
                            GlasmioListRow(
                                title = entry.label,
                                leading = entry.icon?.let { icon ->
                            {
                                AppIcon(
                                    id = icon,
                                    modifier = Modifier.size(20.dp),
                                    tint = Color.White
                                )
                            }
                        },
                                enabled = entry.enabled,
                                showTopSeparator = index != 0,
                                onClick = {
                                    menuOpen = false
                                    entry.onClick?.invoke()
                                }
                            )
                        }
                        GlasmioListRow("Cancel", onClick = { menuOpen = false })
                      }
                    }
                }
            }

            val speeds = listOf(2f, 1.5f, 1f, 0.5f, 0.25f)
            GlasmioGlassMenu(
                entries = speeds.map { value ->
                    MenuEntry(
                        label = speedLabel(value),
                        checked = currentVideoHandle != null &&
                            abs(currentVideoHandle.speed - value) < 0.01f,
                        onClick = { currentVideoHandle?.changeSpeed(value) }
                    )
                },
                onDismiss = { speedOpen = false },
                visible = speedOpen && currentVideoHandle != null,
                anchor = speedAnchor,
                backdrop = pageBackdrop,
                width = 140.dp
            )

            if (renameOpen) {
                var name by remember(currentItem.id) { mutableStateOf(currentItem.name) }
                var submitted by remember(currentItem.id) { mutableStateOf(false) }
                // Glasmio input alert.
                GlasmioAlertDialog(
                    onDismissRequest = { renameOpen = false },
                    title = "Rename",
                    buttons = listOf(
                        GlasmioAlertButtonSpec("Cancel", { renameOpen = false }, role = GlasmioAlertButtonRole.Cancel),
                        GlasmioAlertButtonSpec(
                            "Rename",
                            {
                                if (name.isNotBlank() && !submitted) {
                                    submitted = true
                                    onRename(currentItem, name)
                                }
                            },
                            enabled = name.isNotBlank()
                        )
                    )
                ) {
                    GlasmioAlertFieldGroup {
                        GlasmioAlertTextField(
                            value = androidx.compose.ui.text.input.TextFieldValue(name),
                            onValueChange = { name = it.text },
                            placeholder = "File name"
                        )
                    }
                }
            }

            if (pdfConfirmOpen) {
                GlasmioAlertDialog(
                    onDismissRequest = { pdfConfirmOpen = false },
                    title = "Convert to PDF?",
                    message = "A PDF copy of this item will be saved next to it.",
                    buttons = listOf(
                        GlasmioAlertButtonSpec("Cancel", { pdfConfirmOpen = false }, role = GlasmioAlertButtonRole.Cancel),
                        GlasmioAlertButtonSpec("Convert", {
                            pdfConfirmOpen = false
                            onConvertPdf(currentItem)
                        })
                    )
                )
            }

            if (albumDialog != null) {
                val action = albumDialog ?: AlbumAction.MOVE
                val choose: (String) -> Unit = { album ->
                    if (action == AlbumAction.MOVE) onMoveToAlbum(currentItem, album)
                    else onCopyToAlbum(currentItem, album)
                }
                AlbumChooserDialog(
                    title = if (action == AlbumAction.MOVE) "Move to album" else "Copy to album",
                    albums = albumNames,
                    confirmLabel = if (action == AlbumAction.MOVE) "Move" else "Copy",
                    anchor = menuAnchor,
                    onChoose = choose,
                    onDismiss = { albumDialog = null }
                )
            }

            if (wallpaperOpen) {
                SolidDialog(onDismiss = { wallpaperOpen = false }, anchor = menuAnchor) { close ->
                    Text(
                        text = "Set as wallpaper",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(14.dp))
                    listOf(
                        "Home screen" to WallpaperManager.FLAG_SYSTEM,
                        "Lock screen" to WallpaperManager.FLAG_LOCK,
                        "Home and lock screen" to (WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
                    ).forEach { (label, flag) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .pressTap(role = Role.Button) {
                                    onSetWallpaper(currentItem, flag)
                                    close()
                                }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                color = Color.White,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        PillButton(
                            text = "Cancel",
                            background = Color(0xFF3A3A3C),
                            textColor = Color.White,
                            onClick = { close() }
                        )
                    }
                }
            }

            if (deleteOpen) {
                ConfirmDeleteDialog(
                    title = when {
                        (trashMode || privateMode) && currentItem.isVideo -> "Delete this video permanently?"
                        (trashMode || privateMode) -> "Delete this photo permanently?"
                        currentItem.isVideo -> "Delete this video?"
                        else -> "Delete this photo?"
                    },
                    message = if (trashMode || privateMode) "This can't be undone." else "It will be moved to Recently deleted.",
                    origin = deleteOrigin,
                    onConfirm = {
                        deleteOpen = false
                        when {
                            trashMode -> {
                                requestClose()
                                onDeletePermanently?.invoke(currentItem)
                            }
                            privateMode -> {
                                requestClose()
                                scope.launch {
                                    withContext(Dispatchers.IO) { deleteFromPrivateVault(context, listOf(currentItem)) }
                                    state.refresh()
                                }
                            }
                            else -> {
                                requestClose()
                                onTrash(listOf(currentItem))
                            }
                        }
                    },
                    onDismiss = { deleteOpen = false }
                )
            }
        }
    }
}

private fun speedLabel(value: Float): String = when (value) {
    2f -> "2.0x"
    1.5f -> "1.5x"
    1f -> "1.0x"
    0.5f -> "0.5x"
    else -> "0.25x"
}

@Composable
private fun OverlayChip(
    text: String,
    onClick: (() -> Unit)?
) {
    val shape = RoundedCornerShape(50)
    val modifier = Modifier
        .clip(shape)
        .background(Color.Black.copy(alpha = 0.5f))
        .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
    val clickable = if (onClick != null) Modifier.pressTap(role = Role.Button, onClick = onClick) else Modifier
    Box(
        modifier = modifier
            .then(clickable)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.5.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun ViewerTopBar(
    backdrop: Backdrop,
    statusTop: Dp,
    item: MediaItem,
    today: LocalDate,
    onBack: () -> Unit,
    onMenu: () -> Unit,
    onMenuBounds: (Rect) -> Unit = {},
    onCapture: (() -> Unit)?,
    modifier: Modifier = Modifier,
    showMenu: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = statusTop)
            .padding(horizontal = 16.dp)
            .height(58.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassCircleButton(
            backdrop = backdrop,
            icon = Icons.back,
            contentDescription = "Back",
            onClick = onBack,
            tint = Color.White
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = viewerTitle(item.dateMillis, today),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = viewerTime(item.dateMillis),
                color = Color.White.copy(alpha = 0.66f),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(10.dp))
        if (onCapture != null) {
            GlassCircleButton(
                backdrop = backdrop,
                icon = Icons.camera,
                contentDescription = "Save current frame",
                onClick = onCapture,
                tint = Color.White
            )
            Spacer(Modifier.width(8.dp))
        }
        if (showMenu) {
            GlassCircleButton(
                backdrop = backdrop,
                icon = Icons.more,
                contentDescription = "More options",
                onClick = onMenu,
                tint = Color.White,
                onBounds = onMenuBounds
            )
        }
    }
}

@Composable
private fun VideoControls(
    handle: VideoHandle,
    onSpeedClick: () -> Unit,
    onSpeedBounds: (Rect) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(Color(0xD90C0C0E), shape)
            .clip(shape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .pressTap(role = Role.Button) { handle.toggle() },
            contentAlignment = Alignment.Center
        ) {
            AppIcon(
                id = if (handle.playing) Icons.pause else Icons.play,
                modifier = Modifier.size(18.dp),
                tint = Color.White,
                contentDescription = if (handle.playing) "Pause" else "Play"
            )
        }
        Spacer(Modifier.width(4.dp))
        if (handle.durationMs <= 0) {
            Text(
                text = formatDuration(handle.durationMs.toLong()),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        } else {
            Text(
                text = "${formatDuration(handle.positionMs.toLong())} / ${formatDuration(handle.durationMs.toLong())}",
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(10.dp))
        SeekBar(
            handle = handle,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Speed",
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .onGloballyPositioned { onSpeedBounds(it.boundsInRoot()) }
                .pressTap(role = Role.Button, onClick = onSpeedClick)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .pressTap(role = Role.Button) { handle.changeMuted(!handle.muted) },
            contentAlignment = Alignment.Center
        ) {
            AppIcon(
                id = if (handle.muted) Icons.mute else Icons.volume,
                modifier = Modifier.size(18.dp),
                tint = Color.White,
                contentDescription = if (handle.muted) "Unmute" else "Mute"
            )
        }
    }
}

@Composable
private fun SeekBar(
    handle: VideoHandle,
    modifier: Modifier = Modifier
) {
    var barWidth by remember { mutableIntStateOf(0) }
    val fraction = if (handle.durationMs > 0) {
        (handle.positionMs.toFloat() / handle.durationMs).coerceIn(0f, 1f)
    } else 0f
    Box(
        modifier = modifier
            .height(28.dp)
            .onGloballyPositioned { barWidth = it.size.width }
            .pointerInput(handle) {
                fun seek(x: Float) {
                    val width = barWidth.coerceAtLeast(1)
                    val f = (x / width).coerceIn(0f, 1f)
                    val duration = handle.durationMs
                    if (duration > 0) handle.seekTo((f * duration).toInt())
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    seek(down.position.x)
                    var pressed = true
                    while (pressed) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            pressed = false
                        } else {
                            seek(change.position.x)
                            change.consume()
                        }
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.28f))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White)
        )
    }
}

/** Photos only: tiny thumbnails on a fully transparent strip. Only the active one has an outline. */
@Composable
private fun Filmstrip(
    items: List<MediaItem>,
    imageLoader: ImageLoader,
    pagerState: PagerState,
    overlaysVisible: Boolean,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val animations = LocalAnimationsEnabled.current
    val bounce = remember { Animatable(1f) }
    LaunchedEffect(overlaysVisible) {
        if (overlaysVisible) {
            if (animations) {
                bounce.snapTo(0.9f)
                bounce.animateTo(1f, appSpringSpec(true))
            } else {
                bounce.snapTo(1f)
            }
        }
    }
    val lastIndex = items.lastIndex
    // Pager state can briefly hold a page from a longer list after the viewer list shrinks.
    val current = pagerState.currentPage.coerceIn(0, lastIndex)
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (current - 2).coerceIn(0, lastIndex)
    )
    LaunchedEffect(current, items.size) {
        val layout = listState.layoutInfo
        val fullyVisible = layout.visibleItemsInfo.any { info ->
            info.index == current &&
                info.offset >= layout.viewportStartOffset &&
                info.offset + info.size <= layout.viewportEndOffset
        }
        if (!fullyVisible) {
            val target = (current - 2).coerceAtLeast(0)
            if (animations) listState.animateScrollToItem(target) else listState.scrollToItem(target)
        }
    }

    Box(
        modifier = modifier
            .height(56.dp)
            .graphicsLayer {
                scaleX = bounce.value
                scaleY = bounce.value
            }
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                val isCurrent = index == current
                val thumbSize by animateDpAsState(
                    targetValue = if (isCurrent) 40.dp else 32.dp,
                    animationSpec = appSpringDp(),
                    label = "filmstrip-size"
                )
                val thumbShape = RoundedCornerShape(7.dp)
                val request = remember(item.id, item.uri) {
                    ImageRequest.Builder(context)
                        .data(if (item.uri.scheme == "file") java.io.File(item.uri.path ?: "") else item.uri)
                        .size(96)
                        .build()
                }
                Box(
                    modifier = Modifier
                        .size(thumbSize)
                        .clip(thumbShape)
                        .background(Color(0xFF1A1A1C))
                        .then(
                            if (isCurrent) {
                                Modifier.border(1.5.dp, Color.White.copy(alpha = 0.95f), thumbShape)
                            } else Modifier
                        )
                        .tap(role = Role.Button) {
                            scope.launch {
                                val target = index.coerceAtMost(items.lastIndex)
                                val from = pagerState.currentPage
                                if (target != from) {
                                    // Videos and distant thumbnails jump straight there instead of
                                    // animating across every intermediate page.
                                    if (item.isVideo || abs(target - from) > 1) {
                                        pagerState.scrollToPage(target)
                                    } else {
                                        pagerState.animateScrollToPage(target)
                                    }
                                }
                            }
                        }
                ) {
                    AsyncImage(
                        model = request,
                        contentDescription = item.name,
                        imageLoader = imageLoader,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (item.isVideo) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(2.dp)
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center
                        ) {
                            AppIcon(
                                id = Icons.video,
                                modifier = Modifier.size(9.dp),
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerBottomBar(
    item: MediaItem,
    infoOpen: Boolean,
    onShare: () -> Unit,
    onFavourite: () -> Unit,
    onDelete: () -> Unit,
    onDeleteBounds: (Rect) -> Unit = {},
    onRestore: (() -> Unit)? = null,
    onInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (onRestore != null) {
        val shape = RoundedCornerShape(50)
        Row(
            modifier = modifier
                .height(52.dp)
                .clip(shape)
                .background(Color(0xE60C0C0E)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pressTap(role = Role.Button, onClick = onRestore),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Restore",
                    color = Color.White,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(24.dp)
                    .background(Color.White.copy(alpha = 0.1f))
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onGloballyPositioned { onDeleteBounds(it.boundsInRoot()) }
                    .pressTap(role = Role.Button, onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Delete",
                    color = Color(0xFFFF453A),
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        return
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DarkCircleButton(
            icon = Icons.share,
            description = "Share",
            onClick = onShare
        )
        Spacer(Modifier.width(10.dp))
        val shape = RoundedCornerShape(50)
        Row(
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .background(Color(0xD90C0C0E), shape)
                .clip(shape),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolbarAction(
                icon = if (item.isFavourite) Icons.heartFill else Icons.heart,
                description = if (item.isFavourite) "Remove from favourites" else "Add to favourites",
                tint = Color.White,
                modifier = Modifier.weight(1f),
                onClick = onFavourite
            )
            ToolbarAction(
                icon = Icons.delete,
                description = "Delete",
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { onDeleteBounds(it.boundsInRoot()) },
                onClick = onDelete
            )
        }
        Spacer(Modifier.width(10.dp))
        if (infoOpen) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .pressTap(role = Role.Button, onClick = onInfo),
                contentAlignment = Alignment.Center
            ) {
                AppIcon(
                    id = Icons.info,
                    modifier = Modifier.size(20.dp),
                    tint = Color.Black,
                    contentDescription = "Close info"
                )
            }
        } else {
            DarkCircleButton(
                icon = Icons.info,
                description = "Info",
                onClick = onInfo
            )
        }
    }
}

@Composable
private fun DarkCircleButton(
    icon: Int,
    description: String,
    onClick: () -> Unit
) {
    // Glasmio action material, standalone (no glass fusion with neighbours).
    GlassSurface(
        modifier = Modifier.size(48.dp),
        shape = com.kyant.shapes.Capsule(),
        style = GlassSurfaceStyle.Navigation,
        onClick = onClick
    ) {
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
            AppIcon(
                id = icon,
                modifier = Modifier.size(20.dp),
                tint = Color.White,
                contentDescription = description
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ToolbarAction(
    icon: Int,
    description: String,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    val animations = LocalAnimationsEnabled.current
    val iconPop = remember { Animatable(1f) }
    var firstIcon by remember { mutableStateOf(true) }
    LaunchedEffect(icon) {
        if (firstIcon) {
            firstIcon = false
        } else if (animations) {
            iconPop.snapTo(0.55f)
            iconPop.animateTo(1f, appPopSpringSpec(true))
        } else {
            iconPop.snapTo(1f)
        }
    }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .pressTap(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AppIcon(
            id = icon,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = iconPop.value
                    scaleY = iconPop.value
                },
            tint = tint,
            contentDescription = description
        )
    }
}

private fun rubberBand(value: Float, min: Float, max: Float): Float = when {
    value > max -> max + (value - max) * 0.25f
    value < min -> min - (min - value) * 0.25f
    else -> value
}

@Composable
private fun ZoomableImagePage(
    item: MediaItem,
    imageLoader: ImageLoader,
    isCurrent: Boolean,
    animations: Boolean,
    infoOpen: Boolean,
    transition: ViewerTransitionState,
    bandTopPx: Float,
    bottomChromePx: Float,
    fitProgress: () -> Float,
    infoProgress: () -> Float,
    onZoomChanged: (Boolean) -> Unit,
    onTap: () -> Unit,
    onDismissInfo: () -> Unit,
    onSwipeClose: (Offset) -> Unit,
    onSwipeUp: () -> Unit,
    onContentReady: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val onContentReadyState = rememberUpdatedState(onContentReady)
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offsetX by remember(item.id) { mutableFloatStateOf(0f) }
    var offsetY by remember(item.id) { mutableFloatStateOf(0f) }
    // Actual decoded (EXIF-oriented) dimensions; MediaStore metadata can be rotated/swapped.
    var imageAspect by remember(item.id) {
        mutableFloatStateOf(cachedMediaAspect(imageLoader, item) ?: aspectOf(item))
    }
    val springAnim = remember(item.id) { Animatable(0f) }
    val currentOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnDismissInfo by rememberUpdatedState(onDismissInfo)
    val currentOnSwipeClose by rememberUpdatedState(onSwipeClose)
    val currentOnSwipeUp by rememberUpdatedState(onSwipeUp)
    val infoOpenState = rememberUpdatedState(infoOpen)
    val imageRequest = remember(item.id, item.uri) {
        val data: Any = if (item.uri.scheme == "file") java.io.File(item.uri.path ?: "") else item.uri
        ImageRequest.Builder(context)
            .data(data)
            .placeholderMemoryCacheKey(mediaMemoryKey(item))
            .build()
    }

    fun springValues(
        targetScale: Float,
        targetX: Float,
        targetY: Float,
        onEnd: (() -> Unit)? = null
    ) {
        val startScale = scale
        val startX = offsetX
        val startY = offsetY
        if (!animations) {
            scale = targetScale
            offsetX = targetX
            offsetY = targetY
            onEnd?.invoke()
            return
        }
        scope.launch {
            springAnim.snapTo(0f)
            springAnim.animateTo(1f, appSpringSpec(true)) {
                val f = springAnim.value
                scale = startScale + (targetScale - startScale) * f
                offsetX = startX + (targetX - startX) * f
                offsetY = startY + (targetY - startY) * f
            }
            scale = targetScale
            offsetX = targetX
            offsetY = targetY
            onEnd?.invoke()
        }
    }

    LaunchedEffect(isCurrent) {
        if (!isCurrent) {
            scale = 1f
            offsetX = 0f
            offsetY = 0f
        }
    }

    suspend fun springBackFromDrag(velocity: Offset, heightPx: Float) {
        if (transition.phase != ViewerPhase.Dragging && transition.phase != ViewerPhase.Settling) return
        transition.phase = ViewerPhase.Settling
        if (!animations) {
            transition.translation.snapTo(Offset.Zero)
            transition.scale.snapTo(1f)
            transition.dragProgress = 0f
            transition.phase = ViewerPhase.Open
            return
        }
        val v = velocity
        coroutineScope {
            launch {
                transition.translation.animateTo(
                    targetValue = Offset.Zero,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 300f),
                    initialVelocity = v
                ) {
                    transition.dragProgress = transition.progressFor(transition.translation.value.y, heightPx)
                }
            }
            launch {
                transition.scale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 300f)
                )
            }
        }
        transition.translation.snapTo(Offset.Zero)
        transition.scale.snapTo(1f)
        transition.dragProgress = 0f
        transition.phase = ViewerPhase.Open
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(item.id, animations) {
                detectTapGestures(
                    onTap = { currentOnTap() },
                    onDoubleTap = { position ->
                        if (infoOpenState.value) return@detectTapGestures
                        if (scale > 1.01f) {
                            springValues(1f, 0f, 0f) { currentOnZoomChanged(false) }
                        } else {
                            val nextScale = 2.5f
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val center = Offset(w / 2f, h / 2f)
                            val rawX = (position.x - center.x) * (1f - nextScale)
                            val rawY = (position.y - center.y) * (1f - nextScale)
                            val maxX = w * (nextScale - 1f) / 2f
                            val maxY = h * (nextScale - 1f) / 2f
                            val targetX = rawX.coerceIn(-maxX, maxX)
                            val targetY = rawY.coerceIn(-maxY, maxY)
                            springValues(nextScale, targetX, targetY) { currentOnZoomChanged(true) }
                        }
                    }
                )
            }
            .pointerInput(item.id, animations) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var pressed: Int
                    var multi = false
                    do {
                        val event = awaitPointerEvent()
                        pressed = event.changes.count { it.pressed }
                        if (pressed >= 2 && !infoOpenState.value && transition.phase == ViewerPhase.Open) {
                            val old = scale
                            val raw = old * event.calculateZoom()
                            val new = rubberBand(raw, 1f, 5f)
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val center = Offset(w / 2f, h / 2f)
                            val factor = if (old > 0f) new / old else 1f
                            val maxX = (w * (new - 1f) / 2f).coerceAtLeast(0f)
                            val maxY = (h * (new - 1f) / 2f).coerceAtLeast(0f)
                            val movedX = (offsetX * factor + pan.x + (centroid.x - center.x) * (1f - factor))
                                .coerceIn(-maxX, maxX)
                            val movedY = (offsetY * factor + pan.y + (centroid.y - center.y) * (1f - factor))
                                .coerceIn(-maxY, maxY)
                            scale = new
                            offsetX = movedX
                            offsetY = movedY
                            if (pressed >= 2) multi = true
                            currentOnZoomChanged(isCurrent && new > 1.02f)
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        }
                    } while (pressed > 0)
                    if (multi) {
                        val target = scale.coerceIn(1f, 5f)
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val maxX = (w * (target - 1f) / 2f).coerceAtLeast(0f)
                        val maxY = (h * (target - 1f) / 2f).coerceAtLeast(0f)
                        val tx = if (target <= 1.001f) 0f else offsetX.coerceIn(-maxX, maxX)
                        val ty = if (target <= 1.001f) 0f else offsetY.coerceIn(-maxY, maxY)
                        springValues(target, tx, ty) {
                            currentOnZoomChanged(isCurrent && target > 1.02f)
                        }
                    }
                }
            }
            .pointerInput(item.id, isCurrent, animations) {
                if (!isCurrent) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (scale > 1.01f) return@awaitEachGesture
                    if (infoOpenState.value) {
                        // Info sheet open: a downward swipe anywhere over the scaled-down
                        // viewer dismisses the sheet without dragging the image.
                        val slop = viewConfiguration.touchSlop
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        var totalX = 0f
                        var totalY = 0f
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            tracker.addPosition(change.uptimeMillis, change.position)
                            if (!change.pressed) break
                            totalX += change.position.x - change.previousPosition.x
                            totalY += change.position.y - change.previousPosition.y
                        }
                        val velocity = tracker.calculateVelocity()
                        val dragged = totalY > slop * 2f && abs(totalY) > abs(totalX)
                        val flung = velocity.y > 700f && abs(velocity.y) > abs(velocity.x) && totalY > 0f
                        if (dragged || flung) currentOnDismissInfo()
                        return@awaitEachGesture
                    }
                    val phaseNow = transition.phase
                    if (phaseNow != ViewerPhase.Open && phaseNow != ViewerPhase.Settling) return@awaitEachGesture
                    val slop = viewConfiguration.touchSlop
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val flingThreshold = 1200.dp.toPx()
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var totalX = 0f
                    var totalY = 0f
                    var mode = 0 // 0 undecided, 1 vertical drag, 2 horizontal pager, 3 swipe up Info
                    while (mode == 0) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        tracker.addPosition(change.uptimeMillis, change.position)
                        if (!change.pressed) break
                        totalX += change.position.x - change.previousPosition.x
                        totalY += change.position.y - change.previousPosition.y
                        if (abs(totalY) > slop && abs(totalY) > abs(totalX)) {
                            change.consume()
                            if (totalY < 0f) {
                                // Swipe up is reserved for Info: the photo must stay still.
                                mode = 3
                                var upY = totalY
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    tracker.addPosition(ch.uptimeMillis, ch.position)
                                    if (!ch.pressed) break
                                    if (ev.changes.count { it.pressed } > 1) break
                                    upY += ch.position.y - ch.previousPosition.y
                                    ch.consume()
                                }
                                val tracked = tracker.calculateVelocity()
                                if (upY < -h * 0.08f ||
                                    (tracked.y < -flingThreshold && abs(tracked.y) > abs(tracked.x))
                                ) {
                                    currentOnSwipeUp()
                                }
                            } else {
                                mode = 1
                                val base = transition.translation.value
                                var offset = Offset(base.x + totalX, base.y + totalY)
                                // PointerInputScope is a restricted suspension scope, so Animatables are
                                // written in launched coroutines; launches keep FIFO order.
                                fun push(raw: Offset) {
                                    val clamped = Offset(raw.x, raw.y.coerceAtLeast(0f))
                                    val progress = transition.progressFor(clamped.y, h)
                                    scope.launch {
                                        transition.mutex.withLock {
                                            transition.translation.stop()
                                            transition.scale.stop()
                                            transition.clipProgress.stop()
                                            transition.phase = ViewerPhase.Dragging
                                            transition.translation.snapTo(clamped)
                                            transition.scale.snapTo(1f + (0.85f - 1f) * progress)
                                            transition.dragProgress = progress
                                        }
                                    }
                                }
                                push(offset)
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    tracker.addPosition(ch.uptimeMillis, ch.position)
                                    if (!ch.pressed) break
                                    if (ev.changes.count { it.pressed } > 1) break
                                    offset += Offset(
                                        ch.position.x - ch.previousPosition.x,
                                        ch.position.y - ch.previousPosition.y
                                    )
                                    push(offset)
                                    ch.consume()
                                }
                                val tracked = tracker.calculateVelocity()
                                val velocity = Offset(tracked.x, tracked.y)
                                val settled = Offset(offset.x, offset.y.coerceAtLeast(0f))
                                val progress = transition.progressFor(settled.y, h)
                                if (settled.y > 0f && (progress > 0.25f || velocity.y > flingThreshold)) {
                                    scope.launch {
                                        transition.mutex.withLock {
                                            transition.translation.stop()
                                            transition.scale.stop()
                                            transition.clipProgress.stop()
                                            transition.translation.snapTo(settled)
                                            transition.scale.snapTo(1f + (0.85f - 1f) * progress)
                                            transition.dragProgress = progress
                                            transition.phase = ViewerPhase.Dragging
                                        }
                                    }
                                    currentOnSwipeClose(velocity)
                                } else {
                                    scope.launch {
                                        transition.mutex.withLock {
                                            transition.translation.snapTo(settled)
                                            transition.scale.snapTo(1f + (0.85f - 1f) * progress)
                                            transition.dragProgress = progress
                                            springBackFromDrag(velocity, h)
                                        }
                                    }
                                }
                            }
                        } else if (abs(totalX) > slop && abs(totalX) > abs(totalY)) {
                            mode = 2
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = item.name,
            imageLoader = imageLoader,
            contentScale = ContentScale.Fit,
            onSuccess = { success ->
                val iw = success.result.image.width
                val ih = success.result.image.height
                if (iw > 0 && ih > 0) {
                    val actual = iw.toFloat() / ih.toFloat()
                    if (abs(actual - imageAspect) > 0.0001f) imageAspect = actual
                }
                onContentReadyState.value()
            },
            onError = { onContentReadyState.value() },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val w = size.width
                    val h = size.height
                    if (w > 0f && h > 0f) {
                        val aspect = imageAspect
                        // Base fit is always the full-screen fit; the target rect incorporates
                        // the chrome band and the info sheet so only the image scales/moves.
                        val baseFit = photoFitRect(w, h, aspect, bandTopPx, bottomChromePx, 0f, 0f)
                        val targetFit = photoFitRect(
                            w, h, aspect, bandTopPx, bottomChromePx,
                            fitProgress(), infoProgress()
                        )
                        if (baseFit != null && targetFit != null && baseFit.width > 0f) {
                            val fitScale = targetFit.width / baseFit.width
                            scaleX = scale * fitScale
                            scaleY = scale * fitScale
                            translationX = offsetX + (targetFit.center.x - w / 2f)
                            translationY = offsetY + (targetFit.center.y - h / 2f)
                        }
                    }
                }
        )
    }
}

@Composable
private fun VideoPage(
    item: MediaItem,
    imageLoader: ImageLoader,
    autoplay: Boolean,
    isCurrent: Boolean,
    preload: Boolean,
    overlaysVisible: Boolean,
    infoOpen: Boolean,
    animations: Boolean,
    transition: ViewerTransitionState,
    handles: MutableMap<Long, VideoHandle>,
    bandTopPx: Float,
    bottomChromePx: Float,
    fitProgress: () -> Float,
    infoProgress: () -> Float,
    onToggleUi: () -> Unit,
    onDismissInfo: () -> Unit,
    onSwipeUp: () -> Unit,
    onSwipeClose: (Offset) -> Unit,
    onContentReady: () -> Unit,
    motionInfo: MotionPhotoInfo? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val onContentReadyState = rememberUpdatedState(onContentReady)
    val initialAspect = remember(item.id) {
        (cachedMediaAspect(imageLoader, item) ?: aspectOf(item)).coerceIn(0.1f, 10f)
    }
    val handle = remember(item.id) { VideoHandle(autoplay, initialAspect) }
    val aspect = handle.aspect.coerceIn(0.1f, 10f)
    val isCurrentState = rememberUpdatedState(isCurrent)
    val preloadState = rememberUpdatedState(preload)
    val autoplayState = rememberUpdatedState(autoplay)
    val infoOpenState = rememberUpdatedState(infoOpen)
    val onToggleUiState = rememberUpdatedState(onToggleUi)
    val onDismissInfoState = rememberUpdatedState(onDismissInfo)
    val onSwipeUpState = rememberUpdatedState(onSwipeUp)
    val onSwipeCloseState = rememberUpdatedState(onSwipeClose)
    val motionInfoState = rememberUpdatedState(motionInfo)

    DisposableEffect(item.id) {
        handles[item.id] = handle
        onDispose {
            handles.remove(item.id)
            handle.release()
            handle.textureView = null
            handle.surfaceTexture = null
        }
    }

    LaunchedEffect(isCurrent, preload, motionInfo) {
        if (preload) {
            if (handle.surfaceTexture != null) {
                handle.prepare(context, item, isCurrent && autoplayState.value, motionInfo)
            }
        } else {
            handle.release()
        }
    }

    LaunchedEffect(isCurrent, handle.prepared, autoplay) {
        if (isCurrent && handle.prepared && autoplay && !handle.autoStarted) {
            handle.play()
        }
        if (!isCurrent) {
            // Keep the outgoing player prepared and its last frame visible while it slides
            // off-screen; only far-away pages are released by the effect above.
            handle.pause(resetAutoStart = true)
        }
    }

    LaunchedEffect(isCurrent, handle.prepared) {
        if (!isCurrent) return@LaunchedEffect
        while (true) {
            handle.player?.let { mp ->
                val pos = runCatching { mp.currentPosition }.getOrDefault(handle.positionMs)
                if (pos != handle.positionMs) handle.positionMs = pos
                val playing = runCatching { mp.isPlaying }.getOrDefault(handle.playing)
                if (playing != handle.playing) handle.playing = playing
            }
            delay(200)
        }
    }

    LaunchedEffect(isCurrent, transition.phase) {
        if (!isCurrent) return@LaunchedEffect
        when (transition.phase) {
            ViewerPhase.Dragging, ViewerPhase.Closing -> handle.pause(resetAutoStart = false)
            ViewerPhase.Open -> {
                if (handle.prepared && autoplayState.value && !handle.playing) handle.play()
            }
            else -> Unit
        }
    }

    suspend fun springBackFromDrag(velocity: Offset, heightPx: Float) {
        if (transition.phase != ViewerPhase.Dragging && transition.phase != ViewerPhase.Settling) return
        transition.phase = ViewerPhase.Settling
        if (!animations) {
            transition.translation.snapTo(Offset.Zero)
            transition.scale.snapTo(1f)
            transition.dragProgress = 0f
            transition.phase = ViewerPhase.Open
            return
        }
        val v = velocity
        coroutineScope {
            launch {
                transition.translation.animateTo(
                    targetValue = Offset.Zero,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 300f),
                    initialVelocity = v
                ) {
                    transition.dragProgress = transition.progressFor(transition.translation.value.y, heightPx)
                }
            }
            launch {
                transition.scale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 300f)
                )
            }
        }
        transition.translation.snapTo(Offset.Zero)
        transition.scale.snapTo(1f)
        transition.dragProgress = 0f
        transition.phase = ViewerPhase.Open
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .tap(role = null) {
                if (infoOpenState.value) onDismissInfoState.value() else onToggleUiState.value()
            }
            .pointerInput(item.id, animations) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (infoOpenState.value) {
                        val slop = viewConfiguration.touchSlop
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        var totalX = 0f
                        var totalY = 0f
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            tracker.addPosition(change.uptimeMillis, change.position)
                            if (!change.pressed) break
                            totalX += change.position.x - change.previousPosition.x
                            totalY += change.position.y - change.previousPosition.y
                        }
                        val velocity = tracker.calculateVelocity()
                        val dragged = totalY > slop * 2f && abs(totalY) > abs(totalX)
                        val flung = velocity.y > 700f && abs(velocity.y) > abs(velocity.x) && totalY > 0f
                        if (dragged || flung) onDismissInfoState.value()
                        return@awaitEachGesture
                    }

                    val phaseNow = transition.phase
                    if (phaseNow != ViewerPhase.Open && phaseNow != ViewerPhase.Settling) return@awaitEachGesture
                    val slop = viewConfiguration.touchSlop
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val flingThreshold = 1200.dp.toPx()
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var totalX = 0f
                    var totalY = 0f
                    var mode = 0 // 0 undecided, 1 vertical drag dismiss, 2 horizontal pager, 3 swipe up Info
                    while (mode == 0) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        tracker.addPosition(change.uptimeMillis, change.position)
                        if (!change.pressed) break
                        totalX += change.position.x - change.previousPosition.x
                        totalY += change.position.y - change.previousPosition.y
                        if (abs(totalY) > slop && abs(totalY) > abs(totalX)) {
                            change.consume()
                            if (totalY < 0f) {
                                mode = 3
                                var upY = totalY
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    tracker.addPosition(ch.uptimeMillis, ch.position)
                                    if (!ch.pressed) break
                                    if (ev.changes.count { it.pressed } > 1) break
                                    upY += ch.position.y - ch.previousPosition.y
                                    ch.consume()
                                }
                                val tracked = tracker.calculateVelocity()
                                if (upY < -h * 0.08f ||
                                    (tracked.y < -flingThreshold && abs(tracked.y) > abs(tracked.x))
                                ) {
                                    onSwipeUpState.value()
                                }
                            } else {
                                mode = 1
                                val base = transition.translation.value
                                var offset = Offset(base.x + totalX, base.y + totalY)
                                fun push(raw: Offset) {
                                    val clamped = Offset(raw.x, raw.y.coerceAtLeast(0f))
                                    val progress = transition.progressFor(clamped.y, h)
                                    scope.launch {
                                        transition.mutex.withLock {
                                            transition.translation.stop()
                                            transition.scale.stop()
                                            transition.clipProgress.stop()
                                            transition.phase = ViewerPhase.Dragging
                                            transition.translation.snapTo(clamped)
                                            transition.scale.snapTo(1f + (0.85f - 1f) * progress)
                                            transition.dragProgress = progress
                                        }
                                    }
                                }
                                push(offset)
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    tracker.addPosition(ch.uptimeMillis, ch.position)
                                    if (!ch.pressed) break
                                    if (ev.changes.count { it.pressed } > 1) break
                                    offset += Offset(
                                        ch.position.x - ch.previousPosition.x,
                                        ch.position.y - ch.previousPosition.y
                                    )
                                    push(offset)
                                    ch.consume()
                                }
                                val tracked = tracker.calculateVelocity()
                                val velocity = Offset(tracked.x, tracked.y)
                                val settled = Offset(offset.x, offset.y.coerceAtLeast(0f))
                                val progress = transition.progressFor(settled.y, h)
                                if (settled.y > 0f && (progress > 0.25f || velocity.y > flingThreshold)) {
                                    scope.launch {
                                        transition.mutex.withLock {
                                            transition.translation.stop()
                                            transition.scale.stop()
                                            transition.clipProgress.stop()
                                            transition.translation.snapTo(settled)
                                            transition.scale.snapTo(1f + (0.85f - 1f) * progress)
                                            transition.dragProgress = progress
                                            transition.phase = ViewerPhase.Dragging
                                        }
                                    }
                                    onSwipeCloseState.value(velocity)
                                } else {
                                    scope.launch {
                                        transition.mutex.withLock {
                                            transition.translation.snapTo(settled)
                                            transition.scale.snapTo(1f + (0.85f - 1f) * progress)
                                            transition.dragProgress = progress
                                            springBackFromDrag(velocity, h)
                                        }
                                    }
                                }
                            }
                        } else if (abs(totalX) > slop && abs(totalX) > abs(totalY)) {
                            mode = 2
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // The TextureView itself is always laid out at the video's own aspect ratio (never stretched
        // to fill the screen) and the layer transform is uniform, so the video can never skew.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val w = size.width
                    val h = size.height
                    if (w > 0f && h > 0f) {
                        val baseFit = photoFitRect(w, h, aspect, bandTopPx, bottomChromePx, 0f, 0f)
                        val targetFit = photoFitRect(
                            w, h, aspect, bandTopPx, bottomChromePx,
                            fitProgress(), infoProgress()
                        )
                        if (targetFit != null && baseFit != null && baseFit.width > 0f) {
                            val s = targetFit.width / baseFit.width
                            scaleX = s
                            scaleY = s
                            translationX = targetFit.center.x - w / 2f
                            translationY = targetFit.center.y - h / 2f
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layout { measurable, constraints ->
                        val cw = constraints.maxWidth
                        val ch = constraints.maxHeight
                        val fit = photoFitRect(cw.toFloat(), ch.toFloat(), aspect, 0f, 0f, 0f, 0f)
                        if (cw <= 0 || ch <= 0 || fit == null) {
                            val placeable = measurable.measure(constraints)
                            layout(cw, ch) { placeable.place(0, 0) }
                        } else {
                            val pw = fit.width.roundToInt().coerceAtLeast(1)
                            val ph = fit.height.roundToInt().coerceAtLeast(1)
                            val placeable = measurable.measure(Constraints.fixed(pw, ph))
                            layout(cw, ch) {
                                placeable.place((cw - pw) / 2, (ch - ph) / 2)
                            }
                        }
                    }
            ) {
                val posterRequest = remember(item.id, item.uri) {
                    ImageRequest.Builder(context)
                        .data(if (item.uri.scheme == "file") java.io.File(item.uri.path ?: "") else item.uri)
                        .size(THUMB_PX)
                        .memoryCacheKey(mediaMemoryKey(item))
                        .build()
                }
                // Keep the cached thumbnail behind the TextureView so switching to a video shows
                // its frame immediately while MediaPlayer prepares.
                AsyncImage(
                    model = posterRequest,
                    contentDescription = null,
                    imageLoader = imageLoader,
                    contentScale = ContentScale.Crop,
                    onSuccess = { if (isCurrentState.value) onContentReadyState.value() },
                    onError = { if (isCurrentState.value) onContentReadyState.value() },
                    modifier = Modifier.fillMaxSize()
                )
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                    handle.textureView = this@apply
                                    handle.surfaceTexture = st
                                    if (preloadState.value) {
                                        scope.launch {
                                            handle.prepare(
                                                ctx,
                                                item,
                                                isCurrentState.value && autoplayState.value,
                                                motionInfoState.value
                                            )
                                        }
                                    }
                                }

                                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit

                                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                    handle.release()
                                    handle.surfaceTexture = null
                                    return true
                                }

                                override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = {
                        handle.release()
                    }
                )
            }
        }
    }
}

@Composable
private fun BoxScope.InfoPanel(
    item: MediaItem,
    open: Boolean,
    onDismiss: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val animations = LocalAnimationsEnabled.current
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val settle = remember { Animatable(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var closing by remember { mutableStateOf(false) }
    val closeThreshold = with(density) { 84.dp.toPx() }
    val flingThreshold = with(density) { 900.dp.toPx() }
    var info by remember(item.id) { mutableStateOf<PhotoInfo?>(null) }
    LaunchedEffect(item.id) {
        info = withContext(Dispatchers.IO) { runCatching { loadPhotoInfo(context, item) }.getOrNull() }
    }
    LaunchedEffect(item.id, open) {
        if (open) {
            settle.snapTo(0f)
            dragY = 0f
            closing = false
            scrollState.scrollTo(0)
        }
    }
    fun springBack() {
        if (!animations) {
            dragY = 0f
            return
        }
        scope.launch {
            settle.snapTo(dragY)
            settle.animateTo(0f, appSpringSpec(true)) { dragY = settle.value }
            dragY = 0f
        }
    }
    fun closePanel() {
        if (closing) return
        closing = true
        // The parent's info progress slides the whole sheet down from here; dragging a bit
        // first keeps the motion continuous with the finger.
        onDismiss()
    }
    val atTop = { !scrollState.canScrollBackward }
    val nested = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && dragY > 0f) {
                    scope.launch { settle.stop() }
                    val consumed = available.y.coerceAtLeast(-dragY)
                    dragY = (dragY + consumed).coerceAtLeast(0f)
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (available.y > 0f && atTop() && !closing) {
                    scope.launch { settle.stop() }
                    dragY += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }
        }
    }
    val loaded = info
    Column(
        modifier = modifier
            .background(Color.Black)
            .graphicsLayer { translationY = dragY }
            .nestedScroll(nested)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        tracker.addPosition(change.uptimeMillis, change.position)
                        if (!change.pressed) break
                    }
                    val vy = tracker.calculateVelocity().y
                    if (closing) return@awaitEachGesture
                    val pullingDown = dragY > 0f
                    if (pullingDown || (atTop() && vy > flingThreshold)) {
                        val dismiss = dragY > closeThreshold || vy > flingThreshold
                        if (dismiss) closePanel() else springBack()
                    }
                }
            }
            .verticalScroll(scrollState)
            .padding(horizontal = 22.dp)
            .padding(top = 18.dp, bottom = navBottomPadding() + 84.dp)
    ) {
        Text(
            text = formatInfoDate(item.dateMillis),
            color = Color.White,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 25.sp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = item.name,
            color = Color.White,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = loaded?.gps ?: "No location information",
            color = MutedText,
            fontSize = 13.5.sp,
            lineHeight = 19.sp
        )

        InfoDivider()

        Text(
            text = loaded?.cameraTitle ?: "No camera information",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        if (loaded?.cameraDetails != null) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = loaded.cameraDetails.orEmpty(),
                color = MutedText,
                fontSize = 13.5.sp,
                lineHeight = 19.sp
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = loaded?.resolutionLine ?: "${item.width} × ${item.height} | ${formatSize(item.size)}",
            color = MutedText,
            fontSize = 13.5.sp,
            lineHeight = 19.sp
        )

        InfoDivider()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(
                id = Icons.folder,
                modifier = Modifier.size(19.dp),
                tint = Color.White
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = shortenPath(item.path),
                color = Color.White,
                fontSize = 14.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            AppIcon(
                id = Icons.chevronRight,
                modifier = Modifier.size(17.dp),
                tint = MutedText
            )
        }

        InfoDivider()

        val bucket = item.bucket
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .pressTap(role = Role.Button) {
                    if (bucket.isNotBlank()) onOpenAlbum(bucket)
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(
                id = Icons.albums,
                modifier = Modifier.size(19.dp),
                tint = Color.White
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = MutedText)) { append("From \"") }
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) { append(bucket) }
                    withStyle(SpanStyle(color = MutedText)) { append("\" album") }
                },
                fontSize = 14.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            AppIcon(
                id = Icons.chevronRight,
                modifier = Modifier.size(17.dp),
                tint = MutedText
            )
        }
    }
}

@Composable
private fun InfoDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .height(1.dp)
            .background(Color.White.copy(alpha = 0.1f))
    )
}

/** Area where a fitted (ContentScale.Fit) image is drawn inside the full-screen viewer. */
private fun fitRectFor(container: IntSize, aspect: Float): Rect? {
    if (container.width <= 0 || container.height <= 0 || aspect <= 0f) return null
    val cw = container.width.toFloat()
    val ch = container.height.toFloat()
    return if (cw / ch > aspect) {
        val h = ch
        val w = h * aspect
        val left = (cw - w) / 2f
        Rect(left, 0f, left + w, h)
    } else {
        val w = cw
        val h = w / aspect
        val top = (ch - h) / 2f
        Rect(0f, top, w, top + h)
    }
}

/** Actual decoded (EXIF-oriented) aspect from the shared thumbnail memory cache, if present. */
private fun cachedMediaAspect(imageLoader: ImageLoader, item: MediaItem): Float? {
    val image = imageLoader.memoryCache?.get(MemoryCache.Key(mediaMemoryKey(item)))?.image
        ?: return null
    if (image.width <= 0 || image.height <= 0) return null
    return image.width.toFloat() / image.height.toFloat()
}

private fun aspectOf(item: MediaItem): Float =
    if (item.width > 0 && item.height > 0) item.width.toFloat() / item.height.toFloat() else 1f

/**
 * Animated photo viewport: full screen when progress is 0, header-to-filmstrip band at 1.
 * The info sheet (55% high) further shrinks the viewport to the top 45% of the screen so the
 * photo/video itself scales down while the rest of the viewer stays put.
 */
private fun photoContainerRect(
    w: Float,
    h: Float,
    bandTopPx: Float,
    bottomChromePx: Float,
    progress: Float,
    infoProgress: Float = 0f
): Rect {
    val p = progress.coerceIn(0f, 1f)
    val info = infoProgress.coerceIn(0f, 1f)
    val top = bandTopPx * p
    val chromeBottom = h - bottomChromePx * p
    val sheetTop = h * (1f - INFO_PANEL_HEIGHT_FRACTION)
    val bottom = (chromeBottom + (sheetTop - chromeBottom) * info).coerceAtLeast(top + 1f)
    return Rect(0f, top, w, bottom)
}

/** Aspect-fit rect of a photo inside the animated photo viewport. */
private fun photoFitRect(
    w: Float,
    h: Float,
    aspect: Float,
    bandTopPx: Float,
    bottomChromePx: Float,
    fitProgress: Float,
    infoProgress: Float = 0f
): Rect? {
    if (w <= 0f || h <= 0f || aspect <= 0f) return null
    val container = photoContainerRect(w, h, bandTopPx, bottomChromePx, fitProgress, infoProgress)
    val cw = container.width
    val ch = container.height
    if (cw <= 0f || ch <= 0f) return null
    return if (cw / ch > aspect) {
        val hh = ch
        val ww = hh * aspect
        val left = container.left + (cw - ww) / 2f
        Rect(left, container.top, left + ww, container.bottom)
    } else {
        val ww = cw
        val hh = ww / aspect
        val top = container.top + (ch - hh) / 2f
        Rect(container.left, top, container.right, top + hh)
    }
}

private fun transformRectAboutPivot(
    rect: Rect,
    pivot: Offset,
    scale: Float,
    translation: Offset
): Rect = Rect(
    pivot.x + (rect.left - pivot.x) * scale + translation.x,
    pivot.y + (rect.top - pivot.y) * scale + translation.y,
    pivot.x + (rect.right - pivot.x) * scale + translation.x,
    pivot.y + (rect.bottom - pivot.y) * scale + translation.y
)

private fun lerpRect(a: Rect, b: Rect, t: Float): Rect = Rect(
    a.left + (b.left - a.left) * t,
    a.top + (b.top - a.top) * t,
    a.right + (b.right - a.right) * t,
    a.bottom + (b.bottom - a.bottom) * t
)

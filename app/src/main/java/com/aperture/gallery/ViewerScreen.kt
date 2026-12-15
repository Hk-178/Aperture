package com.aperture.gallery

import android.graphics.Color as AndroidColor
import android.media.MediaPlayer
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

private enum class AlbumAction { MOVE, COPY }

private class VideoHandle(initialMuted: Boolean) {
    var videoView by mutableStateOf<VideoView?>(null)
    var player by mutableStateOf<MediaPlayer?>(null)
    var prepared by mutableStateOf(false)
    var playing by mutableStateOf(false)
    var positionMs by mutableIntStateOf(0)
    var durationMs by mutableIntStateOf(0)
    var speed by mutableFloatStateOf(1f)
    var muted by mutableStateOf(initialMuted)
    var autoStarted by mutableStateOf(false)

    fun play() {
        videoView?.start()
        playing = true
        autoStarted = true
    }

    fun pause() {
        videoView?.pause()
        playing = false
    }

    fun toggle() {
        if (playing) pause() else play()
    }

    fun seekTo(ms: Int) {
        val target = ms.coerceIn(0, durationMs.coerceAtLeast(1))
        videoView?.seekTo(target)
        positionMs = target
    }

    fun changeSpeed(value: Float) {
        speed = value
        val mp = player ?: return
        runCatching { mp.playbackParams = mp.playbackParams.setSpeed(value) }
    }

    fun changeMuted(value: Boolean) {
        muted = value
        val vol = if (value) 0f else 1f
        runCatching { player?.setVolume(vol, vol) }
    }
}

@Composable
fun ViewerScreen(
    items: List<MediaItem>,
    startId: Long,
    origin: Rect?,
    state: GalleryState,
    imageLoader: ImageLoader,
    albumNames: List<String>,
    onClose: () -> Unit,
    onMoveToAlbum: (MediaItem, String) -> Unit,
    onCopyToAlbum: (MediaItem, String) -> Unit,
    onRename: (MediaItem, String) -> Unit,
    onSetAs: (MediaItem) -> Unit,
    onSetContactAvatar: (MediaItem) -> Unit,
    onConvertPdf: (MediaItem) -> Unit,
    onSetWallpaper: (MediaItem) -> Unit,
    onConvertCompatible: (MediaItem) -> Unit,
    onCaptureFrame: (MediaItem, Long) -> Unit,
    onLens: (MediaItem) -> Unit,
    onEdit: (MediaItem) -> Unit,
    onShare: (MediaItem) -> Unit,
    onTrash: (List<MediaItem>) -> Unit
) {
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        Box(modifier = Modifier.fillMaxSize().background(PureBlack))
        return
    }

    val animations = LocalAnimationsEnabled.current
    val scope = rememberCoroutineScope()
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
    val currentItem = items.getOrNull(pagerState.currentPage) ?: items.first()

    var uiVisible by remember { mutableStateOf(true) }
    var isZoomed by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var infoOpen by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var albumDialog by remember { mutableStateOf<AlbumAction?>(null) }
    var speedOpen by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    var swipeProgress by remember { mutableFloatStateOf(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val videoHandles = remember { mutableStateMapOf<Long, VideoHandle>() }
    val currentVideoHandle = if (currentItem.isVideo) videoHandles[currentItem.id] else null

    val openProgress = remember { Animatable(if (animations && origin != null) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (animations && origin != null) openProgress.animateTo(1f, appSpringSpec(true))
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

    fun requestClose() {
        if (closing) return
        closing = true
        uiVisible = false
        if (animations && origin != null) {
            swipeProgress = 0f
            scope.launch {
                openProgress.animateTo(0f, appSpringSpec(true))
                onClose()
            }
        } else {
            onClose()
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        isZoomed = false
        swipeProgress = 0f
        speedOpen = false
        menuOpen = false
    }

    BackHandler(enabled = true) {
        when {
            menuOpen -> menuOpen = false
            speedOpen -> speedOpen = false
            infoOpen -> infoOpen = false
            renameOpen -> renameOpen = false
            albumDialog != null -> albumDialog = null
            else -> requestClose()
        }
    }

    CompositionLocalProvider(LocalPalette provides DarkPalette) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = (openProgress.value * (1f - swipeProgress.coerceIn(0f, 1f) * 0.92f)).coerceIn(0f, 1f)))
        ) {
            val backdrop = rememberLayerBackdrop {
                drawRect(Color.Black)
                drawContent()
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { containerSize = it.size }
                        .graphicsLayer {
                            val o = origin
                            val k = 1f - openProgress.value
                            var tx = 0f
                            var ty = 0f
                            if (o != null && k > 0f && containerSize.width > 0 && containerSize.height > 0) {
                                scaleX = 1f + (o.width / containerSize.width - 1f) * k
                                scaleY = 1f + (o.height / containerSize.height - 1f) * k
                                tx = (o.center.x - containerSize.width / 2f) * k
                                ty = (o.center.y - containerSize.height / 2f) * k
                            }
                            translationX = tx + edgeBouncePx
                            translationY = ty
                        }
                        .pointerInput(Unit) {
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
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        beyondViewportPageCount = 1,
                        pageSpacing = 12.dp,
                        userScrollEnabled = !isZoomed,
                        overscrollEffect = null
                    ) { page ->
                        val item = items.getOrNull(page) ?: return@HorizontalPager
                        val isCurrent = page == pagerState.currentPage
                        key(item.id) {
                            if (item.isVideo) {
                                VideoPage(
                                    item = item,
                                    autoplay = state.autoplayMuted,
                                    isCurrent = isCurrent,
                                    overlaysVisible = uiVisible,
                                    handles = videoHandles,
                                    onToggleUi = { uiVisible = !uiVisible }
                                )
                            } else {
                                ZoomableImagePage(
                                    item = item,
                                    imageLoader = imageLoader,
                                    isCurrent = isCurrent,
                                    animations = animations,
                                    onZoomChanged = { zoomed -> if (isCurrent) isZoomed = zoomed },
                                    onTap = { uiVisible = !uiVisible },
                                    onSwipeProgress = { progress ->
                                        if (isCurrent) swipeProgress = progress
                                    },
                                    onSwipeClose = { requestClose() }
                                )
                            }
                        }
                    }
                }
            }

            val enterSpec = if (animations) fadeIn(androidx.compose.animation.core.tween(200)) else fadeIn(androidx.compose.animation.core.tween(0))
            val exitSpec = if (animations) fadeOut(androidx.compose.animation.core.tween(200)) else fadeOut(androidx.compose.animation.core.tween(0))
            AnimatedVisibility(
                visible = uiVisible,
                enter = enterSpec,
                exit = exitSpec,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = (1f - swipeProgress * 1.6f).coerceIn(0f, 1f) }
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(statusTop + 142.dp)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.8f),
                                    0.62f to Color.Black.copy(alpha = 0.34f),
                                    1f to Color.Transparent
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(navBottom + 300.dp)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.48f to Color.Black.copy(alpha = 0.5f),
                                    1f to Color.Black.copy(alpha = 0.92f)
                                )
                            )
                    )

                    ViewerTopBar(
                        backdrop = backdrop,
                        statusTop = statusTop,
                        item = currentItem,
                        today = today,
                        onBack = { requestClose() },
                        onMenu = { menuOpen = true },
                        onCapture = if (currentItem.isVideo) {
                            { onCaptureFrame(currentItem, (currentVideoHandle?.positionMs ?: 0).toLong()) }
                        } else null,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    ) {
                        if (!currentItem.isVideo) {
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
                                    OverlayChip(text = "Google Lens", onClick = { onLens(currentItem) })
                                }
                            }
                        } else if (currentVideoHandle != null) {
                            VideoControls(
                                handle = currentVideoHandle,
                                backdrop = backdrop,
                                onSpeedClick = { speedOpen = true },
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                            )
                        }
                        Filmstrip(
                            backdrop = backdrop,
                            items = items,
                            imageLoader = imageLoader,
                            pagerState = pagerState,
                            videoProgress = if (currentItem.isVideo) {
                                currentVideoHandle?.let { handle ->
                                    if (handle.durationMs > 0) {
                                        (handle.positionMs.toFloat() / handle.durationMs).coerceIn(0f, 1f)
                                    } else 0f
                                }
                            } else null,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        ViewerBottomBar(
                            backdrop = backdrop,
                            item = currentItem,
                            onShare = { onShare(currentItem) },
                            onFavourite = { state.toggleFavourite(currentItem) },
                            onEdit = { onEdit(currentItem) },
                            onDelete = { onTrash(listOf(currentItem)) },
                            onInfo = { infoOpen = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
                        )
                    }
                }
            }

            if (menuOpen) {
                val hidden = currentItem.id in state.hiddenIds
                val privateEntry = MenuEntry(
                    label = if (hidden) "Remove from private" else "Set as private",
                    onClick = {
                        if (hidden) {
                            state.unhide(currentItem.id)
                        } else {
                            state.hide(currentItem.id)
                            requestClose()
                        }
                    }
                )
                val entries = buildList {
                    if (!currentItem.isVideo) {
                        add(MenuEntry(label = "Move to album") { albumDialog = AlbumAction.MOVE })
                        add(MenuEntry(label = "Copy to album") { albumDialog = AlbumAction.COPY })
                        add(MenuEntry(label = "Rename") { renameOpen = true })
                        add(MenuEntry(label = "Convert to PDF") { onConvertPdf(currentItem) })
                        add(MenuEntry(label = "Set as wallpaper") { onSetWallpaper(currentItem) })
                        add(MenuEntry(label = "Set as contact avatar") { onSetContactAvatar(currentItem) })
                        add(privateEntry)
                        if (currentItem.isCompatibleCandidate) {
                            add(MenuEntry(label = "Convert to compatible format") { onConvertCompatible(currentItem) })
                        }
                    } else {
                        add(MenuEntry(label = "Move to album") { albumDialog = AlbumAction.MOVE })
                        add(MenuEntry(label = "Copy to album") { albumDialog = AlbumAction.COPY })
                        add(MenuEntry(label = "Rename") { renameOpen = true })
                        add(MenuEntry(label = "Set as wallpaper") { onSetWallpaper(currentItem) })
                        add(privateEntry)
                    }
                }
                GlassMenu(
                    backdrop = backdrop,
                    entries = entries,
                    onDismiss = { menuOpen = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = statusTop + 68.dp, end = 16.dp),
                    width = 300.dp,
                    rowHeight = 52.dp,
                    corner = 28.dp,
                    origin = TransformOrigin(1f, 0f)
                )
            }

            if (speedOpen && currentVideoHandle != null) {
                val speeds = listOf(2f, 1.5f, 1f, 0.5f, 0.25f)
                GlassMenu(
                    backdrop = backdrop,
                    entries = speeds.map { value ->
                        MenuEntry(
                            label = speedLabel(value),
                            checked = abs(currentVideoHandle.speed - value) < 0.01f,
                            onClick = { currentVideoHandle.changeSpeed(value) }
                        )
                    },
                    onDismiss = { speedOpen = false },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = navBottom + 214.dp),
                    width = 170.dp,
                    rowHeight = 48.dp,
                    corner = 26.dp,
                    origin = TransformOrigin(1f, 1f)
                )
            }

            if (infoOpen) {
                InfoSheet(
                    backdrop = backdrop,
                    item = currentItem,
                    onDismiss = { infoOpen = false }
                )
            }

            if (renameOpen) {
                var name by remember(currentItem.id) { mutableStateOf(currentItem.name) }
                GlassDialog(
                    backdrop = backdrop,
                    onDismiss = { renameOpen = false }
                ) {
                    Text(
                        text = "Rename",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(14.dp))
                    DarkInputField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = "File name"
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassPillButton(
                            text = "Cancel",
                            backdrop = backdrop,
                            onClick = { renameOpen = false },
                            primary = false
                        )
                        Spacer(Modifier.width(10.dp))
                        GlassPillButton(
                            text = "Rename",
                            backdrop = backdrop,
                            enabled = name.isNotBlank(),
                            onClick = {
                                if (name.isNotBlank()) {
                                    onRename(currentItem, name)
                                    renameOpen = false
                                }
                            }
                        )
                    }
                }
            }

            if (albumDialog != null) {
                val action = albumDialog ?: AlbumAction.MOVE
                var newAlbum by remember(action) { mutableStateOf("") }
                val listScroll = rememberScrollState()
                val choose: (String) -> Unit = { album ->
                    if (action == AlbumAction.MOVE) onMoveToAlbum(currentItem, album)
                    else onCopyToAlbum(currentItem, album)
                    albumDialog = null
                }
                GlassDialog(
                    backdrop = backdrop,
                    onDismiss = { albumDialog = null }
                ) {
                    Text(
                        text = if (action == AlbumAction.MOVE) "Move to album" else "Copy to album",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = currentItem.name,
                        color = MutedText,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(14.dp))
                    if (albumNames.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 210.dp)
                                .verticalScroll(listScroll),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            albumNames.forEach { album ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .pressTap(role = Role.Button) { choose(album) }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Glyph(
                                        id = R.drawable.ic_folder,
                                        modifier = Modifier.size(18.dp),
                                        tint = Color.White.copy(alpha = 0.8f)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = album,
                                        color = Color.White,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    } else {
                        Text(
                            text = "No albums yet. Type a name to make one.",
                            color = MutedText,
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    DarkInputField(
                        value = newAlbum,
                        onValueChange = { newAlbum = it },
                        placeholder = "New album name"
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassPillButton(
                            text = "Cancel",
                            backdrop = backdrop,
                            onClick = { albumDialog = null },
                            primary = false
                        )
                        Spacer(Modifier.width(10.dp))
                        GlassPillButton(
                            text = if (action == AlbumAction.MOVE) "Move" else "Copy",
                            backdrop = backdrop,
                            enabled = newAlbum.isNotBlank(),
                            onClick = {
                                if (newAlbum.isNotBlank()) choose(newAlbum)
                            }
                        )
                    }
                }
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
            fontWeight = FontWeight.SemiBold,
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
    onCapture: (() -> Unit)?,
    modifier: Modifier = Modifier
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
            icon = R.drawable.ic_back,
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
                icon = R.drawable.ic_camera,
                contentDescription = "Save current frame",
                onClick = onCapture,
                tint = Color.White
            )
            Spacer(Modifier.width(8.dp))
        }
        GlassCircleButton(
            backdrop = backdrop,
            icon = R.drawable.ic_more,
            contentDescription = "More options",
            onClick = onMenu,
            tint = Color.White
        )
    }
}

@Composable
private fun VideoControls(
    handle: VideoHandle,
    backdrop: Backdrop,
    onSpeedClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .glass(
                backdrop = backdrop,
                shape = shape,
                tint = Color(0x66000000),
                blurRadius = 14.dp,
                lensHeight = 8.dp,
                lensAmount = 18.dp
            )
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
            Glyph(
                id = if (handle.playing) R.drawable.ic_pause else R.drawable.ic_play,
                modifier = Modifier.size(18.dp),
                tint = Color.White,
                contentDescription = if (handle.playing) "Pause" else "Play"
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = formatDuration(handle.positionMs.toLong()),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Text(
            text = " / ",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp,
            maxLines = 1
        )
        Text(
            text = formatDuration(handle.durationMs.toLong()),
            color = Color.White.copy(alpha = 0.58f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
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
            Glyph(
                id = if (handle.muted) R.drawable.ic_mute else R.drawable.ic_volume,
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
    val durationState = rememberUpdatedState(handle.durationMs)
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

@Composable
private fun Filmstrip(
    backdrop: Backdrop,
    items: List<MediaItem>,
    imageLoader: ImageLoader,
    pagerState: androidx.compose.foundation.pager.PagerState,
    videoProgress: Float?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stripState = rememberLazyListState()
    var touching by remember { mutableStateOf(false) }
    var centerCoordinate by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(stripState, pagerState.currentPage, touching) {
        if (touching) return@LaunchedEffect
        snapshotFlow {
            stripState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == pagerState.currentPage }
                ?.let { it.offset + it.size / 2f }
        }.collect { value ->
            if (value != null) centerCoordinate = value
        }
    }

    LaunchedEffect(stripState, items.size) {
        snapshotFlow {
            Triple(touching, stripState.firstVisibleItemIndex, stripState.firstVisibleItemScrollOffset)
        }.collect { (isTouching, _, _) ->
            if (isTouching) {
                val info = stripState.layoutInfo
                if (info.visibleItemsInfo.isNotEmpty() && info.viewportSize.width > 0) {
                    val center = centerCoordinate ?: (info.viewportSize.width / 2f)
                    val nearest = info.visibleItemsInfo.minByOrNull {
                        abs((it.offset + it.size / 2f) - center)
                    }
                    if (nearest != null &&
                        nearest.index in items.indices &&
                        nearest.index != pagerState.currentPage
                    ) {
                        pagerState.scrollToPage(nearest.index)
                    }
                }
            }
        }
    }

    val stripShape = RoundedCornerShape(50)
    BoxWithConstraints(
        modifier = modifier
            .padding(horizontal = 14.dp)
            .height(76.dp)
            .glass(
                backdrop = backdrop,
                shape = stripShape,
                tint = Color(0x66000000),
                blurRadius = 16.dp,
                lensHeight = 10.dp,
                lensAmount = 20.dp
            )
            .clip(stripShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    touching = true
                    try {
                        var pressed = true
                        while (pressed) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            pressed = event.changes.any { it.pressed }
                        }
                    } finally {
                        touching = false
                    }
                }
            }
    ) {
        val sidePadding = ((maxWidth - 64.dp) / 2).coerceAtLeast(12.dp)

        LaunchedEffect(pagerState.currentPage, items.size, touching, sidePadding) {
            if (items.isEmpty() || touching) return@LaunchedEffect
            val page = pagerState.currentPage.coerceIn(0, items.lastIndex)
            withFrameNanos { }
            stripState.animateScrollToItem(page, 0)
        }

        LazyRow(
            state = stripState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = sidePadding),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                val current = index == pagerState.currentPage
                val thumbSize by animateDpAsState(
                    targetValue = if (current) 64.dp else 48.dp,
                    animationSpec = appSpringDp(),
                    label = "filmstrip-size"
                )
                val thumbShape = RoundedCornerShape(12.dp)
                val request = remember(item.id, item.uri) {
                    ImageRequest.Builder(context)
                        .data(item.uri)
                        .size(128)
                        .build()
                }
                Box(
                    modifier = Modifier
                        .size(thumbSize)
                        .clip(thumbShape)
                        .background(Color(0xFF1A1A1C))
                        .border(
                            width = if (current) 2.dp else 0.dp,
                            color = Color.White.copy(alpha = 0.95f),
                            shape = thumbShape
                        )
                        .tap(role = Role.Button) {
                            scope.launch { pagerState.animateScrollToPage(index) }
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
                                .padding(4.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Glyph(
                                id = R.drawable.ic_video,
                                modifier = Modifier.size(11.dp),
                                tint = Color.White
                            )
                        }
                        if (current && videoProgress != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .offset(x = thumbSize * videoProgress.coerceIn(0f, 1f))
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(Color.White)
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
    backdrop: Backdrop,
    item: MediaItem,
    onShare: () -> Unit,
    onFavourite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassCircleButton(
            backdrop = backdrop,
            icon = R.drawable.ic_share,
            contentDescription = "Share",
            onClick = onShare,
            size = 48.dp,
            iconSize = 20.dp,
            tint = Color.White
        )
        Spacer(Modifier.width(10.dp))
        val shape = RoundedCornerShape(50)
        Row(
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .glass(
                    backdrop = backdrop,
                    shape = shape,
                    tint = GlassTint,
                    blurRadius = 14.dp,
                    lensHeight = 10.dp,
                    lensAmount = 22.dp
                )
                .clip(shape),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolbarAction(
                icon = if (item.isFavourite) R.drawable.ic_heart_fill else R.drawable.ic_heart,
                description = if (item.isFavourite) "Remove from favourites" else "Add to favourites",
                tint = if (item.isFavourite) HeartRed else Color.White,
                modifier = Modifier.weight(1f),
                onClick = onFavourite
            )
            ToolbarAction(
                icon = R.drawable.ic_edit,
                description = "Edit",
                modifier = Modifier.weight(1f),
                onClick = onEdit
            )
            ToolbarAction(
                icon = R.drawable.ic_delete,
                description = "Delete",
                modifier = Modifier.weight(1f),
                onClick = onDelete
            )
        }
        Spacer(Modifier.width(10.dp))
        GlassCircleButton(
            backdrop = backdrop,
            icon = R.drawable.ic_info,
            contentDescription = "Info",
            onClick = onInfo,
            size = 48.dp,
            iconSize = 20.dp,
            tint = Color.White
        )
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
    Box(
        modifier = modifier
            .fillMaxHeight()
            .pressTap(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Glyph(
            id = icon,
            modifier = Modifier.size(22.dp),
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
    onZoomChanged: (Boolean) -> Unit,
    onTap: () -> Unit,
    onSwipeProgress: (Float) -> Unit,
    onSwipeClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offsetX by remember(item.id) { mutableFloatStateOf(0f) }
    var offsetY by remember(item.id) { mutableFloatStateOf(0f) }
    var dragY by remember(item.id) { mutableFloatStateOf(0f) }
    val springAnim = remember(item.id) { Animatable(0f) }
    val dragAnim = remember(item.id) { Animatable(0f) }
    val currentOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnSwipeProgress by rememberUpdatedState(onSwipeProgress)
    val currentOnSwipeClose by rememberUpdatedState(onSwipeClose)
    val currentIsCurrent by rememberUpdatedState(isCurrent)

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
            dragY = 0f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(item.id, animations) {
                detectTapGestures(
                    onTap = { currentOnTap() },
                    onDoubleTap = { position ->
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
                        if (pressed >= 2 || scale > 1.01f) {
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
                            currentOnZoomChanged(currentIsCurrent && new > 1.02f)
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
                            currentOnZoomChanged(currentIsCurrent && target > 1.02f)
                        }
                    }
                }
            }
            .pointerInput(item.id, isCurrent, animations) {
                if (!isCurrent) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    var totalY = 0f
                    var totalX = 0f
                    var dragging = false
                    var active = true
                    while (active) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val dx = change.position.x - change.previousPosition.x
                        val dy = change.position.y - change.previousPosition.y
                        totalX += dx
                        totalY += dy
                        if (!dragging && scale <= 1.01f &&
                            abs(totalY) > slop && abs(totalY) > abs(totalX)
                        ) {
                            dragging = true
                        }
                        if (dragging) {
                            dragY = totalY
                            val progress = (abs(totalY) / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            currentOnSwipeProgress(progress)
                            change.consume()
                        } else if (abs(totalX) > slop && abs(totalX) > abs(totalY)) {
                            active = false
                        }
                    }
                    if (dragging) {
                        val progress = abs(dragY) / size.height.coerceAtLeast(1)
                        if (progress > 0.16f) {
                            dragY = 0f
                            currentOnSwipeProgress(0f)
                            currentOnSwipeClose()
                        } else {
                            currentOnSwipeProgress(0f)
                            if (!animations) {
                                dragY = 0f
                            } else {
                                scope.launch {
                                    dragAnim.snapTo(dragY)
                                    dragAnim.animateTo(0f, appSpringSpec(true)) { dragY = dragAnim.value }
                                    dragY = 0f
                                }
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = item.uri,
            contentDescription = item.name,
            imageLoader = imageLoader,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val shrink = 1f - (abs(dragY) / size.height.coerceAtLeast(1f)).coerceIn(0f, 1f) * 0.28f
                    scaleX = scale * shrink
                    scaleY = scale * shrink
                    translationX = offsetX
                    translationY = offsetY + dragY
                }
        )
    }
}

@Composable
private fun VideoPage(
    item: MediaItem,
    autoplay: Boolean,
    isCurrent: Boolean,
    overlaysVisible: Boolean,
    handles: MutableMap<Long, VideoHandle>,
    onToggleUi: () -> Unit
) {
    val handle = remember(item.id) { VideoHandle(autoplay) }
    DisposableEffect(item.id) {
        handles[item.id] = handle
        onDispose {
            handles.remove(item.id)
            runCatching { handle.videoView?.stopPlayback() }
        }
    }

    LaunchedEffect(isCurrent, handle.prepared, autoplay) {
        if (isCurrent && handle.prepared && autoplay && !handle.autoStarted) {
            handle.play()
        }
        if (!isCurrent && handle.playing) {
            handle.pause()
        }
    }

    LaunchedEffect(isCurrent, handle.prepared) {
        if (!isCurrent) return@LaunchedEffect
        while (true) {
            handle.videoView?.let { vv ->
                val pos = runCatching { vv.currentPosition }.getOrDefault(handle.positionMs)
                if (pos != handle.positionMs) handle.positionMs = pos
            }
            delay(80)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .tap(role = null, onClick = onToggleUi)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setBackgroundColor(AndroidColor.BLACK)
                        setVideoURI(item.uri)
                        handle.videoView = this
                        setOnPreparedListener { mp ->
                            handle.player = mp
                            mp.isLooping = true
                            handle.durationMs = mp.duration.coerceAtLeast(0)
                            handle.changeMuted(handle.muted)
                            handle.changeSpeed(handle.speed)
                            handle.prepared = true
                        }
                        setOnCompletionListener { handle.playing = false }
                        setOnErrorListener { _, _, _ ->
                            handle.playing = false
                            handle.prepared = false
                            true
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                onRelease = {
                    handle.videoView = null
                    handle.player = null
                    it.stopPlayback()
                },
                update = {}
            )
        }

        if (handle.prepared && !handle.playing && overlaysVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.52f))
                    .border(1.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                    .pressTap(role = Role.Button) { handle.play() }
                    .padding(22.dp),
                contentAlignment = Alignment.Center
            ) {
                Glyph(
                    id = R.drawable.ic_play,
                    modifier = Modifier.fillMaxSize(),
                    tint = Color.White,
                    contentDescription = "Play video"
                )
            }
        }
    }
}

@Composable
private fun BoxScope.InfoSheet(
    backdrop: Backdrop,
    item: MediaItem,
    onDismiss: () -> Unit
) {
    GlassBottomSheet(
        backdrop = backdrop,
        onDismiss = onDismiss,
        modifier = Modifier.padding(horizontal = 14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 22.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.28f))
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Details",
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            InfoRow(label = "Name", value = item.name)
            InfoRow(label = "Date", value = formatFullDate(item.dateMillis))
            InfoRow(label = "Size", value = formatSize(item.size))
            InfoRow(
                label = "Resolution",
                value = if (item.width > 0 && item.height > 0) "${item.width} × ${item.height}" else "Unknown"
            )
            InfoRow(label = "Path", value = item.path.ifBlank { "Unknown" }, last = true)
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    last: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp)
    ) {
        Text(
            text = label.uppercase(),
            color = MutedText,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            color = Color.White,
            fontSize = 14.5.sp,
            lineHeight = 19.sp
        )
        if (!last) {
            Spacer(Modifier.height(9.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.07f))
            )
        }
    }
}

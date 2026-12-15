package com.aperture.gallery

import android.graphics.Color as AndroidColor
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ViewerScreen(
    items: List<MediaItem>,
    startId: Long,
    state: GalleryState,
    imageLoader: ImageLoader,
    albumNames: List<String>,
    onClose: () -> Unit,
    onSetAs: (MediaItem) -> Unit,
    onRename: (MediaItem, String) -> Unit,
    onAddToAlbum: (MediaItem, String) -> Unit,
    onEdit: (MediaItem) -> Unit,
    onShare: (MediaItem) -> Unit,
    onTrash: (List<MediaItem>) -> Unit
) {
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        Box(modifier = Modifier.fillMaxSize().background(PureBlack))
        return
    }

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
    var addAlbumOpen by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) {
        isZoomed = false
    }

    BackHandler(enabled = true) {
        when {
            menuOpen -> menuOpen = false
            infoOpen -> infoOpen = false
            renameOpen -> renameOpen = false
            addAlbumOpen -> addAlbumOpen = false
            else -> onClose()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(PureBlack)) {
        val backdrop = rememberLayerBackdrop {
            drawRect(Color.Black)
            drawContent()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                userScrollEnabled = !isZoomed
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
                            onToggleUi = { uiVisible = !uiVisible }
                        )
                    } else {
                        ZoomableImagePage(
                            item = item,
                            imageLoader = imageLoader,
                            isCurrent = isCurrent,
                            onZoomChanged = { zoomed -> if (isCurrent) isZoomed = zoomed },
                            onTap = { uiVisible = !uiVisible }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = uiVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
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
                        .height(navBottom + 232.dp)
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
                    onBack = onClose,
                    onMenu = { menuOpen = true },
                    modifier = Modifier.align(Alignment.TopCenter)
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    Filmstrip(
                        backdrop = backdrop,
                        items = items,
                        imageLoader = imageLoader,
                        pagerState = pagerState,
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
            GlassMenu(
                backdrop = backdrop,
                entries = listOf(
                    MenuEntry(label = "Set as", onClick = { onSetAs(currentItem) }),
                    MenuEntry(label = "Rename", onClick = { renameOpen = true }),
                    MenuEntry(label = "Add to album", onClick = { addAlbumOpen = true }),
                    MenuEntry(
                        label = if (hidden) "Unhide" else "Hide",
                        onClick = {
                            if (hidden) {
                                state.unhide(currentItem.id)
                            } else {
                                state.hide(currentItem.id)
                                onClose()
                            }
                        }
                    ),
                    MenuEntry(label = "Details", onClick = { infoOpen = true })
                ),
                onDismiss = { menuOpen = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = statusTop + 68.dp, end = 16.dp),
                width = 224.dp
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

        if (addAlbumOpen) {
            var newAlbum by remember { mutableStateOf("") }
            val listScroll = rememberScrollState()
            GlassDialog(
                backdrop = backdrop,
                onDismiss = { addAlbumOpen = false }
            ) {
                Text(
                    text = "Add to album",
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
                                    .tap(role = Role.Button) {
                                        onAddToAlbum(currentItem, album)
                                        addAlbumOpen = false
                                    }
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
                        onClick = { addAlbumOpen = false },
                        primary = false
                    )
                    Spacer(Modifier.width(10.dp))
                    GlassPillButton(
                        text = "Add",
                        backdrop = backdrop,
                        enabled = newAlbum.isNotBlank(),
                        onClick = {
                            if (newAlbum.isNotBlank()) {
                                onAddToAlbum(currentItem, newAlbum)
                                addAlbumOpen = false
                            }
                        }
                    )
                }
            }
        }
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
            onClick = onBack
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
        GlassCircleButton(
            backdrop = backdrop,
            icon = R.drawable.ic_more,
            contentDescription = "More options",
            onClick = onMenu
        )
    }
}

@Composable
private fun Filmstrip(
    backdrop: Backdrop,
    items: List<MediaItem>,
    imageLoader: ImageLoader,
    pagerState: androidx.compose.foundation.pager.PagerState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stripState = rememberLazyListState()
    var touching by remember { mutableStateOf(false) }
    var centerCoordinate by remember { mutableStateOf<Float?>(null) }

    // When the strip is not being touched, the current page's thumbnail is centered.
    // Record its center in the strip's own coordinate space, so drag-to-jump needs no
    // assumptions about how content padding affects item offsets.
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
            // Let the strip layout with the current side padding, then align the page.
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
            iconSize = 20.dp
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
            iconSize = 20.dp
        )
    }
}

@Composable
private fun RowScope.ToolbarAction(
    icon: Int,
    description: String,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .tap(role = Role.Button, onClick = onClick),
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

@Composable
private fun ZoomableImagePage(
    item: MediaItem,
    imageLoader: ImageLoader,
    isCurrent: Boolean,
    onZoomChanged: (Boolean) -> Unit,
    onTap: () -> Unit
) {
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }
    val currentOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val currentOnTap by rememberUpdatedState(onTap)

    LaunchedEffect(isCurrent) {
        if (!isCurrent && scale != 1f) {
            scale = 1f
            offset = Offset.Zero
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { currentOnTap() },
                    onDoubleTap = { position ->
                        if (scale > 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                            currentOnZoomChanged(false)
                        } else {
                            val nextScale = 2.5f
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val center = Offset(w / 2f, h / 2f)
                            val raw = (position - center) * (1f - nextScale)
                            val maxX = w * (nextScale - 1f) / 2f
                            val maxY = h * (nextScale - 1f) / 2f
                            scale = nextScale
                            offset = Offset(
                                raw.x.coerceIn(-maxX, maxX),
                                raw.y.coerceIn(-maxY, maxY)
                            )
                            currentOnZoomChanged(true)
                        }
                    }
                )
            }
            .pointerInput(item.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var pressed: Int
                    do {
                        val event = awaitPointerEvent()
                        pressed = event.changes.count { it.pressed }
                        if (pressed >= 2 || scale > 1.01f) {
                            val oldScale = scale
                            val newScale = (oldScale * event.calculateZoom()).coerceIn(1f, 5f)
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val center = Offset(w / 2f, h / 2f)
                            if (newScale <= 1.001f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                val factor = newScale / oldScale
                                val moved = offset * factor + pan + (centroid - center) * (1f - factor)
                                val maxX = w * (newScale - 1f) / 2f
                                val maxY = h * (newScale - 1f) / 2f
                                scale = newScale
                                offset = Offset(
                                    moved.x.coerceIn(-maxX, maxX),
                                    moved.y.coerceIn(-maxY, maxY)
                                )
                            }
                            if (scale != oldScale) {
                                currentOnZoomChanged(isCurrent && scale > 1.02f)
                            }
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        }
                    } while (pressed > 0)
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
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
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
    onToggleUi: () -> Unit
) {
    var videoView by remember(item.id) { mutableStateOf<VideoView?>(null) }
    var prepared by remember(item.id) { mutableStateOf(false) }
    var isPlaying by remember(item.id) { mutableStateOf(false) }
    var autoStarted by remember(item.id) { mutableStateOf(false) }

    LaunchedEffect(isCurrent, prepared, autoplay) {
        val vv = videoView
        if (vv != null && prepared) {
            when {
                isCurrent && autoplay && !autoStarted -> {
                    vv.start()
                    isPlaying = true
                    autoStarted = true
                }
                !isCurrent && isPlaying -> {
                    vv.pause()
                    isPlaying = false
                }
            }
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
                    setOnPreparedListener { mp ->
                        mp.isLooping = true
                        mp.setVolume(0f, 0f)
                        prepared = true
                    }
                    setOnCompletionListener { isPlaying = false }
                    setOnErrorListener { _, _, _ ->
                        isPlaying = false
                        prepared = false
                        true
                    }
                }.also { videoView = it }
            },
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                onRelease = { it.stopPlayback() },
                update = {}
            )
        }

        if (prepared && !isPlaying && overlaysVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.52f))
                    .border(1.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                    .tap(role = Role.Button) {
                        videoView?.start()
                        isPlaying = true
                        autoStarted = true
                    }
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

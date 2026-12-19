package com.aperture.gallery

import androidx.activity.compose.BackHandler
import io.github.neoruaa.glasmio.glass.glassBackdropSource
import io.github.neoruaa.glasmio.glass.trackBackdropPosition
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.kyant.backdrop.Backdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop as GlasmioBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

@Stable
private sealed interface GridRow {
    val key: String
    data class Header(val date: LocalDate) : GridRow {
        override val key: String = "h-${date.toEpochDay()}"
    }
    @Stable
    data class Photo(val item: MediaItem) : GridRow {
        override val key: String = "p-${item.id}"
    }
}

/** A removed photo frozen at its last grid bounds while it shrinks away. */
@Stable
data class DeletingPhoto(val item: MediaItem, val bounds: Rect)

private enum class PhotosTopMode { PICKER, SELECTION, MAIN }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotosScreen(
    state: GalleryState,
    imageLoader: ImageLoader,
    baseItems: List<MediaItem>,
    title: String,
    viewerOpen: Boolean,
    tileBounds: HashMap<Long, Rect>,
    backLabel: String? = null,
    hiddenThumbId: Long? = null,
    pickerMode: Boolean = false,
    pickerCount: Int = 0,
    onConfirmPick: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    scrollToId: Long? = null,
    scrollNonce: Int = 0,
    quickTypePage: Boolean = false,
    transition: ViewerTransitionState? = null,
    onOpenViewer: (List<MediaItem>, Int, Rect?) -> Unit,
    onOpenSettings: () -> Unit,
    deletingPhotos: List<DeletingPhoto> = emptyList()
) {
    val pal = LocalPalette.current
    val animations = LocalAnimationsEnabled.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val hasBottomBar = onBack == null
    val topPad = statusTop + 96.dp
    val bottomPad = navBottom + (if (hasBottomBar) 92.dp else 28.dp)
    val today = remember(state.refreshTick) { LocalDate.now() }
    // Page content recorded for Glasmio glass; the overlay menu samples it
    // from outside the recording so it never samples itself.
    val pageBackdrop = io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop()

    var menuOpen by remember { mutableStateOf(false) }
    var menuBounds by remember { mutableStateOf(Rect.Zero) }
    var bubbleText by remember { mutableStateOf<String?>(null) }
    var bubbleSticky by remember { mutableStateOf(false) }
    var lastBubbleText by remember { mutableStateOf("") }
    LaunchedEffect(bubbleText) {
        val text = bubbleText
        if (text != null) lastBubbleText = text
    }
    val gridState = rememberLazyGridState()

    val normalizedQuery = state.query.trim().lowercase(Locale.ROOT)
    val searching = normalizedQuery.isNotEmpty()
    val source = if (searching) state.searchResults.orEmpty() else baseItems
    val filtered = remember(source, searching, state.filter, state.localEdited) {
        if (searching) source
        else source.filter { item ->
            matchesFilter(item, state.filter, state.localEdited)
        }
    }
    val displayItems = remember(filtered, state.sortAtBottom) {
        if (state.sortAtBottom) filtered else filtered.asReversed()
    }
    val groups: List<Pair<LocalDate, List<MediaItem>>> = remember(displayItems) {
        val map = LinkedHashMap<LocalDate, MutableList<MediaItem>>()
        displayItems.forEach { item ->
            map.getOrPut(dayOf(item.dateMillis)) { mutableListOf() }.add(item)
        }
        map.map { it.key to it.value.toList() }
    }
    val flatRows: List<GridRow> = remember(groups, state.immersive) {
        buildList {
            groups.forEach { (date, list) ->
                if (!state.immersive) add(GridRow.Header(date))
                list.forEach { add(GridRow.Photo(it)) }
            }
        }
    }
    // id -> position, so each tile does not scan the whole list on composition (was O(n^2)).
    val indexById = remember(displayItems) {
        val map = HashMap<Long, Int>(displayItems.size * 2)
        displayItems.forEachIndexed { i, item -> map[item.id] = i }
        map
    }

    val columnsState = rememberUpdatedState(state.columns)
    val rowsState = rememberUpdatedState(flatRows)

    LaunchedEffect(flatRows.firstOrNull()?.key, flatRows.lastOrNull()?.key, state.sortAtBottom, searching) {
        if (flatRows.isNotEmpty() && !searching) {
            gridState.scrollToItem(if (state.sortAtBottom) flatRows.lastIndex else 0)
        }
    }

    LaunchedEffect(scrollNonce) {
        val id = scrollToId ?: return@LaunchedEffect
        val index = flatRows.indexOfFirst { it is GridRow.Photo && it.item.id == id }
        if (index >= 0) gridState.scrollToItem(index.coerceAtLeast(0))
    }

    LaunchedEffect(bubbleText, bubbleSticky) {
        if (bubbleText != null && !bubbleSticky) {
            delay(900)
            bubbleText = null
        }
    }

    // Column, filter, search and sort changes soften in with a quick fade instead of a jump;
    // individual tiles also spring to new slots and fade through animateItem.
    val columnFade = remember { Animatable(1f) }
    LaunchedEffect(
        state.columns, state.filter, state.localEdited, searching, state.sortAtBottom, animations
    ) {
        if (animations) {
            columnFade.snapTo(0.35f)
            columnFade.animateTo(1f, appSpringSpec(true))
        } else {
            columnFade.snapTo(1f)
        }
    }

    val blurVisible by remember {
        derivedStateOf {
            (if (gridState.firstVisibleItemIndex > 0) 1f else gridState.firstVisibleItemScrollOffset / 70f)
                .coerceIn(0f, 1f)
        }
    }

    val scrolling = gridState.isScrollInProgress
    val headerAlpha by animateFloatAsState(
        targetValue = if (scrolling) 0.35f else 1f,
        animationSpec = appSpringSpec(animations),
        label = "header-fade"
    )
    val dim = if (viewerOpen && transition != null) {
        (transition.clipProgress.value * (1f - transition.dragProgress.coerceIn(0f, 1f))).coerceIn(0f, 1f)
    } else if (viewerOpen) {
        1f
    } else {
        0f
    }

    BackHandler(
        enabled = menuOpen || (!pickerMode && state.selecting) || (!pickerMode && state.searchOpen) || (pickerMode && state.selectedIds.isNotEmpty())
    ) {
        when {
            menuOpen -> menuOpen = false
            pickerMode && state.selectedIds.isNotEmpty() -> state.selectedIds = emptySet()
            pickerMode -> onBack?.invoke()
            state.selecting -> state.clearSelection()
            state.searchOpen -> state.closeSearch()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val backdrop = rememberLayerBackdrop {
            drawRect(pal.bg)
            drawContent()
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .glassBackdropSource(pageBackdrop)
                .trackBackdropPosition(pageBackdrop)
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial
                            )
                            var accumulator = 1f
                            var pinching = false
                            var pressed: Int
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                pressed = event.changes.count { it.pressed }
                                if (pressed >= 2) {
                                    pinching = true
                                    accumulator *= event.calculateZoom()
                                    val current = columnsState.value
                                    if (accumulator > 1.25f) {
                                        if (current > 2) {
                                            val next = current - 1
                                            state.updateColumns(next)
                                            bubbleSticky = false
                                            bubbleText = "$next columns"
                                        }
                                        accumulator = 1f
                                    } else if (accumulator < 0.8f) {
                                        if (current < 6) {
                                            val next = current + 1
                                            state.updateColumns(next)
                                            bubbleSticky = false
                                            bubbleText = "$next columns"
                                        }
                                        accumulator = 1f
                                    }
                                } else {
                                    accumulator = 1f
                                }
                                if (pinching) {
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            } while (pressed > 0)
                        }
                    }
            ) {
                var gridRoot by remember { mutableStateOf(Offset.Zero) }
                val latestTileBounds by rememberUpdatedState(tileBounds)
                val latestSelecting by rememberUpdatedState(pickerMode || state.selecting)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(state.columns),
                    state = gridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { gridRoot = it.positionInRoot() }
                        .pointerInput(Unit) {
                            val inputScope = this
                            while (true) {
                                val down = awaitPointerEventScope {
                                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                }
                                val start = down.position
                                var dragSelecting = false
                                var addMode = true
                                var anchorIndex: Int? = null
                                var baseSelection = state.selectedIds
                                var currentPos = start
                                var pressed = true
                                val pointerId = down.id
                                val touchSlop = viewConfiguration.touchSlop
                                val densityVal = density
                                val heightPx = size.height.toFloat()

                                fun hitId(pos: Offset): Long? {
                                    val root = gridRoot + pos
                                    return latestTileBounds.entries.firstOrNull { (_, r) -> r.contains(root) }?.key
                                }

                                fun applySelection(pos: Offset) {
                                    val hit = hitId(pos) ?: return
                                    val hitIndex = indexById[hit] ?: return
                                    if (anchorIndex == null) anchorIndex = hitIndex
                                    val anchor = anchorIndex ?: return
                                    val from = minOf(anchor, hitIndex)
                                    val to = maxOf(anchor, hitIndex)
                                    val rangeIds = displayItems.subList(from, to + 1).map { it.id }.toSet()
                                    state.selectedIds = if (addMode) {
                                        baseSelection + rangeIds
                                    } else {
                                        baseSelection - rangeIds
                                    }
                                }

                                fun edgeScrollDelta(pos: Offset): Float {
                                    val edge = 56f * densityVal
                                    val confirm = 18f * densityVal
                                    val maxSpeed = 10f * densityVal // capped px per frame
                                    val y = pos.y
                                    return when {
                                        y < edge -> {
                                            val d = (edge - y - confirm).coerceAtLeast(0f)
                                            if (d <= 0f) 0f else -((d / edge).coerceIn(0f, 1f) * maxSpeed)
                                        }
                                        y > heightPx - edge -> {
                                            val d = (y - (heightPx - edge) - confirm).coerceAtLeast(0f)
                                            if (d <= 0f) 0f else ((d / edge).coerceIn(0f, 1f) * maxSpeed)
                                        }
                                        else -> 0f
                                    }
                                }

                                coroutineScope {
                                    val pointerJob = launch {
                                        inputScope.awaitPointerEventScope {
                                            while (pressed) {
                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                                if (!change.pressed) {
                                                    if (dragSelecting) change.consume()
                                                    pressed = false
                                                    break
                                                }
                                                if (event.changes.size > 1) {
                                                    pressed = false
                                                    break
                                                }
                                                currentPos = change.position
                                                if (!dragSelecting && latestSelecting && (currentPos - start).getDistance() > touchSlop) {
                                                    val dx = abs(currentPos.x - start.x)
                                                    val dy = abs(currentPos.y - start.y)
                                                    if (dx > dy) {
                                                        dragSelecting = true
                                                        baseSelection = state.selectedIds
                                                        val root = gridRoot + currentPos
                                                        val firstHit = latestTileBounds.entries.firstOrNull { (_, r) -> r.contains(root) }?.key
                                                        if (firstHit != null) {
                                                            val wasSelected = firstHit in baseSelection
                                                            // Long-press just selected this single item: keep add mode for drag.
                                                            addMode = if (wasSelected && baseSelection.size == 1) true else !wasSelected
                                                            anchorIndex = indexById[firstHit]
                                                        }
                                                        change.consume()
                                                        applySelection(currentPos)
                                                    } else {
                                                        // Vertical movement = normal scroll, not selection drag.
                                                        pressed = false
                                                        break
                                                    }
                                                } else if (dragSelecting) {
                                                    change.consume()
                                                    applySelection(currentPos)
                                                }
                                            }
                                        }
                                        pressed = false
                                    }
                                    try {
                                        while (pressed) {
                                            withFrameNanos { _ -> }
                                            if (dragSelecting) {
                                                val delta = edgeScrollDelta(currentPos)
                                                if (delta != 0f) {
                                                    gridState.scrollBy(delta)
                                                    applySelection(currentPos)
                                                }
                                            }
                                        }
                                    } finally {
                                        pressed = false
                                        pointerJob.cancel()
                                    }
                                }
                            }
                        }
                        .graphicsLayer { alpha = columnFade.value },
                    contentPadding = PaddingValues(top = topPad, bottom = bottomPad),
                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    groups.forEach { (date, list) ->
                        if (!state.immersive) {
                            stickyHeader(key = "header-${date.toEpochDay()}") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer { alpha = headerAlpha }
                                        .background(pal.bg)
                                ) {
                                    Text(
                                        text = formatDateHeader(date, today),
                                        color = pal.text,
                                        style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
                                            io.github.neoruaa.glasmio.core.IosTextStyle.Callout,
                                            io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
                                        ],
                                        modifier = Modifier.padding(
                                            start = 8.dp,
                                            end = 8.dp,
                                            top = 13.dp,
                                            bottom = 7.dp
                                        )
                                    )
                                }
                            }
                        }
                        items(list, key = { it.id }, contentType = { "photo" }) { item ->
                            DisposableEffect(item.id) {
                                onDispose { tileBounds.remove(item.id) }
                            }
                            val index = indexById[item.id] ?: -1
                            val selecting = pickerMode || state.selecting
                            val isSelected = item.id in state.selectedIds
                            PhotoTile(
                                item = item,
                                imageLoader = imageLoader,
                                selecting = selecting,
                                selected = isSelected,
                                hidden = item.id == hiddenThumbId,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(
                                        fadeInSpec = tween(220),
                                        placementSpec = appSpringFor<IntOffset>(animations),
                                        fadeOutSpec = tween(160)
                                    ),
                                onBounds = { rect -> tileBounds[item.id] = rect },
                                onClick = {
                                    if (pickerMode || state.selecting) {
                                        state.toggleSelected(item.id)
                                    } else if (index >= 0) {
                                        onOpenViewer(displayItems, index, tileBounds[item.id])
                                    }
                                },
                                onLongClick = {
                                    if (!state.selecting && !pickerMode) {
                                        state.startSelecting(item.id)
                                    }
                                }
                            )
                        }
                    }
                }
                // Empty / loading state overlays the grid and eases in and out.
                AnimatedVisibility(
                    visible = flatRows.isEmpty(),
                    enter = if (animations) {
                        fadeIn(tween(220)) + scaleIn(appPopSpringFor<Float>(true), initialScale = 0.88f)
                    } else {
                        fadeIn(snap())
                    },
                    exit = if (animations) {
                        fadeOut(tween(140)) + scaleOut(tween(160), targetScale = 0.94f)
                    } else {
                        fadeOut(snap())
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    EmptyGrid(
                        loading = state.loading || !state.loadedOnce,
                        searchOrFilterActive = searching || state.filter != MediaFilter.ALL ||
                            quickTypePage,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = topPad, bottom = bottomPad)
                    )
                }
            }

            deletingPhotos.forEach { ghost ->
                key(ghost.item.id) {
                    PhotoDeleteGhostTile(
                        ghost = ghost,
                        imageLoader = imageLoader
                    )
                }
            }

            // Bottom fade keeps the glass bar readable over thumbnails.
            if (hasBottomBar) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(navBottom + 142.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.55f to pal.bg.copy(alpha = 0.62f),
                                1f to pal.bg.copy(alpha = 0.88f)
                            )
                        )
                )
            }

            // The grid dims slightly while a photo is open.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.4f * dim))
            )
        }

        ProgressiveBlurHeader(
            backdrop = backdrop,
            height = statusTop + 104.dp,
            visible = blurVisible,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        }

        val topMode = when {
            pickerMode -> PhotosTopMode.PICKER
            state.selecting -> PhotosTopMode.SELECTION
            else -> PhotosTopMode.MAIN
        }
        // Selection / picker chrome slides in from the top and slides back off on exit.
        AnimatedContent(
            targetState = topMode,
            transitionSpec = {
                if (animations) {
                    val slide = appSpringFor<IntOffset>(true)
                    (slideInVertically(slide) { -it } + fadeIn(tween(130))) togetherWith
                        (slideOutVertically(tween(170)) { -it / 2 } + fadeOut(tween(130)))
                } else {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                }
            },
            label = "photos-top-bar",
            modifier = Modifier.fillMaxWidth()
        ) { mode ->
            when (mode) {
                PhotosTopMode.PICKER -> PickerTopBar(
                    backdrop = pageBackdrop,
                    statusTop = statusTop,
                    title = title,
                    count = pickerCount,
                    onBack = { onBack?.invoke() },
                    onConfirm = onConfirmPick
                )
                PhotosTopMode.SELECTION -> SelectionTopBar(
                    backdrop = pageBackdrop,
                    statusTop = statusTop,
                    count = state.selectedIds.size,
                    onClose = { state.clearSelection() }
                )
                PhotosTopMode.MAIN -> MainTopBar(
                    backdrop = pageBackdrop,
                    title = title,
                    statusTop = statusTop,
                    onMenuClick = { menuOpen = true },
                    searchOpen = state.searchOpen,
                    query = state.query,
                    onQueryChange = { state.query = it },
                    onOpenSearch = { state.openSearch() },
                    onCloseSearch = { state.closeSearch() },
                    leadingBack = if (onBack != null && backLabel != null) onBack else null,
                    onMenuBounds = { menuBounds = it },
                    searchBackdrop = pageBackdrop
                )
            }
        }

        AnimatedVisibility(
            visible = flatRows.isNotEmpty() && !menuOpen && !pickerMode,
            enter = if (animations) fadeIn(tween(180)) else fadeIn(snap()),
            exit = if (animations) fadeOut(tween(140)) else fadeOut(snap()),
            modifier = Modifier.matchParentSize()
        ) {
            Box(modifier = Modifier.matchParentSize()) {
                GlassScrollPill(
                    backdrop = backdrop,
                    progress = { gridScrollProgress(gridState) },
                    viewportFraction = { gridViewportFraction(gridState) },
                    scrollable = gridState.canScrollForward || gridState.canScrollBackward,
                    active = scrolling || bubbleSticky,
                    trackTop = topPad + 12.dp,
                    trackBottom = bottomPad + 12.dp,
                    endPadding = 4.dp
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(top = topPad, bottom = bottomPad)
                        .width(28.dp)
                        .fillMaxHeight()
                        .pointerInput(flatRows) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val rows = rowsState.value
                                if (rows.isEmpty()) return@awaitEachGesture
                                val trackPx = size.height.toFloat().coerceAtLeast(1f)
                                val thumbPx = (40.dp.toPx()).coerceIn(24f, trackPx)
                                val travel = (trackPx - thumbPx).coerceAtLeast(1f)
                                val total = rows.size.coerceAtLeast(1)
                                // For small scroll ranges, snap to discrete units.
                                val steps = (total - 1).coerceAtLeast(1)
                                val progressNow = gridScrollProgress(gridState)
                                val thumbTop = progressNow * travel
                                val touchY = down.position.y
                                // Only start when touching the pill itself.
                                if (touchY < thumbTop || touchY > thumbTop + thumbPx) return@awaitEachGesture

                                val grabOffset = touchY - thumbTop

                                fun updateFromThumbTop(newThumbTop: Float) {
                                    val clamped = newThumbTop.coerceIn(0f, travel)
                                    val raw = (clamped / travel).coerceIn(0f, 1f)
                                    val snapped = (raw * steps).roundToInt().toFloat() / steps.toFloat()
                                    val index = (snapped * (rows.size - 1)).roundToInt().coerceIn(0, rows.lastIndex)
                                    gridState.requestScrollToItem(index)
                                    val date = when (val row = rows[index]) {
                                        is GridRow.Header -> row.date
                                        is GridRow.Photo -> dayOf(row.item.dateMillis)
                                    }
                                    bubbleSticky = true
                                    bubbleText = monthYearLabel(date)
                                }

                                bubbleSticky = true
                                drag(down.id) { change ->
                                    updateFromThumbTop(change.position.y - grabOffset)
                                    change.consume()
                                }
                                bubbleSticky = false
                                bubbleText = null
                            }
                        }
                )
            }
        }

        // Date / column bubble pops out of the fast-scroll thumb with a spring bounce.
        AnimatedVisibility(
            visible = bubbleText != null,
            enter = if (animations) {
                fadeIn(tween(120)) + scaleIn(
                    appPopSpringFor<Float>(true),
                    initialScale = 0.68f,
                    transformOrigin = TransformOrigin(1f, 0.5f)
                )
            } else {
                fadeIn(snap())
            },
            exit = if (animations) {
                fadeOut(tween(130)) + scaleOut(
                    tween(150),
                    targetScale = 0.82f,
                    transformOrigin = TransformOrigin(1f, 0.5f)
                )
            } else {
                fadeOut(snap())
            },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 38.dp)
        ) {
            val shape = RoundedCornerShape(50)
            Box(
                modifier = Modifier
                    .background(Color(0xCC0C0C0E), shape)
                    .clip(shape)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = bubbleText ?: lastBubbleText,
                    color = pal.text,
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
                        io.github.neoruaa.glasmio.core.IosTextStyle.Subheadline,
                        io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
                    ],
                    maxLines = 1
                )
            }
        }
        GlasmioGlassMenu(
            entries = listOf(
                MenuEntry(label = "Settings", onClick = onOpenSettings)
            ),
            onDismiss = { menuOpen = false },
            visible = menuOpen,
            anchor = menuBounds,
            backdrop = pageBackdrop,
            width = 190.dp
        )
    }
}

@Composable
private fun PhotoTile(
    item: MediaItem,
    imageLoader: ImageLoader,
    selecting: Boolean,
    selected: Boolean,
    hidden: Boolean = false,
    modifier: Modifier = Modifier,
    onBounds: (Rect) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val request = remember(item.id, item.uri) {
        ImageRequest.Builder(context)
            .data(if (item.uri.scheme == "file") java.io.File(item.uri.path ?: "") else item.uri)
            .size(THUMB_PX)
            .memoryCacheKey(mediaMemoryKey(item))
            .build()
    }
    Box(
        modifier = modifier
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .aspectRatio(1f)
            .background(if (hidden) Color.Transparent else Color(0xFF141416))
            .longPressTap(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
    ) {
        // Keep the image composed while the viewer overlay covers this tile; hiding with alpha
        // keeps the cached bitmap painted the instant the viewer returns, with no blank frame.
        Box(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (hidden) 0f else 1f }) {
        AsyncImage(
            model = request,
            contentDescription = item.name,
            imageLoader = imageLoader,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (item.isVideo) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.66f))
                    .height(14.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(
                    id = Icons.play,
                    modifier = Modifier.size(7.dp),
                    tint = Color.White,
                    size = 7.dp
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = formatDuration(item.durationMs),
                    color = Color.White,
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.caption2,
                    maxLines = 1
                )
            }
        }
        if (selecting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (selected) 0.42f else 0.14f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White else Color.Black.copy(alpha = 0.35f))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    AppIcon(
                        id = Icons.check,
                        modifier = Modifier.size(14.dp),
                        tint = Color.Black
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun PhotoDeleteGhostTile(
    ghost: DeletingPhoto,
    imageLoader: ImageLoader
) {
    val animations = LocalAnimationsEnabled.current
    val progress = remember(ghost.item.id) { Animatable(1f) }
    LaunchedEffect(Unit) {
        if (animations) progress.animateTo(0f, appSpringSpec(true))
        else progress.snapTo(0f)
    }
    val context = LocalContext.current
    val item = ghost.item
    val request = remember(item.id, item.uri) {
        ImageRequest.Builder(context)
            .data(if (item.uri.scheme == "file") java.io.File(item.uri.path ?: "") else item.uri)
            .size(THUMB_PX)
            .memoryCacheKey(mediaMemoryKey(item))
            .build()
    }
    val density = LocalDensity.current
    val width = with(density) { ghost.bounds.width.toDp() }
    val height = with(density) { ghost.bounds.height.toDp() }
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    ghost.bounds.left.roundToInt(),
                    ghost.bounds.top.roundToInt()
                )
            }
            .size(width = width, height = height)
            .graphicsLayer {
                val p = progress.value.coerceIn(0f, 1f)
                val scale = 0.78f + 0.22f * p
                scaleX = scale
                scaleY = scale
                alpha = p
            }
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            imageLoader = imageLoader,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF141416))
        )
        if (item.isVideo) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.66f))
                    .height(14.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(
                    id = Icons.play,
                    modifier = Modifier.size(7.dp),
                    tint = Color.White,
                    size = 7.dp
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = formatDuration(item.durationMs),
                    color = Color.White,
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.caption2,
                    maxLines = 1
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(
                id = Icons.check,
                modifier = Modifier.size(14.dp),
                tint = Color.Black
            )
        }
    }
}

@Composable
private fun EmptyGrid(
    loading: Boolean,
    searchOrFilterActive: Boolean,
    modifier: Modifier = Modifier
) {
    val pal = LocalPalette.current
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = when {
                loading -> "Loading photos…"
                searchOrFilterActive -> "No matching photos"
                else -> "No photos yet"
            },
            color = pal.muted,
            style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline
        )
    }
}

@Composable
private fun PickerTopBar(
    backdrop: GlasmioBackdrop,
    statusTop: androidx.compose.ui.unit.Dp,
    title: String,
    count: Int,
    onBack: () -> Unit,
    onConfirm: () -> Unit
) {
    PageHeader(
        backdrop = backdrop,
        title = if (count == 0) title else "$count selected",
        statusTop = statusTop,
        onBack = onBack
    ) {
        GlassCircleButton(
            backdrop = backdrop,
            icon = Icons.check,
            contentDescription = "Add selected items",
            enabled = count > 0,
            onClick = onConfirm
        )
    }
}

@Composable
private fun SelectionTopBar(
    backdrop: GlasmioBackdrop,
    statusTop: androidx.compose.ui.unit.Dp,
    count: Int,
    onClose: () -> Unit
) {
    val pal = LocalPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = statusTop)
            .padding(horizontal = 16.dp)
            .height(58.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (count == 0) "Select items" else "$count selected",
                color = pal.text,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.title1,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp)
            )
            GlassCircleButton(
                backdrop = backdrop,
                icon = Icons.close,
                contentDescription = "Cancel selection",
                onClick = onClose
            )
        }
    }
}

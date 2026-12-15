package com.aperture.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

private enum class PhotoMenu { TOP, LAYOUT, FILTER }

private sealed interface GridRow {
    val key: String
    data class Header(val date: LocalDate) : GridRow {
        override val key: String = "h-${date.toEpochDay()}"
    }
    data class Photo(val item: MediaItem) : GridRow {
        override val key: String = "p-${item.id}"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotosScreen(
    state: GalleryState,
    imageLoader: ImageLoader,
    baseItems: List<MediaItem>,
    title: String,
    activeAlbumKey: String?,
    viewerOpen: Boolean,
    onBackFromAlbum: () -> Unit,
    onOpenViewer: (List<MediaItem>, Int, Rect?) -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTab: (MainTab) -> Unit,
    onShareSelected: (List<MediaItem>) -> Unit,
    onTrashSelected: (List<MediaItem>) -> Unit
) {
    val pal = LocalPalette.current
    val animations = LocalAnimationsEnabled.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val topPad = statusTop + 96.dp
    val bottomPad = navBottom + 92.dp
    val today = remember(state.refreshTick) { LocalDate.now() }

    var openMenu by remember { mutableStateOf<PhotoMenu?>(null) }
    var bubbleText by remember { mutableStateOf<String?>(null) }
    var bubbleSticky by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val tileBounds = remember { HashMap<Long, Rect>() }

    val normalizedQuery = state.query.trim().lowercase(Locale.ROOT)
    val filtered = remember(baseItems, state.filter, state.localEdited, normalizedQuery, state.quickType) {
        baseItems.filter { item ->
            matchesFilter(item, state.filter, state.localEdited) &&
                (state.quickType == null || matchesQuickType(item, state.quickType!!)) &&
                (normalizedQuery.isEmpty() || item.searchKey.contains(normalizedQuery))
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
    val selectedItems = remember(baseItems, state.selectedIds) {
        baseItems.filter { it.id in state.selectedIds }
    }

    val columnsState = rememberUpdatedState(state.columns)
    val rowsState = rememberUpdatedState(flatRows)

    LaunchedEffect(flatRows.firstOrNull()?.key, flatRows.lastOrNull()?.key, state.sortAtBottom) {
        if (flatRows.isNotEmpty()) {
            gridState.scrollToItem(if (state.sortAtBottom) flatRows.lastIndex else 0)
        }
    }

    LaunchedEffect(bubbleText, bubbleSticky) {
        if (bubbleText != null && !bubbleSticky) {
            delay(900)
            bubbleText = null
        }
    }

    // Columns change with a soft crossfade instead of a jump.
    val columnFade = remember { Animatable(1f) }
    LaunchedEffect(state.columns, animations) {
        if (animations) {
            columnFade.snapTo(0.35f)
            columnFade.animateTo(1f, appSpringSpec(true))
        } else {
            columnFade.snapTo(1f)
        }
    }

    val scrolling = gridState.isScrollInProgress
    val headerAlpha by animateFloatAsState(
        targetValue = if (scrolling) 0.35f else 1f,
        animationSpec = appSpringSpec(animations),
        label = "header-fade"
    )
    val dim by animateFloatAsState(
        targetValue = if (viewerOpen) 1f else 0f,
        animationSpec = appSpringSpec(animations),
        label = "viewer-dim"
    )

    BackHandler(
        enabled = openMenu != null || state.selecting || state.searchOpen || activeAlbumKey != null
    ) {
        when {
            openMenu != null -> openMenu = null
            state.selecting -> state.clearSelection()
            state.searchOpen -> state.closeSearch()
            activeAlbumKey != null -> onBackFromAlbum()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val backdrop = rememberLayerBackdrop {
            drawRect(pal.bg)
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
                if (flatRows.isEmpty()) {
                    EmptyGrid(
                        loading = state.loading || !state.loadedOnce,
                        searchOrFilterActive = normalizedQuery.isNotEmpty() || state.filter != MediaFilter.ALL || state.quickType != null,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = topPad, bottom = bottomPad)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(state.columns),
                        state = gridState,
                        modifier = Modifier
                            .fillMaxSize()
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
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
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
                            items(list, key = { it.id }) { item ->
                                val index = displayItems.indexOfFirst { it.id == item.id }
                                val isSelected = state.selecting && item.id in state.selectedIds
                                PhotoTile(
                                    item = item,
                                    imageLoader = imageLoader,
                                    selecting = state.selecting,
                                    selected = isSelected,
                                    modifier = Modifier.fillMaxWidth(),
                                    onBounds = { rect -> tileBounds[item.id] = rect },
                                    onClick = {
                                        if (state.selecting) {
                                            state.toggleSelected(item.id)
                                        } else if (index >= 0) {
                                            onOpenViewer(displayItems, index, tileBounds[item.id])
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Soft fades keep the title and glass bars readable over thumbnails.
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusTop + 118.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to pal.bg,
                            0.72f to pal.bg.copy(alpha = 0.9f),
                            1f to Color.Transparent
                        )
                    )
            )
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

            // The grid dims slightly while a photo is open.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.4f * dim))
            )
        }

        if (state.selecting) {
            SelectionTopBar(
                backdrop = backdrop,
                statusTop = statusTop,
                count = state.selectedIds.size,
                onClose = { state.clearSelection() }
            )
        } else {
            MainTopBar(
                backdrop = backdrop,
                title = title,
                statusTop = statusTop,
                state = state,
                onMenuClick = { openMenu = PhotoMenu.TOP },
                leadingBack = if (activeAlbumKey != null) onBackFromAlbum else null
            )
        }

        if (flatRows.isNotEmpty() && openMenu == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = topPad + 12.dp, bottom = bottomPad + 12.dp, end = 5.dp)
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(pal.text.copy(alpha = if (bubbleSticky) 0.4f else 0.14f))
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

                            fun update(y: Float) {
                                val rows = rowsState.value
                                if (rows.isEmpty()) return
                                val fraction = (y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val index = (fraction * (rows.size - 1)).roundToInt().coerceIn(0, rows.lastIndex)
                                gridState.requestScrollToItem(index)
                                val date = when (val row = rows[index]) {
                                    is GridRow.Header -> row.date
                                    is GridRow.Photo -> dayOf(row.item.dateMillis)
                                }
                                bubbleSticky = true
                                bubbleText = monthYearLabel(date)
                            }

                            update(down.position.y)
                            drag(down.id) { change ->
                                update(change.position.y)
                                change.consume()
                            }
                            bubbleSticky = false
                            bubbleText = null
                        }
                    }
            )
        }

        if (bubbleText != null) {
            val shape = RoundedCornerShape(50)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 38.dp)
                    .glass(
                        backdrop = backdrop,
                        shape = shape,
                        tint = pal.panelTint,
                        blurRadius = 18.dp,
                        lensHeight = 8.dp,
                        lensAmount = 18.dp
                    )
                    .clip(shape)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = bubbleText.orEmpty(),
                    color = pal.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        if (state.selecting) {
            SelectionBottomBar(
                backdrop = backdrop,
                count = selectedItems.size,
                onShare = { onShareSelected(selectedItems) },
                onDelete = { onTrashSelected(selectedItems) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        } else {
            AppBottomBar(
                backdrop = backdrop,
                selected = MainTab.PHOTOS,
                onSelect = onSelectTab,
                modifier = Modifier.align(Alignment.BottomCenter),
                left = NavSideButton(R.drawable.ic_layout, "Layout") {
                    openMenu = if (openMenu == PhotoMenu.LAYOUT) null else PhotoMenu.LAYOUT
                },
                right = NavSideButton(R.drawable.ic_filter, "Filter") {
                    openMenu = if (openMenu == PhotoMenu.FILTER) null else PhotoMenu.FILTER
                }
            )
        }

        when (openMenu) {
            PhotoMenu.TOP -> GlassMenu(
                backdrop = backdrop,
                entries = listOf(
                    MenuEntry(label = "Settings", onClick = onOpenSettings)
                ),
                onDismiss = { openMenu = null },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = statusTop + 68.dp, end = 16.dp),
                width = 190.dp
            )

            PhotoMenu.LAYOUT -> GlassMenu(
                backdrop = backdrop,
                entries = listOf(
                    MenuEntry(label = "Select", onClick = { state.startSelecting() }),
                    MenuEntry(label = "View", header = true),
                    MenuEntry(
                        label = "Immersive",
                        checked = state.immersive,
                        onClick = { state.updateImmersive(true) }
                    ),
                    MenuEntry(
                        label = "By date",
                        checked = !state.immersive,
                        onClick = { state.updateImmersive(false) }
                    )
                ),
                onDismiss = { openMenu = null },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = navBottom + 78.dp),
                width = 224.dp,
                origin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f)
            )

            PhotoMenu.FILTER -> GlassMenu(
                backdrop = backdrop,
                entries = MediaFilter.entries.map { filter ->
                    MenuEntry(
                        label = filter.label,
                        checked = state.filter == filter,
                        onClick = {
                            state.filter = filter
                            state.quickType = null
                            state.clearSelection()
                        }
                    )
                },
                onDismiss = { openMenu = null },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = navBottom + 78.dp),
                width = 292.dp,
                origin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f)
            )

            null -> Unit
        }
    }
}

@Composable
private fun PhotoTile(
    item: MediaItem,
    imageLoader: ImageLoader,
    selecting: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onBounds: (Rect) -> Unit,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val request = remember(item.id, item.uri) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .size(THUMB_PX)
            .build()
    }
    Box(
        modifier = modifier
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .aspectRatio(1f)
            .background(Color(0xFF141416))
            .tap(role = Role.Button, onClick = onClick)
    ) {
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
                    .padding(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Glyph(
                    id = R.drawable.ic_play,
                    modifier = Modifier.size(8.dp),
                    tint = Color.White
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = formatDuration(item.durationMs),
                    color = Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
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
                    Glyph(
                        id = R.drawable.ic_check,
                        modifier = Modifier.size(14.dp),
                        tint = Color.Black
                    )
                }
            }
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
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun SelectionTopBar(
    backdrop: Backdrop,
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
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp)
            )
            GlassCircleButton(
                backdrop = backdrop,
                icon = R.drawable.ic_close,
                contentDescription = "Cancel selection",
                onClick = onClose
            )
        }
    }
}

@Composable
private fun BoxScope.SelectionBottomBar(
    backdrop: Backdrop,
    count: Int,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = LocalPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp)
            .padding(horizontal = 16.dp)
    ) {
        val shape = RoundedCornerShape(50)
        val fg = pal.text.copy(alpha = if (count > 0) 1f else 0.35f)
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .height(56.dp)
                .glass(
                    backdrop = backdrop,
                    shape = shape,
                    tint = pal.glassTint,
                    blurRadius = 14.dp,
                    lensHeight = 10.dp,
                    lensAmount = 22.dp
                )
                .clip(shape),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pressTap(enabled = count > 0, onClick = onShare),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Glyph(
                    id = R.drawable.ic_share,
                    modifier = Modifier.size(18.dp),
                    tint = fg
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Share",
                    color = fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(24.dp)
                    .background(pal.divider)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pressTap(enabled = count > 0, onClick = onDelete),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Glyph(
                    id = R.drawable.ic_delete,
                    modifier = Modifier.size(18.dp),
                    tint = fg
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Delete",
                    color = fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

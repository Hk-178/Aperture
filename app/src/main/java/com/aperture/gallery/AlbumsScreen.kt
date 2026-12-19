package com.aperture.gallery

import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.glassBackdropSource
import io.github.neoruaa.glasmio.glass.trackBackdropPosition

import io.github.neoruaa.glasmio.ui.GlasmioActionSheetContent
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioAlertTextField
import io.github.neoruaa.glasmio.ui.GlasmioAlertFieldGroup
import io.github.neoruaa.glasmio.ui.GlasmioTextField

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

fun Modifier.softBottomFade(fadeStart: Float = 0.55f): Modifier =
    this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .then(
            Modifier.background(Color.Transparent)
        )
        .graphicsLayer { }
        .let { it }

@Composable
fun AlbumsScreen(
    state: GalleryState,
    imageLoader: ImageLoader,
    coverBitmaps: Map<Long, ImageBitmap>,
    onOpenAlbum: (Album, Rect?) -> Unit,
    onOpenMoreAlbums: () -> Unit,
    onOpenCleanup: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenPrivate: () -> Unit,
    onOpenQuickType: (QuickType) -> Unit,
    onOpenSettings: () -> Unit
) {
    val pal = LocalPalette.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val topPad = statusTop + 112.dp
    val bottomPad = navBottom + 92.dp
    val density = LocalDensity.current

    var menuOpen by remember { mutableStateOf(false) }
    var menuAnchor by remember { mutableStateOf(Rect.Zero) }
    var adjustOpen by remember { mutableStateOf(false) }
    var adjustRect by remember { mutableStateOf(Rect.Zero) }
    val contentScroll = rememberScrollState()
    var contentViewportHeight by remember { mutableStateOf(0) }
    val coverBounds = remember { mutableMapOf<String, Rect>() }

    val albums = remember(
        state.items, state.hiddenIds, state.showPrivateAlbum,
        state.pinnedOrder, state.moreOrder, state.emptyAlbums
    ) {
        buildAlbums(
            state.items, state.hiddenIds, state.showPrivateAlbum,
            state.pinnedOrder, state.moreOrder, state.emptyAlbums
        )
    }
    val visibleItems = remember(state.items, state.hiddenIds, state.showPrivateAlbum) {
        if (state.showPrivateAlbum) state.items else state.items.filter { it.id !in state.hiddenIds }
    }
    val mediaTypes = remember(visibleItems) {
        mediaTypeCounts(visibleItems).filter { it.second > 0 }
    }
    val query = state.query.trim().lowercase(Locale.ROOT)
    val searching = query.isNotEmpty()
    val pinned = remember(albums, query) {
        if (query.isEmpty()) albums.pinned
        else albums.pinned.filter { it.name.lowercase(Locale.ROOT).contains(query) }
    }
    val more = remember(albums, query) {
        if (query.isEmpty()) albums.more
        else albums.more.filter { it.name.lowercase(Locale.ROOT).contains(query) }
    }
    val blurVisible by remember {
        derivedStateOf { (contentScroll.value / 70f).coerceIn(0f, 1f) }
    }
    val maxAdjustHeight = (LocalConfiguration.current.screenHeightDp * 0.55f).dp

    BackHandler(enabled = menuOpen || adjustOpen || state.searchOpen) {
        when {
            menuOpen -> menuOpen = false
            adjustOpen -> adjustOpen = false
            state.searchOpen -> state.closeSearch()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val backdrop = rememberLayerBackdrop {
            drawRect(pal.bg)
            drawContent()
        }
        // Page content recorded for Glasmio glass; the menus sample it from
        // outside the recording so they never sample themselves.
        val pageBackdrop = io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop()
        Box(
            modifier = Modifier
                .matchParentSize()
                .glassBackdropSource(pageBackdrop)
                .trackBackdropPosition(pageBackdrop)
        ) {

        AlbumsContent(
            state = state,
            imageLoader = imageLoader,
            coverBitmaps = coverBitmaps,
            albums = albums,
            pinned = pinned,
            searching = searching,
            more = more,
            mediaTypes = mediaTypes,
            topPad = topPad,
            bottomPad = bottomPad,
            contentScroll = contentScroll,
            onViewportHeight = { contentViewportHeight = it },
            coverBounds = coverBounds,
            backdrop = backdrop,
            onAdjustClick = { rect ->
                adjustRect = rect
                adjustOpen = !adjustOpen
            },
            onOpenAlbum = onOpenAlbum,
            onOpenMoreAlbums = onOpenMoreAlbums,
            onOpenCleanup = onOpenCleanup,
            onOpenTrash = onOpenTrash,
            onOpenPrivate = onOpenPrivate,
            onOpenQuickType = onOpenQuickType
        )

        ProgressiveBlurHeader(
            backdrop = backdrop,
            height = statusTop + 104.dp,
            visible = blurVisible,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(navBottom + 108.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to pal.bg.copy(alpha = 0.86f)
                    )
                )
        )

        }

        // Drawn outside the recorded page so its glass samples the albums below,
        // never itself.
        MainTopBar(
            backdrop = pageBackdrop,
            title = "Albums",
            statusTop = statusTop,
            onMenuClick = { menuOpen = true },
            searchOpen = state.searchOpen,
            query = state.query,
            onQueryChange = { state.query = it },
            onOpenSearch = { state.openSearch() },
            onCloseSearch = { state.closeSearch() },
            onMenuBounds = { menuAnchor = it }
        )

        GlasmioGlassMenu(
            entries = listOf(
                MenuEntry(label = "Settings", onClick = onOpenSettings)
            ),
            onDismiss = { menuOpen = false },
            visible = menuOpen,
            anchor = menuAnchor,
            backdrop = pageBackdrop,
            width = 190.dp
        )

        // A sheet handles the long pinned-albums list better than a popup,
        // same as Move to album. It stays open while toggling.
        if (adjustOpen) {
            GlasmioBottomSheet(
                onDismissRequest = { adjustOpen = false },
                fitContent = true,
            ) {
                // Action sheet without icons; the checkmark is the pinned state.
                GlasmioActionSheetContent("Pinned albums") {
                    val pinnedKeys = remember(albums.pinned) { albums.pinned.map { it.key }.toSet() }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxAdjustHeight)
                            .clip(RoundedCornerShape(26.dp))
                            .background(Color(0xF20A0A0B))
                    ) {
                        itemsIndexed(albums.all, key = { _, album -> album.key }) { index, album ->
                            val isPinned = album.key in pinnedKeys
                            GlasmioListRow(
                                title = album.name,
                                showTopSeparator = index != 0,
                                onClick = {
                                    state.togglePinned(album.key, !isPinned, albums.defaultPinnedKeys)
                                },
                                trailing = {
                                    if (isPinned) {
                                        AppIcon(
                                            id = Icons.check,
                                            modifier = Modifier.size(16.dp),
                                            tint = Color.White
                                        )
                                    }
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(Color(0xF20A0A0B))
                    ) {
                        GlasmioListRow("Done", onClick = { adjustOpen = false })
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumsContent(
    state: GalleryState,
    imageLoader: ImageLoader,
    coverBitmaps: Map<Long, ImageBitmap>,
    albums: AlbumsResult,
    pinned: List<Album>,
    searching: Boolean,
    more: List<Album>,
    mediaTypes: List<Pair<QuickType, Int>>,
    topPad: androidx.compose.ui.unit.Dp,
    bottomPad: androidx.compose.ui.unit.Dp,
    contentScroll: androidx.compose.foundation.ScrollState,
    onViewportHeight: (Int) -> Unit,
    coverBounds: MutableMap<String, Rect>,
    backdrop: LayerBackdrop,
    onAdjustClick: (Rect) -> Unit,
    onOpenAlbum: (Album, Rect?) -> Unit,
    onOpenMoreAlbums: () -> Unit,
    onOpenCleanup: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenPrivate: () -> Unit,
    onOpenQuickType: (QuickType) -> Unit
) {
    val pal = LocalPalette.current
    val animations = LocalAnimationsEnabled.current
    val contentFade = remember { Animatable(1f) }
    LaunchedEffect(pinned, more, mediaTypes, searching, animations) {
        if (animations) {
            contentFade.snapTo(0.55f)
            contentFade.animateTo(1f, appSpringSpec(true))
        } else {
            contentFade.snapTo(1f)
        }
    }
    var adjustBounds by remember { mutableStateOf(Rect.Zero) }
    var isDraggingAlbum by remember { mutableStateOf(false) }
    var containerRoot by remember { mutableStateOf(Rect.Zero) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { onViewportHeight(it.height) }
            .onGloballyPositioned { containerRoot = it.boundsInRoot() }
            .layerBackdrop(backdrop)
            .verticalScroll(contentScroll, enabled = !isDraggingAlbum)
            .padding(top = topPad, bottom = bottomPad)
            .graphicsLayer { alpha = contentFade.value }
    ) {
        // Pinned section
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Pinned",
                color = pal.text,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.title3,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Adjust",
                color = Blue,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
                    io.github.neoruaa.glasmio.core.IosTextStyle.Subheadline,
                    io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
                ],
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .onGloballyPositioned { adjustBounds = it.boundsInRoot() }
                    .pressTap(role = Role.Button) { onAdjustClick(adjustBounds) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        ReorderableAlbumGrid(
            albums = pinned,
            imageLoader = imageLoader,
            coverBitmaps = coverBitmaps,
            modifier = Modifier.padding(horizontal = 16.dp),
            onCoverBounds = { key, rect -> coverBounds[key] = rect },
            scrollState = contentScroll,
            viewportRect = { containerRoot },
            onDraggingChanged = { isDraggingAlbum = it },
            onOpen = { album -> onOpenAlbum(album, coverBounds[album.key]) },
            onReorder = { order -> state.savePinnedOrder(order) }
        )

        state.sectionOrder.forEach { section ->
            if (section in state.sectionHidden) return@forEach
            when (section) {
                SECTION_MORE_ALBUMS -> {
                    Spacer(Modifier.height(26.dp))
                    SectionHeader(
                        title = "More albums",
                        showChevron = true,
                        onClick = onOpenMoreAlbums
                    )
                    Spacer(Modifier.height(12.dp))
                    if (more.isEmpty()) {
                        Text(
                            text = if (searching) "No matching albums" else "No more albums",
                            color = pal.muted,
                            style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    } else {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(more, key = { it.key }) { album ->
                                AlbumCard(
                                    album = album,
                                    imageLoader = imageLoader,
                                    coverBitmaps = coverBitmaps,
                                    modifier = Modifier
                                        .width(112.dp)
                                        .animateItem(
                                            placementSpec = appSpringFor<IntOffset>(animations),
                                            fadeInSpec = tween(220),
                                            fadeOutSpec = tween(160)
                                        ),
                                    onCoverBounds = { rect -> coverBounds[album.key] = rect },
                                    onClick = { onOpenAlbum(album, coverBounds[album.key]) }
                                )
                            }
                        }
                    }
                }

                SECTION_MEDIA_TYPE -> {
                    if (mediaTypes.isNotEmpty()) {
                        Spacer(Modifier.height(26.dp))
                        Text(
                            text = "Media types",
                            color = pal.muted,
                            style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
                                io.github.neoruaa.glasmio.core.IosTextStyle.Caption1,
                                io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
                            ],
                            modifier = Modifier.padding(start = 24.dp, bottom = 10.dp)
                        )
                        SettingsCardShell(modifier = Modifier.padding(horizontal = 16.dp)) {
                            mediaTypes.forEachIndexed { index, (type, count) ->
                                if (index > 0) InsetDivider()
                                CardRow(
                                    icon = type.icon,
                                    label = type.label,
                                    trailing = count.toString(),
                                    onClick = { onOpenQuickType(type) }
                                )
                            }
                        }
                    }
                }

                SECTION_MORE -> {
                    Spacer(Modifier.height(26.dp))
                    Text(
                        text = "More",
                        color = pal.muted,
                        style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
                            io.github.neoruaa.glasmio.core.IosTextStyle.Caption1,
                            io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
                        ],
                        modifier = Modifier.padding(start = 24.dp, bottom = 10.dp)
                    )
                    SettingsCardShell(modifier = Modifier.padding(horizontal = 16.dp)) {
                        CardRow(
                            icon = Icons.lock,
                            label = "Private",
                            onClick = onOpenPrivate
                        )
                        InsetDivider()
                        CardRow(
                            icon = Icons.broom,
                            label = "Cleanup suggestions",
                            onClick = onOpenCleanup
                        )
                        InsetDivider()
                        CardRow(
                            icon = Icons.delete,
                            label = "Recently deleted",
                            trailing = state.trashed.size.toString(),
                            onClick = onOpenTrash
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val pal = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.pressTap(role = Role.Button, onClick = onClick)
                else Modifier
            )
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = pal.text,
            style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.title3,
            modifier = Modifier.weight(1f)
        )
        if (showChevron) {
            AppIcon(
                id = Icons.chevronRight,
                modifier = Modifier.size(20.dp),
                tint = pal.muted
            )
        }
    }
}

@Composable
private fun SettingsCardShell(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val pal = LocalPalette.current
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(pal.card)
            .border(1.dp, pal.divider, shape)
            .padding(vertical = 2.dp)
    ) {
        content()
    }
}

@Composable
private fun InsetDivider() {
    val pal = LocalPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 52.dp, end = 16.dp)
            .height(1.dp)
            .background(pal.divider)
    )
}

@Composable
private fun CardRow(
    icon: Int,
    label: String,
    trailing: String? = null,
    showChevron: Boolean = true,
    onClick: () -> Unit
) {
    val pal = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(
            id = icon,
            modifier = Modifier.size(20.dp),
            tint = pal.text
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            color = pal.text,
            style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Text(
                text = trailing,
                color = pal.muted,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
        if (showChevron) {
            AppIcon(
                id = Icons.chevronRight,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(18.dp),
                tint = pal.muted.copy(alpha = 0.7f)
            )
        }
    }
}

/** Album cover + name/count below. Only the cover is clipped to the rounded shape. */
@Composable
fun AlbumCard(
    album: Album,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
    coverBitmaps: Map<Long, ImageBitmap> = emptyMap(),
    onCoverBounds: (Rect) -> Unit = {},
    onClick: () -> Unit
) {
    val pal = LocalPalette.current
    val cover = album.cover
    val coverBitmap = cover?.let { coverBitmaps[it.id] }
    val coverShape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .pressTap(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .onGloballyPositioned { onCoverBounds(it.boundsInRoot()) }
                .clip(coverShape)
                .background(Color(0xFF19191C))
        ) {
            if (coverBitmap != null) {
                Image(
                    bitmap = coverBitmap,
                    contentDescription = album.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF26262A), Color(0xFF141416))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(
                        id = albumIcon(album.key),
                        modifier = Modifier.size(34.dp),
                        tint = Color.White.copy(alpha = 0.42f)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, pal.divider, coverShape)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = album.name,
            color = pal.text,
            style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
                io.github.neoruaa.glasmio.core.IosTextStyle.Subheadline,
                io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
            ],
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (album.key.startsWith(EMPTY_PREFIX) || (album.items.isEmpty() && album.key.startsWith(BUCKET_PREFIX))) {
                "Empty"
            } else {
                String.format(Locale.US, "%,d", album.items.size)
            },
            color = pal.muted,
            style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.caption2,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
        )
    }
}

/**
 * 3-column album grid with drag-to-reorder.
 * Long-press a cover: it lifts and follows the finger. Other covers move to their new slots.
 * The new order is saved on drop.
 */
@Composable
fun ReorderableAlbumGrid(
    albums: List<Album>,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
    coverBitmaps: Map<Long, ImageBitmap> = emptyMap(),
    onCoverBounds: (String, Rect) -> Unit = { _, _ -> },
    scrollState: ScrollState? = null,
    viewportRect: () -> Rect = { Rect.Zero },
    onDraggingChanged: (Boolean) -> Unit = {},
    onOpen: (Album) -> Unit,
    onReorder: (List<String>) -> Unit
) {
    val keys = remember(albums) { albums.map { it.key } }
    var order by remember { mutableStateOf(keys) }
    val ordered = remember(order, albums) {
        order.mapNotNull { k -> albums.firstOrNull { it.key == k } }
    }
    var dragKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(keys) {
        if (dragKey == null) order = keys
    }
    var dragRoot by remember { mutableStateOf(Offset.Zero) }
    var grabOffset by remember { mutableStateOf(Offset.Zero) }
    var dragSize by remember { mutableStateOf(IntSize.Zero) }
    var gridOrigin by remember { mutableStateOf(Offset.Zero) }
    var dragLift by remember { mutableFloatStateOf(1f) }
    var dragStartOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    val slotRects = remember { mutableStateMapOf<Int, Rect>() }
    val density = LocalDensity.current
    val animations = LocalAnimationsEnabled.current
    val scope = rememberCoroutineScope()

    fun slotIndexAt(root: Offset): Int? =
        slotRects.entries.firstOrNull { it.value.contains(root) }?.key

    fun finishDrag(cancelled: Boolean = false) {
        val k = dragKey ?: return
        val finalOrder = if (cancelled) dragStartOrder else order
        if (cancelled) order = dragStartOrder
        val endSlot = finalOrder.indexOf(k).takeIf { it >= 0 }
        val targetRect = endSlot?.let { slotRects[it] }
        if (targetRect == null) {
            dragKey = null
            dragLift = 1f
            dragSize = IntSize.Zero
            onDraggingChanged(false)
            if (!cancelled) onReorder(finalOrder)
            return
        }
        val start = dragRoot
        val end = targetRect.topLeft + grabOffset
        val startLift = dragLift
        scope.launch {
            if (animations && !cancelled) {
                val anim = Animatable(0f)
                anim.animateTo(1f, spring(dampingRatio = 1f, stiffness = 420f)) {
                    val f = anim.value
                    dragRoot = Offset(
                        start.x + (end.x - start.x) * f,
                        start.y + (end.y - start.y) * f
                    )
                    dragLift = startLift + (1f - startLift) * f
                }
            }
            dragRoot = end
            dragLift = 1f
            dragKey = null
            dragSize = IntSize.Zero
            onDraggingChanged(false)
            if (!cancelled) onReorder(finalOrder)
        }
    }

    val spacing = 12.dp
    val rowSpacing = 16.dp
    val spacingPx = with(density) { spacing.roundToPx() }
    val rowSpacingPx = with(density) { rowSpacing.roundToPx() }

    LaunchedEffect(dragKey) {
        val k = dragKey ?: return@LaunchedEffect
        val scroll = scrollState ?: return@LaunchedEffect
        val threshold = with(density) { 72.dp.toPx() }
        val maxStep = with(density) { 18.dp.toPx() }.toFloat()
        while (dragKey == k) {
            val vr = viewportRect()
            if (vr.width > 0f && vr.height > 0f) {
                val y = dragRoot.y
                val delta = when {
                    y < vr.top + threshold -> -(((vr.top + threshold - y) / threshold).coerceIn(0f, 1f) * maxStep)
                    y > vr.bottom - threshold -> (((y - (vr.bottom - threshold)) / threshold).coerceIn(0f, 1f) * maxStep)
                    else -> 0f
                }
                if (delta != 0f) {
                    val consumed = scroll.scrollBy(delta)
                    if (consumed != 0f) {
                        dragRoot = Offset(dragRoot.x, dragRoot.y + consumed)
                        val targetSlot = slotIndexAt(dragRoot)
                        val from = order.indexOf(k)
                        if (targetSlot != null && from >= 0 && targetSlot != from && targetSlot in order.indices) {
                            order = order.toMutableList().apply {
                                removeAt(from)
                                add(targetSlot, k)
                            }
                        }
                    }
                }
            }
            delay(16)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { gridOrigin = it.positionInRoot() }
            .pointerInput(keys) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { local ->
                        val root = gridOrigin + local
                        val slot = slotIndexAt(root) ?: return@detectDragGesturesAfterLongPress
                        val keyAtSlot = order.getOrNull(slot) ?: return@detectDragGesturesAfterLongPress
                        val rect = slotRects[slot] ?: return@detectDragGesturesAfterLongPress
                        dragStartOrder = order
                        dragKey = keyAtSlot
                        dragSize = IntSize(rect.width.roundToInt(), rect.height.roundToInt())
                        grabOffset = root - rect.topLeft
                        dragRoot = root
                        dragLift = 1.05f
                        onDraggingChanged(true)
                    },
                    onDrag = { change, amount ->
                        val k = dragKey ?: return@detectDragGesturesAfterLongPress
                        change.consume()
                        dragRoot += amount
                        val targetSlot = slotIndexAt(dragRoot) ?: return@detectDragGesturesAfterLongPress
                        val from = order.indexOf(k)
                        if (from < 0 || targetSlot == from) return@detectDragGesturesAfterLongPress
                        if (targetSlot !in order.indices) return@detectDragGesturesAfterLongPress
                        order = order.toMutableList().apply {
                            removeAt(from)
                            add(targetSlot, k)
                        }
                    },
                    onDragEnd = { finishDrag(cancelled = false) },
                    onDragCancel = { finishDrag(cancelled = true) }
                )
            }
    ) {
        // Render each album once (stable key) and place it at its current slot.
        LookaheadScope {
            val lookaheadScope = this
            Layout(
                content = {
                    albums.forEach { album ->
                        key(album.key) {
                            val dragging = dragKey == album.key
                            AlbumCard(
                                album = album,
                                imageLoader = imageLoader,
                                coverBitmaps = coverBitmaps,
                                modifier = Modifier
                                    .then(if (animations) Modifier.animateBounds(lookaheadScope) else Modifier)
                                    .zIndex(if (dragging) 3f else 0f)
                                    .graphicsLayer { alpha = if (dragging) 0f else 1f },
                                onCoverBounds = { rect -> onCoverBounds(album.key, rect) },
                                onClick = { if (dragKey == null) onOpen(album) }
                            )
                        }
                    }
                }
            ) { measurables, constraints ->
                val columns = 3
                val itemWidth = ((constraints.maxWidth - spacingPx * (columns - 1)) / columns).coerceAtLeast(0)
                val placeables = measurables.map { it.measure(constraints.copy(minWidth = itemWidth, maxWidth = itemWidth)) }
                // Use a uniform row height so slot positions stay stable while dragging across rows.
                val itemHeight = placeables.maxOfOrNull { it.height } ?: 0
                val rows = ((order.size + columns - 1) / columns).coerceAtLeast(0)
                val totalHeight = if (rows == 0) 0 else (rows * itemHeight + (rows - 1) * rowSpacingPx)

                layout(constraints.maxWidth, totalHeight) {
                    // Precompute fixed slot rects (stable, independent of which item is in them).
                    for (slot in 0 until order.size) {
                        val row = slot / columns
                        val col = slot % columns
                        val x = col * (itemWidth + spacingPx)
                        val y = row * (itemHeight + rowSpacingPx)
                        val left = gridOrigin.x + x
                        val top = gridOrigin.y + y
                        slotRects[slot] = Rect(left, top, left + itemWidth, top + itemHeight)
                    }
                    placeables.forEachIndexed { i, p ->
                        val key = albums[i].key
                        val slot = order.indexOf(key).takeIf { it >= 0 } ?: i
                        val row = slot / columns
                        val col = slot % columns
                        val x = col * (itemWidth + spacingPx)
                        val y = row * (itemHeight + rowSpacingPx)
                        p.place(x, y)
                    }
                }
        }
        }

        val activeKey = dragKey
        if (activeKey != null) {
            val album = albums.firstOrNull { it.key == activeKey }
            if (album != null && dragSize != IntSize.Zero) {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (dragRoot.x - gridOrigin.x - grabOffset.x).roundToInt(),
                                (dragRoot.y - gridOrigin.y - grabOffset.y).roundToInt()
                            )
                        }
                        .zIndex(6f)
                        .then(
                            with(density) {
                                Modifier.size(
                                    dragSize.width.toDp(),
                                    dragSize.height.toDp()
                                )
                            }
                        )
                        .graphicsLayer {
                            scaleX = dragLift
                            scaleY = dragLift
                            transformOrigin = TransformOrigin.Center
                        }
                        .shadow(18.dp, RoundedCornerShape(20.dp))
                ) {
                    AlbumCard(
                        album = album,
                        imageLoader = imageLoader,
                        coverBitmaps = coverBitmaps,
                        modifier = Modifier.fillMaxSize(),
                        onClick = {}
                    )
                }
            }
        }
    }
}

// ---------- New album dialog (solid) ----------

@Composable
fun NewAlbumDialog(
    state: GalleryState,
    onDismiss: () -> Unit,
    onCreated: (String) -> Unit,
    anchor: Rect? = null
) {
    var name by remember { mutableStateOf("") }
    val cleaned = cleanAlbumName(name)
    val valid = cleaned.isNotEmpty() && !state.albumNameExists(cleaned)
    // Glasmio input alert.
    GlasmioAlertDialog(
        onDismissRequest = onDismiss,
        title = "New album",
        buttons = listOf(
            GlasmioAlertButtonSpec("Cancel", onDismiss, role = GlasmioAlertButtonRole.Cancel),
            GlasmioAlertButtonSpec(
                "Save",
                {
                    if (valid && state.addEmptyAlbum(cleaned)) {
                        onCreated(cleaned)
                    }
                },
                enabled = valid
            )
        )
    ) {
        GlasmioAlertFieldGroup {
            GlasmioAlertTextField(
                value = androidx.compose.ui.text.input.TextFieldValue(name),
                onValueChange = { name = it.text },
                placeholder = "Enter an album name"
            )
        }
    }
}

// ---------- Custom sheet (solid) ----------

@Composable
fun AlbumsCustomSheet(
    state: GalleryState,
    onDismiss: () -> Unit
) {
    val pal = LocalPalette.current
    val density = LocalDensity.current
    var working by remember { mutableStateOf(state.sectionOrder) }
    var hidden by remember { mutableStateOf(state.sectionHidden) }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val rowHeightPx = with(density) { 56.dp.toPx() }
    val animatedSections = LocalAnimationsEnabled.current
    val scope = rememberCoroutineScope()
    val sheetIn = remember { Animatable(if (animatedSections) 0f else 1f) }
    var closing by remember { mutableStateOf(false) }
    fun closeThen() {
        if (closing) return
        closing = true
        if (!animatedSections) {
            onDismiss()
            return
        }
        scope.launch {
            // Closing slides the sheet back down instead of vanishing in place.
            sheetIn.animateTo(0f, tween(durationMillis = 230))
            onDismiss()
        }
    }
    LaunchedEffect(Unit) {
        if (animatedSections) sheetIn.animateTo(1f, appPopSpringSpec(true))
    }
    BackHandler(enabled = true) { closeThen() }

    fun labelOf(key: String): String = when (key) {
        SECTION_MORE_ALBUMS -> "More albums"
        SECTION_MEDIA_TYPE -> "Media type"
        else -> "More"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Glasmio sheet: drag to dismiss, glass material, safe insets.
        GlasmioBottomSheet(
            onDismissRequest = { closeThen() },
            title = "Custom",
            fitContent = true,
            // Keep list swipes inside the list: the sheet only dismisses on
            // the grabber or an explicit downward drag from its top edge.
            prefersScrollingExpandsWhenScrolledToEdge = false
        ) {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                GlasmioButton(
                    onClick = { closeThen() },
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Text("Cancel")
                }
                Text(
                    text = "Custom",
                    color = Color.White,
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.headline,
                    modifier = Modifier.align(Alignment.Center)
                )
                GlasmioButton(
                    onClick = {
                        state.saveSectionOrder(working)
                        state.saveSectionHidden(hidden)
                        closeThen()
                    },
                    emphasis = GlassEmphasis.Prominent,
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Text("Done")
                }
            }
            Spacer(Modifier.height(12.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Sort albums by custom order or hide albums",
                color = MutedText,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.footnote,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
            )
            val cardShape = RoundedCornerShape(20.dp)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp)
                    .height((working.size * 56 + 8).dp)
                    .clip(cardShape)
                    .background(Color(0xFF111113)),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                itemsIndexed(working, key = { _, key -> key }) { _, section ->
                    val isDrag = dragKey == section
                    val isHidden = section in hidden
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .zIndex(if (isDrag) 2f else 0f)
                            .animateItem(
                                placementSpec = appSpringFor<IntOffset>(animatedSections)
                            )
                            .graphicsLayer {
                                translationY = if (isDrag) dragOffset else 0f
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .pointerInput(section, animatedSections) {
                                    if (!animatedSections) return@pointerInput
                                    detectDragGestures(
                                        onDragStart = {
                                            dragKey = section
                                            dragOffset = 0f
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragOffset += amount.y
                                            val currentIndex = working.indexOf(section)
                                            if (dragOffset > rowHeightPx * 0.5f && currentIndex < working.lastIndex) {
                                                working = working.toMutableList().apply {
                                                    removeAt(currentIndex)
                                                    add(currentIndex + 1, section)
                                                }
                                                dragOffset -= rowHeightPx
                                            } else if (dragOffset < -rowHeightPx * 0.5f && currentIndex > 0) {
                                                working = working.toMutableList().apply {
                                                    removeAt(currentIndex)
                                                    add(currentIndex - 1, section)
                                                }
                                                dragOffset += rowHeightPx
                                            }
                                        },
                                        onDragEnd = {
                                            dragKey = null
                                            dragOffset = 0f
                                        },
                                        onDragCancel = {
                                            dragKey = null
                                            dragOffset = 0f
                                        }
                                    )
                                },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            AppIcon(
                                id = Icons.dragHandle,
                                modifier = Modifier.size(22.dp),
                                tint = MutedText
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = labelOf(section),
                            color = Color.White,
                            style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .pressTap(role = Role.Checkbox) {
                                    hidden = if (isHidden) hidden - section else hidden + section
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (!isHidden) Blue else Color.Transparent)
                                    .border(
                                        1.5.dp,
                                        if (!isHidden) Blue else Color.White.copy(alpha = 0.4f),
                                        RoundedCornerShape(6.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!isHidden) {
                                    AppIcon(
                                        id = Icons.check,
                                        modifier = Modifier.size(15.dp),
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------- More albums page ----------

@Composable
fun MoreAlbumsScreen(
    state: GalleryState,
    imageLoader: ImageLoader,
    coverBitmaps: Map<Long, ImageBitmap>,
    onBack: () -> Unit,
    onOpenAlbum: (Album, Rect?) -> Unit
) {
    val pal = LocalPalette.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val scrollState = rememberScrollState()
    var viewportHeight by remember { mutableStateOf(0) }
    var isDraggingAlbum by remember { mutableStateOf(false) }
    var containerRoot by remember { mutableStateOf(Rect.Zero) }
    val blurVisible by remember { derivedStateOf { (scrollState.value / 70f).coerceIn(0f, 1f) } }
    val coverBounds = remember { mutableMapOf<String, Rect>() }
    val albums = remember(
        state.items, state.hiddenIds, state.showPrivateAlbum,
        state.pinnedOrder, state.moreOrder, state.emptyAlbums
    ) {
        buildAlbums(
            state.items, state.hiddenIds, state.showPrivateAlbum,
            state.pinnedOrder, state.moreOrder, state.emptyAlbums
        )
    }
    val ordered = remember(albums, state.moreOrder) {
        val index = state.moreOrder.withIndex().associate { it.value to it.index }
        albums.all.sortedWith(
            compareBy<Album> { index[it.key] ?: index[it.key.removePrefix(BUCKET_PREFIX)] ?: Int.MAX_VALUE }
                .thenBy { albums.all.indexOf(it) }
        )
    }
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
                .onSizeChanged { viewportHeight = it.height }
                .onGloballyPositioned { containerRoot = it.boundsInRoot() }
                .layerBackdrop(backdrop)
                .glassBackdropSource(pageBackdrop)
                .trackBackdropPosition(pageBackdrop)
                .verticalScroll(scrollState, enabled = !isDraggingAlbum)
                .padding(top = statusTop + 84.dp, bottom = navBottom + 28.dp)
        ) {
            ReorderableAlbumGrid(
                albums = ordered,
                imageLoader = imageLoader,
                coverBitmaps = coverBitmaps,
                modifier = Modifier.padding(horizontal = 16.dp),
                onCoverBounds = { key, rect -> coverBounds[key] = rect },
                scrollState = scrollState,
                viewportRect = { containerRoot },
                onDraggingChanged = { isDraggingAlbum = it },
                onOpen = { album -> onOpenAlbum(album, coverBounds[album.key]) },
                onReorder = { keys -> state.saveMoreOrder(keys) }
            )
        }
        ProgressiveBlurHeader(
            backdrop = backdrop,
            height = statusTop + 88.dp,
            visible = blurVisible,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        PageHeader(
            backdrop = pageBackdrop,
            title = "More albums",
            statusTop = statusTop,
            onBack = onBack
        )
    }
}

// ---------- Cleanup page ----------

@Composable
fun CleanupScreen(
    state: GalleryState,
    imageLoader: ImageLoader,
    onBack: () -> Unit,
    onDelete: (List<MediaItem>, Offset?) -> Unit
) {
    val pal = LocalPalette.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val visibleItems = remember(state.items, state.hiddenIds, state.showPrivateAlbum) {
        if (state.showPrivateAlbum) state.items else state.items.filter { it.id !in state.hiddenIds }
    }
    val suggestions = remember(visibleItems) { cleanupSuggestions(visibleItems) }
    val total = remember(suggestions) { suggestions.sumOf { it.size } }
    val animations = LocalAnimationsEnabled.current
    var deleteBarRect by remember { mutableStateOf(Rect.Zero) }
    var selected by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val selectedItems = remember(suggestions, selected) { suggestions.filter { it.id in selected } }
    val gridState = rememberLazyGridState()
    val blurVisible by remember {
        derivedStateOf {
            (if (gridState.firstVisibleItemIndex > 0) 1f else gridState.firstVisibleItemScrollOffset / 70f)
                .coerceIn(0f, 1f)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val backdrop = rememberLayerBackdrop {
            drawRect(pal.bg)
            drawContent()
        }
        // Page content recorded for the Glasmio header glass; the header draws outside it.
        val pageBackdrop = io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .glassBackdropSource(pageBackdrop)
                .trackBackdropPosition(pageBackdrop)
                .padding(top = statusTop + 88.dp)
        ) {
            Text(
                text = if (suggestions.isEmpty()) "Nothing to clean up"
                else "${formatSize(total)} can be reclaimed · ${suggestions.size} items over 10 MB",
                color = pal.muted,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.footnote,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
            if (suggestions.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No photos or videos over 10 MB.",
                        color = pal.muted,
                        style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    state = gridState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = 2.dp, end = 2.dp, top = 8.dp,
                        bottom = navBottom + 96.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    gridItems(suggestions, key = { it.id }) { item ->
                        val isSelected = item.id in selected
                        MediaGridTile(
                            item = item,
                            imageLoader = imageLoader,
                            selected = isSelected,
                            showSize = true,
                            modifier = Modifier.animateItem(
                                placementSpec = appSpringFor<IntOffset>(animations),
                                fadeInSpec = tween(220),
                                fadeOutSpec = tween(160)
                            ),
                            onClick = {
                                selected = if (isSelected) selected - item.id else selected + item.id
                            }
                        )
                    }
                }
            }
        }
        GlassScrollPill(
            backdrop = backdrop,
            progress = { gridScrollProgress(gridState) },
            viewportFraction = { gridViewportFraction(gridState) },
            scrollable = suggestions.isNotEmpty() &&
                (gridState.canScrollForward || gridState.canScrollBackward),
            active = gridState.isScrollInProgress,
            trackTop = statusTop + 114.dp,
            trackBottom = navBottom + 92.dp,
            endPadding = 4.dp
        )
        ProgressiveBlurHeader(
            backdrop = backdrop,
            height = statusTop + 88.dp,
            visible = blurVisible,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        PageHeader(
            backdrop = pageBackdrop,
            title = "Cleanup suggestions",
            statusTop = statusTop,
            onBack = onBack
        )
        AnimatedVisibility(
            visible = suggestions.isNotEmpty(),
            enter = if (animations) slideInVertically(appPopSpringFor<IntOffset>(true)) { it } + fadeIn(tween(130)) else fadeIn(snap()),
            exit = if (animations) slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(130)) else fadeOut(snap()),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .onGloballyPositioned { deleteBarRect = it.boundsInRoot() }
                    .padding(bottom = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                PillButton(
                    text = if (selectedItems.isEmpty()) "Select items" else "Delete ${selectedItems.size}",
                    background = Color.White,
                    textColor = Color.Black,
                    enabled = selectedItems.isNotEmpty(),
                    onClick = {
                        val origin = deleteBarRect.takeIf { it.width > 0f }?.center
                        onDelete(selectedItems, origin)
                    }
                )
            }
        }
    }
}

// ---------- Recently deleted page ----------

@Composable
fun TrashScreen(
    state: GalleryState,
    imageLoader: ImageLoader,
    tileBounds: HashMap<Long, Rect>,
    onBack: () -> Unit,
    onRestore: (List<MediaItem>) -> Unit,
    onDeletePermanently: (List<MediaItem>) -> Unit,
    onOpenViewer: (List<MediaItem>, Int, Rect?) -> Unit
) {
    val pal = LocalPalette.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val gridState = rememberLazyGridState()
    val animations = LocalAnimationsEnabled.current
    val blurVisible by remember {
        derivedStateOf {
            (if (gridState.firstVisibleItemIndex > 0) 1f
            else gridState.firstVisibleItemScrollOffset / 70f).coerceIn(0f, 1f)
        }
    }
    val selecting = state.selecting
    val selected = remember(state.trashed, state.selectedIds, selecting) {
        if (selecting) state.trashed.filter { it.id in state.selectedIds } else emptyList()
    }
    var pendingDelete by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var pendingDeleteOrigin by remember { mutableStateOf<Offset?>(null) }
    var actionBarRect by remember { mutableStateOf(Rect.Zero) }

    DisposableEffect(Unit) {
        onDispose {
            if (state.selecting) state.clearSelection()
        }
    }
    BackHandler(enabled = state.selecting) { state.clearSelection() }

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
                .trackBackdropPosition(pageBackdrop)
        ) {
            AnimatedVisibility(
                visible = state.trashed.isEmpty(),
                enter = if (animations) {
                    fadeIn(tween(200)) + scaleIn(appPopSpringFor<Float>(true), initialScale = 0.9f)
                } else {
                    fadeIn(snap())
                },
                exit = if (animations) fadeOut(tween(140)) else fadeOut(snap()),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = "There are no deleted items.",
                    color = pal.muted,
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline
                )
            }
            if (state.trashed.isNotEmpty()) {
                var trashGridRoot by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(state.columns),
                    state = gridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { trashGridRoot = it.positionInRoot() }
                        .pointerInput(selecting) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                if (!state.selecting) return@awaitEachGesture
                                val start = down.position
                                var drag = false
                                var lastId: Long? = null
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    if (event.changes.size > 1) break
                                    val pos = change.position
                                    if (!drag && (pos - start).getDistance() > viewConfiguration.touchSlop) {
                                        val dx = kotlin.math.abs(pos.x - start.x)
                                        val dy = kotlin.math.abs(pos.y - start.y)
                                        if (dx > dy) drag = true else break
                                    }
                                    if (drag) {
                                        change.consume()
                                        val root = trashGridRoot + pos
                                        val hit = tileBounds.entries.firstOrNull { (_, r) -> r.contains(root) }?.key
                                        if (hit != null && hit != lastId) {
                                            lastId = hit
                                            if (hit !in state.selectedIds) state.selectedIds = state.selectedIds + hit
                                        }
                                    }
                                }
                            }
                        },
                    contentPadding = PaddingValues(
                        top = statusTop + 88.dp,
                        bottom = navBottom + 96.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    gridItemsIndexed(state.trashed, key = { _, item -> item.id }) { index, item ->
                        DisposableEffect(item.id) {
                            onDispose { tileBounds.remove(item.id) }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    placementSpec = appSpringFor<IntOffset>(animations),
                                    fadeInSpec = tween(220),
                                    fadeOutSpec = tween(160)
                                )
                                .onGloballyPositioned { coords ->
                                    tileBounds[item.id] = coords.boundsInRoot()
                                }
                        ) {
                            MediaGridTile(
                                item = item,
                                imageLoader = imageLoader,
                                selected = item.id in state.selectedIds,
                                showSize = true,
                                selecting = selecting,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    if (state.selecting) {
                                        state.toggleSelected(item.id)
                                    } else {
                                        onOpenViewer(state.trashed, index, tileBounds[item.id])
                                    }
                                },
                                onLongClick = {
                                    if (!state.selecting) state.startSelecting(item.id)
                                }
                            )
                        }
                    }
                }
            }
            if (state.trashed.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(navBottom + 132.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.5f to pal.bg.copy(alpha = 0.7f),
                                1f to pal.bg.copy(alpha = 0.92f)
                            )
                        )
                )
            }
        }
        GlassScrollPill(
            backdrop = backdrop,
            progress = { gridScrollProgress(gridState) },
            viewportFraction = { gridViewportFraction(gridState) },
            scrollable = state.trashed.isNotEmpty() &&
                (gridState.canScrollForward || gridState.canScrollBackward),
            active = gridState.isScrollInProgress,
            trackTop = statusTop + 96.dp,
            trackBottom = navBottom + 92.dp,
            endPadding = 4.dp
        )
        ProgressiveBlurHeader(
            backdrop = backdrop,
            height = statusTop + 88.dp,
            visible = blurVisible,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        PageHeader(
            backdrop = pageBackdrop,
            title = if (state.selecting) "${selected.size} selected" else "Recently deleted",
            statusTop = statusTop,
            onBack = {
                if (state.selecting) state.clearSelection() else onBack()
            }
        )
        AnimatedVisibility(
            visible = state.trashed.isNotEmpty(),
            enter = if (animations) slideInVertically(appPopSpringFor<IntOffset>(true)) { it } + fadeIn(tween(130)) else fadeIn(snap()),
            exit = if (animations) slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(130)) else fadeOut(snap()),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val targets = if (state.selecting) selected else state.trashed
            val enabled = targets.isNotEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .onGloballyPositioned { actionBarRect = it.boundsInRoot() }
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Destructive: solid red capsule with white text.
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (enabled) Color(0xFFFF453A) else Color(0xFFFF453A).copy(alpha = 0.30f)
                        )
                        .pressTap(enabled = enabled, role = Role.Button) {
                            if (targets.isNotEmpty()) {
                                pendingDeleteOrigin = actionBarRect.takeIf { it.width > 0f }?.center
                                pendingDelete = targets
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (state.selecting) "Delete (${targets.size})" else "Delete all",
                        color = Color.White,
                        style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
                            io.github.neoruaa.glasmio.core.IosTextStyle.Subheadline,
                            io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
                        ]
                    )
                }
                GlasmioButton(
                    onClick = {
                        if (targets.isNotEmpty()) {
                            if (state.selecting) state.clearSelection()
                            onRestore(targets)
                        }
                    },
                    enabled = enabled,
                    emphasis = GlassEmphasis.Prominent,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (state.selecting) "Restore (${targets.size})" else "Restore all")
                }
            }
        }
        if (pendingDelete.isNotEmpty()) {
            ConfirmDeleteDialog(
                title = if (pendingDelete.size == 1) "Delete this item permanently?"
                        else "Delete ${pendingDelete.size} items permanently?",
                message = "This can't be undone.",
                origin = pendingDeleteOrigin,
                onConfirm = {
                    val targets = pendingDelete
                    pendingDelete = emptyList()
                    pendingDeleteOrigin = null
                    if (state.selecting) state.clearSelection()
                    onDeletePermanently(targets)
                },
                onDismiss = {
                    pendingDelete = emptyList()
                    pendingDeleteOrigin = null
                }
            )
        }
    }
}

/** Small grid tile used by Cleanup suggestions. */
@Composable
fun MediaGridTile(
    item: MediaItem,
    imageLoader: ImageLoader,
    selected: Boolean,
    showSize: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selecting: Boolean = true,
    onLongClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val request = remember(item.id, item.uri) {
        ImageRequest.Builder(context).data(if (item.uri.scheme == "file") java.io.File(item.uri.path ?: "") else item.uri).size(ALBUM_COVER_PX).build()
    }
    val gesture = if (onLongClick != null) {
        Modifier.longPressTap(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.tap(role = Role.Button, onClick = onClick)
    }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(Color(0xFF141416))
            .then(gesture)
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
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(20.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                AppIcon(
                    id = Icons.play,
                    modifier = Modifier.size(11.dp),
                    tint = Color.White
                )
            }
        }
        if (showSize) {
            Text(
                text = formatSize(item.size),
                color = Color.White,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
                    io.github.neoruaa.glasmio.core.IosTextStyle.Caption2,
                    io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
                ],
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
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
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(if (selected) Color.White else Color.Black.copy(alpha = 0.35f))
                    .border(1.5.dp, Color.White, androidx.compose.foundation.shape.CircleShape),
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

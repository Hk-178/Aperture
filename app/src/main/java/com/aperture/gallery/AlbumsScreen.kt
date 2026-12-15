package com.aperture.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.util.Locale

private enum class AlbumMenu { TOP }

@Composable
fun AlbumsScreen(
    state: GalleryState,
    imageLoader: ImageLoader,
    onOpenAlbum: (Album) -> Unit,
    onOpenPrivate: () -> Unit,
    onOpenQuickType: (QuickType) -> Unit,
    onRestoreTrashed: (MediaItem) -> Unit,
    onTrashItems: (List<MediaItem>) -> Unit,
    onOpenSettings: () -> Unit,
    onNewAlbum: () -> Unit,
    onOpenCreate: () -> Unit,
    onSelectTab: (MainTab) -> Unit
) {
    val pal = LocalPalette.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val topPad = statusTop + 96.dp
    val bottomPad = navBottom + 92.dp

    var openMenu by remember { mutableStateOf<AlbumMenu?>(null) }
    var adjustOpen by remember { mutableStateOf(false) }
    var cleanupOpen by remember { mutableStateOf(false) }
    var trashOpen by remember { mutableStateOf(false) }
    val contentScroll = rememberScrollState()

    val albums = remember(state.items, state.hiddenIds, state.showPrivateAlbum, state.pinnedAlbums, state.unpinnedAlbums) {
        buildAlbums(state.items, state.hiddenIds, state.showPrivateAlbum, state.pinnedAlbums, state.unpinnedAlbums)
    }
    val allCustom = remember(state.items, state.hiddenIds, state.showPrivateAlbum) {
        customAlbumNames(state.items, state.hiddenIds, state.showPrivateAlbum)
    }
    val visibleItems = remember(state.items, state.hiddenIds, state.showPrivateAlbum) {
        if (state.showPrivateAlbum) state.items else state.items.filter { it.id !in state.hiddenIds }
    }
    val mediaTypes = remember(visibleItems) {
        mediaTypeCounts(visibleItems).filter { it.second > 0 }
    }
    val query = state.query.trim().lowercase(Locale.ROOT)
    val pinned = remember(albums, query) {
        if (query.isEmpty()) albums.pinned
        else albums.pinned.filter { it.name.lowercase(Locale.ROOT).contains(query) }
    }
    val more = remember(albums, query) {
        if (query.isEmpty()) albums.more
        else albums.more.filter { it.name.lowercase(Locale.ROOT).contains(query) }
    }

    BackHandler(enabled = openMenu != null || adjustOpen || cleanupOpen || trashOpen || state.searchOpen) {
        when {
            openMenu != null -> openMenu = null
            adjustOpen -> adjustOpen = false
            cleanupOpen -> cleanupOpen = false
            trashOpen -> trashOpen = false
            state.searchOpen -> state.closeSearch()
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(contentScroll)
                    .padding(top = topPad, bottom = bottomPad)
            ) {
                SectionHeader(
                    title = "Pin",
                    action = "Adjust",
                    actionColor = Blue,
                    onAction = {
                        openMenu = null
                        adjustOpen = true
                    }
                )
                Spacer(Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    pinned.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { album ->
                                AlbumCard(
                                    album = album,
                                    imageLoader = imageLoader,
                                    onClick = { onOpenAlbum(album) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(26.dp))
                SectionHeader(title = "More albums", showChevron = true)
                Spacer(Modifier.height(12.dp))
                if (more.isEmpty()) {
                    Text(
                        text = if (query.isNotEmpty()) "No matching albums" else "No more albums",
                        color = pal.muted,
                        fontSize = 14.sp,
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
                                onClick = { onOpenAlbum(album) },
                                modifier = Modifier.width(116.dp)
                            )
                        }
                    }
                }

                if (mediaTypes.isNotEmpty()) {
                    Spacer(Modifier.height(26.dp))
                    Text(
                        text = "Media types",
                        color = pal.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.9.sp,
                        modifier = Modifier.padding(start = 24.dp, bottom = 10.dp)
                    )
                    SettingsCardShell(pal, modifier = Modifier.padding(horizontal = 16.dp)) {
                        mediaTypes.forEachIndexed { index, (type, count) ->
                            if (index > 0) InsetDivider(pal)
                            CardRow(
                                icon = type.icon,
                                label = type.label,
                                trailing = count.toString(),
                                showChevron = true,
                                onClick = { onOpenQuickType(type) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(26.dp))
                Text(
                    text = "More",
                    color = pal.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.9.sp,
                    modifier = Modifier.padding(start = 24.dp, bottom = 10.dp)
                )
                SettingsCardShell(pal, modifier = Modifier.padding(horizontal = 16.dp)) {
                    var first = true
                    if (state.showPrivateAlbum) {
                        CardRow(
                            icon = R.drawable.ic_lock,
                            label = "Private",
                            showChevron = true,
                            onClick = onOpenPrivate
                        )
                        first = false
                    }
                    if (!first) InsetDivider(pal)
                    CardRow(
                        icon = R.drawable.ic_broom,
                        label = "Cleanup suggestions",
                        showChevron = true,
                        onClick = { cleanupOpen = true }
                    )
                    InsetDivider(pal)
                    CardRow(
                        icon = R.drawable.ic_delete,
                        label = "Recently deleted",
                        trailing = state.trashed.size.toString(),
                        showChevron = true,
                        onClick = { trashOpen = true }
                    )
                }
                Spacer(Modifier.height(20.dp))
            }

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
                    .height(navBottom + 108.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to pal.bg.copy(alpha = 0.86f)
                        )
                    )
            )
        }

        MainTopBar(
            backdrop = backdrop,
            title = "Albums",
            statusTop = statusTop,
            state = state,
            onMenuClick = { openMenu = AlbumMenu.TOP }
        )

        AppBottomBar(
            backdrop = backdrop,
            selected = MainTab.ALBUMS,
            onSelect = onSelectTab,
            modifier = Modifier.align(Alignment.BottomCenter),
            left = NavSideButton(R.drawable.ic_sliders, "Settings", onOpenSettings),
            right = NavSideButton(R.drawable.ic_plus, "New album", onNewAlbum)
        )

        if (openMenu == AlbumMenu.TOP) {
            GlassMenu(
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
        }

        if (adjustOpen) {
            AdjustSheet(
                backdrop = backdrop,
                albumNames = allCustom,
                state = state,
                onDismiss = { adjustOpen = false }
            )
        }

        if (cleanupOpen) {
            CleanupSheet(
                backdrop = backdrop,
                suggestions = cleanupSuggestions(visibleItems),
                onTrash = { list ->
                    cleanupOpen = false
                    onTrashItems(list)
                },
                onDismiss = { cleanupOpen = false }
            )
        }

        if (trashOpen) {
            TrashSheet(
                backdrop = backdrop,
                items = state.trashed,
                onRestore = { item ->
                    onRestoreTrashed(item)
                    trashOpen = false
                },
                onDismiss = { trashOpen = false }
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    action: String? = null,
    actionColor: Color = Color.Unspecified,
    showChevron: Boolean = false,
    onAction: (() -> Unit)? = null
) {
    val pal = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = pal.text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        if (showChevron) {
            Glyph(
                id = R.drawable.ic_chevron_right,
                modifier = Modifier.size(20.dp),
                tint = pal.muted
            )
        }
        if (action != null && onAction != null) {
            Text(
                text = action,
                color = if (actionColor == Color.Unspecified) pal.text else actionColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .pressTap(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun SettingsCardShell(
    pal: AppPalette,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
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
private fun InsetDivider(pal: AppPalette) {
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
            .height(54.dp)
            .pressTap(role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Glyph(
            id = icon,
            modifier = Modifier.size(20.dp),
            tint = pal.text
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            color = pal.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Text(
                text = trailing,
                color = pal.muted,
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        if (showChevron) {
            Glyph(
                id = R.drawable.ic_chevron_right,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(18.dp),
                tint = pal.muted.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun AlbumCard(
    album: Album,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = LocalPalette.current
    val context = LocalContext.current
    val cover = album.cover
    val request = remember(cover?.id, cover?.uri) {
        cover?.let {
            ImageRequest.Builder(context)
                .data(it.uri)
                .size(THUMB_PX)
                .build()
        }
    }
    val coverShape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .pressTap(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(coverShape)
                .background(if (pal.isLight) Color(0xFFE6E6E9) else Color(0xFF19191C))
        ) {
            if (request != null) {
                AsyncImage(
                    model = request,
                    contentDescription = album.name,
                    imageLoader = imageLoader,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF2B2B30), Color(0xFF151517))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Glyph(
                        id = placeholderIcon(album.key),
                        modifier = Modifier.size(36.dp),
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
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "${album.items.size} ${if (album.items.size == 1) "item" else "items"}",
            color = pal.muted,
            fontSize = 11.5.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
        )
    }
}

private fun placeholderIcon(key: String): Int = when (key) {
    ALBUM_FAVOURITES -> R.drawable.ic_heart
    ALBUM_VIDEOS -> R.drawable.ic_video
    ALBUM_PRIVATE -> R.drawable.ic_lock
    ALBUM_RECENT, ALBUM_CAMERA, ALBUM_SCREENSHOTS -> R.drawable.ic_photos
    else -> R.drawable.ic_folder
}

@Composable
private fun AdjustSheet(
    backdrop: Backdrop,
    albumNames: List<String>,
    state: GalleryState,
    onDismiss: () -> Unit
) {
    val pal = LocalPalette.current
    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(
            backdrop = backdrop,
            onDismiss = onDismiss,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .heightIn(max = 580.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 10.dp)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(pal.text.copy(alpha = 0.28f))
                )
                Text(
                    text = "Adjust pinned albums",
                    color = pal.text,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 16.dp)
                )
                Text(
                    text = "Recent, Camera, Videos, Screenshots and Favourites stay in Pin. App albums are pinned by default. Pick more albums to add there.",
                    color = pal.muted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 12.dp)
                )
                if (albumNames.isEmpty()) {
                    Text(
                        text = "No custom albums yet.",
                        color = pal.muted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 18.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(scrollState)
                    ) {
                        albumNames.forEach { rawName ->
                            val key = BUCKET_PREFIX + rawName
                            val pinned = state.isPinned(key)
                            val count = state.items.count { it.bucket == rawName && it.id !in state.hiddenIds }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = rawName,
                                    color = pal.text,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "$count",
                                    color = pal.muted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                )
                                val pillShape = RoundedCornerShape(50)
                                Box(
                                    modifier = Modifier
                                        .height(34.dp)
                                        .clip(pillShape)
                                        .background(
                                            if (pinned) Blue else pal.text.copy(alpha = 0.12f)
                                        )
                                        .pressTap(role = Role.Button) { state.setPinned(key, !pinned) }
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (pinned) "Pinned" else "Pin",
                                        color = if (pinned) Color.White else pal.text,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 12.dp)
                ) {
                    GlassPillButton(
                        text = "Done",
                        backdrop = backdrop,
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }
    }
}

@Composable
private fun CleanupSheet(
    backdrop: Backdrop,
    suggestions: List<MediaItem>,
    onTrash: (List<MediaItem>) -> Unit,
    onDismiss: () -> Unit
) {
    val pal = LocalPalette.current
    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(
            backdrop = backdrop,
            onDismiss = onDismiss,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 10.dp, bottom = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(pal.text.copy(alpha = 0.28f))
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Cleanup suggestions",
                    color = pal.text,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                if (suggestions.isEmpty()) {
                    Text(
                        text = "No duplicate or very large files found.",
                        color = pal.muted,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(18.dp))
                    GlassPillButton(
                        text = "Done",
                        backdrop = backdrop,
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                } else {
                    Text(
                        text = "Extra copies and very large videos. Review the list before you delete.",
                        color = pal.muted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(scrollState)
                    ) {
                        suggestions.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.name,
                                    color = pal.text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = formatSize(item.size),
                                    color = pal.muted,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassPillButton(
                            text = "Cancel",
                            backdrop = backdrop,
                            onClick = onDismiss,
                            primary = false
                        )
                        Spacer(Modifier.width(10.dp))
                        GlassPillButton(
                            text = "Delete ${suggestions.size}",
                            backdrop = backdrop,
                            onClick = { onTrash(suggestions) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrashSheet(
    backdrop: Backdrop,
    items: List<MediaItem>,
    onRestore: (MediaItem) -> Unit,
    onDismiss: () -> Unit
) {
    val pal = LocalPalette.current
    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(
            backdrop = backdrop,
            onDismiss = onDismiss,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 10.dp, bottom = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(pal.text.copy(alpha = 0.28f))
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Recently deleted",
                    color = pal.text,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                if (items.isEmpty()) {
                    Text(
                        text = "There are no deleted items to restore.",
                        color = pal.muted,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(scrollState)
                    ) {
                        items.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.name,
                                    color = pal.text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(10.dp))
                                val pillShape = RoundedCornerShape(50)
                                Box(
                                    modifier = Modifier
                                        .height(32.dp)
                                        .clip(pillShape)
                                        .background(pal.text.copy(alpha = 0.12f))
                                        .pressTap(role = Role.Button) { onRestore(item) }
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Restore",
                                        color = pal.text,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                GlassPillButton(
                    text = "Done",
                    backdrop = backdrop,
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

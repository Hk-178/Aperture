package com.aperture.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.util.Locale

private enum class AlbumMenu { TOP, PLUS }

@Composable
fun AlbumsScreen(
    state: GalleryState,
    imageLoader: ImageLoader,
    onOpenAlbum: (Album) -> Unit,
    onOpenSettings: () -> Unit,
    onNewAlbum: () -> Unit,
    onOpenCreate: () -> Unit,
    onSelectTab: (MainTab) -> Unit
) {
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val topPad = statusTop + 96.dp
    val bottomPad = navBottom + 92.dp

    var openMenu by remember { mutableStateOf<AlbumMenu?>(null) }
    var adjustOpen by remember { mutableStateOf(false) }
    val contentScroll = rememberScrollState()

    val albums = remember(state.items, state.hiddenIds, state.showPrivateAlbum, state.pinnedAlbums) {
        buildAlbums(state.items, state.hiddenIds, state.showPrivateAlbum, state.pinnedAlbums)
    }
    val allCustom = remember(state.items, state.hiddenIds, state.showPrivateAlbum) {
        customAlbumNames(state.items, state.hiddenIds, state.showPrivateAlbum)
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

    BackHandler(enabled = openMenu != null || adjustOpen || state.searchOpen) {
        when {
            openMenu != null -> openMenu = null
            adjustOpen -> adjustOpen = false
            state.searchOpen -> state.closeSearch()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val backdrop = rememberLayerBackdrop {
            drawRect(Color.Black)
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
                    verticalArrangement = Arrangement.spacedBy(16.dp)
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
                Text(
                    text = "More albums",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(Modifier.height(12.dp))

                if (more.isEmpty()) {
                    Text(
                        text = if (query.isNotEmpty()) "No matching albums" else "No more albums",
                        color = MutedText,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                } else {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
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
                Spacer(Modifier.height(20.dp))
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusTop + 118.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black,
                            0.72f to Color.Black.copy(alpha = 0.9f),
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
                            1f to Color.Black.copy(alpha = 0.82f)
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
            left = null,
            right = NavSideButton(R.drawable.ic_plus, "Add") {
                openMenu = if (openMenu == AlbumMenu.PLUS) null else AlbumMenu.PLUS
            }
        )

        when (openMenu) {
            AlbumMenu.TOP -> GlassMenu(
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

            AlbumMenu.PLUS -> GlassMenu(
                backdrop = backdrop,
                entries = listOf(
                    MenuEntry(label = "New album", onClick = onNewAlbum),
                    MenuEntry(label = "Collage & movie", onClick = onOpenCreate)
                ),
                onDismiss = { openMenu = null },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = navBottom + 78.dp),
                width = 224.dp
            )

            null -> Unit
        }

        if (adjustOpen) {
            AdjustSheet(
                backdrop = backdrop,
                albumNames = allCustom,
                state = state,
                onDismiss = { adjustOpen = false }
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    action: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = action,
            color = Color.White.copy(alpha = 0.82f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .tap(role = Role.Button, onClick = onAction)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun AlbumCard(
    album: Album,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverSize: Dp? = null
) {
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
    val coverShape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .tap(role = Role.Button, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (coverSize != null) Modifier.size(coverSize) else Modifier.aspectRatio(1f))
                .clip(coverShape)
                .background(Color(0xFF19191C))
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
                    .border(1.dp, Color.White.copy(alpha = 0.08f), coverShape)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = album.name,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${album.items.size} ${if (album.items.size == 1) "item" else "items"}",
            color = MutedText,
            fontSize = 11.5.sp,
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

private fun placeholderIcon(key: String): Int = when (key) {
    ALBUM_FAVOURITES -> R.drawable.ic_heart
    ALBUM_VIDEOS -> R.drawable.ic_video
    ALBUM_PRIVATE -> R.drawable.ic_folder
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
    var scrollState = rememberScrollState()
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
                    .background(Color.White.copy(alpha = 0.28f))
            )
            Text(
                text = "Adjust pinned albums",
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 16.dp)
            )
            Text(
                text = "Recent, Camera, Videos, Screenshots and Favourites stay in Pin. Pick more albums to add there.",
                color = MutedText,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 12.dp)
            )
            if (albumNames.isEmpty()) {
                Text(
                    text = "No custom albums yet.",
                    color = MutedText,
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
                        val pinned = key in state.pinnedAlbums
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
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$count",
                                color = MutedText,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )
                            val pillShape = RoundedCornerShape(50)
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(pillShape)
                                    .background(
                                        if (pinned) Color.White else Color.White.copy(alpha = 0.12f)
                                    )
                                    .tap(role = Role.Button) { state.setPinned(key, !pinned) }
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (pinned) "Pinned" else "Pin",
                                    color = if (pinned) Color.Black else Color.White,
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

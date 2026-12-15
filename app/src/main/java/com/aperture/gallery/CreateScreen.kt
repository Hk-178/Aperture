package com.aperture.gallery

import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

private enum class CreateTool(val label: String, val icon: Int) {
    COLLAGE("Collage", R.drawable.ic_collage),
    STICKERS("Stickers", R.drawable.ic_stickers),
    VIDEO_EDITOR("Video Editor", R.drawable.ic_video_editor),
    PHOTO_AGENT("Photo Agent", R.drawable.ic_sparkles),
    AI_ERASER("AI Eraser", R.drawable.ic_eraser),
    AI_PORTRAIT("AI Portrait Glow", R.drawable.ic_portrait)
}

@Composable
fun CreateScreen(
    state: GalleryState,
    imageLoader: ImageLoader,
    onOpenSettings: () -> Unit,
    onSelectTab: (MainTab) -> Unit,
    onLaunchVideoEditor: (MediaItem) -> Unit,
    onSaveCollage: (List<Uri>, Int) -> Unit
) {
    val pal = LocalPalette.current
    val context = LocalContext.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val topPad = statusTop + 96.dp
    val bottomPad = navBottom + 92.dp
    var menuOpen by remember { mutableStateOf(false) }
    var collageOpen by remember { mutableStateOf(false) }
    var videoPickerOpen by remember { mutableStateOf(false) }

    BackHandler(enabled = menuOpen || videoPickerOpen) {
        if (menuOpen) menuOpen = false
        if (videoPickerOpen) videoPickerOpen = false
    }

    if (collageOpen) {
        CollageEditor(
            state = state,
            imageLoader = imageLoader,
            onDone = { collageOpen = false },
            onSave = { uris, cols ->
                onSaveCollage(uris, cols)
                collageOpen = false
            }
        )
        return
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF2A1240), Color(0xFF0B0614), Color.Black)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = topPad, bottom = bottomPad)
            ) {
                Text(
                    text = "Popular",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 2.dp, bottom = 12.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CreateTool.entries.chunked(3).forEach { rowTools ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowTools.forEach { tool ->
                                CreateTile(
                                    tool = tool,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        when (tool) {
                                            CreateTool.COLLAGE -> collageOpen = true
                                            CreateTool.VIDEO_EDITOR -> videoPickerOpen = true
                                            else -> Toast.makeText(
                                                context,
                                                "${tool.label} is coming soon",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                )
                            }
                            repeat(3 - rowTools.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        MainTopBar(
            backdrop = backdrop,
            title = "Create",
            statusTop = statusTop,
            state = state,
            onMenuClick = { menuOpen = true },
            showSearch = false
        )

        AppBottomBar(
            backdrop = backdrop,
            selected = MainTab.CREATE,
            onSelect = onSelectTab,
            modifier = Modifier.align(Alignment.BottomCenter),
            left = null,
            right = null
        )

        if (menuOpen) {
            GlassMenu(
                backdrop = backdrop,
                entries = listOf(
                    MenuEntry(label = "Settings", onClick = onOpenSettings)
                ),
                onDismiss = { menuOpen = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = statusTop + 68.dp, end = 16.dp),
                width = 190.dp
            )
        }

        if (videoPickerOpen) {
            VideoPickerSheet(
                state = state,
                imageLoader = imageLoader,
                onPick = { item ->
                    videoPickerOpen = false
                    onLaunchVideoEditor(item)
                },
                onDismiss = { videoPickerOpen = false }
            )
        }
    }
}

@Composable
private fun CreateTile(
    tool: CreateTool,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .height(118.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.09f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .pressTap(role = Role.Button, onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF7C4DFF).copy(alpha = 0.28f)),
            contentAlignment = Alignment.Center
        ) {
            Glyph(
                id = tool.icon,
                modifier = Modifier.size(22.dp),
                tint = Color.White
            )
        }
        Spacer(Modifier.height(9.dp))
        Text(
            text = tool.label,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VideoPickerSheet(
    state: GalleryState,
    imageLoader: ImageLoader,
    onPick: (MediaItem) -> Unit,
    onDismiss: () -> Unit
) {
    val pal = LocalPalette.current
    val context = LocalContext.current
    val videos = remember(state.items, state.hiddenIds) {
        state.items.filter { it.isVideo && it.id !in state.hiddenIds }.asReversed().take(60)
    }
    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(
            backdrop = rememberLayerBackdrop { drawRect(Color.Black); drawContent() },
            onDismiss = onDismiss,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(top = 10.dp, bottom = 18.dp)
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
                    text = "Video Editor",
                    color = pal.text,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Pick a clip to trim in your system video editor.",
                    color = pal.muted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
                )
                if (videos.isEmpty()) {
                    Text(
                        text = "No videos on this device yet.",
                        color = pal.muted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        videos.forEach { item ->
                            val request = remember(item.id, item.uri) {
                                ImageRequest.Builder(context).data(item.uri).size(96).build()
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(62.dp)
                                    .pressTap(role = Role.Button) { onPick(item) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = request,
                                    contentDescription = item.name,
                                    imageLoader = imageLoader,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        color = pal.text,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatDuration(item.durationMs),
                                        color = pal.muted,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                GlassPillButton(
                    text = "Cancel",
                    backdrop = rememberLayerBackdrop { drawRect(Color.Black); drawContent() },
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun CollageEditor(
    state: GalleryState,
    imageLoader: ImageLoader,
    onDone: () -> Unit,
    onSave: (List<Uri>, Int) -> Unit
) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var pickerOpen by remember { mutableStateOf(true) }
    val photos = remember(state.items, state.hiddenIds) {
        state.items.filter { !it.isVideo && it.id !in state.hiddenIds }.asReversed()
    }
    val cols = when (selected.size) {
        0, 1 -> 2
        2, 3, 4 -> 2
        5, 6 -> 3
        else -> 3
    }

    BackHandler(enabled = true) {
        if (pickerOpen) pickerOpen = false else onDone()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF2A1240), Color(0xFF0B0614), Color.Black)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassCircleButton(
                    backdrop = rememberLayerBackdrop { drawRect(Color.Black); drawContent() },
                    icon = R.drawable.ic_back,
                    contentDescription = "Back",
                    onClick = onDone
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Collage",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${selected.size}/9",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected.isEmpty()) {
                        Text(
                            text = "Pick 2 to 9 photos",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            selected.chunked(cols).forEach { rowItems ->
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    rowItems.forEach { item ->
                                        val request = remember(item.id, item.uri) {
                                            ImageRequest.Builder(context).data(item.uri).size(480).build()
                                        }
                                        AsyncImage(
                                            model = request,
                                            contentDescription = item.name,
                                            imageLoader = imageLoader,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(6.dp))
                                        )
                                    }
                                    repeat(cols - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassPillButton(
                    text = if (selected.isEmpty()) "Add photos" else "Edit photos",
                    backdrop = rememberLayerBackdrop { drawRect(Color.Black); drawContent() },
                    onClick = { pickerOpen = true },
                    primary = false,
                    modifier = Modifier.weight(1f)
                )
                GlassPillButton(
                    text = "Save PNG",
                    backdrop = rememberLayerBackdrop { drawRect(Color.Black); drawContent() },
                    enabled = selected.size in 2..9,
                    onClick = { onSave(selected.map { it.uri }, cols) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (pickerOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF2000000))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Choose photos",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${selected.size}/9",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (photos.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No photos on this device yet.",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 14.sp
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            items(photos, key = { it.id }) { item ->
                                val order = selected.indexOfFirst { it.id == item.id }
                                val isSelected = order >= 0
                                val request = remember(item.id, item.uri) {
                                    ImageRequest.Builder(context).data(item.uri).size(THUMB_PX).build()
                                }
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .background(Color(0xFF141416))
                                        .tap(role = Role.Button) {
                                            selected = when {
                                                isSelected -> selected.filterNot { it.id == item.id }
                                                selected.size < 9 -> selected + item
                                                else -> selected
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
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.35f))
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(5.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) Color.White else Color.Black.copy(alpha = 0.35f))
                                            .border(1.5.dp, Color.White, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Text(
                                                text = (order + 1).toString(),
                                                color = Color.Black,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        GlassPillButton(
                            text = if (selected.isEmpty()) "Close" else "Use ${selected.size} photos",
                            backdrop = rememberLayerBackdrop { drawRect(Color.Black); drawContent() },
                            onClick = { pickerOpen = false }
                        )
                    }
                }
            }
        }
    }
}

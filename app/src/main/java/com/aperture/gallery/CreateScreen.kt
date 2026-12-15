package com.aperture.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

@Composable
fun CreateScreen(
    state: GalleryState,
    onOpenSettings: () -> Unit,
    onSelectTab: (MainTab) -> Unit,
    onSearch: () -> Unit
) {
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val topPad = statusTop + 96.dp
    val bottomPad = navBottom + 92.dp
    var menuOpen by remember { mutableStateOf(false) }

    BackHandler(enabled = menuOpen) {
        menuOpen = false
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
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = topPad, bottom = bottomPad)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CreateCard(
                        title = "Collage",
                        subtitle = "Mix photos in one frame",
                        icon = R.drawable.ic_photos,
                        modifier = Modifier.weight(1f)
                    )
                    CreateCard(
                        title = "Movie",
                        subtitle = "Turn clips into a film",
                        icon = R.drawable.ic_video,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(18.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(CardColor)
                        .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp))
                        .padding(18.dp)
                ) {
                    Text(
                        text = "A small gallery first",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Collage and movie tools are not part of this minimal build. Photos, albums and the full-screen viewer are ready to use.",
                        color = MutedText,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }

        MainTopBar(
            backdrop = backdrop,
            title = "Create",
            statusTop = statusTop,
            state = state,
            onMenuClick = { menuOpen = true },
            onSearchClick = onSearch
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
    }
}

@Composable
private fun CreateCard(
    title: String,
    subtitle: String,
    icon: Int,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .height(156.dp)
            .clip(shape)
            .background(CardColor)
            .border(1.dp, Color.White.copy(alpha = 0.06f), shape)
            .padding(15.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            Glyph(
                id = icon,
                modifier = Modifier.size(22.dp),
                tint = Color.White.copy(alpha = 0.9f)
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = title,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = MutedText,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            maxLines = 2
        )
    }
}

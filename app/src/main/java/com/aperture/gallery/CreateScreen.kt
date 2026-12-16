package com.aperture.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

private enum class CreateTool(val label: String, val icon: Int) {
    PHOTO_EDITOR("Photo Editor", Icons.edit),
    VIDEO_EDITOR("Video Editor", Icons.videoEditor),
    COLLAGE_MAKER("Collage Maker", Icons.collage)
}

@Composable
fun CreateScreen(
    onOpenSettings: () -> Unit
) {
    val pal = LocalPalette.current
    val animations = LocalAnimationsEnabled.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val topPad = statusTop + 96.dp
    val bottomPad = navBottom + 92.dp
    var menuOpen by remember { mutableStateOf(false) }
    var openTool by remember { mutableStateOf<CreateTool?>(null) }

    BackHandler(enabled = menuOpen || openTool != null) {
        when {
            menuOpen -> menuOpen = false
            openTool != null -> openTool = null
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
            AnimatedContent(
                targetState = openTool,
                transitionSpec = {
                    if (animations) {
                        (slideInHorizontally(appSpringFor<IntOffset>(true)) { it / 4 } + fadeIn()) togetherWith
                            (slideOutHorizontally(appSpringFor<IntOffset>(true)) { -it / 6 } + fadeOut())
                    } else {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    }
                },
                label = "create-page"
            ) { tool ->
                if (tool == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF231238), Color(0xFF0B0614), Color.Black)
                                )
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 16.dp, end = 16.dp, top = topPad, bottom = bottomPad)
                        ) {
                            Text(
                                text = "Create",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 2.dp, bottom = 12.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CreateTool.entries.forEach { item ->
                                    CreateTile(
                                        tool = item,
                                        modifier = Modifier.weight(1f),
                                        onClick = { openTool = item }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    ComingSoonPage(tool = tool)
                }
            }
        }

        if (openTool == null) {
            MainTopBar(
                backdrop = backdrop,
                title = "Create",
                statusTop = statusTop,
                onMenuClick = { menuOpen = true },
                showSearch = false
            )
        } else {
            PageHeader(
                backdrop = backdrop,
                title = openTool?.label.orEmpty(),
                statusTop = statusTop,
                onBack = { openTool = null }
            )
        }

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
private fun ComingSoonPage(tool: CreateTool) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(shape)
                    .background(Color(0xFF7C4DFF).copy(alpha = 0.24f)),
                contentAlignment = Alignment.Center
            ) {
                Glyph(
                    id = tool.icon,
                    modifier = Modifier.size(38.dp),
                    tint = Color.White
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Coming soon",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "This isn't built yet and may arrive in a future version.",
                color = MutedText,
                fontSize = 14.5.sp,
                textAlign = TextAlign.Center,
                lineHeight = 21.sp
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

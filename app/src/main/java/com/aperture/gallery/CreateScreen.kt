package com.aperture.gallery

import io.github.neoruaa.glasmio.glass.glassBackdropSource
import io.github.neoruaa.glasmio.glass.trackBackdropPosition

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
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

private enum class CreateTool(
    val label: String,
    val description: String,
    val icon: Int
) {
    PHOTO_EDITOR(
        "Photo Editor",
        "Crop, adjust and add filters to photos",
        Icons.edit
    ),
    VIDEO_EDITOR(
        "Video Editor",
        "Trim, crop and adjust your videos",
        Icons.videoEditor
    ),
    COLLAGE_MAKER(
        "Collage Maker",
        "Combine photos into a single layout",
        Icons.collage
    )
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
    var menuAnchor by remember { mutableStateOf(Rect.Zero) }
    var openTool by remember { mutableStateOf<CreateTool?>(null) }

    BackHandler(enabled = menuOpen || openTool != null) {
        when {
            menuOpen -> menuOpen = false
            openTool != null -> openTool = null
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val backdrop = rememberLayerBackdrop {
            drawRect(Color.Black)
            drawContent()
        }
        // Page content recorded for Glasmio glass; the menu draws outside.
        val pageBackdrop = io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .glassBackdropSource(pageBackdrop)
                .trackBackdropPosition(pageBackdrop)
        ) {
            AnimatedContent(
                targetState = openTool,
                transitionSpec = {
                    if (animations) {
                        if (targetState != null) {
                            (slideInHorizontally(appSpringFor<IntOffset>(true)) { it / 3 } + fadeIn(tween(140))) togetherWith
                                (slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(120)))
                        } else {
                            (slideInHorizontally(tween(240)) { -it / 4 } + fadeIn(tween(140))) togetherWith
                                (slideOutHorizontally(appSpringFor<IntOffset>(true)) { it / 3 } + fadeOut(tween(120)))
                        }
                    } else {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    }
                },
                label = "create-page",
                modifier = Modifier.fillMaxSize()
            ) { tool ->
                if (tool == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 16.dp, end = 16.dp, top = topPad, bottom = bottomPad)
                        ) {
                            Text(
                                text = "Choose a tool",
                                color = Color.White.copy(alpha = 0.62f),
                                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
                                    io.github.neoruaa.glasmio.core.IosTextStyle.Footnote,
                                    io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
                                ],
                                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                CreateTool.entries.forEach { item ->
                                    CreateTile(
                                        tool = item,
                                        modifier = Modifier.fillMaxWidth(),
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

        AnimatedContent(
            targetState = openTool,
            transitionSpec = {
                if (animations) {
                    if (targetState == null) {
                        (slideInHorizontally(tween(240)) { -it / 3 } + fadeIn(tween(140))) togetherWith
                            (slideOutHorizontally(tween(200)) { it / 3 } + fadeOut(tween(120)))
                    } else {
                        (slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(140))) togetherWith
                            (slideOutHorizontally(tween(200)) { -it / 3 } + fadeOut(tween(120)))
                    }
                } else {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                }
            },
            label = "create-topbar",
            modifier = Modifier.fillMaxWidth()
        ) { tool ->
            if (tool == null) {
                MainTopBar(
                    backdrop = pageBackdrop,
                    title = "Create",
                    statusTop = statusTop,
                    onMenuClick = { menuOpen = true },
                    showSearch = false,
                    onMenuBounds = { menuAnchor = it }
                )
            } else {
                PageHeader(
                    backdrop = pageBackdrop,
                    title = tool.label,
                    statusTop = statusTop,
                    onBack = { openTool = null }
                )
            }
        }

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
                    .background(Color.White.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                AppIcon(
                    id = tool.icon,
                    modifier = Modifier.size(38.dp),
                    tint = Color.White
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Coming soon",
                color = Color.White,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.title2
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "This isn't built yet and may arrive in a future version.",
                color = Color.White.copy(alpha = 0.62f),
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline,
                textAlign = TextAlign.Center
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
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier = modifier
            .heightIn(min = 104.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.10f), Color(0xFF141414))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .pressTap(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(
                id = tool.icon,
                modifier = Modifier.size(28.dp),
                tint = Color.White
            )
        }
        Spacer(Modifier.width(15.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tool.label,
                color = Color.White,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.headline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = tool.description,
                color = Color.White.copy(alpha = 0.62f),
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.footnote
            )
        }
        Spacer(Modifier.width(8.dp))
        AppIcon(
            id = Icons.chevronRight,
            modifier = Modifier.size(20.dp),
            tint = Color.White.copy(alpha = 0.55f)
        )
    }
}

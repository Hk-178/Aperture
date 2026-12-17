package com.aperture.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

private enum class SettingsMenu { SORT, EDIT }

private data class SettingsRoute(
    val aboutOpen: Boolean,
    val aboutSub: AboutSubPage?
) {
    val depth: Int get() = if (aboutSub != null) 2 else if (aboutOpen) 1 else 0
}

private enum class AboutSubPage(val title: String) {
    AGREEMENT("Aperture User Agreement"),
    PRIVACY("Aperture Privacy Notice"),
    LICENCES("Open source licences")
}

@Composable
fun SettingsScreen(
    state: GalleryState,
    onBack: () -> Unit,
    onOpenGooglePhotos: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var aboutOpen by remember { mutableStateOf(false) }
    var aboutSub by remember { mutableStateOf<AboutSubPage?>(null) }
    ScreenTracker.current = when {
        aboutSub != null -> "Settings About sub-page"
        aboutOpen -> "Settings About"
        else -> "Settings"
    }

    BackHandler(enabled = aboutSub != null || aboutOpen) {
        if (aboutSub != null) aboutSub = null else aboutOpen = false
    }

    val animations = LocalAnimationsEnabled.current
    val route = SettingsRoute(aboutOpen, aboutSub)
    AnimatedContent(
        targetState = route,
        transitionSpec = {
            if (!animations) {
                fadeIn(snap()) togetherWith fadeOut(snap())
            } else if (targetState.depth > initialState.depth) {
                (slideInHorizontally(tween(260)) { it } + fadeIn(tween(140))) togetherWith
                    (slideOutHorizontally(tween(220)) { -it / 4 } + fadeOut(tween(120)))
            } else {
                (slideInHorizontally(tween(240)) { -it / 4 } + fadeIn(tween(140))) togetherWith
                    (slideOutHorizontally(tween(240)) { it } + fadeOut(tween(140)))
            }
        },
        label = "settings-page",
        modifier = Modifier.fillMaxSize()
    ) { current ->
        when {
            current.aboutSub != null -> AboutSubScreen(
                page = current.aboutSub,
                onBack = { aboutSub = null }
            )
            current.aboutOpen -> AboutScreen(
                onBack = { aboutOpen = false },
                onOpenSub = { aboutSub = it }
            )
            else -> SettingsMain(
                state = state,
                onBack = onBack,
                onOpenGooglePhotos = onOpenGooglePhotos,
                onOpenPermissions = onOpenPermissions,
                onOpenAbout = { aboutOpen = true },
                onOpenUrl = onOpenUrl
            )
        }
    }
}

@Composable
private fun SettingsMain(
    state: GalleryState,
    onBack: () -> Unit,
    onOpenGooglePhotos: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val pal = LocalPalette.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val density = LocalDensity.current
    var openMenu by remember { mutableStateOf<SettingsMenu?>(null) }
    var sortRect by remember { mutableStateOf(Rect.Zero) }
    var editRect by remember { mutableStateOf(Rect.Zero) }
    val scrollState = rememberScrollState()
    var viewportHeight by remember { mutableStateOf(0) }

    BackHandler(enabled = openMenu != null) { openMenu = null }
    BackHandler(enabled = openMenu == null) { onBack() }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val backdrop = rememberLayerBackdrop {
            drawRect(pal.bg)
            drawContent()
        }
        val blurVisible by remember {
            derivedStateOf { (scrollState.value / 70f).coerceIn(0f, 1f) }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { viewportHeight = it.height }
                    .verticalScroll(scrollState)
                    .padding(start = 16.dp, end = 16.dp, top = statusTop + 88.dp, bottom = navBottom + 32.dp)
            ) {
                SectionLabel("Backup")
                SettingsCard {
                    SettingsNavRow(
                        title = "Back up to Google Photos",
                        icon = Icons.googlePhotos,
                        untintedIcon = true,
                        onClick = onOpenGooglePhotos
                    )
                }

                Spacer(Modifier.height(22.dp))
                SectionLabel("Browsing")
                SettingsCard {
                    SettingsNavRow(
                        title = "Sort",
                        value = if (state.sortAtBottom) "Newest at bottom" else "Newest at top",
                        trailingIcon = Icons.chevronUpDown,
                        modifier = Modifier.onGloballyPositioned { sortRect = it.boundsInRoot() },
                        onClick = { openMenu = SettingsMenu.SORT }
                    )
                    CardDivider()
                    ToggleRow(
                        title = "Autoplay videos without sound",
                        checked = state.autoplayMuted,
                        onCheckedChange = { state.updateAutoplayMuted(it) }
                    )
                }

                Spacer(Modifier.height(22.dp))
                SectionLabel("More")
                SettingsCard {
                    SettingsNavRow(
                        title = "Edited-file saving behaviour",
                        value = state.editSaving.label,
                        trailingIcon = Icons.chevronUpDown,
                        modifier = Modifier.onGloballyPositioned { editRect = it.boundsInRoot() },
                        onClick = { openMenu = SettingsMenu.EDIT }
                    )
                    CardDivider()
                    SettingsNavRow(
                        title = "Permissions",
                        onClick = onOpenPermissions
                    )
                }

                Spacer(Modifier.height(22.dp))
                SettingsCard {
                    SettingsNavRow(
                        title = "About Aperture",
                        onClick = onOpenAbout
                    )
                    CardDivider()
                    SettingsNavRow(
                        title = "Help and feedback",
                        onClick = { onOpenUrl("https://github.com/Hk-178/Aperture/issues") }
                    )
                }

                Spacer(Modifier.height(24.dp))
                Text(
                    text = "Aperture 1.0.2",
                    color = pal.text.copy(alpha = 0.35f),
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 8.dp)
                )
            }

        }

        GlassScrollPill(
            backdrop = backdrop,
            progress = {
                val max = scrollState.maxValue
                if (max <= 0) 0f else scrollState.value.toFloat() / max
            },
            viewportFraction = {
                val viewport = viewportHeight.coerceAtLeast(1).toFloat()
                val max = scrollState.maxValue.coerceAtLeast(0).toFloat()
                (viewport / (viewport + max).coerceAtLeast(1f)).coerceIn(0.05f, 1f)
            },
            scrollable = scrollState.maxValue > 0,
            active = scrollState.isScrollInProgress,
            trackTop = statusTop + 84.dp,
            trackBottom = navBottom + 24.dp,
            endPadding = 4.dp
        )

        ProgressiveBlurHeader(
            backdrop = backdrop,
            height = statusTop + 96.dp,
            visible = blurVisible,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        PageHeader(
            backdrop = backdrop,
            title = "Settings",
            statusTop = statusTop,
            onBack = onBack
        )

        fun menuModifier(rect: Rect): Modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(
                top = with(density) { rect.bottom.toDp() } + 6.dp,
                end = 16.dp
            )

        GlassMenu(
            backdrop = backdrop,
            entries = listOf(
                MenuEntry(
                    label = "Newest at bottom",
                    checked = state.sortAtBottom,
                    onClick = { state.updateSortAtBottom(true) }
                ),
                MenuEntry(
                    label = "Newest at top",
                    checked = !state.sortAtBottom,
                    onClick = { state.updateSortAtBottom(false) }
                )
            ),
            onDismiss = { openMenu = null },
            visible = openMenu == SettingsMenu.SORT,
            modifier = menuModifier(sortRect),
            origin = TransformOrigin(1f, 0f)
        )
        GlassMenu(
            backdrop = backdrop,
            entries = EditSaving.entries.map { option ->
                MenuEntry(
                    label = option.label,
                    checked = state.editSaving == option,
                    onClick = { state.updateEditSaving(option) }
                )
            },
            onDismiss = { openMenu = null },
            visible = openMenu == SettingsMenu.EDIT,
            modifier = menuModifier(editRect),
            width = 220.dp,
            origin = TransformOrigin(1f, 0f)
        )
    }
}

@Composable
private fun AboutScreen(
    onBack: () -> Unit,
    onOpenSub: (AboutSubPage) -> Unit
) {
    val pal = LocalPalette.current
    val context = LocalContext.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0.2"
    }
    val scrollState = rememberScrollState()
    var viewportHeight by remember { mutableStateOf(0) }
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val backdrop = rememberLayerBackdrop {
            drawRect(Color.Black)
            drawContent()
        }
        val blurVisible by remember {
            derivedStateOf { (scrollState.value / 70f).coerceIn(0f, 1f) }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { viewportHeight = it.height }
                    .verticalScroll(scrollState)
                    .padding(start = 16.dp, end = 16.dp, top = statusTop + 88.dp, bottom = navBottom + 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black)
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(Icons.appIcon),
                        contentDescription = "Aperture app icon",
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Aperture",
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Version: $version",
                    color = MutedText,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Your photos and videos, kept local.",
                    color = pal.text.copy(alpha = 0.88f),
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "No account. No cloud uploads. No ads.",
                    color = pal.muted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(26.dp))
                SettingsCard {
                    SettingsNavRow(
                        title = "Aperture User Agreement",
                        onClick = { onOpenSub(AboutSubPage.AGREEMENT) }
                    )
                    CardDivider()
                    SettingsNavRow(
                        title = "Aperture Privacy Notice",
                        onClick = { onOpenSub(AboutSubPage.PRIVACY) }
                    )
                    CardDivider()
                    SettingsNavRow(
                        title = "Open source licences",
                        onClick = { onOpenSub(AboutSubPage.LICENCES) }
                    )
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "made with love 💗",
                    color = pal.muted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        GlassScrollPill(
            backdrop = backdrop,
            progress = {
                val max = scrollState.maxValue
                if (max <= 0) 0f else scrollState.value.toFloat() / max
            },
            viewportFraction = {
                val viewport = viewportHeight.coerceAtLeast(1).toFloat()
                val max = scrollState.maxValue.coerceAtLeast(0).toFloat()
                (viewport / (viewport + max).coerceAtLeast(1f)).coerceIn(0.05f, 1f)
            },
            scrollable = scrollState.maxValue > 0,
            active = scrollState.isScrollInProgress,
            trackTop = statusTop + 84.dp,
            trackBottom = navBottom + 24.dp,
            endPadding = 4.dp
        )

        ProgressiveBlurHeader(
            backdrop = backdrop,
            height = statusTop + 96.dp,
            visible = blurVisible,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        PageHeader(
            backdrop = backdrop,
            title = "About Aperture",
            statusTop = statusTop,
            onBack = onBack
        )
    }
}

@Composable
private fun AboutSubScreen(
    page: AboutSubPage,
    onBack: () -> Unit
) {
    val pal = LocalPalette.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val scrollState = rememberScrollState()
    var viewportHeight by remember { mutableStateOf(0) }
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val backdrop = rememberLayerBackdrop {
            drawRect(Color.Black)
            drawContent()
        }
        val blurVisible by remember {
            derivedStateOf { (scrollState.value / 70f).coerceIn(0f, 1f) }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { viewportHeight = it.height }
                    .verticalScroll(scrollState)
                    .padding(start = 22.dp, end = 22.dp, top = statusTop + 90.dp, bottom = navBottom + 32.dp)
            ) {
                val bodyStyle = 15.sp
                val line = 22.sp
                val body = pal.text.copy(alpha = 0.86f)
                when (page) {
                    AboutSubPage.AGREEMENT -> {
                        Paragraph(
                            "Use Aperture only with photos and videos you have the right to view and change.",
                            body, bodyStyle, line
                        )
                        Paragraph(
                            "Aperture is provided as it is, without warranty. You are responsible for anything you delete, move, rename, convert or share.",
                            body, bodyStyle, line
                        )
                    }
                    AboutSubPage.PRIVACY -> {
                        Paragraph(
                            "Everything stays on this device. Your photos, videos, settings and lists are not uploaded, and no data is collected.",
                            body, bodyStyle, line
                        )
                        Paragraph(
                            "No account, analytics, ads, crash reports or location tracking. The network is used only when you open a link or an external app, which follows its own privacy policy.",
                            body, bodyStyle, line
                        )
                    }
                    AboutSubPage.LICENCES -> {
                        Paragraph(
                            "Jetpack Compose, Coil and Backdrop (AndroidLiquidGlass) are used under the Apache License 2.0.",
                            body, bodyStyle, line
                        )
                        Paragraph(
                            "UI icons from Phosphor Icons (MIT License). The Aperture launcher mark and Google Photos brand mark are original vectors.",
                            body, bodyStyle, line
                        )
                    }
                }
            }
        }

        GlassScrollPill(
            backdrop = backdrop,
            progress = {
                val max = scrollState.maxValue
                if (max <= 0) 0f else scrollState.value.toFloat() / max
            },
            viewportFraction = {
                val viewport = viewportHeight.coerceAtLeast(1).toFloat()
                val max = scrollState.maxValue.coerceAtLeast(0).toFloat()
                (viewport / (viewport + max).coerceAtLeast(1f)).coerceIn(0.05f, 1f)
            },
            scrollable = scrollState.maxValue > 0,
            active = scrollState.isScrollInProgress,
            trackTop = statusTop + 86.dp,
            trackBottom = navBottom + 24.dp,
            endPadding = 4.dp
        )

        ProgressiveBlurHeader(
            backdrop = backdrop,
            height = statusTop + 96.dp,
            visible = blurVisible,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        PageHeader(
            backdrop = backdrop,
            title = page.title,
            statusTop = statusTop,
            onBack = onBack
        )
    }
}

@Composable
private fun Paragraph(text: String, color: Color, size: androidx.compose.ui.unit.TextUnit, line: androidx.compose.ui.unit.TextUnit) {
    Text(
        text = text,
        color = color,
        fontSize = size,
        lineHeight = line,
        modifier = Modifier.padding(bottom = 14.dp)
    )
}


@Composable
private fun SectionLabel(text: String) {
    val pal = LocalPalette.current
    Text(
        text = text,
        color = pal.muted,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.7.sp,
        modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 10.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    val pal = LocalPalette.current
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(pal.card)
            .border(1.dp, pal.divider, shape),
        content = content
    )
}

@Composable
private fun CardDivider() {
    val pal = LocalPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(1.dp)
            .background(pal.divider)
    )
}

@Composable
private fun SettingsNavRow(
    title: String,
    value: String? = null,
    icon: Int? = null,
    untintedIcon: Boolean = false,
    trailingIcon: Int = Icons.chevronRight,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val pal = LocalPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .pressTap(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Glyph(
                id = icon,
                modifier = Modifier.size(24.dp),
                tint = if (untintedIcon) Color.Unspecified else pal.text
            )
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = title,
            color = pal.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 20.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (value != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                color = pal.muted,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(max = 170.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Glyph(
            id = trailingIcon,
            modifier = Modifier.size(18.dp),
            tint = pal.muted.copy(alpha = 0.75f)
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null
) {
    val pal = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = pal.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 20.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = pal.muted,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        ToggleSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

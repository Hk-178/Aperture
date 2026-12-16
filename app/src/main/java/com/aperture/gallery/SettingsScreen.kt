package com.aperture.gallery

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class SettingsMenu { SORT, EDIT }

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
    val animations = LocalAnimationsEnabled.current
    val scope = rememberCoroutineScope()
    var aboutOpen by remember { mutableStateOf(false) }
    var aboutSub by remember { mutableStateOf<AboutSubPage?>(null) }
    // Previous pages stay composed underneath. These values scrub their open transition.
    val aboutProgress = remember { Animatable(if (animations) 0f else 1f) }
    val subProgress = remember { Animatable(if (animations) 0f else 1f) }

    LaunchedEffect(aboutOpen) {
        if (aboutOpen) {
            if (animations) aboutProgress.animateTo(1f, appSpringSpec(true)) else aboutProgress.snapTo(1f)
        }
    }
    LaunchedEffect(aboutSub) {
        if (aboutSub != null) {
            if (animations) subProgress.animateTo(1f, appSpringSpec(true)) else subProgress.snapTo(1f)
        }
    }

    fun closeSub() {
        scope.launch {
            if (animations) subProgress.animateTo(0f, appSpringSpec(true)) else subProgress.snapTo(0f)
            aboutSub = null
            subProgress.snapTo(0f)
        }
    }

    fun closeAbout() {
        scope.launch {
            if (animations) aboutProgress.animateTo(0f, appSpringSpec(true)) else aboutProgress.snapTo(0f)
            aboutOpen = false
            aboutProgress.snapTo(0f)
        }
    }

    /* Predictive back: scrub the top page's open transition, then close it. */
    val topSub = aboutSub
    PredictiveBackHandler(enabled = topSub != null || aboutOpen) { flow ->
        val anim = if (topSub != null) subProgress else aboutProgress
        var committed = false
        try {
            flow.collect { event ->
                val q = event.progress.coerceIn(0f, 1f)
                anim.snapTo((1f - q).coerceIn(0f, 1f))
            }
            committed = true
        } catch (e: CancellationException) {
            scope.launch {
                if (animations) anim.animateTo(1f, appSpringSpec(true)) else anim.snapTo(1f)
            }
            throw e
        }
        if (committed) {
            if (animations) anim.animateTo(0f, appSpringSpec(true)) else anim.snapTo(0f)
            if (topSub != null) {
                aboutSub = null
                subProgress.snapTo(0f)
            } else {
                aboutOpen = false
                aboutProgress.snapTo(0f)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        SettingsMain(
            state = state,
            onBack = onBack,
            onOpenGooglePhotos = onOpenGooglePhotos,
            onOpenPermissions = onOpenPermissions,
            onOpenAbout = { aboutOpen = true },
            onOpenUrl = onOpenUrl
        )

        if (aboutOpen || aboutProgress.value > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .graphicsLayer {
                        val p = aboutProgress.value.coerceIn(0f, 1f)
                        alpha = p
                        scaleX = 0.94f + 0.06f * p
                        scaleY = 0.94f + 0.06f * p
                    }
            ) {
                AboutScreen(
                    onBack = { closeAbout() },
                    onOpenSub = { aboutSub = it }
                )
            }
        }

        if (aboutSub != null || subProgress.value > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .graphicsLayer {
                        val p = subProgress.value.coerceIn(0f, 1f)
                        alpha = p
                        scaleX = 0.94f + 0.06f * p
                        scaleY = 0.94f + 0.06f * p
                    }
            ) {
                AboutSubScreen(page = aboutSub ?: AboutSubPage.AGREEMENT, onBack = { closeSub() })
            }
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

    BackHandler(enabled = openMenu != null) { openMenu = null }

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
                SectionLabel("Sharing")
                SettingsCard {
                    ToggleRow(
                        title = "Erase personal information",
                        subtitle = "Remove location and hidden data when you share",
                        checked = state.eraseExifOnShare,
                        onCheckedChange = { state.updateEraseExifOnShare(it) }
                    )
                    CardDivider()
                    ToggleRow(
                        title = "Compatibility",
                        subtitle = "Share photos as JPEG so more apps can open them",
                        checked = state.compatShare,
                        onCheckedChange = { state.updateCompatShare(it) }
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
                    ToggleRow(
                        title = "Show Private album",
                        subtitle = "Add a Private album and hide items there",
                        checked = state.showPrivateAlbum,
                        onCheckedChange = { state.updateShowPrivateAlbum(it) }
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
                    text = "Aperture 1.0",
                    color = pal.text.copy(alpha = 0.35f),
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 8.dp)
                )
            }

            ProgressiveBlurHeader(
                backdrop = backdrop,
                height = statusTop + 96.dp,
                visible = blurVisible,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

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

        when (openMenu) {
            SettingsMenu.SORT -> GlassMenu(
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
                modifier = menuModifier(sortRect),
                origin = TransformOrigin(1f, 0f)
            )

            SettingsMenu.EDIT -> GlassMenu(
                backdrop = backdrop,
                entries = EditSaving.entries.map { option ->
                    MenuEntry(
                        label = option.label,
                        checked = state.editSaving == option,
                        onClick = { state.updateEditSaving(option) }
                    )
                },
                onDismiss = { openMenu = null },
                modifier = menuModifier(editRect),
                width = 220.dp,
                origin = TransformOrigin(1f, 0f)
            )

            null -> Unit
        }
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
        }.getOrNull() ?: "1.0"
    }
    val scrollState = rememberScrollState()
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
                    .verticalScroll(scrollState)
                    .padding(start = 16.dp, end = 16.dp, top = statusTop + 88.dp, bottom = navBottom + 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(Icons.appIcon),
                    contentDescription = "Aperture icon",
                    modifier = Modifier.size(88.dp)
                )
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
                Spacer(Modifier.height(28.dp))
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
            }
            ProgressiveBlurHeader(
                backdrop = backdrop,
                height = statusTop + 96.dp,
                visible = blurVisible,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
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
                    .verticalScroll(scrollState)
                    .padding(start = 22.dp, end = 22.dp, top = statusTop + 90.dp, bottom = navBottom + 32.dp)
            ) {
                val bodyStyle = 15.sp
                val line = 22.sp
                val body = pal.text.copy(alpha = 0.86f)
                when (page) {
                    AboutSubPage.AGREEMENT -> {
                        Paragraph(
                            "Aperture is a local gallery app for the photos and videos on this device. By using Aperture you agree to use it only with media you have the right to view and change.",
                            body, bodyStyle, line
                        )
                        Paragraph(
                            "Aperture is provided as it is, without a warranty. You are responsible for any file you delete, move, rename, convert or share with Aperture.",
                            body, bodyStyle, line
                        )
                        Paragraph(
                            "Aperture does not create an account, does not connect to a server and does not show ads.",
                            body, bodyStyle, line
                        )
                    }
                    AboutSubPage.PRIVACY -> {
                        Paragraph(
                            "Aperture works fully offline. It reads the photos and videos on this device and shows them to you. It does not upload any file or any data.",
                            body, bodyStyle, line
                        )
                        Paragraph(
                            "Aperture collects nothing: no account, no analytics, no crash reports, no advertising identifiers and no location data. Settings and small lists (such as pinned albums and hidden items) stay only on this device.",
                            body, bodyStyle, line
                        )
                        Paragraph(
                            "Aperture only uses the network when you tap a link or an external app, such as Google Lens, Google Photos or the issues page. Those apps have their own privacy rules.",
                            body, bodyStyle, line
                        )
                    }
                    AboutSubPage.LICENCES -> {
                        LicenceTitle("Jetpack Compose")
                        Paragraph("UI toolkit. Copyright The Android Open Source Project. Apache License 2.0.", body, bodyStyle, line)
                        LicenceTitle("Coil")
                        Paragraph("Image loading library. Copyright Coil Contributors. Apache License 2.0.", body, bodyStyle, line)
                        LicenceTitle("Backdrop (AndroidLiquidGlass)")
                        Paragraph("Liquid glass drawing library. Copyright Kyant0. Apache License 2.0.", body, bodyStyle, line)
                        LicenceTitle("Icons")
                        Paragraph("Icon templates from open-symbols: Lucide (ISC License) and Font Awesome (CC BY 4.0).", body, bodyStyle, line)
                    }
                }
            }
            ProgressiveBlurHeader(
                backdrop = backdrop,
                height = statusTop + 96.dp,
                visible = blurVisible,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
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
private fun LicenceTitle(text: String) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 4.dp)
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

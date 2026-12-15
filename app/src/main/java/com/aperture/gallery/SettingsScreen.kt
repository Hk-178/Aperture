package com.aperture.gallery

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

private enum class SettingsMenu { SORT, MODE, EDIT }

@Composable
fun SettingsScreen(
    state: GalleryState,
    onBack: () -> Unit,
    onOpenGooglePhotos: () -> Unit,
    onOpenPermissions: () -> Unit
) {
    val pal = LocalPalette.current
    val context = LocalContext.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val density = LocalDensity.current
    var aboutOpen by remember { mutableStateOf(false) }
    var helpOpen by remember { mutableStateOf(false) }
    var openMenu by remember { mutableStateOf<SettingsMenu?>(null) }
    var sortRect by remember { mutableStateOf(Rect.Zero) }
    var modeRect by remember { mutableStateOf(Rect.Zero) }
    var editRect by remember { mutableStateOf(Rect.Zero) }
    val scrollState = rememberScrollState()

    BackHandler(enabled = true) {
        when {
            openMenu != null -> openMenu = null
            aboutOpen -> aboutOpen = false
            helpOpen -> helpOpen = false
            else -> onBack()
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
                    .verticalScroll(scrollState)
                    .padding(start = 16.dp, end = 16.dp, top = statusTop + 88.dp, bottom = navBottom + 32.dp)
            ) {
                SectionLabel("Backup")
                SettingsCard(pal) {
                    SettingsNavRow(
                        title = "Back up to Google Photos",
                        icon = R.drawable.ic_google_photos,
                        untintedIcon = true,
                        onClick = onOpenGooglePhotos
                    )
                }

                Spacer(Modifier.height(22.dp))
                SectionLabel("Browsing")
                SettingsCard(pal) {
                    SettingsNavRow(
                        title = "Sort",
                        value = if (state.sortAtBottom) "Newest at bottom" else "Newest at top",
                        trailingIcon = R.drawable.ic_chevron_up_down,
                        modifier = Modifier.onGloballyPositioned { sortRect = it.boundsInRoot() },
                        onClick = { openMenu = SettingsMenu.SORT }
                    )
                    CardDivider(pal)
                    SettingsNavRow(
                        title = "Photo display mode",
                        value = state.displayMode.label,
                        trailingIcon = R.drawable.ic_chevron_up_down,
                        modifier = Modifier.onGloballyPositioned { modeRect = it.boundsInRoot() },
                        onClick = { openMenu = SettingsMenu.MODE }
                    )
                    CardDivider(pal)
                    ToggleRow(
                        title = "Autoplay videos without sound",
                        checked = state.autoplayMuted,
                        onCheckedChange = { state.updateAutoplayMuted(it) }
                    )
                }

                Spacer(Modifier.height(22.dp))
                SectionLabel("Sharing")
                SettingsCard(pal) {
                    ToggleRow(
                        title = "Erase personal information",
                        subtitle = "Remove location and hidden data when you share",
                        checked = state.eraseExifOnShare,
                        onCheckedChange = { state.updateEraseExifOnShare(it) }
                    )
                    CardDivider(pal)
                    ToggleRow(
                        title = "Compatibility",
                        subtitle = "Share photos as JPEG so more apps can open them",
                        checked = state.compatShare,
                        onCheckedChange = { state.updateCompatShare(it) }
                    )
                }

                Spacer(Modifier.height(22.dp))
                SectionLabel("More")
                SettingsCard(pal) {
                    SettingsNavRow(
                        title = "Edited-file saving behaviour",
                        value = state.editSaving.label,
                        trailingIcon = R.drawable.ic_chevron_up_down,
                        modifier = Modifier.onGloballyPositioned { editRect = it.boundsInRoot() },
                        onClick = { openMenu = SettingsMenu.EDIT }
                    )
                    CardDivider(pal)
                    ToggleRow(
                        title = "Show Private album",
                        subtitle = "Add a Private album and hide items there",
                        checked = state.showPrivateAlbum,
                        onCheckedChange = { state.updateShowPrivateAlbum(it) }
                    )
                    CardDivider(pal)
                    SettingsNavRow(
                        title = "Permissions",
                        onClick = onOpenPermissions
                    )
                }

                Spacer(Modifier.height(22.dp))
                SettingsCard(pal) {
                    SettingsNavRow(
                        title = "About Photos",
                        onClick = { aboutOpen = true }
                    )
                    CardDivider(pal)
                    SettingsNavRow(
                        title = "Help and feedback",
                        onClick = { helpOpen = true }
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

            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusTop + 96.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to pal.bg,
                            0.72f to pal.bg.copy(alpha = 0.9f),
                            1f to Color.Transparent
                        )
                    )
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = statusTop)
                .padding(horizontal = 16.dp)
                .height(58.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassCircleButton(
                backdrop = backdrop,
                icon = R.drawable.ic_back,
                contentDescription = "Back",
                onClick = onBack
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "Settings",
                color = pal.text,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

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
                width = 244.dp
            )

            SettingsMenu.MODE -> GlassMenu(
                backdrop = backdrop,
                entries = DisplayMode.entries.map { mode ->
                    MenuEntry(
                        label = mode.label,
                        checked = state.displayMode == mode,
                        onClick = { state.updateDisplayMode(mode) }
                    )
                },
                onDismiss = { openMenu = null },
                modifier = menuModifier(modeRect),
                width = 220.dp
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
                width = 244.dp
            )

            null -> Unit
        }

        if (aboutOpen) {
            GlassDialog(
                backdrop = backdrop,
                onDismiss = { aboutOpen = false }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Glyph(
                            id = R.drawable.ic_photos,
                            modifier = Modifier.size(24.dp),
                            tint = Color.Black
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Aperture",
                            color = pal.text,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Version 1.0",
                            color = pal.muted,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "A small gallery for your local photos and videos. No account, no cloud, no ads.",
                    color = pal.text.copy(alpha = 0.86f),
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "CREDITS",
                    color = pal.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Icons: SF Symbol templates from OrchardKit/open-symbols — Lucide (ISC) and Font Awesome (CC BY 4.0).\nLiquid glass: Backdrop by Kyant0 (Apache 2.0).",
                    color = pal.muted,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(20.dp))
                GlassPillButton(
                    text = "Close",
                    backdrop = backdrop,
                    onClick = { aboutOpen = false },
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }

        if (helpOpen) {
            GlassDialog(
                backdrop = backdrop,
                onDismiss = { helpOpen = false }
            ) {
                Text(
                    text = "Help and feedback",
                    color = pal.text,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Aperture reads photos and videos from this device. Tap a photo to open it, use the layout button to change the grid, and use the filter button to show one type of item. Hidden items move to the Private album when Show Private album is on.",
                    color = pal.text.copy(alpha = 0.86f),
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassPillButton(
                        text = "Email feedback",
                        backdrop = backdrop,
                        primary = false,
                        onClick = {
                            val intent = Intent(
                                Intent.ACTION_SENDTO,
                                Uri.parse("mailto:feedback@aperture.app")
                            ).putExtra(Intent.EXTRA_SUBJECT, "Aperture feedback")
                            runCatching { context.startActivity(intent) }
                        }
                    )
                    Spacer(Modifier.width(10.dp))
                    GlassPillButton(
                        text = "Close",
                        backdrop = backdrop,
                        onClick = { helpOpen = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val pal = LocalPalette.current
    Text(
        text = text,
        color = pal.muted,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.9.sp,
        modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 10.dp)
    )
}

@Composable
private fun SettingsCard(pal: AppPalette, content: @Composable ColumnScope.() -> Unit) {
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
private fun CardDivider(pal: AppPalette) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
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
    trailingIcon: Int = R.drawable.ic_chevron_right,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val pal = LocalPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (value == null && icon != null) 58.dp else 56.dp)
            .pressTap(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (value != null) {
            Text(
                text = value,
                color = pal.muted,
                fontSize = 14.sp,
                maxLines = 1,
                modifier = Modifier.padding(start = 10.dp)
            )
        }
        Glyph(
            id = trailingIcon,
            modifier = Modifier
                .padding(start = 6.dp)
                .size(18.dp),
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
            .height(if (subtitle == null) 56.dp else 68.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = pal.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = pal.muted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        ToggleSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

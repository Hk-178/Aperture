package com.aperture.gallery

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

val PureBlack = Color.Black
val GlassTint = Color(0x5C000000)
val PanelTint = Color(0xB80C0C0E)
val CardColor = Color(0xFF161618)
val FieldColor = Color(0x66000000)
val MutedText = Color(0xFF9C9CA2)
val HeartRed = Color(0xFFFF3B5C)

enum class MainTab(val label: String, @DrawableRes val icon: Int) {
    PHOTOS("Photos", R.drawable.ic_photos),
    ALBUMS("Albums", R.drawable.ic_albums),
    CREATE("Create", R.drawable.ic_create)
}

data class NavSideButton(
    @DrawableRes val icon: Int,
    val description: String,
    val onClick: () -> Unit
)

fun Modifier.glass(
    backdrop: Backdrop,
    shape: Shape,
    tint: Color = GlassTint,
    blurRadius: Dp = 10.dp,
    lensHeight: Dp = 8.dp,
    lensAmount: Dp = 18.dp
): Modifier = drawBackdrop(
    backdrop = backdrop,
    shape = { shape },
    effects = {
        vibrancy()
        blur(blurRadius.toPx())
        lens(lensHeight.toPx(), lensAmount.toPx())
    },
    onDrawSurface = { drawRect(tint) }
)

fun Modifier.tap(
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClick: () -> Unit
): Modifier = clickable(
    interactionSource = null,
    indication = null,
    enabled = enabled,
    role = role,
    onClick = onClick
)

@Composable
fun Glyph(
    @DrawableRes id: Int,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    contentDescription: String? = null
) {
    Image(
        painter = painterResource(id),
        contentDescription = contentDescription,
        modifier = modifier,
        colorFilter = ColorFilter.tint(tint)
    )
}

@Composable
fun statusTopPadding(): Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

@Composable
fun navBottomPadding(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

@Composable
fun ApertureTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color.White,
            onPrimary = Color.Black,
            background = PureBlack,
            onBackground = Color.White,
            surface = CardColor,
            onSurface = Color.White
        ),
        content = content
    )
}

@Composable
fun GlassCircleButton(
    backdrop: Backdrop,
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    tint: Color = Color.White,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .size(size)
            .glass(
                backdrop = backdrop,
                shape = CircleShape,
                tint = if (enabled) GlassTint else Color(0x33000000),
                blurRadius = 8.dp,
                lensHeight = 6.dp,
                lensAmount = 14.dp
            )
            .clip(CircleShape)
            .tap(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Glyph(
            id = icon,
            modifier = Modifier.size(iconSize),
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            contentDescription = contentDescription
        )
    }
}

@Composable
fun GlassPillButton(
    text: String,
    backdrop: Backdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .height(44.dp)
            .glass(
                backdrop = backdrop,
                shape = shape,
                tint = if (primary) Color(0x52FFFFFF) else GlassTint,
                blurRadius = 12.dp,
                lensHeight = 8.dp,
                lensAmount = 16.dp
            )
            .clip(shape)
            .tap(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) Color.White else Color.White.copy(alpha = 0.4f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun MainTopBar(
    backdrop: Backdrop,
    title: String,
    statusTop: Dp,
    state: GalleryState,
    onMenuClick: () -> Unit,
    showSearch: Boolean = true,
    onSearchClick: (() -> Unit)? = null,
    leadingBack: (() -> Unit)? = null,
    titleSize: TextUnit = 34.sp
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = statusTop)
            .padding(horizontal = 16.dp)
            .height(58.dp)
    ) {
        if (state.searchOpen) {
            SearchField(
                backdrop = backdrop,
                query = state.query,
                onQueryChange = { state.query = it },
                onClose = { state.closeSearch() },
                placeholder = if (title == "Albums") "Search albums" else "Search photos"
            )
        } else {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingBack != null) {
                    GlassCircleButton(
                        backdrop = backdrop,
                        icon = R.drawable.ic_back,
                        contentDescription = "Back",
                        onClick = leadingBack
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = if (leadingBack != null) 28.sp else titleSize,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = if (leadingBack == null) 4.dp else 0.dp)
                )
                if (showSearch) {
                    GlassCircleButton(
                        backdrop = backdrop,
                        icon = R.drawable.ic_search,
                        contentDescription = "Search",
                        onClick = { if (onSearchClick != null) onSearchClick() else state.openSearch() }
                    )
                    Spacer(Modifier.width(8.dp))
                }
                GlassCircleButton(
                    backdrop = backdrop,
                    icon = R.drawable.ic_more,
                    contentDescription = "More options",
                    onClick = onMenuClick
                )
            }
        }
    }
}

@Composable
private fun SearchField(
    backdrop: Backdrop,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    placeholder: String
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val shape = RoundedCornerShape(50)
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .glass(
                backdrop = backdrop,
                shape = shape,
                tint = Color(0x990A0A0C),
                blurRadius = 16.dp,
                lensHeight = 8.dp,
                lensAmount = 18.dp
            )
            .clip(shape)
            .padding(start = 15.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Glyph(
            id = R.drawable.ic_search,
            modifier = Modifier.size(18.dp),
            tint = Color.White.copy(alpha = 0.75f)
        )
        Spacer(Modifier.width(9.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = Color.White.copy(alpha = 0.48f),
                    fontSize = 15.sp,
                    maxLines = 1
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .tap { onClose() },
            contentAlignment = Alignment.Center
        ) {
            Glyph(
                id = R.drawable.ic_close,
                modifier = Modifier.size(16.dp),
                tint = Color.White.copy(alpha = 0.85f),
                contentDescription = "Close search"
            )
        }
    }
}

@Composable
fun AppBottomBar(
    backdrop: Backdrop,
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    left: NavSideButton? = null,
    right: NavSideButton? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                if (left != null) {
                    GlassCircleButton(
                        backdrop = backdrop,
                        icon = left.icon,
                        contentDescription = left.description,
                        onClick = left.onClick
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                NavPill(
                    backdrop = backdrop,
                    selected = selected,
                    onSelect = onSelect,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 300.dp)
                        .height(56.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                if (right != null) {
                    GlassCircleButton(
                        backdrop = backdrop,
                        icon = right.icon,
                        contentDescription = right.description,
                        onClick = right.onClick
                    )
                }
            }
        }
    }
}

@Composable
private fun NavPill(
    backdrop: Backdrop,
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .glass(
                backdrop = backdrop,
                shape = RoundedCornerShape(50),
                tint = GlassTint,
                blurRadius = 14.dp,
                lensHeight = 10.dp,
                lensAmount = 22.dp
            )
            .clip(RoundedCornerShape(50))
    ) {
        val progress by animateFloatAsState(
            targetValue = selected.ordinal.toFloat(),
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f),
            label = "main-tab"
        )
        val tabWidth = maxWidth / 3
        Box(
            modifier = Modifier
                .offset(x = tabWidth * progress)
                .padding(4.dp)
                .width(tabWidth - 8.dp)
                .fillMaxHeight()
                .glass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(50),
                    tint = Color(0x3DFFFFFF),
                    blurRadius = 8.dp,
                    lensHeight = 6.dp,
                    lensAmount = 14.dp
                )
        )
        Row(modifier = Modifier.matchParentSize()) {
            MainTab.entries.forEach { tab ->
                val isSelected = tab == selected
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .tap(role = Role.Tab) { onSelect(tab) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Glyph(
                        id = tab.icon,
                        modifier = Modifier.size(17.dp),
                        tint = Color.White.copy(alpha = if (isSelected) 1f else 0.66f)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = tab.label,
                        color = Color.White.copy(alpha = if (isSelected) 1f else 0.66f),
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

data class MenuEntry(
    val label: String,
    @DrawableRes val icon: Int? = null,
    val checked: Boolean? = null,
    val header: Boolean = false,
    val enabled: Boolean = true,
    val onClick: (() -> Unit)? = null
)

@Composable
fun BoxScope.GlassMenu(
    backdrop: Backdrop,
    entries: List<MenuEntry>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 236.dp
) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .tap(role = null) { onDismiss() }
    )
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .width(width)
            .glass(
                backdrop = backdrop,
                shape = shape,
                tint = PanelTint,
                blurRadius = 20.dp,
                lensHeight = 10.dp,
                lensAmount = 22.dp
            )
            .clip(shape)
            .tap(role = null) {}
            .padding(vertical = 6.dp)
    ) {
        entries.forEach { entry ->
            if (entry.header) {
                Text(
                    text = entry.label,
                    color = MutedText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 4.dp)
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .tap(enabled = entry.enabled, role = Role.Button) {
                            entry.onClick?.invoke()
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (entry.icon != null) {
                        Glyph(
                            id = entry.icon,
                            modifier = Modifier.size(18.dp),
                            tint = if (entry.enabled) Color.White else Color.White.copy(alpha = 0.35f)
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(
                        text = entry.label,
                        color = if (entry.enabled) Color.White else Color.White.copy(alpha = 0.35f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (entry.checked != null) {
                        Spacer(Modifier.width(8.dp))
                        if (entry.checked) {
                            Glyph(
                                id = R.drawable.ic_check,
                                modifier = Modifier.size(18.dp),
                                tint = Color.White
                            )
                        } else {
                            Spacer(Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BoxScope.GlassBottomSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .tap(role = null) { onDismiss() }
    )
    val shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    Column(
        modifier = modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .glass(
                backdrop = backdrop,
                shape = shape,
                tint = PanelTint,
                blurRadius = 22.dp,
                lensHeight = 12.dp,
                lensAmount = 26.dp
            )
            .clip(shape)
            .tap(role = null) {}
            .navigationBarsPadding(),
        content = content
    )
}

@Composable
fun BoxScope.GlassDialog(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .imePadding()
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.28f))
                .tap(role = null) { onDismiss() }
        )
        val shape = RoundedCornerShape(28.dp)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 22.dp)
                .fillMaxWidth()
                .glass(
                    backdrop = backdrop,
                    shape = shape,
                    tint = PanelTint,
                    blurRadius = 24.dp,
                    lensHeight = 12.dp,
                    lensAmount = 26.dp
                )
                .clip(shape)
                .tap(role = null) {}
                .padding(22.dp),
            content = content
        )
    }
}

@Composable
fun ToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 3.dp,
        label = "switch-knob"
    )
    Box(
        modifier = modifier
            .width(48.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(if (checked) Color.White else Color(0xFF3A3A3D))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
    ) {
        Box(
            modifier = Modifier
                .offset(x = knobOffset)
                .align(Alignment.CenterStart)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) Color.Black else Color.White)
        )
    }
}

@Composable
fun DarkInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(FieldColor)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, color = Color.White.copy(alpha = 0.42f), fontSize = 15.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
            cursorBrush = SolidColor(Color.White),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

package com.aperture.gallery

import android.content.Context
import androidx.activity.compose.BackHandler
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.core.glasmioTypography
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.GlassSurfaceStyle
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioSearchBar
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.ui.GlasmioSwitch
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioAlertFieldGroup
import io.github.neoruaa.glasmio.ui.GlasmioAlertTextField
import io.github.neoruaa.glasmio.ui.GlasmioActionSheetContent
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.glass.render.Backdrop as GlasmioBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioMenuSeparator
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioTextField
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableConfiguration
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// One place for the app font. Drop another font file in res/font and change
// this to switch the whole app.
val AppFontFamily: FontFamily = FontFamily(Font(R.font.inter))

val PureBlack = Color.Black
val GlassTint = Color(0x5C000000)
val PanelTint = Color(0xCC111113)
val CardColor = Color(0xFF161618)
val DialogColor = Color(0xFF1C1C1E)
val FieldColor = Color(0x66000000)
val MutedText = Color(0xFF9C9CA2)
val HeartRed = Color(0xFFFF3B5C)
val Blue = Color(0xFF0A84FF)
val SwitchOff = Color(0xFF39393D)

data class AppPalette(
    val bg: Color,
    val text: Color,
    val muted: Color,
    val card: Color,
    val cardAlt: Color,
    val divider: Color,
    val field: Color,
    val glassTint: Color,
    val panelTint: Color,
    val pillTint: Color,
    val isLight: Boolean
)

/** Aperture is dark only. */
val DarkPalette = AppPalette(
    bg = Color.Black,
    text = Color.White,
    muted = MutedText,
    card = DialogColor,
    cardAlt = CardColor,
    divider = Color.White.copy(alpha = 0.08f),
    field = Color(0xFF0C0C0E),
    glassTint = GlassTint,
    panelTint = PanelTint,
    pillTint = Color(0x3DFFFFFF),
    isLight = false
)

val LocalPalette = compositionLocalOf { DarkPalette }
val LocalAnimationsEnabled = compositionLocalOf { true }

/**
 * False while a full-screen transition is animating: glass surfaces draw a flat tint instead of
 * recomputing backdrop blur every frame.
 */
val LocalGlassEnabled = compositionLocalOf { true }

fun systemAnimationsEnabled(context: Context): Boolean {
    val resolver = context.contentResolver
    val animator = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    val transition = Settings.Global.getFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f)
    val window = Settings.Global.getFloat(resolver, Settings.Global.WINDOW_ANIMATION_SCALE, 1f)
    return animator != 0f && transition != 0f && window != 0f
}

const val SPRING_DAMPING = 0.82f
const val SPRING_STIFFNESS = 300f

fun <T> appSpringFor(animations: Boolean): FiniteAnimationSpec<T> =
    if (animations) spring(dampingRatio = SPRING_DAMPING, stiffness = SPRING_STIFFNESS) else snap()

fun appSpringSpec(animations: Boolean): FiniteAnimationSpec<Float> = appSpringFor(animations)

@Composable
fun appSpring(): FiniteAnimationSpec<Float> = appSpringSpec(LocalAnimationsEnabled.current)

@Composable
fun appSpringDp(): FiniteAnimationSpec<Dp> = appSpringFor(LocalAnimationsEnabled.current)

/**
 * Bouncier spring for pop-ups and pop-in controls. The low damping makes the element
 * overshoot its target briefly (exponential-style spring bounce) before it settles.
 */
const val POP_DAMPING = 0.55f
const val POP_STIFFNESS = 420f

fun <T> appPopSpringFor(animations: Boolean): FiniteAnimationSpec<T> =
    if (animations) spring(dampingRatio = POP_DAMPING, stiffness = POP_STIFFNESS) else snap()

fun appPopSpringSpec(animations: Boolean): FiniteAnimationSpec<Float> = appPopSpringFor(animations)

@Composable
fun appPopSpring(): FiniteAnimationSpec<Float> = appPopSpringSpec(LocalAnimationsEnabled.current)

@Composable
fun appPopSpringDp(): FiniteAnimationSpec<Dp> = appPopSpringFor(LocalAnimationsEnabled.current)

enum class MainTab(val label: String, @DrawableRes val icon: Int) {
    PHOTOS("Photos", Icons.photos),
    ALBUMS("Albums", Icons.albums),
    CREATE("Create", Icons.create)
}

data class NavSideButton(
    @DrawableRes val icon: Int,
    val description: String,
    val onClick: () -> Unit
)

/**
 * Continuous progressive blur header, strongest at the top edge and fully clear at the bottom.
 * The blur comes from Glasmio's progressive backdrop effect, with the same eased black tint
 * over it. Hidden at rest (visible <= 0).
 */
@Composable
fun ProgressiveBlurHeader(
    backdrop: GlasmioBackdrop,
    height: Dp,
    visible: Float,
    modifier: Modifier = Modifier
) {
    val v = visible.coerceIn(0f, 1f)
    if (v <= 0.001f) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds()
            .graphicsLayer { alpha = v }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .progressiveBlurBackdrop(backdrop, progress = 1f, maxRadius = 30.dp)
        )
        // Black tint with the same smooth eased falloff as the blur. Kept light enough
        // that the blur itself is visible instead of reading as a solid slab.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color.Black.copy(alpha = 0.58f),
                        0.20f to Color.Black.copy(alpha = 0.44f),
                        0.40f to Color.Black.copy(alpha = 0.27f),
                        0.60f to Color.Black.copy(alpha = 0.12f),
                        0.80f to Color.Black.copy(alpha = 0.03f),
                        1.00f to Color.Transparent
                    )
                )
        )
    }
}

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
fun Modifier.pressTap(
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClick: () -> Unit
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = appSpring(),
        label = "press-scale"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick
        )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.longPressTap(
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClick: () -> Unit,
    onLongClick: () -> Unit
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = appSpring(),
        label = "press-scale"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .combinedClickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick,
            onLongClick = onLongClick
        )
}

@Composable
fun statusTopPadding(): Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

@Composable
fun navBottomPadding(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

@Composable
fun ApertureTheme(palette: AppPalette = DarkPalette, content: @Composable () -> Unit) {
    GlasmioTheme(
        isDark = !palette.isLight,
        colors = defaultGlassColors(isDark = !palette.isLight, accent = Blue)
    ) {
        // Bridge Aperture's palette onto Glasmio's semantic colors so screens
        // read one source and no screen hard-codes a color.
        val glasmioColors = GlasmioTheme.colors
        val bridged = palette.copy(
            bg = glasmioColors.groupedBackground,
            text = glasmioColors.content,
            muted = glasmioColors.secondaryContent,
            card = glasmioColors.elevatedBackground,
            divider = glasmioColors.separator
        )
        CompositionLocalProvider(LocalPalette provides bridged) {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = glasmioColors.accent,
                    onPrimary = Color.White,
                    background = bridged.bg,
                    onBackground = bridged.text,
                    surface = bridged.card,
                    onSurface = bridged.text
                ),
                // Glasmio's iOS typography with the app font.
                typography = glasmioTypography(fontFamily = AppFontFamily),
                content = content
            )
        }
    }
}

/**
 * Round toolbar action backed by Glasmio's navigation material. Sampling is off by
 * default: the small button reads as glass without a per-button backdrop capture, which
 * avoids self-sampling bleed and an extra full-screen record on every frame.
 */
@Composable
fun GlassCircleButton(
    backdrop: GlasmioBackdrop,
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    tint: Color = Color.Unspecified,
    enabled: Boolean = true,
    sampleBackdrop: Boolean = false,
    onBounds: (Rect) -> Unit = {}
) {
    val pal = LocalPalette.current
    val resolved = if (tint == Color.Unspecified) pal.text else tint
    GlasmioIconButton(
        onClick = onClick,
        modifier = modifier.onGloballyPositioned { onBounds(it.boundsInRoot()) },
        backdrop = backdrop,
        style = GlassSurfaceStyle.Navigation,
        enabled = enabled,
        sampleBackdrop = sampleBackdrop,
        size = size
    ) {
        AppIcon(
            id = icon,
            modifier = Modifier.size(iconSize),
            tint = if (enabled) resolved else resolved.copy(alpha = 0.35f),
            contentDescription = contentDescription
        )
    }
}

/** Round page header: glass back button, title shifted right beside it. */
@Composable
fun PageHeader(
    backdrop: GlasmioBackdrop,
    title: String,
    statusTop: Dp,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    val pal = LocalPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = statusTop)
            .padding(horizontal = 16.dp)
            .height(58.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassCircleButton(
            backdrop = backdrop,
            icon = Icons.back,
            contentDescription = "Back",
            onClick = onBack
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            color = pal.text,
            style = GlasmioTheme.textStyles.title2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        trailing()
    }
}

@Composable
fun MainTopBar(
    backdrop: GlasmioBackdrop,
    title: String,
    statusTop: Dp,
    onMenuClick: () -> Unit,
    showSearch: Boolean = true,
    searchOpen: Boolean = false,
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onCloseSearch: () -> Unit = {},
    leadingBack: (() -> Unit)? = null,
    onMenuBounds: (Rect) -> Unit = {},
    searchBackdrop: GlasmioBackdrop? = null
) {
    val titleStyle = if (leadingBack != null) GlasmioTheme.textStyles.title2 else GlasmioTheme.textStyles.largeTitle
    val pal = LocalPalette.current
    val animations = LocalAnimationsEnabled.current
    // Glasmio's search bar owns the expand/collapse animation, so it stays mounted
    // while it collapses and the surrounding swap is instant.
    var searchMounted by remember { mutableStateOf(searchOpen) }
    var searchClosing by remember { mutableStateOf(false) }
    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            searchClosing = false
            searchMounted = true
        } else if (searchMounted) {
            searchClosing = true
            if (animations) delay(SEARCH_COLLAPSE_MILLIS)
            searchMounted = false
            searchClosing = false
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = statusTop)
            .padding(horizontal = 16.dp)
            .height(58.dp)
    ) {
        AnimatedContent(
            targetState = searchMounted,
            transitionSpec = { fadeIn(snap()) togetherWith fadeOut(snap()) },
            label = "topbar-search",
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) { searching ->
            if (searching) {
                SearchField(
                    query = query,
                    onQueryChange = onQueryChange,
                    onClose = onCloseSearch,
                    placeholder = "Search photos and albums",
                    glasmioBackdrop = searchBackdrop,
                    closing = searchClosing
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (leadingBack != null) {
                        GlassCircleButton(
                            backdrop = backdrop,
                            icon = Icons.back,
                            contentDescription = "Back",
                            onClick = leadingBack
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        text = title,
                        color = pal.text,
                        style = titleStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = if (leadingBack == null) 4.dp else 0.dp)
                    )
                    if (showSearch) {
                        GlassCircleButton(
                            backdrop = backdrop,
                            icon = Icons.search,
                            contentDescription = "Search",
                            onClick = onOpenSearch
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    GlassCircleButton(
                        backdrop = backdrop,
                        icon = Icons.more,
                        contentDescription = "More options",
                        onClick = onMenuClick,
                        onBounds = onMenuBounds
                    )
                }
            }
        }
    }
}

/** Matches GlasmioSearchBar's own expand/collapse tween. */
private const val SEARCH_COLLAPSE_MILLIS = 300L

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    placeholder: String,
    glasmioBackdrop: GlasmioBackdrop? = null,
    closing: Boolean = false
) {
    if (glasmioBackdrop != null) {
        // Compose inactive for one frame so Glasmio animates the expansion
        // instead of snapping to the open state on first composition. While
        // closing the bar stays mounted and collapses before it is removed.
        var active by remember { mutableStateOf(false) }
        LaunchedEffect(closing) {
            if (closing) {
                active = false
            } else {
                active = false
                withFrameNanos { }
                active = true
            }
        }
        var fieldValue by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(query)) }
        LaunchedEffect(query) {
            if (query != fieldValue.text) {
                fieldValue = fieldValue.copy(text = query, selection = androidx.compose.ui.text.TextRange(query.length))
            }
        }
        GlasmioSearchBar(
            query = fieldValue,
            onQueryChange = {
                fieldValue = it
                onQueryChange(it.text)
            },
            active = active,
            onActiveChange = { if (!it) onClose() },
            onClose = onClose,
            placeholder = placeholder,
            closeContentDescription = "Close search",
            modifier = Modifier.fillMaxWidth(),
            backdrop = glasmioBackdrop,
            onSearch = { onClose() }
        )
        return
    }
    // Styled from Glasmio tokens; keeps Aperture's proven field while the
    // Glasmio search bar crash is investigated.
    val colors = GlasmioTheme.colors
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
            .background(colors.elevatedBackground, shape)
            .border(1.dp, colors.separator, shape)
            .clip(shape)
            .padding(start = 15.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(
            id = Icons.search,
            modifier = Modifier.size(18.dp),
            tint = colors.secondaryContent
        )
        Spacer(Modifier.width(9.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = colors.tertiaryContent,
                    style = GlasmioTheme.typography.bodyLarge,
                    maxLines = 1
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = GlasmioTheme.typography.bodyLarge.copy(color = colors.content),
                cursorBrush = SolidColor(colors.accent),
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
                .tap {
                    keyboard?.hide()
                    onClose()
                },
            contentAlignment = Alignment.Center
        ) {
            AppIcon(
                id = Icons.close,
                modifier = Modifier.size(16.dp),
                tint = colors.secondaryContent,
                contentDescription = "Close search"
            )
        }
    }
}

@Composable
fun AppBottomBar(
    backdrop: GlasmioBackdrop,
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    left: NavSideButton? = null,
    right: NavSideButton? = null,
    onLeftBounds: (Rect) -> Unit = {},
    onRightBounds: (Rect) -> Unit = {}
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
                if (left != null) SideButton(backdrop, left, onLeftBounds)
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                NavPill(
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
                if (right != null) SideButton(backdrop, right, onRightBounds)
            }
        }
    }
}

@Composable
private fun SideButton(backdrop: GlasmioBackdrop, button: NavSideButton, onBounds: (Rect) -> Unit) {
    val animations = LocalAnimationsEnabled.current
    val pop = remember { Animatable(1f) }
    LaunchedEffect(button.icon) {
        if (animations) {
            pop.snapTo(0.5f)
            pop.animateTo(1f, appPopSpringSpec(true))
        } else {
            pop.snapTo(1f)
        }
    }
    Box(
        modifier = Modifier
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = button.icon,
            transitionSpec = {
                if (animations) {
                    (scaleIn(appSpringSpec(true), initialScale = 0.35f) + fadeIn(tween(110))) togetherWith
                        (scaleOut(tween(90), targetScale = 0.35f) + fadeOut(tween(80)))
                } else {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                }
            },
            label = "side-icon-morph"
        ) { icon ->
            GlassCircleButton(
                backdrop = backdrop,
                icon = icon,
                contentDescription = button.description,
                onClick = { if (icon == button.icon) button.onClick() }
            )
        }
    }
}

@Composable
private fun NavPill(
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val compactProgress = remember { mutableStateOf(0f) }
    val items = remember {
        listOf(
            GlasmioTabItem(MainTab.PHOTOS, MainTab.PHOTOS.label, SfSymbol.SquareStack),
            GlasmioTabItem(MainTab.ALBUMS, MainTab.ALBUMS.label, SfSymbol.Layers),
            GlasmioTabItem(MainTab.CREATE, MainTab.CREATE.label, SfSymbol.Sparkles)
        )
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        GlasmioNavigationBar(
            items = items,
            selectedKey = selected,
            onSelected = onSelect,
            onExpand = {},
            compactProgress = compactProgress,
            compactSize = 56.dp
        )
    }
}

data class MenuEntry(
    val label: String,
    @DrawableRes val icon: Int? = null,
    val checked: Boolean? = null,
    val header: Boolean = false,
    val enabled: Boolean = true,
    /** Keep the menu open after this row runs, for in-place toggles. */
    val keepOpen: Boolean = false,
    val onClick: (() -> Unit)? = null
)

/**
 * Glasmio-native popup menu anchored to [anchor]'s window bounds. [backdrop]
 * must be recorded from content that excludes this menu.
 */
/** Solid near-black grouped surface for action rows over any photo. */
@Composable
fun SolidActionGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xF20A0A0B)),
        content = content
    )
}

@Composable
fun GlasmioGlassMenu(
    entries: List<MenuEntry>,
    onDismiss: () -> Unit,
    visible: Boolean,
    anchor: Rect?,
    backdrop: io.github.neoruaa.glasmio.glass.render.Backdrop,
    modifier: Modifier = Modifier,
    width: Dp = 240.dp,
    maxHeight: Dp? = null,
    viewport: androidx.compose.ui.geometry.Rect? = null
) {
    // Small glass popup: wrap-content, morphs out of the trigger, no expansion.
    val anchorBounds = anchor?.let {
        androidx.compose.ui.geometry.Rect(it.left, it.top, it.right, it.bottom)
    }
    GlasmioMenu(
        expanded = visible,
        onExpandedChange = { if (!it) onDismiss() },
        itemCount = entries.count { !it.header },
        separatorCount = entries.count { it.header },
        modifier = modifier,
        backdrop = backdrop,
        externalAnchorBounds = anchorBounds,
        menuWidth = width,
        anchor = {},
        content = { menuBackdrop, close ->
            entries.forEach { entry ->
                if (entry.header) {
                    GlasmioMenuSeparator()
                } else {
                    GlasmioMenuItem(
                        title = entry.label,
                        onClick = {
                            entry.onClick?.invoke()
                            if (!entry.keepOpen) close()
                        },
                        systemName = entry.icon?.let { Icons.symbolFor[it] },
                        enabled = entry.enabled,
                        backdrop = menuBackdrop,
                        checked = entry.checked
                    )
                }
            }
        }
    )
}


/** Solid dark bottom sheet (#1C1C1E, 32dp top radius). No glass. */
@Composable
fun BoxScope.SolidBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .tap(role = null) { onDismiss() }
    )
    val shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    Column(
        modifier = modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .clip(shape)
            .background(DialogColor)
            .tap(role = null) {}
            .navigationBarsPadding(),
        content = content
    )
}

/**
 * Solid dark dialog card (#1C1C1E). No glass. Pops out of [anchor] (or the screen centre)
 * with a spring bounce and shrinks back smoothly when closed. Use the supplied `close`
 * callback for buttons and back so the exit animation can finish before [onDismiss] runs.
 */
@Composable
fun BoxScope.SolidDialog(
    onDismiss: () -> Unit,
    anchor: Rect? = null,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit
) {
    val animations = LocalAnimationsEnabled.current
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(if (animations) 0f else 1f) }
    val scrim = remember { Animatable(if (animations) 0f else 1f) }
    var closing by remember { mutableStateOf(false) }
    var cardBounds by remember { mutableStateOf(Rect.Zero) }
    LaunchedEffect(Unit) {
        if (animations) {
            launch { scrim.animateTo(1f, tween(180)) }
            progress.animateTo(1f, appPopSpringSpec(true))
        } else {
            scrim.snapTo(1f)
            progress.snapTo(1f)
        }
    }
    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            if (animations) {
                launch { scrim.animateTo(0f, tween(140)) }
                progress.animateTo(0f, tween(150))
            } else {
                progress.snapTo(0f)
                scrim.snapTo(0f)
            }
            onDismiss()
        }
    }
    BackHandler(enabled = true) { close() }
    Box(
        modifier = Modifier
            .matchParentSize()
            .imePadding()
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = scrim.value.coerceIn(0f, 1f) }
                .background(Color.Black.copy(alpha = 0.55f))
                .tap(role = null) { close() }
        )
        val shape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .onGloballyPositioned { cardBounds = it.boundsInRoot() }
                .graphicsLayer {
                    val w = size.width.coerceAtLeast(1f)
                    val h = size.height.coerceAtLeast(1f)
                    val a = anchor
                    val bounds = cardBounds
                    transformOrigin = if (a != null && a.width > 0f && a.height > 0f &&
                        bounds.width > 0f && bounds.height > 0f
                    ) {
                        TransformOrigin(
                            ((a.center.x - bounds.left) / w).coerceIn(0f, 1f),
                            ((a.center.y - bounds.top) / h).coerceIn(0f, 1f)
                        )
                    } else {
                        TransformOrigin(0.5f, 0.5f)
                    }
                    val p = progress.value
                    scaleX = 0.68f + 0.32f * p
                    scaleY = 0.68f + 0.32f * p
                    alpha = p.coerceIn(0f, 1f)
                }
                .clip(shape)
                .background(DialogColor)
                .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
                .tap(role = null) {}
                .padding(horizontal = 22.dp, vertical = 22.dp)
        ) {
            content(::close)
        }
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Color.White,
    textColor: Color = Color.Black,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(if (enabled) background else background.copy(alpha = 0.28f))
            .pressTap(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) textColor else textColor.copy(alpha = 0.5f),
            style = GlasmioTheme.textStyles[
                io.github.neoruaa.glasmio.core.IosTextStyle.Subheadline,
                io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
            ],
            maxLines = 1
        )
    }
}

@Composable
fun ToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    // Glasmio's native switch: draggable lens thumb, spring and haptics.
    GlasmioSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier
    )
}

@Composable
fun DarkInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    underline: Boolean = false
) {
    val pal = LocalPalette.current
    if (underline) {
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        Column(modifier = modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(text = placeholder, color = Color.White.copy(alpha = 0.42f), style = GlasmioTheme.textStyles.callout)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = GlasmioTheme.textStyles.callout.copy(color = Color.White),
                    cursorBrush = SolidColor(Blue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(Blue)
            )
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(pal.field)
                .border(1.dp, pal.divider, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(text = placeholder, color = pal.text.copy(alpha = 0.42f), style = GlasmioTheme.textStyles.subheadline)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = GlasmioTheme.textStyles.subheadline.copy(color = pal.text),
                cursorBrush = SolidColor(pal.text),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun BoxScope.ConfirmDeleteDialog(
    title: String,
    origin: Offset? = null,
    message: String = "It will be moved to Recently deleted.",
    confirmLabel: String = "Delete",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    // Glasmio alert: UIKit's 404 ms critical spring, scale 1.2 -> 1, fade out.
    GlasmioAlertDialog(
        onDismissRequest = onDismiss,
        title = title,
        message = message,
        buttons = listOf(
            GlasmioAlertButtonSpec("Cancel", onDismiss, role = GlasmioAlertButtonRole.Cancel),
            GlasmioAlertButtonSpec(confirmLabel, onConfirm, role = GlasmioAlertButtonRole.Destructive)
        )
    )
}

/** Album chooser used by Move to album from selection mode and the viewer. */
@Composable
fun BoxScope.AlbumChooserDialog(
    title: String,
    albums: List<String>,
    confirmLabel: String,
    onChoose: (String) -> Unit,
    onDismiss: () -> Unit,
    anchor: Rect? = null
) {
    var newAlbum by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue("")) }
    var handled by remember { mutableStateOf(false) }
    fun chooseThenClose(name: String) {
        if (!handled) {
            handled = true
            onChoose(name)
            onDismiss()
        }
    }
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        title = title,
        skipPartiallyExpanded = false
    ) {
        Text(
            text = title,
            style = GlasmioTheme.typography.headlineSmall,
            color = GlasmioTheme.colors.content,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
        if (albums.isEmpty()) {
            GlasmioContentUnavailableView(
                configuration = GlasmioContentUnavailableConfiguration.empty(
                    text = "No albums yet",
                    secondaryText = "Type a name below to make one."
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
            items(albums, key = { it }) { album ->
                GlasmioListRow(
                    title = album,
                    onClick = { chooseThenClose(album) },
                    leading = {
                        AppIcon(
                            id = Icons.folder,
                            modifier = Modifier.size(18.dp),
                            tint = GlasmioTheme.colors.secondaryContent
                        )
                    }
                )
            }
        }
        GlasmioAlertFieldGroup(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            GlasmioAlertTextField(
                value = newAlbum,
                onValueChange = { newAlbum = it },
                placeholder = "New album name"
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlasmioButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Spacer(Modifier.width(10.dp))
            GlasmioButton(
                onClick = { if (newAlbum.text.isNotBlank()) chooseThenClose(newAlbum.text) },
                enabled = newAlbum.text.isNotBlank()
            ) {
                Text(confirmLabel)
            }
        }
    }
}

/** Normalized scroll progress for a LazyVerticalGrid when its full extent is not known up front. */
fun gridScrollProgress(state: LazyGridState): Float {
    val info = state.layoutInfo
    val total = info.totalItemsCount
    if (total <= 0) return 0f
    val visible = info.visibleItemsInfo
    val denominator = (total - visible.size).coerceAtLeast(1)
    val itemHeight = visible.firstOrNull()?.size?.height?.coerceAtLeast(1) ?: 1
    val offset = state.firstVisibleItemScrollOffset.toFloat() / itemHeight
    return ((state.firstVisibleItemIndex + offset) / denominator.toFloat()).coerceIn(0f, 1f)
}

/** Fraction of the grid content visible at once; drives the scroll pill's height. */
fun gridViewportFraction(state: LazyGridState): Float {
    val info = state.layoutInfo
    val total = info.totalItemsCount.coerceAtLeast(1)
    return (info.visibleItemsInfo.size.toFloat() / total).coerceIn(0.05f, 1f)
}

/**
 * Floating glass scrollbar pill for the right-edge scroll lane. [progress] is read in the
 * layout phase so scrolling never recomposes the screen. Thumb uses a fixed small size.
 */
@Composable
fun BoxScope.GlassScrollPill(
    backdrop: GlasmioBackdrop,
    progress: () -> Float,
    viewportFraction: () -> Float,
    scrollable: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier,
    trackTop: Dp = 0.dp,
    trackBottom: Dp = 0.dp,
    thumbWidth: Dp = 8.dp,
    endPadding: Dp = 4.dp,
    minThumbHeight: Dp = 40.dp,
    idleAlpha: Float = 0.5f
) {
    val animations = LocalAnimationsEnabled.current
    val glassEnabled = LocalGlassEnabled.current
    val alpha by animateFloatAsState(
        targetValue = if (!scrollable) 0f else if (active) 1f else idleAlpha,
        animationSpec = if (animations) {
            tween(durationMillis = if (active) 140 else 420)
        } else {
            snap()
        },
        label = "glass-scroll-pill"
    )
    val thumbHeightPx = with(LocalDensity.current) { minThumbHeight.toPx() }
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .align(Alignment.CenterEnd)
            .fillMaxHeight()
            .padding(top = trackTop, bottom = trackBottom, end = endPadding)
            .width(thumbWidth)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val trackPx = constraints.maxHeight.toFloat()
                    val widthPx = constraints.maxWidth
                    if (trackPx <= 0f || widthPx <= 0) {
                        layout(widthPx.coerceAtLeast(0), 0) {}
                    } else {
                        // Fixed small thumb for uniformity; viewportFraction kept for API compat.
                        val _ = viewportFraction()
                        val thumbPx = thumbHeightPx.coerceAtMost(trackPx).coerceAtLeast(24f)
                        val travel = (trackPx - thumbPx).coerceAtLeast(0f)
                        val p = progress().coerceIn(0f, 1f)
                        val offsetY = (p * travel).roundToInt()
                        val placeable = measurable.measure(
                            Constraints.fixed(widthPx, thumbPx.roundToInt().coerceAtLeast(1))
                        )
                        layout(widthPx, trackPx.roundToInt()) {
                            placeable.place(0, offsetY)
                        }
                    }
                }
                .graphicsLayer { this.alpha = alpha }
        ) {
            if (glassEnabled) {
                GlassSurface(
                    modifier = Modifier.matchParentSize(),
                    backdrop = backdrop,
                    shape = shape,
                    style = GlassSurfaceStyle.Navigation
                ) {}
            } else {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color(0x66FFFFFF), shape)
                )
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .border(0.75.dp, Color.White.copy(alpha = 0.32f), shape)
            )
        }
    }
}

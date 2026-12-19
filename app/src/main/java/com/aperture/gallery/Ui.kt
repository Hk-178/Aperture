package com.aperture.gallery

import android.content.Context
import androidx.activity.compose.BackHandler
import android.os.Build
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
import androidx.compose.ui.graphics.RectangleShape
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.defaultGlassColors
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.effects.vibrancy
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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

fun Modifier.glass(
    backdrop: Backdrop,
    shape: Shape,
    tint: Color = GlassTint,
    blurRadius: Dp = 10.dp,
    lensHeight: Dp = 8.dp,
    lensAmount: Dp = 18.dp,
    enabled: Boolean = true
): Modifier {
    val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val supportsLens = Build.VERSION.SDK_INT >= 33
    return if (enabled && supportsBlur) {
        drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(blurRadius.toPx())
                if (supportsLens) lens(lensHeight.toPx(), lensAmount.toPx())
            },
            onDrawSurface = { drawRect(tint) }
        )
    } else {
        // Flat tint fallback on old Android / while a transition is animating.
        Modifier.background(tint, shape)
    }
}

/**
 * Alpha mask for the progressive header (API 33+). The backdrop is blurred first, then this
 * shader fades the blurred result out towards the bottom. The unblurred page below therefore
 * shows through the lower half, giving a continuous blur instead of a hard glass edge.
 */
private const val PROGRESSIVE_BLUR_MASK_SHADER = """
uniform shader content;
uniform float2 size;

half4 main(float2 coord) {
    float h = max(size.y, 1.0);
    float t = clamp(1.0 - coord.y / h, 0.0, 1.0);
    float m = t * t * (3.0 - 2.0 * t);
    return content.eval(coord) * m;
}
"""

private fun Modifier.progressiveBlurAgsL(backdrop: Backdrop, maxRadiusPx: Float): Modifier =
    drawPlainBackdrop(
        backdrop = backdrop,
        shape = { RectangleShape },
        effects = {
            // Hardware blur first, then the eased alpha mask. This is both much cheaper and
            // more reliable than a 28-tap loop inside a runtime shader.
            blur(maxRadiusPx)
            runtimeShaderEffect(
                key = "aperture-progressive-mask-v2",
                shaderString = PROGRESSIVE_BLUR_MASK_SHADER,
                uniformShaderName = "content"
            ) {
                setFloatUniform("size", size.width, size.height)
            }
        }
    )

/** Blurred backdrop with no lens. Used by the layered fallback on Android 12 and older. */
fun Modifier.progressiveBlurLayer(
    backdrop: Backdrop,
    radius: Dp
): Modifier = drawPlainBackdrop(
    backdrop = backdrop,
    shape = { RectangleShape },
    effects = { blur(radius.toPx()) }
)

/**
 * Continuous progressive blur header, strongest at the top edge and fully clear at the bottom.
 * Android 13+ uses an AGSL RuntimeShader blur; older versions stack 16 eased blur layers.
 * The black tint follows the same eased curve. Hidden at rest (visible <= 0).
 */
@Composable
fun ProgressiveBlurHeader(
    backdrop: Backdrop,
    height: Dp,
    visible: Float,
    modifier: Modifier = Modifier
) {
    val v = visible.coerceIn(0f, 1f)
    if (v <= 0.001f) return
    val density = LocalDensity.current
    val maxRadius = with(density) { 30.dp.toPx() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds()
            .graphicsLayer { alpha = v }
    ) {
        if (Build.VERSION.SDK_INT >= 33) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .progressiveBlurAgsL(backdrop, maxRadius)
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // 16 small blur steps, each fading out toward its lower edge.
            for (i in 0 until 16) {
                val f = (i + 1) / 16f
                val layerHeight = height * (1f - i / 16f * 0.94f)
                val radius = (30f * f * 0.95f).dp
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(layerHeight)
                        .graphicsLayer { alpha = 1f / (1f + i * 0.55f) }
                        .progressiveBlurLayer(backdrop, radius)
                )
            }
        }
        // On API < 31 there is no supported blur; the gradient tint below still provides contrast.
        // Black tint with the same smooth eased falloff as the blur mask. Kept light enough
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
                content = content
            )
        }
    }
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
    tint: Color = Color.Unspecified,
    enabled: Boolean = true,
    onBounds: (Rect) -> Unit = {}
) {
    val pal = LocalPalette.current
    val resolved = if (tint == Color.Unspecified) pal.text else tint
    Box(
        modifier = modifier
            .size(size)
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .pressTap(enabled = enabled, role = Role.Button, onClick = onClick)
            .glass(
                backdrop = backdrop,
                shape = CircleShape,
                tint = if (enabled) pal.glassTint else pal.glassTint.copy(alpha = 0.25f),
                blurRadius = 8.dp,
                lensHeight = 6.dp,
                lensAmount = 14.dp,
                enabled = LocalGlassEnabled.current
            )
            .clip(CircleShape),
        contentAlignment = Alignment.Center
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
    backdrop: Backdrop,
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
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        trailing()
    }
}

@Composable
fun MainTopBar(
    backdrop: Backdrop,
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
    titleSize: TextUnit = 34.sp,
    onMenuBounds: (Rect) -> Unit = {}
) {
    val pal = LocalPalette.current
    val animations = LocalAnimationsEnabled.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = statusTop)
            .padding(horizontal = 16.dp)
            .height(58.dp)
    ) {
        // Search slides in from the right over the title row and slides back off to the right.
        AnimatedContent(
            targetState = searchOpen,
            transitionSpec = {
                if (animations) {
                    val slide = appSpringFor<IntOffset>(true)
                    if (targetState) {
                        (slideInHorizontally(slide) { it * 3 / 4 } + fadeIn(tween(130))) togetherWith
                            (slideOutHorizontally(tween(180)) { -it / 4 } + fadeOut(tween(130)))
                    } else {
                        (slideInHorizontally(slide) { -it / 4 } + fadeIn(tween(130))) togetherWith
                            (slideOutHorizontally(tween(180)) { it * 3 / 4 } + fadeOut(tween(130)))
                    }
                } else {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                }
            },
            label = "topbar-search",
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) { searching ->
            if (searching) {
                SearchField(
                    backdrop = backdrop,
                    query = query,
                    onQueryChange = onQueryChange,
                    onClose = onCloseSearch,
                    placeholder = "Search photos and albums"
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
                        fontSize = if (leadingBack != null) 24.sp else titleSize,
                        fontWeight = if (leadingBack != null) FontWeight.SemiBold else FontWeight.Bold,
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

@Composable
private fun SearchField(
    backdrop: Backdrop,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    placeholder: String
) {
    val pal = LocalPalette.current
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
            .background(Color(0xE60C0C0E), shape)
            .clip(shape)
            .padding(start = 15.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(
            id = Icons.search,
            modifier = Modifier.size(18.dp),
            tint = pal.text.copy(alpha = 0.75f)
        )
        Spacer(Modifier.width(9.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = pal.text.copy(alpha = 0.48f),
                    fontSize = 15.sp,
                    maxLines = 1
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = pal.text, fontSize = 15.sp),
                cursorBrush = SolidColor(pal.text),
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
                tint = pal.text.copy(alpha = 0.85f),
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
                if (right != null) SideButton(backdrop, right, onRightBounds)
            }
        }
    }
}

@Composable
private fun SideButton(backdrop: Backdrop, button: NavSideButton, onBounds: (Rect) -> Unit) {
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
    backdrop: Backdrop,
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = LocalPalette.current
    val glassEnabled = LocalGlassEnabled.current
    BoxWithConstraints(
        modifier = modifier
            .glass(
                backdrop = backdrop,
                shape = RoundedCornerShape(50),
                tint = pal.glassTint,
                blurRadius = 14.dp,
                lensHeight = 10.dp,
                lensAmount = 22.dp,
                enabled = glassEnabled
            )
            .clip(RoundedCornerShape(50))
    ) {
        val progress by animateFloatAsState(
            targetValue = selected.ordinal.toFloat(),
            animationSpec = appSpring(),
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
                    lensAmount = 14.dp,
                    enabled = glassEnabled
                )
        )
        Row(modifier = Modifier.matchParentSize()) {
            MainTab.entries.forEach { tab ->
                val isSelected = tab == selected
                val tint = Color.White.copy(alpha = if (isSelected) 1f else 0.62f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .pressTap(role = Role.Tab) { onSelect(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(
                        id = tab.icon,
                        modifier = Modifier.size(22.dp),
                        tint = tint,
                        contentDescription = tab.label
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

/**
 * Small glass popup menu: wrap content height, anchored to its trigger. It pops out of the
 * trigger's bounds with an underdamped spring bounce and shrinks back into it on dismiss.
 * Pass [visible] = false to play the exit transition; the host may keep it composed.
 */
@Composable
fun BoxScope.GlassMenu(
    backdrop: Backdrop,
    entries: List<MenuEntry>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    width: Dp = 200.dp,
    rowHeight: Dp = 44.dp,
    corner: Dp = 20.dp,
    maxHeight: Dp = 480.dp,
    origin: TransformOrigin = TransformOrigin(1f, 0f),
    anchor: Rect? = null
) {
    val pal = LocalPalette.current
    val animations = LocalAnimationsEnabled.current
    val progress = remember { Animatable(if (animations) 0f else 1f) }
    var mounted by remember { mutableStateOf(visible) }
    var menuBounds by remember { mutableStateOf(Rect.Zero) }
    LaunchedEffect(visible) {
        if (visible) {
            mounted = true
            if (animations) {
                progress.snapTo(0f)
                progress.animateTo(1f, appPopSpringSpec(true))
            } else {
                progress.snapTo(1f)
            }
        } else if (mounted) {
            if (animations) progress.animateTo(0f, tween(durationMillis = 150))
            else progress.snapTo(0f)
            mounted = false
        }
    }
    if (!mounted) return
    if (visible) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .tap(role = null) { onDismiss() }
        )
    }
    val shape = RoundedCornerShape(corner)
    Column(
        modifier = modifier
            .width(width)
            .onGloballyPositioned { menuBounds = it.boundsInRoot() }
            .graphicsLayer {
                val a = anchor
                val bounds = menuBounds
                transformOrigin = if (a != null && a.width > 0f && a.height > 0f &&
                    bounds.width > 0f && bounds.height > 0f
                ) {
                    TransformOrigin(
                        ((a.center.x - bounds.left) / bounds.width).coerceIn(0f, 1f),
                        ((a.center.y - bounds.top) / bounds.height).coerceIn(0f, 1f)
                    )
                } else {
                    origin
                }
                val p = progress.value
                scaleX = 0.68f + 0.32f * p
                scaleY = 0.68f + 0.32f * p
                alpha = p.coerceIn(0f, 1f)
            }
            .glass(
                backdrop = backdrop,
                shape = shape,
                tint = pal.panelTint,
                blurRadius = 20.dp,
                lensHeight = 10.dp,
                lensAmount = 22.dp,
                enabled = LocalGlassEnabled.current
            )
            .clip(shape)
            .tap(role = null) {}
            .padding(vertical = 5.dp)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
        ) {
            items(entries) { entry ->
                if (entry.header) {
                    Text(
                        text = entry.label,
                        color = pal.muted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 2.dp)
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeight)
                            .pressTap(enabled = entry.enabled && visible, role = Role.Button) {
                                entry.onClick?.invoke()
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (entry.icon != null) {
                            AppIcon(
                                id = entry.icon,
                                modifier = Modifier.size(17.dp),
                                tint = if (entry.enabled) pal.text else pal.text.copy(alpha = 0.35f)
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            text = entry.label,
                            color = if (entry.enabled) pal.text else pal.text.copy(alpha = 0.35f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (entry.checked != null) {
                            Spacer(Modifier.width(6.dp))
                            if (entry.checked) {
                                AppIcon(
                                    id = Icons.check,
                                    modifier = Modifier.size(16.dp),
                                    tint = pal.text
                                )
                            } else {
                                Spacer(Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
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
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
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
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 3.dp,
        animationSpec = appSpringDp(),
        label = "switch-knob"
    )
    Box(
        modifier = modifier
            .width(48.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(if (checked) Blue else SwitchOff)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
    ) {
        Box(
            modifier = Modifier
                .offset(x = knobOffset)
                .align(Alignment.CenterStart)
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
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
                    Text(text = placeholder, color = Color.White.copy(alpha = 0.42f), fontSize = 16.sp)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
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
                Text(text = placeholder, color = pal.text.copy(alpha = 0.42f), fontSize = 15.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = pal.text, fontSize = 15.sp),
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
    val animations = LocalAnimationsEnabled.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val progress = remember { Animatable(if (animations) 0f else 1f) }
    var closing by remember { mutableStateOf(false) }
    var scrimTarget by remember { mutableFloatStateOf(0f) }
    val scrim by animateFloatAsState(
        targetValue = scrimTarget,
        animationSpec = if (animations) tween(durationMillis = 150) else snap(),
        label = "delete-scrim"
    )
    LaunchedEffect(Unit) {
        scrimTarget = 1f
        if (animations) progress.animateTo(1f, appPopSpringSpec(true))
    }
    fun closeThen(after: () -> Unit) {
        if (closing) return
        closing = true
        scrimTarget = 0f
        scope.launch {
            if (animations) progress.animateTo(0f, tween(150))
            after()
        }
    }
    androidx.activity.compose.BackHandler(enabled = true) {
        closeThen(onDismiss)
    }
    Box(
        modifier = Modifier
            .matchParentSize()
            .imePadding()
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.55f * scrim.coerceIn(0f, 1f)))
                .tap(role = null) { closeThen(onDismiss) }
        )
        val shape = RoundedCornerShape(24.dp)
        var cardBounds by remember { mutableStateOf(Rect.Zero) }
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .onGloballyPositioned { cardBounds = it.boundsInRoot() }
                .graphicsLayer {
                    val width = size.width.coerceAtLeast(1f)
                    val height = size.height.coerceAtLeast(1f)
                    val ox = if (origin != null) origin.x - cardBounds.left else width / 2f
                    val oy = if (origin != null) origin.y - cardBounds.top else height / 2f
                    transformOrigin = TransformOrigin(
                        (ox / width).coerceIn(0f, 1f),
                        (oy / height).coerceIn(0f, 1f)
                    )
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
            Text(
                text = title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                color = MutedText,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cancel",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .pressTap(role = Role.Button) { closeThen(onDismiss) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
                Spacer(Modifier.width(8.dp))
                PillButton(
                    text = confirmLabel,
                    background = Color.White,
                    textColor = Color.Black,
                    onClick = { closeThen(onConfirm) }
                )
            }
        }
    }
}

/** Solid album chooser used by Move to album from selection mode and the viewer. */
@Composable
fun BoxScope.AlbumChooserDialog(
    title: String,
    albums: List<String>,
    confirmLabel: String,
    onChoose: (String) -> Unit,
    onDismiss: () -> Unit,
    anchor: Rect? = null
) {
    var newAlbum by remember { mutableStateOf("") }
    var handled by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    SolidDialog(onDismiss = onDismiss, anchor = anchor) { close ->
        fun chooseThenClose(name: String) {
            if (!handled) {
                handled = true
                onChoose(name)
                close()
            }
        }
        Text(
            text = title,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(14.dp))
        if (albums.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 210.dp)
                    .verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                albums.forEach { album ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .pressTap(role = Role.Button) {
                                chooseThenClose(album)
                            }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(
                            id = Icons.folder,
                            modifier = Modifier.size(18.dp),
                            tint = Color.White.copy(alpha = 0.8f)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = album,
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        } else {
            Text(
                text = "No albums yet. Type a name to make one.",
                color = MutedText,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(12.dp))
        }
        DarkInputField(
            value = newAlbum,
            onValueChange = { newAlbum = it },
            placeholder = "New album name"
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Cancel",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .pressTap(role = Role.Button, onClick = { close() })
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            )
            Spacer(Modifier.width(8.dp))
            PillButton(
                text = confirmLabel,
                background = Blue,
                textColor = Color.White,
                enabled = newAlbum.isNotBlank(),
                onClick = {
                    if (newAlbum.isNotBlank()) chooseThenClose(newAlbum)
                }
            )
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
    backdrop: Backdrop,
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
                .glass(
                    backdrop = backdrop,
                    shape = shape,
                    tint = Color(0x66FFFFFF),
                    blurRadius = 6.dp,
                    lensHeight = 4.dp,
                    lensAmount = 10.dp,
                    enabled = glassEnabled
                )
                .clip(shape)
                .border(0.75.dp, Color.White.copy(alpha = 0.32f), shape)
        )
    }
}

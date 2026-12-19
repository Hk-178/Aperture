package com.aperture.gallery

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun PinIndicators(
    count: Int,
    filledCount: Int,
    errorKey: Int,
    modifier: Modifier = Modifier
) {
    val animations = LocalAnimationsEnabled.current
    val shake = remember { Animatable(0f) }

    LaunchedEffect(errorKey) {
        if (errorKey > 0) {
            if (animations) {
                for (x in listOf(0f, -18f, 18f, -12f, 12f, -6f, 6f, 0f)) {
                    shake.animateTo(x, spring(stiffness = Spring.StiffnessHigh))
                }
            } else {
                shake.snapTo(0f)
            }
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.offset { IntOffset(shake.value.roundToInt(), 0) }
    ) {
        repeat(count) { i ->
            PinDot(filled = i < filledCount, animations = animations)
        }
    }
}

@Composable
private fun PinDot(filled: Boolean, animations: Boolean) {
    val progress by animateFloatAsState(
        targetValue = if (filled) 1f else 0f,
        animationSpec = if (animations) spring(
            dampingRatio = 0.55f,
            stiffness = Spring.StiffnessMediumLow
        ) else spring(stiffness = Spring.StiffnessHigh),
        label = "pin-dot"
    )
    val scale by animateFloatAsState(
        targetValue = if (filled) 1f else 1f,
        animationSpec = spring(),
        label = "pin-dot-scale"
    )
    // spring overshoot is handled by the spring spec on progress; we also add a scale pop
    val pop by animateFloatAsState(
        targetValue = if (filled) 1f else 0.85f,
        animationSpec = if (animations) spring(dampingRatio = 0.45f, stiffness = 500f) else spring(stiffness = Spring.StiffnessHigh),
        label = "pin-dot-pop"
    )

    val color = Color.White
    Canvas(modifier = Modifier.size(18.dp).graphicsLayer {
        val s = if (animations) pop else 1f
        scaleX = s
        scaleY = s
    }) {
        val r = min(size.width, size.height) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val strokeW = 2.dp.toPx()

        // Empty outline circle
        val outlineAlpha = (1f - progress).coerceIn(0f, 1f)
        if (outlineAlpha > 0.01f) {
            drawCircle(
                color = color.copy(alpha = 0.35f * outlineAlpha + 0.15f),
                radius = r - strokeW / 2f,
                center = center,
                style = Stroke(width = strokeW)
            )
        }

        // Filled morphed shape (circle -> soft clover/cookie)
        if (progress > 0.01f) {
            val morph = progress.coerceIn(0f, 1f) // 0 circle, 1 clover
            val lobes = 4
            val amplitude = 0.16f * morph
            val baseR = (r - strokeW / 2f) * (0.75f + 0.25f * morph)
            val path = Path()
            val steps = 72
            for (i in 0..steps) {
                val theta = (i.toDouble() / steps * PI * 2.0)
                val rr = baseR * (1.0 + amplitude * cos(lobes * theta)).toFloat()
                val x = center.x + rr * cos(theta).toFloat()
                val y = center.y + rr * sin(theta).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color = color.copy(alpha = (0.35f + 0.65f * progress).coerceIn(0f, 1f)), style = Fill)
        }
    }
}

@Composable
fun PinKeypad(
    enabled: Boolean = true,
    showBiometric: Boolean,
    onDigit: (String) -> Unit,
    onDelete: () -> Unit,
    onBiometric: () -> Unit,
    modifier: Modifier = Modifier
) {
    val keys = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("bio", "0", "del")
    )
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = modifier) {
        keys.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { key ->
                    when (key) {
                        "bio" -> {
                            if (showBiometric) {
                                KeyButton(enabled = enabled, onClick = onBiometric) {
                                    FingerprintIcon()
                                }
                            } else {
                                Spacer(Modifier.size(78.dp))
                            }
                        }
                        "del" -> {
                            KeyButton(enabled = enabled, onClick = onDelete) {
                                Text("⌫", color = Color.White, style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.title3)
                            }
                        }
                        else -> {
                            KeyButton(enabled = enabled, onClick = { onDigit(key) }) {
                                Text(key, color = Color.White, style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.title2)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyButton(
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val animations = LocalAnimationsEnabled.current
    val view = LocalView.current
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .size(78.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .pointerInput(enabled, animations) {
                detectTapGestures(
                    onPress = {
                        if (!enabled) return@detectTapGestures
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (animations) {
                            scope.launch { scale.animateTo(0.92f, spring(stiffness = Spring.StiffnessMedium)) }
                        }
                        val released = tryAwaitRelease()
                        if (animations) {
                            scope.launch {
                                scale.animateTo(1.05f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
                                scale.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow))
                            }
                        } else {
                            scope.launch { scale.snapTo(1f) }
                        }
                        if (released) onClick()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun FingerprintIcon() {
    AppIcon(
        id = 0,
        modifier = Modifier.size(24.dp),
        tint = Color.White,
        contentDescription = "Biometric unlock",
        symbol = "touchid"
    )
}

@Composable
fun PrivateLockAuthScreen(
    title: String = "Private folder",
    subtitle: String? = null,
    state: GalleryState,
    onDismiss: () -> Unit,
    onUnlocked: () -> Unit,
    onBiometric: ((() -> Unit, () -> Unit) -> Unit)? = null
) {
    val pal = LocalPalette.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val isPin = state.privateLockKind == "pin"
    val pinLength = state.privatePinLength
    var pin by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var lockedOut by remember { mutableStateOf(false) }
    var errorKey by remember { mutableStateOf(0) }
    val shake = remember { Animatable(0f) }
    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val animations = LocalAnimationsEnabled.current

    LaunchedEffect(Unit) {
        if (!isPin) {
            focusRequester.requestFocus()
            keyboard?.show()
        } else if (state.privateLockBioEnabled && onBiometric != null) {
            onBiometric(onUnlocked) { /* user can use PIN */ }
        }
    }

    fun failPin() {
        error = "Wrong ${if (isPin) "PIN" else "password"}"
        lockedOut = true
        errorKey++
        scope.launch {
            if (animations) {
                for (x in listOf(0f, -18f, 18f, -12f, 12f, -6f, 6f, 0f)) {
                    shake.animateTo(x, spring(stiffness = Spring.StiffnessHigh))
                }
            } else {
                shake.snapTo(0f)
            }
            delay(900)
            pin = ""
            password = ""
            lockedOut = false
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black).clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = statusTop + 12.dp, bottom = navBottom + 20.dp)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text("‹", color = pal.text, style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.title2)
                }
                Spacer(Modifier.weight(1f))
                Text(title, color = pal.text, style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.headline)
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(40.dp))
            }

            Spacer(Modifier.height(36.dp))
            Text(
                subtitle ?: if (isPin) "Enter your PIN" else "Enter your password",
                color = pal.muted,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline
            )
            Spacer(Modifier.height(18.dp))

            if (isPin) {
                PinIndicators(count = pinLength, filledCount = pin.length, errorKey = errorKey)
                Spacer(Modifier.height(28.dp))

                PinKeypad(
                    enabled = !lockedOut,
                    showBiometric = state.privateLockBioEnabled && onBiometric != null,
                    onDigit = { key ->
                        if (pin.length < pinLength) {
                            error = null
                            val next = pin + key
                            pin = next
                            if (next.length == pinLength) {
                                if (state.verifyPrivatePin(next)) onUnlocked() else failPin()
                            }
                        }
                    },
                    onDelete = { pin = pin.dropLast(1); error = null },
                    onBiometric = { onBiometric?.invoke(onUnlocked) { error = "Biometric failed" } }
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth().offset { IntOffset(shake.value.roundToInt(), 0) }) {
                    BasicTextField(
                        value = password,
                        onValueChange = { if (!lockedOut) { password = it; error = null } },
                        singleLine = true,
                        modifier = Modifier.focusRequester(focusRequester),
                        textStyle = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.callout.copy(color = pal.text),
                        cursorBrush = SolidColor(pal.text),
                        visualTransformation = PasswordVisualTransformation(),
                        decorationBox = { inner ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .padding(horizontal = 16.dp, vertical = 16.dp)
                            ) {
                                if (password.isEmpty()) Text("Password", color = pal.muted, style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline)
                                inner()
                            }
                        }
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (state.privateLockBioEnabled && onBiometric != null) {
                            Box(
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.08f)).clickable(enabled = !lockedOut) {
                                    onBiometric(onUnlocked) { error = "Biometric failed" }
                                }.padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Biometric",
                                    color = pal.text,
                                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
                                        io.github.neoruaa.glasmio.core.IosTextStyle.Subheadline,
                                        io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
                                    ]
                                )
                            }
                        }
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Blue).clickable(enabled = !lockedOut) {
                                if (state.verifyPrivatePin(password)) onUnlocked() else failPin()
                            }.padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Unlock",
                                color = Color.White,
                                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
                                    io.github.neoruaa.glasmio.core.IosTextStyle.Subheadline,
                                    io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
                                ]
                            )
                        }
                    }
                }
            }

            if (error != null) {
                Spacer(Modifier.height(14.dp))
                Text(error ?: "", color = Color(0xFFFF6B6B), style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.footnote)
            }
        }
    }
}

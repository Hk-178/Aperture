package com.aperture.gallery

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
    val shake = remember { Animatable(0f) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        if (!isPin) {
            focusRequester.requestFocus()
            keyboard?.show()
        } else if (state.privateLockBioEnabled && onBiometric != null) {
            onBiometric(onUnlocked) { /* user can use PIN */ }
        }
    }

    suspend fun fail() {
        error = "Wrong ${if (isPin) "PIN" else "password"}"
        lockedOut = true
        // shake
        for (x in listOf(0f, -18f, 18f, -12f, 12f, -6f, 6f, 0f)) {
            shake.snapTo(x)
        }
        delay(900)
        pin = ""
        password = ""
        lockedOut = false
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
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
                    Text("‹", color = pal.text, fontSize = 24.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.weight(1f))
                Text(title, color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(40.dp))
            }

            Spacer(Modifier.height(36.dp))
            Text(subtitle ?: if (isPin) "Enter your PIN" else "Enter your password", color = pal.muted, fontSize = 14.sp)
            Spacer(Modifier.height(18.dp))

            if (isPin) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.offset { IntOffset(shake.value.roundToInt(), 0) }
                ) {
                    repeat(pinLength) { i ->
                        val filled = i < pin.length
                        Text(
                            text = if (filled) "•" else "°",
                            color = if (filled) pal.text else pal.muted.copy(alpha = 0.5f),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(Modifier.height(28.dp))

                val keys = listOf(
                    listOf("1","2","3"),
                    listOf("4","5","6"),
                    listOf("7","8","9"),
                    listOf("bio","0","del")
                )
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    keys.forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            row.forEach { key ->
                                when (key) {
                                    "bio" -> {
                                        if (state.privateLockBioEnabled && onBiometric != null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(78.dp)
                                                    .clip(RoundedCornerShape(28.dp))
                                                    .background(Color.White.copy(alpha = 0.08f))
                                                    .clickable(enabled = !lockedOut) {
                                                        onBiometric(onUnlocked) { error = "Biometric failed" }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("Bio", color = pal.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                            }
                                        } else {
                                            Spacer(Modifier.size(78.dp))
                                        }
                                    }
                                    "del" -> {
                                        Box(
                                            modifier = Modifier
                                                .size(78.dp)
                                                .clip(RoundedCornerShape(28.dp))
                                                .background(Color.White.copy(alpha = 0.08f))
                                                .clickable(enabled = !lockedOut) { pin = pin.dropLast(1); error = null },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("⌫", color = pal.text, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                    else -> {
                                        Box(
                                            modifier = Modifier
                                                .size(78.dp)
                                                .clip(RoundedCornerShape(28.dp))
                                                .background(Color.White.copy(alpha = 0.08f))
                                                .clickable(enabled = !lockedOut) {
                                                    if (pin.length < pinLength) {
                                                        error = null
                                                        pin += key
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(key, color = pal.text, fontSize = 24.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // auto-submit on full PIN
                LaunchedEffect(pin) {
                    if (!lockedOut && pin.length == pinLength) {
                        if (state.verifyPrivatePin(pin)) {
                            onUnlocked()
                        } else {
                            fail()
                        }
                    }
                }
            } else {
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                Column(modifier = Modifier.fillMaxWidth().offset { IntOffset(shake.value.roundToInt(), 0) }) {
                    BasicTextField(
                        value = password,
                        onValueChange = { if (!lockedOut) { password = it; error = null } },
                        singleLine = true,
                        modifier = Modifier.focusRequester(focusRequester),
                        textStyle = TextStyle(color = pal.text, fontSize = 16.sp),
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
                                if (password.isEmpty()) Text("Password", color = pal.muted, fontSize = 15.sp)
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
                            ) { Text("Biometric", color = pal.text, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
                        }
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Blue).clickable(enabled = !lockedOut) {
                                if (state.verifyPrivatePin(password)) onUnlocked() else {
                                    scope.launch { fail() }
                                }
                            }.padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("Unlock", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }

            if (error != null) {
                Spacer(Modifier.height(14.dp))
                Text(error ?: "", color = Color(0xFFFF6B6B), fontSize = 13.sp)
            }
        }
    }
}

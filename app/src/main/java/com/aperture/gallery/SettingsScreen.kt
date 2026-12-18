package com.aperture.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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

private enum class SettingsMenu { SORT, EDIT }

private data class SettingsRoute(
    val aboutOpen: Boolean,
    val aboutSub: AboutSubPage?,
    val privateLockSetup: Boolean = false
) {
    val depth: Int get() = when {
        aboutSub != null -> 2
        aboutOpen || privateLockSetup -> 1
        else -> 0
    }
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
    var privateLockSetupOpen by remember { mutableStateOf(false) }
    ScreenTracker.current = when {
        aboutSub != null -> "Settings About sub-page"
        aboutOpen -> "Settings About"
        privateLockSetupOpen -> "Private lock setup"
        else -> "Settings"
    }

    BackHandler(enabled = aboutSub != null || aboutOpen || privateLockSetupOpen) {
        when {
            aboutSub != null -> aboutSub = null
            aboutOpen -> aboutOpen = false
            privateLockSetupOpen -> privateLockSetupOpen = false
        }
    }

    val animations = LocalAnimationsEnabled.current
    val route = SettingsRoute(aboutOpen, aboutSub, privateLockSetupOpen)
    AnimatedContent(
        targetState = route,
        transitionSpec = {
            if (!animations) {
                fadeIn(snap()) togetherWith fadeOut(snap())
            } else if (targetState.depth > initialState.depth) {
                // New subpage slides over the parent; keep parent stationary/opaque to avoid
                // showing the Photos screen behind Settings during the transition.
                ((slideInHorizontally(tween(260)) { it } + fadeIn(tween(140))) togetherWith
                    slideOutHorizontally(tween(260)) { -it / 4 }).apply {
                    targetContentZIndex = 1f
                }
            } else {
                // Parent stays put as the subpage slides away.
                (EnterTransition.None togetherWith
                    (slideOutHorizontally(tween(240)) { it } + fadeOut(tween(160)))).apply {
                    targetContentZIndex = -1f
                }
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
            current.privateLockSetup -> PrivateLockSetupScreen(
                state = state,
                onBack = { privateLockSetupOpen = false }
            )
            else -> SettingsMain(
                state = state,
                onBack = onBack,
                onOpenGooglePhotos = onOpenGooglePhotos,
                onOpenPermissions = onOpenPermissions,
                onOpenAbout = { aboutOpen = true },
                onOpenPrivateLockSetup = { privateLockSetupOpen = true },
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
    onOpenPrivateLockSetup: () -> Unit,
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
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var checkingUpdates by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var showPrivateLockDialog by remember { mutableStateOf(false) }

    fun checkUpdates() {
        if (checkingUpdates) return
        checkingUpdates = true
        scope.launch {
            val result = checkForUpdates(context)
            state.markUpdateChecked()
            checkingUpdates = false
            updateResult = result
        }
    }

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
                    .verticalScroll(scrollState)
                    .padding(start = 16.dp, end = 16.dp, top = statusTop + 78.dp, bottom = navBottom + 20.dp)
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

                Spacer(Modifier.height(16.dp))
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

                Spacer(Modifier.height(16.dp))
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

                Spacer(Modifier.height(16.dp))
                SectionLabel("Security")
                SettingsCard {
                    ToggleRow(
                        title = "App lock",
                        subtitle = "Use your device screen lock to unlock Aperture",
                        checked = state.appLockEnabled,
                        onCheckedChange = { state.updateAppLockEnabled(it) }
                    )
                }

                Spacer(Modifier.height(16.dp))
                SectionLabel("Private folder")
                SettingsCard {
                    SettingsNavRow(
                        title = "Private folder lock",
                        value = when (state.privateLockMode) { "device" -> "Device lock"; "pin" -> "PIN/password"; else -> "None" },
                        trailingIcon = Icons.chevronUpDown,
                        onClick = { showPrivateLockDialog = true }
                    )
                    if (state.privateLockMode == "pin") {
                        CardDivider()
                        SettingsNavRow(
                            title = "Change PIN/password",
                            onClick = onOpenPrivateLockSetup
                        )
                        CardDivider()
                        ToggleRow(
                            title = "Biometric unlock",
                            subtitle = "Use fingerprint/biometric to unlock Private folder",
                            checked = state.privateLockBioEnabled,
                            onCheckedChange = { state.updatePrivateLockBioEnabled(it) }
                        )
                    }
                    CardDivider()
                    Text(
                        text = "Private items are hidden from Aperture views. They are not moved into separate encrypted storage.",
                        color = pal.muted,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))
                SectionLabel("Updates")
                SettingsCard {
                    SettingsNavRow(
                        title = if (checkingUpdates) "Checking for updates..." else "Check for updates",
                        onClick = { checkUpdates() }
                    )
                    CardDivider()
                    ToggleRow(
                        title = "Check automatically",
                        subtitle = "Checks once a day when you open Aperture",
                        checked = state.autoUpdateCheckEnabled,
                        onCheckedChange = { state.updateAutoUpdateCheckEnabled(it) }
                    )
                }

                Spacer(Modifier.height(16.dp))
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

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Aperture 1.0.5",
                    color = pal.text.copy(alpha = 0.35f),
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 4.dp)
                )
            }

        }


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

        if (showPrivateLockDialog) {
            androidx.compose.ui.window.Dialog(onDismissRequest = { showPrivateLockDialog = false }) {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF171718)).padding(20.dp)
                ) {
                    Text("Private folder lock", color = pal.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    listOf("none" to "None", "device" to "Device screen lock", "pin" to "PIN/password").forEach { (mode, label) ->
                        val selected = state.privateLockMode == mode
                        Text(
                            text = if (selected) "✓  $label" else "    $label",
                            color = if (selected) Blue else pal.text,
                            fontSize = 15.sp,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                when (mode) {
                                    "none" -> { state.setPrivateLockNone(); showPrivateLockDialog = false }
                                    "device" -> { state.setPrivateLockDevice(); showPrivateLockDialog = false }
                                    "pin" -> { showPrivateLockDialog = false; onOpenPrivateLockSetup() }
                                }
                            }.padding(horizontal = 12.dp, vertical = 14.dp)
                        )
                    }
                }
            }
        }

        val ur = updateResult
        if (ur != null) {
            UpdateResultDialog(
                result = ur,
                onDismiss = { updateResult = null },
                onOpenUrl = { url ->
                    updateResult = null
                    onOpenUrl(url)
                }
            )
        }
    }
}


@Composable
private fun PrivateLockSetupScreen(
    state: GalleryState,
    onBack: () -> Unit
) {
    val pal = LocalPalette.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    var mode by remember { mutableStateOf(if (state.privateLockMode == "pin" && !state.hasPrivatePin()) "pin" else "pin") }
    var pinLength by remember { mutableStateOf(4) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var step by remember { mutableStateOf(1) } // 1 enter, 2 confirm
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }

    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    fun resetEntry() {
        pin = ""; confirmPin = ""; password = ""; confirmPassword = ""; error = null; step = 1
    }

    LaunchedEffect(mode) {
        if (mode == "password") {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    BackHandler { onBack() }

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
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Text("‹", color = pal.text, fontSize = 24.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.weight(1f))
                Text("Private lock", color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(40.dp))
            }

            Spacer(Modifier.height(22.dp))

            // Top filter
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(4.dp)
            ) {
                listOf("pin" to "PIN", "password" to "Password").forEach { (key, label) ->
                    val selected = mode == key
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable { mode = key; resetEntry() }
                            .padding(horizontal = 22.dp, vertical = 10.dp)
                    ) {
                        Text(label, color = if (selected) pal.text else pal.muted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    if (targetState == "password") {
                        (slideInHorizontally(tween(220)) { it / 2 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(tween(180)) { -it / 2 } + fadeOut(tween(120)))
                    } else {
                        (slideInHorizontally(tween(220)) { -it / 2 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(tween(180)) { it / 2 } + fadeOut(tween(120)))
                    }
                },
                label = "lock-mode",
                modifier = Modifier.fillMaxWidth()
            ) { selectedMode ->
                if (selectedMode == "pin") {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (step == 1) "Enter ${pinLength}-digit PIN" else "Confirm PIN",
                            color = pal.muted, fontSize = 14.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            val activePin = if (step == 1) pin else confirmPin
                            repeat(pinLength) { i ->
                                val filled = i < activePin.length
                                Text(
                                    text = if (filled) "•" else "°",
                                    color = if (filled) pal.text else pal.muted.copy(alpha = 0.5f),
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).padding(4.dp)
                        ) {
                            listOf(4, 6).forEach { len ->
                                val selected = pinLength == len
                                Box(
                                    modifier = Modifier.clip(RoundedCornerShape(50))
                                        .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                                        .clickable { pinLength = len; resetEntry() }
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text("$len digits", color = if (selected) pal.text else pal.muted, fontSize = 13.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(24.dp))

                        val keys = listOf(
                            listOf("1","2","3"),
                            listOf("4","5","6"),
                            listOf("7","8","9"),
                            listOf("","0","del")
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            keys.forEach { row ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    row.forEach { key ->
                                        if (key.isEmpty()) {
                                            Spacer(Modifier.size(78.dp))
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(78.dp)
                                                    .clip(RoundedCornerShape(28.dp))
                                                    .background(Color.White.copy(alpha = 0.08f))
                                                    .clickable {
                                                        error = null
                                                        if (key == "del") {
                                                            if (step == 1) pin = pin.dropLast(1) else confirmPin = confirmPin.dropLast(1)
                                                        } else {
                                                            if (step == 1) {
                                                                if (pin.length < pinLength) pin += key
                                                                if (pin.length == pinLength) step = 2
                                                            } else {
                                                                if (confirmPin.length < pinLength) confirmPin += key
                                                                if (confirmPin.length == pinLength) {
                                                                    if (confirmPin == pin) {
                                                                        state.setPrivateLockPin(pin)
                                                                        onBack()
                                                                    } else {
                                                                        error = "PINs do not match"
                                                                        confirmPin = ""
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (key == "del") "⌫" else key,
                                                    color = pal.text,
                                                    fontSize = if (key == "del") 20.sp else 24.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("Set a password for your private folder.", color = pal.muted, fontSize = 14.sp)
                        Spacer(Modifier.height(18.dp))
                        GlassyPasswordField(value = password, placeholder = "Password", onValueChange = { password = it; error = null }, modifier = Modifier.focusRequester(focusRequester))
                        Spacer(Modifier.height(12.dp))
                        GlassyPasswordField(value = confirmPassword, placeholder = "Confirm password", onValueChange = { confirmPassword = it; error = null })
                        Spacer(Modifier.height(20.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Blue)
                                .clickable {
                                    when {
                                        password.length < 4 -> error = "Use at least 4 characters"
                                        password != confirmPassword -> error = "Passwords do not match"
                                        else -> { state.setPrivateLockPin(password); onBack() }
                                    }
                                }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Save password", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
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

@Composable
private fun GlassyPasswordField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    val pal = LocalPalette.current
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        modifier = modifier,
        textStyle = androidx.compose.ui.text.TextStyle(color = pal.text, fontSize = 16.sp),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(pal.text),
        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                if (value.isEmpty()) Text(placeholder, color = pal.muted, fontSize = 15.sp)
                inner()
            }
        }
    )
}
@Composable
private fun UpdateResultDialog(
    result: UpdateCheckResult,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val pal = LocalPalette.current
    val title: String
    val body: String
    val actionLabel: String?
    val actionUrl: String?
    when (result) {
        is UpdateCheckResult.UpdateAvailable -> {
            title = "Update available"
            body = "Aperture ${result.info.latestVersion} is available. You're using ${currentVersionName(androidx.compose.ui.platform.LocalContext.current)}."
            actionLabel = "Open release"
            actionUrl = result.info.releaseUrl
        }
        is UpdateCheckResult.UpToDate -> {
            title = "You're up to date"
            body = "Aperture ${result.currentVersion} is the latest version."
            actionLabel = null
            actionUrl = null
        }
        is UpdateCheckResult.Failed -> {
            title = "Couldn't check for updates"
            body = result.message
            actionLabel = null
            actionUrl = null
        }
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF171718))
                .padding(20.dp)
        ) {
            Text(title, color = pal.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text(body, color = pal.muted, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    text = "Close",
                    color = pal.muted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
                if (actionLabel != null && actionUrl != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = actionLabel,
                        color = Blue,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onOpenUrl(actionUrl) }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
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
        }.getOrNull() ?: "1.0.5"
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
        modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 8.dp)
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

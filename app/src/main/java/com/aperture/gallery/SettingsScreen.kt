package com.aperture.gallery

import io.github.neoruaa.glasmio.glass.glassBackdropSource
import io.github.neoruaa.glasmio.glass.trackBackdropPosition

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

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
    var downloadState by remember { mutableStateOf<UpdateDownloadState>(UpdateDownloadState.Idle) }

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
        // Page content recorded for Glasmio glass; the menus sample it from
        // outside the recording.
        val pageBackdrop = io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop()
        val blurVisible by remember {
            derivedStateOf { (scrollState.value / 70f).coerceIn(0f, 1f) }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassBackdropSource(pageBackdrop)
                .trackBackdropPosition(pageBackdrop)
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
                        onClick = onOpenPrivateLockSetup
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
                        text = "Private items are moved into app-private vault storage (hidden from other gallery apps). They are not separately encrypted, and uninstalling/clearing app data can remove them.",
                        color = pal.muted,
                        style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.caption1,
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
                    text = "Aperture ${currentVersionName(context)}",
                    color = pal.text.copy(alpha = 0.35f),
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.caption1,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 4.dp)
                )
            }

        }


        ProgressiveBlurHeader(
            backdrop = pageBackdrop,
            height = statusTop + 96.dp,
            visible = blurVisible,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        PageHeader(
            backdrop = pageBackdrop,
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

        GlasmioGlassMenu(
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
            anchor = sortRect,
            backdrop = pageBackdrop
        )
        GlasmioGlassMenu(
            entries = EditSaving.entries.map { option ->
                MenuEntry(
                    label = option.label,
                    checked = state.editSaving == option,
                    onClick = { state.updateEditSaving(option) }
                )
            },
            onDismiss = { openMenu = null },
            visible = openMenu == SettingsMenu.EDIT,
            anchor = editRect,
            backdrop = pageBackdrop,
            width = 220.dp
        )

        val ur = updateResult
        if (ur != null) {
            when (ur) {
                is UpdateCheckResult.UpdateAvailable -> {
                    UpdateAvailableSheet(
                        info = ur.info,
                        downloadState = downloadState,
                        onDismiss = {
                            updateResult = null
                            downloadState = UpdateDownloadState.Idle
                        },
                        onDownload = {
                            val url = ur.info.downloadUrl ?: ur.info.releaseUrl
                            if (ur.info.downloadUrl == null) {
                                onOpenUrl(url)
                            } else {
                                downloadState = UpdateDownloadState.Downloading(0f)
                                scope.launch {
                                    runCatching {
                                        downloadUpdateApk(context, url, ur.info.latestVersion) { p ->
                                            downloadState = UpdateDownloadState.Downloading(p)
                                        }
                                    }.onSuccess { file ->
                                        downloadState = UpdateDownloadState.Ready(file)
                                    }.onFailure { e ->
                                        downloadState = UpdateDownloadState.Failed(e.message ?: "Download failed")
                                    }
                                }
                            }
                        },
                        onInstall = { file ->
                            if (canInstallPackages(context)) {
                                runCatching { installApk(context, file) }
                                    .onFailure {
                                        downloadState = UpdateDownloadState.Failed(it.message ?: "Couldn't open installer")
                                    }
                            } else {
                                openInstallPermissionSettings(context)
                            }
                        }
                    )
                }
                else -> {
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
    }
}


@Composable
private fun PrivateLockSetupScreen(
    state: GalleryState,
    onBack: () -> Unit
) {
    val needsVerify = state.privateLockMode == "pin" && state.hasPrivatePin()
    var verified by remember { mutableStateOf(!needsVerify) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? MainActivity

    if (!verified) {
        PrivateLockAuthScreen(
            title = "Verify lock",
            subtitle = "Enter current lock to continue",
            state = state,
            onDismiss = onBack,
            onUnlocked = { verified = true },
            onBiometric = { onSuccess, onFail -> activity?.tryBiometricUnlock(onSuccess, onFail) ?: onFail() }
        )
        return
    }

    val pal = LocalPalette.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    var mode by remember { mutableStateOf(if (state.privateLockKind == "password") "password" else "pin") }
    var pinLength by remember { mutableIntStateOf(state.privatePinLength) }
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

    // Record only the lock screen's own solid background into a local backdrop and draw the
    // content above it, so the glass controls never sample the gallery behind the screen.
    io.github.neoruaa.glasmio.glass.GlasmioBackdropHost(
        sampledColor = io.github.neoruaa.glasmio.core.GlasmioTheme.colors.groupedBackground,
        modifier = Modifier.fillMaxSize()
    ) {
    Box(modifier = Modifier.fillMaxSize().clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = statusTop + 12.dp, bottom = navBottom + 20.dp)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                io.github.neoruaa.glasmio.ui.GlasmioIconButton(onClick = onBack) {
                    AppIcon(
                        id = Icons.back,
                        modifier = Modifier.size(18.dp),
                        tint = io.github.neoruaa.glasmio.core.GlasmioTheme.colors.content
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Private lock",
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                    color = io.github.neoruaa.glasmio.core.GlasmioTheme.colors.content
                )
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(40.dp))
            }

            Spacer(Modifier.height(22.dp))

            // Top filter
            GlasmioSegmentedControl(
                items = listOf("pin" to "PIN", "password" to "Password"),
                selected = mode,
                onSelected = { mode = it; resetEntry() },
                modifier = Modifier.width(220.dp),
                height = 34.dp
            )

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                io.github.neoruaa.glasmio.ui.GlasmioButton(
                    onClick = { state.setPrivateLockDevice(); onBack() }
                ) { Text("Use device lock") }
                io.github.neoruaa.glasmio.ui.GlasmioButton(
                    onClick = { state.setPrivateLockNone(); onBack() }
                ) { Text("No lock") }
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
                    var errorKey by remember { mutableIntStateOf(0) }
                    val scope = rememberCoroutineScope()
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (step == 1) "Enter ${pinLength}-digit PIN" else "Confirm PIN",
                            color = pal.muted,
                            style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline
                        )
                        Spacer(Modifier.height(10.dp))
                        val activePin = if (step == 1) pin else confirmPin
                        PinIndicators(count = pinLength, filledCount = activePin.length, errorKey = errorKey)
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
                                    Text(
                                        "$len digits",
                                        color = if (selected) pal.text else pal.muted,
                                        style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.footnote
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(24.dp))

                        PinKeypad(
                            enabled = true,
                            showBiometric = false,
                            onDigit = { key ->
                                error = null
                                if (step == 1) {
                                    if (pin.length < pinLength) {
                                        pin += key
                                        if (pin.length == pinLength) step = 2
                                    }
                                } else {
                                    if (confirmPin.length < pinLength) {
                                        val next = confirmPin + key
                                        confirmPin = next
                                        if (next.length == pinLength) {
                                            if (next == pin) {
                                                state.setPrivateLockPin(pin, "pin", pinLength)
                                                onBack()
                                            } else {
                                                error = "PINs do not match"
                                                errorKey++
                                                scope.launch {
                                                    kotlinx.coroutines.delay(900)
                                                    confirmPin = ""
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            onDelete = {
                                error = null
                                if (step == 1) pin = pin.dropLast(1) else confirmPin = confirmPin.dropLast(1)
                            },
                            onBiometric = {}
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Set a password for your private folder.",
                            color = pal.muted,
                            style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline
                        )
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
                                        else -> { state.setPrivateLockPin(password, "password", 4); onBack() }
                                    }
                                }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Save password",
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
}

@Composable
private fun GlassyPasswordField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = LocalPalette.current
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        modifier = modifier,
        textStyle = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.callout.copy(color = pal.text),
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
                if (value.isEmpty()) Text(placeholder, color = pal.muted, style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline)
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
    GlasmioAlertDialog(
        onDismissRequest = onDismiss,
        title = title,
        message = body,
        buttons = buildList {
            add(GlasmioAlertButtonSpec("Close", onDismiss, role = GlasmioAlertButtonRole.Cancel))
            if (actionLabel != null && actionUrl != null) {
                add(GlasmioAlertButtonSpec(actionLabel, { onOpenUrl(actionUrl) }))
            }
        }
    )
}

@Composable
private fun UpdateAvailableSheet(
    info: UpdateInfo,
    downloadState: UpdateDownloadState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onInstall: (java.io.File) -> Unit
) {
    val pal = LocalPalette.current
    GlasmioBottomSheet(onDismissRequest = onDismiss, fitContent = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .animateContentSize()
        ) {
            Text(
                text = "Update available",
                color = pal.text,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.title1
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Aperture ${info.latestVersion}",
                color = pal.muted,
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.body
            )
            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                SimpleMarkdown(
                    text = info.releaseNotes.ifBlank { "A new version is available." },
                    color = pal.text
                )
            }

            AnimatedVisibility(visible = downloadState is UpdateDownloadState.Downloading || downloadState is UpdateDownloadState.Failed) {
                Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    when (downloadState) {
                        is UpdateDownloadState.Downloading -> {
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { downloadState.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = io.github.neoruaa.glasmio.core.GlasmioTheme.colors.accent,
                                trackColor = Color.White.copy(alpha = 0.12f)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${(downloadState.progress * 100).toInt().coerceIn(0, 100)}%",
                                color = pal.muted,
                                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.footnote
                            )
                        }
                        is UpdateDownloadState.Failed -> {
                            Text(
                                text = downloadState.message,
                                color = Color(0xFFFF6B6B),
                                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.footnote
                            )
                        }
                        else -> {}
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                io.github.neoruaa.glasmio.ui.GlasmioButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                when (downloadState) {
                    is UpdateDownloadState.Ready -> {
                        io.github.neoruaa.glasmio.ui.GlasmioButton(
                            onClick = { onInstall(downloadState.file) },
                            emphasis = GlassEmphasis.Prominent,
                            modifier = Modifier.weight(1f)
                        ) { Text("Install") }
                    }
                    is UpdateDownloadState.Downloading -> {
                        io.github.neoruaa.glasmio.ui.GlasmioButton(
                            onClick = {},
                            enabled = false,
                            emphasis = GlassEmphasis.Prominent,
                            modifier = Modifier.weight(1f)
                        ) { Text("Downloading...") }
                    }
                    else -> {
                        io.github.neoruaa.glasmio.ui.GlasmioButton(
                            onClick = onDownload,
                            emphasis = GlassEmphasis.Prominent,
                            modifier = Modifier.weight(1f)
                        ) { Text("Download") }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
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
    val version = remember { currentVersionName(context) }
    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val blurVisible by remember {
            derivedStateOf { (scrollState.value / 70f).coerceIn(0f, 1f) }
        }
        // Page content recorded for the Glasmio header glass; the header draws outside it.
        val pageBackdrop = io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassBackdropSource(pageBackdrop)
                .trackBackdropPosition(pageBackdrop)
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
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.largeTitle
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Version: $version",
                    color = MutedText,
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Your photos and videos, kept local.",
                    color = pal.text.copy(alpha = 0.88f),
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "No account. No cloud uploads. No ads.",
                    color = pal.muted,
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.footnote,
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
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.footnote,
                    textAlign = TextAlign.Center
                )
            }
        }


        ProgressiveBlurHeader(
            backdrop = pageBackdrop,
            height = statusTop + 96.dp,
            visible = blurVisible,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        PageHeader(
            backdrop = pageBackdrop,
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
        val blurVisible by remember {
            derivedStateOf { (scrollState.value / 70f).coerceIn(0f, 1f) }
        }
        // Page content recorded for the Glasmio header glass; the header draws outside it.
        val pageBackdrop = io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassBackdropSource(pageBackdrop)
                .trackBackdropPosition(pageBackdrop)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(start = 22.dp, end = 22.dp, top = statusTop + 90.dp, bottom = navBottom + 32.dp)
            ) {
                val bodyStyle = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.body
                val body = pal.text.copy(alpha = 0.86f)
                when (page) {
                    AboutSubPage.AGREEMENT -> {
                        Paragraph(
                            "Use Aperture only with photos and videos you have the right to view and change.",
                            body, bodyStyle
                        )
                        Paragraph(
                            "Aperture is provided as it is, without warranty. You are responsible for anything you delete, move, rename, convert or share.",
                            body, bodyStyle
                        )
                    }
                    AboutSubPage.PRIVACY -> {
                        Paragraph(
                            "Everything stays on this device. Your photos, videos, settings and lists are not uploaded, and no data is collected.",
                            body, bodyStyle
                        )
                        Paragraph(
                            "No account, analytics, ads, crash reports or location tracking. The network is used only when you open a link or an external app, which follows its own privacy policy.",
                            body, bodyStyle
                        )
                    }
                    AboutSubPage.LICENCES -> {
                        Paragraph(
                            "Jetpack Compose, Coil and Glasmio (UI/glass components) are used under the Apache License 2.0.",
                            body, bodyStyle
                        )
                        Paragraph(
                            "UI icons use SF Symbols via Glasmio/SFCompose (Apache License 2.0). SF Symbols are provided by Apple Inc. under Apple's terms; no SF Pro font is bundled.",
                            body, bodyStyle
                        )
                        Paragraph(
                            "The Aperture launcher mark and Google Photos brand mark are original vectors.",
                            body, bodyStyle
                        )
                    }
                }
            }
        }


        ProgressiveBlurHeader(
            backdrop = pageBackdrop,
            height = statusTop + 96.dp,
            visible = blurVisible,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        PageHeader(
            backdrop = pageBackdrop,
            title = page.title,
            statusTop = statusTop,
            onBack = onBack
        )
    }
}

@Composable
private fun Paragraph(text: String, color: Color, style: androidx.compose.ui.text.TextStyle) {
    Text(
        text = text,
        color = color,
        style = style,
        modifier = Modifier.padding(bottom = 14.dp)
    )
}


@Composable
private fun SectionLabel(text: String) {
    val pal = LocalPalette.current
    Text(
        text = text,
        color = pal.muted,
        style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles[
            io.github.neoruaa.glasmio.core.IosTextStyle.Caption1,
            io.github.neoruaa.glasmio.core.IosTextVariant.Emphasized
        ],
        modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    // Glasmio's grouped table: iOS card frame, continuous corners, material
    // context for rows and lenses.
    GlasmioGroupedList(content = content)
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
    GlasmioListRow(
        title = title,
        modifier = modifier,
        detail = value,
        onClick = onClick,
        trailing = {
            AppIcon(
                id = trailingIcon,
                modifier = Modifier.size(18.dp),
                tint = LocalPalette.current.muted.copy(alpha = 0.75f)
            )
        },
        leading = icon?.let {
            {
                AppIcon(
                    id = it,
                    modifier = Modifier.size(24.dp),
                    tint = if (untintedIcon) Color.Unspecified else LocalPalette.current.text
                )
            }
        }
    )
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
                style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.subheadline,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = pal.muted,
                    style = io.github.neoruaa.glasmio.core.GlasmioTheme.textStyles.caption1,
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

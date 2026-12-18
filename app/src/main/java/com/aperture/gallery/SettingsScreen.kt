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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

private enum class SettingsMenu { SORT, EDIT }

private enum class SettingsPage(val title: String) {
    VIEW("View"),
    PLAYBACK("Playback"),
    SECURITY("Security"),
    PRIVATE("Private folder"),
    UPDATES("Updates"),
    ABOUT("About")
}

private data class SettingsRoute(
    val page: SettingsPage? = null,
    val aboutSub: AboutSubPage? = null,
    val privateLockSetup: Boolean = false
) {
    val depth: Int get() = when {
        aboutSub != null || privateLockSetup -> 2
        page != null -> 1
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
    var page by remember { mutableStateOf<SettingsPage?>(null) }
    var aboutSub by remember { mutableStateOf<AboutSubPage?>(null) }
    var privateLockSetupOpen by remember { mutableStateOf(false) }
    ScreenTracker.current = when {
        aboutSub != null -> "Settings About sub-page"
        privateLockSetupOpen -> "Private lock setup"
        page != null -> "Settings ${page?.title}"
        else -> "Settings"
    }

    BackHandler(enabled = aboutSub != null || privateLockSetupOpen || page != null) {
        when {
            aboutSub != null -> aboutSub = null
            privateLockSetupOpen -> privateLockSetupOpen = false
            page != null -> page = null
        }
    }

    val animations = LocalAnimationsEnabled.current
    val route = SettingsRoute(page, aboutSub, privateLockSetupOpen)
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
            current.privateLockSetup -> PrivateLockSetupScreen(
                state = state,
                onBack = { privateLockSetupOpen = false }
            )
            current.page == SettingsPage.ABOUT -> AboutScreen(
                onBack = { page = null },
                onOpenSub = { aboutSub = it }
            )
            current.page == SettingsPage.VIEW -> SettingsViewPage(
                state = state,
                onBack = { page = null },
                onOpenGooglePhotos = onOpenGooglePhotos,
                onOpenPermissions = onOpenPermissions
            )
            current.page == SettingsPage.PLAYBACK -> SettingsPlaybackPage(
                state = state,
                onBack = { page = null }
            )
            current.page == SettingsPage.SECURITY -> SettingsSecurityPage(
                state = state,
                onBack = { page = null }
            )
            current.page == SettingsPage.PRIVATE -> SettingsPrivatePage(
                state = state,
                onBack = { page = null },
                onOpenPrivateLockSetup = { privateLockSetupOpen = true }
            )
            current.page == SettingsPage.UPDATES -> SettingsUpdatesPage(
                state = state,
                onBack = { page = null },
                onOpenUrl = onOpenUrl
            )
            else -> SettingsMain(
                onBack = onBack,
                onOpenPage = { page = it }
            )
        }
    }
}


@Composable
private fun SettingsMain(
    onBack: () -> Unit,
    onOpenPage: (SettingsPage) -> Unit
) {
    val pal = LocalPalette.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val scrollState = rememberScrollState()
    val context = androidx.compose.ui.platform.LocalContext.current

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val backdrop = rememberLayerBackdrop {
            drawRect(pal.bg)
            drawContent()
        }
        val blurVisible by remember { derivedStateOf { (scrollState.value / 70f).coerceIn(0f, 1f) } }

        Box(modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(top = statusTop + 76.dp, bottom = navBottom + 28.dp)
            ) {
                SettingsCard {
                    SettingsNavRow("View", onClick = { onOpenPage(SettingsPage.VIEW) })
                    CardDivider()
                    SettingsNavRow("Playback", onClick = { onOpenPage(SettingsPage.PLAYBACK) })
                    CardDivider()
                    SettingsNavRow("Security", onClick = { onOpenPage(SettingsPage.SECURITY) })
                    CardDivider()
                    SettingsNavRow("Private folder", onClick = { onOpenPage(SettingsPage.PRIVATE) })
                    CardDivider()
                    SettingsNavRow("Updates", onClick = { onOpenPage(SettingsPage.UPDATES) })
                    CardDivider()
                    SettingsNavRow("About", onClick = { onOpenPage(SettingsPage.ABOUT) })
                }

                Spacer(Modifier.height(22.dp))
                val about = "Version " + currentVersionName(context)
                Text(
                    text = about,
                    color = pal.muted.copy(alpha = 0.75f),
                    fontSize = 12.5.sp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    textAlign = TextAlign.Center
                )
            }
        }

        ProgressiveBlurHeader(
            backdrop = backdrop,
            sourceHeight = 280.dp,
            maxBlurRadius = 42.dp,
            visible = blurVisible
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = statusTop + 8.dp)
                .padding(horizontal = 16.dp)
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlyphCircleButton(
                icon = Icons.back,
                description = "Back",
                onClick = onBack
            )
            Spacer(Modifier.width(14.dp))
            Text("Settings", color = pal.text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SettingsSectionScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val pal = LocalPalette.current
    val statusTop = statusTopPadding()
    val navBottom = navBottomPadding()
    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val backdrop = rememberLayerBackdrop {
            drawRect(pal.bg)
            drawContent()
        }
        val blurVisible by remember { derivedStateOf { (scrollState.value / 70f).coerceIn(0f, 1f) } }
        Box(modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(top = statusTop + 76.dp, bottom = navBottom + 28.dp),
                content = content
            )
        }
        ProgressiveBlurHeader(backdrop = backdrop, sourceHeight = 280.dp, maxBlurRadius = 42.dp, visible = blurVisible)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = statusTop + 8.dp).padding(horizontal = 16.dp).height(56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlyphCircleButton(icon = Icons.back, description = "Back", onClick = onBack)
            Spacer(Modifier.width(14.dp))
            Text(title, color = pal.text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SettingsViewPage(
    state: GalleryState,
    onBack: () -> Unit,
    onOpenGooglePhotos: () -> Unit,
    onOpenPermissions: () -> Unit
) {
    val pal = LocalPalette.current
    var openMenu by remember { mutableStateOf<SettingsMenu?>(null) }
    var sortRect by remember { mutableStateOf(Rect.Zero) }
    var editRect by remember { mutableStateOf(Rect.Zero) }
    BackHandler(enabled = openMenu != null) { openMenu = null }

    Box(modifier = Modifier.fillMaxSize()) {
        SettingsSectionScaffold(title = "View", onBack = onBack) {
            SettingsCard {
                SettingsNavRow("Photo source", onClick = onOpenPermissions)
                CardDivider()
                SettingsNavRow(
                    title = "Google Photos",
                    onClick = onOpenGooglePhotos,
                    leading = {
                        Image(
                            painter = painterResource(Icons.googlePhotos),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                )
            }

            Spacer(Modifier.height(16.dp))
            SettingsCard {
                SettingsNavRow(
                    title = "Sort photos by",
                    value = state.sort.label,
                    trailingIcon = Icons.chevronUpDown,
                    onClick = { openMenu = SettingsMenu.SORT },
                    onBounds = { sortRect = it }
                )
                CardDivider()
                SettingsNavRow(
                    title = "Edit after save action",
                    value = state.editSave.label,
                    trailingIcon = Icons.chevronUpDown,
                    onClick = { openMenu = SettingsMenu.EDIT },
                    onBounds = { editRect = it }
                )
            }
        }

        if (openMenu != null) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.30f))
                    .clickable(indication = null, interactionSource = null) { openMenu = null }
            )
        }
        when (openMenu) {
            SettingsMenu.SORT -> SelectionMenu(
                title = "Sort photos by",
                options = SortOption.entries.map { it to it.label },
                selected = state.sort,
                anchor = sortRect,
                onSelect = { state.updateSort(it); openMenu = null },
                onDismiss = { openMenu = null }
            )
            SettingsMenu.EDIT -> SelectionMenu(
                title = "Edit after save action",
                options = EditSaveOption.entries.map { it to it.label },
                selected = state.editSave,
                anchor = editRect,
                onSelect = { state.updateEditSave(it); openMenu = null },
                onDismiss = { openMenu = null }
            )
            null -> {}
        }
    }
}

@Composable
private fun SettingsPlaybackPage(state: GalleryState, onBack: () -> Unit) {
    SettingsSectionScaffold(title = "Playback", onBack = onBack) {
        SettingsCard {
            ToggleRow(
                title = "Animations",
                subtitle = "Motion and visual effects in the app",
                checked = state.animationsEnabled,
                onCheckedChange = { state.updateAnimationsEnabled(it) }
            )
        }
    }
}

@Composable
private fun SettingsSecurityPage(state: GalleryState, onBack: () -> Unit) {
    SettingsSectionScaffold(title = "Security", onBack = onBack) {
        SettingsCard {
            ToggleRow(
                title = "App lock",
                subtitle = "Use your device screen lock to unlock Aperture",
                checked = state.appLockEnabled,
                onCheckedChange = { state.updateAppLockEnabled(it) }
            )
        }
    }
}

@Composable
private fun SettingsPrivatePage(
    state: GalleryState,
    onBack: () -> Unit,
    onOpenPrivateLockSetup: () -> Unit
) {
    val pal = LocalPalette.current
    SettingsSectionScaffold(title = "Private folder", onBack = onBack) {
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
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
            )
        }
    }
}

@Composable
private fun SettingsUpdatesPage(
    state: GalleryState,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var checkingUpdates by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    val pal = LocalPalette.current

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

    Box(modifier = Modifier.fillMaxSize()) {
        SettingsSectionScaffold(title = "Updates", onBack = onBack) {
            SettingsCard {
                ToggleRow(
                    title = "Automatic update checks",
                    subtitle = "Check GitHub releases once a day when Aperture opens (off by default)",
                    checked = state.autoUpdateChecksEnabled,
                    onCheckedChange = { state.updateAutoUpdateChecksEnabled(it) }
                )
                CardDivider()
                SettingsNavRow(
                    title = "Check for updates",
                    value = if (checkingUpdates) "Checking..." else "Current: ${currentVersionName(context)}",
                    onClick = { checkUpdates() }
                )
            }
            if (state.lastUpdateCheckAt > 0L) {
                Spacer(Modifier.height(10.dp))
                val whenText = android.text.format.DateFormat.format("MMM d, yyyy HH:mm", java.util.Date(state.lastUpdateCheckAt)).toString()
                Text(
                    text = "Last checked: $whenText",
                    color = pal.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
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

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).clickable { state.setPrivateLockDevice(); onBack() }.padding(horizontal = 14.dp, vertical = 8.dp)
                ) { Text("Use device lock", color = pal.muted, fontSize = 12.sp) }
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).clickable { state.setPrivateLockNone(); onBack() }.padding(horizontal = 14.dp, vertical = 8.dp)
                ) { Text("No lock", color = pal.muted, fontSize = 12.sp) }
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
                            color = pal.muted, fontSize = 14.sp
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
                                    Text("$len digits", color = if (selected) pal.text else pal.muted, fontSize = 13.sp)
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
                                        else -> { state.setPrivateLockPin(password, "password", 4); onBack() }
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
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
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

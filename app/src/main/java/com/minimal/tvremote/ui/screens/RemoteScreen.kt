package com.minimal.tvremote.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.minimal.tvremote.ui.components.HeroRemoteButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimal.tvremote.RemoteViewModel
import com.minimal.tvremote.VoiceState
import com.minimal.tvremote.data.InputMode
import com.minimal.tvremote.net.ConnectionState
import com.minimal.tvremote.ui.components.AppChip
import com.minimal.tvremote.ui.components.DirectionalPad
import com.minimal.tvremote.ui.components.ListeningPanel
import com.minimal.tvremote.ui.components.PillSegment
import com.minimal.tvremote.ui.components.RoundRemoteButton
import com.minimal.tvremote.ui.components.Touchpad
import com.minimal.tvremote.ui.components.VoiceButton
import com.minimal.tvremote.ui.components.VolumeBar
import com.minimal.tvremote.ui.components.staggeredEnter
import com.minimal.tvremote.ui.theme.StatusColors
import kotlinx.coroutines.launch

@Composable
fun RemoteScreen(
    vm: RemoteViewModel,
    privacyOptionsRequired: Boolean,
    onPrivacyOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val device by vm.current.collectAsStateWithLifecycle()
    val connection by vm.connection.collectAsStateWithLifecycle()
    val tvOn by vm.tvOn.collectAsStateWithLifecycle()
    val currentApp by vm.currentApp.collectAsStateWithLifecycle()
    val mode by vm.inputMode.collectAsStateWithLifecycle()
    val voiceState by vm.voiceState.collectAsStateWithLifecycle()
    val voiceLevel by vm.voiceLevel.collectAsStateWithLifecycle()

    var showDevices by rememberSaveable { mutableStateOf(false) }
    var showKeyboard by rememberSaveable { mutableStateOf(false) }
    var showApps by rememberSaveable { mutableStateOf(false) }
    var showKeys by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showPersonalize by rememberSaveable { mutableStateOf(false) }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { vm.keyboardRequests.collect { showKeyboard = true } }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        scope.launch {
            snackbar.showSnackbar(
                if (granted) "Microphone ready. Hold the talk button and speak." else "Voice search needs microphone access.",
            )
        }
    }
    val startVoice: () -> Unit = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            vm.startVoice()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val connected = connection == ConnectionState.Connected
    val controlsAlpha by animateFloatAsState(if (connected) 1f else 0.4f, tween(350), label = "controls")

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Header(
                deviceName = device?.name ?: "TV",
                connection = connection,
                currentApp = currentApp,
                tvOn = tvOn,
                privacyOptionsRequired = privacyOptionsRequired,
                onDevices = { showDevices = true },
                onKeyboard = { showKeyboard = true },
                onPower = { vm.press(KeyEvent.KEYCODE_POWER) },
                onApps = { showApps = true },
                onKeys = { showKeys = true },
                onSettings = { showSettings = true },
                onPersonalize = { showPersonalize = true },
                onRepair = vm::repair,
                onPrivacyOptions = onPrivacyOptions,
            )
            ConnectionBanner(connection, onRetry = vm::retry, onRepair = vm::repair)

            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
            ) {
                val landscape = maxWidth > maxHeight
                val control = if (maxHeight < 600.dp && !landscape) 56.dp else 64.dp
                val voiceActive = voiceState != VoiceState.IDLE
                val pad: @Composable (Modifier) -> Unit = { m ->
                    Box(m, contentAlignment = Alignment.Center) {
                        NavigationArea(mode, vm::press)
                        VoiceOverlay(voiceActive, voiceLevel, voiceState == VoiceState.STARTING)
                    }
                }
                val deck: @Composable (Int) -> Unit = { first ->
                    ControlDeck(
                        vm = vm,
                        mode = mode,
                        voiceState = voiceState,
                        voiceLevel = voiceLevel,
                        onVoiceStart = startVoice,
                        onKeys = { showKeys = true },
                        control = control,
                        firstIndex = first,
                    )
                }

                Box(Modifier.fillMaxSize().graphicsLayer { alpha = controlsAlpha }) {
                    if (landscape) {
                        Row(
                            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(28.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            pad(Modifier.weight(1f).fillMaxHeight())
                            Column(
                                Modifier.weight(1f).widthIn(max = 460.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                QuickApps(vm, onAll = { showApps = true }, contentPadding = PaddingValues(0.dp))
                                ModeSwitcher(mode, vm::setInputMode, Modifier.align(Alignment.CenterHorizontally))
                                deck(1)
                            }
                        }
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            QuickApps(
                                vm,
                                onAll = { showApps = true },
                                modifier = Modifier.staggeredEnter(0),
                                contentPadding = PaddingValues(horizontal = 20.dp),
                            )
                            Spacer(Modifier.height(14.dp))
                            ModeSwitcher(mode, vm::setInputMode, Modifier.align(Alignment.CenterHorizontally).staggeredEnter(1))
                            Spacer(Modifier.height(10.dp))
                            pad(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp).staggeredEnter(2))
                            Spacer(Modifier.height(20.dp))
                            Box(Modifier.padding(horizontal = 20.dp)) { deck(3) }
                            // Keeps every control clear of the ad strip below.
                            Spacer(Modifier.height(18.dp))
                        }
                    }
                }
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp))
            }
        }
    }

    if (showDevices) DevicePickerSheet(vm, onDismiss = { showDevices = false })
    if (showKeyboard) KeyboardSheet(onDismiss = { showKeyboard = false }, onText = vm::sendText, onKey = vm::press)
    if (showApps) AppsSheet(onDismiss = { showApps = false }, onLaunch = vm::launchApp, onKey = vm::press)
    if (showKeys) TvKeysSheet(onDismiss = { showKeys = false }, onKey = vm::press)
    if (showSettings) SettingsSheet(
        vm = vm,
        privacyOptionsRequired = privacyOptionsRequired,
        onPrivacyOptions = onPrivacyOptions,
        onPersonalize = { showSettings = false; showPersonalize = true },
        onDismiss = { showSettings = false },
    )
    if (showPersonalize) PersonalizeSheet(vm, onDismiss = { showPersonalize = false })
}

@Composable
private fun NavigationArea(mode: InputMode, onKey: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight, 380.dp)
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                (fadeIn(tween(260, delayMillis = 60)) + scaleIn(tween(320), initialScale = 0.9f)) togetherWith
                    (fadeOut(tween(140)) + scaleOut(tween(200), targetScale = 0.92f))
            },
            label = "navMode",
        ) { m ->
            when (m) {
                InputMode.DPAD -> DirectionalPad(onKey = onKey, modifier = Modifier.size(side))
                InputMode.TOUCHPAD -> Touchpad(onKey = onKey, modifier = Modifier.height(side).widthIn(max = 440.dp))
            }
        }
    }
}

@Composable
private fun QuickApps(
    vm: RemoteViewModel,
    onAll: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
) {
    val colors = MaterialTheme.colorScheme
    val accents = listOf(
        colors.primaryContainer to colors.onPrimaryContainer,
        colors.secondaryContainer to colors.onSecondaryContainer,
    )
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(appShortcuts, key = { _, app -> app.name }) { i, app ->
            val (bg, fg) = accents[i % accents.size]
            AppChip(app.name, bg, fg, chipShapes[i % chipShapes.size], onClick = { vm.launchApp(app.link) })
        }
        item(key = "all") {
            AppChip(
                "All",
                colors.surfaceContainerHighest,
                colors.onSurface,
                MaterialShapes.Square,
                onClick = onAll,
                leading = { Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
        }
    }
}

@Composable
private fun ControlDeck(
    vm: RemoteViewModel,
    mode: InputMode,
    voiceState: VoiceState,
    voiceLevel: Float,
    onVoiceStart: () -> Unit,
    onKeys: () -> Unit,
    control: Dp,
    firstIndex: Int,
) {
    val colors = MaterialTheme.colorScheme
    val volume by vm.volume.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth().staggeredEnter(firstIndex),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundRemoteButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", { vm.press(KeyEvent.KEYCODE_BACK) }, size = control)
            RoundRemoteButton(Icons.Rounded.Home, "Home", { vm.press(KeyEvent.KEYCODE_HOME) }, size = control)
            VoiceButton(
                state = voiceState,
                level = voiceLevel,
                onStart = onVoiceStart,
                onStop = vm::stopVoice,
                modifier = Modifier.weight(1f),
                height = control,
            )
        }
        Row(
            Modifier.fillMaxWidth().staggeredEnter(firstIndex + 1),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val muted = volume?.muted == true
            RoundRemoteButton(
                Icons.AutoMirrored.Rounded.VolumeOff,
                if (muted) "Unmute" else "Mute",
                { vm.press(KeyEvent.KEYCODE_VOLUME_MUTE) },
                size = control,
                containerColor = if (muted) colors.errorContainer else colors.surfaceContainerHigh,
                contentColor = if (muted) colors.onErrorContainer else colors.onSurface,
            )
            VolumeBar(
                volume = volume,
                onDown = { vm.press(KeyEvent.KEYCODE_VOLUME_DOWN) },
                onUp = { vm.press(KeyEvent.KEYCODE_VOLUME_UP) },
                modifier = Modifier.weight(1f),
                height = control,
            )
            RoundRemoteButton(Icons.Rounded.Dialpad, "Number pad and TV keys", onKeys, size = control)
        }
        MediaBar(vm, control, Modifier.staggeredEnter(firstIndex + 2))
    }
}

/** Expressive connected button group: the selected side morphs fully round. */
@Composable
private fun ModeSwitcher(mode: InputMode, onChange: (InputMode) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        listOf(
            Triple(InputMode.DPAD, "D-pad", Icons.Rounded.Gamepad),
            Triple(InputMode.TOUCHPAD, "Touchpad", Icons.Rounded.TouchApp),
        ).forEachIndexed { index, (value, label, icon) ->
            ToggleButton(
                checked = mode == value,
                onCheckedChange = {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onChange(value)
                },
                shapes = if (index == 0) ButtonGroupDefaults.connectedLeadingButtonShapes() else ButtonGroupDefaults.connectedTrailingButtonShapes(),
                modifier = Modifier.semantics { role = Role.RadioButton },
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
                Text(label)
            }
        }
    }
}

private val chipShapes = listOf(
    MaterialShapes.Cookie9Sided,
    MaterialShapes.Clover4Leaf,
    MaterialShapes.Sunny,
    MaterialShapes.Cookie6Sided,
    MaterialShapes.Gem,
    MaterialShapes.Pentagon,
)

@Composable
private fun MediaBar(vm: RemoteViewModel, control: Dp, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .height(control - 8.dp)
            .clip(RoundedCornerShape(50))
            .background(colors.surfaceContainer),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillSegment(Icons.Rounded.SkipPrevious, "Previous", { vm.press(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }, Modifier.weight(1f))
        PillSegment(Icons.Rounded.FastRewind, "Rewind", { vm.press(KeyEvent.KEYCODE_MEDIA_REWIND) }, Modifier.weight(1f), repeat = true)
        HeroRemoteButton(
            Icons.Rounded.PlayArrow,
            "Play or pause",
            { vm.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
            size = control - 12.dp,
        )
        PillSegment(Icons.Rounded.FastForward, "Fast forward", { vm.press(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD) }, Modifier.weight(1f), repeat = true)
        PillSegment(Icons.Rounded.SkipNext, "Next", { vm.press(KeyEvent.KEYCODE_MEDIA_NEXT) }, Modifier.weight(1f))
    }
}

@Composable
private fun Header(
    deviceName: String,
    connection: ConnectionState,
    currentApp: String?,
    tvOn: Boolean?,
    privacyOptionsRequired: Boolean,
    onDevices: () -> Unit,
    onKeyboard: () -> Unit,
    onPower: () -> Unit,
    onApps: () -> Unit,
    onKeys: () -> Unit,
    onSettings: () -> Unit,
    onPersonalize: () -> Unit,
    onRepair: () -> Unit,
    onPrivacyOptions: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClickLabel = "Switch TV", onClick = onDevices)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    deviceName,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = colors.onSurfaceVariant)
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(connection)
                Spacer(Modifier.width(8.dp))
                val status = when (connection) {
                    ConnectionState.Connected -> if (currentApp != null) "Connected · $currentApp" else "Connected"
                    ConnectionState.Connecting -> "Connecting…"
                    ConnectionState.NeedsPairing -> "Needs pairing"
                    is ConnectionState.Failed -> "Offline"
                    ConnectionState.Idle -> "Not connected"
                }
                AnimatedContent(
                    targetState = status,
                    transitionSpec = { (fadeIn() + slideInVertically { it / 2 }) togetherWith (fadeOut() + slideOutVertically { -it / 2 }) },
                    label = "status",
                ) { text ->
                    Text(text, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant, maxLines = 1)
                }
            }
        }
        FilledTonalIconButton(onClick = onKeyboard, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(42.dp)) {
            Icon(Icons.Rounded.Keyboard, contentDescription = "Keyboard")
        }
        Spacer(Modifier.width(6.dp))
        val on = tvOn == true
        val powerBg by animateColorAsState(if (on) colors.primary else colors.surfaceContainerHighest, label = "powerBg")
        val powerFg by animateColorAsState(if (on) colors.onPrimary else colors.onSurface, label = "powerFg")
        FilledTonalIconButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onPower()
            },
            modifier = Modifier.size(40.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = powerBg, contentColor = powerFg),
        ) {
            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = if (on) "Turn TV off" else "Turn TV on")
        }
        Spacer(Modifier.width(6.dp))
        Box {
            FilledTonalIconButton(onClick = { menuOpen = true }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(42.dp)) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "More")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, shape = MaterialTheme.shapes.medium) {
                MenuItem("All apps", Icons.Rounded.Apps) { menuOpen = false; onApps() }
                MenuItem("Number pad & TV keys", Icons.Rounded.Dialpad) { menuOpen = false; onKeys() }
                MenuItem("Switch TV", Icons.Rounded.SwapHoriz) { menuOpen = false; onDevices() }
                MenuItem("Pair again", Icons.Rounded.Link) { menuOpen = false; onRepair() }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                MenuItem("Personalize", Icons.Rounded.Palette) { menuOpen = false; onPersonalize() }
                MenuItem("Settings", Icons.Rounded.Settings) { menuOpen = false; onSettings() }
                if (privacyOptionsRequired) {
                    MenuItem("Privacy options", Icons.Rounded.PrivacyTip) { menuOpen = false; onPrivacyOptions() }
                }
            }
        }
    }
}

@Composable
private fun MenuItem(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text) }, leadingIcon = { Icon(icon, null) }, onClick = onClick)
}

@Composable
private fun StatusDot(connection: ConnectionState) {
    val target = when (connection) {
        ConnectionState.Connected -> StatusColors.Online
        ConnectionState.Connecting -> StatusColors.Busy
        ConnectionState.Idle -> MaterialTheme.colorScheme.outline
        else -> MaterialTheme.colorScheme.error
    }
    val color by animateColorAsState(target, label = "dot")
    val pulse = rememberInfiniteTransition(label = "dotPulse")
    val halo by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 2.6f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Restart),
        label = "halo",
    )
    // Connected: slow calm "breathing" halo. Connecting: the same halo, so motion signals activity.
    val showHalo = connection == ConnectionState.Connected || connection == ConnectionState.Connecting
    Box(Modifier.size(8.dp), contentAlignment = Alignment.Center) {
        if (showHalo) {
            Box(
                Modifier
                    .size(8.dp)
                    .graphicsLayer {
                        scaleX = halo
                        scaleY = halo
                        alpha = (2.6f - halo) / 1.6f * 0.45f
                    }
                    .clip(CircleShape)
                    .background(color),
            )
        }
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
    }
}

@Composable
private fun ConnectionBanner(connection: ConnectionState, onRetry: () -> Unit, onRepair: () -> Unit) {
    AnimatedVisibility(
        visible = connection != ConnectionState.Connected && connection != ConnectionState.Idle,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        ) {
            Row(
                Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp).height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (connection) {
                    ConnectionState.Connecting -> {
                        LoadingIndicator(Modifier.size(32.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Connecting to TV…", style = MaterialTheme.typography.bodyMedium)
                    }
                    ConnectionState.NeedsPairing -> {
                        Icon(Icons.Rounded.Link, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("This TV needs to be paired again", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        FilledTonalButton(onClick = onRepair) { Text("Pair") }
                    }
                    is ConnectionState.Failed -> {
                        Icon(Icons.Rounded.WifiOff, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "${connection.reason}. Is it on and on the same Wi-Fi?",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                        )
                        FilledTonalButton(onClick = onRetry) { Text("Retry") }
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun VoiceOverlay(visible: Boolean, level: Float, starting: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
    ) {
        ListeningPanel(
            level = level,
            starting = starting,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(40.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f)),
        )
    }
}

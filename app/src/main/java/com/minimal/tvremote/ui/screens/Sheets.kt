package com.minimal.tvremote.ui.screens

import android.os.Build
import android.view.KeyEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimal.tvremote.BuildConfig
import com.minimal.tvremote.data.ThemeMode
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.minimal.tvremote.RemoteViewModel
import com.minimal.tvremote.ui.components.staggeredEnter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicePickerSheet(vm: RemoteViewModel, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var showManual by rememberSaveable { mutableStateOf(false) }
    val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Text(
            "Choose a TV",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
            deviceListItems(vm, onPicked = close, onManual = { showManual = true })
        }
    }
    if (showManual) {
        ManualDeviceDialog(
            onDismiss = { showManual = false },
            onConfirm = { host, name -> showManual = false; vm.addManual(host, name); close() },
        )
    }
}

/** Type on the phone; the text is mirrored into the focused field on the TV. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeyboardSheet(onDismiss: () -> Unit, onText: (String) -> Unit, onKey: (Int) -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var text by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(250)
        focus.requestFocus()
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            Text("Type on TV", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "Select a search box on the TV, then type here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; onText(it) },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                shape = MaterialTheme.shapes.large,
                singleLine = true,
                placeholder = { Text("Search for movies, shows, apps…") },
                trailingIcon = {
                    if (text.isNotEmpty()) {
                        IconButton(onClick = { text = ""; onText("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onKey(KeyEvent.KEYCODE_ENTER) }),
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(onClick = { onKey(KeyEvent.KEYCODE_DEL); text = text.dropLast(1) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Rounded.Backspace, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Delete")
                }
                Button(onClick = { onKey(KeyEvent.KEYCODE_ENTER) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardReturn, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Enter")
                }
            }
        }
    }
}

data class AppShortcut(val name: String, val link: String)

// Deep links the TV resolves to installed apps. Names only; no third-party logos.
val appShortcuts = listOf(
    AppShortcut("YouTube", "https://www.youtube.com"),
    AppShortcut("Netflix", "https://www.netflix.com/title"),
    AppShortcut("Prime Video", "https://app.primevideo.com"),
    AppShortcut("Disney+", "https://www.disneyplus.com"),
    AppShortcut("YouTube Music", "https://music.youtube.com"),
    AppShortcut("Spotify", "spotify://"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsSheet(onDismiss: () -> Unit, onLaunch: (String) -> Unit, onKey: (Int) -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val tints = listOf(
        colors.primaryContainer to colors.onPrimaryContainer,
        colors.secondaryContainer to colors.onSecondaryContainer,
        colors.tertiaryContainer to colors.onTertiaryContainer,
    )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("Open an app", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            appShortcuts.chunked(3).forEachIndexed { row, items ->
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items.forEachIndexed { col, app ->
                        val (bg, fg) = tints[(row * 3 + col) % tints.size]
                        AppTile(
                            app.name,
                            bg,
                            fg,
                            onClick = {
                                onLaunch(app.link)
                                scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                            },
                            modifier = Modifier.weight(1f).staggeredEnter(row * 3 + col),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("TV controls", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvControl(Icons.Rounded.Input, "Input", { onKey(KeyEvent.KEYCODE_TV_INPUT) }, Modifier.weight(1f))
                TvControl(Icons.Rounded.LiveTv, "Guide", { onKey(KeyEvent.KEYCODE_GUIDE) }, Modifier.weight(1f))
                TvControl(Icons.Rounded.KeyboardArrowUp, "Ch +", { onKey(KeyEvent.KEYCODE_CHANNEL_UP) }, Modifier.weight(1f))
                TvControl(Icons.Rounded.KeyboardArrowDown, "Ch −", { onKey(KeyEvent.KEYCODE_CHANNEL_DOWN) }, Modifier.weight(1f))
                TvControl(Icons.Rounded.Settings, "Settings", { onKey(KeyEvent.KEYCODE_SETTINGS) }, Modifier.weight(1f))
            }
        }
    }
}

private val tileShapes = listOf(
    MaterialShapes.Cookie9Sided,
    MaterialShapes.Clover4Leaf,
    MaterialShapes.Sunny,
    MaterialShapes.Cookie6Sided,
    MaterialShapes.Gem,
    MaterialShapes.Pentagon,
)

@Composable
private fun AppTile(name: String, bg: Color, fg: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        modifier = modifier.height(96.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(44.dp).clip(tileShapes[name.length % tileShapes.size].toShape()).background(bg), contentAlignment = Alignment.Center) {
                Text(name.take(1), color = fg, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            Text(name, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun TvControl(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        modifier = modifier.height(72.dp),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

/** Number pad plus the TV keys that don't fit on the main screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TvKeysSheet(onDismiss: () -> Unit, onKey: (Int) -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current
    val press: (Int) -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
        onKey(it)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("Number pad", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", ""))
            rows.forEachIndexed { r, row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEachIndexed { c, label ->
                        if (label.isEmpty()) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            Card(
                                onClick = { press(KeyEvent.KEYCODE_0 + label.toInt()) },
                                modifier = Modifier.weight(1f).height(60.dp).staggeredEnter(r * 3 + c),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(label, style = MaterialTheme.typography.headlineSmall)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("TV keys", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvControl(Icons.Rounded.KeyboardArrowUp, "Ch +", { press(KeyEvent.KEYCODE_CHANNEL_UP) }, Modifier.weight(1f))
                TvControl(Icons.Rounded.KeyboardArrowDown, "Ch −", { press(KeyEvent.KEYCODE_CHANNEL_DOWN) }, Modifier.weight(1f))
                TvControl(Icons.Rounded.LiveTv, "Guide", { press(KeyEvent.KEYCODE_GUIDE) }, Modifier.weight(1f))
                TvControl(Icons.Rounded.Input, "Input", { press(KeyEvent.KEYCODE_TV_INPUT) }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvControl(Icons.Rounded.Info, "Info", { press(KeyEvent.KEYCODE_INFO) }, Modifier.weight(1f))
                TvControl(Icons.Rounded.ClosedCaption, "Captions", { press(KeyEvent.KEYCODE_CAPTIONS) }, Modifier.weight(1f))
                TvControl(Icons.Rounded.Search, "Search", { press(KeyEvent.KEYCODE_SEARCH) }, Modifier.weight(1f))
                TvControl(Icons.Rounded.Settings, "Settings", { press(KeyEvent.KEYCODE_SETTINGS) }, Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    vm: RemoteViewModel,
    privacyOptionsRequired: Boolean,
    onPrivacyOptions: () -> Unit,
    onPersonalize: () -> Unit,
    onDismiss: () -> Unit,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("Settings", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            SettingsGroup("Appearance") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onPersonalize)
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Personalize", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Theme, colours, pure black and key shape",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                }
            }
            SettingsGroup("Remote") {
                SettingSwitch(Icons.Rounded.Vibration, "Haptic feedback", "Vibrate on every button press", settings.haptics) { v ->
                    vm.updateSettings { it.copy(haptics = v) }
                }
                SettingSwitch(
                    Icons.AutoMirrored.Rounded.VolumeUp,
                    "Phone volume buttons",
                    "Change the TV's volume with your phone's buttons",
                    settings.volumeKeys,
                ) { v -> vm.updateSettings { it.copy(volumeKeys = v) } }
                SettingSwitch(
                    Icons.Rounded.LightMode,
                    "Keep screen on",
                    "Don't let the phone sleep while the remote is open",
                    settings.keepScreenOn,
                ) { v -> vm.updateSettings { it.copy(keepScreenOn = v) } }
            }
            if (privacyOptionsRequired) {
                SettingsGroup("Privacy") {
                    ListItem(
                        headlineContent = { Text("Ad privacy options") },
                        supportingContent = { Text("Review or change your ad consent") },
                        leadingContent = { Icon(Icons.Rounded.PrivacyTip, null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onPrivacyOptions),
                    )
                }
            }
            Text(
                "TV Remote ${BuildConfig.VERSION_NAME} · Not affiliated with Google. Voice audio goes only to your paired TV on your local network.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
            )
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun SettingSwitch(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { onChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

package com.minimal.tvremote.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import com.minimal.tvremote.ui.components.MorphingBlob
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimal.tvremote.RemoteViewModel
import com.minimal.tvremote.data.TvDevice
import com.minimal.tvremote.ui.components.staggeredEnter
import com.minimal.tvremote.ui.theme.StatusColors

/** First-run screen: find a TV on the network. */
@Composable
fun DeviceScreen(vm: RemoteViewModel, modifier: Modifier = Modifier) {
    var showManual by rememberSaveable { mutableStateOf(false) }
    val searching by vm.searching.collectAsStateWithLifecycle()
    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "hero") {
            Column(
                Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp).staggeredEnter(0),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RadarPulse(active = searching, modifier = Modifier.size(170.dp))
                Spacer(Modifier.height(20.dp))
                Text(
                    "Connect your TV",
                    style = MaterialTheme.typography.displaySmall,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Make sure your phone and your Google TV or Android TV are on the same Wi-Fi network.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        deviceListItems(vm, onPicked = {}, onManual = { showManual = true })
    }
    if (showManual) {
        ManualDeviceDialog(
            onDismiss = { showManual = false },
            onConfirm = { host, name -> showManual = false; vm.addManual(host, name) },
        )
    }
}

/** Saved + nearby TVs. Shared by the first-run screen and the "switch TV" sheet. */
fun LazyListScope.deviceListItems(
    vm: RemoteViewModel,
    onPicked: () -> Unit,
    onManual: () -> Unit,
) {
    item(key = "lists") {
        val saved by vm.savedDevices.collectAsStateWithLifecycle()
        val discovered by vm.discovered.collectAsStateWithLifecycle()
        val searching by vm.searching.collectAsStateWithLifecycle()
        val current by vm.current.collectAsStateWithLifecycle()
        DisposableEffect(Unit) {
            vm.startDiscovery()
            onDispose { vm.stopDiscovery() }
        }
        val nearby = discovered.filter { d -> saved.none { it.host == d.host } }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (saved.isNotEmpty()) {
                SectionLabel("Your TVs", Modifier.staggeredEnter(1))
                saved.forEachIndexed { i, device ->
                    DeviceRow(
                        device = device,
                        online = discovered.any { it.host == device.host },
                        selected = current?.host == device.host,
                        onClick = { vm.selectDevice(device); onPicked() },
                        onForget = { vm.forget(device) },
                        modifier = Modifier.staggeredEnter(2 + i),
                    )
                }
            }
            SectionLabel("Nearby", Modifier.staggeredEnter(2 + saved.size))
            if (nearby.isEmpty()) {
                if (searching) LoadingIndicator(Modifier.size(40.dp).padding(start = 4.dp))
                Text(
                    if (searching) "Looking for TVs…" else "No new TVs found. You can add one by IP address.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
            nearby.forEachIndexed { i, device ->
                DeviceRow(
                    device = device,
                    online = true,
                    selected = false,
                    onClick = { vm.selectDevice(device); onPicked() },
                    onForget = null,
                    modifier = Modifier.staggeredEnter(i),
                )
            }
            OutlinedButton(
                onClick = onManual,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(52.dp),
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Enter IP address")
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 4.dp, top = 12.dp),
    )
}

@Composable
private fun DeviceRow(
    device: TvDevice,
    online: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onForget: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) colors.secondaryContainer else colors.surfaceContainer,
        ),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip((if (device.isPaired) MaterialShapes.Cookie9Sided else MaterialShapes.Clover4Leaf).toShape())
                    .background(if (selected) colors.primary else colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Tv, contentDescription = null, tint = if (selected) colors.onPrimary else colors.onPrimaryContainer)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(device.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (online) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(StatusColors.Online))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        if (device.isPaired) "Paired · ${device.host}" else device.host,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            if (onForget != null) {
                IconButton(onClick = onForget) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Forget ${device.name}")
                }
            } else {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
            }
        }
    }
}

/** Expressive hero: a living, shape-shifting blob that swells while searching. */
@Composable
private fun RadarPulse(active: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier, contentAlignment = Alignment.Center) {
        MorphingBlob(colors.primaryContainer.copy(alpha = 0.55f), Modifier.fillMaxSize(), energy = if (active) 1f else 0.3f, periodMillis = 2200)
        MorphingBlob(colors.primary, Modifier.size(96.dp), energy = if (active) 0.6f else 0f, periodMillis = 1500) {
            Icon(Icons.Rounded.Tv, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(40.dp))
        }
    }
}

@Composable
fun ManualDeviceDialog(onDismiss: () -> Unit, onConfirm: (host: String, name: String) -> Unit) {
    var host by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    val valid = host.trim().matches(Regex("""^(\d{1,3}\.){3}\d{1,3}$|^[A-Za-z0-9.-]+$"""))
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Tv, contentDescription = null) },
        title = { Text("Add TV by IP") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "On the TV, open Settings › Network & Internet › your Wi-Fi to see its IP address.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it.trim() },
                    label = { Text("IP address") },
                    placeholder = { Text("192.168.1.20") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (optional)") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(host.trim(), name.trim()) }, enabled = valid) { Text("Connect") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

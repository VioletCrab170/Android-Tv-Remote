package com.minimal.tvremote.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimal.tvremote.RemoteViewModel
import com.minimal.tvremote.data.AppSettings
import com.minimal.tvremote.data.ColorStyle
import com.minimal.tvremote.data.KeyShape
import com.minimal.tvremote.data.ThemeMode
import com.minimal.tvremote.ui.components.MorphingHeroButton
import com.minimal.tvremote.ui.theme.LocalKeyShape
import com.minimal.tvremote.ui.theme.Palette
import com.minimal.tvremote.ui.theme.polygon
import kotlinx.coroutines.delay

/** Theme, colours and shapes, applied live across the whole app. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalizeSheet(vm: RemoteViewModel, onDismiss: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current
    val update: ((AppSettings) -> AppSettings) -> Unit = { change ->
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        vm.updateSettings(change)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
        ) {
            Text("Personalize", style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                "Changes apply instantly across the remote.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            LivePreview()
            Spacer(Modifier.height(24.dp))

            SectionTitle("Theme")
            ConnectedChoice(
                options = listOf(
                    Choice(ThemeMode.SYSTEM, "Auto", Icons.Rounded.BrightnessAuto),
                    Choice(ThemeMode.LIGHT, "Light", Icons.Rounded.LightMode),
                    Choice(ThemeMode.DARK, "Dark", Icons.Rounded.DarkMode),
                ),
                selected = settings.theme,
                onSelect = { mode -> update { it.copy(theme = mode) } },
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { update { it.copy(pureBlack = !it.pureBlack) } }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Pure black", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "True black in dark theme, easier on OLED batteries",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = settings.pureBlack, onCheckedChange = { v -> update { it.copy(pureBlack = v) } })
            }

            Spacer(Modifier.height(20.dp))
            SectionTitle("Colour")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val ctx = LocalContext.current
                    val wall = remember { dynamicLightColorScheme(ctx) }
                    Swatch(
                        name = "Wallpaper",
                        colors = Triple(wall.primary, wall.secondaryContainer, wall.tertiary),
                        selected = settings.dynamicColor,
                        badge = Icons.Rounded.Wallpaper,
                        onClick = { update { it.copy(dynamicColor = true) } },
                    )
                }
                Palette.presets.forEach { preset ->
                    val colors = remember(preset.id) { swatchColors(Palette.hueOf(preset.seed!!), preset.id == "graphite") }
                    Swatch(
                        name = preset.name,
                        colors = colors,
                        selected = !settings.dynamicColor && settings.palette == preset.id,
                        onClick = { update { it.copy(dynamicColor = false, palette = preset.id) } },
                    )
                }
                val customColors = remember(settings.customHue) { swatchColors(settings.customHue, false) }
                Swatch(
                    name = "Custom",
                    colors = customColors,
                    selected = !settings.dynamicColor && settings.palette == "custom",
                    badge = Icons.Rounded.Tune,
                    onClick = { update { it.copy(dynamicColor = false, palette = "custom") } },
                )
            }

            AnimatedVisibility(
                visible = !settings.dynamicColor && settings.palette == "custom",
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                HuePicker(settings.customHue, onHue = { h -> vm.updateSettings { it.copy(customHue = h) } })
            }

            Spacer(Modifier.height(20.dp))
            SectionTitle("Colour style")
            ConnectedChoice(
                options = listOf(
                    Choice(ColorStyle.TONAL, "Tonal", null),
                    Choice(ColorStyle.VIBRANT, "Vibrant", null),
                    Choice(ColorStyle.MUTED, "Muted", null),
                ),
                selected = settings.colorStyle,
                enabled = !settings.dynamicColor,
                onSelect = { style -> update { it.copy(colorStyle = style) } },
            )
            if (settings.dynamicColor) {
                Text(
                    "Wallpaper colours use Android's own style.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                )
            }

            Spacer(Modifier.height(20.dp))
            SectionTitle("Key shape")
            Text(
                "The shape of the OK and play buttons",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                KeyShape.entries.forEach { shape ->
                    ShapeTile(shape, selected = settings.keyShape == shape) { update { it.copy(keyShape = shape) } }
                }
            }

            Spacer(Modifier.height(24.dp))
            OutlinedButton(
                onClick = {
                    update {
                        it.copy(
                            theme = ThemeMode.SYSTEM,
                            dynamicColor = false,
                            palette = "blue",
                            colorStyle = ColorStyle.TONAL,
                            pureBlack = false,
                            keyShape = KeyShape.COOKIE12,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Reset to default") }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMediumEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
    )
}

private data class Choice<T>(val value: T, val label: String, val icon: ImageVector?)

/** An expressive connected button group for a single choice. */
@Composable
private fun <T> ConnectedChoice(
    options: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { index, option ->
            ToggleButton(
                checked = selected == option.value,
                onCheckedChange = { onSelect(option.value) },
                enabled = enabled,
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
            ) {
                option.icon?.let {
                    Icon(it, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
                }
                Text(option.label, maxLines = 1)
            }
        }
    }
}

private fun swatchColors(hue: Float, graphite: Boolean): Triple<Color, Color, Color> {
    val primaryChroma = if (graphite) 6.0 else 52.0
    return Triple(
        Palette.tone(hue, primaryChroma, 45.0),
        Palette.tone(hue, if (graphite) 4.0 else 20.0, 85.0),
        Palette.tone((hue + 60f) % 360f, if (graphite) 8.0 else 32.0, 65.0),
    )
}

/**
 * Wallpaper-picker style swatch: primary on top, secondary and tertiary
 * below. The selected one morphs from a circle into a cookie with a check.
 */
@Composable
private fun Swatch(
    name: String,
    colors: Triple<Color, Color, Color>,
    selected: Boolean,
    onClick: () -> Unit,
    badge: ImageVector? = null,
) {
    val progress by animateFloatAsState(if (selected) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "swatch")
    val morph = com.minimal.tvremote.ui.components.rememberMorph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(64.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
                contentDescription = "$name colours"
            }
            .padding(vertical = 4.dp),
    ) {
        Box(
            Modifier
                .size(56.dp)
                .graphicsLayer { rotationZ = progress * 30f }
                .clip(com.minimal.tvremote.ui.components.MorphShape(morph, progress.coerceIn(0f, 1f))),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(colors.first, size = Size(size.width, size.height / 2f))
                drawRect(colors.second, topLeft = Offset(0f, size.height / 2f), size = Size(size.width / 2f, size.height / 2f))
                drawRect(colors.third, topLeft = Offset(size.width / 2f, size.height / 2f), size = Size(size.width / 2f, size.height / 2f))
            }
            if (selected || badge != null) {
                Box(
                    Modifier
                        .graphicsLayer { rotationZ = -progress * 30f }
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (selected) Icons.Rounded.Check else badge!!,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            name,
            style = if (selected) MaterialTheme.typography.labelMediumEmphasized else MaterialTheme.typography.labelMedium,
            maxLines = 1,
        )
    }
}

@Composable
private fun HuePicker(hue: Float, onHue: (Float) -> Unit) {
    var value by remember { mutableFloatStateOf(hue) }
    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        // A strip of the hues you can pick from, with the current one marked.
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(RoundedCornerShape(50)),
        ) {
            val steps = 72
            val w = size.width / steps
            for (i in 0 until steps) {
                drawRect(
                    Palette.tone(i * 360f / steps, 60.0, 60.0),
                    topLeft = Offset(i * w, 0f),
                    size = Size(w + 1f, size.height),
                )
            }
        }
        Slider(
            value = value,
            onValueChange = { value = it },
            onValueChangeFinished = { onHue(value) },
            valueRange = 0f..359f,
        )
        LaunchedEffect(value) {
            // Live preview while dragging, without writing on every pixel.
            delay(120)
            onHue(value)
        }
    }
}

@Composable
private fun ShapeTile(shape: KeyShape, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (selected) colors.primary else colors.primaryContainer, label = "tileBg")
    val scale by animateFloatAsState(if (selected) 1f else 0.82f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "tileScale")
    Box(
        Modifier
            .size(64.dp)
            .clip(MaterialTheme.shapes.large)
            .background(if (selected) colors.secondaryContainer else colors.surfaceContainerHigh)
            .border(if (selected) 2.dp else 0.dp, if (selected) colors.primary else Color.Transparent, MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
                contentDescription = shape.name.lowercase().replaceFirstChar { it.uppercase() } + " key shape"
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(shape.polygon.toShape())
                .background(bg),
        )
    }
}

/** A mini remote that shows the current colours and key shape, and plays the press morph. */
@Composable
private fun LivePreview() {
    val colors = MaterialTheme.colorScheme
    var pressed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1400)
            pressed = true
            delay(450)
            pressed = false
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.5f), MaterialTheme.shapes.extraLarge)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(132.dp).clip(CircleShape).background(colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                MorphingHeroButton(
                    pressed = pressed,
                    color = colors.primaryContainer,
                    pressedColor = colors.primary,
                    modifier = Modifier.size(58.dp),
                    from = LocalKeyShape.current.polygon,
                ) {
                    Text(
                        "OK",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = if (pressed) colors.onPrimary else colors.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Living Room TV", style = MaterialTheme.typography.titleMediumEmphasized)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniKey(Icons.AutoMirrored.Rounded.ArrowBack, colors.surfaceContainerHigh, colors.onSurface)
                    MiniKey(Icons.Rounded.Home, colors.surfaceContainerHigh, colors.onSurface)
                    MiniKey(Icons.Rounded.Palette, colors.tertiaryContainer, colors.onTertiaryContainer)
                }
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(colors.primary).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hold to talk", style = MaterialTheme.typography.labelLarge, color = colors.onPrimary)
                }
            }
        }
    }
}

@Composable
private fun MiniKey(icon: ImageVector, bg: Color, fg: Color) {
    Box(Modifier.size(36.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
    }
}

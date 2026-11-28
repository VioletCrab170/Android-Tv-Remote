package com.minimal.tvremote.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.minimal.tvremote.ui.theme.polygon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Fires on touch-down (remotes feel laggy if they wait for release), shows a
 * ripple, gives haptic feedback and optionally repeats while held.
 */
@Composable
fun Modifier.remotePress(
    interactionSource: MutableInteractionSource,
    label: String,
    repeat: Boolean = false,
    showRipple: Boolean = true,
    onPress: () -> Unit,
): Modifier {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val currentOnPress by rememberUpdatedState(onPress)
    return this
        .semantics {
            role = Role.Button
            onClick(label) { currentOnPress(); true }
        }
        .then(if (showRipple) Modifier.indication(interactionSource, ripple()) else Modifier)
        .pointerInput(repeat) {
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                val press = PressInteraction.Press(down.position)
                scope.launch { interactionSource.emit(press) }
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                currentOnPress()
                val repeater: Job? = if (repeat) scope.launch {
                    delay(420)
                    while (isActive) {
                        currentOnPress()
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        delay(110)
                    }
                } else null
                val up = waitForUpOrCancellation()
                repeater?.cancel()
                scope.launch {
                    interactionSource.emit(if (up != null) PressInteraction.Release(press) else PressInteraction.Cancel(press))
                }
            }
        }
}

/** Fades and lifts content in on first composition, staggered by [index]. */
@Composable
fun Modifier.staggeredEnter(index: Int): Modifier {
    val progress = remember { Animatable(0f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) {
        delay(index * 60L)
        progress.animateTo(1f, spec)
    }
    return graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * 32.dp.toPx()
        val s = 0.94f + 0.06f * p
        scaleX = s
        scaleY = s
    }
}

@Composable
fun RoundRemoteButton(
    icon: ImageVector,
    label: String,
    onPress: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    repeat: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "scale",
    )
    val shape = pressMorphShape(pressed)
    val pressedColor = MaterialTheme.colorScheme.primaryContainer
    val background by animateColorAsState(if (pressed) pressedColor else containerColor, label = "bg")
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(background)
            .remotePress(interaction, label, repeat, onPress = onPress),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = contentColor)
    }
}

/** The pill-shaped volume rocker: hold either half to keep changing volume. */
@Composable
fun VolumeRocker(
    onDown: () -> Unit,
    onUp: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 64.dp,
) {
    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillSegment(Icons.AutoMirrored.Rounded.VolumeDown, "Volume down", onDown, Modifier.weight(1f), repeat = true)
        Box(
            Modifier
                .width(1.dp)
                .height(height / 2.6f)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
        PillSegment(Icons.AutoMirrored.Rounded.VolumeUp, "Volume up", onUp, Modifier.weight(1f), repeat = true)
    }
}

/** One tappable segment of a pill-shaped button group. */
@Composable
fun PillSegment(
    icon: ImageVector,
    label: String,
    onPress: () -> Unit,
    modifier: Modifier = Modifier,
    repeat: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val iconScale by animateFloatAsState(
        if (pressed) 1.25f else 1f,
        spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium),
        label = "iconScale",
    )
    val tint by animateColorAsState(
        if (pressed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        label = "tint",
    )
    Box(
        modifier = modifier
            .fillMaxHeight()
            .remotePress(interaction, label, repeat = repeat, onPress = onPress),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.graphicsLayer { scaleX = iconScale; scaleY = iconScale },
        )
    }
}

/** Play/pause style hero key: a scalloped cookie that morphs round and twists on press. */
@Composable
fun HeroRemoteButton(
    icon: ImageVector,
    label: String,
    onPress: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    MorphingHeroButton(
        pressed = pressed,
        color = containerColor,
        pressedColor = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier.size(size).remotePress(interaction, label, showRipple = false, onPress = onPress),
        from = com.minimal.tvremote.ui.theme.LocalKeyShape.current.polygon,
    ) {
        Icon(icon, contentDescription = label, tint = if (pressed) MaterialTheme.colorScheme.onPrimaryContainer else contentColor)
    }
}

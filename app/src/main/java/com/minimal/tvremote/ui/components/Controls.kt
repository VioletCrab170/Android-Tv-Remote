package com.minimal.tvremote.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import com.minimal.tvremote.VoiceState
import com.minimal.tvremote.net.VolumeInfo
import kotlinx.coroutines.delay
import kotlin.math.sin

/**
 * Hold to talk, or tap to start and tap again to stop. The pill squishes on
 * press and its mic badge becomes a living, morphing blob while listening.
 */
@Composable
fun VoiceButton(
    state: VoiceState,
    level: Float,
    onStart: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 64.dp,
) {
    val haptics = LocalHapticFeedback.current
    val currentState by rememberUpdatedState(state)
    val start by rememberUpdatedState(onStart)
    val stop by rememberUpdatedState(onStop)
    val colors = MaterialTheme.colorScheme
    var held by remember { mutableStateOf(false) }
    val active = state != VoiceState.IDLE
    val shape = pressMorphShape(held || active, pressedPercent = 32)
    Box(
        modifier
            .height(height)
            .clip(shape)
            .background(colors.primary)
            .semantics {
                role = Role.Button
                contentDescription = "Voice search"
                onClick("Voice search") {
                    if (currentState == VoiceState.IDLE) start() else stop()
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    held = true
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (currentState != VoiceState.IDLE) {
                        stop()
                        waitForUpOrCancellation()
                        held = false
                        return@awaitEachGesture
                    }
                    val pressedAt = SystemClock.uptimeMillis()
                    start()
                    waitForUpOrCancellation()
                    held = false
                    // Long press = hold-to-talk; a short tap keeps listening until tapped again.
                    if (SystemClock.uptimeMillis() - pressedAt > HOLD_THRESHOLD_MS) {
                        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        stop()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            val badge = height * 0.62f
            if (active) {
                MorphingBlob(
                    color = colors.onPrimary.copy(alpha = 0.22f),
                    energy = level,
                    periodMillis = 900,
                    modifier = Modifier.size(badge),
                ) { Icon(Icons.Rounded.Mic, contentDescription = null, tint = colors.onPrimary) }
            } else {
                Box(
                    Modifier.size(badge).clip(MaterialShapes.Cookie9Sided.toShape()).background(colors.onPrimary.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Mic, contentDescription = null, tint = colors.onPrimary) }
            }
            Spacer(Modifier.width(10.dp))
            AnimatedContent(
                targetState = state,
                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.85f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.85f)) },
                label = "voiceLabel",
            ) { s ->
                when (s) {
                    VoiceState.LISTENING -> Waveform(level, colors.onPrimary, Modifier.width(64.dp).height(26.dp))
                    VoiceState.STARTING -> Text("Starting…", color = colors.onPrimary, style = MaterialTheme.typography.labelLarge)
                    VoiceState.IDLE -> Text("Hold to talk", color = colors.onPrimary, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                }
            }
        }
    }
}

private const val HOLD_THRESHOLD_MS = 350L

/** Five bars whose height follows the mic level with a gentle travelling wave. */
@Composable
fun Waveform(level: Float, color: Color, modifier: Modifier = Modifier, bars: Int = 5) {
    val smooth by animateFloatAsState(level, MaterialTheme.motionScheme.fastEffectsSpec(), label = "level")
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        0f,
        (2 * Math.PI).toFloat(),
        infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    Canvas(modifier) {
        val gap = size.width / (bars * 2 - 1)
        repeat(bars) { i ->
            val wave = (sin(phase + i * 0.9f) + 1f) / 2f
            val h = size.height * (0.18f + 0.82f * (0.25f * wave + 0.75f * smooth * (0.6f + 0.4f * wave)))
            drawRoundRect(
                color = color,
                topLeft = Offset(i * gap * 2, (size.height - h) / 2f),
                size = Size(gap, h),
                cornerRadius = CornerRadius(gap / 2f),
            )
        }
    }
}

/**
 * Volume pill: − and + segments around a wavy level indicator. The wave only
 * ripples for a moment after the level changes, so it reads as feedback.
 */
@Composable
fun VolumeBar(
    volume: VolumeInfo?,
    onDown: () -> Unit,
    onUp: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 64.dp,
) {
    val colors = MaterialTheme.colorScheme
    val fraction by animateFloatAsState(
        if (volume != null && volume.max > 0) volume.level.toFloat() / volume.max else 0f,
        MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "volumeFill",
    )
    var rippling by remember { mutableStateOf(false) }
    LaunchedEffect(volume?.level) {
        rippling = true
        delay(1400)
        rippling = false
    }
    val amplitude by animateFloatAsState(if (rippling) 1f else 0f, MaterialTheme.motionScheme.slowEffectsSpec(), label = "amp")
    Row(
        modifier
            .height(height)
            .clip(RoundedCornerShape50)
            .background(colors.surfaceContainerHigh),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillSegment(Icons.Rounded.Remove, "Volume down", onDown, Modifier.width(height), repeat = true)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Vol ", style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant)
                AnimatedContent(
                    targetState = volume?.let { if (it.muted) "Muted" else it.level.toString() } ?: "–",
                    transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.7f)) togetherWith fadeOut() },
                    label = "volumeText",
                ) { text -> Text(text, style = MaterialTheme.typography.titleMediumEmphasized, color = colors.onSurface) }
            }
            Spacer(Modifier.height(6.dp))
            LinearWavyProgressIndicator(
                progress = { fraction },
                amplitude = { amplitude },
                modifier = Modifier.padding(horizontal = 4.dp).fillMaxWidth(),
                color = if (volume?.muted == true) colors.outline else colors.primary,
                trackColor = colors.outlineVariant.copy(alpha = 0.6f),
            )
        }
        PillSegment(Icons.Rounded.Add, "Volume up", onUp, Modifier.width(height), repeat = true)
    }
}

private val RoundedCornerShape50 = RoundedCornerShape(50)

/** Quick-app chip: an expressive-shaped badge and a pill that squishes on press. */
@Composable
fun AppChip(
    name: String,
    accent: Color,
    onAccent: Color,
    polygon: RoundedPolygon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
            onClick()
        },
        shape = pressMorphShape(pressed, pressedPercent = 28),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        interactionSource = interaction,
        modifier = modifier.height(48.dp),
    ) {
        Row(Modifier.padding(start = 6.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            val spin by animateFloatAsState(if (pressed) 45f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "badgeSpin")
            Box(
                Modifier
                    .size(36.dp)
                    .graphicsLayer { rotationZ = spin }
                    .clip(polygon.toShape())
                    .background(accent),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.graphicsLayer { rotationZ = -spin }) {
                    if (leading != null) leading() else Text(name.take(1), color = onAccent, style = MaterialTheme.typography.titleSmallEmphasized)
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Shown over the pad while the TV listens: a living blob that swells with your voice. */
@Composable
fun ListeningPanel(level: Float, starting: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
            MorphingBlob(colors.primaryContainer, Modifier.size(200.dp), energy = level, periodMillis = 1400)
            MorphingBlob(colors.primary, Modifier.size(104.dp), energy = level, periodMillis = 900) {
                if (starting) {
                    LoadingIndicator(Modifier.size(48.dp), color = colors.onPrimary)
                } else {
                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(40.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        AnimatedContent(targetState = starting, label = "listenTitle") { s ->
            Text(if (s) "Getting the TV ready…" else "Listening…", style = MaterialTheme.typography.headlineSmallEmphasized)
        }
        Spacer(Modifier.height(4.dp))
        Text("Release or tap the button to send", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}

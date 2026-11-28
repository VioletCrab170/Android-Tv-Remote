package com.minimal.tvremote.ui.components

import android.view.KeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import com.minimal.tvremote.ui.theme.LocalKeyShape
import com.minimal.tvremote.ui.theme.polygon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

private const val UP = KeyEvent.KEYCODE_DPAD_UP
private const val DOWN = KeyEvent.KEYCODE_DPAD_DOWN
private const val LEFT = KeyEvent.KEYCODE_DPAD_LEFT
private const val RIGHT = KeyEvent.KEYCODE_DPAD_RIGHT
private const val CENTER = KeyEvent.KEYCODE_DPAD_CENTER

private fun Int.rotation() = when (this) { RIGHT -> 90f; DOWN -> 180f; LEFT -> 270f; else -> 0f }
private fun Int.arcStart() = when (this) { RIGHT -> -45f; DOWN -> 45f; LEFT -> 135f; else -> 225f }

private fun accessibilityActions(onKey: (Int) -> Unit) = listOf(
    "Up" to UP, "Down" to DOWN, "Left" to LEFT, "Right" to RIGHT, "Select" to CENTER,
).map { (name, key) -> CustomAccessibilityAction(name) { onKey(key); true } }

/**
 * Circular D-pad. One gesture handler covers the whole circle so the pressed
 * wedge lights up, its chevron nudges outwards and holding repeats the key.
 */
@Composable
fun DirectionalPad(onKey: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val currentOnKey by rememberUpdatedState(onKey)
    var pressed by remember { mutableStateOf<Int?>(null) }
    var lastWedge by remember { mutableIntStateOf(UP) }

    val wedgeAlpha by animateFloatAsState(
        targetValue = if (pressed != null && pressed != CENTER) 1f else 0f,
        animationSpec = tween(if (pressed != null) 60 else 380),
        label = "wedge",
    )
    val centerScale by animateFloatAsState(
        targetValue = if (pressed == CENTER) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium),
        label = "center",
    )
    val padScale by animateFloatAsState(
        targetValue = if (pressed != null && pressed != CENTER) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "pad",
    )
    val colors = MaterialTheme.colorScheme
    val centerPressed by animateFloatAsState(if (pressed == CENTER) 1f else 0f, tween(160), label = "centerPressed")
    val highlight = colors.primary

    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val side = maxWidth
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = padScale
                    scaleY = padScale
                    shape = CircleShape
                    clip = true
                }
                .background(colors.surfaceContainerHigh)
                .border(1.dp, colors.outlineVariant.copy(alpha = 0.35f), CircleShape)
                .drawBehind {
                    if (wedgeAlpha > 0f) {
                        // Glow that is brightest at the rim of the pressed direction.
                        drawArc(
                            color = highlight.copy(alpha = 0.16f * wedgeAlpha),
                            startAngle = lastWedge.arcStart(),
                            sweepAngle = 90f,
                            useCenter = true,
                        )
                    }
                    // Faint inner guide ring.
                    drawCircle(
                        color = colors.outlineVariant.copy(alpha = 0.5f),
                        radius = size.minDimension * 0.31f,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
                .semantics {
                    contentDescription = "Directional pad"
                    customActions = accessibilityActions { currentOnKey(it) }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val key = hitTest(down.position, size) ?: return@awaitEachGesture
                        down.consume()
                        pressed = key
                        if (key != CENTER) lastWedge = key
                        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        currentOnKey(key)
                        val repeater = scope.launch {
                            delay(450)
                            while (isActive) {
                                currentOnKey(key)
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                delay(110)
                            }
                        }
                        waitForUpOrCancellation()
                        repeater.cancel()
                        pressed = null
                    }
                },
        ) {
            listOf(UP, RIGHT, DOWN, LEFT).forEach { key ->
                val active = pressed == key
                val nudge by animateDpAsState(
                    if (active) 5.dp else 0.dp,
                    spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
                    label = "nudge",
                )
                val tint by animateColorAsState(
                    if (active) colors.primary else colors.onSurfaceVariant,
                    label = "chevron",
                )
                val align = when (key) {
                    UP -> Alignment.TopCenter
                    DOWN -> Alignment.BottomCenter
                    LEFT -> Alignment.CenterStart
                    else -> Alignment.CenterEnd
                }
                val (dx, dy) = when (key) {
                    UP -> 0.dp to -nudge
                    DOWN -> 0.dp to nudge
                    LEFT -> -nudge to 0.dp
                    else -> nudge to 0.dp
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier
                        .align(align)
                        .padding(side * 0.09f)
                        .offset(dx, dy)
                        .size(side * 0.11f)
                        .rotate(key.rotation()),
                )
            }
            // Expressive hero: the scalloped OK button morphs into a circle and twists when pressed.
            MorphingHeroButton(
                pressed = pressed == CENTER,
                color = colors.primaryContainer,
                pressedColor = colors.primary,
                modifier = Modifier.align(Alignment.Center).fillMaxSize(0.42f),
                from = LocalKeyShape.current.polygon,
            ) {
                Text(
                    "OK",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = lerp(colors.onPrimaryContainer, colors.onPrimary, centerPressed),
                )
            }
        }
    }
}

private fun hitTest(position: Offset, size: IntSize): Int? {
    val radius = size.width / 2f
    val dx = position.x - radius
    val dy = position.y - size.height / 2f
    val distance = hypot(dx, dy)
    return when {
        distance > radius -> null
        distance <= radius * 0.4f -> CENTER
        abs(dx) > abs(dy) -> if (dx > 0) RIGHT else LEFT
        else -> if (dy > 0) DOWN else UP
    }
}

/**
 * Swipe to move focus, tap to select. Each step past the threshold flashes the
 * matching edge arrow and gives a light tick, like a trackpad with detents.
 */
@Composable
fun Touchpad(onKey: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val currentOnKey by rememberUpdatedState(onKey)
    val colors = MaterialTheme.colorScheme
    var touch by remember { mutableStateOf<Offset?>(null) }
    var lastTouch by remember { mutableStateOf(Offset.Zero) }
    val glow by animateFloatAsState(if (touch != null) 1f else 0f, tween(if (touch != null) 90 else 420), label = "glow")
    val tapPulse = remember { Animatable(0f) }
    val flashes = remember { listOf(UP, RIGHT, DOWN, LEFT).associateWith { Animatable(0f) } }

    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(40.dp))
            .background(colors.surfaceContainerHigh)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(40.dp))
            .semantics {
                contentDescription = "Touchpad"
                customActions = accessibilityActions { currentOnKey(it) }
            }
            .pointerInput(Unit) {
                val step = 42.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    touch = down.position
                    lastTouch = down.position
                    var accumulated = Offset.Zero
                    var moved = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        accumulated += change.positionChange()
                        touch = change.position
                        lastTouch = change.position
                        change.consume()
                        if (accumulated.getDistance() >= step) {
                            moved = true
                            val key = if (abs(accumulated.x) > abs(accumulated.y)) {
                                if (accumulated.x > 0) RIGHT else LEFT
                            } else {
                                if (accumulated.y > 0) DOWN else UP
                            }
                            accumulated = Offset.Zero
                            currentOnKey(key)
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            scope.launch {
                                flashes.getValue(key).snapTo(1f)
                                flashes.getValue(key).animateTo(0f, tween(450))
                            }
                        }
                    }
                    if (!moved) {
                        currentOnKey(CENTER)
                        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        scope.launch {
                            tapPulse.snapTo(0f)
                            tapPulse.animateTo(1f, tween(420))
                        }
                    }
                    touch = null
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (glow > 0f) {
                drawCircle(colors.primary.copy(alpha = 0.18f * glow), radius = 56.dp.toPx(), center = lastTouch)
                drawCircle(colors.primary.copy(alpha = 0.35f * glow), radius = 18.dp.toPx(), center = lastTouch)
            }
            val pulse = tapPulse.value
            if (pulse in 0.001f..0.999f) {
                drawCircle(
                    colors.primary.copy(alpha = 0.3f * (1f - pulse)),
                    radius = 24.dp.toPx() + 70.dp.toPx() * pulse,
                    center = lastTouch,
                )
            }
        }
        flashes.forEach { (key, anim) ->
            val align = when (key) {
                UP -> Alignment.TopCenter
                DOWN -> Alignment.BottomCenter
                LEFT -> Alignment.CenterStart
                else -> Alignment.CenterEnd
            }
            Icon(
                Icons.Rounded.KeyboardArrowUp,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier
                    .align(align)
                    .padding(14.dp)
                    .size(32.dp)
                    .rotate(key.rotation())
                    .graphicsLayer { alpha = 0.18f + 0.82f * anim.value },
            )
        }
        val hintAlpha by animateFloatAsState(if (touch == null) 1f else 0f, label = "hint")
        Box(Modifier.align(Alignment.Center).graphicsLayer { alpha = hintAlpha }) {
            Icon(
                Icons.Rounded.TouchApp,
                contentDescription = null,
                tint = colors.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.align(Alignment.Center).offset(y = (-18).dp).size(32.dp),
            )
            Text(
                "Swipe to move · Tap to select",
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.align(Alignment.Center).offset(y = 20.dp),
            )
        }
    }
}

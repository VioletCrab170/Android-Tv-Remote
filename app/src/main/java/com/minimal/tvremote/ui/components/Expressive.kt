package com.minimal.tvremote.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon

/** A shape that sits [progress] of the way through a [Morph] between two Material shapes. */
class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = morph.toPath(progress, Path())
        path.transform(Matrix().apply { scale(size.width, size.height) })
        // Centre the (normalised) polygon in the available box.
        val bounds = path.getBounds()
        path.translate(Offset(size.width / 2f - bounds.center.x, size.height / 2f - bounds.center.y))
        return Outline.Generic(path)
    }
}

@Composable
fun rememberMorph(from: RoundedPolygon, to: RoundedPolygon): Morph = remember(from, to) { Morph(from, to) }

/**
 * The Expressive "shape change on press": a circle that squishes into a
 * squircle while held, springing back on release with the theme's motion.
 */
@Composable
fun pressMorphShape(pressed: Boolean, rest: Int = 50, pressedPercent: Int = 30): Shape {
    val corner by animateIntAsState(
        targetValue = if (pressed) pressedPercent else rest,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "pressCorner",
    )
    return RoundedCornerShape(corner)
}

/**
 * A hero button (D-pad OK, play) whose scalloped cookie morphs into a circle
 * and rotates while pressed.
 */
@Composable
fun MorphingHeroButton(
    pressed: Boolean,
    color: Color,
    pressedColor: Color,
    modifier: Modifier = Modifier,
    from: RoundedPolygon = MaterialShapes.Cookie9Sided,
    to: RoundedPolygon = MaterialShapes.Circle,
    content: @Composable BoxScope.() -> Unit,
) {
    val progress by animateFloatAsState(
        if (pressed) 1f else 0f,
        MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "heroMorph",
    )
    val morph = rememberMorph(from, to)
    val bg = androidx.compose.ui.graphics.lerp(color, pressedColor, progress.coerceIn(0f, 1f))
    Box(
        modifier
            .graphicsLayer {
                rotationZ = progress * 40f
                val s = 1f - 0.08f * progress
                scaleX = s
                scaleY = s
            }
            .clip(MorphShape(morph, progress.coerceIn(0f, 1f)))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.graphicsLayer { rotationZ = -progress * 40f }, contentAlignment = Alignment.Center, content = content)
    }
}

/**
 * A living blob that keeps morphing between soft Material shapes and slowly
 * turning. [energy] (0..1) makes it swell, e.g. with the microphone level.
 */
@Composable
fun MorphingBlob(
    color: Color,
    modifier: Modifier = Modifier,
    energy: Float = 0f,
    periodMillis: Int = 2600,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val shapes = remember {
        listOf(MaterialShapes.Cookie9Sided, MaterialShapes.SoftBurst, MaterialShapes.Clover8Leaf, MaterialShapes.Cookie12Sided)
    }
    val morphs = remember { shapes.indices.map { Morph(shapes[it], shapes[(it + 1) % shapes.size]) } }
    val transition = rememberInfiniteTransition(label = "blob")
    val phase by transition.animateFloat(
        0f,
        shapes.size.toFloat(),
        infiniteRepeatable(tween(periodMillis * shapes.size, easing = LinearEasing), RepeatMode.Restart),
        label = "blobPhase",
    )
    val spin by transition.animateFloat(
        0f,
        360f,
        infiniteRepeatable(tween(periodMillis * 6, easing = LinearEasing), RepeatMode.Restart),
        label = "blobSpin",
    )
    val swell by animateFloatAsState(energy, MaterialTheme.motionScheme.fastSpatialSpec(), label = "swell")
    val index = phase.toInt().coerceIn(0, morphs.lastIndex)
    // Ease within each segment so shapes linger before flowing into the next one.
    val t = (phase - index).let { it * it * (3 - 2 * it) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = spin
                    val s = 0.86f + 0.14f * swell.coerceIn(0f, 1f)
                    scaleX = s
                    scaleY = s
                }
                .clip(MorphShape(morphs[index], t))
                .background(color),
        )
        content()
    }
}

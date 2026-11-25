package com.openarruler.feature.ruler.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

private data class ReticleStyle(
    val tag: String,
    val color: Color,
    val radiusDivisor: Float,
    val strokeWidth: Dp,
    val centerDotRadius: Dp,
    val isCenterDotFilled: Boolean,
    val crosshairLength: Dp,
    val ringGapExtra: Dp,
)

private val SnappedReticleStyle = ReticleStyle(
    tag = "reticle_snapped",
    color = Color(0xFF00E676),
    radiusDivisor = 3.5f,
    strokeWidth = 3.dp,
    centerDotRadius = 4.dp,
    isCenterDotFilled = true,
    crosshairLength = 10.dp,
    ringGapExtra = 3.dp,
)

private val SearchingReticleStyle = ReticleStyle(
    tag = "reticle_searching",
    color = Color.White.copy(alpha = 0.7f),
    radiusDivisor = 3.0f,
    strokeWidth = 1.5.dp,
    centerDotRadius = 2.dp,
    isCenterDotFilled = false,
    crosshairLength = 6.dp,
    ringGapExtra = 5.dp,
)

/**
 * Crosshair reticle fixed at the center of the camera screen.
 * Aligned with GLOSSARY.md Reticle definition.
 */
@Composable
fun Reticle(
    hasValidHit: Boolean,
    anchorPlacedEvents: Flow<Unit> = emptyFlow(),
    modifier: Modifier = Modifier,
) {
    val style = if (hasValidHit) SnappedReticleStyle else SearchingReticleStyle

    val pulseScale = remember { Animatable(1f) }
    val pulseAlpha = remember { Animatable(0f) }

    LaunchedEffect(anchorPlacedEvents) {
        anchorPlacedEvents.collectLatest {
            pulseScale.snapTo(1f)
            pulseAlpha.snapTo(0.9f)
            coroutineScope {
                launch {
                    pulseScale.animateTo(
                        targetValue = 2.2f,
                        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
                    )
                }
                launch {
                    pulseAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 350, easing = LinearEasing),
                    )
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(style.tag),
        contentAlignment = Alignment.Center,
    ) {
        if (pulseAlpha.value > 0f) {
            Canvas(modifier = Modifier.size(96.dp).testTag("reticle_placement_animation")) {
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    color = SnappedReticleStyle.color.copy(alpha = pulseAlpha.value),
                    radius = (size.width / 4f) * pulseScale.value,
                    center = center,
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
        }
        Canvas(modifier = Modifier.size(48.dp).testTag("reticle_canvas")) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.width / style.radiusDivisor

            // Outer circle
            drawCircle(
                color = style.color,
                radius = radius,
                center = center,
                style = Stroke(width = style.strokeWidth.toPx()),
            )

            // Center indicator
            if (style.isCenterDotFilled) {
                drawCircle(
                    color = style.color,
                    radius = style.centerDotRadius.toPx(),
                    center = center,
                )
            } else {
                drawCircle(
                    color = style.color,
                    radius = style.centerDotRadius.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }

            // Crosshair lines in four directions
            val ringGap = radius + style.ringGapExtra.toPx()
            val lineLength = style.crosshairLength.toPx()
            val directions = listOf(
                Offset(0f, -1f), // Top
                Offset(0f, 1f), // Bottom
                Offset(-1f, 0f), // Left
                Offset(1f, 0f), // Right
            )

            for (dir in directions) {
                drawLine(
                    color = style.color,
                    start = Offset(center.x + dir.x * ringGap, center.y + dir.y * ringGap),
                    end = Offset(center.x + dir.x * (ringGap + lineLength), center.y + dir.y * (ringGap + lineLength)),
                    strokeWidth = style.strokeWidth.toPx(),
                )
            }
        }
    }
}

package com.openarruler.feature.ruler.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Crosshair reticle fixed at the center of the camera screen.
 * Aligned with GLOSSARY.md Reticle definition.
 */
@Composable
fun Reticle(
    hasValidHit: Boolean,
    modifier: Modifier = Modifier,
) {
    val indicatorColor = if (hasValidHit) Color(0xFF00E676) else Color.White

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("reticle_container"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(48.dp).testTag("reticle_canvas")) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.width / 3f

            // Outer circle
            drawCircle(
                color = indicatorColor,
                radius = radius,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )

            // Inner dot
            drawCircle(
                color = indicatorColor,
                radius = 3.dp.toPx(),
                center = center,
            )

            // Crosshair lines in four directions
            val lineLength = 8.dp.toPx()
            val ringGap = radius + 4.dp.toPx()
            val directions = listOf(
                Offset(0f, -1f), // Top
                Offset(0f, 1f), // Bottom
                Offset(-1f, 0f), // Left
                Offset(1f, 0f), // Right
            )

            for (dir in directions) {
                drawLine(
                    color = indicatorColor,
                    start = Offset(center.x + dir.x * ringGap, center.y + dir.y * ringGap),
                    end = Offset(center.x + dir.x * (ringGap + lineLength), center.y + dir.y * (ringGap + lineLength)),
                    strokeWidth = 2.dp.toPx(),
                )
            }
        }
    }
}

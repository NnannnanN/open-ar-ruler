package com.openarruler.feature.ruler.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openarruler.core.ar.ScreenPosition
import com.openarruler.core.domain.Vector3D
import com.openarruler.feature.ruler.RulerUiState
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Overlay rendering preview segment line, confirmed ruler segment lines,
 * anchor positions, and distance labels.
 * Aligned with GLOSSARY.md Ruler Segment and Preview Segment definitions.
 */
@Composable
fun MeasurementOverlay(
    uiState: RulerUiState,
    projectToScreen: (Vector3D, Int, Int) -> ScreenPosition?,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }.toInt().coerceAtLeast(1)
        val heightPx = with(density) { maxHeight.toPx() }.toInt().coerceAtLeast(1)
        val reticleCenter = Offset(widthPx / 2f, heightPx / 2f)

        // 1. Confirmed Ruler Segments
        for (segment in uiState.rulerSegments) {
            val startScreen = projectToScreen(segment.start.position, widthPx, heightPx)
            val endScreen = projectToScreen(segment.end.position, widthPx, heightPx)

            if (startScreen != null && endScreen != null) {
                val startOffset = Offset(startScreen.x, startScreen.y)
                val endOffset = Offset(endScreen.x, endScreen.y)

                Canvas(modifier = Modifier.fillMaxSize().testTag("ruler_segment_canvas")) {
                    // Confirmed 3D line
                    drawLine(
                        color = Color(0xFF00E5FF),
                        start = startOffset,
                        end = endOffset,
                        strokeWidth = 4.dp.toPx(),
                    )
                    // Endpoints
                    drawAnchorEndpoint(
                        center = startOffset,
                        outerRadius = 8.dp.toPx(),
                        innerRadius = 5.dp.toPx(),
                        innerColor = Color(0xFF00E5FF),
                    )
                    drawAnchorEndpoint(
                        center = endOffset,
                        outerRadius = 8.dp.toPx(),
                        innerRadius = 5.dp.toPx(),
                        innerColor = Color(0xFF00E5FF),
                    )
                }

                // Fixed Distance Label at segment midpoint (using 3D domain midpoint with 2D fallback)
                val midScreen = projectToScreen(segment.midpoint, widthPx, heightPx)
                    ?: ScreenPosition((startScreen.x + endScreen.x) / 2f, (startScreen.y + endScreen.y) / 2f)
                val midX = midScreen.x
                val midY = midScreen.y
                val labelText = String.format(Locale.US, "%.1f cm", segment.distance.inCentimeters)

                Box(
                    modifier = Modifier.offset {
                        IntOffset(
                            x = (midX - 40.dp.toPx()).roundToInt(),
                            y = (midY - 16.dp.toPx()).roundToInt(),
                        )
                    },
                ) {
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xCC000000)),
                        modifier = Modifier.testTag("segment_distance_label"),
                    ) {
                        Text(
                            text = labelText,
                            color = Color(0xFF00E5FF),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // 2. Real-time Preview Segment (when measuring and 1 anchor exists)
        if (uiState.isMeasuring && uiState.anchors.isNotEmpty()) {
            val startAnchor = uiState.anchors.first()
            val startScreen = projectToScreen(startAnchor.position, widthPx, heightPx)

            if (startScreen != null) {
                val startOffset = Offset(startScreen.x, startScreen.y)

                Canvas(modifier = Modifier.fillMaxSize().testTag("preview_segment_canvas")) {
                    // Preview line from start anchor to reticle center
                    drawLine(
                        color = Color(0xFFFFD600),
                        start = startOffset,
                        end = reticleCenter,
                        strokeWidth = 3.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 16f), 0f),
                    )
                    // Start anchor indicator
                    drawAnchorEndpoint(
                        center = startOffset,
                        outerRadius = 7.dp.toPx(),
                        innerRadius = 4.dp.toPx(),
                        innerColor = Color(0xFFFFD600),
                    )
                }

                // Dynamic Distance Label floating along the preview segment
                val previewMidX = (startScreen.x + reticleCenter.x) / 2f
                val previewMidY = (startScreen.y + reticleCenter.y) / 2f
                Box(
                    modifier = Modifier.offset {
                        IntOffset(
                            x = (previewMidX - 36.dp.toPx()).roundToInt(),
                            y = (previewMidY - 14.dp.toPx()).roundToInt(),
                        )
                    },
                ) {
                    Card(
                        shape = RoundedCornerShape(6.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xCC000000)),
                        modifier = Modifier.testTag("preview_distance_label"),
                    ) {
                        Text(
                            text = uiState.previewDistanceText,
                            color = Color(0xFFFFD600),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }

        // 3. Render individual anchors for test tag visibility
        for (anchor in uiState.anchors) {
            val screenPos = projectToScreen(anchor.position, widthPx, heightPx)
            if (screenPos != null) {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (screenPos.x - 8.dp.toPx()).roundToInt(),
                                (screenPos.y - 8.dp.toPx()).roundToInt(),
                            )
                        }
                        .testTag("anchor_${anchor.id}"),
                )
            }
        }
    }
}

private fun DrawScope.drawAnchorEndpoint(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float,
    innerColor: Color,
) {
    drawCircle(
        color = Color.White,
        radius = outerRadius,
        center = center,
    )
    drawCircle(
        color = innerColor,
        radius = innerRadius,
        center = center,
    )
}

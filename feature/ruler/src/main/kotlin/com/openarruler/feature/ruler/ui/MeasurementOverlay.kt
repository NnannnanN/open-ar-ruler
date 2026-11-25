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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openarruler.core.ar.ScreenPosition
import com.openarruler.core.ar.ViewportSize
import com.openarruler.core.domain.Vector3D
import com.openarruler.feature.ruler.DistanceFormatter
import com.openarruler.feature.ruler.RulerUiState
import kotlin.math.roundToInt

/**
 * Overlay rendering Preview Segment, confirmed Ruler Segments,
 * Anchor positions, and distance labels.
 * Aligned with GLOSSARY.md Ruler Segment and Preview Segment definitions.
 */
@Composable
fun MeasurementOverlay(
    uiState: RulerUiState,
    projectToScreen: (Vector3D, ViewportSize) -> ScreenPosition?,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val viewport = ViewportSize(
            width = with(density) { maxWidth.toPx() }.toInt().coerceAtLeast(1),
            height = with(density) { maxHeight.toPx() }.toInt().coerceAtLeast(1),
        )
        val reticleCenter = Offset(viewport.width / 2f, viewport.height / 2f)

        // 1. Confirmed Ruler Segments (single Canvas for all visible segments + individual midpoint labels)
        val projectedSegments = uiState.rulerSegments.mapIndexedNotNull { index, segment ->
            val startScreen = projectToScreen(segment.start.position, viewport)
            val endScreen = projectToScreen(segment.end.position, viewport)
            if (startScreen != null && endScreen != null) {
                val midScreen = projectToScreen(segment.midpoint, viewport)
                    ?: ScreenPosition((startScreen.x + endScreen.x) / 2f, (startScreen.y + endScreen.y) / 2f)
                ProjectedSegment(
                    index = index,
                    startOffset = Offset(startScreen.x, startScreen.y),
                    endOffset = Offset(endScreen.x, endScreen.y),
                    midpointScreen = midScreen,
                    distanceText = DistanceFormatter.format(segment.distance, uiState.measurementUnit),
                )
            } else {
                null
            }
        }

        if (projectedSegments.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize().testTag("ruler_segment_canvas")) {
                for (projected in projectedSegments) {
                    // Confirmed Ruler Segment
                    drawLine(
                        color = Color(0xFF00E5FF),
                        start = projected.startOffset,
                        end = projected.endOffset,
                        strokeWidth = 4.dp.toPx(),
                    )
                    // Anchor endpoints
                    drawAnchorEndpoint(
                        center = projected.startOffset,
                        outerRadius = 8.dp.toPx(),
                        innerRadius = 5.dp.toPx(),
                        innerColor = Color(0xFF00E5FF),
                    )
                    drawAnchorEndpoint(
                        center = projected.endOffset,
                        outerRadius = 8.dp.toPx(),
                        innerRadius = 5.dp.toPx(),
                        innerColor = Color(0xFF00E5FF),
                    )
                }
            }

            for (projected in projectedSegments) {
                DistanceLabelBadge(
                    text = projected.distanceText,
                    centerX = projected.midpointScreen.x,
                    centerY = projected.midpointScreen.y,
                    halfWidthOffset = 40.dp,
                    halfHeightOffset = 16.dp,
                    cornerRadius = 8.dp,
                    textColor = Color(0xFF00E5FF),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    horizontalPadding = 8.dp,
                    verticalPadding = 4.dp,
                    testTag = "segment_distance_label_${projected.index}",
                )
            }
        }

        // 2. Real-time Preview Segment from latest Anchor to reticle center (only when reticle hits a Detected Plane)
        val previewDistanceText = uiState.previewDistanceText
        val latestAnchor = uiState.latestAnchor
        if (uiState.isMeasuring && uiState.hasValidHit && previewDistanceText != null && latestAnchor != null) {
            val startScreen = projectToScreen(latestAnchor.position, viewport)

            if (startScreen != null) {
                val startOffset = Offset(startScreen.x, startScreen.y)

                Canvas(modifier = Modifier.fillMaxSize().testTag("preview_segment_canvas")) {
                    // Preview Segment from latest confirmed Anchor to reticle center
                    drawLine(
                        color = Color(0xFFFFD600),
                        start = startOffset,
                        end = reticleCenter,
                        strokeWidth = 3.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 16f), 0f),
                    )
                    // Latest anchor indicator
                    drawAnchorEndpoint(
                        center = startOffset,
                        outerRadius = 7.dp.toPx(),
                        innerRadius = 4.dp.toPx(),
                        innerColor = Color(0xFFFFD600),
                    )
                }

                // Dynamic distance label floating along the Preview Segment
                DistanceLabelBadge(
                    text = previewDistanceText,
                    centerX = (startScreen.x + reticleCenter.x) / 2f,
                    centerY = (startScreen.y + reticleCenter.y) / 2f,
                    halfWidthOffset = 36.dp,
                    halfHeightOffset = 14.dp,
                    cornerRadius = 6.dp,
                    textColor = Color(0xFFFFD600),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    horizontalPadding = 6.dp,
                    verticalPadding = 2.dp,
                    testTag = "preview_distance_label",
                )
            }
        }

        // 3. Render individual Anchor nodes for test tag visibility
        for (anchor in uiState.anchors) {
            val screenPos = projectToScreen(anchor.position, viewport)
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

@Composable
private fun DistanceLabelBadge(
    text: String,
    centerX: Float,
    centerY: Float,
    halfWidthOffset: Dp,
    halfHeightOffset: Dp,
    cornerRadius: Dp,
    textColor: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    horizontalPadding: Dp,
    verticalPadding: Dp,
    testTag: String,
) {
    Box(
        modifier = Modifier.offset {
            IntOffset(
                x = (centerX - halfWidthOffset.toPx()).roundToInt(),
                y = (centerY - halfHeightOffset.toPx()).roundToInt(),
            )
        },
    ) {
        Card(
            shape = RoundedCornerShape(cornerRadius),
            colors = CardDefaults.cardColors(containerColor = Color(0xCC000000)),
            modifier = Modifier
                .semantics(mergeDescendants = true) {}
                .testTag(testTag),
        ) {
            Text(
                text = text,
                color = textColor,
                fontSize = fontSize,
                fontWeight = fontWeight,
                modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding),
            )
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

private data class ProjectedSegment(
    val index: Int,
    val startOffset: Offset,
    val endOffset: Offset,
    val midpointScreen: ScreenPosition,
    val distanceText: String,
)

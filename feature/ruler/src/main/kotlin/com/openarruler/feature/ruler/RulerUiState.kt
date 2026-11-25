package com.openarruler.feature.ruler

import com.openarruler.core.domain.Anchor
import com.openarruler.core.domain.Distance
import com.openarruler.core.domain.MeasurementState
import com.openarruler.core.domain.RulerSegment
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D

/**
 * UI State for the AR Ruler screen.
 * Employs domain MeasurementState and Distance types per ADR-0002 and ADR-0005.
 */
data class RulerUiState(
    val hasCameraPermission: Boolean = false,
    val trackingState: TrackingState = TrackingState.UNINITIALIZED,
    val hasValidHit: Boolean = false,
    val currentHitPosition: Vector3D? = null,
    val measurementState: MeasurementState = MeasurementState.Idle,
    val previewDistance: Distance? = null,
    val canUndo: Boolean = false,
    val canReset: Boolean = false,
) {
    val anchors: List<Anchor>
        get() = measurementState.anchors

    val rulerSegments: List<RulerSegment>
        get() = measurementState.segments

    val latestAnchor: Anchor?
        get() = measurementState.latestAnchor

    val isMeasuring: Boolean
        get() = measurementState.isMeasuring

    val canPlaceAnchor: Boolean
        get() = hasValidHit && measurementState.canPlaceAnchor

    /**
     * Whether plane scan guidance should be shown to user.
     * Displayed when camera permission is granted but reticle is not locked onto a detected plane.
     */
    val showScanGuidance: Boolean
        get() = hasCameraPermission && !hasValidHit

    /**
     * Sum of all confirmed Ruler Segments in the current measurement.
     */
    val confirmedTotalDistance: Distance
        get() = measurementState.totalDistance

    /**
     * Real-time accumulated distance shown in the summary card:
     * confirmed Ruler Segments total plus active Preview Segment distance when aiming at a Detected Plane,
     * falling back to confirmed total (or zero) when no valid preview is active.
     */
    val displayedDistance: Distance
        get() = confirmedTotalDistance + (previewDistance ?: Distance.ZERO)

    val displayedDistanceText: String
        get() = DistanceFormatter.format(displayedDistance)

    /**
     * Formatted unconfirmed Preview Segment distance, or null when no valid preview is active.
     */
    val previewDistanceText: String?
        get() = previewDistance?.let(DistanceFormatter::format)
}

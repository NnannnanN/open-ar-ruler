package com.openarruler.feature.ruler

import com.openarruler.core.domain.Anchor
import com.openarruler.core.domain.Distance
import com.openarruler.core.domain.MeasurementState
import com.openarruler.core.domain.MeasurementUnit
import com.openarruler.core.domain.PolylineMeasurement
import com.openarruler.core.domain.RulerSegment
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D

/**
 * UI State for the AR Ruler screen.
 * Employs domain MeasurementState, MeasurementUnit, and Distance types per ADR-0002 and ADR-0005.
 */
data class RulerUiState(
    val hasCameraPermission: Boolean = false,
    val trackingState: TrackingState = TrackingState.UNINITIALIZED,
    val hasValidHit: Boolean = false,
    val currentHitPosition: Vector3D? = null,
    val measurementState: MeasurementState = MeasurementState.Idle,
    val measurementUnit: MeasurementUnit = MeasurementUnit.METRIC,
    val previewDistance: Distance? = measurementState.previewDistanceTo(currentHitPosition),
    val displayedDistance: Distance = measurementState.totalDistanceWithPreview(currentHitPosition),
) {
    val polylineMeasurement: PolylineMeasurement
        get() = measurementState.measurement

    val anchors: List<Anchor>
        get() = measurementState.anchors

    val hasPreservedAnchors: Boolean
        get() = anchors.isNotEmpty()

    val rulerSegments: List<RulerSegment>
        get() = measurementState.segments

    val latestAnchor: Anchor?
        get() = measurementState.latestAnchor

    val isMeasuring: Boolean
        get() = measurementState.isMeasuring

    val canPlaceAnchor: Boolean
        get() = hasValidHit && measurementState.canPlaceAnchor

    val canUndo: Boolean
        get() = measurementState.canUndo

    val canClear: Boolean
        get() = measurementState.canClear

    val canShareResult: Boolean
        get() = rulerSegments.isNotEmpty()

    val isTrackingLost: Boolean
        get() = measurementState.isSuspended || trackingState == TrackingState.LOST

    /**
     * Whether tracking-loss recovery warning guidance should be shown to the user.
     */
    val showTrackingLostWarning: Boolean
        get() = hasCameraPermission && isTrackingLost

    /**
     * Whether plane scan guidance should be shown to user.
     * Displayed when camera permission is granted, tracking is not lost,
     * and reticle is not locked onto a detected plane.
     */
    val showScanGuidance: Boolean
        get() = hasCameraPermission && !hasValidHit && !isTrackingLost

    /**
     * Sum of all confirmed Ruler Segments in the current measurement.
     */
    val confirmedTotalDistance: Distance
        get() = measurementState.totalDistance

    val displayedDistanceText: String
        get() = DistanceFormatter.format(displayedDistance, measurementUnit)

    /**
     * Formatted unconfirmed Preview Segment distance, or null when no valid preview is active.
     */
    val previewDistanceText: String?
        get() = previewDistance?.let { DistanceFormatter.format(it, measurementUnit) }
}

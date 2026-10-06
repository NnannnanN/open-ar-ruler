package com.openarruler.feature.ruler

import com.openarruler.core.domain.Anchor
import com.openarruler.core.domain.Distance
import com.openarruler.core.domain.RulerSegment
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import java.util.Locale

/**
 * UI State for the AR Ruler screen.
 * Employs domain Distance type per ADR-0005.
 */
data class RulerUiState(
    val hasCameraPermission: Boolean = false,
    val trackingState: TrackingState = TrackingState.UNINITIALIZED,
    val hasValidHit: Boolean = false,
    val currentHitPosition: Vector3D? = null,
    val anchors: List<Anchor> = emptyList(),
    val rulerSegments: List<RulerSegment> = emptyList(),
    val previewDistance: Distance = Distance.ZERO,
    val isMeasuring: Boolean = false,
    val canUndo: Boolean = false,
    val canReset: Boolean = false,
    val anchorPlacementCount: Int = 0,
) {
    val canPlaceAnchor: Boolean
        get() = hasValidHit && anchors.size < 2

    /**
     * Whether plane scan guidance should be shown to user.
     * Displayed when camera permission is granted but reticle is not locked onto a detected plane.
     */
    val showScanGuidance: Boolean
        get() = hasCameraPermission && !hasValidHit

    /**
     * Localized numeric display for preview distance.
     * Fixed dot separator isolated to UI layer per ADR-0005.
     */
    val previewDistanceText: String
        get() = String.format(Locale.US, "%.1f cm", previewDistance.inCentimeters)
}

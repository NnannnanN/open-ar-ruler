package com.openarruler.feature.ruler

import com.openarruler.core.domain.Distance
import com.openarruler.core.domain.TrackingState
import java.util.Locale

/**
 * UI State for the AR Ruler screen.
 * Employs domain Distance type per ADR-0005.
 */
data class RulerUiState(
    val hasCameraPermission: Boolean = false,
    val trackingState: TrackingState = TrackingState.UNINITIALIZED,
    val hasValidHit: Boolean = false,
    val previewDistance: Distance = Distance.ZERO,
    val canUndo: Boolean = false,
    val canReset: Boolean = false,
) {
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

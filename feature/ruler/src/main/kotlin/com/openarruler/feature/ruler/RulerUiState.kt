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
     * Whether reticle is locked onto a valid detected plane.
     */
    val isReticleLocked: Boolean
        get() = hasValidHit

    /**
     * Whether plane scan guidance should be shown to user.
     * Displayed when camera permission is granted but reticle is not locked onto a detected plane.
     */
    val showScanGuidance: Boolean
        get() = hasCameraPermission && !hasValidHit

    /**
     * String resource for tracking and scanning guidance messages.
     */
    val guidanceMessageResId: Int
        get() = when {
            trackingState == TrackingState.LOST -> R.string.tracking_lost
            trackingState == TrackingState.READY && !hasValidHit -> R.string.guidance_aim_at_plane
            trackingState == TrackingState.READY -> R.string.tracking_ready
            else -> R.string.tracking_searching
        }

    /**
     * Localized numeric display for preview distance.
     * Fixed dot separator isolated to UI layer per ADR-0005.
     */
    val previewDistanceText: String
        get() = String.format(Locale.US, "%.1f cm", previewDistance.inCentimeters)
}

package com.openarruler.feature.ruler

import com.openarruler.core.domain.TrackingState

/**
 * UI State for the AR Ruler screen.
 */
data class RulerUiState(
    val hasCameraPermission: Boolean = false,
    val trackingState: TrackingState = TrackingState.UNINITIALIZED,
    val hasValidHit: Boolean = false,
    val previewDistanceText: String = "0.0 cm",
    val canUndo: Boolean = false,
    val canReset: Boolean = false,
)

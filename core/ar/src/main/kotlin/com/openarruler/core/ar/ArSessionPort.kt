package com.openarruler.core.ar

import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import kotlinx.coroutines.flow.StateFlow

/**
 * Port interface abstracting AR hardware and session management.
 * Aligned with ADR-0001: Ports & Adapters for AR Session to enable Linux test execution.
 */
interface ArSessionPort {
    val trackingState: StateFlow<TrackingState>
    val currentHitResult: StateFlow<HitResult?>

    fun hitTest(x: Float, y: Float): HitResult?
    fun projectToScreen(position: Vector3D, viewportWidth: Int, viewportHeight: Int): ScreenPosition?
    fun resume()
    fun pause()
    fun destroy()
}

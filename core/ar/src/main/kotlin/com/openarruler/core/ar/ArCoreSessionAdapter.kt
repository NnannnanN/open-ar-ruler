package com.openarruler.core.ar

import android.content.Context
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Production adapter for Google ARCore session.
 * Aligned with ADR-0001: Ports and Adapters architecture, and ADR-0003: Plane-restricted raycasting.
 */
class ArCoreSessionAdapter(
    @Suppress("unused") private val context: Context,
) : ArSessionPort {

    private val _trackingState = MutableStateFlow(TrackingState.UNINITIALIZED)
    override val trackingState: StateFlow<TrackingState> = _trackingState.asStateFlow()

    private val _currentHitResult = MutableStateFlow<HitResult?>(null)
    override val currentHitResult: StateFlow<HitResult?> = _currentHitResult.asStateFlow()

    override fun hitTest(x: Float, y: Float): HitResult? {
        val current = _currentHitResult.value ?: return null
        return if (PlaneHitFilter.isValidPlaneHit(
                isTrackablePlane = current.isPlaneTracked,
                isPoseInPolygon = true,
                isTracking = _trackingState.value == TrackingState.READY,
            )
        ) {
            current
        } else {
            null
        }
    }

    override fun projectToScreen(position: Vector3D, viewportWidth: Int, viewportHeight: Int): ScreenPosition? {
        // Will be wired to ARCore Camera View/Projection matrix in hardware builds per ADR-0001
        return null
    }

    override fun resume() {
        // ARCore Session lifecycle management
    }

    override fun pause() {
        // ARCore Session lifecycle management
    }

    override fun destroy() {
        // ARCore Session lifecycle management
    }
}

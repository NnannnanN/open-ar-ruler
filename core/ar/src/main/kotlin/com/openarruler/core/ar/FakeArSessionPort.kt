package com.openarruler.core.ar

import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fake implementation of ArSessionPort for Linux test execution without ARCore hardware.
 * Aligned with ADR-0001 and ADR-0003.
 */
class FakeArSessionPort : ArSessionPort {

    private val _trackingState = MutableStateFlow(TrackingState.UNINITIALIZED)
    override val trackingState: StateFlow<TrackingState> = _trackingState.asStateFlow()

    private val _currentHitResult = MutableStateFlow<HitResult?>(null)
    override val currentHitResult: StateFlow<HitResult?> = _currentHitResult.asStateFlow()

    var isResumed: Boolean = false
        private set
    var isPaused: Boolean = false
        private set
    var isDestroyed: Boolean = false
        private set

    private val projectionMap = mutableMapOf<Vector3D, ScreenPosition>()

    override fun hitTest(x: Float, y: Float): HitResult? {
        val current = _currentHitResult.value ?: return null
        val isValid = PlaneHitFilter.isValidPlaneHit(
            isTrackablePlane = current.isPlaneTracked,
            isPoseInPolygon = true,
            isTracking = _trackingState.value == TrackingState.READY,
        )
        val result = if (isValid) current else null
        _currentHitResult.value = result
        return result
    }

    override fun projectToScreen(position: Vector3D, viewportWidth: Int, viewportHeight: Int): ScreenPosition? {
        val mapped = projectionMap[position]
        if (mapped != null) return mapped
        val currentHit = _currentHitResult.value
        if (currentHit != null && currentHit.hitPosition == position) {
            return ScreenPosition(viewportWidth / 2f, viewportHeight / 2f)
        }
        return null
    }

    fun setScreenProjection(position: Vector3D, screenPosition: ScreenPosition?) {
        if (screenPosition == null) {
            projectionMap.remove(position)
        } else {
            projectionMap[position] = screenPosition
        }
    }

    fun emitTrackingState(state: TrackingState) {
        _trackingState.value = state
    }

    fun emitHitResult(hitResult: HitResult?) {
        _currentHitResult.value = hitResult
    }

    override fun resume() {
        isResumed = true
        isPaused = false
    }

    override fun pause() {
        isPaused = true
        isResumed = false
    }

    override fun destroy() {
        isDestroyed = true
        isResumed = false
        isPaused = false
    }
}

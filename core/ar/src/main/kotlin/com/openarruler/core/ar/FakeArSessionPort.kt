package com.openarruler.core.ar

import com.openarruler.core.domain.TrackingState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fake implementation of ArSessionPort for Linux test execution without ARCore hardware.
 * Aligned with ADR-0001.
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

    private var hitTestHandler: ((Float, Float) -> HitResult?)? = null

    fun setHitTestHandler(handler: ((Float, Float) -> HitResult?)?) {
        hitTestHandler = handler
    }

    override fun hitTest(x: Float, y: Float): HitResult? {
        val result = if (hitTestHandler != null) {
            hitTestHandler?.invoke(x, y)
        } else {
            _currentHitResult.value
        }
        _currentHitResult.value = result
        return result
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

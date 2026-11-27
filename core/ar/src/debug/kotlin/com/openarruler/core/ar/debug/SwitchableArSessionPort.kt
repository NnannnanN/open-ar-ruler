package com.openarruler.core.ar.debug

import com.openarruler.core.ar.ArSessionPort
import com.openarruler.core.ar.HitResult
import com.openarruler.core.ar.ScreenPosition
import com.openarruler.core.ar.ViewportSize
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Debug-only [ArSessionPort] proxy that switches at runtime between the production ARCore adapter
 * and [VirtualArSessionDriver].
 */
class SwitchableArSessionPort(
    private val productionPort: ArSessionPort,
    val virtualDriver: VirtualArSessionDriver,
    initialVirtualEnabled: Boolean = false,
) : ArSessionPort {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private var trackingJob: Job? = null
    private var hitResultJob: Job? = null
    private var isResumed: Boolean = false
    private var isDestroyed: Boolean = false

    private val _isVirtualDriverEnabled = MutableStateFlow(initialVirtualEnabled)
    val isVirtualDriverEnabled: StateFlow<Boolean> = _isVirtualDriverEnabled.asStateFlow()

    private val activePort: ArSessionPort
        get() = if (_isVirtualDriverEnabled.value) virtualDriver else productionPort

    private val _trackingState = MutableStateFlow(activePort.trackingState.value)
    override val trackingState: StateFlow<TrackingState> = _trackingState.asStateFlow()

    private val _currentHitResult = MutableStateFlow(activePort.currentHitResult.value)
    override val currentHitResult: StateFlow<HitResult?> = _currentHitResult.asStateFlow()

    init {
        bindActivePort()
    }

    fun setVirtualDriverEnabled(enabled: Boolean) {
        if (isDestroyed || _isVirtualDriverEnabled.value == enabled) return

        val previousPort = activePort
        _isVirtualDriverEnabled.value = enabled
        val nextPort = activePort

        if (isResumed) {
            previousPort.pause()
            nextPort.resume()
        }

        bindActivePort()
    }

    override fun hitTest(x: Float, y: Float): HitResult? = activePort.hitTest(x, y)

    override fun projectToScreen(position: Vector3D, viewport: ViewportSize): ScreenPosition? =
        activePort.projectToScreen(position, viewport)

    override fun resume() {
        if (isDestroyed) return
        isResumed = true
        activePort.resume()
    }

    override fun pause() {
        if (isDestroyed) return
        isResumed = false
        activePort.pause()
    }

    override fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        isResumed = false
        trackingJob?.cancel()
        hitResultJob?.cancel()
        scope.cancel()
        productionPort.destroy()
        virtualDriver.destroy()
        _trackingState.value = TrackingState.UNINITIALIZED
        _currentHitResult.value = null
    }

    private fun bindActivePort() {
        trackingJob?.cancel()
        hitResultJob?.cancel()

        val target = activePort
        _trackingState.value = target.trackingState.value
        _currentHitResult.value = target.currentHitResult.value

        trackingJob = scope.launch {
            target.trackingState.collect { state ->
                _trackingState.value = state
            }
        }
        hitResultJob = scope.launch {
            target.currentHitResult.collect { hit ->
                _currentHitResult.value = hit
            }
        }
    }
}

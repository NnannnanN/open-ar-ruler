package com.openarruler.feature.ruler

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.openarruler.core.ar.ArSessionPort
import com.openarruler.core.ar.ScreenPosition
import com.openarruler.core.ar.ViewportSize
import com.openarruler.core.domain.MeasurementState
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * ViewModel managing the Ruler feature state.
 * Employs pure constructor injection per ADR-0004 and delegates state transitions to :core:domain per ADR-0002.
 */
class RulerViewModel(
    private val arSessionPort: ArSessionPort,
) : ViewModel() {

    private val isCameraPermissionGranted = MutableStateFlow(false)
    private val measurementState = MutableStateFlow<MeasurementState>(MeasurementState.Idle)

    private val _anchorPlacedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val anchorPlacedEvents: SharedFlow<Unit> = _anchorPlacedEvents.asSharedFlow()

    val uiState: StateFlow<RulerUiState> = combine(
        isCameraPermissionGranted,
        arSessionPort.trackingState,
        arSessionPort.currentHitResult,
        measurementState,
    ) { hasPermission, trackingState, hitResult, measurement ->
        val hasValidHit = hasPermission &&
            trackingState == TrackingState.READY &&
            hitResult != null &&
            hitResult.isPlaneTracked
        val currentHitPosition = hitResult?.takeIf { hasValidHit }?.hitPosition
        val previewDistance = measurement.previewDistanceTo(currentHitPosition)
        val displayedDistance = measurement.totalDistanceWithPreview(currentHitPosition)

        RulerUiState(
            hasCameraPermission = hasPermission,
            trackingState = trackingState,
            hasValidHit = hasValidHit,
            currentHitPosition = currentHitPosition,
            measurementState = measurement,
            previewDistance = previewDistance,
            displayedDistance = displayedDistance,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = RulerUiState(
            hasCameraPermission = false,
            trackingState = arSessionPort.trackingState.value,
            hasValidHit = false,
        ),
    )

    fun onPlaceAnchor() {
        val currentUiState = uiState.value
        if (!currentUiState.canPlaceAnchor) return
        val hitPosition = currentUiState.currentHitPosition ?: return

        val nextState = measurementState.value.placeAnchor(hitPosition)
        if (nextState != measurementState.value) {
            measurementState.value = nextState
            _anchorPlacedEvents.tryEmit(Unit)
        }
    }

    fun onUndo() {
        val nextState = measurementState.value.undo()
        if (nextState != measurementState.value) {
            measurementState.value = nextState
        }
    }

    fun onClear() {
        val nextState = measurementState.value.clear()
        if (nextState != measurementState.value) {
            measurementState.value = nextState
        }
    }

    fun projectToScreen(position: Vector3D, viewport: ViewportSize): ScreenPosition? =
        arSessionPort.projectToScreen(position, viewport)

    fun onCameraPermissionResult(granted: Boolean) {
        isCameraPermissionGranted.value = granted
        if (granted) {
            arSessionPort.resume()
        } else {
            arSessionPort.pause()
        }
    }

    fun onResume() {
        if (isCameraPermissionGranted.value) {
            arSessionPort.resume()
        }
    }

    fun onPause() {
        arSessionPort.pause()
    }

    override fun onCleared() {
        super.onCleared()
        arSessionPort.destroy()
    }
}

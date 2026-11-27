package com.openarruler.feature.ruler

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.openarruler.core.ar.ArSessionPort
import com.openarruler.core.ar.ScreenPosition
import com.openarruler.core.ar.ViewportSize
import com.openarruler.core.domain.InMemoryMeasurementUnitRepository
import com.openarruler.core.domain.MeasurementState
import com.openarruler.core.domain.MeasurementUnit
import com.openarruler.core.domain.MeasurementUnitRepository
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet

/**
 * ViewModel managing the Ruler feature state.
 * Employs pure constructor injection per ADR-0004 and delegates state transitions to :core:domain per ADR-0002.
 */
class RulerViewModel(
    private val arSessionPort: ArSessionPort,
    private val unitRepository: MeasurementUnitRepository = InMemoryMeasurementUnitRepository(),
    defaultCountryCode: String = "",
) : ViewModel() {

    private val initialMeasurementUnit: MeasurementUnit =
        unitRepository.loadSavedUnit() ?: MeasurementUnit.defaultForCountryCode(defaultCountryCode)
            .also(unitRepository::saveUnit)

    private val isCameraPermissionGranted = MutableStateFlow(false)
    private val measurementState = MutableStateFlow<MeasurementState>(MeasurementState.Idle)
    private val measurementUnit = MutableStateFlow(initialMeasurementUnit)

    private val _anchorPlacedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val anchorPlacedEvents: SharedFlow<Unit> = _anchorPlacedEvents.asSharedFlow()

    val uiState: StateFlow<RulerUiState> = combine(
        isCameraPermissionGranted,
        arSessionPort.trackingState,
        arSessionPort.currentHitResult,
        measurementState,
        measurementUnit,
    ) { hasPermission, trackingState, hitResult, measurement, unit ->
        val effectiveMeasurement = measurement.onTrackingStateChanged(trackingState)
        val hasValidHit = hasPermission &&
            trackingState == TrackingState.READY &&
            hitResult != null &&
            hitResult.isPlaneTracked
        val currentHitPosition = hitResult?.takeIf { hasValidHit }?.hitPosition
        val previewDistance = effectiveMeasurement.previewDistanceTo(currentHitPosition)
        val displayedDistance = effectiveMeasurement.totalDistanceWithPreview(currentHitPosition)

        RulerUiState(
            hasCameraPermission = hasPermission,
            trackingState = trackingState,
            hasValidHit = hasValidHit,
            currentHitPosition = currentHitPosition,
            measurementState = effectiveMeasurement,
            measurementUnit = unit,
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
            measurementState = MeasurementState.Idle.onTrackingStateChanged(arSessionPort.trackingState.value),
            measurementUnit = initialMeasurementUnit,
        ),
    )

    private fun currentEffectiveMeasurementState(): MeasurementState =
        measurementState.value.onTrackingStateChanged(arSessionPort.trackingState.value)

    fun onPlaceAnchor() {
        val currentUiState = uiState.value
        val effectiveState = currentEffectiveMeasurementState()
        if (arSessionPort.trackingState.value != TrackingState.READY ||
            !effectiveState.canPlaceAnchor ||
            !currentUiState.canPlaceAnchor
        ) {
            return
        }
        val hitPosition = currentUiState.currentHitPosition ?: return

        val nextState = effectiveState.placeAnchor(hitPosition)
        if (nextState != measurementState.value) {
            measurementState.value = nextState
            _anchorPlacedEvents.tryEmit(Unit)
        }
    }

    fun onUndo() {
        val effectiveState = currentEffectiveMeasurementState()
        if (!effectiveState.canUndo) return
        measurementState.update { it.undo() }
    }

    fun onClear() {
        val effectiveState = currentEffectiveMeasurementState()
        if (!effectiveState.canClear) return
        measurementState.update { it.clear() }
    }

    fun onToggleMeasurementUnit() {
        val nextUnit = measurementUnit.updateAndGet { it.toggle() }
        unitRepository.saveUnit(nextUnit)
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

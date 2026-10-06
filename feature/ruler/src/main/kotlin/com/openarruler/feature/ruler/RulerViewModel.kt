package com.openarruler.feature.ruler

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.openarruler.core.ar.ArSessionPort
import com.openarruler.core.ar.ScreenPosition
import com.openarruler.core.domain.Anchor
import com.openarruler.core.domain.Distance
import com.openarruler.core.domain.RulerSegment
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private data class MeasurementState(
    val anchors: List<Anchor> = emptyList(),
    val segments: List<RulerSegment> = emptyList(),
    val placementCount: Int = 0,
)

/**
 * ViewModel managing the Ruler feature state.
 * Employs pure constructor injection per ADR-0004.
 */
class RulerViewModel(
    private val arSessionPort: ArSessionPort,
) : ViewModel() {

    private val isCameraPermissionGranted = MutableStateFlow(false)
    private val measurementState = MutableStateFlow(MeasurementState())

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

        val isMeasuring = measurement.anchors.size == 1
        val previewDistance = when {
            measurement.segments.isNotEmpty() -> measurement.segments.first().distance
            isMeasuring && hasValidHit -> {
                Distance.fromMeters(measurement.anchors.first().position.distanceTo(hitResult.hitPosition))
            }
            else -> Distance.ZERO
        }

        RulerUiState(
            hasCameraPermission = hasPermission,
            trackingState = trackingState,
            hasValidHit = hasValidHit,
            currentHitPosition = hitResult?.takeIf { hasValidHit }?.hitPosition,
            anchors = measurement.anchors,
            rulerSegments = measurement.segments,
            previewDistance = previewDistance,
            isMeasuring = isMeasuring,
            canUndo = measurement.anchors.isNotEmpty(),
            canReset = measurement.anchors.isNotEmpty() || measurement.segments.isNotEmpty(),
            anchorPlacementCount = measurement.placementCount,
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
        if (!currentUiState.hasValidHit) return
        val hitPosition = currentUiState.currentHitPosition ?: return
        if (currentUiState.anchors.size >= 2) return

        val current = measurementState.value
        if (current.anchors.isEmpty()) {
            val startAnchor = Anchor(
                id = "anchor-1",
                position = hitPosition,
            )
            measurementState.value = current.copy(
                anchors = listOf(startAnchor),
                placementCount = current.placementCount + 1,
            )
        } else if (current.anchors.size == 1) {
            val startAnchor = current.anchors.first()
            val endAnchor = Anchor(
                id = "anchor-2",
                position = hitPosition,
            )
            val segment = RulerSegment(start = startAnchor, end = endAnchor)
            measurementState.value = current.copy(
                anchors = listOf(startAnchor, endAnchor),
                segments = listOf(segment),
                placementCount = current.placementCount + 1,
            )
        }
    }

    fun onUndo() {
        val current = measurementState.value
        when {
            current.anchors.size == 2 -> {
                measurementState.value = current.copy(
                    anchors = listOf(current.anchors.first()),
                    segments = emptyList(),
                )
            }
            current.anchors.size == 1 -> {
                measurementState.value = current.copy(
                    anchors = emptyList(),
                    segments = emptyList(),
                )
            }
        }
    }

    fun onReset() {
        measurementState.value = MeasurementState()
    }

    fun projectToScreen(position: Vector3D, viewportWidth: Int, viewportHeight: Int): ScreenPosition? =
        arSessionPort.projectToScreen(position, viewportWidth, viewportHeight)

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

package com.openarruler.feature.ruler

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.openarruler.core.ar.ArSessionPort
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * ViewModel managing the Ruler feature state.
 * Employs pure constructor injection per ADR-0004.
 */
class RulerViewModel(
    private val arSessionPort: ArSessionPort,
) : ViewModel() {

    private val isCameraPermissionGranted = MutableStateFlow(false)

    val uiState: StateFlow<RulerUiState> = combine(
        isCameraPermissionGranted,
        arSessionPort.trackingState,
        arSessionPort.currentHitResult,
    ) { hasPermission, trackingState, hitResult ->
        RulerUiState(
            hasCameraPermission = hasPermission,
            trackingState = trackingState,
            hasValidHit = hitResult != null && hitResult.isPlaneTracked,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = RulerUiState(
            hasCameraPermission = false,
            trackingState = arSessionPort.trackingState.value,
            hasValidHit = arSessionPort.currentHitResult.value?.isPlaneTracked == true,
        ),
    )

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

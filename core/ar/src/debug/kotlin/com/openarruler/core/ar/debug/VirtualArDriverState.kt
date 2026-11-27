package com.openarruler.core.ar.debug

import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D

/**
 * Immutable snapshot of the Virtual AR Driver state exposed to the debug control overlay.
 */
data class VirtualArDriverState(
    val cameraPose: VirtualCameraPose = VirtualCameraPose(),
    val planes: List<VirtualPlane> = emptyList(),
    val isTrackingLostSimulated: Boolean = false,
    val activeScenario: VirtualArScenarioId? = null,
    val currentWaypointIndex: Int = 0,
    val totalWaypoints: Int = 0,
    val currentHitPosition: Vector3D? = null,
    val trackingState: TrackingState = TrackingState.SEARCHING,
) {
    val canStepScenarioForward: Boolean
        get() = activeScenario != null && currentWaypointIndex < totalWaypoints - 1

    val canStepScenarioBackward: Boolean
        get() = activeScenario != null && currentWaypointIndex > 0
}

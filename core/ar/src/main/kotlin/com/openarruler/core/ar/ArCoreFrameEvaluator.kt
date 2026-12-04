package com.openarruler.core.ar

import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D

internal enum class CameraTrackingStatus {
    TRACKING,
    PAUSED,
    STOPPED,
}

internal data class PlaneHitCandidate(
    val isPlane: Boolean,
    val isPlaneTracking: Boolean,
    val isSubsumed: Boolean,
    val isPoseInPolygon: Boolean,
    val isFrontFacing: Boolean,
    val hitPosition: Vector3D,
)

/**
 * Pure frame evaluation logic translating ARCore camera and hit-test state
 * into domain [TrackingState] and ADR-0003 plane-restricted [HitResult].
 */
internal object ArCoreFrameEvaluator {

    fun resolveTrackingState(
        cameraStatus: CameraTrackingStatus,
        hasTrackedPlanes: Boolean,
        hasTrackingFailureReason: Boolean,
        hasPreviouslyTracked: Boolean,
    ): TrackingState = when (cameraStatus) {
        CameraTrackingStatus.TRACKING -> {
            if (hasTrackedPlanes) TrackingState.READY else TrackingState.SEARCHING
        }
        CameraTrackingStatus.PAUSED -> {
            if (hasPreviouslyTracked || hasTrackingFailureReason) {
                TrackingState.LOST
            } else {
                TrackingState.SEARCHING
            }
        }
        CameraTrackingStatus.STOPPED -> {
            if (hasPreviouslyTracked) TrackingState.LOST else TrackingState.SEARCHING
        }
    }

    fun selectFirstValidPlaneHit(
        candidates: List<PlaneHitCandidate>,
        trackingState: TrackingState,
    ): HitResult? {
        val isReady = trackingState == TrackingState.READY
        val match = candidates.firstOrNull { candidate ->
            PlaneHitFilter.isValidPlaneHit(
                isTrackablePlane = candidate.isPlane &&
                    candidate.isPlaneTracking &&
                    !candidate.isSubsumed &&
                    candidate.isFrontFacing,
                isPoseInPolygon = candidate.isPoseInPolygon,
                isTracking = isReady,
            )
        } ?: return null

        return HitResult(
            hitPosition = match.hitPosition,
            isPlaneTracked = true,
        )
    }
}

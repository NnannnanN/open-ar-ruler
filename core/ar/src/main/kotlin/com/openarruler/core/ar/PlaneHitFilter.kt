package com.openarruler.core.ar

/**
 * Filter for hit test candidates enforcing ADR-0003 (Plane-Restricted Raycasting).
 * Strictly accepts only detected planes within their polygon bounds and ignores feature points
 * or instant placement points.
 */
object PlaneHitFilter {

    fun isValidPlaneHit(
        isTrackablePlane: Boolean,
        isPoseInPolygon: Boolean,
        isTracking: Boolean,
    ): Boolean = isTrackablePlane && isPoseInPolygon && isTracking
}

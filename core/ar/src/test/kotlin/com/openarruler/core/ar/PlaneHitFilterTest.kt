package com.openarruler.core.ar

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaneHitFilterTest {

    @Test
    fun isValidPlaneHit_whenTrackableIsPlaneInPolygonAndTracking_returnsTrue() {
        val result = PlaneHitFilter.isValidPlaneHit(
            isTrackablePlane = true,
            isPoseInPolygon = true,
            isTracking = true,
        )
        assertTrue(result)
    }

    @Test
    fun isValidPlaneHit_whenTrackableIsNotPlane_returnsFalse() {
        // ADR-0003: Rejects Feature Points and Instant Placement Points
        val result = PlaneHitFilter.isValidPlaneHit(
            isTrackablePlane = false,
            isPoseInPolygon = true,
            isTracking = true,
        )
        assertFalse(result)
    }

    @Test
    fun isValidPlaneHit_whenPoseIsOutsidePolygon_returnsFalse() {
        // ADR-0003: Must be inside detected plane boundary
        val result = PlaneHitFilter.isValidPlaneHit(
            isTrackablePlane = true,
            isPoseInPolygon = false,
            isTracking = true,
        )
        assertFalse(result)
    }

    @Test
    fun isValidPlaneHit_whenPlaneIsNotTracking_returnsFalse() {
        val result = PlaneHitFilter.isValidPlaneHit(
            isTrackablePlane = true,
            isPoseInPolygon = true,
            isTracking = false,
        )
        assertFalse(result)
    }
}

package com.openarruler.core.ar.debug

import com.openarruler.core.ar.ViewportSize
import com.openarruler.core.domain.Distance
import com.openarruler.core.domain.PolylineMeasurement
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VirtualArSessionDriverTest {

    @Test
    fun initialState_withoutVirtualPlanes_isSearchingWithNoHit() {
        val driver = VirtualArSessionDriver()

        assertEquals(TrackingState.SEARCHING, driver.trackingState.value)
        assertNull(driver.currentHitResult.value)
        assertNull(driver.hitTest(0.5f, 0.5f))
    }

    @Test
    fun spawnHorizontalPlane_transitionsToReadyAndReticleCapturesPlane() {
        val driver = VirtualArSessionDriver()

        driver.spawnHorizontalPlane()

        assertEquals(TrackingState.READY, driver.trackingState.value)
        val hit = driver.currentHitResult.value
        assertNotNull("Expected reticle to hit spawned horizontal virtual plane", hit)
        assertTrue(hit!!.isPlaneTracked)
        assertEquals(0f, hit.hitPosition.y, 0.001f)
        assertEquals(hit, driver.hitTest(0.5f, 0.5f))
    }

    @Test
    fun spawnVerticalPlane_transitionsToReadyAndReticleCapturesVerticalPlane() {
        val driver = VirtualArSessionDriver()

        driver.spawnVerticalPlane()

        assertEquals(TrackingState.READY, driver.trackingState.value)
        val hit = driver.currentHitResult.value
        assertNotNull("Expected reticle to hit spawned vertical virtual plane", hit)
        assertTrue(hit!!.isPlaneTracked)
        assertEquals(-1.5f, hit.hitPosition.z, 0.001f)
    }

    @Test
    fun aimingAwayFromVirtualPlane_returnsNullHitWhileKeepingTrackingReady() {
        val driver = VirtualArSessionDriver()
        driver.spawnHorizontalPlane()

        // Aim upward into empty space above the horizontal plane
        driver.rotateCamera(deltaPitchDegrees = 80f)

        assertEquals(TrackingState.READY, driver.trackingState.value)
        assertNull(driver.currentHitResult.value)
        assertNull(driver.hitTest(0.5f, 0.5f))
    }

    @Test
    fun clearPlanes_returnsToSearchingAndClearsCurrentHit() {
        val driver = VirtualArSessionDriver()
        driver.spawnHorizontalPlane()
        assertNotNull(driver.currentHitResult.value)

        driver.clearPlanes()

        assertEquals(TrackingState.SEARCHING, driver.trackingState.value)
        assertNull(driver.currentHitResult.value)
    }

    @Test
    fun moveCamera_shiftsHitPositionByExactWorldDelta() {
        val driver = VirtualArSessionDriver()
        driver.spawnHorizontalPlane()
        val firstHit = driver.currentHitResult.value!!.hitPosition

        driver.moveCamera(dx = 0.5f)
        val secondHit = driver.currentHitResult.value!!.hitPosition

        val measured = Distance.fromMeters(firstHit.distanceTo(secondHit))
        assertEquals(50.0f, measured.inCentimeters, 0.05f)
    }

    @Test
    fun projectToScreen_projectsCurrentHitToCenterAndShiftsAnchorWhenCameraMoves() {
        val driver = VirtualArSessionDriver()
        driver.spawnHorizontalPlane()
        val viewport = ViewportSize(width = 1000, height = 2000)
        val anchorPos = driver.currentHitResult.value!!.hitPosition

        val centered = driver.projectToScreen(anchorPos, viewport)
        assertNotNull(centered)
        assertEquals(500f, centered!!.x, 0.5f)
        assertEquals(1000f, centered.y, 0.5f)

        // Move camera right (+X); the anchored world point should move left on screen
        driver.moveCamera(dx = 0.3f)
        val shifted = driver.projectToScreen(anchorPos, viewport)
        assertNotNull(shifted)
        assertTrue("Expected anchor to shift left on screen", shifted!!.x < 500f)

        // Point behind the camera cannot be projected
        val behindCamera = Vector3D(0f, 1.2f, 5.0f)
        assertNull(driver.projectToScreen(behindCamera, viewport))
    }

    @Test
    fun setTrackingLostSimulated_transitionsToLostAndRecoversToReady() {
        val driver = VirtualArSessionDriver()
        driver.spawnHorizontalPlane()
        assertEquals(TrackingState.READY, driver.trackingState.value)

        driver.setTrackingLostSimulated(true)
        assertEquals(TrackingState.LOST, driver.trackingState.value)
        assertNull(driver.currentHitResult.value)
        assertNull(driver.hitTest(0.5f, 0.5f))
        assertTrue(driver.driverState.value.isTrackingLostSimulated)

        driver.setTrackingLostSimulated(false)
        assertEquals(TrackingState.READY, driver.trackingState.value)
        assertNotNull(driver.currentHitResult.value)
        assertFalse(driver.driverState.value.isTrackingLostSimulated)
    }

    @Test
    fun loadScenario_twoPointHorizontal_stepsThrough50cmMeasurement() {
        val driver = VirtualArSessionDriver()

        driver.loadScenario(VirtualArScenarioId.TWO_POINT_HORIZONTAL)
        assertEquals(VirtualArScenarioId.TWO_POINT_HORIZONTAL, driver.driverState.value.activeScenario)
        assertEquals(0, driver.driverState.value.currentWaypointIndex)
        assertEquals(2, driver.driverState.value.totalWaypoints)

        val firstHit = driver.currentHitResult.value!!.hitPosition
        assertTrue(driver.stepScenarioForward())
        assertEquals(1, driver.driverState.value.currentWaypointIndex)
        val secondHit = driver.currentHitResult.value!!.hitPosition

        assertFalse(driver.stepScenarioForward())
        val distance = Distance.fromMeters(firstHit.distanceTo(secondHit))
        assertEquals(50.0f, distance.inCentimeters, 0.05f)
    }

    @Test
    fun loadScenario_polylineLShape_stepsThrough100cmPolylineAndSupportsBackwardStep() {
        val driver = VirtualArSessionDriver()
        driver.loadScenario(VirtualArScenarioId.POLYLINE_L_SHAPE)

        var measurement = PolylineMeasurement.EMPTY
        measurement = measurement.appendAnchor(driver.currentHitResult.value!!.hitPosition)

        assertTrue(driver.stepScenarioForward())
        measurement = measurement.appendAnchor(driver.currentHitResult.value!!.hitPosition)

        assertTrue(driver.stepScenarioForward())
        measurement = measurement.appendAnchor(driver.currentHitResult.value!!.hitPosition)

        assertEquals(2, measurement.segments.size)
        assertEquals(60.0f, measurement.segments[0].distance.inCentimeters, 0.05f)
        assertEquals(40.0f, measurement.segments[1].distance.inCentimeters, 0.05f)
        assertEquals(100.0f, measurement.totalDistance.inCentimeters, 0.1f)

        assertTrue(driver.stepScenarioBackward())
        assertEquals(1, driver.driverState.value.currentWaypointIndex)
    }

    @Test
    fun loadScenario_verticalWall_stepsThrough80cmVerticalMeasurement() {
        val driver = VirtualArSessionDriver()
        driver.loadScenario(VirtualArScenarioId.VERTICAL_WALL)

        val firstHit = driver.currentHitResult.value!!.hitPosition
        assertEquals(-1.5f, firstHit.z, 0.001f)

        assertTrue(driver.stepScenarioForward())
        val secondHit = driver.currentHitResult.value!!.hitPosition
        assertEquals(-1.5f, secondHit.z, 0.001f)

        val distance = Distance.fromMeters(firstHit.distanceTo(secondHit))
        assertEquals(80.0f, distance.inCentimeters, 0.05f)
    }

    @Test
    fun reset_restoresInitialStateAndClearsScenarioAndPlanes() {
        val driver = VirtualArSessionDriver()
        driver.loadScenario(VirtualArScenarioId.POLYLINE_L_SHAPE)
        driver.setTrackingLostSimulated(true)

        driver.reset()

        val state = driver.driverState.value
        assertEquals(TrackingState.SEARCHING, driver.trackingState.value)
        assertNull(driver.currentHitResult.value)
        assertTrue(state.planes.isEmpty())
        assertNull(state.activeScenario)
        assertFalse(state.isTrackingLostSimulated)
        assertEquals(VirtualCameraPose(), state.cameraPose)
    }

    @Test
    fun spawnHorizontalAfterVertical_reaimsSymmetricallyToHorizontalPlane() {
        val driver = VirtualArSessionDriver()
        driver.spawnVerticalPlane()
        assertEquals(-1.5f, driver.currentHitResult.value!!.hitPosition.z, 0.001f)

        driver.spawnHorizontalPlane()
        val hit = driver.currentHitResult.value
        assertNotNull(hit)
        assertEquals(0f, hit!!.hitPosition.y, 0.001f)
    }

    @Test
    fun spawnPlane_whenCameraCoincidesWithPlaneCenter_doesNotCrashAndCapturesPlane() {
        val plane = VirtualPlane.horizontal()
        val driver = VirtualArSessionDriver(
            initialCameraPose = VirtualCameraPose(position = plane.center),
        )

        driver.spawnHorizontalPlane(plane)

        assertEquals(TrackingState.READY, driver.trackingState.value)
        val hit = driver.currentHitResult.value
        assertNotNull(hit)
        assertEquals(0f, hit!!.hitPosition.y, 0.001f)
    }

    @Test
    fun projectSegmentToScreen_clipsPartiallyBehindCameraEdgesInsteadOfDroppingWholePlane() {
        val driver = VirtualArSessionDriver()
        driver.spawnHorizontalPlane()
        val viewport = ViewportSize(width = 1000, height = 2000)

        // Segment from in front of camera to behind camera should still project via near-plane clipping
        val projected = driver.projectSegmentToScreen(
            start = Vector3D(0f, 0f, -1.5f),
            end = Vector3D(0f, 0f, 2.0f),
            viewport = viewport,
        )
        assertNotNull(projected)
        assertEquals(4, VirtualPlane.horizontal().corners().size)
    }
}

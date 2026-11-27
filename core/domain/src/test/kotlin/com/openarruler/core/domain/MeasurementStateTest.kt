package com.openarruler.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MeasurementStateTest {

    @Test
    fun `idle state allows placing start anchor and has no preview or accumulated distance`() {
        val state: MeasurementState = MeasurementState.Idle

        assertTrue(state.anchors.isEmpty())
        assertTrue(state.segments.isEmpty())
        assertEquals(0.0f, state.totalDistance.inMeters, 1e-4f)
        assertNull(state.latestAnchor)
        assertTrue(state.canPlaceAnchor)
        assertFalse(state.isMeasuring)
        assertNull(state.previewDistanceTo(Vector3D(0.3f, 0.4f, -1.0f)))
        assertEquals(0.0f, state.totalDistanceWithPreview(Vector3D(0.3f, 0.4f, -1.0f)).inMeters, 1e-4f)
    }

    @Test
    fun `placing start anchor transitions from idle to measuring`() {
        val startPosition = Vector3D(0.0f, 0.0f, -1.0f)
        val next = MeasurementState.Idle.placeAnchor(startPosition)

        val measuring = assertInstanceOf(MeasurementState.Measuring::class.java, next)
        assertEquals(1, measuring.anchors.size)
        assertEquals("anchor-1", measuring.latestAnchor?.id)
        assertEquals(startPosition, measuring.latestAnchor?.position)
        assertTrue(measuring.segments.isEmpty())
        assertEquals(0.0f, measuring.totalDistance.inMeters, 1e-4f)
        assertTrue(measuring.isMeasuring)
        assertTrue(measuring.canPlaceAnchor)
    }

    @Test
    fun `measuring state calculates preview distance only when target position is present`() {
        val measuring = MeasurementState.Idle.placeAnchor(Vector3D(0.0f, 0.0f, -1.0f))

        val preview = measuring.previewDistanceTo(Vector3D(0.3f, 0.4f, -1.0f))
        assertEquals(50.0f, preview!!.inCentimeters, 1e-4f)
        assertEquals(50.0f, measuring.totalDistanceWithPreview(Vector3D(0.3f, 0.4f, -1.0f)).inCentimeters, 1e-4f)
        assertNull(measuring.previewDistanceTo(null))
        assertEquals(0.0f, measuring.totalDistanceWithPreview(null).inMeters, 1e-4f)
    }

    @Test
    fun `placing second anchor confirms ruler segment and continues measuring from latest anchor`() {
        val p1 = Vector3D(0.0f, 0.0f, -1.0f)
        val p2 = Vector3D(0.3f, 0.4f, -1.0f) // +50cm
        val p3Target = Vector3D(0.3f, 0.4f, -1.3f) // +30cm from p2

        val afterSecond = assertInstanceOf(
            MeasurementState.Measuring::class.java,
            MeasurementState.Idle.placeAnchor(p1).placeAnchor(p2),
        )

        assertEquals(2, afterSecond.anchors.size)
        assertEquals(1, afterSecond.segments.size)
        assertEquals("anchor-2", afterSecond.latestAnchor?.id)
        assertEquals(50.0f, afterSecond.totalDistance.inCentimeters, 1e-4f)
        assertTrue(afterSecond.isMeasuring)
        assertTrue(afterSecond.canPlaceAnchor)
        assertEquals(30.0f, afterSecond.previewDistanceTo(p3Target)!!.inCentimeters, 1e-4f)
        assertEquals(80.0f, afterSecond.totalDistanceWithPreview(p3Target).inCentimeters, 1e-4f)
        assertEquals(50.0f, afterSecond.totalDistanceWithPreview(null).inCentimeters, 1e-4f)
    }

    @Test
    fun `placing third and subsequent anchors builds polyline measurement and accumulates distance`() {
        val p1 = Vector3D(0.0f, 0.0f, -1.0f)
        val p2 = Vector3D(0.3f, 0.4f, -1.0f) // +50cm
        val p3 = Vector3D(0.3f, 0.4f, -1.3f) // +30cm
        val p4 = Vector3D(0.3f, 0.8f, -1.3f) // +40cm
        val previewTarget = Vector3D(0.6f, 0.8f, -1.3f) // +30cm

        val polylineState = assertInstanceOf(
            MeasurementState.Measuring::class.java,
            MeasurementState.Idle
                .placeAnchor(p1)
                .placeAnchor(p2)
                .placeAnchor(p3)
                .placeAnchor(p4),
        )

        assertEquals(4, polylineState.anchors.size)
        assertEquals(3, polylineState.segments.size)
        assertEquals("anchor-4", polylineState.latestAnchor?.id)
        assertEquals(50.0f, polylineState.segments[0].distance.inCentimeters, 1e-4f)
        assertEquals(30.0f, polylineState.segments[1].distance.inCentimeters, 1e-4f)
        assertEquals(40.0f, polylineState.segments[2].distance.inCentimeters, 1e-4f)
        assertEquals(120.0f, polylineState.totalDistance.inCentimeters, 1e-4f)
        assertEquals(30.0f, polylineState.previewDistanceTo(previewTarget)!!.inCentimeters, 1e-4f)
        assertEquals(150.0f, polylineState.totalDistanceWithPreview(previewTarget).inCentimeters, 1e-4f)
    }

    @Test
    fun `measuring state rejects empty polyline measurement`() {
        assertThrows(IllegalArgumentException::class.java) {
            MeasurementState.Measuring(PolylineMeasurement.EMPTY)
        }
    }

    @Test
    fun `idle state disables undo and returns idle on undo`() {
        val state: MeasurementState = MeasurementState.Idle

        assertFalse(state.canUndo)
        assertEquals(MeasurementState.Idle, state.undo())
    }

    @Test
    fun `undo removes latest anchor and reconnects preview segment to previous anchor`() {
        val p1 = Vector3D(0.0f, 0.0f, -1.0f)
        val p2 = Vector3D(0.3f, 0.4f, -1.0f) // +50 cm
        val p3 = Vector3D(0.3f, 0.4f, -1.3f) // +30 cm
        val reticleTarget = Vector3D(0.3f, 0.8f, -1.0f) // 40 cm from p2
        val replacedP3 = Vector3D(0.3f, 0.8f, -1.0f) // 40 cm from p2

        val measuring = MeasurementState.Idle
            .placeAnchor(p1)
            .placeAnchor(p2)
            .placeAnchor(p3)

        assertTrue(measuring.canUndo)

        // Undo 3rd anchor -> 2 anchors, 1 segment (50 cm), preview reconnects to p2
        val afterFirstUndo = assertInstanceOf(MeasurementState.Measuring::class.java, measuring.undo())
        assertEquals(2, afterFirstUndo.anchors.size)
        assertEquals(1, afterFirstUndo.segments.size)
        assertEquals("anchor-2", afterFirstUndo.latestAnchor?.id)
        assertEquals(p2, afterFirstUndo.latestAnchor?.position)
        assertEquals(50.0f, afterFirstUndo.totalDistance.inCentimeters, 1e-4f)
        assertEquals(40.0f, afterFirstUndo.previewDistanceTo(reticleTarget)!!.inCentimeters, 1e-4f)
        assertEquals(90.0f, afterFirstUndo.totalDistanceWithPreview(reticleTarget).inCentimeters, 1e-4f)
        assertTrue(afterFirstUndo.canUndo)

        // Re-placing anchor after undo creates a new segment from p2
        val rePlaced = assertInstanceOf(MeasurementState.Measuring::class.java, afterFirstUndo.placeAnchor(replacedP3))
        assertEquals(3, rePlaced.anchors.size)
        assertEquals(2, rePlaced.segments.size)
        assertEquals("anchor-3", rePlaced.latestAnchor?.id)
        assertEquals(40.0f, rePlaced.segments[1].distance.inCentimeters, 1e-4f)
        assertEquals(90.0f, rePlaced.totalDistance.inCentimeters, 1e-4f)

        // Undo back to 1 anchor -> 0 segments, preview reconnects to p1
        val singleAnchorState = assertInstanceOf(MeasurementState.Measuring::class.java, afterFirstUndo.undo())
        assertEquals(1, singleAnchorState.anchors.size)
        assertTrue(singleAnchorState.segments.isEmpty())
        assertEquals("anchor-1", singleAnchorState.latestAnchor?.id)
        assertEquals(0.0f, singleAnchorState.totalDistance.inMeters, 1e-4f)
        assertEquals(50.0f, singleAnchorState.previewDistanceTo(p2)!!.inCentimeters, 1e-4f)
        assertTrue(singleAnchorState.canUndo)

        // Undo last remaining anchor -> transitions to Idle and disables undo
        val backToIdle = singleAnchorState.undo()
        assertEquals(MeasurementState.Idle, backToIdle)
        assertFalse(backToIdle.canUndo)
        assertFalse(backToIdle.isMeasuring)
        assertNull(backToIdle.latestAnchor)
        assertNull(backToIdle.previewDistanceTo(p2))
    }

    @Test
    fun `clear removes all anchors and segments and resets to idle state`() {
        val idle: MeasurementState = MeasurementState.Idle
        assertFalse(idle.canClear)
        assertEquals(MeasurementState.Idle, idle.clear())

        val measuring = MeasurementState.Idle
            .placeAnchor(Vector3D(0.0f, 0.0f, -1.0f))
            .placeAnchor(Vector3D(0.3f, 0.4f, -1.0f))
            .placeAnchor(Vector3D(0.3f, 0.4f, -1.3f))

        assertTrue(measuring.canClear)

        val cleared = measuring.clear()
        assertEquals(MeasurementState.Idle, cleared)
        assertTrue(cleared.anchors.isEmpty())
        assertTrue(cleared.segments.isEmpty())
        assertEquals(0.0f, cleared.totalDistance.inMeters, 1e-4f)
        assertNull(cleared.latestAnchor)
        assertFalse(cleared.isMeasuring)
        assertFalse(cleared.canUndo)
        assertFalse(cleared.canClear)
        assertTrue(cleared.canPlaceAnchor)
    }

    @Test
    fun `tracking loss suspends measuring state while preserving anchors and blocking mutations`() {
        val p1 = Vector3D(0.0f, 0.0f, -1.0f)
        val p2 = Vector3D(0.3f, 0.4f, -1.0f) // 50 cm
        val previewTarget = Vector3D(0.3f, 0.4f, -1.3f)

        val measuring = MeasurementState.Idle
            .placeAnchor(p1)
            .placeAnchor(p2)

        assertFalse(measuring.isSuspended)

        val suspended = assertInstanceOf(
            MeasurementState.Suspended::class.java,
            measuring.onTrackingStateChanged(TrackingState.LOST),
        )

        assertTrue(suspended.isSuspended)
        assertFalse(suspended.canPlaceAnchor)
        assertFalse(suspended.canUndo)
        assertFalse(suspended.canClear)
        assertEquals(2, suspended.anchors.size)
        assertEquals(1, suspended.segments.size)
        assertEquals(50.0f, suspended.totalDistance.inCentimeters, 1e-4f)
        assertEquals("anchor-2", suspended.latestAnchor?.id)
        assertNull(suspended.previewDistanceTo(previewTarget))
        assertEquals(50.0f, suspended.totalDistanceWithPreview(previewTarget).inCentimeters, 1e-4f)

        // Mutations are blocked while suspended
        assertEquals(suspended, suspended.placeAnchor(previewTarget))
        assertEquals(suspended, suspended.undo())
        assertEquals(suspended, suspended.clear())
    }

    @Test
    fun `tracking recovery restores measuring state automatically with preserved anchors`() {
        val p1 = Vector3D(0.0f, 0.0f, -1.0f)
        val p2 = Vector3D(0.3f, 0.4f, -1.0f) // 50 cm
        val p3 = Vector3D(0.3f, 0.4f, -1.3f) // +30 cm

        val measuring = MeasurementState.Idle
            .placeAnchor(p1)
            .placeAnchor(p2)

        val suspended = measuring.onTrackingStateChanged(TrackingState.LOST)
        val resumed = assertInstanceOf(
            MeasurementState.Measuring::class.java,
            suspended.onTrackingStateChanged(TrackingState.READY),
        )

        assertFalse(resumed.isSuspended)
        assertTrue(resumed.isMeasuring)
        assertTrue(resumed.canPlaceAnchor)
        assertTrue(resumed.canUndo)
        assertTrue(resumed.canClear)
        assertEquals(2, resumed.anchors.size)
        assertEquals(1, resumed.segments.size)
        assertEquals(50.0f, resumed.totalDistance.inCentimeters, 1e-4f)
        assertEquals(30.0f, resumed.previewDistanceTo(p3)!!.inCentimeters, 1e-4f)

        // Measurement can continue normally after recovery
        val continued = assertInstanceOf(MeasurementState.Measuring::class.java, resumed.placeAnchor(p3))
        assertEquals(3, continued.anchors.size)
        assertEquals(80.0f, continued.totalDistance.inCentimeters, 1e-4f)
    }

    @Test
    fun `tracking loss from idle suspends and restores to idle on recovery`() {
        val suspended = assertInstanceOf(
            MeasurementState.Suspended::class.java,
            MeasurementState.Idle.onTrackingStateChanged(TrackingState.LOST),
        )

        assertTrue(suspended.isSuspended)
        assertFalse(suspended.isMeasuring)
        assertFalse(suspended.canPlaceAnchor)
        assertTrue(suspended.anchors.isEmpty())

        val recoveredViaSearching = suspended.onTrackingStateChanged(TrackingState.SEARCHING)
        assertEquals(MeasurementState.Idle, recoveredViaSearching)

        val recoveredViaReady = suspended.onTrackingStateChanged(TrackingState.READY)
        assertEquals(MeasurementState.Idle, recoveredViaReady)
    }

    @Test
    fun `searching state preserves measuring state without entering suspended`() {
        val p1 = Vector3D(0.0f, 0.0f, -1.0f)
        val measuring = MeasurementState.Idle.placeAnchor(p1)

        val whileSearching = assertInstanceOf(
            MeasurementState.Measuring::class.java,
            measuring.onTrackingStateChanged(TrackingState.SEARCHING),
        )

        assertFalse(whileSearching.isSuspended)
        assertEquals(1, whileSearching.anchors.size)
        assertEquals(p1, whileSearching.anchors.first().position)
    }

    @Test
    fun `suspended state remains protected while tracking state is uninitialized`() {
        val p1 = Vector3D(0.0f, 0.0f, -1.0f)
        val suspended = MeasurementState.Idle
            .placeAnchor(p1)
            .onTrackingStateChanged(TrackingState.LOST)

        val stillSuspended = assertInstanceOf(
            MeasurementState.Suspended::class.java,
            suspended.onTrackingStateChanged(TrackingState.UNINITIALIZED),
        )

        assertTrue(stillSuspended.isSuspended)
        assertFalse(stillSuspended.canPlaceAnchor)
        assertFalse(stillSuspended.canUndo)
        assertFalse(stillSuspended.canClear)
        assertEquals(1, stillSuspended.anchors.size)
    }
}

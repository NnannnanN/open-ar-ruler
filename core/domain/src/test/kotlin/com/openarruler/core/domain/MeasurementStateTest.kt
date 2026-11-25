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
        assertFalse(measuring.measurement.isPolyline)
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

        assertTrue(polylineState.measurement.isPolyline)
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
}

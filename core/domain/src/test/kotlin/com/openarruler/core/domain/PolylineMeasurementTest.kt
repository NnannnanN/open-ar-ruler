package com.openarruler.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PolylineMeasurementTest {

    @Test
    fun `empty polyline measurement has no anchors segments or distance`() {
        val measurement = PolylineMeasurement.EMPTY

        assertTrue(measurement.anchors.isEmpty())
        assertTrue(measurement.segments.isEmpty())
        assertEquals(0.0f, measurement.totalDistance.inMeters, 1e-4f)
        assertNull(measurement.latestAnchor)
    }

    @Test
    fun `single anchor forms no ruler segments and zero accumulated distance`() {
        val p1 = Vector3D(0.0f, 0.0f, -1.0f)
        val measurement = PolylineMeasurement.EMPTY.appendAnchor(p1)

        assertEquals(1, measurement.anchors.size)
        assertEquals(Anchor(id = "anchor-1", position = p1), measurement.latestAnchor)
        assertTrue(measurement.segments.isEmpty())
        assertEquals(0.0f, measurement.totalDistance.inMeters, 1e-4f)
    }

    @Test
    fun `two anchors form a single ruler segment with its distance`() {
        val p1 = Vector3D(0.0f, 0.0f, -1.0f)
        val p2 = Vector3D(0.3f, 0.4f, -1.0f)

        val measurement = PolylineMeasurement.EMPTY
            .appendAnchor(p1)
            .appendAnchor(p2)

        assertEquals(2, measurement.anchors.size)
        assertEquals(1, measurement.segments.size)
        assertEquals(Anchor(id = "anchor-2", position = p2), measurement.latestAnchor)
        assertEquals(50.0f, measurement.totalDistance.inCentimeters, 1e-4f)
    }

    @Test
    fun `three or more anchors form connected 3D ruler segments and accumulate total distance`() {
        val p1 = Vector3D(0.0f, 0.0f, 0.0f)
        val p2 = Vector3D(0.3f, 0.4f, 0.0f) // +0.5m (50cm)
        val p3 = Vector3D(0.3f, 0.4f, -1.2f) // +1.2m (120cm)
        val p4 = Vector3D(0.6f, 0.8f, -1.2f) // +0.5m (50cm)

        val measurement = PolylineMeasurement.EMPTY
            .appendAnchor(p1)
            .appendAnchor(p2)
            .appendAnchor(p3)
            .appendAnchor(p4)

        assertEquals(4, measurement.anchors.size)
        assertEquals(3, measurement.segments.size)
        assertEquals("anchor-4", measurement.latestAnchor?.id)

        assertEquals(50.0f, measurement.segments[0].distance.inCentimeters, 1e-4f)
        assertEquals(120.0f, measurement.segments[1].distance.inCentimeters, 1e-4f)
        assertEquals(50.0f, measurement.segments[2].distance.inCentimeters, 1e-4f)
        assertEquals(220.0f, measurement.totalDistance.inCentimeters, 1e-4f)
        assertEquals(2.2f, measurement.totalDistance.inMeters, 1e-4f)
    }

    @Test
    fun `preview distance is measured from latest anchor and added to total distance with preview`() {
        val measurement = PolylineMeasurement.EMPTY
            .appendAnchor(Vector3D(0.0f, 0.0f, 0.0f))
            .appendAnchor(Vector3D(0.3f, 0.4f, 0.0f)) // confirmed 50 cm

        val reticleTarget = Vector3D(0.3f, 0.4f, -0.3f) // 30 cm from anchor-2

        assertNull(PolylineMeasurement.EMPTY.previewDistanceTo(reticleTarget))
        assertEquals(0.0f, PolylineMeasurement.EMPTY.totalDistanceWithPreview(reticleTarget).inMeters, 1e-4f)

        val preview = measurement.previewDistanceTo(reticleTarget)
        assertEquals(30.0f, preview!!.inCentimeters, 1e-4f)
        assertEquals(80.0f, measurement.totalDistanceWithPreview(reticleTarget).inCentimeters, 1e-4f)

        // When reticle is off-plane (null target), totalDistanceWithPreview falls back to confirmed total
        assertNull(measurement.previewDistanceTo(null))
        assertEquals(50.0f, measurement.totalDistanceWithPreview(null).inCentimeters, 1e-4f)
    }

    @Test
    fun `removing last anchor drops latest anchor and its connected ruler segment`() {
        val p1 = Vector3D(0.0f, 0.0f, 0.0f)
        val p2 = Vector3D(0.3f, 0.4f, 0.0f) // 50 cm
        val p3 = Vector3D(0.3f, 0.4f, -0.3f) // 30 cm
        val reticleTarget = Vector3D(0.3f, 0.8f, 0.0f) // 40 cm from p2

        val measurement = PolylineMeasurement.EMPTY
            .appendAnchor(p1)
            .appendAnchor(p2)
            .appendAnchor(p3)

        val afterFirstRemove = measurement.removeLastAnchor()
        assertEquals(2, afterFirstRemove.anchors.size)
        assertEquals(1, afterFirstRemove.segments.size)
        assertEquals(Anchor(id = "anchor-2", position = p2), afterFirstRemove.latestAnchor)
        assertEquals(50.0f, afterFirstRemove.totalDistance.inCentimeters, 1e-4f)
        assertEquals(40.0f, afterFirstRemove.previewDistanceTo(reticleTarget)!!.inCentimeters, 1e-4f)
        assertEquals(90.0f, afterFirstRemove.totalDistanceWithPreview(reticleTarget).inCentimeters, 1e-4f)

        val afterSecondRemove = afterFirstRemove.removeLastAnchor()
        assertEquals(1, afterSecondRemove.anchors.size)
        assertTrue(afterSecondRemove.segments.isEmpty())
        assertEquals(Anchor(id = "anchor-1", position = p1), afterSecondRemove.latestAnchor)
        assertEquals(0.0f, afterSecondRemove.totalDistance.inMeters, 1e-4f)

        val afterThirdRemove = afterSecondRemove.removeLastAnchor()
        assertEquals(PolylineMeasurement.EMPTY, afterThirdRemove)
        assertEquals(PolylineMeasurement.EMPTY, afterThirdRemove.removeLastAnchor())
    }
}

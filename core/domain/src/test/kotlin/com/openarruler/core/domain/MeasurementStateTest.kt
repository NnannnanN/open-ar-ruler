package com.openarruler.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MeasurementStateTest {

    @Test
    fun `idle state allows placing start anchor and has no preview distance`() {
        val state: MeasurementState = MeasurementState.Idle

        assertTrue(state.anchors.isEmpty())
        assertTrue(state.segments.isEmpty())
        assertTrue(state.canPlaceAnchor)
        assertFalse(state.isMeasuring)
        assertNull(state.previewDistanceTo(Vector3D(0.3f, 0.4f, -1.0f)))
    }

    @Test
    fun `placing start anchor transitions from idle to measuring`() {
        val startPosition = Vector3D(0.0f, 0.0f, -1.0f)
        val next = MeasurementState.Idle.placeAnchor(startPosition)

        val measuring = assertInstanceOf(MeasurementState.Measuring::class.java, next)
        assertEquals(1, measuring.anchors.size)
        assertEquals("anchor-1", measuring.startAnchor.id)
        assertEquals(startPosition, measuring.startAnchor.position)
        assertTrue(measuring.segments.isEmpty())
        assertTrue(measuring.isMeasuring)
        assertTrue(measuring.canPlaceAnchor)
    }

    @Test
    fun `measuring state calculates preview distance only when target position is present`() {
        val measuring = MeasurementState.Idle.placeAnchor(Vector3D(0.0f, 0.0f, -1.0f))

        val preview = measuring.previewDistanceTo(Vector3D(0.3f, 0.4f, -1.0f))
        assertEquals(50.0f, preview!!.inCentimeters, 1e-4f)
        assertNull(measuring.previewDistanceTo(null))
    }

    @Test
    fun `placing end anchor transitions from measuring to completed with confirmed ruler segment`() {
        val startPosition = Vector3D(0.0f, 0.0f, -1.0f)
        val endPosition = Vector3D(0.3f, 0.4f, -1.0f)

        val completed = assertInstanceOf(
            MeasurementState.Completed::class.java,
            MeasurementState.Idle.placeAnchor(startPosition).placeAnchor(endPosition),
        )

        assertEquals(2, completed.anchors.size)
        assertEquals(1, completed.segments.size)
        assertEquals(50.0f, completed.segment.distance.inCentimeters, 1e-4f)
        assertFalse(completed.isMeasuring)
        assertFalse(completed.canPlaceAnchor)
        assertNull(completed.previewDistanceTo(Vector3D(1.0f, 1.0f, -1.0f)))
    }

    @Test
    fun `completed state ignores additional anchor placements`() {
        val completed = MeasurementState.Idle
            .placeAnchor(Vector3D(0.0f, 0.0f, -1.0f))
            .placeAnchor(Vector3D(0.3f, 0.4f, -1.0f))

        val afterExtraTap = completed.placeAnchor(Vector3D(1.0f, 0.0f, -1.0f))

        assertEquals(completed, afterExtraTap)
    }
}

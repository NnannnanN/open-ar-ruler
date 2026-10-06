package com.openarruler.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RulerSegmentTest {

    @Test
    fun `calculates euclidean distance between start and end anchors`() {
        val start = Anchor(id = "anchor-1", position = Vector3D(0.0f, 0.0f, 0.0f))
        val end = Anchor(id = "anchor-2", position = Vector3D(0.3f, 0.4f, 0.0f))
        val segment = RulerSegment(start = start, end = end)

        // sqrt(0.3^2 + 0.4^2) = 0.5m = 50cm
        assertEquals(0.5f, segment.distance.inMeters, 1e-4f)
        assertEquals(50.0f, segment.distance.inCentimeters, 1e-4f)
    }

    @Test
    fun `calculates midpoint position between start and end anchors`() {
        val start = Anchor(id = "anchor-1", position = Vector3D(1.0f, 2.0f, 3.0f))
        val end = Anchor(id = "anchor-2", position = Vector3D(3.0f, 6.0f, 5.0f))
        val segment = RulerSegment(start = start, end = end)

        assertEquals(Vector3D(2.0f, 4.0f, 4.0f), segment.midpoint)
    }
}

package com.openarruler.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class Vector3DTest {

    @Test
    fun `distance between identical points is zero`() {
        val point = Vector3D(1.0f, 2.0f, 3.0f)
        assertEquals(0.0f, point.distanceTo(point), 1e-5f)
    }

    @Test
    fun `computes 3D Euclidean distance correctly`() {
        val p1 = Vector3D(0.0f, 0.0f, 0.0f)
        val p2 = Vector3D(1.0f, 2.0f, 2.0f)
        // sqrt(1^2 + 2^2 + 2^2) = sqrt(9) = 3
        assertEquals(3.0f, p1.distanceTo(p2), 1e-5f)
    }

    @Test
    fun `vector subtraction and addition work correctly`() {
        val a = Vector3D(1.0f, 2.0f, 3.0f)
        val b = Vector3D(4.0f, 5.0f, 6.0f)
        val sum = a + b
        val diff = b - a

        assertEquals(Vector3D(5.0f, 7.0f, 9.0f), sum)
        assertEquals(Vector3D(3.0f, 3.0f, 3.0f), diff)
    }

    @Test
    fun `computes 3D midpoint correctly`() {
        val a = Vector3D(1.0f, 2.0f, 3.0f)
        val b = Vector3D(3.0f, 6.0f, 5.0f)

        assertEquals(Vector3D(2.0f, 4.0f, 4.0f), a.midpointTo(b))
    }
}

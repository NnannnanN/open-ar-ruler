package com.openarruler.core.ar

import com.openarruler.core.domain.Vector3D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.tan

class ArCoreCameraMathTest {

    private val viewport = ViewportSize(width = 1080, height = 2400)

    @Test
    fun projectWorldToScreen_pointDirectlyAhead_projectsToViewportCenter() {
        val view = identityMatrix()
        val projection = perspectiveMatrix(
            verticalFovDegrees = 60f,
            aspect = viewport.width.toFloat() / viewport.height.toFloat(),
            near = 0.05f,
            far = 100f,
        )

        val projected = ArCoreCameraMath.projectWorldToScreen(
            worldPosition = Vector3D(0f, 0f, -2f),
            viewMatrix = view,
            projectionMatrix = projection,
            viewport = viewport,
        )

        assertNotNull(projected)
        assertEquals(540f, projected!!.x, 0.5f)
        assertEquals(1200f, projected.y, 0.5f)
    }

    @Test
    fun projectWorldToScreen_rightAndUpPoint_projectsToTopRightQuadrant() {
        val view = identityMatrix()
        val projection = perspectiveMatrix(
            verticalFovDegrees = 60f,
            aspect = viewport.width.toFloat() / viewport.height.toFloat(),
            near = 0.05f,
            far = 100f,
        )

        val projected = ArCoreCameraMath.projectWorldToScreen(
            worldPosition = Vector3D(0.25f, 0.5f, -2f),
            viewMatrix = view,
            projectionMatrix = projection,
            viewport = viewport,
        )

        assertNotNull(projected)
        assertTrue("Expected x > center, got ${projected!!.x}", projected.x > viewport.width / 2f)
        assertTrue("Expected y < center (Android top-down Y), got ${projected.y}", projected.y < viewport.height / 2f)
    }

    @Test
    fun projectWorldToScreen_pointBehindCamera_returnsNull() {
        val view = identityMatrix()
        val projection = perspectiveMatrix(
            verticalFovDegrees = 60f,
            aspect = viewport.width.toFloat() / viewport.height.toFloat(),
            near = 0.05f,
            far = 100f,
        )

        val projected = ArCoreCameraMath.projectWorldToScreen(
            worldPosition = Vector3D(0f, 0f, 1.5f),
            viewMatrix = view,
            projectionMatrix = projection,
            viewport = viewport,
        )

        assertNull(projected)
    }

    @Test
    fun isPointInFrontOfPlane_distinguishesFrontAndBackSides() {
        val planeCenter = Vector3D(0f, 0f, -1f)
        val upwardNormal = Vector3D(0f, 1f, 0f)

        assertTrue(
            ArCoreCameraMath.isPointInFrontOfPlane(
                planeCenter = planeCenter,
                planeNormal = upwardNormal,
                point = Vector3D(0f, 1.2f, 0f),
            ),
        )
        assertFalse(
            ArCoreCameraMath.isPointInFrontOfPlane(
                planeCenter = planeCenter,
                planeNormal = upwardNormal,
                point = Vector3D(0f, -0.5f, 0f),
            ),
        )
    }

    companion object {
        internal fun identityMatrix(): FloatArray = floatArrayOf(
            1f,
            0f,
            0f,
            0f,
            0f,
            1f,
            0f,
            0f,
            0f,
            0f,
            1f,
            0f,
            0f,
            0f,
            0f,
            1f,
        )

        internal fun perspectiveMatrix(
            verticalFovDegrees: Float,
            aspect: Float,
            near: Float,
            far: Float,
        ): FloatArray {
            val f = (1.0 / tan(verticalFovDegrees * PI / 360.0)).toFloat()
            val rangeInv = 1f / (near - far)
            return floatArrayOf(
                f / aspect,
                0f,
                0f,
                0f,
                0f,
                f,
                0f,
                0f,
                0f,
                0f,
                (far + near) * rangeInv,
                -1f,
                0f,
                0f,
                2f * far * near * rangeInv,
                0f,
            )
        }
    }
}

package com.openarruler.core.ar

import com.openarruler.core.domain.Vector3D

/**
 * Pure Kotlin math helpers for ARCore camera projection and plane-side checks.
 * Separated from Android/OpenGL APIs so projection math can be unit-tested on the JVM.
 */
internal object ArCoreCameraMath {
    private const val MATRIX_SIZE = 16
    private const val MIN_CLIP_W = 1e-4f

    /**
     * Projects a 3D world-space coordinate into 2D screen pixel coordinates using
     * OpenGL column-major 4x4 view and projection matrices from ARCore Camera.
     *
     * Returns null when the point lies behind the camera or outside valid clip depth.
     */
    fun projectWorldToScreen(
        worldPosition: Vector3D,
        viewMatrix: FloatArray,
        projectionMatrix: FloatArray,
        viewport: ViewportSize,
    ): ScreenPosition? {
        if (viewMatrix.size < MATRIX_SIZE || projectionMatrix.size < MATRIX_SIZE) {
            return null
        }

        val wx = worldPosition.x
        val wy = worldPosition.y
        val wz = worldPosition.z

        // Column-major matrix multiplication: viewPos = viewMatrix * [wx, wy, wz, 1]^T
        val vx = viewMatrix[0] * wx + viewMatrix[4] * wy + viewMatrix[8] * wz + viewMatrix[12]
        val vy = viewMatrix[1] * wx + viewMatrix[5] * wy + viewMatrix[9] * wz + viewMatrix[13]
        val vz = viewMatrix[2] * wx + viewMatrix[6] * wy + viewMatrix[10] * wz + viewMatrix[14]
        val vw = viewMatrix[3] * wx + viewMatrix[7] * wy + viewMatrix[11] * wz + viewMatrix[15]

        // Column-major matrix multiplication: clipPos = projectionMatrix * viewPos
        val cx = projectionMatrix[0] * vx + projectionMatrix[4] * vy + projectionMatrix[8] * vz + projectionMatrix[12] * vw
        val cy = projectionMatrix[1] * vx + projectionMatrix[5] * vy + projectionMatrix[9] * vz + projectionMatrix[13] * vw
        val cz = projectionMatrix[2] * vx + projectionMatrix[6] * vy + projectionMatrix[10] * vz + projectionMatrix[14] * vw
        val cw = projectionMatrix[3] * vx + projectionMatrix[7] * vy + projectionMatrix[11] * vz + projectionMatrix[15] * vw

        if (!cw.isFinite() || cw <= MIN_CLIP_W) {
            return null
        }

        val ndcX = cx / cw
        val ndcY = cy / cw
        val ndcZ = cz / cw
        if (!ndcX.isFinite() || !ndcY.isFinite() || !ndcZ.isFinite() || ndcZ < -1f) {
            return null
        }

        val screenX = (0.5f + 0.5f * ndcX) * viewport.width
        val screenY = (0.5f - 0.5f * ndcY) * viewport.height
        return ScreenPosition(x = screenX, y = screenY)
    }

    /**
     * Checks whether [point] is on the front side of a plane defined by [planeCenter] and unit [planeNormal].
     */
    fun isPointInFrontOfPlane(
        planeCenter: Vector3D,
        planeNormal: Vector3D,
        point: Vector3D,
    ): Boolean {
        val dx = point.x - planeCenter.x
        val dy = point.y - planeCenter.y
        val dz = point.z - planeCenter.z
        val signedDistance = dx * planeNormal.x + dy * planeNormal.y + dz * planeNormal.z
        return signedDistance > 0f
    }
}

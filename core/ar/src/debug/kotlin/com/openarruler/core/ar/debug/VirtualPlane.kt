package com.openarruler.core.ar.debug

import com.openarruler.core.domain.Vector3D
import kotlin.math.abs

/**
 * Orientation of a synthetic Detected Plane in the virtual 3D debug space.
 */
enum class VirtualPlaneOrientation {
    HORIZONTAL,
    VERTICAL,
}

/**
 * Result of intersecting a 3D ray with a bounded [VirtualPlane].
 */
data class VirtualRayHit(
    val position: Vector3D,
    val distance: Float,
)

/**
 * Bounded rectangular synthetic plane used by the Virtual AR Driver (debug builds only).
 */
data class VirtualPlane(
    val id: String,
    val orientation: VirtualPlaneOrientation,
    val center: Vector3D,
    val halfWidth: Float,
    val halfExtent: Float,
) {
    init {
        require(halfWidth > 0f) { "VirtualPlane halfWidth must be positive: $halfWidth" }
        require(halfExtent > 0f) { "VirtualPlane halfExtent must be positive: $halfExtent" }
    }

    val normal: Vector3D
        get() = when (orientation) {
            VirtualPlaneOrientation.HORIZONTAL -> Vector3D(0f, 1f, 0f)
            VirtualPlaneOrientation.VERTICAL -> Vector3D(0f, 0f, 1f)
        }

    fun corners(): List<Vector3D> = when (orientation) {
        VirtualPlaneOrientation.HORIZONTAL -> listOf(
            Vector3D(center.x - halfWidth, center.y, center.z - halfExtent),
            Vector3D(center.x + halfWidth, center.y, center.z - halfExtent),
            Vector3D(center.x + halfWidth, center.y, center.z + halfExtent),
            Vector3D(center.x - halfWidth, center.y, center.z + halfExtent),
        )
        VirtualPlaneOrientation.VERTICAL -> listOf(
            Vector3D(center.x - halfWidth, center.y - halfExtent, center.z),
            Vector3D(center.x + halfWidth, center.y - halfExtent, center.z),
            Vector3D(center.x + halfWidth, center.y + halfExtent, center.z),
            Vector3D(center.x - halfWidth, center.y + halfExtent, center.z),
        )
    }

    fun fallbackViewingCameraPosition(): Vector3D = when (orientation) {
        VirtualPlaneOrientation.HORIZONTAL -> center + Vector3D(0f, 1.2f, 1.2f)
        VirtualPlaneOrientation.VERTICAL -> center + Vector3D(0f, 0f, 1.5f)
    }

    fun intersectRay(rayOrigin: Vector3D, rayDirection: Vector3D): VirtualRayHit? {
        val denom = rayDirection.dot(normal)
        if (abs(denom) < PARALLEL_EPSILON) return null

        val diff = center - rayOrigin
        val t = diff.dot(normal) / denom
        if (t <= MIN_HIT_DISTANCE) return null

        val hitPoint = Vector3D(
            x = rayOrigin.x + rayDirection.x * t,
            y = rayOrigin.y + rayDirection.y * t,
            z = rayOrigin.z + rayDirection.z * t,
        )

        val withinBounds = when (orientation) {
            VirtualPlaneOrientation.HORIZONTAL ->
                abs(hitPoint.x - center.x) <= halfWidth &&
                    abs(hitPoint.z - center.z) <= halfExtent
            VirtualPlaneOrientation.VERTICAL ->
                abs(hitPoint.x - center.x) <= halfWidth &&
                    abs(hitPoint.y - center.y) <= halfExtent
        }

        return if (withinBounds) VirtualRayHit(position = hitPoint, distance = t) else null
    }

    companion object {
        private const val PARALLEL_EPSILON = 1e-5f
        private const val MIN_HIT_DISTANCE = 0.01f

        fun horizontal(
            id: String = "virtual-horizontal-plane",
            center: Vector3D = Vector3D(0f, 0f, -1.2f),
            halfWidth: Float = 2.0f,
            halfExtent: Float = 2.0f,
        ): VirtualPlane = VirtualPlane(
            id = id,
            orientation = VirtualPlaneOrientation.HORIZONTAL,
            center = center,
            halfWidth = halfWidth,
            halfExtent = halfExtent,
        )

        fun vertical(
            id: String = "virtual-vertical-plane",
            center: Vector3D = Vector3D(0f, 1.2f, -1.5f),
            halfWidth: Float = 2.0f,
            halfExtent: Float = 1.5f,
        ): VirtualPlane = VirtualPlane(
            id = id,
            orientation = VirtualPlaneOrientation.VERTICAL,
            center = center,
            halfWidth = halfWidth,
            halfExtent = halfExtent,
        )
    }
}

package com.openarruler.core.ar.debug

import com.openarruler.core.ar.ScreenPosition
import com.openarruler.core.ar.ViewportSize
import com.openarruler.core.domain.Vector3D
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Pose and optics of the virtual camera in the debug 3D space.
 * Uses right-handed ARCore conventions (+X right, +Y up, -Z forward).
 */
data class VirtualCameraPose(
    val position: Vector3D = DEFAULT_POSITION,
    val yawDegrees: Float = 0f,
    val pitchDegrees: Float = DEFAULT_PITCH_DEGREES,
    val verticalFovDegrees: Float = DEFAULT_VERTICAL_FOV_DEGREES,
) {
    init {
        require(verticalFovDegrees in 10f..150f) {
            "verticalFovDegrees must be in 10..150: $verticalFovDegrees"
        }
    }

    fun forwardVector(): Vector3D {
        val yawRad = toRadians(yawDegrees)
        val pitchRad = toRadians(pitchDegrees)
        val cosPitch = cos(pitchRad)
        return Vector3D(
            x = (sin(yawRad) * cosPitch).toFloat(),
            y = sin(pitchRad).toFloat(),
            z = (-cos(yawRad) * cosPitch).toFloat(),
        )
    }

    fun rightVector(): Vector3D {
        val yawRad = toRadians(yawDegrees)
        return Vector3D(
            x = cos(yawRad).toFloat(),
            y = 0f,
            z = sin(yawRad).toFloat(),
        )
    }

    fun upVector(): Vector3D {
        val r = rightVector()
        val f = forwardVector()
        return Vector3D(
            x = r.y * f.z - r.z * f.y,
            y = r.z * f.x - r.x * f.z,
            z = r.x * f.y - r.y * f.x,
        )
    }

    fun translate(dx: Float = 0f, dy: Float = 0f, dz: Float = 0f): VirtualCameraPose =
        copy(position = Vector3D(position.x + dx, position.y + dy, position.z + dz))

    fun rotate(deltaYawDegrees: Float = 0f, deltaPitchDegrees: Float = 0f): VirtualCameraPose =
        copy(
            yawDegrees = normalizeYaw(yawDegrees + deltaYawDegrees),
            pitchDegrees = (pitchDegrees + deltaPitchDegrees).coerceIn(MIN_PITCH_DEGREES, MAX_PITCH_DEGREES),
        )

    fun projectToScreen(worldPosition: Vector3D, viewport: ViewportSize): ScreenPosition? {
        val relative = worldPosition - position
        val forward = forwardVector()
        val depth = relative.dot(forward)
        if (depth <= MIN_PROJECTION_DEPTH) return null

        val right = rightVector()
        val up = upVector()
        val halfHeightAtUnit = tan(toRadians(verticalFovDegrees) / 2.0).toFloat()
        val aspect = viewport.width.toFloat() / viewport.height.toFloat()
        val halfWidthAtUnit = halfHeightAtUnit * aspect

        val ndcX = relative.dot(right) / (depth * halfWidthAtUnit)
        val ndcY = relative.dot(up) / (depth * halfHeightAtUnit)

        return ScreenPosition(
            x = (0.5f + 0.5f * ndcX) * viewport.width,
            y = (0.5f - 0.5f * ndcY) * viewport.height,
        )
    }

    /**
     * Projects a 3D line segment to 2D screen coordinates, clipping against the near plane
     * so partially behind-camera edges remain visible.
     */
    fun projectSegmentToScreen(
        start: Vector3D,
        end: Vector3D,
        viewport: ViewportSize,
    ): Pair<ScreenPosition, ScreenPosition>? {
        val forward = forwardVector()
        val depthStart = (start - position).dot(forward)
        val depthEnd = (end - position).dot(forward)

        if (depthStart <= MIN_PROJECTION_DEPTH && depthEnd <= MIN_PROJECTION_DEPTH) {
            return null
        }

        val clippedStart = if (depthStart <= MIN_PROJECTION_DEPTH) {
            interpolateAtNearPlane(start, end, depthStart, depthEnd)
        } else {
            start
        }
        val clippedEnd = if (depthEnd <= MIN_PROJECTION_DEPTH) {
            interpolateAtNearPlane(end, start, depthEnd, depthStart)
        } else {
            end
        }

        val screenStart = projectToScreen(clippedStart, viewport) ?: return null
        val screenEnd = projectToScreen(clippedEnd, viewport) ?: return null
        return screenStart to screenEnd
    }

    private fun interpolateAtNearPlane(
        behind: Vector3D,
        inFront: Vector3D,
        depthBehind: Float,
        depthInFront: Float,
    ): Vector3D {
        val targetDepth = MIN_PROJECTION_DEPTH + NEAR_CLIP_EPSILON
        val t = ((targetDepth - depthBehind) / (depthInFront - depthBehind)).coerceIn(0f, 1f)
        return Vector3D(
            x = behind.x + (inFront.x - behind.x) * t,
            y = behind.y + (inFront.y - behind.y) * t,
            z = behind.z + (inFront.z - behind.z) * t,
        )
    }

    companion object {
        val DEFAULT_POSITION = Vector3D(0f, 1.2f, 0f)
        const val DEFAULT_PITCH_DEGREES = -45f
        const val DEFAULT_VERTICAL_FOV_DEGREES = 60f
        const val MIN_PITCH_DEGREES = -85f
        const val MAX_PITCH_DEGREES = 85f
        private const val MIN_PROJECTION_DEPTH = 0.01f
        private const val NEAR_CLIP_EPSILON = 0.005f

        fun lookingAt(
            cameraPosition: Vector3D,
            target: Vector3D,
            verticalFovDegrees: Float = DEFAULT_VERTICAL_FOV_DEGREES,
        ): VirtualCameraPose {
            val delta = target - cameraPosition
            val length = sqrt(delta.x * delta.x + delta.y * delta.y + delta.z * delta.z)
            require(length > 1e-5f) { "Camera position and target must not be identical" }

            val nx = delta.x / length
            val ny = (delta.y / length).coerceIn(-1f, 1f)
            val nz = delta.z / length

            val pitchDeg = toDegrees(asin(ny.toDouble())).toFloat()
                .coerceIn(MIN_PITCH_DEGREES, MAX_PITCH_DEGREES)
            val yawDeg = toDegrees(atan2(nx.toDouble(), (-nz).toDouble())).toFloat()
            return VirtualCameraPose(
                position = cameraPosition,
                yawDegrees = normalizeYaw(yawDeg),
                pitchDegrees = pitchDeg,
                verticalFovDegrees = verticalFovDegrees,
            )
        }

        private fun normalizeYaw(degrees: Float): Float {
            var normalized = degrees % 360f
            if (normalized > 180f) normalized -= 360f
            if (normalized < -180f) normalized += 360f
            return normalized
        }

        private fun toRadians(degrees: Float): Double = degrees.toDouble() * PI / 180.0

        private fun toDegrees(radians: Double): Double = radians * 180.0 / PI
    }
}

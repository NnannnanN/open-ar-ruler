package com.openarruler.core.domain

import kotlin.math.sqrt

data class Vector3D(
    val x: Float,
    val y: Float,
    val z: Float,
) {
    fun distanceTo(other: Vector3D): Float {
        val dx = other.x - x
        val dy = other.y - y
        val dz = other.z - z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    fun midpointTo(other: Vector3D): Vector3D = Vector3D(
        x = (x + other.x) / 2f,
        y = (y + other.y) / 2f,
        z = (z + other.z) / 2f,
    )

    operator fun plus(other: Vector3D): Vector3D = Vector3D(x + other.x, y + other.y, z + other.z)

    operator fun minus(other: Vector3D): Vector3D = Vector3D(x - other.x, y - other.y, z - other.z)

    companion object {
        val ZERO = Vector3D(0f, 0f, 0f)
    }
}

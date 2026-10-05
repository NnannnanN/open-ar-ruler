package com.openarruler.core.ar

import com.openarruler.core.domain.Vector3D

/**
 * Represents a raycast intersection result with a detected plane.
 * Aligned with ADR-0003: Plane-restricted raycasting for accuracy.
 */
data class HitResult(
    val hitPosition: Vector3D,
    val isPlaneTracked: Boolean = true,
)

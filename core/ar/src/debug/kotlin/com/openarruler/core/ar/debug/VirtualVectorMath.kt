package com.openarruler.core.ar.debug

import com.openarruler.core.domain.Vector3D

/**
 * Shared 3D vector dot product helper for the debug Virtual AR Driver math.
 */
internal fun Vector3D.dot(other: Vector3D): Float =
    x * other.x + y * other.y + z * other.z

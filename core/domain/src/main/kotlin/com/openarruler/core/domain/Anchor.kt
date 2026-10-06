package com.openarruler.core.domain

/**
 * A fixed 3D coordinate point anchored to the physical world.
 * Aligned with GLOSSARY.md Anchor definition.
 */
data class Anchor(
    val id: String,
    val position: Vector3D,
)

/**
 * A straight segment connecting two adjacent anchors.
 * Aligned with GLOSSARY.md Ruler Segment definition.
 */
data class RulerSegment(
    val start: Anchor,
    val end: Anchor,
) {
    val distance: Distance get() = Distance.fromMeters(start.position.distanceTo(end.position))
    val midpoint: Vector3D
        get() = Vector3D(
            x = (start.position.x + end.position.x) / 2f,
            y = (start.position.y + end.position.y) / 2f,
            z = (start.position.z + end.position.z) / 2f,
        )
}

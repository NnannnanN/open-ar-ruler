package com.openarruler.core.domain

/**
 * An ordered sequence of Anchors connected into consecutive Ruler Segments.
 * Aligned with GLOSSARY.md Polyline Measurement, Anchor, and Ruler Segment definitions.
 */
data class PolylineMeasurement(
    val anchors: List<Anchor> = emptyList(),
) {
    val segments: List<RulerSegment>
        get() = anchors.zipWithNext { start, end -> RulerSegment(start = start, end = end) }

    val totalDistance: Distance
        get() = Distance.fromMeters(
            segments.fold(0.0) { acc, segment -> acc + segment.distance.inMeters.toDouble() }.toFloat(),
        )

    val latestAnchor: Anchor?
        get() = anchors.lastOrNull()

    fun appendAnchor(position: Vector3D): PolylineMeasurement {
        val nextId = "anchor-${anchors.size + 1}"
        return copy(anchors = anchors + Anchor(id = nextId, position = position))
    }

    fun removeLastAnchor(): PolylineMeasurement =
        if (anchors.isEmpty()) this else copy(anchors = anchors.dropLast(1))

    fun previewDistanceTo(targetPosition: Vector3D?): Distance? {
        val last = latestAnchor ?: return null
        val target = targetPosition ?: return null
        return Distance.fromMeters(last.position.distanceTo(target))
    }

    fun totalDistanceWithPreview(targetPosition: Vector3D?): Distance {
        val preview = previewDistanceTo(targetPosition) ?: return totalDistance
        return totalDistance + preview
    }

    companion object {
        val EMPTY = PolylineMeasurement(emptyList())
    }
}

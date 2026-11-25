package com.openarruler.core.domain

/**
 * Pure Kotlin state machine for two-anchor linear measurement.
 * Aligned with ADR-0002 and GLOSSARY.md Measurement, Anchor, Ruler Segment, and Preview Segment definitions.
 */
sealed interface MeasurementState {
    val anchors: List<Anchor>
    val segments: List<RulerSegment>
    val canPlaceAnchor: Boolean
    val isMeasuring: Boolean

    fun placeAnchor(position: Vector3D): MeasurementState

    fun previewDistanceTo(targetPosition: Vector3D?): Distance?

    data object Idle : MeasurementState {
        override val anchors: List<Anchor> = emptyList()
        override val segments: List<RulerSegment> = emptyList()
        override val canPlaceAnchor: Boolean = true
        override val isMeasuring: Boolean = false

        override fun placeAnchor(position: Vector3D): MeasurementState =
            Measuring(startAnchor = Anchor(id = "anchor-1", position = position))

        override fun previewDistanceTo(targetPosition: Vector3D?): Distance? = null
    }

    data class Measuring(
        val startAnchor: Anchor,
    ) : MeasurementState {
        override val anchors: List<Anchor> = listOf(startAnchor)
        override val segments: List<RulerSegment> = emptyList()
        override val canPlaceAnchor: Boolean = true
        override val isMeasuring: Boolean = true

        override fun placeAnchor(position: Vector3D): MeasurementState {
            val endAnchor = Anchor(id = "anchor-2", position = position)
            return Completed(segment = RulerSegment(start = startAnchor, end = endAnchor))
        }

        override fun previewDistanceTo(targetPosition: Vector3D?): Distance? =
            targetPosition?.let { Distance.fromMeters(startAnchor.position.distanceTo(it)) }
    }

    data class Completed(
        val segment: RulerSegment,
    ) : MeasurementState {
        override val anchors: List<Anchor> = listOf(segment.start, segment.end)
        override val segments: List<RulerSegment> = listOf(segment)
        override val canPlaceAnchor: Boolean = false
        override val isMeasuring: Boolean = false

        override fun placeAnchor(position: Vector3D): MeasurementState = this

        override fun previewDistanceTo(targetPosition: Vector3D?): Distance? = null
    }
}

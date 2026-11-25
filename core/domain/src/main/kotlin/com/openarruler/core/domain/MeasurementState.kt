package com.openarruler.core.domain

/**
 * Pure Kotlin state machine for continuous Polyline Measurement.
 * Aligned with ADR-0002 and GLOSSARY.md Measurement, Anchor, Ruler Segment,
 * Polyline Measurement, and Preview Segment definitions.
 */
sealed interface MeasurementState {
    val measurement: PolylineMeasurement
    val anchors: List<Anchor> get() = measurement.anchors
    val segments: List<RulerSegment> get() = measurement.segments
    val totalDistance: Distance get() = measurement.totalDistance
    val latestAnchor: Anchor? get() = measurement.latestAnchor
    val canPlaceAnchor: Boolean
    val isMeasuring: Boolean

    fun placeAnchor(position: Vector3D): MeasurementState

    fun previewDistanceTo(targetPosition: Vector3D?): Distance? =
        measurement.previewDistanceTo(targetPosition)

    fun totalDistanceWithPreview(targetPosition: Vector3D?): Distance =
        measurement.totalDistanceWithPreview(targetPosition)

    data object Idle : MeasurementState {
        override val measurement: PolylineMeasurement = PolylineMeasurement.EMPTY
        override val canPlaceAnchor: Boolean = true
        override val isMeasuring: Boolean = false

        override fun placeAnchor(position: Vector3D): MeasurementState =
            Measuring(measurement = PolylineMeasurement.EMPTY.appendAnchor(position))
    }

    data class Measuring(
        override val measurement: PolylineMeasurement,
    ) : MeasurementState {
        init {
            require(measurement.anchors.isNotEmpty()) {
                "Measuring state requires at least one anchor."
            }
        }

        override val canPlaceAnchor: Boolean = true
        override val isMeasuring: Boolean = true

        override fun placeAnchor(position: Vector3D): MeasurementState =
            Measuring(measurement = measurement.appendAnchor(position))
    }
}

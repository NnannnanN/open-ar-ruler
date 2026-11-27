package com.openarruler.core.domain

/**
 * Pure Kotlin state machine for continuous Polyline Measurement.
 * Aligned with ADR-0002 and GLOSSARY.md Measurement, Anchor, Ruler Segment,
 * Polyline Measurement, Preview Segment, and Undo definitions.
 */
sealed interface MeasurementState {
    val measurement: PolylineMeasurement
    val anchors: List<Anchor> get() = measurement.anchors
    val segments: List<RulerSegment> get() = measurement.segments
    val totalDistance: Distance get() = measurement.totalDistance
    val latestAnchor: Anchor? get() = measurement.latestAnchor
    val canPlaceAnchor: Boolean
    val isMeasuring: Boolean
    val isSuspended: Boolean
    val canUndo: Boolean
    val canClear: Boolean

    fun placeAnchor(position: Vector3D): MeasurementState

    fun undo(): MeasurementState

    fun clear(): MeasurementState

    fun onTrackingStateChanged(trackingState: TrackingState): MeasurementState

    fun previewDistanceTo(targetPosition: Vector3D?): Distance? =
        measurement.previewDistanceTo(targetPosition)

    fun totalDistanceWithPreview(targetPosition: Vector3D?): Distance =
        measurement.totalDistanceWithPreview(targetPosition)

    data object Idle : MeasurementState {
        override val measurement: PolylineMeasurement = PolylineMeasurement.EMPTY
        override val canPlaceAnchor: Boolean = true
        override val isMeasuring: Boolean = false
        override val isSuspended: Boolean = false
        override val canUndo: Boolean = false
        override val canClear: Boolean = false

        override fun placeAnchor(position: Vector3D): MeasurementState =
            Measuring(measurement = PolylineMeasurement.EMPTY.appendAnchor(position))

        override fun undo(): MeasurementState = this

        override fun clear(): MeasurementState = this

        override fun onTrackingStateChanged(trackingState: TrackingState): MeasurementState =
            if (trackingState == TrackingState.LOST) {
                Suspended(measurement = PolylineMeasurement.EMPTY)
            } else {
                this
            }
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
        override val isSuspended: Boolean = false
        override val canUndo: Boolean = true
        override val canClear: Boolean = true

        override fun placeAnchor(position: Vector3D): MeasurementState =
            Measuring(measurement = measurement.appendAnchor(position))

        override fun undo(): MeasurementState {
            val remaining = measurement.removeLastAnchor()
            return if (remaining.anchors.isEmpty()) {
                Idle
            } else {
                Measuring(measurement = remaining)
            }
        }

        override fun clear(): MeasurementState = Idle

        override fun onTrackingStateChanged(trackingState: TrackingState): MeasurementState =
            if (trackingState == TrackingState.LOST) {
                Suspended(measurement = measurement)
            } else {
                this
            }
    }

    data class Suspended(
        override val measurement: PolylineMeasurement,
    ) : MeasurementState {
        override val canPlaceAnchor: Boolean = false
        override val isMeasuring: Boolean = false
        override val isSuspended: Boolean = true
        override val canUndo: Boolean = false
        override val canClear: Boolean = false

        override fun placeAnchor(position: Vector3D): MeasurementState = this

        override fun undo(): MeasurementState = this

        override fun clear(): MeasurementState = this

        override fun previewDistanceTo(targetPosition: Vector3D?): Distance? = null

        override fun totalDistanceWithPreview(targetPosition: Vector3D?): Distance = totalDistance

        override fun onTrackingStateChanged(trackingState: TrackingState): MeasurementState =
            when {
                trackingState == TrackingState.LOST -> this
                measurement.anchors.isEmpty() -> Idle
                else -> Measuring(measurement = measurement)
            }
    }
}

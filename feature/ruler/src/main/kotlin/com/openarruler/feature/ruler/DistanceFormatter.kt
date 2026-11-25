package com.openarruler.feature.ruler

import com.openarruler.core.domain.Distance
import com.openarruler.core.domain.MeasurementUnit
import java.util.Locale

/**
 * Formats raw domain Distance values for UI display using the selected Measurement Unit.
 * Uses a fixed period decimal separator and international unit symbols isolated to the UI layer per ADR-0005.
 */
object DistanceFormatter {
    private const val METERS_AUTO_SCALE_THRESHOLD = 1.0f
    private const val FEET_AUTO_SCALE_THRESHOLD = 1.0f

    fun format(
        distance: Distance,
        unit: MeasurementUnit = MeasurementUnit.METRIC,
    ): String = when (unit) {
        MeasurementUnit.METRIC -> {
            if (distance.inMeters >= METERS_AUTO_SCALE_THRESHOLD) {
                String.format(Locale.US, "%.2f m", distance.inMeters)
            } else {
                String.format(Locale.US, "%.1f cm", distance.inCentimeters)
            }
        }
        MeasurementUnit.IMPERIAL -> {
            if (distance.inFeet >= FEET_AUTO_SCALE_THRESHOLD) {
                String.format(Locale.US, "%.2f ft", distance.inFeet)
            } else {
                String.format(Locale.US, "%.1f in", distance.inInches)
            }
        }
    }
}

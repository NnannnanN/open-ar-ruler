package com.openarruler.feature.ruler

import android.content.Context
import com.openarruler.core.domain.MeasurementUnit
import com.openarruler.core.domain.PolylineMeasurement

/**
 * Formats a PolylineMeasurement summary using the active Android locale string templates
 * and the independently chosen Measurement Unit per ADR-0005.
 */
object MeasurementSummaryFormatter {

    fun format(
        context: Context,
        measurement: PolylineMeasurement,
        unit: MeasurementUnit,
    ): String {
        val segments = measurement.segments
        if (segments.isEmpty()) return ""

        val totalFormatted = DistanceFormatter.format(measurement.totalDistance, unit)
        val lines = buildList {
            add(context.getString(R.string.share_summary_title))
            add(context.getString(R.string.share_summary_total, totalFormatted))
            segments.forEachIndexed { index, segment ->
                val segmentFormatted = DistanceFormatter.format(segment.distance, unit)
                add("- ${context.getString(R.string.share_summary_segment, index + 1, segmentFormatted)}")
            }
        }
        return lines.joinToString(separator = "\n")
    }
}

package com.openarruler.feature.ruler

import com.openarruler.core.domain.Distance
import java.util.Locale

/**
 * Formats raw domain Distance values for UI display.
 * Uses a fixed period decimal separator isolated to the UI layer per ADR-0005.
 */
object DistanceFormatter {
    fun format(distance: Distance): String =
        String.format(Locale.US, "%.1f cm", distance.inCentimeters)
}

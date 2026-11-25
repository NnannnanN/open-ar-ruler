package com.openarruler.feature.ruler

import com.openarruler.core.domain.Distance
import com.openarruler.core.domain.MeasurementUnit
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class DistanceFormatterTest {

    @Test
    fun formatMetric_displaysCentimetersUnderOneMeter_andMetersAtOrAboveOneMeter() {
        assertEquals("0.0 cm", DistanceFormatter.format(Distance.ZERO, MeasurementUnit.METRIC))
        assertEquals("12.5 cm", DistanceFormatter.format(Distance.fromCentimeters(12.5f), MeasurementUnit.METRIC))
        assertEquals("99.9 cm", DistanceFormatter.format(Distance.fromCentimeters(99.9f), MeasurementUnit.METRIC))
        assertEquals("1.00 m", DistanceFormatter.format(Distance.fromMeters(1.0f), MeasurementUnit.METRIC))
        assertEquals("1.25 m", DistanceFormatter.format(Distance.fromCentimeters(125.0f), MeasurementUnit.METRIC))
    }

    @Test
    fun formatImperial_displaysInchesUnderOneFoot_andFeetAtOrAboveOneFoot() {
        assertEquals("0.0 in", DistanceFormatter.format(Distance.ZERO, MeasurementUnit.IMPERIAL))
        assertEquals("6.5 in", DistanceFormatter.format(Distance.fromInches(6.5f), MeasurementUnit.IMPERIAL))
        assertEquals("11.9 in", DistanceFormatter.format(Distance.fromInches(11.9f), MeasurementUnit.IMPERIAL))
        assertEquals("1.00 ft", DistanceFormatter.format(Distance.fromInches(12.0f), MeasurementUnit.IMPERIAL))
        assertEquals("1.00 ft", DistanceFormatter.format(Distance.fromFeet(1.0f), MeasurementUnit.IMPERIAL))
        assertEquals("3.28 ft", DistanceFormatter.format(Distance.fromMeters(1.0f), MeasurementUnit.IMPERIAL))
    }

    @Test
    fun format_usesFixedPeriodDecimalSeparatorRegardlessOfDefaultLocale() {
        val previousLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.FRANCE)
            assertEquals("12.5 cm", DistanceFormatter.format(Distance.fromCentimeters(12.5f), MeasurementUnit.METRIC))
            assertEquals("1.25 m", DistanceFormatter.format(Distance.fromMeters(1.25f), MeasurementUnit.METRIC))
            assertEquals("6.5 in", DistanceFormatter.format(Distance.fromInches(6.5f), MeasurementUnit.IMPERIAL))
            assertEquals("3.28 ft", DistanceFormatter.format(Distance.fromMeters(1.0f), MeasurementUnit.IMPERIAL))
            assertEquals("0.0 cm", DistanceFormatter.format(Distance.ZERO))
        } finally {
            Locale.setDefault(previousLocale)
        }
    }
}

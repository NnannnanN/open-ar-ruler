package com.openarruler.feature.ruler

import com.openarruler.core.domain.Distance
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class DistanceFormatterTest {

    @Test
    fun format_usesFixedPeriodDecimalSeparatorRegardlessOfDefaultLocale() {
        val previousLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.FRANCE)
            assertEquals("12.5 cm", DistanceFormatter.format(Distance.fromCentimeters(12.5f)))
            assertEquals("0.0 cm", DistanceFormatter.format(Distance.ZERO))
        } finally {
            Locale.setDefault(previousLocale)
        }
    }
}

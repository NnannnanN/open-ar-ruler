package com.openarruler.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class MeasurementUnitTest {

    @Test
    fun `toggle switches between METRIC and IMPERIAL`() {
        assertEquals(MeasurementUnit.IMPERIAL, MeasurementUnit.METRIC.toggle())
        assertEquals(MeasurementUnit.METRIC, MeasurementUnit.IMPERIAL.toggle())
    }

    @Test
    fun `defaultForCountryCode infers IMPERIAL for US, Liberia, and Myanmar`() {
        assertEquals(MeasurementUnit.IMPERIAL, MeasurementUnit.defaultForCountryCode("US"))
        assertEquals(MeasurementUnit.IMPERIAL, MeasurementUnit.defaultForCountryCode("us"))
        assertEquals(MeasurementUnit.IMPERIAL, MeasurementUnit.defaultForCountryCode("LR"))
        assertEquals(MeasurementUnit.IMPERIAL, MeasurementUnit.defaultForCountryCode("MM"))
    }

    @Test
    fun `defaultForCountryCode infers METRIC for Japan, Europe, and empty or unknown codes`() {
        assertEquals(MeasurementUnit.METRIC, MeasurementUnit.defaultForCountryCode("JP"))
        assertEquals(MeasurementUnit.METRIC, MeasurementUnit.defaultForCountryCode("jp"))
        assertEquals(MeasurementUnit.METRIC, MeasurementUnit.defaultForCountryCode("DE"))
        assertEquals(MeasurementUnit.METRIC, MeasurementUnit.defaultForCountryCode("FR"))
        assertEquals(MeasurementUnit.METRIC, MeasurementUnit.defaultForCountryCode("GB"))
        assertEquals(MeasurementUnit.METRIC, MeasurementUnit.defaultForCountryCode(""))
        assertEquals(MeasurementUnit.METRIC, MeasurementUnit.defaultForCountryCode("  "))
    }

    @Test
    fun `in-memory repository returns null initially and persists saved unit`() {
        val repository: MeasurementUnitRepository = InMemoryMeasurementUnitRepository()

        assertNull(repository.loadSavedUnit())

        repository.saveUnit(MeasurementUnit.IMPERIAL)
        assertEquals(MeasurementUnit.IMPERIAL, repository.loadSavedUnit())

        repository.saveUnit(MeasurementUnit.METRIC)
        assertEquals(MeasurementUnit.METRIC, repository.loadSavedUnit())
    }
}

package com.openarruler.core.domain

/**
 * Port for persisting the user's chosen Measurement Unit independently of device locale.
 * Pure Kotlin contract per ADR-0002 and ADR-0005.
 */
interface MeasurementUnitRepository {
    fun loadSavedUnit(): MeasurementUnit?

    fun saveUnit(unit: MeasurementUnit)
}

/**
 * In-memory implementation of [MeasurementUnitRepository] for tests and defaults.
 */
class InMemoryMeasurementUnitRepository(
    private var savedUnit: MeasurementUnit? = null,
) : MeasurementUnitRepository {
    override fun loadSavedUnit(): MeasurementUnit? = savedUnit

    override fun saveUnit(unit: MeasurementUnit) {
        savedUnit = unit
    }
}

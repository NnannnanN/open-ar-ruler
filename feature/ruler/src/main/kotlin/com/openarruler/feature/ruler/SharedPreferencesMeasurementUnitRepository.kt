package com.openarruler.feature.ruler

import android.content.Context
import com.openarruler.core.domain.MeasurementUnit
import com.openarruler.core.domain.MeasurementUnitRepository

/**
 * SharedPreferences-backed implementation of [MeasurementUnitRepository].
 * Persists the user's Measurement Unit choice independently of display language per ADR-0005.
 */
class SharedPreferencesMeasurementUnitRepository(
    context: Context,
) : MeasurementUnitRepository {

    private val preferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    override fun loadSavedUnit(): MeasurementUnit? {
        val rawValue = preferences.getString(KEY_MEASUREMENT_UNIT, null) ?: return null
        return MeasurementUnit.entries.firstOrNull { it.name == rawValue }
    }

    override fun saveUnit(unit: MeasurementUnit) {
        preferences.edit().putString(KEY_MEASUREMENT_UNIT, unit.name).apply()
    }

    companion object {
        const val PREFS_NAME = "open_ar_ruler_preferences"
        const val KEY_MEASUREMENT_UNIT = "measurement_unit"
    }
}

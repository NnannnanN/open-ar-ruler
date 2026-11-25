package com.openarruler.feature.ruler

import android.content.Context
import com.openarruler.core.domain.MeasurementUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPreferencesMeasurementUnitRepositoryTest {

    @Test
    fun returnsNullWhenNothingSaved_andPersistsSavedUnitAcrossInstances() {
        val context = RuntimeEnvironment.getApplication()
        val firstInstance = SharedPreferencesMeasurementUnitRepository(context)
        assertNull(firstInstance.loadSavedUnit())

        firstInstance.saveUnit(MeasurementUnit.IMPERIAL)

        val secondInstance = SharedPreferencesMeasurementUnitRepository(context)
        assertEquals(MeasurementUnit.IMPERIAL, secondInstance.loadSavedUnit())

        secondInstance.saveUnit(MeasurementUnit.METRIC)
        assertEquals(MeasurementUnit.METRIC, firstInstance.loadSavedUnit())
    }

    @Test
    fun returnsNullGracefullyWhenStoredValueIsUnknown() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences(
            SharedPreferencesMeasurementUnitRepository.PREFS_NAME,
            Context.MODE_PRIVATE,
        ).edit().putString(SharedPreferencesMeasurementUnitRepository.KEY_MEASUREMENT_UNIT, "UNKNOWN").commit()

        val repository = SharedPreferencesMeasurementUnitRepository(context)
        assertNull(repository.loadSavedUnit())
    }
}

package com.openarruler

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.openarruler.core.ar.ArCoreSessionAdapter
import com.openarruler.feature.ruler.DeviceLocaleResolver
import com.openarruler.feature.ruler.RulerViewModel
import com.openarruler.feature.ruler.SharedPreferencesMeasurementUnitRepository
import com.openarruler.feature.ruler.ui.RulerScreen

/**
 * Main entry-point Activity.
 * Wires dependencies via Pure Constructor Injection per ADR-0004.
 */
class MainActivity : ComponentActivity() {

    private lateinit var viewModel: RulerViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Manual Dependency Injection per ADR-0004
        val arSessionPort = ArCoreSessionAdapter(applicationContext)
        val unitRepository = SharedPreferencesMeasurementUnitRepository(applicationContext)
        val defaultCountryCode = DeviceLocaleResolver.resolveDeviceCountryCode()
        viewModel = RulerViewModel(
            arSessionPort = arSessionPort,
            unitRepository = unitRepository,
            defaultCountryCode = defaultCountryCode,
        )

        setContent {
            RulerScreen(viewModel = viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        if (::viewModel.isInitialized) {
            viewModel.onResume()
        }
    }

    override fun onPause() {
        super.onPause()
        if (::viewModel.isInitialized) {
            viewModel.onPause()
        }
    }
}

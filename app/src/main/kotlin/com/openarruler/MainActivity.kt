package com.openarruler

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.openarruler.feature.ruler.DeviceLocaleResolver
import com.openarruler.feature.ruler.RulerViewModel
import com.openarruler.feature.ruler.SharedPreferencesMeasurementUnitRepository

/**
 * Main entry-point Activity.
 * Wires dependencies via Pure Constructor Injection per ADR-0004.
 */
class MainActivity : ComponentActivity() {

    private lateinit var host: ArRulerHost
    private lateinit var viewModel: RulerViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Manual Dependency Injection per ADR-0004; build-variant host isolates debug driver from release
        host = ArRulerHost(this)
        val unitRepository = SharedPreferencesMeasurementUnitRepository(applicationContext)
        val defaultCountryCode = DeviceLocaleResolver.resolveDeviceCountryCode()
        viewModel = RulerViewModel(
            arSessionPort = host.arSessionPort,
            unitRepository = unitRepository,
            defaultCountryCode = defaultCountryCode,
        )

        setContent {
            host.Content(viewModel = viewModel)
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

    override fun onDestroy() {
        if (::host.isInitialized) {
            host.arSessionPort.destroy()
        }
        super.onDestroy()
    }
}

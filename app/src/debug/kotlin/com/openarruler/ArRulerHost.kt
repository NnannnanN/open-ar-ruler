package com.openarruler

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.openarruler.core.ar.ArCoreSessionAdapter
import com.openarruler.core.ar.ArSessionPort
import com.openarruler.core.ar.debug.SwitchableArSessionPort
import com.openarruler.core.ar.debug.VirtualArSessionDriver
import com.openarruler.debug.VirtualArDebugOverlay
import com.openarruler.feature.ruler.RulerViewModel
import com.openarruler.feature.ruler.ui.RulerScreen

/**
 * Debug build-variant host that wraps [ArCoreSessionAdapter] in [SwitchableArSessionPort]
 * and attaches the on-screen [VirtualArDebugOverlay].
 * Replaced by the release-only implementation in `src/release` for production builds.
 */
internal class ArRulerHost(applicationContext: Context) {
    val virtualArDriver: VirtualArSessionDriver = VirtualArSessionDriver()
    val switchableArSessionPort: SwitchableArSessionPort = SwitchableArSessionPort(
        productionPort = ArCoreSessionAdapter(applicationContext),
        virtualDriver = virtualArDriver,
    )
    val arSessionPort: ArSessionPort = switchableArSessionPort

    @Composable
    fun Content(viewModel: RulerViewModel) {
        val isVirtualDriverEnabled by switchableArSessionPort.isVirtualDriverEnabled.collectAsState()
        val driverState by virtualArDriver.driverState.collectAsState()

        Box(modifier = Modifier.fillMaxSize()) {
            RulerScreen(
                viewModel = viewModel,
                requiresCameraPermission = !isVirtualDriverEnabled,
            )
            VirtualArDebugOverlay(
                isVirtualDriverEnabled = isVirtualDriverEnabled,
                driverState = driverState,
                onToggleVirtualDriver = switchableArSessionPort::setVirtualDriverEnabled,
                onSpawnHorizontalPlane = virtualArDriver::spawnHorizontalPlane,
                onSpawnVerticalPlane = virtualArDriver::spawnVerticalPlane,
                onClearPlanes = virtualArDriver::clearPlanes,
                onMoveCamera = virtualArDriver::moveCamera,
                onRotateCamera = virtualArDriver::rotateCamera,
                onToggleTrackingLost = virtualArDriver::setTrackingLostSimulated,
                onSelectScenario = virtualArDriver::loadScenario,
                onNextScenarioWaypoint = { virtualArDriver.stepScenarioForward() },
                onPreviousScenarioWaypoint = { virtualArDriver.stepScenarioBackward() },
                onResetDriver = virtualArDriver::reset,
                projectToScreen = virtualArDriver::projectToScreen,
            )
        }
    }
}

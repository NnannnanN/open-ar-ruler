package com.openarruler

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.openarruler.core.ar.ArCoreSessionAdapter
import com.openarruler.core.ar.ArSessionPort
import com.openarruler.core.ar.ScreenPosition
import com.openarruler.core.ar.ViewportSize
import com.openarruler.core.ar.debug.SwitchableArSessionPort
import com.openarruler.core.ar.debug.VirtualArSessionDriver
import com.openarruler.core.domain.Vector3D
import com.openarruler.debug.VirtualArDebugActions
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

    private val debugActions = VirtualArDebugActions(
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
    )

    @Composable
    fun Content(viewModel: RulerViewModel) {
        val isVirtualDriverEnabled by switchableArSessionPort.isVirtualDriverEnabled.collectAsState()
        val driverState by virtualArDriver.driverState.collectAsState()

        // Re-key projector on virtual camera pose so confirmed segments update even when currentHitResult is null
        val projector: (Vector3D, ViewportSize) -> ScreenPosition? = remember(
            viewModel,
            isVirtualDriverEnabled,
            driverState.cameraPose,
        ) {
            { position, viewport -> viewModel.projectToScreen(position, viewport) }
        }
        val segmentProjector: (Vector3D, Vector3D, ViewportSize) -> Pair<ScreenPosition, ScreenPosition>? = remember(
            driverState.cameraPose,
        ) {
            { start, end, viewport -> virtualArDriver.projectSegmentToScreen(start, end, viewport) }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            RulerScreen(
                viewModel = viewModel,
                requiresCameraPermission = !isVirtualDriverEnabled,
                projectToScreen = projector,
            )
            VirtualArDebugOverlay(
                isVirtualDriverEnabled = isVirtualDriverEnabled,
                driverState = driverState,
                actions = debugActions,
                projectSegmentToScreen = segmentProjector,
            )
        }
    }
}

package com.openarruler

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.openarruler.core.ar.ArCoreSessionAdapter
import com.openarruler.core.ar.ArSessionPort
import com.openarruler.core.ar.ScreenPosition
import com.openarruler.core.ar.ViewportSize
import com.openarruler.core.domain.Vector3D
import com.openarruler.feature.ruler.RulerViewModel
import com.openarruler.feature.ruler.ui.RulerScreen

/**
 * Release build-variant host wired exclusively to the production [ArCoreSessionAdapter].
 * Contains zero references to virtual debug driver code or debug UI.
 */
internal class ArRulerHost(context: Context) {
    private val arCoreSessionAdapter = ArCoreSessionAdapter(context)
    val arSessionPort: ArSessionPort = arCoreSessionAdapter

    @Composable
    fun Content(viewModel: RulerViewModel) {
        val uiState by viewModel.uiState.collectAsState()
        val frameTimestamp = if (uiState.anchors.isNotEmpty()) {
            arCoreSessionAdapter.frameTimestamp.collectAsState().value
        } else {
            0L
        }

        val projector: (Vector3D, ViewportSize) -> ScreenPosition? = remember(
            viewModel,
            frameTimestamp,
        ) {
            { position, viewport -> viewModel.projectToScreen(position, viewport) }
        }

        RulerScreen(
            viewModel = viewModel,
            projectToScreen = projector,
            cameraPreview = {
                ArCoreCameraPreview(sessionAdapter = arCoreSessionAdapter)
            },
        )
    }
}

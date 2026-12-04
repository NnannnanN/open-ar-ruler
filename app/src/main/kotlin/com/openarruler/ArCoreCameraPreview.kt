package com.openarruler

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import com.openarruler.core.ar.ArCoreCameraView
import com.openarruler.core.ar.ArCoreSessionAdapter

/**
 * Composable wrapper embedding the OpenGL [ArCoreCameraView] behind Compose overlays.
 */
@Composable
internal fun ArCoreCameraPreview(
    sessionAdapter: ArCoreSessionAdapter,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        factory = { context ->
            ArCoreCameraView(
                context = context,
                sessionAdapter = sessionAdapter,
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("ar_camera_preview"),
    )
}

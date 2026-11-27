package com.openarruler

import android.content.Context
import androidx.compose.runtime.Composable
import com.openarruler.core.ar.ArCoreSessionAdapter
import com.openarruler.core.ar.ArSessionPort
import com.openarruler.feature.ruler.RulerViewModel
import com.openarruler.feature.ruler.ui.RulerScreen

/**
 * Release build-variant host wired exclusively to the production [ArCoreSessionAdapter].
 * Contains zero references to virtual debug driver code or debug UI.
 */
internal class ArRulerHost(applicationContext: Context) {
    val arSessionPort: ArSessionPort = ArCoreSessionAdapter(applicationContext)

    @Composable
    fun Content(viewModel: RulerViewModel) {
        RulerScreen(viewModel = viewModel)
    }
}

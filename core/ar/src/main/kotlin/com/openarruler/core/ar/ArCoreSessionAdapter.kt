package com.openarruler.core.ar

import android.content.Context
import com.openarruler.core.domain.TrackingState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Production adapter for Google ARCore session.
 * Aligned with ADR-0001: Ports and Adapters architecture.
 */
class ArCoreSessionAdapter(
    @Suppress("unused") private val context: Context,
) : ArSessionPort {

    private val _trackingState = MutableStateFlow(TrackingState.UNINITIALIZED)
    override val trackingState: StateFlow<TrackingState> = _trackingState.asStateFlow()

    private val _currentHitResult = MutableStateFlow<HitResult?>(null)
    override val currentHitResult: StateFlow<HitResult?> = _currentHitResult.asStateFlow()

    override fun hitTest(x: Float, y: Float): HitResult? = _currentHitResult.value

    override fun resume() {
        // ARCore Session lifecycle management (Ticket 2)
    }

    override fun pause() {
        // ARCore Session lifecycle management (Ticket 2)
    }

    override fun destroy() {
        // ARCore Session lifecycle management (Ticket 2)
    }
}

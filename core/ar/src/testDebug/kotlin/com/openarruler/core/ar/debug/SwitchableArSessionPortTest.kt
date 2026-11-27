package com.openarruler.core.ar.debug

import com.openarruler.core.ar.FakeArSessionPort
import com.openarruler.core.ar.HitResult
import com.openarruler.core.ar.ScreenPosition
import com.openarruler.core.ar.ViewportSize
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SwitchableArSessionPortTest {

    @Test
    fun defaultMode_delegatesToProductionPort() {
        val productionPort = FakeArSessionPort()
        val virtualDriver = VirtualArSessionDriver()
        val switchable = SwitchableArSessionPort(productionPort, virtualDriver)
        val prodHit = HitResult(Vector3D(1f, 0f, -2f), isPlaneTracked = true)
        val viewport = ViewportSize(1080, 1920)

        assertFalse(switchable.isVirtualDriverEnabled.value)
        productionPort.emitTrackingState(TrackingState.READY)
        productionPort.emitHitResult(prodHit)
        productionPort.setScreenProjection(prodHit.hitPosition, ScreenPosition(120f, 340f))

        assertEquals(TrackingState.READY, switchable.trackingState.value)
        assertEquals(prodHit, switchable.currentHitResult.value)
        assertEquals(prodHit, switchable.hitTest(0.5f, 0.5f))
        assertEquals(ScreenPosition(120f, 340f), switchable.projectToScreen(prodHit.hitPosition, viewport))
    }

    @Test
    fun enableVirtualDriver_switchesFlowsAndIgnoresProductionUpdates() {
        val productionPort = FakeArSessionPort()
        val virtualDriver = VirtualArSessionDriver()
        val switchable = SwitchableArSessionPort(productionPort, virtualDriver)

        switchable.resume()
        assertTrue(productionPort.isResumed)

        switchable.setVirtualDriverEnabled(true)

        assertTrue(switchable.isVirtualDriverEnabled.value)
        assertTrue(productionPort.isPaused)
        assertEquals(TrackingState.SEARCHING, switchable.trackingState.value)
        assertNull(switchable.currentHitResult.value)

        // Production updates must not leak into virtual mode
        productionPort.emitTrackingState(TrackingState.LOST)
        assertEquals(TrackingState.SEARCHING, switchable.trackingState.value)

        // Virtual driver updates propagate immediately through ArSessionPort
        virtualDriver.spawnHorizontalPlane()
        assertEquals(TrackingState.READY, switchable.trackingState.value)
        val hit = switchable.currentHitResult.value
        assertNotNull(hit)
        assertEquals(hit, switchable.hitTest(0.5f, 0.5f))

        val projected = switchable.projectToScreen(hit!!.hitPosition, ViewportSize(1000, 2000))
        assertEquals(500f, projected!!.x, 0.5f)
        assertEquals(1000f, projected.y, 0.5f)
    }

    @Test
    fun disableVirtualDriver_restoresProductionPortStateAndResumesIfActive() {
        val productionPort = FakeArSessionPort()
        val virtualDriver = VirtualArSessionDriver()
        val switchable = SwitchableArSessionPort(productionPort, virtualDriver)
        val prodHit = HitResult(Vector3D(0.2f, 0f, -1f), isPlaneTracked = true)

        switchable.resume()
        switchable.setVirtualDriverEnabled(true)
        virtualDriver.spawnHorizontalPlane()
        assertEquals(TrackingState.READY, switchable.trackingState.value)

        productionPort.emitTrackingState(TrackingState.READY)
        productionPort.emitHitResult(prodHit)
        switchable.setVirtualDriverEnabled(false)

        assertFalse(switchable.isVirtualDriverEnabled.value)
        assertTrue(productionPort.isResumed)
        assertEquals(prodHit, switchable.currentHitResult.value)
    }

    @Test
    fun destroy_destroysBothPorts() {
        val productionPort = FakeArSessionPort()
        val virtualDriver = VirtualArSessionDriver()
        val switchable = SwitchableArSessionPort(productionPort, virtualDriver)

        switchable.setVirtualDriverEnabled(true)
        virtualDriver.spawnHorizontalPlane()
        switchable.destroy()

        assertTrue(productionPort.isDestroyed)
        assertEquals(TrackingState.UNINITIALIZED, virtualDriver.trackingState.value)
    }
}

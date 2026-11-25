package com.openarruler.core.ar

import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FakeArSessionPortTest {

    @Test
    fun initialState_isUninitializedAndNoHit() = runTest {
        val fakePort = FakeArSessionPort()

        assertEquals(TrackingState.UNINITIALIZED, fakePort.trackingState.value)
        assertNull(fakePort.currentHitResult.value)
        assertFalse(fakePort.isResumed)
    }

    @Test
    fun emitTrackingState_updatesFlow() = runTest {
        val fakePort = FakeArSessionPort()

        fakePort.emitTrackingState(TrackingState.SEARCHING)
        assertEquals(TrackingState.SEARCHING, fakePort.trackingState.value)

        fakePort.emitTrackingState(TrackingState.READY)
        assertEquals(TrackingState.READY, fakePort.trackingState.value)
    }

    @Test
    fun emitHitResult_updatesFlow() = runTest {
        val fakePort = FakeArSessionPort()
        val hit = HitResult(hitPosition = Vector3D(0.5f, -0.2f, -1.0f), isPlaneTracked = true)

        fakePort.emitHitResult(hit)
        assertEquals(hit, fakePort.currentHitResult.value)

        fakePort.emitHitResult(null)
        assertNull(fakePort.currentHitResult.value)
    }

    @Test
    fun lifecycleMethods_updateFlags() = runTest {
        val fakePort = FakeArSessionPort()

        fakePort.resume()
        assertTrue(fakePort.isResumed)
        assertFalse(fakePort.isPaused)

        fakePort.pause()
        assertTrue(fakePort.isPaused)
        assertFalse(fakePort.isResumed)

        fakePort.destroy()
        assertTrue(fakePort.isDestroyed)
    }

    @Test
    fun hitTest_whenTrackingReadyAndPlaneTracked_returnsHit() = runTest {
        val fakePort = FakeArSessionPort()
        val hit = HitResult(hitPosition = Vector3D(1.0f, 2.0f, -0.5f), isPlaneTracked = true)
        fakePort.emitTrackingState(TrackingState.READY)
        fakePort.emitHitResult(hit)

        val result = fakePort.hitTest(100f, 200f)
        assertEquals(hit, result)
        assertEquals(hit, fakePort.currentHitResult.value)
    }

    @Test
    fun hitTest_whenNotTrackingReady_returnsNullPerAdr0003() = runTest {
        val fakePort = FakeArSessionPort()
        val hit = HitResult(hitPosition = Vector3D(1.0f, 2.0f, -0.5f), isPlaneTracked = true)
        fakePort.emitTrackingState(TrackingState.SEARCHING)
        fakePort.emitHitResult(hit)

        val result = fakePort.hitTest(100f, 200f)
        assertNull(result)
        assertNull(fakePort.currentHitResult.value)
    }

    @Test
    fun hitTest_whenPlaneNotTracked_returnsNullPerAdr0003() = runTest {
        val fakePort = FakeArSessionPort()
        val hit = HitResult(hitPosition = Vector3D(1.0f, 2.0f, -0.5f), isPlaneTracked = false)
        fakePort.emitTrackingState(TrackingState.READY)
        fakePort.emitHitResult(hit)

        val result = fakePort.hitTest(100f, 200f)
        assertNull(result)
        assertNull(fakePort.currentHitResult.value)
    }

    @Test
    fun projectToScreen_defaultsToScreenCenterWhenMatchingHitResult() {
        val fakePort = FakeArSessionPort()
        val hit = HitResult(hitPosition = Vector3D(1.0f, 2.0f, -0.5f), isPlaneTracked = true)
        fakePort.emitHitResult(hit)

        val projected = fakePort.projectToScreen(
            position = Vector3D(1.0f, 2.0f, -0.5f),
            viewport = ViewportSize(width = 1080, height = 1920),
        )

        assertEquals(ScreenPosition(540f, 960f), projected)
    }

    @Test
    fun projectToScreen_usesConfiguredProjectionMapping() {
        val fakePort = FakeArSessionPort()
        val pos = Vector3D(0.5f, 0.5f, -1.0f)
        fakePort.setScreenProjection(pos, ScreenPosition(200f, 300f))

        val projected = fakePort.projectToScreen(
            position = pos,
            viewport = ViewportSize(width = 1080, height = 1920),
        )

        assertEquals(ScreenPosition(200f, 300f), projected)
    }

    @Test(expected = IllegalArgumentException::class)
    fun viewportSize_rejectsNonPositiveDimensions() {
        ViewportSize(width = 0, height = 1920)
    }
}

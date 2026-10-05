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
}

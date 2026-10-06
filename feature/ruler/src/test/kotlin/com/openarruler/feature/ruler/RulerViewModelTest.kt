package com.openarruler.feature.ruler

import com.openarruler.core.ar.FakeArSessionPort
import com.openarruler.core.ar.HitResult
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RulerViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeArPort: FakeArSessionPort
    private lateinit var viewModel: RulerViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeArPort = FakeArSessionPort()
        viewModel = RulerViewModel(fakeArPort)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialState_requiresCameraPermissionAndUninitialized() {
        val state = viewModel.uiState.value
        assertFalse(state.hasCameraPermission)
        assertEquals(TrackingState.UNINITIALIZED, state.trackingState)
        assertFalse(state.hasValidHit)
    }

    @Test
    fun onCameraPermissionResult_whenGranted_updatesState() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hasCameraPermission)
    }

    @Test
    fun trackingStateAndHitResult_propagateToUiState() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(TrackingState.READY, state.trackingState)
        assertTrue(state.hasValidHit)
        assertTrue(state.isReticleLocked)
        assertFalse(state.showScanGuidance)
        assertEquals(R.string.tracking_ready, state.guidanceMessageResId)
    }

    @Test
    fun whenTrackingStateNotReady_hasValidHitIsFalseEvenWithHitResult() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.SEARCHING)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.hasValidHit)
        assertFalse(state.isReticleLocked)
        assertTrue(state.showScanGuidance)
        assertEquals(R.string.tracking_searching, state.guidanceMessageResId)
    }

    @Test
    fun whenTrackingStateReady_butHitResultNull_promptsAimAtPlaneGuidance() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(null)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.hasValidHit)
        assertFalse(state.isReticleLocked)
        assertTrue(state.showScanGuidance)
        assertEquals(R.string.guidance_aim_at_plane, state.guidanceMessageResId)
    }

    @Test
    fun whenHitResultIsNotPlaneTracked_hasValidHitIsFalse() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f), isPlaneTracked = false))
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.hasValidHit)
        assertFalse(state.isReticleLocked)
        assertTrue(state.showScanGuidance)
    }
}

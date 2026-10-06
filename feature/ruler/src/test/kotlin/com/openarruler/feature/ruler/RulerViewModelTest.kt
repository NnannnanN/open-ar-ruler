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
        assertFalse(state.showScanGuidance)
    }

    @Test
    fun whenTrackingStateNotReady_hasValidHitIsFalseEvenWithHitResult() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.SEARCHING)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.hasValidHit)
        assertTrue(state.showScanGuidance)
    }

    @Test
    fun whenTrackingStateReady_butHitResultNull_promptsAimAtPlaneGuidance() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(null)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.hasValidHit)
        assertTrue(state.showScanGuidance)
    }

    @Test
    fun whenHitResultIsNotPlaneTracked_hasValidHitIsFalse() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f), isPlaneTracked = false))
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.hasValidHit)
        assertTrue(state.showScanGuidance)
    }

    @Test
    fun onPlaceAnchor_whenNoValidHit_doesNothing() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.SEARCHING)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.anchors.isEmpty())
        assertFalse(viewModel.uiState.value.isMeasuring)
    }

    @Test
    fun onPlaceAnchor_firstTap_placesStartAnchorAndEntersMeasuringState() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.anchors.size)
        assertEquals(Vector3D(0f, 0f, -1f), state.anchors.first().position)
        assertTrue(state.isMeasuring)
        assertTrue(state.canUndo)
        assertTrue(state.canReset)
        assertEquals(1, state.anchorPlacementCount)
    }

    @Test
    fun movingCamera_whileMeasuring_updatesPreviewDistanceDynamically() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        // Move camera to a point 50 cm away: dx=0.3, dy=0.4, dz=0 -> distance = 0.5m
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.4f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(50.0f, state.previewDistance.inCentimeters, 1e-4f)
        assertEquals("50.0 cm", state.previewDistanceText)
    }

    @Test
    fun onPlaceAnchor_secondTap_confirmsRulerSegmentAndFinalizesMeasurement() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        // 1st anchor
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        // Move to 2nd point (50cm away)
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.4f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        // 2nd anchor
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(2, state.anchors.size)
        assertEquals(1, state.rulerSegments.size)
        assertEquals(50.0f, state.rulerSegments.first().distance.inCentimeters, 1e-4f)
        assertEquals("50.0 cm", state.previewDistanceText)
        assertFalse(state.isMeasuring)
        assertFalse(state.canPlaceAnchor)
        assertEquals(2, state.anchorPlacementCount)
    }

    @Test
    fun onUndo_revertsToPreviousAnchorState() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onPlaceAnchor() // 1st
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.4f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.onPlaceAnchor() // 2nd
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.anchors.size)

        // Undo 2nd anchor
        viewModel.onUndo()
        testDispatcher.scheduler.advanceUntilIdle()

        val undo1State = viewModel.uiState.value
        assertEquals(1, undo1State.anchors.size)
        assertTrue(undo1State.rulerSegments.isEmpty())
        assertTrue(undo1State.isMeasuring)
        assertTrue(undo1State.canPlaceAnchor)

        // Undo 1st anchor
        viewModel.onUndo()
        testDispatcher.scheduler.advanceUntilIdle()

        val undo2State = viewModel.uiState.value
        assertTrue(undo2State.anchors.isEmpty())
        assertFalse(undo2State.isMeasuring)
        assertFalse(undo2State.canUndo)
    }

    @Test
    fun onReset_clearsAllAnchorsAndSegments() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onPlaceAnchor() // 1st
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.4f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.onPlaceAnchor() // 2nd
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onReset()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.anchors.isEmpty())
        assertTrue(state.rulerSegments.isEmpty())
        assertFalse(state.isMeasuring)
        assertFalse(state.canUndo)
        assertFalse(state.canReset)
    }
}

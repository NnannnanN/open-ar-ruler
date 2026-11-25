package com.openarruler.feature.ruler

import com.openarruler.core.ar.FakeArSessionPort
import com.openarruler.core.ar.HitResult
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun onPlaceAnchor_whenNoValidHit_doesNothingAndEmitsNoEvent() = runTest {
        val events = mutableListOf<Unit>()
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.anchorPlacedEvents.collect { events.add(it) }
        }

        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.SEARCHING)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.anchors.isEmpty())
        assertFalse(viewModel.uiState.value.isMeasuring)
        assertTrue(events.isEmpty())
        collectJob.cancel()
    }

    @Test
    fun onPlaceAnchor_firstTap_placesStartAnchorAndEmitsEvent() = runTest {
        val events = mutableListOf<Unit>()
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.anchorPlacedEvents.collect { events.add(it) }
        }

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
        assertEquals(1, events.size)
        collectJob.cancel()
    }

    @Test
    fun movingReticle_whileMeasuring_updatesPreviewDistanceAndClearsOnHitLoss() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        // Move reticle to a Detected Plane position 50 cm away: dx=0.3, dy=0.4, dz=0 -> distance = 0.5m
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.4f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        val measuringState = viewModel.uiState.value
        assertEquals(50.0f, measuringState.previewDistance!!.inCentimeters, 1e-4f)
        assertEquals("50.0 cm", measuringState.previewDistanceText)
        assertEquals("50.0 cm", measuringState.displayedDistanceText)

        // Losing valid Detected Plane hit clears unconfirmed Preview Segment distance
        fakeArPort.emitHitResult(null)
        testDispatcher.scheduler.advanceUntilIdle()

        val offPlaneState = viewModel.uiState.value
        assertTrue(offPlaneState.isMeasuring)
        assertNull(offPlaneState.previewDistance)
        assertNull(offPlaneState.previewDistanceText)
    }

    @Test
    fun onPlaceAnchor_secondTap_confirmsRulerSegmentClearsPreviewAndEmitsSecondEvent() = runTest {
        val events = mutableListOf<Unit>()
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.anchorPlacedEvents.collect { events.add(it) }
        }

        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        // Start anchor
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        // Move reticle to end anchor position (50cm away)
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.4f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        // End anchor
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(2, state.anchors.size)
        assertEquals(1, state.rulerSegments.size)
        assertEquals(50.0f, state.rulerSegments.first().distance.inCentimeters, 1e-4f)
        assertNull(state.previewDistance)
        assertNull(state.previewDistanceText)
        assertEquals("50.0 cm", state.displayedDistanceText)
        assertFalse(state.isMeasuring)
        assertFalse(state.canPlaceAnchor)
        assertEquals(2, events.size)

        // Extra tap after completion does not emit another event
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, events.size)
        collectJob.cancel()
    }
}

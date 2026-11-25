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
    fun onPlaceAnchor_secondTap_confirmsRulerSegmentAndContinuesMeasuringFromLatestAnchor() = runTest {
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

        // Move reticle to second anchor position (50cm away)
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.4f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        // Second anchor
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(2, state.anchors.size)
        assertEquals(1, state.rulerSegments.size)
        assertEquals("anchor-2", state.latestAnchor?.id)
        assertEquals(50.0f, state.rulerSegments.first().distance.inCentimeters, 1e-4f)
        assertEquals(50.0f, state.confirmedTotalDistance.inCentimeters, 1e-4f)
        assertEquals(0.0f, state.previewDistance!!.inCentimeters, 1e-4f)
        assertEquals("50.0 cm", state.displayedDistanceText)
        assertTrue(state.isMeasuring)
        assertTrue(state.canPlaceAnchor)
        assertEquals(2, events.size)
        collectJob.cancel()
    }

    @Test
    fun polylineMeasurement_placingThirdAndFourthAnchors_updatesAccumulatedDistanceInRealTime() = runTest {
        val events = mutableListOf<Unit>()
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.anchorPlacedEvents.collect { events.add(it) }
        }

        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)

        // Anchor 1: (0, 0, -1)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        // Anchor 2: (0.3, 0.4, -1) -> segment 1 = 50 cm
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.4f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        // Move reticle 30 cm along Z to (0.3, 0.4, -1.3) -> preview = 30 cm, accumulated total = 80 cm
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.4f, -1.3f)))
        testDispatcher.scheduler.advanceUntilIdle()

        val aimingThird = viewModel.uiState.value
        assertEquals(50.0f, aimingThird.confirmedTotalDistance.inCentimeters, 1e-4f)
        assertEquals(30.0f, aimingThird.previewDistance!!.inCentimeters, 1e-4f)
        assertEquals("30.0 cm", aimingThird.previewDistanceText)
        assertEquals("80.0 cm", aimingThird.displayedDistanceText)

        // Anchor 3: confirms second segment (30 cm), confirmed total = 80 cm
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        val afterThird = viewModel.uiState.value
        assertEquals(3, afterThird.anchors.size)
        assertEquals(2, afterThird.rulerSegments.size)
        assertEquals(50.0f, afterThird.rulerSegments[0].distance.inCentimeters, 1e-4f)
        assertEquals(30.0f, afterThird.rulerSegments[1].distance.inCentimeters, 1e-4f)
        assertEquals(80.0f, afterThird.confirmedTotalDistance.inCentimeters, 1e-4f)
        assertEquals("80.0 cm", afterThird.displayedDistanceText)
        assertEquals(3, events.size)

        // Move reticle 40 cm along Y to (0.3, 0.8, -1.3) -> preview = 40 cm, accumulated total = 120 cm
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.8f, -1.3f)))
        testDispatcher.scheduler.advanceUntilIdle()

        val aimingFourth = viewModel.uiState.value
        assertEquals(40.0f, aimingFourth.previewDistance!!.inCentimeters, 1e-4f)
        assertEquals("120.0 cm", aimingFourth.displayedDistanceText)

        // Losing valid plane hit clears preview and falls back to confirmed accumulated distance (80.0 cm)
        fakeArPort.emitHitResult(null)
        testDispatcher.scheduler.advanceUntilIdle()

        val offPlane = viewModel.uiState.value
        assertNull(offPlane.previewDistance)
        assertNull(offPlane.previewDistanceText)
        assertEquals("80.0 cm", offPlane.displayedDistanceText)
        assertFalse(offPlane.canPlaceAnchor)

        // Re-acquire plane hit and place Anchor 4 -> confirmed total = 120 cm
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.8f, -1.3f)))
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        val afterFourth = viewModel.uiState.value
        assertEquals(4, afterFourth.anchors.size)
        assertEquals(3, afterFourth.rulerSegments.size)
        assertEquals(120.0f, afterFourth.confirmedTotalDistance.inCentimeters, 1e-4f)
        assertEquals("120.0 cm", afterFourth.displayedDistanceText)
        assertEquals(4, events.size)
        collectJob.cancel()
    }
}

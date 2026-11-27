package com.openarruler.feature.ruler

import com.openarruler.core.ar.FakeArSessionPort
import com.openarruler.core.ar.HitResult
import com.openarruler.core.domain.InMemoryMeasurementUnitRepository
import com.openarruler.core.domain.MeasurementState
import com.openarruler.core.domain.MeasurementUnit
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

        // Move reticle 40 cm along Y to (0.3, 0.8, -1.3) -> preview = 40 cm, accumulated total = 1.20 m
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.8f, -1.3f)))
        testDispatcher.scheduler.advanceUntilIdle()

        val aimingFourth = viewModel.uiState.value
        assertEquals(40.0f, aimingFourth.previewDistance!!.inCentimeters, 1e-4f)
        assertEquals("1.20 m", aimingFourth.displayedDistanceText)

        // Losing valid plane hit clears preview and falls back to confirmed accumulated distance (80.0 cm)
        fakeArPort.emitHitResult(null)
        testDispatcher.scheduler.advanceUntilIdle()

        val offPlane = viewModel.uiState.value
        assertNull(offPlane.previewDistance)
        assertNull(offPlane.previewDistanceText)
        assertEquals("80.0 cm", offPlane.displayedDistanceText)
        assertFalse(offPlane.canPlaceAnchor)

        // Re-acquire plane hit and place Anchor 4 -> confirmed total = 1.20 m
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.8f, -1.3f)))
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        val afterFourth = viewModel.uiState.value
        assertEquals(4, afterFourth.anchors.size)
        assertEquals(3, afterFourth.rulerSegments.size)
        assertEquals(120.0f, afterFourth.confirmedTotalDistance.inCentimeters, 1e-4f)
        assertEquals("1.20 m", afterFourth.displayedDistanceText)
        assertEquals(4, events.size)
        collectJob.cancel()
    }

    @Test
    fun undoAndClear_whenIdle_areDisabledAndNoOp() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        val initial = viewModel.uiState.value
        assertFalse(initial.canUndo)
        assertFalse(initial.canClear)

        viewModel.onUndo()
        viewModel.onClear()
        testDispatcher.scheduler.advanceUntilIdle()

        val after = viewModel.uiState.value
        assertTrue(after.anchors.isEmpty())
        assertFalse(after.isMeasuring)
        assertFalse(after.canUndo)
        assertFalse(after.canClear)
    }

    @Test
    fun onUndo_removesLatestAnchorAndReconnectsPreviewSegmentToPreviousAnchor() = runTest {
        val p1 = Vector3D(0f, 0f, -1f)
        val p2 = Vector3D(0.3f, 0.4f, -1f) // 50 cm from p1
        val p3 = Vector3D(0.3f, 0.4f, -1.3f) // 30 cm from p2
        val newReticleTarget = Vector3D(0.3f, 0.8f, -1f) // 40 cm from p2

        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)

        // Place 3 anchors (2 confirmed segments: 50 cm + 30 cm = 80 cm)
        placeAnchorAt(p1)
        placeAnchorAt(p2)
        placeAnchorAt(p3)

        assertTrue(viewModel.uiState.value.canUndo)
        assertTrue(viewModel.uiState.value.canClear)
        assertEquals(3, viewModel.uiState.value.anchors.size)
        assertEquals(2, viewModel.uiState.value.rulerSegments.size)

        // Move reticle to new target and undo 3rd anchor -> preview reconnects from p2 (40 cm), total = 90 cm
        fakeArPort.emitHitResult(HitResult(newReticleTarget))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onUndo()
        testDispatcher.scheduler.advanceUntilIdle()

        val afterFirstUndo = viewModel.uiState.value
        assertEquals(2, afterFirstUndo.anchors.size)
        assertEquals(1, afterFirstUndo.rulerSegments.size)
        assertEquals("anchor-2", afterFirstUndo.latestAnchor?.id)
        assertEquals(50.0f, afterFirstUndo.confirmedTotalDistance.inCentimeters, 1e-4f)
        assertEquals(40.0f, afterFirstUndo.previewDistance!!.inCentimeters, 1e-4f)
        assertEquals("40.0 cm", afterFirstUndo.previewDistanceText)
        assertEquals("90.0 cm", afterFirstUndo.displayedDistanceText)
        assertTrue(afterFirstUndo.canUndo)
        assertTrue(afterFirstUndo.canClear)

        // Re-place 3rd anchor at newReticleTarget -> confirmed total = 90 cm
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        val afterRePlace = viewModel.uiState.value
        assertEquals(3, afterRePlace.anchors.size)
        assertEquals(2, afterRePlace.rulerSegments.size)
        assertEquals(90.0f, afterRePlace.confirmedTotalDistance.inCentimeters, 1e-4f)
        assertEquals("90.0 cm", afterRePlace.displayedDistanceText)

        // Undo 3 times back to Idle -> canUndo and canClear become false
        viewModel.onUndo()
        viewModel.onUndo()
        viewModel.onUndo()
        testDispatcher.scheduler.advanceUntilIdle()

        val backToIdle = viewModel.uiState.value
        assertTrue(backToIdle.anchors.isEmpty())
        assertTrue(backToIdle.rulerSegments.isEmpty())
        assertFalse(backToIdle.isMeasuring)
        assertFalse(backToIdle.canUndo)
        assertFalse(backToIdle.canClear)
        assertNull(backToIdle.previewDistance)
        assertEquals("0.0 cm", backToIdle.displayedDistanceText)
        assertTrue(backToIdle.canPlaceAnchor)
    }

    @Test
    fun onClear_removesAllAnchorsAndSegmentsAndResetsToInitialAimingState() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)

        placeAnchorAt(Vector3D(0f, 0f, -1f))
        placeAnchorAt(Vector3D(0.3f, 0.4f, -1f))

        assertEquals(2, viewModel.uiState.value.anchors.size)
        assertTrue(viewModel.uiState.value.canClear)

        viewModel.onClear()
        testDispatcher.scheduler.advanceUntilIdle()

        val cleared = viewModel.uiState.value
        assertTrue(cleared.anchors.isEmpty())
        assertTrue(cleared.rulerSegments.isEmpty())
        assertNull(cleared.latestAnchor)
        assertFalse(cleared.isMeasuring)
        assertFalse(cleared.canUndo)
        assertFalse(cleared.canClear)
        assertNull(cleared.previewDistance)
        assertEquals("0.0 cm", cleared.displayedDistanceText)
        assertTrue(cleared.hasValidHit)
        assertTrue(cleared.canPlaceAnchor)
    }

    @Test
    fun initialUnit_isInferredFromCountryCodeAndPersistedOnFirstLaunch() = runTest {
        val usRepository = InMemoryMeasurementUnitRepository()
        val usViewModel = RulerViewModel(
            arSessionPort = fakeArPort,
            unitRepository = usRepository,
            defaultCountryCode = "US",
        )
        val jpRepository = InMemoryMeasurementUnitRepository()
        val jpViewModel = RulerViewModel(
            arSessionPort = fakeArPort,
            unitRepository = jpRepository,
            defaultCountryCode = "JP",
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(MeasurementUnit.IMPERIAL, usViewModel.uiState.value.measurementUnit)
        assertEquals(MeasurementUnit.IMPERIAL, usRepository.loadSavedUnit())
        assertEquals("0.0 in", usViewModel.uiState.value.displayedDistanceText)
        assertEquals(MeasurementUnit.METRIC, jpViewModel.uiState.value.measurementUnit)
        assertEquals(MeasurementUnit.METRIC, jpRepository.loadSavedUnit())
        assertEquals("0.0 cm", jpViewModel.uiState.value.displayedDistanceText)

        // Recreating after a per-app language switch (country-less locale) preserves the initial unit
        val recreatedAfterLanguageSwitch = RulerViewModel(
            arSessionPort = fakeArPort,
            unitRepository = usRepository,
            defaultCountryCode = "",
        )
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(MeasurementUnit.IMPERIAL, recreatedAfterLanguageSwitch.uiState.value.measurementUnit)
    }

    @Test
    fun savedUnitPreference_takesPrecedenceOverCountryCode() = runTest {
        val repository = InMemoryMeasurementUnitRepository(savedUnit = MeasurementUnit.IMPERIAL)
        val vm = RulerViewModel(
            arSessionPort = fakeArPort,
            unitRepository = repository,
            defaultCountryCode = "JP",
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(MeasurementUnit.IMPERIAL, vm.uiState.value.measurementUnit)
        assertEquals("0.0 in", vm.uiState.value.displayedDistanceText)
    }

    @Test
    fun onToggleMeasurementUnit_persistsPreferenceAndImmediatelyReformatsDistances() = runTest {
        val repository = InMemoryMeasurementUnitRepository()
        val vm = RulerViewModel(
            arSessionPort = fakeArPort,
            unitRepository = repository,
            defaultCountryCode = "JP",
        )
        vm.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)

        // Anchor 1 at origin, reticle 0.254 m (25.4 cm = 10.0 in) away
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()
        vm.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()

        fakeArPort.emitHitResult(HitResult(Vector3D(0.254f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(MeasurementUnit.METRIC, vm.uiState.value.measurementUnit)
        assertEquals("25.4 cm", vm.uiState.value.previewDistanceText)
        assertEquals("25.4 cm", vm.uiState.value.displayedDistanceText)

        // Toggle to Imperial -> persists and updates both preview and displayed distance
        vm.onToggleMeasurementUnit()
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(MeasurementUnit.IMPERIAL, vm.uiState.value.measurementUnit)
        assertEquals(MeasurementUnit.IMPERIAL, repository.loadSavedUnit())
        assertEquals("10.0 in", vm.uiState.value.previewDistanceText)
        assertEquals("10.0 in", vm.uiState.value.displayedDistanceText)

        // Toggle back to Metric -> persists and reverts formatting
        vm.onToggleMeasurementUnit()
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(MeasurementUnit.METRIC, vm.uiState.value.measurementUnit)
        assertEquals(MeasurementUnit.METRIC, repository.loadSavedUnit())
        assertEquals("25.4 cm", vm.uiState.value.previewDistanceText)
        assertEquals("25.4 cm", vm.uiState.value.displayedDistanceText)
    }

    @Test
    fun trackingLoss_preservesAnchorsSuspendsOperationsAndShowsTrackingLostWarning() = runTest {
        val events = mutableListOf<Unit>()
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.anchorPlacedEvents.collect { events.add(it) }
        }

        val p1 = Vector3D(0f, 0f, -1f)
        val p2 = Vector3D(0.3f, 0.4f, -1f) // 50.0 cm

        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        placeAnchorAt(p1)
        placeAnchorAt(p2)
        assertEquals(2, events.size)

        // Tracking lost while a hit position was previously present
        fakeArPort.emitTrackingState(TrackingState.LOST)
        testDispatcher.scheduler.advanceUntilIdle()

        val lostState = viewModel.uiState.value
        assertTrue(lostState.measurementState is MeasurementState.Suspended)
        assertTrue(lostState.isTrackingLost)
        assertTrue(lostState.showTrackingLostWarning)
        assertFalse(lostState.showScanGuidance)
        assertFalse(lostState.hasValidHit)
        assertFalse(lostState.canPlaceAnchor)
        assertFalse(lostState.canUndo)
        assertFalse(lostState.canClear)
        assertTrue(lostState.canShareResult)
        assertEquals(2, lostState.anchors.size)
        assertEquals(1, lostState.rulerSegments.size)
        assertNull(lostState.previewDistance)
        assertEquals("50.0 cm", lostState.displayedDistanceText)

        // Attempted mutations during tracking loss are safely ignored
        viewModel.onPlaceAnchor()
        viewModel.onUndo()
        viewModel.onClear()
        testDispatcher.scheduler.advanceUntilIdle()

        val stillProtected = viewModel.uiState.value
        assertEquals(2, stillProtected.anchors.size)
        assertEquals(1, stillProtected.rulerSegments.size)
        assertEquals(2, events.size)
        collectJob.cancel()
    }

    @Test
    fun trackingRecovery_automaticallyResumesMeasurementWithPreservedAnchors() = runTest {
        val p1 = Vector3D(0f, 0f, -1f)
        val p2 = Vector3D(0.3f, 0.4f, -1f) // 50.0 cm
        val p3 = Vector3D(0.3f, 0.4f, -1.3f) // +30.0 cm

        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        placeAnchorAt(p1)
        placeAnchorAt(p2)

        // Transition: READY -> LOST -> SEARCHING -> READY
        fakeArPort.emitTrackingState(TrackingState.LOST)
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isTrackingLost)

        fakeArPort.emitTrackingState(TrackingState.SEARCHING)
        fakeArPort.emitHitResult(null)
        testDispatcher.scheduler.advanceUntilIdle()

        val searchingState = viewModel.uiState.value
        assertFalse(searchingState.isTrackingLost)
        assertFalse(searchingState.showTrackingLostWarning)
        assertTrue(searchingState.showScanGuidance)
        assertTrue(searchingState.measurementState is MeasurementState.Measuring)
        assertEquals(2, searchingState.anchors.size)
        assertFalse(searchingState.canPlaceAnchor)
        assertTrue(searchingState.canUndo)
        assertTrue(searchingState.canClear)

        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(p3, isPlaneTracked = true))
        testDispatcher.scheduler.advanceUntilIdle()

        val recoveredState = viewModel.uiState.value
        assertFalse(recoveredState.isTrackingLost)
        assertFalse(recoveredState.showTrackingLostWarning)
        assertFalse(recoveredState.showScanGuidance)
        assertTrue(recoveredState.canPlaceAnchor)
        assertEquals(2, recoveredState.anchors.size)
        assertEquals("30.0 cm", recoveredState.previewDistanceText)
        assertEquals("80.0 cm", recoveredState.displayedDistanceText)

        // Placing 3rd anchor works seamlessly after recovery
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.anchors.size)
        assertEquals(2, viewModel.uiState.value.rulerSegments.size)
        assertEquals("80.0 cm", viewModel.uiState.value.displayedDistanceText)
    }

    @Test
    fun canShareResult_isEnabledOnlyWhenAtLeastOneRulerSegmentIsConfirmed() = runTest {
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f)))
        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(viewModel.uiState.value.canShareResult)

        // 1 anchor -> 0 confirmed segments
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.canShareResult)

        // 2 anchors -> 1 confirmed segment
        placeAnchorAt(Vector3D(0.3f, 0.4f, -1f))
        assertTrue(viewModel.uiState.value.canShareResult)

        // Clear -> disabled again
        viewModel.onClear()
        testDispatcher.scheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.canShareResult)
    }

    @Test
    fun trackingLoss_blocksImmediateMutationsBeforeUiStateRecomposition() = runTest {
        val p1 = Vector3D(0f, 0f, -1f)
        val p2 = Vector3D(0.3f, 0.4f, -1f)

        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        placeAnchorAt(p1)
        placeAnchorAt(p2)

        // Emit LOST and invoke mutations synchronously before the combine collector runs
        fakeArPort.emitTrackingState(TrackingState.LOST)
        viewModel.onPlaceAnchor()
        viewModel.onUndo()
        viewModel.onClear()
        testDispatcher.scheduler.advanceUntilIdle()

        val protected = viewModel.uiState.value
        assertTrue(protected.measurementState is MeasurementState.Suspended)
        assertEquals(2, protected.anchors.size)
        assertEquals(1, protected.rulerSegments.size)
        assertEquals("50.0 cm", protected.displayedDistanceText)
    }

    private fun placeAnchorAt(position: Vector3D) {
        fakeArPort.emitHitResult(HitResult(position))
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.onPlaceAnchor()
        testDispatcher.scheduler.advanceUntilIdle()
    }
}

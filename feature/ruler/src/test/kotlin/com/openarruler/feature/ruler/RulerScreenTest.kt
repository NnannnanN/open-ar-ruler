package com.openarruler.feature.ruler

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.openarruler.core.ar.FakeArSessionPort
import com.openarruler.core.ar.HitResult
import com.openarruler.core.ar.ScreenPosition
import com.openarruler.core.domain.Anchor
import com.openarruler.core.domain.Distance
import com.openarruler.core.domain.MeasurementState
import com.openarruler.core.domain.RulerSegment
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import com.openarruler.feature.ruler.ui.CameraPermissionContent
import com.openarruler.feature.ruler.ui.RulerMeasurementContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RulerScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun cameraPermissionContent_displaysRequiredElements() {
        composeTestRule.setContent {
            CameraPermissionContent(onRequestPermission = {})
        }

        composeTestRule.onNodeWithTag("camera_permission_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("grant_permission_button").assertIsDisplayed()
    }

    @Test
    fun rulerMeasurementContent_displaysReticleAndControls() {
        val state = RulerUiState(
            hasCameraPermission = true,
            previewDistance = Distance.fromCentimeters(12.5f),
        )

        composeTestRule.setContent {
            RulerMeasurementContent(uiState = state)
        }

        composeTestRule.onNodeWithTag("reticle_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tracking_state_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("distance_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("12.5 cm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsDisplayed()
    }

    @Test
    fun whenPlaneNotDetected_reticleIsSearchingAndPlaceButtonIsDisabledAndScanGuidanceDisplayed() {
        val state = RulerUiState(
            hasCameraPermission = true,
            trackingState = TrackingState.SEARCHING,
            hasValidHit = false,
        )

        composeTestRule.setContent {
            RulerMeasurementContent(uiState = state)
        }

        composeTestRule.onNodeWithTag("reticle_searching").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reticle_snapped").assertDoesNotExist()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("plane_scan_guidance").assertIsDisplayed()
    }

    @Test
    fun whenPlaneDetectedAndSnapped_reticleIsSnappedAndPlaceButtonIsEnabledAndScanGuidanceHidden() {
        val state = RulerUiState(
            hasCameraPermission = true,
            trackingState = TrackingState.READY,
            hasValidHit = true,
        )

        composeTestRule.setContent {
            RulerMeasurementContent(uiState = state)
        }

        composeTestRule.onNodeWithTag("reticle_snapped").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reticle_searching").assertDoesNotExist()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()
        composeTestRule.onNodeWithTag("plane_scan_guidance").assertDoesNotExist()
    }

    @Test
    fun whenPlaneDetectedSomewhere_butReticleNotSnapped_promptsAimAtPlaneGuidance() {
        val state = RulerUiState(
            hasCameraPermission = true,
            trackingState = TrackingState.READY,
            hasValidHit = false,
        )

        composeTestRule.setContent {
            RulerMeasurementContent(uiState = state)
        }

        composeTestRule.onNodeWithTag("reticle_searching").assertIsDisplayed()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("plane_scan_guidance").assertIsDisplayed()
    }

    @Test
    fun fakeArSession_integration_planeHitTransitionsUpdateReticleAndButton() {
        val fakeArPort = FakeArSessionPort()
        val viewModel = RulerViewModel(arSessionPort = fakeArPort)
        viewModel.onCameraPermissionResult(granted = true)

        composeTestRule.setContent {
            val uiState = viewModel.uiState.collectAsState().value
            RulerMeasurementContent(uiState = uiState)
        }

        // 1. Initial / Searching: Not hit
        fakeArPort.emitTrackingState(TrackingState.SEARCHING)
        fakeArPort.emitHitResult(null)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reticle_searching").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reticle_snapped").assertDoesNotExist()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("plane_scan_guidance").assertIsDisplayed()

        // 2. Hit detected on plane
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f), isPlaneTracked = true))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reticle_snapped").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reticle_searching").assertDoesNotExist()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()
        composeTestRule.onNodeWithTag("plane_scan_guidance").assertDoesNotExist()

        // 3. Hit lost (air / off plane)
        fakeArPort.emitHitResult(null)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reticle_searching").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reticle_snapped").assertDoesNotExist()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("plane_scan_guidance").assertIsDisplayed()
    }

    @Test
    fun whenStartAnchorPlaced_previewSegmentAndDynamicDistanceAreDisplayed() {
        val startAnchor = Anchor("anchor-1", Vector3D(0f, 0f, -1f))
        val state = RulerUiState(
            hasCameraPermission = true,
            hasValidHit = true,
            trackingState = TrackingState.READY,
            measurementState = MeasurementState.Measuring(startAnchor),
            previewDistance = Distance.fromCentimeters(35.0f),
        )

        composeTestRule.setContent {
            RulerMeasurementContent(
                uiState = state,
                projectToScreen = { _, _ -> ScreenPosition(200f, 400f) },
            )
        }

        composeTestRule.onNodeWithTag("preview_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("anchor_anchor-1").assertExists()
        composeTestRule.onNodeWithTag("preview_distance_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("distance_card").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("35.0 cm").assertCountEquals(2)
    }

    @Test
    fun whenMeasuringWithoutValidPlaneHit_previewSegmentIsNotDisplayed() {
        val startAnchor = Anchor("anchor-1", Vector3D(0f, 0f, -1f))
        val state = RulerUiState(
            hasCameraPermission = true,
            hasValidHit = false,
            trackingState = TrackingState.READY,
            measurementState = MeasurementState.Measuring(startAnchor),
            previewDistance = null,
        )

        composeTestRule.setContent {
            RulerMeasurementContent(
                uiState = state,
                projectToScreen = { _, _ -> ScreenPosition(200f, 400f) },
            )
        }

        composeTestRule.onNodeWithTag("anchor_anchor-1").assertExists()
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertDoesNotExist()
        composeTestRule.onNodeWithTag("preview_distance_label").assertDoesNotExist()
    }

    @Test
    fun whenRulerSegmentConfirmed_fixedDistanceLabelAndSegmentAreDisplayed() {
        val start = Anchor("anchor-1", Vector3D(0f, 0f, -1f))
        val end = Anchor("anchor-2", Vector3D(0.3f, 0.4f, -1f))
        val segment = RulerSegment(start = start, end = end)
        val state = RulerUiState(
            hasCameraPermission = true,
            hasValidHit = true,
            trackingState = TrackingState.READY,
            measurementState = MeasurementState.Completed(segment),
            previewDistance = null,
        )

        composeTestRule.setContent {
            RulerMeasurementContent(
                uiState = state,
                projectToScreen = { pos, _ ->
                    if (pos == start.position) ScreenPosition(100f, 200f) else ScreenPosition(300f, 400f)
                },
            )
        }

        composeTestRule.onNodeWithTag("ruler_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("segment_distance_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertDoesNotExist()
        composeTestRule.onNodeWithTag("distance_card").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("50.0 cm").assertCountEquals(2)
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsNotEnabled()
    }

    @Test
    fun whenAnchorPlaced_triggersHapticsAndReticleAnimation_andDoesNotReplayOnRecomposition() {
        val fakeArPort = FakeArSessionPort()
        val viewModel = RulerViewModel(arSessionPort = fakeArPort)
        viewModel.onCameraPermissionResult(granted = true)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f), isPlaneTracked = true))

        val hapticCalls = mutableListOf<HapticFeedbackType>()
        val recordingHaptics = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                hapticCalls.add(hapticFeedbackType)
            }
        }
        var showMeasurement by mutableStateOf(true)

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recordingHaptics) {
                if (showMeasurement) {
                    val uiState = viewModel.uiState.collectAsState().value
                    RulerMeasurementContent(
                        uiState = uiState,
                        anchorPlacedEvents = viewModel.anchorPlacedEvents,
                        onPlaceAnchor = viewModel::onPlaceAnchor,
                        projectToScreen = viewModel::projectToScreen,
                    )
                }
            }
        }

        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reticle_placement_animation").assertDoesNotExist()

        // Place start anchor -> triggers haptics and reticle placement pulse animation
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.mainClock.advanceTimeBy(50L)

        assertEquals(listOf(HapticFeedbackType.LongPress), hapticCalls)
        composeTestRule.onNodeWithTag("reticle_placement_animation").assertExists()

        // Animation completes after 350ms
        composeTestRule.mainClock.advanceTimeBy(400L)
        composeTestRule.onNodeWithTag("reticle_placement_animation").assertDoesNotExist()

        // Re-entering composition must not replay haptics or pulse animation
        showMeasurement = false
        composeTestRule.mainClock.advanceTimeByFrame()
        showMeasurement = true
        composeTestRule.mainClock.advanceTimeBy(50L)

        assertEquals(1, hapticCalls.size)
        composeTestRule.onNodeWithTag("reticle_placement_animation").assertDoesNotExist()
    }

    @Test
    fun headless_twoAnchorMeasurement_fullFlow_verifiesStateTransitionsAndUi() {
        val fakeArPort = FakeArSessionPort()
        val viewModel = RulerViewModel(arSessionPort = fakeArPort)
        viewModel.onCameraPermissionResult(granted = true)

        fakeArPort.setScreenProjection(Vector3D(0f, 0f, -1f), ScreenPosition(150f, 200f))
        fakeArPort.setScreenProjection(Vector3D(0.3f, 0.4f, -1f), ScreenPosition(250f, 300f))
        fakeArPort.setScreenProjection(Vector3D(0.15f, 0.2f, -1f), ScreenPosition(200f, 250f))

        val hapticCalls = mutableListOf<HapticFeedbackType>()
        val recordingHaptics = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                hapticCalls.add(hapticFeedbackType)
            }
        }

        composeTestRule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recordingHaptics) {
                val uiState = viewModel.uiState.collectAsState().value
                RulerMeasurementContent(
                    uiState = uiState,
                    anchorPlacedEvents = viewModel.anchorPlacedEvents,
                    onPlaceAnchor = viewModel::onPlaceAnchor,
                    projectToScreen = viewModel::projectToScreen,
                )
            }
        }

        // 1. Aim at Detected Plane with valid hit
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f), isPlaneTracked = true))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertDoesNotExist()

        // 2. Place start anchor
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, hapticCalls.size)
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("preview_distance_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("anchor_anchor-1").assertExists()

        // 3. Move reticle to end anchor position (50 cm away)
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.4f, -1f), isPlaneTracked = true))
        composeTestRule.waitForIdle()

        composeTestRule.onAllNodesWithText("50.0 cm").assertCountEquals(2)

        // 4. Losing valid Detected Plane hit hides Preview Segment while retaining start anchor
        fakeArPort.emitHitResult(null)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("preview_segment_canvas").assertDoesNotExist()
        composeTestRule.onNodeWithTag("anchor_anchor-1").assertExists()

        // 5. Re-acquire valid hit and place end anchor to confirm Ruler Segment
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.4f, -1f), isPlaneTracked = true))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        assertEquals(2, hapticCalls.size)
        composeTestRule.onNodeWithTag("ruler_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("segment_distance_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertDoesNotExist()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsNotEnabled()
    }
}

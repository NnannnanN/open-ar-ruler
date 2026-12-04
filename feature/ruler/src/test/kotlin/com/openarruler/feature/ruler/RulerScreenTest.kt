package com.openarruler.feature.ruler

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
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
import com.openarruler.core.domain.PolylineMeasurement
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import com.openarruler.feature.ruler.ui.CameraPermissionContent
import com.openarruler.feature.ruler.ui.RulerMeasurementContent
import com.openarruler.feature.ruler.ui.RulerScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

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
            displayedDistance = Distance.fromCentimeters(12.5f),
        )

        composeTestRule.setContent {
            RulerMeasurementContent(uiState = state)
        }

        composeTestRule.onNodeWithTag("reticle_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tracking_state_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("distance_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("total_distance_label").assertTextEquals("Total")
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("12.5 cm")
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
            currentHitPosition = Vector3D(0.35f, 0f, -1f),
            measurementState = MeasurementState.Measuring(PolylineMeasurement(listOf(startAnchor))),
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
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("35.0 cm")
        composeTestRule.onAllNodesWithText("35.0 cm").assertCountEquals(2)
    }

    @Test
    fun whenMeasuringWithoutValidPlaneHit_previewSegmentIsNotDisplayed() {
        val startAnchor = Anchor("anchor-1", Vector3D(0f, 0f, -1f))
        val state = RulerUiState(
            hasCameraPermission = true,
            hasValidHit = false,
            trackingState = TrackingState.READY,
            measurementState = MeasurementState.Measuring(PolylineMeasurement(listOf(startAnchor))),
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
    fun whenPolylineSegmentsConfirmed_individualSegmentLabelsAndAccumulatedTotalAreDisplayed() {
        val p1 = Vector3D(0f, 0f, -1f)
        val p2 = Vector3D(0.3f, 0.4f, -1f) // 50.0 cm
        val p3 = Vector3D(0.3f, 0.4f, -1.3f) // 30.0 cm
        val reticleTarget = Vector3D(0.3f, 0.6f, -1.3f) // 20.0 cm from p3
        val measurement = PolylineMeasurement.EMPTY
            .appendAnchor(p1)
            .appendAnchor(p2)
            .appendAnchor(p3)
        val state = RulerUiState(
            hasCameraPermission = true,
            hasValidHit = true,
            trackingState = TrackingState.READY,
            currentHitPosition = reticleTarget,
            measurementState = MeasurementState.Measuring(measurement),
        )

        composeTestRule.setContent {
            RulerMeasurementContent(
                uiState = state,
                projectToScreen = { pos, _ ->
                    when (pos) {
                        p1 -> ScreenPosition(100f, 200f)
                        p2 -> ScreenPosition(200f, 300f)
                        p3 -> ScreenPosition(300f, 350f)
                        else -> ScreenPosition(150f, 250f)
                    }
                },
            )
        }

        composeTestRule.onNodeWithTag("ruler_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("segment_distance_label_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("segment_distance_label_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("50.0 cm").assertIsDisplayed()
        composeTestRule.onNodeWithText("30.0 cm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("preview_distance_label").assertIsDisplayed()
        composeTestRule.onNodeWithText("20.0 cm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("distance_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("total_distance_label").assertTextEquals("Total")
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("1.00 m")
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()
    }

    @Test
    fun whenEarlierAnchorIsOffScreen_previewSegmentStillRendersFromLatestAnchor() {
        val p1 = Vector3D(0f, 0f, -1f)
        val p2 = Vector3D(0.3f, 0.4f, -1f) // 50.0 cm
        val reticleTarget = Vector3D(0.3f, 0.65f, -1f) // 25.0 cm from p2
        val measurement = PolylineMeasurement.EMPTY
            .appendAnchor(p1)
            .appendAnchor(p2)
        val state = RulerUiState(
            hasCameraPermission = true,
            hasValidHit = true,
            trackingState = TrackingState.READY,
            currentHitPosition = reticleTarget,
            measurementState = MeasurementState.Measuring(measurement),
        )

        composeTestRule.setContent {
            RulerMeasurementContent(
                uiState = state,
                projectToScreen = { pos, _ ->
                    // First anchor is off-screen (null), latest anchor (p2) is visible
                    if (pos == p2) ScreenPosition(200f, 300f) else null
                },
            )
        }

        composeTestRule.onNodeWithTag("preview_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("preview_distance_label").assertIsDisplayed()
        composeTestRule.onNodeWithText("25.0 cm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("75.0 cm")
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
    fun headless_polylineMeasurement_fullFlow_verifiesMultiAnchorSegmentsAndAccumulatedDistance() {
        val fakeArPort = FakeArSessionPort()
        val viewModel = RulerViewModel(arSessionPort = fakeArPort)
        viewModel.onCameraPermissionResult(granted = true)

        val p1 = Vector3D(0f, 0f, -1f)
        val p2 = Vector3D(0.3f, 0.4f, -1f) // seg 1 = 50.0 cm
        val p3 = Vector3D(0.3f, 0.4f, -1.3f) // seg 2 = 30.0 cm
        val p4 = Vector3D(0.3f, 0.8f, -1.3f) // seg 3 = 40.0 cm

        fakeArPort.setScreenProjection(p1, ScreenPosition(100f, 200f))
        fakeArPort.setScreenProjection(p2, ScreenPosition(200f, 250f))
        fakeArPort.setScreenProjection(p3, ScreenPosition(300f, 300f))
        fakeArPort.setScreenProjection(p4, ScreenPosition(350f, 400f))
        fakeArPort.setScreenProjection(p1.midpointTo(p2), ScreenPosition(150f, 225f))
        fakeArPort.setScreenProjection(p2.midpointTo(p3), ScreenPosition(250f, 275f))
        fakeArPort.setScreenProjection(p3.midpointTo(p4), ScreenPosition(325f, 350f))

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
        fakeArPort.emitHitResult(HitResult(p1, isPlaneTracked = true))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertDoesNotExist()
        composeTestRule.onNodeWithTag("total_distance_label").assertTextEquals("Total")
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("0.0 cm")

        // 2. Place Anchor 1
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, hapticCalls.size)
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("anchor_anchor-1").assertExists()

        // 3. Move reticle to p2 (50 cm away) and place Anchor 2
        fakeArPort.emitHitResult(HitResult(p2, isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("50.0 cm")
        composeTestRule.onAllNodesWithText("50.0 cm").assertCountEquals(2)

        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        assertEquals(2, hapticCalls.size)
        composeTestRule.onNodeWithTag("ruler_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("segment_distance_label_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("anchor_anchor-2").assertExists()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("50.0 cm")
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()

        // 4. Move reticle to p3 (30 cm from p2) -> real-time accumulated total = 80.0 cm
        fakeArPort.emitHitResult(HitResult(p3, isPlaneTracked = true))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("preview_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("preview_distance_label").assertIsDisplayed()
        composeTestRule.onNodeWithText("30.0 cm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("80.0 cm")

        // 5. Losing valid Detected Plane hit hides Preview Segment and shows confirmed total (50.0 cm)
        fakeArPort.emitHitResult(null)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("preview_segment_canvas").assertDoesNotExist()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("50.0 cm")

        // 6. Re-acquire p3 and place Anchor 3 -> 2 confirmed segments (50 cm + 30 cm = 80 cm)
        fakeArPort.emitHitResult(HitResult(p3, isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        assertEquals(3, hapticCalls.size)
        composeTestRule.onNodeWithTag("segment_distance_label_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("segment_distance_label_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("anchor_anchor-3").assertExists()
        composeTestRule.onNodeWithText("50.0 cm").assertIsDisplayed()
        composeTestRule.onNodeWithText("30.0 cm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("80.0 cm")

        // 7. Move reticle to p4 (40 cm from p3) -> real-time accumulated total = 1.20 m
        fakeArPort.emitHitResult(HitResult(p4, isPlaneTracked = true))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("40.0 cm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("1.20 m")

        // 8. Place Anchor 4 -> 3 confirmed segments (50 cm + 30 cm + 40 cm = 1.20 m)
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        assertEquals(4, hapticCalls.size)
        composeTestRule.onNodeWithTag("segment_distance_label_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("anchor_anchor-4").assertExists()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("1.20 m")
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()
    }

    @Test
    fun whenNoAnchorsPlaced_undoAndClearButtonsAreDisabled() {
        val state = RulerUiState(
            hasCameraPermission = true,
            trackingState = TrackingState.READY,
            hasValidHit = true,
            currentHitPosition = Vector3D(0f, 0f, -1f),
        )

        composeTestRule.setContent {
            RulerMeasurementContent(uiState = state)
        }

        composeTestRule.onNodeWithTag("button_undo").assertIsDisplayed().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("button_clear").assertIsDisplayed().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()
    }

    @Test
    fun headless_undoAndClear_fullFlow_verifiesPlaceUndoRePlaceAndClear() {
        val fakeArPort = FakeArSessionPort()
        val viewModel = RulerViewModel(arSessionPort = fakeArPort)
        viewModel.onCameraPermissionResult(granted = true)

        val p1 = Vector3D(0f, 0f, -1f)
        val p2 = Vector3D(0.3f, 0.4f, -1f) // 50.0 cm from p1
        val p3 = Vector3D(0.3f, 0.4f, -1.3f) // 30.0 cm from p2
        val p3Replacement = Vector3D(0.3f, 0.8f, -1f) // 40.0 cm from p2

        fakeArPort.setScreenProjection(p1, ScreenPosition(100f, 200f))
        fakeArPort.setScreenProjection(p2, ScreenPosition(200f, 250f))
        fakeArPort.setScreenProjection(p3, ScreenPosition(300f, 300f))
        fakeArPort.setScreenProjection(p3Replacement, ScreenPosition(260f, 360f))
        fakeArPort.setScreenProjection(p1.midpointTo(p2), ScreenPosition(150f, 225f))
        fakeArPort.setScreenProjection(p2.midpointTo(p3), ScreenPosition(250f, 275f))
        fakeArPort.setScreenProjection(p2.midpointTo(p3Replacement), ScreenPosition(230f, 305f))

        composeTestRule.setContent {
            val uiState = viewModel.uiState.collectAsState().value
            RulerMeasurementContent(
                uiState = uiState,
                anchorPlacedEvents = viewModel.anchorPlacedEvents,
                onPlaceAnchor = viewModel::onPlaceAnchor,
                onUndo = viewModel::onUndo,
                onClear = viewModel::onClear,
                projectToScreen = viewModel::projectToScreen,
            )
        }

        // 1. Initial aiming state: 0 anchors -> Undo and Clear buttons are disabled
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(p1, isPlaneTracked = true))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("button_undo").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("button_clear").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("0.0 cm")

        // 2. Place Anchor 1 -> Undo and Clear buttons become enabled
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("button_undo").assertIsEnabled()
        composeTestRule.onNodeWithTag("button_clear").assertIsEnabled()
        composeTestRule.onNodeWithTag("anchor_anchor-1").assertExists()
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertExists()

        // 3. Place Anchor 2 (+50 cm) and Anchor 3 (+30 cm) -> total 80.0 cm
        fakeArPort.emitHitResult(HitResult(p2, isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        fakeArPort.emitHitResult(HitResult(p3, isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("anchor_anchor-3").assertExists()
        composeTestRule.onNodeWithTag("segment_distance_label_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("segment_distance_label_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("80.0 cm")

        // 4. Aim at new position (40 cm from p2) and click Undo
        // -> removes Anchor 3 & segment 1, reconnects preview segment from Anchor 2 (p2) to reticle
        fakeArPort.emitHitResult(HitResult(p3Replacement, isPlaneTracked = true))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("button_undo").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("anchor_anchor-3").assertDoesNotExist()
        composeTestRule.onNodeWithTag("segment_distance_label_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("anchor_anchor-2").assertExists()
        composeTestRule.onNodeWithTag("segment_distance_label_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("preview_distance_label").assertIsDisplayed()
        composeTestRule.onNodeWithText("40.0 cm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("90.0 cm")
        composeTestRule.onNodeWithTag("button_undo").assertIsEnabled()

        // 5. Re-place Anchor 3 at p3Replacement -> confirms 40.0 cm segment, total = 90.0 cm
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("anchor_anchor-3").assertExists()
        composeTestRule.onNodeWithTag("segment_distance_label_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("40.0 cm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("90.0 cm")

        // 6. Click Clear -> removes all anchors & segments and resets to initial aiming state
        composeTestRule.onNodeWithTag("button_clear").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("anchor_anchor-1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("anchor_anchor-2").assertDoesNotExist()
        composeTestRule.onNodeWithTag("anchor_anchor-3").assertDoesNotExist()
        composeTestRule.onNodeWithTag("ruler_segment_canvas").assertDoesNotExist()
        composeTestRule.onNodeWithTag("segment_distance_label_0").assertDoesNotExist()
        composeTestRule.onNodeWithTag("segment_distance_label_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertDoesNotExist()
        composeTestRule.onNodeWithTag("preview_distance_label").assertDoesNotExist()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("0.0 cm")
        composeTestRule.onNodeWithTag("button_undo").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("button_clear").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("reticle_snapped").assertIsDisplayed()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()

        // 7. Place 1 anchor after Clear, then Undo -> returns to 0 anchors and disables Undo/Clear
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("anchor_anchor-1").assertExists()
        composeTestRule.onNodeWithTag("button_undo").assertIsEnabled()

        composeTestRule.onNodeWithTag("button_undo").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("anchor_anchor-1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertDoesNotExist()
        composeTestRule.onNodeWithTag("button_undo").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("button_clear").assertIsNotEnabled()
    }

    @Test
    fun headless_unitToggle_immediatelyUpdatesTotalPreviewAndConfirmedSegmentLabels() {
        val fakeArPort = FakeArSessionPort()
        val viewModel = RulerViewModel(
            arSessionPort = fakeArPort,
            defaultCountryCode = "JP",
        )
        viewModel.onCameraPermissionResult(granted = true)

        val p1 = Vector3D(0f, 0f, -1f)
        val p2 = Vector3D(0.3f, 0.4f, -1f) // 50.0 cm = 1.64 ft
        val p3 = Vector3D(0.3f, 0.9f, -1f) // 50.0 cm from p2
        val previewPos = Vector3D(0.554f, 0.9f, -1f) // 25.4 cm = 10.0 in from p3, total = 1.254 m = 4.11 ft

        fakeArPort.setScreenProjection(p1, ScreenPosition(100f, 200f))
        fakeArPort.setScreenProjection(p2, ScreenPosition(200f, 250f))
        fakeArPort.setScreenProjection(p3, ScreenPosition(300f, 300f))
        fakeArPort.setScreenProjection(p1.midpointTo(p2), ScreenPosition(150f, 225f))
        fakeArPort.setScreenProjection(p2.midpointTo(p3), ScreenPosition(250f, 275f))

        composeTestRule.setContent {
            val uiState = viewModel.uiState.collectAsState().value
            RulerMeasurementContent(
                uiState = uiState,
                anchorPlacedEvents = viewModel.anchorPlacedEvents,
                onPlaceAnchor = viewModel::onPlaceAnchor,
                onUndo = viewModel::onUndo,
                onClear = viewModel::onClear,
                onToggleMeasurementUnit = viewModel::onToggleMeasurementUnit,
                projectToScreen = viewModel::projectToScreen,
            )
        }

        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(p1, isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        fakeArPort.emitHitResult(HitResult(p2, isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        fakeArPort.emitHitResult(HitResult(p3, isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        fakeArPort.emitHitResult(HitResult(previewPos, isPlaneTracked = true))
        composeTestRule.waitForIdle()

        // Metric display
        composeTestRule.onNodeWithTag("button_toggle_unit").assertIsDisplayed().assertTextEquals("cm / m")
        composeTestRule.onNodeWithTag("segment_distance_label_0").assertTextEquals("50.0 cm")
        composeTestRule.onNodeWithTag("preview_distance_label").assertTextEquals("25.4 cm")
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("1.25 m")

        // Toggle to Imperial
        composeTestRule.onNodeWithTag("button_toggle_unit").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("button_toggle_unit").assertTextEquals("in / ft")
        composeTestRule.onNodeWithTag("segment_distance_label_0").assertTextEquals("1.64 ft")
        composeTestRule.onNodeWithTag("preview_distance_label").assertTextEquals("10.0 in")
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("4.11 ft")

        // Toggle back to Metric
        composeTestRule.onNodeWithTag("button_toggle_unit").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("button_toggle_unit").assertTextEquals("cm / m")
        composeTestRule.onNodeWithTag("segment_distance_label_0").assertTextEquals("50.0 cm")
        composeTestRule.onNodeWithTag("preview_distance_label").assertTextEquals("25.4 cm")
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("1.25 m")
    }

    @Test
    fun languageSettingsShortcut_triggersNavigationCallbackOnClick() {
        var languageSettingsClicks = 0
        val state = RulerUiState(
            hasCameraPermission = true,
            trackingState = TrackingState.READY,
            hasValidHit = true,
        )

        composeTestRule.setContent {
            RulerMeasurementContent(
                uiState = state,
                onOpenLanguageSettings = { languageSettingsClicks++ },
            )
        }

        composeTestRule.onNodeWithTag("button_language_settings").assertIsDisplayed().performClick()
        assertEquals(1, languageSettingsClicks)
    }

    @Test
    fun whenNoConfirmedSegments_copyAndShareButtonsAreDisabled() {
        val singleAnchor = Anchor("anchor-1", Vector3D(0f, 0f, -1f))
        val state = RulerUiState(
            hasCameraPermission = true,
            trackingState = TrackingState.READY,
            hasValidHit = true,
            currentHitPosition = Vector3D(0.2f, 0f, -1f),
            measurementState = MeasurementState.Measuring(PolylineMeasurement(listOf(singleAnchor))),
        )

        composeTestRule.setContent {
            RulerMeasurementContent(uiState = state)
        }

        composeTestRule.onNodeWithTag("button_copy_result").assertIsDisplayed().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("button_share_result").assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    fun headless_trackingLossAndRecovery_preservesAnchorsShowsWarningAndResumesAutomatically() {
        val fakeArPort = FakeArSessionPort()
        val viewModel = RulerViewModel(arSessionPort = fakeArPort)
        viewModel.onCameraPermissionResult(granted = true)

        val p1 = Vector3D(0f, 0f, -1f)
        val p2 = Vector3D(0.3f, 0.4f, -1f) // 50.0 cm
        val p3 = Vector3D(0.3f, 0.4f, -1.3f) // +30.0 cm

        fakeArPort.setScreenProjection(p1, ScreenPosition(100f, 200f))
        fakeArPort.setScreenProjection(p2, ScreenPosition(200f, 250f))
        fakeArPort.setScreenProjection(p3, ScreenPosition(300f, 300f))
        fakeArPort.setScreenProjection(p1.midpointTo(p2), ScreenPosition(150f, 225f))
        fakeArPort.setScreenProjection(p2.midpointTo(p3), ScreenPosition(250f, 275f))

        composeTestRule.setContent {
            val uiState = viewModel.uiState.collectAsState().value
            RulerMeasurementContent(
                uiState = uiState,
                anchorPlacedEvents = viewModel.anchorPlacedEvents,
                onPlaceAnchor = viewModel::onPlaceAnchor,
                onUndo = viewModel::onUndo,
                onClear = viewModel::onClear,
                projectToScreen = viewModel::projectToScreen,
            )
        }

        // 1. Place 2 anchors (50.0 cm confirmed)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(p1, isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        fakeArPort.emitHitResult(HitResult(p2, isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tracking_lost_warning").assertDoesNotExist()
        composeTestRule.onNodeWithTag("button_copy_result").assertIsEnabled()
        composeTestRule.onNodeWithTag("button_share_result").assertIsEnabled()

        // 2. Tracking lost -> preserves anchors, disables mutating controls, shows warning card instead of scan guidance
        fakeArPort.emitTrackingState(TrackingState.LOST)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tracking_lost_warning").assertIsDisplayed()
        composeTestRule.onNodeWithTag("plane_scan_guidance").assertDoesNotExist()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("button_undo").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("button_clear").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("button_copy_result").assertIsEnabled()
        composeTestRule.onNodeWithTag("button_share_result").assertIsEnabled()
        composeTestRule.onNodeWithTag("anchor_anchor-1").assertExists()
        composeTestRule.onNodeWithTag("anchor_anchor-2").assertExists()
        composeTestRule.onNodeWithTag("segment_distance_label_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertDoesNotExist()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("50.0 cm")

        // 3. Tracking recovers -> warning disappears, controls and preview resume automatically
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(p3, isPlaneTracked = true))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tracking_lost_warning").assertDoesNotExist()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()
        composeTestRule.onNodeWithTag("button_undo").assertIsEnabled()
        composeTestRule.onNodeWithTag("button_clear").assertIsEnabled()
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("preview_distance_label").assertTextEquals("30.0 cm")
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("80.0 cm")

        // 4. Continue placing anchor 3 after recovery
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("anchor_anchor-3").assertExists()
        composeTestRule.onNodeWithTag("segment_distance_label_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("80.0 cm")
    }

    @Test
    fun headless_resultSharing_oneTapCopyAndShareDialogWorkEndToEnd() {
        val app = RuntimeEnvironment.getApplication()
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val fakeArPort = FakeArSessionPort()
        val viewModel = RulerViewModel(
            arSessionPort = fakeArPort,
            defaultCountryCode = "JP",
        )
        viewModel.onCameraPermissionResult(granted = true)

        val p1 = Vector3D(0f, 0f, -1f)
        val p2 = Vector3D(0.3f, 0.4f, -1f) // 50.0 cm
        val p3 = Vector3D(0.3f, 0.4f, -1.3f) // 30.0 cm -> total 80.0 cm

        composeTestRule.setContent {
            val uiState = viewModel.uiState.collectAsState().value
            RulerMeasurementContent(
                uiState = uiState,
                anchorPlacedEvents = viewModel.anchorPlacedEvents,
                onPlaceAnchor = viewModel::onPlaceAnchor,
                onUndo = viewModel::onUndo,
                onClear = viewModel::onClear,
                onToggleMeasurementUnit = viewModel::onToggleMeasurementUnit,
                projectToScreen = viewModel::projectToScreen,
            )
        }

        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(p1, isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        fakeArPort.emitHitResult(HitResult(p2, isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        fakeArPort.emitHitResult(HitResult(p3, isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        val expectedSummary =
            "AR Ruler Measurement\nTotal: 80.0 cm\n- Ruler Segment 1: 50.0 cm\n- Ruler Segment 2: 30.0 cm"

        // 1. One-tap copy button writes summary to clipboard and displays feedback
        composeTestRule.onNodeWithTag("button_copy_result").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        assertEquals(expectedSummary, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        composeTestRule.onNodeWithTag("copied_feedback_banner").assertIsDisplayed()

        // 2. Share button opens Share Result Dialog with formatted summary
        composeTestRule.onNodeWithTag("button_share_result").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("share_result_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("share_result_summary_text").assertTextEquals(expectedSummary)

        // 3. Copy inside dialog copies and dismisses dialog
        composeTestRule.onNodeWithTag("dialog_button_copy_result").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("share_result_dialog").assertDoesNotExist()
        assertEquals(expectedSummary, clipboard.primaryClip?.getItemAt(0)?.text?.toString())

        // 4. Share via system share sheet inside dialog launches ACTION_CHOOSER intent
        composeTestRule.onNodeWithTag("button_share_result").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dialog_button_share_via_apps").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("share_result_dialog").assertDoesNotExist()
        val chooserIntent = shadowOf(app).nextStartedActivity
        assertNotNull(chooserIntent)
        assertEquals(Intent.ACTION_CHOOSER, chooserIntent.action)
        @Suppress("DEPRECATION")
        val targetIntent = chooserIntent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertEquals(Intent.ACTION_SEND, targetIntent?.action)
        assertEquals(expectedSummary, targetIntent?.getStringExtra(Intent.EXTRA_TEXT))
    }

    @Test
    fun whenTrackingLostWithNoAnchors_warningShowsRecoveryMessageWithoutPreservedAnchorClaim() {
        val state = RulerUiState(
            hasCameraPermission = true,
            trackingState = TrackingState.LOST,
            hasValidHit = false,
            measurementState = MeasurementState.Suspended(PolylineMeasurement.EMPTY),
        )

        composeTestRule.setContent {
            RulerMeasurementContent(uiState = state)
        }

        composeTestRule.onNodeWithTag("tracking_lost_warning").assertIsDisplayed()
        composeTestRule.onNodeWithText(
            "Point the camera back at a scanned detected plane to recover tracking.",
        ).assertIsDisplayed()
    }

    @Test
    fun rulerScreen_whenCameraPermissionNotRequired_entersMeasurementScreenWithoutOsCameraPermission() {
        val fakeArPort = FakeArSessionPort()
        val viewModel = RulerViewModel(fakeArPort)
        var requiresCameraPermission by mutableStateOf(true)

        composeTestRule.setContent {
            RulerScreen(
                viewModel = viewModel,
                requiresCameraPermission = requiresCameraPermission,
            )
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("camera_permission_screen").assertIsDisplayed()

        composeTestRule.runOnUiThread {
            requiresCameraPermission = false
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ruler_measurement_content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("camera_permission_screen").assertDoesNotExist()

        composeTestRule.runOnUiThread {
            requiresCameraPermission = true
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("camera_permission_screen").assertIsDisplayed()
    }

    @Test
    fun rulerScreen_rendersCameraPreviewOnlyWhenCameraPermissionIsGranted() {
        val fakeArPort = FakeArSessionPort()
        val viewModel = RulerViewModel(fakeArPort)

        composeTestRule.setContent {
            RulerScreen(
                viewModel = viewModel,
                cameraPreview = {
                    Box(modifier = Modifier.fillMaxSize().testTag("test_camera_preview"))
                },
            )
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("camera_permission_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_camera_preview").assertDoesNotExist()

        composeTestRule.runOnUiThread {
            viewModel.onCameraPermissionResult(true)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("test_camera_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ruler_measurement_content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsDisplayed()
    }
}

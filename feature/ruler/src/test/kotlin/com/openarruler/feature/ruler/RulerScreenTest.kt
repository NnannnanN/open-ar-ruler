package com.openarruler.feature.ruler

import androidx.compose.runtime.collectAsState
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
import com.openarruler.core.domain.RulerSegment
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import com.openarruler.feature.ruler.ui.CameraPermissionContent
import com.openarruler.feature.ruler.ui.RulerMeasurementContent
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
            anchors = listOf(startAnchor),
            isMeasuring = true,
            previewDistance = Distance.fromCentimeters(35.0f),
            canUndo = true,
            canReset = true,
        )

        composeTestRule.setContent {
            RulerMeasurementContent(
                uiState = state,
                projectToScreen = { _, _, _ -> ScreenPosition(200f, 400f) },
            )
        }

        composeTestRule.onNodeWithTag("preview_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("anchor_anchor-1").assertExists()
        composeTestRule.onNodeWithTag("preview_distance_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("distance_card").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("35.0 cm").assertCountEquals(2)
        composeTestRule.onNodeWithTag("button_undo").assertIsEnabled()
        composeTestRule.onNodeWithTag("button_reset").assertIsEnabled()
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
            anchors = listOf(start, end),
            rulerSegments = listOf(segment),
            previewDistance = segment.distance,
            isMeasuring = false,
            canUndo = true,
            canReset = true,
        )

        composeTestRule.setContent {
            RulerMeasurementContent(
                uiState = state,
                projectToScreen = { pos, _, _ ->
                    if (pos == start.position) ScreenPosition(100f, 200f) else ScreenPosition(300f, 400f)
                },
            )
        }

        composeTestRule.onNodeWithTag("ruler_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("segment_distance_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("distance_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("button_undo").assertIsEnabled()
        composeTestRule.onNodeWithTag("button_reset").assertIsEnabled()
    }

    @Test
    fun headless_twoPointMeasurement_fullFlow_verifiesStateTransitionsAndUi() {
        val fakeArPort = FakeArSessionPort()
        val viewModel = RulerViewModel(arSessionPort = fakeArPort)
        viewModel.onCameraPermissionResult(granted = true)

        fakeArPort.setScreenProjection(Vector3D(0f, 0f, -1f), ScreenPosition(150f, 200f))
        fakeArPort.setScreenProjection(Vector3D(0.3f, 0.4f, -1f), ScreenPosition(250f, 300f))
        fakeArPort.setScreenProjection(Vector3D(0.15f, 0.2f, -1f), ScreenPosition(200f, 250f))

        composeTestRule.setContent {
            val uiState = viewModel.uiState.collectAsState().value
            RulerMeasurementContent(
                uiState = uiState,
                onPlaceAnchor = viewModel::onPlaceAnchor,
                onUndo = viewModel::onUndo,
                onReset = viewModel::onReset,
                projectToScreen = viewModel::projectToScreen,
            )
        }

        // 1. Aim at plane with valid hit
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f), isPlaneTracked = true))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()
        composeTestRule.onNodeWithTag("preview_segment_canvas").assertDoesNotExist()

        // 2. Place start anchor
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("preview_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("preview_distance_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("anchor_anchor-1").assertExists()
        composeTestRule.onNodeWithTag("button_undo").assertIsEnabled()

        // 3. Move camera to second point (50 cm away)
        fakeArPort.emitHitResult(HitResult(Vector3D(0.3f, 0.4f, -1f), isPlaneTracked = true))
        composeTestRule.waitForIdle()

        composeTestRule.onAllNodesWithText("50.0 cm").assertCountEquals(2)

        // 4. Place end anchor to finalize segment
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ruler_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("segment_distance_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsNotEnabled()

        // 5. Undo reverts back to measuring preview
        composeTestRule.onNodeWithTag("button_undo").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("preview_segment_canvas").assertExists()
        composeTestRule.onNodeWithTag("ruler_segment_canvas").assertDoesNotExist()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()
    }
}

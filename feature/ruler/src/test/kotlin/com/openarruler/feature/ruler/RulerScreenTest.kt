package com.openarruler.feature.ruler

import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.openarruler.core.ar.FakeArSessionPort
import com.openarruler.core.ar.HitResult
import com.openarruler.core.domain.Distance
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
}

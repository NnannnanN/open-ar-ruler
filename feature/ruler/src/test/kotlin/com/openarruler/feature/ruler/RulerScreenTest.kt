package com.openarruler.feature.ruler

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.openarruler.core.domain.Distance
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
}

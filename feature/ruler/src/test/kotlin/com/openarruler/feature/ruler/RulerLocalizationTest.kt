package com.openarruler.feature.ruler

import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.openarruler.core.ar.FakeArSessionPort
import com.openarruler.core.ar.HitResult
import com.openarruler.core.domain.Distance
import com.openarruler.core.domain.InMemoryMeasurementUnitRepository
import com.openarruler.core.domain.MeasurementUnit
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import com.openarruler.feature.ruler.ui.CameraPermissionContent
import com.openarruler.feature.ruler.ui.RulerMeasurementContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class RulerLocalizationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    @Config(qualifiers = "en")
    fun englishLocale_rendersEnglishUiWithMetricAndImperialIndependently() {
        val fakeArPort = FakeArSessionPort()
        val viewModel = RulerViewModel(
            arSessionPort = fakeArPort,
            unitRepository = InMemoryMeasurementUnitRepository(),
            defaultCountryCode = "US",
        )
        viewModel.onCameraPermissionResult(granted = true)

        composeTestRule.setContent {
            val uiState = viewModel.uiState.collectAsState().value
            RulerMeasurementContent(
                uiState = uiState,
                onPlaceAnchor = viewModel::onPlaceAnchor,
                onToggleUnit = viewModel::onToggleMeasurementUnit,
            )
        }

        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f), isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        fakeArPort.emitHitResult(HitResult(Vector3D(0.254f, 0f, -1f), isPlaneTracked = true))
        composeTestRule.waitForIdle()

        // Starts in Imperial (US country code) with English UI
        composeTestRule.onNodeWithTag("total_distance_label").assertTextEquals("Total")
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("10.0 in")
        composeTestRule.onNodeWithTag("button_toggle_unit").assertTextEquals("in / ft")
        composeTestRule.onNodeWithText("Detected plane found. Ready to place anchor.").assertIsDisplayed()

        // Toggle to Metric while keeping English UI unchanged
        composeTestRule.onNodeWithTag("button_toggle_unit").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("total_distance_label").assertTextEquals("Total")
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("25.4 cm")
        composeTestRule.onNodeWithTag("button_toggle_unit").assertTextEquals("cm / m")
    }

    @Test
    @Config(qualifiers = "ja")
    fun japaneseLocale_rendersJapaneseUiWithMetricAndImperialIndependently() {
        val fakeArPort = FakeArSessionPort()
        val viewModel = RulerViewModel(
            arSessionPort = fakeArPort,
            unitRepository = InMemoryMeasurementUnitRepository(),
            defaultCountryCode = "JP",
        )
        viewModel.onCameraPermissionResult(granted = true)

        composeTestRule.setContent {
            val uiState = viewModel.uiState.collectAsState().value
            RulerMeasurementContent(
                uiState = uiState,
                onPlaceAnchor = viewModel::onPlaceAnchor,
                onToggleUnit = viewModel::onToggleMeasurementUnit,
            )
        }

        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f), isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        fakeArPort.emitHitResult(HitResult(Vector3D(1.0f, 0f, -1f), isPlaneTracked = true))
        composeTestRule.waitForIdle()

        // Starts in Metric (JP country code) with Japanese UI
        composeTestRule.onNodeWithTag("total_distance_label").assertTextEquals("合計")
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("1.00 m")
        composeTestRule.onNodeWithTag("button_toggle_unit").assertTextEquals("cm / m")
        composeTestRule.onNodeWithText("検出平面を捕捉しました。アンカーを配置できます。").assertIsDisplayed()

        // Toggle to Imperial while keeping Japanese UI unchanged
        composeTestRule.onNodeWithTag("button_toggle_unit").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("total_distance_label").assertTextEquals("合計")
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("3.28 ft")
        composeTestRule.onNodeWithTag("button_toggle_unit").assertTextEquals("in / ft")
    }

    @Test
    @Config(qualifiers = "ja")
    fun japaneseLocale_rendersJapaneseCameraPermissionScreen() {
        composeTestRule.setContent {
            CameraPermissionContent(onRequestPermission = {})
        }

        composeTestRule.onNodeWithText("カメラの権限が必要です").assertIsDisplayed()
        composeTestRule.onNodeWithText("権限を許可する").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "fr")
    fun commaDecimalLocale_stillFormatsDistanceWithFixedPeriod() {
        val state = RulerUiState(
            hasCameraPermission = true,
            trackingState = TrackingState.READY,
            hasValidHit = true,
            measurementUnit = MeasurementUnit.METRIC,
            displayedDistance = Distance.fromMeters(1.25f),
        )

        composeTestRule.setContent {
            RulerMeasurementContent(uiState = state)
        }

        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("1.25 m")
    }
}

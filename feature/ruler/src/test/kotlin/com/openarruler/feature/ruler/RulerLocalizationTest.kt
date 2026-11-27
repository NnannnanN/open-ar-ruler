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
        assertLocaleIndependentUnitToggle(
            defaultCountryCode = "US",
            previewOffsetMeters = 0.254f,
            expectedTotalLabel = "Total",
            expectedTrackingBanner = "Detected plane found. Ready to place anchor.",
            expectedInitialUnitLabel = "in / ft",
            expectedInitialDistance = "10.0 in",
            expectedToggledUnitLabel = "cm / m",
            expectedToggledDistance = "25.4 cm",
        )
    }

    @Test
    @Config(qualifiers = "ja")
    fun japaneseLocale_rendersJapaneseUiWithMetricAndImperialIndependently() {
        assertLocaleIndependentUnitToggle(
            defaultCountryCode = "JP",
            previewOffsetMeters = 1.0f,
            expectedTotalLabel = "合計",
            expectedTrackingBanner = "検出平面を捕捉しました。アンカーを配置できます。",
            expectedInitialUnitLabel = "cm / m",
            expectedInitialDistance = "1.00 m",
            expectedToggledUnitLabel = "in / ft",
            expectedToggledDistance = "3.28 ft",
        )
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

    private fun assertLocaleIndependentUnitToggle(
        defaultCountryCode: String,
        previewOffsetMeters: Float,
        expectedTotalLabel: String,
        expectedTrackingBanner: String,
        expectedInitialUnitLabel: String,
        expectedInitialDistance: String,
        expectedToggledUnitLabel: String,
        expectedToggledDistance: String,
    ) {
        val fakeArPort = FakeArSessionPort()
        val viewModel = RulerViewModel(
            arSessionPort = fakeArPort,
            unitRepository = InMemoryMeasurementUnitRepository(),
            defaultCountryCode = defaultCountryCode,
        )
        viewModel.onCameraPermissionResult(granted = true)

        composeTestRule.setContent {
            val uiState = viewModel.uiState.collectAsState().value
            RulerMeasurementContent(
                uiState = uiState,
                onPlaceAnchor = viewModel::onPlaceAnchor,
                onToggleMeasurementUnit = viewModel::onToggleMeasurementUnit,
            )
        }

        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f), isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        fakeArPort.emitHitResult(HitResult(Vector3D(previewOffsetMeters, 0f, -1f), isPlaneTracked = true))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("total_distance_label").assertTextEquals(expectedTotalLabel)
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals(expectedInitialDistance)
        composeTestRule.onNodeWithTag("button_toggle_unit").assertTextEquals(expectedInitialUnitLabel)
        composeTestRule.onNodeWithText(expectedTrackingBanner).assertIsDisplayed()

        composeTestRule.onNodeWithTag("button_toggle_unit").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("total_distance_label").assertTextEquals(expectedTotalLabel)
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals(expectedToggledDistance)
        composeTestRule.onNodeWithTag("button_toggle_unit").assertTextEquals(expectedToggledUnitLabel)
    }

    @Test
    @Config(qualifiers = "ja")
    fun japaneseLocale_rendersTrackingLostWarningAndShareDialogInJapaneseWithIndependentUnit() {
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
                onToggleMeasurementUnit = viewModel::onToggleMeasurementUnit,
            )
        }

        // Place 2 anchors (0.254 m = 10.0 in)
        fakeArPort.emitTrackingState(TrackingState.READY)
        fakeArPort.emitHitResult(HitResult(Vector3D(0f, 0f, -1f), isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        fakeArPort.emitHitResult(HitResult(Vector3D(0.254f, 0f, -1f), isPlaneTracked = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        // Tracking lost shows Japanese warning card
        fakeArPort.emitTrackingState(TrackingState.LOST)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tracking_lost_warning").assertIsDisplayed()
        composeTestRule.onNodeWithText("トラッキングが喪失しました").assertIsDisplayed()

        // Open share dialog -> Japanese template with Imperial units (ADR-0005)
        composeTestRule.onNodeWithTag("button_share_result").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("share_result_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("計測結果").assertIsDisplayed()
        composeTestRule.onNodeWithTag("share_result_summary_text").assertTextEquals(
            "AR定規 計測結果\n合計: 10.0 in\n- 定規セグメント 1: 10.0 in",
        )
    }
}

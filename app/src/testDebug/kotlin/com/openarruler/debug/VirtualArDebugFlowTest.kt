package com.openarruler.debug

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.openarruler.ArRulerHost
import com.openarruler.core.domain.InMemoryMeasurementUnitRepository
import com.openarruler.core.domain.MeasurementUnit
import com.openarruler.feature.ruler.RulerViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
class VirtualArDebugFlowTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun mountDebugHost(
        unit: MeasurementUnit = MeasurementUnit.METRIC,
    ): Pair<ArRulerHost, RulerViewModel> {
        val context = RuntimeEnvironment.getApplication()
        val host = ArRulerHost(context)
        val unitRepository = InMemoryMeasurementUnitRepository().apply { saveUnit(unit) }
        val viewModel = RulerViewModel(
            arSessionPort = host.arSessionPort,
            unitRepository = unitRepository,
            defaultCountryCode = "JP",
        )
        composeTestRule.setContent {
            host.Content(viewModel = viewModel)
        }
        composeTestRule.waitForIdle()
        return host to viewModel
    }

    @Test
    @Config(qualifiers = "en")
    fun toggleVirtualDriver_entersMeasurementWithoutCameraPermissionAndSpawnsHorizontalAndVerticalPlanes() {
        mountDebugHost()

        // Without OS camera permission, permission screen is initially shown
        composeTestRule.onNodeWithTag("camera_permission_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debug_drawer_toggle").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("debug_driver_panel").assertIsDisplayed()

        // Enabling Virtual AR Driver bypasses physical camera permission gate
        composeTestRule.onNodeWithTag("debug_toggle_virtual_driver").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ruler_measurement_content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reticle_searching").assertIsDisplayed()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsNotEnabled()

        // Spawn horizontal virtual plane -> reticle snaps and anchor button enables
        composeTestRule.onNodeWithTag("debug_spawn_horizontal_plane").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reticle_snapped").assertIsDisplayed()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()

        // Clear planes -> returns to searching
        composeTestRule.onNodeWithTag("debug_clear_planes").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reticle_searching").assertIsDisplayed()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsNotEnabled()

        // Spawn vertical virtual plane -> reticle snaps again
        composeTestRule.onNodeWithTag("debug_spawn_vertical_plane").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reticle_snapped").assertIsDisplayed()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled()
    }

    @Test
    @Config(qualifiers = "en")
    fun manualCameraMovement_completesTwoPointMeasurementPreviewUndoAndClear() {
        mountDebugHost()

        composeTestRule.onNodeWithTag("debug_drawer_toggle").performClick()
        composeTestRule.onNodeWithTag("debug_toggle_virtual_driver").performClick()
        composeTestRule.onNodeWithTag("debug_spawn_horizontal_plane").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Place first Anchor
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        // Move virtual camera right 3 steps (3 x 10 cm = 30.0 cm)
        repeat(3) {
            composeTestRule.onNodeWithTag("debug_camera_move_right").performScrollTo().performClick()
        }
        composeTestRule.waitForIdle()

        // Preview distance should reflect 30.0 cm before placing second Anchor
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("30.0 cm")

        // Place second Anchor to confirm Ruler Segment
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("segment_distance_label_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("30.0 cm")

        // Undo removes the confirmed segment
        composeTestRule.onNodeWithTag("button_undo").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("segment_distance_label_0").assertDoesNotExist()

        // Clear resets measurement back to 0.0 cm
        composeTestRule.onNodeWithTag("button_clear").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("0.0 cm")
    }

    @Test
    @Config(qualifiers = "en")
    fun presetPolylineScenario_completes100cmPolylineMeasurementAndSupportsTrackingLossSimulation() {
        mountDebugHost()

        composeTestRule.onNodeWithTag("debug_drawer_toggle").performClick()
        composeTestRule.onNodeWithTag("debug_toggle_virtual_driver").performClick()
        composeTestRule.onNodeWithTag("debug_scenario_polyline").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Waypoint 1 -> Anchor 1
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        // Waypoint 2 -> Anchor 2 (60.0 cm)
        composeTestRule.onNodeWithTag("debug_scenario_next").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("60.0 cm")
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()

        // Waypoint 3 -> Anchor 3 (+40.0 cm = 1.00 m)
        composeTestRule.onNodeWithTag("debug_scenario_next").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("1.00 m")
        composeTestRule.onNodeWithTag("button_place_anchor").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("1.00 m")

        // Simulate Tracking Loss -> warning appears, anchor placement disabled, anchors preserved on recovery
        composeTestRule.onNodeWithTag("debug_toggle_tracking_lost").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tracking_lost_warning").assertIsDisplayed()
        composeTestRule.onNodeWithTag("button_place_anchor").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("debug_toggle_tracking_lost").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tracking_lost_warning").assertDoesNotExist()
        composeTestRule.onNodeWithTag("total_distance_value").assertTextEquals("1.00 m")
    }

    @Test
    @Config(qualifiers = "ja")
    fun debugStringResources_haveExactEnglishAndJapaneseKeyParityAndRenderInJapanese() {
        val defaultKeys = parseStringKeys(File("src/debug/res/values/strings.xml"))
        val japaneseKeys = parseStringKeys(File("src/debug/res/values-ja/strings.xml"))
        assertTrue("Debug English strings.xml must not be empty", defaultKeys.isNotEmpty())
        assertEquals(defaultKeys, japaneseKeys)

        mountDebugHost()
        composeTestRule.onNodeWithTag("debug_drawer_toggle").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("debug_driver_panel").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en")
    fun expandedDebugPanel_doesNotOccludeCenterReticle() {
        mountDebugHost()

        composeTestRule.onNodeWithTag("debug_drawer_toggle").performClick()
        composeTestRule.onNodeWithTag("debug_toggle_virtual_driver").performClick()
        composeTestRule.waitForIdle()

        val panelBounds = composeTestRule.onNodeWithTag("debug_driver_panel").getUnclippedBoundsInRoot()
        val reticleBounds = composeTestRule.onNodeWithTag("reticle_canvas").getUnclippedBoundsInRoot()

        assertTrue(
            "Expected debug panel bottom (${panelBounds.bottom}) to stay above reticle top (${reticleBounds.top})",
            panelBounds.bottom <= reticleBounds.top,
        )
    }

    @Test
    @Config(qualifiers = "en")
    fun physicalCameraMode_mountsArCameraPreviewAfterPermissionGranted_andHidesInVirtualMode() {
        val (_, viewModel) = mountDebugHost()

        // Before camera permission is granted, neither measurement controls nor camera preview appear
        composeTestRule.onNodeWithTag("camera_permission_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ar_camera_preview").assertDoesNotExist()

        // Grant camera permission -> live AR camera preview is mounted behind measurement UI
        composeTestRule.runOnUiThread {
            viewModel.onCameraPermissionResult(true)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ruler_measurement_content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ar_camera_preview").assertIsDisplayed()

        // Switching to Virtual AR Driver unmounts physical camera preview
        composeTestRule.onNodeWithTag("debug_drawer_toggle").performClick()
        composeTestRule.onNodeWithTag("debug_toggle_virtual_driver").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ar_camera_preview").assertDoesNotExist()
        composeTestRule.onNodeWithTag("ruler_measurement_content").assertIsDisplayed()
    }

    private fun parseStringKeys(file: File): Set<String> {
        assertTrue("Expected resource file at ${file.path}", file.exists())
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = document.getElementsByTagName("string")
        return buildSet {
            for (i in 0 until nodes.length) {
                add(nodes.item(i).attributes.getNamedItem("name").nodeValue)
            }
        }
    }
}

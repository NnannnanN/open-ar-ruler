package com.openarruler.debug

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openarruler.R
import com.openarruler.core.ar.ScreenPosition
import com.openarruler.core.ar.ViewportSize
import com.openarruler.core.ar.debug.VirtualArDriverState
import com.openarruler.core.ar.debug.VirtualArScenarioId
import com.openarruler.core.ar.debug.VirtualPlane
import com.openarruler.core.ar.debug.VirtualPlaneOrientation
import com.openarruler.core.domain.Vector3D
import java.util.Locale

private const val CAMERA_TRANSLATION_STEP_METERS = 0.1f
private const val CAMERA_ROTATION_STEP_DEGREES = 10f

/**
 * Debug-only overlay providing on-screen Virtual AR Driver controls and synthetic plane visualization.
 * Compiled exclusively into debug builds via the `src/debug` source set.
 */
@Composable
fun VirtualArDebugOverlay(
    isVirtualDriverEnabled: Boolean,
    driverState: VirtualArDriverState,
    onToggleVirtualDriver: (Boolean) -> Unit,
    onSpawnHorizontalPlane: () -> Unit,
    onSpawnVerticalPlane: () -> Unit,
    onClearPlanes: () -> Unit,
    onMoveCamera: (dx: Float, dy: Float, dz: Float) -> Unit,
    onRotateCamera: (deltaYawDegrees: Float, deltaPitchDegrees: Float) -> Unit,
    onToggleTrackingLost: (Boolean) -> Unit,
    onSelectScenario: (VirtualArScenarioId) -> Unit,
    onNextScenarioWaypoint: () -> Unit,
    onPreviousScenarioWaypoint: () -> Unit,
    onResetDriver: () -> Unit,
    projectToScreen: (Vector3D, ViewportSize) -> ScreenPosition?,
    modifier: Modifier = Modifier,
) {
    var isPanelExpanded by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Wireframe visual aid for synthetic planes in virtual mode (non-interactive Canvas)
        if (isVirtualDriverEnabled && driverState.planes.isNotEmpty() && !driverState.isTrackingLostSimulated) {
            VirtualPlaneWireframeCanvas(
                planes = driverState.planes,
                projectToScreen = projectToScreen,
            )
        }

        if (!isPanelExpanded) {
            Button(
                onClick = { isPanelExpanded = true },
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isVirtualDriverEnabled) Color(0xDD00695C) else Color(0xCC263238),
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 96.dp, end = 16.dp)
                    .testTag("debug_drawer_toggle"),
            ) {
                Icon(
                    imageVector = Icons.Default.BugReport,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.debug_virtual_ar_toggle_button),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        } else {
            val panelMaxHeight = (maxHeight * 0.44f).coerceAtLeast(180.dp).coerceAtMost(320.dp)
            VirtualArDebugPanel(
                isVirtualDriverEnabled = isVirtualDriverEnabled,
                driverState = driverState,
                onClose = { isPanelExpanded = false },
                onToggleVirtualDriver = onToggleVirtualDriver,
                onSpawnHorizontalPlane = onSpawnHorizontalPlane,
                onSpawnVerticalPlane = onSpawnVerticalPlane,
                onClearPlanes = onClearPlanes,
                onMoveCamera = onMoveCamera,
                onRotateCamera = onRotateCamera,
                onToggleTrackingLost = onToggleTrackingLost,
                onSelectScenario = onSelectScenario,
                onNextScenarioWaypoint = onNextScenarioWaypoint,
                onPreviousScenarioWaypoint = onPreviousScenarioWaypoint,
                onResetDriver = onResetDriver,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = 88.dp, start = 12.dp, end = 12.dp)
                    .heightIn(max = panelMaxHeight),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VirtualArDebugPanel(
    isVirtualDriverEnabled: Boolean,
    driverState: VirtualArDriverState,
    onClose: () -> Unit,
    onToggleVirtualDriver: (Boolean) -> Unit,
    onSpawnHorizontalPlane: () -> Unit,
    onSpawnVerticalPlane: () -> Unit,
    onClearPlanes: () -> Unit,
    onMoveCamera: (dx: Float, dy: Float, dz: Float) -> Unit,
    onRotateCamera: (deltaYawDegrees: Float, deltaPitchDegrees: Float) -> Unit,
    onToggleTrackingLost: (Boolean) -> Unit,
    onSelectScenario: (VirtualArScenarioId) -> Unit,
    onNextScenarioWaypoint: () -> Unit,
    onPreviousScenarioWaypoint: () -> Unit,
    onResetDriver: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xEB1A1D24)),
        modifier = modifier.testTag("debug_driver_panel"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.debug_panel_title),
                    color = Color(0xFF80CBC4),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(32.dp).testTag("debug_panel_close"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.debug_panel_close),
                        tint = Color.White,
                    )
                }
            }

            // Virtual Driver Master Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.debug_driver_enabled_label),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Switch(
                    checked = isVirtualDriverEnabled,
                    onCheckedChange = onToggleVirtualDriver,
                    modifier = Modifier.testTag("debug_toggle_virtual_driver"),
                )
            }

            // Live telemetry
            val cam = driverState.cameraPose.position
            val hit = driverState.currentHitPosition
            Text(
                text = String.format(
                    Locale.US,
                    stringResource(R.string.debug_status_camera),
                    cam.x,
                    cam.y,
                    cam.z,
                ) + "  |  " + if (hit != null) {
                    String.format(
                        Locale.US,
                        stringResource(R.string.debug_status_hit),
                        hit.x,
                        hit.y,
                        hit.z,
                    )
                } else {
                    stringResource(R.string.debug_status_no_hit)
                },
                color = Color(0xFFB0BEC5),
                fontSize = 11.sp,
                modifier = Modifier.testTag("debug_camera_status"),
            )

            HorizontalDivider(color = Color(0x33FFFFFF))

            // Virtual Planes Section
            SectionLabel(stringResource(R.string.debug_section_planes))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CompactActionButton(
                    label = stringResource(R.string.debug_action_spawn_horizontal),
                    enabled = isVirtualDriverEnabled,
                    onClick = onSpawnHorizontalPlane,
                    testTag = "debug_spawn_horizontal_plane",
                )
                CompactActionButton(
                    label = stringResource(R.string.debug_action_spawn_vertical),
                    enabled = isVirtualDriverEnabled,
                    onClick = onSpawnVerticalPlane,
                    testTag = "debug_spawn_vertical_plane",
                )
                CompactOutlinedButton(
                    label = stringResource(R.string.debug_action_clear_planes),
                    enabled = isVirtualDriverEnabled,
                    onClick = onClearPlanes,
                    testTag = "debug_clear_planes",
                )
                FilterChip(
                    selected = driverState.isTrackingLostSimulated,
                    onClick = { onToggleTrackingLost(!driverState.isTrackingLostSimulated) },
                    enabled = isVirtualDriverEnabled,
                    label = {
                        Text(
                            text = stringResource(R.string.debug_action_simulate_tracking_lost),
                            fontSize = 11.sp,
                        )
                    },
                    modifier = Modifier.testTag("debug_toggle_tracking_lost"),
                )
            }

            HorizontalDivider(color = Color(0x33FFFFFF))

            // Virtual Camera Controls
            SectionLabel(stringResource(R.string.debug_section_camera))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CompactOutlinedButton(
                    label = stringResource(R.string.debug_camera_left),
                    enabled = isVirtualDriverEnabled,
                    onClick = { onMoveCamera(-CAMERA_TRANSLATION_STEP_METERS, 0f, 0f) },
                    testTag = "debug_camera_move_left",
                )
                CompactOutlinedButton(
                    label = stringResource(R.string.debug_camera_right),
                    enabled = isVirtualDriverEnabled,
                    onClick = { onMoveCamera(CAMERA_TRANSLATION_STEP_METERS, 0f, 0f) },
                    testTag = "debug_camera_move_right",
                )
                CompactOutlinedButton(
                    label = stringResource(R.string.debug_camera_forward),
                    enabled = isVirtualDriverEnabled,
                    onClick = { onMoveCamera(0f, 0f, -CAMERA_TRANSLATION_STEP_METERS) },
                    testTag = "debug_camera_move_forward",
                )
                CompactOutlinedButton(
                    label = stringResource(R.string.debug_camera_back),
                    enabled = isVirtualDriverEnabled,
                    onClick = { onMoveCamera(0f, 0f, CAMERA_TRANSLATION_STEP_METERS) },
                    testTag = "debug_camera_move_back",
                )
                CompactOutlinedButton(
                    label = stringResource(R.string.debug_camera_up),
                    enabled = isVirtualDriverEnabled,
                    onClick = { onMoveCamera(0f, CAMERA_TRANSLATION_STEP_METERS, 0f) },
                    testTag = "debug_camera_move_up",
                )
                CompactOutlinedButton(
                    label = stringResource(R.string.debug_camera_down),
                    enabled = isVirtualDriverEnabled,
                    onClick = { onMoveCamera(0f, -CAMERA_TRANSLATION_STEP_METERS, 0f) },
                    testTag = "debug_camera_move_down",
                )
                CompactOutlinedButton(
                    label = stringResource(R.string.debug_camera_yaw_left),
                    enabled = isVirtualDriverEnabled,
                    onClick = { onRotateCamera(-CAMERA_ROTATION_STEP_DEGREES, 0f) },
                    testTag = "debug_camera_yaw_left",
                )
                CompactOutlinedButton(
                    label = stringResource(R.string.debug_camera_yaw_right),
                    enabled = isVirtualDriverEnabled,
                    onClick = { onRotateCamera(CAMERA_ROTATION_STEP_DEGREES, 0f) },
                    testTag = "debug_camera_yaw_right",
                )
                CompactOutlinedButton(
                    label = stringResource(R.string.debug_camera_pitch_up),
                    enabled = isVirtualDriverEnabled,
                    onClick = { onRotateCamera(0f, CAMERA_ROTATION_STEP_DEGREES) },
                    testTag = "debug_camera_pitch_up",
                )
                CompactOutlinedButton(
                    label = stringResource(R.string.debug_camera_pitch_down),
                    enabled = isVirtualDriverEnabled,
                    onClick = { onRotateCamera(0f, -CAMERA_ROTATION_STEP_DEGREES) },
                    testTag = "debug_camera_pitch_down",
                )
            }

            HorizontalDivider(color = Color(0x33FFFFFF))

            // Preset Scenarios
            SectionLabel(stringResource(R.string.debug_section_scenarios))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CompactActionButton(
                    label = stringResource(R.string.debug_scenario_two_point),
                    enabled = isVirtualDriverEnabled,
                    onClick = { onSelectScenario(VirtualArScenarioId.TWO_POINT_HORIZONTAL) },
                    testTag = "debug_scenario_two_point",
                )
                CompactActionButton(
                    label = stringResource(R.string.debug_scenario_polyline),
                    enabled = isVirtualDriverEnabled,
                    onClick = { onSelectScenario(VirtualArScenarioId.POLYLINE_L_SHAPE) },
                    testTag = "debug_scenario_polyline",
                )
                CompactActionButton(
                    label = stringResource(R.string.debug_scenario_vertical_wall),
                    enabled = isVirtualDriverEnabled,
                    onClick = { onSelectScenario(VirtualArScenarioId.VERTICAL_WALL) },
                    testTag = "debug_scenario_vertical_wall",
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactOutlinedButton(
                    label = stringResource(R.string.debug_scenario_prev),
                    enabled = isVirtualDriverEnabled && driverState.canStepScenarioBackward,
                    onClick = onPreviousScenarioWaypoint,
                    testTag = "debug_scenario_prev",
                )
                CompactActionButton(
                    label = stringResource(R.string.debug_scenario_next),
                    enabled = isVirtualDriverEnabled && driverState.canStepScenarioForward,
                    onClick = onNextScenarioWaypoint,
                    testTag = "debug_scenario_next",
                )
                if (driverState.activeScenario != null && driverState.totalWaypoints > 0) {
                    Text(
                        text = stringResource(
                            R.string.debug_scenario_progress,
                            driverState.currentWaypointIndex + 1,
                            driverState.totalWaypoints,
                        ),
                        color = Color.White,
                        fontSize = 11.sp,
                        modifier = Modifier.testTag("debug_scenario_progress"),
                    )
                }
                CompactOutlinedButton(
                    label = stringResource(R.string.debug_action_reset),
                    enabled = isVirtualDriverEnabled,
                    onClick = onResetDriver,
                    testTag = "debug_driver_reset",
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = Color(0xFFB0BEC5),
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
    )
}

@Composable
private fun CompactActionButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        modifier = Modifier.testTag(testTag),
    ) {
        Text(text = label, fontSize = 11.sp)
    }
}

@Composable
private fun CompactOutlinedButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        modifier = Modifier.testTag(testTag),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = if (enabled) Color.White else Color.Gray,
        )
    }
}

@Composable
private fun VirtualPlaneWireframeCanvas(
    planes: List<VirtualPlane>,
    projectToScreen: (Vector3D, ViewportSize) -> ScreenPosition?,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val viewport = ViewportSize(
            width = with(density) { maxWidth.toPx() }.toInt().coerceAtLeast(1),
            height = with(density) { maxHeight.toPx() }.toInt().coerceAtLeast(1),
        )
        Canvas(modifier = Modifier.fillMaxSize().testTag("virtual_plane_wireframe_canvas")) {
            for (plane in planes) {
                val color = when (plane.orientation) {
                    VirtualPlaneOrientation.HORIZONTAL -> Color(0x4480CBC4)
                    VirtualPlaneOrientation.VERTICAL -> Color(0x44CE93D8)
                }
                val corners = planeCorners(plane).map { projectToScreen(it, viewport) }
                if (corners.all { it != null }) {
                    val offsets = corners.map { Offset(it!!.x, it.y) }
                    for (i in offsets.indices) {
                        val next = (i + 1) % offsets.size
                        drawLine(
                            color = color,
                            start = offsets[i],
                            end = offsets[next],
                            strokeWidth = 2.dp.toPx(),
                        )
                    }
                }
            }
        }
    }
}

private fun planeCorners(plane: VirtualPlane): List<Vector3D> {
    val c = plane.center
    val hw = plane.halfWidth
    val he = plane.halfExtent
    return when (plane.orientation) {
        VirtualPlaneOrientation.HORIZONTAL -> listOf(
            Vector3D(c.x - hw, c.y, c.z - he),
            Vector3D(c.x + hw, c.y, c.z - he),
            Vector3D(c.x + hw, c.y, c.z + he),
            Vector3D(c.x - hw, c.y, c.z + he),
        )
        VirtualPlaneOrientation.VERTICAL -> listOf(
            Vector3D(c.x - hw, c.y - he, c.z),
            Vector3D(c.x + hw, c.y - he, c.z),
            Vector3D(c.x + hw, c.y + he, c.z),
            Vector3D(c.x - hw, c.y + he, c.z),
        )
    }
}

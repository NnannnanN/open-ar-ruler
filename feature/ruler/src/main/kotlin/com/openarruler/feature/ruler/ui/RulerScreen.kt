package com.openarruler.feature.ruler.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.openarruler.core.ar.ScreenPosition
import com.openarruler.core.ar.ViewportSize
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import com.openarruler.feature.ruler.R
import com.openarruler.feature.ruler.RulerUiState
import com.openarruler.feature.ruler.RulerViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@Composable
fun RulerScreen(
    viewModel: RulerViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        viewModel.onCameraPermissionResult(isGranted)
    }

    fun checkAndSyncPermission() {
        val isGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onCameraPermissionResult(isGranted)
    }

    LaunchedEffect(Unit) {
        checkAndSyncPermission()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        checkAndSyncPermission()
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = Color(0xFF121212),
    ) {
        if (!uiState.hasCameraPermission) {
            CameraPermissionContent(
                onRequestPermission = {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                },
            )
        } else {
            RulerMeasurementContent(
                uiState = uiState,
                anchorPlacedEvents = viewModel.anchorPlacedEvents,
                onPlaceAnchor = viewModel::onPlaceAnchor,
                onUndo = viewModel::onUndo,
                onClear = viewModel::onClear,
                projectToScreen = viewModel::projectToScreen,
            )
        }
    }
}

@Composable
fun CameraPermissionContent(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag("camera_permission_screen"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Default.CameraAlt,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.camera_permission_required_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = Color.White,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.camera_permission_required_message),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = Color.LightGray,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onRequestPermission,
            modifier = Modifier.testTag("grant_permission_button"),
        ) {
            Text(text = stringResource(R.string.grant_camera_permission))
        }
    }
}

@Composable
fun RulerMeasurementContent(
    uiState: RulerUiState,
    anchorPlacedEvents: Flow<Unit> = emptyFlow(),
    onPlaceAnchor: () -> Unit = {},
    onUndo: () -> Unit = {},
    onClear: () -> Unit = {},
    projectToScreen: (Vector3D, ViewportSize) -> ScreenPosition? = { _, _ -> null },
    modifier: Modifier = Modifier,
) {
    val hapticFeedback = LocalHapticFeedback.current
    LaunchedEffect(anchorPlacedEvents) {
        anchorPlacedEvents.collect {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Box(modifier = modifier.fillMaxSize().testTag("ruler_measurement_content")) {
        // Confirmed Ruler Segments, Preview Segment, and distance labels
        MeasurementOverlay(
            uiState = uiState,
            projectToScreen = projectToScreen,
        )

        // Reticle fixed at center
        Reticle(
            hasValidHit = uiState.hasValidHit,
            anchorPlacedEvents = anchorPlacedEvents,
            modifier = Modifier.align(Alignment.Center),
        )

        // Top Tracking State Banner
        TrackingStateBanner(
            trackingState = uiState.trackingState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp, start = 16.dp, end = 16.dp),
        )

        // Plane Scan Guidance prompting user when reticle is not snapped to a plane
        if (uiState.showScanGuidance) {
            PlaneScanGuidanceCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 120.dp, start = 24.dp, end = 24.dp),
            )
        }

        // Bottom Controls
        BottomControlBar(
            uiState = uiState,
            onPlaceAnchor = onPlaceAnchor,
            onUndo = onUndo,
            onClear = onClear,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp, start = 16.dp, end = 16.dp),
        )
    }
}

/**
 * Guidance UI prompting user to scan the surrounding area or aim at a detected plane.
 * Displayed when reticle is not snapped to a valid detected plane.
 */
@Composable
fun PlaneScanGuidanceCard(
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.testTag("plane_scan_guidance"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xCC263238)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = Color(0xFF81D4FA),
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = stringResource(R.string.guidance_aim_at_plane),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Banner displaying the current spatial tracking state.
 * Aligned with GLOSSARY.md Tracking State terminology.
 */
@Composable
fun TrackingStateBanner(
    trackingState: TrackingState,
    modifier: Modifier = Modifier,
) {
    val (stateText, backgroundColor) = when (trackingState) {
        TrackingState.READY -> Pair(
            stringResource(R.string.tracking_ready),
            Color(0xCC1B5E20),
        )
        TrackingState.LOST -> Pair(
            stringResource(R.string.tracking_lost),
            Color(0xCCB71C1C),
        )
        else -> Pair(
            stringResource(R.string.tracking_searching),
            Color(0xCC212121),
        )
    }

    Card(
        modifier = modifier.testTag("tracking_state_banner"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
    ) {
        Text(
            text = stateText,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
fun BottomControlBar(
    uiState: RulerUiState,
    onPlaceAnchor: () -> Unit = {},
    onUndo: () -> Unit = {},
    onClear: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Accumulated Distance Summary Card
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xCC000000)),
            modifier = Modifier.testTag("distance_card"),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.measurement_total_distance_label),
                    color = Color.LightGray,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.testTag("total_distance_label"),
                )
                Text(
                    text = uiState.displayedDistanceText,
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("total_distance_value"),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Action Buttons Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledIconButton(
                onClick = onUndo,
                enabled = uiState.canUndo,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color(0x88424242),
                    disabledContainerColor = Color(0x44212121),
                ),
                modifier = Modifier.testTag("button_undo"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = stringResource(R.string.action_undo),
                    tint = if (uiState.canUndo) Color.White else Color.Gray,
                )
            }

            // Main Anchor Placement Button
            FilledIconButton(
                onClick = onPlaceAnchor,
                enabled = uiState.canPlaceAnchor,
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    disabledContainerColor = Color(0x44212121),
                ),
                modifier = Modifier
                    .size(64.dp)
                    .testTag("button_place_anchor"),
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.action_place_anchor),
                    modifier = Modifier.size(32.dp),
                    tint = if (uiState.canPlaceAnchor) Color.Black else Color.Gray,
                )
            }

            FilledIconButton(
                onClick = onClear,
                enabled = uiState.canClear,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color(0x88424242),
                    disabledContainerColor = Color(0x44212121),
                ),
                modifier = Modifier.testTag("button_clear"),
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.action_clear),
                    tint = if (uiState.canClear) Color.White else Color.Gray,
                )
            }
        }
    }
}

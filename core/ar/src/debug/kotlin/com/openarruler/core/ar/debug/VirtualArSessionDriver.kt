package com.openarruler.core.ar.debug

import com.openarruler.core.ar.ArSessionPort
import com.openarruler.core.ar.HitResult
import com.openarruler.core.ar.PlaneHitFilter
import com.openarruler.core.ar.ScreenPosition
import com.openarruler.core.ar.ViewportSize
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Debug-only virtual implementation of [ArSessionPort] that injects synthetic 3D planes,
 * camera poses, raycast hits, preset scenarios, and perspective screen projections
 * without requiring ARCore hardware or a physical camera.
 */
class VirtualArSessionDriver(
    private val initialCameraPose: VirtualCameraPose = VirtualCameraPose(),
) : ArSessionPort {

    private var cameraPose: VirtualCameraPose = initialCameraPose
    private val planes = mutableListOf<VirtualPlane>()
    private var isTrackingLostSimulated: Boolean = false
    private var activeScenario: VirtualArScenario? = null
    private var currentWaypointIndex: Int = 0
    private var isDestroyed: Boolean = false

    private val _trackingState = MutableStateFlow(TrackingState.SEARCHING)
    override val trackingState: StateFlow<TrackingState> = _trackingState.asStateFlow()

    private val _currentHitResult = MutableStateFlow<HitResult?>(null)
    override val currentHitResult: StateFlow<HitResult?> = _currentHitResult.asStateFlow()

    private val _driverState = MutableStateFlow(
        VirtualArDriverState(
            cameraPose = cameraPose,
            trackingState = TrackingState.SEARCHING,
        ),
    )
    val driverState: StateFlow<VirtualArDriverState> = _driverState.asStateFlow()

    fun spawnHorizontalPlane(plane: VirtualPlane = VirtualPlane.horizontal()) {
        spawnAndAimAtPlane(plane)
    }

    fun spawnVerticalPlane(plane: VirtualPlane = VirtualPlane.vertical()) {
        spawnAndAimAtPlane(plane)
    }

    fun clearPlanes() {
        planes.clear()
        activeScenario = null
        currentWaypointIndex = 0
        recomputeState()
    }

    fun moveCamera(dx: Float = 0f, dy: Float = 0f, dz: Float = 0f) {
        cameraPose = cameraPose.translate(dx = dx, dy = dy, dz = dz)
        recomputeState()
    }

    fun rotateCamera(deltaYawDegrees: Float = 0f, deltaPitchDegrees: Float = 0f) {
        cameraPose = cameraPose.rotate(
            deltaYawDegrees = deltaYawDegrees,
            deltaPitchDegrees = deltaPitchDegrees,
        )
        recomputeState()
    }

    fun setTrackingLostSimulated(lost: Boolean) {
        isTrackingLostSimulated = lost
        recomputeState()
    }

    fun loadScenario(scenarioId: VirtualArScenarioId) {
        val scenario = VirtualArScenario.forId(scenarioId)
        planes.clear()
        planes.addAll(scenario.planes)
        isTrackingLostSimulated = false
        activeScenario = scenario
        currentWaypointIndex = 0
        cameraPose = scenario.waypoints.first().cameraPose
        recomputeState()
    }

    fun stepScenarioForward(): Boolean = stepScenario(delta = 1)

    fun stepScenarioBackward(): Boolean = stepScenario(delta = -1)

    fun reset() {
        cameraPose = initialCameraPose
        planes.clear()
        isTrackingLostSimulated = false
        activeScenario = null
        currentWaypointIndex = 0
        recomputeState()
    }

    override fun hitTest(x: Float, y: Float): HitResult? {
        if (isDestroyed || _trackingState.value != TrackingState.READY) return null
        return computeCenterHit()
    }

    override fun projectToScreen(position: Vector3D, viewport: ViewportSize): ScreenPosition? {
        if (isDestroyed) return null
        return cameraPose.projectToScreen(position, viewport)
    }

    fun projectSegmentToScreen(
        start: Vector3D,
        end: Vector3D,
        viewport: ViewportSize,
    ): Pair<ScreenPosition, ScreenPosition>? {
        if (isDestroyed) return null
        return cameraPose.projectSegmentToScreen(start, end, viewport)
    }

    override fun resume() {
        if (isDestroyed) return
        recomputeState()
    }

    override fun pause() {
        // Virtual driver preserves synthetic state across pauses.
    }

    override fun destroy() {
        isDestroyed = true
        _trackingState.value = TrackingState.UNINITIALIZED
        _currentHitResult.value = null
        publishDriverState()
    }

    private fun spawnAndAimAtPlane(plane: VirtualPlane) {
        upsertPlane(plane)
        val safeCameraPos = if (cameraPose.position.distanceTo(plane.center) <= MIN_AIM_DISTANCE_METERS) {
            plane.fallbackViewingCameraPosition()
        } else {
            cameraPose.position
        }
        cameraPose = VirtualCameraPose.lookingAt(
            cameraPosition = safeCameraPos,
            target = plane.center,
            verticalFovDegrees = cameraPose.verticalFovDegrees,
        )
        recomputeState()
    }

    private fun stepScenario(delta: Int): Boolean {
        val scenario = activeScenario ?: return false
        val nextIndex = currentWaypointIndex + delta
        if (nextIndex !in scenario.waypoints.indices) return false
        currentWaypointIndex = nextIndex
        cameraPose = scenario.waypoints[currentWaypointIndex].cameraPose
        recomputeState()
        return true
    }

    private fun upsertPlane(plane: VirtualPlane) {
        planes.removeAll { it.id == plane.id }
        planes.add(plane)
    }

    private fun recomputeState() {
        if (isDestroyed) {
            _trackingState.value = TrackingState.UNINITIALIZED
            _currentHitResult.value = null
            publishDriverState()
            return
        }
        val nextTrackingState = when {
            isTrackingLostSimulated -> TrackingState.LOST
            planes.isEmpty() -> TrackingState.SEARCHING
            else -> TrackingState.READY
        }
        _trackingState.value = nextTrackingState
        _currentHitResult.value = if (nextTrackingState == TrackingState.READY) {
            computeCenterHit()
        } else {
            null
        }
        publishDriverState()
    }

    private fun publishDriverState() {
        val scenario = activeScenario
        _driverState.value = VirtualArDriverState(
            cameraPose = cameraPose,
            planes = planes.toList(),
            isTrackingLostSimulated = isTrackingLostSimulated,
            activeScenario = scenario?.id,
            currentWaypointIndex = if (scenario != null) currentWaypointIndex else 0,
            totalWaypoints = scenario?.waypoints?.size ?: 0,
            currentHitPosition = _currentHitResult.value?.hitPosition,
            trackingState = _trackingState.value,
        )
    }

    private fun computeCenterHit(): HitResult? {
        val hit = findClosestHit(cameraPose, planes) ?: return null
        val isValid = PlaneHitFilter.isValidPlaneHit(
            isTrackablePlane = true,
            isPoseInPolygon = true,
            isTracking = _trackingState.value == TrackingState.READY,
        )
        return if (isValid) HitResult(hitPosition = hit.position, isPlaneTracked = true) else null
    }

    private fun findClosestHit(pose: VirtualCameraPose, activePlanes: List<VirtualPlane>): VirtualRayHit? {
        val origin = pose.position
        val direction = pose.forwardVector()
        return activePlanes
            .mapNotNull { it.intersectRay(origin, direction) }
            .minByOrNull { it.distance }
    }

    companion object {
        private const val MIN_AIM_DISTANCE_METERS = 0.05f
    }
}

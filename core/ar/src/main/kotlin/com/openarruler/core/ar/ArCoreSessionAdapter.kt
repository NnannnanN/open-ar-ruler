package com.openarruler.core.ar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import com.google.ar.core.Frame
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal interface ArCoreSurfaceHost {
    fun onHostResume()
    fun onHostPause()
}

/**
 * Production adapter for Google ARCore session.
 * Aligned with ADR-0001: Ports and Adapters architecture, and ADR-0003: Plane-restricted raycasting.
 */
class ArCoreSessionAdapter internal constructor(
    private val engine: ArCoreSessionEngine,
    private val hasCameraPermission: () -> Boolean,
    private val displayRotationProvider: () -> Int,
) : ArSessionPort {

    constructor(context: Context) : this(
        engine = RealArCoreSessionEngine(context),
        hasCameraPermission = {
            context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        },
        displayRotationProvider = { resolveDisplayRotation(context) },
    )

    private data class CameraMatrices(
        val viewMatrix: FloatArray,
        val projectionMatrix: FloatArray,
    )

    private val sessionLock = Any()

    private var surfaceHost: ArCoreSurfaceHost? = null
    private var isResumed: Boolean = false
    private var isDestroyed: Boolean = false
    private var hasPreviouslyTracked: Boolean = false
    private var currentTextureId: Int = NO_TEXTURE_ID
    private var boundTextureId: Int = NO_TEXTURE_ID
    private var viewportWidth: Int = 0
    private var viewportHeight: Int = 0
    private var displayGeometryDirty: Boolean = true

    @Volatile
    private var latestCameraMatrices: CameraMatrices? = null

    private val _trackingState = MutableStateFlow(TrackingState.UNINITIALIZED)
    override val trackingState: StateFlow<TrackingState> = _trackingState.asStateFlow()

    private val _currentHitResult = MutableStateFlow<HitResult?>(null)
    override val currentHitResult: StateFlow<HitResult?> = _currentHitResult.asStateFlow()

    private val _frameTimestamp = MutableStateFlow(0L)
    val frameTimestamp: StateFlow<Long> = _frameTimestamp.asStateFlow()

    override fun hitTest(x: Float, y: Float): HitResult? {
        val current = _currentHitResult.value ?: return null
        return if (PlaneHitFilter.isValidPlaneHit(
                isTrackablePlane = current.isPlaneTracked,
                isPoseInPolygon = true,
                isTracking = _trackingState.value == TrackingState.READY,
            )
        ) {
            current
        } else {
            null
        }
    }

    override fun projectToScreen(position: Vector3D, viewport: ViewportSize): ScreenPosition? {
        val matrices = latestCameraMatrices ?: return null
        return ArCoreCameraMath.projectWorldToScreen(
            worldPosition = position,
            viewMatrix = matrices.viewMatrix,
            projectionMatrix = matrices.projectionMatrix,
            viewport = viewport,
        )
    }

    override fun resume() {
        val hostToResume: ArCoreSurfaceHost? = synchronized(sessionLock) {
            if (isDestroyed || !hasCameraPermission()) {
                return
            }
            if (isResumed) {
                return@synchronized surfaceHost
            }

            when (engine.ensureCreated()) {
                SessionCreateResult.CREATED -> {
                    boundTextureId = NO_TEXTURE_ID
                    displayGeometryDirty = true
                }
                SessionCreateResult.ALREADY_CREATED -> Unit
                SessionCreateResult.INSTALL_REQUESTED,
                SessionCreateResult.UNAVAILABLE,
                -> return
            }

            if (!engine.resume()) {
                return
            }

            isResumed = true
            if (_trackingState.value == TrackingState.UNINITIALIZED) {
                _trackingState.value = TrackingState.SEARCHING
            }
            surfaceHost
        }

        // Resume GL rendering outside sessionLock to avoid lock-order inversion with GLThread.
        hostToResume?.onHostResume()
    }

    override fun pause() {
        val hostToPause: ArCoreSurfaceHost? = synchronized(sessionLock) {
            if (isDestroyed) {
                return
            }
            isResumed = false
            surfaceHost
        }

        // Pause GL rendering before pausing ARCore session so GLThread exits onDrawFrame cleanly.
        hostToPause?.onHostPause()

        synchronized(sessionLock) {
            if (!isDestroyed && !isResumed) {
                engine.pause()
            }
        }
    }

    override fun destroy() {
        val hostToPause: ArCoreSurfaceHost? = synchronized(sessionLock) {
            if (isDestroyed) {
                return
            }
            isDestroyed = true
            isResumed = false
            val host = surfaceHost
            surfaceHost = null
            host
        }

        hostToPause?.onHostPause()

        synchronized(sessionLock) {
            engine.close()
            currentTextureId = NO_TEXTURE_ID
            boundTextureId = NO_TEXTURE_ID
            hasPreviouslyTracked = false
            latestCameraMatrices = null
            _trackingState.value = TrackingState.UNINITIALIZED
            _currentHitResult.value = null
            _frameTimestamp.value = 0L
        }
    }

    internal fun attachSurfaceHost(host: ArCoreSurfaceHost) {
        val shouldResumeHost = synchronized(sessionLock) {
            if (isDestroyed) {
                false
            } else {
                surfaceHost = host
                isResumed
            }
        }
        if (shouldResumeHost) {
            host.onHostResume()
        } else {
            host.onHostPause()
        }
    }

    internal fun detachSurfaceHost(host: ArCoreSurfaceHost) {
        val wasAttached = synchronized(sessionLock) {
            if (surfaceHost === host) {
                surfaceHost = null
                true
            } else {
                false
            }
        }
        if (wasAttached) {
            host.onHostPause()
        }
    }

    internal fun onSurfaceCreated(textureId: Int) {
        synchronized(sessionLock) {
            currentTextureId = textureId
            boundTextureId = NO_TEXTURE_ID
        }
    }

    internal fun onSurfaceChanged(width: Int, height: Int) {
        synchronized(sessionLock) {
            viewportWidth = width
            viewportHeight = height
            displayGeometryDirty = true
        }
    }

    internal fun onDisplayChanged() {
        synchronized(sessionLock) {
            displayGeometryDirty = true
        }
    }

    internal fun onDrawFrame(drawBackground: (Frame) -> Unit) {
        val result = synchronized(sessionLock) {
            if (!isResumed || isDestroyed || currentTextureId == NO_TEXTURE_ID) {
                return
            }
            if (viewportWidth <= 0 || viewportHeight <= 0) {
                return
            }

            if (boundTextureId != currentTextureId) {
                engine.setCameraTextureName(currentTextureId)
                boundTextureId = currentTextureId
            }
            if (displayGeometryDirty) {
                engine.setDisplayGeometry(displayRotationProvider(), viewportWidth, viewportHeight)
                displayGeometryDirty = false
            }

            val frameResult = engine.updateAndDraw(
                viewportWidth = viewportWidth,
                viewportHeight = viewportHeight,
                drawBackground = drawBackground,
            )
            if (frameResult is ArCoreFrameResult.CameraUnavailable) {
                isResumed = false
                boundTextureId = NO_TEXTURE_ID
                displayGeometryDirty = true
            }
            frameResult
        }

        val snapshot = when (result) {
            is ArCoreFrameResult.Success -> result.snapshot
            ArCoreFrameResult.TransientFailure -> return
            ArCoreFrameResult.CameraUnavailable -> {
                _trackingState.value = TrackingState.LOST
                _currentHitResult.value = null
                return
            }
        }

        if (snapshot.cameraStatus == CameraTrackingStatus.TRACKING) {
            hasPreviouslyTracked = true
        }

        val nextTrackingState = ArCoreFrameEvaluator.resolveTrackingState(
            cameraStatus = snapshot.cameraStatus,
            hasTrackedPlanes = snapshot.hasTrackedPlanes,
            hasTrackingFailureReason = snapshot.hasTrackingFailureReason,
            hasPreviouslyTracked = hasPreviouslyTracked,
        )
        val nextHit = ArCoreFrameEvaluator.selectFirstValidPlaneHit(
            candidates = snapshot.centerHitCandidates,
            trackingState = nextTrackingState,
        )

        latestCameraMatrices = CameraMatrices(
            viewMatrix = snapshot.viewMatrix,
            projectionMatrix = snapshot.projectionMatrix,
        )
        _trackingState.value = nextTrackingState
        _currentHitResult.value = nextHit
        if (snapshot.timestamp != 0L) {
            _frameTimestamp.value = snapshot.timestamp
        }
    }

    companion object {
        private const val NO_TEXTURE_ID = -1

        private fun resolveDisplayRotation(context: Context): Int {
            val displayManager = context.getSystemService(DisplayManager::class.java)
            val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            return display?.rotation ?: Surface.ROTATION_0
        }
    }
}

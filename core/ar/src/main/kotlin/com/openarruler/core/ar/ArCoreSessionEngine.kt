package com.openarruler.core.ar

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.Plane
import com.google.ar.core.Session
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.UnavailableException
import com.openarruler.core.domain.Vector3D
import com.google.ar.core.TrackingState as ArTrackingState

internal enum class SessionCreateResult {
    CREATED,
    ALREADY_CREATED,
    INSTALL_REQUESTED,
    UNAVAILABLE,
}

internal data class ArCoreFrameSnapshot(
    val timestamp: Long,
    val cameraStatus: CameraTrackingStatus,
    val hasTrackingFailureReason: Boolean,
    val hasTrackedPlanes: Boolean,
    val centerHitCandidates: List<PlaneHitCandidate>,
    val viewMatrix: FloatArray,
    val projectionMatrix: FloatArray,
)

internal sealed interface ArCoreFrameResult {
    data class Success(val snapshot: ArCoreFrameSnapshot) : ArCoreFrameResult
    data object TransientFailure : ArCoreFrameResult
    data object CameraUnavailable : ArCoreFrameResult
}

/**
 * Internal seam wrapping the ARCore [Session] API so [ArCoreSessionAdapter]
 * can be thoroughly unit-tested without native ARCore libraries or a GPU.
 */
internal interface ArCoreSessionEngine {
    fun ensureCreated(): SessionCreateResult
    fun resume(): Boolean
    fun pause()
    fun close()
    fun setCameraTextureName(textureId: Int)
    fun setDisplayGeometry(rotation: Int, width: Int, height: Int)
    fun updateAndDraw(
        viewportWidth: Int,
        viewportHeight: Int,
        drawBackground: (Frame) -> Unit,
    ): ArCoreFrameResult
}

internal class RealArCoreSessionEngine(
    private val context: Context,
) : ArCoreSessionEngine {

    private var session: Session? = null
    private var userRequestedInstall: Boolean = false

    override fun ensureCreated(): SessionCreateResult {
        if (session != null) {
            return SessionCreateResult.ALREADY_CREATED
        }

        return try {
            val activity = findActivity(context)
            if (activity != null) {
                when (ArCoreApk.getInstance().requestInstall(activity, !userRequestedInstall)) {
                    ArCoreApk.InstallStatus.INSTALL_REQUESTED -> {
                        userRequestedInstall = true
                        return SessionCreateResult.INSTALL_REQUESTED
                    }
                    ArCoreApk.InstallStatus.INSTALLED -> Unit
                }
            }

            val newSession = Session(context)
            try {
                val config = Config(newSession).apply {
                    planeFindingMode = Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL
                    focusMode = Config.FocusMode.AUTO
                    updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
                    lightEstimationMode = Config.LightEstimationMode.DISABLED
                    instantPlacementMode = Config.InstantPlacementMode.DISABLED
                }
                newSession.configure(config)
                session = newSession
                SessionCreateResult.CREATED
            } catch (error: Throwable) {
                runCatching { newSession.close() }
                throw error
            }
        } catch (error: UnavailableException) {
            Log.w(TAG, "ARCore is unavailable on this device", error)
            SessionCreateResult.UNAVAILABLE
        } catch (error: SecurityException) {
            Log.w(TAG, "Camera permission is required to initialize ARCore session", error)
            SessionCreateResult.UNAVAILABLE
        } catch (error: UnsatisfiedLinkError) {
            Log.w(TAG, "ARCore native library could not be loaded in this environment", error)
            SessionCreateResult.UNAVAILABLE
        } catch (error: RuntimeException) {
            Log.e(TAG, "Unexpected error while creating ARCore session", error)
            SessionCreateResult.UNAVAILABLE
        }
    }

    override fun resume(): Boolean {
        val activeSession = session ?: return false
        return try {
            activeSession.resume()
            true
        } catch (error: CameraNotAvailableException) {
            Log.w(TAG, "Camera became unavailable while resuming ARCore session", error)
            close()
            false
        } catch (error: SecurityException) {
            Log.w(TAG, "Camera permission missing while resuming ARCore session", error)
            false
        } catch (error: RuntimeException) {
            Log.e(TAG, "Failed to resume ARCore session", error)
            false
        }
    }

    override fun pause() {
        val activeSession = session ?: return
        runCatching { activeSession.pause() }
            .onFailure { error -> Log.w(TAG, "Failed to pause ARCore session", error) }
    }

    override fun close() {
        val activeSession = session ?: return
        session = null
        runCatching { activeSession.close() }
            .onFailure { error -> Log.w(TAG, "Failed to close ARCore session", error) }
    }

    override fun setCameraTextureName(textureId: Int) {
        val activeSession = session ?: return
        runCatching { activeSession.setCameraTextureName(textureId) }
            .onFailure { error -> Log.e(TAG, "Failed to bind ARCore camera texture", error) }
    }

    override fun setDisplayGeometry(rotation: Int, width: Int, height: Int) {
        val activeSession = session ?: return
        runCatching { activeSession.setDisplayGeometry(rotation, width, height) }
            .onFailure { error -> Log.e(TAG, "Failed to update ARCore display geometry", error) }
    }

    override fun updateAndDraw(
        viewportWidth: Int,
        viewportHeight: Int,
        drawBackground: (Frame) -> Unit,
    ): ArCoreFrameResult {
        val activeSession = session ?: return ArCoreFrameResult.CameraUnavailable
        val frame = try {
            activeSession.update()
        } catch (error: CameraNotAvailableException) {
            Log.w(TAG, "Camera became unavailable during ARCore frame update", error)
            close()
            return ArCoreFrameResult.CameraUnavailable
        } catch (error: RuntimeException) {
            Log.w(TAG, "Failed to update ARCore frame", error)
            return ArCoreFrameResult.TransientFailure
        }

        // Always draw the live camera feed even while AR tracking is initializing or paused.
        drawBackground(frame)

        val camera = frame.camera
        val cameraStatus = when (camera.trackingState) {
            ArTrackingState.TRACKING -> CameraTrackingStatus.TRACKING
            ArTrackingState.PAUSED -> CameraTrackingStatus.PAUSED
            ArTrackingState.STOPPED -> CameraTrackingStatus.STOPPED
        }
        val hasFailureReason = camera.trackingFailureReason != TrackingFailureReason.NONE
        val hasTrackedPlanes = activeSession.getAllTrackables(Plane::class.java).any { plane ->
            plane.trackingState == ArTrackingState.TRACKING && plane.subsumedBy == null
        }

        val hitCandidates = if (
            cameraStatus == CameraTrackingStatus.TRACKING &&
            viewportWidth > 0 &&
            viewportHeight > 0
        ) {
            val cameraPose = camera.pose
            val cameraPos = Vector3D(cameraPose.tx(), cameraPose.ty(), cameraPose.tz())
            frame.hitTest(viewportWidth / 2f, viewportHeight / 2f).map { hit ->
                val trackable = hit.trackable
                val hitPose = hit.hitPose
                val hitPos = Vector3D(hitPose.tx(), hitPose.ty(), hitPose.tz())
                if (trackable is Plane) {
                    val centerPose = trackable.centerPose
                    val normalAxis = centerPose.yAxis
                    val isFrontFacing = ArCoreCameraMath.isPointInFrontOfPlane(
                        planeCenter = Vector3D(centerPose.tx(), centerPose.ty(), centerPose.tz()),
                        planeNormal = Vector3D(normalAxis[0], normalAxis[1], normalAxis[2]),
                        point = cameraPos,
                    )
                    PlaneHitCandidate(
                        isPlane = true,
                        isPlaneTracking = trackable.trackingState == ArTrackingState.TRACKING,
                        isSubsumed = trackable.subsumedBy != null,
                        isPoseInPolygon = trackable.isPoseInPolygon(hitPose),
                        isFrontFacing = isFrontFacing,
                        hitPosition = hitPos,
                    )
                } else {
                    PlaneHitCandidate(
                        isPlane = false,
                        isPlaneTracking = false,
                        isSubsumed = false,
                        isPoseInPolygon = false,
                        isFrontFacing = false,
                        hitPosition = hitPos,
                    )
                }
            }
        } else {
            emptyList()
        }

        val viewMatrix = FloatArray(MATRIX_SIZE)
        val projectionMatrix = FloatArray(MATRIX_SIZE)
        camera.getViewMatrix(viewMatrix, 0)
        camera.getProjectionMatrix(projectionMatrix, 0, NEAR_CLIP_METERS, FAR_CLIP_METERS)

        return ArCoreFrameResult.Success(
            ArCoreFrameSnapshot(
                timestamp = frame.timestamp,
                cameraStatus = cameraStatus,
                hasTrackingFailureReason = hasFailureReason,
                hasTrackedPlanes = hasTrackedPlanes,
                centerHitCandidates = hitCandidates,
                viewMatrix = viewMatrix,
                projectionMatrix = projectionMatrix,
            ),
        )
    }

    companion object {
        private const val TAG = "RealArCoreSessionEngine"
        private const val MATRIX_SIZE = 16
        private const val NEAR_CLIP_METERS = 0.05f
        private const val FAR_CLIP_METERS = 100.0f

        private fun findActivity(context: Context): Activity? {
            var current: Context? = context
            while (current is ContextWrapper) {
                if (current is Activity) return current
                current = current.baseContext
            }
            return current as? Activity
        }
    }
}

package com.openarruler.core.ar

import com.google.ar.core.Frame
import com.openarruler.core.domain.TrackingState
import com.openarruler.core.domain.Vector3D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ArCoreSessionAdapterTest {

    private class FakeArCoreSessionEngine : ArCoreSessionEngine {
        val events = mutableListOf<String>()
        var createResult: SessionCreateResult = SessionCreateResult.CREATED
        var resumeSucceeds: Boolean = true
        var nextResult: ArCoreFrameResult? = null
        var nextSnapshot: ArCoreFrameSnapshot? = null
        var boundTextures = mutableListOf<Int>()
        var displayGeometries = mutableListOf<Triple<Int, Int, Int>>()
        var drawCount: Int = 0
        private var created: Boolean = false

        override fun ensureCreated(): SessionCreateResult {
            events.add("engine.ensureCreated")
            if (created) return SessionCreateResult.ALREADY_CREATED
            if (createResult == SessionCreateResult.CREATED) {
                created = true
            }
            return createResult
        }

        override fun resume(): Boolean {
            events.add("engine.resume")
            return resumeSucceeds
        }

        override fun pause() {
            events.add("engine.pause")
        }

        override fun close() {
            events.add("engine.close")
            created = false
        }

        override fun setCameraTextureName(textureId: Int) {
            events.add("engine.setCameraTextureName($textureId)")
            boundTextures.add(textureId)
        }

        override fun setDisplayGeometry(rotation: Int, width: Int, height: Int) {
            events.add("engine.setDisplayGeometry($rotation,$width,$height)")
            displayGeometries.add(Triple(rotation, width, height))
        }

        override fun updateAndDraw(
            viewportWidth: Int,
            viewportHeight: Int,
            drawBackground: (Frame) -> Unit,
        ): ArCoreFrameResult {
            events.add("engine.updateAndDraw($viewportWidth,$viewportHeight)")
            drawCount++
            val explicit = nextResult
            if (explicit != null) {
                if (explicit is ArCoreFrameResult.CameraUnavailable) {
                    created = false
                }
                return explicit
            }
            val snapshot = nextSnapshot ?: return ArCoreFrameResult.TransientFailure
            return ArCoreFrameResult.Success(snapshot)
        }
    }

    private class RecordingSurfaceHost(
        private val events: MutableList<String>,
    ) : ArCoreSurfaceHost {
        override fun onHostResume() {
            events.add("host.onResume")
        }

        override fun onHostPause() {
            events.add("host.onPause")
        }
    }

    @Test
    fun resume_withoutCameraPermission_doesNotCreateSession() {
        val engine = FakeArCoreSessionEngine()
        val adapter = ArCoreSessionAdapter(
            engine = engine,
            hasCameraPermission = { false },
            displayRotationProvider = { 0 },
        )

        adapter.resume()

        assertEquals(emptyList<String>(), engine.events)
        assertEquals(TrackingState.UNINITIALIZED, adapter.trackingState.value)
    }

    @Test
    fun permissionGrantedBeforeSurfaceAttached_bindsTextureGeometryAndUpdatesFrameState() {
        val engine = FakeArCoreSessionEngine()
        val host = RecordingSurfaceHost(engine.events)
        var rotation = 0
        val adapter = ArCoreSessionAdapter(
            engine = engine,
            hasCameraPermission = { true },
            displayRotationProvider = { rotation },
        )

        // Mirrors real device permission flow: resume() runs before GLSurfaceView attaches
        adapter.resume()
        assertEquals(TrackingState.SEARCHING, adapter.trackingState.value)

        adapter.attachSurfaceHost(host)
        adapter.onSurfaceCreated(textureId = 42)
        adapter.onSurfaceChanged(width = 1080, height = 2400)

        val viewport = ViewportSize(1080, 2400)
        engine.nextSnapshot = ArCoreFrameSnapshot(
            timestamp = 1000L,
            cameraStatus = CameraTrackingStatus.TRACKING,
            hasTrackingFailureReason = false,
            hasTrackedPlanes = true,
            centerHitCandidates = listOf(
                // Feature point must be ignored per ADR-0003
                PlaneHitCandidate(
                    isPlane = false,
                    isPlaneTracking = false,
                    isSubsumed = false,
                    isPoseInPolygon = false,
                    isFrontFacing = false,
                    hitPosition = Vector3D(9f, 9f, -9f),
                ),
                // Out-of-polygon plane hit must be ignored per ADR-0003
                PlaneHitCandidate(
                    isPlane = true,
                    isPlaneTracking = true,
                    isSubsumed = false,
                    isPoseInPolygon = false,
                    isFrontFacing = true,
                    hitPosition = Vector3D(5f, 5f, -5f),
                ),
                // Valid front-facing tracked plane hit
                PlaneHitCandidate(
                    isPlane = true,
                    isPlaneTracking = true,
                    isSubsumed = false,
                    isPoseInPolygon = true,
                    isFrontFacing = true,
                    hitPosition = Vector3D(0f, 0f, -1.5f),
                ),
            ),
            viewMatrix = ArCoreCameraMathTest.identityMatrix(),
            projectionMatrix = ArCoreCameraMathTest.perspectiveMatrix(
                verticalFovDegrees = 60f,
                aspect = viewport.width.toFloat() / viewport.height.toFloat(),
                near = 0.05f,
                far = 100f,
            ),
        )

        adapter.onDrawFrame {}

        assertEquals(listOf(42), engine.boundTextures)
        assertEquals(listOf(Triple(0, 1080, 2400)), engine.displayGeometries)
        assertEquals(TrackingState.READY, adapter.trackingState.value)
        assertEquals(HitResult(Vector3D(0f, 0f, -1.5f), isPlaneTracked = true), adapter.currentHitResult.value)
        assertEquals(1000L, adapter.frameTimestamp.value)

        val projected = adapter.projectToScreen(Vector3D(0f, 0f, -1.5f), viewport)
        assertNotNull(projected)
        assertEquals(540f, projected!!.x, 0.5f)
        assertEquals(1200f, projected.y, 0.5f)

        // Display rotation triggers fresh setDisplayGeometry on next frame without rebinding texture
        rotation = 2
        adapter.onDisplayChanged()
        adapter.onDrawFrame {}
        assertEquals(listOf(42), engine.boundTextures)
        assertEquals(listOf(Triple(0, 1080, 2400), Triple(2, 1080, 2400)), engine.displayGeometries)
    }

    @Test
    fun surfaceContextRecreated_rebindsNewCameraTextureName() {
        val engine = FakeArCoreSessionEngine()
        val adapter = ArCoreSessionAdapter(
            engine = engine,
            hasCameraPermission = { true },
            displayRotationProvider = { 0 },
        )

        adapter.resume()
        adapter.onSurfaceCreated(textureId = 7)
        adapter.onSurfaceChanged(width = 1080, height = 2400)
        adapter.onDrawFrame {}

        // Simulate GL context recreation (e.g. toggling debug virtual mode or background return)
        adapter.onSurfaceCreated(textureId = 19)
        adapter.onDrawFrame {}

        assertEquals(listOf(7, 19), engine.boundTextures)
    }

    @Test
    fun pauseAndResume_enforcesSafeOrderBetweenSurfaceHostAndArCoreSession() {
        val engine = FakeArCoreSessionEngine()
        val host = RecordingSurfaceHost(engine.events)
        val adapter = ArCoreSessionAdapter(
            engine = engine,
            hasCameraPermission = { true },
            displayRotationProvider = { 0 },
        )

        adapter.attachSurfaceHost(host)
        engine.events.clear()

        adapter.resume()
        assertEquals(
            listOf("engine.ensureCreated", "engine.resume", "host.onResume"),
            engine.events,
        )

        engine.events.clear()
        adapter.pause()
        assertEquals(
            listOf("host.onPause", "engine.pause"),
            engine.events,
        )
    }

    @Test
    fun trackingTransitions_initialPausedIsSearching_andLostAfterTracking() {
        val engine = FakeArCoreSessionEngine()
        val adapter = ArCoreSessionAdapter(
            engine = engine,
            hasCameraPermission = { true },
            displayRotationProvider = { 0 },
        )

        adapter.resume()
        adapter.onSurfaceCreated(textureId = 11)
        adapter.onSurfaceChanged(width = 1080, height = 2400)

        // Initial PAUSED with no failure reason stays SEARCHING (not false-positive LOST)
        engine.nextSnapshot = ArCoreFrameSnapshot(
            timestamp = 1L,
            cameraStatus = CameraTrackingStatus.PAUSED,
            hasTrackingFailureReason = false,
            hasTrackedPlanes = false,
            centerHitCandidates = emptyList(),
            viewMatrix = ArCoreCameraMathTest.identityMatrix(),
            projectionMatrix = ArCoreCameraMathTest.identityMatrix(),
        )
        adapter.onDrawFrame {}
        assertEquals(TrackingState.SEARCHING, adapter.trackingState.value)

        // Once tracked with planes -> READY
        engine.nextSnapshot = engine.nextSnapshot!!.copy(
            timestamp = 2L,
            cameraStatus = CameraTrackingStatus.TRACKING,
            hasTrackedPlanes = true,
        )
        adapter.onDrawFrame {}
        assertEquals(TrackingState.READY, adapter.trackingState.value)

        // Subsequent PAUSED -> LOST and hit result cleared
        engine.nextSnapshot = engine.nextSnapshot!!.copy(
            timestamp = 3L,
            cameraStatus = CameraTrackingStatus.PAUSED,
            hasTrackingFailureReason = true,
            centerHitCandidates = emptyList(),
        )
        adapter.onDrawFrame {}
        assertEquals(TrackingState.LOST, adapter.trackingState.value)
        assertNull(adapter.currentHitResult.value)
    }

    @Test
    fun destroy_pausesSurfaceClosesEngineAndResetsState() {
        val engine = FakeArCoreSessionEngine()
        val host = RecordingSurfaceHost(engine.events)
        val adapter = ArCoreSessionAdapter(
            engine = engine,
            hasCameraPermission = { true },
            displayRotationProvider = { 0 },
        )

        adapter.attachSurfaceHost(host)
        adapter.resume()
        engine.events.clear()

        adapter.destroy()

        assertEquals(listOf("host.onPause", "engine.close"), engine.events)
        assertEquals(TrackingState.UNINITIALIZED, adapter.trackingState.value)
        assertNull(adapter.currentHitResult.value)
        assertNull(adapter.projectToScreen(Vector3D(0f, 0f, -1f), ViewportSize(1080, 2400)))
    }

    @Test
    fun cameraUnavailableDuringDraw_resetsStateAndAllowsCleanRecoveryOnNextResume() {
        val engine = FakeArCoreSessionEngine()
        val adapter = ArCoreSessionAdapter(
            engine = engine,
            hasCameraPermission = { true },
            displayRotationProvider = { 0 },
        )

        adapter.resume()
        adapter.onSurfaceCreated(textureId = 5)
        adapter.onSurfaceChanged(width = 1080, height = 2400)

        engine.nextResult = ArCoreFrameResult.CameraUnavailable
        adapter.onDrawFrame {}

        assertEquals(TrackingState.LOST, adapter.trackingState.value)
        assertNull(adapter.currentHitResult.value)

        // Subsequent resume recreates the ARCore session and rebinds camera texture & display geometry
        engine.nextResult = null
        engine.nextSnapshot = ArCoreFrameSnapshot(
            timestamp = 200L,
            cameraStatus = CameraTrackingStatus.TRACKING,
            hasTrackingFailureReason = false,
            hasTrackedPlanes = true,
            centerHitCandidates = emptyList(),
            viewMatrix = ArCoreCameraMathTest.identityMatrix(),
            projectionMatrix = ArCoreCameraMathTest.identityMatrix(),
        )
        adapter.resume()
        adapter.onDrawFrame {}

        assertEquals(listOf(5, 5), engine.boundTextures)
        assertEquals(listOf(Triple(0, 1080, 2400), Triple(0, 1080, 2400)), engine.displayGeometries)
        assertEquals(TrackingState.READY, adapter.trackingState.value)
    }
}

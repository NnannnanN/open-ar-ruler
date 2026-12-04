package com.openarruler.core.ar

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.display.DisplayManager
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * [GLSurfaceView] hosting the ARCore camera background renderer and driving
 * per-frame updates on [ArCoreSessionAdapter].
 */
@SuppressLint("ViewConstructor")
class ArCoreCameraView(
    context: Context,
    private val sessionAdapter: ArCoreSessionAdapter,
) : GLSurfaceView(context),
    ArCoreSurfaceHost {

    private val backgroundRenderer = CameraBackgroundRenderer()
    private val displayManager: DisplayManager? = context.getSystemService(DisplayManager::class.java)

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            sessionAdapter.onDisplayChanged()
        }
    }

    private val glRenderer = object : Renderer {
        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES20.glClearColor(0.0f, 0.0f, 0.0f, 1.0f)
            val textureId = backgroundRenderer.createOnGlThread()
            sessionAdapter.onSurfaceCreated(textureId)
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            GLES20.glViewport(0, 0, width, height)
            backgroundRenderer.invalidateTexCoords()
            sessionAdapter.onSurfaceChanged(width, height)
        }

        override fun onDrawFrame(gl: GL10?) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            sessionAdapter.onDrawFrame { frame ->
                backgroundRenderer.draw(frame)
            }
        }
    }

    init {
        preserveEGLContextOnPause = true
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(glRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        setWillNotDraw(false)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        displayManager?.registerDisplayListener(displayListener, null)
        sessionAdapter.attachSurfaceHost(this)
    }

    override fun onDetachedFromWindow() {
        displayManager?.unregisterDisplayListener(displayListener)
        sessionAdapter.detachSurfaceHost(this)
        super.onDetachedFromWindow()
    }

    override fun onHostResume() {
        onResume()
    }

    override fun onHostPause() {
        onPause()
    }
}

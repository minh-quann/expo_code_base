package com.minhquan.expobase.camerastream

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ViewGroup
import expo.modules.kotlin.AppContext
import expo.modules.kotlin.viewevent.EventDispatcher
import expo.modules.kotlin.views.ExpoView
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

class CustomCameraStreamView(context: Context, appContext: AppContext) :
    ExpoView(context, appContext) {

    private val TAG = "CustomCameraStream"

    val onConnected by EventDispatcher()
    val onDisconnected by EventDispatcher()
    val onError by EventDispatcher()
    val onFirstFrameRendered by EventDispatcher()
    val onVideoDimensionsChanged by EventDispatcher()

    private val mainHandler = Handler(Looper.getMainLooper())

    var currentUrl: String = ""
        private set
    var isMuted: Boolean = true
        private set
    var resizeMode: String = "contain"
        private set
    var isPaused: Boolean = false
        private set

    private var surfaceViewRenderer: SurfaceViewRenderer? = null
    private var currentSession: CameraStreamManager.StreamSession? = null

    private var videoWidth: Int = 0
    private var videoHeight: Int = 0

    init {
        CameraStreamManager.initializeWebRTC(context)
        createRendererView()
    }

    fun getRenderer(): SurfaceViewRenderer? = surfaceViewRenderer

    private fun createRendererView() {
        if (surfaceViewRenderer != null) {
            removeView(surfaceViewRenderer)
            try {
                surfaceViewRenderer?.release()
            } catch (_: Exception) {}
            surfaceViewRenderer = null
        }

        setBackgroundColor(android.graphics.Color.BLACK)

        val eglCtx = CameraStreamManager.getOrCreateEglBase().eglBaseContext
        surfaceViewRenderer = SurfaceViewRenderer(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            init(eglCtx, object : RendererCommon.RendererEvents {
                override fun onFirstFrameRendered() {
                    mainHandler.post {
                        dispatchFirstFrame()
                    }
                }

                override fun onFrameResolutionChanged(width: Int, height: Int, rotation: Int) {
                    videoWidth = width
                    videoHeight = height
                    mainHandler.post {
                        layoutRenderer()
                        currentSession?.notifyDimensions(width, height)
                    }
                }
            })
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            setEnableHardwareScaler(true)
        }
        addView(surfaceViewRenderer)
    }

    private fun layoutRenderer() {
        val renderer = surfaceViewRenderer ?: return
        val w = this.width
        val h = this.height
        if (w <= 0 || h <= 0) return

        if (resizeMode == "cover" || videoWidth <= 0 || videoHeight <= 0) {
            renderer.layout(0, 0, w, h)
        } else {
            val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
            val parentRatio = w.toFloat() / h.toFloat()

            val (renderW, renderH) = if (videoRatio > parentRatio) {
                Pair(w, (w / videoRatio).toInt())
            } else {
                Pair((h * videoRatio).toInt(), h)
            }

            val leftOffset = (w - renderW) / 2
            val topOffset = (h - renderH) / 2
            renderer.layout(leftOffset, topOffset, leftOffset + renderW, topOffset + renderH)
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        layoutRenderer()
    }

    fun setUrl(url: String) {
        if (currentUrl == url) return
        if (currentUrl.isNotBlank()) {
            CameraStreamManager.releaseView(this, currentUrl)
            currentSession = null
        }
        currentUrl = url
        if (currentUrl.isNotBlank() && isAttachedToWindow) {
            currentSession = CameraStreamManager.acquireSession(context, currentUrl, this)
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        currentSession?.updateTrackMute()
    }

    fun setResizeMode(mode: String) {
        if (resizeMode == mode) return
        resizeMode = mode
        mainHandler.post {
            layoutRenderer()
        }
    }

    fun setPaused(paused: Boolean) {
        if (isPaused == paused) return
        isPaused = paused
        currentSession?.updateViewPauseState(this)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (surfaceViewRenderer == null) {
            createRendererView()
        }
        if (currentUrl.isNotBlank()) {
            currentSession = CameraStreamManager.acquireSession(context, currentUrl, this)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        if (currentUrl.isNotBlank()) {
            CameraStreamManager.releaseView(this, currentUrl)
            currentSession = null
        }
        surfaceViewRenderer?.let { renderer ->
            try {
                removeView(renderer)
                renderer.release()
            } catch (_: Exception) {}
        }
        surfaceViewRenderer = null
    }

    fun dispatchConnected() {
        onConnected(mapOf<String, Any>())
    }

    fun dispatchDisconnected() {
        onDisconnected(mapOf<String, Any>())
    }

    fun dispatchError(message: String) {
        onError(mapOf("message" to message))
    }

    fun dispatchFirstFrame() {
        onFirstFrameRendered(mapOf<String, Any>())
    }

    fun dispatchDimensions(w: Int, h: Int) {
        videoWidth = w
        videoHeight = h
        layoutRenderer()
        onVideoDimensionsChanged(
            mapOf(
                "width" to w,
                "height" to h
            )
        )
    }
}

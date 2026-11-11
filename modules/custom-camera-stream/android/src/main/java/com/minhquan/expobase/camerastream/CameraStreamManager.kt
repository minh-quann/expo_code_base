package com.minhquan.expobase.camerastream

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.util.Log
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.webrtc.*
import org.webrtc.audio.AudioDeviceModule
import org.webrtc.audio.JavaAudioDeviceModule
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Singleton manager that maintains WebRTC stream sessions and PeerConnections independently of UI View lifecycle.
 * Keeps connections alive across screen rotation and Fullscreen/Card transitions.
 */
object CameraStreamManager {
    private const val TAG = "CameraStreamManager"
    private const val GRACE_PERIOD_MS = 5000L

    val mainHandler = Handler(Looper.getMainLooper())
    private val backgroundExecutor = Executors.newSingleThreadExecutor()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var sharedEglBase: EglBase? = null

    @Synchronized
    fun getOrCreateEglBase(): EglBase {
        if (sharedEglBase == null) {
            sharedEglBase = EglBase.create()
        }
        return sharedEglBase!!
    }

    private var isInitialized = false

    @Synchronized
    fun initializeWebRTC(context: Context) {
        if (!isInitialized) {
            // Suppress known WebRTC native driver crash during SurfaceTexture.nativeUpdateTexImage
            val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                var isUpdateTexImageError = false
                var current: Throwable? = throwable
                while (current != null) {
                    if (current is RuntimeException &&
                        current.message?.contains("Error during updateTexImage") == true
                    ) {
                        isUpdateTexImageError = true
                        break
                    }
                    current = current.cause
                }

                if (isUpdateTexImageError) {
                    Log.e(TAG, "Suppressed WebRTC SurfaceTexture updateTexImage crash on thread: ${thread.name}", throwable)
                    return@setDefaultUncaughtExceptionHandler
                }
                defaultHandler?.uncaughtException(thread, throwable)
            }

            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            isInitialized = true
        }
    }

    class StreamSession(
        val url: String,
        val context: Context
    ) {
        var peerConnectionFactory: PeerConnectionFactory? = null
        var peerConnection: PeerConnection? = null
        var videoTrack: VideoTrack? = null
        var audioTrack: AudioTrack? = null
        var audioDeviceModule: AudioDeviceModule? = null
        var activeCall: Call? = null

        var isConnected: Boolean = false
        var isConnecting: Boolean = false
        var lastError: String? = null
        var videoWidth: Int = 0
        var videoHeight: Int = 0

        val attachedViews = ConcurrentHashMap.newKeySet<CustomCameraStreamView>()
        private var cleanupRunnable: Runnable? = null

        @Synchronized
        fun addView(view: CustomCameraStreamView) {
            cleanupRunnable?.let {
                mainHandler.removeCallbacks(it)
                cleanupRunnable = null
            }
            attachedViews.add(view)

            // Attach renderer as video sink if track already exists and view is not paused
            videoTrack?.let { track ->
                if (!view.isPaused) {
                    view.getRenderer()?.let { renderer ->
                        try {
                            track.addSink(renderer)
                        } catch (e: Exception) {
                            Log.e(TAG, "Error adding sink to videoTrack: ${e.message}")
                        }
                    }
                }
            }

            updateTrackState()

            // Immediately notify view if already connected or dimensions are available
            if (isConnected) {
                view.dispatchConnected()
            }
            if (videoWidth > 0 && videoHeight > 0) {
                view.dispatchDimensions(videoWidth, videoHeight)
            }
        }

        @Synchronized
        fun removeView(view: CustomCameraStreamView) {
            videoTrack?.let { track ->
                view.getRenderer()?.let { renderer ->
                    try {
                        track.removeSink(renderer)
                    } catch (_: Exception) {}
                }
            }
            attachedViews.remove(view)
            // Immediately disable tracks when views are removed or empty to avoid decoding frames to invalid surfaces
            updateTrackState()

            if (attachedViews.isEmpty()) {
                // Grace period timer: keep stream alive for 5s for orientation/fullscreen switches
                val runnable = Runnable {
                    synchronized(this@StreamSession) {
                        if (attachedViews.isEmpty()) {
                            Log.d(TAG, "Grace period expired for $url, releasing WebRTC session")
                            CameraStreamManager.closeSession(url)
                        }
                    }
                }
                cleanupRunnable = runnable
                mainHandler.postDelayed(runnable, GRACE_PERIOD_MS)
            }
        }

        fun updateViewPauseState(view: CustomCameraStreamView) {
            videoTrack?.let { track ->
                view.getRenderer()?.let { renderer ->
                    try {
                        if (view.isPaused) {
                            track.removeSink(renderer)
                        } else {
                            track.addSink(renderer)
                        }
                    } catch (_: Exception) {}
                }
            }
            updateTrackState()
        }

        fun updateTrackMute() {
            updateTrackState()
        }

        private fun updateTrackState() {
            val isAnyViewActive = attachedViews.any { !it.isPaused }
            videoTrack?.setEnabled(isAnyViewActive)

            val isAnyViewAudible = attachedViews.any { !it.isPaused && !it.isMuted }
            audioTrack?.setEnabled(isAnyViewAudible)
        }

        fun notifyConnected() {
            isConnected = true
            isConnecting = false
            mainHandler.post {
                for (v in attachedViews) {
                    v.dispatchConnected()
                }
            }
        }

        fun notifyDisconnected() {
            isConnected = false
            mainHandler.post {
                for (v in attachedViews) {
                    v.dispatchDisconnected()
                }
            }
        }

        fun notifyError(message: String) {
            lastError = message
            isConnecting = false
            mainHandler.post {
                for (v in attachedViews) {
                    v.dispatchError(message)
                }
            }
        }

        fun notifyDimensions(w: Int, h: Int) {
            videoWidth = w
            videoHeight = h
            mainHandler.post {
                for (v in attachedViews) {
                    v.dispatchDimensions(w, h)
                }
            }
        }

        @Synchronized
        fun release() {
            cleanupRunnable?.let { mainHandler.removeCallbacks(it) }
            cleanupRunnable = null

            activeCall?.cancel()
            activeCall = null

            for (view in attachedViews) {
                view.getRenderer()?.let { renderer ->
                    try { videoTrack?.removeSink(renderer) } catch (_: Exception) {}
                }
            }
            attachedViews.clear()

            // Disable tracks without disposing them directly (remote tracks are owned and freed by PeerConnection)
            try { videoTrack?.setEnabled(false) } catch (_: Exception) {}
            videoTrack = null

            try { audioTrack?.setEnabled(false) } catch (_: Exception) {}
            audioTrack = null

            peerConnection?.let { pc ->
                try {
                    pc.close()
                    pc.dispose()
                } catch (e: Exception) {
                    Log.e(TAG, "Error disposing PeerConnection: ${e.message}")
                }
            }
            peerConnection = null

            peerConnectionFactory?.let { pcf ->
                try {
                    pcf.dispose()
                } catch (e: Exception) {
                    Log.e(TAG, "Error disposing PeerConnectionFactory: ${e.message}")
                }
            }
            peerConnectionFactory = null

            audioDeviceModule?.let { adm ->
                try {
                    adm.release()
                } catch (_: Exception) {}
            }
            audioDeviceModule = null
        }
    }

    private val sessions = ConcurrentHashMap<String, StreamSession>()

    fun acquireSession(context: Context, url: String, view: CustomCameraStreamView): StreamSession {
        initializeWebRTC(context)
        val cleanUrl = url.trim()
        var isNewSession = false
        val session = sessions.computeIfAbsent(cleanUrl) {
            isNewSession = true
            StreamSession(cleanUrl, context.applicationContext)
        }

        session.addView(view)

        if (isNewSession) {
            startWebRtcStream(session)
        }
        return session
    }

    fun releaseView(view: CustomCameraStreamView, url: String) {
        val cleanUrl = url.trim()
        sessions[cleanUrl]?.removeView(view)
    }

    fun closeSession(url: String) {
        val cleanUrl = url.trim()
        val session = sessions.remove(cleanUrl) ?: return
        // Asynchronously release WebRTC native threads on background executor to prevent UI thread deadlock (ANR)
        backgroundExecutor.execute {
            session.release()
        }
    }

    private fun startWebRtcStream(session: StreamSession) {
        session.isConnecting = true
        backgroundExecutor.execute {
            try {
                val eglBase = getOrCreateEglBase()
                val eglContext = eglBase.eglBaseContext

                // DefaultVideoDecoderFactory supports hardware MediaCodec with software fallback
                val videoDecoderFactory = DefaultVideoDecoderFactory(eglContext)
                val videoEncoderFactory = DefaultVideoEncoderFactory(eglContext, true, true)

                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()

                val adm = JavaAudioDeviceModule.builder(session.context)
                    .setAudioAttributes(audioAttributes)
                    .setUseHardwareAcousticEchoCanceler(false)
                    .setUseHardwareNoiseSuppressor(false)
                    .createAudioDeviceModule()
                session.audioDeviceModule = adm

                val options = PeerConnectionFactory.Options()
                val pcf = PeerConnectionFactory.builder()
                    .setOptions(options)
                    .setAudioDeviceModule(adm)
                    .setVideoDecoderFactory(videoDecoderFactory)
                    .setVideoEncoderFactory(videoEncoderFactory)
                    .createPeerConnectionFactory()
                session.peerConnectionFactory = pcf

                // ponytail: No STUN for LAN streaming
                val rtcConfig = PeerConnection.RTCConfiguration(emptyList()).apply {
                    sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                    continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_ONCE
                }

                val observer = object : PeerConnection.Observer {
                    override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
                    override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {}
                    override fun onIceConnectionReceivingChange(receiving: Boolean) {}
                    override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
                    override fun onIceCandidate(candidate: IceCandidate?) {}
                    override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
                    override fun onAddStream(stream: MediaStream?) {}
                    override fun onRemoveStream(stream: MediaStream?) {}
                    override fun onDataChannel(dataChannel: DataChannel?) {}
                    override fun onRenegotiationNeeded() {}

                    override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                        when (newState) {
                            PeerConnection.PeerConnectionState.CONNECTED -> session.notifyConnected()
                            PeerConnection.PeerConnectionState.FAILED,
                            PeerConnection.PeerConnectionState.DISCONNECTED -> session.notifyDisconnected()
                            else -> {}
                        }
                    }

                    override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                        handleTrack(receiver?.track(), session)
                    }

                    override fun onTrack(transceiver: RtpTransceiver?) {
                        handleTrack(transceiver?.receiver?.track(), session)
                    }
                }

                val pc = pcf.createPeerConnection(rtcConfig, observer)
                if (pc == null) {
                    session.notifyError("Failed to create native PeerConnection")
                    return@execute
                }
                session.peerConnection = pc

                // Add receive-only transceivers
                pc.addTransceiver(
                    MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,
                    RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY)
                )
                pc.addTransceiver(
                    MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO,
                    RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY)
                )

                // Create SDP Offer
                val mediaConstraints = MediaConstraints()
                pc.createOffer(object : SdpObserver {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        if (desc == null) {
                            session.notifyError("Created null SessionDescription")
                            return
                        }
                        pc.setLocalDescription(object : SdpObserver {
                            override fun onCreateSuccess(p0: SessionDescription?) {}
                            override fun onSetSuccess() {
                                sendWhepOffer(session, desc.description)
                            }
                            override fun onCreateFailure(p0: String?) {}
                            override fun onSetFailure(error: String?) {
                                session.notifyError("setLocalDescription failed: $error")
                            }
                        }, desc)
                    }

                    override fun onSetSuccess() {}
                    override fun onCreateFailure(error: String?) {
                        session.notifyError("createOffer failed: $error")
                    }
                    override fun onSetFailure(p0: String?) {}
                }, mediaConstraints)

            } catch (e: Exception) {
                Log.e(TAG, "Exception starting WebRTC stream: ${e.message}", e)
                session.notifyError(e.message ?: "Failed to start WebRTC stream")
            }
        }
    }

    private fun handleTrack(track: MediaStreamTrack?, session: StreamSession) {
        if (track is VideoTrack) {
            session.videoTrack = track
            track.setEnabled(session.attachedViews.any { !it.isPaused })
            mainHandler.post {
                for (view in session.attachedViews) {
                    if (!view.isPaused) {
                        view.getRenderer()?.let { renderer ->
                            try {
                                track.addSink(renderer)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error adding sink in handleTrack: ${e.message}")
                            }
                        }
                    }
                }
            }
        } else if (track is AudioTrack) {
            session.audioTrack = track
            track.setEnabled(session.attachedViews.any { !it.isPaused && !it.isMuted })
        }
    }

    private fun sendWhepOffer(session: StreamSession, sdpOffer: String) {
        val cleanUrl = session.url.trim()
        val parts = cleanUrl.split("?")
        val baseUrl = parts[0]
        val query = if (parts.size > 1) "?${parts[1]}" else ""
        val signalingUrl = if (baseUrl.endsWith("/whep")) "$baseUrl$query" else "$baseUrl/whep$query"

        val body = sdpOffer.toRequestBody("application/sdp".toMediaType())
        val request = Request.Builder()
            .url(signalingUrl)
            .post(body)
            .build()

        session.activeCall?.cancel()
        val call = httpClient.newCall(request)
        session.activeCall = call

        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (call.isCanceled()) return
                session.notifyError("Signaling network error: ${e.message}")
            }

            override fun onResponse(call: Call, response: Response) {
                if (call.isCanceled()) return
                if (!response.isSuccessful) {
                    session.notifyError("Signaling failed with HTTP ${response.code}: ${response.message}")
                    return
                }

                val answerSdp = response.body?.string()
                if (answerSdp.isNullOrBlank()) {
                    session.notifyError("Received empty SDP answer from WHEP server")
                    return
                }

                val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
                session.peerConnection?.setRemoteDescription(object : SdpObserver {
                    override fun onCreateSuccess(p0: SessionDescription?) {}
                    override fun onSetSuccess() {
                        Log.d(TAG, "Successfully set remote SDP answer for ${session.url}")
                    }
                    override fun onCreateFailure(p0: String?) {}
                    override fun onSetFailure(error: String?) {
                        session.notifyError("setRemoteDescription failed: $error")
                    }
                }, remoteDesc)
            }
        })
    }
}

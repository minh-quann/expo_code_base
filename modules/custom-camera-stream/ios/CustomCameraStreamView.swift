import ExpoModulesCore
import UIKit
import WebRTC
import AVFoundation

// MARK: - CameraStreamManager (Singleton WebRTC Session Pool)

/**
 * Singleton manager that maintains WebRTC stream sessions and PeerConnections independently of UI View lifecycle on iOS.
 * Keeps connections alive across screen rotation, layout changes, and Fullscreen transitions with a grace period timer.
 */
public final class CameraStreamManager {
    public static let shared = CameraStreamManager()
    private static let gracePeriodSeconds: TimeInterval = 5.0

    private var isInitialized = false

    private init() {
        initializeWebRTC()
    }

    public func initializeWebRTC() {
        if !isInitialized {
            RTCInitializeSSL()
            isInitialized = true
        }
    }

    public final class StreamSession: NSObject, RTCPeerConnectionDelegate {
        public let url: String

        private var factory: RTCPeerConnectionFactory?
        private var peerConnection: RTCPeerConnection?
        public private(set) var videoTrack: RTCVideoTrack?
        public private(set) var audioTrack: RTCAudioTrack?
        private var activeDataTask: URLSessionDataTask?

        public private(set) var isConnected: Bool = false
        public private(set) var isConnecting: Bool = false
        public private(set) var lastError: String? = nil
        public private(set) var videoWidth: CGFloat = 0
        public private(set) var videoHeight: CGFloat = 0

        private var attachedViews = NSHashTable<CustomCameraStreamView>.weakObjects()
        private var cleanupWorkItem: DispatchWorkItem?

        public init(url: String) {
            self.url = url
            super.init()
        }

        public func addView(_ view: CustomCameraStreamView) {
            cleanupWorkItem?.cancel()
            cleanupWorkItem = nil

            attachedViews.add(view)

            // Attach view's metalView to videoTrack if track is already live and view is not paused
            if let videoTrack = videoTrack, !view.isPaused, let metalView = view.metalView {
                videoTrack.add(metalView)
            }

            updateTrackState()

            // Notify view immediately if stream is already connected or dimensions are known
            if isConnected {
                view.dispatchConnected()
            }
            if videoWidth > 0 && videoHeight > 0 {
                view.dispatchDimensions(width: videoWidth, height: videoHeight)
            }
        }

        public func removeView(_ view: CustomCameraStreamView) {
            if let videoTrack = videoTrack, let metalView = view.metalView {
                videoTrack.remove(metalView)
            }
            attachedViews.remove(view)

            if attachedViews.allObjects.isEmpty {
                // Grace period: keep connection alive for 5 seconds for rotation / fullscreen transitions
                let workItem = DispatchWorkItem { [weak self] in
                    guard let self = self else { return }
                    if self.attachedViews.allObjects.isEmpty {
                        CameraStreamManager.shared.closeSession(url: self.url)
                    }
                }
                cleanupWorkItem = workItem
                DispatchQueue.main.asyncAfter(deadline: .now() + CameraStreamManager.gracePeriodSeconds, execute: workItem)
            } else {
                updateTrackState()
            }
        }

        public func updateViewPauseState(_ view: CustomCameraStreamView) {
            guard let videoTrack = videoTrack, let metalView = view.metalView else { return }
            if view.isPaused {
                videoTrack.remove(metalView)
            } else {
                videoTrack.add(metalView)
            }
            updateTrackState()
        }

        public func updateTrackMute() {
            updateTrackState()
        }

        private func updateTrackState() {
            let views = attachedViews.allObjects
            let isAnyViewActive = views.contains { !$0.isPaused }
            videoTrack?.isEnabled = isAnyViewActive

            let isAnyViewAudible = views.contains { !$0.isPaused && !$0.isMuted }
            audioTrack?.isEnabled = isAnyViewAudible
        }

        public func notifyDimensions(width: CGFloat, height: CGFloat) {
            videoWidth = width
            videoHeight = height
            DispatchQueue.main.async { [weak self] in
                guard let self = self else { return }
                for view in self.attachedViews.allObjects {
                    view.dispatchDimensions(width: width, height: height)
                }
            }
        }

        private func notifyConnected() {
            isConnected = true
            isConnecting = false
            DispatchQueue.main.async { [weak self] in
                guard let self = self else { return }
                for view in self.attachedViews.allObjects {
                    view.dispatchConnected()
                }
            }
        }

        private func notifyDisconnected() {
            isConnected = false
            DispatchQueue.main.async { [weak self] in
                guard let self = self else { return }
                for view in self.attachedViews.allObjects {
                    view.dispatchDisconnected()
                }
            }
        }

        private func notifyError(_ message: String) {
            lastError = message
            isConnecting = false
            DispatchQueue.main.async { [weak self] in
                guard let self = self else { return }
                for view in self.attachedViews.allObjects {
                    view.dispatchError(message)
                }
            }
        }

        public func startStream() {
            isConnecting = true

            let videoDecoderFactory = RTCDefaultVideoDecoderFactory()
            let videoEncoderFactory = RTCDefaultVideoEncoderFactory()
            factory = RTCPeerConnectionFactory(encoderFactory: videoEncoderFactory, decoderFactory: videoDecoderFactory)

            let config = RTCConfiguration()
            config.sdpSemantics = .unifiedPlan
            // No STUN for LAN streaming
            config.iceServers = []
            config.continualGatheringPolicy = .gatherOnce

            let constraints = RTCMediaConstraints(mandatoryConstraints: nil, optionalConstraints: nil)
            peerConnection = factory?.peerConnection(with: config, constraints: constraints, delegate: self)

            guard let peerConnection = peerConnection else {
                notifyError("Failed to initialize RTCPeerConnection")
                return
            }

            // Add Transceivers for receive-only video and audio
            let videoTransceiverInit = RTCRtpTransceiverInit()
            videoTransceiverInit.direction = .recvOnly
            peerConnection.addTransceiver(of: .video, init: videoTransceiverInit)

            let audioTransceiverInit = RTCRtpTransceiverInit()
            audioTransceiverInit.direction = .recvOnly
            peerConnection.addTransceiver(of: .audio, init: audioTransceiverInit)

            // Create SDP Offer
            let offerConstraints = RTCMediaConstraints(
                mandatoryConstraints: [
                    kRTCMediaConstraintsOfferToReceiveAudio: kRTCMediaConstraintsValueTrue,
                    kRTCMediaConstraintsOfferToReceiveVideo: kRTCMediaConstraintsValueTrue
                ],
                optionalConstraints: nil
            )

            peerConnection.offer(for: offerConstraints) { [weak self] (sdp, error) in
                guard let self = self else { return }
                if let error = error {
                    self.notifyError("createOffer failed: \(error.localizedDescription)")
                    return
                }

                guard let sdp = sdp else {
                    self.notifyError("Received null SDP offer")
                    return
                }

                self.peerConnection?.setLocalDescription(sdp) { [weak self] error in
                    guard let self = self else { return }
                    if let error = error {
                        self.notifyError("setLocalDescription failed: \(error.localizedDescription)")
                        return
                    }
                    self.sendWhepOffer(sdpOffer: sdp.sdp)
                }
            }
        }

        private func sendWhepOffer(sdpOffer: String) {
            let cleanUrl = url.trimmingCharacters(in: .whitespacesAndNewlines)
            let parts = cleanUrl.components(separatedBy: "?")
            let baseUrl = parts[0]
            let query = parts.count > 1 ? "?\(parts[1])" : ""
            let signalingUrlString = baseUrl.hasSuffix("/whep") ? "\(baseUrl)\(query)" : "\(baseUrl)/whep\(query)"

            guard let signalingUrl = URL(string: signalingUrlString) else {
                notifyError("Invalid signaling URL: \(signalingUrlString)")
                return
            }

            var request = URLRequest(url: signalingUrl)
            request.httpMethod = "POST"
            request.setValue("application/sdp", forHTTPHeaderField: "Content-Type")
            request.httpBody = sdpOffer.data(using: .utf8)
            request.timeoutInterval = 8.0

            activeDataTask?.cancel()
            let task = URLSession.shared.dataTask(with: request) { [weak self] (data, response, error) in
                guard let self = self else { return }
                if let error = error as NSError?, error.code == NSURLErrorCancelled {
                    return
                }

                if let error = error {
                    self.notifyError("Signaling network error: \(error.localizedDescription)")
                    return
                }

                guard let httpResponse = response as? HTTPURLResponse else {
                    self.notifyError("Invalid HTTP response from WHEP server")
                    return
                }

                guard (200...299).contains(httpResponse.statusCode) else {
                    self.notifyError("Signaling failed with HTTP \(httpResponse.statusCode)")
                    return
                }

                guard let data = data, let answerSdp = String(data: data, encoding: .utf8), !answerSdp.isEmpty else {
                    self.notifyError("Received empty SDP answer from WHEP server")
                    return
                }

                let remoteDesc = RTCSessionDescription(type: .answer, sdp: answerSdp)
                self.peerConnection?.setRemoteDescription(remoteDesc) { [weak self] error in
                    guard let self = self else { return }
                    if let error = error {
                        self.notifyError("setRemoteDescription failed: \(error.localizedDescription)")
                    }
                }
            }

            activeDataTask = task
            task.resume()
        }

        public func release() {
            cleanupWorkItem?.cancel()
            cleanupWorkItem = nil

            activeDataTask?.cancel()
            activeDataTask = nil

            if let videoTrack = videoTrack {
                for view in attachedViews.allObjects {
                    if let metalView = view.metalView {
                        videoTrack.remove(metalView)
                    }
                }
            }
            attachedViews.removeAllObjects()

            videoTrack = nil
            audioTrack = nil

            peerConnection?.close()
            peerConnection = nil
            factory = nil
        }

        // MARK: - RTCPeerConnectionDelegate

        public func peerConnection(_ peerConnection: RTCPeerConnection, didChange stateChanged: RTCSignalingState) {}
        public func peerConnection(_ peerConnection: RTCPeerConnection, didAdd stream: RTCMediaStream) {}
        public func peerConnection(_ peerConnection: RTCPeerConnection, didRemove stream: RTCMediaStream) {}
        public func peerConnectionShouldNegotiate(_ peerConnection: RTCPeerConnection) {}
        public func peerConnection(_ peerConnection: RTCPeerConnection, didChange newState: RTCIceConnectionState) {}
        public func peerConnection(_ peerConnection: RTCPeerConnection, didChange newState: RTCIceGatheringState) {}
        public func peerConnection(_ peerConnection: RTCPeerConnection, didGenerate candidate: RTCIceCandidate) {}
        public func peerConnection(_ peerConnection: RTCPeerConnection, didRemove candidates: [RTCIceCandidate]) {}
        public func peerConnection(_ peerConnection: RTCPeerConnection, didOpen dataChannel: RTCDataChannel) {}

        public func peerConnection(_ peerConnection: RTCPeerConnection, didChange newState: RTCPeerConnectionState) {
            DispatchQueue.main.async { [weak self] in
                guard let self = self else { return }
                switch newState {
                case .connected:
                    self.notifyConnected()
                case .disconnected, .failed:
                    self.notifyDisconnected()
                default:
                    break
                }
            }
        }

        public func peerConnection(_ peerConnection: RTCPeerConnection, didStartReceivingOn transceiver: RTCRtpTransceiver) {
            DispatchQueue.main.async { [weak self] in
                guard let self = self else { return }
                if let video = transceiver.receiver.track as? RTCVideoTrack {
                    self.videoTrack = video
                    for view in self.attachedViews.allObjects {
                        if !view.isPaused, let metalView = view.metalView {
                            video.add(metalView)
                        }
                    }
                    self.updateTrackState()
                } else if let audio = transceiver.receiver.track as? RTCAudioTrack {
                    self.audioTrack = audio
                    self.updateTrackState()
                }
            }
        }
    }

    private var sessions = [String: StreamSession]()
    private let lock = NSLock()

    public func acquireSession(url: String, view: CustomCameraStreamView) -> StreamSession {
        initializeWebRTC()
        let cleanUrl = url.trimmingCharacters(in: .whitespacesAndNewlines)

        lock.lock()
        var session = sessions[cleanUrl]
        var isNewSession = false
        if session == nil {
            session = StreamSession(url: cleanUrl)
            sessions[cleanUrl] = session
            isNewSession = true
        }
        lock.unlock()

        guard let validSession = session else {
            fatalError("Could not acquire StreamSession")
        }

        validSession.addView(view)

        if isNewSession {
            validSession.startStream()
        }

        return validSession
    }

    public func releaseView(_ view: CustomCameraStreamView, url: String) {
        let cleanUrl = url.trimmingCharacters(in: .whitespacesAndNewlines)
        lock.lock()
        let session = sessions[cleanUrl]
        lock.unlock()

        session?.removeView(view)
    }

    public func closeSession(url: String) {
        let cleanUrl = url.trimmingCharacters(in: .whitespacesAndNewlines)
        lock.lock()
        let session = sessions.removeValue(forKey: cleanUrl)
        lock.unlock()

        session?.release()
    }
}

// MARK: - CustomCameraStreamView (ExpoView)

public class CustomCameraStreamView: ExpoView, RTCVideoViewDelegate {
    let onConnected = EventDispatcher()
    let onDisconnected = EventDispatcher()
    let onError = EventDispatcher()
    let onFirstFrameRendered = EventDispatcher()
    let onVideoDimensionsChanged = EventDispatcher()

    var metalView: RTCMTLVideoView?
    private var currentSession: CameraStreamManager.StreamSession?

    private(set) var currentUrl: String = ""
    private(set) var isMuted: Bool = true
    private(set) var resizeMode: String = "cover"
    private(set) var isPaused: Bool = false
    private var hasRenderedFirstFrame: Bool = false

    required init(appContext: AppContext? = nil) {
        super.init(appContext: appContext)
        setupAudioSession()
        setupMetalView()
    }

    private func setupAudioSession() {
        do {
            try AVAudioSession.sharedInstance().setCategory(.playback, mode: .moviePlayback, options: [.mixWithOthers])
            try AVAudioSession.sharedInstance().setActive(true)
        } catch {
            print("[CustomCameraStream] Failed to configure AVAudioSession: \(error)")
        }
    }

    private func setupMetalView() {
        if let existing = metalView {
            existing.removeFromSuperview()
            metalView = nil
        }

        backgroundColor = .black

        let view = RTCMTLVideoView(frame: bounds)
        view.translatesAutoresizingMaskIntoConstraints = false
        view.delegate = self
        view.videoContentMode = resizeMode == "contain" ? .scaleAspectFit : .scaleAspectFill
        addSubview(view)

        NSLayoutConstraint.activate([
            view.topAnchor.constraint(equalTo: topAnchor),
            view.bottomAnchor.constraint(equalTo: bottomAnchor),
            view.leadingAnchor.constraint(equalTo: leadingAnchor),
            view.trailingAnchor.constraint(equalTo: trailingAnchor)
        ])
        self.metalView = view
    }

    func setUrl(_ url: String) {
        if currentUrl == url { return }
        if !currentUrl.isEmpty {
            CameraStreamManager.shared.releaseView(self, url: currentUrl)
            currentSession = nil
        }
        currentUrl = url
        if !currentUrl.isEmpty && window != nil {
            currentSession = CameraStreamManager.shared.acquireSession(url: currentUrl, view: self)
        }
    }

    func setMuted(_ muted: Bool) {
        isMuted = muted
        currentSession?.updateTrackMute()
    }

    func setResizeMode(_ mode: String) {
        if resizeMode == mode { return }
        resizeMode = mode
        DispatchQueue.main.async { [weak self] in
            self?.metalView?.videoContentMode = mode == "cover" ? .scaleAspectFill : .scaleAspectFit
        }
    }

    func setPaused(_ paused: Bool) {
        if isPaused == paused { return }
        isPaused = paused
        currentSession?.updateViewPauseState(self)
    }

    public override func didMoveToWindow() {
        super.didMoveToWindow()
        if window != nil {
            if metalView == nil {
                setupMetalView()
            }
            if !currentUrl.isEmpty {
                currentSession = CameraStreamManager.shared.acquireSession(url: currentUrl, view: self)
            }
        } else {
            if !currentUrl.isEmpty {
                CameraStreamManager.shared.releaseView(self, url: currentUrl)
                currentSession = nil
            }
            metalView?.removeFromSuperview()
            metalView = nil
        }
    }

    // MARK: - Event Dispatchers

    func dispatchConnected() {
        DispatchQueue.main.async { [weak self] in
            self?.onConnected([:])
        }
    }

    func dispatchDisconnected() {
        DispatchQueue.main.async { [weak self] in
            self?.onDisconnected([:])
        }
    }

    func dispatchError(_ message: String) {
        DispatchQueue.main.async { [weak self] in
            self?.onError(["message": message])
        }
    }

    func dispatchDimensions(width: CGFloat, height: CGFloat) {
        DispatchQueue.main.async { [weak self] in
            guard let self = self else { return }
            self.onVideoDimensionsChanged([
                "width": width,
                "height": height
            ])
        }
    }

    // MARK: - RTCVideoViewDelegate

    public func videoView(_ videoView: RTCVideoRenderer, didChangeVideoSize size: CGSize) {
        DispatchQueue.main.async { [weak self] in
            guard let self = self else { return }
            if !self.hasRenderedFirstFrame {
                self.hasRenderedFirstFrame = true
                self.onFirstFrameRendered([:])
            }
            self.currentSession?.notifyDimensions(width: size.width, height: size.height)
        }
    }
}

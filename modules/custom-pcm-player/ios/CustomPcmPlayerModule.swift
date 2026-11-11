import ExpoModulesCore
import AVFoundation

public class CustomPcmPlayerModule: Module {
  private var audioEngine: AVAudioEngine?
  private var playerNode: AVAudioPlayerNode?
  private var audioFormat: AVAudioFormat?
  private var lastSampleRate: Double = 24000.0

  // Recording variables
  private var isRecording = false
  private var recordSampleRate: Double = 24000.0
  private var recordChannels: AVAudioChannelCount = 1

  public func definition() -> ModuleDefinition {
    Name("CustomPcmPlayer")

    Events("onAudioData")

    Function("startPlayer") { (sampleRate: Double, sessionId: Int?) in
      self.lastSampleRate = sampleRate
      self.initAudioEngine(sampleRate)
    }

    Function("writeChunk") { (base64Data: String) in
      if self.audioEngine == nil || self.playerNode == nil || self.audioFormat == nil {
        print("writeChunk() called but player is nil. Auto-initializing with sampleRate: \(self.lastSampleRate)")
        self.initAudioEngine(self.lastSampleRate)
      }

      guard let player = self.playerNode, let format = self.audioFormat,
            let data = Data(base64Encoded: base64Data) else { return }

      let frameCount = UInt32(data.count) / format.streamDescription.pointee.mBytesPerFrame
      guard let buffer = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: frameCount) else { return }
      buffer.frameLength = frameCount

      data.withUnsafeBytes { (rawBufferPointer: UnsafeRawBufferPointer) in
        if let baseAddress = rawBufferPointer.baseAddress {
          memcpy(buffer.audioBufferList.pointee.mBuffers.mData, baseAddress, data.count)
        }
      }

      player.scheduleBuffer(buffer, completionHandler: nil)
    }

    Function("stopPlayer") {
      self.stopPlayback()
    }

    Function("clearPlayer") {
      self.playerNode?.stop()
      self.playerNode?.play()
    }

    Function("startRecording") { (sampleRate: Double, channels: Double, bitsPerChannel: Double) in
      self.recordSampleRate = sampleRate
      self.recordChannels = AVAudioChannelCount(channels)
      self.startRecording()
    }

    Function("stopRecording") {
      self.stopRecording()
    }

    AsyncFunction("requestPermission") { (promise: Promise) in
      AVAudioSession.sharedInstance().requestRecordPermission { granted in
        promise.resolve(granted)
      }
    }

    Function("checkPermission") { () -> Bool in
      return AVAudioSession.sharedInstance().recordPermission == .granted
    }
  }

  private func configureAudioSession() {
    let session = AVAudioSession.sharedInstance()
    do {
      // Use VoiceChat mode for Hardware Echo Cancellation on iOS
      try session.setCategory(.playAndRecord, mode: .voiceChat, options: [.defaultToSpeaker, .allowBluetoothHFP, .allowBluetoothA2DP])
      try session.setActive(true)
    } catch {
      print("Failed to set audio session category: \(error.localizedDescription)")
    }
  }

  private func initAudioEngine(_ sampleRate: Double) {
    self.configureAudioSession()

    if self.audioEngine == nil {
      self.audioEngine = AVAudioEngine()
    }
    guard let engine = self.audioEngine else { return }

    if self.playerNode == nil {
      let player = AVAudioPlayerNode()
      self.playerNode = player
      engine.attach(player)
    }

    if #available(iOS 13.0, *) {
      do {
        try engine.inputNode.setVoiceProcessingEnabled(true)
      } catch {
        print("Failed to enable voice processing: \(error.localizedDescription)")
      }
    }
    
    self.audioFormat = AVAudioFormat(commonFormat: .pcmFormatInt16, sampleRate: sampleRate, channels: 1, interleaved: false)
    guard let player = self.playerNode, let format = self.audioFormat else { return }

    engine.connect(player, to: engine.mainMixerNode, format: format)

    do {
      if !engine.isRunning {
        try engine.start()
      }
      player.play()
    } catch {
      print("Error starting audio engine: \(error.localizedDescription)")
    }
  }

  private func stopPlayback() {
    playerNode?.stop()
    if !isRecording {
      audioEngine?.stop()
      audioEngine = nil
    }
    playerNode = nil
    audioFormat = nil
  }

  private func startRecording() {
    if isRecording { return }
    
    self.configureAudioSession()
    
    if self.audioEngine == nil {
      self.audioEngine = AVAudioEngine()
    }
    guard let engine = self.audioEngine else { return }

    let inputNode = engine.inputNode
    let hardwareFormat = inputNode.inputFormat(forBus: 0)
    let desiredFormat = AVAudioFormat(commonFormat: .pcmFormatInt16, sampleRate: self.recordSampleRate, channels: self.recordChannels, interleaved: false)!

    let converter = AVAudioConverter(from: hardwareFormat, to: desiredFormat)

    inputNode.installTap(onBus: 0, bufferSize: 8192, format: hardwareFormat) { [weak self] (buffer, time) in
      guard let self = self else { return }
      if !self.isRecording { return }

      // Convert buffer
      let capacity = AVAudioFrameCount(desiredFormat.sampleRate / hardwareFormat.sampleRate * Double(buffer.frameCapacity))
      guard let convertedBuffer = AVAudioPCMBuffer(pcmFormat: desiredFormat, frameCapacity: capacity) else { return }

      var error: NSError? = nil
      var hasConsumedBuffer = false
      let inputBlock: AVAudioConverterInputBlock = { inNumPackets, outStatus in
        if hasConsumedBuffer {
          outStatus.pointee = .noDataNow
          return nil
        }
        hasConsumedBuffer = true
        outStatus.pointee = .haveData
        return buffer
      }

      converter?.convert(to: convertedBuffer, error: &error, withInputFrom: inputBlock)

      if let channelData = convertedBuffer.int16ChannelData?[0] {
        let length = Int(convertedBuffer.frameLength) * 2 // 16-bit = 2 bytes
        let data = Data(bytes: channelData, count: length)
        let base64String = data.base64EncodedString()
        self.sendEvent("onAudioData", ["data": base64String])
      }
    }

    do {
      if !engine.isRunning {
        try engine.start()
      }
      isRecording = true
    } catch {
      print("Failed to start engine for recording: \(error.localizedDescription)")
    }
  }

  private func stopRecording() {
    isRecording = false
    audioEngine?.inputNode.removeTap(onBus: 0)
    
    if playerNode == nil {
      audioEngine?.stop()
      audioEngine = nil
    }
  }
}

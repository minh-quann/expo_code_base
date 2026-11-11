import ExpoModulesCore
import AVFoundation

public class CustomSoundPlayerModule: Module {
  private var audioPlayers: [String: AVAudioPlayer] = [:]

  public func definition() -> ModuleDefinition {
    Name("CustomSoundPlayer")

    OnCreate {
      self.configureAudioSession()
    }

    Function("playSound") { (name: String, volume: Double?) in
      self.playSoundInternal(name: name, volume: volume ?? 0.8)
    }

    Function("stopSound") { (name: String?) in
      self.stopSoundInternal(name: name)
    }

    Function("preloadSound") { (name: String) in
      _ = self.getOrCreatePlayer(name: name)
    }
  }

  // MARK: - Audio Session Configuration

  private func configureAudioSession() {
    do {
      // Use .ambient category with .mixWithOthers so sound effects do not interrupt background audio/calls
      try AVAudioSession.sharedInstance().setCategory(.ambient, mode: .default, options: [.mixWithOthers])
      try AVAudioSession.sharedInstance().setActive(true)
    } catch {
      print("[CustomSoundPlayer] Failed to configure AVAudioSession: \(error)")
    }
  }

  // MARK: - Playback Logic

  private func playSoundInternal(name: String, volume: Double) {
    guard let player = getOrCreatePlayer(name: name) else {
      print("[CustomSoundPlayer] Cannot play sound: \(name)")
      return
    }

    player.volume = Float(max(0.0, min(1.0, volume)))
    if player.isPlaying {
      player.currentTime = 0
    }
    player.play()
  }

  private func stopSoundInternal(name: String?) {
    if let name = name, let player = audioPlayers[name] {
      player.stop()
      player.currentTime = 0
    } else if name == nil {
      for player in audioPlayers.values {
        player.stop()
        player.currentTime = 0
      }
    }
  }

  private func getOrCreatePlayer(name: String) -> AVAudioPlayer? {
    if let existing = audioPlayers[name] {
      return existing
    }

    let cleanName = (name as NSString).deletingPathExtension
    let ext = (name as NSString).pathExtension.isEmpty ? "mp3" : (name as NSString).pathExtension

    guard let url = Bundle.main.url(forResource: cleanName, withExtension: ext) ??
                    Bundle.main.url(forResource: name, withExtension: nil) else {
      print("[CustomSoundPlayer] Resource not found: \(name)")
      return nil
    }

    do {
      let player = try AVAudioPlayer(contentsOf: url)
      player.prepareToPlay()
      audioPlayers[name] = player
      return player
    } catch {
      print("[CustomSoundPlayer] Failed to initialize AVAudioPlayer for \(name): \(error)")
      return nil
    }
  }
}

import ExpoModulesCore
import CoreMotion
import UIKit

public class CustomShakeModule: Module {
  private let motionManager = CMMotionManager()
  private let motionQueue = OperationQueue()

  private var isListening = false
  private var listenerCount = 0

  // Shake detection parameters
  // User acceleration threshold in Gs (1.0G = 9.81 m/s^2)
  private var threshold: Double = 1.8
  private var minShakes: Int = 2
  private var shakeWindow: TimeInterval = 0.6 // Time window in seconds to count shakes
  private var debounceInterval: TimeInterval = 0.8 // Cooldown period in seconds

  private var shakeCount = 0
  private var firstShakeTime: TimeInterval = 0
  private var lastDispatchedTime: TimeInterval = 0

  // High-pass filter gravity isolation for accelerometer fallback
  private var gravityX: Double = 0
  private var gravityY: Double = 0
  private var gravityZ: Double = 0
  private let alpha: Double = 0.8

  public func definition() -> ModuleDefinition {
    Name("CustomShake")

    Events("onShake")

    OnCreate {
      self.motionQueue.name = "com.minhquan.expobase.customshake"
      self.motionQueue.maxConcurrentOperationCount = 1
      self.setupAppLifecycleObservers()
    }

    OnDestroy {
      self.stopListeningInternal()
      self.removeAppLifecycleObservers()
    }

    OnStartObserving("onShake") {
      self.listenerCount += 1
      if self.listenerCount == 1 {
        self.startListeningInternal()
      }
    }

    OnStopObserving("onShake") {
      self.listenerCount = max(0, self.listenerCount - 1)
      if self.listenerCount == 0 {
        self.stopListeningInternal()
      }
    }

    Function("startListening") {
      self.startListeningInternal()
    }

    Function("stopListening") {
      self.stopListeningInternal()
    }

    Function("setThreshold") { (newThreshold: Double) in
      self.threshold = max(0.5, newThreshold)
    }
  }

  // MARK: - Motion Updates

  private func startListeningInternal() {
    guard !isListening else { return }
    isListening = true
    resetShakeState()

    if motionManager.isDeviceMotionAvailable {
      motionManager.deviceMotionUpdateInterval = 0.02 // 50 Hz
      motionManager.startDeviceMotionUpdates(using: .xArbitraryZVertical, to: motionQueue) { [weak self] (motion, error) in
        guard let self = self, let motion = motion, error == nil else { return }

        // userAcceleration is already isolated from gravity by Apple's sensor fusion
        let userAccel = motion.userAcceleration
        let magnitude = sqrt(userAccel.x * userAccel.x + userAccel.y * userAccel.y + userAccel.z * userAccel.z)
        self.processAcceleration(magnitude: magnitude)
      }
    } else if motionManager.isAccelerometerAvailable {
      motionManager.accelerometerUpdateInterval = 0.02 // 50 Hz
      motionManager.startAccelerometerUpdates(to: motionQueue) { [weak self] (data, error) in
        guard let self = self, let data = data, error == nil else { return }

        // Isolate user acceleration using high-pass filter
        self.gravityX = self.alpha * self.gravityX + (1.0 - self.alpha) * data.acceleration.x
        self.gravityY = self.alpha * self.gravityY + (1.0 - self.alpha) * data.acceleration.y
        self.gravityZ = self.alpha * self.gravityZ + (1.0 - self.alpha) * data.acceleration.z

        let userX = data.acceleration.x - self.gravityX
        let userY = data.acceleration.y - self.gravityY
        let userZ = data.acceleration.z - self.gravityZ
        let magnitude = sqrt(userX * userX + userY * userY + userZ * userZ)

        self.processAcceleration(magnitude: magnitude)
      }
    }
  }

  private func stopListeningInternal() {
    guard isListening else { return }
    isListening = false

    if motionManager.isDeviceMotionActive {
      motionManager.stopDeviceMotionUpdates()
    }
    if motionManager.isAccelerometerActive {
      motionManager.stopAccelerometerUpdates()
    }
    resetShakeState()
  }

  private func resetShakeState() {
    shakeCount = 0
    firstShakeTime = 0
    gravityX = 0
    gravityY = 0
    gravityZ = 0
  }

  private func processAcceleration(magnitude: Double) {
    guard magnitude >= threshold else { return }

    let now = CACurrentMediaTime()

    // Skip if within cooldown debounce window
    if now - lastDispatchedTime < debounceInterval {
      return
    }

    if shakeCount == 0 || (now - firstShakeTime > shakeWindow) {
      shakeCount = 1
      firstShakeTime = now
    } else {
      shakeCount += 1
      if shakeCount >= minShakes {
        lastDispatchedTime = now
        resetShakeState()
        self.sendEvent("onShake", [:])
      }
    }
  }

  // MARK: - App Lifecycle Handling

  private func setupAppLifecycleObservers() {
    NotificationCenter.default.addObserver(
      self,
      selector: #selector(handleAppDidEnterBackground),
      name: UIApplication.didEnterBackgroundNotification,
      object: nil
    )
    NotificationCenter.default.addObserver(
      self,
      selector: #selector(handleAppWillEnterForeground),
      name: UIApplication.willEnterForegroundNotification,
      object: nil
    )
  }

  private func removeAppLifecycleObservers() {
    NotificationCenter.default.removeObserver(self)
  }

  @objc private func handleAppDidEnterBackground() {
    if isListening {
      if motionManager.isDeviceMotionActive {
        motionManager.stopDeviceMotionUpdates()
      }
      if motionManager.isAccelerometerActive {
        motionManager.stopAccelerometerUpdates()
      }
    }
  }

  @objc private func handleAppWillEnterForeground() {
    if isListening && listenerCount > 0 {
      startListeningInternal()
    }
  }
}

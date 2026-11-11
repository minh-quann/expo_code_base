import ExpoModulesCore
import UIKit

public class CustomOrientationModule: Module {
  public static var orientationMask: UIInterfaceOrientationMask = .allButUpsideDown
  private var isListening = false
  private var listenerCount = 0
  private var lastReportedOrientation: String = "UNKNOWN"

  @objc public static func getOrientation() -> UIInterfaceOrientationMask {
    return orientationMask
  }

  private var activeWindowScene: UIWindowScene? {
    if let scene = UIApplication.shared.connectedScenes
      .compactMap({ $0 as? UIWindowScene })
      .first(where: { $0.activationState == .foregroundActive }) {
      return scene
    }
    return UIApplication.shared.connectedScenes
      .compactMap({ $0 as? UIWindowScene })
      .first
  }

  private var keyWindow: UIWindow? {
    if let scene = activeWindowScene {
      return scene.windows.first(where: { $0.isKeyWindow }) ?? scene.windows.first
    }
    return UIApplication.shared.windows.first(where: { $0.isKeyWindow }) ?? UIApplication.shared.windows.first
  }

  private func updateAllViewControllers() {
    guard let rootVC = keyWindow?.rootViewController else { return }
    rootVC.setNeedsUpdateOfSupportedInterfaceOrientations()

    var currentVC: UIViewController? = rootVC
    while let presented = currentVC?.presentedViewController {
      presented.setNeedsUpdateOfSupportedInterfaceOrientations()
      currentVC = presented
    }
  }

  public func definition() -> ModuleDefinition {
    Name("CustomOrientation")

    Events("onOrientationChange")

    OnCreate {
      UIDevice.current.beginGeneratingDeviceOrientationNotifications()
      NotificationCenter.default.addObserver(
        self,
        selector: #selector(self.deviceOrientationDidChange),
        name: UIDevice.orientationDidChangeNotification,
        object: nil
      )
    }

    OnDestroy {
      NotificationCenter.default.removeObserver(self)
      UIDevice.current.endGeneratingDeviceOrientationNotifications()
    }

    OnStartObserving("onOrientationChange") {
      self.listenerCount += 1
    }

    OnStopObserving("onOrientationChange") {
      self.listenerCount = max(0, self.listenerCount - 1)
    }

    Function("lockToPortrait") {
      CustomOrientationModule.orientationMask = .portrait
      self.applyOrientation(mask: .portrait, orientation: .portrait)
    }

    Function("lockToLandscape") {
      CustomOrientationModule.orientationMask = .landscape
      self.applyOrientation(mask: .landscape, orientation: .landscapeRight)
    }

    Function("lockToLandscapeLeft") {
      CustomOrientationModule.orientationMask = .landscapeLeft
      self.applyOrientation(mask: .landscapeLeft, orientation: .landscapeLeft)
    }

    Function("lockToLandscapeRight") {
      CustomOrientationModule.orientationMask = .landscapeRight
      self.applyOrientation(mask: .landscapeRight, orientation: .landscapeRight)
    }

    Function("unlockAllOrientations") {
      CustomOrientationModule.orientationMask = .allButUpsideDown
      self.applyOrientation(mask: .allButUpsideDown, orientation: .unknown)
    }

    Function("getOrientation") { () -> String in
      return self.getCurrentOrientationString()
    }
  }

  private func applyOrientation(mask: UIInterfaceOrientationMask, orientation: UIInterfaceOrientation) {
    DispatchQueue.main.async { [weak self] in
      guard let self = self else { return }

      // 1. Force update device orientation value (crucial for React Native dimensions & listeners)
      UIDevice.current.setValue(orientation.rawValue, forKey: "orientation")

      // 2. Notify all active ViewControllers to refresh their supported orientations
      self.updateAllViewControllers()

      // 3. Request geometry update on iOS 16+
      if #available(iOS 16.0, *) {
        if let windowScene = self.activeWindowScene {
          let preferences = UIWindowScene.GeometryPreferences.iOS(interfaceOrientations: mask)
          windowScene.requestGeometryUpdate(preferences) { error in
            print("[CustomOrientation] requestGeometryUpdate error: \(error.localizedDescription)")
            UIViewController.attemptRotationToDeviceOrientation()
          }
        }
      } else {
        UIViewController.attemptRotationToDeviceOrientation()
      }

      // 4. Force UIKit to attempt rotation
      UIViewController.attemptRotationToDeviceOrientation()

      // 5. Dispatch orientation event to JS listeners if changed
      let newOrientation = self.getCurrentOrientationString()
      if self.lastReportedOrientation != newOrientation {
        self.lastReportedOrientation = newOrientation
        self.sendEvent("onOrientationChange", ["orientation": newOrientation])
      }
    }
  }

  @objc private func deviceOrientationDidChange() {
    let newOrientation = getCurrentOrientationString()
    if newOrientation != "UNKNOWN" && newOrientation != lastReportedOrientation {
      lastReportedOrientation = newOrientation
      sendEvent("onOrientationChange", ["orientation": newOrientation])
    }
  }

  private func getCurrentOrientationString() -> String {
    if #available(iOS 13.0, *),
       let scene = activeWindowScene {
      switch scene.interfaceOrientation {
      case .portrait:
        return "PORTRAIT"
      case .portraitUpsideDown:
        return "PORTRAIT-UPSIDEDOWN"
      case .landscapeLeft:
        return "LANDSCAPE-LEFT"
      case .landscapeRight:
        return "LANDSCAPE-RIGHT"
      default:
        break
      }
    }

    let orientation = UIDevice.current.orientation
    switch orientation {
    case .portrait:
      return "PORTRAIT"
    case .portraitUpsideDown:
      return "PORTRAIT-UPSIDEDOWN"
    case .landscapeLeft:
      return "LANDSCAPE-LEFT"
    case .landscapeRight:
      return "LANDSCAPE-RIGHT"
    default:
      return "PORTRAIT"
    }
  }
}

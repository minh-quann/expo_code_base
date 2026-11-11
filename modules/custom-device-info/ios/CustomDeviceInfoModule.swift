import ExpoModulesCore
import UIKit

public class CustomDeviceInfoModule: Module {
  private func getVersionInternal() -> String {
    return Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "unknown"
  }

  private func getBuildNumberInternal() -> String {
    return Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "0"
  }

  private func getBundleIdInternal() -> String {
    return Bundle.main.bundleIdentifier ?? ""
  }

  private func getBrandInternal() -> String {
    return "Apple"
  }

  private func getModelInternal() -> String {
    return UIDevice.current.model
  }

  private func getUniqueIdInternal() -> String {
    return UIDevice.current.identifierForVendor?.uuidString ?? "unknown"
  }

  private func getTotalMemoryInternal() -> Double {
    return Double(ProcessInfo.processInfo.physicalMemory)
  }

  private func getInstallerPackageNameInternal() -> String {
    guard let appStoreReceiptURL = Bundle.main.appStoreReceiptURL else {
      return "Other"
    }
    if appStoreReceiptURL.lastPathComponent == "sandboxReceipt" {
      return "TestFlight"
    }
    if FileManager.default.fileExists(atPath: appStoreReceiptURL.path) {
      return "AppStore"
    }
    #if targetEnvironment(simulator)
    return "Simulator"
    #else
    return "Other"
    #endif
  }

  private func isEmulatorInternal() -> Bool {
    #if targetEnvironment(simulator)
    return true
    #else
    return false
    #endif
  }

  public func definition() -> ModuleDefinition {
    Name("CustomDeviceInfo")

    Constants {
      [
        "version": getVersionInternal(),
        "buildNumber": getBuildNumberInternal(),
        "bundleId": getBundleIdInternal(),
        "brand": getBrandInternal(),
        "model": getModelInternal(),
        "uniqueId": getUniqueIdInternal(),
        "totalMemory": getTotalMemoryInternal(),
        "systemVersion": UIDevice.current.systemVersion,
        "systemName": UIDevice.current.systemName,
        "installerPackageName": getInstallerPackageNameInternal(),
        "isEmulator": isEmulatorInternal()
      ]
    }

    Function("getVersion") { () -> String in
      self.getVersionInternal()
    }

    Function("getBuildNumber") { () -> String in
      self.getBuildNumberInternal()
    }

    Function("getBundleId") { () -> String in
      self.getBundleIdInternal()
    }

    Function("getBrand") { () -> String in
      self.getBrandInternal()
    }

    Function("getModel") { () -> String in
      self.getModelInternal()
    }

    Function("getUniqueId") { () -> String in
      self.getUniqueIdInternal()
    }

    Function("getUniqueIdSync") { () -> String in
      self.getUniqueIdInternal()
    }

    Function("getTotalMemory") { () -> Double in
      self.getTotalMemoryInternal()
    }

    Function("getTotalMemorySync") { () -> Double in
      self.getTotalMemoryInternal()
    }

    Function("getInstallerPackageName") { () -> String in
      self.getInstallerPackageNameInternal()
    }

    Function("getSystemVersion") { () -> String in
      UIDevice.current.systemVersion
    }

    Function("getSystemName") { () -> String in
      UIDevice.current.systemName
    }

    Function("isEmulator") { () -> Bool in
      self.isEmulatorInternal()
    }
  }
}

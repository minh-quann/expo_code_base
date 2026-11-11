import ExpoModulesCore
import Network
import CoreTelephony

public class CustomNetInfoModule: Module {
  private var monitor: NWPathMonitor?
  private let monitorQueue = DispatchQueue(label: "com.minhquan.expobase.customnetinfo.monitorQueue", qos: .utility)
  private var currentPath: NWPath?
  private var isListening = false
  private var listenerCount = 0
  private var lastEmittedState: [String: Any?]?

  public func definition() -> ModuleDefinition {
    Name("CustomNetInfo")

    Events("onNetInfoChange")

    OnCreate {
      self.startMonitoringInternal()
    }

    OnDestroy {
      self.stopMonitoringInternal()
    }

    OnStartObserving("onNetInfoChange") {
      self.listenerCount += 1
      if self.listenerCount == 1 {
        self.startMonitoringInternal()
      }
    }

    OnStopObserving("onNetInfoChange") {
      self.listenerCount = max(0, self.listenerCount - 1)
      if self.listenerCount == 0 {
        // Keep monitor running or pause based on needs
      }
    }

    AsyncFunction("getCurrentState") { () -> [String: Any?] in
      return self.getNetworkStateMap()
    }

    Function("startListening") {
      self.startMonitoringInternal()
    }

    Function("stopListening") {
      self.stopMonitoringInternal()
    }
  }

  private func startMonitoringInternal() {
    guard !isListening else { return }
    let newMonitor = NWPathMonitor()
    newMonitor.pathUpdateHandler = { [weak self] path in
      guard let self = self else { return }
      self.currentPath = path
      let newState = self.getNetworkStateMap(for: path)
      if !self.isStateEqual(newState, self.lastEmittedState) {
        self.lastEmittedState = newState
        self.sendEvent("onNetInfoChange", newState)
      }
    }
    newMonitor.start(queue: monitorQueue)
    self.monitor = newMonitor
    self.isListening = true
  }

  private func stopMonitoringInternal() {
    guard isListening else { return }
    monitor?.cancel()
    monitor = nil
    isListening = false
  }

  private func isStateEqual(_ state1: [String: Any?]?, _ state2: [String: Any?]?) -> Bool {
    guard let s1 = state1, let s2 = state2 else {
      return state1 == nil && state2 == nil
    }
    guard (s1["type"] as? String) == (s2["type"] as? String),
          (s1["isConnected"] as? Bool) == (s2["isConnected"] as? Bool),
          (s1["isInternetReachable"] as? Bool) == (s2["isInternetReachable"] as? Bool),
          (s1["isWifiEnabled"] as? Bool) == (s2["isWifiEnabled"] as? Bool) else {
      return false
    }

    let d1 = s1["details"] as? [String: Any?]
    let d2 = s2["details"] as? [String: Any?]

    if d1 == nil && d2 == nil { return true }
    guard let d1 = d1, let d2 = d2 else { return false }

    return (d1["cellularGeneration"] as? String) == (d2["cellularGeneration"] as? String) &&
           (d1["carrier"] as? String) == (d2["carrier"] as? String) &&
           (d1["isConnectionExpensive"] as? Bool) == (d2["isConnectionExpensive"] as? Bool)
  }

  private func getNetworkStateMap(for path: NWPath? = nil) -> [String: Any?] {
    let activePath = path ?? currentPath ?? monitor?.currentPath

    guard let current = activePath else {
      return [
        "type": "unknown",
        "isConnected": false,
        "isInternetReachable": false,
        "isWifiEnabled": false,
        "details": nil
      ]
    }

    let isConnected = current.status == .satisfied
    let isInternetReachable = current.status == .satisfied

    var type = "none"
    var details: [String: Any?] = [
      "isConnectionExpensive": current.isExpensive
    ]

    if current.status == .satisfied {
      if current.usesInterfaceType(.wifi) {
        type = "wifi"
      } else if current.usesInterfaceType(.cellular) {
        type = "cellular"
        let (generation, carrier) = getCellularDetails()
        details["cellularGeneration"] = generation
        details["carrier"] = carrier
      } else if current.usesInterfaceType(.wiredEthernet) {
        type = "ethernet"
      } else if current.usesInterfaceType(.loopback) {
        type = "other"
      } else {
        type = "other"
      }
    } else {
      type = "none"
    }

    return [
      "type": type,
      "isConnected": isConnected,
      "isInternetReachable": isInternetReachable,
      "isWifiEnabled": current.usesInterfaceType(.wifi),
      "details": details
    ]
  }

  private func getCellularDetails() -> (String?, String?) {
    let networkInfo = CTTelephonyNetworkInfo()
    var generation: String?
    var carrierName: String?

    if let currentRadioTech = networkInfo.serviceCurrentRadioAccessTechnology?.values.first {
      switch currentRadioTech {
      case CTRadioAccessTechnologyGPRS,
           CTRadioAccessTechnologyEdge,
           CTRadioAccessTechnologyCDMA1x:
        generation = "2g"
      case CTRadioAccessTechnologyWCDMA,
           CTRadioAccessTechnologyHSDPA,
           CTRadioAccessTechnologyHSUPA,
           CTRadioAccessTechnologyCDMAEVDORev0,
           CTRadioAccessTechnologyCDMAEVDORevA,
           CTRadioAccessTechnologyCDMAEVDORevB,
           CTRadioAccessTechnologyeHRPD:
        generation = "3g"
      case CTRadioAccessTechnologyLTE:
        generation = "4g"
      default:
        if #available(iOS 14.1, *) {
          if currentRadioTech == CTRadioAccessTechnologyNR || currentRadioTech == CTRadioAccessTechnologyNRNSA {
            generation = "5g"
          }
        }
      }
    }

    if let providers = networkInfo.serviceSubscriberCellularProviders?.values.first {
      carrierName = providers.carrierName
    }

    return (generation, carrierName)
  }
}

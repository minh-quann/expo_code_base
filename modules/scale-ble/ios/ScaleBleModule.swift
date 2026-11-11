import ExpoModulesCore
import CoreBluetooth
import UIKit

/**
 * CoreBluetooth delegate handler for ScaleBleModule.
 * Subclasses NSObject to conform to CBCentralManagerDelegate & CBPeripheralDelegate.
 */
internal class ScaleBleHandler: NSObject, CBCentralManagerDelegate, CBPeripheralDelegate {
    weak var module: ScaleBleModule?
    var centralManager: CBCentralManager?
    var connectedPeripheral: CBPeripheral?
    var txCharacteristic: CBCharacteristic?
    var rxCharacteristic: CBCharacteristic?

    var discoveredPeripherals: [String: CBPeripheral] = [:]
    var isScanning = false
    var pendingStartScan = false
    var onStateChanged: ((CBManagerState) -> Void)?

    private var isSubscribedToTx = false
    private var jsonBuffer = ""

    override init() {
        super.init()
    }

    func ensureCentralManager() {
        if centralManager == nil {
            print("[ScaleBleModule] Lazily initializing CBCentralManager for iOS...")
            centralManager = CBCentralManager(delegate: self, queue: nil, options: [
                CBCentralManagerOptionShowPowerAlertKey: true
            ])
        }
    }

    // MARK: - Helper Methods
    func connectToPeripheral(_ peripheral: CBPeripheral, deviceAddress: String) {
        ensureCentralManager()
        guard let cm = centralManager else { return }

        print("[ScaleBleModule] Starting connectToPeripheral for deviceAddress: \(deviceAddress), name: \(peripheral.name ?? "nil")")

        if let current = connectedPeripheral, (current.state == .connected || current.state == .connecting) {
            print("[ScaleBleModule] Cancelling previous peripheral connection...")
            cm.cancelPeripheralConnection(current)
        }

        connectedPeripheral = peripheral
        peripheral.delegate = self
        txCharacteristic = nil
        rxCharacteristic = nil
        isSubscribedToTx = false

        module?.sendEvent("onStatusChanged", [
            "status": "connecting",
            "deviceId": deviceAddress,
            "deviceName": peripheral.name ?? "BLE_SCALE"
        ])

        print("[ScaleBleModule] Calling centralManager.connect()...")
        cm.connect(peripheral, options: nil)
    }

    func disconnectInternal(errorMsg: String? = nil) {
        let deviceId = connectedPeripheral?.identifier.uuidString ?? ""
        let deviceName = connectedPeripheral?.name ?? "BLE_SCALE"
        print("[ScaleBleModule] disconnectInternal called. errorMsg: \(errorMsg ?? "none")")

        if let peripheral = connectedPeripheral, peripheral.state != .disconnected {
            centralManager?.cancelPeripheralConnection(peripheral)
        }

        connectedPeripheral = nil
        txCharacteristic = nil
        rxCharacteristic = nil
        isSubscribedToTx = false

        var body: [String: Any] = [
            "status": "disconnected",
            "deviceId": deviceId,
            "deviceName": deviceName
        ]
        if let err = errorMsg {
            body["error"] = err
        }
        module?.sendEvent("onStatusChanged", body)
    }

    // MARK: - CBCentralManagerDelegate
    func centralManagerDidUpdateState(_ central: CBCentralManager) {
        print("[ScaleBleModule] centralManagerDidUpdateState: \(central.state.rawValue)")
        onStateChanged?(central.state)

        if central.state == .poweredOn {
            if pendingStartScan {
                pendingStartScan = false
                isScanning = true
                discoveredPeripherals.removeAll()
                centralManager?.scanForPeripherals(withServices: nil, options: [CBCentralManagerScanOptionAllowDuplicatesKey: false])
                print("[ScaleBleModule] Auto-started BLE scan immediately after user granted Bluetooth permission!")
            }
        } else if central.state != .poweredOn {
            if isScanning {
                centralManager?.stopScan()
                isScanning = false
            }
            if connectedPeripheral != nil {
                disconnectInternal(errorMsg: "Bluetooth bị TẮT hoặc chưa cấp quyền!")
            }
        }
    }

    func centralManager(_ central: CBCentralManager, didDiscover peripheral: CBPeripheral, advertisementData: [String : Any], rssi RSSI: NSNumber) {
        let identifier = peripheral.identifier.uuidString
        discoveredPeripherals[identifier] = peripheral

        let rawName = peripheral.name ?? (advertisementData[CBAdvertisementDataLocalNameKey] as? String) ?? ""
        let name = rawName.trimmingCharacters(in: .whitespacesAndNewlines)
        let upperName = name.uppercased()

        let serviceUuids = advertisementData[CBAdvertisementDataServiceUUIDsKey] as? [CBUUID]
        let hasScaleUuid = serviceUuids?.contains(where: {
            $0.uuidString.lowercased().contains("6e40")
        }) == true

        if upperName.contains("BLE_SCALE") || upperName.contains("SCALE") || upperName.contains("BLE") || hasScaleUuid {
            let displayName = !name.isEmpty && name != "null" ? name : "BLE_SCALE (\(identifier.suffix(5)))"
            print("[ScaleBleModule] Discovered scale: \(displayName) (\(identifier)) RSSI: \(RSSI)")
            module?.sendEvent("onDeviceDiscovered", [
                "id": identifier,
                "name": displayName,
                "rssi": RSSI.intValue
            ])
        }
    }

    func centralManager(_ central: CBCentralManager, didFailToConnect peripheral: CBPeripheral, error: Error?) {
        print("[ScaleBleModule] centralManager didFailToConnect: \(error?.localizedDescription ?? "Unknown error")")
        let errStr = error?.localizedDescription ?? "Không thể kết nối tới Cân BLE"
        disconnectInternal(errorMsg: errStr)
    }

    func centralManager(_ central: CBCentralManager, didConnect peripheral: CBPeripheral) {
        print("[ScaleBleModule] centralManager didConnect successfully: \(peripheral.name ?? peripheral.identifier.uuidString)")
        connectedPeripheral = peripheral
        peripheral.delegate = self
        print("[ScaleBleModule] Triggering discoverServices()...")
        peripheral.discoverServices(nil)
    }

    func centralManager(_ central: CBCentralManager, didDisconnectPeripheral peripheral: CBPeripheral, error: Error?) {
        print("[ScaleBleModule] centralManager didDisconnectPeripheral: \(error?.localizedDescription ?? "Clean disconnect")")
        let errStr = error?.localizedDescription
        disconnectInternal(errorMsg: errStr)
    }

    // MARK: - CBPeripheralDelegate
    func peripheral(_ peripheral: CBPeripheral, didDiscoverServices error: Error?) {
        if let error = error {
            print("[ScaleBleModule] didDiscoverServices error: \(error.localizedDescription)")
            return
        }
        guard let services = peripheral.services, !services.isEmpty else {
            print("[ScaleBleModule] No services found on peripheral!")
            return
        }
        print("[ScaleBleModule] Discovered \(services.count) services:")
        for service in services {
            print("[ScaleBleModule] Service UUID: \(service.uuid.uuidString)")
            peripheral.discoverCharacteristics(nil, for: service)
        }
    }

    func peripheral(_ peripheral: CBPeripheral, didDiscoverCharacteristicsFor service: CBService, error: Error?) {
        if let error = error {
            print("[ScaleBleModule] didDiscoverCharacteristicsFor error for service \(service.uuid.uuidString): \(error.localizedDescription)")
            return
        }

        guard let characteristics = service.characteristics else { return }
        print("[ScaleBleModule] Discovered \(characteristics.count) characteristics for service \(service.uuid.uuidString):")

        let serviceUuidStr = service.uuid.uuidString.lowercased()

        for characteristic in characteristics {
            let charUuidStr = characteristic.uuid.uuidString.lowercased()
            let props = characteristic.properties
            print("[ScaleBleModule] Char UUID: \(charUuidStr), props rawValue: \(props.rawValue)")

            // Match TX (Notify/Indicate characteristic in NUS or 6e400003)
            if charUuidStr.contains("6e400003") || (txCharacteristic == nil && (props.contains(.notify) || props.contains(.indicate)) && !charUuidStr.starts(with: "00002a")) {
                if serviceUuidStr.contains("6e40") || txCharacteristic == nil {
                    txCharacteristic = characteristic
                    print("[ScaleBleModule] Matched TX Characteristic: \(charUuidStr)")
                }
            }

            // Match RX (Write characteristic in NUS or 6e400002)
            if charUuidStr.contains("6e400002") || (rxCharacteristic == nil && (props.contains(.write) || props.contains(.writeWithoutResponse)) && !charUuidStr.starts(with: "00002a")) {
                if serviceUuidStr.contains("6e40") || rxCharacteristic == nil {
                    rxCharacteristic = characteristic
                    print("[ScaleBleModule] Matched RX Characteristic: \(charUuidStr)")
                }
            }
        }

        if let txChar = txCharacteristic, !isSubscribedToTx {
            isSubscribedToTx = true
            print("[ScaleBleModule] Subscribing setNotifyValue(true) to TX Characteristic: \(txChar.uuid.uuidString)")
            peripheral.setNotifyValue(true, for: txChar)

            print("[ScaleBleModule] Emitting status: connected to JS UI!")
            module?.sendEvent("onStatusChanged", [
                "status": "connected",
                "deviceId": peripheral.identifier.uuidString,
                "deviceName": peripheral.name ?? "BLE_SCALE"
            ])
        }
    }

    func peripheral(_ peripheral: CBPeripheral, didUpdateNotificationStateFor characteristic: CBCharacteristic, error: Error?) {
        if let error = error {
            print("[ScaleBleModule] Lỗi bật notify: \(error.localizedDescription)")
            return
        }

        print("[ScaleBleModule] didUpdateNotificationStateFor: isNotifying=\(characteristic.isNotifying) for \(characteristic.uuid.uuidString)")
        if characteristic.isNotifying {
            module?.sendEvent("onStatusChanged", [
                "status": "connected",
                "deviceId": peripheral.identifier.uuidString,
                "deviceName": peripheral.name ?? "BLE_SCALE"
            ])
        }
    }

    func peripheral(_ peripheral: CBPeripheral, didUpdateValueFor characteristic: CBCharacteristic, error: Error?) {
        guard let data = characteristic.value else { return }
        if let strChunk = String(data: data, encoding: .utf8) {
            module?.sendEvent("onRawChunk", [
                "chunk": strChunk,
                "bytesCount": data.count
            ])

            jsonBuffer.append(strChunk)
            processJsonBuffer()
        }
    }

    private func processJsonBuffer() {
        while true {
            guard let openRange = jsonBuffer.range(of: "{") else {
                if jsonBuffer.count > 512 { jsonBuffer.removeAll() }
                break
            }

            if openRange.lowerBound > jsonBuffer.startIndex {
                jsonBuffer.removeSubrange(jsonBuffer.startIndex..<openRange.lowerBound)
            }

            guard let closeRange = jsonBuffer.range(of: "}") else {
                break
            }

            let jsonSubStr = String(jsonBuffer[jsonBuffer.startIndex...closeRange.lowerBound])
            jsonBuffer.removeSubrange(jsonBuffer.startIndex...closeRange.lowerBound)

            module?.sendEvent("onWeightData", [
                "rawJson": jsonSubStr
            ])
        }
    }
}

/**
 * Expo Native Module for ESP32 BLE Scale integration using Nordic UART Service (NUS) on iOS.
 */
public class ScaleBleModule: Module {
    private var handler: ScaleBleHandler!

    public func definition() -> ModuleDefinition {
        Name("ScaleBleModule")

        Events(
            "onDeviceDiscovered",
            "onStatusChanged",
            "onWeightData",
            "onRawChunk"
        )

        OnCreate {
            self.handler = ScaleBleHandler()
            self.handler.module = self
        }

        Function("isBluetoothEnabled") { () -> Bool in
            guard let cm = self.handler.centralManager else { return false }
            return cm.state == .poweredOn
        }

        Function("requestEnableBluetooth") {
            self.handler.ensureCentralManager()
        }

        Function("checkPermissions") { () -> Bool in
            guard let cm = self.handler.centralManager else { return false }
            return cm.state == .poweredOn || cm.state == .poweredOff
        }

        AsyncFunction("requestPermissions") { (promise: Promise) in
            self.handler.ensureCentralManager()
            guard let cm = self.handler.centralManager else {
                promise.resolve(false)
                return
            }
            if cm.state == .poweredOn {
                promise.resolve(true)
            } else {
                var hasResolved = false
                self.handler.onStateChanged = { state in
                    if !hasResolved && state != .unknown {
                        hasResolved = true
                        promise.resolve(state == .poweredOn)
                    }
                }
                DispatchQueue.main.asyncAfter(deadline: .now() + 4.0) {
                    if !hasResolved {
                        hasResolved = true
                        promise.resolve(cm.state == .poweredOn)
                    }
                }
            }
        }

        Function("startScan") {
            self.handler.ensureCentralManager()
            guard let cm = self.handler.centralManager else {
                throw NSError(domain: "ScaleBleModule", code: 1, userInfo: [NSLocalizedDescriptionKey: "Chưa khởi tạo Bluetooth!"])
            }

            if cm.state == .poweredOn {
                self.handler.pendingStartScan = false
                self.handler.discoveredPeripherals.removeAll()
                self.handler.isScanning = true
                cm.scanForPeripherals(withServices: nil, options: [CBCentralManagerScanOptionAllowDuplicatesKey: false])
            } else {
                print("[ScaleBleModule] Bluetooth state is \(cm.state.rawValue). Queueing scan until permission is granted...")
                self.handler.pendingStartScan = true
            }
        }

        Function("stopScan") {
            self.handler.pendingStartScan = false
            if self.handler.isScanning {
                self.handler.centralManager?.stopScan()
                self.handler.isScanning = false
            }
        }

        Function("connect") { (deviceAddress: String) in
            self.handler.ensureCentralManager()

            if self.handler.isScanning {
                self.handler.centralManager?.stopScan()
                self.handler.isScanning = false
            }

            let uuid = UUID(uuidString: deviceAddress)
            let peripheral = (uuid != nil ? self.handler.centralManager?.retrievePeripherals(withIdentifiers: [uuid!]).first : nil) ?? self.handler.discoveredPeripherals[deviceAddress]

            guard let targetPeripheral = peripheral else {
                throw NSError(domain: "ScaleBleModule", code: 2, userInfo: [NSLocalizedDescriptionKey: "Không tìm thấy Cân trong danh sách thiết bị"])
            }

            self.handler.connectToPeripheral(targetPeripheral, deviceAddress: deviceAddress)
        }

        Function("disconnect") {
            self.handler.disconnectInternal()
        }

        Function("sendControlCommand") { (command: Int) in
            guard let peripheral = self.handler.connectedPeripheral, let rxChar = self.handler.rxCharacteristic else {
                throw NSError(domain: "ScaleBleModule", code: 3, userInfo: [NSLocalizedDescriptionKey: "Chưa kết nối Cân BLE"])
            }

            var cmdByte = UInt8(command)
            let data = Data(bytes: &cmdByte, count: 1)
            let writeType: CBCharacteristicWriteType = rxChar.properties.contains(.writeWithoutResponse) ? .withoutResponse : .withResponse
            peripheral.writeValue(data, for: rxChar, type: writeType)
        }

        Function("setKeepScreenOn") { (enabled: Bool) in
            DispatchQueue.main.async {
                UIApplication.shared.isIdleTimerDisabled = enabled
                print("[ScaleBleModule] Screen keep-awake set to \(enabled)")
            }
        }
    }
}

package com.minhquan.expobase.scaleble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanRecord
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import java.util.UUID

class ScaleBleModule : Module() {
    private val TAG = "ScaleBleModule"

    private val context: Context
        get() = requireNotNull(appContext.reactContext) { "ReactContext is null" }

    private var bluetoothAdapter: BluetoothAdapter? = null
    private var bluetoothGatt: BluetoothGatt? = null

    private val clientCharConfigUuid = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private var txCharacteristic: BluetoothGattCharacteristic? = null
    private var rxCharacteristic: BluetoothGattCharacteristic? = null

    private var isScanning = false
    private var connectedDeviceId: String? = null
    private var connectedDeviceName: String? = null

    private var connectionRetryCount = 0
    private var isConnectingTarget: String? = null

    // Buffer for chunked UTF-8 string assembly if packets split across frames
    private val jsonBuffer = StringBuilder()

    @SuppressLint("MissingPermission")
    override fun definition() = ModuleDefinition {
        Name("ScaleBleModule")

        Events(
            "onDeviceDiscovered",
            "onStatusChanged",
            "onWeightData",
            "onRawChunk"
        )

        Function("isBluetoothEnabled") {
            initBluetoothAdapter()
            bluetoothAdapter?.isEnabled == true
        }

        Function("requestEnableBluetooth") {
            initBluetoothAdapter()
            val adapter = bluetoothAdapter
            val currentActivity = appContext.currentActivity
            if (currentActivity != null && adapter != null && !adapter.isEnabled) {
                val enableIntent = android.content.Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                currentActivity.startActivity(enableIntent)
            }
        }

        Function("checkPermissions") {
            checkBlePermissions()
        }

        AsyncFunction("requestPermissions") {
            val currentActivity = appContext.currentActivity
            if (currentActivity != null) {
                val neededPermissions = mutableListOf<String>()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                        neededPermissions.add(Manifest.permission.BLUETOOTH_SCAN)
                    }
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                        neededPermissions.add(Manifest.permission.BLUETOOTH_CONNECT)
                    }
                } else {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                        neededPermissions.add(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                }

                if (neededPermissions.isNotEmpty()) {
                    ActivityCompat.requestPermissions(
                        currentActivity,
                        neededPermissions.toTypedArray(),
                        101
                    )
                }
            }
            checkBlePermissions()
        }

        Function("startScan") {
            initBluetoothAdapter()
            val adapter = bluetoothAdapter
                ?: throw IllegalStateException("Thiết bị này không hỗ trợ Bluetooth")

            if (!adapter.isEnabled) {
                throw IllegalStateException("Bluetooth đang TẮT. Vui lòng bật Bluetooth trên thiết bị!")
            }

            if (!checkBlePermissions()) {
                throw SecurityException("Ứng dụng chưa được cấp quyền Bluetooth!")
            }

            val scanner = adapter.bluetoothLeScanner
                ?: throw IllegalStateException("Không thể khởi động Bluetooth LE Scanner")

            if (!isScanning) {
                Log.d(TAG, "Starting BLE scan...")
                val settings = ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .build()

                isScanning = true
                scanner.startScan(null, settings, scanCallback)
            }
        }

        Function("stopScan") {
            if (isScanning) {
                Log.d(TAG, "Stopping BLE scan...")
                bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback)
                isScanning = false
            }
        }

        Function("connect") { deviceAddress: String ->
            Log.d(TAG, "connect() requested for address: $deviceAddress")
            connectionRetryCount = 0
            isConnectingTarget = deviceAddress
            internalConnect(deviceAddress)
        }

        Function("disconnect") {
            Log.d(TAG, "disconnect() requested")
            isConnectingTarget = null
            connectionRetryCount = 0
            val gattToClose = bluetoothGatt
            bluetoothGatt = null
            if (gattToClose != null) {
                refreshDeviceCache(gattToClose)
                gattToClose.disconnect()
                gattToClose.close()
            }
            connectedDeviceId = null
            connectedDeviceName = null

            sendEvent("onStatusChanged", mapOf<String, Any?>(
                "status" to "disconnected"
            ))
        }

        Function("sendControlCommand") { command: Int ->
            Log.d(TAG, ">>> SENDING CONTROL COMMAND TO ESP32: Byte 0x0$command <<<")
            val gatt = bluetoothGatt
                ?: throw IllegalStateException("BluetoothGatt is not connected")
            val rxChar = rxCharacteristic
                ?: throw IllegalStateException("RX Characteristic not available")

            val bytes = byteArrayOf(command.toByte())

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeCharacteristic(rxChar, bytes, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
            } else {
                @Suppress("DEPRECATION")
                rxChar.value = bytes
                @Suppress("DEPRECATION")
                rxChar.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                @Suppress("DEPRECATION")
                gatt.writeCharacteristic(rxChar)
            }
            Unit
        }

        Function("setKeepScreenOn") { enabled: Boolean ->
            val activity = appContext.currentActivity ?: return@Function
            activity.runOnUiThread {
                if (enabled) {
                    activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    Log.d(TAG, "Screen keep-awake ENABLED")
                } else {
                    activity.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    Log.d(TAG, "Screen keep-awake DISABLED")
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun internalConnect(deviceAddress: String) {
        initBluetoothAdapter()
        val adapter = bluetoothAdapter
            ?: throw IllegalStateException("Thiết bị không hỗ trợ Bluetooth")

        if (!adapter.isEnabled) {
            throw IllegalStateException("Bluetooth đang TẮT!")
        }

        if (isScanning) {
            Log.d(TAG, "Stopping active scan before connecting...")
            adapter.bluetoothLeScanner?.stopScan(scanCallback)
            isScanning = false
        }

        val device = adapter.getRemoteDevice(deviceAddress)
            ?: throw IllegalArgumentException("Device not found with address: $deviceAddress")

        val oldGatt = bluetoothGatt
        bluetoothGatt = null
        if (oldGatt != null) {
            refreshDeviceCache(oldGatt)
            oldGatt.disconnect()
            oldGatt.close()
        }

        connectedDeviceId = deviceAddress
        connectedDeviceName = device.name ?: "BLE_SCALE"

        sendEvent("onStatusChanged", mapOf<String, Any?>(
            "status" to "connecting",
            "deviceId" to deviceAddress,
            "deviceName" to connectedDeviceName
        ))

        val useAutoConnect = (connectionRetryCount > 0)

        Handler(Looper.getMainLooper()).postDelayed({
            Log.d(TAG, "Executing connectGatt for $deviceAddress (Attempt ${connectionRetryCount + 1}, autoConnect=$useAutoConnect)...")
            bluetoothGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                device.connectGatt(context, useAutoConnect, gattCallback, BluetoothDevice.TRANSPORT_LE)
            } else {
                device.connectGatt(context, useAutoConnect, gattCallback)
            }
        }, 250)
    }

    private fun refreshDeviceCache(gatt: BluetoothGatt?): Boolean {
        try {
            val refreshMethod = gatt?.javaClass?.getMethod("refresh")
            if (refreshMethod != null) {
                val bool = refreshMethod.invoke(gatt) as? Boolean
                Log.d(TAG, "GATT Cache refresh returned: $bool")
                return bool == true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to refresh GATT cache", e)
        }
        return false
    }

    private fun checkBlePermissions(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val scanGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
            val connectGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
            return scanGranted && connectGranted
        }
        val locationGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return locationGranted
    }

    private fun initBluetoothAdapter() {
        if (bluetoothAdapter == null) {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            bluetoothAdapter = manager.adapter
        }
    }

    private fun parseLocalName(scanRecord: ScanRecord?): String? {
        val nameFromRecord = scanRecord?.deviceName
        if (!nameFromRecord.isNullOrEmpty() && nameFromRecord != "null") {
            return nameFromRecord
        }

        val bytes = scanRecord?.bytes ?: return null
        var index = 0
        while (index < bytes.size) {
            val length = bytes[index].toInt() and 0xFF
            if (length == 0) break
            if (index + length >= bytes.size) break

            val type = bytes[index + 1].toInt() and 0xFF
            if (type == 0x08 || type == 0x09) {
                val nameBytes = bytes.copyOfRange(index + 2, index + 1 + length)
                return String(nameBytes, Charsets.UTF_8).trim()
            }
            index += length + 1
        }
        return null
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult?) {
            val device = result?.device ?: return
            val deviceName = device.name?.trim()
            val recordName = parseLocalName(result.scanRecord)
            val name = (if (!deviceName.isNullOrEmpty()) deviceName else recordName) ?: ""

            val upperName = name.uppercase()
            val hasScaleUuid = result.scanRecord?.serviceUuids?.any {
                val uuidStr = it.uuid.toString().lowercase()
                uuidStr.contains("6e40")
            } == true

            if (upperName.contains("BLE_SCALE") || upperName.contains("SCALE") || upperName.contains("BLE") || hasScaleUuid) {
                val displayName = if (name.isNotEmpty() && name != "null") name else "BLE_SCALE (${device.address.takeLast(5)})"
                Log.d(TAG, "Discovered scale device: $displayName (${device.address}) RSSI: ${result.rssi}")
                sendEvent("onDeviceDiscovered", mapOf(
                    "id" to device.address,
                    "name" to displayName,
                    "rssi" to result.rssi
                ))
            }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
            Log.d(TAG, "onConnectionStateChange -> status: $status, newState: $newState, retryCount: $connectionRetryCount")

            val deviceAddr = gatt?.device?.address ?: connectedDeviceId ?: isConnectingTarget
            val deviceName = gatt?.device?.name ?: connectedDeviceName ?: "BLE_SCALE"

            if (status != BluetoothGatt.GATT_SUCCESS || newState == BluetoothProfile.STATE_DISCONNECTED) {
                Log.w(TAG, "GATT Disconnected/Failed. Status: $status, newState: $newState")

                val gattToClose = gatt
                bluetoothGatt = null
                txCharacteristic = null
                rxCharacteristic = null

                if (gattToClose != null) {
                    refreshDeviceCache(gattToClose)
                    gattToClose.disconnect()
                    gattToClose.close()
                }

                if (isConnectingTarget != null && connectionRetryCount < 3) {
                    connectionRetryCount++
                    Log.d(TAG, "Retrying connection ($connectionRetryCount/3) to $isConnectingTarget in 300ms...")
                    val retryAddr = isConnectingTarget!!
                    Handler(Looper.getMainLooper()).postDelayed({
                        internalConnect(retryAddr)
                    }, 300)
                    return
                }

                isConnectingTarget = null
                connectedDeviceId = null
                connectedDeviceName = null

                val errorMsg = when {
                    status == 133 || status == 113 -> "Lỗi GATT 133 (Bộ nhớ đệm Android Bluetooth bị nghẽn). Vui lòng thử TẮT và BẬT lại Bluetooth trên điện thoại, hoặc khởi động lại Thiết bị cân BLE."
                    status != 0 -> "Ngắt kết nối GATT (code $status)"
                    else -> "Thiết bị cân BLE ngắt kết nối (Mã lỗi $status/0). Vui lòng đưa điện thoại lại gần Cân hơn hoặc thử Tắt/Bật lại Bluetooth điện thoại."
                }

                sendEvent("onStatusChanged", mapOf<String, Any?>(
                    "status" to "disconnected",
                    "deviceId" to deviceAddr,
                    "deviceName" to deviceName,
                    "error" to errorMsg
                ))
                return
            }

            if (newState == BluetoothProfile.STATE_CONNECTED) {
                Log.d(TAG, "GATT STATE_CONNECTED. Waiting 150ms before discoverServices()...")
                connectedDeviceId = deviceAddr
                connectedDeviceName = deviceName
                isConnectingTarget = null
                connectionRetryCount = 0

                Handler(Looper.getMainLooper()).postDelayed({
                    val discovered = gatt?.discoverServices()
                    Log.d(TAG, "discoverServices() triggered, success: $discovered")
                }, 150)
            }
        }

        @Suppress("DEPRECATION")
        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt?, status: Int) {
            Log.d(TAG, "onServicesDiscovered -> status: $status")

            if (status != BluetoothGatt.GATT_SUCCESS || gatt == null) {
                Log.e(TAG, "Service discovery failed with status: $status")
                sendEvent("onStatusChanged", mapOf<String, Any?>(
                    "status" to "disconnected",
                    "deviceId" to connectedDeviceId,
                    "deviceName" to connectedDeviceName,
                    "error" to "Lỗi khám phá dịch vụ BLE (status $status)"
                ))
                return
            }

            var txChar: BluetoothGattCharacteristic? = null
            var rxChar: BluetoothGattCharacteristic? = null

            Log.d(TAG, "Found ${gatt.services.size} services on device:")
            for (service in gatt.services) {
                val serviceUuidStr = service.uuid.toString().lowercase()
                Log.d(TAG, "  Service UUID: ${service.uuid}")

                for (char in service.characteristics) {
                    val charUuidStr = char.uuid.toString().lowercase()
                    val props = char.properties
                    Log.d(TAG, "    Char UUID: ${char.uuid}, properties: $props")

                    // Match TX Characteristic (Notify/Indicate characteristic in NUS or 6e400003)
                    if (charUuidStr.startsWith("6e400003") || charUuidStr.endsWith("6e400003-b5a3-f393-e5a9-e50e24dcca9e") || (props and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0) {
                        if (serviceUuidStr.contains("6e40") || !charUuidStr.startsWith("00002a")) {
                            txChar = char
                            Log.d(TAG, "MATCHED TX Characteristic: ${char.uuid}")
                        }
                    }

                    // Match RX Characteristic (Write characteristic in NUS or 6e400002)
                    if (charUuidStr.startsWith("6e400002") || charUuidStr.endsWith("6e400002-b5a3-f393-e5a9-e50e24dcca9e") || (props and (BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0) {
                        if (serviceUuidStr.contains("6e40") || !charUuidStr.startsWith("00002a")) {
                            rxChar = char
                            Log.d(TAG, "MATCHED RX Characteristic: ${char.uuid}")
                        }
                    }
                }
            }

            txCharacteristic = txChar
            rxCharacteristic = rxChar

            if (txChar != null) {
                Log.d(TAG, "Setting Notification for TX Characteristic: ${txChar.uuid}")
                val success = gatt.setCharacteristicNotification(txChar, true)
                Log.d(TAG, "setCharacteristicNotification success: $success")

                val descriptor = txChar.getDescriptor(clientCharConfigUuid)
                    ?: txChar.descriptors.firstOrNull()

                if (descriptor != null) {
                    val notifValue = if ((txChar.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) {
                        BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                    } else {
                        BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    }

                    Log.d(TAG, "Writing CCCD descriptor ${descriptor.uuid} with value $notifValue...")
                    @Suppress("DEPRECATION")
                    descriptor.value = notifValue

                    val writeRes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeDescriptor(descriptor, notifValue)
                    } else {
                        @Suppress("DEPRECATION")
                        gatt.writeDescriptor(descriptor)
                    }
                    Log.d(TAG, "writeDescriptor returned: $writeRes")
                } else {
                    Log.w(TAG, "No CCCD descriptor found for TX Characteristic")
                }
            } else {
                Log.e(TAG, "TX Characteristic NOT found on device!")
            }

            if (rxChar != null) {
                Log.d(TAG, "Found RX Characteristic: ${rxChar.uuid}")
            } else {
                Log.w(TAG, "RX Characteristic NOT found on device!")
            }

            sendEvent("onStatusChanged", mapOf<String, Any?>(
                "status" to "connected",
                "deviceId" to connectedDeviceId,
                "deviceName" to connectedDeviceName
            ))
        }

        @Suppress("DEPRECATION")
        override fun onDescriptorWrite(gatt: BluetoothGatt?, descriptor: BluetoothGattDescriptor?, status: Int) {
            Log.d(TAG, "onDescriptorWrite -> descriptor: ${descriptor?.uuid}, status: $status (GATT_SUCCESS = ${BluetoothGatt.GATT_SUCCESS})")
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.d(TAG, "CCCD Descriptor write SUCCESS! ESP32 is now authorized to stream notifications.")
            } else {
                Log.e(TAG, "CCCD Descriptor write FAILED with status: $status")
            }
        }

        @Suppress("DEPRECATION")
        @Deprecated("Deprecated in Android 13")
        override fun onCharacteristicChanged(gatt: BluetoothGatt?, characteristic: BluetoothGattCharacteristic?) {
            val dataBytes = characteristic?.value ?: return
            Log.d(TAG, "onCharacteristicChanged (legacy) -> UUID: ${characteristic?.uuid}, bytes: ${dataBytes.size}")
            processReceivedBytes(dataBytes)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            Log.d(TAG, "onCharacteristicChanged (Tiramisu) -> UUID: ${characteristic.uuid}, bytes: ${value.size}")
            processReceivedBytes(value)
        }
    }

    private fun processReceivedBytes(bytes: ByteArray) {
        val strChunk = String(bytes, Charsets.UTF_8)
        // Log.d(TAG, "<<< RECV RAW BLE CHUNK (${bytes.size} B): $strChunk")

        sendEvent("onRawChunk", mapOf(
            "chunk" to strChunk,
            "bytesCount" to bytes.size
        ))

        jsonBuffer.append(strChunk)

        while (true) {
            val fullText = jsonBuffer.toString()
            val openIndex = fullText.indexOf('{')
            if (openIndex == -1) {
                if (jsonBuffer.length > 512) jsonBuffer.clear()
                break
            }

            if (openIndex > 0) {
                jsonBuffer.delete(0, openIndex)
            }

            val currentText = jsonBuffer.toString()
            val closeIndex = currentText.indexOf('}')
            if (closeIndex == -1) {
                break
            }

            val jsonStr = currentText.substring(0, closeIndex + 1)
            jsonBuffer.delete(0, closeIndex + 1)

            sendEvent("onWeightData", mapOf(
                "rawJson" to jsonStr
            ))
        }
    }
}

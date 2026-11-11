package com.minhquan.expobase.customnetinfo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

class CustomNetInfoModule : Module() {
    private val context: Context
        get() = requireNotNull(appContext.reactContext) { "ReactContext is null" }

    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private val isListening = AtomicBoolean(false)
    private var listenerCount = 0
    private val mainHandler = Handler(Looper.getMainLooper())

    private var isReceiverRegistered = false
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT -> {
                    // Re-evaluate network state as soon as user turns screen on / unlocks
                    mainHandler.postDelayed({ emitStateIfChanged(force = true) }, 150)
                    mainHandler.postDelayed({ emitStateIfChanged(force = true) }, 600)
                }
            }
        }
    }

    // Cache last emitted state to prevent spamming duplicate events
    @Volatile
    private var lastEmittedState: Map<String, Any?>? = null

    override fun definition() = ModuleDefinition {
        Name("CustomNetInfo")

        Events("onNetInfoChange")

        OnCreate {
            connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        }

        OnDestroy {
            stopListeningInternal()
        }

        OnActivityEntersForeground {
            mainHandler.postDelayed({ emitStateIfChanged(force = true) }, 150)
            mainHandler.postDelayed({ emitStateIfChanged(force = true) }, 600)
        }

        OnStartObserving("onNetInfoChange") {
            listenerCount++
            if (listenerCount == 1) {
                startListeningInternal()
            }
        }

        OnStopObserving("onNetInfoChange") {
            listenerCount = max(0, listenerCount - 1)
            if (listenerCount == 0) {
                stopListeningInternal()
            }
        }

        AsyncFunction("getCurrentState") {
            return@AsyncFunction getNetworkStateMap()
        }

        Function("startListening") {
            startListeningInternal()
        }

        Function("stopListening") {
            stopListeningInternal()
        }
    }

    @Synchronized
    private fun startListeningInternal() {
        if (isListening.getAndSet(true)) return

        val cm = connectivityManager ?: (context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager).also {
            connectivityManager = it
        } ?: run {
            isListening.set(false)
            return
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                mainHandler.postDelayed({ emitStateIfChanged() }, 100)
            }

            override fun onLost(network: Network) {
                mainHandler.postDelayed({ emitStateIfChanged() }, 100)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                mainHandler.postDelayed({ emitStateIfChanged() }, 100)
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: android.net.LinkProperties) {
                mainHandler.postDelayed({ emitStateIfChanged() }, 100)
            }
        }

        networkCallback = callback

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                cm.registerDefaultNetworkCallback(callback)
            } else {
                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                cm.registerNetworkCallback(request, callback)
            }

            // Register screen unlock / screen on broadcast receiver
            if (!isReceiverRegistered) {
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_USER_PRESENT)
                }
                context.registerReceiver(screenReceiver, filter)
                isReceiverRegistered = true
            }

            // Emit initial state on start listening
            emitStateIfChanged()
        } catch (e: Exception) {
            networkCallback = null
            isListening.set(false)
        }
    }

    @Synchronized
    private fun stopListeningInternal() {
        if (!isListening.getAndSet(false)) return

        if (isReceiverRegistered) {
            try {
                context.unregisterReceiver(screenReceiver)
            } catch (_: Exception) {}
            isReceiverRegistered = false
        }

        val callback = networkCallback
        val cm = connectivityManager
        if (callback != null && cm != null) {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
                // Ignore if already unregistered
            }
        }
        networkCallback = null
    }

    @Synchronized
    private fun emitStateIfChanged(force: Boolean = false) {
        try {
            val currentState = getNetworkStateMap()
            // Only send event if state has actually changed unless forced (e.g. screen on / resume)
            if (!force && isStateEqual(currentState, lastEmittedState)) {
                return
            }
            lastEmittedState = currentState
            sendEvent("onNetInfoChange", currentState)
        } catch (_: Exception) {
            // Ignore background delivery errors
        }
    }

    private fun isStateEqual(state1: Map<String, Any?>?, state2: Map<String, Any?>?): Boolean {
        if (state1 == null && state2 == null) return true
        if (state1 == null || state2 == null) return false

        // Compare top-level values
        if (state1["type"] != state2["type"]) return false
        if (state1["isConnected"] != state2["isConnected"]) return false
        if (state1["isInternetReachable"] != state2["isInternetReachable"]) return false
        if (state1["isWifiEnabled"] != state2["isWifiEnabled"]) return false

        // Compare details map
        @Suppress("UNCHECKED_CAST")
        val details1 = state1["details"] as? Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val details2 = state2["details"] as? Map<String, Any?>

        if (details1 == null && details2 == null) return true
        if (details1 == null || details2 == null) return false

        if (details1["cellularGeneration"] != details2["cellularGeneration"]) return false
        if (details1["carrier"] != details2["carrier"]) return false
        if (details1["ipAddress"] != details2["ipAddress"]) return false
        if (details1["isConnectionExpensive"] != details2["isConnectionExpensive"]) return false

        return true
    }

    private fun getNetworkStateMap(): Map<String, Any?> {
        val cm = connectivityManager ?: (context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)
        if (cm == null) {
            return mapOf(
                "type" to "unknown",
                "isConnected" to false,
                "isInternetReachable" to false,
                "isWifiEnabled" to false,
                "details" to null
            )
        }

        val isWifiEnabled = try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            wifiManager?.isWifiEnabled ?: false
        } catch (_: Exception) {
            false
        }

        var activeNetwork = cm.activeNetwork
        var capabilities = if (activeNetwork != null) cm.getNetworkCapabilities(activeNetwork) else null

        // If activeNetwork is temporarily null during wake-up/unlock, check if any bound network is available
        if (activeNetwork == null || capabilities == null) {
            try {
                val fallbackNetwork = cm.allNetworks.firstOrNull { net ->
                    val caps = cm.getNetworkCapabilities(net)
                    caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }
                if (fallbackNetwork != null) {
                    activeNetwork = fallbackNetwork
                    capabilities = cm.getNetworkCapabilities(fallbackNetwork)
                }
            } catch (_: Exception) {}
        }

        if (activeNetwork == null || capabilities == null) {
            return mapOf(
                "type" to "none",
                "isConnected" to false,
                "isInternetReachable" to false,
                "isWifiEnabled" to isWifiEnabled,
                "details" to null
            )
        }

        val hasInternetCapability = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } else {
            hasInternetCapability
        }

        val isConnected = hasInternetCapability
        val isInternetReachable = isValidated

        var type = "unknown"
        val details = mutableMapOf<String, Any?>()

        val isMetered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        details["isConnectionExpensive"] = isMetered

        when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                type = "wifi"
                try {
                    val ipAddress = getIpAddress()
                    if (ipAddress != null) details["ipAddress"] = ipAddress
                } catch (_: Exception) {}
            }
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                type = "cellular"
                val (generation, carrier) = getCellularDetails()
                details["cellularGeneration"] = generation
                if (carrier != null) details["carrier"] = carrier
            }
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> {
                type = "ethernet"
                try {
                    val ipAddress = getIpAddress()
                    if (ipAddress != null) details["ipAddress"] = ipAddress
                } catch (_: Exception) {}
            }
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> {
                type = "bluetooth"
            }
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> {
                type = "vpn"
            }
            else -> {
                type = "other"
            }
        }

        return mapOf(
            "type" to type,
            "isConnected" to isConnected,
            "isInternetReachable" to isInternetReachable,
            "isWifiEnabled" to isWifiEnabled,
            "details" to details
        )
    }

    private fun getCellularDetails(): Pair<String?, String?> {
        try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return Pair(null, null)
            val carrier = tm.networkOperatorName.takeIf { it.isNotBlank() }

            val networkType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    tm.dataNetworkType
                } catch (_: SecurityException) {
                    @Suppress("DEPRECATION")
                    tm.networkType
                }
            } else {
                @Suppress("DEPRECATION")
                tm.networkType
            }

            val generation = when (networkType) {
                TelephonyManager.NETWORK_TYPE_GPRS,
                TelephonyManager.NETWORK_TYPE_EDGE,
                TelephonyManager.NETWORK_TYPE_CDMA,
                TelephonyManager.NETWORK_TYPE_1xRTT,
                TelephonyManager.NETWORK_TYPE_IDEN,
                TelephonyManager.NETWORK_TYPE_GSM -> "2g"

                TelephonyManager.NETWORK_TYPE_UMTS,
                TelephonyManager.NETWORK_TYPE_EVDO_0,
                TelephonyManager.NETWORK_TYPE_EVDO_A,
                TelephonyManager.NETWORK_TYPE_HSDPA,
                TelephonyManager.NETWORK_TYPE_HSUPA,
                TelephonyManager.NETWORK_TYPE_HSPA,
                TelephonyManager.NETWORK_TYPE_EVDO_B,
                TelephonyManager.NETWORK_TYPE_EHRPD,
                TelephonyManager.NETWORK_TYPE_HSPAP,
                TelephonyManager.NETWORK_TYPE_TD_SCDMA -> "3g"

                TelephonyManager.NETWORK_TYPE_LTE,
                TelephonyManager.NETWORK_TYPE_IWLAN,
                19 /* TelephonyManager.NETWORK_TYPE_LTE_CA */ -> "4g"

                TelephonyManager.NETWORK_TYPE_NR -> "5g"

                else -> null
            }

            return Pair(generation, carrier)
        } catch (_: Exception) {
            return Pair(null, null)
        }
    }

    private fun getIpAddress(): String? {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val networkInterface = interfaces.nextElement()
                val addresses = networkInterface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val address = addresses.nextElement()
                    if (!address.isLoopbackAddress && address is Inet4Address) {
                        return address.hostAddress
                    }
                }
            }
        } catch (_: Exception) {}
        return null
    }
}

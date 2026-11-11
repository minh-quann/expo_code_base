package com.minhquan.expobase.customdeviceinfo

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

class CustomDeviceInfoModule : Module() {
    private val context: Context
        get() = requireNotNull(appContext.reactContext) { "ReactContext is null" }

    private val packageInfo: PackageInfo?
        get() = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
        } catch (e: Exception) {
            null
        }

    private fun getVersionInternal(): String {
        return packageInfo?.versionName ?: "unknown"
    }

    private fun getBuildNumberInternal(): String {
        return packageInfo?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                it.longVersionCode.toString()
            } else {
                @Suppress("DEPRECATION")
                it.versionCode.toString()
            }
        } ?: "0"
    }

    private fun getBundleIdInternal(): String {
        return context.packageName
    }

    private fun getBrandInternal(): String {
        return Build.BRAND ?: Build.MANUFACTURER ?: "unknown"
    }

    private fun getModelInternal(): String {
        return Build.MODEL ?: "unknown"
    }

    private fun getUniqueIdInternal(): String {
        return try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        } catch (e: Exception) {
            "unknown"
        }
    }

    private fun getTotalMemoryInternal(): Double {
        return try {
            val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            actManager?.getMemoryInfo(memInfo)
            memInfo.totalMem.toDouble()
        } catch (e: Exception) {
            0.0
        }
    }

    private fun getInstallerPackageNameInternal(): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName ?: ""
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getInstallerPackageName(context.packageName) ?: ""
            }
        } catch (e: Exception) {
            ""
        }
    }

    private fun isEmulatorInternal(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        val device = Build.DEVICE.lowercase()
        val product = Build.PRODUCT.lowercase()
        val hardware = Build.HARDWARE.lowercase()
        val board = Build.BOARD.lowercase()

        return (fingerprint.startsWith("generic")
                || fingerprint.startsWith("unknown")
                || fingerprint.contains("google_sdk")
                || fingerprint.contains("emulator")
                || model.contains("google_sdk")
                || model.contains("emulator")
                || model.contains("android sdk built for")
                || model.contains("sdk_gphone")
                || manufacturer.contains("genymotion")
                || manufacturer.contains("nox")
                || manufacturer.contains("bignox")
                || manufacturer.contains("netease")
                || brand.startsWith("generic") && device.startsWith("generic")
                || product.contains("sdk")
                || product.contains("google_sdk")
                || product.contains("sdk_gphone")
                || product.contains("sdk_x86")
                || product.contains("vbox86p")
                || product.contains("emulator")
                || product.contains("simulator")
                || hardware == "goldfish"
                || hardware == "ranchu"
                || hardware.contains("vbox86")
                || board.contains("goldfish")
                || board.contains("ranchu"))
    }

    override fun definition() = ModuleDefinition {
        Name("CustomDeviceInfo")

        Constants {
            mapOf(
                "version" to getVersionInternal(),
                "buildNumber" to getBuildNumberInternal(),
                "bundleId" to getBundleIdInternal(),
                "brand" to getBrandInternal(),
                "model" to getModelInternal(),
                "uniqueId" to getUniqueIdInternal(),
                "totalMemory" to getTotalMemoryInternal(),
                "systemVersion" to Build.VERSION.RELEASE,
                "systemName" to "Android",
                "installerPackageName" to getInstallerPackageNameInternal(),
                "isEmulator" to isEmulatorInternal()
            )
        }

        Function("getVersion") {
            getVersionInternal()
        }

        Function("getBuildNumber") {
            getBuildNumberInternal()
        }

        Function("getBundleId") {
            getBundleIdInternal()
        }

        Function("getBrand") {
            getBrandInternal()
        }

        Function("getModel") {
            getModelInternal()
        }

        Function("getUniqueId") {
            getUniqueIdInternal()
        }

        Function("getUniqueIdSync") {
            getUniqueIdInternal()
        }

        Function("getTotalMemory") {
            getTotalMemoryInternal()
        }

        Function("getTotalMemorySync") {
            getTotalMemoryInternal()
        }

        Function("getInstallerPackageName") {
            getInstallerPackageNameInternal()
        }

        Function("getSystemVersion") {
            Build.VERSION.RELEASE ?: "unknown"
        }

        Function("getSystemName") {
            "Android"
        }

        Function("isEmulator") {
            isEmulatorInternal()
        }
    }
}

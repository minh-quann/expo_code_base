package com.minhquan.expobase.customappupdate

import android.app.Activity
import android.content.Context
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallState
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import expo.modules.kotlin.Promise
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

class CustomAppUpdateModule : Module(), InstallStateUpdatedListener {
    private val context: Context
        get() = requireNotNull(appContext.reactContext) { "ReactContext is null" }

    private var appUpdateManager: AppUpdateManager? = null
    private var pendingUpdatePromise: Promise? = null
    private var cachedAppUpdateInfo: AppUpdateInfo? = null

    companion object {
        const val UPDATE_REQUEST_CODE = 42139
    }

    override fun definition() = ModuleDefinition {
        Name("CustomAppUpdate")

        OnCreate {
            appUpdateManager = AppUpdateManagerFactory.create(context).apply {
                registerListener(this@CustomAppUpdateModule)
            }
        }

        OnDestroy {
            appUpdateManager?.unregisterListener(this@CustomAppUpdateModule)
        }

        OnActivityEntersForeground {
            // Resume immediate update flow if user navigated away while update was in progress
            resumeUpdateIfInProgress()
        }

        OnActivityResult { _, payload ->
            if (payload.requestCode == UPDATE_REQUEST_CODE) {
                val promise = pendingUpdatePromise
                pendingUpdatePromise = null
                when (payload.resultCode) {
                    Activity.RESULT_OK -> promise?.resolve("SUCCESS")
                    Activity.RESULT_CANCELED -> promise?.resolve("CANCELED")
                    else -> promise?.reject("UPDATE_FAILED", "In-app update failed with result code ${payload.resultCode}", null)
                }
            }
        }

        AsyncFunction("checkNeedsUpdate") { promise: Promise ->
            val manager = appUpdateManager ?: run {
                promise.reject("NOT_INITIALIZED", "AppUpdateManager is not initialized", null)
                return@AsyncFunction
            }

            manager.appUpdateInfo
                .addOnSuccessListener { info ->
                    cachedAppUpdateInfo = info
                    val isAvailable = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                    val inProgress = info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                    val isImmediateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                    val isFlexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
                    val shouldUpdate = isAvailable || inProgress

                    promise.resolve(
                        mapOf(
                            "shouldUpdate" to shouldUpdate,
                            "isAvailable" to isAvailable,
                            "inProgress" to inProgress,
                            "isImmediateAllowed" to isImmediateAllowed,
                            "isFlexibleAllowed" to isFlexibleAllowed,
                            "availableVersionCode" to info.availableVersionCode(),
                            "updatePriority" to info.updatePriority(),
                            "clientVersionStalenessDays" to (info.clientVersionStalenessDays() ?: 0)
                        )
                    )
                }
                .addOnFailureListener { error ->
                    promise.reject("CHECK_FAILED", error.message ?: "Failed to check for Google Play update", error)
                }
        }

        AsyncFunction("startImmediateUpdate") { promise: Promise ->
            if (pendingUpdatePromise != null) {
                promise.reject("ALREADY_IN_PROGRESS", "An update flow is already in progress", null)
                return@AsyncFunction
            }
            val activity = appContext.currentActivity ?: run {
                promise.reject("NO_ACTIVITY", "Current activity is null", null)
                return@AsyncFunction
            }
            val manager = appUpdateManager ?: run {
                promise.reject("NOT_INITIALIZED", "AppUpdateManager is not initialized", null)
                return@AsyncFunction
            }

            val info = cachedAppUpdateInfo
            if (info != null && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
                triggerImmediateUpdate(manager, info, activity, promise)
            } else {
                manager.appUpdateInfo
                    .addOnSuccessListener { freshInfo ->
                        cachedAppUpdateInfo = freshInfo
                        if (freshInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                            freshInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                        ) {
                            triggerImmediateUpdate(manager, freshInfo, activity, promise)
                        } else {
                            promise.reject("UPDATE_NOT_ALLOWED", "Immediate update is not allowed or unavailable", null)
                        }
                    }
                    .addOnFailureListener { error ->
                        promise.reject("CHECK_FAILED", error.message ?: "Failed to retrieve AppUpdateInfo", error)
                    }
            }
        }

        AsyncFunction("startFlexibleUpdate") { promise: Promise ->
            if (pendingUpdatePromise != null) {
                promise.reject("ALREADY_IN_PROGRESS", "An update flow is already in progress", null)
                return@AsyncFunction
            }
            val activity = appContext.currentActivity ?: run {
                promise.reject("NO_ACTIVITY", "Current activity is null", null)
                return@AsyncFunction
            }
            val manager = appUpdateManager ?: run {
                promise.reject("NOT_INITIALIZED", "AppUpdateManager is not initialized", null)
                return@AsyncFunction
            }

            manager.appUpdateInfo
                .addOnSuccessListener { freshInfo ->
                    cachedAppUpdateInfo = freshInfo
                    if (freshInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                        freshInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
                    ) {
                        try {
                            val options = AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
                            pendingUpdatePromise = promise
                            val started = manager.startUpdateFlowForResult(freshInfo, activity, options, UPDATE_REQUEST_CODE)
                            if (!started) {
                                pendingUpdatePromise = null
                                promise.reject("START_FAILED", "Google Play declined to start the flexible update flow", null)
                            }
                        } catch (e: Exception) {
                            pendingUpdatePromise = null
                            promise.reject("START_FAILED", e.message ?: "Failed to start flexible update flow", e)
                        }
                    } else {
                        promise.reject("UPDATE_NOT_ALLOWED", "Flexible update is not allowed or unavailable", null)
                    }
                }
                .addOnFailureListener { error ->
                    promise.reject("CHECK_FAILED", error.message ?: "Failed to retrieve AppUpdateInfo", error)
                }
        }

        AsyncFunction("completeFlexibleUpdate") { promise: Promise ->
            val manager = appUpdateManager ?: run {
                promise.reject("NOT_INITIALIZED", "AppUpdateManager is not initialized", null)
                return@AsyncFunction
            }
            manager.completeUpdate()
                .addOnSuccessListener {
                    promise.resolve(true)
                }
                .addOnFailureListener { error ->
                    promise.reject("COMPLETE_FAILED", error.message ?: "Failed to complete update installation", error)
                }
        }
    }

    private fun triggerImmediateUpdate(
        manager: AppUpdateManager,
        info: AppUpdateInfo,
        activity: Activity,
        promise: Promise
    ) {
        try {
            val options = AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
            pendingUpdatePromise = promise
            val started = manager.startUpdateFlowForResult(info, activity, options, UPDATE_REQUEST_CODE)
            if (!started) {
                pendingUpdatePromise = null
                promise.reject("START_FAILED", "Google Play declined to start the immediate update flow", null)
            }
        } catch (e: Exception) {
            pendingUpdatePromise = null
            promise.reject("START_FAILED", e.message ?: "Failed to start immediate update flow", e)
        }
    }

    private fun resumeUpdateIfInProgress() {
        val activity = appContext.currentActivity ?: return
        val manager = appUpdateManager ?: return
        manager.appUpdateInfo.addOnSuccessListener { info ->
            if (info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
                try {
                    val options = AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
                    manager.startUpdateFlowForResult(info, activity, options, UPDATE_REQUEST_CODE)
                } catch (e: Exception) {
                    // Suppress resume errors
                }
            }
        }
    }

    override fun onStateUpdate(state: InstallState) {
        // Reserved for background flexible update state progress reporting
    }
}

package com.minhquan.expobase.customorientation

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.hardware.SensorManager
import android.view.OrientationEventListener
import android.view.Surface
import android.view.WindowManager
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import kotlin.math.max

class CustomOrientationModule : Module() {
    private val context: Context
        get() = requireNotNull(appContext.reactContext) { "ReactContext is null" }

    private val currentActivity: Activity?
        get() = appContext.activityProvider?.currentActivity

    private var orientationListener: OrientationEventListener? = null
    private var lastReportedOrientation: String = "UNKNOWN"
    private var isListening = false
    private var listenerCount = 0

    override fun definition() = ModuleDefinition {
        Name("CustomOrientation")

        Events("onOrientationChange")

        OnCreate {
            initOrientationListener()
        }

        OnDestroy {
            stopListeningInternal()
        }

        OnStartObserving("onOrientationChange") {
            listenerCount++
            if (listenerCount == 1) {
                startListeningInternal()
            }
        }

        OnStopObserving("onOrientationChange") {
            listenerCount = max(0, listenerCount - 1)
            if (listenerCount == 0) {
                stopListeningInternal()
            }
        }

        Function("lockToPortrait") {
            runOnActivity {
                it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }

        Function("lockToLandscape") {
            runOnActivity {
                it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }

        Function("lockToLandscapeLeft") {
            runOnActivity {
                it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
        }

        Function("lockToLandscapeRight") {
            runOnActivity {
                it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            }
        }

        Function("unlockAllOrientations") {
            runOnActivity {
                it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }

        Function("getOrientation") {
            return@Function getCurrentOrientationString()
        }

        Function("startListening") {
            startListeningInternal()
        }

        Function("stopListening") {
            stopListeningInternal()
        }
    }

    private fun runOnActivity(action: (Activity) -> Unit) {
        val activity = currentActivity ?: return
        activity.runOnUiThread {
            try {
                action(activity)
            } catch (_: Exception) {}
        }
    }

    private fun initOrientationListener() {
        orientationListener = object : OrientationEventListener(context, SensorManager.SENSOR_DELAY_NORMAL) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return

                val newOrientation = when (orientation) {
                    in 315..360, in 0..45 -> "PORTRAIT"
                    in 45..135 -> "LANDSCAPE-RIGHT"
                    in 135..225 -> "PORTRAIT-UPSIDEDOWN"
                    in 225..315 -> "LANDSCAPE-LEFT"
                    else -> "UNKNOWN"
                }

                if (newOrientation != "UNKNOWN" && newOrientation != lastReportedOrientation) {
                    lastReportedOrientation = newOrientation
                    sendEvent("onOrientationChange", mapOf("orientation" to newOrientation))
                }
            }
        }
    }

    private fun startListeningInternal() {
        if (isListening) return
        if (orientationListener == null) {
            initOrientationListener()
        }
        if (orientationListener?.canDetectOrientation() == true) {
            orientationListener?.enable()
            isListening = true
        }
    }

    private fun stopListeningInternal() {
        if (!isListening) return
        orientationListener?.disable()
        isListening = false
    }

    private fun getCurrentOrientationString(): String {
        val activity = currentActivity ?: return "UNKNOWN"
        val windowManager = activity.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val rotation = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            activity.display?.rotation ?: Surface.ROTATION_0
        } else {
            @Suppress("DEPRECATION")
            windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        }

        val configOrientation = context.resources.configuration.orientation

        return when (rotation) {
            Surface.ROTATION_0 -> "PORTRAIT"
            Surface.ROTATION_90 -> "LANDSCAPE-LEFT"
            Surface.ROTATION_180 -> "PORTRAIT-UPSIDEDOWN"
            Surface.ROTATION_270 -> "LANDSCAPE-RIGHT"
            else -> {
                if (configOrientation == Configuration.ORIENTATION_LANDSCAPE) "LANDSCAPE-LEFT" else "PORTRAIT"
            }
        }
    }
}

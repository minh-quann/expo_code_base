package com.minhquan.expobase.customshake

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import kotlin.math.max
import kotlin.math.sqrt

class CustomShakeModule : Module(), SensorEventListener {
    private val context: Context
        get() = requireNotNull(appContext.reactContext) { "ReactContext is null" }

    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var isListening = false
    private var listenerCount = 0

    // Shake detection thresholds & parameters
    // Threshold in Gs (1.0G = 9.81 m/s^2)
    private var thresholdG: Float = 1.8f
    private var minNumShakes: Int = 2
    private val shakeWindowMs: Long = 600
    private val debounceMs: Long = 800

    private var lastDispatchedTimestamp: Long = 0
    private var firstShakeTimestamp: Long = 0
    private var shakeCount = 0

    // High-pass filter gravity isolation variables
    private var gravityX = 0f
    private var gravityY = 0f
    private var gravityZ = 0f
    private val alpha = 0.8f

    override fun definition() = ModuleDefinition {
        Name("CustomShake")

        Events("onShake")

        OnCreate {
            sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        }

        OnDestroy {
            stopListeningInternal()
        }

        OnStartObserving("onShake") {
            listenerCount++
            if (listenerCount == 1) {
                startListeningInternal()
            }
        }

        OnStopObserving("onShake") {
            listenerCount = max(0, listenerCount - 1)
            if (listenerCount == 0) {
                stopListeningInternal()
            }
        }

        Function("startListening") {
            startListeningInternal()
        }

        Function("stopListening") {
            stopListeningInternal()
        }

        Function("setThreshold") { threshold: Double ->
            thresholdG = max(0.5f, threshold.toFloat())
        }
    }

    private fun startListeningInternal() {
        if (isListening) return
        val sm = sensorManager ?: (context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager).also { sensorManager = it }
        val acc = accelerometer ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER).also { accelerometer = it }
        if (sm != null && acc != null) {
            resetShakeState()
            sm.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME)
            isListening = true
        }
    }

    private fun stopListeningInternal() {
        if (!isListening) return
        sensorManager?.unregisterListener(this)
        isListening = false
        resetShakeState()
    }

    private fun resetShakeState() {
        shakeCount = 0
        firstShakeTimestamp = 0
        gravityX = 0f
        gravityY = 0f
        gravityZ = 0f
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return

        // High-pass filter to isolate user acceleration from gravity
        gravityX = alpha * gravityX + (1f - alpha) * event.values[0]
        gravityY = alpha * gravityY + (1f - alpha) * event.values[1]
        gravityZ = alpha * gravityZ + (1f - alpha) * event.values[2]

        val userX = (event.values[0] - gravityX) / SensorManager.GRAVITY_EARTH
        val userY = (event.values[1] - gravityY) / SensorManager.GRAVITY_EARTH
        val userZ = (event.values[2] - gravityZ) / SensorManager.GRAVITY_EARTH

        val magnitudeG = sqrt(userX * userX + userY * userY + userZ * userZ)
        if (magnitudeG < thresholdG) return

        val now = System.currentTimeMillis()

        // Debounce check
        if (now - lastDispatchedTimestamp < debounceMs) return

        if (shakeCount == 0 || (now - firstShakeTimestamp > shakeWindowMs)) {
            shakeCount = 1
            firstShakeTimestamp = now
        } else {
            shakeCount++
            if (shakeCount >= minNumShakes) {
                lastDispatchedTimestamp = now
                resetShakeState()
                sendEvent("onShake", emptyMap<String, Any>())
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }
}

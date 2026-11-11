package com.minhquan.expobase.customsoundplayer

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

class CustomSoundPlayerModule : Module() {
    private val TAG = "CustomSoundPlayer"

    private val context: Context
        get() = requireNotNull(appContext.reactContext) { "ReactContext is null" }

    private var soundPool: SoundPool? = null
    private val soundIdMap = mutableMapOf<String, Int>()
    private val loadedSoundIds = mutableSetOf<Int>()
    private val pendingPlayRequests = mutableMapOf<Int, Float>()

    override fun definition() = ModuleDefinition {
        Name("CustomSoundPlayer")

        OnCreate {
            initSoundPool()
        }

        OnDestroy {
            releaseSoundPool()
        }

        Function("playSound") { name: String, volume: Double? ->
            val vol = (volume ?: 0.8).toFloat().coerceIn(0f, 1f)
            playSoundInternal(name, vol)
        }

        Function("stopSound") { name: String? ->
            stopSoundInternal(name)
        }

        Function("preloadSound") { name: String ->
            getOrLoadSoundId(name)
        }
    }

    private fun initSoundPool() {
        if (soundPool != null) return

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(5)
            .setAudioAttributes(audioAttributes)
            .build().apply {
                setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) {
                        loadedSoundIds.add(sampleId)
                        val pendingVolume = pendingPlayRequests.remove(sampleId)
                        if (pendingVolume != null) {
                            play(sampleId, pendingVolume, pendingVolume, 1, 0, 1.0f)
                        }
                    } else {
                        Log.w(TAG, "Failed to load sampleId: $sampleId, status: $status")
                        pendingPlayRequests.remove(sampleId)
                    }
                }
            }
    }

    private fun releaseSoundPool() {
        soundPool?.release()
        soundPool = null
        soundIdMap.clear()
        loadedSoundIds.clear()
        pendingPlayRequests.clear()
    }

    private fun playSoundInternal(name: String, volume: Float) {
        initSoundPool()
        val soundId = getOrLoadSoundId(name) ?: return

        if (loadedSoundIds.contains(soundId)) {
            soundPool?.play(soundId, volume, volume, 1, 0, 1.0f)
        } else {
            pendingPlayRequests[soundId] = volume
        }
    }

    private fun stopSoundInternal(name: String?) {
        if (name != null) {
            val soundId = soundIdMap[name] ?: soundIdMap[name.substringBeforeLast(".")]
            if (soundId != null) {
                soundPool?.stop(soundId)
            }
        } else {
            soundPool?.autoPause()
        }
    }

    private fun getOrLoadSoundId(name: String): Int? {
        val cleanName = name.substringBeforeLast(".")
        if (soundIdMap.containsKey(cleanName)) {
            return soundIdMap[cleanName]
        }

        val resId = context.resources.getIdentifier(cleanName, "raw", context.packageName)
        if (resId == 0) {
            Log.w(TAG, "Resource not found in res/raw: $cleanName")
            return null
        }

        val soundId = soundPool?.load(context, resId, 1) ?: return null
        soundIdMap[cleanName] = soundId
        soundIdMap[name] = soundId
        return soundId
    }
}

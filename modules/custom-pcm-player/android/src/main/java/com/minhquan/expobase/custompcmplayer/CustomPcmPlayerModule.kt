package com.minhquan.expobase.custompcmplayer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.AudioRecord
import android.media.MediaRecorder.AudioSource
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import expo.modules.interfaces.permissions.PermissionsStatus
import android.util.Base64
import android.util.Log
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import kotlin.math.max
import java.util.concurrent.Executors

class CustomPcmPlayerModule : Module() {
  private var audioTrack: AudioTrack? = null
  private var lastSampleRate: Int = 24000
  private var lastSessionId: Int = AudioManager.AUDIO_SESSION_ID_GENERATE
  private val TAG = "CustomAudioModule"
  
  // Single thread executor to prevent AudioTrack.write from blocking the UI/JS thread
  private val playerExecutor = Executors.newSingleThreadExecutor()

  // Recording state
  private var audioRecord: AudioRecord? = null
  private var isRecording = false
  private var recordingThread: Thread? = null
  private var aec: AcousticEchoCanceler? = null
  private var ns: NoiseSuppressor? = null
  private var agc: AutomaticGainControl? = null

  private val audioManager: AudioManager?
    get() = appContext.reactContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

  override fun definition() = ModuleDefinition {
    Name("CustomPcmPlayer")

    Events("onAudioData")

    Function("startPlayer") { sampleRate: Double, sessionId: Int? ->
      val rate = sampleRate.toInt()
      lastSampleRate = rate
      
      // If we are already recording, we MUST use the recording session ID to share the AEC link
      val currentRecSessionId = audioRecord?.audioSessionId
      lastSessionId = currentRecSessionId ?: sessionId ?: AudioManager.AUDIO_SESSION_ID_GENERATE
      
      Log.d(TAG, "startPlayer() called with sampleRate: $rate, final sessionId: $lastSessionId")
      
      // Set communication mode
      audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
      audioManager?.isSpeakerphoneOn = true

      initAudioTrack(rate, lastSessionId)
    }

    Function("writeChunk") { base64Data: String ->
      playerExecutor.execute {
        try {
          val data = Base64.decode(base64Data, Base64.DEFAULT)
          var track = audioTrack
          if (track == null) {
            Log.d(TAG, "writeChunk() called but audioTrack is null. Auto-initializing with sampleRate: $lastSampleRate")
            
            // Set communication mode
            audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager?.isSpeakerphoneOn = true

            val currentRecSessionId = audioRecord?.audioSessionId
            val sid = currentRecSessionId ?: lastSessionId
            initAudioTrack(lastSampleRate, sid)
            track = audioTrack
          }

          if (track != null) {
            if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
              track.play()
            }
            val result = track.write(data, 0, data.size)
          } else {
            Log.w(TAG, "writeChunk() failed to initialize AudioTrack!")
          }
        } catch (e: Exception) {
          Log.e(TAG, "writeChunk() exception: ${e.message}", e)
        }
      }
    }

    Function("stopPlayer") {
      Log.d(TAG, "stopPlayer() called")
      stopPlayback()
    }

    Function("clearPlayer") {
      Log.d(TAG, "clearPlayer() called")
      playerExecutor.execute {
        try {
          audioTrack?.let { track ->
            if (track.state == AudioTrack.STATE_INITIALIZED) {
              track.pause()
              track.flush()
            }
          }
        } catch (e: Exception) {
          Log.e(TAG, "clearPlayer() exception: ${e.message}", e)
        }
      }
    }

    Function("startRecording") { sampleRate: Double, channels: Double, bitsPerChannel: Double ->
      Log.d(TAG, "startRecording() called with sampleRate: $sampleRate")
      val rate = sampleRate.toInt()
      val channelConfig = if (channels.toInt() == 2) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO
      val audioFormat = if (bitsPerChannel.toInt() == 8) AudioFormat.ENCODING_PCM_8BIT else AudioFormat.ENCODING_PCM_16BIT
      
      startAudioRecord(rate, channelConfig, audioFormat)
    }

    Function("stopRecording") {
      Log.d(TAG, "stopRecording() called")
      stopAudioRecord()
    }

    AsyncFunction("requestPermission") { promise: expo.modules.kotlin.Promise ->
      val permissionsManager = appContext.permissions
      if (permissionsManager != null) {
        permissionsManager.askForPermissions(
          { response ->
            val granted = response[Manifest.permission.RECORD_AUDIO]?.status == PermissionsStatus.GRANTED
            promise.resolve(granted)
          },
          Manifest.permission.RECORD_AUDIO
        )
      } else {
        promise.resolve(false)
      }
    }

    Function("checkPermission") {
      val context = appContext.reactContext ?: return@Function false
      return@Function ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO
      ) == PackageManager.PERMISSION_GRANTED
    }
  }

  private fun initAudioTrack(sampleRate: Int, sessionId: Int = AudioManager.AUDIO_SESSION_ID_GENERATE) {
    try {
      if (audioTrack != null) {
        stopPlayback()
      }

      val minBufferSize = AudioTrack.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_16BIT
      )

      audioTrack = AudioTrack.Builder()
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION) // Use VOICE_COMMUNICATION to pair with mic AEC
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        )
        .setAudioFormat(
          AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        )
        .setBufferSizeInBytes(minBufferSize)
        .setTransferMode(AudioTrack.MODE_STREAM)
        .setSessionId(if (sessionId != -1) sessionId else AudioManager.AUDIO_SESSION_ID_GENERATE)
        .build()

      val state = audioTrack?.state
      Log.d(TAG, "AudioTrack initialized with state: $state, sessionId: ${audioTrack?.audioSessionId}")
      audioTrack?.play()
    } catch (e: Exception) {
      Log.e(TAG, "initAudioTrack exception: ${e.message}", e)
    }
  }

  private fun stopPlayback() {
    try {
      audioTrack?.let { track ->
        if (track.state == AudioTrack.STATE_INITIALIZED) {
          track.pause()
          track.flush()
          track.stop()
        }
        track.release()
      }
      audioTrack = null
      
      // If we are also not recording, revert audio mode to normal
      if (!isRecording) {
        audioManager?.mode = AudioManager.MODE_NORMAL
        audioManager?.isSpeakerphoneOn = false
      }
    } catch (e: Exception) {
      Log.e(TAG, "stopPlayback() exception: ${e.message}", e)
    }
  }

  private fun startAudioRecord(sampleRateInHz: Int, channelConfig: Int, audioFormat: Int) {
    if (isRecording) {
      Log.w(TAG, "Already recording, ignoring startRecording call.")
      return
    }

    var minBufferSize = AudioRecord.getMinBufferSize(sampleRateInHz, channelConfig, audioFormat)
    // Use a slightly larger buffer for stability, matching original react-native-live-audio-stream logic (e.g. 8192 if needed)
    minBufferSize = max(minBufferSize, 8192)
    val recordingBufferSize = minBufferSize * 3

    // Use VOICE_COMMUNICATION for Hardware AEC
    val audioSource = AudioSource.VOICE_COMMUNICATION

    // Set communication mode
    audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
    audioManager?.isSpeakerphoneOn = true

    try {
      audioRecord = AudioRecord(audioSource, sampleRateInHz, channelConfig, audioFormat, recordingBufferSize)
      val audioSessionId = audioRecord?.audioSessionId ?: -1
      Log.d(TAG, "AudioRecord initialized with sessionId: $audioSessionId")

      // Enable Hardware Effects (AEC, NS, AGC)
      if (audioSessionId != -1) {
        try {
          if (AcousticEchoCanceler.isAvailable()) {
            aec = AcousticEchoCanceler.create(audioSessionId)
            aec?.enabled = true
            Log.d(TAG, "AcousticEchoCanceler enabled")
          }
        } catch (e: Exception) { Log.e(TAG, "AEC error", e) }

        try {
          if (NoiseSuppressor.isAvailable()) {
            ns = NoiseSuppressor.create(audioSessionId)
            ns?.enabled = false // Disable NS to prevent it from filtering out initial user speech
            Log.d(TAG, "NoiseSuppressor disabled")
          }
        } catch (e: Exception) { Log.e(TAG, "NS error", e) }

        try {
          if (AutomaticGainControl.isAvailable()) {
            agc = AutomaticGainControl.create(audioSessionId)
            agc?.enabled = false // Disable AGC to prevent gain ducking when AI speaks
            Log.d(TAG, "AutomaticGainControl disabled")
          }
        } catch (e: Exception) { Log.e(TAG, "AGC error", e) }
      }

      if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
        Log.e(TAG, "AudioRecord failed to initialize")
        return
      }

      audioRecord?.startRecording()
      isRecording = true

      recordingThread = Thread {
        val buffer = ByteArray(minBufferSize)
        var count = 0
        while (isRecording) {
          val bytesRead = audioRecord?.read(buffer, 0, buffer.size) ?: 0
          if (bytesRead > 0) {
            count++
            // skip first 2 buffers to eliminate click sound
            if (count > 2) {
              val base64Data = Base64.encodeToString(buffer, 0, bytesRead, Base64.NO_WRAP)
              this@CustomPcmPlayerModule.sendEvent("onAudioData", mapOf("data" to base64Data))
            }
          }
        }
      }
      recordingThread?.start()

    } catch (e: Exception) {
      Log.e(TAG, "startAudioRecord exception: ${e.message}", e)
    }
  }

  private fun stopAudioRecord() {
    isRecording = false
    try {
      recordingThread?.join(500)
    } catch (e: Exception) {
      Log.e(TAG, "stopAudioRecord join exception", e)
    }
    recordingThread = null

    try {
      audioRecord?.stop()
      audioRecord?.release()
    } catch (e: Exception) {
      Log.e(TAG, "stopAudioRecord release exception", e)
    }
    audioRecord = null

    try {
      aec?.release()
      aec = null
      ns?.release()
      ns = null
      agc?.release()
      agc = null
      
      // If we are also not playing audio, revert audio mode to normal
      if (audioTrack == null) {
        audioManager?.mode = AudioManager.MODE_NORMAL
        audioManager?.isSpeakerphoneOn = false
      }
    } catch (e: Exception) {
      Log.e(TAG, "Failed to release effects", e)
    }
  }
}
